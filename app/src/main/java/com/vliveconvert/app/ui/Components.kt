package com.vliveconvert.app.ui

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarVisuals
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowRight
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.withContext
import java.util.Calendar
import androidx.compose.foundation.interaction.collectIsPressedAsState
import com.vliveconvert.app.ui.motion.MotionTokens

/**
 * 按压双轴抖动（liquid-glass 库的 HOVER_X/HOVER_Y 弹簧移植）：
 * X 轴快而少阻尼、Y 轴慢而更欠阻尼——两轴异相位过冲，按下的瞬间玻璃像一滴
 * 液体落进桌面那样轻轻晃一下，而不是整体均匀地缩。全部玻璃元件共用。
 * 减少动效：瞬时切换，无抖动。
 */
internal data class PressScale(val x: State<Float>, val y: State<Float>)

/** by rememberPressWobble 委托：pressScale.x.value / pressScale.y.value 直接可用 */
internal operator fun PressScale.getValue(
    thisRef: Any?, property: kotlin.reflect.KProperty<*>
): PressScale = this

@Composable
internal fun rememberPressWobble(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.97f
): PressScale {
    val pressed by interactionSource.collectIsPressedAsState()
    val target = if (pressed) pressedScale else 1f
    val reduce = LocalReduceMotion.current
    // X：omega≈√300≈17、zeta 0.58；Y：omega≈√150≈12、zeta 0.45——刚度不同、
    // 阻尼不同，两轴过冲错开，就是「液滴晃动」
    val x = androidx.compose.animation.core.animateFloatAsState(
        targetValue = target,
        animationSpec = if (reduce) snap() else MotionTokens.PressWobbleX,
        label = "pressScaleX"
    )
    val y = androidx.compose.animation.core.animateFloatAsState(
        targetValue = target,
        animationSpec = if (reduce) snap() else MotionTokens.PressWobbleY,
        label = "pressScaleY"
    )
    return PressScale(x, y)
}


/**
 * 强 ease-out 入场曲线（Emil Kowalski 的 0.23,1,0.32,1）：
 * Compose/Material 默认 FastOutSlowInEasing 起步慢，入场会比实际时长更显拖沓；
 * 入场类动画统一改用这条「起步即冲」的曲线。退场保持更快时长即可。
 */
internal val EaseOutStrong = CubicBezierEasing(0.23f, 1f, 0.32f, 1f)


/**
 * 缩略图内存 LRU 缓存（按需加载，按字节计预算）：
 * 每次仅组合屏幕可见区域附近的网格项，滚动回来命中缓存直接显示。
 * 上限取应用堆的 1/16（8–64MB），按张数计会在大图设备上随解码尺寸膨胀。
 */
val thumbCache = object : LruCache<String, Bitmap>(thumbnailCacheBytes()) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
}

private fun thumbnailCacheBytes(): Int {
    val sixteenth = Runtime.getRuntime().maxMemory() / 16
    return sixteenth.coerceIn(8L * 1024 * 1024, 64L * 1024 * 1024).toInt()
}

// 缩略图加载有界并发：限制同时进行的 ContentResolver.loadThumbnail 数量，
// 避免快速滚动/千张列表时并发 I/O 过多拖垮主线程与磁盘。
// 并发值由性能设置「缩略图线程」驱动（默认 4 = 自动挡）；limitedParallelism 视图
// 按值缓存，切换设置即热更，不用重建组合。
object ThumbConcurrency {
    @Volatile private var dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(4)
    var threads: Int = 4
        private set

    fun setThreads(value: Int) {
        synchronized(this) {
            threads = value.coerceIn(1, 8)
            dispatcher = Dispatchers.IO.limitedParallelism(threads)
        }
    }

    val current: CoroutineDispatcher get() = dispatcher
}

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
val thumbDispatcher: CoroutineDispatcher get() = ThumbConcurrency.current

/**
 * 系统缩略图（loadThumbnail，走系统缓存不落盘）：
 * - 按需加载：仅组合屏幕可见区域附近的项；命中 LRU 缓存直接显示
 * - 加载动画：占位呼吸脉冲，加载完成淡入+缩放进入
 */
