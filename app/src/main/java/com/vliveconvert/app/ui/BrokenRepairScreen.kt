package com.vliveconvert.app.ui

import dev.chrisbanes.haze.HazeState
import com.vliveconvert.app.ui.theme.DesignTokens
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.vliveconvert.app.ui.clickableNoRipple
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vliveconvert.app.convert.Converter
import com.vliveconvert.app.convert.MediaExport
import com.vliveconvert.app.core.BrokenVerdict
import com.vliveconvert.app.core.PhotoTime
import com.vliveconvert.app.core.VivoDual
import com.vliveconvert.app.picker.MediaItem
import com.vliveconvert.app.picker.MediaRepo
import com.vliveconvert.app.picker.OriginalViewer
import com.vliveconvert.app.service.BatchLog
import com.vliveconvert.app.service.ConvertedStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

/** 破损候选：可合并（MP4 moov 在位）与视频损坏（拍摄中断截断）都要进列表 */
private data class BrokenCandidate(val item: MediaItem, val repairable: Boolean)

/**
 * 修复破损实况（独立入口，议题 #2）：
 * 相机目录里「糊 JPG + 同名 MP4」（前台算法优化被中断的产物）会被扫描出来，
 * 用户选择后走与普通实况相同的写出管线**合并**成单文件实况。
 * 不在普通「转换照片」流程内：选择器仍要求 footer，破损对不会混进正常转换。
 *
 * 安全语义：原文件不删除（含 mp4）；封面无法放大，仍是糊图。
 *
 * 判定与分类一律取自 [VivoDual.brokenVerdict]（唯一实现）：截断对（MP4 缺 moov）
 * 不再被静默丢弃，而是以「不可合并」分组列出并说明原因——否则用户只会看到
 * 「发现 N 对」与相册里实际张数不符。
 */
