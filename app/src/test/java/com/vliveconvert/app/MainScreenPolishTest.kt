package com.vliveconvert.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.vliveconvert.app.picker.MediaItem
import com.vliveconvert.app.ui.ConvertItem
import com.vliveconvert.app.ui.LocalReduceMotion
import com.vliveconvert.app.ui.MainScreen
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
class MainScreenPolishTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun item(id: Long, name: String, done: Boolean = false) = ConvertItem(
        item = MediaItem(
            id, "/sdcard/DCIM/Camera/$name", name, 1L,
            1_754_000_000_000L + id, 1_754_000_000L + id, 1024L * 1024 * 3
        ),
        status = if (done) "完成" else "待转换",
        done = done,
        outUri = if (done) "content://media/external/images/media/$id" else null
    )

    @Composable
    private fun TestMainScreen(
        items: List<ConvertItem>,
        onDetails: () -> Unit = {},
        onSettings: () -> Unit = {},
        locationMissing: Boolean = false,
        reconvertCount: Int = 0,
        pendingRestoreCount: Int = 0,
        recoveredQueueCount: Int = 0,
        converting: Boolean = false,
        statusText: String = "",
        outputRelPath: String = "DCIM/Camera",
        moveToCamera: Boolean = true
    ) {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, 1.5f),
            LocalReduceMotion provides true
        ) {
            VLiveConvertTheme(dynamicColor = false) {
                MainScreen(
                    items = items,
                    appName = "影中影",
                    statusText = statusText,
                    isConverting = converting,
                    finishedBeat = false,
                    progress = 0.5f,
                    progressDetail = "正在转换",
                    pendingRestoreCount = pendingRestoreCount,
                    onRestoreOriginals = {},
                    locationMissing = locationMissing,
                    onGrantLocation = {},
                    reconvertCount = reconvertCount,
                    onReconvertLostGps = {},
                    recoveredQueueCount = recoveredQueueCount,
                    onReconvertItem = {},
                    outputRelPath = outputRelPath,
                    moveToCamera = moveToCamera,
                    deleteOriginal = false,
                    onOpenSettings = onSettings,
                    onShowStatusDetail = onDetails,
                    onCancelConvert = {},
                    onAddMore = {},
                    onStartConvert = {},
                    onClearAll = {},
                    onShareItem = {},
                    onRemove = {}
                )
            }
        }
    }

    @Test
    fun longCameraFilenameStaysCompleteAtLargeFontScale() {
        val longName = "IMG_20250801_153402.jpg"
        compose.setContent {
            TestMainScreen(
                items = listOf(
                    item(1, longName),
                    item(2, "IMG_20250801_113045.jpg", done = true)
                )
            )
        }
        compose.waitForIdle()

        compose.onNodeWithText(longName).assertExists()
        compose.onNodeWithContentDescription("分享实况照片").assertExists()
        assertTrue(
            compose.onAllNodesWithContentDescription("移除")
                .fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun photoRowCombinesStatusChipsAndKeepsTopAlignment() {
        compose.setContent {
            TestMainScreen(
                items = listOf(
                    item(1, "IMG_20250801_153402.jpg"),
                    item(2, "IMG_20250801_113045.jpg", done = true)
                )
            )
        }
        compose.waitForIdle()

        assertTrue(
            compose.onAllNodesWithTag("rowStatusChip", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        assertTrue(
            compose.onAllNodesWithTag("rowLocationChip", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        // JPG 格式芯片撤下（v3.1.0 列表行降噪）：恒显零信息
        compose.onAllNodesWithText("JPG").assertCountEquals(0)

        val thumb = compose.onAllNodesWithTag("rowThumbnail", useUnmergedTree = true)
            .fetchSemanticsNodes().first().boundsInRoot
        val filename = compose.onAllNodesWithTag("rowFilename", useUnmergedTree = true)
            .fetchSemanticsNodes().first().boundsInRoot
        assertEquals(
            "thumbnail top=${thumb.top}, filename top=${filename.top}",
            thumb.top,
            filename.top,
            1f
        )
    }

    @Test
    fun longFailureStatusRemainsReadableOutsideChip() {
        val longStatus = "失败：内存不足（文件过大），请减少单批数量后重试"
        val failed = ConvertItem(
            item = MediaItem(
                1L, "/sdcard/DCIM/Camera/IMG_1.jpg", "IMG_1.jpg", 1L,
                1_754_000_000_000L, 1_754_000_000L, 1024L * 1024 * 3
            ),
            status = longStatus,
            failed = true
        )
        compose.setContent {
            TestMainScreen(items = listOf(failed))
        }
        compose.waitForIdle()

        compose.onNodeWithText("失败").assertExists()
        compose.onNodeWithText(longStatus).assertExists()
    }

    @Test
    fun capsuleOpensDetailsWhileDockSettingsOpensSettings() {
        var details = false
        var settings = false
        compose.setContent {
            TestMainScreen(
                items = listOf(item(1, "IMG_1.jpg")),
                onDetails = { details = true },
                onSettings = { settings = true }
            )
        }
        compose.waitForIdle()

        compose.onNodeWithTag("dockSummaryDetails").performClick()
        assertTrue(details)
        assertFalse(settings)

        compose.onNodeWithContentDescription("设置").performClick()
        assertTrue(settings)
    }

    @Test
    fun capsulePercentAndChevronShareVisualCenter() {
        compose.setContent {
            TestMainScreen(
                items = listOf(
                    item(1, "IMG_1.jpg"),
                    item(2, "IMG_2.jpg", done = true)
                )
            )
        }
        compose.waitForIdle()

        compose.onNodeWithText("已处理 1/2 张").assertExists()
        val percent = compose.onNodeWithTag("dockSummaryPercent", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val chevron = compose.onNodeWithTag("dockSummaryChevron", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertEquals(
            "percent center=${percent.center.y}, chevron center=${chevron.center.y}",
            percent.center.y,
            chevron.center.y,
            1f
        )
    }

    @Test
    fun idleCapsuleShowsOutputHintInsteadOfProgress() {
        // 空闲（无完成项、未转换）：圆点 + 「已选 N 张」+ 输出目录提示；无进度图形与百分比
        compose.setContent {
            TestMainScreen(items = listOf(item(1, "IMG_1.jpg")))
        }
        compose.waitForIdle()

        compose.onNodeWithTag("dockSummaryOutput", useUnmergedTree = true)
            .assertTextContains("DCIM/Camera", substring = true)
        // 「已选 1 张」恰好两处：列表头 + 胶囊 headline（空闲态的同一句双表达是设计使然）
        compose.onAllNodesWithText("已选 1 张").assertCountEquals(2)
        compose.onAllNodesWithTag("dockSummaryPercent", useUnmergedTree = true)
            .assertCountEquals(0)
        compose.onAllNodesWithTag("dockSummaryProgress", useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun finishedCapsuleKeepsProgressAndDropsOutputHint() {
        // 完成态回归进度形态：已处理 + 百分比在位，目录提示退场
        compose.setContent {
            TestMainScreen(
                items = listOf(
                    item(1, "IMG_1.jpg"),
                    item(2, "IMG_2.jpg", done = true)
                )
            )
        }
        compose.waitForIdle()
        compose.onNodeWithText("已处理 1/2 张").assertExists()
        compose.onNodeWithTag("dockSummaryPercent", useUnmergedTree = true).assertExists()
        compose.onAllNodesWithTag("dockSummaryOutput", useUnmergedTree = true)
            .assertCountEquals(0)
    }

    @Test
    fun listHeaderKeepsCountOnlyDuringConversion() {
        // 「转换中 ·」前缀去重：转换状态由胶囊表达，列表头只报数量
        compose.setContent {
            TestMainScreen(
                items = listOf(item(1, "IMG_1.jpg"), item(2, "IMG_2.jpg")),
                converting = true
            )
        }
        compose.waitForIdle()

        compose.onNodeWithText("已选 2 张").assertExists()
        compose.onNodeWithText("转换中 · 共 2 张").assertDoesNotExist()
    }

    @Test
    fun extraNoticesCollapseIntoOneOverflowRow() {
        compose.setContent {
            TestMainScreen(
                items = listOf(item(1, "IMG_1.jpg")),
                locationMissing = true,
                reconvertCount = 2,
                pendingRestoreCount = 3,
                recoveredQueueCount = 1
            )
        }
        compose.waitForIdle()

        // 透镜引导钉住一个可见位：4 条业务提醒 + 1 条引导 = 5，可见（首条业务 + 引导）+「还有 3 项提醒」
        compose.onNodeWithText("还有 3 项提醒").assertExists()
        compose.onNodeWithText("明白").assertExists()
        // 折叠行的动作是「展开」而不是「详情」：详情弹窗里没有这些提醒的动作
        compose.onNodeWithText("展开").assertExists()
        compose.onNodeWithText("详情").assertDoesNotExist()
    }

    @Test
    fun hiddenNoticesExpandInlineSoEveryActionStaysReachable() {
        // 「恢复原图」「重新转换」只在这张卡里有入口。test2 的「还有 N 项 · 查看」点进的是
        // 只有一行状态文字的弹窗——折叠顺序又让有时限的「恢复原图」最先被折进去，等于摸不到
        var details = false
        compose.activity.getSharedPreferences("vliveconvert", 0).edit().clear().commit()
        compose.setContent {
            TestMainScreen(
                items = listOf(item(1, "IMG_1.jpg")),
                onDetails = { details = true },
                locationMissing = true,
                reconvertCount = 2,
                pendingRestoreCount = 3,
                recoveredQueueCount = 1
            )
        }
        compose.waitForIdle()
        listOf("去授权", "重新转换", "恢复").forEach {
            compose.onAllNodesWithText(it).assertCountEquals(0)
        }

        compose.onNodeWithText("展开").performClick()
        compose.waitForIdle()
        // 每条恰好一次：展开区只放「被折叠的」那几条，钉住的行不能跟着再画一遍
        listOf("去授权", "重新转换", "恢复").forEach {
            compose.onAllNodesWithText(it).assertCountEquals(1)
        }
        compose.onNodeWithText("已展开全部提醒").assertExists()
        compose.onNodeWithText("还有 3 项提醒").assertDoesNotExist()
        assertFalse("展开不该弹状态详情——那个弹窗里没有这些动作", details)

        compose.onNodeWithText("收起").performClick()
        compose.waitForIdle()
        listOf("去授权", "重新转换", "恢复").forEach {
            compose.onAllNodesWithText(it).assertCountEquals(0)
        }
        compose.onNodeWithText("还有 3 项提醒").assertExists()
    }

    @Test
    fun lensHintPinsAVisibleSlotUntilDismissed() {
        // 钉住：3 条业务提醒 + 未看引导 → 可见 = 去授权 + 明白，其余 2 条沉入
        compose.activity.getSharedPreferences("vliveconvert", 0).edit().clear().commit()
        compose.setContent {
            TestMainScreen(
                items = listOf(item(1, "IMG_1.jpg")),
                locationMissing = true,
                reconvertCount = 2,
                pendingRestoreCount = 1
            )
        }
        compose.waitForIdle()
        compose.onNodeWithText("按住底栏试试液态透镜——拖动它选择操作").assertExists()
        compose.onNodeWithText("还有 2 项提醒").assertExists()

        // 点掉引导：业务提醒补位，引导从卡里消失并持久化（下次进程不再出现）
        compose.onNodeWithText("明白").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("按住底栏试试液态透镜——拖动它选择操作").assertDoesNotExist()
        compose.onNodeWithText("还有 1 项提醒").assertExists()
        assertTrue(
            compose.activity.getSharedPreferences("vliveconvert", 0)
                .getBoolean("dock_lens_hint", false)
        )
    }

    @Test
    fun statusOnlyCardHasNoDanglingDivider() {
        // 引导已看过 + 没有业务提醒 + 有状态文字 = 卡里只有状态摘要一行（转换完成后的常态）。
        // 这时卡顶不能留一条上面什么都没有的发丝线——落码时状态行写死了「前面有线」。
        compose.activity.getSharedPreferences("vliveconvert", 0).edit()
            .putBoolean("dock_lens_hint", true).commit()
        compose.setContent {
            TestMainScreen(
                items = listOf(item(1, "IMG_1.jpg")),
                statusText = "已添加 1 张，共 1 张待转换"
            )
        }
        compose.waitForIdle()

        compose.onNodeWithText("已添加 1 张，共 1 张待转换").assertExists()
        compose.onAllNodesWithTag("cardDivider", useUnmergedTree = true).assertCountEquals(0)
    }

    @Test
    fun noticeRowsKeepOneDividerBetweenEachPair() {
        // 两条业务提醒 + 状态行（引导已看过）：行与行之间各一条线，不多不少
        compose.activity.getSharedPreferences("vliveconvert", 0).edit()
            .putBoolean("dock_lens_hint", true).commit()
        compose.setContent {
            TestMainScreen(
                items = listOf(item(1, "IMG_1.jpg")),
                locationMissing = true,
                reconvertCount = 2,
                statusText = "已添加 1 张，共 1 张待转换"
            )
        }
        compose.waitForIdle()

        compose.onAllNodesWithTag("cardDivider", useUnmergedTree = true).assertCountEquals(2)
    }

    @Test
    fun idleCapsuleHintPointsAtCameraDirWhenMoveToCameraIsOn() {
        // 开了「移到相机相册」（默认配置）产物最终落在 DCIM/Camera，
        // 胶囊提示不能报自定义输出目录——那会把用户引到没有产物的目录里找
        compose.setContent {
            TestMainScreen(
                items = listOf(item(1, "IMG_1.jpg")),
                outputRelPath = "Pictures/VLiveConvert",
                moveToCamera = true
            )
        }
        compose.waitForIdle()

        compose.onNodeWithTag("dockSummaryOutput", useUnmergedTree = true)
            .assertTextContains("DCIM/Camera", substring = true)
        compose.onAllNodesWithText("Pictures/VLiveConvert", substring = true).assertCountEquals(0)
    }

    @Test
    fun idleCapsuleHintShowsCustomDirWhenMoveToCameraIsOff() {
        // 关掉「移到相机相册」才轮到自定义输出目录
        compose.setContent {
            TestMainScreen(
                items = listOf(item(1, "IMG_1.jpg")),
                outputRelPath = "Pictures/VLiveConvert",
                moveToCamera = false
            )
        }
        compose.waitForIdle()

        compose.onNodeWithTag("dockSummaryOutput", useUnmergedTree = true)
            .assertTextContains("Pictures/VLiveConvert", substring = true)
    }
}