@Composable
fun MediaThumbnail(uri: Uri, resolver: ContentResolver, modifier: Modifier) {
    val reduceMotion = LocalReduceMotion.current
    var failed by remember(uri) { mutableStateOf(false) }
    val bitmap by produceState<Bitmap?>(null, uri) {
        val key = uri.toString()
        // 命中缓存（滚动回来）：直接显示，不重复加载
        thumbCache.get(key)?.let { value = it; return@produceState }
        // 快滚驻留门槛：行先「站稳」120ms 才真正向 MediaProvider 请求缩略图。
        // 没有这道门槛时，8550 行的列表一次 fling 会掠过上千行，每行立即入队
        // loadThumbnail——请求洪水打满 Provider 与 IO 线程，主线程抢不到 CPU，
        // 整个列表冻结（8550 项帧耗时 2.3s；2154 项也已把 fling 动量吃光，
        // 表现即用户报告的「照片多了滑不动」）。行在延迟内被划走 → produceState
        // 取消 → 请求根本不发生；慢速浏览的行不受影响。缓存命中不经过此延迟。
        delay(120)
        val b = withContext(thumbDispatcher) {
            try {
                resolver.loadThumbnail(uri, Size(160, 160), null)
            } catch (_: Exception) {
                null
            }
        }
        if (b != null) {
            thumbCache.put(key, b)
            value = b
        } else {
            failed = true
        }
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        AnimatedVisibility(
            visible = bitmap != null,
            enter = if (reduceMotion) fadeIn(snap())
            else fadeIn(tween(200, easing = EaseOutStrong)) +
                scaleIn(tween(240, easing = EaseOutStrong), initialScale = 0.92f),
            exit = if (reduceMotion) fadeOut(snap()) else fadeOut(tween(140))
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap!!.asImageBitmap(),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            }
        }
        // 加载失败：与「还在加载」明确区分（静态感叹号，不再无限呼吸）
        if (bitmap == null && failed) {
            Box(
                Modifier.fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .semantics { contentDescription = "缩略图加载失败" },
                contentAlignment = Alignment.Center
            ) {
                Text("!", style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
            }
        }
        // 加载占位：呼吸底色 + 淡淡的「照片」字形。
        // 只给一块灰板会让人以为「这里本来就空」，画上轮廓才读得出是在等缩略图
        if (bitmap == null && !failed) {
            val pulse = if (reduceMotion) 0.65f
            else rememberInfiniteTransition(label = "thumbPulse").animateFloat(
                initialValue = 0.45f,
                targetValue = 0.9f,
                animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
                label = "pulseAlpha"
            ).value
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = pulse)),
                contentAlignment = Alignment.Center
            ) {
                val glyph = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)
                Canvas(Modifier.size(26.dp)) {
                    val w = size.width
                    val h = size.height
                    val stroke = 1.6.dp.toPx()
                    drawRoundRect(
                        color = glyph,
                        cornerRadius = CornerRadius(w * 0.14f, w * 0.14f),
                        size = ComposeSize(w, h),
                        style = Stroke(width = stroke)
                    )
                    drawCircle(glyph, radius = w * 0.075f, center = Offset(w * 0.30f, h * 0.30f))
                    val mountain = Path().apply {
                        moveTo(w * 0.14f, h * 0.76f)
                        lineTo(w * 0.40f, h * 0.46f)
                        lineTo(w * 0.58f, h * 0.68f)
                        lineTo(w * 0.70f, h * 0.56f)
                        lineTo(w * 0.86f, h * 0.76f)
                    }
                    drawPath(
                        path = mountain,
                        color = glyph,
                        style = Stroke(
                            width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }
            }
        }
    }
}

/**
 * 圆形三态复选框：
 * - Off：外圈描边
 * - Indeterminate：primary 横线
 * - On：primary 填充 + 白色对勾
 */
