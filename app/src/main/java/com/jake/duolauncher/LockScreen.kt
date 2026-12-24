package com.jake.duolauncher

import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * iOS 式锁屏（预览层）：大时钟 + 日期 + 液态玻璃手电/相机 + 上滑解锁。
 * 入口在控制中心「锁屏」按钮。注意：这不是系统 Keyguard 替换——
 * 第三方应用无权接管系统锁屏，真正的息屏唤醒锁屏需 LSPosed/系统级
 * 注入，后续再做；这里先把界面与手势（跟手+速度投影+橡皮筋）落地。
 */
class LockScreenActivity : ComponentActivity() {
    private lateinit var status: DeviceStatusMonitor

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        enableEdgeToEdge()
        status = DeviceStatusMonitor(this).also { lifecycle.addObserver(it) }
        setContent {
            val deviceStatus = status.state.collectAsStateWithLifecycle().value
            DuoTheme(dark = true) {
                LockScreen(deviceStatus, onUnlock = { finish() })
            }
        }
    }
}

@Composable
internal fun LockScreen(status: DeviceStatus, onUnlock: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val offsetY = remember { Animatable(0f) }
    var flashlightOn by remember { mutableStateOf(false) }
    val now by produceState(LocalDateTime.now()) {
        while (true) {
            value = LocalDateTime.now()
            delay(10_000L)
        }
    }
    val dateFormatter = remember { DateTimeFormatter.ofPattern("M月d日 EEEE", Locale.CHINA) }
    val timeFormat = if (android.text.format.DateFormat.is24HourFormat(context)) "HH:mm" else "h:mm"
    val timeFormatter = remember(timeFormat) { DateTimeFormatter.ofPattern(timeFormat) }

    fun toggleFlashlight() {
        val manager = context.getSystemService(CameraManager::class.java) ?: return
        val cameraId = runCatching {
            manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        }.getOrNull() ?: return
        val target = !flashlightOn
        runCatching { manager.setTorchMode(cameraId, target) }
            .onSuccess { flashlightOn = target }
    }

    BoxWithConstraints(Modifier.fillMaxSize().testTag("lock-screen")) {
        val heightPx = with(LocalDensity.current) { maxHeight.toPx() }
        val dragState = rememberDraggableState { delta ->
            scope.launch {
                val next = offsetY.value + delta
                offsetY.snapTo(if (next > 0f) DuoMotion.rubberBand(next, heightPx) else next)
            }
        }
        Column(
            Modifier.fillMaxSize()
                .graphicsLayer {
                    translationY = offsetY.value
                    alpha = (1f + offsetY.value / heightPx).coerceIn(.35f, 1f)
                }
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF1C2B4A), Color(0xFF0B1026), Color(0xFF05070F))
                    )
                )
                .draggable(
                    state = dragState,
                    orientation = Orientation.Vertical,
                    onDragStopped = { velocity ->
                        // 松手速度投影判定解锁，与切页/控制中心同一系数
                        if (projectVelocity(offsetY.value, velocity) < -heightPx * .22f) {
                            scope.launch {
                                offsetY.animateTo(-heightPx, DuoMotion.page())
                                onUnlock()
                            }
                        } else {
                            scope.launch { offsetY.animateTo(0f, DuoMotion.jelly()) }
                        }
                    },
                )
                .semantics { contentDescription = "锁屏，上滑解锁" },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IosStatusBar(status)
            Spacer(Modifier.height(26.dp))
            Icon(
                Icons.Rounded.Lock, "已锁定", tint = Color.White.copy(alpha = .9f),
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(14.dp))
            Text(
                now.format(dateFormatter), color = Color.White.copy(alpha = .92f),
                fontSize = 20.sp, fontWeight = FontWeight.Medium,
            )
            Text(
                now.format(timeFormatter), color = Color.White,
                fontSize = 88.sp, fontWeight = FontWeight.SemiBold,
            )
            status.battery?.let {
                Text(
                    if (status.charging) "充电中 $it%" else "电量 $it%",
                    color = Color.White.copy(alpha = .75f), fontSize = 14.sp,
                )
            }
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 52.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                LockGlassButton(
                    icon = if (flashlightOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                    label = "手电筒", active = flashlightOn,
                ) { toggleFlashlight() }
                LockGlassButton(
                    icon = Icons.Rounded.PhotoCamera, label = "相机", active = false,
                ) {
                    runCatching {
                        context.startActivity(
                            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }
            }
            Spacer(Modifier.height(30.dp))
            Text(
                "上滑解锁", color = Color.White.copy(alpha = .8f),
                fontSize = 13.sp, fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.width(140.dp).height(5.dp).clip(RoundedCornerShape(3.dp))
                    .background(Color.White.copy(alpha = .9f))
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun LockGlassButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) .86f else 1f, DuoMotion.jelly(), label = "lockButtonScale"
    )
    Box(
        Modifier.size(54.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .liquidGlass(CircleShape, alpha = if (active) .55f else .30f)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(24.dp))
    }
}
