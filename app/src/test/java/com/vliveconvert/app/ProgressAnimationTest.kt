package com.vliveconvert.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import com.vliveconvert.app.picker.MediaItem
import com.vliveconvert.app.ui.ConvertItem
import com.vliveconvert.app.ui.LocalReduceMotion
import com.vliveconvert.app.ui.MainScreen
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 开始转换后的进度必须连续插值，不能按服务端离散项直接跳百分比。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h792dp-xxhdpi")
class ProgressAnimationTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun item(id: Long, done: Boolean = false) = ConvertItem(
        item = MediaItem(
            id, "/sdcard/DCIM/Camera/IMG_$id.jpg", "IMG_$id.jpg", 1L,
            1_754_000_000_000L + id, 1_754_000_000L + id, 1024L
        ),
        status = if (done) "完成" else "待转换",
        done = done
    )

    @Composable
    private fun TestScreen(
        items: List<ConvertItem>,
        converting: Boolean,
        finishedBeat: Boolean,
        progress: Float,
        reduceMotion: Boolean = false
    ) {
        CompositionLocalProvider(LocalReduceMotion provides reduceMotion) {
            VLiveConvertTheme(dynamicColor = false) {
                MainScreen(
                    items = items,
                    appName = "影中影",
                    statusText = "",
                    isConverting = converting,
                    finishedBeat = finishedBeat,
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

    private fun percentText(): String = compose.onNodeWithTag(
        "dockSummaryPercent", useUnmergedTree = true
    ).fetchSemanticsNode().config[SemanticsProperties.Text].single().text

    @Test
    fun discreteProgressUpdateInterpolatesInsteadOfJumping() {
        val progress = mutableStateOf(0f)
        compose.setContent {
            TestScreen(
                items = listOf(item(1), item(2), item(3)),
                converting = true,
                finishedBeat = false,
                progress = progress.value
            )
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false

        compose.runOnIdle { progress.value = 0.34f }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(250)

        val early = percentText().removeSuffix("%").toInt()
        assertTrue("进度更新后必须先出现中间百分比，实际=$early%", early in 1..33)

        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertEquals("34%", percentText())
    }

    @Test
    fun completionAnimatesTo100InsteadOfSnapping() {
        val progress = mutableStateOf(0.6f)
        val converting = mutableStateOf(true)
        val finishedBeat = mutableStateOf(false)
        val items = mutableStateOf(listOf(item(1), item(2), item(3)))
        compose.setContent {
            TestScreen(
                items = items.value,
                converting = converting.value,
                finishedBeat = finishedBeat.value,
                progress = progress.value
            )
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false

        compose.runOnIdle {
            progress.value = 1f
            converting.value = false
            finishedBeat.value = true
            items.value = listOf(item(1, true), item(2, true), item(3, true))
        }
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(250)

        val early = percentText().removeSuffix("%").toInt()
        assertTrue("完成时也不能从 60% 直接跳到 100%，实际=$early%", early in 61..99)

        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        assertEquals("100%", percentText())
    }

    @Test
    fun reduceMotionKeepsProgressUpdatesInstant() {
        val progress = mutableStateOf(0f)
        compose.setContent {
            TestScreen(
                items = listOf(item(1), item(2), item(3)),
                converting = true,
                finishedBeat = false,
                progress = progress.value,
                reduceMotion = true
            )
        }
        compose.waitForIdle()

        compose.runOnIdle { progress.value = 0.34f }
        compose.waitForIdle()
        assertEquals("34%", percentText())
    }
}
