package com.vliveconvert.app.ui.dock


import androidx.compose.animation.core.Animatable
import com.vliveconvert.app.ui.motion.MotionTokens
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.ImageVector.Builder
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.zIndex
import com.vliveconvert.app.ui.LocalReduceMotion
import com.vliveconvert.app.ui.EaseOutStrong
import com.vliveconvert.app.ui.isDarkGlass
import com.vliveconvert.app.ui.theme.DesignTokens
import com.vliveconvert.app.ui.theme.statusColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class Slot { Pick, Convert, Settings }

private const val SLOT_COUNT = 3


/** 选择照片：自绘相册图标（core 图标集没有 Image/Photo）。 */
private val PickPhotoIcon: ImageVector = ImageVector.Builder(
    name = "PickPhoto",
    defaultWidth = 24.dp,
    defaultHeight = 24.dp,
    viewportWidth = 24f,
    viewportHeight = 24f
).apply {
    path(
        fill = null,
        stroke = SolidColor(Color.Black),
        strokeLineWidth = 1.7f,
        strokeLineCap = StrokeCap.Round,
        strokeLineJoin = StrokeJoin.Round
    ) {
        moveTo(5f, 4f)
        lineTo(19f, 4f)
        quadTo(21f, 4f, 21f, 6f)
        lineTo(21f, 18f)
        quadTo(21f, 20f, 19f, 20f)
        lineTo(5f, 20f)
        quadTo(3f, 20f, 3f, 18f)
        lineTo(3f, 6f)
        quadTo(3f, 4f, 5f, 4f)
        close()
        moveTo(3.5f, 17f)
        lineTo(8.5f, 12f)
        lineTo(12.5f, 16f)
        lineTo(15.5f, 13f)
        lineTo(20.5f, 18f)
        moveTo(9.5f, 8.6f)
        arcTo(1.1f, 1.1f, 0f, true, true, 7.3f, 8.6f)
        arcTo(1.1f, 1.1f, 0f, true, true, 9.5f, 8.6f)
    }
}.build()

/**
 * 主界面液态玻璃底栏：三槽 + 按住冒出的可拖动玻璃透镜。
 *
 * 透镜在内容**上方**：按住时盖住底栏，内部重绘一份放大的底栏内容（图标/主键一起放大），
 * 同时保留 Backdrop 的真实折射 + 一圈 RGB 色散彩虹边；手势是直接跟手（越界橡皮筋阻尼），
 * 松手一次轻微回弹即定（不长荡），收缩与回位并发、退场比入场快。
 */
