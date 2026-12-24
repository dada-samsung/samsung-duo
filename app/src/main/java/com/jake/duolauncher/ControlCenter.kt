package com.jake.duolauncher

import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 松手落点投影：projected = offset + velocity * 0.22。
 * 符号与位移同向（向下为正、上滑关闭时 velocity 为负，投影更负）；
 * 早期草稿写成 offset - velocity * t 会把上滑误判成继续下拉，已修正。
 * 与 [DuoMotion.projected] 同一系数，页面/面板判定一致。
 */
internal fun projectVelocity(offset: Float, velocity: Float): Float =
    offset + velocity * 0.22f

/**
 * iOS 风格控制中心（自制抽屉，非系统快捷设置）。
 * 入口：主屏右上区域下拉（见 LauncherScreen onDownwardSwipe 分流），
 * 左侧下拉仍走系统通知栏。状态尽量读真实系统值；系统不允许第三方
 * 直接改的开关（飞行模式/蓝牙/Wi-Fi/勿扰）点按打开对应系统面板，
 * 不伪造已切换状态。亮度需 WRITE_SETTINGS 授权，未授权时引导授权。
 */
@Composable
internal fun ControlCenterOverlay(
    visible: Boolean,
    deviceStatus: DeviceStatus,
    onDismiss: () -> Unit,
    onOpenSystemPanel: (ShadePanel) -> Unit,
) {
    val progress = remember { Animatable(0f) }
    val dragOffset = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(visible) {
        if (visible) {
            dragOffset.snapTo(0f)
            progress.animateTo(1f, DuoMotion.page())
        } else if (progress.value > 0f) {
            progress.animateTo(0f, DuoMotion.page())
        }
    }
    if (!visible && progress.value <= 0.001f) return
    BackHandler(enabled = visible) { onDismiss() }

    val density = LocalDensity.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val heightPx = with(density) { maxHeight.toPx() }
        val p = progress.value
        // 遮罩：点按空白关闭
        Box(
            Modifier.fillMaxSize()
                .background(Color.Black.copy(alpha = 0.38f * p))
                .pointerInput(visible) {
                    detectTapGestures { if (visible) onDismiss() }
                }
        )
        Box(
            Modifier.fillMaxSize().statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            Column(
                Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxWidth()
                    .graphicsLayer {
                        // 跟手下拉入场：位移 + 轻微缩放，大面板克制不过冲
                        translationY = -(1f - p) * heightPx * 0.55f + dragOffset.value
                        scaleX = 0.96f + 0.04f * p
                        scaleY = 0.96f + 0.04f * p
                        alpha = p.coerceIn(0f, 1f)
                    }
                    .liquidGlass(RoundedCornerShape(36.dp), alpha = 0.40f)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                // 拖拽柄 + 标题行：上滑柄部关闭，松手按速度投影判定
                val dragState = rememberDraggableState { delta ->
                    scope.launch {
                        val next = dragOffset.value + delta
                        dragOffset.snapTo(
                            if (next > 0f) DuoMotion.rubberBand(next, heightPx) else next
                        )
                    }
                }
                Box(
                    Modifier.fillMaxWidth().height(34.dp)
                        .draggable(
                            state = dragState,
                            orientation = Orientation.Vertical,
                            onDragStopped = { velocity ->
                                if (projectVelocity(dragOffset.value, velocity) < -140f) {
                                    onDismiss()
                                } else {
                                    scope.launch { dragOffset.animateTo(0f, DuoMotion.jelly()) }
                                }
                            },
                        )
                        .semantics { contentDescription = "上滑关闭控制中心" },
                    contentAlignment = Alignment.TopCenter,
                ) {
                    Box(
                        Modifier.width(44.dp).height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(Color.White.copy(alpha = 0.55f))
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "控制中心",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f),
                    )
                    HeaderButton(Icons.Rounded.Tune, "系统快捷设置") {
                        onDismiss()
                        onOpenSystemPanel(ShadePanel.QUICK_SETTINGS)
                    }
                    Spacer(Modifier.width(10.dp))
                    HeaderButton(Icons.Rounded.Close, "关闭") { onDismiss() }
                }
                Spacer(Modifier.height(16.dp))
                ControlCenterBody(deviceStatus, onDismiss)
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun HeaderButton(icon: ImageVector, label: String, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.88f else 1f, DuoMotion.jelly(), label = "headerButtonScale"
    )
    Box(
        Modifier.size(38.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.20f))
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ControlCenterBody(deviceStatus: DeviceStatus, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    var flashlightOn by rememberSaveable { mutableStateOf(false) }
    var rotationLocked by remember {
        mutableStateOf(
            runCatching {
                Settings.System.getInt(
                    context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1
                ) == 0
            }.getOrDefault(false)
        )
    }
    fun openSettings(action: String) {
        runCatching {
            context.startActivity(
                Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
        onDismiss()
    }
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
    fun toggleRotationLock() {
        if (!Settings.System.canWrite(context)) {
            openSettings(Settings.ACTION_MANAGE_WRITE_SETTINGS)
            return
        }
        val target = !rotationLocked
        runCatching {
            Settings.System.putInt(
                context.contentResolver,
                Settings.System.ACCELEROMETER_ROTATION,
                if (target) 0 else 1,
            )
        }.onSuccess { rotationLocked = target }
    }

    BoxWithConstraints {
        val wide = maxWidth > 520.dp
        val connectivity: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ToggleButton(
                        Icons.Rounded.Flight, "飞行模式", deviceStatus.airplane,
                        Color(0xFFFF9F0A),
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        openSettings(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
                    }
                    ToggleButton(
                        Icons.Rounded.SignalCellularAlt, "蜂窝数据",
                        (deviceStatus.cellularLevel ?: 0) > 0 && !deviceStatus.airplane,
                        Color(0xFF30D158),
                    ) { openSettings(Settings.ACTION_DATA_ROAMING_SETTINGS) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ToggleButton(
                        Icons.Rounded.Wifi, "Wi-Fi", deviceStatus.wifiConnected,
                        Color(0xFF0A84FF),
                    ) {
                        // 系统 Wi-Fi 面板（API 29+），不跳整页设置
                        runCatching {
                            context.startActivity(
                                Intent(Settings.Panel.ACTION_WIFI)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }.onFailure { openSettings(Settings.ACTION_WIFI_SETTINGS) }
                        onDismiss()
                    }
                    ToggleButton(
                        Icons.Rounded.Bluetooth, "蓝牙", false, Color(0xFF0A84FF),
                    ) { openSettings(Settings.ACTION_BLUETOOTH_SETTINGS) }
                }
            }
        }
        val toggles: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ToggleButton(
                        Icons.Rounded.DarkMode, "专注模式", false, Color(0xFFBF5AF2),
                    ) { openSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) }
                    ToggleButton(
                        Icons.Rounded.ScreenRotation, "旋转锁定", rotationLocked,
                        Color(0xFFFF453A),
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        toggleRotationLock()
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ToggleButton(
                        if (flashlightOn) Icons.Rounded.FlashlightOn
                        else Icons.Rounded.FlashlightOff,
                        "手电筒", flashlightOn, Color(0xFF64D2FF),
                    ) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        toggleFlashlight()
                    }
                    ToggleButton(
                        Icons.Rounded.PhotoCamera, "相机", false, Color(0xFF8E8E93),
                    ) {
                        runCatching {
                            context.startActivity(
                                Intent(MediaStore.ACTION_IMAGE_CAPTURE)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                        onDismiss()
                    }
                }
            }
        }
        if (wide) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                connectivity()
                toggles()
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                connectivity()
                toggles()
            }
        }
    }

    Spacer(Modifier.height(20.dp))
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrightnessSlider()
        VolumeSlider()
        BatteryCard(deviceStatus)
    }

    Spacer(Modifier.height(20.dp))
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        ToggleButton(Icons.Rounded.QrCodeScanner, "扫码", false, Color(0xFF8E8E93)) {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("weixin://scanqrcode"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.onFailure { openSettings(Settings.ACTION_SETTINGS) }
            onDismiss()
        }
        ToggleButton(Icons.Rounded.Calculate, "计算器", false, Color(0xFF8E8E93)) {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            onDismiss()
        }
        ToggleButton(Icons.Rounded.Timer, "计时器", false, Color(0xFF8E8E93)) {
            runCatching {
                context.startActivity(
                    Intent("android.intent.action.SET_TIMER")
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            onDismiss()
        }
        ToggleButton(Icons.Rounded.Lock, "锁屏", false, Color(0xFF8E8E93)) {
            runCatching {
                context.startActivity(
                    Intent(context, LockScreenActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
            onDismiss()
        }
    }
}

@Composable
private fun ToggleButton(
    icon: ImageVector,
    label: String,
    on: Boolean,
    onColor: Color,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        if (pressed) 0.88f else 1f, DuoMotion.jelly(), label = "toggleScale"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(62.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(CircleShape)
                .background(if (on) onColor else Color.White.copy(alpha = 0.20f))
                .clickable(interactionSource = interaction, indication = null, onClick = onClick)
                .semantics {
                    contentDescription = if (on) "$label，已开启" else "$label，已关闭"
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, label, tint = Color.White, modifier = Modifier.size(28.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(
            label,
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
        )
    }
}

/** iOS 竖向胶囊滑杆：拖动/点按定位，填充高度即数值。 */
@Composable
private fun VerticalCapsuleSlider(
    fraction: Float,
    icon: ImageVector,
    label: String,
    onFraction: (Float) -> Unit,
    onFinished: () -> Unit = {},
) {
    var heightPx by remember { mutableFloatStateOf(1f) }
    val clamped = fraction.coerceIn(0f, 1f)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.width(62.dp).height(168.dp)
                .clip(RoundedCornerShape(31.dp))
                .background(Color.White.copy(alpha = 0.20f))
                .onSizeChanged { heightPx = it.height.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        onFraction((1f - offset.y / heightPx).coerceIn(0f, 1f))
                        onFinished()
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragEnd = onFinished,
                        onDragCancel = onFinished,
                    ) { change, _ ->
                        change.consume()
                        onFraction((1f - change.position.y / heightPx).coerceIn(0f, 1f))
                    }
                }
                .semantics {
                    contentDescription = "$label ${(clamped * 100).roundToInt()}%"
                },
        ) {
            Box(
                Modifier.fillMaxWidth()
                    .height((168f * clamped).dp)
                    .align(Alignment.BottomCenter)
                    .background(Color.White.copy(alpha = 0.92f))
            )
            Icon(
                icon, label,
                tint = if (clamped > 0.18f) Color(0xFF3A3A3C) else Color.White,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .padding(bottom = 14.dp).size(24.dp),
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(label, color = Color.White.copy(alpha = 0.92f), fontSize = 11.sp)
    }
}

@Composable
private fun BrightnessSlider() {
    val context = LocalContext.current
    var fraction by remember {
        mutableFloatStateOf(
            runCatching {
                Settings.System.getInt(
                    context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, 128
                ) / 255f
            }.getOrDefault(0.5f).coerceIn(0f, 1f)
        )
    }
    VerticalCapsuleSlider(
        fraction = fraction,
        icon = Icons.Rounded.LightMode,
        label = "亮度",
        onFraction = { value ->
            fraction = value
            if (Settings.System.canWrite(context)) {
                runCatching {
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS_MODE,
                        Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                    )
                    Settings.System.putInt(
                        context.contentResolver,
                        Settings.System.SCREEN_BRIGHTNESS,
                        (value * 255).roundToInt().coerceIn(1, 255),
                    )
                }
            }
        },
        onFinished = {
            if (!Settings.System.canWrite(context)) {
                runCatching {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_WRITE_SETTINGS,
                            Uri.parse("package:${context.packageName}"),
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        },
    )
}

@Composable
private fun VolumeSlider() {
    val context = LocalContext.current
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    var fraction by remember {
        mutableFloatStateOf(
            if (audio == null) 0.5f else {
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                    .coerceAtLeast(1)
                audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
            }
        )
    }
    VerticalCapsuleSlider(
        fraction = fraction,
        icon = Icons.Rounded.VolumeUp,
        label = "音量",
        onFraction = { value ->
            fraction = value
            if (audio != null) {
                val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                runCatching {
                    audio.setStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        (value * max).roundToInt().coerceIn(0, max),
                        0,
                    )
                }
            }
        },
    )
}

@Composable
private fun BatteryCard(deviceStatus: DeviceStatus) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.width(62.dp).height(168.dp)
                .clip(RoundedCornerShape(31.dp))
                .background(Color.White.copy(alpha = 0.20f)),
            contentAlignment = Alignment.Center,
        ) {
            val level = (deviceStatus.battery ?: 0).coerceIn(0, 100)
            Box(
                Modifier.fillMaxWidth()
                    .height((168f * level / 100f).dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        if (deviceStatus.charging) Color(0xFF30D158)
                        else Color.White.copy(alpha = 0.92f)
                    )
            )
            Text(
                if (deviceStatus.battery == null) "--" else "$level%",
                color = if (level > 45) Color(0xFF3A3A3C) else Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Spacer(Modifier.height(5.dp))
        Text(
            if (deviceStatus.charging) "充电中" else "电池",
            color = Color.White.copy(alpha = 0.92f),
            fontSize = 11.sp,
        )
    }
}
