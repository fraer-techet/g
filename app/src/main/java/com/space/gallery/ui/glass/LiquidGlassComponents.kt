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
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterNone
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

/**
 * Pure Apple Liquid Glass Container.
 *
 * When `slot != null` on Android 13+, the AGSL GPU shader renders the true refraction,
 * RGB dispersion, contact shadow, and Fresnel rim directly on the live pixels underneath —
 * so this container stays CRYSTAL CLEAR with zero muddy tint covering the optics!
 * On Android 10–12 or modal sheets (`slot == null`), renders a refined translucent Apple fallback.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    config: GlassConfig = GlassConfig(),
    slot: GlassSlotState? = null,
    modalFallbackColor: Color = Color(0xFF14161E),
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
        // Ultra-subtle optical polish only — let the GPU AGSL refraction shine 100% unobstructed!
        Modifier.clip(shape)
    } else {
        val borderBrush = Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.42f),
                Color.White.copy(alpha = 0.08f),
                Color.White.copy(alpha = 0.04f),
                Color.White.copy(alpha = 0.24f)
            )
        )
        Modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.14f),
                        modalFallbackColor.copy(alpha = 0.84f)
                    )
                )
            )
            .border(1.dp, borderBrush, shape)
    }

    Box(
        modifier = modifier
            .then(slotMod)
            .then(visualMod),
        content = content
    )
}

/**
 * Signature iOS 26 / iOS 27 Split Bottom Navigation:
 * Left: Floating Liquid Glass Tab Bar with physically draggable crystal magnifying lens.
 * Right: Detached Floating Circular Liquid Glass Search Orb.
 */
@Composable
fun AppleLiquidBottomDock(
    selectedTab: SpaceTab,
    onSelectTab: (SpaceTab) -> Unit,
    onOpenSearch: () -> Unit,
    onLongPressDock: () -> Unit,
    duplicateBadgeCount: Int,
    compactMode: Boolean,
    backdropState: LiquidGlassBackdropState,
    config: GlassConfig,
    modifier: Modifier = Modifier
) {
    val tabs = SpaceTab.entries
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    val dockHeight by animateDpAsState(
        targetValue = if (compactMode) 54.dp else 64.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
        label = "dockHeight"
    )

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
            dampingRatio = if (isDragging) Spring.DampingRatioNoBouncy else 0.58f,
            stiffness = if (isDragging) Spring.StiffnessHigh else Spring.StiffnessMediumLow
        ),
        label = "liquidLensPos"
    )

    val lensScaleX by animateFloatAsState(
        targetValue = if (isDragging) 1.18f else 1.0f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
        label = "lensScaleX"
    )

    val lensScaleY by animateFloatAsState(
        targetValue = if (isDragging) 1.14f else 1.0f,
        animationSpec = spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
        label = "lensScaleY"
    )

    val dragBoostAnim by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMedium),
        label = "lensDragBoost"
    )

    // Sync exact Draggable Liquid Lens coordinates directly to AGSL GPU slot1Lens at 120 FPS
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
        // LEFT: Floating Liquid Glass Tab Bar Pill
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
                                // Elastic rubber-band beyond edges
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
            cornerRadius = 32.dp,
            config = config,
            slot = backdropState.slot0TabBar
        ) {
            val liveAgsl = config.shaderEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

            // Fallback visual lens only when AGSL is disabled / older Android
            if (!liveAgsl && barWidthPx > 0f) {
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
                        .clip(RoundedCornerShape(28.dp))
                        .background(Color.White.copy(alpha = 0.20f))
                        .border(1.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(28.dp))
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
                    val iconScale = 0.94f + lensFocus * (if (isDragging) 0.22f else 0.10f)
                    val tintAlpha = 0.62f + lensFocus * 0.38f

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
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                            }
                        ) {
                            Box {
                                Icon(
                                    imageVector = tabIcon(tab),
                                    contentDescription = tab.label,
                                    tint = if (isSelected && tab == SpaceTab.FAVORITES)
                                        Color(0xFFFF6482)
                                    else
                                        Color.White.copy(alpha = tintAlpha),
                                    modifier = Modifier.size(if (compactMode) 22.dp else 21.dp)
                                )
                                if (tab == SpaceTab.DUPLICATES && duplicateBadgeCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .offset(x = 8.dp, y = (-4).dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFFF453A))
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
                            if (!compactMode) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = tab.label,
                                    color = Color.White.copy(alpha = tintAlpha),
                                    fontSize = 10.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // RIGHT: Detached Floating Circular Liquid Glass Search Orb (Iconic iOS 26/27!)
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
            cornerRadius = 32.dp,
            config = config,
            slot = backdropState.slot2SearchOrb
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Поиск",
                    tint = Color.White,
                    modifier = Modifier.size(23.dp)
                )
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

/**
 * True AGSL-refracted Apple iOS 26 / iOS 27 Liquid Glass Dropdown Menu.
 * Morphs out from the top-right glass button with spring physics and bends photos behind it!
 */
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
                                .background(Color.White.copy(alpha = 0.18f))
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 7.dp, vertical = 1.5.dp)
                                .clip(RoundedCornerShape(17.dp))
                                .background(
                                    if (item.checked) Color.White.copy(alpha = 0.16f) else Color.Transparent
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
                                    tint = Color.White.copy(alpha = 0.92f),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(11.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    color = Color.White,
                                    fontSize = 14.sp,
                                    fontWeight = if (item.checked) FontWeight.SemiBold else FontWeight.Medium
                                )
                                if (item.subtitle != null) {
                                    Text(
                                        text = item.subtitle,
                                        color = Color.White.copy(alpha = 0.58f),
                                        fontSize = 11.sp
                                    )
                                }
                            }
                            if (item.checked) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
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

