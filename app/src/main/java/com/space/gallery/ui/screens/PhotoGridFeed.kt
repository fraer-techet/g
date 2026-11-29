package com.space.gallery.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.space.gallery.data.GlassConfig
import com.space.gallery.data.PhotoItem
import com.space.gallery.data.SmartCategory
import com.space.gallery.data.SortOrder
import com.space.gallery.ui.glass.AppleInkPrimary
import com.space.gallery.ui.glass.AppleInkSecondary
import com.space.gallery.ui.glass.GlassSlotState
import com.space.gallery.ui.glass.LiquidGlassSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private sealed interface GridEntry {
    data class DateHeader(val key: String, val label: String, val count: Int) : GridEntry
    data class PhotoTile(val photo: PhotoItem, val photoIndex: Int) : GridEntry
}

private fun formatSectionHeader(timestampMs: Long, nowCal: Calendar): String {
    val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
    val sameYear = cal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR)
    val dayDiff = nowCal.get(Calendar.DAY_OF_YEAR) - cal.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && dayDiff == 0 -> "Сегодня"
        sameYear && dayDiff == 1 -> "Вчера"
        sameYear -> SimpleDateFormat("LLLL", Locale("ru")).format(Date(timestampMs))
            .replaceFirstChar { it.uppercase(Locale("ru")) }
        else -> SimpleDateFormat("LLLL yyyy", Locale("ru")).format(Date(timestampMs))
            .replaceFirstChar { it.uppercase(Locale("ru")) }
    }
}

