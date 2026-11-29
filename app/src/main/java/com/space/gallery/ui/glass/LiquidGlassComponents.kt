package com.space.gallery.ui.glass

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.space.gallery.data.GlassConfig
import com.space.gallery.data.SpaceTab
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

val AppleInkPrimary = Color(0xFF111318)
val AppleInkSecondary = Color(0xFF5A606E)

@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    config: GlassConfig = GlassConfig(),
    slot: GlassSlotState? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val density = LocalDensity.current
    val radiusPx = with(density) { cornerRadius.toPx() }
    val liveAgsl = slot != null && config.shaderEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    if (slot != null) {
        DisposableEffect(slot) {
            onDispose { slot.clear() }
        }
    }

    val slotMod = if (slot != null) {
        Modifier.registerGlassSlot(slot, cornerRadiusPx = radiusPx)
    } else {
        Modifier
    }

    val visualMod = if (liveAgsl) {
        Modifier.clip(shape)
    } else {
        Modifier
            .shadow(
                elevation = 16.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.08f),
                spotColor = Color.Black.copy(alpha = 0.14f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.95f),
                        Color(0xFFF5F7FC).copy(alpha = 0.90f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.White,
                        Color.Black.copy(alpha = 0.07f),
                        Color.White.copy(alpha = 0.92f)
                    )
                ),
                shape = shape
            )
    }

    Box(
        modifier = modifier
            .then(slotMod)
            .then(visualMod),
        content = content
    )
}

/**
 * Pure Icon-Only Apple iOS 26 / iOS 27 Floating Liquid Glass Bottom Dock:
 * Zero labels, bold crisp icons, draggable magnifying crystal lens, detached Search Orb.
 */
