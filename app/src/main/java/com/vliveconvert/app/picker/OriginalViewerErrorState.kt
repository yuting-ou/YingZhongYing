package com.vliveconvert.app.picker

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vliveconvert.app.ui.GlossyButton
import com.vliveconvert.app.ui.InlineTextButton
import com.vliveconvert.app.ui.theme.DesignTokens

/** 大图解码失败：双层照片卡片作为“影中影”视觉锚点，并提供明确恢复动作。 */
@Composable
internal fun OriginalViewerErrorState(
    onRetry: () -> Unit,
    onOpenInGallery: () -> Unit,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                Modifier.size(150.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    Modifier
                        .offset(x = (-10).dp, y = 6.dp)
                        .rotate(8f)
                        .size(112.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color.White.copy(alpha = 0.05f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(24.dp))
                )
                Box(
                    Modifier
                        .offset(x = 8.dp, y = (-4).dp)
                        .rotate(-5f)
                        .size(112.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(Color(0xFF181922))
                        .border(1.dp, Color.White.copy(alpha = 0.32f), RoundedCornerShape(24.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Filled.Info,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.62f),
                        modifier = Modifier.size(42.dp)
                    )
                    Canvas(
                        Modifier
                            .align(Alignment.BottomEnd)
                            .padding(14.dp)
                            .size(28.dp)
                    ) {
                        val stroke = 2.dp.toPx()
                        drawLine(
                            color = Color(0xFFFF9C9C),
                            start = Offset(0f, size.height),
                            end = Offset(size.width, 0f),
                            strokeWidth = stroke,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Text(
                "暂时无法打开这张照片",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "文件可能已被移动或删除。\n你可以重试，或到系统相册中查看。",
                color = Color.White.copy(alpha = 0.62f),
                fontSize = DesignTokens.Body,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(22.dp))
            GlossyButton(
                text = "重试",
                onClick = onRetry,
                modifier = Modifier.width(220.dp)
            )
            Spacer(Modifier.height(4.dp))
            InlineTextButton(
                text = "在相册中打开",
                // 动作预算：次级恢复动作让位给「重试」这一个 primary
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                onClick = onOpenInGallery,
                style = androidx.compose.ui.text.TextStyle(
                    fontSize = DesignTokens.Body,
                    fontWeight = FontWeight.SemiBold
                )
            )

            if (onRemove != null) {
                Spacer(Modifier.height(18.dp))
                InlineTextButton(
                    text = "从列表移除",
                    contentColor = MaterialTheme.colorScheme.error,
                    onClick = onRemove,
                    style = androidx.compose.ui.text.TextStyle(
                        fontSize = DesignTokens.BodySmall,
                        fontWeight = FontWeight.Medium
                    )
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "不会删除系统相册中的原文件",
                    color = Color.White.copy(alpha = 0.42f),
                    fontSize = DesignTokens.BodySmall,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