@Composable
fun BrokenRepairScreen(onBack: () -> Unit, hazeState: HazeState = rememberGlassHazeState()) {
    val context = LocalContext.current
    val resolver = context.contentResolver
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    var scanning by remember { mutableStateOf(true) }
    var scanProgress by remember { mutableStateOf(0 to 0) }
    var candidates by remember { mutableStateOf<List<BrokenCandidate>>(emptyList()) }
    /** 扫描失败不冒充空态：独立错误位，带重试入口 */
    var scanError by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var fixing by remember { mutableStateOf(false) }
    var fixProgress by remember { mutableStateOf(0f) }
    var fixStatus by remember { mutableStateOf("") }
    var summary by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }
    /** 大图预览：候选下标（复用选择器同一套查看器，避免第二份缩放/翻页实现） */
    var previewIndex by remember { mutableStateOf<Int?>(null) }

    val repairable = remember(candidates) { candidates.filter { it.repairable } }
    val corrupted = remember(candidates) { candidates.filter { !it.repairable } }
    val allSelected = repairable.isNotEmpty() && selected.size == repairable.size

    val startScan: () -> Unit = {
        scanning = true
        scanProgress = 0 to 0
        candidates = emptyList()
        selected = emptySet()
        summary = null
        scanError = null
        scope.launch(Dispatchers.IO) {
            try {
                val repo = MediaRepo(context.contentResolver)
                // 先按「相机目录 + 有伴生视频」预筛，再逐对判定：逐张 stat 在 FUSE 上
                // 太贵（2300 张要 40s+），而判定结论仍由 brokenVerdict 唯一给出
                val stems = repo.queryCameraVideoStems()
                val all = repo.queryAllImages()
                    .filter {
                        VivoDual.isStrictCameraDirPath(it.path) &&
                            it.name.substringBeforeLast('.').lowercase() in stems
                    }
                val found = mutableListOf<BrokenCandidate>()
                var done = 0
                for (item in all) {
                    done++
                    when (VivoDual.brokenVerdict(item.path)) {
                        BrokenVerdict.REPAIRABLE ->
                            found.add(BrokenCandidate(item, repairable = true))
                        BrokenVerdict.VIDEO_CORRUPT ->
                            found.add(BrokenCandidate(item, repairable = false))
                        BrokenVerdict.NOT_BROKEN -> Unit
                    }
                    if (done % 20 == 0 || done == all.size) {
                        val d = done
                        val total = all.size
                        withContext(Dispatchers.Main) { scanProgress = d to total }
                    }
                }
                withContext(Dispatchers.Main) {
                    candidates = found
                    // 默认全选可合并项：这个工具的语义就是「把破损的都修好」，
                    // 逐个点选只会增加摩擦；确认弹窗仍在最后兜底
                    selected = found.filter { it.repairable }.map { it.item.path }.toSet()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) { scanError = e.message ?: "扫描相册失败" }
            } finally {
                withContext(Dispatchers.Main) { scanning = false }
            }
        }
    }

    val startFix: () -> Unit = {
        fixing = true
        fixProgress = 0f
        val targets = candidates.filter { it.repairable && it.item.path in selected }
        scope.launch(Dispatchers.IO) {
            var ok = 0
            var fail = 0
            var firstOutUri: String? = null
            var firstError: String? = null
            val tempDir = File(context.cacheDir, "broken_fix").apply {
                mkdirs()
                listFiles()?.forEach { f -> try { f.delete() } catch (_: Exception) {} }
            }
            targets.forEachIndexed { index, candidate ->
                val item = candidate.item
                try {
                    val result = Converter.convertToVivoSingle(
                        path = item.path, outDir = tempDir.absolutePath) { _, _, _ -> }
                    val ts = when {
                        item.dateTaken > 0 -> item.dateTaken
                        else -> PhotoTime.parseFromName(item.name)
                            ?: (if (item.dateModified > 0) item.dateModified * 1000L
                            else System.currentTimeMillis())
                    }
                    val uri = MediaExport.exportAndVerify(
                        context, result, ts, "DCIM/Camera", useCameraDir = true)
                    ConvertedStore.record(context, item.path, uri.toString())
                    if (firstOutUri == null) firstOutUri = uri.toString()
                    ok++
                } catch (e: Exception) {
                    fail++
                    if (firstError == null) {
                        firstError = (e as? com.vliveconvert.app.convert.ConvertException)?.message
                            ?: "写入系统相册失败"
                    }
                }
                tempDir.listFiles()?.forEach { f -> try { f.delete() } catch (_: Exception) {} }
                val p = (index + 1).toFloat() / targets.size
                val status = "${index + 1}/${targets.size} · ${item.name}"
                withContext(Dispatchers.Main) {
                    fixProgress = p
                    fixStatus = status
                }
            }
            val reason = firstError?.let { "；首个失败原因：$it" } ?: ""
            // 全成功时不说「失败 0 个」：那是噪声，也让人以为出了岔子
            val msg = "合并成功 $ok 个" + (if (fail > 0) "，失败 $fail 个" else "") +
                "$reason；原文件未删除，可自行在相册处理。"
            if (targets.isNotEmpty()) BatchLog.appendRepair(context, ok, fail, firstOutUri)
            withContext(Dispatchers.Main) {
                fixing = false
                summary = msg
            }
        }
    }

    LaunchedEffect(Unit) { startScan() }
    RepairBackHandler(busy = fixing, onBack = onBack)

    Box(Modifier.fillMaxSize()) {
        Column(
            Modifier
                .fillMaxSize()
                .glassWallpaper()
                .glassBackdropSource(hazeState)
        ) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(start = DesignTokens.ScreenHMargin, end = DesignTokens.ScreenHMargin,
                        top = DesignTokens.TitleTop, bottom = DesignTokens.TitleBottom),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (fixing) {
                    // 合并中禁止返回：写入被取消会留下半截产物
                    Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f),
                            // 与正常态 GlassIconButton(size=38.dp) 同一字形尺寸（38×0.45），
                            // 否则进「合并中」时返回箭头会肉眼可见地跳一下变大
                            modifier = Modifier.size(38.dp * 0.45f)
                                .opticalCenter(Icons.AutoMirrored.Filled.ArrowBack, 38.dp * 0.45f)
                        )
                    }
                } else {
                    GlassIconButton(
                        icon = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        onClick = onBack,
                        size = 38.dp
                    )
                }
                Spacer(Modifier.width(12.dp))
                Text(
                    "修复破损实况",
                    style = TextStyle(fontSize = DesignTokens.TitleSubpage,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = DesignTokens.TitleSubpageTracking,
                        color = MaterialTheme.colorScheme.onBackground),
                    modifier = Modifier.weight(1f)
                )
                if (!fixing) {
                    // 重新扫描回到顶栏：底部只留一个主动作（合并），两个同权按钮会抢层级
                    GlassIconButton(
                        icon = Icons.Filled.Refresh,
                        contentDescription = "重新扫描",
                        onClick = { if (!scanning) startScan() },
                        size = 38.dp,
                        tint = if (scanning) MaterialTheme.colorScheme.onSurfaceVariant
                            .copy(alpha = 0.35f)
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = DesignTokens.ScreenHMargin)
            ) {
                Spacer(Modifier.height(10.dp))
                BrokenStepsCard(modifier = Modifier.testTag("brokenStepsCard"))

                Spacer(Modifier.height(12.dp))
                // ── 工具行：计数（左） + 已选/全选（右），与找回位置同一节奏 ──
                Row(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = 32.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 空态不再重复「未发现破损实况」：下方空态卡标题已经说了同一句话（v3.1.0 去重）
                    val toolLabel = when {
                        scanning -> "扫描中 ${scanProgress.first}/${scanProgress.second}"
                        scanError != null -> "扫描失败"
                        fixing -> "合并中…"
                        candidates.isEmpty() -> ""
                        else -> buildString {
                            append("可合并 ${repairable.size}")
                            if (corrupted.isNotEmpty()) append(" · 视频损坏 ${corrupted.size}")
                        }
                    }
                    if (toolLabel.isNotEmpty()) {
                        Text(
                            toolLabel,
                            style = glassSubtitleStyle(), modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (!scanning && !fixing && repairable.isNotEmpty()) {
                        Text(
                            "已选 ${selected.size} 张",
                            fontSize = DesignTokens.ToolRowText,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        // 与找回位置页同一组元素的间距一致（那边是 10dp）
                        Spacer(Modifier.width(10.dp))
                        InlineTextButton(
                            text = if (allSelected) "取消全选" else "全选",
                            // 动作预算：与修复时间页同一口径——全选是批量辅助动作，
                            // 不与底部的合并主动作抢 primary
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = TextStyle(fontSize = DesignTokens.ToolRowText),
                            // 本行已在外层 Column 的 16dp 页边距内，而文字按钮的墨迹
                            // 比触控框再缩进 10dp；向右偏移 10dp 才能与卡片右缘的
                            // 16dp 基线对齐（触控框探出到 6dp，与主界面工具行一致）
                            modifier = Modifier.offset(x = 10.dp),
                            onClick = {
                                selected = if (allSelected) emptySet()
                                else repairable.map { it.item.path }.toSet()
                            }
                        )
                    }
                }

                GlassCard(
                    radius = DesignTokens.CardRadius,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        // 内容不足时卡片只包住内容：3 条记录不该在玻璃里拖出一大块空面板。
                        // 按「行 62dp + 分组头 64dp」估算上限（行文字都限单行，高度稳定），
                        // 多留 24dp 余量给大字号下会换行的分组副标题。空态/加载态不设上限，
                        // 由各自内容决定高度
                        .then(
                            if (candidates.isEmpty()) Modifier
                            else Modifier.heightIn(max = run {
                                var h = 12.dp
                                if (repairable.isNotEmpty())
                                    h += 64.dp + 62.dp * repairable.size.toFloat()
                                if (corrupted.isNotEmpty())
                                    h += 64.dp + 62.dp * corrupted.size.toFloat()
                                h + 24.dp
                            })
                        )
                        .weight(1f, fill = false)
                ) {
                    val state = when {
                        scanning -> BrokenContentState.Loading
                        scanError != null -> BrokenContentState.Error
                        candidates.isEmpty() -> BrokenContentState.Empty
                        else -> BrokenContentState.Content
                    }
                    StateCrossfade(
                        targetState = state,
                        modifier = Modifier.fillMaxWidth(),
                        label = "brokenContent"
                    ) { current ->
                        when (current) {
                            BrokenContentState.Loading -> Box(
                                Modifier.fillMaxWidth()
                                    .heightIn(min = 200.dp)
                                    .padding(vertical = 24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    GlassLoadingSkeleton(Modifier.width(180.dp))
                                    Spacer(Modifier.height(14.dp))
                                    Text(
                                        "正在检查相机目录 ${scanProgress.first}/${scanProgress.second}",
                                        style = TextStyle(fontSize = 12.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        // 换行后第二行起仍要居中：Text 不 fillMaxWidth 时
                                        // textAlign 不起作用，会变成左对齐的 ragged-right
                                        modifier = Modifier.fillMaxWidth(),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            BrokenContentState.Error -> GlassEmptyErrorState(
                                title = "扫描相册失败",
                                description = scanError.orEmpty(),
                                modifier = Modifier.fillMaxWidth(),
                                error = true,
                                actionLabel = "重试",
                                onAction = { startScan() }
                            )
                            BrokenContentState.Empty -> GlassEmptyErrorState(
                                title = "没有发现破损实况",
                                // 与实际行为一致：被截断（MP4 缺索引）的对**会**列出来，落在
                                // 「不可合并」分组里说明原因；只有 MP4 整个缺失的才不列出。
                                // 旧文案写「被截断时不列出」，用户会以为扫描漏了它们。
                                description = "只有「糊 JPG + 同名 MP4」的成对文件会出现；" +
                                    "MP4 缺失的不列出，被截断的会列为" + unbreakable("不可合并") + "。",
                                modifier = Modifier.fillMaxWidth().testTag("brokenEmptyState"),
                                actionLabel = "重新扫描",
                                onAction = { if (!scanning) startScan() }
                            )
                            BrokenContentState.Content -> LazyColumn(
                                modifier = Modifier.fillMaxWidth(),
                                contentPadding = PaddingValues(
                                    top = 6.dp, bottom = 116.dp)
                            ) {
                                if (repairable.isNotEmpty()) {
                                    item(key = "hdr_repairable") {
                                        BrokenGroupHeader(
                                            title = "可合并（${repairable.size}）",
                                            subtitle = "合并成单文件实况，相册可播放",
                                            keys = repairable.map { it.item.path }.toSet(),
                                            selected = selected,
                                            onToggleGroup = { keys, select ->
                                                selected = if (select) selected + keys
                                                else selected - keys
                                            }
                                        )
                                    }
                                    itemsIndexed(repairable, key = { _, c -> c.item.path }) { i, candidate ->
                                        BrokenRow(
                                            candidate = candidate,
                                            checked = candidate.item.path in selected,
                                            busy = fixing,
                                            showDivider = i != repairable.lastIndex,
                                            onPreview = { previewIndex = i },
                                            onToggle = {
                                                haptics.performHapticFeedback(
                                                    HapticFeedbackType.LongPress)
                                                val key = candidate.item.path
                                                selected = if (key in selected) selected - key
                                                else selected + key
                                            }
                                        )
                                    }
                                }
                                if (corrupted.isNotEmpty()) {
                                    item(key = "hdr_corrupt") {
                                        BrokenGroupHeader(
                                            title = "不可合并（${corrupted.size}）",
                                            subtitle = "MP4 缺少索引（拍摄中断截断），视频无法播放，" +
                                                "不做半成品转换",
                                            keys = emptySet(),
                                            selected = selected,
                                            onToggleGroup = { _, _ -> }
                                        )
                                    }
                                    itemsIndexed(corrupted, key = { _, c -> c.item.path }) { i, candidate ->
                                        BrokenRow(
                                            candidate = candidate,
                                            checked = false,
                                            busy = fixing,
                                            showDivider = i != corrupted.lastIndex,
                                            onPreview = { previewIndex = repairable.size + i },
                                            onToggle = {}
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 批量合并固定底部，但必须仍是液态玻璃：Haze 玻璃 Dock 承托唯一主动作
        HazeGlassCard(
            hazeState = hazeState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth()
                .testTag("brokenActionBar"),
            radius = DesignTokens.DockRadius,
            contentPadding = PaddingValues(DesignTokens.DockPadding)
        ) {
            if (fixing) {
                Text(
                    fixStatus,
                    style = TextStyle(fontSize = 12.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(Modifier.height(8.dp))
                GlassProgressBar(progress = fixProgress, height = 5.dp, active = true)
                Spacer(Modifier.height(8.dp))
                Text(
                    "合并中，请勿离开本页；完成后会自动提示。",
                    style = TextStyle(fontSize = DesignTokens.BodySmall),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                GlossyButton(
                    text = if (selected.isEmpty()) "选择要合并的照片"
                    else "合并为实况（${selected.size}）",
                    onClick = { if (selected.isNotEmpty()) confirm = true },
                    enabled = selected.isNotEmpty() && !scanning,
                    modifier = Modifier.testTag("brokenPrimaryButton")
                )
            }
        }
    }

    previewIndex?.let { index ->
        OriginalViewer(
            // 查看器的顺序必须与页面上的行序一致（可合并在上、不可合并在下）：
            // 直接用扫描顺序会出现「列表第 1 行，预览却是 2 / 4」的错位
            items = (repairable + corrupted).map { it.item },
            initialIndex = index,
            selectedIds = candidates.filter { it.item.path in selected }
                .map { it.item.id }.toSet(),
            onToggleSelected = { item ->
                val key = item.path
                if (candidates.any { it.item.path == key && it.repairable }) {
                    selected = if (key in selected) selected - key else selected + key
                }
            },
            onClose = { previewIndex = null }
        )
    }

    if (confirm) {
        GlassDialog(
            hazeState = hazeState,
            onDismissRequest = { confirm = false },
            title = "合并为实况（${selected.size}）",
            confirmLabel = "开始合并",
            onConfirm = {
                confirm = false
                startFix()
            },
            dismissLabel = "取消",
            onDismissAction = { confirm = false }
        ) {
            Text(
                "会把伴生 MP4 合并成单文件实况（相册可播放）；封面仍是糊图，分辨率无法放大；" +
                    "原 JPG 与 MP4 都不会删除。\n\n合并产物写入 DCIM/Camera，重复合并会得到第二份副本。"
            )
        }
    }
    summary?.let { msg ->
        GlassDialog(
            hazeState = hazeState,
            onDismissRequest = {
                summary = null
                startScan()
            },
            title = "合并结果",
            confirmLabel = "知道了",
            onConfirm = {
                summary = null
                startScan()
            }
        ) {
            Text(msg)
        }
    }
}

/** 三步引导卡：把修复原理压缩成可扫读的三个动作。 */
@Composable
private fun BrokenStepsCard(modifier: Modifier = Modifier) {
    val steps = listOf(
        "拍摄中断" to "vivo 来不及优化",
        "配对文件" to "JPG 与 MP4 同名",
        "合并播放" to "原文件继续保留"
    )
    GlassCard(
        modifier = modifier,
        radius = DesignTokens.CardRadius,
        contentPadding = PaddingValues(DesignTokens.CardContentPadding)
    ) {
        steps.forEachIndexed { index, (title, desc) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(34.dp).clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "${index + 1}",
                        style = TextStyle(
                            fontSize = DesignTokens.Body,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = TextStyle(
                            fontSize = DesignTokens.Body,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    )
                    Text(
                        desc,
                        style = TextStyle(
                            fontSize = DesignTokens.BodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    )
                }
            }
            if (index != steps.lastIndex) {
                Box(
                    Modifier.padding(start = 16.dp).width(2.dp).height(14.dp)
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.28f))
                )
            }
        }
    }
}

private enum class BrokenContentState { Loading, Error, Empty, Content }

/** 分组头（选择器日期分段 / 找回位置分类头同一语言）：主标题 + 副文本 + 组选圈 */
@Composable
private fun BrokenGroupHeader(
    title: String,
    subtitle: String,
    keys: Set<String>,
    selected: Set<String>,
    onToggleGroup: (Set<String>, Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(
            start = 12.dp, end = 12.dp,
            top = DesignTokens.SectionTop, bottom = DesignTokens.SectionBottom),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                fontSize = DesignTokens.SectionTitle,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                subtitle,
                fontSize = DesignTokens.SectionSub,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (keys.isNotEmpty()) {
            val all = keys.all { it in selected }
            val some = keys.any { it in selected }
            CircleTriCheckbox(
                state = when {
                    all -> ToggleableState.On
                    some -> ToggleableState.Indeterminate
                    else -> ToggleableState.Off
                },
                onClick = { onToggleGroup(keys, !all) },
                contentDescription = "全选$title"
            )
        }
    }
}

/**
 * 候选行：缩略图（点开大图）+ 文件名/字节数 + 勾选圈。
 * 不可合并的行不响应勾选，右侧以中性角标说明「视频损坏」。
 */
@Composable
private fun BrokenRow(
    candidate: BrokenCandidate,
    checked: Boolean,
    busy: Boolean,
    showDivider: Boolean,
    onPreview: () -> Unit,
    onToggle: () -> Unit
) {
    val resolver = LocalContext.current.contentResolver
    val item = candidate.item
    // 逐行 stat 在 FUSE 上很贵（同页扫描注释：2300 张要 40s+）：原先每次重组都重算
    // siblingMp4（内部 2 次 exists）+ length，滚动时每行入场、勾选、busy 翻转都白做一遍
    val mp4Length = remember(item.path) {
        VivoDual.siblingMp4(item.path)?.let { File(it).length() } ?: 0L
    }
    val dead = !candidate.repairable

    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (dead) Modifier
                else Modifier.toggleable(
                    value = checked,
                    role = Role.Checkbox,
                    enabled = !busy,
                    onValueChange = { onToggle() })
            )
            .semantics { contentDescription = "选择 ${item.name}" }
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(continuousShape(12.dp))
                .clickableNoRipple(onClick = onPreview)
                .semantics { contentDescription = "预览 ${item.name}" }
        ) {
            MediaThumbnail(item.uri, resolver, Modifier.fillMaxSize())
            if (dead) {
                // 降饱和盖一层：一眼看出「这条不行」，但不需要文字压在缩略图上
                Box(Modifier.fillMaxSize().background(
                    MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)))
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                item.name,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = if (dead) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                "JPG ${formatFileSize(item.size)} · MP4 ${formatFileSize(mp4Length)}",
                style = TextStyle(fontSize = DesignTokens.BodySmall),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (dead) {
            Box(
                Modifier
                    .clip(continuousShape(8.dp))
                    .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    "视频损坏",
                    fontSize = DesignTokens.BodySmall,
                    color = androidx.compose.ui.graphics.Color.White
                )
            }
        } else {
            Spacer(Modifier.width(8.dp))
            CircleTriCheckbox(
                state = if (checked) ToggleableState.On else ToggleableState.Off,
                onClick = null
            )
        }
    }
    if (showDivider) GlassDivider(startInset = 68.dp)
}

/** 小文件显示 KB，避免 151 字节被写成 0MB */
private fun formatFileSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.US, "%.1fMB", bytes / 1024.0 / 1024.0)
    bytes >= 1024L -> "${bytes / 1024}KB"
    else -> "${bytes}B"
}
