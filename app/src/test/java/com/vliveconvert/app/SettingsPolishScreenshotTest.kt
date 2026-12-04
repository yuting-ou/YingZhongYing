package com.vliveconvert.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.vliveconvert.app.service.PerfPreset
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h1500dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SettingsPolishScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun shotSettingsDarkWithSeparatePerformanceAndGlassCards() {
        compose.setContent {
            VLiveConvertTheme(darkTheme = true, dynamicColor = false) {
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
        shadowOf(Looper.getMainLooper()).idle()
        val view = compose.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/ui-shots").apply { mkdirs() }
        File(dir, "ui_polish_settings_dark.png").outputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
