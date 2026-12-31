package com.vliveconvert.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.clipRect
import com.vliveconvert.app.ui.theme.DesignTokens
import com.vliveconvert.app.ui.theme.statusColors
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import android.os.Build
import com.kyant.backdrop.backdrops.LayerBackdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.shadow.InnerShadow
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import com.vliveconvert.app.ui.motion.MotionTokens

/**
 * 液态玻璃设计系统（方案 B）。
 *
 * 约束：Android/Compose 没有 iOS 26 的实时背景折射（lensing），
 * 这里用「半透明分层 + 顶部高光 + 折射描边 + 环境阴影」模拟；
 * 亮度按主题自动切换（浅色白玻璃 / 深色烟玻璃），跟随莫奈取色。
 */

/** 液态 Dock：镜面高光跟随触点横向移动（只观测、不消费事件，按钮点击不受影响） */
@Composable
private fun Modifier.touchFollowGlow(): Modifier {
    var x by remember { mutableStateOf<Float?>(null) }
    return this
        .pointerInput(Unit) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.lastOrNull()
                    x = if (change?.pressed == true) change.position.x else null
                }
            }
        }
        .drawBehind {
            val cx = x ?: return@drawBehind
            val band = size.width * 0.34f
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent,
                        Color.White.copy(alpha = 0.12f), Color.Transparent),
                    startX = cx - band, endX = cx + band
                )
            )
        }
}

@Composable
/** 玻璃层明暗判定（surface 亮度）；供玻璃系组件与需要双档 alpha 的自绘元素共用 */
internal fun isDarkGlass(): Boolean = MaterialTheme.colorScheme.surface.luminance() < 0.5f

/** 整屏壁纸：由主题容器色推出来的柔光斑，玻璃层透过去就是「折射」的观感 */
@Composable
fun Modifier.glassWallpaper(): Modifier {
    val cs = MaterialTheme.colorScheme
    val dark = cs.surface.luminance() < 0.5f
    return drawBehind {
    drawRect(cs.background)
    fun blob(color: Color, centerX: Float, centerY: Float, radiusFactor: Float, alpha: Float) {
        val radius = size.width * radiusFactor
        val center = Offset(size.width * centerX, size.height * centerY)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = alpha), Color.Transparent),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center
        )
    }
    blob(cs.primaryContainer, 0.05f, 0.02f, 0.95f, if (dark) 0.40f else 0.85f)
    blob(cs.tertiaryContainer, 0.95f, 0.16f, 0.95f, if (dark) 0.32f else 0.70f)
    blob(cs.secondaryContainer, 0.05f, 0.52f, 0.95f, if (dark) 0.28f else 0.60f)
    blob(cs.primary, 0.90f, 0.88f, 0.85f, if (dark) 0.18f else 0.30f)
    }
}