@Composable
fun CircleTriCheckbox(
    state: ToggleableState,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    contentDescription: String? = null
) {
    // 玻璃语言：未选是半透明深灰细环，选中/半选是白色折射环，不再用 2dp 黑圈
    val borderColor = if (state == ToggleableState.Off)
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
    else Color.White.copy(alpha = 0.55f)
    val fillColor = MaterialTheme.colorScheme.primary
    val checkColor = MaterialTheme.colorScheme.onPrimary
    val interactionSource = remember { MutableInteractionSource() }
    // 触摸目标 ≥48dp：视觉仍是 26dp 圆，点击区域扩到 Material 标准最小尺寸
    // （原先是 26dp，而本组件承担全选/按日期全选等关键交互，过小易误触）
    // onClick=null 表示由外层整行 toggleable 承担交互，这里只画视觉，避免嵌套点击区
    val interactive = if (onClick != null) {
        Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = null
            ) { onClick() }
            .semantics {
                role = Role.Checkbox
                toggleableState = state
                if (contentDescription != null) this.contentDescription = contentDescription
            }
    } else Modifier
    Box(
        modifier.then(interactive),
        contentAlignment = Alignment.Center
    ) {
        // 视觉圆（26dp，与修复前完全一致）：描边 + 三态图形
        Box(
            Modifier
                .size(26.dp)
                .background(if (state == ToggleableState.Off) Color.White.copy(alpha = 0.18f)
                            else Color.Transparent, CircleShape)
                .border(1.5.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(26.dp)) {
                val s = size.minDimension
                val stroke = 2.dp.toPx()
                when (state) {
                    ToggleableState.On -> {
                        drawCircle(fillColor, radius = s / 2 - stroke / 2 - 1.dp.toPx())
                        drawLine(
                            color = checkColor,
                            start = Offset(s * 0.30f, s * 0.53f),
                            end = Offset(s * 0.45f, s * 0.68f),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            color = checkColor,
                            start = Offset(s * 0.45f, s * 0.68f),
                            end = Offset(s * 0.72f, s * 0.34f),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                    }
                    ToggleableState.Indeterminate -> {
                        drawLine(
                            color = fillColor,
                            start = Offset(s * 0.28f, s / 2),
                            end = Offset(s * 0.72f, s / 2),
                            strokeWidth = stroke * 1.2f,
                            cap = StrokeCap.Round
                        )
                    }
                    ToggleableState.Off -> {}
                }
            }
        }
    }
}

@Composable
internal fun RepairBackHandler(busy: Boolean, onBack: () -> Unit) {
    BackHandler { if (!busy) onBack() }
}

/**
 * 无涟漪点击（文本按钮用）。
 * 全应用唯一实现：此前 MainScreen 与 SettingsScreen 各有一份完全相同的私有副本。
 */
internal fun Modifier.clickableNoRipple(
    onClick: () -> Unit,
    interactionSource: MutableInteractionSource? = null,
    enabled: Boolean = true
): Modifier = composed {
    val source = interactionSource ?: remember { MutableInteractionSource() }
    clickable(
        interactionSource = source,
        indication = null,
        enabled = enabled,
        onClick = onClick
    )
}

/**
 * 把短语粘成断不开的整体：字间插入 WORD JOINER（U+2060，不可见，读屏照常朗读）。
 *
 * 中文任意两字之间都能断行，一句话换行时只要还剩最后一个字放不下，下一行就是孤字
 * （「…修正「修改时 / 间」」「…删除原 / 图」）。把句尾的词粘住后，断行只会落在词前，
 * 末行至少两个字。用于说明文字、摘要这类**必然换行**的句子；单行放得下的短标签不必用。
 * 至少传两个字的词——只传一个字等于没粘（字与字之间才有「间」可粘）。
 *
 * 断行由 UiOrphanGuardTest 按真实机型宽度与字号档守着——各屏幕里的用法另有源码钉，
 * 删掉这里或某处调用，测试会红。
 */
internal fun unbreakable(phrase: String): String = phrase.toCharArray().joinToString("\u2060")

/**
 * 横幅 / 工具栏内的紧凑文本按钮（「去授权 / 重新转换 / 恢复 / 清空」这类内联动作）。
 *
 * 视觉仍是贴合文字的紧凑文字（可选底色胶囊），但**触摸目标**扩到 ≥48dp——
 * 原先仅靠 padding 只有约 28~32dp，低于 Material 可达性下限。
 *
 * 两个易错点（都曾踩到）：
 * 1. `clickable` 必须与 `minimumInteractiveComponentSize()` 在**同一条修饰符链**上，
 *    否则放大的只是外层 Box 的布局尺寸，可点区域仍是文字本身那点大小；
 * 2. 最小尺寸要加在外层 Box（内含居中）而不是 Text 上——Text 在高于自身内容的约束里
 *    会贴顶排版，文字会相对行动区错位。
 */
