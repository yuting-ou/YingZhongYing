package com.vliveconvert.app.ui.dock

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import com.vliveconvert.app.ui.LocalGlassBackdrop
import com.vliveconvert.app.ui.continuousShape
import com.vliveconvert.app.ui.isDarkGlass

/**
 * 液态玻璃面：沿用项目已验证的 Backdrop 折射管线
 * （SDF 边缘折射 + 色散 + 高光/内阴影），把背景真实地弯折。
 *
 * 参数语义对齐 LiquidGlass-Pack v2.0 的「参数表」，但**不是每个数值都能直接落地**：
 * - [LiquidGlassOptics.band] → 折射带宽 refractionHeight（边缘多深开始弯）✅ 可映射，取 60
 * - [LiquidGlassOptics.strength] → 折射量 refractionAmount（弯多狠）✅ 可映射，取 48
 * - [LiquidGlassOptics.blur] → 内部模糊 ✅ 可映射，默认 1.5（参考表：>3 就变回毛玻璃）
 * - [LiquidGlassOptics.chroma] → 色散 ⚠️ **Backdrop 的 lens() 只提供布尔开关，没有幅度参数**，
 *   所以数值只是参考表的标定记录，真正生效的是「开/关」：> 0 即开。幅度要靠 band/strength 调。
 * - [LiquidGlassOptics.edgeWidth] → 细白边宽度，取 1.5（参考表：液态玻璃要细，1~2px）
 *
 * 刻意**不保留**参考表里本库没有对应实现的字段（如 frost 磨砂、light 镜面光强）：
 * 留一个读都不读的参数，下一个人就会以为它在生效——本轮已经踩过这个坑
 * （blur/chroma 曾经都是死参数，却写着「已按参考表标定」）。
 *
 * 参考表还有一条本项目此前没遵守的：**不要加阴影，加了显脏**。
 * 液态玻璃的体积感来自折射带 + 内阴影 + 细白边，不来自外投影；
 * 浮在浅色壁纸上时，外投影会糊成一片灰影（见下方去掉 shadow 的说明）。
 */
internal data class LiquidGlassOptics(
    val strength: Dp = 48.dp,
    val chroma: Dp = 12.dp,
    val band: Dp = 60.dp,
    val blur: Dp = 1.5.dp,
    val edgeWidth: Dp = 1.5.dp,
    val edgeOpacity: Float = 0.85f,
    val tint: Float = 0.10f
)

/**
 * 一块折射玻璃。尺寸由调用方给定；玻璃画在 [content] 下方（内容保持清晰），
 * 背景来自 [LocalGlassBackdrop] 记录的页面内容。
 */
@Composable
internal fun LiquidGlassBox(
    modifier: Modifier,
    radius: Dp,
    optics: LiquidGlassOptics = LiquidGlassOptics(),
    dark: Boolean = isDarkGlass(),
    tintColor: Color? = null,
    surfaceAlpha: Float? = null,
    /**
     * 覆盖默认内部模糊半径。
     * 默认走 [LiquidGlassOptics.blur]（参考表标定 1.5dp = 液态）；
     * 但压在**文字**上的浮层（底栏、状态胶囊）必须显式调高到 4~6dp：
     * 折射要清楚，底下的字不能清楚到能读，否则玻璃糊成一片脏膜。
     */
    blurRadius: Dp? = null,
    content: @Composable BoxScope.() -> Unit = {}
) {
    val backdrop = LocalGlassBackdrop.current
    val view = LocalView.current
    val enabled = backdrop != null && view.isHardwareAccelerated
    val shape = continuousShape(radius)

    if (enabled) {
        Box(
            modifier
                .drawBackdrop(
                    backdrop = backdrop,
                    shape = { shape },
                    effects = {
                        vibrancy()
                        // 内部模糊：默认取 optics.blur（参考表标定 1.5，>3 就变回毛玻璃）。
                        // 压在**文字**上的浮层要显式传 blurRadius 调高——折射得清楚，
                        // 但底下的字不能清楚到能读，否则玻璃就成了脏膜。
                        blur((blurRadius ?: optics.blur).toPx())
                        lens(
                            refractionHeight = optics.band.toPx(),
                            refractionAmount = optics.strength.toPx(),
                            depthEffect = true,
                            // Backdrop 只给布尔开关：>0 即开，幅度靠 band/strength
                            chromaticAberration = optics.chroma > 0.dp
                        )
                    },
                    highlight = {
                        Highlight.Default.copy(
                            width = 1.4.dp,
                            alpha = if (dark) 0.55f else 0.66f
                        )
                    },
                    // 不加外投影：参考表明确「阴影不要加，加了显脏」。
                    // 体积感交给内阴影（下方）+ 折射带 + 细白边。
                    innerShadow = {
                        InnerShadow(
                            radius = 12.dp,
                            offset = DpOffset(0.dp, 3.dp),
                            color = Color.Black.copy(alpha = if (dark) 0.22f else 0.10f)
                        )
                    },
                    onDrawSurface = {
                        drawRect(
                            (tintColor ?: if (dark) Color(0xFF23252B) else Color.White).copy(
                                alpha = surfaceAlpha ?: if (dark) 0.24f + optics.tint * 0.55f
                                else 0.12f + optics.tint * 0.60f
                            )
                        )
                        drawRect(
                            Brush.verticalGradient(
                                listOf(
                                    Color.White.copy(alpha = if (dark) 0.06f else 0.16f),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = size.height * 0.55f
                            )
                        )
                    }
                )
                .border(
                    optics.edgeWidth,
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(
                                alpha = (if (dark) 0.30f else 0.92f) * optics.edgeOpacity
                            ),
                            Color.White.copy(
                                alpha = (if (dark) 0.08f else 0.30f) * optics.edgeOpacity
                            )
                        )
                    ),
                    shape
                ),
            content = content
        )
    } else {
        Box(
            modifier
                .clip(shape)
                .background(
                    if (dark) Color(0xFF282A30).copy(alpha = 0.86f)
                    else Color.White.copy(alpha = 0.72f)
                )
                .border(1.dp, Color.White.copy(alpha = if (dark) 0.16f else 0.72f), shape),
            content = content
        )
    }
}
