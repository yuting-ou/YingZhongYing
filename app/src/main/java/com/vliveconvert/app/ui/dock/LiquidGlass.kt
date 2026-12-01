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
import com.kyant.backdrop.shadow.Shadow
import com.vliveconvert.app.ui.LocalGlassBackdrop
import com.vliveconvert.app.ui.continuousShape
import com.vliveconvert.app.ui.isDarkGlass

/**
 * 液态玻璃面：沿用项目已验证的 Backdrop 折射管线
 * （SDF 边缘折射 + 色散 + 高光/内阴影），把背景真实地弯折。
 *
 * 参数语义对齐 LiquidGlass-Pack v2.0：
 * - [LiquidGlassOptics.band] ≈ 折射带宽 refractionHeight（边缘多深开始弯）
 * - [LiquidGlassOptics.strength] ≈ 折射量 refractionAmount（弯多狠）
 * - [LiquidGlassOptics.chroma] 用库的 chromaticAberration 开关表达
 * - [LiquidGlassOptics.tint] 是玻璃面的冷白/暗烟着色
 */
internal data class LiquidGlassOptics(
    val strength: Dp = 36.dp,
    val chroma: Dp = 8.dp,
    val band: Dp = 30.dp,
    val blur: Dp = 1.2.dp,
    val edgeWidth: Dp = 1.4.dp,
    val edgeOpacity: Float = 0.85f,
    val light: Float = 0.32f,
    val tint: Float = 0.10f,
    val frost: Float = 0f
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
    magnification: Float = 1f,
    alpha: Float = 1f,
    dark: Boolean = isDarkGlass(),
    tintColor: Color? = null,
    surfaceAlpha: Float? = null,
    /** 覆盖默认模糊半径：宽卡片压在列表上时，默认 10dp 会把文字糊成「脏」的一层 */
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
                        blur((blurRadius ?: if (dark) 14.dp else 10.dp).toPx())
                        lens(
                            refractionHeight = optics.band.toPx(),
                            refractionAmount = optics.strength.toPx(),
                            depthEffect = true,
                            chromaticAberration = true
                        )
                    },
                    highlight = {
                        Highlight.Default.copy(
                            width = 1.2.dp,
                            alpha = if (dark) 0.55f else 0.66f
                        )
                    },
                    shadow = {
                        Shadow(
                            radius = 20.dp,
                            offset = DpOffset(0.dp, if (dark) 10.dp else 8.dp),
                            color = Color.Black.copy(alpha = if (dark) 0.42f else 0.16f)
                        )
                    },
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
