package com.vliveconvert.app.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import com.vliveconvert.app.R
import com.vliveconvert.app.ui.theme.statusColors
import dev.chrisbanes.haze.HazeState
import com.vliveconvert.app.ui.theme.DesignTokens
import com.vliveconvert.app.ui.dock.LiquidDock
import com.vliveconvert.app.ui.dock.LiquidGlassBox
import com.vliveconvert.app.ui.dock.LiquidGlassOptics
import com.vliveconvert.app.ui.dock.RainbowRim
import com.vliveconvert.app.ui.motion.MotionTokens

/**
 * 主界面：待转换列表 + 开始转换。
 *
 * 信息架构（v1.3.0 重排）：主界面只保留「选照片 → 转换」主路径。
 * 低频项（输出目录 / 两个开关 / 修复时间 / 移到相机 / 日志）全部收进 [SettingsScreen]，
 * 顶栏只剩标题与设置入口，底部只剩设置摘要 + 两个主按钮——照片列表因此获得绝大部分竖向空间。
 */
@Composable
fun MainScreen(
    items: List<ConvertItem>,
    /** 应用内品牌名（统一取自 R.string.app_display_name，避免多处硬编码） */
    appName: String,
    statusText: String,
    isConverting: Boolean,
    /** 批次刚结束的「完成节拍」：底栏在此状态下再多停一会儿（见 ConvertCenter.finishedBeat） */
    finishedBeat: Boolean,
    progress: Float,
    progressDetail: String,
    pendingRestoreCount: Int,
    onRestoreOriginals: () -> Unit,
    /** 位置权限缺失：转换会因系统读取层脱敏而丢失 GPS 地点信息 */
    locationMissing: Boolean,
    onGrantLocation: () -> Unit,
    /** 已完成但丢了位置的可重转条数：>0 时显示「重新转换找回位置」入口 */
    reconvertCount: Int,
    onReconvertLostGps: () -> Unit,
    /** 进程被杀后恢复的待转换条数：>0 时提示卡给「开始转换」入口（不再塞顶栏小字） */
    recoveredQueueCount: Int = 0,
    /** 单个条目行内「重转」 */
    onReconvertItem: (ConvertItem) -> Unit,
    outputRelPath: String,
    moveToCamera: Boolean,
    deleteOriginal: Boolean,
    onOpenSettings: () -> Unit,
    onShowStatusDetail: () -> Unit,
    onCancelConvert: () -> Unit,
    onAddMore: () -> Unit,
    onStartConvert: () -> Unit,
    onClearAll: () -> Unit,
    /** 失败条目数：>0 且空闲时显示「重试失败 N」 */
    failedCount: Int = 0,
    onRetryFailed: () -> Unit = {},
    /** 完成条目的分享（含产物 URI 的行才显示入口） */
    onShareItem: (ConvertItem) -> Unit = {},
    /** 点缩略图看大图（列表与网格都支持；复用选择器的查看器） */
    onPreviewItem: (ConvertItem) -> Unit = {},
    onRemove: (ConvertItem) -> Unit,
    hazeState: HazeState = rememberGlassHazeState()
) {
    val pendingCount = items.count { !it.done && !it.failed }
    // 列表滚动到 Dock 下方时，最后一行仍能滚出来；只有确实滚得动时才垫，
    // 否则 5 条照片也会在玻璃面板尾部拖出一截约 110dp 的空白
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    // 主队列浏览模式：列表（默认，状态详细）/ 网格（认照片）。偏好持久化，切换不丢队列状态。
    val prefs = LocalContext.current.getSharedPreferences("vliveconvert", 0)
    var viewMode by remember { mutableStateOf(prefs.getString("main_view_mode", "list") ?: "list") }
    fun setViewMode(mode: String) {
        viewMode = mode
        prefs.edit().putString("main_view_mode", mode).apply()
    }
    // 列表容器底边 与 摘要胶囊顶边的实测位置：用来算「浮层到底盖住了多少」。
    // 别用常量估——Dock 三态高度不同，实测在 360dp 机器上盖住 152dp 而不是 132dp。
    var listBottomPx by remember { mutableFloatStateOf(0f) }
    var panelBottomPx by remember { mutableFloatStateOf(0f) }
    var summaryTopPx by remember { mutableFloatStateOf(0f) }
    // 清空滑动确认弹窗（liquid-glass 词汇）
    var showSlideConfirm by remember { mutableStateOf(false) }
    // 底栏透镜引导：全应用最独特的手势，不按住永远发现不了；看过一次就不再打扰
    var lensHintShown by remember { mutableStateOf(prefs.getBoolean("dock_lens_hint", false)) }
    // 提示卡的「展开 / 收起」：把被折叠的提醒原地放出来（不必存盘——转个屏收回并无损失）
    var noticesExpanded by remember { mutableStateOf(false) }

    // 滚动降成本（opt-in，默认关）：滚动期间临时降低玻璃采样，停手即恢复，观感不丢。
    // 滚动状态在 GlassScrollPauseScope 内读取——MainScreen 不随滚动起停重组
    GlassScrollPauseScope(listState, gridState) {
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .glassWallpaper()
                .glassBackdropSource(hazeState)
        ) {
        // ── 顶栏：大标题 + 添加入口 + 设置 ──
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = DesignTokens.ScreenHMargin, end = DesignTokens.ScreenHMargin, top = 10.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(appName, style = glassTitleStyle())
                Spacer(Modifier.height(2.dp))
                Text(stringResource(R.string.app_tagline), style = glassSubtitleStyle())
            }
            // 顶栏不再放「+ / 设置」：选择与设置统一走底栏 Dock，避免两个入口
        }

        // ── 提示卡片：业务提醒 + 引导 + 状态摘要，全部收进同一张卡（v3.1.0 消息面合一）──
        // 语义色只落在「圆点 + 动作文字」上、底色统一为中性容器色：
        // 这样多条同现时是「一组提示」，而不是三条不同颜色的色带横贯屏幕。
        // 动作预算：primary 只给阻塞级下一步（开始转换/去授权），其余动作中性色。
        // 文案句尾的词粘成整体（unbreakable）：提示行窄，大字号下会换行，不粘则末行只剩「息」
        val businessNotices = buildList {
            if (recoveredQueueCount > 0 && !isConverting) add(
                Notice("上次转换被中断，$recoveredQueueCount 张待转换可" + unbreakable("继续"),
                    "开始转换", MaterialTheme.colorScheme.primary,
                    Icons.Filled.PlayArrow, onStartConvert,
                    MaterialTheme.colorScheme.primary))
            if (locationMissing) add(
                // 与门禁行为一致：缺位置权限时「开始转换」被拦下（弹窗只有「去授权 / 取消」），
                // 不是「照样转换只是丢地点」——那样写会让人以为可以先转再补授权
                Notice("未授予「位置」权限，无法开始" + unbreakable("转换"),
                    "去授权", statusColors.warning, Icons.Filled.LocationOn, onGrantLocation,
                    MaterialTheme.colorScheme.primary))
            if (reconvertCount > 0 && !isConverting) add(
                // 文案压到一行：动作「重新转换」已经说明了后续，不必再写「授权后可找回」
                Notice("$reconvertCount 张照片缺位置" + unbreakable("信息"),
                    "重新转换", MaterialTheme.colorScheme.tertiary,
                    Icons.Filled.Refresh, onReconvertLostGps,
                    MaterialTheme.colorScheme.onSurfaceVariant))
            if (pendingRestoreCount > 0 && !isConverting) add(
                // 同上：保留「30 天内」这个期限，行内一行放得下
                Notice("$pendingRestoreCount 项原图 30 天内可" + unbreakable("恢复"),
                    "恢复", MaterialTheme.colorScheme.primary,
                    Icons.Filled.Delete, onRestoreOriginals,
                    MaterialTheme.colorScheme.onSurfaceVariant))
        }
        // 透镜提示钉住：没看过就必占一个可见位（排在业务提醒之后），
        // 不能被「还有 N 项」吞掉——v3.0.0 引导的价值就在「必现一次」；
        // 也不做 take(1)：权限提醒在场时引导照样可见，反之亦然
        val lensNotice = if (!lensHintShown && !isConverting) Notice(
            "按住底栏试试液态透镜——拖动它选择操作",
            // 「明白」而非「知道了」：后者与状态详情弹窗的确认按钮撞名，读屏/测试都会歧义
            "明白", MaterialTheme.colorScheme.primary,
            Icons.Filled.Info, {
                lensHintShown = true
                prefs.edit().putBoolean("dock_lens_hint", true).apply()
            },
            MaterialTheme.colorScheme.onSurfaceVariant)
        else null
        // 可见位只有两个：有引导时 = 首条业务提醒 + 引导；看完引导后 = 前两条业务提醒
        val visibleLimit = if (lensNotice != null) 1 else 2
        // 钉住的几条始终可见；其余的只活在下面的展开区里——两处不能重叠，
        // 否则展开后同一条提醒会出现两遍
        val pinnedBusiness = businessNotices.take(visibleLimit)
        val extraBusiness = businessNotices.drop(visibleLimit)
        val hasNoticeCard = pinnedBusiness.isNotEmpty() || lensNotice != null || statusText.isNotEmpty()
        if (hasNoticeCard) {
            GlassCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = DesignTokens.ScreenHMargin, vertical = 6.dp),
                radius = DesignTokens.CardRadius
            ) {
                val rows = ArrayList<CardRow>()
                pinnedBusiness.forEach { notice ->
                    rows.add(CardRow(dividerBefore = rows.isNotEmpty()) { NoticeRow(notice) })
                }
                lensNotice?.let { notice ->
                    rows.add(CardRow(dividerBefore = rows.isNotEmpty()) { NoticeRow(notice) })
                }
                if (extraBusiness.isNotEmpty()) {
                    // 被折叠的提醒原地展开，不弹窗：「状态详情」弹窗只有一行状态文字，
                    // 「恢复原图」「重新转换」这些只在此处有入口的动作在里面根本摸不到
                    // （test2 的「查看」就点进了这个死胡同，而折叠顺序让有时限的
                    // 「恢复原图」最先被折进去）。曲线与设置页手风琴同一条，减少动效时直切。
                    rows.add(CardRow(dividerBefore = false) {
                        val reduceMotion = LocalReduceMotion.current
                        AnimatedVisibility(
                            visible = noticesExpanded,
                            enter = if (reduceMotion) EnterTransition.None
                            else expandVertically(
                                tween(MotionTokens.SlowMs, easing = EaseOutStrong),
                                expandFrom = Alignment.Top
                            ) + fadeIn(tween(MotionTokens.BaseMs, easing = EaseOutStrong)),
                            exit = if (reduceMotion) ExitTransition.None
                            else shrinkVertically(
                                tween(MotionTokens.BaseMs, easing = EaseOutStrong),
                                shrinkTowards = Alignment.Top
                            ) + fadeOut(tween(MotionTokens.FastMs))
                        ) {
                            // 分隔线画在展开区内部：收起后不留一条悬空的线
                            Column {
                                extraBusiness.forEach { notice ->
                                    GlassDivider(startInset = 58.dp, modifier = Modifier.testTag("cardDivider"))
                                    NoticeRow(notice)
                                }
                            }
                        }
                    })
                    rows.add(CardRow(dividerBefore = true) {
                        NoticeOverflowRow(
                            if (noticesExpanded) "已展开全部提醒" else "还有 ${extraBusiness.size} 项提醒",
                            if (noticesExpanded) "收起" else "展开"
                        ) { noticesExpanded = !noticesExpanded }
                    })
                }
                if (statusText.isNotEmpty()) {
                    // 卡里只有状态摘要这一行时（引导已看过、无业务提醒——转换完成后的常态）
                    // 不能在卡顶画一条上面什么都没有的分隔线
                    rows.add(CardRow(dividerBefore = rows.isNotEmpty()) {
                        SummaryStatusRow(statusText, onShowStatusDetail)
                    })
                }
                rows.forEach { row ->
                    if (row.dividerBefore) {
                        GlassDivider(startInset = 58.dp, modifier = Modifier.testTag("cardDivider"))
                    }
                    row.content()
                }
            }
        }
        val reduceMotion = LocalReduceMotion.current

        // ── 列表头 ──
        if (items.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    // end 6dp：文字按钮的视觉字缘比 48dp 触控框缩进 10dp，
                    // 6+10=16dp，正好落到全页右基线（与左缘 16dp 对称）
                    .padding(start = 16.dp, end = 6.dp, bottom = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    // 「转换中 ·」前缀去重（v3.1.0）：转换状态由胶囊表达，列表头只报数量
                    "已选 ${items.size} 张",
                    style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface)
                )
                Spacer(Modifier.weight(1f))
                if (!isConverting && failedCount > 0) {
                    InlineTextButton(
                        text = "重试失败 $failedCount",
                        contentColor = MaterialTheme.colorScheme.tertiary,
                        onClick = onRetryFailed,
                        style = TextStyle(fontSize = 14.sp)
                    )
                    Spacer(Modifier.width(12.dp))
                }
                if (!isConverting) {
                    InlineTextButton(
                        text = if (viewMode == "grid") "列表" else "网格",
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        onClick = { setViewMode(if (viewMode == "grid") "list" else "grid") },
                        style = TextStyle(fontSize = 14.sp)
                    )
                    Spacer(Modifier.width(12.dp))
                    InlineTextButton(
                        text = "清空",
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        // 破坏性动作走滑动确认（liquid-glass 词汇）：误触滑一半就回弹，
                        // 滑满或一记轻甩才真的清空
                        onClick = { showSlideConfirm = true },
                        style = TextStyle(fontSize = 14.sp)
                    )
                }
            }
        }

        // ── 列表 ──
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // v1.8.5：空状态 ↔ 列表不再瞬间跳切（加第一张照片/清空时肉眼可见地切换）
            AnimatedContent(
                targetState = items.isEmpty(),
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        (fadeIn(tween(240, easing = EaseOutStrong)) + scaleIn(
                            initialScale = 0.96f,
                            animationSpec = tween(240, easing = EaseOutStrong))) togetherWith
                            (fadeOut(tween(160)) + scaleOut(
                                targetScale = 0.96f, animationSpec = tween(160)))
                    }
                },
                label = "emptyListSwitch"
            ) { empty ->
                if (empty) {
                    EmptyState(onAdd = onAddMore)
                } else {
                    // 面板只在内容高度内铺玻璃：两条记录时若撑满剩余高度，
                    // 大半个屏幕会是一块空白白板（转换中尤其刺眼）
                    BoxWithConstraints(
                        Modifier.fillMaxSize()
                            .padding(horizontal = DesignTokens.ScreenHMargin, vertical = 6.dp)
                            .onGloballyPositioned {
                                listBottomPx = it.positionInRoot().y + it.size.height
                            }
                    ) {
                        // 视口铺到屏幕底：列表从底部 Dock 底下穿过，照片滑过时被玻璃折射——
                        // 这是要保留的液态玻璃手感，别为了避让把视口抬到 Dock 上方。
                        // 最后一行要能滚出 Dock，靠「底部留白 = Dock 高度」；但**不能用
                        // canScroll 反推**（内容恰好被 Dock 盖住时它恒 false，留白永远加不上），
                        // 改用「行高 × 条数」估内容高度：超过可见区才垫，短列表不留空白尾巴。
                        val listMaxHeight = maxHeight
                        val density = LocalDensity.current
                        val firstItemPx by remember {
                            derivedStateOf {
                                if (viewMode == "grid")
                                    gridState.layoutInfo.visibleItemsInfo.firstOrNull()?.size?.height ?: 0
                                else
                                    listState.layoutInfo.visibleItemsInfo.firstOrNull()?.size ?: 0
                            }
                        }
                        val itemHeight = with(density) { firstItemPx.toDp() }
                        // 摘要胶囊 + Dock 实际盖住的高度（列表容器底边 − 摘要顶边）；
                        // 还没量到时按 0 处理，避免首帧出现巨大空白
                        val occluded = with(density) {
                            if (summaryTopPx > 0f) {
                                (listBottomPx - summaryTopPx).coerceAtLeast(0f).toDp()
                            } else {
                                0.dp
                            }
                        }
                        val visibleHeight = (listMaxHeight - occluded).coerceAtLeast(0.dp)
                        // 底部淡出：滚动内容到浮层（胶囊 + Dock）附近渐隐。
                        // 只挡 Dock 还不够——胶囊和 Dock 之间那 28dp 缝隙会露出
                        // 一行原文，胶囊玻璃底下也会透出可读的文字。solid 段直接
                        // 顶到胶囊上沿，斜坡再上探 28dp。
                        // 基准必须是「面板自己的底边」而不是列表容器底边：条目少时面板
                        // 只包住内容，用容器底边算会把整块内容当成浮层区域全抹掉。
                        val fadeRampPx = with(density) { 28.dp.toPx() }
                        val fadeSolidPx = (panelBottomPx - summaryTopPx).coerceAtLeast(0f)
                        // 估算按「单项高 × 行数 + 一行余量」：宁可多留一行，也不能让最后一张
                        // 卡在 Dock 底下滚不出来（网格按 3 列向上取整行数）
                        val rowCount = if (viewMode == "grid") (items.size + 2) / 3 else items.size
                        val listBottomInset =
                            if (itemHeight > 0.dp && itemHeight * (rowCount + 1) > visibleHeight) {
                                occluded
                            } else {
                                0.dp
                            }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .wrapContentHeight()
                                .glassSurface(radius = 24.dp)
                                .onGloballyPositioned {
                                    panelBottomPx = it.positionInRoot().y + it.size.height
                                }
                        ) {
                            AnimatedContent(
                                targetState = viewMode,
                                transitionSpec = {
                                    if (reduceMotion) {
                                        fadeIn(snap()) togetherWith fadeOut(snap())
                                    } else {
                                        (fadeIn(tween(240, easing = EaseOutStrong)) + scaleIn(
                                            initialScale = 0.96f,
                                            animationSpec = tween(240, easing = EaseOutStrong))) togetherWith
                                            (fadeOut(tween(160)) + scaleOut(
                                                targetScale = 0.96f, animationSpec = tween(160)))
                                    }
                                },
                                label = "viewModeSwitch"
                            ) { mode ->
                                if (mode == "grid") {
                                    LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    state = gridState,
                                    modifier = Modifier.fillMaxWidth().heightIn(max = listMaxHeight)
                                        .fadeOutTail(fadeRampPx, fadeSolidPx),
                                    contentPadding = PaddingValues(
                                        start = 8.dp, end = 8.dp, top = 8.dp, bottom = 8.dp + listBottomInset),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    gridItems(items, key = { it.item.key }) { ci ->
                                        ConvertItemGridCard(
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = if (reduceMotion) null else tween(220),
                                                placementSpec = if (reduceMotion) null else spring(dampingRatio = 0.9f, stiffness = 380f),
                                                fadeOutSpec = if (reduceMotion) null else tween(180)
                                            ),
                                            ci = ci,
                                            onRemove = { onRemove(ci) },
                                            onPreview = { onPreviewItem(ci) }
                                        )
                                    }
                                }
                            } else {
                                LazyColumn(
                                    state = listState,
                                    modifier = Modifier.fillMaxWidth().heightIn(max = listMaxHeight)
                                        .fadeOutTail(fadeRampPx, fadeSolidPx),
                                    contentPadding = PaddingValues(
                                        top = 4.dp, bottom = 4.dp + listBottomInset),
                                    verticalArrangement = Arrangement.spacedBy(0.dp)
                                ) {
                                    items(items, key = { it.item.key }) { ci ->
                                        ConvertItemRow(
                                            modifier = Modifier.animateItem(
                                                fadeInSpec = if (reduceMotion) null else tween(220),
                                                placementSpec = if (reduceMotion) null else spring(dampingRatio = 0.9f, stiffness = 380f),
                                                fadeOutSpec = if (reduceMotion) null else tween(180)
                                            ),
                                            ci = ci,
                                            onRemove = { onRemove(ci) },
                                            onReconvert = { onReconvertItem(ci) },
                                            onShare = { onShareItem(ci) },
                                            onPreview = { onPreviewItem(ci) }
                                        )
                                    }
                                }
                            }
                            }
                        }
                    }
                }
            }
        }
        }
        // ↑ 采样源到此结束：Dock 不能包含在源里，否则玻璃会采到自己

        // ── 底部液态玻璃 Dock：选择 / 开始转换 / 设置 ──
        // 折射由 LiquidDock 内的 AGSL 着色器完成；这里只负责摘要行与布局。
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .zIndex(10f)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            ConversionDockContent(
                pendingCount = pendingCount,
                isConverting = isConverting,
                finishedBeat = finishedBeat,
                progress = progress,
                totalCount = items.size,
                finishedCount = items.count { it.done || it.failed },
                // 胶囊提示的是「转换后会去哪」：开了「移到相机相册」产物最终落在 DCIM/Camera，
                // 与设置页摘要、转换前自检同一口径（默认配置就是开着这个开关，
                // 直接报自定义输出目录会把用户引到没有产物的目录里找）
                outputRelPath = if (moveToCamera) "DCIM/Camera" else outputRelPath,
                onSummaryTopChanged = { summaryTopPx = it },
                onPick = onAddMore,
                onStart = onStartConvert,
                onCancel = onCancelConvert,
                onSettings = onOpenSettings,
                onOpenDetails = onShowStatusDetail
            )
        }

        // 滑动确认弹窗：清空前的液体手势闸门（liquid-glass 词汇）
        if (showSlideConfirm) {
            GlassDialog(
                hazeState = hazeState,
                onDismissRequest = { showSlideConfirm = false },
                title = "清空待转换列表",
                dismissLabel = "取消",
                onDismissAction = { showSlideConfirm = false },
                // 手势闸门：outside 点击区会让祖先 tap 探测器吃掉滑动手势，
                // 关闭只走「取消」按钮与返回键
                dismissOnOutside = false
            ) {
                GlassSlideToConfirm(
                    instruction = "滑动清空",
                    successLabel = "已清空",
                    onConfirm = {
                        showSlideConfirm = false
                        onClearAll()
                    }
                )
                Spacer(Modifier.height(10.dp))
                Text("已转换的照片不受影响；清空后 10 秒内可撤销。",
                    style = TextStyle(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    }
}

@Composable
private fun ConversionDockContent(
    pendingCount: Int,
    isConverting: Boolean,
    finishedBeat: Boolean,
    progress: Float,
    totalCount: Int,
    finishedCount: Int,
    outputRelPath: String,
    onSummaryTopChanged: (Float) -> Unit,
    onPick: () -> Unit,
    onStart: () -> Unit,
    onCancel: () -> Unit,
    onSettings: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val reduceMotion = LocalReduceMotion.current
    val targetProgress = when {
        totalCount <= 0 -> 0f
        isConverting || finishedBeat -> progress.coerceIn(0f, 1f)
        else -> finishedCount.toFloat() / totalCount
    }
    val animatedProgress = rememberSmoothProgress(targetProgress, reduceMotion)

    StatusCapsule(
        modifier = Modifier.onGloballyPositioned { onSummaryTopChanged(it.positionInRoot().y) }
    ) {
        DockSummary(
            isConverting = isConverting,
            finishedBeat = finishedBeat,
            progress = animatedProgress,
            totalCount = totalCount,
            finishedCount = finishedCount,
            outputRelPath = outputRelPath,
            onOpenDetails = onOpenDetails
        )
    }
    Spacer(Modifier.height(2.dp))
    LiquidDock(
        pendingCount = pendingCount,
        isConverting = isConverting,
        finishedBeat = finishedBeat,
        progress = animatedProgress,
        onPick = onPick,
        onStart = onStart,
        onCancel = onCancel,
        onSettings = onSettings
    )
}

/** 服务按“完成一项”更新进度；显示层在同一时钟内插值，避免百分比和图形逐项硬跳。 */
@Composable
private fun rememberSmoothProgress(target: Float, reduceMotion: Boolean): Float {
    val clamped = target.coerceIn(0f, 1f)
    val animated = remember { Animatable(clamped) }
    LaunchedEffect(clamped, reduceMotion) {
        if (reduceMotion || clamped < animated.value) {
            // 新批次/取消/清空会令目标回落：直接归位，避免进度条倒着爬。
            animated.snapTo(clamped)
        } else if (clamped != animated.value) {
            animated.animateTo(clamped, tween(PROGRESS_TWEEN_MS, easing = LinearEasing))
        }
    }
    return animated.value
}

private const val PROGRESS_TWEEN_MS = 600

@Composable
private fun StatusCapsule(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    val dark = isDarkGlass()
    // 液态玻璃：真实采样并弯折列表/壁纸，边缘走和底栏同一套 RGB 色散边。
    // 薄霜只负责两行小字的可读性（列表缩略图会从胶囊底下滚过），不抢玻璃的透光。
    val scrim = Brush.verticalGradient(
        if (dark) listOf(
            Color(0xFF101116).copy(alpha = 0.38f),
            Color(0xFF101116).copy(alpha = 0.26f)
        ) else listOf(
            Color.White.copy(alpha = 0.34f),
            Color.White.copy(alpha = 0.20f)
        )
    )
    Box(
        modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .heightIn(min = 48.dp)
    ) {
        LiquidGlassBox(
            modifier = Modifier
                .matchParentSize()
                .clip(continuousShape(26.dp)),
            radius = 26.dp,
            optics = LiquidGlassOptics(
                // 与底栏同一套材质：参考表标定（折射带 60 / 强度 48 / 色散开）
                strength = 48.dp, chroma = 12.dp, band = 60.dp, blur = 0.8.dp,
                edgeWidth = 1.4.dp, edgeOpacity = 1f,
                tint = if (dark) 0.14f else 0.06f
            ),
            tintColor = if (dark) Color(0xFF2A2C34) else Color.White,
            surfaceAlpha = if (dark) 0.14f else 0.08f,
            // 胶囊压在列表缩略图上：6dp 是「看得见缩略图轮廓、读不出字」的下限。
            // 原来的 48dp 是一层厚奶雾，和底栏完全不是一个材质。
            blurRadius = 6.dp
        ) {
            Box(Modifier.matchParentSize().background(scrim))
            Column(content = content)
        }
        // 和底栏同一种材料：同样的色散边，强度略收（面积大，太亮会脏）
        RainbowRim(
            Modifier
                .matchParentSize()
                .zIndex(5f),
            alpha = 0.95f,
            radius = 26.dp,
            strength = 0.9f
        )
    }
}

@Composable
private fun DockSummary(
    isConverting: Boolean,
    finishedBeat: Boolean,
    progress: Float,
    totalCount: Int,
    finishedCount: Int,
    outputRelPath: String,
    onOpenDetails: () -> Unit
) {
    // 空闲（未转换、无完成项、也不在完成节拍）走 A2 精简形态：圆点 + 数量 + 输出目录提示；
    // 进度环/细进度条/百分比只属于转换中、完成态与完成节拍——节拍里退场会「跳一下」
    val idle = !isConverting && !finishedBeat && finishedCount == 0
    val headline = if (idle) {
        "已选 $totalCount 张"
    } else {
        "已处理 $finishedCount/$totalCount 张"
    }
    val summaryProgress = progress.coerceIn(0f, 1f)
    val percent = "${(summaryProgress * 100).toInt()}%"
    val progressWidth = if (LocalDensity.current.fontScale >= 1.3f) 40.dp else 72.dp

    // 整块胶囊可点（进转换详情）：无涟漪，靠「轻微收一下 + 文字变淡」给按下的实感
    val pressSource = remember { MutableInteractionSource() }
    val pressed by pressSource.collectIsPressedAsState()
    // 与 rememberPressWobble 同一口径：减少动效时按压瞬时到位
    val pressReduce = LocalReduceMotion.current
    val pressScale by animateFloatAsState(
        if (pressed) 0.985f else 1f,
        if (pressReduce) snap() else tween(110), label = "capsulePress"
    )
    val pressAlpha by animateFloatAsState(
        if (pressed) 0.88f else 1f,
        if (pressReduce) snap() else tween(110), label = "capsuleAlpha"
    )
    Box(
        Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
                alpha = pressAlpha
            }
            .clip(continuousShape(10.dp))
            .clickableNoRipple(onOpenDetails, pressSource)
            // 胶囊只承载转换详情；设置入口统一保留在 Dock，避免两个同名入口
            // 读屏角色：整块可点、读屏按按钮播报
            .semantics { role = Role.Button }
            .testTag("dockSummaryDetails")
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (idle) {
                // 空闲态身份点：进度环撤下，28dp 槽位不变避免两态切换时文字跳动
                Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                    Box(
                        Modifier.size(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            } else {
                SummaryProgressRing(
                    progress = summaryProgress,
                    modifier = Modifier.size(28.dp).testTag("dockSummaryRing")
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                headline,
                style = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = if (idle) Modifier.weight(1f, fill = false) else Modifier.weight(1f)
            )
            if (idle) {
                // A2：空闲时副信息位让给「转换后会去哪」，替代原状态行里的输出目录
                Spacer(Modifier.width(8.dp))
                Text(
                    "→ $outputRelPath",
                    style = TextStyle(
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).testTag("dockSummaryOutput")
                )
            } else {
                Spacer(Modifier.width(8.dp))
                SummaryProgressBar(
                    progress = summaryProgress,
                    modifier = Modifier
                        .width(progressWidth)
                        .height(4.dp)
                        .testTag("dockSummaryProgress")
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    percent,
                    style = TextStyle(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    ),
                    maxLines = 1,
                    modifier = Modifier.testTag("dockSummaryPercent")
                )
            }
            Spacer(Modifier.width(6.dp))
            DisclosureChevron(Modifier.testTag("dockSummaryChevron"))
        }
    }
}

@Composable
private fun SummaryProgressRing(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val stroke = 2.5.dp.toPx()
        val inset = stroke / 2f
        val arcSize = androidx.compose.ui.geometry.Size(
            (size.width - stroke).coerceAtLeast(0f),
            (size.height - stroke).coerceAtLeast(0f)
        )
        val topLeft = androidx.compose.ui.geometry.Offset(inset, inset)
        drawArc(
            color = color.copy(alpha = 0.15f),
            startAngle = -90f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawArc(
            color = color,
            startAngle = -90f,
            sweepAngle = 360f * progress.coerceIn(0f, 1f),
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun SummaryProgressBar(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val color = MaterialTheme.colorScheme.primary
    Box(
        modifier
            .clip(RoundedCornerShape(2.dp))
            .background(color.copy(alpha = 0.15f))
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(color)
        )
    }
}

/**
 * 胶囊右缘的披露箭头。
 *
 * 原先这里写的是第二行末尾的「设置 ›」：它和上一行的「完成」字身右缘差 16px，
 * 而「›」本身只有 5px 宽、25px 高，读起来既不像对齐、也不像可点。整块药丸本来就是
 * 「进设置」的同一个热区，这里是它唯一的提示，于是改成一根竖向居中、右缘贴 12dp
 * 内边距的箭头——右上列只剩一个对齐基准。
 */
@Composable
private fun DisclosureChevron(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    Canvas(modifier.size(width = 6.dp, height = 11.dp)) {
        val stroke = 1.6.dp.toPx()
        val inset = stroke * 0.7f
        val path = Path().apply {
            moveTo(inset, inset)
            lineTo(size.width - inset, size.height / 2f)
            lineTo(inset, size.height - inset)
        }
        drawPath(
            path, color,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}


@Composable
private fun EmptyState(onAdd: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(start = 40.dp, end = 40.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 与启动图标同源的「双卡叠放」；整块可点，语义仍是「添加照片」
        val addInteraction = remember { MutableInteractionSource() }
        val addScale by rememberPressWobble(addInteraction, pressedScale = 0.95f)
        Box(
            Modifier
                .size(150.dp)
                .graphicsLayer {
                    scaleX = addScale.x.value
                    scaleY = addScale.y.value
                }
                .semantics(mergeDescendants = true) { contentDescription = "添加照片" }
                .clickable(
                    interactionSource = addInteraction,
                    indication = null,
                    onClick = onAdd
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                Modifier
                    .size(width = 94.dp, height = 116.dp)
                    .offset(x = (-16).dp, y = 4.dp)
                    .graphicsLayer { rotationZ = -10f }
                    .clip(continuousShape(18.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                    .border(1.dp, Color.White.copy(alpha = 0.50f), continuousShape(18.dp))
            )
            val primary = MaterialTheme.colorScheme.primary
            Box(
                Modifier
                    .size(width = 94.dp, height = 116.dp)
                    .offset(x = 6.dp, y = (-2).dp)
                    .graphicsLayer { rotationZ = -2f }
                    .shadow(14.dp, RoundedCornerShape(18.dp), clip = false,
                        ambientColor = primary.copy(alpha = 0.22f),
                        spotColor = primary.copy(alpha = 0.16f))
                    .clip(continuousShape(18.dp))
                    .background(Brush.linearGradient(listOf(
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f),
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f))))
                    .background(Brush.verticalGradient(listOf(
                        Color.White.copy(alpha = 0.32f), Color.Transparent), endY = 170f))
                    .border(1.dp, Color.White.copy(alpha = 0.72f), continuousShape(18.dp))
            )
            // 播放钮用主题色玻璃（不是 iOS 16 那种实色方块）：
            // 高光渐变 + 白色折射描边，缩略图中央才有「能点」的视觉锚点
            Box(
                Modifier
                    .offset(x = 6.dp, y = (-2).dp)
                    .size(46.dp)
                    .shadow(12.dp, CircleShape, clip = false,
                        ambientColor = primary.copy(alpha = 0.42f),
                        spotColor = primary.copy(alpha = 0.34f))
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(
                        lerp(primary, Color.White, 0.18f), primary)))
                    .border(1.dp, Color.White.copy(alpha = 0.60f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(Modifier.matchParentSize().background(Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.24f), Color.Transparent), endY = 80f)))
                Icon(Icons.Filled.PlayArrow, null,
                    tint = if (primary.luminance() > 0.42f)
                        MaterialTheme.colorScheme.onPrimary else Color.White,
                    modifier = Modifier.size(25.dp).opticalCenter(Icons.Filled.PlayArrow, 25.dp))
            }
        }
        Spacer(Modifier.height(26.dp))
        Text(
            "还没有选择照片",
            style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface)
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "选择 vivo 相机实况模式拍摄的\n.jpg + .mp4 成对文件",
            style = TextStyle(fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, lineHeight = 21.sp)
        )
        Spacer(Modifier.height(24.dp))
        Box(Modifier.width(260.dp)) {
            GlossyButton("选择实况照片", onAdd)
        }
    }
}

private data class ConvertBadge(
    val glyph: String,
    val background: Color,
    val foreground: Color
)

@Composable
private fun convertBadge(ci: ConvertItem): ConvertBadge? {
    val status = statusColors
    return when {
        ci.failed -> ConvertBadge("!", MaterialTheme.colorScheme.error,
            MaterialTheme.colorScheme.onError)
        ci.done && ci.lostGps -> ConvertBadge("!", status.warning, status.onWarning)
        ci.done -> ConvertBadge("✓", status.success, status.onSuccess)
        else -> null
    }
}

@Composable
private fun ConvertStatusBadge(
    badge: ConvertBadge?,
    modifier: Modifier,
    diameter: androidx.compose.ui.unit.Dp,
    glyphSize: Int
) {
    val reduceMotion = LocalReduceMotion.current
    val scale by animateFloatAsState(
        targetValue = if (badge == null) 0.4f else 1f,
        animationSpec = if (reduceMotion) snap()
        else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "convertBadgeScale"
    )
    if (badge != null) {
        GlassCircle(
            size = diameter,
            tint = badge.background,
            modifier = modifier.graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
        ) {
            Text(
                badge.glyph,
                style = TextStyle(
                    fontSize = glyphSize.sp,
                    fontWeight = FontWeight.Bold,
                    color = badge.foreground
                )
            )
        }
    }
}

@Composable
private fun BusyProgressArc(
    modifier: Modifier,
    color: Color,
    diameter: androidx.compose.ui.unit.Dp = 54.dp,
    strokeWidth: androidx.compose.ui.unit.Dp = 2.5.dp
) {
    val reduceMotion = LocalReduceMotion.current
    val angle = if (reduceMotion) 0f else {
        val animated by rememberInfiniteTransition(label = "convertRing").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                tween(900, easing = LinearEasing)
            ),
            label = "convertRingAngle"
        )
        animated
    }
    Canvas(modifier.size(diameter)) {
        val stroke = strokeWidth.toPx()
        val inset = stroke / 2f
        drawArc(
            color = color,
            startAngle = -90f + angle,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(inset, inset),
            size = androidx.compose.ui.geometry.Size(
                (size.width - inset * 2f).coerceAtLeast(0f),
                (size.height - inset * 2f).coerceAtLeast(0f)
            ),
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun convertStatusColor(ci: ConvertItem): Color {
    val target = when {
        ci.failed -> MaterialTheme.colorScheme.error
        ci.done && ci.lostGps -> MaterialTheme.colorScheme.tertiary
        ci.done -> statusColors.success
        isBusyStatus(ci.status) -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val reduceMotion = LocalReduceMotion.current
    return animateColorAsState(
        targetValue = target,
        animationSpec = if (reduceMotion) snap() else tween(240),
        label = "convertStatusColor"
    ).value
}

@Composable
private fun rememberFailureShake(key: Any, failed: Boolean): Float {
    val hapticView = LocalView.current
    val reduceMotion = LocalReduceMotion.current
    var previous by remember(key) { mutableStateOf(failed) }
    val shake = remember { Animatable(0f) }
    LaunchedEffect(failed) {
        if (failed && !previous) {
            hapticView.performHapticFeedback(android.view.HapticFeedbackConstants.REJECT)
            if (!reduceMotion) {
                for (distance in listOf(-10f, 10f, -7f, 7f, -3f, 0f)) {
                    shake.snapTo(distance)
                    delay(45)
                }
            }
        }
        previous = failed
    }
    return shake.value
}

@Composable
private fun rememberCompletionFlash(key: Any, done: Boolean): Float {
    val reduceMotion = LocalReduceMotion.current
    var previous by remember(key) { mutableStateOf(done) }
    val flash = remember { Animatable(0f) }
    LaunchedEffect(done) {
        if (done && !previous && !reduceMotion) {
            flash.snapTo(1f)
            flash.animateTo(0f, tween(340, easing = LinearOutSlowInEasing))
        }
        previous = done
    }
    return flash.value
}

/**
 * 列表项：缩略图右下角状态角标 + 状态文案前置图标 + 行底色。
 * 状态不再只靠文字颜色区分（图标/徽标/底色三重编码）。
 */
@Composable
private fun ConvertItemRow(
    modifier: Modifier = Modifier,
    ci: ConvertItem,
    onRemove: () -> Unit,
    onReconvert: () -> Unit,
    onShare: () -> Unit = {},
    onPreview: () -> Unit = {}
) {
    val resolver = LocalContext.current.contentResolver
    val busy = isBusyStatus(ci.status)
    val lostGps = ci.done && ci.lostGps && !ci.failed
    val status = statusColors
    val reduceMotion = LocalReduceMotion.current
    // 行底必须不透明（挡住左滑红底），但深色主题用纯 surface 会黑成一块板；
    // 换成低容器色，和玻璃面板的暗部接得上
    val rowBase = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f)
        MaterialTheme.colorScheme.surfaceContainerLow
    else MaterialTheme.colorScheme.surface
    // 玻璃卡内的行底色只做「淡淡的一层」：失败/丢位置用语义色 10% 透明，
    // 其余透明，让玻璃材质本身承担层级
    val bgTarget = when {
        ci.failed -> MaterialTheme.colorScheme.error.copy(alpha = 0.10f)
        lostGps -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.10f)
        else -> Color.Transparent
    }
    val bg by animateColorAsState(
        bgTarget,
        if (reduceMotion) snap() else tween(300),
        label = "rowBg"
    )
    val main = MaterialTheme.colorScheme.onSurface
    // 转换中跟随主题主色（莫奈取色）；固定蓝会在动态取色下与其他强调色脱节
    val busyColor = MaterialTheme.colorScheme.primary
    val statusColor = convertStatusColor(ci)
    val statusLine = compactStatus(ci.status)
    val hapticView = LocalView.current
    val shakeX = rememberFailureShake(ci.item.key, ci.failed)
    // 左滑移除：阈值 60% + 撤销条（逻辑不变）
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart && !busy) {
                hapticView.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
                onRemove()
                true
            } else {
                false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.6f }
    )
    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = !busy,
        backgroundContent = {
            // 只有真正开始滑动才画红底：行内容本身是半透明的玻璃行，
            // 静止时若红底常驻会透出来，整列表看起来像全部失败
            if (dismissState.progress > 0.001f) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .clip(continuousShape(18.dp))
                        .background(MaterialTheme.colorScheme.error)
                        .graphicsLayer { alpha = dismissState.progress },
                    contentAlignment = Alignment.CenterEnd
                ) {
                    Text(
                        "移除",
                        style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.padding(end = 20.dp)
                    )
                }
            }
        },
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                // 行内容必须有一层接近不透明的底：否则 SwipeToDismiss 的红色背景
                // 会透过整块玻璃行显出来，静止状态看起来所有行都「失败」了
                .background(rowBase)
                .background(bg)
                .graphicsLayer { translationX = shakeX }
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(Modifier.size(56.dp).testTag("rowThumbnail")) {
                    // 转换中：缩略图外圈一道不确定弧
                    if (busy) {
                        BusyProgressArc(
                            modifier = Modifier.align(Alignment.Center),
                            color = busyColor
                        )
                    }
                    Box(
                        Modifier
                            .size(56.dp)
                            .clip(continuousShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f))
                            // 用 pointerInput + onClick 语义而不是 clickable：
                            // clickable 会 mergeDescendants，把格子里的「转换中/已转」角标
                            // 整个并进缩略图节点，测试与读屏都看不见角标了
                            .pointerInput(Unit) { detectTapGestures { onPreview() } }
                            .semantics { onClick(label = "预览") { onPreview(); true } }
                    ) {
                        // 待转换也必须显示清晰预览：选中后要能认出是哪张
                        // （旧「显影」隐喻让待转换一直糊着，用户反馈看不到预览图）。
                        // 完成后源文件可能已被移走/删除（item.uri 失效），
                        // 优先用导出产物的 URI（ConvertService 成功时写入 outUri）
                        val thumbUri = ci.outUri?.let {
                            runCatching { android.net.Uri.parse(it) }.getOrNull()
                        } ?: ci.item.uri
                        MediaThumbnail(
                            thumbUri, resolver,
                            Modifier.fillMaxSize()
                        )
                    }
                    // 状态角标：玻璃圆钮 + 符号；弹入动画保留
                    ConvertStatusBadge(
                        badge = convertBadge(ci),
                        modifier = Modifier.align(Alignment.BottomEnd),
                        diameter = 19.dp,
                        glyphSize = 10
                    )
                    // 实况小徽标（装饰，不占语义）
                    GlassCircle(
                        size = 16.dp,
                        modifier = Modifier.align(Alignment.BottomStart)
                    ) {
                        Icon(Icons.Filled.PlayArrow, null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(9.dp)
                                .opticalCenter(Icons.Filled.PlayArrow, 9.dp))
                    }
                }
                Spacer(Modifier.width(12.dp))

                Column(Modifier.weight(1f)) {
                    val nameSize = if (ci.item.name.length > 22) {
                        DesignTokens.BodySmall
                    } else {
                        DesignTokens.RowTitle
                    }
                    Text(
                        ci.item.name,
                        style = TextStyle(
                            fontSize = nameSize,
                            fontWeight = FontWeight.SemiBold,
                            color = main
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("rowFilename")
                    )
                    Spacer(Modifier.height(4.dp))
                    // 位置芯片只在非转换态出现（busy 时整枚撤下，「处理中」语义由状态芯片与进度条承担）
                    val locationLabel = when {
                        lostGps -> "待恢复位置"
                        ci.done -> "位置正常"
                        else -> "位置待检查"
                    }
                    val locationColor = when {
                        lostGps -> MaterialTheme.colorScheme.tertiary
                        ci.done -> statusColors.success
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // 状态单点表达（v3.1.0）：芯片只放短词，完整状态说明保留在下方说明行；
                        // JPG 格式芯片恒显零信息，撤下；位置芯片在转换中没有意义（处理中）也不显
                        MetadataChip(
                            label = shortStatus(ci, statusLine),
                            color = statusColor,
                            modifier = Modifier.testTag("rowStatusChip")
                        )
                        if (!busy) {
                            MetadataChip(
                                label = locationLabel,
                                color = locationColor,
                                modifier = Modifier.testTag("rowLocationChip")
                            )
                        }
                    }
                    if (ci.failed || statusLine.length > 12) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            statusLine,
                            style = TextStyle(
                                fontSize = DesignTokens.BodySmall,
                                color = statusColor
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    // 逐张位置溯源只在注入恢复/失败时出现；默认 EXIF 直出不加行。
                    ci.locNote?.takeIf { ci.done && !busy }?.let { note ->
                        Spacer(Modifier.height(2.dp))
                        Text(
                            note,
                            style = TextStyle(
                                fontSize = DesignTokens.BodySmall,
                                color = statusColor.copy(alpha = 0.85f)
                            ),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (busy) {
                        Spacer(Modifier.height(5.dp))
                        GlassIndeterminateBar(height = 3.dp)
                    }
                }
            }

            val hasActions = lostGps ||
                (ci.done && !ci.failed && ci.outUri != null) ||
                !busy
            if (hasActions) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 70.dp, end = 4.dp, bottom = 6.dp)
                        .testTag("rowActions"),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (lostGps) {
                        InlineTextButton(
                            text = "重新转换",
                            contentColor = MaterialTheme.colorScheme.tertiary,
                            background = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                            shape = CircleShape,
                            style = TextStyle(
                                fontSize = DesignTokens.BodySmall,
                                fontWeight = FontWeight.Medium
                            ),
                            onClick = onReconvert
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    if (ci.done && !ci.failed && ci.outUri != null) {
                        GlassIconTile(size = 28.dp, hitBox = 48.dp, onClick = onShare,
                            contentDescription = "分享实况照片") {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                                    .opticalCenter(Icons.Filled.Share, 14.dp)
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    if (!busy) {
                        GlassIconTile(size = 28.dp, hitBox = 48.dp, onClick = onRemove,
                            contentDescription = "移除") {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
            GlassDivider(startInset = 70.dp)
        }
    }
}

@Composable
private fun MetadataChip(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .heightIn(min = 24.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.12f))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            style = TextStyle(
                fontSize = DesignTokens.BodySmall,
                fontWeight = FontWeight.Medium,
                color = color
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * 网格模式下的紧凑卡片：认照片优先（大缩略图），状态用角标与语义色表达，
 * 移除走右上角 48dp 按钮（无左滑）。失败/丢位置的可见性不打折。
 */
@Composable
private fun ConvertItemGridCard(
    modifier: Modifier = Modifier,
    ci: ConvertItem,
    onRemove: () -> Unit,
    onPreview: () -> Unit = {}
) {
    val resolver = LocalContext.current.contentResolver
    val reduceMotion = LocalReduceMotion.current
    val busy = isBusyStatus(ci.status)
    val lostGps = ci.done && ci.lostGps && !ci.failed
    val busyColor = MaterialTheme.colorScheme.primary
    val statusColor = convertStatusColor(ci)
    val shake = rememberFailureShake(ci.item.key, ci.failed)
    val completionFlash = rememberCompletionFlash(ci.item.key, ci.done)
    val tintTarget = when {
        ci.failed -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f)
        lostGps -> MaterialTheme.colorScheme.tertiary.copy(alpha = 0.12f)
        else -> Color.Transparent
    }
    val tint by animateColorAsState(
        tintTarget,
        if (reduceMotion) snap() else tween(300),
        label = "gridTint"
    )
    Column(
        modifier
            .fillMaxWidth()
            .clip(continuousShape(16.dp))
            .background(
                if (MaterialTheme.colorScheme.surface.luminance() < 0.5f)
                    MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
            )
            .background(tint)
            .graphicsLayer { translationX = shake }
            // 读屏与可见文字同一口径：可见状态行走 compactStatus（「完成」），
            // 播报却念原始 status（「完成：已导出到 DCIM/Camera」）
            .semantics { contentDescription = "${ci.item.name}，${compactStatus(ci.status)}" }
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .pointerInput(Unit) { detectTapGestures { onPreview() } }
                .semantics { onClick(label = "预览") { onPreview(); true } }
        ) {
            // 完成后源文件可能已被移走：优先用导出产物 URI（与列表行同口径）
            val thumbUri = ci.outUri?.let {
                runCatching { android.net.Uri.parse(it) }.getOrNull()
            } ?: ci.item.uri
            MediaThumbnail(thumbUri, resolver, Modifier.fillMaxSize())

            if (completionFlash > 0.001f) {
                Box(
                    Modifier.fillMaxSize().background(
                        Color.White.copy(alpha = completionFlash * 0.22f)
                    )
                )
            }

            if (busy) {
                Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.36f)))
                BusyProgressArc(
                    modifier = Modifier.align(Alignment.Center).testTag("grid_convert_busy"),
                    color = busyColor,
                    diameter = 64.dp,
                    strokeWidth = 3.dp
                )
                // 叠字撤下：下方状态行已经写着同一句「转换中…」（生产环境 status 恰好就是
                // 这两个字符串），同一张卡上出现两次是噪声——与列表行 test3 的去重同一口径。
                // 状态统一由下方那一行表达，与「待转换 / 完成」同一位置。
            }

            ConvertStatusBadge(
                badge = convertBadge(ci),
                modifier = Modifier.align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .testTag("grid_convert_badge"),
                diameter = 22.dp,
                glyphSize = 13
            )

            // 移除：48dp 触点（转换中禁用，与左滑语义一致）
            if (!busy) {
                Box(
                    Modifier
                        .align(Alignment.TopEnd)
                        .size(48.dp)
                        .clickableNoRipple(onRemove),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier.size(26.dp).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Close, "移除",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        }
        Text(
            ci.item.name,
            style = TextStyle(fontSize = DesignTokens.BodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp)
        )
        if (busy) {
            Text(
                compactStatus(ci.status),
                style = TextStyle(fontSize = DesignTokens.BodySmall, color = statusColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
            )
        } else {
            AnimatedContent(
                // 网格卡与列表行同一口径：输出目录是全局信息，不在每张卡片上重复
                targetState = compactStatus(ci.status),
                transitionSpec = {
                    if (reduceMotion) {
                        fadeIn(snap()) togetherWith fadeOut(snap())
                    } else {
                        fadeIn(tween(160, easing = EaseOutStrong)) togetherWith
                            fadeOut(tween(120))
                    }
                },
                label = "gridStatus"
            ) { statusText ->
                Text(
                    statusText,
                    style = TextStyle(fontSize = DesignTokens.BodySmall, color = statusColor),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
    }
}

/** 完成节拍：对勾弹入（底栏从「转换中」切到完成态时触发一次） */
@Composable
private fun CompletionBadge() {
    val pop = remember { Animatable(0f) }
    val reduceMotion = LocalReduceMotion.current
    LaunchedEffect(Unit) {
        // 完成节拍只有 450ms：对勾必须在节拍内弹到位，不能刚冒头就被收回
        if (reduceMotion) pop.snapTo(1f)
        else pop.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 650f))
    }
    GlassCircle(
        size = 30.dp,
        tint = statusColors.success,
        modifier = Modifier.graphicsLayer {
            scaleX = pop.value
            scaleY = pop.value
            alpha = pop.value.coerceIn(0f, 1f)
        }
    ) {
        Icon(
            Icons.Filled.Check,
            contentDescription = "转换完成",
            tint = statusColors.onSuccess,
            modifier = Modifier.size(16.dp)
        )
    }
}

/** 转换中的项目不显示移除按钮 */
private fun isBusyStatus(status: String): Boolean =
    status.startsWith("转换中") || status.startsWith("重新转换中")

/**
 * 「完成：已导出到 DCIM/Camera」→「完成」。
 * 输出目录是**全局**信息（底部胶囊里已经写着），每行再重复一遍全是噪声；
 * 但带后缀说明的其它状态（「完成：已导出到输出目录，可用「移到相机」移入相册」）
 * **必须保留**——那是给旧队列的迁移提示，压掉等于把功能藏起来。
 *
 * 路径只认 ASCII 路径字符：`\S` 在 Java 正则里连中文都匹配，
 * 用它会把上面那种带中文后缀的状态一并吃掉。
 */
private val EXPORT_ONLY_STATUS = Regex("^完成：已导出到\\s*[A-Za-z0-9_./-]+$")

private fun compactStatus(status: String): String =
    if (EXPORT_ONLY_STATUS.matches(status)) "完成" else status

/**
 * 行内状态芯片只放短词（v3.1.0 状态单点表达）：完整状态（「完成：已以原名移入相机相册」）
 * 保留在芯片下方的说明行里——芯片一行扫过，说明行按需细读，同一信息不再出现两遍全形态。
 */
private fun shortStatus(ci: ConvertItem, statusLine: String): String = when {
    ci.failed -> "失败"
    ci.done && !isBusyStatus(ci.status) -> "完成"
    else -> statusLine
}

/**
 * 主界面顶部的一条提示。
 * 卡片底色统一为中性容器色，语义只落在 [accent]（圆点与动作文字）上——
 * 多条同时出现时才是一组提示，而不是一片彩色色带。
 * [actionColor] 是动作分级（v3.1.0 动作预算）：primary 只留给阻塞级的「下一步」，
 * 提示类的恢复/引导动作一律中性色，避免一屏七八个蓝点互相打架。
 */
private class Notice(
    val text: String,
    val action: String,
    val accent: Color,
    val icon: ImageVector,
    val onClick: () -> Unit,
    val actionColor: Color
)

/** 提示卡里的一条提示行（图标 + 文案 + 动作）。固定 54dp 在 1.5× 字号下会把两行提示裁成一行，最小高度随字号长。 */
@Composable
private fun NoticeRow(notice: Notice) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp)
            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconTile(34.dp, notice.accent) {
            Icon(notice.icon, null, tint = notice.accent,
                modifier = Modifier.size(18.dp)
                    .opticalCenter(notice.icon, 18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(
            notice.text,
            style = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(6.dp))
        InlineTextButton(
            text = notice.action,
            contentColor = notice.actionColor,
            onClick = notice.onClick,
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)
        )
    }
}

/** 提示卡里的一行；[dividerBefore] 由这一行自己声明——展开区收起后不该留下一条悬空的分隔线。 */
private class CardRow(val dividerBefore: Boolean, val content: @Composable () -> Unit)

/**
 * 「还有 N 项提醒 · 展开」行 / 展开后的「已展开全部提醒 · 收起」行。
 * 动作是中性的展开/收起，不冒充「详情」：卡底状态行才通向状态详情弹窗。
 */
@Composable
private fun NoticeOverflowRow(text: String, action: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .padding(start = 12.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconTile(34.dp, MaterialTheme.colorScheme.onSurfaceVariant) {
            Icon(Icons.Filled.Info, null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text,
            style = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface),
            modifier = Modifier.weight(1f)
        )
        InlineTextButton(
            text = action,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            onClick = onClick,
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium)
        )
    }
}

/** 卡底状态摘要行：原独立 statusText 行并入提示卡，文案更新仍柔和淡入上移；减少动效瞬时切换。 */
@Composable
private fun SummaryStatusRow(statusText: String, onShowStatusDetail: () -> Unit) {
    val reduceMotion = LocalReduceMotion.current
    AnimatedContent(
        targetState = statusText,
        transitionSpec = {
            if (reduceMotion) {
                fadeIn(snap()) togetherWith fadeOut(snap())
            } else {
                (fadeIn(tween(200, easing = EaseOutStrong)) +
                    slideInVertically(tween(200, easing = EaseOutStrong)) { it / 3 })
                    .togetherWith(fadeOut(tween(130)))
            }
        },
        label = "statusSummary"
    ) { text ->
        if (text.isNotEmpty()) {
            val statusInteraction = remember { MutableInteractionSource() }
            val statusPressed by statusInteraction.collectIsPressedAsState()
            // 整行无涟漪：按下让文字整行轻微变淡，松手即复原（90ms 内完成）
            val statusAlpha by animateFloatAsState(
                targetValue = if (statusPressed) 0.55f else 1f,
                animationSpec = if (reduceMotion) snap() else tween(90),
                label = "statusRowPress"
            )
            Row(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer { alpha = statusAlpha }
                    // 整行可点：最小尺寸与 clickable 同链，保证命中区高度 ≥48dp
                    .minimumInteractiveComponentSize()
                    .clickableNoRipple(onShowStatusDetail, statusInteraction)
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    // 两行：输出目录等信息一行放不下时换行，不要把「（输出目录：DCIM/…」
                    // 截成半句——那比多一行更让人以为应用出问题
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(6.dp))
                DisclosureChevron(Modifier.testTag("cardStatusChevron"))
            }
        }
    }
}