/** 玻璃面的修饰符：底、折射描边、环境阴影 */
@Composable
fun Modifier.glassSurface(radius: Dp = 26.dp): Modifier {
    val dark = isDarkGlass()
    val shape = continuousShape(radius)
    // 描边用圆角矩形凸轮廓：Generic Path 会让 Compose 把描边缓存成整卡尺寸位图，
    // 超高卡片（整页许可证）直接 OOM；1dp 描边下与 squircle 视觉无异。
    // 真正的圆角轮廓（裁剪）仍用 continuousShape，保证 squircle 剪影。
    val shadowShape = RoundedCornerShape(radius)
    val base = if (dark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White
    val fillTop = base.copy(alpha = if (dark) 0.68f else 0.60f)
    val fillBottom = base.copy(alpha = if (dark) 0.42f else 0.30f)
    val edgeTop = Color.White.copy(alpha = if (dark) 0.26f else 0.95f)
    val edgeBottom = Color.White.copy(alpha = if (dark) 0.06f else 0.26f)
    return this
        // 不加外投影：参考表明确「阴影不要加，加了显脏」。
        // 玻璃件的边缘靠 1dp 亮边 + 渐变底立住，不靠投影——浮在浅色壁纸上时
        // 18dp 投影会糊成一片灰影，那正是「毛玻璃塑料感」的来源。
        .clip(shape)
        .background(Brush.verticalGradient(listOf(fillTop, fillBottom)))
        .border(1.dp, Brush.verticalGradient(
            listOf(edgeTop, edgeBottom, Color.White.copy(alpha = if (dark) 0.10f else 0.55f))), shadowShape)
}

/** 底部厚度阴影：玻璃下缘压暗一点，才有「一块玻璃」的体积感 */
@Composable
fun Modifier.glassBottomShade(): Modifier {
    val dark = isDarkGlass()
    return this.background(Brush.verticalGradient(
        listOf(Color.Transparent, Color.Black.copy(alpha = if (dark) 0.12f else 0.05f))))
}

/** 顶部高光（画在内容下方，玻璃的「湿润感」） */
@Composable
fun Modifier.glassSheen(radius: Dp = 26.dp): Modifier {
    val dark = isDarkGlass()
    return this.background(Brush.verticalGradient(
        colors = listOf(Color.White.copy(alpha = if (dark) 0.07f else 0.30f), Color.Transparent),
        startY = 0f,
        endY = 260f
    ))
}

/**
 * 真实背景采样模糊（GitHub chrisbanes/haze，Apache-2.0）。
 *
 * Robolectric 的 View 会谎报 isHardwareAccelerated=true，但 view.draw(Canvas)
 * 是软件画布：Haze 在 draw 阶段会退到 RenderScript 并抛 NPE。因此除了硬件加速，
 * 还要排除 Robolectric 运行时；真机/模拟器不受影响。
 */
private fun isRobolectricRuntime(): Boolean =
    Build.FINGERPRINT.contains("robolectric", ignoreCase = true) ||
        Build.MODEL.contains("robolectric", ignoreCase = true)

@Composable
private fun hazeAvailable(): Boolean =
    !isRobolectricRuntime() && LocalView.current.isHardwareAccelerated

@Composable
fun rememberGlassHazeState(): HazeState {
    return rememberHazeState(blurEnabled = hazeAvailable())
}

/** 标记 Haze 的采样源（硬件加速时才真正记录图层） */
@Composable
fun Modifier.glassHazeSource(state: HazeState): Modifier {
    return if (hazeAvailable()) this.hazeSource(state) else this
}

/**
 * 全应用共享的折射采样层（Kyant0/Backdrop，Apache-2.0）：
 * 页面内容录进一个 GraphicsLayer，玻璃卡按自己的位置取出背景并做 SDF 折射。
 */
val LocalGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/**
 * 当前页是否把自己的内容注册成折射采样源。
 * 换页转场时**只有进场页注册**：两层页面同时注册会让玻璃采到「另一页 + 错位位置」，
 * 上一页的标题/图标从卡片底下透出来闪一下（用户报障）。
 */
val LocalGlassSourceEnabled = staticCompositionLocalOf { true }

/** 玻璃画质档位（性能设置驱动）：只缩放光学成本，默认标准=当前观感，零回归。
 *  compositionLocalOf：档位变化只失效真正读它的玻璃卡，不波及整棵子树。 */
internal val LocalGlassQuality = compositionLocalOf { com.vliveconvert.app.service.GlassQuality.Standard }

/** 滚动期间临时降成本信号（已由设置开关 gating）：停手即恢复，玻璃观感不丢。
 *  compositionLocalOf：滚动起停是高频信号，static 版会让 provider 下整棵子树重组。 */
val LocalGlassScrollPaused = compositionLocalOf { false }

/** 滚动降成本作用域：任一滚动状态进行中即降档（设置键统一在此读取，各屏共用）。
 *  滚动状态的读取限制在本函数内——外层重页面（主列表/选择器）不随滚动起停重组。 */
@Composable
fun GlassScrollPauseScope(
    vararg scrollStates: ScrollableState,
    content: @Composable () -> Unit
) {
    val enabled = LocalContext.current
        .getSharedPreferences("vliveconvert", 0)
        .getBoolean("perf_pause_glass_scroll", false)
    val paused = enabled && scrollStates.any { it.isScrollInProgress }
    CompositionLocalProvider(LocalGlassScrollPaused provides paused, content = content)
}

/** 当前光学成本系数：blur/lens 缩放 + 是否色散。默认(标准+不滚动)=(1,1,true)。 */
@Composable
internal fun glassOptics(): Triple<Float, Float, Boolean> {
    val q = LocalGlassQuality.current
    val paused = LocalGlassScrollPaused.current
    val blur = q.blurScale * (if (paused) 0.5f else 1f)
    val lens = q.lensScale * (if (paused) 0.8f else 1f)
    val chromatic = q.chromatic && !paused
    return Triple(blur, lens, chromatic)
}

/** 玻璃面底色透明度（稳态四种形态，不要在转场里改它） */
internal fun glassSurfaceAlpha(dark: Boolean, dense: Boolean, liquid: Boolean): Float = when {
    dense && dark -> 0.78f
    dense -> 0.78f
    liquid -> if (dark) 0.60f else 0.46f
    dark -> 0.66f
    else -> 0.52f
}

/** 页面内容的采样源：有折射层时用 LayerBackdrop，否则退回 Haze */
@Composable
fun Modifier.glassBackdropSource(hazeState: HazeState): Modifier {
    val backdrop = LocalGlassBackdrop.current
    val enabled = LocalGlassSourceEnabled.current
    return if (backdrop != null && hazeAvailable() && enabled) this.layerBackdrop(backdrop)
           else this.glassHazeSource(hazeState)
}

/**
 * 带真实背景模糊的玻璃卡：Haze 负责采样/模糊，本组件负责白膜、高光与折射描边。
 * 背景层必须由调用方用 [glassHazeSource] 标记，且不能把本卡片包含进源里（避免反馈）。
 */
@Composable
fun HazeGlassCard(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    radius: Dp = 28.dp,
    contentPadding: PaddingValues = PaddingValues(10.dp),
    /** 弹窗等文字密集场景加一层膜，保证高亮照片透上来时仍可读 */
    dense: Boolean = false,
    /** 浮动 Dock 专用：更深的边缘透镜 + 跟随触点的镜面高光（「更液态」） */
    liquid: Boolean = false,
    /** 覆盖内部模糊半径：浮在**文字**上的浮层要压住底下的字（见 LensGlassCard）。
     *  名字带 Override 是为了避开 Haze 效果 DSL 里同名的 blurRadius 变量。 */
    blurRadiusOverride: Dp? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val backdrop = LocalGlassBackdrop.current
    if (backdrop != null && hazeAvailable()) {
        LensGlassCard(backdrop, modifier, radius, contentPadding, dense, liquid, blurRadiusOverride, content)
        return
    }
    val hazeEnabled = hazeAvailable()
    val dark = isDarkGlass()
    val shape = continuousShape(radius)
    val base = if (dark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White
    // 有真实模糊时白膜必须更薄，否则会把背景糊成一块白板
    val fillTop = base.copy(alpha = if (hazeEnabled) {
        // 深色主题要走「暗烟玻璃」：照片的高亮会透上来，浅色文字必须压暗底才能读。
        // 弹窗（dense）文字密集，比浮动 Dock 更不透明，避免背后大字透上来抢读。
        when {
            dense && dark -> 0.96f
            dense -> 0.92f
            dark -> 0.56f
            else -> 0.30f
        }
    } else {
        // 非硬件加速回退：浮动 Dock 会压在列表上，必须足够不透明才不露出底下文字
        if (dark) 0.92f else 0.88f
    })
    val fillBottom = base.copy(alpha = if (hazeEnabled) {
        when {
            dense && dark -> 0.94f
            dense -> 0.88f
            dark -> 0.42f
            else -> 0.10f
        }
    } else {
        if (dark) 0.80f else 0.74f
    })
    val edgeTop = Color.White.copy(alpha = if (dark) 0.26f else 0.95f)
    val edgeBottom = Color.White.copy(alpha = if (dark) 0.06f else 0.26f)
    Box(
        modifier
            // 回退路径也不加外投影：与硬件路径同一套观感
            // （参考表：阴影不要加，加了显脏；体积感靠白膜 + 高光 + 描边）
            .clip(shape)
    ) {
        if (hazeEnabled) {
            val (hazeBlurScale, _, _) = glassOptics()
            Box(Modifier.matchParentSize().hazeEffect(hazeState) {
                blurRadius = (if (dense) 40.dp else 24.dp) * hazeBlurScale
                noiseFactor = 0.05f
                tints = listOf(HazeTint(base.copy(alpha = if (dark) 0.20f else 0.06f)))
                fallbackTint = HazeTint(base.copy(alpha = if (dark) 0.72f else 0.62f))
            })
        }
        Box(Modifier.matchParentSize()
            .background(Brush.verticalGradient(listOf(fillTop, fillBottom))))
        Box(Modifier.matchParentSize().glassSheen(radius))
        Box(Modifier.matchParentSize().border(1.dp, Brush.verticalGradient(
            listOf(edgeTop, edgeBottom,
                Color.White.copy(alpha = if (dark) 0.10f else 0.55f))), shape))
        if (liquid) {
            Box(Modifier.matchParentSize().touchFollowGlow())
        }
        Column(Modifier.padding(contentPadding), content = content)
    }
}

/**
 * 折射版玻璃卡：Kyant0/Backdrop 把背景采样进 GraphicsLayer，
 * 再用 AGSL 按圆角矩形 SDF 做边缘压缩折射、色散与方向性高光。
 * 这是「玻璃 vs 塑料」的关键：只有模糊和白边时，背景只是被磨砂，没有光学变形。
 */
@Composable
private fun LensGlassCard(
    backdrop: LayerBackdrop,
    modifier: Modifier,
    radius: Dp,
    contentPadding: PaddingValues,
    dense: Boolean,
    liquid: Boolean,
    blurRadiusOverride: Dp?,
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = isDarkGlass()
    val shape = continuousShape(radius)
    val base = if (dark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White
    // 玻璃中心要留出显示背景的余量；文字密集的弹窗膜更厚
    val surfaceAlpha = glassSurfaceAlpha(dark, dense, liquid)
    // 画质档位/滚动降成本：只缩放光学强度，默认(1,1)与旧观感完全一致
    val (blurScale, lensScale, chromaticOn) = glassOptics()
    // 液态 Dock：边缘透镜更深（折射高度/位移更大）、更清澈（模糊更少）、高光更锐
    // 内部模糊：参考表 blur 1.2（>3 就变回毛玻璃）。
    // 但本项目的玻璃浮在**文字**列表与弹窗上，字要靠模糊压住才不至于透出来抢读：
    // - dense（弹窗，文字密集）保持 18dp：可读性优先
    // - liquid（浮动件）4dp：液态
    // - 其余（提示卡/列表卡，压在列表上）6dp：字形轮廓看不清，折射感还在
    // 调用方也能用 blurRadius 覆盖——浮在文字上的短浮层（撤销条）需要更高的模糊
    val blurRadius = (blurRadiusOverride ?: when {
        dense -> 18.dp
        liquid -> 4.dp
        else -> 6.dp
    }) * blurScale
    // 折射带按参考表取 60（弯得深 = 厚玻璃）；弹窗保持浅一点，免得内容变形难读
    val refractionHeight = when {
        dense -> 24.dp
        liquid -> 60.dp
        else -> 56.dp
    } * lensScale
    // 折射强度按参考表取 48（弯得狠，但不到「像厚透镜」的夸张档）
    val refractionAmount = when {
        dense -> 44.dp
        liquid -> 48.dp
        else -> 48.dp
    } * lensScale
    val highlight = if (dense) {
        Highlight.Plain.copy(width = 0.8.dp,
            alpha = if (dark) 0.28f else 0.36f)
    } else {
        Highlight.Default.copy(width = if (liquid) 1.5.dp else 1.2.dp,
            alpha = if (dark) (if (liquid) 0.60f else 0.52f)
                    else (if (liquid) 0.72f else 0.60f))
    }
    val innerShadow = InnerShadow(
        radius = if (dense) 18.dp else 12.dp,
        offset = DpOffset(0.dp, 3.dp),
        color = Color.Black.copy(alpha = if (dark) 0.22f else 0.10f)
    )
    // 不设外投影：参考表明确「阴影不要加，加了显脏」。
    // 体积感交给内阴影 + 折射带 + 细白边，浮在浅色壁纸上才不会糊出一片灰影。
    Box(
        modifier.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            effects = {
                vibrancy()
                blur(blurRadius.toPx())
                // lensScale=0（流畅档）整体跳过折射：零高度 SDF 无意义且可能产生 NaN
                if (lensScale > 0f) {
                    lens(
                        refractionHeight = refractionHeight.toPx(),
                        refractionAmount = refractionAmount.toPx(),
                        depthEffect = true,
                        chromaticAberration = chromaticOn && !dense
                    )
                }
                if (dense && !dark) {
                    colorControls(brightness = 0.06f, saturation = 1.15f)
                }
            },
            highlight = { highlight },
            innerShadow = { innerShadow },
            onDrawSurface = {
                drawRect(base.copy(alpha = surfaceAlpha))
                // 顶部湿面高光 + 底部厚度阴影，补足玻璃的「体积感」
                drawRect(Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (dark) 0.08f else 0.20f),
                        Color.Transparent),
                    startY = 0f, endY = size.height * 0.55f
                ))
                drawRect(Brush.verticalGradient(
                    listOf(Color.Transparent,
                        Color.Black.copy(alpha = if (dark) 0.10f else 0.05f)),
                    startY = size.height * 0.55f, endY = size.height
                ))
            }
        )
    ) {
        if (liquid) {
            Box(Modifier.matchParentSize().touchFollowGlow())
        }
        Column(Modifier.padding(contentPadding), content = content)
    }
}