/**
 * Interactive Apple iOS 26 Liquid Glass Droplet Slider with expanding transparent crystal thumb
 * and elastic rubber-band stretch past track edges.
 */
@Composable
fun LiquidGlassSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    valueDisplay: String,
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
        targetValue = if (dragging) 30.dp else 20.dp,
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
                color = Color.White.copy(alpha = 0.90f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueDisplay,
                color = Color.White.copy(alpha = 0.56f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(7.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .graphicsLayer {
                    scaleX = 1f + abs(trackStretch) * 0.035f
                    translationX = trackStretch * 8f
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
                    .height(if (dragging) 10.dp else 7.dp)
            ) {
                val r = size.height * 0.5f
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.16f),
                    cornerRadius = CornerRadius(r, r)
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.White.copy(alpha = 0.72f), Color.White)
                    ),
                    size = size.copy(width = (size.width * normalized).coerceAtLeast(r * 2f)),
                    cornerRadius = CornerRadius(r, r)
                )
            }

            val density = LocalDensity.current
            val thumbPx = with(density) { thumbWidth.toPx() }
            val xPos = ((trackWidthPx - thumbPx) * normalized + sign(trackStretch) * abs(trackStretch) * 6f)
                .roundToInt()
                .coerceIn(0, (trackWidthPx - thumbPx).roundToInt().coerceAtLeast(0))

            // Transparent Liquid Droplet Lens Thumb when dragged!
            Box(
                modifier = Modifier
                    .offset { IntOffset(xPos, 0) }
                    .size(width = thumbWidth, height = thumbHeight)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = if (dragging) {
                                listOf(Color.White.copy(alpha = 0.34f), Color.White.copy(alpha = 0.08f))
                            } else {
                                listOf(Color.White, Color(0xFFE6EAF2))
                            }
                        )
                    )
                    .border(
                        width = if (dragging) 1.4.dp else 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                Color.White.copy(alpha = 0.95f),
                                Color.White.copy(alpha = 0.25f),
                                Color.White.copy(alpha = 0.72f)
                            )
                        ),
                        shape = RoundedCornerShape(16.dp)
                    )
            )
        }
    }
}

/**
 * Interactive Apple iOS 26 Liquid Glass Toggle Switch (morphs into crystal droplet on press).
 */
@Composable
fun LiquidGlassToggle(
    checked: Boolean,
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
            .background(
                if (checked) Color(0xFF30D158) else Color.White.copy(alpha = 0.16f)
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (checked) 0.5f else 0.22f),
                shape = RoundedCornerShape(15.dp)
            )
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
                .clip(RoundedCornerShape(12.dp))
                .background(
                    if (pressed) Color.White.copy(alpha = 0.35f) else Color.White
                )
                .border(
                    width = if (pressed) 1.3.dp else 0.dp,
                    color = Color.White.copy(alpha = 0.9f),
                    shape = RoundedCornerShape(12.dp)
                )
        )
    }
}
