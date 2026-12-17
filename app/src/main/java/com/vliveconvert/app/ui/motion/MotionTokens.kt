package com.vliveconvert.app.ui.motion

import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring

internal object MotionTokens {
    val Snappy: SpringSpec<Float> = spring(dampingRatio = 0.72f, stiffness = 620f)
    val Standard: SpringSpec<Float> = spring(dampingRatio = 0.82f, stiffness = 420f)
    val Gentle: SpringSpec<Float> = spring(dampingRatio = 0.90f, stiffness = 300f)

    /** 选中徽章弹出：≈180ms 一次轻微过冲（选择器/修复时间/找回位置三页共用） */
    val BadgePop: SpringSpec<Float> = spring(dampingRatio = 0.7f, stiffness = 520f)

    const val FastMs = 120
    const val BaseMs = 180
    const val SlowMs = 240
    const val CompletionMs = 340

    // 液态滑杆（LiquidSlider.kt）
    val SliderThumb: SpringSpec<Float> = spring(dampingRatio = 0.60f, stiffness = 520f)
    val SliderValue: SpringSpec<Float> = spring(dampingRatio = 0.72f, stiffness = 380f)
    val SliderSnap: SpringSpec<Float> = spring(dampingRatio = 0.55f, stiffness = 320f)
    // 底栏透镜（LiquidDock.kt）
    val DockLensEnter: SpringSpec<Float> = spring(dampingRatio = 0.82f, stiffness = 520f)
    val DockLensRelease: SpringSpec<Float> = spring(dampingRatio = 0.75f, stiffness = 380f)
    val DockLensCollapse: SpringSpec<Float> = spring(dampingRatio = 0.80f, stiffness = 480f)
    // 按压双轴抖动（Components.kt rememberPressWobble）
    val PressWobbleX: SpringSpec<Float> = spring(dampingRatio = 0.58f, stiffness = 300f)
    val PressWobbleY: SpringSpec<Float> = spring(dampingRatio = 0.45f, stiffness = 150f)
    // 面板/弹窗 appear（GlassDesign.kt GlassDialog / PickerScreen.kt AlbumSheet）
    val PanelRise: SpringSpec<Float> = spring(dampingRatio = 0.9f, stiffness = 380f)
    // 设置页分段（SettingsScreen.kt GlassSegmented）
    val SegmentedThumb: SpringSpec<Float> = spring(dampingRatio = 0.72f, stiffness = 420f)
    val SegmentedTravel: SpringSpec<Float> = spring(dampingRatio = 0.8f, stiffness = 380f)

    fun stateSizeTransform(reduceMotion: Boolean): SizeTransform =
        if (reduceMotion) SizeTransform { _, _ -> snap() }
        else SizeTransform(clip = false)
}