/**
 * 应用内玻璃弹窗：不另开系统窗口，直接盖在当前页面上，
 * 因此弹窗玻璃可以采样并模糊它背后的真实内容（Haze 的 source 必须在同窗口内）。
 */
@Composable
fun GlassDialog(
    hazeState: HazeState,
    onDismissRequest: () -> Unit,
    title: String,
    confirmLabel: String? = null,
    onConfirm: (() -> Unit)? = null,
    dismissLabel: String? = null,
    onDismissAction: (() -> Unit)? = null,
    dismissOnBack: Boolean = true,
    dismissOnOutside: Boolean = true,
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = isDarkGlass()
    val reduceMotion = LocalReduceMotion.current
    val hapticFeedback = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val latestOnDismiss = rememberUpdatedState(onDismissRequest)
    val latestOnConfirm = rememberUpdatedState(onConfirm)
    val latestOnDismissAction = rememberUpdatedState(onDismissAction)
    var dismissing by remember { mutableStateOf(false) }
    // 入场动效：遮罩淡入 + 卡片弹簧轻微放大弹出（与相册面板同一弹簧手感）
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        if (reduceMotion) appear.snapTo(1f)
        else appear.animateTo(1f, MotionTokens.PanelRise)
    }
    // 退场与入场对称：先把卡片收回再真正关闭，父层状态在动画结束后才翻转，
    // 弹窗不会「啪」地闪没。所有关闭路径（按钮 / 遮罩 / 返回键）都走这里。
    val dismissThen: (() -> Unit) -> Unit = { action ->
        if (!dismissing) {
            dismissing = true
            scope.launch {
                if (reduceMotion) appear.snapTo(0f)
                else appear.animateTo(0f, tween(140, easing = FastOutLinearInEasing))
                action()
                // 动作可能拒绝关闭（例如校验失败要留在原地）：等一帧确认自己是否已被
                // 移出组合，还在就淡回来——否则会留下看不见却吞掉所有点击的遮罩
                withFrameNanos { }
                if (reduceMotion) appear.snapTo(1f)
                else appear.animateTo(1f, MotionTokens.PanelRise)
                dismissing = false
            }
        }
    }
    val requestDismiss: () -> Unit = { dismissThen { latestOnDismiss.value() } }
    BackHandler(enabled = dismissOnBack) { requestDismiss() }
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            // 遮罩透明度必须在 draw 期读：写在组合期（background(alpha = … * appear.value)）
            // 会让弹窗进/出场每帧重组整棵子树（卡片含 drawBackdrop、正文、按钮）
            .drawBehind {
                drawRect(Color.Black.copy(alpha = (if (dark) 0.52f else 0.28f) * appear.value))
            }
            .imePadding()
            .then(if (dismissOnOutside) Modifier.pointerInput(Unit) {
                detectTapGestures { requestDismiss() }
            } else Modifier),
        contentAlignment = Alignment.Center
    ) {
        HazeGlassCard(
            hazeState = hazeState,
            modifier = Modifier
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .heightIn(max = maxHeight * 0.82f)
                .graphicsLayer {
                    val p = appear.value
                    scaleX = 0.92f + 0.08f * p
                    scaleY = 0.92f + 0.08f * p
                    alpha = p
                }
                // 吃掉落在卡片空白处的点击，避免穿透到遮罩触发关闭
                .pointerInput(Unit) { detectTapGestures { } },
            radius = 28.dp,
            contentPadding = PaddingValues(20.dp),
            dense = true
        ) {
            Column(
                Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    title,
                    style = TextStyle(fontSize = 19.sp, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface),
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(10.dp))
                ProvideTextStyle(TextStyle(fontSize = 14.sp, lineHeight = 21.sp,
                    color = MaterialTheme.colorScheme.onSurface)) {
                    content()
                }
            }
            if (confirmLabel != null || dismissLabel != null) {
                Spacer(Modifier.height(18.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (dismissLabel != null) {
                        GlassDialogSecondaryButton(dismissLabel) {
                            dismissThen {
                                latestOnDismissAction.value?.invoke()
                                    ?: latestOnDismiss.value()
                            }
                        }
                        Spacer(Modifier.width(6.dp))
                    }
                    if (confirmLabel != null) {
                        GlassDialogPrimaryButton(confirmLabel, enabled = !dismissing) {
                            if (!dismissing) {
                                latestOnConfirm.value?.let { action ->
                                    hapticFeedback.performHapticFeedback(HapticFeedbackType.Confirm)
                                    dismissThen { action() }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassDialogPrimaryButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val contentColor = if (primary.luminance() > 0.42f)
        MaterialTheme.colorScheme.onPrimary else Color.White
    val interaction = remember { MutableInteractionSource() }
    val pressScale by rememberPressWobble(interaction, pressedScale = 0.97f)
    Box(
        Modifier
            .graphicsLayer {
                scaleX = pressScale.x.value
                scaleY = pressScale.y.value
                alpha = if (enabled) 1f else 0.55f
            }
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .shadow(10.dp, CircleShape, clip = false,
                ambientColor = primary.copy(alpha = 0.35f),
                spotColor = primary.copy(alpha = 0.28f))
            .background(Brush.verticalGradient(listOf(
                lerp(primary, Color.White, 0.18f), primary)))
            .border(1.dp, Color.White.copy(alpha = 0.60f), CircleShape)
            .clickableNoRipple(onClick, interaction, enabled)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
            color = contentColor))
    }
}

@Composable
private fun GlassDialogSecondaryButton(text: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressScale by rememberPressWobble(interaction, pressedScale = 0.98f)
    Box(
        Modifier
            .graphicsLayer {
                scaleX = pressScale.x.value
                scaleY = pressScale.y.value
            }
            .heightIn(min = 48.dp)
            .clip(CircleShape)
            .clickableNoRipple(onClick, interaction)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurfaceVariant))
    }
}

/** 玻璃卡片：用于提示组、设置分组、底部 Dock */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    radius: Dp = 24.dp,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = continuousShape(radius)
    Box(modifier.glassSurface(radius)) {
        Box(Modifier.matchParentSize().glassSheen())
        Box(Modifier.matchParentSize().glassBottomShade())
        Column(Modifier.padding(contentPadding), content = content)
    }
}

/** 只有玻璃底、内容自己排（例如整块可滚动列表） */
@Composable
fun GlassPanel(modifier: Modifier = Modifier, radius: Dp = 24.dp) {
    Box(modifier.glassSurface(radius)) {
        Box(Modifier.matchParentSize().glassSheen())
        Box(Modifier.matchParentSize().glassBottomShade())
    }
}

/**
 * 玻璃进度条：内凹玻璃槽 + 主题渐变填充 + 转换中持续流动的高光。
 * M3 默认进度条是平涂色块，压在玻璃底上像贴纸；这条与液态语言同源。
 */
@Composable
fun GlassProgressBar(
    progress: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp,
    active: Boolean = false,
    finished: Boolean = false
) {
    val dark = isDarkGlass()
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val success = statusColors.success
    val reduceMotion = LocalReduceMotion.current
    val fillEnd = if (finished) success else tertiary
    // 只把相位记成 State，在 draw 阶段读取：高光每帧只重画，不重组整条底栏
    // 减少动效：不做流动高光，静态渐变即可
    val phase = if (active && !LocalReduceMotion.current) {
        rememberInfiniteTransition(label = "progressSheen").animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing)),
            label = "progressSheenPhase"
        )
    } else null
    // 完成时一次白色闪光：数字停在 100% 之前先「亮一下」。
    // 减少动效：直接跳过闪光（静态渐变已足够表达完成态）
    val flash = remember { Animatable(0f) }
    LaunchedEffect(finished) {
        if (finished && !reduceMotion) {
            flash.snapTo(0.55f)
            flash.animateTo(0f, tween(380, easing = FastOutLinearInEasing))
        }
    }
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.20f else 0.10f))
            .border(1.dp, Color.White.copy(alpha = if (dark) 0.10f else 0.50f), CircleShape)
            .semantics {
                progressBarRangeInfo =
                    ProgressBarRangeInfo(progress.coerceIn(0f, 1f), 0f..1f)
            }
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val corner = size.height / 2f
            val filled = size.width * progress.coerceIn(0f, 1f)
            if (filled <= 0f) return@Canvas
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(primary, fillEnd),
                    startX = 0f,
                    endX = size.width.coerceAtLeast(1f)
                ),
                size = Size(filled, size.height),
                cornerRadius = CornerRadius(corner)
            )
            // 流动高光只裁在填充段内，进度条不会「自己长出一条尾巴」
            if (phase != null) {
                val band = size.width * 0.38f
                val x = (size.width + band) * phase.value - band
                clipRect(0f, 0f, filled, size.height) {
                    drawRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent,
                                Color.White.copy(alpha = 0.45f), Color.Transparent),
                            startX = x, endX = x + band
                        ),
                        topLeft = Offset(x, 0f),
                        size = Size(band, size.height)
                    )
                }
                // 推进端一颗高光点，像液体在前面走
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = corner * 0.55f,
                    center = Offset(filled - corner, corner)
                )
            }
            if (flash.value > 0f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = flash.value),
                    size = Size(filled, size.height),
                    cornerRadius = CornerRadius(corner)
                )
            }
        }
    }
}

