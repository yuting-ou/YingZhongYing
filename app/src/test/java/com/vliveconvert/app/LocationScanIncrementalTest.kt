package com.vliveconvert.app

import android.content.ContentValues
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ApplicationProvider
import com.vliveconvert.app.convert.LocationDisplayRepair
import com.vliveconvert.app.convert.LocationHealth
import com.vliveconvert.app.ui.applyBatchToSelection
import com.vliveconvert.app.ui.applyScanBatch
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * 「找回位置」增量扫描（边扫边出）的回归：
 *
 * - 扫到哪张出哪张：首批在扫描完成前就带出结果行，不是扫完一次性给全表；
 * - 增量归并出的列表与终态**逐行一致**（顺序也是），扫完不整体重排；
 * - 判定口径不变：列名义不可读但某行读到坐标时（escalate），**已经出过的行**会被重算；
 * - 大量照片：批次被节流（不逐行刷 UI）、探针并发有界、取消即停手。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocationScanIncrementalTest {

    private val app get() = ApplicationProvider.getApplicationContext<VliveApp>()
    private val resolver get() = app.contentResolver
    private val images
        get() = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

    private val motionXmp = """<x:xmpmeta xmlns:x="adobe:ns:meta/"><rdf:RDF """ +
        """xmlns:rdf="http://www.w3.org/1999/02/22-rdf-syntax-ns#" """ +
        """xmlns:VCamera="http://vivo.com/camera/" """ +
        """VCamera:VMediaKitVersion="1.0.0.9"></rdf:RDF></x:xmpmeta>"""

    /** 应用产物（无任何坐标）：无位置 */
    private fun appOutputNoCoords(): ByteArray =
        byteArrayOf(0xFF.toByte(), 0xD8.toByte()) +
            com.vliveconvert.app.core.JpegUtil.buildXmpApp1(motionXmp) +
            byteArrayOf(0xFF.toByte(), 0xDA.toByte(), 0x00, 0x02, 0x12, 0x34) +
            byteArrayOf(0xFF.toByte(), 0xD9.toByte())

    /** 应用产物 + EXIF GPS */
    private fun appOutputWithGps(latDeg: Long, lonDeg: Long): ByteArray =
        byteArrayOf(0xFF.toByte(), 0xD8.toByte()) +
            com.vliveconvert.app.core.JpegUtil.buildXmpApp1(motionXmp) +
            ExportLocationColumnsTest().jpegWithGps(latDeg, lonDeg).drop(2).toByteArray()

    /** 应用产物，EXIF 无 GPS、视频段带 ©xyz 坐标：需修复 */
    private fun appOutputVideoOnly(): ByteArray {
        val xyzTail = byteArrayOf(0x00, 0x00, 0x00, 0x1E) +
            byteArrayOf(0xA9.toByte(), 0x78, 0x79, 0x7A) +
            byteArrayOf(0x00, 0x12, 0x15, 0xC7.toByte()) +
            "+22.8389+108.1780/".toByteArray()
        return appOutputNoCoords() + xyzTail
    }

    private fun putImage(
        name: String, bytes: ByteArray,
        coords: Pair<Double, Double>? = null,
        dateTaken: Long = 1_700_000_000_000L
    ): Uri {
        val uri = resolver.insert(images, ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(MediaStore.MediaColumns.RELATIVE_PATH, "DCIM/Camera")
            put(MediaStore.MediaColumns.DATE_TAKEN, dateTaken)
            if (coords != null) {
                put("latitude", coords.first)
                put("longitude", coords.second)
            }
        })!!
        resolver.openOutputStream(uri, "w")?.use { it.write(bytes) }
        return uri
    }

    private fun opaqueSignal(
        readDirect: (Uri) -> Pair<Double, Double>? = { null }
    ) = LocationDisplayRepair.ColumnSignal(
        calibration = LocationHealth.ColumnCalibration.OPAQUE,
        detail = "测试注入",
        readDirect = readDirect,
        readPresenceViaSelection = { null })

    private fun collect(
        signal: LocationDisplayRepair.ColumnSignal? = null,
        batchIntervalNanos: Long = 0L,
        nanoTime: () -> Long = System::nanoTime
    ): List<LocationDisplayRepair.ScanEvent> = runBlocking {
        LocationDisplayRepair.scanFlow(
            app, signal, batchIntervalNanos = batchIntervalNanos, nanoTime = nanoTime
        ).toList()
    }

    private fun batches(events: List<LocationDisplayRepair.ScanEvent>) =
        events.filterIsInstance<LocationDisplayRepair.ScanEvent.Batch>()

    private fun finished(events: List<LocationDisplayRepair.ScanEvent>) =
        (events.last() as LocationDisplayRepair.ScanEvent.Finished).outcome

    /** 把批次按 UI 的方式逐批应用（归并 / 整表替换），返回界面上的最终列表 */
    private fun replay(events: List<LocationDisplayRepair.ScanEvent>):
        LocationDisplayRepair.ScanOutcome? {
        var view: LocationDisplayRepair.ScanOutcome? = null
        batches(events).forEach { view = applyScanBatch(view, it) }
        return view
    }

    // ───────────────────────────── 边扫边出 ─────────────────────────────

    /** 首批在扫描完成前就带出结果行；增量拼起来等于终态 */
    @Test
    fun rowsAppearBeforeScanFinishes() {
        repeat(6) { putImage("IMG_$it.jpg", appOutputVideoOnly()) }

        val events = collect()
        val batches = batches(events)
        val outcome = finished(events)

        assertTrue("应分多批吐出（边扫边出），实际 ${batches.size} 批", batches.size >= 2)
        val first = batches.first()
        assertTrue("首批应在扫描完成前到达（done=${first.done} / total=${first.total}）",
            first.done < first.total)
        assertTrue("首批就应带出结果行", first.added.isNotEmpty())
        assertEquals("终态应含全部产物", 6, outcome.rows.size)
        assertEquals("增量归并结果必须与终态逐行一致（含顺序）", outcome, replay(events))
    }

    /** 混合判定（需修复 / 无位置 / 已正常）下，增量列表仍与终态一致 */
    @Test
    fun incrementalMergeEqualsFinalOutcome() {
        putImage("IMG_A.jpg", appOutputVideoOnly(), dateTaken = 3_000L)
        putImage("IMG_B.jpg", appOutputNoCoords(), dateTaken = 2_000L)
        putImage("IMG_C.jpg", appOutputWithGps(22, 108), coords = 22.0 to 108.0, dateTaken = 1_000L)

        val events = collect()
        val outcome = finished(events)

        assertEquals(
            setOf(
                LocationHealth.Classification.REPAIR_NEEDED,
                LocationHealth.Classification.NO_LOCATION,
                LocationHealth.Classification.OK
            ),
            outcome.rows.map { it.classification }.toSet())
        assertEquals("增量列表与终态必须一致", outcome, replay(events))
    }

    // ───────────────────────────── 口径升级（escalate）─────────────────────────────

    /**
     * 列名义不可读，但某行意外读到坐标 → 口径升级：此前**已经出过**的行必须重算。
     * 用门闩把顺序钉死：读得到坐标的那行必须等第一批（另一行）出完才返回。
     */
    @Test
    fun escalationReclassifiesRowsAlreadyShown() {
        val ok = putImage("IMG_OK.jpg", appOutputWithGps(22, 108))
        putImage("IMG_MISS.jpg", appOutputWithGps(23, 109))
        val firstBatchOut = CountDownLatch(1)
        val signal = opaqueSignal(readDirect = { uri ->
            if (uri.toString() == ok.toString()) {
                firstBatchOut.await(5, TimeUnit.SECONDS)
                22.0 to 108.0
            } else null
        })

        val events = mutableListOf<LocationDisplayRepair.ScanEvent>()
        runBlocking {
            LocationDisplayRepair.scanFlow(app, signal, batchIntervalNanos = 0L).collect { e ->
                events.add(e)
                if (e is LocationDisplayRepair.ScanEvent.Batch) firstBatchOut.countDown()
            }
        }
        val batches = batches(events)
        val outcome = finished(events)

        val first = batches.first()
        assertEquals("升级前：文件有坐标、列不可读 → 待确认",
            LocationHealth.Classification.UNKNOWN, first.added.single().classification)

        val upgrade = batches.single { it.reclassified != null }
        assertTrue("升级批次不应再带增量（重算结果已含本批）", upgrade.added.isEmpty())
        assertEquals("升级批次应给出全量重算结果",
            upgrade.found, upgrade.reclassified!!.size)
        val reclassified = upgrade.reclassified!!.associateBy { it.name }
        assertEquals("已出过的行按新口径重算：行坐标缺失 → 需修复",
            LocationHealth.Classification.REPAIR_NEEDED, reclassified["IMG_MISS.jpg"]!!.classification)
        assertEquals("读到坐标的行 → 已正常",
            LocationHealth.Classification.OK, reclassified["IMG_OK.jpg"]!!.classification)

        assertEquals("终态与一次性扫描同口径",
            LocationHealth.Classification.REPAIR_NEEDED,
            outcome.rows.first { it.name == "IMG_MISS.jpg" }.classification)
        assertEquals("增量（含整表替换）必须与终态一致", outcome, replay(events))
    }

    // ───────────────────────────── 大量照片：节流 / 并发 / 取消 ─────────────────────────────

    /** 节流：时钟不前进 + 1 小时间隔 → 只有首批与收尾批，不会逐行刷 UI */
    @Test
    fun throttlingKeepsUiUpdatesBounded() {
        repeat(20) { putImage("IMG_$it.jpg", appOutputVideoOnly()) }

        val events = collect(
            signal = opaqueSignal(),
            batchIntervalNanos = 3_600_000_000_000L,
            nanoTime = { 0L })
        val outcome = finished(events)

        assertTrue("节流下批次必须远少于行数（实际 ${batches(events).size} 批 / 20 行）",
            batches(events).size <= 3)
        assertEquals("节流不能丢行", 20, outcome.rows.size)
        assertEquals("节流不影响增量列表的正确性", outcome, replay(events))
    }

    /** 并发有界：固定 4 路取号协程，峰值不超过 4（且确实并行） */
    @Test
    fun probingConcurrencyStaysBounded() {
        repeat(40) { putImage("IMG_$it.jpg", appOutputVideoOnly()) }
        val active = AtomicInteger(0)
        val peak = AtomicInteger(0)
        val twoStarted = CountDownLatch(2)
        val signal = opaqueSignal(readDirect = {
            val now = active.incrementAndGet()
            peak.updateAndGet { prev -> maxOf(prev, now) }
            twoStarted.countDown()
            twoStarted.await(5, TimeUnit.SECONDS) // 等第二个探针进来，证明确实并行
            active.decrementAndGet()
            null
        })

        runBlocking { LocationDisplayRepair.scanFlow(app, signal).toList() }

        assertTrue("探针并发峰值必须 ≤ 4（实际 ${peak.get()}）", peak.get() <= 4)
        assertTrue("应确实并行（峰值 ≥ 2，实际 ${peak.get()}）", peak.get() >= 2)
    }

    /** 取消：收集方取到第一条就取消，扫描必须停手而不是把 60 行扫完 */
    @Test
    fun cancellingCollectionStopsProbing() {
        repeat(60) { putImage("IMG_$it.jpg", appOutputVideoOnly()) }
        val probes = AtomicInteger(0)
        val signal = opaqueSignal(readDirect = {
            probes.incrementAndGet()
            Thread.sleep(2)
            null
        })

        val events = runBlocking {
            LocationDisplayRepair.scanFlow(app, signal, batchIntervalNanos = 0L).take(1).toList()
        }

        assertEquals("取消后不应再收到事件", 1, events.size)
        assertTrue("取消必须停手，不能扫完全部 60 行（实际探测 ${probes.get()} 行）",
            probes.get() < 60)
    }

    // ───────────────────────────── 选区跟随增量（纯函数）─────────────────────────────

    private fun row(
        name: String, id: Long, classification: LocationHealth.Classification
    ) = LocationDisplayRepair.HealthRow(
        uri = Uri.parse("content://media/external/images/media/$id"),
        name = name,
        dateTaken = 1_700_000_000_000L + id,
        probe = LocationHealth.Probe(null, null, 22.0 to 108.0),
        rowCoordsRaw = null,
        rowCoordsPresent = null,
        classification = classification,
        reason = "测试夹具")

    private fun batch(
        added: List<LocationDisplayRepair.HealthRow> = emptyList(),
        reclassified: List<LocationDisplayRepair.HealthRow>? = null
    ) = LocationDisplayRepair.ScanEvent.Batch(
        calibration = LocationHealth.ColumnCalibration.OPAQUE,
        calibDetail = "测试注入",
        added = added,
        reclassified = reclassified,
        done = 1, total = 2, found = added.size + (reclassified?.size ?: 0))

    /** 新发现的「需修复」自动入列；用户手动取消的保持取消 */
    @Test
    fun selectionAddsNewRepairRowsAndKeepsUserChoice() {
        val repair = row("IMG_A.jpg", 1, LocationHealth.Classification.REPAIR_NEEDED)
        val ok = row("IMG_B.jpg", 2, LocationHealth.Classification.OK)

        val auto = applyBatchToSelection(emptySet(), emptyList(), batch(added = listOf(repair, ok)))
        assertEquals("只有需修复自动入列", setOf(repair.uri.toString()), auto)

        val userOff = auto - repair.uri.toString()
        val afterMore = applyBatchToSelection(
            userOff, listOf(repair, ok), batch(added = listOf(row("IMG_C.jpg", 3, LocationHealth.Classification.REPAIR_NEEDED))))
        assertEquals("手动取消的保持取消，新发现的自动入列",
            setOf("content://media/external/images/media/3"), afterMore)
    }

    /** 口径升级后：不再是可选分类的行移出选区，新变成需修复的自动入列 */
    @Test
    fun selectionFollowsReclassification() {
        val wasUnknown = row("IMG_A.jpg", 1, LocationHealth.Classification.UNKNOWN)
        val wasRepair = row("IMG_B.jpg", 2, LocationHealth.Classification.REPAIR_NEEDED)
        val nowRepair = wasUnknown.copy(classification = LocationHealth.Classification.REPAIR_NEEDED)
        val nowOk = wasRepair.copy(classification = LocationHealth.Classification.OK)

        val selected = setOf(wasUnknown.uri.toString(), wasRepair.uri.toString())
        val after = applyBatchToSelection(
            selected, listOf(wasUnknown, wasRepair), batch(reclassified = listOf(nowRepair, nowOk)))

        assertEquals("待确认→需修复 自动入列；需修复→已正常 移出",
            setOf(nowRepair.uri.toString()), after)
    }
}
