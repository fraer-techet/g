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
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import com.space.gallery.data.GlassConfig
import com.space.gallery.data.PhotoItem
import com.space.gallery.data.PhotoMetadata
import com.space.gallery.ui.glass.LiquidGlassSurface
import com.space.gallery.ui.glass.liquidGlassBackdrop
import com.space.gallery.ui.glass.rememberLiquidGlassBackdropState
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
    val viewerBackdrop = rememberLiquidGlassBackdropState()

    var hudVisible by remember { mutableStateOf(true) }
    var showMetadataSheet by remember { mutableStateOf(false) }

    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, (photos.size - 1).coerceAtLeast(0)),
        pageCount = { photos.size }
    )
    val currentPhoto = photos.getOrNull(pagerState.currentPage)
    val shortDateFmt = remember { SimpleDateFormat("d MMM, HH:mm", Locale("ru")) }

    LaunchedEffect(pagerState.currentPage, showMetadataSheet) {
        viewerBackdrop.modalBlurActive = showMetadataSheet
        if (showMetadataSheet && currentPhoto != null) {
            onRequestMetadata(currentPhoto)
        }
    }

    BackHandler {
        if (showMetadataSheet) {
            showMetadataSheet = false
            onCloseMetadata()
        } else {
            onClose()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // PHOTO BACKDROP LAYER WITH LIVE AGSL LIQUID GLASS REFRACTION!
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
                            if (scale > 1.01f) Modifier.transformable(transformState) else Modifier
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(item.uri)
                            .crossfade(160)
                            .build(),
                        contentDescription = item.displayName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                scaleX = scale
                                scaleY = scale
                                translationX = offset.x
                                translationY = offset.y
                            }
                    )
                }
            }
        }

        // TOP FLOATING APPLE LIQUID GLASS BUTTONS (Back Orb + Date Pill + Info Orb)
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
                    // Left circular Back Glass Orb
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
                                tint = Color.White,
                                modifier = Modifier
                                    .size(18.dp)
                                    .padding(start = 4.dp)
                            )
                        }
                    }

                    // Center floating Date Pill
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
                                color = Color.White,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Text(
                                text = currentPhoto.bucketName,
                                color = Color.White.copy(alpha = 0.62f),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // Right Info / EXIF Glass Orb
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
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // BOTTOM FLOATING APPLE LIQUID GLASS ACTION DOCK (Refracts the photo underneath!)
        AnimatedVisibility(
            visible = hudVisible && currentPhoto != null && !showMetadataSheet,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 42.dp, vertical = 20.dp)
        ) {
            if (currentPhoto != null) {
                val heartScale by animateFloatAsState(
                    targetValue = if (currentPhoto.isFavorite) 1.18f else 1.0f,
                    animationSpec = spring(dampingRatio = 0.42f, stiffness = Spring.StiffnessMedium),
                    label = "heartPop"
                )

                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(60.dp),
                    cornerRadius = 30.dp,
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
                            tint = Color.White,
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
                            tint = if (currentPhoto.isFavorite) Color(0xFFFF6482) else Color.White,
                            scale = heartScale,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onToggleFavorite(currentPhoto.id)
                            }
                        )
                        ViewerOrbIcon(
                            icon = Icons.Rounded.Info,
                            contentDescription = "Метаданные",
                            tint = Color.White,
                            onClick = {
                                showMetadataSheet = true
                                onRequestMetadata(currentPhoto)
                            }
                        )
                        ViewerOrbIcon(
                            icon = Icons.Rounded.DeleteOutline,
                            contentDescription = "В корзину",
                            tint = Color(0xFFFF6961),
                            onClick = { onDeletePhoto(currentPhoto) }
                        )
                    }
                }
            }
        }

        // LIQUID GLASS EXIF METADATA SHEET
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
                    config = glassConfig,
                    modalFallbackColor = Color(0xFF12141C)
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
                                color = Color.White,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.14f))
                                    .clickable {
                                        showMetadataSheet = false
                                        onCloseMetadata()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Закрыть",
                                    tint = Color.White,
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
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        } else {
                            // Apple Photos Camera & EXIF Capsule Card
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(0.7.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                                    .padding(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = metadata.cameraModel ?: metadata.mimeType,
                                        color = Color.White,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "${metadata.megapixels} · ${metadata.fileSize}",
                                        color = Color.White.copy(alpha = 0.6f),
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = metadata.lensSpecs ?: "${metadata.dimensions} · ${metadata.mimeType}",
                                    color = Color.White.copy(alpha = 0.78f),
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
                                                .border(0.7.dp, Color.White.copy(alpha = 0.25f), CircleShape)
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
                                                .background(cat.accentColor.copy(alpha = 0.16f))
                                                .padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    currentPhoto.aiTags.forEach { tag ->
                                        Text(
                                            text = "#$tag",
                                            color = Color.White.copy(alpha = 0.78f),
                                            fontSize = 11.sp,
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.10f))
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
            color = Color.White.copy(alpha = 0.50f),
            fontSize = 13.sp,
            modifier = Modifier.width(104.dp)
        )
        Text(
            text = value,
            color = Color.White.copy(alpha = 0.94f),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
    }
}
