package com.space.gallery.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.space.gallery.data.GlassConfig
import com.space.gallery.data.GlassPreset
import com.space.gallery.ui.glass.LiquidGlassSlider
import com.space.gallery.ui.glass.LiquidGlassSurface
import com.space.gallery.ui.glass.LiquidGlassToggle

@Composable
fun GlassSettingsOverlay(
    visible: Boolean,
    config: GlassConfig,
    onDismiss: () -> Unit,
    onSelectPreset: (GlassPreset) -> Unit,
    onUpdateConfig: ((GlassConfig) -> GlassConfig) -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.38f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onDismiss() },
            contentAlignment = Alignment.BottomCenter
        ) {
            AnimatedVisibility(
                visible = visible,
                enter = slideInVertically { it },
                exit = slideOutVertically { it }
            ) {
                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {},
                    cornerRadius = 32.dp,
                    config = config,
                    modalFallbackColor = Color(0xFF12141C)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(22.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Оптика Liquid Glass",
                                    color = Color.White,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                                        "AGSL GPU-линза · Android ${Build.VERSION.RELEASE}"
                                    else
                                        "Нужен Android 13+ для GPU-преломления",
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 11.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable { onDismiss() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Закрыть",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // Generation Segmented Presets
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            GlassPreset.entries.forEach { preset ->
                                val active = config.preset == preset
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(CircleShape)
                                        .background(if (active) Color.White else Color.Transparent)
                                        .clickable { onSelectPreset(preset) }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = preset.label,
                                        color = if (active) Color.Black else Color.White.copy(alpha = 0.85f),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Живое преломление AGSL",
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            LiquidGlassToggle(
                                checked = config.shaderEnabled,
                                onCheckedChange = { enabled ->
                                    onUpdateConfig { it.copy(shaderEnabled = enabled) }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        LiquidGlassSlider(
                            label = "Сила преломления граней",
                            value = config.refractionDp,
                            valueRange = 0f..48f,
                            valueDisplay = "${config.refractionDp.toInt()} dp",
                            onValueChange = { v -> onUpdateConfig { it.copy(refractionDp = v) } }
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        LiquidGlassSlider(
                            label = "Хроматическая дисперсия RGB",
                            value = config.chromaticDp,
                            valueRange = 0f..8f,
                            valueDisplay = String.format("%.1f", config.chromaticDp),
                            onValueChange = { v -> onUpdateConfig { it.copy(chromaticDp = v) } }
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        LiquidGlassSlider(
                            label = "Увеличение линзы (Zoom)",
                            value = config.magnification,
                            valueRange = 0f..0.18f,
                            valueDisplay = "+${(config.magnification * 100).toInt()}%",
                            onValueChange = { v -> onUpdateConfig { it.copy(magnification = v) } }
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        LiquidGlassSlider(
                            label = "Матовость (Clear ↔ Frost)",
                            value = config.blurDp,
                            valueRange = 0f..6f,
                            valueDisplay = String.format("%.1f", config.blurDp),
                            onValueChange = { v -> onUpdateConfig { it.copy(blurDp = v) } }
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        LiquidGlassSlider(
                            label = "Тонировка стекла",
                            value = config.tintAlpha,
                            valueRange = 0.02f..0.46f,
                            valueDisplay = "${(config.tintAlpha * 100).toInt()}%",
                            onValueChange = { v -> onUpdateConfig { it.copy(tintAlpha = v) } }
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        LiquidGlassSlider(
                            label = "Спекулярный блик по кромке",
                            value = config.specularStrength,
                            valueRange = 0.15f..1.25f,
                            valueDisplay = "${(config.specularStrength * 100).toInt()}%",
                            onValueChange = { v -> onUpdateConfig { it.copy(specularStrength = v) } }
                        )
                    }
                }
            }
        }
    }
}
