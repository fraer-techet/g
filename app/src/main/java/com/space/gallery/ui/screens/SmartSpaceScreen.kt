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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FilterNone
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

/**
 * Editorial Apple iOS 26 / iOS 27 Collections layout:
 * Full-bleed photographic smart cards, horizontal quick utilities, clean typography.
 */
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

    val pinnedSpotlight = listOf(
        SmartCategory.SCREENSHOTS,
        SmartCategory.CAMERA,
        SmartCategory.SOCIAL,
        SmartCategory.LARGE
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = topPadding,
            bottom = bottomPadding
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Compact Apple-style Auto-Organization Strip
        item(span = { GridItemSpan(2) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White.copy(alpha = 0.07f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(24.dp))
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Умная организация",
                                color = Color.White,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (state.scanProgress.isScanning)
                                    state.scanProgress.stageTitle
                                else
                                    "Офлайн AI · ${state.allPhotos.size} фото разложено",
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 12.sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .clickable(enabled = !state.scanProgress.isScanning) { onRescan() }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Обновить",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = "Скан",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (state.scanProgress.isScanning) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { state.scanProgress.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(CircleShape),
                        color = Color.White,
                        trackColor = Color.White.copy(alpha = 0.14f),
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }

        // Apple Photos "Utilities" Horizontal Carousel (Screenshots, Duplicates, Heavy...)
        item(span = { GridItemSpan(2) }) {
            Column(modifier = Modifier.padding(top = 6.dp)) {
                Text(
                    text = "Быстрый доступ",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 8.dp)
                ) {
                    // Duplicates quick pill
                    item {
                        UtilityHeroPill(
                            icon = Icons.Rounded.FilterNone,
                            title = "Дубликаты",
                            countText = "${state.totalRedundantCount}",
                            subText = if (state.totalReclaimableDuplicateBytes > 0)
                                "−${formatFileSize(state.totalReclaimableDuplicateBytes)}"
                            else "Чисто",
                            accent = Color(0xFFFF453A),
                            onClick = onOpenDuplicates
                        )
                    }
                    items(pinnedSpotlight, key = { it.id }) { cat ->
                        val count = state.categoryCounts[cat] ?: 0
                        val size = state.categorySizes[cat] ?: 0L
                        UtilityHeroPill(
                            icon = categoryIcon(cat),
                            title = cat.title,
                            countText = "$count",
                            subText = formatFileSize(size),
                            accent = cat.accentColor,
                            onClick = { onOpenCategory(cat) }
                        )
                    }
                }
            }
        }

        item(span = { GridItemSpan(2) }) {
            Text(
                text = "Категории AI",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.3).sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        // Full-bleed editorial Apple Photos Category Cards
        items(smartCategories, key = { it.id }) { category ->
            val count = state.categoryCounts[category] ?: 0
            val bytes = state.categorySizes[category] ?: 0L
            val cover = state.allPhotos.firstOrNull { category in it.categories }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(192.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFF14161D))
                    .clickable(enabled = count > 0) { onOpenCategory(category) }
            ) {
                if (cover != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(cover.uri)
                            .size(480)
                            .crossfade(200)
                            .build(),
                        contentDescription = category.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.08f),
                                    Color.Black.copy(alpha = 0.25f),
                                    Color.Black.copy(alpha = 0.82f)
                                )
                            )
                        )
                )

                // Top-left floating glass icon badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.36f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.28f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = categoryIcon(category),
                        contentDescription = null,
                        tint = category.accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                }

                // Bottom editorial caption
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    Text(
                        text = category.title,
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp
                    )
                    Text(
                        text = if (count > 0) "$count · ${formatFileSize(bytes)}" else category.subtitle,
                        color = Color.White.copy(alpha = 0.72f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun UtilityHeroPill(
    icon: ImageVector,
    title: String,
    countText: String,
    subText: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White.copy(alpha = 0.08f))
            .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "$countText · $subText",
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 11.sp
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
