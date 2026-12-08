package com.vliveconvert.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Density
import com.vliveconvert.app.picker.MediaItem
import com.vliveconvert.app.ui.ConvertItem
import com.vliveconvert.app.ui.LocalReduceMotion
import com.vliveconvert.app.ui.MainScreen
import com.vliveconvert.app.ui.theme.VLiveConvertTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w320dp-h640dp-xxhdpi")
class MainScreenPolishTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun item(id: Long, name: String, done: Boolean = false) = ConvertItem(
        item = MediaItem(
            id, "/sdcard/DCIM/Camera/$name", name, 1L,
            1_754_000_000_000L + id, 1_754_000_000L + id, 1024L * 1024 * 3
        ),
        status = if (done) "完成" else "待转换",
        done = done,
        outUri = if (done) "content://media/external/images/media/$id" else null
    )

    @Composable
    private fun TestMainScreen(
        items: List<ConvertItem>,
        onDetails: () -> Unit = {},
        onSettings: () -> Unit = {},
        locationMissing: Boolean = false,
        reconvertCount: Int = 0,
        pendingRestoreCount: Int = 0,
        recoveredQueueCount: Int = 0,
        converting: Boolean = false
    ) {
        val density = LocalDensity.current
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, 1.5f),
            LocalReduceMotion provides true
        ) {
            VLiveConvertTheme(dynamicColor = false) {
                MainScreen(
                    items = items,
                    appName = "影中影",
                    statusText = "",
                    isConverting = converting,
                    finishedBeat = false,
                    progress = 0.5f,
                    progressDetail = "正在转换",
                    pendingRestoreCount = pendingRestoreCount,
                    onRestoreOriginals = {},
                    locationMissing = locationMissing,
                    onGrantLocation = {},
                    reconvertCount = reconvertCount,
                    onReconvertLostGps = {},
                    recoveredQueueCount = recoveredQueueCount,
                    onReconvertItem = {},
                    outputRelPath = "DCIM/Camera",
                    moveToCamera = true,
                    deleteOriginal = false,
                    onOpenSettings = onSettings,
                    onShowStatusDetail = onDetails,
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

    @Test
    fun longCameraFilenameStaysCompleteAtLargeFontScale() {
        val longName = "IMG_20250801_153402.jpg"
        compose.setContent {
            TestMainScreen(
                items = listOf(
                    item(1, longName),
                    item(2, "IMG_20250801_113045.jpg", done = true)
                )
            )
        }
        compose.waitForIdle()

        compose.onNodeWithText(longName).assertExists()
        compose.onNodeWithContentDescription("分享实况照片").assertExists()
        assertTrue(
            compose.onAllNodesWithContentDescription("移除")
                .fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun photoRowCombinesClassicInfoWithMetadataChipsAndKeepsTopAlignment() {
        compose.setContent {
            TestMainScreen(
                items = listOf(
                    item(1, "IMG_20250801_153402.jpg"),
                    item(2, "IMG_20250801_113045.jpg", done = true)
                )
            )
        }
        compose.waitForIdle()

        assertTrue(
            compose.onAllNodesWithTag("rowStatusChip", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        assertTrue(
            compose.onAllNodesWithTag("rowFormatChip", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        assertTrue(
            compose.onAllNodesWithTag("rowLocationChip", useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        )
        assertTrue(compose.onAllNodesWithText("JPG").fetchSemanticsNodes().isNotEmpty())

        val thumb = compose.onAllNodesWithTag("rowThumbnail", useUnmergedTree = true)
            .fetchSemanticsNodes().first().boundsInRoot
        val filename = compose.onAllNodesWithTag("rowFilename", useUnmergedTree = true)
            .fetchSemanticsNodes().first().boundsInRoot
        assertEquals(
            "thumbnail top=${thumb.top}, filename top=${filename.top}",
            thumb.top,
            filename.top,
            1f
        )
    }

    @Test
    fun longFailureStatusRemainsReadableOutsideChip() {
        val longStatus = "失败：内存不足（文件过大），请减少单批数量后重试"
        val failed = ConvertItem(
            item = MediaItem(
                1L, "/sdcard/DCIM/Camera/IMG_1.jpg", "IMG_1.jpg", 1L,
                1_754_000_000_000L, 1_754_000_000L, 1024L * 1024 * 3
            ),
            status = longStatus,
            failed = true
        )
        compose.setContent {
            TestMainScreen(items = listOf(failed))
        }
        compose.waitForIdle()

        compose.onNodeWithText("失败").assertExists()
        compose.onNodeWithText(longStatus).assertExists()
    }

    @Test
    fun capsuleOpensDetailsWhileDockSettingsOpensSettings() {
        var details = false
        var settings = false
        compose.setContent {
            TestMainScreen(
                items = listOf(item(1, "IMG_1.jpg")),
                onDetails = { details = true },
                onSettings = { settings = true }
            )
        }
        compose.waitForIdle()

        compose.onNodeWithTag("dockSummaryDetails").performClick()
        assertTrue(details)
        assertFalse(settings)

        compose.onNodeWithContentDescription("设置").performClick()
        assertTrue(settings)
    }

    @Test
    fun capsulePercentAndChevronShareVisualCenter() {
        compose.setContent {
            TestMainScreen(
                items = listOf(
                    item(1, "IMG_1.jpg"),
                    item(2, "IMG_2.jpg", done = true)
                )
            )
        }
        compose.waitForIdle()

        compose.onNodeWithText("已处理 1/2 张").assertExists()
        val percent = compose.onNodeWithTag("dockSummaryPercent", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val chevron = compose.onNodeWithTag("dockSummaryChevron", useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        assertEquals(
            "percent center=${percent.center.y}, chevron center=${chevron.center.y}",
            percent.center.y,
            chevron.center.y,
            1f
        )
    }

    @Test
    fun extraNoticesCollapseIntoOneOverflowRow() {
        compose.setContent {
            TestMainScreen(
                items = listOf(item(1, "IMG_1.jpg")),
                locationMissing = true,
                reconvertCount = 2,
                pendingRestoreCount = 3,
                recoveredQueueCount = 1
            )
        }
        compose.waitForIdle()

        // 透镜引导提示计入：4 条业务提醒 + 1 条引导 = 5，可见 2 + 「还有 3 项提醒」
        compose.onNodeWithText("还有 3 项提醒").assertExists()
        compose.onNodeWithText("查看").assertExists()
    }
}