/** 转换中的不确定进度：玻璃轨道里一段主题渐变光带循环掠过 */
@Composable
fun GlassIndeterminateBar(modifier: Modifier = Modifier, height: Dp = 3.dp) {
    val dark = isDarkGlass()
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val track: @Composable androidx.compose.foundation.layout.BoxScope.(Float) -> Unit = { phaseValue ->
        Canvas(Modifier.fillMaxSize()) {
            val seg = size.width * 0.34f
            val x = (size.width + seg) * phaseValue - seg
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, primary.copy(alpha = 0.9f),
                        tertiary.copy(alpha = 0.9f), Color.Transparent),
                    startX = x, endX = x + seg
                ),
                topLeft = Offset(x, 0f),
                size = Size(seg, size.height)
            )
        }
    }
    if (LocalReduceMotion.current) {
        // 静态分支：固定位置的一段光带（不建 infinite transition，零帧消耗）
        Box(
            modifier
                .fillMaxWidth()
                .height(height)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.18f else 0.08f))
                .semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }
        ) {
            track(0.22f)
        }
        return
    }
    val phase = rememberInfiniteTransition(label = "indeterminate").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1250, easing = LinearEasing)),
        label = "indeterminatePhase"
    )
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.18f else 0.08f))
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate }
    ) {
        track(phase.value)
    }
}