@Composable
internal fun LiquidDock(
    pendingCount: Int,
    isConverting: Boolean,
    finishedBeat: Boolean,
    progress: Float,
    onPick: () -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val reduceMotion = LocalReduceMotion.current
    val scope = rememberCoroutineScope()

    val dockHeight = 72.dp
    val lensMaxWidth = 104.dp
    val lensMaxHeight = 82.dp
    val totalHeight = dockHeight + 26.dp
    val dockCenterY = totalHeight - dockHeight / 2
    val rowInset = 8.dp
    val minLensX = with(density) {
        (lensMaxWidth / 2 - rowInset - 16.dp + 4.dp).toPx()
    }

    var lensX by remember { mutableFloatStateOf(0f) } // px，行内容坐标系
    val lensAmount = remember { Animatable(0f) }
    var releaseJob by remember { mutableStateOf<Job?>(null) }
    val centers = remember { mutableStateListOf(0f, 0f, 0f) }
    var pressed by remember { mutableStateOf(false) }
    var dragVelocity by remember { mutableFloatStateOf(0f) }
    var dockWidthPx by remember { mutableFloatStateOf(0f) }

    val convertEnabled = isConverting || (pendingCount > 0 && !finishedBeat)
    val pickEnabled = !isConverting
    val enabled = booleanArrayOf(pickEnabled, convertEnabled, true)

    // 写成 lambda 而不是本地 fun：本地函数不能当值传给 rememberUpdatedState
    val actionFor: (Slot) -> Unit = { slot ->
        when (slot) {
            Slot.Pick -> if (pickEnabled) onPick()
            Slot.Convert -> when {
                isConverting -> onCancel()
                pendingCount > 0 && !finishedBeat -> onStart()
                else -> onPick()
            }
            Slot.Settings -> onSettings()
        }
    }

    fun nearest(x: Float, slots: BooleanArray): Int {
        var best = 1
        var bestDistance = Float.MAX_VALUE
        for (i in 0 until SLOT_COUNT) {
            if (!slots[i]) continue
            val d = abs(centers[i] - x)
            if (d < bestDistance) {
                bestDistance = d
                best = i
            }
        }
        return best
    }

    // 手势协程长驻（pointerInput 键固定为 Unit）：转换中每完成一项 pendingCount 就变，
    // 若把它当键，按住的透镜会被取消重启，pressed 停在 true、lensAmount 停在 1f，
    // 透镜就一直挂在屏幕上直到下次按压——而「拖透镜去取消转换」正是转换中的主路径。
    // 手势内要读的动态值改由 rememberUpdatedState 提供最新快照。
    val enabledState = rememberUpdatedState(enabled)
    val actionForState = rememberUpdatedState(actionFor)
    val reduceMotionState = rememberUpdatedState(reduceMotion)

    LaunchedEffect(centers[1]) {
        if (!pressed && centers[1] > 0f && lensAmount.value < 0.01f && lensX <= 0f) {
            lensX = centers[1]
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(totalHeight)
            .onGloballyPositioned { dockWidthPx = it.size.width.toFloat() }
    ) {
        // ① 底栏玻璃（内容下方，真实折射页面背景）
        LiquidGlassBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(dockHeight)
                .align(Alignment.BottomCenter),
            radius = dockHeight / 2,
            optics = LiquidGlassOptics(
                // 参考表标定：折射带 60（弯得深）、强度 48（弯得狠）、色散开
                strength = 48.dp, chroma = 12.dp, band = 60.dp,
                tint = if (isDarkGlass()) 0.16f else 0.12f
            ),
            // 底栏压在文字列表上：4dp 是「字形轮廓看不清、但折射感还在」的下限。
            // 走默认的 1.5dp 会让列表标题透上来（液态但脏），走旧的 10~14dp 又变回毛玻璃。
            blurRadius = 4.dp
        )

        // ② 三槽内容（手势在内容层，透镜浮在上面不拦截触摸）
        Box(
            Modifier
                .fillMaxWidth()
                .height(dockHeight)
                .align(Alignment.BottomCenter)
                .zIndex(1f)
                .padding(rowInset)
                .pointerInput(Unit) {
                    try {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        val maxLensX = (size.width - minLensX).coerceAtLeast(minLensX)
                        releaseJob?.cancel()
                        pressed = true
                        dragVelocity = 0f
                        // 视觉对齐：按下时透镜先对准最近的槽位中心，而不是手指原始 x
                        val pressedSlot = nearest(startX, enabledState.value)
                        lensX = centers[pressedSlot].coerceIn(minLensX, maxLensX)
                        scope.launch {
                            lensAmount.animateTo(
                                1f,
                                if (reduceMotionState.value) snap()
                                // 放大镜要「啪」地弹出，不是果冻：接近临界阻尼 + 高刚度，
                                // 轻微回弹一次即定（0.66/460 会荡两三下，手感发飘）
                                else MotionTokens.DockLensEnter
                            )
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)

                        var dragged = false
                        var lastX = startX
                        var lastAt = down.uptimeMillis.toFloat()
                        var hoverSlot = nearest(startX, enabledState.value)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            val x = change.position.x
                            if (abs(x - startX) > viewConfiguration.touchSlop) dragged = true
                            val now = change.uptimeMillis.toFloat()
                            val dt = ((now - lastAt) / 1000f).coerceAtLeast(0.001f)
                            dragVelocity = dragVelocity * 0.65f +
                                ((x - lastX) / dt) * 0.35f
                            lastX = x
                            lastAt = now
                            // 越界按 1/3 跟手：像被橡皮筋拽住，而不是撞上隐形墙
                            // （iOS 列表边界的手感）；回弹由松手弹簧自动收回界内
                            lensX = when {
                                x < minLensX -> minLensX - (minLensX - x) / 3f
                                x > maxLensX -> maxLensX + (x - maxLensX) / 3f
                                else -> x
                            }
                            val hovered = nearest(x, enabledState.value)
                            if (hovered != hoverSlot) {
                                hoverSlot = hovered
                                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            change.consume()
                        }

                        pressed = false
                        val target = nearest(lastX, enabledState.value)
                        val targetX = centers[target]
                        val velocity = dragVelocity
                        if (reduceMotionState.value) {
                            lensX = targetX
                            scope.launch { lensAmount.snapTo(0f) }
                        } else {
                            releaseJob = scope.launch {
                                animate(
                                    initialValue = lensX,
                                    targetValue = targetX,
                                    // 0.55/300 是「果冻荡回」：快速轻甩后透镜来回晃好几秒。
                                    // 提到 0.75/380：一次轻微回弹即定，带速度也稳
                                    animationSpec = MotionTokens.DockLensRelease,
                                    // 钳制极端甩速：再快也只按这个上限衰减，避免过冲环
                                    initialVelocity = velocity.coerceIn(-3000f, 3000f)
                                ) { v, _ -> lensX = v }
                            }
                            // 收缩与回位**并发**（此前 delay(70) 顺序执行：松手后要等回位
                            // 走完再等 70ms 才收，离场比入场慢近三倍——「赖着不走」的根源）。
                            // 0.80/480：约 200ms 收完，比入场更快，退场干脆
                            scope.launch {
                                lensAmount.animateTo(
                                    0f,
                                    MotionTokens.DockLensCollapse
                                )
                            }
                        }
                        if (!dragged) {
                            val slot = slotAt(startX, centers)
                            if (slot != null) {
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                actionForState.value(slot)
                            }
                        } else {
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            if (enabledState.value[target] && target != Slot.Convert.ordinal) {
                                actionForState.value(Slot.entries[target])
                            }
                        }
                    }
                    } finally {
                        // awaitEachGesture 正常不会返回，只有协程被取消/异常时才走到这里：
                        // 不能把透镜留在按下态（pressed 停 true、lensAmount 停 1f）
                        if (pressed) {
                            pressed = false
                            if (lensAmount.value > 0f) {
                                scope.launch {
                                    lensAmount.animateTo(0f, MotionTokens.DockLensCollapse)
                                }
                            }
                        }
                    }
                }
        ) {
            DockRowContent(
                modifier = Modifier.fillMaxSize(),
                pendingCount = pendingCount,
                isConverting = isConverting,
                finishedBeat = finishedBeat,
                progress = progress,
                pickEnabled = pickEnabled,
                convertEnabled = convertEnabled,
                onPick = onPick,
                onStart = onStart,
                onCancel = onCancel,
                onSettings = onSettings,
                onCenter = { index, center -> centers[index] = center }
            )
        }

        // ③ 透镜：内容上方，内部重绘放大的底栏 + 彩虹色散边
        LensOverlay(
            lensX = lensX,
            lensAmount = lensAmount.value,
            dragVelocity = dragVelocity,
            dockCenterY = dockCenterY,
            rowInset = rowInset,
            rowWidthPx = dockWidthPx - with(density) { rowInset.toPx() } * 2f,
            rowTopPx = with(density) { (totalHeight - dockHeight).toPx() },
            maxWidth = lensMaxWidth,
            maxHeight = lensMaxHeight,
            pendingCount = pendingCount,
            isConverting = isConverting,
            finishedBeat = finishedBeat,
            progress = progress,
            pickEnabled = pickEnabled,
            convertEnabled = convertEnabled,
            onPick = onPick,
            onStart = onStart,
            onCancel = onCancel,
            onSettings = onSettings
        )
    }
}

