package com.vliveconvert.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.swipe
import androidx.compose.ui.graphics.Color
import com.vliveconvert.app.ui.GlassSlideToConfirm
import com.vliveconvert.app.ui.LiquidGlassSlider
import com.vliveconvert.app.ui.SweepBand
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
 * liquid-glass 四项移植效果的例图（供人工查看，非断言测试）：
 * ①滑动确认（空闲 / 滑到一半 / 完成对勾）②扫光转场（波带行至屏幕中部）
 * ③分段旅行透镜（设置页点「流畅」瞬间过胀）④按压抖动为动效，静态帧不体现。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h792dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiquidGlassEffectsScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun shot(name: String) {
        shadowOf(Looper.getMainLooper()).idle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File("build/ui-shots").apply { mkdirs() }
        File("build/ui-shots", "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Composable
    private fun Themed(content: @Composable () -> Unit) {
        VLiveConvertTheme(dynamicColor = false) {
            Box(Modifier.fillMaxSize().background(Color.White)) {
                content()
            }
        }
    }

    @Test
    fun captureSlideConfirmFrames() {
        compose.setContent {
            Themed {
                GlassSlideToConfirm(
                    instruction = "滑动清空",
                    pendingLabel = "处理中…",
                    successLabel = "已清空",
                    onConfirm = {}
                )
            }
        }
        compose.waitForIdle()
        shot("lg_slide_idle")

        // 滑到一半：手势中途截帧
        compose.onNodeWithTag("slide_confirm_track").performTouchInput {
            down(centerLeft)
            moveTo(center)
            shadowOf(Looper.getMainLooper()).idle()
            val view = compose.activity.window.decorView
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            File("build/ui-shots", "lg_slide_half.png").outputStream().use {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            up()
        }
        compose.waitForIdle()

        // 滑满 → 完成对勾
        compose.onNodeWithTag("slide_confirm_track").performTouchInput {
            swipe(start = centerLeft, end = centerRight)
        }
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        shot("lg_slide_success")
    }

    @Test
    fun captureSweepBandMidway() {
        compose.setContent {
            Themed {
                SweepBand(run = 1, upward = false)
            }
        }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(275) // 波带行至屏幕中部
        compose.waitForIdle()
        shot("lg_sweep_mid")
    }

    @Test
    fun captureSliderWobble() {
        compose.setContent {
            Themed {
                LiquidGlassSlider(
                    title = "转换并发",
                    value = 3f,
                    valueRange = 1f..8f,
                    steps = 6,
                    valueLabel = "并发 3 张",
                    hapticStep = true,
                    onValueChange = {}
                )
            }
        }
        compose.waitForIdle()
        shot("lg_slider_idle")

        // 按下 → 双轴抖动中途帧（X 已快落定、Y 还在路上 = 液滴晃动感）
        compose.onRoot().performTouchInput {
            down(Offset(540f, 78f))
            shadowOf(Looper.getMainLooper()).idle()
            compose.mainClock.advanceTimeBy(90)
            shadowOf(Looper.getMainLooper()).idle()
            val view = compose.activity.window.decorView
            val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp))
            File("build/ui-shots", "lg_slider_pressed_90.png").outputStream().use {
                bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            compose.mainClock.advanceTimeBy(170)
            shadowOf(Looper.getMainLooper()).idle()
            val bmp2 = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bmp2))
            File("build/ui-shots", "lg_slider_pressed_260.png").outputStream().use {
                bmp2.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            up()
        }
        compose.waitForIdle()
    }

    @Test
    fun captureSegmentTravelLens() {
        compose.setContent {
            VLiveConvertTheme(dynamicColor = false) {
                com.vliveconvert.app.ui.SettingsScreen(
                    appName = "影中影",
                    versionName = "2.9.1-test11",
                    statusText = "",
                    outputRelPath = "DCIM/Camera",
                    moveToCamera = true,
                    deleteOriginal = false,
                    perf = com.vliveconvert.app.service.PerfPreset.Balanced.apply().copy(manual = true),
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
        // 手风琴改版后「玻璃效果」组默认收起：先点开分组标题
        compose.onNodeWithText("玻璃效果").performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
        // 点「流畅」：旅行透镜过胀 + 滑块位移的中途帧
        compose.onNodeWithText("流畅").performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(120)
        compose.waitForIdle()
        shot("lg_segment_travel")
    }
}