@Composable
fun AppleLiquidBottomDock(
    selectedTab: SpaceTab,
    onSelectTab: (SpaceTab) -> Unit,
    onOpenSearch: () -> Unit,
    onLongPressDock: () -> Unit,
    duplicateBadgeCount: Int,
    backdropState: LiquidGlassBackdropState,
    config: GlassConfig,
    modifier: Modifier = Modifier
) {
    val tabs = SpaceTab.entries
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val accent = config.accentTheme.color

    val dockHeight = config.dockHeightDp.dp
    val dockCorner = config.dockCornerDp.dp

    var barWidthPx by remember { mutableFloatStateOf(0f) }
    var barRectInRoot by remember { mutableStateOf(Rect.Zero) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(selectedTab.index.toFloat()) }

    LaunchedEffect(selectedTab, isDragging) {
        if (!isDragging) dragFraction = selectedTab.index.toFloat()
    }

    val animatedIndex by animateFloatAsState(
        targetValue = dragFraction,
        animationSpec = spring(
            dampingRatio = if (isDragging) Spring.DampingRatioNoBouncy else 0.56f,
            stiffness = if (isDragging) Spring.StiffnessHigh else Spring.StiffnessMediumLow
        ),
        label = "liquidLensPos"
    )

    val lensScaleX by animateFloatAsState(
        targetValue = if (isDragging) 1.24f else 1.0f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium),
        label = "lensScaleX"
    )

    val lensScaleY by animateFloatAsState(
        targetValue = if (isDragging) 1.18f else 1.0f,
        animationSpec = spring(dampingRatio = 0.48f, stiffness = Spring.StiffnessMedium),
        label = "lensScaleY"
    )

    val dragBoostAnim by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
        label = "lensDragBoost"
    )

    LaunchedEffect(animatedIndex, barRectInRoot, lensScaleX, lensScaleY, dragBoostAnim) {
        backdropState.lensDragBoost = dragBoostAnim
        backdropState.touchPower = dragBoostAnim
        if (barRectInRoot.width > 12f) {
            val padPx = with(density) { 4.dp.toPx() }
            val usableW = barRectInRoot.width - padPx * 2f
            val slotW = usableW / tabs.size
            val lensW = slotW * lensScaleX
            val lensH = (barRectInRoot.height - padPx * 2f) * lensScaleY
            val cx = barRectInRoot.left + padPx + (animatedIndex + 0.5f) * slotW
            val cy = barRectInRoot.center.y
            backdropState.slot1Lens.rect = Rect(
                left = cx - lensW * 0.5f,
                top = cy - lensH * 0.5f,
                right = cx + lensW * 0.5f,
                bottom = cy + lensH * 0.5f
            )
            backdropState.slot1Lens.radiusPx = lensH * 0.5f
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            backdropState.slot0TabBar.clear()
            backdropState.slot1Lens.clear()
            backdropState.slot2SearchOrb.clear()
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .weight(1f)
                .height(dockHeight)
                .onGloballyPositioned { coords ->
                    barWidthPx = coords.size.width.toFloat()
                    barRectInRoot = coords.boundsInRoot()
                }
                .pointerInput(tabs.size) {
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            backdropState.touchPosition = Offset(
                                barRectInRoot.left + offset.x,
                                barRectInRoot.top + offset.y
                            )
                            if (barWidthPx > 0f) {
                                dragFraction = ((offset.x / barWidthPx) * tabs.size - 0.5f)
                                    .coerceIn(0f, (tabs.size - 1).toFloat())
                            }
                        },
                        onDragEnd = {
                            isDragging = false
                            val target = dragFraction.roundToInt().coerceIn(0, tabs.lastIndex)
                            dragFraction = target.toFloat()
                            if (tabs[target] != selectedTab) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onSelectTab(tabs[target])
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            dragFraction = selectedTab.index.toFloat()
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            backdropState.touchPosition = Offset(
                                barRectInRoot.left + change.position.x,
                                barRectInRoot.top + change.position.y
                            )
                            if (barWidthPx > 0f) {
                                val prevSnap = dragFraction.roundToInt()
                                val raw = (change.position.x / barWidthPx) * tabs.size - 0.5f
                                val clamped = when {
                                    raw < 0f -> raw * 0.25f
                                    raw > (tabs.size - 1) -> (tabs.size - 1) + (raw - (tabs.size - 1)) * 0.25f
                                    else -> raw
                                }
                                dragFraction = clamped
                                val nextSnap = clamped.roundToInt().coerceIn(0, tabs.lastIndex)
                                if (nextSnap != prevSnap) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(tabs[nextSnap])
                                }
                            }
                        }
                    )
                },
            cornerRadius = dockCorner,
            config = config,
            slot = backdropState.slot0TabBar
        ) {
            val liveAgsl = config.shaderEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

            if (barWidthPx > 0f) {
                val padPx = with(density) { 4.dp.toPx() }
                val slotW = (barWidthPx - padPx * 2f) / tabs.size
                val lensX = (padPx + animatedIndex * slotW).roundToInt()
                Box(
                    modifier = Modifier
                        .offset { IntOffset(lensX, 0) }
                        .padding(vertical = 4.dp)
                        .width(with(density) { slotW.toDp() })
                        .fillMaxHeight()
                        .graphicsLayer {
                            scaleX = lensScaleX
                            scaleY = lensScaleY
                        }
                        .clip(CircleShape)
                        .background(
                            if (liveAgsl) Color.White.copy(alpha = if (isDragging) 0.08f else 0.36f)
                            else accent.copy(alpha = 0.14f)
                        )
                        .border(
                            width = 0.8.dp,
                            color = Color.White.copy(alpha = if (isDragging) 0.92f else 0.65f),
                            shape = CircleShape
                        )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val distFromLens = abs(animatedIndex - tab.index.toFloat())
                    val lensFocus = (1f - distFromLens).coerceIn(0f, 1f)
                    val isSelected = tab == selectedTab
                    val iconScale = 0.96f + lensFocus * (if (isDragging) 0.26f else 0.14f)

                    val iconColor = when {
                        isSelected && tab == SpaceTab.FAVORITES -> Color(0xFFFF2D55)
                        isSelected -> accent
                        else -> AppleInkPrimary.copy(alpha = 0.78f)
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .pointerInput(tab) {
                                detectTapGestures(
                                    onTap = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onSelectTab(tab)
                                    },
                                    onLongPress = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onLongPressDock()
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                        ) {
                            Icon(
                                imageVector = tabIcon(tab),
                                contentDescription = tab.label,
                                tint = iconColor,
                                modifier = Modifier.size(24.dp)
                            )
                            if (tab == SpaceTab.DUPLICATES && duplicateBadgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 7.dp, y = (-3).dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFF3B30))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = if (duplicateBadgeCount > 99) "99+" else "$duplicateBadgeCount",
                                        color = Color.White,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 9.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Detached Circular Search Orb
        LiquidGlassSurface(
            modifier = Modifier
                .size(dockHeight)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenSearch()
                },
            cornerRadius = dockCorner,
            config = config,
            slot = backdropState.slot2SearchOrb
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Поиск",
                    tint = AppleInkPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

/**
 * Multi-Select Floating Liquid Glass Action Bar (appears on long-press of any photo!).
 */
@Composable
fun MultiSelectLiquidBar(
    selectedCount: Int,
    onCancel: () -> Unit,
    onFavoriteAll: () -> Unit,
    onShareAll: () -> Unit,
    onDeleteAll: () -> Unit,
    backdropState: LiquidGlassBackdropState,
    config: GlassConfig,
    modifier: Modifier = Modifier
) {
    val accent = config.accentTheme.color

    DisposableEffect(Unit) {
        onDispose {
            backdropState.slot0TabBar.clear()
            backdropState.slot2SearchOrb.clear()
        }
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        LiquidGlassSurface(
            modifier = Modifier
                .size(58.dp)
                .clickable { onCancel() },
            cornerRadius = 29.dp,
            config = config,
            slot = backdropState.slot2SearchOrb
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Отмена",
                    tint = AppleInkPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        LiquidGlassSurface(
            modifier = Modifier
                .weight(1f)
                .height(58.dp),
            cornerRadius = 29.dp,
            config = config,
            slot = backdropState.slot0TabBar
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Выбрано: $selectedCount",
                    color = AppleInkPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onShareAll() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.IosShare,
                            contentDescription = "Поделиться",
                            tint = accent,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onFavoriteAll() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "В избранное",
                            tint = Color(0xFFFF2D55),
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable { onDeleteAll() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "В корзину",
                            tint = Color(0xFFFF3B30),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun tabIcon(tab: SpaceTab): ImageVector = when (tab) {
    SpaceTab.LIBRARY -> Icons.Rounded.PhotoLibrary
    SpaceTab.COLLECTIONS -> Icons.Rounded.AutoAwesomeMosaic
    SpaceTab.DUPLICATES -> Icons.Rounded.FilterNone
    SpaceTab.FAVORITES -> Icons.Rounded.Favorite
}

data class GlassMenuItem(
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val icon: ImageVector? = null,
    val checked: Boolean = false,
    val isSectionDivider: Boolean = false
)

@Composable
fun LiquidGlassDropdown(
    expanded: Boolean,
    items: List<GlassMenuItem>,
    onSelect: (GlassMenuItem) -> Unit,
    onDismiss: () -> Unit,
    backdropState: LiquidGlassBackdropState,
    config: GlassConfig,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val accent = config.accentTheme.color

    AnimatedVisibility(
        visible = expanded,
        enter = fadeIn() + scaleIn(
            initialScale = 0.82f,
            transformOrigin = TransformOrigin(0.92f, 0.04f),
            animationSpec = spring(dampingRatio = 0.66f, stiffness = Spring.StiffnessMedium)
        ),
        exit = fadeOut() + scaleOut(
            targetScale = 0.88f,
            transformOrigin = TransformOrigin(0.92f, 0.04f)
        ),
        modifier = modifier
    ) {
        LiquidGlassSurface(
            modifier = Modifier.width(248.dp),
            cornerRadius = 26.dp,
            config = config,
            slot = backdropState.slot5Floating
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                items.forEach { item ->
                    if (item.isSectionDivider) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 5.dp)
                                .height(0.6.dp)
                                .background(Color.Black.copy(alpha = 0.10f))
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 7.dp, vertical = 1.5.dp)
                                .clip(RoundedCornerShape(17.dp))
                                .background(
                                    if (item.checked) accent.copy(alpha = 0.12f) else Color.Transparent
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(item)
                                    onDismiss()
                                }
                                .padding(horizontal = 13.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (item.icon != null) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = if (item.checked) accent else AppleInkPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(11.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    color = if (item.checked) accent else AppleInkPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = if (item.checked) FontWeight.SemiBold else FontWeight.Medium
                                )
                                if (item.subtitle != null) {
                                    Text(
                                        text = item.subtitle,
                                        color = AppleInkSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            if (item.checked) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LiquidGlassSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueDisplay: String,
    accentColor: Color = Color(0xFF007AFF),
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragging by remember { mutableStateOf(false) }
    var overStretch by remember { mutableFloatStateOf(0f) }
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val normalized = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start))
        .coerceIn(0f, 1f)

    val thumbWidth by animateDpAsState(
        targetValue = if (dragging) 44.dp else 28.dp,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
        label = "dropletW"
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (dragging) 30.dp else 21.dp,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
        label = "dropletH"
    )
    val trackStretch by animateFloatAsState(
        targetValue = if (dragging) overStretch else 0f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = Spring.StiffnessMedium),
        label = "rubberStretch"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = AppleInkPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueDisplay,
                color = AppleInkSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .graphicsLayer {
                    scaleX = 1f + abs(trackStretch) * 0.03f
                    translationX = trackStretch * 7f
                }
                .onGloballyPositioned { trackWidthPx = it.size.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(valueRange) {
                    detectTapGestures { offset ->
                        val frac = (offset.x / trackWidthPx).coerceIn(0f, 1f)
                        onValueChange(valueRange.start + frac * (valueRange.endInclusive - valueRange.start))
                    }
                }
                .pointerInput(valueRange) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            overStretch = 0f
                        },
                        onDragCancel = {
                            dragging = false
                            overStretch = 0f
                        },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val raw = change.position.x / trackWidthPx
                            overStretch = when {
                                raw < 0f -> raw.coerceAtLeast(-1f)
                                raw > 1f -> (raw - 1f).coerceAtMost(1f)
                                else -> 0f
                            }
                            val frac = raw.coerceIn(0f, 1f)
                            onValueChange(valueRange.start + frac * (valueRange.endInclusive - valueRange.start))
                        }
                    )
                },
            contentAlignment = Alignment.CenterStart
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (dragging) 9.dp else 6.dp)
            ) {
                val r = size.height * 0.5f
                drawRoundRect(
                    color = Color.Black.copy(alpha = 0.09f),
                    cornerRadius = CornerRadius(r, r)
                )
                drawRoundRect(
                    color = accentColor,
                    size = size.copy(width = (size.width * normalized).coerceAtLeast(r * 2f)),
                    cornerRadius = CornerRadius(r, r)
                )
            }

            val density = LocalDensity.current
            val thumbPx = with(density) { thumbWidth.toPx() }
            val xPos = ((trackWidthPx - thumbPx) * normalized + sign(trackStretch) * abs(trackStretch) * 6f)
                .roundToInt()
                .coerceIn(0, (trackWidthPx - thumbPx).roundToInt().coerceAtLeast(0))

            Box(
                modifier = Modifier
                    .offset { IntOffset(xPos, 0) }
                    .size(width = thumbWidth, height = thumbHeight)
                    .shadow(4.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (dragging) Color.White.copy(alpha = 0.55f) else Color.White)
                    .border(
                        width = 1.2.dp,
                        color = if (dragging) accentColor.copy(alpha = 0.6f) else Color.Black.copy(alpha = 0.08f),
                        shape = RoundedCornerShape(16.dp)
                    )
            )
        }
    }
}

@Composable
fun LiquidGlassToggle(
    checked: Boolean,
    accentColor: Color = Color(0xFF34C759),
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    var pressed by remember { mutableStateOf(false) }

    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 25.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "toggleX"
    )
    val thumbW by animateDpAsState(
        targetValue = if (pressed) 32.dp else 24.dp,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "toggleW"
    )

    Box(
        modifier = modifier
            .size(width = 56.dp, height = 30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(if (checked) accentColor else Color.Black.copy(alpha = 0.11f))
            .pointerInput(checked) {
                detectTapGestures(
                    onPress = {
                        pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCheckedChange(!checked)
                    }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = if (checked && pressed) 19.dp else thumbOffset)
                .size(width = thumbW, height = 24.dp)
                .shadow(3.dp, RoundedCornerShape(12.dp))
                .clip(RoundedCornerShape(12.dp))
                .background(if (pressed) Color.White.copy(alpha = 0.72f) else Color.White)
        )
    }
}
