package com.vliveconvert.app.ui

import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.min
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import java.util.Locale
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.vliveconvert.app.ui.clickableNoRipple
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import com.vliveconvert.app.convert.LocationDisplayRepair
import com.vliveconvert.app.convert.LocationHealth
import com.vliveconvert.app.service.ConvertCenter
import com.vliveconvert.app.service.LocationRepairService
import com.vliveconvert.app.ui.theme.DesignTokens
import com.vliveconvert.app.ui.theme.statusColors
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.lerp
import com.vliveconvert.app.ui.motion.MotionTokens

/**
 * 找回位置（v2.6.0-test28：检测重做 + 视觉对齐选择器网格语言）。
 *
 * 检测：判定矩阵（文件字节 × 行坐标，行坐标可读性每次扫描现场校准）。
 * 「需要修复」= 相册里不显示位置。默认只列「需修复」与「无位置」；
 * 「待确认」折叠说明原因；「已正常」只计数、点计数展开核对。
 *
 * 视觉：与「选择照片」同一套语言——16dp 栅格、3 列网格（2dp 间距、格子 12/16dp
 * 圆角、选中 0.86 中心缩放 + 弹簧徽章）、分类分段头（16sp/12sp + 组全选圈）、
 * 右下角状态角标（「需修复」琥珀 / 「无位置」中性，同「已添加/已转」槽位）、
 * 底部液态玻璃 Dock。规格引用 [DesignTokens]，不再各自硬编码。
 */
private enum class LocationContentState { Loading, Error, Empty, Content }

/**
 * 应用一批增量结果（纯函数，状态转移可单测）：
 * - 口径升级（[LocationDisplayRepair.ScanEvent.Batch.reclassified] 非空）→ 整表替换；
 * - 否则按终态同一顺序归并（[LocationDisplayRepair.mergeRows]），不重排全表。
 *
 * 扫描中的部分结果与终态共用同一个 [LocationDisplayRepair.ScanOutcome] 结构：
 * 归并出的列表始终等于终态顺序，扫完不会出现一次整体重排。
 */
internal fun applyScanBatch(
    current: LocationDisplayRepair.ScanOutcome?,
    event: LocationDisplayRepair.ScanEvent.Batch
): LocationDisplayRepair.ScanOutcome {
    val base = current?.rows ?: emptyList()
    val rows = when {
        event.reclassified != null -> event.reclassified
        event.added.isEmpty() -> base
        else -> LocationDisplayRepair.mergeRows(base, event.added)
    }
    return LocationDisplayRepair.ScanOutcome(event.calibration, event.calibDetail, rows)
}

/**
 * 应用一批增量后的选区（纯函数）：
 * - 新发现的「需修复」自动入列——与扫完一次性勾选同一口径；
 * - 口径升级后不再可选的行（已正常 / 无位置 / 读取失败）移出选区；
 * - 用户手动取消过的行保持取消（只增不改）。
 */
internal fun applyBatchToSelection(
    selected: Set<String>,
    previous: List<LocationDisplayRepair.HealthRow>,
    event: LocationDisplayRepair.ScanEvent.Batch
): Set<String> {
    val repair = LocationHealth.Classification.REPAIR_NEEDED
    val unknown = LocationHealth.Classification.UNKNOWN
    val reclassified = event.reclassified
        ?: return selected + event.added.filter { it.classification == repair }
            .map { it.uri.toString() }
    val selectableKeys = reclassified
        .filter { it.classification == repair || it.classification == unknown }
        .mapTo(HashSet()) { it.uri.toString() }
    val wasRepair = previous.filter { it.classification == repair }
        .mapTo(HashSet()) { it.uri.toString() }
    val nowRepair = reclassified.filter { it.classification == repair }
        .mapTo(HashSet()) { it.uri.toString() }
    return selected.intersect(selectableKeys) + (nowRepair - wasRepair)
}

/** 列表是否停在顶部（增量插入前用来判断要不要钉回顶部） */
private fun LazyGridState.isAtTop(): Boolean =
    firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0

private fun LazyListState.isAtTop(): Boolean =
    firstVisibleItemIndex == 0 && firstVisibleItemScrollOffset == 0

