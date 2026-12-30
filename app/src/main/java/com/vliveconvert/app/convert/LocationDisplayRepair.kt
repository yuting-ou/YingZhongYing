package com.vliveconvert.app.convert

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.vliveconvert.app.service.ConvertedStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.atomic.AtomicInteger

/**
 * 「找回位置 / 位置体检」（v2.6.0-test28 重做检测）：
 *
 * 「需要修复」的定义 = **vivo 相册里该照片不显示位置**（用户可观察的最终事实），
 * 不是「文件无 EXIF」也不是「坐标列为空」。检测 = 判定矩阵
 * （[LocationHealth.classify]）：文件字节信号（EXIF/XMP/视频段）× 行坐标信号
 * （媒体库坐标列，**每次扫描先现场校准其可读性**——正反两条 IS_PENDING 探针行
 * 对照，不信任何历史结论）。
 *
 * 旧版（test27）的问题：扫描返回**全部产物**（100 张全列出），而文件信号对
 * 「相册显示与否」没有区分力——文件有 EXIF 的 95 张（大概率正常）把真正不显示
 * 的 5 张淹没了。现在默认只列「需修复」与「无位置」，「待确认」（列不可读时
 * 文件有坐标的那批）折叠展示并说明原因，「已正常」只计数不列出。
 *
 * 修复机制不变：缺 EXIF 的先写回文件 EXIF，再行重建
 * （[MediaExport.rebuildRowWithCoords]：临时名先建新行、读回校验、旧行后删、
 * IS_FAVORITE 随迁）；每张修复后**读回验证**，失败显式记录原因。
 * 逐张信号与修复结果可导出诊断报告，真机回传即可定位。
 */
internal object LocationDisplayRepair {

    /** 应用产物的 XMP 签名（vivo 模板独有；相机原始双文件不含） */
    private val APP_OUTPUT_MARKER: ByteArray = "VCamera:VMediaKitVersion".toByteArray()

    /** 头部嗅探长度：产物 XMP 标记在头部 APP1，128KB 足够命中 */
    private const val SCAN_SNIFF_LIMIT = 128 * 1024

    /** 体检头部长度：EXIF 与 XMP 都在文件头部，256KB 覆盖带大缩略图的 EXIF */
    private const val PROBE_HEAD_LIMIT = 256 * 1024

    /** 嗅探并行度：IO 密集，4 路已能打满 FUSE 读取 */
    private const val SCAN_PARALLELISM = 4

    /** 增量吐批节流间隔：最多每 200ms 吐一批，UI 每秒最多 5 次更新（不逐行刷界面） */
    private const val SCAN_BATCH_INTERVAL_NANOS = 200L * 1_000_000L

    /** 可用空间低于该值自动暂停（回收站副本持续增长，给系统留足余量） */
    private const val MIN_FREE_BYTES = 10L * 1024 * 1024 * 1024

    /** 进度持久化文件名：每行一个「已处理」的显示名（含非产物，避免每批重嗅探） */
    private const val PROGRESS_FILE = "location_rebuild_done.txt"

    /** 修复目标落盘文件名（v2.9.1：服务启动参数只带键，目标走文件） */
    private const val TARGETS_FILE = "location_repair_targets.json"

    data class RebuildStats(
        /** 本轮扫描到的图片数 */
        val scanned: Int,
        /** 本轮成功重建的产物数 */
        val rebuilt: Int,
        /** 重建失败（IO/校验失败）的产物数 */
        val failed: Int,
        /** 无坐标且视频段也恢复不出的产物数（跳过，不删记录） */
        val noCoords: Int,
        /** 因可用空间不足而暂停 */
        val pausedForSpace: Boolean,
        /** 仍未处理的图片数（含非产物） */
        val remaining: Int,
        /** 逐张修复明细（导出诊断报告用） */
        val records: List<LocationHealth.ReportLine> = emptyList()
    )

    /** 已处理名单（跨批/跨会话续跑）；不存在的文件返回空集 */
    fun loadProcessed(context: Context): MutableSet<String> {
        val f = File(context.filesDir, PROGRESS_FILE)
        return try {
            if (f.exists()) f.readLines(Charsets.UTF_8).filter { it.isNotBlank() }.toMutableSet()
            else mutableSetOf()
        } catch (_: Exception) {
            mutableSetOf()
        }
    }

    fun saveProcessed(context: Context, processed: Set<String>) {
        try {
            File(context.filesDir, PROGRESS_FILE).writeText(
                processed.joinToString("\n"), Charsets.UTF_8)
        } catch (_: Exception) {}
    }

    fun clearProcessed(context: Context) {
        try { File(context.filesDir, PROGRESS_FILE).delete() } catch (_: Exception) {}
    }

