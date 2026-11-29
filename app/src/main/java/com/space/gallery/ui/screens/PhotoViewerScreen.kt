package com.space.gallery.ui.screens

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.space.gallery.data.GlassConfig
import com.space.gallery.data.PhotoItem
import com.space.gallery.data.PhotoMetadata
import com.space.gallery.ui.glass.AppleInkPrimary
import com.space.gallery.ui.glass.AppleInkSecondary
import com.space.gallery.ui.glass.LiquidGlassSurface
import com.space.gallery.ui.glass.liquidGlassBackdrop
import com.space.gallery.ui.glass.rememberLiquidGlassBackdropState
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PhotoViewerScreen(
    photos: List<PhotoItem>,
    initialIndex: Int,
    metadata: PhotoMetadata?,
    isMetadataLoading: Boolean,
    glassConfig: GlassConfig,
    onClose: () -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onRequestMetadata: (PhotoItem) -> Unit,
    onCloseMetadata: () -> Unit,
    onDeletePhoto: (PhotoItem) -> Unit
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val viewerBackdrop = rememberLiquidGlassBackdropState()
    val accent = glassConfig.accentTheme.color

    var hudVisible by remember { mutableStateOf(true) }
    var showMetadataSheet by remember { mutableStateOf(false) }
    var dismissOffsetY by remember { mutableFloatStateOf(0f) }

    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, (photos.size - 1).coerceAtLeast(0)),
        pageCount = { photos.size }
    )
    val filmstripState = rememberLazyListState(
        initialFirstVisibleItemIndex = (initialIndex - 3).coerceAtLeast(0)
    )
    val currentPhoto = photos.getOrNull(pagerState.currentPage)
    val shortDateFmt = remember { SimpleDateFormat("d MMM, HH:mm", Locale("ru")) }

    LaunchedEffect(pagerState.currentPage, showMetadataSheet) {
        viewerBackdrop.modalBlurActive = showMetadataSheet
        if (showMetadataSheet && currentPhoto != null) {
            onRequestMetadata(currentPhoto)
        }
        filmstripState.animateScrollToItem((pagerState.currentPage - 3).coerceAtLeast(0))
    }

    BackHandler {
        if (showMetadataSheet) {
            showMetadataSheet = false
            onCloseMetadata()
        } else {
            onClose()
        }
    }

    val bgAlpha = (1f - (dismissOffsetY / 420f)).coerceIn(0.35f, 1f)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White.copy(alpha = bgAlpha))
    ) {
        // PHOTO BACKDROP LAYER WITH LIVE AGSL LIQUID GLASS REFRACTION
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassBackdrop(viewerBackdrop, glassConfig)
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { photos[it].id }
            ) { page ->
                val item = photos[page]
                var scale by remember { mutableFloatStateOf(1f) }
                var offset by remember { mutableStateOf(Offset.Zero) }
                val transformState = rememberTransformableState { zoomChange, panChange, _ ->
                    val newScale = (scale * zoomChange).coerceIn(1f, 4.5f)
                    scale = newScale
                    offset = if (newScale > 1.02f) offset + panChange else Offset.Zero
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = { hudVisible = !hudVisible },
                                onDoubleTap = {
                                    if (scale > 1.2f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.6f
                                    }
                                }
                            )
                        }
                        .then(
                            if (scale > 1.01f) {
                                Modifier.transformable(transformState)
                            } else {
                                Modifier.pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onDragEnd = {
                                            if (dismissOffsetY > 180f) {
                                                onClose()
                                            } else if (dismissOffsetY < -140f && currentPhoto != null) {
                                                showMetadataSheet = true
                                                onRequestMetadata(currentPhoto)
                                            }
                                            dismissOffsetY = 0f
                                        },
                                        onDragCancel = { dismissOffsetY = 0f },
                                        onVerticalDrag = { _, dragAmount ->
                                            dismissOffsetY = (dismissOffsetY + dragAmount).coerceIn(-220f, 380f)
                                        }
                                    )
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(item.uri)
                            .crossfade(false)
                            .build(),
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                val swipeScale = if (dismissOffsetY > 0f) {
                                    (1f - dismissOffsetY / 1100f).coerceIn(0.76f, 1f)
                                } else 1f
                                scaleX = scale * swipeScale
                                scaleY = scale * swipeScale
                                translationX = offset.x
                                translationY = offset.y + if (dismissOffsetY > 0f) dismissOffsetY else 0f
                            }
                    )
                }
            }
        }

        // TOP FLOATING APPLE LIQUID GLASS ORBS
        AnimatedVisibility(
            visible = hudVisible && currentPhoto != null && !showMetadataSheet,
            enter = fadeIn() + slideInVertically { -it / 2 },
            exit = fadeOut() + slideOutVertically { -it / 2 },
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            if (currentPhoto != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .size(44.dp)
                            .clickable { onClose() },
                        cornerRadius = 22.dp,
                        config = glassConfig,
                        slot = viewerBackdrop.slot4TopLeft
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                                contentDescription = "Назад",
                                tint = AppleInkPrimary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .padding(start = 4.dp)
                            )
                        }
                    }

                    LiquidGlassSurface(
                        cornerRadius = 22.dp,
                        config = glassConfig,
                        slot = viewerBackdrop.slot2SearchOrb
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = shortDateFmt.format(Date(currentPhoto.effectiveTimestampMs)),
                                color = AppleInkPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Text(
                                text = currentPhoto.bucketName,
                                color = AppleInkSecondary,
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    LiquidGlassSurface(
                        modifier = Modifier
                            .size(44.dp)
                            .clickable {
                                showMetadataSheet = true
                                onRequestMetadata(currentPhoto)
                            },
                        cornerRadius = 22.dp,
                        config = glassConfig,
                        slot = viewerBackdrop.slot3TopRight
                    ) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = "EXIF",
                                tint = AppleInkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // BOTTOM APPLE FILMSTRIP SCRUBBER + LIQUID GLASS ACTION DOCK
        AnimatedVisibility(
            visible = hudVisible && currentPhoto != null && !showMetadataSheet,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 16.dp)
        ) {
            if (currentPhoto != null) {
                val heartScale by animateFloatAsState(
                    targetValue = if (currentPhoto.isFavorite) 1.22f else 1.0f,
                    animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium),
                    label = "heartPop"
                )

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Mini Apple Photos Filmstrip for instant gliding across photos
                    if (photos.size > 1) {
                        LazyRow(
                            state = filmstripState,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp),
                            contentPadding = PaddingValues(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            itemsIndexed(photos, key = { _, p -> p.id }) { idx, p ->
                                val active = idx == pagerState.currentPage
                                Box(
                                    modifier = Modifier
                                        .size(width = if (active) 38.dp else 26.dp, height = if (active) 40.dp else 32.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .then(
                                            if (active) Modifier.border(2.dp, accent, RoundedCornerShape(6.dp))
                                            else Modifier
                                        )
                                        .clickable {
                                            scope.launch { pagerState.scrollToPage(idx) }
                                        }
                                ) {
                                    AsyncImage(
                                        model = ImageRequest.Builder(context)
                                            .data(p.uri)
                                            .size(96)
                                            .precision(Precision.INEXACT)
                                            .crossfade(false)
                                            .build(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                        }
                    }

                    LiquidGlassSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 46.dp)
                            .height(58.dp),
                        cornerRadius = 29.dp,
                        config = glassConfig,
                        slot = viewerBackdrop.slot0TabBar
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ViewerOrbIcon(
                                icon = Icons.Rounded.IosShare,
                                contentDescription = "Поделиться",
                                tint = accent,
                                onClick = {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = currentPhoto.mimeType
                                        putExtra(Intent.EXTRA_STREAM, currentPhoto.uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, "Поделиться"))
                                }
                            )
                            ViewerOrbIcon(
                                icon = if (currentPhoto.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = "Избранное",
                                tint = if (currentPhoto.isFavorite) Color(0xFFFF2D55) else AppleInkPrimary,
                                scale = heartScale,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onToggleFavorite(currentPhoto.id)
                                }
                            )
                            ViewerOrbIcon(
                                icon = Icons.Rounded.Info,
                                contentDescription = "Метаданные",
                                tint = AppleInkPrimary,
                                onClick = {
                                    showMetadataSheet = true
                                    onRequestMetadata(currentPhoto)
                                }
                            )
                            ViewerOrbIcon(
                                icon = Icons.Rounded.DeleteOutline,
                                contentDescription = "В корзину",
                                tint = Color(0xFFFF3B30),
                                onClick = { onDeletePhoto(currentPhoto) }
                            )
                        }
                    }
                }
            }
        }

        // WHITE LIQUID GLASS EXIF METADATA SHEET
        AnimatedVisibility(
            visible = showMetadataSheet && currentPhoto != null,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            if (currentPhoto != null) {
                LiquidGlassSurface(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 32.dp,
                    config = glassConfig
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(22.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Сведения о фото",
                                color = AppleInkPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.07f))
                                    .clickable {
                                        showMetadataSheet = false
                                        onCloseMetadata()
                                    },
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

                        Spacer(modifier = Modifier.height(14.dp))

                        if (isMetadataLoading || metadata == null) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(
                                    color = accent,
                                    strokeWidth = 2.2.dp,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(0xFFF2F3F7))
                                    .padding(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = metadata.cameraModel ?: metadata.mimeType,
                                        color = AppleInkPrimary,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${metadata.megapixels} · ${metadata.fileSize}",
                                        color = AppleInkSecondary,
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = metadata.lensSpecs ?: "${metadata.dimensions} · ${metadata.mimeType}",
                                    color = AppleInkSecondary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            if (metadata.paletteColors.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    metadata.paletteColors.forEach { col ->
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(16.dp)
                                                .clip(CircleShape)
                                                .background(col)
                                                .border(0.7.dp, Color.Black.copy(alpha = 0.08f), CircleShape)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))
                            MetaRow("Файл", metadata.displayName)
                            MetaRow("Снято", metadata.dateFormatted)
                            MetaRow("Разрешение", metadata.dimensions)
                            MetaRow("Папка", metadata.relativePath)
                            if (metadata.gpsCoordinates != null) {
                                MetaRow("GPS", metadata.gpsCoordinates)
                            }

                            if (currentPhoto.categories.isNotEmpty() || currentPhoto.aiTags.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(12.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    currentPhoto.categories.forEach { cat ->
                                        Text(
                                            text = cat.title,
                                            color = cat.accentColor,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(cat.accentColor.copy(alpha = 0.13f))
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    currentPhoto.aiTags.forEach { tag ->
                                        Text(
                                            text = "#$tag",
                                            color = AppleInkSecondary,
                                            fontSize = 11.sp,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color(0xFFF2F3F7))
                                                .padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ViewerOrbIcon(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    scale: Float = 1f,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
        )
    }
}

@Composable
private fun MetaRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = AppleInkSecondary,
            fontSize = 13.sp,
            modifier = Modifier.width(104.dp)
        )
        Text(
            text = value,
            color = AppleInkPrimary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}
