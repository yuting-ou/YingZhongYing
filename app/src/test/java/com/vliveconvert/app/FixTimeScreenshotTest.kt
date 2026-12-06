package com.vliveconvert.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import com.vliveconvert.app.picker.AlbumInfo
import com.vliveconvert.app.picker.MediaItem
import com.vliveconvert.app.picker.MediaRepo
import com.vliveconvert.app.picker.SingleLiveScanner
import com.vliveconvert.app.ui.FixTimeScreen
import com.vliveconvert.app.ui.LocalReduceMotion
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 修复时间页：列表 / 网格双视图、偏好记忆与真机同宽验收截图。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h792dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FixTimeScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<VliveApp>()
    private val prefs get() = app.getSharedPreferences("vliveconvert", 0)

    @Before
    fun clearViewPreference() {
        prefs.edit().remove("fix_time_view_mode").commit()
    }

    private fun fixture(): Pair<SingleLiveScanner, List<MediaItem>> {
        val bucket = 1L
        val dir = File("build/ui-shots/fixtime-dual-src").apply { mkdirs() }
        fun item(id: Long, name: String, mtime: Long): MediaItem {
            val file = File(dir, name).apply { writeBytes(ByteArray(32)) }
            file.setLastModified(mtime)
            return MediaItem(id, file.absolutePath, name, bucket, 0L, mtime / 1000, 32L)
        }
        val items = listOf(
            item(11, "IMG_20260831_134432.jpg", 1_754_000_000_000L),
            item(12, "IMG_20260831_140512.jpg", 1_754_100_000_000L),
            item(13, "IMG_20260831_150200.jpg", 1_754_200_000_000L),
            item(14, "IMG_20260831_161500.jpg", 1_754_300_000_000L)
        )
        val scanner = SingleLiveScanner(MediaRepo(app.contentResolver))
        scanner.stateOf(bucket).apply {
            results.addAll(items)
            total = items.size
            doneCount.set(items.size)
            completed = true
        }
        return scanner to items
    }

    private fun render(
        scanner: SingleLiveScanner,
        items: List<MediaItem>,
        dark: Boolean = false,
        fontScale: Float = 1f
    ) {
        compose.setContent {
            VLiveConvertTheme(darkTheme = dark, dynamicColor = false) {
                CompositionLocalProvider(
                    LocalReduceMotion provides true,
                    LocalDensity provides Density(density = 3f, fontScale = fontScale)
                ) {
                    FixTimeScreen(
                        albums = listOf(AlbumInfo(1L, "Camera", items.size, items.first().id, 0L)),
                        scanner = scanner,
                        scannerScope = CoroutineScope(Dispatchers.Unconfined),
                        isFixing = false,
                        progress = 0f,
                        statusText = "",
                        selectionReset = 0,
                        onBack = {},
                        onFix = {}
                    )
                }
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
    fun layoutAB_defaultsToListAndToggleKeepsSelection() {
        val (scanner, items) = fixture()
        render(scanner, items)
        compose.waitForIdle()

        compose.onNodeWithTag("fixTimeList").assertExists()
        compose.onNodeWithTag("fixTimeGrid").assertDoesNotExist()
        val rowThumb = compose.onAllNodesWithTag("fixTimeRowThumbnail", useUnmergedTree = true)[0]
            .fetchSemanticsNode().boundsInRoot
        val rowText = compose.onAllNodesWithTag("fixTimeRowText", useUnmergedTree = true)[0]
            .fetchSemanticsNode().boundsInRoot
        assertEquals("row thumbnail and text should share a center line",
            (rowThumb.top + rowThumb.bottom) / 2f, (rowText.top + rowText.bottom) / 2f, 1f)

        compose.onAllNodesWithTag("fixTimeListRow", useUnmergedTree = true)[0].performClick()
        compose.onNodeWithContentDescription("切换为网格").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("fixTimeGrid").assertExists()
        compose.onNodeWithTag("fixTimeList").assertDoesNotExist()
        assertEquals("grid", prefs.getString("fix_time_view_mode", null))

        compose.onNodeWithContentDescription("切换为列表").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("fixTimeList").performScrollToIndex(4)
        compose.waitForIdle()
        val lastRow = compose.onAllNodesWithTag("fixTimeListRow", useUnmergedTree = true)[3]
            .fetchSemanticsNode().boundsInRoot
        val bottomBar = compose.onNodeWithTag("fixTimeBottomBar", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertTrue("last row should be scrollable above the floating action bar",
            lastRow.bottom <= bottomBar.top)
    }

    @Test
    fun remembersGridPreferenceWhenScreenIsRecreated() {
        prefs.edit().putString("fix_time_view_mode", "grid").commit()
        val (scanner, items) = fixture()
        render(scanner, items)
        compose.waitForIdle()
        compose.onNodeWithTag("fixTimeGrid").assertExists()
        compose.onNodeWithTag("fixTimeList").assertDoesNotExist()
    }

    @Test
    fun shotFixTimeListLight() {
        val (scanner, items) = fixture()
        render(scanner, items)
        compose.onNodeWithText("全选").performClick()
        compose.waitForIdle()
        shot("fixtime_list_light")
    }

    @Test
    fun shotFixTimeListDark() {
        val (scanner, items) = fixture()
        render(scanner, items, dark = true)
        compose.onNodeWithText("全选").performClick()
        compose.waitForIdle()
        shot("fixtime_list_dark")
    }

    @Test
    fun shotFixTimeGridLight() {
        val (scanner, items) = fixture()
        render(scanner, items)
        compose.onNodeWithContentDescription("切换为网格").performClick()
        compose.onNodeWithText("全选").performClick()
        compose.waitForIdle()
        shot("fixtime_grid_light")
    }

    @Test
    fun shotFixTimeListLargeFont() {
        val (scanner, items) = fixture()
        render(scanner, items, fontScale = 1.5f)
        compose.onNodeWithTag("fixTimeList").performScrollToIndex(4)
        compose.waitForIdle()
        shot("fixtime_list_largefont")
    }
}