@Composable
fun InlineTextButton(
    text: String,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    background: Color? = null,
    style: TextStyle = MaterialTheme.typography.labelLarge,
    shape: Shape = continuousShape(8.dp)
) {
    // 无涟漪的紧凑按钮只能靠缩放表达"按到了"：0.96 足够可见又不跳
    val interaction = remember { MutableInteractionSource() }
    val pressScale by rememberPressWobble(interaction, pressedScale = 0.96f)
    Box(
        modifier
            .graphicsLayer {
                scaleX = pressScale.x.value
                scaleY = pressScale.y.value
            }
            .minimumInteractiveComponentSize()
            .clickableNoRipple(onClick, interaction),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = style,
            color = contentColor,
            modifier = Modifier
                .then(if (background != null) Modifier.background(background, shape) else Modifier)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

/**
 * 「减少动效」下的加载指示：M3 的 [androidx.compose.material3.CircularProgressIndicator]
 * 内部是无限动画，不受应用内「减少动效」开关约束（只有系统 animator_duration_scale=0
 * 才覆盖），是全应用最后一类漏网的无限动画。静止弧与 GlassIndeterminateBar /
 * GlassProgressBar 的静态分支同一口径（110° 弧、圆头、同线宽）。
 */
@Composable
internal fun StaticSpinner(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    strokeWidth: Dp = 3.dp,
    diameter: Dp = 40.dp
) {
    Canvas(modifier.size(diameter)) {
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2f
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(inset, inset),
            size = ComposeSize(
                (size.width - stroke).coerceAtLeast(0f),
                (size.height - stroke).coerceAtLeast(0f)
            ),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

/**
 * 滑动确认的数学（liquid-glass GlassSlideToConfirm 的 flick 规则同构）：
 * 拖到 85% 即确认；松手时若仍以 >600px/s 向前甩且过半，按甩速确认——
 * 轻快一甩不必拖满整条轨道。慢速或不足一半则回弹。
 */
internal fun slideConfirms(progress: Float, velocityPxPerSec: Float): Boolean =
    progress > 0.85f || (velocityPxPerSec > 600f && progress > 0.5f)

/**
 * 滑动确认轨道（liquid-glass GlassSlideToConfirm 移植）：玻璃滑块拖着一条液面走，
 * 拖到头（或一记轻甩）确认；中途松手弹簧回弹。确认瞬间滑块收拢成「脉搏」——
 * 短暂 pending 后执行动作，完成变 primary 色对勾。
 * 减少动效：滑块直接跟手，松手瞬时归位，确认无节拍，立即执行。
 */
@Composable
internal fun GlassSlideToConfirm(
    instruction: String,
    pendingLabel: String = "处理中…",
    successLabel: String = "完成",
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val dark = isDarkGlass()
    val reduceMotion = LocalReduceMotion.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var phase by remember { mutableStateOf(0) } // 0 空闲 / 1 提交中 / 2 完成
    var progress by remember { mutableFloatStateOf(0f) }
    var velocity by remember { mutableFloatStateOf(0f) }
    // 绘制用的颜色在组合期取好：Canvas 的 DrawScope 不是 @Composable 作用域
    val fillPrimary = MaterialTheme.colorScheme.primary
    val fillTertiary = MaterialTheme.colorScheme.tertiary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    // 视觉节拍（全部帧驱动：测试时钟可推进，真机由 vsync 驱动）：
    // 确认 → 「脉搏」弹一下 → 完成态停留 → 归零。动作本身在手势里立即执行。
    val pulse = remember { Animatable(0f) }
    LaunchedEffect(phase) {
        if (phase == 1) {
            if (!reduceMotion) {
                pulse.snapTo(0f)
                pulse.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 420f))
            }
            phase = 2
            if (!reduceMotion) pulse.animateTo(0f, tween(750))
            phase = 0
            progress = 0f
        }
    }

    BoxWithConstraints(
        modifier.testTag("slide_confirm_track")
            .fillMaxWidth()
            .height(52.dp)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.10f else 0.06f),
                        MaterialTheme.colorScheme.onSurface.copy(alpha = if (dark) 0.05f else 0.03f)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = if (dark) 0.14f else 0.55f), CircleShape)
            .then(
                if (enabled) Modifier.semantics {
                    // 读屏走不了滑动手势（TalkBack 会拦截），清空确认必须有一条等价的
                    // 点按路径，否则读屏用户被挡在唯一确认门外。只在空闲态生效，避免重复触发。
                    onClick(label = "$instruction，点按确认") {
                        if (phase == 0) {
                            phase = 1
                            onConfirm()
                        }
                        true
                    }
                } else Modifier.clearAndSetSemantics { disabled() }
            )
            .pointerInput(enabled) {
                if (!enabled) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    var lastX = down.position.x
                    var lastAt = down.uptimeMillis.toFloat()
                    velocity = 0f
                    var confirmed = false
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        val x = change.position.x
                        val now = change.uptimeMillis.toFloat()
                        val dt = ((now - lastAt) / 1000f).coerceAtLeast(0.001f)
                        velocity = velocity * 0.6f + ((x - lastX) / dt) * 0.4f
                        lastX = x
                        lastAt = now
                        val thumb = with(density) { 44.dp.toPx() }
                        val usable = (size.width - thumb * 2f).coerceAtLeast(1f)
                        val p = ((x - thumb / 2f) / usable).coerceIn(0f, 1f)
                        progress = p // 直接跟手
                        if (phase == 0 && p >= 0.999f) {
                            confirmed = true
                            phase = 1
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            onConfirm()
                        }
                        change.consume()
                    }
                    if (!confirmed && phase == 0) {
                        if (slideConfirms(progress, velocity)) {
                            phase = 1
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            onConfirm()
                        } else if (!reduceMotion) {
                            scope.launch {
                                animate(
                                    initialValue = progress,
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = 0.7f, stiffness = 320f)
                                ) { v, _ -> progress = v }
                            }
                        } else {
                            progress = 0f
                        }
                    }
                }
            },
        contentAlignment = Alignment.CenterStart
    ) {
        val trackWidthPx = with(density) { maxWidth.toPx() }
        Canvas(Modifier.fillMaxSize()) {
            val thumb = with(density) { 44.dp.toPx() }
            val usable = (trackWidthPx - thumb * 2f).coerceAtLeast(1f)
            val filled = usable * progress
            if (filled > 0f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(fillPrimary, fillTertiary)),
                    size = ComposeSize(filled + thumb / 2f, size.height),
                    cornerRadius = CornerRadius(size.height / 2f)
                )
            }
        }
        Text(
            instruction,
            style = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant),
            modifier = Modifier
                .align(Alignment.CenterStart)
                // 起点提示与终点提示同文：视觉上是「从这滑到那」，读屏播报两遍同文是噪声，
                // 只留终点那一行（它随阶段换成「处理中…/完成」，语义更准）
                .clearAndSetSemantics {}
                .padding(start = 16.dp, top = 4.dp, bottom = 4.dp)
        )
        val thumbPx = with(density) {
            (22.dp.toPx() + progress * ((trackWidthPx - 44.dp.toPx() * 2f).coerceAtLeast(1f)))
        }
        val success = phase == 2
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .size(44.dp)
                .graphicsLayer {
                    translationX = thumbPx - 22.dp.toPx()
                    // 脉搏收拢 + 完成弹一下（帧驱动）
                    val s = if (success) 1.06f else 1f - 0.12f * pulse.value
                    scaleX = s
                    scaleY = s
                }
                .clip(CircleShape)
                .shadow(
                    6.dp, CircleShape, clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.18f),
                    spotColor = Color.Black.copy(alpha = 0.12f)
                )
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (success) MaterialTheme.colorScheme.primary
                            else Color.White.copy(alpha = if (dark) 0.20f else 0.92f),
                            if (success) MaterialTheme.colorScheme.primary
                            else Color.White.copy(alpha = if (dark) 0.10f else 0.62f)
                        )
                    )
                )
                .border(
                    1.dp,
                    if (success) Color.White.copy(alpha = 0.7f)
                    else Color.White.copy(alpha = if (dark) 0.28f else 0.85f),
                    CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                phase == 1 -> { // 提交中：旋转弧（减少动效：静态弧）
                    val spin = rememberInfiniteTransition(label = "slideSpin")
                    val rot by if (reduceMotion) remember { mutableStateOf(0f) }
                    else spin.animateFloat(
                        initialValue = 0f, targetValue = 360f,
                        animationSpec = infiniteRepeatable(
                            tween(900, easing = LinearEasing), RepeatMode.Restart),
                        label = "slideSpinDeg")
                    Canvas(Modifier.size(22.dp).graphicsLayer { rotationZ = rot }) {
                        val stroke = 2.4.dp.toPx()
                        drawArc(
                            color = onPrimary,
                            startAngle = -90f, sweepAngle = 300f,
                            useCenter = false,
                            style = Stroke(stroke, cap = StrokeCap.Round),
                            topLeft = Offset(stroke / 2f, stroke / 2f),
                            size = ComposeSize(size.width - stroke, size.height - stroke)
                        )
                    }
                }
                success -> Icon(Icons.Filled.Check, null,
                    tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(22.dp))
                else -> Icon(Icons.Filled.KeyboardArrowRight, null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp).opticalCenter(Icons.Filled.KeyboardArrowRight, 22.dp))
            }
        }
        Text(
            if (phase == 1) pendingLabel else if (success) successLabel else instruction,
            style = TextStyle(fontSize = 13.sp,
                color = if (success) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp, top = 4.dp, bottom = 4.dp)
        )
    }
}

