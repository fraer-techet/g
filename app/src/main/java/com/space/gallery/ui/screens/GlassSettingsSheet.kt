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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
                .background(Color.Black.copy(alpha = 0.52f))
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
                    cornerRadius = 30.dp,
                    config = config,
                    tintColor = Color(0xFF0E1018)
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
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
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                                        "AGSL GPU-шейдер активен (Android ${Build.VERSION.RELEASE})"
                                    else
                                        "Режим совместимости (требуется Android 13+ для AGSL)",
                                    color = Color.White.copy(alpha = 0.5f),
                                    fontSize = 11.sp
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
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

                        // Generation / Style Presets (iOS 26 Clear / iOS 27 Default / Tinted)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlassPreset.entries.forEach { preset ->
                                val active = config.preset == preset
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (active) Color.White else Color.White.copy(alpha = 0.08f))
                                        .border(
                                            1.dp,
                                            if (active) Color.White else Color.White.copy(alpha = 0.14f),
                                            RoundedCornerShape(16.dp)
                                        )
                                        .clickable { onSelectPreset(preset) }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = preset.label,
                                        color = if (active) Color.Black else Color.White.copy(alpha = 0.86f),
                                        fontSize = 11.sp,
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
                                text = "GPU-преломление AGSL",
                                color = Color.White.copy(alpha = 0.9f),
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
                            label = "Сила преломления линзы",
                            value = config.refraction,
                            valueRange = 0f..40f,
                            valueDisplay = "${config.refraction.toInt()} px",
                            onValueChange = { v -> onUpdateConfig { it.copy(refraction = v) } }
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        LiquidGlassSlider(
                            label = "Хроматическая аберрация RGB",
                            value = config.chromatic,
                            valueRange = 0f..6f,
                            valueDisplay = String.format("%.1f", config.chromatic),
                            onValueChange = { v -> onUpdateConfig { it.copy(chromatic = v) } }
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        LiquidGlassSlider(
                            label = "Clear ↔ Tinted (тонировка)",
                            value = config.tintAlpha,
                            valueRange = 0.04f..0.48f,
                            valueDisplay = "${(config.tintAlpha * 100).toInt()}%",
                            onValueChange = { v -> onUpdateConfig { it.copy(tintAlpha = v) } }
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        LiquidGlassSlider(
                            label = "Яркость бликов по кромке",
                            value = config.specularStrength,
                            valueRange = 0.1f..1.0f,
                            valueDisplay = "${(config.specularStrength * 100).toInt()}%",
                            onValueChange = { v -> onUpdateConfig { it.copy(specularStrength = v) } }
                        )
                    }
                }
            }
        }
    }
}