@Composable
internal fun LocationRecoveryScreen(
    /** 「位置」权限：文件坐标与行坐标的读取都被它管辖，扫描前必须拿到 */
    locationGranted: Boolean,
    onGrantLocation: () -> Unit,
    onBack: () -> Unit,
    hazeState: HazeState = rememberGlassHazeState(),
    /** 扫描事件源（测试注入；null = 真实扫描）。UI 增量呈现测试用它控制吐批节奏 */
    scanEvents: (() -> Flow<LocationDisplayRepair.ScanEvent>)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val view = LocalView.current
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()

    var scanning by remember { mutableStateOf(true) }
    var scanProgress by remember { mutableStateOf(Triple(0, 0, 0)) }
    /** 扫描中的部分结果与终态同一结构：扫到哪张，rows 就多一行 */
    var outcome by remember {
        mutableStateOf<LocationDisplayRepair.ScanOutcome?>(null)
    }
    /** 扫描失败不冒充空态：独立错误位，带重试入口 */
    var scanError by remember { mutableStateOf<String?>(null) }
    var selected by remember { mutableStateOf(setOf<String>()) }
    var confirm by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<String?>(null) }
    /** 分享面板打开失败不静默：弹窗告知 */
    var exportError by remember { mutableStateOf<String?>(null) }
    var showUnknown by remember { mutableStateOf(false) }
    /** 导出诊断报告默认脱敏坐标；勾选后才带精确坐标（主动选择） */
    var reportWithCoords by remember { mutableStateOf(false) }
    var showOk by remember { mutableStateOf(false) }
    /** 候选列表视图：网格看「是哪张」，列表看「为什么 / 坐标是多少」 */
    var listMode by remember { mutableStateOf(false) }
    /** 没有地图应用时不静默：弹窗给出坐标 */
    var mapError by remember { mutableStateOf<String?>(null) }
    var lastRecords by remember { mutableStateOf<List<LocationHealth.ReportLine>>(emptyList()) }
    val repairing = ConvertCenter.isLocationRepairing
    val repairProgress = ConvertCenter.repairProgress
    val repairCurrent = ConvertCenter.repairCurrent
    /** 在飞的那轮扫描：重扫/离开页面（rememberCoroutineScope 取消）时随它一起回收 */
    var scanJob by remember { mutableStateOf<Job?>(null) }

    val startScan: () -> Unit = {
        if (!ConvertCenter.isLocationRepairing) {
            // 重扫先掐掉上一轮：两轮并存会互相覆盖状态，也白扫一遍
            scanJob?.cancel()
            scanning = true
            scanProgress = Triple(0, 0, 0)
            outcome = null
            selected = emptySet()
            showUnknown = false
            showOk = false
            scanError = null
            // 事件在主线程收集：状态写全部落在主线程（此前进度回写来自多个 IO 线程）。
            // 显式钉 Main.immediate：组合作用域的上下文在测试环境里是 unconfined 调度器，
            // 不钉的话恢复会跑在探针的 IO 线程上——线程纪律不该依赖组合上下文
            scanJob = scope.launch(Dispatchers.Main.immediate) {
                try {
                    (scanEvents?.invoke() ?: LocationDisplayRepair.scanFlow(context))
                        .collect { event ->
                            // 应用这批之前先记下用户是否停在顶部：插入到「原先首项」上方时
                            // 列表会锚住旧首项，插到它上面的新内容就被顶出视口了
                            val atTop = if (listMode) listState.isAtTop() else gridState.isAtTop()
                            when (event) {
                                is LocationDisplayRepair.ScanEvent.Batch -> {
                                    scanProgress = Triple(event.done, event.total, event.found)
                                    val previous = outcome?.rows ?: emptyList()
                                    outcome = applyScanBatch(outcome, event)
                                    selected = applyBatchToSelection(selected, previous, event)
                                }
                                is LocationDisplayRepair.ScanEvent.Finished -> {
                                    outcome = event.outcome
                                    scanning = false
                                }
                            }
                            // 用户本来就停在顶部 → 钉回顶部，新出的分组才看得见；
                            // 用户滚过 → 尊重他的位置，不动
                            if (atTop) {
                                gridState.requestScrollToItem(0)
                                listState.requestScrollToItem(0)
                            }
                        }
                } catch (e: CancellationException) {
                    throw e // 取消是正常收尾（重扫 / 离开页面），不当失败
                } catch (e: Exception) {
                    scanError = e.message ?: "体检扫描失败"
                    scanning = false
                }
            }
        }
    }

    val startRebuild: () -> Unit = {
        val targets = (outcome?.rows ?: emptyList()).filter { it.uri.toString() in selected }
            .map { LocationDisplayRepair.RepairTarget(it.uri, it.name) }
        if (targets.isNotEmpty() && !ConvertCenter.isLocationRepairing) {
            LocationRepairService.start(context, targets)
        }
    }

    LaunchedEffect(ConvertCenter.repairResult) {
        val result = ConvertCenter.repairResult
        if (result != null) {
            ConvertCenter.repairResult = null
            lastRecords = ConvertCenter.repairReport.orEmpty()
            ConvertCenter.repairReport = null
            summary = result
            view.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM)
        }
    }

    LaunchedEffect(repairing) {
        if (!repairing && !scanning && ConvertCenter.repairResult == null &&
            outcome?.rows?.isNotEmpty() == true) {
            startScan()
        }
    }

    LaunchedEffect(locationGranted) {
        if (locationGranted && !ConvertCenter.isLocationRepairing) startScan()
    }
    RepairBackHandler(busy = repairing, onBack = onBack)

    // ── 分类分组（判定矩阵输出）──
    val rows = outcome?.rows ?: emptyList()
    val repairNeeded = remember(rows) {
        rows.filter { it.classification == LocationHealth.Classification.REPAIR_NEEDED }
    }
    val noLocation = remember(rows) {
        rows.filter { it.classification == LocationHealth.Classification.NO_LOCATION }
    }
    val unknown = remember(rows) {
        rows.filter { it.classification == LocationHealth.Classification.UNKNOWN }
    }
    val okRows = remember(rows) {
        rows.filter { it.classification == LocationHealth.Classification.OK }
    }
    val unreadable = remember(rows) {
        rows.filter { it.classification == LocationHealth.Classification.UNREADABLE }
    }
    val selectable = remember(rows, showUnknown) {
        repairNeeded + if (showUnknown) unknown else emptyList()
    }
    val allSelected = selectable.isNotEmpty() && selected.size == selectable.size

    val exportReport: () -> Unit = {
        val lines = rows.map { r ->
            val record = lastRecords.firstOrNull { it.name == r.name }
            LocationHealth.ReportLine(
                name = r.name,
                verdict = r.classification.label +
                    (r.rowCoordsPresent?.let { if (it) "（行坐标在位）" else "（行坐标缺失）" }
                        ?: "（行坐标不可观测）"),
                evidence = r.probe.evidence(redact = !reportWithCoords) + "；" + r.reason +
                    (if (reportWithCoords) r.rowCoordsRaw?.let { "；行列原始读数=${"%.5f,%.5f".format(it.first, it.second)}" }
                        ?: "" else ""),
                repair = record?.repair?.let { "${record.verdict}：$it" })
        } + lastRecords.filter { rec -> rows.none { it.name == rec.name } }
        val (verName, verCode) = try {
            val pi = context.packageManager.getPackageInfo(context.packageName, 0)
            pi.versionName to pi.longVersionCode
        } catch (_: Exception) {
            "unknown" to 0L
        }
        val calib = outcome
        val report = LocationHealth.buildReport(
            appVersion = "$verName ($verCode)",
            device = "${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})",
            calibration = calib?.let { "${it.calibration}（${it.calibDetail}）" } ?: "未扫描",
            rows = lines,
            summary = "共 ${rows.size} 张产物：需修复 ${repairNeeded.size}，待确认 ${unknown.size}，" +
                "无位置 ${noLocation.size}，已正常 ${okRows.size}，读取失败 ${unreadable.size}"
        )
        try {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "影中影 位置诊断报告")
                putExtra(Intent.EXTRA_TEXT, report)
            }
            context.startActivity(Intent.createChooser(intent, "导出诊断报告"))
        } catch (_: Exception) {
            exportError = "分享面板无法打开，诊断报告未能送出。\n\n可尝试截图保存，或重启后再导出。"
        }
    }

    // ── 列表条目：网格 / 列表两种视图共用同一份分组与顺序（避免两份分页逻辑走偏）──
    // 记住：增量扫描每批都换一份 rows，不记住就等于每批重排一次全表
    val calibrationUsable = outcome?.calibration?.isUsable == true
    val entries: List<LocEntry> = remember(rows, showUnknown, showOk, calibrationUsable) {
        buildList {
            fun addPhotos(group: List<LocationDisplayRepair.HealthRow>, selectable: Boolean) {
                group.forEach { add(LocEntry.Photo(it.uri.toString(), it, selectable)) }
            }
            if (repairNeeded.isNotEmpty()) {
                val keys = repairNeeded.map { it.uri.toString() }.toSet()
                add(LocEntry.Section("hdr_repair", "需修复（${repairNeeded.size}）",
                    "相册里不显示位置，勾选后可修复", repairNeeded) { select ->
                    selected = if (select) selected + keys else selected - keys
                })
                addPhotos(repairNeeded, selectable = true)
            }
            if (noLocation.isNotEmpty()) {
                add(LocEntry.Section("hdr_noloc", "无位置（${noLocation.size}）",
                    "源照片拍摄时未记录坐标，相册不显示且无法恢复"))
                addPhotos(noLocation, selectable = false)
            }
            if (unreadable.isNotEmpty()) {
                add(LocEntry.Section("hdr_unreadable", "读取失败（${unreadable.size}）",
                    "产物文件读取异常（故障，不是无坐标）"))
                addPhotos(unreadable, selectable = false)
            }
            if (unknown.isNotEmpty()) {
                val keys = unknown.map { it.uri.toString() }.toSet()
                add(LocEntry.Section(
                    key = "hdr_unknown",
                    title = "待确认（${unknown.size}）",
                    subtitle = "这些照片文件已带坐标、大概率正常显示；" +
                        (if (calibrationUsable)
                            "但个别行坐标读取失败，无法确认"
                        else "本机媒体库坐标列读不出，无法确认行坐标是否在位") +
                        "。如发现某张在相册里没位置，展开勾选即可修复",
                    group = if (showUnknown) unknown else emptyList(),
                    expandLabel = if (showUnknown) "收起" else "展开",
                    onToggleSection = { showUnknown = !showUnknown },
                    onToggleGroup = if (showUnknown) { { select ->
                        selected = if (select) selected + keys else selected - keys
                    } } else null
                ))
                if (showUnknown) addPhotos(unknown, selectable = true)
            }
            if (showOk && okRows.isNotEmpty()) {
                add(LocEntry.Section("hdr_ok", "已正常（${okRows.size}）", "文件与媒体库行均带坐标"))
                addPhotos(okRows, selectable = false)
            }
        }
    }

    GlassScrollPauseScope(gridState) {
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
            if (repairing) {
                // 重建中禁止返回：行重建中途被打断会留下回收站副本
                Box(Modifier.size(38.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.30f),
                        // 与正常态 GlassIconButton(size=38.dp) 同一字形尺寸（38×0.45），
                        // 否则进「重建中」时返回箭头会肉眼可见地跳一下变大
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
                "找回位置",
                style = TextStyle(fontSize = DesignTokens.TitleSubpage,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = DesignTokens.TitleSubpageTracking,
                    color = MaterialTheme.colorScheme.onBackground),
                modifier = Modifier.weight(1f)
            )
            // 视图切换放顶栏：工具行已经承载「计数 + 已选 + 全选」，再塞一个控件会挤爆
            GlassIconTile(
                size = 38.dp,
                onClick = { listMode = !listMode },
                contentDescription = if (listMode) "切换为网格" else "切换为列表"
            ) {
                ViewModeGlyph(listMode)
            }
        }

        if (!locationGranted) {
            Column(
                Modifier.fillMaxWidth().weight(1f)
                    .padding(horizontal = DesignTokens.ScreenHMargin)
            ) {
                Spacer(Modifier.height(10.dp))
                GlassCard(radius = DesignTokens.CardRadius,
                    contentPadding = PaddingValues(DesignTokens.CardContentPadding)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.LocationOn, null,
                            tint = statusColors.warning,
                            modifier = Modifier.size(20.dp)
                                .opticalCenter(Icons.Filled.LocationOn, 20.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            "未授予「位置」权限，系统会在读取层抹掉照片坐标，无法做位置体检。",
                            style = TextStyle(fontSize = 13.sp, lineHeight = 20.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    GlassOutlineButton("去授权", onGrantLocation)
                }
            }
        } else {
            // ── 地图优先：大地图作为页面主视觉，列表收进下方抽屉──
            if (!scanning && rows.isNotEmpty()) {
                LocationMapCard(
                    rows = rows,
                    mapHeight = 190.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = DesignTokens.ScreenHMargin, vertical = 8.dp)
                        .height(300.dp)
                        .testTag("locationMapHero"),
                    onOpenPoint = { lat, lng, label ->
                        if (!openInMaps(context, lat, lng, label)) {
                            mapError = "本机没有可用的地图应用。\n\n坐标为 " +
                                "%.5f, %.5f".format(lat, lng)
                        }
                    }
                )
            }

            // ── 下方抽屉：状态摘要 + 候选列表 ──
            LocationListSheet(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .testTag("locationListSheet")
            ) {
                Column(Modifier.fillMaxSize()) {
                    Box(
                        Modifier.align(Alignment.CenterHorizontally)
                            .padding(top = 8.dp)
                            .width(36.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.25f))
                    )
                    Row(
                        Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                when {
                                    scanning -> "体检中 ${scanProgress.first}/${scanProgress.second}"
                                    repairing -> "重建中 ${repairProgress.first}/${repairProgress.second}"
                                    scanError != null -> "体检失败"
                                    rows.isEmpty() -> "没有发现本工具产物"
                                    else -> "需修复 ${repairNeeded.size}" +
                                        (if (unknown.isNotEmpty()) " · 待确认 ${unknown.size}" else "") +
                                        (if (noLocation.isNotEmpty()) " · 无位置 ${noLocation.size}" else "") +
                                        // 与下方分组标题「读取失败（N）」同一用词
                                        (if (unreadable.isNotEmpty()) " · 读取失败 ${unreadable.size}" else "") +
                                        " · 已正常 ${okRows.size}"
                                },
                                style = glassSubtitleStyle()
                            )
                            if (selectable.isNotEmpty()) {
                                Text(
                                    "已选 ${selected.size} 张",
                                    style = TextStyle(fontSize = DesignTokens.BodySmall),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (!scanning) {
                            GlassIconTile(
                                size = 36.dp,
                                onClick = { startScan() },
                                contentDescription = "重新扫描"
                            ) {
                                Icon(Icons.Filled.Refresh, null,
                                    modifier = Modifier.size(17.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            // 没有产物时不显示「导出报告」：GlassIconTile 在 onClick=null 时
                            // 外观与可点时完全一样（也不向读屏暴露），点了没有任何反馈，
                            // 读屏用户更是根本看不到这个按钮
                            if (rows.isNotEmpty()) {
                                GlassIconTile(
                                    size = 36.dp,
                                    onClick = { exportReport() },
                                    contentDescription = "导出报告"
                                ) {
                                    Icon(Icons.Filled.Share, null,
                                        modifier = Modifier.size(17.dp),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                    if (!scanning && rows.isNotEmpty()) {
                        // 整行 toggleable 且无涟漪（v3.0.0 涟漪清零的漏网之一）：
                        // 复选框只作显示（onCheckedChange=null），否则整行与复选框各挂一个
                        // 点击区、还各弹一次系统涟漪
                        val reportInteraction = remember { MutableInteractionSource() }
                        Row(
                            Modifier.fillMaxWidth()
                                .toggleable(
                                    value = reportWithCoords,
                                    role = Role.Checkbox,
                                    interactionSource = reportInteraction,
                                    indication = null,
                                    onValueChange = { reportWithCoords = it })
                                .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = reportWithCoords,
                                onCheckedChange = null
                            )
                            Text(
                                "报告包含精确坐标（默认脱敏）",
                                style = TextStyle(fontSize = DesignTokens.BodySmall),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    val contentState = when {
                        scanError != null -> LocationContentState.Error
                        // 边扫边出：扫到可列出的结果就先出结果，还没扫到才停在加载骨架
                        scanning && entries.isEmpty() -> LocationContentState.Loading
                        repairNeeded.isEmpty() && noLocation.isEmpty() && unknown.isEmpty() &&
                            unreadable.isEmpty() -> LocationContentState.Empty
                        else -> LocationContentState.Content
                    }
                    StateCrossfade(
                        targetState = contentState,
                        modifier = Modifier.fillMaxSize().weight(1f),
                        label = "locationContent"
                    ) { current ->
                        when (current) {
                        LocationContentState.Loading -> Box(
                            Modifier.fillMaxSize(), contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                GlassLoadingSkeleton(Modifier.width(180.dp))
                                Spacer(Modifier.height(14.dp))
                                Text(
                                    "正在逐张体检（文件坐标 + 媒体库行坐标），已发现 ${scanProgress.third} 张",
                                    style = TextStyle(fontSize = DesignTokens.BodySmall),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        LocationContentState.Error -> GlassEmptyErrorState(
                            title = "体检扫描失败",
                            description = scanError.orEmpty(),
                            modifier = Modifier.fillMaxSize(),
                            error = true,
                            actionLabel = "重试",
                            onAction = { startScan() }
                        )
                        LocationContentState.Empty -> GlassEmptyErrorState(
                            title = if (okRows.isEmpty()) "没有发现本工具产物"
                            else "全部 ${okRows.size} 张产物的位置都正常",
                            description = if (okRows.isEmpty()) "" else
                                "「需修复」= 相册里不显示位置的照片；判定基于文件坐标" +
                                    (if (outcome?.calibration?.isUsable == true) "与媒体库行坐标"
                                    else "（本机媒体库坐标列读不出，行坐标未能核对）"),
                            modifier = Modifier.fillMaxSize(),
                            actionLabel = if (okRows.isNotEmpty()) {
                                if (showOk) "收起已正常列表" else "查看已正常列表"
                            } else null,
                            onAction = if (okRows.isNotEmpty()) {{ showOk = !showOk }} else null
                        )
                        LocationContentState.Content -> LocContentView(
                            entries = entries,
                            selected = selected,
                            listMode = listMode,
                            gridState = gridState,
                            listState = listState,
                            onToggleRow = { row ->
                                val key = row.uri.toString()
                                selected = if (key in selected) selected - key else selected + key
                            }
                        )
                    }
                    }
                }
            }
        }
        }

        // ── 底部操作：空闲时只保留主修复浮岛，重建中切为进度条 ──
        if (locationGranted) {
            if (repairing) {
                HazeGlassCard(
                    hazeState = hazeState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .fillMaxWidth(),
                    radius = DesignTokens.DockRadius,
                    contentPadding = PaddingValues(DesignTokens.DockPadding)
                ) {
                    val done = repairProgress.first
                    val total = repairProgress.second
                    Text(
                        "已重建 $done/$total" + (repairCurrent?.let { " · $it" } ?: ""),
                        style = TextStyle(fontSize = DesignTokens.BodySmall),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(8.dp))
                    GlassProgressBar(
                        progress = if (total > 0) done.toFloat() / total else 0f,
                        height = 5.dp, active = true
                    )
                }
            } else {
                GlossyButton(
                    text = "修复（${selected.size}）",
                    onClick = { if (selected.isNotEmpty() && !scanning) confirm = true },
                    enabled = selected.isNotEmpty() && !scanning,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .navigationBarsPadding()
                        .padding(16.dp)
                        .width(170.dp)
                        .testTag("locationRepairButton")
                )
            }
        }
    }

    if (confirm) {
        GlassDialog(
            hazeState = hazeState,
            onDismissRequest = { confirm = false },
            title = "修复所选（${selected.size}）",
            confirmLabel = "开始修复",
            onConfirm = {
                confirm = false
                startRebuild()
            },
            dismissLabel = "取消",
            onDismissAction = { confirm = false }
        ) {
            Text(
                "逐张修复让相册显示位置：EXIF 缺失的先把坐标写回文件（照片内容与文件名" +
                    "不变，字节逐字节一致），再重建媒体库记录——旧记录进相册" +
                    "「最近删除 / 第三方删除拦截」（可恢复），收藏状态保留，每张修复后读回验证。\n\n" +
                    "⚠ 修复过的照片「加入相册时间」可能被系统重置为操作当天" +
                    "（平台限制；拍摄时间与相册时间线不受影响）。\n\n" +
                    "存储空间不足时自动暂停。确认开始？"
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
            title = "修复结果",
            confirmLabel = "知道了",
            onConfirm = {
                summary = null
                startScan()
            }
        ) {
            Text(msg + "\n\n可点底部「导出报告」把逐张判定与修复明细回传，便于定位问题。")
        }
    }
    mapError?.let { msg ->
        GlassDialog(
            hazeState = hazeState,
            onDismissRequest = { mapError = null },
            title = "无法打开地图",
            confirmLabel = "知道了",
            onConfirm = { mapError = null }
        ) {
            Text(msg)
        }
    }
    exportError?.let { msg ->
        GlassDialog(
            hazeState = hazeState,
            onDismissRequest = { exportError = null },
            title = "导出失败",
            confirmLabel = "知道了",
            onConfirm = { exportError = null }
        ) {
            Text(msg)
        }
    }
    }
}

/** 分类角标的底/字配对（bg 必须配 onXxx 级别的文字色，防止深色下亮底白字不可读） */
private data class BadgeSpec(val text: String, val bg: Color, val fg: Color)

/** 角标映射的唯一实现：网格格子与列表行必须说同一句话、用同一对颜色 */
@Composable
private fun badgeSpecFor(classification: LocationHealth.Classification): BadgeSpec =
    when (classification) {
        LocationHealth.Classification.REPAIR_NEEDED ->
            BadgeSpec("需修复", statusColors.warning, statusColors.onWarning)
        LocationHealth.Classification.UNKNOWN ->
            BadgeSpec("待确认", Color.Black.copy(alpha = 0.55f), Color.White)
        LocationHealth.Classification.NO_LOCATION ->
            BadgeSpec("无位置", Color.Black.copy(alpha = 0.55f), Color.White)
        LocationHealth.Classification.UNREADABLE ->
            BadgeSpec("读失败", MaterialTheme.colorScheme.error,
                MaterialTheme.colorScheme.onError)
        LocationHealth.Classification.OK ->
            BadgeSpec("", Color.Transparent, Color.Transparent)
    }

/**
 * 体检网格格子（选择器 GridCell 同款语言）：选中 0.86 中心缩放 + 12→16dp 圆角动画 +
 * 右上角弹簧勾选徽章 + 左下角实况点 + 右下角分类角标（与「已添加/已转」同槽位）。
 * 不可修复的格子（无位置/读取失败/已正常）不响应点击、不显示勾选圈，角标即状态。
 */
@Composable
private fun RecoveryGridCell(
    row: LocationDisplayRepair.HealthRow,
    selected: Boolean,
    onToggle: () -> Unit
) {
    val resolver = LocalContext.current.contentResolver
    val selectable = row.classification == LocationHealth.Classification.REPAIR_NEEDED ||
        row.classification == LocationHealth.Classification.UNKNOWN
    val transition = updateTransition(selected, label = "recoveryCell")

    // 选中时以几何中心为定点缩小（选择器同款动效，未退化）；减少动效时直切
    val reduceMotion = LocalReduceMotion.current
    val scale by transition.animateFloat(
        label = "scale",
        transitionSpec = {
            if (reduceMotion) snap()
            else spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.01f)
        }
    ) {
        if (it) DesignTokens.CellScaleSelected else 1f
    }
    val cornerFraction by transition.animateFloat(
        label = "cornerF",
        transitionSpec = {
            if (reduceMotion) snap()
            else spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = 0.01f)
        }
    ) { if (it) 1f else 0f }
    val cornerRadius = lerp(DesignTokens.CellRadius, DesignTokens.CellRadiusSelected, cornerFraction)

    val badgeBg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = tween(200), label = "badgeBg"
    )
    val badgeScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.85f,
        animationSpec = if (reduceMotion) snap() else MotionTokens.BadgePop,
        label = "badgeScale"
    )

    Box(
        Modifier
            .aspectRatio(1f)
            .clip(continuousShape(DesignTokens.CellRadius))
            .clickableNoRipple(enabled = selectable, onClick = onToggle)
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
                    width = if (selected) DesignTokens.CellBorderSelected else 0.dp,
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer
                    else Color.Transparent,
                    shape = continuousShape(cornerRadius)
                )
        ) {
            MediaThumbnail(row.uri, resolver, Modifier.fillMaxSize())
        }

        // 实况标记（左下角小圆点）：这些都是单文件实况（选择器同款）
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(6.dp)
                .size(8.dp)
                .background(Color.White.copy(alpha = 0.9f), CircleShape)
        )

        // 分类角标（右下角，「已添加/已转」同槽位同规格）：
        // 需修复=琥珀（与主界面丢位置警告同语义色）；无位置/待确认=中性黑；
        // 读取失败=error；已正常=不显示（干净格子）。
        // 文字用各自的 onXxx 配对色：深色下 warning/error 都是亮色底，白字对比不达标
        val badge = badgeSpecFor(row.classification)
        if (badge.text.isNotEmpty()) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .clip(continuousShape(DesignTokens.CornerBadgeRadius))
                    .background(badge.bg.copy(alpha = 0.88f))
                    .padding(
                        horizontal = DesignTokens.CornerBadgeHPadding,
                        vertical = DesignTokens.CornerBadgeVPadding)
            ) {
                Text(
                    badge.text,
                    fontSize = DesignTokens.CornerBadgeFontSize,
                    lineHeight = DesignTokens.CornerBadgeLineHeight,
                    color = badge.fg
                )
            }
        }

        // 勾选徽章（右上角）：选中 primary 圆底 + 白勾，未选中空心圈（弹簧弹入）
        if (selectable) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(DesignTokens.CheckBadgeSize)
                    .graphicsLayer {
                        scaleX = badgeScale
                        scaleY = badgeScale
                        transformOrigin = TransformOrigin(0.5f, 0.5f)
                    }
                    .background(badgeBg, CircleShape)
                    .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (selected) {
                    // 深色主题 primary 是浅薰衣草：白勾只有 ~1.5:1，必须用 onPrimary
                    val checkTint = if (MaterialTheme.colorScheme.primary.luminance() > 0.42f)
                        MaterialTheme.colorScheme.onPrimary else Color.White
                    Icon(
                        Icons.Filled.Check, contentDescription = null,
                        tint = checkTint,
                        modifier = Modifier.size(14.dp)
                            .opticalCenter(Icons.Filled.Check, 14.dp)
                    )
                }
            }
        }
    }
}

