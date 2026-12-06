package com.vliveconvert.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.vliveconvert.app.picker.MediaItem
import com.vliveconvert.app.ui.ConvertItem
import com.vliveconvert.app.ui.LocalReduceMotion
import com.vliveconvert.app.ui.MainScreen
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 开始转换进度动效的真实渲染帧，用于人工检查数字与图形是否连续。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h792dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ProgressAnimationScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun item(id: Long) = ConvertItem(
        item = MediaItem(
            id, "/sdcard/DCIM/Camera/IMG_$id.jpg", "IMG_$id.jpg", 1L,
            1_754_000_000_000L + id, 1_754_000_000L + id, 1024L
        )
    )

    @Composable
    private fun TestScreen(progress: Float) {
        CompositionLocalProvider(LocalReduceMotion provides false) {
            VLiveConvertTheme(dynamicColor = false) {
                MainScreen(
                    items = listOf(item(1), item(2), item(3)),
                    appName = "影中影",
                    statusText = "",
                    isConverting = true,
                    finishedBeat = false,
                    progress = progress,
                    progressDetail = "正在转换",
                    pendingRestoreCount = 0,
                    onRestoreOriginals = {},
                    locationMissing = false,
                    onGrantLocation = {},
                    reconvertCount = 0,
                    onReconvertLostGps = {},
                    onReconvertItem = {},
                    outputRelPath = "Pictures/VLiveConvert",
                    moveToCamera = true,
                    deleteOriginal = false,
                    onOpenSettings = {},
                    onShowStatusDetail = {},
                    onCancelConvert = {},
                    onAddMore = {},
                    onStartConvert = {},
                    onClearAll = {},
                    onRemove = {}
                )
            }
        }
    }

    private fun shot(name: String) {
        shadowOf(Looper.getMainLooper()).idle()
        val view = compose.activity.window.decorView
        val width = if (view.width > 0) view.width else 1080
        val height = if (view.height > 0) view.height else 2376
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        File("build/ui-shots").apply { mkdirs() }
        File("build/ui-shots", "$name.png").outputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    fun captureProgressInterpolationFrames() {
        val progress = mutableStateOf(0f)
        compose.setContent { TestScreen(progress.value) }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false

        compose.runOnIdle { progress.value = 0.34f }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        shot("progress_anim_000")

        compose.mainClock.advanceTimeBy(150)
        shot("progress_anim_150")
        compose.mainClock.advanceTimeBy(150)
        shot("progress_anim_300")
        compose.mainClock.advanceTimeBy(300)
        shot("progress_anim_600")
    }
}
