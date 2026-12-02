package com.vliveconvert.app

import androidx.test.core.app.ApplicationProvider
import com.vliveconvert.app.convert.LocationDisplayRepair
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * 修复目标落盘传递（v2.9.1 性能批次）：服务启动参数只带键，目标走 JSONL 文件，
 * 逐行解析、损坏行跳过（崩溃残留最多丢最后一条）。数千 URI 不再挤 Binder 事务。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LocationRepairTargetsTest {

    private val context get() = ApplicationProvider.getApplicationContext<VliveApp>()
    private val targetsFile: File get() = File(context.filesDir, "location_repair_targets.json")

    @Before
    fun cleanSlate() = LocationDisplayRepair.clearRepairTargets(context)

    @Test
    fun saveAndLoadRoundTrip() {
        val rows = listOf(
            LocationDisplayRepair.RepairTarget(
                uri = android.net.Uri.parse("content://media/external/images/media/11"),
                name = "IMG_1.jpg"
            ),
            LocationDisplayRepair.RepairTarget(
                uri = android.net.Uri.parse("content://media/external/images/media/12"),
                name = "IMG_2(1).jpg"
            )
        )
        val key = LocationDisplayRepair.saveRepairTargets(context, rows)

        assertEquals("location_repair_targets.json", key)
        val loaded = LocationDisplayRepair.loadRepairTargets(context, key)
        assertEquals(2, loaded.size)
        assertEquals("IMG_1.jpg", loaded[0].name)
        assertEquals("content://media/external/images/media/12", loaded[1].uri.toString())
    }

    @Test
    fun blankKeyYieldsEmpty() {
        assertTrue(LocationDisplayRepair.loadRepairTargets(context, "").isEmpty())
        assertTrue(LocationDisplayRepair.loadRepairTargets(context, "missing.json").isEmpty())
    }

    @Test
    fun corruptLinesAreSkippedNotFatal() {
        targetsFile.writeText(
            "{\"uri\":\"content://media/1\",\"name\":\"IMG_1.jpg\"}\n" +
                "{ broken json\n" +
                "{\"uri\":\"content://media/2\",\"name\":\"IMG_2.jpg\"}\n"
        )
        val loaded = LocationDisplayRepair.loadRepairTargets(context, "location_repair_targets.json")
        assertEquals(2, loaded.size)
        assertEquals("IMG_2.jpg", loaded[1].name)
    }

    @Test
    fun clearRemovesFile() {
        LocationDisplayRepair.saveRepairTargets(
            context,
            listOf(LocationDisplayRepair.RepairTarget(
                uri = android.net.Uri.parse("content://media/1"), name = "IMG_1.jpg"))
        )
        LocationDisplayRepair.clearRepairTargets(context)
        assertTrue(LocationDisplayRepair.loadRepairTargets(context, "location_repair_targets.json").isEmpty())
    }
}