// ────────────────────────────── 候选列表 + 位置地图 ──────────────────────────────

/** 网格 / 列表两种视图共用的条目：分组头与照片交错，顺序只在这里定一次 */
private sealed interface LocEntry {
    val key: String

    data class Section(
        override val key: String,
        val title: String,
        val subtitle: String,
        val group: List<LocationDisplayRepair.HealthRow> = emptyList(),
        val expandLabel: String? = null,
        val onToggleSection: (() -> Unit)? = null,
        val onToggleGroup: ((Boolean) -> Unit)? = null
    ) : LocEntry

    data class Photo(
        override val key: String,
        val row: LocationDisplayRepair.HealthRow,
        val selectable: Boolean
    ) : LocEntry
}

@Composable
private fun LocContentView(
    entries: List<LocEntry>,
    selected: Set<String>,
    listMode: Boolean,
    gridState: LazyGridState,
    listState: LazyListState,
    onToggleRow: (LocationDisplayRepair.HealthRow) -> Unit
) {
    if (listMode) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            // 底部留出整块 Dock 的高度：产物缩略图很鲜艳，从半透明 Dock 底下滚过会糊成
            // 一片彩色，按钮上的字也跟着花掉
            contentPadding = PaddingValues(
                start = 12.dp, end = 12.dp, top = 4.dp, bottom = 220.dp)
        ) {
            entries.forEachIndexed { index, entry ->
                when (entry) {
                    is LocEntry.Section -> item(key = entry.key) {
                        LocSectionHeader(entry, selected)
                    }
                    is LocEntry.Photo -> item(key = "row_" + entry.key) {
                        LocListRow(
                            row = entry.row,
                            checked = entry.key in selected,
                            selectable = entry.selectable,
                            showDivider = entries.getOrNull(index + 1) is LocEntry.Photo,
                            onToggle = { onToggleRow(entry.row) }
                        )
                    }
                }
            }
        }
    } else {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(DesignTokens.GridColumns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 12.dp, end = 12.dp, top = 4.dp, bottom = 184.dp),
            horizontalArrangement = Arrangement.spacedBy(DesignTokens.GridSpacing),
            verticalArrangement = Arrangement.spacedBy(DesignTokens.GridSpacing)
        ) {
            entries.forEach { entry ->
                when (entry) {
                    is LocEntry.Section -> item(
                        key = entry.key,
                        span = { GridItemSpan(DesignTokens.GridColumns) }
                    ) {
                        LocSectionHeader(entry, selected)
                    }
                    is LocEntry.Photo -> item(key = "cell_" + entry.key) {
                        RecoveryGridCell(
                            row = entry.row,
                            selected = entry.key in selected,
                            onToggle = { onToggleRow(entry.row) }
                        )
                    }
                }
            }
        }
    }
}

