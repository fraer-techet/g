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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.PhotoLibrary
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
import kotlin.math.roundToInt

/**
 * Specular border + subtle translucent obsidian glass fill.
 * On Android 13+ when placed over a LiquidGlassBackdrop, the background stays almost crystal clear
 * so the real AGSL refraction shines straight through.
 */
@Composable
fun LiquidGlassSurface(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 28.dp,
    config: GlassConfig = GlassConfig(),
    overShaderBackdrop: Boolean = false,
    tintColor: Color = Color(0xFF0E1016),
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val hasAgsl = overShaderBackdrop && config.shaderEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    val fillAlpha = if (hasAgsl) {
        (config.tintAlpha * 0.35f).coerceIn(0.03f, 0.25f)
    } else {
        (0.68f + config.tintAlpha * 0.45f).coerceIn(0.62f, 0.90f)
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(
            Color.White.copy(alpha = (0.38f * config.specularStrength + 0.14f).coerceIn(0.15f, 0.65f)),
            Color.White.copy(alpha = 0.06f),
            Color.White.copy(alpha = 0.03f),
            Color.White.copy(alpha = (0.20f * config.specularStrength + 0.06f).coerceIn(0.08f, 0.38f))
        ),
        start = Offset(0f, 0f),
        end = Offset(500f, 500f)
    )

    Box(
        modifier = modifier
            .shadow(
                elevation = 18.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.6f),
                spotColor = Color.Black.copy(alpha = 0.75f)
            )
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (hasAgsl) 0.07f else 0.10f),
                        tintColor.copy(alpha = fillAlpha)
                    )
                )
            )
            .border(width = 1.dp, brush = borderBrush, shape = shape),
        content = content
    )
}

/**
 * Apple iOS 26 / iOS 27 Floating Liquid Glass Tab Bar with physically draggable liquid lens,
 * spring stretch deformation, haptic detents, and live AGSL lens coordinate reporting.
 */