    /**
     * 修复目标落盘（v2.9.1 性能批次）：数千 URI 一次性进 Intent 会撞 Binder 事务
     * 体积上限（TransactionTooLargeException）——服务启动参数改成一个键，目标本身
     * 写 JSONL 到 filesDir，逐行解析、损坏行跳过（崩溃残留最多丢最后一条）。
     * @return 传给服务的键（文件名）
     */
    fun saveRepairTargets(context: Context, rows: List<RepairTarget>): String {
        val f = File(context.filesDir, TARGETS_FILE)
        try {
            val sb = StringBuilder()
            for (r in rows) {
                sb.append("{\"uri\":\"").append(r.uri.toString())
                    .append("\",\"name\":\"").append(r.name.replace("\"", ""))
                    .append("\"}\n")
            }
            val tmp = File(context.filesDir, "$TARGETS_FILE.tmp")
            tmp.writeText(sb.toString())
            if (!tmp.renameTo(f)) f.writeText(sb.toString())
        } catch (_: Exception) {}
        return TARGETS_FILE
    }

    /** 按键读回修复目标；文件缺失/损坏返回空表 */
    fun loadRepairTargets(context: Context, key: String): List<RepairTarget> {
        if (key.isBlank()) return emptyList()
        val f = File(context.filesDir, key)
        if (!f.exists()) return emptyList()
        return try {
            f.readLines(Charsets.UTF_8).mapNotNull { raw ->
                val line = raw.trim()
                if (line.isEmpty()) return@mapNotNull null
                try {
                    val o = org.json.JSONObject(line)
                    val uri = o.optString("uri")
                    val name = o.optString("name")
                    if (uri.isBlank() || name.isBlank()) null
                    else RepairTarget(uri = Uri.parse(uri), name = name)
                } catch (_: Exception) {
                    null
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun clearRepairTargets(context: Context) {
        try { File(context.filesDir, TARGETS_FILE).delete() } catch (_: Exception) {}
    }

    /** 体检结果行：产物 + 全部信号 + 判定矩阵输出（含人可读的判定依据） */
    data class HealthRow(
        val uri: Uri,
        val name: String,
        val dateTaken: Long,
        val probe: LocationHealth.Probe,
        /** 直接 projection 读到的行坐标原始值（脱敏/缺失/不可读时为 null；诊断报告用） */
        val rowCoordsRaw: Pair<Double, Double>?,
        /** 行坐标是否在位（null = 不可观测：列不可读且无 escalate 证据） */
        val rowCoordsPresent: Boolean?,
        /** 判定矩阵输出 */
        val classification: LocationHealth.Classification,
        /** 判定依据（人可读） */
        val reason: String
    )

    /** 修复目标（后台服务只需要 URI 与名字；修复时重新探针） */
    data class RepairTarget(val uri: Uri, val name: String)

    /** 列读信号：校准结论 + 两种读法（生产由 [calibrateColumns] 构建，测试可注入） */
    internal class ColumnSignal(
        val calibration: LocationHealth.ColumnCalibration,
        val detail: String,
        /** 直接 projection 读行坐标；读不到值返回 null */
        val readDirect: (Uri) -> Pair<Double, Double>?,
        /** selection oracle 读「行坐标是否在位」；该方法不可用时返回 null */
        val readPresenceViaSelection: (Uri) -> Boolean?
    )

    /** 扫描结果：校准环境 + 全部产物行（已分类） */
    data class ScanOutcome(
        val calibration: LocationHealth.ColumnCalibration,
        val calibDetail: String,
        val rows: List<HealthRow>
    )

    /**
     * 坐标列可读性校准（每次扫描现场执行，毫秒级）：
     * 正探针 = IS_PENDING 行**出生带坐标**；负探针 = 同型行**出生不带坐标**。
     * ① 直接 projection 读正探针 → 有值 = READABLE；
     * ② 否则 selection oracle（`latitude IS NOT NULL AND _ID=?`）：正命中 + 负不命中
     *    = READABLE_VIA_SELECTION（projection 被脱敏但 selection 判定仍用真值）；
     *    正负都命中 = selection 被忽略，不可用；
     * ③ 都不行 = OPAQUE；过程异常 = FAILED（detail 带原因）。
     * 探针行对相册不可见（pending），finally 里必删。
     */
    fun calibrateColumns(resolver: android.content.ContentResolver): ColumnSignal {
        val images = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        var pos: Uri? = null
        var neg: Uri? = null
        var outcome: LocationHealth.ColumnCalibration
        var detail: String
        try {
            pos = resolver.insert(images, ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "vlc_calib_pos.jpg")
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/VLiveConvert")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
                put("latitude", 22.0)
                put("longitude", 108.0)
            })
            neg = resolver.insert(images, ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "vlc_calib_neg.jpg")
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "Pictures/VLiveConvert")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            })
            if (pos == null || neg == null) {
                outcome = LocationHealth.ColumnCalibration.FAILED
                detail = "探针行插入失败（pos=${pos != null}, neg=${neg != null}）"
            } else {
                // 写最小内容：个别 Provider 对空文件行为不定
                val head = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xD9.toByte())
                runCatching { resolver.openOutputStream(pos, "w")?.use { it.write(head) } }
                runCatching { resolver.openOutputStream(neg, "w")?.use { it.write(head) } }
                val direct = readCoordsDirect(resolver, pos)
                if (direct != null) {
                    outcome = LocationHealth.ColumnCalibration.READABLE
                    detail = "直接读回 ${direct.first},${direct.second}（正探针出生带坐标）"
                } else {
                    val posHit = presenceViaSelection(resolver, pos)
                    val negHit = presenceViaSelection(resolver, neg)
                    when {
                        posHit == true && negHit == false -> {
                            outcome = LocationHealth.ColumnCalibration.READABLE_VIA_SELECTION
                            detail = "projection 读不出值；selection 可区分在位与否"
                        }
                        posHit == true && negHit == true -> {
                            outcome = LocationHealth.ColumnCalibration.OPAQUE
                            detail = "selection 不区分（正负探针都命中）"
                        }
                        else -> {
                            outcome = LocationHealth.ColumnCalibration.OPAQUE
                            detail = "projection 与 selection 都读不出正探针的坐标"
                        }
                    }
                }
            }
        } catch (e: Exception) {
            outcome = LocationHealth.ColumnCalibration.FAILED
            detail = "校准异常：${e.javaClass.simpleName}: ${e.message}"
        } finally {
            pos?.let { runCatching { resolver.delete(it, null, null) } }
            neg?.let { runCatching { resolver.delete(it, null, null) } }
        }
        return ColumnSignal(
            calibration = outcome,
            detail = detail,
            readDirect = { uri -> readCoordsDirect(resolver, uri) },
            readPresenceViaSelection = { uri ->
                if (outcome == LocationHealth.ColumnCalibration.READABLE_VIA_SELECTION)
                    presenceViaSelection(resolver, uri) else null
            }
        )
    }

    /** 直接 projection 读行坐标（item URI）；读不到值返回 null */
    private fun readCoordsDirect(
        resolver: android.content.ContentResolver,
        uri: Uri
    ): Pair<Double, Double>? = try {
        resolver.query(uri, arrayOf("latitude", "longitude"), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0) && !c.isNull(1))
                c.getDouble(0) to c.getDouble(1) else null
        }
    } catch (_: Exception) {
        null
    }

    /** selection oracle：行坐标是否在位（`latitude IS NOT NULL`）；异常返回 null */
    private fun presenceViaSelection(
        resolver: android.content.ContentResolver,
        uri: Uri
    ): Boolean? = try {
        val id = ContentUris.parseId(uri)
        resolver.query(
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
            arrayOf(MediaStore.MediaColumns._ID),
            "latitude IS NOT NULL AND ${MediaStore.MediaColumns._ID}=?",
            arrayOf(id.toString()), null
        )?.use { it.count > 0 }
    } catch (_: Exception) {
        null
    }

    /**
     * 增量扫描事件：扫到哪张出哪张，UI 归并进已有列表，扫完给终态。
     */
    sealed interface ScanEvent {
        /**
         * 一批增量结果（按节流吐出，不是每行一次）。
         * @param added 本批新发现、已按当前口径分类的产物行（已按 [ROW_ORDER] 排好）
         * @param reclassified 非 null = 判定口径升级（列名义不可读，但已有一行直接读到
         * 坐标 → 列实际可读）：此前所有行必须按新口径重算，这里给出全量重算结果，
         * UI 整体替换。一次扫描最多一次，且与 [added] 互斥（重算结果已含本批新行）。
         */
        data class Batch(
            val calibration: LocationHealth.ColumnCalibration,
            val calibDetail: String,
            val added: List<HealthRow>,
            val reclassified: List<HealthRow>?,
            /** 已探针完的候选行数 */
            val done: Int,
            /** 候选行总数 */
            val total: Int,
            /** 已发现的产物行数 */
            val found: Int
        ) : ScanEvent

        /** 终态：与一次性扫描逐行一致的全量结果 */
        data class Finished(val outcome: ScanOutcome) : ScanEvent
    }

    /**
     * 结果行排序键（终态与增量共用）：拍摄时间倒序 → 文件名倒序 → URI 倒序。
     * 末位 URI 兜底只是把「同一时刻同名」这类并列定死，让增量归并的顺序与终态
     * 完全一致（否则终态会因并发完成顺序不同而与增量列表次序打架）。
     */
    val ROW_ORDER: Comparator<HealthRow> = compareByDescending<HealthRow> { it.dateTaken }
        .thenByDescending { it.name }
        .thenByDescending { it.uri.toString() }

    /**
     * 增量归并：base 与 added 都已按 [ROW_ORDER] 有序时 O(n+k) 归并，不重排全表。
     * 增量列表因此始终等于终态顺序——扫完不会出现一次整体重排。
     */
    fun mergeRows(base: List<HealthRow>, added: List<HealthRow>): List<HealthRow> {
        if (added.isEmpty()) return base
        if (base.isEmpty()) return added
        val out = ArrayList<HealthRow>(base.size + added.size)
        var i = 0
        var j = 0
        while (i < base.size && j < added.size) {
            if (ROW_ORDER.compare(base[i], added[j]) <= 0) out.add(base[i++]) else out.add(added[j++])
        }
        while (i < base.size) out.add(base[i++])
        while (j < added.size) out.add(added[j++])
        return out
    }

    /** 扫描候选行：阶段 A（索引直查，免嗅探）与阶段 B（全相册嗅探）合成一张待检表 */
    private data class Candidate(
        val uri: Uri,
        val name: String,
        val dateTaken: Long,
        /** true = 先嗅探头部确认是本工具产物；false = 索引已确认，直接体检 */
        val needsSniff: Boolean
    )

    /** 一行探针读完后的全部原始信号（分类前） */
    private data class RawRow(
        val uri: Uri, val name: String, val dateTaken: Long,
        val probe: LocationHealth.Probe,
        val rowCoordsRaw: Pair<Double, Double>?,
        val presenceViaSel: Boolean?
    )

    /**
     * 增量扫描（边扫边出）：冷流——收集时才开工，取消收集即停工回收。
     *
     * 两阶段收集（同旧版）：
     * - **索引直查**：ConvertedStore（源路径→产物 URI）命中的行直接体检，免嗅探
     * - **全相册嗅探兜底**：DCIM/Camera 与输出目录的行按头部 XMP 产物标记识别，
     *   非产物记入已处理名单（下次跳过）
     *
     * 体检信号：文件字节（[probeUri]：头 256KB 查 EXIF/XMP，都没有再全量读查视频段）
     * + 行坐标（[ColumnSignal]；每行都做直接读——列不可读时该读数仍进诊断报告，
     * 且若任一行意外读到值，说明列实际可读，整体升级为可读（escalate））。
     *
     * 并发：固定 [SCAN_PARALLELISM] 个取号协程，不再为每行 launch 一个协程
     * （几千行就是几千个协程对象，纯堆积）。判定口径与一次性扫描逐行一致——
     * 升级（escalate）从「扫完再算」改成「读到即升级并重算此前所有行」，终态相同。
     */
    fun scanFlow(
        context: Context,
        /** 测试注入的列读信号；null = 现场校准 */
        columnSignal: ColumnSignal? = null,
        /** 吐批节流间隔（纳秒）；测试传 0 = 每行即吐 */
        batchIntervalNanos: Long = SCAN_BATCH_INTERVAL_NANOS,
        /** 时钟注入（测试用）；默认墙钟 */
        nanoTime: () -> Long = System::nanoTime
    ): Flow<ScanEvent> = flow {
        val events = Channel<ScanEvent>(Channel.UNLIMITED)
        try {
            coroutineScope {
                // 扫描在 IO 上跑，事件经通道回到收集方（Flow 只允许单协程 emit）
                val producer = launch(Dispatchers.IO) {
                    try {
                        runScan(context, columnSignal, batchIntervalNanos, nanoTime) {
                            events.trySend(it)
                        }
                    } finally {
                        events.close()
                    }
                }
                for (event in events) emit(event)
                producer.join() // 扫描异常在此上抛（通道关闭后循环自然结束）
            }
        } finally {
            events.cancel() // 取消/异常：丢弃未消费事件，不留堆积
        }
    }

    /**
     * 一次性扫描（兼容入口）：跑完 [scanFlow] 取终态。
     * 增量只是把「扫完再出」改成「边扫边出」，判定与终态逐行一致。
     */
    suspend fun scanProducts(
        context: Context,
        /** (已处理, 总数, 已发现产物数) */
        onProgress: (Int, Int, Int) -> Unit = { _, _, _ -> },
        /** 测试注入的列读信号；null = 现场校准 */
        columnSignal: ColumnSignal? = null
    ): ScanOutcome {
        var outcome: ScanOutcome? = null
        scanFlow(context, columnSignal).collect { event ->
            when (event) {
                is ScanEvent.Batch -> onProgress(event.done, event.total, event.found)
                is ScanEvent.Finished -> outcome = event.outcome
            }
        }
        return requireNotNull(outcome) { "扫描结束却没有终态" }
    }

    /** 收集待检行（两阶段），口径与旧实现一致 */
    private fun collectCandidates(
        context: Context,
        resolver: android.content.ContentResolver,
        images: Uri,
        processed: Set<String>
    ): List<Candidate> {
        val candidates = ArrayList<Candidate>()
        // ── 阶段 A：索引直查（ConvertedStore：源路径 → 产物 URI）──
        val pairs = try { ConvertedStore.load(context).toList() } catch (_: Exception) { emptyList() }
        val indexedKeys = HashSet<Uri>()
        for ((srcPath, outUriString) in pairs) {
            val uri = try { Uri.parse(outUriString) } catch (_: Exception) { continue }
            try {
                resolver.query(
                    uri,
                    arrayOf(
                        MediaStore.MediaColumns.DISPLAY_NAME,
                        MediaStore.MediaColumns.DATE_TAKEN
                    ), null, null, null
                )?.use { c ->
                    if (!c.moveToFirst()) return@use // 行已失效（删除/移动）：交嗅探兜底
                    val name = c.getString(0) ?: File(srcPath).name
                    val dateTaken = if (c.isNull(1)) 0L else c.getLong(1)
                    candidates.add(Candidate(uri, name, dateTaken, needsSniff = false))
                    indexedKeys.add(uri)
                }
            } catch (_: Exception) {}
        }

        // ── 阶段 B：全相册嗅探（排除索引已报与已处理名单）──
        try {
            resolver.query(
                images,
                arrayOf(
                    MediaStore.MediaColumns._ID,
                    MediaStore.MediaColumns.DISPLAY_NAME,
                    MediaStore.MediaColumns.DATE_TAKEN
                ),
                "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? OR " +
                    "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? OR " +
                    "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
                arrayOf("DCIM/Camera", "DCIM/Camera/%", "Pictures/VLiveConvert%"),
                null
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getLong(0)
                    val uri = ContentUris.withAppendedId(images, id)
                    if (uri in indexedKeys) continue // 阶段 A 索引已报，免重复
                    val name = c.getString(1) ?: continue
                    if (name in processed) continue
                    val dateTaken = if (c.isNull(2)) 0L else c.getLong(2)
                    candidates.add(Candidate(uri, name, dateTaken, needsSniff = true))
                }
            }
        } catch (_: Exception) {}
        return candidates
    }

    /** 扫描主体：收集候选 → 固定并发探针 → 攒批吐事件 → 落盘非产物名单 → 终态 */
    private suspend fun runScan(
        context: Context,
        columnSignal: ColumnSignal?,
        batchIntervalNanos: Long,
        nanoTime: () -> Long,
        send: (ScanEvent) -> Unit
    ) {
        val resolver = context.contentResolver
        val signal = columnSignal ?: calibrateColumns(resolver)
        val images = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val processed = loadProcessed(context)
        val candidates = collectCandidates(context, resolver, images, processed)
        val session = ScanSession(signal, candidates.size, batchIntervalNanos, nanoTime, send)
        val processedLock = Any()

        coroutineScope {
            val next = AtomicInteger(0)
            repeat(SCAN_PARALLELISM) {
                launch(Dispatchers.IO) {
                    while (true) {
                        // 取消/中断：每取一行前先探一次，停了就不再往下扫
                        coroutineContext.ensureActive()
                        val i = next.getAndIncrement()
                        if (i >= candidates.size) break
                        probeCandidate(resolver, signal, candidates[i], session, processed, processedLock)
                    }
                }
            }
        }
        // 扫完才落盘非产物名单（中途取消不落：名单只含已确认的非产物，下次重嗅探即可）
        saveProcessed(context, processed)
        send(ScanEvent.Finished(session.finish()))
    }

    /** 探针一行：嗅探（阶段 B）→ 文件字节 + 行坐标 → 交 [ScanSession] 归批 */
    private fun probeCandidate(
        resolver: android.content.ContentResolver,
        signal: ColumnSignal,
        candidate: Candidate,
        session: ScanSession,
        processed: MutableSet<String>,
        processedLock: Any
    ) {
        val raw = try {
            if (candidate.needsSniff) {
                val header = readHeader(resolver, candidate.uri, SCAN_SNIFF_LIMIT)
                when {
                    header == null -> null // 读不动：既不当产物也不记名单（与旧实现一致）
                    !containsBytes(header, APP_OUTPUT_MARKER) -> {
                        synchronized(processedLock) { processed.add(candidate.name) }
                        null
                    }
                    else -> probeRaw(resolver, signal, candidate)
                }
            } else {
                probeRaw(resolver, signal, candidate)
            }
        } catch (_: Exception) {
            null
        }
        if (raw == null) session.onSkipped() else session.onProbed(raw)
    }

    /** 并行体检一行：文件探针 + 行坐标直接读 +（selection 模式下的）在位判定 */
    private fun probeRaw(
        resolver: android.content.ContentResolver,
        signal: ColumnSignal,
        candidate: Candidate
    ): RawRow = RawRow(
        candidate.uri, candidate.name, candidate.dateTaken,
        probeUri(resolver, candidate.uri),
        signal.readDirect(candidate.uri),
        if (signal.calibration == LocationHealth.ColumnCalibration.READABLE_VIA_SELECTION)
            signal.readPresenceViaSelection(candidate.uri) else null)

    /**
     * 一次扫描的增量状态机：探针结果进来归批，按节流决定何时吐出一批。
     *
     * 所有读写都在同一把锁内（吐批走 trySend，永不阻塞，不会与探针死锁）；
     * 一次扫描只保留一份行表——不再「原始行 + 分类行」两份并存。
     */
    private class ScanSession(
        private val signal: ColumnSignal,
        private val total: Int,
        private val intervalNanos: Long,
        private val nanoTime: () -> Long,
        private val send: (ScanEvent) -> Unit
    ) {
        private val lock = Any()
        private val rows = ArrayList<HealthRow>()
        private val pending = ArrayList<HealthRow>()
        private var escalated = false
        private var done = 0
        private var dirty = false
        private var lastEmitNanos = Long.MIN_VALUE

        /** 判定矩阵里的「列是否可读」：校准可用，或已升级 */
        private val columnsReadable: Boolean
            get() = signal.calibration.isUsable || escalated

        /** 一行产物体检完成：分类入表，必要时吐批 */
        fun onProbed(raw: RawRow) = synchronized(lock) {
            done++
            val before = escalated
            if (raw.rowCoordsRaw != null) escalated = true
            rows.add(classify(raw))
            dirty = true
            if (!before && escalated && !signal.calibration.isUsable) {
                // 口径升级：此前所有行按新口径重算，整表替换（一次扫描最多一次）
                for (i in rows.indices) rows[i] = reclassify(rows[i])
                pending.clear()
                flushLocked(force = true, replaceAll = true)
            } else {
                pending.add(rows.last())
                flushLocked(force = false, replaceAll = false)
            }
        }

        /** 一行探完但没产出（非产物 / 读不动 / 异常）：只推进进度 */
        fun onSkipped() = synchronized(lock) {
            done++
            dirty = true
            flushLocked(force = false, replaceAll = false)
        }

        /** 终态：把剩余增量吐完，再给排序后的全量结果 */
        fun finish(): ScanOutcome = synchronized(lock) {
            flushLocked(force = true, replaceAll = false)
            ScanOutcome(signal.calibration, signal.detail, rows.sortedWith(ROW_ORDER))
        }

        private fun flushLocked(force: Boolean, replaceAll: Boolean) {
            if (!force) {
                if (!dirty) return
                // 首批发得越早越好（用户马上看到第一张）；之后按节流间隔走
                if (lastEmitNanos != Long.MIN_VALUE &&
                    nanoTime() - lastEmitNanos < intervalNanos) return
            }
            val added = if (pending.isEmpty()) emptyList() else pending.sortedWith(ROW_ORDER)
            val replaced = if (replaceAll) rows.sortedWith(ROW_ORDER) else null
            pending.clear()
            dirty = false
            lastEmitNanos = nanoTime()
            send(ScanEvent.Batch(
                calibration = signal.calibration,
                calibDetail = signal.detail,
                added = added,
                reclassified = replaced,
                done = done, total = total, found = rows.size))
        }

        // ── 判定矩阵（与一次性扫描同一口径）：escalate = 列名义不可读，但有行读到值 ──

        private fun classify(raw: RawRow): HealthRow = buildRow(
            raw.uri, raw.name, raw.dateTaken, raw.probe, raw.rowCoordsRaw,
            presenceOf(raw.rowCoordsRaw, raw.presenceViaSel))

        /** 口径升级后重算一行：行里留着全部原始信号，presence 按新口径重取 */
        private fun reclassify(row: HealthRow): HealthRow = buildRow(
            row.uri, row.name, row.dateTaken, row.probe, row.rowCoordsRaw,
            presenceOf(row.rowCoordsRaw, row.rowCoordsPresent))

        private fun presenceOf(
            rowCoordsRaw: Pair<Double, Double>?,
            presenceViaSel: Boolean?
        ): Boolean? = when (signal.calibration) {
            LocationHealth.ColumnCalibration.READABLE_VIA_SELECTION -> presenceViaSel
            LocationHealth.ColumnCalibration.READABLE -> rowCoordsRaw != null
            LocationHealth.ColumnCalibration.OPAQUE,
            LocationHealth.ColumnCalibration.FAILED ->
                if (columnsReadable) rowCoordsRaw != null else null
        }

        private fun buildRow(
            uri: Uri, name: String, dateTaken: Long,
            probe: LocationHealth.Probe,
            rowCoordsRaw: Pair<Double, Double>?,
            presence: Boolean?
        ): HealthRow {
            val fileUnreadable = probe.unreadable
            val fileHasExif = probe.exif != null
            val hasFallback = probe.xmp != null || probe.video != null
            val c = LocationHealth.classify(
                fileUnreadable, fileHasExif, hasFallback, columnsReadable, presence)
            return HealthRow(
                uri = uri, name = name, dateTaken = dateTaken,
                probe = probe,
                rowCoordsRaw = rowCoordsRaw,
                rowCoordsPresent = presence,
                classification = c,
                reason = LocationHealth.classificationReason(
                    c, fileHasExif, hasFallback, columnsReadable, presence))
        }
    }

    /** 只重建传入的记录（选中式修复）：逐张走 [LocationHealth.repairProduct]，
     * 已处理的记入 [processed]（续跑名单），空间不足即停。逐张明细进 [RebuildStats.records]。 */
    fun rebuildSelected(
        context: Context,
        rows: List<RepairTarget>,
        processed: MutableSet<String>,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
        freeSpaceBytes: () -> Long = { defaultFreeSpaceBytes() },
        minFreeBytes: Long = MIN_FREE_BYTES
    ): RebuildStats {
        var rebuilt = 0
        var failed = 0
        var noCoords = 0
        var paused = false
        val records = ArrayList<LocationHealth.ReportLine>()
        for ((index, row) in rows.withIndex()) {
            onProgress(index, rows.size)
            if (row.name in processed) continue
            if (freeSpaceBytes() < minFreeBytes) {
                paused = true
                break
            }
            val outcome = try {
                LocationHealth.repairProduct(context, row.uri)
            } catch (_: Exception) {
                LocationHealth.RepairOutcome(
                    LocationHealth.RepairResult.FAILED, "修复", false, null, "修复过程异常")
            }
            records.add(LocationHealth.ReportLine(
                name = row.name,
                verdict = when (outcome.result) {
                    LocationHealth.RepairResult.OK -> "修复成功"
                    LocationHealth.RepairResult.NO_COORDS -> "无坐标"
                    LocationHealth.RepairResult.FAILED -> "修复失败"
                },
                evidence = outcome.coords?.let {
                    "坐标=%.5f,%.5f".format(it.first, it.second)
                } ?: "未解析到坐标",
                repair = outcome.action + when {
                    outcome.error != null -> "（${outcome.error}）"
                    outcome.verified -> "（读回验证通过）"
                    else -> ""
                }
            ))
            when (outcome.result) {
                LocationHealth.RepairResult.OK -> {
                    rebuilt++
                    processed.add(row.name)
                }
                LocationHealth.RepairResult.NO_COORDS -> {
                    // 无坐标可恢复：不删记录，标记已处理避免反复重试
                    noCoords++
                    processed.add(row.name)
                }
                LocationHealth.RepairResult.FAILED -> failed++
            }
        }
        onProgress(rows.size, rows.size)
        return RebuildStats(
            scanned = rows.size,
            rebuilt = rebuilt,
            failed = failed,
            noCoords = noCoords,
            pausedForSpace = paused,
            remaining = rows.count { it.name !in processed },
            records = records
        )
    }

    /**
     * 全量重建（设置页入口）：扫描全部产物，对**有任何坐标来源**的逐张修复
     * （EXIF 缺的注入 + 行重建；EXIF 有的强制行重建——行坐标是否在位无法用
     * 查询证实，强制重建是确定性兜底）。
     */
    fun rebuildAll(
        context: Context,
        processed: MutableSet<String>,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
        freeSpaceBytes: () -> Long = { defaultFreeSpaceBytes() },
        minFreeBytes: Long = MIN_FREE_BYTES
    ): RebuildStats {
        val resolver = context.contentResolver
        val images = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

        data class Row(val uri: Uri, val name: String)
        val rows = ArrayList<Row>()
        try {
            resolver.query(
                images,
                arrayOf(MediaStore.MediaColumns._ID, MediaStore.MediaColumns.DISPLAY_NAME),
                "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? OR " +
                    "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? OR " +
                    "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?",
                arrayOf("DCIM/Camera", "DCIM/Camera/%", "Pictures/VLiveConvert%"),
                null
            )?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(1) ?: continue
                    rows.add(Row(ContentUris.withAppendedId(images, c.getLong(0)), name))
                }
            }
        } catch (_: Exception) {}

        var scanned = 0
        var rebuilt = 0
        var failed = 0
        var noCoords = 0
        var paused = false
        val records = ArrayList<LocationHealth.ReportLine>()
        val total = rows.size
        for ((index, row) in rows.withIndex()) {
            scanned++
            onProgress(index, total)
            if (row.name in processed) continue
            if (freeSpaceBytes() < minFreeBytes) {
                paused = true
                break
            }
            try {
                val header = readHeader(resolver, row.uri) ?: continue
                // 非应用产物（相机原始文件、用户其它照片）：标记已处理，后续批次跳过嗅探
                if (!containsBytes(header, APP_OUTPUT_MARKER)) {
                    processed.add(row.name)
                    continue
                }
                val outcome = LocationHealth.repairProduct(context, row.uri)
                records.add(LocationHealth.ReportLine(
                    name = row.name,
                    verdict = when (outcome.result) {
                        LocationHealth.RepairResult.OK -> "修复成功"
                        LocationHealth.RepairResult.NO_COORDS -> "无坐标"
                        LocationHealth.RepairResult.FAILED -> "修复失败"
                    },
                    evidence = outcome.coords?.let {
                        "坐标=%.5f,%.5f".format(it.first, it.second)
                    } ?: "未解析到坐标",
                    repair = outcome.action + when {
                        outcome.error != null -> "（${outcome.error}）"
                        outcome.verified -> "（读回验证通过）"
                        else -> ""
                    }
                ))
                when (outcome.result) {
                    LocationHealth.RepairResult.OK -> {
                        rebuilt++
                        processed.add(row.name)
                    }
                    LocationHealth.RepairResult.NO_COORDS -> {
                        noCoords++
                        processed.add(row.name)
                    }
                    LocationHealth.RepairResult.FAILED -> failed++
                }
            } catch (_: Exception) {
                failed++
            }
        }
        onProgress(total, total)
        val remaining = rows.count { it.name !in processed }
        return RebuildStats(scanned, rebuilt, failed, noCoords, paused, remaining, records)
    }

    enum class RecreateResult { OK, NO_COORDS, FAILED }

    /** 单张修复（兼容入口）：语义与 [LocationHealth.repairProduct] 一致 */
    fun recreateRow(context: Context, uri: Uri): RecreateResult =
        when (LocationHealth.repairProduct(context, uri).result) {
            LocationHealth.RepairResult.OK -> RecreateResult.OK
            LocationHealth.RepairResult.NO_COORDS -> RecreateResult.NO_COORDS
            LocationHealth.RepairResult.FAILED -> RecreateResult.FAILED
        }

    /**
     * 逐张体检：先读头部查 EXIF/XMP；都没有再全量读查嵌入视频段。
     * 读失败返回「无法判定」探针（绝不静默当「无坐标」——无坐标是结论，读不动是故障）。
     */
    private fun probeUri(
        resolver: android.content.ContentResolver,
        uri: Uri
    ): LocationHealth.Probe {
        val head = readHeader(resolver, uri, PROBE_HEAD_LIMIT) ?: return LocationHealth.Probe(
            null, null, null, unreadable = true)
        val quick = LocationHealth.probeHead(head)
        if (quick.best != null) return quick
        val bytes = try {
            resolver.openInputStream(uri)?.use { it.readBytes() }
        } catch (_: Exception) {
            null
        } ?: return quick.copy(unreadable = true)
        return LocationHealth.probeFull(bytes)
    }

    private fun defaultFreeSpaceBytes(): Long = try {
        // 拿不到空间信息（0/异常）时视作充足，避免环境差异把功能误停
        File("/storage/emulated/0").usableSpace.takeIf { it > 0 } ?: Long.MAX_VALUE
    } catch (_: Exception) {
        Long.MAX_VALUE
    }

    private fun readHeader(
        resolver: android.content.ContentResolver,
        uri: Uri,
        limit: Int = PROBE_HEAD_LIMIT
    ): ByteArray? {
        // 异常安全：行失效/文件缺失时 openInputStream 抛异常——返回 null 让上层
        // 把它归入 UNREADABLE（读取失败），而不是异常上抛被吞、该行凭空消失
        return try {
            resolver.openInputStream(uri)?.use { ins ->
                val buf = ByteArray(limit)
                var n = 0
                while (n < buf.size) {
                    val r = ins.read(buf, n, buf.size - n)
                    if (r < 0) break
                    n += r
                }
                if (n <= 0) null else if (n < buf.size) buf.copyOf(n) else buf
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun containsBytes(data: ByteArray, needle: ByteArray): Boolean {
        if (needle.isEmpty() || data.size < needle.size) return false
        outer@ for (i in 0..data.size - needle.size) {
            for (j in needle.indices) {
                if (data[i + j] != needle[j]) continue@outer
            }
            return true
        }
        return false
    }
}
