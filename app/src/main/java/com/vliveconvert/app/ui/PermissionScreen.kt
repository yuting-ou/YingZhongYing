package com.vliveconvert.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vliveconvert.app.R
import com.vliveconvert.app.ui.theme.DesignTokens
import com.vliveconvert.app.ui.theme.statusColors
import dev.chrisbanes.haze.HazeState

/** 权限引导界面（未授予媒体权限时显示）。 */
@Composable
fun PermissionScreen(
    onRequest: () -> Unit,
    statusText: String,
    /** 应用内品牌名（统一取自 R.string.app_display_name） */
    appName: String,
    hazeState: HazeState = rememberGlassHazeState()
) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .glassWallpaper()
            .glassBackdropSource(hazeState)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        val viewportHeight = maxHeight
        val appear = remember { Animatable(0f) }
        val reduceMotion = LocalReduceMotion.current
        LaunchedEffect(Unit) {
            if (reduceMotion) appear.snapTo(1f)
            else appear.animateTo(1f, tween(620, easing = EaseOutStrong))
        }
        fun reveal(i: Int): Float =
            ((appear.value - i * 0.14f) / 0.34f).coerceIn(0f, 1f)

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState())
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = viewportHeight)
                    .testTag("permissionPageContent")
                    .padding(horizontal = DesignTokens.ScreenHMargin, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center
            ) {
                Text(
                    appName,
                    style = TextStyle(
                        fontSize = DesignTokens.AppTitle,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = DesignTokens.AppTitleTracking,
                        color = MaterialTheme.colorScheme.onBackground
                    ),
                    modifier = Modifier.graphicsLayer {
                        val p = reveal(0)
                        alpha = p
                        translationY = (1f - p) * 28f
                    }
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    stringResource(R.string.app_tagline),
                    style = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant),
                    modifier = Modifier.graphicsLayer {
                        val p = reveal(1)
                        alpha = p
                        translationY = (1f - p) * 24f
                    }
                )
                Spacer(Modifier.height(24.dp))

                PermissionSection(
                    title = "必需权限",
                    subtitle = "缺少后无法开始",
                    tag = "permissionRequiredGroup",
                    reveal = reveal(2)
                ) {
                    PermissionRow(
                        kind = PermissionKind.Photo,
                        title = "照片权限",
                        impact = "没有它，无法扫描相册中的实况照片。",
                        badge = "必需",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    GlassDivider()
                    PermissionRow(
                        kind = PermissionKind.Video,
                        title = "视频权限",
                        impact = "没有它，找不到伴生 MP4，无法完成转换。",
                        badge = "必需",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(Modifier.height(16.dp))
                PermissionSection(
                    title = "建议权限",
                    subtitle = "缺少会影响体验",
                    tag = "permissionSuggestedGroup",
                    reveal = reveal(3)
                ) {
                    PermissionRow(
                        kind = PermissionKind.Location,
                        title = "位置权限",
                        impact = "没有它，转换后的照片会丢失 GPS 地点。",
                        badge = "建议",
                        tint = statusColors.warning
                    )
                    GlassDivider()
                    PermissionRow(
                        kind = PermissionKind.Notification,
                        title = "通知权限",
                        impact = "没有它，仍可转换，但不会显示完成通知。",
                        badge = "建议",
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }

                Spacer(Modifier.height(16.dp))
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("permissionPrivacyNote")
                        .graphicsLayer {
                            val p = reveal(4)
                            alpha = p
                            translationY = (1f - p) * 24f
                        },
                    radius = DesignTokens.CardRadius,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassIconTile(size = 34.dp, tint = statusColors.success) {
                            Icon(
                                Icons.Filled.Info,
                                contentDescription = null,
                                tint = statusColors.success,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp)) {
                            Text(
                                "全程本地处理",
                                style = TextStyle(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusColors.success
                                )
                            )
                            Text(
                                "字节级无损，不重编码，不上传任何数据。",
                                style = TextStyle(
                                    fontSize = 12.sp,
                                    lineHeight = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }

                if (statusText.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        statusText,
                        style = TextStyle(fontSize = 12.sp, color = MaterialTheme.colorScheme.error),
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(20.dp))
                GlossyButton(
                    text = "授予权限",
                    onClick = onRequest,
                    modifier = Modifier
                        .testTag("permissionRequestButton")
                        .graphicsLayer {
                            val p = reveal(5)
                            alpha = p
                            translationY = (1f - p) * 28f
                        }
                )
            }
        }
    }
}

@Composable
private fun PermissionSection(
    title: String,
    subtitle: String,
    tag: String,
    reveal: Float,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        Modifier
            .fillMaxWidth()
            .testTag(tag)
            .graphicsLayer {
                alpha = reveal
                translationY = (1f - reveal) * 28f
            },
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            )
            Spacer(Modifier.weight(1f))
            Text(
                subtitle,
                style = TextStyle(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
        }
        GlassCard(
            modifier = Modifier.fillMaxWidth(),
            radius = DesignTokens.CardRadius,
            contentPadding = PaddingValues(DesignTokens.CardContentPadding)
        ) {
            content()
        }
    }
}

private enum class PermissionKind { Photo, Video, Location, Notification }

@Composable
private fun PermissionRow(
    kind: PermissionKind,
    title: String,
    impact: String,
    badge: String,
    tint: Color
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        GlassIconTile(size = 38.dp, tint = tint, cornerFraction = 0.5f) {
            PermissionGlyph(kind, tint)
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(3.dp)) {
            Text(
                title,
                style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            )
            Text(
                impact,
                style = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f))
                .border(1.dp, tint.copy(alpha = 0.28f), CircleShape)
                .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Text(
                badge,
                style = TextStyle(fontSize = DesignTokens.BodySmall, fontWeight = FontWeight.Medium, color = tint),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun PermissionGlyph(kind: PermissionKind, tint: Color) {
    Canvas(Modifier.size(18.dp)) {
        val stroke = 1.7.dp.toPx()
        when (kind) {
            PermissionKind.Photo -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(2.dp.toPx(), 3.dp.toPx()),
                    size = Size(size.width - 4.dp.toPx(), size.height - 6.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    style = Stroke(stroke)
                )
                drawCircle(tint, radius = 1.4.dp.toPx(), center = Offset(size.width * 0.68f, size.height * 0.34f))
                drawLine(tint, Offset(3.dp.toPx(), size.height * 0.76f), Offset(size.width * 0.43f, size.height * 0.50f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(tint, Offset(size.width * 0.43f, size.height * 0.50f), Offset(size.width * 0.62f, size.height * 0.70f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(tint, Offset(size.width * 0.62f, size.height * 0.70f), Offset(size.width * 0.78f, size.height * 0.56f), strokeWidth = stroke, cap = StrokeCap.Round)
            }
            PermissionKind.Video -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(2.dp.toPx(), 4.dp.toPx()),
                    size = Size(size.width - 4.dp.toPx(), size.height - 8.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    style = Stroke(stroke)
                )
                val top = Offset(size.width * 0.44f, size.height * 0.34f)
                val right = Offset(size.width * 0.70f, size.height * 0.50f)
                val bottom = Offset(size.width * 0.44f, size.height * 0.66f)
                drawLine(tint, top, right, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(tint, right, bottom, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(tint, bottom, top, strokeWidth = stroke, cap = StrokeCap.Round)
            }
            PermissionKind.Location -> {
                drawCircle(tint, radius = 3.2.dp.toPx(), center = Offset(size.width * 0.5f, size.height * 0.36f), style = Stroke(stroke))
                drawLine(tint, Offset(size.width * 0.27f, size.height * 0.48f), Offset(size.width * 0.5f, size.height * 0.84f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(tint, Offset(size.width * 0.73f, size.height * 0.48f), Offset(size.width * 0.5f, size.height * 0.84f), strokeWidth = stroke, cap = StrokeCap.Round)
            }
            PermissionKind.Notification -> {
                drawRoundRect(
                    color = tint,
                    topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                    size = Size(size.width - 6.dp.toPx(), size.height - 6.dp.toPx()),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                    style = Stroke(stroke)
                )
                drawLine(tint, Offset(size.width * 0.5f, size.height * 0.18f), Offset(size.width * 0.5f, size.height * 0.46f), strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(tint, Offset(size.width * 0.34f, size.height * 0.46f), Offset(size.width * 0.66f, size.height * 0.46f), strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
    }
}
