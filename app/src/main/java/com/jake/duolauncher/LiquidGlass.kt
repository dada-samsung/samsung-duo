package com.jake.duolauncher

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 液态玻璃材质（浮层专用，不叠玻璃）。
 * 现阶段：半透明染色 + 顶部镜面高光 + 边缘 rim 描边 + 内阴影厚度感。
 * 真背景模糊需复用主页 GraphicsLayer 捕获后降采样，列为下一步（见审计报告第1项），
 * 这里不冒充已实现折射模糊。
 */
@Composable
fun Modifier.liquidGlass(
    shape: Shape = RoundedCornerShape(30.dp),
    tint: Color = Glass,
    alpha: Float = 0.32f,
    highlight: Float = 0.55f,
): Modifier = this
    .clip(shape)
    .background(
        Brush.verticalGradient(
            listOf(
                tint.copy(alpha = (alpha + 0.10f).coerceAtMost(1f)),
                tint.copy(alpha = alpha),
                tint.copy(alpha = (alpha - 0.06f).coerceAtLeast(0f)),
            )
        )
    )
    .border(1.dp, Color.White.copy(alpha = 0.38f), shape)
    .drawWithContent {
        drawContent()
        // 顶部镜面高光带
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = highlight * 0.35f), Color.Transparent),
                startY = 0f, endY = size.height * 0.45f,
            )
        )
        // 左上径向光斑
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = highlight * 0.22f), Color.Transparent),
                center = Offset(size.width * 0.25f, size.height * 0.12f),
                radius = size.width * 0.9f,
            )
        )
        // 底部内阴影（厚度感）
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.14f)),
                startY = size.height * 0.7f, endY = size.height,
            )
        )
    }

@Composable
fun LiquidGlassBox(
    modifier: Modifier = Modifier,
    corner: Dp = 30.dp,
    alpha: Float = 0.32f,
    content: @Composable () -> Unit,
) {
    Box(modifier.liquidGlass(RoundedCornerShape(corner), alpha = alpha)) { content() }
}