private fun slotAt(x: Float, centers: List<Float>): Slot? {
    if (centers.size != SLOT_COUNT) return null
    var best = -1
    var bestDistance = Float.MAX_VALUE
    for (i in 0 until SLOT_COUNT) {
        val d = abs(centers[i] - x)
        if (d < bestDistance) {
            bestDistance = d
            best = i
        }
    }
    return if (best in 0 until SLOT_COUNT) Slot.entries[best] else null
}

@Composable
private fun BoxScope.LensOverlay(
    lensX: Float,
    lensAmount: Float,
    dragVelocity: Float,
    dockCenterY: Dp,
    rowInset: Dp,
    rowWidthPx: Float,
    rowTopPx: Float,
    maxWidth: Dp,
    maxHeight: Dp,
    pendingCount: Int,
    isConverting: Boolean,
    finishedBeat: Boolean,
    progress: Float,
    pickEnabled: Boolean,
    convertEnabled: Boolean,
    onPick: () -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onSettings: () -> Unit
) {
    val amount = lensAmount.coerceIn(0f, 1f)
    if (amount <= 0.01f || rowWidthPx <= 1f) return
    val density = LocalDensity.current
    val dark = isDarkGlass()
    val reduceMotion = LocalReduceMotion.current
    val baseWidth = 54.dp
    val baseHeight = 42.dp
    val stretch = if (reduceMotion) 0f
    else (abs(dragVelocity) * 0.00032f).coerceAtMost(0.16f) * amount
    val w = lerpDp(baseWidth, maxWidth, amount) * (1f + stretch)
    val h = lerpDp(baseHeight, maxHeight, amount) * (1f - stretch * 0.36f)
    val wPx = with(density) { w.toPx() }
    val hPx = with(density) { h.toPx() }
    val rowInsetPx = with(density) { rowInset.toPx() }
    val centerX = rowInsetPx + lensX
    val leftPx = centerX - wPx / 2f
    val topPx = with(density) { dockCenterY.toPx() } - hPx / 2f
    val rowTop = with(density) { rowTopPx.toDp() }
    val leftDp = with(density) { leftPx.toDp() }
    val topDp = with(density) { topPx.toDp() }
    val rowWidthDp = with(density) { rowWidthPx.toDp() }

    // 玻璃本体（折射/高光/内阴影）
    LiquidGlassBox(
        modifier = Modifier
            .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
            .size(w, h)
            .zIndex(2f)
            .clip(CircleShape)
            .graphicsLayer { alpha = amount }
            .clearAndSetSemantics {},
        radius = h / 2,
        optics = LiquidGlassOptics(
            // 透镜是放大镜：折射带与强度按参考表拉满，模糊几乎为 0（要的是锐利放大）。
            // 真正的「放大」由下方那份 1.18× 底栏副本完成，玻璃本体只负责弯折与色散。
            strength = 48.dp, chroma = 12.dp, band = 60.dp, blur = 0.6.dp,
            edgeWidth = 1.6.dp, edgeOpacity = 1f,
            tint = if (dark) 0.12f else 0.06f
        ),
        tintColor = if (dark) Color(0xFF353946) else Color(0xFFFFFFFF),
        surfaceAlpha = if (dark) 0.10f else 0.05f
    )

    // 霜面 + 1.18× 底栏副本：整条 Dock 大小，按透镜路径裁剪
    Box(
        Modifier
            .fillMaxWidth()
            .height(72.dp + 26.dp)
            .zIndex(3f)
            .clearAndSetSemantics {}
            .drawWithContent {
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            leftPx, topPx, leftPx + wPx, topPx + hPx,
                            CornerRadius(hPx / 2f)
                        )
                    )
                }
                clipPath(path) { this@drawWithContent.drawContent() }
            }
    ) {
        Box(
            Modifier
                .offset(x = leftDp, y = topDp)
                .size(w, h)
                .background(
                    if (dark) Color(0xFF24262D).copy(alpha = 0.82f)
                    else Color.White.copy(alpha = 0.74f)
                )
        )
        Box(
            Modifier
                .offset(x = rowInset, y = rowTop)
                .width(rowWidthDp)
                .height(72.dp)
                .graphicsLayer {
                    // 1.14×：透镜要读得出「放大镜」——1.10 太弱、看着像普通玻璃片。
                    // 围绕透镜中心缩放：正下方那个槽的内容原地放大，邻槽内容被推开
                    scaleX = 1.14f
                    scaleY = 1.14f
                    transformOrigin = TransformOrigin(
                        (lensX / rowWidthPx).coerceIn(0f, 1f),
                        0.5f
                    )
                }
        ) {
            DockRowContent(
                modifier = Modifier.fillMaxSize(),
                pendingCount = pendingCount,
                isConverting = isConverting,
                finishedBeat = finishedBeat,
                progress = progress,
                pickEnabled = pickEnabled,
                convertEnabled = convertEnabled,
                onPick = onPick,
                onStart = onStart,
                onCancel = onCancel,
                onSettings = onSettings,
                onCenter = null
            )
        }
    }

    // 彩虹色散边，画在副本之上
    RainbowRim(
        Modifier
            .offset { IntOffset(leftPx.roundToInt(), topPx.roundToInt()) }
            .size(w, h)
            .zIndex(4f),
        alpha = amount
    )
}