/**
 * 页面扫光转场的数学（liquid-glass glass-sweep 移植）：
 * 波带中心从屏幕外 12% 扫到屏幕外 112%（两端拖尾）；波峰是高斯 crest exp(−d²×28)。
 */
internal fun lerpF(a: Float, b: Float, t: Float): Float = a + (b - a) * t

internal fun sweepBandCenter(t: Float): Float = lerpF(-0.12f, 1.12f, t)

internal fun sweepBandAlpha(d: Float): Float =
    kotlin.math.exp(-28f * d * d)

/**
 * 页面扫光转场（liquid-glass glass-sweep 移植）：导航时一道彩色波带扫过屏幕，
 * 页面在波带后「转过去」。波峰高斯 crest，两端拖尾 12% 屏宽；颜色取主题
 * primary→tertiary（莫奈系，与彩虹边同源），波峰一道白高光，Screen 混合只加亮。
 * 550ms 扫完——导航是「偶发」频率，值得一拍但不能赖着。
 * 减少动效：不扫光，普通交叉淡入（由调用方门控）。
 */
@Composable
internal fun SweepBand(run: Int, upward: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val anim = remember(run) { Animatable(0f) }
    LaunchedEffect(run) {
        anim.snapTo(0f)
        anim.animateTo(1f, tween(550, easing = EaseOutStrong))
    }
    Canvas(Modifier.fillMaxSize().zIndex(9f)) {
        val h = size.height
        val t = anim.value
        val centerNorm = if (upward) lerpF(1.12f, -0.12f, t) else lerpF(-0.12f, 1.12f, t)
        val centerY = centerNorm * h
        val slices = 40
        val step = h / slices
        for (i in -slices until slices) {
            val y = centerY + i * step
            if (y < -step || y > h + step) continue
            val d = (y - centerY) / (h * 0.28f)
            val a = sweepBandAlpha(d)
            if (a < 0.01f) continue
            val color = lerp(primary, tertiary, (((y - centerY) / (h * 0.56f)).coerceIn(-1f, 1f) + 1f) / 2f) // Color 重载
            drawRect(
                color = color.copy(alpha = a * 0.42f),
                topLeft = Offset(0f, y - step / 2f),
                size = ComposeSize(size.width, step),
                blendMode = BlendMode.Screen
            )
        }
        // 波峰白高光（随波带离场淡出）
        drawRect(
            color = Color.White.copy(alpha = sweepBandAlpha(0f) * (1f - t) * 0.24f),
            topLeft = Offset(0f, centerY - h * 0.02f),
            size = ComposeSize(size.width, h * 0.04f),
            blendMode = BlendMode.Screen
        )
    }
}

