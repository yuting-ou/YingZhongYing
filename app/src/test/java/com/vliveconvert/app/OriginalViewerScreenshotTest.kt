package com.vliveconvert.app

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.os.Looper
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.vliveconvert.app.picker.MediaItem
import com.vliveconvert.app.picker.OriginalViewer
import com.vliveconvert.app.ui.GlassOutlineButton
import com.vliveconvert.app.ui.GlossyButton
import com.vliveconvert.app.ui.LocalReduceMotion
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 大图查看器：沉浸顶栏、紧凑底栏与真实图片验收截图。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h792dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class OriginalViewerScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val app get() = ApplicationProvider.getApplicationContext<VliveApp>()

    private fun fixture(count: Int = 3): List<MediaItem> {
        val resolver = app.contentResolver
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        return (1..count).map { index ->
            val name = "IMG_20260831_13443${index + 1}.jpg"
            val bitmap = Bitmap.createBitmap(720, 960, Bitmap.Config.ARGB_8888).apply {
                eraseColor(if (index % 2 == 0) 0xFF5967C8.toInt() else 0xFFD98C6A.toInt())
                Canvas(this).apply {
                    drawColor(if (index % 2 == 0) 0xFF5967C8.toInt() else 0xFFD98C6A.toInt())
                    drawCircle(width * 0.5f, height * 0.42f, width * 0.24f,
                        android.graphics.Paint().apply { color = 0xFFF4E7D3.toInt() })
                }
            }
            val uri = resolver.insert(collection, ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, name)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, "DCIM/Camera")
                put(MediaStore.MediaColumns.DATE_TAKEN, 1_754_000_000_000L + index)
            })!!
            resolver.openOutputStream(uri, "w")?.use {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 92, it)
            }
            val id = android.content.ContentUris.parseId(uri)
            MediaItem(id, "/storage/emulated/0/DCIM/Camera/$name", name, 1L,
                1_754_000_000_000L + index, 1_754_000_000L + index, bitmap.byteCount.toLong())
        }
    }

    private fun render(
        items: List<MediaItem>,
        fontScale: Float = 1f,
        onClose: () -> Unit = {},
        onToggleSelected: ((MediaItem) -> Unit)? = null,
        selectedIds: Set<Long> = emptySet(),
        bottomActions: (@Composable (MediaItem) -> Unit)? = null
    ) {
        compose.setContent {
            VLiveConvertTheme(darkTheme = true, dynamicColor = false) {
                CompositionLocalProvider(
                    LocalReduceMotion provides true,
                    LocalDensity provides Density(density = 3f, fontScale = fontScale)
                ) {
                    Box(Modifier.fillMaxSize().background(Color.Black)) {
                        OriginalViewer(
                            items = items,
                            initialIndex = 0,
                            selectedIds = selectedIds,
                            onToggleSelected = onToggleSelected,
                            onClose = onClose,
                            bottomActions = bottomActions
                        )
                    }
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
    fun layoutA_immersiveBarsStayInsideSafeAreaAndActionsAlign() {
        val items = fixture()
        var closed = false
        var toggled: MediaItem? = null
        render(items = items, onClose = { closed = true }, onToggleSelected = { toggled = it })
        compose.waitForIdle()

        val top = compose.onNodeWithTag("viewerTopBar", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val bottom = compose.onNodeWithTag("viewerBottomBar", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val close = compose.onNodeWithContentDescription("关闭预览", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val select = compose.onNodeWithTag("viewerSelectionButton", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val root = compose.onNodeWithTag("viewerRoot", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot

        assertTrue("top bar should sit above bottom bar", top.bottom <= bottom.top)
        assertTrue("close action must keep a 48dp touch target",
            close.height >= 48f * compose.activity.resources.displayMetrics.density)
        assertTrue("selection action must keep a 48dp touch target",
            select.height >= 48f * compose.activity.resources.displayMetrics.density)
        assertEquals("selection button should align with bottom bar content",
            bottom.right - 10f * compose.activity.resources.displayMetrics.density, select.right, 1f)
        assertEquals("top and bottom bars should share the same horizontal inset",
            top.left - root.left, root.right - top.right, 1f)
        assertEquals("top and bottom bars should share the same horizontal inset",
            bottom.left - root.left, root.right - bottom.right, 1f)

        compose.onNodeWithText("1 / 3").assertExists()
        compose.onNodeWithTag("viewerSelectionButton").performClick()
        assertEquals(items.first(), toggled)
        compose.onNodeWithContentDescription("关闭预览").performClick()
        assertTrue(closed)
    }

    @Test
    fun shotViewerSelectionLight() {
        val items = fixture()
        render(items = items, onToggleSelected = {}, selectedIds = setOf(items.first().id))
        compose.waitForIdle()
        shot("viewer_selection")
    }

    @Test
    fun shotViewerQueueActions() {
        val items = fixture()
        render(items = items, bottomActions = {
            androidx.compose.foundation.layout.Row(
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
            ) {
                GlassOutlineButton(
                    text = "分享",
                    color = Color.White,
                    onClick = {},
                    modifier = Modifier.weight(1f).testTag("viewerShareButton")
                )
                GlossyButton(
                    text = "在相册打开",
                    onClick = {},
                    modifier = Modifier.weight(1f).testTag("viewerOpenButton")
                )
            }
        })
        compose.waitForIdle()
        shot("viewer_queue_actions")
    }

    @Test
    fun shotViewerLargeFont() {
        val items = fixture()
        render(items = items, fontScale = 1.5f, onToggleSelected = {})
        compose.waitForIdle()
        shot("viewer_largefont")
    }
}
