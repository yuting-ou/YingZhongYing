package com.vliveconvert.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.lerp
import androidx.compose.ui.unit.sp
import com.vliveconvert.app.core.PhotoTime
import com.vliveconvert.app.picker.AlbumInfo
import com.vliveconvert.app.picker.MediaItem
import com.vliveconvert.app.picker.SingleLiveScanner
import dev.chrisbanes.haze.HazeState
import com.vliveconvert.app.ui.theme.DesignTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 修复文件时间界面（与双文件选择器同一套相册式交互）：
 * 扫描全部相册中的单文件实况（XMP 含 MotionPhoto/MicroVideo），多选后
 * 按文件名中的拍摄时间批量修正「修改时间」。
 */
private enum class FixTimeContentState { NoAlbum, Loading, Empty, Content }

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FixTimeScreen(
    albums: List<AlbumInfo>,
    scanner: SingleLiveScanner,
    scannerScope: CoroutineScope,
    isFixing: Boolean,
    progress: Float,
    statusText: String,
    selectionReset: Int,
    onBack: () -> Unit,
    onFix: (List<MediaItem>) -> Unit,
    hazeState: HazeState = rememberGlassHazeState()
) {
    // 挂 albums key：openFixTime 先进页后异步查相册，首帧 albums 为空——
    // 不挂 key 会把 bucketId 锁死在 null，出现「有相册胶囊却显示没有可用相册」的矛盾态
    var currentBucketId by remember(albums) { mutableStateOf(albums.firstOrNull()?.bucketId) }
    val bucketId = currentBucketId
    val selected = remember { mutableStateListOf<MediaItem>() }
    val selectedIds by remember(selected) {
        derivedStateOf { selected.mapTo(HashSet<Long>()) { it.id } }
    }
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()
    val prefs = LocalContext.current.getSharedPreferences("vliveconvert", 0)
    var viewMode by remember { mutableStateOf(prefs.getString("fix_time_view_mode", "list") ?: "list") }
    fun setViewMode(mode: String) {
        viewMode = mode
        prefs.edit().putString("fix_time_view_mode", mode).apply()
    }

    // 修复完成后清空选择
    LaunchedEffect(selectionReset) {
        if (selectionReset > 0) selected.clear()
    }

    DisposableEffect(bucketId) {
        if (bucketId != null) scanner.enter(bucketId, scannerScope)
        onDispose { if (bucketId != null) scanner.leave(bucketId) }
    }

    val state = remember(bucketId) { if (bucketId != null) scanner.stateOf(bucketId) else null }
    val results = state?.results
    val total = state?.total ?: 0
    val reduceMotion = LocalReduceMotion.current
    val contentBottomPadding = if (LocalDensity.current.fontScale >= 1.3f) 270.dp else 190.dp
    val scanProgress by produceState(0 to false, state) {
        val s = state ?: return@produceState // 无相册：不轮询（否则永不完成、每 200ms 空转）
        while (true) {
            val doneAll = s.completed
            // 以「未收敛」而非 running 作为忙碌判据：查询阶段 running 还没置位，
            // 按 running 判定会先闪一帧「没有待修复的单文件实况」的假空态
            value = s.doneCount.get() to !doneAll
            if (doneAll) break // 扫描完成即终止轮询，避免空转耗电
            delay(200)
        }
    }
    val scanning = scanProgress.second
    RepairBackHandler(busy = isFixing, onBack = onBack)

    val n = results?.size ?: 0
    val displayOrder = remember(results, n) {
        results.orEmpty().sortedByDescending { groupTime(it) }
    }
    // 排序+分组快照缓存：仅列表长度变化时重算（扫描期间避免重复全量排序）。
    // 必须在 @Composable 上下文中计算——LazyGrid 内容 lambda 非同类上下文。
    // 按「目标拍摄时间」分组：本页要做的正是把（错的）修改时间改成拍摄时间，
    // 若按修改时间分组，分组标题会与目标时间对不上（例：文件名 20260831，
    // 标题却显示 2025年8月3日），反而误导
    val gridGroups = remember(results, n) {
        results.orEmpty().sortedByDescending { groupTime(it) }.groupBy { dateKey(groupTime(it)) }
    }

    val toggleItem: (MediaItem) -> Unit = { item ->
        val idx = selected.indexOfFirst { it.id == item.id }
        if (idx >= 0) selected.removeAt(idx) else selected.add(item)
    }
    val toggleGroup: (List<MediaItem>) -> Unit = { group ->
        val ids = group.mapTo(HashSet<Long>()) { it.id }
        val allIn = group.isNotEmpty() && group.all { it.id in selectedIds }
        if (allIn) {
            selected.removeAll { it.id in ids }
        } else {
            selected.addAll(group.filter { it.id !in selectedIds })
        }
    }

    GlassScrollPauseScope(gridState, listState) {
    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .glassWallpaper()
                .glassBackdropSource(hazeState)
        ) {
        // ── 顶栏：玻璃返回 + 大标题 ──
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = DesignTokens.ScreenHMargin, end = DesignTokens.ScreenHMargin,
                    top = DesignTokens.TitleTop, bottom = DesignTokens.TitleBottom),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                onClick = onBack,
                size = 38.dp,
                // 本页标题是「标题 + 副标题」两行块：Row 整体居中时 38dp 圆钮会落到
                // 两行块的中线，比 28sp 标题低约 7.5dp。align(Top) 让圆钮贴住首行，
                // 与标题同中线（兄弟页是单行标题，天然就同中线）。
                modifier = Modifier.align(Alignment.Top)
            )
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    "修复文件时间",
                    style = TextStyle(fontSize = DesignTokens.TitleSubpage, fontWeight = FontWeight.Bold,
                        letterSpacing = DesignTokens.TitleSubpageTracking,
                        color = MaterialTheme.colorScheme.onBackground)
                )
                Text(
                    if (LocalDensity.current.fontScale >= 1.3f) "按拍摄时间校正修改时间"
                    else "按文件名中的拍摄时间修正「修改时间」",
                    style = glassSubtitleStyle()
                )
            }
            Spacer(Modifier.size(12.dp))
            GlassIconTile(
                size = 38.dp,
                modifier = Modifier.align(Alignment.Top).testTag("fixTimeViewToggle"),
                onClick = { setViewMode(if (viewMode == "grid") "list" else "grid") },
                contentDescription = if (viewMode == "grid") "切换为列表" else "切换为网格"
            ) {
                FixTimeViewModeGlyph(viewMode == "list")
            }
        }
        // 相册 chip 横滑条
        if (albums.size > 1) {
            LazyRow(
                Modifier.padding(top = 6.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(albums, key = { it.bucketId }) { album ->
                    AlbumChip(
                        album = album,
                        selected = album.bucketId == bucketId,
                        onClick = { currentBucketId = album.bucketId }
                    )
                }
            }
        }
        // total==0 是「正在读取相册」的查询阶段：只留文字，不启动无限进度动画
        AnimatedVisibility(visible = scanning && total > 0) {
            GlassIndeterminateBar(
                Modifier.padding(horizontal = DesignTokens.ScreenHMargin, vertical = 6.dp).height(3.dp)
            )
        }

        // ── 工具行 ──
        Row(
            Modifier.fillMaxWidth().padding(horizontal = DesignTokens.ScreenHMargin, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (scanning) {
                    if (total == 0) "正在读取相册…" else "扫描中 ${scanProgress.first}/$total"
                } else "${results?.size ?: 0} 个单文件实况",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.weight(1f))
            val allSel = n > 0 && displayOrder.all { it.id in selectedIds }
            val someSel = displayOrder.any { it.id in selectedIds }
            Row(
                Modifier
                    .clip(continuousShape(8.dp))
                    .clickableNoRipple(onClick = { if (n > 0) toggleGroup(displayOrder) }),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("全选", fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.size(4.dp))
                CircleTriCheckbox(
                    state = when {
                        allSel -> ToggleableState.On
                        someSel -> ToggleableState.Indeterminate
                        else -> ToggleableState.Off
                    },
                    onClick = { if (n > 0) toggleGroup(displayOrder) }
                )
            }
        }

        // ── 状态条 ──
        if (statusText.isNotEmpty()) {
            Text(
                statusText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp)
            )
        }

        // ── 网格 ──
        Box(Modifier.weight(1f).fillMaxWidth().clipToBounds().navigationBarsPadding()) {
            val contentState = when {
                results == null -> FixTimeContentState.NoAlbum
                results.isEmpty() && scanning -> FixTimeContentState.Loading
                results.isEmpty() -> FixTimeContentState.Empty
                else -> FixTimeContentState.Content
            }
            StateCrossfade(
                targetState = contentState,
                modifier = Modifier.fillMaxSize(),
                label = "fixTimeContent"
            ) { current ->
                when (current) {
                FixTimeContentState.NoAlbum -> GlassEmptyErrorState(
                    title = "没有可用相册",
                    description = "返回后重新进入选择器重试",
                    modifier = Modifier.fillMaxSize()
                )
                FixTimeContentState.Loading -> Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    GlassLoadingSkeleton(Modifier.fillMaxWidth().padding(horizontal = 32.dp))
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "正在扫描单文件实况…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FixTimeContentState.Empty -> GlassEmptyErrorState(
                    title = "没有待修复的单文件实况",
                    // 手动断行：整句一排放不下，自动换行会把「出现」两个字单独甩到第二行
                    description = "仅列出「修改时间」与拍摄时间不一致的单文件实况\n已一致的不会出现",
                    modifier = Modifier.fillMaxSize().padding(bottom = 48.dp)
                )
                FixTimeContentState.Content -> if (viewMode == "grid") {
                    LazyVerticalGrid(
                    state = gridState,
                    // 2 列（而非 3 列）：每格要放「文件名 + 现 + 目标」三行小字，
                    // 3 列时格宽仅约 136dp、文字被迫压到 9sp，偏小；2 列下约 204dp、可读性明显更好
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize().testTag("fixTimeGrid"),
                    // 全局栅格：照片左缘与顶栏标题、卡片正文同在 16dp 竖线上
                    // （此前这一页是 2dp，照片几乎贴边，与选择器页的 16dp 差 14dp）
                    contentPadding = PaddingValues(
                        start = DesignTokens.ScreenHMargin,
                        end = DesignTokens.ScreenHMargin,
                        bottom = contentBottomPadding),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    for ((dk, groupItems) in gridGroups) {
                        stickyHeader(key = "hdr_$dk") {
                            val allSel = groupItems.all { it.id in selectedIds }
                            val someSel = groupItems.any { it.id in selectedIds }
                            // 与选择器页的 DateSectionHeader 同构：日期行作为网格的整行 item，
                            // 已继承 contentPadding 的 16dp，不再额外缩进——
                            // 日期文字与照片左缘严格同线（此前是 10+16=26dp，三条竖线并存）。
                            val bandColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.30f)
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    // 通栏底：从 16dp 往外铺到屏幕两边，文字因此能正落在栅格线上
                                    .drawBehind {
                                        drawRect(
                                            color = bandColor,
                                            topLeft = Offset(-16.dp.toPx(), 0f),
                                            size = Size(size.width + 32.dp.toPx(), size.height)
                                        )
                                    }
                                    .padding(start = 0.dp, end = 8.dp, top = 2.dp, bottom = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    dateLabel(groupTime(groupItems.first())),
                                    style = TextStyle(fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                CircleTriCheckbox(
                                    state = when {
                                        allSel -> ToggleableState.On
                                        someSel -> ToggleableState.Indeterminate
                                        else -> ToggleableState.Off
                                    },
                                    // 圆右移 5dp：26dp 视觉圆在 48dp 触摸目标内居中，
                                    // 不补这 5dp 会比同页工具行的「全选」圆右缘差 2dp
                                    modifier = Modifier.offset(x = 5.dp),
                                    onClick = { toggleGroup(groupItems) }
                                )
                            }
                        }
                        items(groupItems, key = { it.key }) { item ->
                            FixCell(
                                modifier = Modifier.animateItem(
                                    fadeInSpec = if (reduceMotion) null
                                    else tween(200, easing = EaseOutStrong),
                                    placementSpec = if (reduceMotion) null else spring(
                                        dampingRatio = 0.9f, stiffness = 380f),
                                    fadeOutSpec = if (reduceMotion) null else tween(140)
                                ),
                                item = item,
                                selected = item.id in selectedIds,
                                onToggle = { toggleItem(item) }
                            )
                        }
                    }
                    if (scanning && total > 0) {
                        item(span = { GridItemSpan(2) }) {
                            Box(
                                Modifier.fillMaxWidth().padding(vertical = 20.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(strokeWidth = 3.dp)
                            }
                        }
                    }
                }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize().testTag("fixTimeList"),
                        contentPadding = PaddingValues(
                            start = DesignTokens.ScreenHMargin,
                            end = DesignTokens.ScreenHMargin,
                            bottom = contentBottomPadding
                        ),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for ((dk, groupItems) in gridGroups) {
                            stickyHeader(key = "list_hdr_$dk") {
                                val allSel = groupItems.all { it.id in selectedIds }
                                val someSel = groupItems.any { it.id in selectedIds }
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
                                        .padding(start = 0.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        dateLabel(groupTime(groupItems.first())),
                                        style = TextStyle(
                                            fontSize = 16.sp,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                    CircleTriCheckbox(
                                        state = when {
                                            allSel -> ToggleableState.On
                                            someSel -> ToggleableState.Indeterminate
                                            else -> ToggleableState.Off
                                        },
                                        modifier = Modifier.offset(x = 5.dp),
                                        onClick = { toggleGroup(groupItems) }
                                    )
                                }
                            }
                            items(groupItems, key = { it.key }) { item ->
                                FixTimeRow(
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = if (reduceMotion) null
                                        else tween(200, easing = EaseOutStrong),
                                        placementSpec = if (reduceMotion) null else spring(
                                            dampingRatio = 0.9f, stiffness = 380f),
                                        fadeOutSpec = if (reduceMotion) null else tween(140)
                                    ),
                                    item = item,
                                    selected = item.id in selectedIds,
                                    onToggle = { toggleItem(item) }
                                )
                            }
                        }
                        if (scanning && total > 0) {
                            item {
                                Box(
                                    Modifier.fillMaxWidth().padding(vertical = 20.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(strokeWidth = 3.dp)
                                }
                            }
                        }
                    }
                }
                }
            }
        }
        }

        // ── 底部悬浮玻璃 Dock（Haze 采样网格真实模糊） ──
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("fixTimeBottomBar")
        ) {
            HazeGlassCard(
                hazeState = hazeState,
                modifier = Modifier.fillMaxWidth(),
                radius = 28.dp,
                contentPadding = PaddingValues(DesignTokens.DockPadding)
            ) {
                if (isFixing) {
                    GlassProgressBar(
                        progress = progress,
                        height = 5.dp,
                        active = progress < 1f,
                        finished = progress >= 1f
                    )
                    Spacer(Modifier.height(10.dp))
                }
                if (selected.isNotEmpty()) {
                    Text(
                        "已选 ${selected.size} 项",
                        style = glassRowSubStyle(),
                        // 与选择器页同一 Dock 槽位一致：居中（那一页是居中，这里此前左对齐）
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 6.dp),
                        textAlign = TextAlign.Center
                    )
                }
                GlossyButton(
                    text = if (isFixing) "修复中…" else "修复所选时间",
                    onClick = { onFix(selected.toList()) },
                    modifier = Modifier.testTag("fixTimeFixButton")
                )
            }
        }
    }
    }
}

