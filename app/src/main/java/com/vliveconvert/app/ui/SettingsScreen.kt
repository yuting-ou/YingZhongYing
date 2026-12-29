package com.vliveconvert.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.snap
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.vliveconvert.app.ui.clickableNoRipple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import kotlin.math.roundToInt
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import com.vliveconvert.app.service.applyPreset
import com.vliveconvert.app.ui.theme.DesignTokens
import com.vliveconvert.app.ui.motion.MotionTokens

/**
 * 手风琴一段一卡（v3.1.0）：AccordionSection 的组卡提供玻璃材质，
 * 内容卡片读到该标记后自动去外壳，只留行排版——不再出现卡中卡。
 */
private val LocalInAccordionCard = compositionLocalOf { false }

@Composable
internal fun SettingsScreen(
    appName: String,
    versionName: String,
    outputRelPath: String,
    moveToCamera: Boolean,
    deleteOriginal: Boolean,
    perf: com.vliveconvert.app.service.PerfSettings = com.vliveconvert.app.service.PerfSettings(),
    perfAutoDetail: String = "",
    deviceInfo: String = "",
    onPerfChange: (com.vliveconvert.app.service.PerfSettings) -> Unit = {},
    crashLogCount: Int,
    isBusy: Boolean,
    onBack: () -> Unit,
    onEditOutputPath: () -> Unit,
    onToggleMoveToCamera: (Boolean) -> Unit,
    onToggleDeleteOriginal: (Boolean) -> Unit,
    onOpenFixTime: () -> Unit,
    batchLogCount: Int = 0,
    onOpenBatchLog: () -> Unit = {},
    onOpenBrokenRepair: () -> Unit,
    onRepairLocationDisplay: () -> Unit,
    onMoveOutputsToCamera: () -> Unit,
    onExportCrashLogs: () -> Unit,
    onClearCrashLogs: () -> Unit,
    dynamicColor: Boolean,
    onToggleDynamicColor: (Boolean) -> Unit,
    reduceMotion: Boolean = false,
    onToggleReduceMotion: (Boolean) -> Unit = {},
    onOpenAbout: () -> Unit,
    queueCount: Int = 0,
    statusText: String = "",
    hazeState: HazeState = rememberGlassHazeState()
) {
    Column(Modifier.fillMaxSize().glassWallpaper().glassBackdropSource(hazeState)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding()
                .padding(start = DesignTokens.ScreenHMargin, end = DesignTokens.ScreenHMargin,
                    top = DesignTokens.TitleTop, bottom = DesignTokens.TitleBottom),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回", onClick = onBack, size = 38.dp
            )
            Spacer(Modifier.width(12.dp))
            Text(
                "设置",
                style = TextStyle(fontSize = DesignTokens.TitleSubpage, fontWeight = FontWeight.Bold,
                    letterSpacing = DesignTokens.TitleSubpageTracking),
                color = MaterialTheme.colorScheme.onBackground
            )
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val singleColumn = maxWidth < 340.dp || LocalDensity.current.fontScale >= 1.3f
            // 手风琴分组：常用组默认展开、低频组默认收起；转换性能组跟「手动挡」数据走
            var outputOpen by rememberSaveable { mutableStateOf(true) }
            var postOpen by rememberSaveable { mutableStateOf(true) }
            var perfOpen by rememberSaveable { mutableStateOf(perf.manual) }
            var glassOpen by rememberSaveable { mutableStateOf(false) }
            var lookOpen by rememberSaveable { mutableStateOf(true) }
            var toolsOpen by rememberSaveable { mutableStateOf(false) }
            var logsOpen by rememberSaveable { mutableStateOf(false) }
            var aboutOpen by rememberSaveable { mutableStateOf(true) }
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp).navigationBarsPadding()
            ) {
                Spacer(Modifier.height(12.dp))
                // 静态摘要压成一行 caption（v3.1.0 设置页冷静收尾）：与主页胶囊、输出组
                // 三处重复的口径只留一行。16dp 内边距与下方组卡内容的左缘同一条线。
                // 断行规则：分隔点跟随后一段（行尾不吊一个「·」），末段粘成整体——
                // 路径长度可变，这行迟早要换行，不粘的话 360dp 默认目录下就是「…删除原 / 图」
                Text(
                    buildAnnotatedString {
                        append("已添加 $queueCount 张 ·\u00A0输出 ${if (moveToCamera) "DCIM/Camera" else outputRelPath} ·\u00A0")
                        if (deleteOriginal) {
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.error)) {
                                append(unbreakable("删除原图"))
                            }
                        } else {
                            append(unbreakable("保留原图"))
                        }
                    },
                    style = settingsDescriptionStyle(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                // 动态反馈行：摘要可以压成一行，反馈不能跟着撤。设置页里的动作——改输出目录、
                // 移动输出、清空日志、授权、忙时拒绝——都靠 ConvertCenter.statusText 说话；
                // 撤掉这一行它们就成了「点了没反应」（单测只断言状态变量，看不见这种哑火）。
                // 有话才出现；比上方静态摘要深一档，读起来是「刚发生的事」而不是又一行小字。
                if (statusText.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        statusText,
                        style = settingsDescriptionStyle(),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 16.dp).testTag("settings_status_line")
                    )
                }
                AccordionSection("输出", "output", outputOpen, { outputOpen = !outputOpen }) {
                    SettingsLinkCard("输出目录", outputRelPath, onEditOutputPath)
                }
                AccordionSection("转换后处理", "post", postOpen, { postOpen = !postOpen }) {
                    // 磁贴改标准行（v3.1.0）：文字左、开关右，与组标题条同一条阅读轴
                    SettingsToggleRow(
                        "移到相机相册", "保存到 DCIM/Camera",
                        moveToCamera, !isBusy, onToggleMoveToCamera
                    )
                    AccordionDivider()
                    SettingsToggleRow(
                        "删除原图", "转换成功后处理原${unbreakable("文件")}",
                        deleteOriginal, !isBusy, onToggleDeleteOriginal
                    )
                }
                AccordionSection("转换性能", "perf", perfOpen, { perfOpen = !perfOpen }) {
                    SettingsCard(modifier = Modifier.testTag("settings_performance_card")) {
                        // 外层 SettingsCard 已给过 16dp 内容内边距：行内不再缩进
                        SettingsToggleRow(
                            "手动调节性能",
                            // 两条说明末尾的双字词粘成整体：窄行 + 大字号下否则会断成
                            // 「…旋钮执 / 行」「…决定（推 / 荐）」，后者是 320dp 下的默认状态
                            if (perf.manual) "手动挡：按下面的旋钮${unbreakable("执行")}"
                            else "自动挡：按设备内存自动决定${unbreakable("（推荐）")}",
                            perf.manual, true,
                            { on ->
                                onPerfChange(
                                    if (on) perf.applyPreset(com.vliveconvert.app.service.PerfPreset.Balanced)
                                    else perf.copy(manual = false))
                            },
                            inset = 0.dp
                        )
                        // 自动↔手动内容切换：淡入+轻上滑（与底栏三态切换同一套曲线）；
                        // 高度差用 SizeTransform 平滑过渡，减少动效时直切
                        val reduceMotion = LocalReduceMotion.current
                        AnimatedContent(
                            targetState = perf.manual,
                            transitionSpec = {
                                if (reduceMotion) {
                                    (fadeIn(snap()) togetherWith fadeOut(snap()))
                                } else {
                                    (fadeIn(tween(220, easing = EaseOutStrong)) +
                                        slideInVertically(tween(220, easing = EaseOutStrong)) { it / 6 }
                                    ) togetherWith
                                        (fadeOut(tween(140))) using MotionTokens.stateSizeTransform(reduceMotion)
                                }
                            },
                            label = "perfModeSwitch"
                        ) { manual ->
                            if (!manual) {
                                Column {
                                    Spacer(Modifier.height(12.dp))
                                    GlassDivider()
                                    Spacer(Modifier.height(12.dp))
                                    Text(perfAutoDetail, style = settingsDescriptionStyle(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(4.dp))
                                    Text(deviceInfo, style = settingsDescriptionStyle(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } else {
                                Column {
                                    Spacer(Modifier.height(12.dp))
                                    GlassDivider()
                                    Spacer(Modifier.height(12.dp))
                                    Text("一键预设（填充下面四个旋钮）", style = settingsDescriptionStyle(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(Modifier.height(6.dp))
                                    // 量墨迹：InlineTextButton 文字内边距 10dp，行整体左移 10dp
                                    // 让「省电/均衡/性能」的字左缘与下方旋钮标题左缘对齐
                                    val view = LocalView.current
                                    GlassChipRow(
                                        labels = com.vliveconvert.app.service.PerfPreset.entries.map { it.label },
                                        descriptions = com.vliveconvert.app.service.PerfPreset.entries.map {
                                            "转换预设${it.label}"
                                        },
                                        onSelect = { index ->
                                            val p = com.vliveconvert.app.service.PerfPreset.entries[index]
                                            // 预设是「一键落定」：CONFIRM 触觉 + 旋钮弹簧滑移到新值
                                            view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                            onPerfChange(perf.applyPreset(p))
                                        }
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    PerfSlider("转换并发", "并发 ${perf.concurrency} 张",
                                        perf.concurrency.toFloat(), 1f..8f, steps = 6, hapticStep = true
                                    ) { v ->
                                        onPerfChange(perf.copy(concurrency = v.roundToInt().coerceIn(1, 8)))
                                    }
                                    PerfSlider("内存预算上限", "约 ${perf.memoryLimitMb} MB",
                                        perf.memoryLimitMb.toFloat(),
                                        128f..com.vliveconvert.app.service.PerfSettings.memoryUpperMb().toFloat(),
                                        steps = 0, hapticStep = false
                                    ) { v ->
                                        onPerfChange(perf.copy(memoryLimitMb = v.roundToInt()
                                            .coerceIn(128, com.vliveconvert.app.service.PerfSettings.memoryUpperMb())))
                                    }
                                    PerfSlider("相册扫描线程", "${perf.scanThreads} 个",
                                        perf.scanThreads.toFloat(), 1f..8f, steps = 6, hapticStep = true
                                    ) { v ->
                                        onPerfChange(perf.copy(scanThreads = v.roundToInt().coerceIn(1, 8)))
                                    }
                                    PerfSlider("缩略图线程", "${perf.thumbThreads} 个",
                                        perf.thumbThreads.toFloat(), 1f..8f, steps = 6, hapticStep = true
                                    ) { v ->
                                        onPerfChange(perf.copy(thumbThreads = v.roundToInt().coerceIn(1, 8)))
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "修改对下一批转换生效；拧过头也有内存预算闸和自动重试兜底。",
                                        style = settingsDescriptionStyle(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                AccordionSection("玻璃效果", "glass", glassOpen, { glassOpen = !glassOpen }) {
                    SettingsCard(modifier = Modifier.testTag("settings_glass_card")) {
                        Text("玻璃画质", style = settingsCardTitleStyle(),
                            color = MaterialTheme.colorScheme.onSurface)
                        Spacer(Modifier.height(2.dp))
                        val qualityView = LocalView.current
                        GlassSegmented(
                            options = com.vliveconvert.app.service.GlassQuality.entries,
                            selected = perf.glassQuality,
                            label = { it.label },
                            description = { "玻璃画质${it.label}" },
                            onSelect = { q ->
                                // 与转换预设同一套「一键落定」反馈
                                qualityView.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
                                onPerfChange(perf.copy(glassQuality = q))
                            }
                        )
                        Spacer(Modifier.height(4.dp))
                        Text("只降光学成本，不改变「是玻璃」；标准=当前观感。",
                            style = settingsDescriptionStyle(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(12.dp))
                        // 与本页其它开关同一约定：点标签整行即切换（toggleable 挂 Row，
                        // Switch 只作显示，避免双触发）
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .toggleable(
                                    value = perf.pauseGlassOnScroll,
                                    role = Role.Switch,
                                    onValueChange = { onPerfChange(perf.copy(pauseGlassOnScroll = it)) }),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("滚动时降低玻璃成本", style = settingsCardTitleStyle(),
                                    color = MaterialTheme.colorScheme.onSurface)
                                Text("滚动/惯性期间临时降采样，停手即恢复", style = settingsDescriptionStyle(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            GlassSwitch(
                                checked = perf.pauseGlassOnScroll,
                                enabled = true
                            )
                        }
                    }
                }
                AccordionSection("外观", "look", lookOpen, { lookOpen = !lookOpen }) {
                    SettingsToggleRow(
                        "跟随系统取色", "莫奈取色，关闭回品牌蓝",
                        dynamicColor, true, onToggleDynamicColor
                    )
                    AccordionDivider()
                    SettingsToggleRow(
                        "减少动效", "减少高光与弹窗动画",
                        reduceMotion, true, onToggleReduceMotion
                    )
                }
                AccordionSection("工具", "tools", toolsOpen, { toolsOpen = !toolsOpen }) {
                    SettingsPair(singleColumn,
                        first = { modifier ->
                            SettingsToolCard(
                                Icons.Filled.DateRange, "修复文件时间", "按拍摄时间校正",
                                onOpenFixTime, modifier
                            )
                        },
                        second = { modifier ->
                            SettingsToolCard(
                                Icons.Filled.Build, "修复破损实况",
                                // 「合并成实况，保留原文件」在 390dp 默认字号下末行只剩「件」
                                "合并成实况照片，保留原文件",
                                onOpenBrokenRepair, modifier
                            )
                        }
                    )
                    // 组卡内多块内容用分隔线衔接（一段一卡）：替代原卡片间 12dp 空隙
                    AccordionDivider()
                    // 下面两条说明在 360dp 下各留过一个孤字（「…诊断报 / 告」「…相机相 / 册」），
                    // 压短到一行放得下；断行由 UiOrphanGuardTest 按各机型宽度守着
                    SettingsPair(singleColumn,
                        first = { modifier ->
                            SettingsToolCard(
                                Icons.Filled.Place, "找回位置", "体检并修复位置",
                                onRepairLocationDisplay, modifier, available = !isBusy
                            )
                        },
                        second = { modifier ->
                            SettingsToolCard(
                                Icons.AutoMirrored.Filled.ArrowForward, "移动输出到相册",
                                "搬进相机相册", onMoveOutputsToCamera,
                                modifier, available = !isBusy
                            )
                        }
                    )
                }
                AccordionSection("记录与诊断", "logs", logsOpen, { logsOpen = !logsOpen }) {
                    SettingsLinkCard(
                        "转换与修复记录（$batchLogCount）", "查看最近 50 批的结果与产物",
                        onOpenBatchLog
                    )
                    AccordionDivider()
                    SettingsPair(singleColumn,
                        first = { modifier ->
                            SettingsToolCard(
                                Icons.Filled.Share, "导出崩溃日志（$crashLogCount）",
                                "导出到 Download", onExportCrashLogs,
                                modifier
                            )
                        },
                        second = { modifier ->
                            SettingsToolCard(
                                Icons.Filled.Delete, "清空崩溃日志", "删除后不可恢复",
                                onClearCrashLogs, modifier,
                                available = crashLogCount > 0, destructive = true
                            )
                        }
                    )
                }
                AccordionSection("关于", "about", aboutOpen, { aboutOpen = !aboutOpen }) {
                    SettingsLinkCard(
                        "关于与开源许可", "版本信息与 GPL-3.0 许可证", onOpenAbout
                    )
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    "$appName $versionName · 本地处理，不联网",
                    style = TextStyle(fontSize = DesignTokens.BodySmall),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}

/**
 * 可折叠设置分组（手风琴），v3.1.0 一段一块玻璃：组标题条与内容同住一张玻璃卡，
 * 内嵌内容卡经 [LocalInAccordionCard] 自动去外壳，不再出现卡中卡；组内多块内容
 * 用 GlassDivider 衔接。
 * 整行标题条仍是 ≥48dp 触控热区，点按展开 / 收起；箭头 180° 翻转 + 内容 220ms
 * 自上而下展开、160ms 收起；开启「减少动效」时瞬时切换且不播放按压缩放。
 * 标题条左侧原 12dp 渐变短横线撤下：折叠状态由箭头翻转表达，横线读起来像「删除」。
 */
@Composable
private fun AccordionSection(
    title: String,
    tag: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    val dark = isDarkGlass()
    val reduceMotion = LocalReduceMotion.current
    val base = if (dark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White
    val labelColor = if (expanded) MaterialTheme.colorScheme.onSurface
    else MaterialTheme.colorScheme.onSurfaceVariant
    val chevronColor = MaterialTheme.colorScheme.onSurfaceVariant
    val radius = DesignTokens.SettingsCardRadius
    val shape = continuousShape(radius)
    val shadowShape = RoundedCornerShape(radius)
    val interaction = remember { MutableInteractionSource() }
    val pressScale by rememberPressWobble(interaction)
    val chevronAngle by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = if (reduceMotion) snap() else tween(220, easing = EaseOutStrong),
        label = "accordionChevron_$tag"
    )
    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(DesignTokens.SectionTop))
        Box(
            Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            base.copy(alpha = if (dark) 0.72f else 0.68f),
                            base.copy(alpha = if (dark) 0.44f else 0.34f)
                        )
                    )
                )
                .border(
                    1.dp,
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (dark) 0.26f else 0.96f),
                            Color.White.copy(alpha = if (dark) 0.06f else 0.28f)
                        )
                    ),
                    shadowShape
                )
        ) {
            // 顶高光 + 底部厚度阴影：与 SettingsCard 同一套玻璃材质
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = if (dark) 0.07f else 0.30f), Color.Transparent),
                        startY = 0f,
                        endY = 240f
                    )
                )
            )
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = if (dark) 0.12f else 0.05f))
                    )
                )
            )
            Column {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = DesignTokens.InteractiveMinHeight)
                        .testTag("settings_acc_$tag")
                        .graphicsLayer { scaleX = pressScale.x.value; scaleY = pressScale.y.value }
                        .clickable(
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Button,
                            onClick = onToggle
                        )
                        .semantics { stateDescription = if (expanded) "已展开" else "已收起" }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        title,
                        style = glassSectionLabelStyle().copy(color = labelColor),
                        modifier = Modifier.weight(1f).semantics { heading() }
                    )
                    Spacer(Modifier.width(8.dp))
                    Canvas(
                        Modifier
                            .size(20.dp)
                            .graphicsLayer { rotationZ = chevronAngle }
                    ) {
                        val stroke = 2.dp.toPx()
                        val cx = size.width / 2
                        val cy = size.height / 2
                        val halfW = 5.dp.toPx()
                        val halfH = 3.dp.toPx()
                        drawLine(
                            chevronColor,
                            Offset(cx - halfW, cy - halfH),
                            Offset(cx, cy + halfH),
                            stroke,
                            StrokeCap.Round
                        )
                        drawLine(
                            chevronColor,
                            Offset(cx, cy + halfH),
                            Offset(cx + halfW, cy - halfH),
                            stroke,
                            StrokeCap.Round
                        )
                    }
                }
                AnimatedVisibility(
                    visible = expanded,
                    enter = if (reduceMotion) EnterTransition.None
                    else expandVertically(
                        animationSpec = tween(220, easing = EaseOutStrong),
                        expandFrom = Alignment.Top
                    ) + fadeIn(tween(160, easing = EaseOutStrong)),
                    exit = if (reduceMotion) ExitTransition.None
                    else shrinkVertically(
                        animationSpec = tween(160, easing = EaseOutStrong),
                        shrinkTowards = Alignment.Top
                    ) + fadeOut(tween(100))
                ) {
                    Column(Modifier.fillMaxWidth()) {
                        CompositionLocalProvider(LocalInAccordionCard provides true) {
                            content()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    // 设置页统一材质：连续曲率 + 细边 + 顶部高光 + 底部厚度阴影。
    // 内容卡不再叠外投影，避免玻璃面变成“塑料板”；强材质只留给浮动 Dock。
    // 一段一卡（v3.1.0）：AccordionSection 的组卡已经提供玻璃材质，内嵌内容只留行排版
    if (LocalInAccordionCard.current) {
        Box(modifier) {
            Column(Modifier.padding(DesignTokens.CardContentPadding), content = content)
        }
        return
    }
    val dark = isDarkGlass()
    val radius = DesignTokens.SettingsCardRadius
    val shape = continuousShape(radius)
    val shadowShape = RoundedCornerShape(radius)
    val base = if (dark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        base.copy(alpha = if (dark) 0.72f else 0.68f),
                        base.copy(alpha = if (dark) 0.44f else 0.34f)
                    )
                )
            )
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (dark) 0.26f else 0.96f),
                        Color.White.copy(alpha = if (dark) 0.06f else 0.28f)
                    )
                ),
                shadowShape
            )
    ) {
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = if (dark) 0.07f else 0.30f), Color.Transparent),
                    startY = 0f,
                    endY = 240f
                )
            )
        )
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, Color.Black.copy(alpha = if (dark) 0.12f else 0.05f))
                )
            )
        )
        Column(Modifier.padding(DesignTokens.CardContentPadding), content = content)
    }
}