/**
 * 玻璃输入框：12dp 圆角的内嵌玻璃槽。
 * 替代 M3 浮标签输入框——后者的直角、浮动标签压边线与整体圆角语言不相容。
 */
@Composable
fun GlassTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    /** 读屏声明（如「搜索照片」「输出目录」）：placeholder 是独立 Text，读屏得不到字段语义 */
    contentDescription: String? = null,
    imeAction: ImeAction = ImeAction.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default
) {
    val dark = isDarkGlass()
    val shape = continuousShape(12.dp)
    val hintColor = MaterialTheme.colorScheme.onSurfaceVariant
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
        keyboardActions = keyboardActions,
        textStyle = TextStyle(fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.onSurface.copy(
                alpha = if (dark) 0.08f else 0.05f))
            .border(1.dp, Color.White.copy(alpha = if (dark) 0.14f else 0.60f), shape)
            .padding(horizontal = 14.dp, vertical = 13.dp)
            .semantics { contentDescription?.let { this.contentDescription = it } },
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) {
                    Text(placeholder, style = TextStyle(fontSize = 15.sp, color = hintColor))
                }
                inner()
            }
        }
    )
}

/**
 * 底部淡出：滚动内容进入浮动底栏区域时渐隐。
 *
 * 用 DstOut 抹掉内容自身的 alpha，而不是盖一层色——底下是玻璃面板，
 * 盖色会糊成一块脏底，抹 alpha 才能让面板的玻璃自然透出来。
 * 代价是一层离屏缓冲（只在列表这一个节点上）。
 *
 * @param rampPx 渐隐斜坡长度（渐变带）
 * @param solidFromBottomPx 从节点底边往上量、到这里开始**完全**抹掉；
 *        传「节点底边 − Dock 顶边」即可让内容在 Dock 上沿之前彻底消失，
 *        底栏下沿和导航栏之间就不会再露出半行文字
 */
