package com.vliveconvert.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.vliveconvert.app.service.PerfPreset
import com.vliveconvert.app.ui.SettingsScreen
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h1500dp-xxhdpi")
class SettingsPolishTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun performanceAndGlassAreSeparateCardsWithClearHeadings() {
        compose.setContent {
            VLiveConvertTheme(dynamicColor = false) {
                SettingsScreen(
                    appName = "影中影",
                    versionName = "2.9.1",
                    statusText = "",
                    outputRelPath = "DCIM/Camera",
                    moveToCamera = true,
                    deleteOriginal = false,
                    perf = PerfPreset.Balanced.apply().copy(manual = true),
                    perfAutoDetail = "当前：并发 2 路 · 内存预算约 230 MB",
                    deviceInfo = "本机 8 核 · 应用堆约 512 MB",
                    onPerfChange = {},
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

        compose.onNodeWithText("转换性能").assertExists()
        compose.onNodeWithText("玻璃效果").assertExists()
        compose.onNodeWithTag("settings_performance_card").assertExists()
        // 玻璃效果组默认收起：点开分组标题后才出现卡片
        compose.onNodeWithTag("settings_glass_card").assertDoesNotExist()
        compose.onNodeWithText("玻璃效果").performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
        compose.onNodeWithTag("settings_glass_card").assertExists()
    }
}