/** 分组头：主标题（可点开合）+ 副文本 + 可选组全选圈 */
@Composable
private fun LocSectionHeader(entry: LocEntry.Section, selected: Set<String>) {
    Row(
        // 标题左缘 = 卡片 16 + 12 = 28dp，与它下面的网格内容左缘同线
        // （此前 8.dp → 24dp，与网格 28dp、列表 32dp 三条竖线并存）
        Modifier.fillMaxWidth().padding(
            start = 12.dp, top = DesignTokens.SectionTop, bottom = DesignTokens.SectionBottom),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    entry.title,
                    fontSize = DesignTokens.SectionTitle,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .then(
                            if (entry.onToggleSection != null) {
                                Modifier
                                    .clip(continuousShape(8.dp))
                                    // 与 v2.9.1-test8「热区全面对齐 48dp」同一标准：这处标题
                                    // 此前只有文字大小的热区，也还在弹系统涟漪
                                    //（v3.0.0 涟漪清零的漏网）
                                    .minimumInteractiveComponentSize()
                                    .clickableNoRipple(onClick = { entry.onToggleSection.invoke() })
                                    .padding(vertical = 4.dp)
                            } else Modifier
                        )
                        .semantics {
                            heading()
                            if (entry.onToggleSection != null) role = Role.Button
                        }
                )
                if (entry.expandLabel != null) {
                    Text(
                        " · ${entry.expandLabel}",
                        fontSize = DesignTokens.SectionSub,
                        // 动作预算：展开提示是辅助信息，不与页面主动作抢 primary
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Text(
                entry.subtitle,
                fontSize = DesignTokens.SectionSub,
                lineHeight = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (entry.group.isNotEmpty()) {
            val keys = entry.group.map { it.uri.toString() }.toSet()
            val all = keys.all { it in selected }
            val some = keys.any { it in selected }
            CircleTriCheckbox(
                state = when {
                    all -> ToggleableState.On
                    some -> ToggleableState.Indeterminate
                    else -> ToggleableState.Off
                },
                // 左移 1dp：26dp 视觉圆在 48dp 触摸盒内居中，
                // 不补这 1dp 它的右缘比网格内容右缘差 1dp（选择器页用 offset(x=5.dp) 对齐）
                modifier = Modifier.offset(x = (-1).dp),
                onClick = { entry.onToggleGroup?.invoke(!all) },
                contentDescription = "全选${entry.title}"
            )
        }
    }
}

/** 列表行：网格看「是哪张」，列表看「为什么 / 坐标是多少」 */
@Composable
private fun LocListRow(
    row: LocationDisplayRepair.HealthRow,
    checked: Boolean,
    selectable: Boolean,
    showDivider: Boolean,
    onToggle: () -> Unit
) {
    val resolver = LocalContext.current.contentResolver
    val badge = badgeSpecFor(row.classification)
    val coords = row.probe.best
    val source = when {
        row.probe.exif != null -> "EXIF"
        row.probe.xmp != null -> "XMP"
        else -> "视频段"
    }
    val meta = when {
        row.probe.unreadable -> "文件读取失败"
        coords != null -> String.format(Locale.US, "%.5f, %.5f · %s", coords.first, coords.second, source)
        else -> "源文件未记录坐标"
    }
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (selectable) Modifier.toggleable(
                    value = checked, role = Role.Checkbox, onValueChange = { onToggle() })
                else Modifier
            )
            .padding(horizontal = 0.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(42.dp).clip(continuousShape(11.dp))) {
            MediaThumbnail(row.uri, resolver, Modifier.fillMaxSize())
        }
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                row.name,
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                meta,
                style = TextStyle(fontSize = DesignTokens.BodySmall),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
        if (badge.text.isNotEmpty()) {
            Box(
                Modifier
                    .clip(continuousShape(DesignTokens.CornerBadgeRadius))
                    .background(badge.bg.copy(alpha = 0.88f))
                    .padding(
                        horizontal = DesignTokens.CornerBadgeHPadding,
                        vertical = DesignTokens.CornerBadgeVPadding)
            ) {
                Text(
                    badge.text,
                    fontSize = DesignTokens.CornerBadgeFontSize,
                    lineHeight = DesignTokens.CornerBadgeLineHeight,
                    color = badge.fg
                )
            }
        }
        if (selectable) {
            Spacer(Modifier.width(8.dp))
            CircleTriCheckbox(
                state = if (checked) ToggleableState.On else ToggleableState.Off,
                onClick = null
            )
        }
    }
    if (showDivider) GlassDivider(startInset = 52.dp)
}

