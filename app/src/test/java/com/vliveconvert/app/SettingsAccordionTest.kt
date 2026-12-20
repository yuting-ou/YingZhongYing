package com.vliveconvert.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.vliveconvert.app.service.PerfSettings
import com.vliveconvert.app.ui.SettingsScreen
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 设置页手风琴分组：默认展开策略、点击展开/收起、性能组跟手动挡走与触控热区。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h1600dp-xxhdpi")
class SettingsAccordionTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun render(perf: PerfSettings = PerfSettings(manual = false)) {
        compose.setContent {
            VLiveConvertTheme(dynamicColor = false) {
                SettingsScreen(
                    appName = "影中影",
                    versionName = "test",
                    outputRelPath = "Pictures/VLiveConvert",
                    moveToCamera = true,
                    deleteOriginal = false,
                    perf = perf,
                    perfAutoDetail = "",
                    deviceInfo = "",
                    crashLogCount = 0,
                    isBusy = false,
                    onBack = {},
                    onEditOutputPath = {},
                    onToggleMoveToCamera = {},
                    onToggleDeleteOriginal = {},
                    onOpenFixTime = {},
                    onOpenBrokenRepair = {},
                    onRepairLocationDisplay = {},
                    onMoveOutputsToCamera = {},
                    onExportCrashLogs = {},
                    onClearCrashLogs = {},
                    dynamicColor = false,
                    onToggleDynamicColor = {},
                    onOpenAbout = {}
                )
            }
        }
        compose.waitForIdle()
    }

    private fun tapHeader(tag: String) {
        compose.onNodeWithTag("settings_acc_$tag").performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
    }

    @Test
    fun defaultState_expandsFrequentGroups_andCollapsesLowFrequencyOnes() {
        render()
        // 四组常用：默认展开，卡片内容在树上
        listOf("输出", "转换后处理", "外观", "关于").forEach { header ->
            compose.onNodeWithText(header).assertExists()
        }
        compose.onNodeWithText("输出目录").assertExists()
        compose.onNodeWithText("删除原图").assertExists()
        compose.onNodeWithText("跟随系统取色").assertExists()
        compose.onNodeWithText("关于与开源许可").assertExists()

        // 三组低频 + 自动挡的性能组：默认收起，内容不参与组合（不是变透明）
        listOf(
            "转换性能" to "手动调节性能",
            "玻璃效果" to "玻璃画质",
            "工具" to "修复文件时间",
            "记录与诊断" to "转换与修复记录（0）"
        ).forEach { (header, content) ->
            compose.onNodeWithText(header).assertExists()
            compose.onNodeWithText(content).assertDoesNotExist()
        }
    }

    @Test
    fun tappingHeader_expandsAndCollapsesItsGroup() {
        render()
        compose.onNodeWithText("修复文件时间").assertDoesNotExist()
        compose.onNodeWithText("修复破损实况").assertDoesNotExist()

        tapHeader("tools")
        compose.onNodeWithText("修复文件时间").assertExists()
        compose.onNodeWithText("修复破损实况").assertExists()
        compose.onNodeWithText("移动输出到相册").assertExists()

        tapHeader("tools")
        compose.onNodeWithText("修复文件时间").assertDoesNotExist()
        compose.onNodeWithText("修复破损实况").assertDoesNotExist()
    }

    @Test
    fun glassGroup_startsCollapsed_andExpandsOnTap() {
        render()
        compose.onNodeWithText("玻璃画质").assertDoesNotExist()
        tapHeader("glass")
        compose.onNodeWithText("玻璃画质").assertExists()
        compose.onNodeWithText("滚动时降低玻璃成本").assertExists()
    }

    @Test
    fun perfGroup_autoMode_collapsedByDefault() {
        render(PerfSettings(manual = false))
        compose.onNodeWithText("手动调节性能").assertDoesNotExist()
    }

    @Test
    fun perfGroup_manualMode_expandedByDefault() {
        render(PerfSettings(manual = true))
        compose.onNodeWithText("手动调节性能").assertExists()
        compose.onNodeWithText("转换并发").assertExists()
    }

    @Test
    fun headerTouchTarget_isAtLeast48dp() {
        render()
        compose.onNodeWithTag("settings_acc_tools").assertHeightIsAtLeast(48.dp)
        compose.onNodeWithTag("settings_acc_glass").assertHeightIsAtLeast(48.dp)
    }
}