fun Modifier.fadeOutTail(rampPx: Float, solidFromBottomPx: Float): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val ramp = rampPx.coerceIn(0f, size.height)
        val solid = solidFromBottomPx.coerceIn(0f, size.height)
        val top = size.height - solid - ramp
        // top <= 0：节点本身就没伸进浮层区域（条目少、面板只包住内容），
        // 这时不该淡出——硬画会把整块内容抹掉
        if (top > 0f) {
            // 只抹底部的这一条：drawRect 默认铺满整个节点，而渐变在 endY 之外会
            // 钳到最后一个色标（全黑 = 全擦），所以 rect 要显式从 top 开始画。
            // 渐变方向必须是 透明 → 全黑：反着写就成了「上沿立刻消失、到屏幕底又冒出来」
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to Color.Black,
                    startY = top,
                    endY = top + ramp
                ),
                topLeft = Offset(0f, top),
                size = Size(size.width, size.height - top),
                blendMode = BlendMode.DstOut
            )
        }
    }

/** 发丝分隔线（玻璃上不能用实色线，会显脏） */
@Composable
fun GlassDivider(startInset: Dp = 0.dp, endInset: Dp = 0.dp, modifier: Modifier = Modifier) {
    val dark = isDarkGlass()
    Row(modifier.fillMaxWidth().padding(start = startInset, end = endInset)) {
        Box(Modifier.weight(1f).height(0.7.dp).background(Brush.horizontalGradient(
            listOf(Color.Transparent,
                Color.White.copy(alpha = if (dark) 0.14f else 0.75f),
                Color.Transparent))))
    }
}

/**
 * 玻璃图标磁贴：二级页的图标底座。
 * 方圆角（squircle 感）而不是整圆——整圆在列表里显得像贴纸，
 * 磁贴才能和卡片的圆角语言对齐；彩色字形落在淡色玻璃上。
 */
@Composable
fun GlassIconTile(
    size: Dp = 34.dp,
    tint: Color? = null,
    modifier: Modifier = Modifier,
    cornerFraction: Float = 0.26f,
    /**
     * 点击热区边长（默认 48dp 无障碍下限）。
     * 热区是**溢出**布局的透明代理，并排两个磁贴时 48dp 热区会互相压住对方的图标，
     * 命中落到后绘制的那个上——密集行里要按间距收小（见 ConvertItemRow）。
     */
    hitBox: Dp = 48.dp,
    /** 点击语义挂到 48dp 触控代理上（传入后内层图标应传 null，避免读屏重复播报） */
    contentDescription: String? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = isDarkGlass()
    val interaction = remember { MutableInteractionSource() }
    val scale by rememberPressWobble(interaction, pressedScale = 0.92f)
    // 圆角并入全局体系：磁贴 = min(12dp, 34%)，与缩略图(12dp)同心于 24dp 卡片；
    // cornerFraction >= 0.5 表示显式要圆（播放角标等圆形语义）
    val shape = if (cornerFraction >= 0.5f) CircleShape
                else continuousShape(minOf(12.dp, size * cornerFraction))
    val top = if (tint != null) tint.copy(alpha = if (dark) 0.34f else 0.26f)
              else Color.White.copy(alpha = if (dark) 0.16f else 0.72f)
    val bottom = if (tint != null) tint.copy(alpha = if (dark) 0.12f else 0.08f)
                 else Color.White.copy(alpha = if (dark) 0.08f else 0.34f)
    val edgeTop = Color.White.copy(alpha = if (dark) 0.28f else 0.95f)
    val edgeBottom = Color.White.copy(alpha = if (dark) 0.06f else 0.30f)
    val tile = Modifier
        .size(size)
        .graphicsLayer {
            scaleX = scale.x.value
            scaleY = scale.y.value
        }
        .shadow(8.dp, shape, clip = false,
            ambientColor = Color.Black.copy(alpha = 0.12f),
            spotColor = Color.Black.copy(alpha = 0.08f))
        .clip(shape)
        .background(Brush.verticalGradient(listOf(top, bottom)))
        .border(1.dp, Brush.verticalGradient(listOf(edgeTop, edgeBottom)), shape)
    // 外层占位 = 视觉尺寸（布局不因热区扩张而移动）；点击命中走居中的 48dp
    // 透明代理，溢出部分仍可命中（祖先无 clip）。按压缩放经同一 interactionSource。
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(tile, contentAlignment = Alignment.Center) {
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                listOf(Color.White.copy(alpha = if (dark) 0.06f else 0.22f),
                    Color.Transparent), endY = 70f)))
            Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                listOf(Color.Transparent,
                    Color.Black.copy(alpha = if (dark) 0.10f else 0.04f)),
                startY = 40f)))
            content()
        }
        if (onClick != null) {
            Box(
                Modifier
                    .requiredSize(hitBox.coerceAtLeast(size))
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                        onClick = onClick
                    )
                    .semantics {
                        role = Role.Button
                        contentDescription?.let { this.contentDescription = it }
                    }
            )
        }
    }
}