private data class GeoPoint(val lat: Double, val lon: Double)
private data class MapCluster(
    val lat: Double, val lon: Double, val count: Int, val fx: Float, val fy: Float
)
private data class PinLayout(val clusters: List<MapCluster>, val metersPerBar: Double)

/**
 * 把坐标投影到画布里：等距圆柱投影（经度乘 cos(纬度) 校正横纵比例），
 * 自动取景到最大跨度，再按屏幕 26dp 网格吸附聚类。
 * 没有底图（不联网是产品承诺），所以只交代「几张、相距多远」，点图钉交给系统地图。
 */
private fun layoutPins(
    points: List<GeoPoint>, w: Float, h: Float, pad: Float, bottomPad: Float,
    cell: Float, barPx: Float
): PinLayout {
    val lat0 = points.map { it.lat }.average()
    val cosLat = cos(Math.toRadians(lat0)).coerceAtLeast(0.05)
    val xs = points.map { it.lon * cosLat }
    val ys = points.map { it.lat }
    var minX = xs.min()
    var maxX = xs.max()
    var minY = ys.min()
    var maxY = ys.max()
    // 最小跨度 ≈ 120m：同一地点的多张照片不该被放大成「一屏一个点」而失去尺度感
    val minSpanX = 120.0 / (111320.0 * cosLat)
    val minSpanY = 120.0 / 110540.0
    if (maxX - minX < minSpanX) {
        val c = (minX + maxX) / 2
        minX = c - minSpanX / 2
        maxX = c + minSpanX / 2
    }
    if (maxY - minY < minSpanY) {
        val c = (minY + maxY) / 2
        minY = c - minSpanY / 2
        maxY = c + minSpanY / 2
    }
    // 底部预留比例尺/说明带：图钉永远不落在文字上（手机上两者一挤就糊成一片）
    val availW = (w - 2 * pad).coerceAtLeast(1f)
    val availH = (h - 2 * pad - bottomPad).coerceAtLeast(1f)
    val scale = min(availW / (maxX - minX).toFloat(), availH / (maxY - minY).toFloat())
    val cx = (minX + maxX) / 2
    val cy = (minY + maxY) / 2
    val yCenter = pad + availH / 2f
    val px = FloatArray(points.size)
    val py = FloatArray(points.size)
    for (i in points.indices) {
        px[i] = ((xs[i] - cx) * scale).toFloat() + w / 2
        py[i] = ((cy - ys[i]) * scale).toFloat() + yCenter
    }
    // 邻域聚类（不是网格吸附）：相距不到一个 26dp 格的点必须合成一颗图钉，
    // 否则同一地点的两三张会画成一团互相盖住的圆点，既看不出数量也点不准
    val groupOf = clusterByNeighborhood(px, py, cell)
    // 成员顺序 = 扫描顺序（与旧实现逐项一致 → 平均值逐位相同，图钉位置不变）
    val members = List(if (groupOf.isEmpty()) 0 else groupOf.max() + 1) { ArrayList<Int>() }
    for (i in groupOf.indices) members[groupOf[i]].add(i)
    val clusters = members.map { g ->
        MapCluster(
            lat = g.map { points[it].lat }.average(),
            lon = g.map { points[it].lon }.average(),
            count = g.size,
            fx = (g.map { px[it] }.average().toFloat() / w).coerceIn(0f, 1f),
            fy = (g.map { py[it] }.average().toFloat() / h).coerceIn(0f, 1f)
        )
    }
    val metersPerPx = 111320.0 * cosLat / scale
    return PinLayout(clusters, metersPerPx * barPx)
}

