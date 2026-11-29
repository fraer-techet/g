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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.space.gallery.SpaceUiState
import com.space.gallery.data.SmartCategory
import com.space.gallery.data.formatFileSize
import com.space.gallery.ui.glass.AppleInkPrimary
import com.space.gallery.ui.glass.AppleInkSecondary

@Composable
fun SmartSpaceScreen(
    state: SpaceUiState,
    topPadding: Dp,
    bottomPadding: Dp,
    onOpenCategory: (SmartCategory) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenDuplicates: () -> Unit,
    onRescan: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val accent = state.glassConfig.accentTheme.color

    val smartCategories = remember(state.categoryCounts) {
        SmartCategory.entries
            .filter { it != SmartCategory.ALL }
            .sortedByDescending { state.categoryCounts[it] ?: 0 }
    }

    val pinnedSpotlight = listOf(
        SmartCategory.SCREENSHOTS,
        SmartCategory.CAMERA,
        SmartCategory.SOCIAL,
        SmartCategory.LARGE
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF6F7FB)),
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = topPadding,
            bottom = bottomPadding
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // White Apple Auto-Organization Card
        item(span = { GridItemSpan(2) }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.05f))
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White)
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
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Автоорганизация Space",
                                color = AppleInkPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = if (state.scanProgress.isScanning)
                                    state.scanProgress.stageTitle
                                else
                                    "Офлайн AI · ${state.allPhotos.size} фото · ${state.deviceAlbums.size} папок",
                                color = AppleInkSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.12f))
                            .clickable(enabled = !state.scanProgress.isScanning) { onRescan() }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Обновить",
                                tint = accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Скан",
                                color = accent,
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
                        color = accent,
                        trackColor = accent.copy(alpha = 0.14f),
                        strokeCap = StrokeCap.Round
                    )
                }
            }
        }

        // REAL DEVICE ALBUMS / FOLDERS CAROUSEL (Camera, Telegram, WhatsApp, Screenshots...)
        if (state.deviceAlbums.isNotEmpty()) {
            item(span = { GridItemSpan(2) }) {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    Text(
                        text = "Альбомы и папки",
                        color = AppleInkPrimary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.4).sp
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(end = 8.dp)
                    ) {
                        items(state.deviceAlbums, key = { it.name }) { album ->
                            Column(
                                modifier = Modifier
                                    .width(126.dp)
                                    .clickable { onOpenAlbum(album.name) }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(126.dp)
                                        .shadow(6.dp, RoundedCornerShape(20.dp), ambientColor = Color.Black.copy(alpha = 0.06f))
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(Color.White)
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(album.coverUri)
                                            .size(280)
                                            .precision(Precision.INEXACT)
                                            .crossfade(false)
                                            .build(),
                                        contentDescription = album.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = album.name,
                                    color = AppleInkPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${album.count} · ${formatFileSize(album.sizeBytes)}",
                                    color = AppleInkSecondary,
                                    fontSize = 11.sp,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Apple Photos "Utilities" Horizontal Carousel
        item(span = { GridItemSpan(2) }) {
            Column(modifier = Modifier.padding(top = 6.dp)) {
                Text(
                    text = "Быстрый доступ",
                    color = AppleInkPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 8.dp)
                ) {
                    item {
                        WhiteUtilityPill(
                            icon = Icons.Rounded.FilterNone,
                            title = "Дубликаты",
                            countText = "${state.totalRedundantCount}",
                            subText = if (state.totalReclaimableDuplicateBytes > 0)
                                "−${formatFileSize(state.totalReclaimableDuplicateBytes)}"
                            else "Чисто",
                            accent = Color(0xFFFF3B30),
                            onClick = onOpenDuplicates
                        )
                    }
                    items(pinnedSpotlight, key = { it.id }) { cat ->
                        val count = state.categoryCounts[cat] ?: 0
                        val size = state.categorySizes[cat] ?: 0L
                        WhiteUtilityPill(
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
                text = "Умные категории AI",
                color = AppleInkPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        items(smartCategories, key = { it.id }) { category ->
            val count = state.categoryCounts[category] ?: 0
            val bytes = state.categorySizes[category] ?: 0L
            val cover = state.allPhotos.firstOrNull { category in it.categories }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(188.dp)
                    .shadow(10.dp, RoundedCornerShape(24.dp), ambientColor = Color.Black.copy(alpha = 0.08f))
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White)
                    .clickable(enabled = count > 0) { onOpenCategory(category) }
            ) {
                if (cover != null) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(cover.uri)
                            .size(400)
                            .precision(Precision.INEXACT)
                            .crossfade(false)
                            .build(),
                        contentDescription = category.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.16f),
                                        Color.Black.copy(alpha = 0.72f)
                                    )
                                )
                            )
                    )
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.90f))
                        .border(0.6.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = categoryIcon(category),
                        contentDescription = null,
                        tint = category.accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(14.dp)
                ) {
                    val titleColor = if (cover != null) Color.White else AppleInkPrimary
                    val subColor = if (cover != null) Color.White.copy(alpha = 0.85f) else AppleInkSecondary
                    Text(
                        text = category.title,
                        color = titleColor,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp
                    )
                    Text(
                        text = if (count > 0) "$count · ${formatFileSize(bytes)}" else category.subtitle,
                        color = subColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun WhiteUtilityPill(
    icon: ImageVector,
    title: String,
    countText: String,
    subText: String,
    accent: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .shadow(6.dp, RoundedCornerShape(22.dp), ambientColor = Color.Black.copy(alpha = 0.04f))
            .clip(RoundedCornerShape(22.dp))
            .background(Color.White)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(accent.copy(alpha = 0.13f)),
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
                color = AppleInkPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "$countText · $subText",
                color = AppleInkSecondary,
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
