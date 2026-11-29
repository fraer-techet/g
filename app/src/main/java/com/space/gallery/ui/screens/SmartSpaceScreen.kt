package com.space.gallery.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Landscape
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.space.gallery.SpaceUiState
import com.space.gallery.data.SmartCategory
import com.space.gallery.data.formatFileSize
import com.space.gallery.ui.glass.LiquidGlassSurface

@Composable
fun SmartSpaceScreen(
    state: SpaceUiState,
    topPadding: Dp,
    bottomPadding: Dp,
    onOpenCategory: (SmartCategory) -> Unit,
    onOpenDuplicates: () -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val smartCategories = SmartCategory.entries
        .filter { it != SmartCategory.ALL }
        .sortedByDescending { state.categoryCounts[it] ?: 0 }

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 14.dp,
            end = 14.dp,
            top = topPadding,
            bottom = bottomPadding
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Hero Auto-Organization Status Card
        item(span = { GridItemSpan(2) }) {
            LiquidGlassSurface(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp,
                config = state.glassConfig,
                tintColor = Color(0xFF10131C)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.12f))
                                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Автоорганизация Space",
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (state.scanProgress.isScanning)
                                        state.scanProgress.stageTitle
                                    else
                                        "Офлайн AI + dHash · ${state.allPhotos.size} фото",
                                    color = Color.White.copy(alpha = 0.55f),
                                    fontSize = 12.sp
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(1.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(16.dp))
                                .clickable(enabled = !state.scanProgress.isScanning) { onRescan() }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Пересканировать",
                                    tint = Color.White,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Скан",
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    if (state.scanProgress.isScanning) {
                        Spacer(modifier = Modifier.height(14.dp))
                        LinearProgressIndicator(
                            progress = { state.scanProgress.fraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = Color.White,
                            trackColor = Color.White.copy(alpha = 0.12f),
                            strokeCap = StrokeCap.Round
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Smart Insights Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        InsightChip(
                            title = "Скриншоты",
                            value = "${state.categoryCounts[SmartCategory.SCREENSHOTS] ?: 0}",
                            sub = formatFileSize(state.categorySizes[SmartCategory.SCREENSHOTS] ?: 0L),
                            accent = SmartCategory.SCREENSHOTS.accentColor,
                            onClick = { onOpenCategory(SmartCategory.SCREENSHOTS) },
                            modifier = Modifier.weight(1f)
                        )
                        InsightChip(
                            title = "Дубликаты",
                            value = "${state.totalRedundantCount}",
                            sub = "−${formatFileSize(state.totalReclaimableDuplicateBytes)}",
                            accent = Color(0xFFFB7185),
                            onClick = onOpenDuplicates,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Section Header
        item(span = { GridItemSpan(2) }) {
            Text(
                text = "УМНЫЕ КАТЕГОРИИ",
                color = Color.White.copy(alpha = 0.48f),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.4.sp,
                modifier = Modifier.padding(start = 4.dp, top = 6.dp)
            )
        }

        // Bento Smart Category Cards
        items(smartCategories, key = { it.id }) { category ->
            val count = state.categoryCounts[category] ?: 0
            val bytes = state.categorySizes[category] ?: 0L
            val coverPhoto = state.allPhotos.firstOrNull { category in it.categories }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(166.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF11131B))
                    .border(
                        width = 1.dp,
                        color = Color.White.copy(alpha = if (count > 0) 0.16f else 0.07f),
                        shape = RoundedCornerShape(24.dp)
                    )
                    .clickable(enabled = count > 0) { onOpenCategory(category) }
            ) {
                if (coverPhoto != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(coverPhoto.uri)
                            .size(420)
                            .crossfade(200)
                            .build(),
                        contentDescription = category.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Gradient scrim
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = if (coverPhoto != null) 0.25f else 0.05f),
                                    Color(0xFF07080D).copy(alpha = if (coverPhoto != null) 0.88f else 0.6f)
                                )
                            )
                        )
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.45f))
                                .border(1.dp, category.accentColor.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = categoryIcon(category),
                                contentDescription = null,
                                tint = category.accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Text(
                            text = "$count",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.Black.copy(alpha = 0.48f))
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }

                    Column {
                        Text(
                            text = category.title,
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = if (count > 0) formatFileSize(bytes) else category.subtitle,
                            color = Color.White.copy(alpha = 0.56f),
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InsightChip(
    title: String,
    value: String,
    sub: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.06f))
            .border(1.dp, Color.White.copy(alpha = 0.11f), RoundedCornerShape(18.dp))
            .clickable { onClick() }
            .padding(12.dp)
    ) {
        Text(
            text = title,
            color = Color.White.copy(alpha = 0.6f),
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                text = value,
                color = accent,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = sub,
                color = Color.White.copy(alpha = 0.45f),
                fontSize = 11.sp,
                modifier = Modifier.padding(bottom = 2.dp)
            )
        }
    }
}

private fun categoryIcon(cat: SmartCategory): ImageVector = when (cat) {
    SmartCategory.SCREENSHOTS -> Icons.Rounded.Screenshot
    SmartCategory.CAMERA -> Icons.Rounded.CameraAlt
    SmartCategory.PEOPLE -> Icons.Rounded.Person
    SmartCategory.DOCUMENTS -> Icons.Rounded.Description
    SmartCategory.SOCIAL -> Icons.Rounded.Forum
    SmartCategory.NATURE -> Icons.Rounded.Landscape
    SmartCategory.PETS -> Icons.Rounded.Pets
    SmartCategory.FOOD -> Icons.Rounded.Restaurant
    SmartCategory.CITY -> Icons.Rounded.LocationCity
    SmartCategory.TRANSPORT -> Icons.Rounded.DirectionsCar
    SmartCategory.WALLPAPERS -> Icons.Rounded.Wallpaper
    SmartCategory.LARGE -> Icons.Rounded.Storage
    SmartCategory.ALL -> Icons.Rounded.AutoAwesome
}