/** 日期 key（年-月-日；月份补 1，与 dateLabel 一致） */
fun dateKey(time: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = time }
    return "${cal.get(Calendar.YEAR)}-${cal.get(Calendar.MONTH) + 1}-${cal.get(Calendar.DAY_OF_MONTH)}"
}

/** 日期标签：今天 / 昨天 / x月x日（今年） / yyyy年x月x日（往年） */
fun dateLabel(time: Long): String {
    val cal = Calendar.getInstance().apply { timeInMillis = time }
    val now = Calendar.getInstance()

    fun sameDay(a: Calendar, b: Calendar) =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
        a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
    return when {
        sameDay(cal, now) -> "今天"
        sameDay(cal, yesterday) -> "昨天"
        cal.get(Calendar.YEAR) == now.get(Calendar.YEAR) ->
            "${cal.get(Calendar.MONTH) + 1}月${cal.get(Calendar.DAY_OF_MONTH)}日"
        else ->
            "${cal.get(Calendar.YEAR)}年${cal.get(Calendar.MONTH) + 1}月${cal.get(Calendar.DAY_OF_MONTH)}日"
    }
}

/** 移除撤销条的扩展视觉信息：携带被移除照片缩略图。 */
data class UndoSnackbarVisuals(
    override val message: String,
    override val actionLabel: String? = "撤销",
    override val withDismissAction: Boolean = true,
    override val duration: SnackbarDuration = SnackbarDuration.Long,
    val thumbnailUri: String? = null
) : SnackbarVisuals

