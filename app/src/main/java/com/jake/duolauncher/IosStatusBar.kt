package com.jake.duolauncher

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.delay

/**
 * iOS 式状态栏：左时间、右信号/Wi-Fi/电池，中间留给灵动岛。
 * 只在系统状态栏被隐藏（verticalStatus）时叠加显示，数值全部读真实
 * [DeviceStatus]，读不到就不编造（信号格全暗、电量显示 —）。
 */
@Composable
internal fun IosStatusBar(status: DeviceStatus, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(60_050L - (System.currentTimeMillis() % 60_000L))
        }
    }
    val format = if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    val timeFormatter = remember(format) { DateTimeFormatter.ofPattern(format) }
    val shadow = TextStyle(shadow = Shadow(Color.Black.copy(alpha = .35f), Offset(0f, 1f), 3f))
    val description = listOfNotNull(
        now.format(DateTimeFormatter.ofPattern("EEEE, MMMM d, $format")),
        status.battery?.let { "电池电量 $it%${if (status.charging) "，充电中" else ""}" },
        if (status.airplane) "飞行模式" else status.cellularLevel?.let { "移动网络信号 $it/4 格" },
        if (status.wifiConnected) "Wi-Fi 已连接" else null,
    ).joinToString("。")
    Row(
        modifier.fillMaxWidth().height(44.dp).padding(horizontal = 28.dp)
            .testTag("ios-status-bar")
            .semantics(mergeDescendants = true) { contentDescription = description },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            now.format(timeFormatter), color = Color.White, fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold, style = shadow,
        )
        Spacer(Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
            if (status.airplane) {
                Icon(Icons.Rounded.Flight, null, tint = Color.White, modifier = Modifier.size(16.dp))
            } else {
                CellularBars(level = status.cellularLevel ?: 0)
            }
            if (status.wifiConnected) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Rounded.Wifi, null, tint = Color.White, modifier = Modifier.size(16.dp))
            }
            Spacer(Modifier.width(6.dp))
            Text(
                status.battery?.let { "$it%" } ?: "—", color = Color.White, fontSize = 13.sp,
                fontWeight = FontWeight.Medium, style = shadow,
            )
            Spacer(Modifier.width(4.dp))
            BatteryPill(level = status.battery, charging = status.charging)
        }
    }
}

@Composable
private fun CellularBars(level: Int) {
    Canvas(Modifier.size(width = 18.dp, height = 12.dp)) {
        val barWidth = size.width / 6.5f
        for (i in 0..3) {
            val h = size.height * (0.35f + i * 0.22f)
            drawRoundRect(
                color = Color.White.copy(alpha = if (i < level) 1f else .32f),
                topLeft = Offset(i * barWidth * 1.7f, size.height - h),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2, barWidth / 2),
            )
        }
    }
}

@Composable
private fun BatteryPill(level: Int?, charging: Boolean) {
    Box(Modifier.size(width = 27.dp, height = 13.dp)) {
        Canvas(Modifier.matchParentSize()) {
            val bodyWidth = size.width - 4.dp.toPx()
            drawRoundRect(
                color = Color.White.copy(alpha = .45f),
                size = Size(bodyWidth, size.height),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                style = Stroke(width = 1.dp.toPx()),
            )
            drawRoundRect(
                color = Color.White.copy(alpha = .45f),
                topLeft = Offset(bodyWidth + 1.5.dp.toPx(), size.height * .32f),
                size = Size(2.dp.toPx(), size.height * .36f),
                cornerRadius = CornerRadius(1.dp.toPx(), 1.dp.toPx()),
            )
            level?.let {
                val fill = (bodyWidth - 4.dp.toPx()) * it / 100f
                drawRoundRect(
                    color = when {
                        charging -> Color(0xFF30D158)
                        it <= 20 -> Color(0xFFFF453A)
                        else -> Color.White
                    },
                    topLeft = Offset(2.dp.toPx(), 2.dp.toPx()),
                    size = Size(fill.coerceAtLeast(0f), size.height - 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx()),
                )
            }
        }
    }
}