/** 空间桶：落在同一格里的点下标 + 桶内最小分组号（当搜索下界用） */
private class PinBucket {
    val points = ArrayList<Int>()
    var minGroup: Int = Int.MAX_VALUE
}

private fun pinBucketKey(bx: Int, by: Int): Long =
    (bx.toLong() shl 32) or (by.toLong() and 0xFFFFFFFFL)

/**
 * 邻域聚类（投影后的画布坐标）：每个点归入「已有成员与它相距 < cell 的最早分组」，
 * 都不沾边就自成一簇。返回每个点的分组号（分组号按创建顺序）。
 *
 * 与「逐点扫全部分组」的朴素实现**逐项等价**——同样的点序、同样的分组、同样的成员顺序，
 * 差别只在候选范围：桶边长 = cell，相距 < cell 的两点必落在相邻 3×3 桶内，
 * 所以只需看邻桶；本桶先扫（最容易命中，拿到上界后其余点多数不必量距离），
 * 邻桶里的最小分组号当下界，命中下界即收工。散开时朴素实现要逐点扫全部分组（O(n²)），
 * 这里只碰相邻桶——扫完那一刻不再卡顿。
 */
internal fun clusterByNeighborhood(xs: FloatArray, ys: FloatArray, cell: Float): IntArray {
    val n = xs.size
    val groupOf = IntArray(n) { -1 }
    if (n == 0) return groupOf
    val buckets = HashMap<Long, PinBucket>()
    val near = arrayOfNulls<PinBucket>(9)
    var groupCount = 0
    for (i in 0 until n) {
        val x = xs[i]
        val y = ys[i]
        val bx = floor(x / cell).toInt()
        val by = floor(y / cell).toInt()
        // 邻桶（本桶排第一：最容易命中，先拿到上界）+ 邻桶内的最小分组号：答案不可能比它更小
        var nearCount = 0
        var lowerBound = Int.MAX_VALUE
        buckets[pinBucketKey(bx, by)]?.let { b ->
            near[nearCount++] = b
            lowerBound = b.minGroup
        }
        for (dx in -1..1) for (dy in -1..1) {
            if (dx == 0 && dy == 0) continue
            val b = buckets[pinBucketKey(bx + dx, by + dy)] ?: continue
            near[nearCount++] = b
            if (b.minGroup < lowerBound) lowerBound = b.minGroup
        }
        var best = Int.MAX_VALUE
        for (k in 0 until nearCount) {
            val b = near[k]!!
            for (j in b.points) {
                val g = groupOf[j]
                // 分组号不比当前最优小的不必量距离：它改不了结果
                if (g < best && hypot(xs[j] - x, ys[j] - y) < cell) {
                    best = g
                    if (best == lowerBound) break // 已达下界，邻域不必再扫
                }
            }
            if (best == lowerBound) break
        }
        val g = if (best == Int.MAX_VALUE) groupCount++ else best
        groupOf[i] = g
        val b = buckets.getOrPut(pinBucketKey(bx, by)) { PinBucket() }
        b.points.add(i)
        if (g < b.minGroup) b.minGroup = g
    }
    return groupOf
}

