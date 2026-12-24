package com.jake.duolauncher

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

/**
 * 灵动岛：顶部居中黑色胶囊，点按 Q 弹展开显示时间/电量/网络，
 * 充电时自动展开提示。动画走 DuoMotion.jelly（小元素 Q 弹）。
 */
@Composable
internal fun DynamicIsland(deviceStatus: DeviceStatus, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) { delay(10_000); now = System.currentTimeMillis() }
    }
    LaunchedEffect(deviceStatus.charging) {
        if (deviceStatus.charging) { expanded = true; delay(3_000); expanded = false }
    }
    val time = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)) }
    Box(modifier.fillMaxWidth().padding(top = 10.dp), contentAlignment = Alignment.TopCenter) {
        Row(
            Modifier.clip(RoundedCornerShape(50))
                .background(Color.Black)
                .clickable { expanded = !expanded }
                .animateContentSize(DuoMotion.jelly())
                .padding(horizontal = if (expanded) 18.dp else 14.dp, vertical = if (expanded) 10.dp else 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(if (deviceStatus.charging) Color(0xFF30D158) else Color(0xFF3A3A3C)))
            if (expanded) {
                Spacer(Modifier.width(10.dp))
                Text(time, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.width(12.dp))
                Text(
                    buildString {
                        deviceStatus.battery?.let { append("$it%") }
                        if (deviceStatus.charging) append(" 充电中")
                        append(if (deviceStatus.wifiConnected) "  Wi-Fi" else if (deviceStatus.airplane) "  飞行模式" else "  移动数据")
                    },
                    color = Color(0xFFAEAEB2), fontSize = 13.sp,
                )
            } else {
                Spacer(Modifier.width(8.dp))
                Text(time, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}