/**
 * RGB 色散彩虹边：宽晕 + 细亮线 + 白边，屏幕混合只加亮不压暗。
 *
 * [radius] 为 null 时按胶囊取 `height/2`；大卡片（状态胶囊）显式传自己的圆角，
 * 免得卡片比 52dp 高时边线跑到形状内侧。[strength] 用来整体收敛强度。
 */
@Composable
internal fun RainbowRim(
    modifier: Modifier,
    alpha: Float,
    radius: Dp? = null,
    strength: Float = 1f
) {
    Canvas(modifier.clearAndSetSemantics {}) {
        val base = radius?.toPx() ?: (size.height / 2f)
        fun crAt(inset: Float) = CornerRadius((base - inset).coerceAtLeast(0f))
        val brush = Brush.sweepGradient(
            listOf(
                Color(0xFFFF6B8A),
                Color(0xFFFFC46B),
                Color(0xFF7BE495),
                Color(0xFF56CCF2),
                Color(0xFF9B7BFF),
                Color(0xFFFF6B8A)
            )
        )
        val wide = 4.dp.toPx()
        drawRoundRect(
            brush = brush,
            topLeft = Offset(wide / 2f, wide / 2f),
            size = Size(size.width - wide, size.height - wide),
            cornerRadius = crAt(wide / 2f),
            style = Stroke(width = wide),
            alpha = 0.12f * alpha * strength,
            blendMode = BlendMode.Screen
        )
        val chroma = 1.2.dp.toPx()
        drawRoundRect(
            color = Color(0xFFFF4D6D).copy(alpha = 0.20f * alpha * strength),
            topLeft = Offset(chroma, chroma),
            size = Size(size.width - chroma * 2f, size.height - chroma * 2f),
            cornerRadius = crAt(chroma),
            style = Stroke(width = 1.2.dp.toPx()),
            blendMode = BlendMode.Screen
        )
        drawRoundRect(
            color = Color(0xFF4DD2FF).copy(alpha = 0.20f * alpha * strength),
            topLeft = Offset(chroma * 1.8f, chroma * 1.8f),
            size = Size(size.width - chroma * 3.6f, size.height - chroma * 3.6f),
            cornerRadius = crAt(chroma * 1.8f),
            style = Stroke(width = 1.2.dp.toPx()),
            blendMode = BlendMode.Screen
        )
        val line = 1.6.dp.toPx()
        drawRoundRect(
            brush = brush,
            topLeft = Offset(line / 2f, line / 2f),
            size = Size(size.width - line, size.height - line),
            cornerRadius = crAt(line / 2f),
            style = Stroke(width = line),
            alpha = 0.58f * alpha * strength,
            blendMode = BlendMode.Screen
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.30f * alpha),
            topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
            size = Size(size.width - 2.dp.toPx(), size.height - 2.dp.toPx()),
            cornerRadius = crAt(1.dp.toPx()),
            style = Stroke(width = 0.8.dp.toPx())
        )
    }
}