/** 玻璃圆钮：播放角标等「圆形语义」的场景（视频标记、圆形开关底座） */
@Composable
fun GlassCircle(
    size: Dp = 32.dp,
    tint: Color? = null,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    GlassIconTile(
        size = size, tint = tint, modifier = modifier,
        cornerFraction = 0.5f, onClick = onClick, content = content
    )
}


/**
 * 图标的**光学重心**修正。
 *
 * Material 图标的字形边界框 ≠ 视觉重心：PlayArrow 的三角质量偏左、
 * Check 偏右下、ArrowBack 的箭头偏左、LocationOn 的钉头偏下……
 * 几何居中（Box 的 Alignment.Center）会让这些图标看着「歪」。
 *
 * 数值**由 `tools/measure_icon_optical.py` 离线量测得出**：离屏渲染纯图标条 →
 * 按像素求墨迹的 alpha 加权质心 → 取质心修正的 5~7 成（封顶 8%）。
 * 质心修正对三角类字形会过冲（PlayArrow 纯质心理论修正高达 16.7%），
 * 所以打折取用；PlayArrow 实测 1.6% → 取 1.2%（经探针目视复核后略收）。
 * 目视复核见 `IconOpticalDiagnosticTest` 的探针图
 * （app/build/ui-shots/icon-optical.png：左＝几何居中，右＝修正后）。
 *
 * 按 **name 的最后一段**匹配而不是按对象、也不是整个 name：
 * 页面用的是 `Icons.AutoMirrored.Filled.ArrowBack`，它的 name 是
 * `"AutoMirrored.Filled.ArrowBack"`——按整个 name 或按对象都匹配不上，
 * 返回箭头会**静默地拿到 0 偏移**（页面照常渲染，看不出异常）。
 * 取最后一段后，普通与 AutoMirrored 两种变体都能命中。
 *
 * 正 = 右 / 上。没有收录的字形一律不偏移（偏了比不偏更糟）。
 */
private fun opticalShift(icon: ImageVector): Pair<Float, Float> =
    when (icon.name.substringAfterLast('.')) {
    "PlayArrow" -> 0.012f to 0f       // 质心偏左 1.6% → 右移
    "Check" -> -0.003f to -0.019f      // 质心偏右下 → 左上
    "ArrowBack" -> 0.026f to 0f       // 质心偏左 5.3% → 右移
    "ArrowForward" -> -0.026f to 0f   // 与 ArrowBack 镜像：箭头在右 → 左移
    "LocationOn" -> 0f to 0.026f       // 质心偏下 5.3% → 上移
    "Delete" -> 0f to -0.007f          // 质心偏下 1.3% → 上移
    "Refresh" -> -0.008f to 0.013f     // 质心偏右下 → 左上
    "Share" -> -0.029f to 0f           // 质心偏右 5.8% → 左移
    // Close 实测居中（质心偏移 0.2%），不需要修正，故不入表——
    // 表里只留「有修正量」的条目，避免读不到的假条目
    else -> 0f to 0f
}

/**
 * 图标按视觉重心微调的**物理**偏移量（dp）。
 *
 * 用物理量而不是相对量，是因为方向语义容易翻车：
 * - `Modifier.offset` 走 `placeRelative`，RTL 下正 x 会物理左移；
 * - AutoMirrored 字形（返回/前向箭头）在 RTL 下**整体镜像**，它的重心也跟着镜像。
 * 两者叠加时很容易翻两次、又或一次都没翻。
 * 所以这里直接给**物理**位移（由 graphicsLayer 的 translationX 施加），语义无歧义。
 *
 * RTL 规则只有一条：**镜像字形在 RTL 下把水平方向反过来**（字形翻了，重心也翻了）；
 * 非镜像字形（PlayArrow / Check / LocationOn…）在 RTL 下字形不变，物理偏移方向也不变。
 * 应用声明了 `android:supportsRtl="true"`，这条路径是真的会生效的。
 */
fun opticalOffset(icon: ImageVector, iconSize: Dp, ltr: Boolean = true): DpOffset {
    val (dx, dy) = opticalShift(icon)
    val mirrored = icon.name.startsWith("AutoMirrored.")
    val x = if (mirrored && !ltr) -dx else dx
    return DpOffset(iconSize * x, iconSize * dy)
}

