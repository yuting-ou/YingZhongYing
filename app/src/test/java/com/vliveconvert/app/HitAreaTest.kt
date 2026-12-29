package com.vliveconvert.app

import com.vliveconvert.app.ui.theme.DesignTokens
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 触控热区回归（3.0 审计发现 1 的门槛锁）：
 * - token 值本身（48dp 下限 / 胶囊 34dp / 设置卡 28dp）
 * - 关键组件源码不得回退到低于 48dp 的硬编码高度
 *
 * 源码扫描而非渲染测量：渲染测高度需要 Compose 测试暴露 layout 节点，
 * 成本高于收益；扫描锁住「谁把 36dp 写回去」这一具体回归，配合截图测试目视复核。
 */
class HitAreaTest {

    private fun sourceRootCandidates(): List<String> = listOf(
        "src/main/java",
        "../src/main/java",
        "app/src/main/java"
    )

    private fun findSourceRoot(): String =
        sourceRootCandidates().first { java.io.File(it).isDirectory }
        ?: error("找不到源码根目录（src/main/java）")

    private fun readSource(relativePath: String): String {
        val f = java.io.File("${findSourceRoot()}/$relativePath")
        assertTrue("源码文件应存在：$relativePath", f.isFile)
        return f.readText()
    }

    // ---------- 1) token 值 ----------

    @Test
    fun tokens_hitAreaFloor_is48dp() {
        assertEquals("触控热区下限必须 48dp（Material 无障碍标准）",
            48.dp, DesignTokens.InteractiveMinHeight)
    }

    @Test
    fun tokens_pill_and_settingsCard() {
        assertEquals(34.dp, DesignTokens.PillHeight)
        assertEquals(17.dp, DesignTokens.PillRadius)
        assertEquals(28.dp, DesignTokens.SettingsCardRadius)
    }

    // ---------- 2) 组件源码不得回退 ----------

    @Test
    fun settingsChip_heightUses48dpToken_notHardcoded36() {
        val src = readSource("com/vliveconvert/app/ui/SettingsScreen.kt")
        assertFalse(
            "GlassChip 不得回退到硬编码 36dp（低于 48dp 无障碍下限）",
            Regex("""\.height\(\s*36\.dp\s*\)""").containsMatchIn(src))
        assertTrue(
            "GlassChip 应引用 48dp token",
            src.contains("DesignTokens.InteractiveMinHeight"))
    }

    @Test
    fun segmentedControl_heightUses48dpToken() {
        val src = readSource("com/vliveconvert/app/ui/SettingsScreen.kt")
        assertTrue(
            "GlassSegmented 高度应引用 48dp token",
            Regex("""\.height\(DesignTokens\.InteractiveMinHeight\)""").containsMatchIn(src))
    }

    @Test
    fun mapPin_uses48dpHitProxy() {
        val src = readSource("com/vliveconvert/app/ui/LocationRecoveryScreen.kt")
        assertTrue(
            "地图图钉触控代理应使用 48dp token（视觉点保持 16/22dp）",
            src.contains("DesignTokens.InteractiveMinHeight / 2") &&
            src.contains(".size(DesignTokens.InteractiveMinHeight)"))
        assertFalse(
            "图钉视觉 Box 不应再直接承担点击（点击移到 48dp 代理）",
            Regex("""\.size\(dot\)\s*\n\s*\.clip\(CircleShape\)\s*\n\s*\.background\(primary\)\s*\n\s*\.clickable""")
                .containsMatchIn(src))
    }

    @Test
    fun mainRowThumbnail_is56dp() {
        val src = readSource("com/vliveconvert/app/ui/MainScreen.kt")
        assertTrue(
            "主界面列表行缩略图热区应为 56dp（v3.1.0 照片为主）",
            src.contains("Modifier.size(56.dp).testTag(\"rowThumbnail\")"))
    }
}
