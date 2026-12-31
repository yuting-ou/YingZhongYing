package com.vliveconvert.app

import androidx.activity.ComponentActivity
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.vliveconvert.app.ui.theme.DesignTokens
import com.vliveconvert.app.ui.unbreakable
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 孤字守卫：关键文案在真实机型宽度与字号档位下断行时，末行不得只剩一个字。
 * 背景：v3.1.0 之前真实出现过孤字——大字号 tagline 末行只剩「一」、320dp 下文件名末行
 * 只剩「pg」、设置磁贴描述末行只剩「件」、修复时间页副标题在 360dp 默认字号下只剩「间」」。
 * 这类问题截图一眼能看到，但常规单测全是绿的；这里用 TextMeasurer 做真实断行把它钉住。
 *
 * **必须开 NATIVE 图形模式**：传统模式下 Robolectric 不做真实字形度量，19 个汉字
 * 能被量成 378px 里的「一行」——任何字符串都不换行，守卫全绿但什么都没守。
 * 这个坑踩过一次（截图里明明有「告」「册」，守卫却是绿的），所以另配
 * [ungluedTailsWouldOrphanAtRealWidths] 反向自检：拿已知会孤字的串验证守卫确实会红。
 *
 * 宽度按**真实布局**算，不估：宽度算宽一个字，守卫就测不到那一行的孤字（第一版把
 * 修复时间副标题算宽了 50dp、权限说明算宽了 16dp，于是全绿而界面上全是孤字）。
 * 句尾的词用生产代码同一个 [unbreakable] 粘住；各屏幕确实调用了它另由源码钉保证。
 *
 * 口径：机型取 320 / 360 / 390 / 412dp，字号档取系统提供的 1.0 / 1.15 / 1.3 / 1.5，
 * 不含 2.0 极限档——那一档本来就允许换行重排，只做人肉复查（fontscale2 截图）。
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h740dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class UiOrphanGuardTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val densityScale = 3f

    private val devices = listOf(320, 360, 390, 412)

    private val scales = listOf(1.0f, 1.15f, 1.3f, 1.5f)

    private data class Case(
        val label: String,
        val text: String,
        val fontSizeSp: Float,
        val widthDp: Float,
        val fontScale: Float,
        /** 与界面上同一个断行策略；标题用 Heading（见 settingsCardTitleStyle） */
        val lineBreak: LineBreak = LineBreak.Unspecified
    )

    /**
     * 一个测试只 setContent 一次（Compose 规则限制），在 SideEffect 里
     * 用 rememberTextMeasurer 逐档测量；fontScale 经 LocalDensity 注入。
     */
    private fun measureLastLines(cases: List<Case>): Map<Case, String> {
        val results = mutableMapOf<Case, String>()
        compose.setContent {
            // CompositionLocal 只能在组合期读取；先取值再进 SideEffect
            val layoutDirection = LocalLayoutDirection.current
            val measurer = rememberTextMeasurer()
            SideEffect {
                for (c in cases) {
                    val layout = measurer.measure(
                        AnnotatedString(c.text),
                        constraints = Constraints(maxWidth = (c.widthDp * densityScale).toInt()),
                        style = TextStyle(fontSize = c.fontSizeSp.sp, lineBreak = c.lineBreak),
                        density = Density(densityScale, c.fontScale),
                        layoutDirection = layoutDirection
                    )
                    val line = layout.lineCount - 1
                    results[c] = c.text.substring(
                        layout.getLineStart(line),
                        layout.getLineEnd(line, visibleEnd = true)
                    )
                }
            }
        }
        compose.waitForIdle()
        return results
    }

    /**
     * 孤字 = 末行去掉收尾标点后只剩一个字。「荐）」肉眼就是一个字加个括号，
     * 只数字符个数会把它放过——性能开关的默认说明在 320dp 下正是这样。
     */
    private fun orphanCore(last: String): String = last.trimEnd { !it.isLetterOrDigit() }

    private fun assertNoOrphan(results: Map<Case, String>) {
        for ((c, last) in results) {
            assertTrue(
                "${c.label} 在 ${c.widthDp}dp/fontScale${c.fontScale} 下末行只剩「$last」（孤字）",
                orphanCore(last).length >= 2
            )
        }
    }

    private fun casesOf(
        label: String, text: String, fontSizeSp: Float,
        widths: List<Float>, scales: List<Float> = this.scales,
        lineBreak: LineBreak = LineBreak.Unspecified
    ): List<Case> =
        widths.flatMap { w -> scales.map { s -> Case(label, text, fontSizeSp, w, s, lineBreak) } }

    /** 每个机型 × 每个字号档；宽度可随字号变（动作按钮跟着字号变宽）时由 [widthAt] 现算 */
    private fun deviceCases(
        label: String, text: String, fontSizeSp: Float,
        widthAt: (device: Int, scale: Float) -> Float,
        scales: List<Float> = this.scales
    ): List<Case> =
        devices.flatMap { d -> scales.map { s -> Case(label, text, fontSizeSp, widthAt(d, s), s) } }

    private fun screenSource(name: String): String {
        val root = listOf("src/main/java", "../src/main/java", "app/src/main/java")
            .first { java.io.File(it).isDirectory }
        return java.io.File("$root/com/vliveconvert/app/ui/$name.kt").readText()
    }

    // ---------- 反向自检：守卫测的是真东西 ----------

    /**
     * 去掉粘合（或换回旧文案）后，这些串在真实宽度下确实会孤字。其中两条有截图为证：
     * 修复时间页副标题在 360dp 默认字号下是「…修正「修改时 / 间」」，工具磁贴说明是「…相机相 / 册」。
     * 其余几条曾以这个形态上线在即：性能开关默认说明（320dp 默认字号）、设置页摘要
     * （360dp 默认输出目录）、「删除原图」说明（320dp 1.5 倍）、权限说明（320dp 1.15 倍）。
     */
    @Test
    fun ungluedTailsWouldOrphanAtRealWidths() {
        val body = DesignTokens.Body.value
        val known = listOf(
            Case("修复时间副标题", "按文件名中的拍摄时间修正「修改时间」", body, 228f, 1.0f),
            Case("工具磁贴说明", "已有产物搬进相机相册", body, 126f, 1.0f),
            Case("性能开关默认说明", "自动挡：按设备内存自动决定（推荐）", body, 198f, 1.0f),
            Case("设置页摘要", "已添加 3 张 · 输出 Pictures/VLiveConvert · 删除原图", body, 296f, 1.0f),
            Case("删除原图说明", "转换成功后处理原文件", body, 198f, 1.5f),
            Case("权限说明", "没有它，无法扫描相册中的实况照片。", 12f, 206f, 1.15f),
            // 标题不粘（测试按全文找标签），靠 Heading 断行策略；这是贪心策略下的真实断法
            Case("工具磁贴标题", "移动输出到相册", 15f, 126f, 1.29f)
        )
        for ((c, last) in measureLastLines(known)) {
            assertTrue(
                "量具坏了：${c.label} 应在 ${c.widthDp}dp/fontScale${c.fontScale} 下被判孤字，实际末行「$last」" +
                    "（整串一行说明没走真实字形度量）",
                orphanCore(last).length <= 1
            )
        }
    }

    /**
     * 守卫抄的是带粘合的字符串；这里钉住各屏幕源码确实调用了粘合。
     * 少了这一条，有人把界面上的 unbreakable() 删掉，守卫照样绿着，界面照样孤字。
     */
    @Test
    fun screensGlueTheSentenceTails() {
        val expectations = mapOf(
            "SettingsScreen" to listOf("删除原图", "保留原图", "文件", "执行", "（推荐）"),
            "FixTimeScreen" to listOf("「修改时间」"),
            "PermissionScreen" to listOf("照片", "转换", "坐标", "通知"),
            "BrokenRepairScreen" to listOf("不可合并"),
            "MainScreen" to listOf("继续", "信息", "恢复")
        )
        for ((screen, tails) in expectations) {
            val src = screenSource(screen)
            tails.forEach {
                assertTrue("$screen 应保留 unbreakable(\"$it\")", src.contains("unbreakable(\"$it\")"))
            }
        }
        assertTrue(
            "设置页摘要的分隔点应跟随后一段（· 后用不换行空格）",
            screenSource("SettingsScreen").contains("张 ·\\u00A0输出")
        )
        assertTrue(
            "设置页标题样式应保留 Heading 断行策略（否则标题换行时末行甩单字）",
            screenSource("SettingsScreen").contains("lineBreak = LineBreak.Heading")
        )
    }

    // ---------- 主界面与各子页 ----------

    @Test
    fun taglineDoesNotOrphanAtCommonWidthsAndScales() {
        val tagline = compose.activity.getString(R.string.app_tagline)
        // 顶栏副标题宽度：屏宽 − 2×16dp 页边距
        assertNoOrphan(
            measureLastLines(deviceCases("tagline", tagline, 13f, widthAt = { d, _ -> (d - 32).toFloat() }))
        )
    }

    @Test
    fun fixTimeSubtitleDoesNotOrphan() {
        // 副标题列宽：屏宽 − 页边距 32 − 返回钮 38 − 右侧磁贴 38 − 两段间距 24 = 屏宽 − 132。
        // 字号到 1.3 倍页面会换成短副标题（FixTimeScreen），两档文案各守各的字号区间。
        val width = { d: Int, _: Float -> (d - 132).toFloat() }
        assertNoOrphan(
            measureLastLines(
                deviceCases("修复时间副标题·常规",
                    "按文件名中的拍摄时间修正" + unbreakable("「修改时间」"), 13f, width, listOf(1.0f, 1.15f)) +
                    deviceCases("修复时间副标题·大字号",
                        "按拍摄时间校正修改时间", 13f, width, listOf(1.3f, 1.5f))
            )
        )
    }

    @Test
    fun brokenEmptyDescriptionDoesNotOrphan() {
        // 空态说明（bodySmall 13sp）宽度：屏宽 − 页边距 32 − 空态卡内边距 48
        val desc = "只有「糊 JPG + 同名 MP4」的成对文件会出现；MP4 缺失的不列出，被截断的会列为" +
            unbreakable("不可合并") + "。"
        assertNoOrphan(
            measureLastLines(deviceCases("破损修复空态描述", desc, 13f, widthAt = { d, _ -> (d - 80).toFloat() }))
        )
    }

    @Test
    fun permissionImpactsDoNotOrphan() {
        val impacts = listOf(
            "没有它，无法扫描相册中的实况${unbreakable("照片")}。",
            "没有它，找不到伴生 MP4，无法完成${unbreakable("转换")}。",
            "没有它，无法开始转换：系统读取照片时会抹掉${unbreakable("坐标")}。",
            "没有它，仍可转换，但不会显示完成${unbreakable("通知")}。"
        )
        // 权限行说明宽度：屏宽 − 页边距 32 − 组卡内边距 32 − 图标 38 − 间距 12 = 屏宽 − 114
        val cases = impacts.flatMap { text ->
            deviceCases("权限说明「${text.take(6)}…」", text, 12f, widthAt = { d, _ -> (d - 114).toFloat() })
        }
        assertNoOrphan(measureLastLines(cases))
    }

    /**
     * 主页提示行的文案。行内文案宽 = 卡片宽 − 68（行内边距 16 + 图标磁贴 34 + 两段间距 18）
     * − 动作按钮宽；按钮 = max(48dp, 字数 × 13sp × 字号 + 内边距 20)，随字号变宽，
     * 所以小屏 + 大字号时文案区最窄。条数是变量，取 1 / 12 / 128 三档。
     */
    @Test
    fun mainNoticesDoNotOrphan() {
        val notices = listOf(
            Triple(4, "中断", { n: String -> "上次转换被中断，$n 张待转换可" + unbreakable("继续") }),
            Triple(3, "位置", { _: String -> "未授予「位置」权限，无法开始" + unbreakable("转换") }),
            Triple(4, "缺位置", { n: String -> "$n 张照片缺位置" + unbreakable("信息") }),
            Triple(2, "可恢复", { n: String -> "$n 项原图 30 天内可" + unbreakable("恢复") })
        )
        val cases = notices.flatMap { (actionChars, tag, text) ->
            listOf("1", "12", "128").flatMap { count ->
                deviceCases("提示「$tag」×$count", text(count), 13f, widthAt = { d, s ->
                    (d - 32) - 68f - maxOf(48f, actionChars * 13f * s + 20f)
                })
            }
        }
        assertNoOrphan(measureLastLines(cases))
    }

    // ---------- 设置页（v3.1.0 一段一卡 + 标准开关行）----------

    /** 顶部摘要：宽 = 屏宽 − 页边距 32 − 自身内边距 32；输出路径可变，取两档常见值加一条超长中文路径 */
    @Test
    fun settingsCaptionDoesNotOrphan() {
        val keep = unbreakable("保留原图")
        val del = unbreakable("删除原图")
        val variants = listOf(
            "已添加 3 张 ·\u00A0输出 DCIM/Camera ·\u00A0$keep",
            "已添加 128 张 ·\u00A0输出 Pictures/VLiveConvert ·\u00A0$del",
            "已添加 3 张 ·\u00A0输出 Pictures/旅行与家庭照片/2026/保留原始实况的完整备份目录 ·\u00A0$del"
        )
        val cases = variants.flatMap { text ->
            deviceCases("设置页摘要「${text.take(12)}」", text, DesignTokens.Body.value,
                widthAt = { d, _ -> (d - 64).toFloat() })
        }
        assertNoOrphan(measureLastLines(cases))
    }

    /**
     * 开关行说明。宽 = 屏宽 − 页边距 32 − 行内边距 32 − 间距 8 − 开关 50 = 屏宽 − 122
     * （开关定宽，字号变大时文字区并不变宽，所以小屏 + 大字号最容易孤字）。
     */
    @Test
    fun settingsToggleDescriptionsDoNotOrphan() {
        val descs = listOf(
            "保存到 DCIM/Camera",
            "莫奈取色，关闭回品牌蓝",
            "减少高光与弹窗动画",
            "转换成功后处理原${unbreakable("文件")}",
            "手动挡：按下面的旋钮${unbreakable("执行")}",
            "自动挡：按设备内存自动决定${unbreakable("（推荐）")}"
        )
        val cases = descs.flatMap { text ->
            deviceCases("开关行说明「${text.take(8)}」", text, DesignTokens.Body.value,
                widthAt = { d, _ -> (d - 122).toFloat() })
        }
        assertNoOrphan(measureLastLines(cases))
    }

    /**
     * 工具磁贴说明。宽 = (屏宽 − 页边距 32 − 列间距 12) / 2 − 磁贴内边距 32 = 屏宽 / 2 − 54dp
     * （磁贴直接住在组卡里，外面没有再包一层内容内边距）。同一句话在不同机型上断在不同处：
     * 360dp 一行 9 个汉字、390dp 10 个——「合并成实况，保留原文件」就是在 390dp 默认字号下
     * 末行只剩「件」，「找回位置」「移动输出到相册」的旧说明则在 360dp 下只剩「告」「册」。
     * 字号到 1.3 倍会切成单列（整行宽），1.2 倍仍两列且每行字数更少，所以这一组只守到 1.2。
     */
    @Test
    fun settingsToolTileDescriptionsDoNotOrphan() {
        val descs = listOf(
            "按拍摄时间校正",
            "合并成实况照片，保留原文件",
            "体检并修复位置",
            "搬进相机相册",
            "导出到 Download",
            "删除后不可恢复"
        )
        // 340（两列下限）/ 360 / 370 / 384 / 390 / 412dp 屏
        val widths = listOf(116f, 126f, 131f, 138f, 141f, 152f)
        val cases = descs.flatMap { text ->
            casesOf("工具磁贴说明「${text.take(8)}」", text, DesignTokens.Body.value,
                widths, listOf(1.0f, 1.15f, 1.2f))
        }
        assertNoOrphan(measureLastLines(cases))
    }

    /**
     * 工具磁贴标题（15sp 加粗，Heading 断行策略），宽度与说明相同。
     * 标题不粘句尾——测试都按全文找标签，字里夹不可见字符会让它们全部落空；
     * 改由断行策略把两行匀开：贪心策略下「移动输出到相册」在 360dp 1.25 倍以上
     * 字号是「移动输出到相 / 册」，Heading 下是「移动输出 / 到相册」。
     * 带计数的「导出崩溃日志（N）」同理，不再是「…日志 / （N）」。
     */
    @Test
    fun settingsToolTileTitlesDoNotOrphan() {
        val titles = listOf(
            "修复文件时间",
            "修复破损实况",
            "找回位置",
            "移动输出到相册",
            "导出崩溃日志（2）",
            "导出崩溃日志（128）",
            "清空崩溃日志"
        )
        // 字号到 1.3 倍切单列前最紧：多守 1.25 与 1.29 两档
        val cases = titles.flatMap { text ->
            casesOf("工具磁贴标题「$text」", text, 15f,
                listOf(116f, 126f, 131f, 138f, 141f, 152f),
                listOf(1.0f, 1.15f, 1.2f, 1.25f, 1.29f),
                lineBreak = LineBreak.Heading)
        }
        assertNoOrphan(measureLastLines(cases))
    }
}
