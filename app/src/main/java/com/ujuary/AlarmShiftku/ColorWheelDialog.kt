package com.ujuary.AlarmShiftku

import android.graphics.SweepGradient
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun ColorWheelPicker(
    selectedColor: Color,
    onColorChanged: (Color) -> Unit,
    modifier: Modifier = Modifier
) {
    val initialHsv = remember(selectedColor) { ThemeColorManager.colorToHsv(selectedColor) }
    var hue by remember { mutableFloatStateOf(initialHsv.first) }
    var saturation by remember { mutableFloatStateOf(initialHsv.second) }
    var brightness by remember { mutableFloatStateOf(initialHsv.third) }

    val redInt = (selectedColor.red * 255f).roundToInt().coerceIn(0, 255)
    val greenInt = (selectedColor.green * 255f).roundToInt().coerceIn(0, 255)
    val blueInt = (selectedColor.blue * 255f).roundToInt().coerceIn(0, 255)

    fun syncHsvFromColor(c: Color) {
        val hsv = ThemeColorManager.colorToHsv(c)
        hue = hsv.first
        saturation = hsv.second
        brightness = hsv.third
    }

    fun updateFromOffset(offset: Offset, sizePx: Float) {
        val radius = sizePx / 2f
        val dx = offset.x - radius
        val dy = offset.y - radius
        val dist = sqrt(dx * dx + dy * dy).coerceAtMost(radius)
        val angleDeg = ((Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())) + 360.0) % 360.0).toFloat()
        hue = angleDeg
        saturation = (dist / radius).coerceIn(0f, 1f)
        onColorChanged(ThemeColorManager.hsvToColor(hue, saturation, brightness))
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        var canvasSizePx by remember { mutableFloatStateOf(196f) }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(196.dp)
                .pointerInput(Unit) {
                    detectTapGestures { tapOffset ->
                        updateFromOffset(tapOffset, canvasSizePx)
                    }
                }
                .pointerInput(Unit) {
                    detectDragGestures { change, _ ->
                        change.consume()
                        updateFromOffset(change.position, canvasSizePx)
                    }
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val diameter = min(size.width, size.height)
                canvasSizePx = diameter
                val radius = diameter / 2f
                val center = Offset(size.width / 2f, size.height / 2f)

                drawIntoCanvas { canvas ->
                    val colors = intArrayOf(
                        android.graphics.Color.RED,
                        android.graphics.Color.YELLOW,
                        android.graphics.Color.GREEN,
                        android.graphics.Color.CYAN,
                        android.graphics.Color.BLUE,
                        android.graphics.Color.MAGENTA,
                        android.graphics.Color.RED
                    )
                    val sweep = SweepGradient(center.x, center.y, colors, null)
                    val paint = Paint().asFrameworkPaint().apply {
                        isAntiAlias = true
                        shader = sweep
                    }
                    canvas.nativeCanvas.drawCircle(center.x, center.y, radius, paint)

                    val radial = android.graphics.RadialGradient(
                        center.x,
                        center.y,
                        radius,
                        android.graphics.Color.WHITE,
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Shader.TileMode.CLAMP
                    )
                    val whitePaint = Paint().asFrameworkPaint().apply {
                        isAntiAlias = true
                        shader = radial
                    }
                    canvas.nativeCanvas.drawCircle(center.x, center.y, radius, whitePaint)
                }

                val angleRad = Math.toRadians(hue.toDouble())
                val selectorR = saturation * radius
                val selectorX = center.x + (selectorR * cos(angleRad)).toFloat()
                val selectorY = center.y + (selectorR * sin(angleRad)).toFloat()

                drawCircle(
                    color = Color.White,
                    radius = 10.dp.toPx(),
                    center = Offset(selectorX, selectorY)
                )
                drawCircle(
                    color = ThemeColorManager.hsvToColor(hue, saturation, brightness),
                    radius = 7.dp.toPx(),
                    center = Offset(selectorX, selectorY)
                )
            }
        }

        Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("R: $redInt", style = MaterialTheme.typography.labelSmall, color = Color(0xFFDC2626))
            Slider(
                value = redInt.toFloat(),
                onValueChange = { r ->
                    val next = Color(r.roundToInt() / 255f, greenInt / 255f, blueInt / 255f, 1f)
                    syncHsvFromColor(next)
                    onColorChanged(next)
                },
                valueRange = 0f..255f,
                modifier = Modifier.height(28.dp)
            )

            Text("G: $greenInt", style = MaterialTheme.typography.labelSmall, color = Color(0xFF16A34A))
            Slider(
                value = greenInt.toFloat(),
                onValueChange = { g ->
                    val next = Color(redInt / 255f, g.roundToInt() / 255f, blueInt / 255f, 1f)
                    syncHsvFromColor(next)
                    onColorChanged(next)
                },
                valueRange = 0f..255f,
                modifier = Modifier.height(28.dp)
            )

            Text("B: $blueInt", style = MaterialTheme.typography.labelSmall, color = Color(0xFF2563EB))
            Slider(
                value = blueInt.toFloat(),
                onValueChange = { b ->
                    val next = Color(redInt / 255f, greenInt / 255f, b.roundToInt() / 255f, 1f)
                    syncHsvFromColor(next)
                    onColorChanged(next)
                },
                valueRange = 0f..255f,
                modifier = Modifier.height(28.dp)
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val presets = listOf(
                Color(0xFF16A34A), // Hijau awal
                Color(0xFF0284C7), // Biru
                Color(0xFFEA580C), // Oranye
                Color(0xFFDC2626), // Merah
                Color(0xFF7C3AED), // Ungu
                Color(0xFF0D9488)  // Teal
            )
            presets.forEach { preset ->
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(preset)
                        .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable {
                            syncHsvFromColor(preset)
                            onColorChanged(preset)
                        }
                )
            }
        }
    }
}