private fun formatScrubberLabel(timestampMs: Long): String {
    return SimpleDateFormat("LLL yyyy", Locale("ru"))
        .format(Date(timestampMs))
        .replaceFirstChar { it.uppercase(Locale("ru")) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PhotoGridFeed(
    photos: List<PhotoItem>,
    gridState: LazyGridState,
    sortOrder: SortOrder,
    gridColumns: Int,
    config: GlassConfig,
    selectedCategory: SmartCategory,
    selectedAlbum: String?,
    categoryCounts: Map<SmartCategory, Int>,
    showQuickFilters: Boolean,
    selectedPhotoIds: Set<Long>,
    topPadding: Dp,
    bottomPadding: Dp,
    emptyTitle: String,
    emptySubtitle: String,
    onSelectCategory: (SmartCategory) -> Unit,
    onGridColumnsChange: (Int) -> Unit,
    onPhotoClick: (Int) -> Unit,
    onPhotoLongClick: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val accent = config.accentTheme.color
    val selectionMode = selectedPhotoIds.isNotEmpty()

    val groupByDate = config.showDateHeaders &&
        (sortOrder == SortOrder.DATE_DESC || sortOrder == SortOrder.DATE_ASC)

    val gap = config.gridSpacing.gapDp.dp
    val tileCorner = config.gridSpacing.cornerDp.dp
    val decodePx = when {
        gridColumns >= 5 -> 200
        gridColumns == 4 -> 260
        gridColumns == 3 -> 340
        else -> 460
    }

    val entries = remember(photos, groupByDate) {
        if (!groupByDate) {
            photos.mapIndexed { idx, p -> GridEntry.PhotoTile(p, idx) }
        } else {
            val nowCal = Calendar.getInstance()
            val out = mutableListOf<GridEntry>()
            val grouped = linkedMapOf<String, MutableList<Pair<PhotoItem, Int>>>()
            photos.forEachIndexed { idx, p ->
                val label = formatSectionHeader(p.effectiveTimestampMs, nowCal)
                grouped.getOrPut(label) { mutableListOf() }.add(p to idx)
            }
            for ((label, items) in grouped) {
                out.add(GridEntry.DateHeader("hdr_$label", label, items.size))
                for ((photo, idx) in items) {
                    out.add(GridEntry.PhotoTile(photo, idx))
                }
            }
            out
        }
    }

    val quickChips = remember(categoryCounts) {
        listOf(
            SmartCategory.ALL,
            SmartCategory.SCREENSHOTS,
            SmartCategory.CAMERA,
            SmartCategory.PEOPLE,
            SmartCategory.DOCUMENTS,
            SmartCategory.SOCIAL,
            SmartCategory.NATURE,
            SmartCategory.PETS,
            SmartCategory.FOOD
        ).filter { it == SmartCategory.ALL || (categoryCounts[it] ?: 0) > 0 }
    }

    var pinchAccum by remember { mutableFloatStateOf(1f) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(gridColumns) {
                detectTransformGestures { _, _, zoom, _ ->
                    if (zoom != 1f) {
                        pinchAccum *= zoom
                        if (pinchAccum > 1.28f && gridColumns > 2) {
                            pinchAccum = 1f
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onGridColumnsChange(gridColumns - 1)
                        } else if (pinchAccum < 0.76f && gridColumns < 5) {
                            pinchAccum = 1f
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onGridColumnsChange(gridColumns + 1)
                        }
                    }
                }
            }
    ) {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(gridColumns),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = gap,
                end = gap,
                top = topPadding,
                bottom = bottomPadding
            ),
            horizontalArrangement = Arrangement.spacedBy(gap),
            verticalArrangement = Arrangement.spacedBy(gap)
        ) {
            // Quick 1-Tap Filter Bar (Screenshots, Camera, People, Docs...)
            if (showQuickFilters && config.showQuickFilterBar && selectedAlbum == null && quickChips.size > 1) {
                item(span = { GridItemSpan(gridColumns) }, contentType = "chips") {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp)
                    ) {
                        items(quickChips, key = { it.id }) { cat ->
                            val active = cat == selectedCategory
                            val count = categoryCounts[cat] ?: 0
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) accent else Color(0xFFF2F3F7))
                                    .clickable { onSelectCategory(cat) }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = cat.title,
                                    color = if (active) Color.White else AppleInkPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                                )
                                if (cat != SmartCategory.ALL) {
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "$count",
                                        color = if (active) Color.White.copy(alpha = 0.8f) else AppleInkSecondary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (photos.isEmpty()) {
                item(span = { GridItemSpan(gridColumns) }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 100.dp, horizontal = 32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF2F3F7)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                tint = AppleInkSecondary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = emptyTitle,
                            color = AppleInkPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = emptySubtitle,
                            color = AppleInkSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                items(
                    items = entries,
                    key = { entry ->
                        when (entry) {
                            is GridEntry.DateHeader -> entry.key
                            is GridEntry.PhotoTile -> entry.photo.id
                        }
                    },
                    span = { entry ->
                        when (entry) {
                            is GridEntry.DateHeader -> GridItemSpan(gridColumns)
                            is GridEntry.PhotoTile -> GridItemSpan(1)
                        }
                    },
                    contentType = { entry ->
                        when (entry) {
                            is GridEntry.DateHeader -> "header"
                            is GridEntry.PhotoTile -> "photo"
                        }
                    }
                ) { entry ->
                    when (entry) {
                        is GridEntry.DateHeader -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Bottom
                            ) {
                                Text(
                                    text = entry.label,
                                    color = AppleInkPrimary,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = (-0.4).sp
                                )
                                Text(
                                    text = "${entry.count}",
                                    color = AppleInkSecondary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        is GridEntry.PhotoTile -> {
                            val photo = entry.photo
                            val isSelected = photo.id in selectedPhotoIds
                            val imageRequest = remember(photo.id, decodePx) {
                                ImageRequest.Builder(context)
                                    .data(photo.uri)
                                    .size(decodePx)
                                    .precision(Precision.INEXACT)
                                    .crossfade(false)
                                    .build()
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(tileCorner))
                                    .background(Color(0xFFF2F2F7))
                                    .then(
                                        if (isSelected) Modifier.border(3.dp, accent, RoundedCornerShape(tileCorner))
                                        else Modifier
                                    )
                                    .combinedClickable(
                                        onClick = {
                                            if (selectionMode) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                onPhotoLongClick(photo.id)
                                            } else {
                                                onPhotoClick(entry.photoIndex)
                                            }
                                        },
                                        onLongClick = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            onPhotoLongClick(photo.id)
                                        }
                                    )
                            ) {
                                AsyncImage(
                                    model = imageRequest,
                                    contentDescription = photo.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )

                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(accent.copy(alpha = 0.18f))
                                    )
                                }

                                if (selectionMode) {
                                    Icon(
                                        imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = null,
                                        tint = if (isSelected) accent else Color.White,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(22.dp)
                                    )
                                }

                                if (!selectionMode && config.showGridBadges && (photo.isFavorite || photo.isScreenshot)) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .fillMaxWidth()
                                            .height(26.dp)
                                            .background(
                                                Brush.verticalGradient(
                                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.44f))
                                                )
                                            )
                                    )
                                }

                                if (!selectionMode && config.showGridBadges && photo.isScreenshot) {
                                    Icon(
                                        imageVector = Icons.Rounded.Screenshot,
                                        contentDescription = "Скриншот",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .align(Alignment.BottomStart)
                                            .padding(5.dp)
                                            .size(13.dp)
                                    )
                                }

                                if (!selectionMode && config.showGridBadges && photo.isFavorite) {
                                    Icon(
                                        imageVector = Icons.Rounded.Favorite,
                                        contentDescription = "Избранное",
                                        tint = Color(0xFFFF2D55),
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(5.dp)
                                            .size(14.dp)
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

@Composable
fun LiquidGlassFastScroller(
    photos: List<PhotoItem>,
    gridState: LazyGridState,
    topInset: Dp,
    bottomInset: Dp,
    config: GlassConfig,
    scrubberSlot: GlassSlotState?,
    modifier: Modifier = Modifier
) {
    if (photos.size < 24) return

    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var trackHeightPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var visible by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(0f) }

    val totalItems = gridState.layoutInfo.totalItemsCount.coerceAtLeast(1)
    val scrollFraction = (gridState.firstVisibleItemIndex.toFloat() / (totalItems - 1).coerceAtLeast(1))
        .coerceIn(0f, 1f)

    LaunchedEffect(gridState.isScrollInProgress, isDragging) {
        if (gridState.isScrollInProgress || isDragging) {
            visible = true
        } else {
            delay(1200)
            visible = false
        }
    }

    DisposableEffect(visible) {
        onDispose {
            if (!visible) scrubberSlot?.clear()
        }
    }

    val activeFraction = if (isDragging) dragFraction else scrollFraction
    val currentPhotoIndex = (activeFraction * (photos.size - 1)).roundToInt().coerceIn(0, photos.lastIndex)
    val dateBubbleText = remember(currentPhotoIndex, photos) {
        formatScrubberLabel(photos[currentPhotoIndex].effectiveTimestampMs)
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(top = topInset, bottom = bottomInset, end = 6.dp)
            .width(126.dp)
            .onSizeChanged { trackHeightPx = it.height.toFloat().coerceAtLeast(1f) },
        contentAlignment = Alignment.TopEnd
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val handleHeightPx = with(density) { 40.dp.toPx() }
            val usableTrack = (trackHeightPx - handleHeightPx).coerceAtLeast(1f)
            val yOffset = (usableTrack * activeFraction).roundToInt()

            Row(
                modifier = Modifier
                    .offset { IntOffset(0, yOffset) }
                    .pointerInput(photos.size, totalItems) {
                        detectVerticalDragGestures(
                            onDragStart = { isDragging = true },
                            onDragEnd = { isDragging = false },
                            onDragCancel = { isDragging = false },
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                val next = (dragFraction + dragAmount / usableTrack).coerceIn(0f, 1f)
                                dragFraction = next
                                val targetIdx = (next * (totalItems - 1)).roundToInt().coerceIn(0, totalItems - 1)
                                scope.launch {
                                    gridState.scrollToItem(targetIdx)
                                }
                            }
                        )
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiquidGlassSurface(
                    cornerRadius = 18.dp,
                    config = config,
                    slot = scrubberSlot
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dateBubbleText,
                            color = AppleInkPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(width = 10.dp, height = 2.dp)
                                    .clip(CircleShape)
                                    .background(AppleInkPrimary.copy(alpha = 0.75f))
                            )
                            Box(
                                modifier = Modifier
                                    .size(width = 10.dp, height = 2.dp)
                                    .clip(CircleShape)
                                    .background(AppleInkPrimary.copy(alpha = 0.75f))
                            )
                        }
                    }
                }
            }
        }
    }
}
