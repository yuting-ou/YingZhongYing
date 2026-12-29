package com.vliveconvert.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.click
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.vliveconvert.app.ui.SettingsScreen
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
@Config(sdk = [34], qualifiers = "w360dp-h2400dp-xxhdpi")
class SettingsCardLayoutTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private val deleteOriginal = mutableStateOf(false)
    private var deleteCalls = 0
    private var repairCalls = 0
    private var moveCalls = 0

    private fun render(
        fontScale: Float = 1f,
        busy: Boolean = false,
        path: String = "Pictures/VLiveConvert",
        status: String = ""
    ) {
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                VLiveConvertTheme(darkTheme = false, dynamicColor = false) {
                    SettingsScreen(
                        appName = "影中影", versionName = "", queueCount = 3,
                        statusText = status,
                        outputRelPath = path, moveToCamera = true,
                        deleteOriginal = deleteOriginal.value, crashLogCount = 0, isBusy = busy,
                        onBack = {}, onEditOutputPath = {}, onToggleMoveToCamera = {},
                        onToggleDeleteOriginal = { deleteCalls++; deleteOriginal.value = it },
                        onOpenFixTime = {}, onOpenBrokenRepair = { repairCalls++ },
                        onRepairLocationDisplay = {}, onMoveOutputsToCamera = { moveCalls++ },
                        onExportCrashLogs = {}, onClearCrashLogs = {},
                        dynamicColor = false, onToggleDynamicColor = {}, onOpenAbout = {}
                    )
                }
            }
        }
        compose.waitForIdle()
        // 工具与记录两组默认收起：布局断言前先像用户一样展开
        expand("工具")
        expand("记录与诊断")
    }

    private fun expand(title: String) {
        compose.onNodeWithText(title).performScrollTo().performClick()
        compose.mainClock.advanceTimeBy(400)
        compose.waitForIdle()
    }

    private fun action(title: String) = compose.onNode(hasText(title) and hasClickAction())
    private fun textBounds(title: String, substring: Boolean = false) =
        compose.onNodeWithText(title, substring = substring, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot

    @Test fun toolRowsHaveEqualHeightsAndAlignedSecondRow() {
        render()
        val first = action("修复文件时间").fetchSemanticsNode().boundsInRoot
        val second = action("修复破损实况").fetchSemanticsNode().boundsInRoot
        val third = action("找回位置").fetchSemanticsNode().boundsInRoot
        val fourth = action("移动输出到相册").fetchSemanticsNode().boundsInRoot
        assertEquals(first.top, second.top, 1f)
        assertEquals(first.bottom, second.bottom, 1f)
        assertEquals(third.top, fourth.top, 1f)
        assertEquals(third.bottom, fourth.bottom, 1f)
        assertEquals(first.left, third.left, 1f)
        assertEquals(second.right, fourth.right, 1f)
        assertEquals(textBounds("找回位置").bottom,
            textBounds("移动输出到相册").bottom, 1f)
    }

    @Test fun summaryAndCardContentsShareLeftAlignment() {
        render()
        // 状态卡已压成一行 caption（v3.1.0），左缘仍与组卡内容同一条线
        assertEquals(textBounds("已添加 3 张", substring = true).left,
            textBounds("修复文件时间").left, 1f)
    }

    /** 整宽入口不再用行内图标把文字推到 74dp：所有正文左缘必须同一条线 */
    @Test fun linkRowTextSharesLeftEdgeWithGridTitles() {
        render()
        assertEquals(textBounds("输出目录").left, textBounds("修复文件时间").left, 1f)
        assertEquals(textBounds("转换与修复记录（0）").left, textBounds("修复文件时间").left, 1f)
    }

    @Test fun summaryScrollsAwaySoItCannotShrinkTheSettingsViewport() {
        render(fontScale = 2f)
        val summary = compose.onNodeWithText("已添加 3 张", substring = true).fetchSemanticsNode()
        assertTrue("摘要也必须属于滚动容器", generateSequence(summary.parent) { it.parent }
            .any { it.config.contains(SemanticsActions.ScrollBy) })
    }

    @Test fun switchesUseRowsAndTappingLabelTogglesOnce() {
        render()
        // 磁贴改标准行（v3.1.0）：两行纵向堆叠、同一条左缘，点标签整行只切换一次
        assertEquals(textBounds("移到相机相册").left, textBounds("删除原图").left, 1f)
        assertTrue(textBounds("删除原图").top > textBounds("移到相机相册").bottom)
        action("删除原图").performClick()
        compose.runOnIdle {
            assertTrue(deleteOriginal.value)
            assertEquals(1, deleteCalls)
        }
    }

    /**
     * 开关行直接住在组卡里，不经过内容卡的 16dp 内边距——所以缩进得由行自己带。
     * 落码时漏过一次：图标顶在卡左缘被圆角切掉、开关右半截被卡边裁掉，
     * 而当时所有单测都是绿的（没人量过右缘）。这里把三条几何一起钉住：
     * 墨迹与组内其它内容同一条左缘、开关不顶卡边、触控区仍贯通整张卡宽。
     */
    @Test fun toggleRowsAreInsetWhileTheirHitAreaSpansTheCard() {
        render()
        val axis = textBounds("输出目录").left
        listOf("移到相机相册", "删除原图", "跟随系统取色", "减少动效").forEach {
            assertEquals("「$it」应与组内其它内容同一条左缘", axis, textBounds(it).left, 1f)
        }

        val inset = with(compose.density) { 16.dp.toPx() }
        val cardLeft = inset
        val cardRight = compose.onRoot().fetchSemanticsNode().boundsInRoot.right - inset
        val row = action("移到相机相册").fetchSemanticsNode().boundsInRoot
        assertEquals("触控区应从组卡左缘起", cardLeft, row.left, 1f)
        assertEquals("触控区应到组卡右缘止", cardRight, row.right, 1f)

        val switches = compose.onAllNodesWithTag("settings_toggle_switch", useUnmergedTree = true)
            .fetchSemanticsNodes()
        assertTrue("默认展开的两组共四个开关，实际 ${switches.size}", switches.size >= 4)
        switches.forEach {
            assertTrue(
                "开关右缘 ${it.boundsInRoot.right} 顶到了卡边（卡右缘 $cardRight）",
                it.boundsInRoot.right <= cardRight - inset + 1f
            )
        }
    }

    /** 设置页的动作靠 statusText 说话：摘要可以压成一行，反馈行不能跟着撤 */
    @Test fun actionFeedbackStaysVisibleOnTheSettingsPage() {
        render(status = "移动完成：3 个文件已移到 DCIM/Camera")
        compose.onNodeWithTag("settings_status_line")
            .assertTextContains("移动完成：3 个文件已移到 DCIM/Camera")
        // 反馈行与摘要同一条左缘
        assertEquals(textBounds("已添加 3 张", substring = true).left,
            compose.onNodeWithTag("settings_status_line").fetchSemanticsNode().boundsInRoot.left, 1f)
    }

    @Test fun blankStatusLeavesNoEmptyFeedbackLine() {
        render()
        compose.onAllNodesWithTag("settings_status_line").assertCountEquals(0)
    }

    @Test fun busySwitchesDoNotToggleButToolActionsStillExplainBusyState() {
        render(busy = true)
        compose.onNodeWithText("删除原图").performClick()
        action("移动输出到相册").performClick()
        compose.runOnIdle {
            assertEquals(0, deleteCalls)
            assertEquals(1, moveCalls)
        }
    }

    @Test fun toolWhitespaceIsClickableNotOnlyTheIcon() {
        render()
        action("修复破损实况").performTouchInput {
            // 落在卡片底部留白（非图标、非文字），验证整卡可点
            click(Offset(width / 2f, height - 6f))
        }
        compose.runOnIdle { assertEquals(1, repairCalls) }
    }

    @Test fun largeFontsUseSingleColumnAndDoNotClipLongContent() {
        val path = "Pictures/旅行与家庭照片/2026/保留原始实况的完整备份目录"
        render(fontScale = 2f, path = path)
        assertEquals(textBounds("移到相机相册").left, textBounds("删除原图").left, 1f)
        assertTrue(textBounds("删除原图").top > textBounds("移到相机相册").bottom)
        listOf("移动输出到相册", path).forEach { text ->
            val layouts = mutableListOf<TextLayoutResult>()
            compose.onNodeWithText(text, useUnmergedTree = true).performScrollTo()
                .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
            assertTrue(layouts.isNotEmpty())
            val layout = layouts.single()
            assertFalse("大字号最后一行不能省略：$text",
                layout.isLineEllipsized(layout.lineCount - 1))
        }
    }
}
