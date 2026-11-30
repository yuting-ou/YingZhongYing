package com.vliveconvert.app.ui.dock

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.lerp as lerpDp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.vliveconvert.app.ui.isDarkGlass
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** 底栏三槽的语义（不是页面路由，是三个动作）。 */
private enum class Slot { Pick, Convert, Settings }

private const val SLOT_COUNT = 3

/**
 * 主界面液态玻璃底栏：三槽 + 按住冒出的可拖动玻璃透镜。
 *
 * 光学层是真实的 Backdrop 折射（SDF 边缘折射 + 色散，见 [LiquidGlassBox]），
 * 手势是欠阻尼弹簧：
 * 按住跟手、速度快时横向拉伸、松手吸附到最近可用槽位。
 *
 * 触发边界（防误触）：点按触发；拖动只吸附，松手落在「选择/设置」可直接触发导航，
 * 落在「开始转换」不直接开跑——要再点一下。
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
    onDockTop: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val dockHeight = 72.dp
    val lensMaxWidth = 132.dp
    val lensMaxHeight = 100.dp
    // 布局只给 Dock 之上留出透镜凸出的空间；透镜向下多出的部分画在导航栏区域（不裁剪）
    val totalHeight = dockHeight + 26.dp
    val dockCenterY = totalHeight - dockHeight / 2

    val lensX = remember { Animatable(0f) } // px，透镜中心
    val lensAmount = remember { Animatable(0f) }
    val centers = remember { mutableStateListOf(0f, 0f, 0f) }
    var pressed by remember { mutableStateOf(false) }
    var dragVelocity by remember { mutableFloatStateOf(0f) }

    val convertEnabled = isConverting || (pendingCount > 0 && !finishedBeat)
    val pickEnabled = !isConverting
    val enabled = booleanArrayOf(pickEnabled, convertEnabled, true)

    fun actionFor(slot: Slot) {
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

    fun nearest(x: Float): Int {
        var best = 1
        var bestDistance = Float.MAX_VALUE
        for (i in 0 until SLOT_COUNT) {
            if (!enabled[i]) continue
            val d = abs(centers[i] - x)
            if (d < bestDistance) {
                bestDistance = d
                best = i
            }
        }
        return best
    }

    LaunchedEffect(centers[1]) {
        if (!pressed && centers[1] > 0f && lensAmount.value < 0.01f) {
            lensX.snapTo(centers[1])
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(totalHeight)
    ) {
        // ① 底栏玻璃（在内容下方，真实折射页面背景）
        LiquidGlassBox(
            modifier = Modifier
                .fillMaxWidth()
                .height(dockHeight)
                .align(Alignment.BottomCenter)
                .onGloballyPositioned { onDockTop(it.positionInRoot().y) },
            radius = dockHeight / 2,
            optics = LiquidGlassOptics(
                strength = 38.dp, chroma = 8.dp, band = 32.dp,
                tint = if (isDarkGlass()) 0.16f else 0.12f
            )
        )

        // ② 透镜玻璃（暂时保留旧实现，后续并入全屏着色器）
        LensLayer(
            lensX = lensX,
            lensAmount = lensAmount,
            dragVelocity = dragVelocity,
            dockCenterY = dockCenterY,
            maxWidth = lensMaxWidth,
            maxHeight = lensMaxHeight
        )

        // ③ 三槽内容
        Row(
            Modifier
                .fillMaxWidth()
                .height(dockHeight)
                .align(Alignment.BottomCenter)
                .zIndex(1f)
                .padding(8.dp)
                .pointerInput(isConverting, pendingCount, finishedBeat) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        pressed = true
                        dragVelocity = 0f
                        scope.launch { lensX.snapTo(startX) }
                        scope.launch {
                            lensAmount.animateTo(
                                1f,
                                spring(dampingRatio = 0.62f, stiffness = 520f)
                            )
                        }
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)

                        var dragged = false
                        var lastX = startX
                        var lastAt = down.uptimeMillis.toFloat()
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
                            scope.launch { lensX.snapTo(x.coerceIn(0f, size.width.toFloat())) }
                            change.consume()
                        }

                        pressed = false
                        val target = nearest(lastX)
                        val targetX = centers[target]
                        val velocity = dragVelocity
                        scope.launch {
                            lensX.animateTo(
                                targetX,
                                spring(dampingRatio = 0.55f, stiffness = 300f),
                                initialVelocity = velocity
                            )
                        }
                        scope.launch {
                            lensAmount.animateTo(
                                0f,
                                spring(dampingRatio = 0.72f, stiffness = 420f)
                            )
                        }
                        if (!dragged) {
                            val slot = slotAt(startX, centers)
                            if (slot != null) {
                                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                actionFor(slot)
                            }
                        } else {
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            // 拖动只对可逆导航直接触发；开始转换/取消必须点按
                            if (enabled[target] && target != Slot.Convert.ordinal) {
                                actionFor(Slot.entries[target])
                            }
                        }
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            DockSideSlot(
                icon = Icons.Filled.Add,
                label = "选择",
                enabled = pickEnabled,
                description = "选择照片",
                onAction = onPick,
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { centers[0] = it.positionInParent().x + it.size.width / 2f }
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
                    .onGloballyPositioned { centers[1] = it.positionInParent().x + it.size.width / 2f }
            )
            DockSideSlot(
                icon = Icons.Filled.Settings,
                label = "设置",
                enabled = true,
                description = "设置",
                onAction = onSettings,
                modifier = Modifier
                    .weight(1f)
                    .onGloballyPositioned { centers[2] = it.positionInParent().x + it.size.width / 2f }
            )
        }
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
private fun BoxScope.LensLayer(
    lensX: Animatable<Float, *>,
    lensAmount: Animatable<Float, *>,
    dragVelocity: Float,
    dockCenterY: androidx.compose.ui.unit.Dp,
    maxWidth: androidx.compose.ui.unit.Dp,
    maxHeight: androidx.compose.ui.unit.Dp
) {
    val density = LocalDensity.current
    val amount = lensAmount.value.coerceIn(0f, 1f)
    if (amount <= 0.01f) return
    val baseWidth = 58.dp
    val baseHeight = 46.dp
    val stretch = (abs(dragVelocity) * 0.00042f)
        .coerceAtMost(0.32f) * amount
    val w = lerpDp(baseWidth, maxWidth, amount) * (1f + stretch)
    val h = lerpDp(baseHeight, maxHeight, amount) * (1f - stretch * 0.38f)
    val x = with(density) { lensX.value.toDp() } - w / 2
    val y = dockCenterY - h / 2
    LiquidGlassBox(
        modifier = Modifier
            .offset { IntOffset(with(density) { x.toPx() }.roundToInt(), with(density) { y.toPx() }.roundToInt()) }
            .size(w, h)
            .shadow(
                20.dp, CircleShape, clip = false,
                ambientColor = Color.Black.copy(alpha = 0.26f),
                spotColor = Color.Black.copy(alpha = 0.22f)
            )
            .graphicsLayer { alpha = amount }
            .zIndex(0.5f),
        radius = h / 2,
        optics = LiquidGlassOptics(
            strength = 70.dp, chroma = 12.dp, band = 50.dp, blur = 0.dp,
            edgeWidth = 2.dp, edgeOpacity = 1f, light = 0.55f,
            tint = if (isDarkGlass()) 0.10f else 0.05f
        ),
        magnification = 1.22f,
        alpha = amount,
        tintColor = if (isDarkGlass()) Color(0xFF3A4050) else Color(0xFFFFFFFF),
        surfaceAlpha = if (isDarkGlass()) 0.10f else 0.06f
    )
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
            style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium, color = color)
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
    // 主键固定用深藏蓝/浅蓝两套高对比渐变，不跟莫奈取色漂移
    val dark = isDarkGlass()
    val gradTop = if (dark) Color(0xFFC7D4F2) else Color(0xFF4C618E)
    val gradBottom = if (dark) Color(0xFFA3B6DF) else Color(0xFF2C3E63)
    val contentColor = if (dark) Color(0xFF182033) else Color.White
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
                    Color.White.copy(alpha = if (enabled) 0.55f else 0.18f),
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
                        )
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
                    )
                )
            }
        }
    }
}

@Composable
private fun CircularProgressGlyph(progress: Float, color: Color) {
    val p = progress.coerceIn(0f, 1f)
    androidx.compose.foundation.Canvas(Modifier.size(16.dp)) {
        val stroke = 2.dp.toPx()
        drawCircle(
            color = color.copy(alpha = 0.22f),
            radius = (size.minDimension - stroke) / 2f,
            style = androidx.compose.ui.graphics.drawscope.Stroke(stroke)
        )
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * p,
            useCenter = false,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                stroke, cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        )
    }
}