private fun formatDistance(meters: Double): String =
    if (meters >= 1000.0) "约 %.1f km".format(Locale.US, meters / 1000.0)
    else "约 %d m".format(Locale.US, meters.roundToInt())

private fun openInMaps(context: android.content.Context, lat: Double, lng: Double, label: String): Boolean =
    try {
        val uri = Uri.parse("geo:$lat,$lng?q=" + Uri.encode("$lat,$lng($label)"))
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: Exception) {
        false
    }

/** 视图切换图标：共享实现 [ViewModeGlyph]（与修复时间页同一份）。 */

/** 下方列表抽屉：顶部圆角、内容面更实，地图与列表形成明确层级。 */
@Composable
private fun LocationListSheet(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val dark = isDarkGlass()
    val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val base = if (dark) MaterialTheme.colorScheme.surfaceContainerHigh else Color.White
    Box(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(
                        base.copy(alpha = if (dark) 0.86f else 0.90f),
                        base.copy(alpha = if (dark) 0.74f else 0.78f)
                    )
                )
            )
            .border(
                1.dp,
                Brush.verticalGradient(
                    listOf(
                        Color.White.copy(alpha = if (dark) 0.22f else 0.85f),
                        Color.White.copy(alpha = if (dark) 0.05f else 0.30f)
                    )
                ),
                shape
            )
    ) {
        content()
    }
}

