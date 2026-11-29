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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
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
import com.space.gallery.data.AccentTheme
import com.space.gallery.data.GlassConfig
import com.space.gallery.data.GlassPreset
import com.space.gallery.data.GridSpacingPreset
import com.space.gallery.ui.glass.AppleInkPrimary
import com.space.gallery.ui.glass.AppleInkSecondary
import com.space.gallery.ui.glass.LiquidGlassSlider
import com.space.gallery.ui.glass.LiquidGlassSurface
import com.space.gallery.ui.glass.LiquidGlassToggle

@Composable
fun GlassSettingsOverlay(
    visible: Boolean,
    config: GlassConfig,
    gridColumns: Int,
    onDismiss: () -> Unit,
    onSelectPreset: (GlassPreset) -> Unit,
    onSelectGridColumns: (Int) -> Unit,
    onResetDefaults: () -> Unit,
    onUpdateConfig: ((GlassConfig) -> GlassConfig) -> Unit
) {
    val accent = config.accentTheme.color

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.24f))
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
                        .heightIn(max = 650.dp)
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 12.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {},
                    cornerRadius = 32.dp,
                    config = config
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
                                    text = "Студия Space & Liquid Glass",
                                    color = AppleInkPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
                                        "AGSL Dual-Zone 120 FPS · R8 Release"
                                    else
                                        "Настройка интерфейса и сетки",
                                    color = AppleInkSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Сброс",
                                    color = accent,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.12f))
                                        .clickable { onResetDefaults() }
                                        .padding(horizontal = 11.dp, vertical = 6.dp)
                                )
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.07f))
                                        .clickable { onDismiss() },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Закрыть",
                                        tint = AppleInkPrimary,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        SectionHeader("СТИЛЬ СТЕКЛА")
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(CircleShape)
                                .background(Color(0xFFF2F3F7))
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
                                        color = if (active) accent else AppleInkSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        SectionHeader("АКЦЕНТНЫЙ ЦВЕТ APPLE")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            AccentTheme.entries.forEach { theme ->
                                val selected = config.accentTheme == theme
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(theme.color)
                                        .border(
                                            width = if (selected) 2.5.dp else 0.dp,
                                            color = if (selected) Color.White else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable { onUpdateConfig { cfg -> cfg.copy(accentTheme = theme) } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = theme.label,
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        SectionHeader("ФИЗИКА ЖИДКОГО СТЕКЛА")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Живое преломление AGSL",
                                color = AppleInkPrimary,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium
                            )
                            LiquidGlassToggle(
                                checked = config.shaderEnabled,
                                accentColor = accent,
                                onCheckedChange = { enabled ->
                                    onUpdateConfig { cfg -> cfg.copy(shaderEnabled = enabled) }
                                }
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        LiquidGlassSlider(
                            label = "Преломление граней (Refraction)",
                            value = config.refractionDp,
                            valueRange = 0f..56f,
                            valueDisplay = "${config.refractionDp.toInt()} dp",
                            accentColor = accent,
                            onValueChange = { v -> onUpdateConfig { cfg -> cfg.copy(refractionDp = v) } }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidGlassSlider(
                            label = "Толщина фаски (Bevel)",
                            value = config.bevelWidthDp,
                            valueRange = 8f..36f,
                            valueDisplay = "${config.bevelWidthDp.toInt()} dp",
                            accentColor = accent,
                            onValueChange = { v -> onUpdateConfig { cfg -> cfg.copy(bevelWidthDp = v) } }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidGlassSlider(
                            label = "Хроматическая дисперсия RGB",
                            value = config.chromaticDp,
                            valueRange = 0f..10f,
                            valueDisplay = String.format("%.1f", config.chromaticDp),
                            accentColor = accent,
                            onValueChange = { v -> onUpdateConfig { cfg -> cfg.copy(chromaticDp = v) } }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidGlassSlider(
                            label = "Увеличение линзы (Zoom)",
                            value = config.magnification,
                            valueRange = 0f..0.22f,
                            valueDisplay = "+${(config.magnification * 100).toInt()}%",
                            accentColor = accent,
                            onValueChange = { v -> onUpdateConfig { cfg -> cfg.copy(magnification = v) } }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidGlassSlider(
                            label = "Читаемость центра (Clear ↔ Frost)",
                            value = config.centerFrostAlpha,
                            valueRange = 0.14f..0.78f,
                            valueDisplay = "${(config.centerFrostAlpha * 100).toInt()}%",
                            accentColor = accent,
                            onValueChange = { v -> onUpdateConfig { cfg -> cfg.copy(centerFrostAlpha = v) } }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidGlassSlider(
                            label = "Размытие центра стекла",
                            value = config.blurDp,
                            valueRange = 0f..6f,
                            valueDisplay = String.format("%.1f", config.blurDp),
                            accentColor = accent,
                            onValueChange = { v -> onUpdateConfig { cfg -> cfg.copy(blurDp = v) } }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LiquidGlassSlider(
                            label = "Яркость бликов по контуру",
                            value = config.specularStrength,
                            valueRange = 0.2f..1.35f,
                            valueDisplay = "${(config.specularStrength * 100).toInt()}%",
                            accentColor = accent,
                            onValueChange = { v -> onUpdateConfig { cfg -> cfg.copy(specularStrength = v) } }
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        SectionHeader("СЕТКА И УДОБСТВО")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(2, 3, 4, 5).forEach { cols ->
                                val active = gridColumns == cols
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (active) accent else Color(0xFFF2F3F7))
                                        .clickable { onSelectGridColumns(cols) }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$cols кол.",
                                        color = if (active) Color.White else AppleInkPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GridSpacingPreset.entries.forEach { preset ->
                                val active = config.gridSpacing == preset
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (active) accent else Color(0xFFF2F3F7))
                                        .clickable { onUpdateConfig { cfg -> cfg.copy(gridSpacing = preset) } }
                                        .padding(vertical = 9.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "Отступ ${preset.label}",
                                        color = if (active) Color.White else AppleInkPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        LiquidGlassSlider(
                            label = "Высота нижней панели",
                            value = config.dockHeightDp,
                            valueRange = 54f..72f,
                            valueDisplay = "${config.dockHeightDp.toInt()} dp",
                            accentColor = accent,
                            onValueChange = { v ->
                                onUpdateConfig { cfg -> cfg.copy(dockHeightDp = v, dockCornerDp = v * 0.5f) }
                            }
                        )

                        Spacer(modifier = Modifier.height(10.dp))
                        SettingsToggleRow(
                            title = "Быстрые фильтры в ленте",
                            checked = config.showQuickFilterBar,
                            accent = accent,
                            onCheckedChange = { enabled ->
                                onUpdateConfig { cfg -> cfg.copy(showQuickFilterBar = enabled) }
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SettingsToggleRow(
                            title = "Заголовки дат в ленте",
                            checked = config.showDateHeaders,
                            accent = accent,
                            onCheckedChange = { enabled ->
                                onUpdateConfig { cfg -> cfg.copy(showDateHeaders = enabled) }
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        SettingsToggleRow(
                            title = "Значки скриншотов и лайков",
                            checked = config.showGridBadges,
                            accent = accent,
                            onCheckedChange = { enabled ->
                                onUpdateConfig { cfg -> cfg.copy(showGridBadges = enabled) }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    checked: Boolean,
    accent: Color,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = AppleInkPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
        LiquidGlassToggle(
            checked = checked,
            accentColor = accent,
            onCheckedChange = onCheckedChange
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        color = AppleInkSecondary,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 1.1.sp,
        modifier = Modifier.padding(bottom = 8.dp)
    )
}
