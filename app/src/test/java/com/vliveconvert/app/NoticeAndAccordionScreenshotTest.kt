package com.vliveconvert.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.vliveconvert.app.picker.MediaItem
import com.vliveconvert.app.ui.ConvertItem
import com.vliveconvert.app.ui.LocalReduceMotion
import com.vliveconvert.app.ui.MainScreen
import com.vliveconvert.app.ui.SettingsScreen
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * v3.1.0 UI 优化轮的目视验收图：主界面提示卡的折叠/展开两态，与设置页
 * 「一段一卡」展开后的工具组、动作反馈行。只出图不断言——这几处都出过
 * 「单测全绿、画面是坏的」（开关顶到卡边、反馈行被连带撤掉），图得有人看。
 *
 * 产物：app/build/ui-shots/v31_*.png
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h792dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NoticeAndAccordionScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun shot(name: String) {
        shadowOf(Looper.getMainLooper()).idle()
        val view = compose.activity.window.decorView
        val w = if (view.width > 0) view.width else 1080
        val h = if (view.height > 0) view.height else 2280
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/ui-shots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun item(id: Long, name: String) = MediaItem(
        id = id,
        path = "/storage/emulated/0/DCIM/Camera/$name",
        name = name,
        bucketId = 1L,
        dateTaken = 1_754_000_000_000L + id,
        dateModified = 1_754_000_000L + id,
        size = 1024L * 1024L * 3L
    )

    /** 三条业务提醒同现（没位置权限 + 丢位置 + 可恢复原图），透镜引导未看过 */
    @Composable
    private fun MainWithNotices(statusText: String) {
        // 减少动效：展开/收起直切，出图不依赖动画时钟
        CompositionLocalProvider(LocalReduceMotion provides true) {
            VLiveConvertTheme(dynamicColor = false) {
                MainScreen(
                    items = listOf(
                        ConvertItem(item = item(1, "IMG_20250801_153402.jpg"), status = "待转换")
                    ),
                    appName = "影中影",
                    statusText = statusText,
                    isConverting = false,
                    finishedBeat = false,
                    progress = 0f,
                    progressDetail = "",
                    pendingRestoreCount = 2,
                    onRestoreOriginals = {},
                    locationMissing = true,
                    onGrantLocation = {},
                    reconvertCount = 1,
                    onReconvertLostGps = {},
                    onReconvertItem = {},
                    outputRelPath = "DCIM/Camera",
                    moveToCamera = true,
                    deleteOriginal = true,
                    onOpenSettings = {},
                    onShowStatusDetail = {},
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

    @Composable
    private fun SettingsWith(statusText: String, dark: Boolean) {
        CompositionLocalProvider(LocalReduceMotion provides true) {
            VLiveConvertTheme(darkTheme = dark, dynamicColor = false) {
                SettingsScreen(
                    appName = "影中影",
                    versionName = "3.1.0-test3",
                    statusText = statusText,
                    outputRelPath = "Pictures/VLiveConvert",
                    moveToCamera = true,
                    deleteOriginal = false,
                    crashLogCount = 2,
                    batchLogCount = 5,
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
                    onOpenBatchLog = {},
                    dynamicColor = false,
                    onToggleDynamicColor = {},
                    onOpenAbout = {}
                )
            }
        }
    }

    @Test
    fun shotNoticesCollapsedWithLensHintPinned() {
        compose.activity.getSharedPreferences("vliveconvert", 0).edit().clear().commit()
        compose.setContent { MainWithNotices(statusText = "已添加 1 张，共 1 张待转换") }
        compose.waitForIdle()
        shot("v31_main_notices_collapsed")
    }

    @Test
    fun shotNoticesExpanded() {
        compose.activity.getSharedPreferences("vliveconvert", 0).edit().clear().commit()
        compose.setContent { MainWithNotices(statusText = "") }
        compose.waitForIdle()
        compose.onNodeWithText("展开").performClick()
        compose.waitForIdle()
        shot("v31_main_notices_expanded")
    }

    @Test
    fun shotSettingsWithActionFeedback() {
        compose.setContent {
            SettingsWith(statusText = "移动完成：3 个文件已移到 DCIM/Camera", dark = false)
        }
        compose.waitForIdle()
        shot("v31_settings_feedback")
    }

    /** 工具与记录两组展开：去壳后的工具磁贴 + 缩进分隔线（浅色） */
    @Test
    fun shotSettingsToolsAndLogsExpanded() {
        compose.setContent { SettingsWith(statusText = "", dark = false) }
        compose.waitForIdle()
        expandGroup("工具")
        expandGroup("记录与诊断")
        // 把两组滚进视口：记录组的第二行在页面最底部
        compose.onNodeWithText("清空崩溃日志").performScrollTo()
        compose.waitForIdle()
        shot("v31_settings_tools_light")
    }

    @Test
    fun shotSettingsToolsExpandedDark() {
        compose.setContent {
            SettingsWith(statusText = "已清空 2 份崩溃日志", dark = true)
        }
        compose.waitForIdle()
        expandGroup("工具")
        compose.onNodeWithText("移动输出到相册").performScrollTo()
        compose.waitForIdle()
        shot("v31_settings_tools_dark")
    }

    private fun expandGroup(title: String) {
        compose.onNodeWithText(title).performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
    }
}