@Composable
private fun SettingsPair(
    singleColumn: Boolean,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit
) {
    if (singleColumn) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        // 逐行测量最高卡片，避免两列各自排版使第二行错位。
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            first(Modifier.weight(1f).fillMaxHeight())
            second(Modifier.weight(1f).fillMaxHeight())
        }
    }
}

@Composable
private fun SettingsGlyph(icon: ImageVector, tint: Color) {
    GlassIconTile(size = 34.dp, tint = tint) {
        Icon(icon, contentDescription = null, tint = tint,
            modifier = Modifier.size(18.dp).opticalCenter(icon, 18.dp))
    }
}

@Composable
private fun SettingsToolCard(
    icon: ImageVector,
    title: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier,
    available: Boolean = true,
    destructive: Boolean = false
) {
    val accent = when {
        !available -> MaterialTheme.colorScheme.onSurfaceVariant
        destructive -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.primary
    }
    // 忙时仍交由业务回调解释原因，不把操作卡变成无反馈的死区。
    val interaction = remember { MutableInteractionSource() }
    val pressScale by rememberPressWobble(interaction)
    SettingsCard(modifier
        .graphicsLayer { scaleX = pressScale.x.value; scaleY = pressScale.y.value }
        .clip(continuousShape(28.dp))
        .clickable(interactionSource = interaction, indication = null,
            role = Role.Button, onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            SettingsGlyph(icon, accent)
            Spacer(Modifier.weight(1f))
            SettingsChevron(MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(12.dp))
        Text(title, style = settingsCardTitleStyle(),
            color = if (destructive && available) accent else MaterialTheme.colorScheme.onSurface)
        Spacer(Modifier.height(4.dp))
        Text(description, style = settingsDescriptionStyle(),
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * 标准开关行（v3.1.0 磁贴改行）：文字左、开关右，与组标题条同一条阅读轴；
 * 整行 toggleable 点一次切换（Switch 只作显示），≥62dp 触控高度，按压缩放反馈保留。
 *
 * 行内不带图标磁贴：例图定稿就是「文字左、开关右」，磁贴的彩色会跟组标题抢注意力，
 * 还会把行文字推离标题的阅读轴。
 * 内边距挂在 toggleable **之内**（与组标题条同一做法）：触控区贯通整张组卡宽，墨迹缩进。
 * [inset] 只在调用方已经给过内容内边距时（去壳的 [SettingsCard] 内）传 0。
 */
@Composable
private fun SettingsToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    inset: Dp = DesignTokens.CardContentPadding
) {
    val interaction = remember { MutableInteractionSource() }
    val pressScale by rememberPressWobble(interaction)
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 62.dp)
            .graphicsLayer { scaleX = pressScale.x.value; scaleY = pressScale.y.value }
            .toggleable(value = checked, enabled = enabled, role = Role.Switch,
                interactionSource = interaction, indication = null,
                onValueChange = onToggle)
            .padding(horizontal = inset),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = settingsCardTitleStyle(),
                color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(2.dp))
            Text(description, style = settingsDescriptionStyle(),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(8.dp))
        // 标签挂在外层 Box 上：GlassSwitch 自身 clearAndSetSemantics，同一节点上的
        // 其它语义会被它整个替换掉，标签放它身上量不到
        Box(Modifier.testTag("settings_toggle_switch")) {
            GlassSwitch(checked = checked, enabled = enabled)
        }
    }
}

