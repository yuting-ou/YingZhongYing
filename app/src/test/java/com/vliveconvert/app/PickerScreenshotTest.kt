package com.vliveconvert.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.vliveconvert.app.picker.AlbumInfo
import com.vliveconvert.app.picker.MediaItem
import com.vliveconvert.app.picker.MediaRepo
import com.vliveconvert.app.picker.PickerScanner
import com.vliveconvert.app.picker.PickerScreen
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** 选择器玻璃化后的真机同宽截图（无断言，供人工验收） */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h792dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PickerScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun layoutA_searchFiltersAndToolsStackInOrder() {
        val bucket = 7L
        val scanner = PickerScanner(MediaRepo(compose.activity.contentResolver))
        val state = scanner.stateOf(bucket)
        val items = (1L..24L).map { id ->
            MediaItem(
                id = id, path = "/storage/emulated/0/DCIM/Camera/IMG_$id.jpg",
                name = "IMG_$id.jpg", bucketId = bucket,
                dateTaken = 1_754_000_000_000L + id * 60_000L,
                dateModified = 1_754_000_000L + id, size = 1024L
            )
        }
        state.results.addAll(items)
        state.total = items.size
        state.doneCount.set(items.size)
        state.completed = true
        compose.setContent {
            VLiveConvertTheme(dynamicColor = false) {
                PickerScreen(
                    albums = listOf(AlbumInfo(bucket, "Camera", items.size, items.first().id, 0L)),
                    scanner = scanner,
                    scannerScope = CoroutineScope(Dispatchers.Unconfined),
                    onBack = {},
                    onConfirm = {}
                )
            }
        }
        compose.waitForIdle()

        val search = compose.onNodeWithTag("pickerSearchField", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val filters = compose.onNodeWithTag("pickerFilterRow", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val tools = compose.onNodeWithTag("pickerToolRow", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val bar = compose.onNodeWithTag("pickerBottomBar", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val add = compose.onNodeWithTag("pickerAddButton", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertTrue("search should precede filters", search.bottom <= filters.top)
        assertTrue("filters should precede tools", filters.bottom <= tools.top)
        val endInset = 16f * compose.activity.resources.displayMetrics.density
        assertEquals("add button should align with bottom bar content", bar.right - endInset, add.right, 1f)
    }

    @Test
    fun shotPickerSelected() {
        val bucket = 7L
        val scanner = PickerScanner(MediaRepo(compose.activity.contentResolver))
        val state = scanner.stateOf(bucket)
        val items = (1L..24L).map { id ->
            MediaItem(
                id = id, path = "/storage/emulated/0/DCIM/Camera/IMG_$id.jpg",
                name = "IMG_$id.jpg", bucketId = bucket,
                dateTaken = 1_754_000_000_000L + id * 60_000L,
                dateModified = 1_754_000_000L + id, size = 1024L
            )
        }
        state.results.addAll(items)
        state.total = items.size
        state.doneCount.set(items.size)
        state.completed = true

        compose.setContent {
            VLiveConvertTheme(dynamicColor = false) {
                PickerScreen(
                    albums = listOf(AlbumInfo(bucket, "Camera", items.size, items.first().id, 0L)),
                    scanner = scanner,
                    scannerScope = CoroutineScope(Dispatchers.Unconfined),
                    onBack = {},
                    onConfirm = {}
                )
            }
        }
        compose.onNodeWithText("全选").performClick()
        compose.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        val view = compose.activity.window.decorView
        val w = if (view.width > 0) view.width else 1080
        val h = if (view.height > 0) view.height else 2376
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/ui-shots").apply { mkdirs() }
        File(dir, "picker_glass.png").outputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    /**
     * 相册面板展开态：验「当前相册」标记与相册名的视觉关系。
     *
     * 此前那张 picker_glass 渲的是顶部筛选 chip 行（当前相册/全部相册/不限日期），
     * **相册面板根本没打开** → 面板里的「当前相册」标记一直没有任何图覆盖，
     * 换成 26dp 实心圆徽章后是否压过相册名也无从判断。这张专门补上。
     */
    @Test
    fun shotPickerAlbumSheet() {
        val bucket = 7L
        val scanner = PickerScanner(MediaRepo(compose.activity.contentResolver))
        val state = scanner.stateOf(bucket)
        val items = (1L..24L).map { id ->
            MediaItem(
                id = id, path = "/storage/emulated/0/DCIM/Camera/IMG_$id.jpg",
                name = "IMG_$id.jpg", bucketId = bucket,
                dateTaken = 1_754_000_000_000L + id * 60_000L,
                dateModified = 1_754_000_000L + id, size = 1024L
            )
        }
        state.results.addAll(items)
        state.total = items.size
        state.doneCount.set(items.size)
        state.completed = true

        compose.setContent {
            VLiveConvertTheme(dynamicColor = false) {
                PickerScreen(
                    // 首个相册即 currentBucketId → 该行带「当前相册」标记
                    albums = listOf(
                        AlbumInfo(bucket, "Camera", items.size, items.first().id, 0L),
                        AlbumInfo(9L, "Screenshots", 18, 31L, 0L),
                        AlbumInfo(11L, "WeChat", 7, 44L, 0L)
                    ),
                    scanner = scanner,
                    scannerScope = CoroutineScope(Dispatchers.Unconfined),
                    showAlbumSheet = true,
                    onBack = {},
                    onConfirm = {}
                )
            }
        }
        compose.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        val view = compose.activity.window.decorView
        val w = if (view.width > 0) view.width else 1080
        val h = if (view.height > 0) view.height else 2376
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/ui-shots").apply { mkdirs() }
        File(dir, "picker_album_sheet.png").outputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    /**
     * 大图预览页（点缩略图进入）：验顶栏内留白收窄到 16dp 后，
     * **长文件名不会被提前截断**。
     *
     * 此前这一页没有任何截图产物，顶栏从 12dp 改成 16dp（与选择器同款顶栏一致）
     * 只由单测保证——而单测断言的是短名「IMG_1.jpg」，证明不了长名的表现。
     * 这里用真实的相机长文件名来验。
     */
    @Test
    fun shotPickerOriginalViewer() {
        val bucket = 7L
        val scanner = PickerScanner(MediaRepo(compose.activity.contentResolver))
        val state = scanner.stateOf(bucket)
        val longName = "IMG_20260831_134432.jpg"
        // 每项文件名必须两两不同：放大镜热区的 contentDescription 带文件名，
        // 重名会让 onNodeWithContentDescription 命中多个节点
        val names = listOf(longName, "IMG_20260901_090512.jpg", "IMG_20260901_101533.jpg")
        val items = names.mapIndexed { index, name ->
            val id = index + 1L
            MediaItem(
                id = id, path = "/storage/emulated/0/DCIM/Camera/$name",
                name = name, bucketId = bucket,
                dateTaken = 1_754_000_000_000L + id * 60_000L,
                dateModified = 1_754_000_000L + id, size = 1024L
            )
        }
        state.results.addAll(items)
        state.total = items.size
        state.doneCount.set(items.size)
        state.completed = true

        compose.setContent {
            VLiveConvertTheme(dynamicColor = false) {
                PickerScreen(
                    albums = listOf(AlbumInfo(bucket, "Camera", items.size, items.first().id, 0L)),
                    scanner = scanner,
                    scannerScope = CoroutineScope(Dispatchers.Unconfined),
                    onBack = {},
                    onConfirm = {}
                )
            }
        }
        compose.onNodeWithContentDescription("查看 $longName 原图").performClick()
        compose.waitForIdle()
        shadowOf(Looper.getMainLooper()).idle()
        val view = compose.activity.window.decorView
        val w = if (view.width > 0) view.width else 1080
        val h = if (view.height > 0) view.height else 2376
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/ui-shots").apply { mkdirs() }
        File(dir, "picker_original_viewer.png").outputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