/**
 * 与应用一致的撤销条（替代 M3 默认的反相近黑 Snackbar）：
 * 默认反相色在莫奈浅色主题里像一块黑砖，与卡片体系割裂；
 * 这里用与全应用一致的玻璃浮层——真机上是带背景折射的液态玻璃。
 */
@Composable
fun ThemedSnackbarHost(hostState: SnackbarHostState, modifier: Modifier = Modifier) {
    SnackbarHost(hostState, modifier) { data -> ThemedSnackbar(data) }
}

/** 单条撤销条本体（拆出便于截图预览与复用） */
@Composable
fun ThemedSnackbar(
    snackbarData: androidx.compose.material3.SnackbarData,
    modifier: Modifier = Modifier
) {
    // 自绘而不是套 M3 Snackbar：后者的默认皮肤会在布局边界内再缩进一层，
    // 从外面加描边/阴影总会露出「双层壳」；这里直接用应用玻璃卡同款
    HazeGlassCard(
        hazeState = rememberGlassHazeState(),
        modifier = modifier.fillMaxWidth(),
        radius = 20.dp,
        contentPadding = PaddingValues(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
        // 撤销条浮在主界面**文字列表**上：模糊要比默认的 6dp 更重，
        // 否则底下的行文字会透上来跟「撤销」抢读
        blurRadiusOverride = 14.dp
    ) {
        val undoVisuals = snackbarData.visuals as? UndoSnackbarVisuals
        Row(
            Modifier
                .heightIn(min = 56.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            undoVisuals?.thumbnailUri?.let { uriString ->
                runCatching { Uri.parse(uriString) }.getOrNull()?.let { uri ->
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(continuousShape(12.dp))
                            .testTag("undoThumbnail")
                    ) {
                        MediaThumbnail(
                            uri,
                            LocalContext.current.contentResolver,
                            Modifier.fillMaxSize()
                        )
                    }
                    Spacer(Modifier.size(12.dp))
                }
            }
            Text(
                snackbarData.visuals.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).testTag("undoMessage")
            )
            snackbarData.visuals.actionLabel?.let { label ->
                InlineTextButton(
                    text = label,
                    contentColor = MaterialTheme.colorScheme.primary,
                    onClick = { snackbarData.performAction() },
                    modifier = Modifier.testTag("undoAction"),
                    style = MaterialTheme.typography.labelLarge
                )
            }
            if (snackbarData.visuals.withDismissAction) {
                IconButton(onClick = { snackbarData.dismiss() }) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "关闭",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

/**
 * 视图切换图标（修复时间 / 找回位置两页共用）：
 * 画目标形态——列表模式画 2×2 网格、网格模式画三条横线，与当前视图相反，
 * 一眼读出「点了会切到哪种形态」。不引扩展图标库，16dp Canvas 手绘。
 *
 * 此前两页各持一份私有副本（FixTimeViewModeGlyph / ViewModeGlyph），
 * 3.0 审计发现后收敛到这一份实现。
 */
@Composable
internal fun ViewModeGlyph(listMode: Boolean) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(16.dp)) {
        val stroke = 1.7.dp.toPx()
        if (listMode) {
            val gap = 1.6.dp.toPx()
            val cellW = (size.width - gap) / 2f
            val cellH = (size.height - gap) / 2f
            val r = 1.4.dp.toPx()
            for (row in 0..1) for (col in 0..1) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(col * (cellW + gap), row * (cellH + gap)),
                    size = ComposeSize(cellW, cellH),
                    cornerRadius = CornerRadius(r, r),
                    style = Stroke(stroke)
                )
            }
        } else {
            val y = listOf(0.2f, 0.5f, 0.8f).map { it * size.height }
            y.forEach {
                drawLine(
                    color = color, start = Offset(0f, it), end = Offset(size.width, it),
                    strokeWidth = stroke, cap = StrokeCap.Round
                )
            }
        }
    }
}