/**
 * 组卡内两块内容之间的发丝线：两端随内容缩进。贯到玻璃卡边缘的整线读起来
 * 像把卡切断；缩进后只表示「同一组里的下一行」。
 */
@Composable
private fun AccordionDivider() {
    GlassDivider(startInset = DesignTokens.CardContentPadding, endInset = DesignTokens.CardContentPadding)
}

@Composable
private fun SettingsLinkCard(title: String, description: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressScale by rememberPressWobble(interaction)
    SettingsCard(Modifier
        .graphicsLayer { scaleX = pressScale.x.value; scaleY = pressScale.y.value }
        .clip(continuousShape(28.dp))
        .clickable(interactionSource = interaction, indication = null,
            role = Role.Button, onClick = onClick)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, style = settingsCardTitleStyle(), color = MaterialTheme.colorScheme.onSurface)
                Spacer(Modifier.height(4.dp))
                Text(description, style = settingsDescriptionStyle(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(Modifier.width(8.dp))
            SettingsChevron(MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** 墨迹右缘贴齐内容右线：系统箭头的字形内缩约 7dp，和开关轨道对不齐 */
@Composable
private fun SettingsChevron(color: Color) {
    Canvas(Modifier.size(20.dp)) {
        val stroke = 2.dp.toPx()
        val right = size.width - stroke / 2
        val left = right - 5.dp.toPx()
        val centerY = size.height / 2
        val half = 5.dp.toPx()
        drawLine(color, Offset(left, centerY - half), Offset(right, centerY),
            stroke, StrokeCap.Round)
        drawLine(color, Offset(right, centerY), Offset(left, centerY + half),
            stroke, StrokeCap.Round)
    }
}

/**
 * 设置页的卡片 / 行标题。lineBreak 取 Heading：标题一旦放不下一行，两行长度会被匀开
 * （「移动输出 / 到相册」），而不是把第一行填满再甩一个字下去（「移动输出到相 / 册」，
 * 360dp 加大字号下的真实断法）。标题不能用 unbreakable() 粘——测试都按全文找标签。
 */
private fun settingsCardTitleStyle() = TextStyle(
    fontSize = 15.sp, lineHeight = 20.sp,
    fontWeight = FontWeight.SemiBold,
    lineBreak = LineBreak.Heading
)

private fun settingsDescriptionStyle() = TextStyle(
    fontSize = DesignTokens.Body, lineHeight = 19.sp
)

/** 性能旋钮行：标题 + 当前值 + 滑杆（读屏读「标题，当前值」）。
 *  动效：程序性变更（点预设/开关）时旋钮弹簧滑移到新值，拖动中直接跟手不打架；
 *  整数档滑杆跨档时 CLOCK_TICK 触觉（音量条同款）。减少动效时全部退化为直变。 */
@Composable
private fun PerfSlider(
    title: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    hapticStep: Boolean,
    onChange: (Float) -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = settingsCardTitleStyle(),
                color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
            // 数值变化轻跳一下（上滑 6dp + 淡入），比原地换字有「生效了」的确认感
            AnimatedContent(
                targetState = valueLabel,
                transitionSpec = {
                    if (reduceMotion) fadeIn(snap()) togetherWith fadeOut(snap())
                    else (fadeIn(tween(160, easing = EaseOutStrong)) +
                        slideInVertically(tween(160, easing = EaseOutStrong)) { it / 2 }) togetherWith
                        fadeOut(tween(90))
                },
                label = "perfValue_$title"
            ) { label ->
                Text(label, style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary)
            }
        }
        LiquidGlassSlider(
            title = title,
            value = value,
            valueRange = range,
            steps = steps,
            valueLabel = valueLabel,
            hapticStep = hapticStep,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth()
        )
    }
}


/** 一键预设：三枚等宽玻璃胶囊（动作，不表示选中态）。 */
@Composable
private fun GlassChipRow(
    labels: List<String>,
    descriptions: List<String>,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        labels.forEachIndexed { index, label ->
            GlassChip(
                label = label,
                description = descriptions.getOrElse(index) { label },
                onClick = { onSelect(index) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun GlassChip(
    label: String,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isDarkGlass()
    val primary = MaterialTheme.colorScheme.primary
    val interaction = remember { MutableInteractionSource() }
    val pressScale by rememberPressWobble(interaction)
    Box(
        modifier
            .height(DesignTokens.InteractiveMinHeight)
            .graphicsLayer { scaleX = pressScale.x.value; scaleY = pressScale.y.value }
            .shadow(
                8.dp, CircleShape, clip = false,
                ambientColor = Color.Black.copy(alpha = if (dark) 0.30f else 0.10f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.22f else 0.06f)
            )
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        primary.copy(alpha = if (dark) 0.26f else 0.16f),
                        primary.copy(alpha = if (dark) 0.12f else 0.07f)
                    )
                )
            )
            .border(1.dp, primary.copy(alpha = if (dark) 0.30f else 0.22f), CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .semantics(mergeDescendants = true) { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(
            label,
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = primary
        )
    }
}

/** 二/三档玻璃分段：白色玻璃胶囊滑块 + 弹簧过渡。 */
@Composable
private fun <T> GlassSegmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    description: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isDarkGlass()
    val reduceMotion = LocalReduceMotion.current
    val primary = MaterialTheme.colorScheme.primary
    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(DesignTokens.InteractiveMinHeight)
            .clip(CircleShape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (dark) 0.12f else 0.55f),
                        Color.White.copy(alpha = if (dark) 0.04f else 0.25f)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = if (dark) 0.16f else 0.80f), CircleShape)
            .padding(4.dp)
    ) {
        val count = options.size.coerceAtLeast(1)
        val segmentWidth = maxWidth / count
        val index = options.indexOf(selected).coerceAtLeast(0)
        val target = segmentWidth * index
        val offset by animateDpAsState(
            targetValue = target,
            animationSpec = if (reduceMotion) snap()
            else spring(dampingRatio = 0.72f, stiffness = 420f),
            label = "glassSegment"
        )
        // 旅行透镜（liquid-glass GlassLens 移植）：档位切换时滑块「过胀」——
        // 4t(1-t) 在行程中点达峰 12%，像液体流过去而不是硬片平移；归位即复原
        val travel = remember { Animatable(0f) }
        LaunchedEffect(index) {
            if (reduceMotion) travel.snapTo(1f)
            else {
                travel.snapTo(0f)
                travel.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 380f))
            }
        }
        Box(
            Modifier
                .offset(x = offset)
                .width(segmentWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    val t = travel.value
                    val swell = 4f * t * (1f - t)
                    scaleX = 1f + 0.12f * swell
                    scaleY = 1f + 0.12f * swell
                }
                .shadow(
                    6.dp, CircleShape, clip = false,
                    ambientColor = Color.Black.copy(alpha = if (dark) 0.34f else 0.10f),
                    spotColor = Color.Black.copy(alpha = if (dark) 0.24f else 0.06f)
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (dark) 0.18f else 0.88f),
                            Color.White.copy(alpha = if (dark) 0.08f else 0.58f)
                        )
                    )
                )
                .border(1.dp, Color.White.copy(alpha = if (dark) 0.20f else 0.92f), CircleShape)
        )
        Row(Modifier.fillMaxSize()) {
            options.forEach { option ->
                val isSelected = option == selected
                val optionInteraction = remember(option) { MutableInteractionSource() }
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = optionInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = { onSelect(option) }
                        )
                        .semantics(mergeDescendants = true) {
                            contentDescription = description(option)
                            // 读屏据此播报「已选中」：分段控件里哪一档生效的可见信号
                            this.selected = isSelected
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label(option),
                        style = TextStyle(
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** 玻璃开关：轨道/滑块都是玻璃材质；语义由外层 toggleable 行承担。 */
@Composable
private fun GlassSwitch(checked: Boolean, enabled: Boolean) {
    val dark = isDarkGlass()
    val reduceMotion = LocalReduceMotion.current
    val primary = MaterialTheme.colorScheme.primary
    val offset by animateDpAsState(
        targetValue = if (checked) 20.dp else 0.dp,
        animationSpec = if (reduceMotion) snap()
        else spring(dampingRatio = 0.62f, stiffness = 520f),
        label = "glassSwitch"
    )
    Box(
        Modifier
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f }
            .size(50.dp, 30.dp)
            .shadow(
                6.dp, CircleShape, clip = false,
                ambientColor = Color.Black.copy(alpha = if (dark) 0.34f else 0.12f),
                spotColor = Color.Black.copy(alpha = if (dark) 0.24f else 0.08f)
            )
            .clip(CircleShape)
            .background(
                if (checked) {
                    Brush.verticalGradient(listOf(lerp(primary, Color.White, 0.18f), primary))
                } else {
                    Brush.verticalGradient(
                        listOf(
                            if (dark) Color(0xFF3B3B44) else Color(0xFFD9D7E3),
                            if (dark) Color(0xFF2C2C34) else Color(0xFFC9C7D4)
                        )
                    )
                }
            )
            .border(1.dp, Color.White.copy(alpha = if (dark) 0.18f else 0.70f), CircleShape)
            .clearAndSetSemantics {}
    ) {
        Box(
            Modifier
                .offset(x = 2.dp + offset)
                .align(Alignment.CenterStart)
                .size(26.dp)
                .shadow(
                    5.dp, CircleShape, clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.18f),
                    spotColor = Color.Black.copy(alpha = 0.12f)
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White,
                            if (dark) Color(0xFFD9DBE4) else Color(0xFFF3F2F8)
                        )
                    )
                )
                .border(1.dp, Color.White.copy(alpha = 0.90f), CircleShape)
        ) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 4.dp)
                    .width(14.dp)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.90f), Color.White.copy(alpha = 0.20f))
                        )
                    )
            )
        }
    }
}