@Composable
fun ColorCustomizationDialog(
    currentThemeColor: Color,
    currentLogoTint: Color,
    logoTintEnabled: Boolean,
    onDismiss: () -> Unit,
    onApply: (newThemeColor: Color, newLogoTint: Color, tintEnabled: Boolean) -> Unit,
    onResetDefault: () -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0 = Tema (Light/Dark/AMOLED), 1 = Ikon Logo
    var draftThemeColor by remember { mutableStateOf(currentThemeColor) }
    var draftLogoTint by remember { mutableStateOf(currentLogoTint) }
    var draftTintEnabled by remember { mutableStateOf(logoTintEnabled) }

    val activeColor = if (activeTab == 0) draftThemeColor else draftLogoTint
    val hexCode = String.format(
        "#%02X%02X%02X",
        (activeColor.red * 255f).roundToInt().coerceIn(0, 255),
        (activeColor.green * 255f).roundToInt().coerceIn(0, 255),
        (activeColor.blue * 255f).roundToInt().coerceIn(0, 255)
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Roda Warna RGB") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        label = { Text("Tema") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        label = { Text("Ikon Logo") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(activeColor)
                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (activeTab == 0) "Warna Utama Tema ($hexCode)" else "Warna Ikon Logo ($hexCode)",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        if (activeTab == 1) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Aktifkan warna ikon", style = MaterialTheme.typography.labelSmall)
                                Switch(
                                    checked = draftTintEnabled,
                                    onCheckedChange = { draftTintEnabled = it }
                                )
                            }
                        }
                    }
                }

                ColorWheelPicker(
                    selectedColor = activeColor,
                    onColorChanged = { picked ->
                        if (activeTab == 0) {
                            draftThemeColor = picked
                        } else {
                            draftLogoTint = picked
                            draftTintEnabled = true
                        }
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(draftThemeColor, draftLogoTint, draftTintEnabled) },
                colors = ButtonDefaults.buttonColors(containerColor = draftThemeColor)
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextButton(onClick = onResetDefault) {
                    Text("Reset")
                }
                TextButton(onClick = onDismiss) {
                    Text("Batal")
                }
            }
        }
    )
}
