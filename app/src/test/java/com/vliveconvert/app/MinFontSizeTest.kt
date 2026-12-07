package com.vliveconvert.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 最小字号回归（3.0 审计发现 2 的门槛锁）：
 * 功能文字不得低于 12sp——ui/ 与 picker/ 源码里不允许再出现 10sp / 11sp 字面量。
 *
 * 允许保留小字号的两处：
 * 1. DesignTokens / Typography 定义文件本身（token 化后由角标等显式引用）；
 * 2. 装饰性图形（Canvas 画的字形）不经过 Text，不受本测试约束。
 *
 * 源码扫描而非渲染测量：字号回归的形态是「某页改回 11sp」，扫描锁住这个具体动作。
 */
class MinFontSizeTest {

    private fun findSourceRoot(): String = listOf(
        "src/main/java",
        "../src/main/java",
        "app/src/main/java"
    ).first { java.io.File(it).isDirectory } ?: error("找不到源码根目录")

    private fun uiSources(): List<Pair<String, String>> {
        val root = java.io.File("${findSourceRoot()}")
        val files = mutableListOf<Pair<String, String>>()
        for (sub in listOf("com/vliveconvert/app/ui", "com/vliveconvert/app/picker")) {
            java.io.File("${root}/$sub").walkTopDown()
                .filter { it.extension == "kt" }
                .forEach { files.add("$sub/${it.name}" to it.readText()) }
        }
        return files
    }

    @Test
    fun noFunctionalTextBelow12sp() {
        // 匹配 fontSize = 10.sp / 11.sp（含 TextStyle(...) 与裸 Text 两种写法）
        val small = Regex("""fontSize\s*=\s*1[01]\.sp""")
        val offenders = uiSources()
            .filter { (path, text) -> small.containsMatchIn(text) }
            .map { it.first }

        assertTrue(
            "ui/ 与 picker/ 下不得出现 10sp/11sp 功能文字（发现 2 门槛）。" +
                "越界文件：${offenders.joinToString()}", offenders.isEmpty())
    }

    @Test
    fun designTokens_badgeFontSize_is12sp() {
        // 角标是功能文字（「已转/已添加」），不属装饰徽标：不低于 12sp
        val src = java.io.File("${findSourceRoot()}/com/vliveconvert/app/ui/theme/DesignTokens.kt").readText()
        assertTrue("CornerBadgeFontSize 应提升到 12sp",
            Regex("""CornerBadgeFontSize = 12\.sp""").containsMatchIn(src))
    }

    @Test
    fun viewModeGlyph_isSharedSingleImplementation() {
        // 发现 7：两页不得再各持一份私有副本
        val root = findSourceRoot()
        val fixTime = java.io.File("$root/com/vliveconvert/app/ui/FixTimeScreen.kt").readText()
        val locRec = java.io.File("$root/com/vliveconvert/app/ui/LocationRecoveryScreen.kt").readText()
        val components = java.io.File("$root/com/vliveconvert/app/ui/Components.kt").readText()

        assertFalse("FixTimeScreen 不得再定义私有 FixTimeViewModeGlyph",
            Regex("""private fun FixTimeViewModeGlyph""").containsMatchIn(fixTime))
        assertFalse("LocationRecoveryScreen 不得再定义私有 ViewModeGlyph",
            Regex("""private fun ViewModeGlyph""").containsMatchIn(locRec))
        assertTrue("共享实现应落在 Components.kt",
            Regex("""internal fun ViewModeGlyph\(listMode: Boolean\)""").containsMatchIn(components))
        assertTrue("两页都应调用共享实现",
            fixTime.contains("ViewModeGlyph(viewMode") && locRec.contains("ViewModeGlyph(listMode"))
    }
}
