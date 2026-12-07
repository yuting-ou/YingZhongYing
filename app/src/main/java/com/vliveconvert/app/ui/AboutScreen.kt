package com.vliveconvert.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vliveconvert.app.R
import dev.chrisbanes.haze.HazeState
import com.vliveconvert.app.ui.theme.DesignTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val SOURCE_URL = "https://github.com/yuting-ou/VivoLivePhoto"
private const val ORIGINAL_SOURCE_URL = "https://github.com/brovast/VLiveConvert"
private const val HAZE_URL = "https://github.com/chrisbanes/haze"
private const val BACKDROP_URL = "https://github.com/Kyant0/AndroidLiquidGlass"
private const val COMPOSE_URL = "https://developer.android.com/jetpack/androidx/releases/compose"

/** 关于 / 开源许可：默认简洁，完整 GPL 与第三方许可按需展开。 */
@Composable
fun AboutScreen(
    appName: String,
    versionName: String,
    onBack: () -> Unit,
    onCheckUpdates: () -> Unit = {},
    /** 外链打开失败（无浏览器/系统拒绝）的反馈通道；缺省静默（测试路径） */
    onUrlError: ((String) -> Unit)? = null,
    hazeState: HazeState = rememberGlassHazeState()
) {
    val resources = LocalResources.current
    val licenseText by produceState<String?>(initialValue = null, resources) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                resources.openRawResource(R.raw.license_gpl3)
                    .bufferedReader().use { it.readText() }
            }.getOrDefault("（许可证文本读取失败，请访问 https://www.gnu.org/licenses/gpl-3.0.txt）")
        }
    }
    val apacheText by produceState<String?>(initialValue = null, resources) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                resources.openRawResource(R.raw.license_apache2)
                    .bufferedReader().use { it.readText() }
            }.getOrDefault("（许可证文本读取失败，请访问 https://www.apache.org/licenses/LICENSE-2.0）")
        }
    }
    val context = LocalContext.current
    fun openUrl(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            // 显式反馈：用户点了链接却「没反应」时，必须能区分「没浏览器」与「链接无效」
            onUrlError?.invoke(url)
        }
    }
    var licenseExpanded by remember { mutableStateOf(false) }
    var thirdPartyExpanded by remember { mutableStateOf(false) }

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
                .padding(
                    start = DesignTokens.ScreenHMargin,
                    end = DesignTokens.ScreenHMargin,
                    top = DesignTokens.TitleTop,
                    bottom = DesignTokens.TitleBottom
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "返回",
                onClick = onBack,
                size = 38.dp
            )
            Spacer(Modifier.size(12.dp))
            Text(
                "关于与开源许可",
                style = TextStyle(
                    fontSize = DesignTokens.TitleSubpage,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = DesignTokens.TitleSubpageTracking,
                    color = MaterialTheme.colorScheme.onBackground
                )
            )
        }

        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = DesignTokens.ScreenHMargin)
                .navigationBarsPadding()
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .testTag("aboutBrandHeader")
                    .padding(top = 12.dp, bottom = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(R.drawable.splash_icon),
                    contentDescription = "应用图标",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    appName,
                    style = TextStyle(
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "v$versionName",
                    style = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    "一张照片，封存一段影像。",
                    style = TextStyle(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "vivo 双文件实况无损合并工具",
                    style = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                )
            }

            Row(
                Modifier.fillMaxWidth().testTag("aboutActions"),
                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
            ) {
                GlassOutlineButton(
                    text = "查看源码",
                    onClick = { openUrl(SOURCE_URL) },
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f).testTag("aboutSourceButton")
                )
                GlossyButton(
                    text = "检查更新",
                    onClick = onCheckUpdates,
                    modifier = Modifier.weight(1f).testTag("aboutUpdateButton")
                )
            }

            Spacer(Modifier.height(20.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth().testTag("aboutLicenseCard"),
                radius = DesignTokens.CardRadius,
                contentPadding = PaddingValues(DesignTokens.CardContentPadding)
            ) {
                DisclosureHeader(
                    title = "开源许可",
                    subtitle = "基于 GPL-3.0 分发，源码公开。",
                    expanded = licenseExpanded,
                    onToggle = { licenseExpanded = !licenseExpanded }
                )
                if (licenseExpanded) {
                    Spacer(Modifier.height(12.dp))
                    GlassDivider()
                    Spacer(Modifier.height(12.dp))
                    Column(
                        Modifier.fillMaxWidth().testTag("aboutLicenseExpanded"),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "本应用是 brovast/VLiveConvert 的修改版，依据 GNU 通用公共许可证第 3 版（GPL-3.0）分发。",
                            style = TextStyle(fontSize = 13.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurface)
                        )
                        AboutLinkRow("原始项目", ORIGINAL_SOURCE_URL) { openUrl(ORIGINAL_SOURCE_URL) }
                        AboutLinkRow("本修改版源码", SOURCE_URL) { openUrl(SOURCE_URL) }
                        if (licenseText == null) {
                            GlassLoadingSkeleton(Modifier.fillMaxWidth())
                        } else {
                            Text(
                                licenseText.orEmpty(),
                                style = TextStyle(
                                    fontSize = DesignTokens.BodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 17.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 420.dp)
                                    .verticalScroll(rememberScrollState())
                                    .testTag("aboutLicenseText")
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            GlassCard(
                modifier = Modifier.fillMaxWidth().testTag("aboutThirdPartyCard"),
                radius = DesignTokens.CardRadius,
                contentPadding = PaddingValues(DesignTokens.CardContentPadding)
            ) {
                DisclosureHeader(
                    title = "第三方组件",
                    subtitle = "Haze · Backdrop · Compose",
                    expanded = thirdPartyExpanded,
                    onToggle = { thirdPartyExpanded = !thirdPartyExpanded }
                )
                if (thirdPartyExpanded) {
                    Spacer(Modifier.height(12.dp))
                    GlassDivider()
                    Spacer(Modifier.height(12.dp))
                    Column(
                        Modifier.fillMaxWidth().testTag("aboutThirdPartyExpanded"),
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(10.dp)
                    ) {
                        ThirdPartyRow("Haze 1.6.10", "背景模糊 · Apache-2.0", HAZE_URL) { openUrl(HAZE_URL) }
                        ThirdPartyRow("Backdrop 1.0.6", "液态玻璃折射 · Apache-2.0", BACKDROP_URL) { openUrl(BACKDROP_URL) }
                        ThirdPartyRow("Jetpack Compose", "界面工具包 · Apache-2.0", COMPOSE_URL) { openUrl(COMPOSE_URL) }
                        if (apacheText == null) {
                            GlassLoadingSkeleton(Modifier.fillMaxWidth())
                        } else {
                            Text(
                                apacheText.orEmpty(),
                                style = TextStyle(
                                    fontSize = DesignTokens.BodySmall,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 17.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 420.dp)
                                    .verticalScroll(rememberScrollState())
                                    .testTag("aboutApacheText")
                            )
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun DisclosureHeader(
    title: String,
    subtitle: String,
    expanded: Boolean,
    onToggle: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(3.dp)) {
            Text(
                title,
                style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)
            )
            Text(
                subtitle,
                style = TextStyle(fontSize = 12.sp, lineHeight = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .heightIn(min = 48.dp)
                .clip(continuousShape(10.dp))
                .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onToggle)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                if (expanded) "收起" else if (title == "开源许可") "查看许可证" else "展开",
                style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.primary)
            )
        }
    }
}

@Composable
private fun AboutLinkRow(title: String, url: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(continuousShape(10.dp))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Text(
            title,
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        )
        Text(
            url,
            style = TextStyle(
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline
            )
        )
    }
}

@Composable
private fun ThirdPartyRow(title: String, subtitle: String, url: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(continuousShape(10.dp))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(2.dp)
    ) {
        Text(
            title,
            style = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
        )
        Text(
            subtitle,
            style = TextStyle(fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        )
        Text(
            url,
            style = TextStyle(
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline
            )
        )
    }
}
