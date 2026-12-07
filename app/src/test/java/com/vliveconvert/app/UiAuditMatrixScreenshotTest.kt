package com.vliveconvert.app

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.vliveconvert.app.picker.AlbumInfo
import com.vliveconvert.app.picker.MediaItem
import com.vliveconvert.app.picker.MediaRepo
import com.vliveconvert.app.picker.PickerScanner
import com.vliveconvert.app.picker.PickerScreen
import com.vliveconvert.app.ui.ConvertItem
import com.vliveconvert.app.ui.MainScreen
import com.vliveconvert.app.ui.SettingsScreen
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * 3.0 审计（发现 6）补齐的截图矩阵：
 * - 全页 320dp（主界面 + 设置）：小屏 + 大字号下不裁切
 * - 选择器深色：玻璃层在暗色下的可读性
 * - fontScale 2.0 主界面：超大字号下状态胶囊与行布局
 * - worst-case：长文件名 + 320dp
 *
 * 仅供人工目视验收（无断言），产物在 build/ui-shots/ui-audit-3.0/。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h792dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UiAuditMatrixScreenshotTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun shot(name: String) {
        shadowOf(Looper.getMainLooper()).idle()
        val view = compose.activity.window.decorView
        val w = if (view.width > 0) view.width else 1080
        val h = if (view.height > 0) view.height else 2280
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bmp))
        val dir = File("build/ui-shots/ui-audit-3.0").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun mediaItem(id: Long, name: String) = MediaItem(
        id = id,
        path = "/storage/emulated/0/DCIM/Camera/$name",
        name = name,
        bucketId = 1L,
        dateTaken = 1_754_000_000_000L + id,
        dateModified = 1_754_000_000L + id,
        size = 1024L * 1024 * 3
    )

    /** worst-case 长文件名（人像实况后缀 + 长状态文本）。 */
    private val worstCaseItems = listOf(
        ConvertItem(item = mediaItem(1, "IMG_20260831_134432.jpg"), status = "待转换"),
        ConvertItem(
            item = mediaItem(2, "IMG_20250801_153402_(人像模式_夜景)_HDR.jpg"),
            status = "转换中… 42%"
        ),
        ConvertItem(
            item = mediaItem(3, "IMG_20250712_091530_(超广角_微距)_夜景人像.jpg"),
            status = "完成：已导出到 DCIM/Camera", done = true
        ),
        ConvertItem(
            item = mediaItem(4, "IMG_20250711_220045.jpg"),
            status = "完成：已导出到 DCIM/Camera · 位置未保住（源无 GPS）",
            done = true, lostGps = true,
            outUri = "content://media/external/images/media/9"
        ),
        ConvertItem(
            item = mediaItem(5, "IMG_20250710_184200.jpg"),
            status = "失败：内存不足（文件过大），请减少单批数量后重试", failed = true
        )
    )

    @Suppress("LongParameterList")
    private fun mainScreen(
        items: List<ConvertItem>,
        dark: Boolean = false,
        fontScale: Float = 1f
    ) {
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density = 3f, fontScale = fontScale)) {
                VLiveConvertTheme(darkTheme = dark, dynamicColor = false) {
                    MainScreen(
                        items = items,
                        appName = "影中影",
                        statusText = "转换完成：成功 2 个，失败 1 个（输出目录：DCIM/Camera）",
                        isConverting = false,
                        finishedBeat = false,
                        progress = 1f,
                        progressDetail = "已处理 5/5",
                        pendingRestoreCount = 2,
                        onRestoreOriginals = {},
                        locationMissing = true,
                        onGrantLocation = {},
                        reconvertCount = 1,
                        onReconvertLostGps = {},
                        onReconvertItem = {},
                        outputRelPath = "Pictures/VLiveConvert",
                        moveToCamera = true,
                        deleteOriginal = true,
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
    }

    // ---------- 全页 320dp ----------

    /** 小屏 + 大字号：主界面长文件名不裁切、操作不越界。 */
    @Test
    @Config(qualifiers = "w320dp-h640dp-xxhdpi")
    fun shot320_mainWorstCase() {
        mainScreen(items = worstCaseItems, fontScale = 1.5f)
        shot("320_main_worstcase")
    }

    /** 小屏：设置页两张分组卡在 320dp 下不溢出。 */
    @Test
    @Config(qualifiers = "w320dp-h640dp-xxhdpi")
    fun shot320_settings() {
        compose.setContent {
            VLiveConvertTheme(darkTheme = false, dynamicColor = false) {
                SettingsScreen(
                    appName = "影中影",
                    versionName = "2.9.1-test8",
                    outputRelPath = "Pictures/VLiveConvert",
                    moveToCamera = true,
                    deleteOriginal = true,
                    crashLogCount = 2,
                    isBusy = false,
                    onBack = {},
                    onEditOutputPath = {},
                    onToggleMoveToCamera = {},
                    onToggleDeleteOriginal = {},
                    onRepairLocationDisplay = {},
                    onOpenFixTime = {},
                    onOpenBrokenRepair = {},
                    onMoveOutputsToCamera = {},
                    onExportCrashLogs = {},
                    onClearCrashLogs = {},
                    dynamicColor = false,
                    onToggleDynamicColor = {},
                    onOpenAbout = {}
                )
            }
        }
        shot("320_settings")
    }

    // ---------- 选择器深色 ----------

    /** 选择器深色：玻璃在暗色主题下的可读性（既有浅色截图的对照）。 */
    @Test
    fun shotPickerDark() {
        val bucket = 7L
        val scanner = PickerScanner(MediaRepo(compose.activity.contentResolver))
        val state = scanner.stateOf(bucket)
        val items = (1L..12L).map { id ->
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
            VLiveConvertTheme(darkTheme = true, dynamicColor = false) {
                PickerScreen(
                    albums = listOf(AlbumInfo(bucket, "Camera", items.size, items.first().id, 0L)),
                    scanner = scanner,
                    scannerScope = CoroutineScope(Dispatchers.Unconfined),
                    onBack = {},
                    onConfirm = {}
                )
            }
        }
        shot("picker_dark")
    }

    // ---------- fontScale 2.0 ----------

    /** 超大字号：状态胶囊与行布局不重叠。 */
    @Test
    fun shotFontScale2_main() {
        mainScreen(
            items = listOf(
                ConvertItem(item = mediaItem(1, "IMG_20260831_134432.jpg"), status = "待转换"),
                ConvertItem(item = mediaItem(2, "IMG_20260831_140512.jpg"), status = "转换中… 42%"),
                ConvertItem(
                    item = mediaItem(3, "IMG_20260831_141030.jpg"),
                    status = "完成：已导出到 DCIM/Camera", done = true
                )
            ),
            fontScale = 2f
        )
        shot("fontscale2_main")
    }
}