/** 位置分布卡：标题行 + 投影画布（图钉可点，交给系统地图）+ 比例尺与离线说明 */
@Composable
private fun LocationMapCard(
    rows: List<LocationDisplayRepair.HealthRow>,
    onOpenPoint: (Double, Double, String) -> Unit,
    modifier: Modifier = Modifier,
    mapHeight: Dp = 132.dp
) {
    val points = remember(rows) {
        rows.mapNotNull { r -> r.probe.best?.let { GeoPoint(it.first, it.second) } }
    }
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = if (primary.luminance() > 0.42f) MaterialTheme.colorScheme.onPrimary
    else Color.White
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val interaction = remember { MutableInteractionSource() }
    GlassCard(
        radius = DesignTokens.CardRadius,
        contentPadding = PaddingValues(DesignTokens.CardContentPadding),
        modifier = modifier
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "位置分布",
                    style = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    if (points.isEmpty()) "暂无可读坐标" else "${points.size} / ${rows.size} 张可定位",
                    fontSize = DesignTokens.SectionSub,
                    color = muted
                )
            }
            if (points.isNotEmpty()) {
                Text(
                    "在地图中打开",
                    fontSize = 13.sp,
                    color = primary,
                    modifier = Modifier
                        .clip(continuousShape(8.dp))
                        .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                            onOpenPoint(
                                points.map { it.lat }.average(),
                                points.map { it.lon }.average(),
                                "照片位置"
                            )
                        }
                        .padding(vertical = 8.dp)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (points.isEmpty()) {
            Text(
                "源照片拍摄时没有记录坐标，无法定位到地图上。",
                fontSize = DesignTokens.SectionSub,
                color = muted
            )
        } else {
            val density = LocalDensity.current
            val barWidth = 44.dp
            BoxWithConstraints(
                Modifier
                    .fillMaxWidth()
                    .height(mapHeight)
                    .clip(continuousShape(16.dp))
                    .background(
                        Brush.linearGradient(listOf(
                            primary.copy(alpha = 0.07f),
                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.05f)
                        ))
                    )
            ) {
                val wPx = constraints.maxWidth.toFloat()
                val hPx = constraints.maxHeight.toFloat()
                val padPx = with(density) { 18.dp.toPx() }
                val cellPx = with(density) { 26.dp.toPx() }
                val barPx = with(density) { barWidth.toPx() }
                val bottomPadPx = with(density) { 26.dp.toPx() }
                val layout = remember(points, wPx, hPx) {
                    layoutPins(points, wPx, hPx, padPx, bottomPadPx, cellPx, barPx)
                }
                val gridColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)
                Canvas(Modifier.fillMaxSize()) {
                    val step = cellPx * 1.25f
                    var x = step
                    while (x < size.width) {
                        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), 1f)
                        x += step
                    }
                    var y = step
                    while (y < size.height) {
                        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), 1f)
                        y += step
                    }
                }
                layout.clusters.forEach { c ->
                    val dot = if (c.count > 1) 22.dp else 16.dp
                    // 视觉点只有 16/22dp，触控热区按无障碍下限扩到 48dp 透明代理（居中）。
                    // 聚类保证图钉间距 ≥26dp，代理圆只会在两枚图钉之间的空隙交叠——
                    // 交叠区点哪枚都开得出一张有效地图，不会误触到无关区域
                    Box(
                        Modifier
                            .offset(
                                x = maxWidth * c.fx - DesignTokens.InteractiveMinHeight / 2,
                                y = maxHeight * c.fy - DesignTokens.InteractiveMinHeight / 2
                            )
                            .size(DesignTokens.InteractiveMinHeight)
                            .clip(CircleShape)
                            // 48dp 透明代理上会画出一整圈系统涟漪，与全应用「无涟漪 + 按压
                            // 反馈」的玻璃语言不一致（v3.0.0 涟漪清零的漏网）
                            .clickableNoRipple(onClick = {
                                onOpenPoint(
                                    c.lat, c.lon,
                                    if (c.count > 1) "${c.count} 张照片" else "照片位置"
                                )
                            })
                            .semantics {
                                role = Role.Button
                                contentDescription = if (c.count > 1)
                                    "${c.count} 张照片，点按在地图中查看"
                                else "照片位置，点按在地图中查看"
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            Modifier
                                .size(dot)
                                .clip(CircleShape)
                                .background(primary)
                                .border(2.dp, Color.White.copy(alpha = 0.9f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (c.count > 1) {
                                Text(
                                    "${c.count}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = onPrimary
                                )
                            }
                        }
                    }
                }
                Row(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 12.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .width(barWidth)
                            .height(2.dp)
                            .background(muted.copy(alpha = 0.55f))
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(formatDistance(layout.metersPerBar), fontSize = 12.sp, color = muted)
                }
                Text(
                    if (LocalDensity.current.fontScale >= 1.3f) "离线示意" else "离线示意 · 点图钉看地图",
                    fontSize = 12.sp,
                    color = muted.copy(alpha = 0.85f),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 12.dp, bottom = 10.dp)
                )
            }
        }
    }
}