@Composable
private fun DockRowContent(
    modifier: Modifier,
    pendingCount: Int,
    isConverting: Boolean,
    finishedBeat: Boolean,
    progress: Float,
    pickEnabled: Boolean,
    convertEnabled: Boolean,
    onPick: () -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onSettings: () -> Unit,
    onCenter: ((Int, Float) -> Unit)?
) {
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        DockSideSlot(
            icon = PickPhotoIcon,
            label = "选择",
            enabled = pickEnabled,
            description = "选择照片",
            onAction = onPick,
            modifier = Modifier
                .weight(1f)
                .then(
                    if (onCenter != null) Modifier.onGloballyPositioned {
                        onCenter(0, it.positionInParent().x + it.size.width / 2f)
                    } else Modifier
                )
        )
        ConvertSlot(
            pendingCount = pendingCount,
            isConverting = isConverting,
            finishedBeat = finishedBeat,
            progress = progress,
            enabled = convertEnabled,
            onAction = {
                when {
                    isConverting -> onCancel()
                    pendingCount > 0 && !finishedBeat -> onStart()
                    else -> onPick()
                }
            },
            modifier = Modifier
                .weight(1.4f)
                .then(
                    if (onCenter != null) Modifier.onGloballyPositioned {
                        onCenter(1, it.positionInParent().x + it.size.width / 2f)
                    } else Modifier
                )
        )
        DockSideSlot(
            icon = Icons.Filled.Settings,
            label = "设置",
            enabled = true,
            description = "设置",
            onAction = onSettings,
            modifier = Modifier
                .weight(1f)
                .then(
                    if (onCenter != null) Modifier.onGloballyPositioned {
                        onCenter(2, it.positionInParent().x + it.size.width / 2f)
                    } else Modifier
                )
        )
    }
}

