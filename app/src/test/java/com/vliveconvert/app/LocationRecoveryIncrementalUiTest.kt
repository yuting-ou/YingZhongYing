package com.vliveconvert.app

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.vliveconvert.app.convert.LocationDisplayRepair
import com.vliveconvert.app.convert.LocationHealth
import com.vliveconvert.app.ui.LocalReduceMotion
import com.vliveconvert.app.ui.LocationRecoveryScreen
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 「找回位置」页面的增量呈现验收：扫描还没结束，扫到的那张就已经出现在列表里。
 *
 * 用注入的事件源把吐批节奏钉死（第一批之后卡在门闩上），断言的是**用户看得到的**：
 * 分组头、进度行、已选计数、修复按钮的可用性，而不是内部状态。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h792dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LocationRecoveryIncrementalUiTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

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
        added: List<LocationDisplayRepair.HealthRow>,
        done: Int, total: Int,
        reclassified: List<LocationDisplayRepair.HealthRow>? = null
    ) = LocationDisplayRepair.ScanEvent.Batch(
        calibration = LocationHealth.ColumnCalibration.OPAQUE,
        calibDetail = "测试注入",
        added = added,
        reclassified = reclassified,
        done = done, total = total, found = added.size + (reclassified?.size ?: 0))

    private fun outcome(rows: List<LocationDisplayRepair.HealthRow>) =
        LocationDisplayRepair.ScanOutcome(
            LocationHealth.ColumnCalibration.OPAQUE, "测试注入",
            rows.sortedWith(LocationDisplayRepair.ROW_ORDER))

    private fun render(events: () -> kotlinx.coroutines.flow.Flow<LocationDisplayRepair.ScanEvent>) {
        compose.setContent {
            VLiveConvertTheme(darkTheme = false, dynamicColor = false) {
                CompositionLocalProvider(LocalReduceMotion provides true) {
                    LocationRecoveryScreen(
                        locationGranted = true,
                        onGrantLocation = {},
                        onBack = {},
                        scanEvents = events
                    )
                }
            }
        }
    }

    private fun hasText(text: String): Boolean =
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()

    private fun waitForText(text: String) {
        compose.waitUntil(10_000) { hasText(text) }
    }

    /** 边扫边出：扫描还卡在门闩上（没结束），第一张已经出现在「需修复」分组里 */
    @Test
    fun rowsAppearWhileScanIsStillRunning() {
        val gate = CompletableDeferred<Unit>()
        val first = row("IMG_1.jpg", 1, LocationHealth.Classification.REPAIR_NEEDED)
        val second = row("IMG_2.jpg", 2, LocationHealth.Classification.REPAIR_NEEDED)
        render {
            flow {
                emit(batch(listOf(first), done = 1, total = 2))
                gate.await() // 扫描停在半路
                emit(batch(listOf(second), done = 2, total = 2))
                emit(LocationDisplayRepair.ScanEvent.Finished(outcome(listOf(first, second))))
            }
        }

        waitForText("需修复（1）")
        assertTrue("扫描中应显示进度行", hasText("体检中 1/2"))
        assertTrue("扫描中已选计数应实时", hasText("已选 1 张"))
        assertTrue("加载骨架不该挡住已扫到的结果",
            compose.onAllNodesWithText("正在逐张体检").fetchSemanticsNodes().isEmpty())

        // 结果还不全时点修复：不能弹确认（否则会拿半份结果去重建）
        compose.onNodeWithTag("locationRepairButton").performClick()
        assertTrue("扫描中不应弹修复确认", !hasText("修复所选（1）"))

        gate.complete(Unit)
        waitForText("需修复（2）")
        assertTrue("扫完应选中全部需修复", hasText("已选 2 张"))
        assertTrue("扫完不再显示体检中", !hasText("体检中 2/2"))
    }

    /**
     * 事件来自后台线程（真实扫描的探针就是这样）：界面仍必须更新。
     * 守护「状态写恒在主线程」——收集跑在组合作用域的 unconfined 上下文里时，
     * 恢复会落在发送方线程上，主线程帧推进看不到这次失效（曾表现为验收截图偶发超时）。
     */
    @Test
    fun eventsFromBackgroundThreadStillReachTheUi() {
        val first = row("IMG_1.jpg", 1, LocationHealth.Classification.REPAIR_NEEDED)
        render {
            channelFlow {
                launch(Dispatchers.IO) {
                    send(batch(listOf(first), done = 1, total = 1))
                    send(LocationDisplayRepair.ScanEvent.Finished(outcome(listOf(first))))
                }
            }
        }

        waitForText("需修复（1）")
        assertTrue("后台线程来的事件也要落到界面上", hasText("已选 1 张"))
    }

    /**
     * 增量插入不能把列表顶走：先出「无位置」，再出排在它上面的「需修复」时，
     * 列表必须钉在顶部——LazyGrid 会锚住「原先的首项」，插到它上面的新分段头
     * 会被顶出视口（用户看不到新出的分组，扫完列表停在半腰）。
     */
    @Test
    fun rowsInsertedAboveKeepTheListPinnedToTop() {
        val noLocation = row("IMG_1.jpg", 1, LocationHealth.Classification.NO_LOCATION)
        val repair = row("IMG_2.jpg", 2, LocationHealth.Classification.REPAIR_NEEDED)
        val gate = CompletableDeferred<Unit>()
        render {
            flow {
                emit(batch(listOf(noLocation), done = 1, total = 2))
                gate.await() // 让「无位置」先渲染出来，锚住首项
                emit(batch(listOf(repair), done = 2, total = 2))
                emit(LocationDisplayRepair.ScanEvent.Finished(outcome(listOf(noLocation, repair))))
            }
        }

        waitForText("无位置（1）")
        gate.complete(Unit)
        waitForText("已选 1 张")

        val ranges = compose.onAllNodes(hasScrollAction(), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .mapNotNull { it.config[SemanticsProperties.VerticalScrollAxisRange] }
        assertTrue("应能读到列表滚动位置", ranges.isNotEmpty())
        val scrollValue: Float = ranges.first().value()
        assertEquals("增量插入不该把列表顶走", 0.0, scrollValue.toDouble(), 0.5)
        assertTrue("插到上面的分段头必须出现在视口里", hasText("需修复（1）"))
    }

    /** 口径升级：已经出过的「待确认」被整表替换成「需修复」，并自动入列 */
    @Test
    fun reclassifiedBatchReplacesRowsAlreadyShown() {
        val gate = CompletableDeferred<Unit>()
        val wasUnknown = row("IMG_1.jpg", 1, LocationHealth.Classification.UNKNOWN)
        val nowRepair = wasUnknown.copy(
            classification = LocationHealth.Classification.REPAIR_NEEDED,
            rowCoordsPresent = false,
            reason = "口径升级后重算")
        render {
            flow {
                emit(batch(listOf(wasUnknown), done = 1, total = 1))
                gate.await() // 升级前先让界面把「待确认」渲染出来
                emit(batch(emptyList(), done = 1, total = 1, reclassified = listOf(nowRepair)))
                emit(LocationDisplayRepair.ScanEvent.Finished(outcome(listOf(nowRepair))))
            }
        }

        waitForText("待确认（1）")
        gate.complete(Unit)
        waitForText("需修复（1）")
        assertTrue("升级后不应再留着待确认分组", !hasText("待确认（1）"))
        assertTrue("升级成需修复的行应自动入列", hasText("已选 1 张"))
    }
}
