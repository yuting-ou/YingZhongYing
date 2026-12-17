package com.vliveconvert.app.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import com.vliveconvert.app.ui.motion.MotionTokens

/**
 * 液态玻璃滑杆：滑块是一颗可压扁/拉长的玻璃透镜（与主界面 Dock 透镜同一套观感），
 * 按住放大、跟手拖动、松手欠阻尼吸附到整档；轨道是玻璃凹槽 + 主题渐变液面。
 *
 * 玻璃滑块用静态高光/描边绘制，避免在设置页整页 Backdrop 源上再挂采样层造成自采样。
 */
@Composable
internal fun LiquidGlassSlider(
    title: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueLabel: String,
    hapticStep: Boolean,
    modifier: Modifier = Modifier,
    onValueChange: (Float) -> Unit
) {
    val dark = isDarkGlass()
    val reduceMotion = LocalReduceMotion.current
    val density = LocalDensity.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val primary = MaterialTheme.colorScheme.primary
    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)

    val currentOnChange by rememberUpdatedState(onValueChange)
    var pressed by remember { mutableStateOf(false) }
    // 按压双轴抖动（liquid-glass 词汇）：滑块按下时像液滴落定那样晃一下——
    // X 快少阻尼、Y 慢更欠阻尼，两轴异相位过冲（减少动效走 snap 瞬时）
    val wobbleX = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.58f, stiffness = 300f),
        label = "thumbWobbleX")
    val wobbleY = androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.45f, stiffness = 150f),
        label = "thumbWobbleY")
    var display by remember { mutableFloatStateOf(value.coerceIn(valueRange)) }
    var lastStep by remember { mutableIntStateOf(value.roundToInt()) }

    // 外部值（预设/初始化）变化时，滑块弹簧滑到新位置；拖动中不抢手指
    LaunchedEffect(value, pressed) {
        if (!pressed) {
            val target = value.coerceIn(valueRange)
            if (reduceMotion) {
                display = target
            } else {
                animate(
                    initialValue = display,
                    targetValue = target,
                    animationSpec = MotionTokens.SliderValue
                ) { v, _ -> display = v }
            }
        }
    }

    val thumbWidth by animateDpAsState(
        targetValue = if (pressed) 46.dp else 30.dp,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.60f, stiffness = 520f),
        label = "liquidSliderWidth"
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (pressed) 52.dp else 40.dp,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.60f, stiffness = 520f),
        label = "liquidSliderHeight"
    )

    fun valueForX(x: Float, widthPx: Float): Float {
        val inset = with(density) { 15.dp.toPx() }
        val usable = (widthPx - inset * 2f).coerceAtLeast(1f)
        val f = ((x - inset) / usable).coerceIn(0f, 1f)
        return valueRange.start + f * span
    }

    fun snapValue(raw: Float): Float {
        if (steps <= 0) return raw.coerceIn(valueRange)
        val segments = steps + 1
        val stepSize = span / segments
        val snapped = valueRange.start + (((raw - valueRange.start) / stepSize).roundToInt() * stepSize)
        return snapped.coerceIn(valueRange)
    }

    fun emit(raw: Float) {
        val v = raw.coerceIn(valueRange)
        display = v
        if (hapticStep) {
            val step = v.roundToInt()
            if (step != lastStep) {
                lastStep = step
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
        currentOnChange(v)
    }

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            // 52dp：轨道居中后与上方标题留 19dp（68dp 时是 27dp，标题和滑杆会读成两块）；
            // 恰好容纳按下时的 52dp 透镜，热区仍高于 48dp 下限
            .height(52.dp)
            .semantics {
                contentDescription = "$title，$valueLabel"
                progressBarRangeInfo = ProgressBarRangeInfo(
                    display.coerceIn(valueRange), valueRange, steps
                )
                setProgress { target ->
                    val v = target.coerceIn(valueRange)
                    display = v
                    currentOnChange(v)
                    true
                }
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    val widthPx = size.width.toFloat()
                    emit(valueForX(down.position.x, widthPx))
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        emit(valueForX(change.position.x, widthPx))
                        change.consume()
                    }
                    val snapped = snapValue(display)
                    currentOnChange(snapped)
                    pressed = false
                    if (reduceMotion) {
                        display = snapped
                    } else {
                        scope.launch {
                            animate(
                                initialValue = display,
                                targetValue = snapped,
                                animationSpec = MotionTokens.SliderSnap
                            ) { v, _ -> display = v }
                        }
                    }
                    view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                }
            }
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val inset = with(density) { 15.dp.toPx() }
        val usable = (widthPx - inset * 2f).coerceAtLeast(1f)
        val fraction = ((display - valueRange.start) / span).coerceIn(0f, 1f)
        val thumbCenter = inset + fraction * usable
        val trackHeight = 14.dp
        val thumbLeft = with(density) { (thumbCenter - thumbWidth.toPx() / 2f).toDp() }
        val thumbTop = with(density) { ((52.dp.toPx() - thumbHeight.toPx()) / 2f).toDp() }

        // 玻璃凹槽
        Box(
            Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (dark) Color(0xFF26262D) else Color(0xFFD2D0DD),
                            if (dark) Color(0xFF34343C) else Color(0xFFE3E1EB)
                        )
                    )
                )
                .border(1.dp, Color.White.copy(alpha = if (dark) 0.12f else 0.55f), CircleShape)
        ) {
            // 液面
            Box(
                Modifier
                    .width(with(density) { thumbCenter.toDp() })
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            listOf(primary.copy(alpha = if (dark) 0.78f else 0.62f), primary)
                        )
                    )
            )
            // 整档刻度
            if (steps > 0) {
                Canvas(Modifier.matchParentSize()) {
                    val segments = steps + 1
                    for (i in 1 until segments) {
                        val x = size.width * i / segments
                        drawCircle(
                            color = Color.White.copy(alpha = 0.38f),
                            radius = 1.3.dp.toPx(),
                            center = Offset(x, size.height / 2f)
                        )
                    }
                }
            }
        }

        // 玻璃透镜滑块（按下时双轴液滴抖动）
        Box(
            Modifier
                .offset { IntOffset(
                    with(density) { thumbLeft.toPx() }.roundToInt(),
                    with(density) { thumbTop.toPx() }.roundToInt()
                ) }
                .size(thumbWidth, thumbHeight)
                .graphicsLayer {
                    scaleX = wobbleX.value
                    scaleY = wobbleY.value
                }
                .shadow(
                    10.dp, CircleShape, clip = false,
                    ambientColor = Color.Black.copy(alpha = if (dark) 0.46f else 0.18f),
                    spotColor = Color.Black.copy(alpha = if (dark) 0.34f else 0.10f)
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (dark) Color(0xFF4A4B55) else Color.White.copy(alpha = 0.94f),
                            if (dark) Color(0xFF2C2D35) else Color(0xFFF0EFF6).copy(alpha = 0.88f)
                        )
                    )
                )
                .border(
                    1.2.dp,
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (dark) 0.34f else 0.98f),
                            Color.White.copy(alpha = if (dark) 0.08f else 0.42f)
                        )
                    ),
                    CircleShape
                )
        ) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 6.dp)
                    .width(thumbWidth * 0.44f)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.White.copy(alpha = if (dark) 0.34f else 0.86f),
                                Color.White.copy(alpha = 0.06f)
                            )
                        )
                    )
            )
            Row(
                Modifier.align(Alignment.Center),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                repeat(3) {
                    Box(
                        Modifier
                            .size(3.dp)
                            .clip(CircleShape)
                            .background(
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)
                            )
                    )
                }
            }
        }
    }
}