@Composable
fun LiquidGlassTabBar(
    selectedTab: SpaceTab,
    onSelectTab: (SpaceTab) -> Unit,
    duplicateBadgeCount: Int,
    backdropState: LiquidGlassBackdropState,
    config: GlassConfig,
    modifier: Modifier = Modifier
) {
    val tabs = SpaceTab.entries
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    var barWidthPx by remember { mutableFloatStateOf(0f) }
    var barRectInRoot by remember { mutableStateOf(Rect.Zero) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(selectedTab.index.toFloat()) }

    LaunchedEffect(selectedTab, isDragging) {
        if (!isDragging) {
            dragFraction = selectedTab.index.toFloat()
        }
    }

    val animatedIndex by animateFloatAsState(
        targetValue = dragFraction,
        animationSpec = spring(
            dampingRatio = if (isDragging) Spring.DampingRatioNoBouncy else 0.62f,
            stiffness = if (isDragging) Spring.StiffnessHigh else Spring.StiffnessMediumLow
        ),
        label = "liquidLensIndex"
    )

    val lensScaleX by animateFloatAsState(
        targetValue = if (isDragging) 1.12f else 1.0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "lensScaleX"
    )

    val lensScaleY by animateFloatAsState(
        targetValue = if (isDragging) 1.08f else 1.0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "lensScaleY"
    )

    val touchGlow by animateFloatAsState(
        targetValue = if (isDragging) 1f else 0f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "touchGlow"
    )

    // Keep AGSL shader lens rect perfectly synced at 120 FPS
    LaunchedEffect(animatedIndex, barRectInRoot, lensScaleX, lensScaleY, touchGlow) {
        backdropState.touchPower = touchGlow
        if (barRectInRoot.width > 10f) {
            val paddingPx = with(density) { 5.dp.toPx() }
            val usableW = barRectInRoot.width - paddingPx * 2f
            val slotW = usableW / tabs.size
            val lensW = slotW * lensScaleX
            val lensH = (barRectInRoot.height - paddingPx * 2f) * lensScaleY
            val centerX = barRectInRoot.left + paddingPx + (animatedIndex + 0.5f) * slotW
            val centerY = barRectInRoot.center.y
            backdropState.lensRect = Rect(
                left = centerX - lensW / 2f,
                top = centerY - lensH / 2f,
                right = centerX + lensW / 2f,
                bottom = centerY + lensH / 2f
            )
        }
    }

    LiquidGlassSurface(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .onGloballyPositioned { coords ->
                barWidthPx = coords.size.width.toFloat()
                val rect = coords.boundsInRoot()
                barRectInRoot = rect
                backdropState.tabBarRect = rect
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
                            val idx = ((offset.x / barWidthPx) * tabs.size - 0.5f)
                                .coerceIn(0f, (tabs.size - 1).toFloat())
                            dragFraction = idx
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
                            val nextVal = ((change.position.x / barWidthPx) * tabs.size - 0.5f)
                                .coerceIn(-0.18f, (tabs.size - 1) + 0.18f)
                            dragFraction = nextVal
                            val nextSnap = nextVal.roundToInt().coerceIn(0, tabs.lastIndex)
                            if (nextSnap != prevSnap) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectTab(tabs[nextSnap])
                            }
                        }
                    }
                )
            },
        cornerRadius = 34.dp,
        config = config,
        overShaderBackdrop = true
    ) {
        val innerPad = 5.dp
        val paddingPx = with(density) { innerPad.toPx() }
        val usableWidthPx = (barWidthPx - paddingPx * 2f).coerceAtLeast(1f)
        val slotWidthPx = usableWidthPx / tabs.size

        // Draggable Liquid Lens Overlay (specular rim + magnifying glow)
        if (barWidthPx > 0f) {
            val lensOffsetX = (paddingPx + animatedIndex * slotWidthPx).roundToInt()
            val lensWidthDp = with(density) { slotWidthPx.toDp() }

            Box(
                modifier = Modifier
                    .offset { IntOffset(lensOffsetX, 0) }
                    .padding(vertical = innerPad)
                    .width(lensWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        scaleX = lensScaleX
                        scaleY = lensScaleY
                    }
                    .clip(RoundedCornerShape(29.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDragging) 0.24f else 0.17f),
                                Color.White.copy(alpha = if (isDragging) 0.10f else 0.06f)
                            )
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isDragging) 0.72f else 0.50f),
                                Color.White.copy(alpha = 0.08f),
                                Color.White.copy(alpha = 0.30f)
                            )
                        ),
                        shape = RoundedCornerShape(29.dp)
                    )
            )
        }

        // Tab Items
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = innerPad),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEach { tab ->
                val isSelected = tab == selectedTab
                val icon = tabIcon(tab)
                val contentAlpha by animateFloatAsState(
                    targetValue = if (isSelected) 1f else 0.58f,
                    label = "tabAlpha"
                )
                val iconScale by animateFloatAsState(
                    targetValue = if (isSelected) 1.08f else 0.96f,
                    animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
                    label = "tabScale"
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectTab(tab)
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
                                imageVector = icon,
                                contentDescription = tab.label,
                                tint = Color.White.copy(alpha = contentAlpha),
                                modifier = Modifier.size(22.dp)
                            )
                            if (tab == SpaceTab.DUPLICATES && duplicateBadgeCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 8.dp, y = (-4).dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFFB7185))
                                        .padding(horizontal = 4.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = if (duplicateBadgeCount > 99) "99+" else "$duplicateBadgeCount",
                                        color = Color.Black,
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 9.sp
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            color = Color.White.copy(alpha = contentAlpha),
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

private fun tabIcon(tab: SpaceTab): ImageVector = when (tab) {
    SpaceTab.FEED -> Icons.Rounded.PhotoLibrary
    SpaceTab.SMART -> Icons.Rounded.AutoAwesome
    SpaceTab.DUPLICATES -> Icons.Rounded.FilterNone
    SpaceTab.FAVORITES -> Icons.Rounded.Favorite
}

/**
 * Floating iOS 26/27 Liquid Glass Dropdown Menu with spring morph entrance.
 */
@Composable
fun <T> LiquidGlassDropdownMenu(
    expanded: Boolean,
    items: List<T>,
    selectedItem: T,
    itemLabel: (T) -> String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    config: GlassConfig,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    AnimatedVisibility(
        visible = expanded,
        enter = fadeIn() + scaleIn(
            initialScale = 0.86f,
            transformOrigin = TransformOrigin(1f, 0f),
            animationSpec = spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium)
        ),
        exit = fadeOut() + scaleOut(
            targetScale = 0.9f,
            transformOrigin = TransformOrigin(1f, 0f)
        ),
        modifier = modifier
    ) {
        LiquidGlassSurface(
            modifier = Modifier.width(220.dp),
            cornerRadius = 22.dp,
            config = config,
            overShaderBackdrop = false,
            tintColor = Color(0xFF10121A)
        ) {
            Column(modifier = Modifier.padding(vertical = 6.dp)) {
                items.forEach { item ->
                    val active = item == selectedItem
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(if (active) Color.White.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = itemLabel(item),
                            color = if (active) Color.White else Color.White.copy(alpha = 0.78f),
                            fontSize = 14.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                        )
                        if (active) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Interactive Liquid Glass Slider with expanding transparent droplet lens thumb
 * and rubber-band overscroll feel at track edges.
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
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val normalized = ((value - valueRange.start) / (valueRange.endInclusive - valueRange.start))
        .coerceIn(0f, 1f)

    val thumbWidth by animateDpAsState(
        targetValue = if (dragging) 38.dp else 26.dp,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "thumbW"
    )
    val thumbHeight by animateDpAsState(
        targetValue = if (dragging) 28.dp else 20.dp,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = Spring.StiffnessMedium),
        label = "thumbH"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = valueDisplay,
                color = Color.White.copy(alpha = 0.55f),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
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
                        onDragEnd = { dragging = false },
                        onDragCancel = { dragging = false },
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val frac = (change.position.x / trackWidthPx).coerceIn(0f, 1f)
                            onValueChange(valueRange.start + frac * (valueRange.endInclusive - valueRange.start))
                        }
                    )
                },
            contentAlignment = Alignment.CenterStart
        ) {
            // Track
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
            ) {
                val r = size.height / 2f
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.14f),
                    cornerRadius = CornerRadius(r, r)
                )
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.White.copy(alpha = 0.65f), Color.White)
                    ),
                    size = size.copy(width = (size.width * normalized).coerceAtLeast(r * 2f)),
                    cornerRadius = CornerRadius(r, r)
                )
            }

            // Glass Droplet Lens Thumb
            val density = LocalDensity.current
            val thumbPx = with(density) { thumbWidth.toPx() }
            val xPos = ((trackWidthPx - thumbPx) * normalized).roundToInt().coerceAtLeast(0)

            Box(
                modifier = Modifier
                    .offset { IntOffset(xPos, 0) }
                    .size(width = thumbWidth, height = thumbHeight)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = if (dragging) {
                                listOf(Color.White.copy(alpha = 0.36f), Color.White.copy(alpha = 0.12f))
                            } else {
                                listOf(Color.White, Color(0xFFDDE2EC))
                            }
                        )
                    )
                    .border(
                        width = 1.2.dp,
                        color = Color.White.copy(alpha = if (dragging) 0.85f else 0.95f),
                        shape = RoundedCornerShape(14.dp)
                    )
            )
        }
    }
}

/**
 * Interactive Liquid Glass Toggle Switch.
 */
@Composable
fun LiquidGlassToggle(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 24.dp else 3.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = Spring.StiffnessMedium),
        label = "toggleThumb"
    )

    Box(
        modifier = modifier
            .size(width = 52.dp, height = 30.dp)
            .clip(RoundedCornerShape(15.dp))
            .background(
                if (checked) Color.White.copy(alpha = 0.90f)
                else Color.White.copy(alpha = 0.14f)
            )
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = if (checked) 0.95f else 0.22f),
                shape = RoundedCornerShape(15.dp)
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(!checked)
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(24.dp)
                .clip(CircleShape)
                .background(if (checked) Color(0xFF0A0B0F) else Color.White)
        )
    }
}