@Composable
private fun DockSideSlot(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    description: String,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val color = if (enabled) MaterialTheme.colorScheme.onSurface
    else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.34f)
    Column(
        modifier
            .fillMaxSize()
            .semantics(mergeDescendants = true) {
                contentDescription = description
                role = Role.Button
                if (enabled) onClick(label = description) { onAction(); true }
                else disabled()
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(21.dp))
        Spacer(Modifier.height(3.dp))
        Text(
            label,
            style = TextStyle(fontSize = DesignTokens.BodySmall, fontWeight = FontWeight.Medium, color = color)
        )
    }
}

@Composable
private fun ConvertSlot(
    pendingCount: Int,
    isConverting: Boolean,
    finishedBeat: Boolean,
    progress: Float,
    enabled: Boolean,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isDarkGlass()
    // 主键跟随莫奈取色：用主题 primary 派生液体渐变，文字用 onPrimary 保证对比
    val primary = MaterialTheme.colorScheme.primary
    val gradTop = if (dark) lerp(primary, Color.White, 0.10f)
    else lerp(primary, Color.White, 0.14f)
    val gradBottom = if (dark) primary else lerp(primary, Color.Black, 0.08f)
    val contentColor = MaterialTheme.colorScheme.onPrimary
    val reduceMotion = LocalReduceMotion.current
    // 完成节拍：主键向外扩散一圈 success 色细环（≈500ms，一次）
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(finishedBeat) {
        if (finishedBeat && !reduceMotion) {
            pulse.snapTo(0f)
            pulse.animateTo(1f, tween(500, easing = EaseOutStrong))
        }
    }

    val label = when {
        finishedBeat && !isConverting -> "完成"
        isConverting -> "取消转换"
        pendingCount > 0 -> "开始转换（$pendingCount）"
        else -> "开始转换"
    }
    Box(
        modifier
            .height(56.dp)
            .padding(horizontal = 4.dp)
            .semantics(mergeDescendants = true) {
                contentDescription = if (isConverting) "取消转换" else "开始转换，$pendingCount 张"
                role = Role.Button
                if (enabled) onClick(label = if (isConverting) "取消转换" else "开始转换") {
                    onAction(); true
                } else disabled()
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .shadow(
                    if (enabled) 12.dp else 0.dp, CircleShape, clip = false,
                    ambientColor = gradBottom.copy(alpha = 0.38f),
                    spotColor = gradBottom.copy(alpha = 0.30f)
                )
                .background(
                    if (enabled) {
                        Brush.verticalGradient(listOf(gradTop, gradBottom))
                    } else {
                        Brush.verticalGradient(
                            listOf(
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
                            )
                        )
                    }
                )
                .border(
                    1.dp,
                    if (enabled) contentColor.copy(alpha = 0.30f)
                    else Color.White.copy(alpha = 0.18f),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            if (isConverting) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressGlyph(progress = progress, color = contentColor)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        label,
                        style = TextStyle(
                            fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                            color = contentColor
                        ),
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            } else if (finishedBeat) {
                Icon(
                    Icons.Filled.Check, null, tint = contentColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    label,
                    style = TextStyle(
                        fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        color = contentColor
                    )
                )
            } else {
                Text(
                    label,
                    style = TextStyle(
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        color = if (enabled) contentColor
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                )
            }
            if (pulse.value > 0f && pulse.value < 1f) {
                val successColor = statusColors.success
                Canvas(Modifier.matchParentSize()) {
                    val t = pulse.value
                    drawCircle(
                        color = successColor.copy(alpha = (1f - t) * 0.35f),
                        radius = size.minDimension / 2f * (0.7f + 0.5f * t),
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        }
    }
}

@Composable
private fun CircularProgressGlyph(progress: Float, color: Color) {
    val p = progress.coerceIn(0f, 1f)
    Canvas(Modifier.size(16.dp)) {
        val stroke = 2.dp.toPx()
        drawCircle(
            color = color.copy(alpha = 0.22f),
            radius = (size.minDimension - stroke) / 2f,
            style = Stroke(stroke)
        )
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * p,
            useCenter = false,
            style = Stroke(stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round)
        )
    }
}