/** 把图标按视觉重心微调：几何居中看着歪的那些用它补正。 */
@Composable
fun Modifier.opticalCenter(icon: ImageVector, iconSize: Dp): Modifier {
    val ltr = LocalLayoutDirection.current == LayoutDirection.Ltr
    val off = opticalOffset(icon, iconSize, ltr)
    val density = LocalDensity.current
    val dx = with(density) { off.x.toPx() }
    val dy = with(density) { off.y.toPx() }
    // absoluteOffset：Compose 自带的**物理**位移（忽略布局方向），且是纯布局修饰符，
    // 不建渲染层——长列表里每个图标一个 LayerGraphicsLayer 会累积成百上千个节点。
    // 命中区随偏移一起移动，点击位置与视觉一致。
    return this.absoluteOffset(x = off.x, y = off.y)
}

/** 玻璃图标按钮（返回、齿轮、添加）：方圆角磁贴，与卡片圆角同语言 */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    GlassIconTile(
        size = size, modifier = modifier, onClick = onClick,
        contentDescription = contentDescription
    ) {
        // 描述挂在 48dp 触控代理上，内层图标置 null 避免读屏重复播报
        val iconSize = size * 0.45f
        Icon(icon, contentDescription = null, tint = tint,
            modifier = Modifier.size(iconSize).opticalCenter(icon, iconSize))
    }
}

/** 高光玻璃主按钮：上亮下深的主题色渐变 + 顶部反光 + 彩色辉光 */
@Composable
fun GlossyButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    /** 主按钮没有可用目标时（如未选任何照片）压暗并停用点击，而不是换一个灰色按钮 */
    enabled: Boolean = true
) {
    val primary = MaterialTheme.colorScheme.primary
    // 深色主题的 primary 是浅薰衣草色：若仍用白字，对比度只有 ~1.5:1。
    // onPrimary 在浅色主题是白、深色主题是深藏青，正好是对 primary 的对比配对。
    val contentColor = if (primary.luminance() > 0.42f)
        MaterialTheme.colorScheme.onPrimary else Color.White
    val top = lerp(primary, Color.White, 0.18f)
    val bottom = lerp(primary, Color.Black, 0.12f)
    val interaction = remember { MutableInteractionSource() }
    val scale by rememberPressWobble(interaction, pressedScale = 0.975f)
    Box(
        modifier
            .fillMaxWidth()
            .height(54.dp)
            .graphicsLayer {
            scaleX = scale.x.value
            scaleY = scale.y.value
            alpha = if (enabled) 1f else 0.45f
        }
            .shadow(18.dp, CircleShape, clip = false,
                ambientColor = primary.copy(alpha = 0.42f),
                spotColor = primary.copy(alpha = 0.34f))
            .clip(CircleShape)
            .background(Brush.verticalGradient(listOf(top, bottom)))
            .border(1.dp, Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.85f), Color.White.copy(alpha = 0.18f))), CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interaction,
                indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.28f), Color.Transparent), endY = 110f)))
        Text(text, style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.2.sp, color = contentColor))
    }
}

/** 玻璃次级按钮（取消转换这类破坏性但非主路径的动作） */
@Composable
fun GlassOutlineButton(
    text: String,
    onClick: () -> Unit,
    color: Color = MaterialTheme.colorScheme.error,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val scale by rememberPressWobble(interaction, pressedScale = 0.975f)
    Box(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .graphicsLayer {
            scaleX = scale.x.value
            scaleY = scale.y.value
        }
            .clip(CircleShape)
            .background(color.copy(alpha = 0.10f))
            .border(1.dp, color.copy(alpha = 0.28f), CircleShape)
            .clickable(
                role = Role.Button,
                interactionSource = interaction,
                indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        // 单行约束：胶囊按钮高度固定 48dp，文本换行会把按钮撑破 Dock（真机截图
        // 实锤过「修复所选（3）」换行溢出）——超长由调用方缩短文案解决，组件兜底不换行
        Text(text, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium,
            color = color), maxLines = 1)
    }
}

// ---- 文本样式（随主题取色） ----

@Composable
fun glassTitleStyle(): TextStyle = TextStyle(
    fontSize = DesignTokens.AppTitle, fontWeight = FontWeight.Bold,
    letterSpacing = DesignTokens.AppTitleTracking,
    color = MaterialTheme.colorScheme.onBackground)

@Composable
fun glassSubtitleStyle(): TextStyle = TextStyle(
    fontSize = DesignTokens.Body, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun glassSectionLabelStyle(): TextStyle = TextStyle(
    fontSize = DesignTokens.SectionLabel, fontWeight = FontWeight.SemiBold,
    color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
fun glassRowTitleStyle(): TextStyle = TextStyle(
    fontSize = DesignTokens.RowTitle, fontWeight = FontWeight.SemiBold,
    color = MaterialTheme.colorScheme.onSurface)

@Composable
fun glassRowSubStyle(): TextStyle = TextStyle(
    fontSize = DesignTokens.BodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** 供设置页/选择器复用的玻璃胶囊（菜单、相册切换） */
@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable RowScope.() -> Unit
) {
    // 点击态：布局高度即触控热区（无障碍下限 48dp），视觉胶囊在容器内居中，
    // 高度差由上下留白吸收；不点击时保持 34dp 的紧凑视觉
    val height = if (onClick != null) DesignTokens.InteractiveMinHeight else DesignTokens.PillHeight
    Box(modifier.height(height), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .height(DesignTokens.PillHeight)
                .glassSurface(radius = DesignTokens.PillRadius)
                .then(if (onClick != null) Modifier.clickable(
                    onClick = onClick, indication = null,
                    interactionSource = remember { MutableInteractionSource() })
                else Modifier),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.matchParentSize().glassSheen(DesignTokens.PillRadius))
            Row(Modifier.padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically,
                content = content)
        }
    }
}