@Composable
private fun FixTimeRow(
    modifier: Modifier = Modifier,
    item: MediaItem,
    selected: Boolean,
    onToggle: () -> Unit
) {
    val resolver = LocalContext.current.contentResolver
    val currentMs = remember(item.key) {
        try { File(item.path).lastModified() } catch (_: Exception) { 0L }
    }
    val currentText = formatCurrentTime(currentMs)
    val targetText = targetTimeText(item)
    val shape = continuousShape(18.dp)

    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 84.dp)
            .glassSurface(18.dp)
            .then(
                if (selected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, shape)
                else Modifier
            )
            .selectable(selected = selected, role = Role.Checkbox, onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("fixTimeListRow"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(continuousShape(14.dp))
                .testTag("fixTimeRowThumbnail")
        ) {
            MediaThumbnail(item.uri, resolver, Modifier.fillMaxSize())
        }
        Spacer(Modifier.width(12.dp))
        Column(
            Modifier.weight(1f).testTag("fixTimeRowText"),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                item.name,
                style = TextStyle(
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                maxLines = if (LocalDensity.current.fontScale >= 1.3f) 2 else 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "当前 $currentText",
                style = TextStyle(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "目标 $targetText",
                style = TextStyle(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (targetText == "无时间") MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.primary
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        CircleTriCheckbox(
            state = if (selected) ToggleableState.On else ToggleableState.Off,
            onClick = null
        )
    }
}

/** 视图切换图标：画目标形态，保持与找回位置页一致。 */
@Composable
private fun FixTimeViewModeGlyph(listMode: Boolean) {
    val color = MaterialTheme.colorScheme.onSurfaceVariant
    Canvas(Modifier.size(16.dp)) {
        val stroke = 1.7.dp.toPx()
        if (listMode) {
            val gap = 1.6.dp.toPx()
            val cellW = (size.width - gap) / 2f
            val cellH = (size.height - gap) / 2f
            val radius = 1.4.dp.toPx()
            for (row in 0..1) for (col in 0..1) {
                drawRoundRect(
                    color = color,
                    topLeft = Offset(col * (cellW + gap), row * (cellH + gap)),
                    size = Size(cellW, cellH),
                    cornerRadius = CornerRadius(radius, radius),
                    style = Stroke(stroke)
                )
            }
        } else {
            listOf(0.2f, 0.5f, 0.8f).forEach { fraction ->
                drawLine(
                    color = color,
                    start = Offset(0f, fraction * size.height),
                    end = Offset(size.width, fraction * size.height),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

@Composable
private fun AlbumChip(album: AlbumInfo, selected: Boolean, onClick: () -> Unit) {
    val shape = CircleShape
    val primary = MaterialTheme.colorScheme.primary
    // 未选中底/描边随玻璃明暗：深色下白色 0.72 渐变是刺眼亮胶囊（玻璃组件统一的双档 alpha）
    val dark = isDarkGlass()
    val fill = if (selected) {
        Brush.verticalGradient(listOf(primary.copy(alpha = 0.28f), primary.copy(alpha = 0.12f)))
    } else {
        Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.16f else 0.72f),
            Color.White.copy(alpha = if (dark) 0.07f else 0.34f)))
    }
    Box(
        Modifier
            .height(48.dp)
            .clip(shape)
            .background(fill)
            .border(1.dp, Color.White.copy(alpha = if (dark) 0.28f else 0.65f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            album.name,
            style = TextStyle(fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal),
            color = if (selected) primary else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** 目标「拍摄时间」：文件名内嵌时间 → 拍摄时间；两者都没有返回 0 */
private fun targetTime(item: MediaItem): Long =
    PhotoTime.parseFromName(item.name) ?: (if (item.dateTaken > 0) item.dateTaken else 0L)

/** 遮罩上警示色（= DarkStatusColors.warning）：黑遮罩不随主题，警示文字也不随主题 */
private val OnScrimWarning = Color(0xFFFFD08A)

/** 底部显示目标时间 */
private fun targetTimeText(item: MediaItem): String {
    val t = targetTime(item)
    return if (t > 0) SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(t)) else "无时间"
}

/**
 * 排序 / 分组用时间：目标拍摄时间优先，缺失时回退 [MediaItem.sortTime]。
 * 本页的分组必须按目标时间——否则分组标题会与「将被改成的时间」对不上（见 gridGroups 处说明）。
 */
private fun groupTime(item: MediaItem): Long = targetTime(item).takeIf { it > 0 } ?: item.sortTime

/**
 * 当前「修改时间」的展示格式（入参为物理 mtime，毫秒）。
 *
 * 取值必须与扫描器的纳入判定**同源**：[SingleLiveScanner] 用 `File.lastModified()`
 * 决定「是否需要修复」，若这里改读 MediaStore 的 DATE_MODIFIED（秒级缓存值），
 * 就可能出现「列在这里、却显示时间已经一致」的自相矛盾。故由调用方传入物理 mtime，
 * 读不到（<=0）时显示「未知」。
 */
private fun formatCurrentTime(ms: Long): String =
    if (ms > 0) SimpleDateFormat("MM-dd HH:mm", Locale.getDefault()).format(Date(ms)) else "未知"

@Composable
private fun FixCell(
    modifier: Modifier = Modifier,
    item: MediaItem,
    selected: Boolean,
    onToggle: () -> Unit
) {
    val resolver = LocalContext.current.contentResolver
    val reduceMotion = LocalReduceMotion.current
    val transition = updateTransition(selected, label = "fixCell")
    val scale by transition.animateFloat(
        label = "scale",
        transitionSpec = {
            if (reduceMotion) snap()
            else spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.01f)
        }
    ) { if (it) 0.88f else 1f }
    val cornerFraction by transition.animateFloat(
        label = "cornerF",
        transitionSpec = {
            if (reduceMotion) snap()
            else spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.01f)
        }
    ) { if (it) 1f else 0f }
    val cornerRadius = lerp(12.dp, 16.dp, cornerFraction)
    val badgeBg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary
                       else Color.Black.copy(alpha = 0.28f),
        animationSpec = tween(200), label = "badgeBg"
    )
    val badgeScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.85f,
        animationSpec = if (reduceMotion) snap()
        else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "badgeScale"
    )
    // 物理 mtime（与扫描判定同源）；按 item.key 记忆化，避免每次重组都做一次磁盘 stat
    val currentMs = remember(item.key) {
        try { File(item.path).lastModified() } catch (_: Exception) { 0L }
    }
    val currentText = formatCurrentTime(currentMs)
    val targetText = targetTimeText(item)

    Box(
        modifier
            .aspectRatio(1f)
            .clip(continuousShape(12.dp))
            .clickable(onClick = onToggle)
    ) {
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                }
                .clip(continuousShape(cornerRadius))
                .border(
                    width = if (selected) 2.dp else 0.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    shape = continuousShape(cornerRadius)
                )
        ) {
            MediaThumbnail(item.uri, resolver, Modifier.fillMaxSize())
            // 底部：文件名 + 「现在 → 目标」时间对照（修复前确认改动是否符合预期）
            // 必须与缩略图同层：选中时整块一起缩放，否则时间条会溢出选中框
            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(Brush.verticalGradient(listOf(
                        Color.Transparent, Color.Black.copy(alpha = 0.72f))))
                    .padding(start = 8.dp, end = 8.dp, top = 18.dp, bottom = 7.dp)
            ) {
                Text(
                    item.name,
                    color = Color.White,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "现 $currentText",
                    color = Color.White.copy(alpha = 0.72f),
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "→ $targetText",
                    // 徽章压在固定黑遮罩上（不随主题），主题化的 error/statusColors 在浅色下会不可读；
                    // 取深色档警告色作「遮罩上警示」的固定值，与全局警告语言同族
                    color = if (targetText == "无时间") OnScrimWarning else Color.White,
                    fontSize = 10.sp,
                    maxLines = 1
                )
            }
        }
        // 右上角勾选徽章：白色折射环，选中为 primary 玻璃圆
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .padding(6.dp)
                .size(22.dp)
                .graphicsLayer {
                    scaleX = badgeScale
                    scaleY = badgeScale
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                }
                .background(badgeBg, CircleShape)
                .border(1.dp, Color.White.copy(alpha = 0.65f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                // 用 Material Check 图形，不��「✓」字符：
                // 字符行盒比字形高，落在圆里偏上；且与同页三态勾（Canvas 画的勾）形状不同，
                // 同一页两种对勾。Check 的重心偏右下 → 微调向左上。
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(13.dp)
                        .opticalCenter(Icons.Filled.Check, 13.dp)
                )
            }
        }
    }
}
