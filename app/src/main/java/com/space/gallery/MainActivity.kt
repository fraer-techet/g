package com.space.gallery

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Screenshot
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.space.gallery.data.PhotoItem
import com.space.gallery.data.SmartCategory
import com.space.gallery.data.SortOrder
import com.space.gallery.data.SpaceTab
import com.space.gallery.ui.glass.AppleInkPrimary
import com.space.gallery.ui.glass.AppleInkSecondary
import com.space.gallery.ui.glass.AppleLiquidBottomDock
import com.space.gallery.ui.glass.GlassMenuItem
import com.space.gallery.ui.glass.LiquidGlassDropdown
import com.space.gallery.ui.glass.LiquidGlassSurface
import com.space.gallery.ui.glass.MultiSelectLiquidBar
import com.space.gallery.ui.glass.liquidGlassBackdrop
import com.space.gallery.ui.glass.rememberLiquidGlassBackdropState
import com.space.gallery.ui.screens.DuplicatesScreen
import com.space.gallery.ui.screens.GlassSettingsOverlay
import com.space.gallery.ui.screens.LiquidGlassFastScroller
import com.space.gallery.ui.screens.PhotoGridFeed
import com.space.gallery.ui.screens.PhotoViewerScreen
import com.space.gallery.ui.screens.SmartSpaceScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    background = Color.White,
                    surface = Color.White,
                    primary = Color(0xFF007AFF),
                    onPrimary = Color.White,
                    onBackground = AppleInkPrimary,
                    onSurface = AppleInkPrimary
                )
            ) {
                SpaceGalleryApp()
            }
        }
    }
}

@Composable
private fun SpaceGalleryApp(vm: SpaceViewModel = viewModel()) {
    val context = LocalContext.current
    val state by vm.uiState.collectAsState()
    val backdropState = rememberLiquidGlassBackdropState()
    val accent = state.glassConfig.accentTheme.color

    val libraryGridState = rememberLazyGridState()
    val favoritesGridState = rememberLazyGridState()

    var menuExpanded by remember { mutableStateOf(false) }
    var glassSettingsOpen by remember { mutableStateOf(false) }
    var pendingDeleteIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val selectionActive = state.selectedGridPhotoIds.isNotEmpty()

    BackHandler(enabled = selectionActive || state.isSearchActive || state.selectedAlbum != null || state.selectedCategory != SmartCategory.ALL) {
        when {
            selectionActive -> vm.clearGridSelection()
            state.isSearchActive -> vm.setSearchActive(false)
            state.selectedAlbum != null || state.selectedCategory != SmartCategory.ALL -> vm.clearLibraryFilter()
        }
    }

    val requiredPermissions = remember {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES
            )
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    fun checkMediaPermission(): Boolean {
        val primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        val partial = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
        return primary || partial
    }

    var hasPermission by remember { mutableStateOf(checkMediaPermission()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermission = checkMediaPermission()
        if (hasPermission) vm.loadGallery()
    }

    val trashLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && pendingDeleteIds.isNotEmpty()) {
            vm.onPhotosDeleted(pendingDeleteIds)
        }
        pendingDeleteIds = emptySet()
    }

    fun requestTrashPhotos(photos: List<PhotoItem>) {
        if (photos.isEmpty()) return
        val ids = photos.map { it.id }.toSet()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            pendingDeleteIds = ids
            val pi = MediaStore.createTrashRequest(context.contentResolver, photos.map { it.uri }, true)
            trashLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
        } else {
            photos.forEach { p ->
                try {
                    context.contentResolver.delete(p.uri, null, null)
                } catch (_: Exception) {
                }
            }
            vm.onPhotosDeleted(ids)
        }
    }

    fun shareMultiplePhotos(photos: List<PhotoItem>) {
        if (photos.isEmpty()) return
        val uris = ArrayList<Uri>(photos.map { it.uri })
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                type = "image/*"
                putExtra(Intent.EXTRA_STREAM, uris[0])
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                type = "image/*"
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        context.startActivity(Intent.createChooser(intent, "Поделиться фото"))
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) vm.loadGallery()
    }

    LaunchedEffect(glassSettingsOpen) {
        backdropState.modalBlurActive = glassSettingsOpen
    }

    if (!hasPermission) {
        PermissionGateScreen(onGrantClick = { permissionLauncher.launch(requiredPermissions) })
        return
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val topFeedPadding = statusTop + 68.dp
    val bottomFeedPadding = navBottom + state.glassConfig.dockHeightDp.dp + 38.dp

    val menuItems = remember(state.sortOrder, state.selectedCategory, state.gridColumns, state.glassConfig.preset) {
        buildList {
            SortOrder.entries.forEach { order ->
                add(
                    GlassMenuItem(
                        id = "sort_${order.name}",
                        title = order.label,
                        checked = state.sortOrder == order
                    )
                )
            }
            add(GlassMenuItem(id = "div_1", title = "", isSectionDivider = true))
            add(
                GlassMenuItem(
                    id = "filter_screenshots",
                    title = if (state.selectedCategory == SmartCategory.SCREENSHOTS) "Показать все фото" else "Только скриншоты",
                    icon = Icons.Rounded.Screenshot,
                    checked = state.selectedCategory == SmartCategory.SCREENSHOTS
                )
            )
            add(
                GlassMenuItem(
                    id = "grid_cycle",
                    title = "Сетка: ${state.gridColumns} в ряд",
                    subtitle = "Или сведи/разведи 2 пальца",
                    icon = Icons.Rounded.GridView
                )
            )
            add(GlassMenuItem(id = "div_2", title = "", isSectionDivider = true))
            add(
                GlassMenuItem(
                    id = "glass_optics",
                    title = "Студия Space & Glass",
                    subtitle = state.glassConfig.preset.label,
                    icon = Icons.Rounded.Tune
                )
            )
        }
    }

    val activeFilterTitle = state.selectedAlbum
        ?: if (state.selectedCategory != SmartCategory.ALL) state.selectedCategory.title else null

    val screenTitle = when (state.selectedTab) {
        SpaceTab.LIBRARY -> activeFilterTitle ?: "Space"
        SpaceTab.COLLECTIONS -> "Коллекции"
        SpaceTab.DUPLICATES -> "Дубликаты"
        SpaceTab.FAVORITES -> "Избранное"
    }

    val screenSubtitle = when (state.selectedTab) {
        SpaceTab.LIBRARY -> "${state.filteredPhotos.size} фото"
        SpaceTab.COLLECTIONS -> if (state.scanProgress.isScanning) state.scanProgress.stageTitle else "${state.allPhotos.size} фото"
        SpaceTab.DUPLICATES -> "${state.duplicateGroups.size} групп"
        SpaceTab.FAVORITES -> "${state.favoritePhotos.size} фото"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
    ) {
        // =====================================================================
        // LAYER 1: FULL-BLEED WHITE GALLERY WITH ZERO-RECOMPOSITION AGSL GLASS
        // =====================================================================
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassBackdrop(backdropState, state.glassConfig)
        ) {
            if (state.isLoading && state.allPhotos.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = accent, strokeWidth = 2.2.dp)
                }
            } else {
                AnimatedContent(
                    targetState = state.selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "spaceScreenSwitch"
                ) { tab ->
                    when (tab) {
                        SpaceTab.LIBRARY -> PhotoGridFeed(
                            photos = state.filteredPhotos,
                            gridState = libraryGridState,
                            sortOrder = state.sortOrder,
                            gridColumns = state.gridColumns,
                            config = state.glassConfig,
                            selectedCategory = state.selectedCategory,
                            selectedAlbum = state.selectedAlbum,
                            categoryCounts = state.categoryCounts,
                            showQuickFilters = true,
                            selectedPhotoIds = state.selectedGridPhotoIds,
                            topPadding = topFeedPadding,
                            bottomPadding = bottomFeedPadding,
                            emptyTitle = "Фото не найдены",
                            emptySubtitle = "Сбрось фильтр или попробуй другой запрос",
                            onSelectCategory = { vm.selectCategory(it) },
                            onGridColumnsChange = { vm.setGridColumns(it) },
                            onPhotoClick = { idx -> vm.openViewer(state.filteredPhotos, idx) },
                            onPhotoLongClick = { id -> vm.toggleGridSelection(id) }
                        )

                        SpaceTab.COLLECTIONS -> SmartSpaceScreen(
                            state = state,
                            topPadding = topFeedPadding,
                            bottomPadding = bottomFeedPadding,
                            onOpenCategory = { vm.selectCategory(it, switchToLibrary = true) },
                            onOpenAlbum = { vm.openAlbum(it) },
                            onOpenDuplicates = { vm.selectTab(SpaceTab.DUPLICATES) },
                            onRescan = { vm.loadGallery(forceRescan = true) }
                        )

                        SpaceTab.DUPLICATES -> DuplicatesScreen(
                            state = state,
                            topPadding = topFeedPadding,
                            bottomPadding = bottomFeedPadding,
                            onToggleSelect = { vm.toggleDuplicateSelection(it) },
                            onSelectAllRedundant = { vm.selectAllRedundantDuplicates() },
                            onTrashSelected = { requestTrashPhotos(it) },
                            onPreviewGroup = { list, idx -> vm.openViewer(list, idx) }
                        )

                        SpaceTab.FAVORITES -> PhotoGridFeed(
                            photos = state.favoritePhotos,
                            gridState = favoritesGridState,
                            sortOrder = SortOrder.DATE_DESC,
                            gridColumns = state.gridColumns,
                            config = state.glassConfig,
                            selectedCategory = SmartCategory.ALL,
                            selectedAlbum = null,
                            categoryCounts = emptyMap(),
                            showQuickFilters = false,
                            selectedPhotoIds = state.selectedGridPhotoIds,
                            topPadding = topFeedPadding,
                            bottomPadding = bottomFeedPadding,
                            emptyTitle = "Избранное пусто",
                            emptySubtitle = "Нажми на сердце в любом фото или выбери несколько долгим тапом",
                            onSelectCategory = {},
                            onGridColumnsChange = { vm.setGridColumns(it) },
                            onPhotoClick = { idx -> vm.openViewer(state.favoritePhotos, idx) },
                            onPhotoLongClick = { id -> vm.toggleGridSelection(id) }
                        )
                    }
                }
            }

            // Crisp soft white top scrim so dark Apple title is ALWAYS 100% readable
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(statusTop + 86.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.94f),
                                Color.White.copy(alpha = 0.68f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        if (menuExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { menuExpanded = false }
            )
        }

        // =====================================================================
        // LAYER 2: CRISP APPLE TOP HEADER + FLOATING LIQUID GLASS PILLS
        // =====================================================================
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.selectedTab == SpaceTab.LIBRARY && activeFilterTitle != null) {
                    LiquidGlassSurface(
                        modifier = Modifier
                            .height(44.dp)
                            .clickable { vm.clearLibraryFilter() },
                        cornerRadius = 22.dp,
                        config = state.glassConfig,
                        slot = backdropState.slot4TopLeft
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                                contentDescription = "Все фото",
                                tint = accent,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = activeFilterTitle,
                                color = AppleInkPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${state.filteredPhotos.size}",
                                color = AppleInkSecondary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                } else {
                    Column(modifier = Modifier.padding(start = 2.dp)) {
                        Text(
                            text = screenTitle,
                            color = AppleInkPrimary,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        )
                        Text(
                            text = screenSubtitle,
                            color = AppleInkSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                LiquidGlassSurface(
                    modifier = Modifier.height(44.dp),
                    cornerRadius = 22.dp,
                    config = state.glassConfig,
                    slot = backdropState.slot3TopRight
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable {
                                    menuExpanded = false
                                    glassSettingsOpen = true
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = "Настройки Space",
                                tint = AppleInkPrimary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .clickable { menuExpanded = !menuExpanded },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreHoriz,
                                contentDescription = "Меню",
                                tint = AppleInkPrimary,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                LiquidGlassDropdown(
                    expanded = menuExpanded,
                    items = menuItems,
                    onSelect = { item ->
                        when {
                            item.id.startsWith("sort_") -> {
                                val ord = SortOrder.valueOf(item.id.removePrefix("sort_"))
                                vm.setSortOrder(ord)
                            }
                            item.id == "filter_screenshots" -> {
                                val next = if (state.selectedCategory == SmartCategory.SCREENSHOTS)
                                    SmartCategory.ALL else SmartCategory.SCREENSHOTS
                                vm.selectCategory(next, switchToLibrary = true)
                            }
                            item.id == "grid_cycle" -> vm.cycleGridColumns()
                            item.id == "glass_optics" -> glassSettingsOpen = true
                        }
                    },
                    onDismiss = { menuExpanded = false },
                    backdropState = backdropState,
                    config = state.glassConfig
                )
            }
        }

        // =====================================================================
        // LAYER 3: RIGHT-EDGE LIQUID GLASS DATE SCRUBBER
        // =====================================================================
        if (state.selectedTab == SpaceTab.LIBRARY && !menuExpanded && !state.isSearchActive && !selectionActive) {
            LiquidGlassFastScroller(
                photos = state.filteredPhotos,
                gridState = libraryGridState,
                topInset = topFeedPadding + 14.dp,
                bottomInset = bottomFeedPadding + 14.dp,
                config = state.glassConfig,
                scrubberSlot = backdropState.slot5Floating,
                modifier = Modifier.align(Alignment.CenterEnd)
            )
        }

        // =====================================================================
        // LAYER 4: ICON-ONLY LIQUID GLASS DOCK / MULTI-SELECT BAR / SEARCH BAR
        // =====================================================================
        AnimatedVisibility(
            visible = !state.isSearchActive && !selectionActive,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 18.dp, end = 18.dp, bottom = navBottom + 14.dp)
        ) {
            AppleLiquidBottomDock(
                selectedTab = state.selectedTab,
                onSelectTab = {
                    menuExpanded = false
                    vm.selectTab(it)
                },
                onOpenSearch = {
                    menuExpanded = false
                    vm.selectTab(SpaceTab.LIBRARY)
                    vm.setSearchActive(true)
                },
                onLongPressDock = { glassSettingsOpen = true },
                duplicateBadgeCount = state.totalRedundantCount,
                backdropState = backdropState,
                config = state.glassConfig
            )
        }

        AnimatedVisibility(
            visible = selectionActive,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 18.dp, end = 18.dp, bottom = navBottom + 14.dp)
        ) {
            val selectedItems = state.allPhotos.filter { it.id in state.selectedGridPhotoIds }
            MultiSelectLiquidBar(
                selectedCount = state.selectedGridPhotoIds.size,
                onCancel = { vm.clearGridSelection() },
                onFavoriteAll = { vm.favoriteSelectedGridPhotos() },
                onShareAll = {
                    shareMultiplePhotos(selectedItems)
                    vm.clearGridSelection()
                },
                onDeleteAll = { requestTrashPhotos(selectedItems) },
                backdropState = backdropState,
                config = state.glassConfig
            )
        }

        AnimatedVisibility(
            visible = state.isSearchActive && !selectionActive,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .imePadding()
                .padding(start = 16.dp, end = 16.dp, bottom = navBottom + 14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val quickTags = listOf(
                    SmartCategory.SCREENSHOTS,
                    SmartCategory.CAMERA,
                    SmartCategory.PEOPLE,
                    SmartCategory.DOCUMENTS,
                    SmartCategory.NATURE,
                    SmartCategory.PETS,
                    SmartCategory.FOOD
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(horizontal = 2.dp)
                ) {
                    items(quickTags, key = { it.id }) { cat ->
                        val active = state.selectedCategory == cat
                        Text(
                            text = cat.title,
                            color = if (active) Color.White else AppleInkPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) accent else Color.White.copy(alpha = 0.94f))
                                .border(0.7.dp, Color.Black.copy(alpha = 0.08f), CircleShape)
                                .clickable {
                                    val next = if (active) SmartCategory.ALL else cat
                                    vm.selectCategory(next, switchToLibrary = true)
                                }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        )
                    }
                }

                LiquidGlassSurface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    cornerRadius = 29.dp,
                    config = state.glassConfig,
                    slot = backdropState.slot2SearchOrb
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = AppleInkSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (state.searchQuery.isEmpty()) {
                                Text(
                                    text = "Скриншоты, люди, еда, папки...",
                                    color = AppleInkSecondary,
                                    fontSize = 15.sp
                                )
                            }
                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = { vm.setSearchQuery(it) },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = AppleInkPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(32.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.07f))
                                .clickable { vm.setSearchActive(false) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Закрыть поиск",
                                tint = AppleInkPrimary,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }

        // =====================================================================
        // LAYER 5: FULL CUSTOMIZATION STUDIO SHEET
        // =====================================================================
        GlassSettingsOverlay(
            visible = glassSettingsOpen,
            config = state.glassConfig,
            gridColumns = state.gridColumns,
            onDismiss = { glassSettingsOpen = false },
            onSelectPreset = { vm.applyGlassPreset(it) },
            onSelectGridColumns = { vm.setGridColumns(it) },
            onResetDefaults = { vm.resetSettingsDefaults() },
            onUpdateConfig = { vm.updateGlassConfig(it) }
        )

        // =====================================================================
        // LAYER 6: FULLSCREEN PHOTO VIEWER WITH FILMSTRIP & SWIPE-TO-DISMISS
        // =====================================================================
        val viewerIndex = state.viewerInitialIndex
        if (viewerIndex != null && state.viewerPhotos.isNotEmpty()) {
            PhotoViewerScreen(
                photos = state.viewerPhotos,
                initialIndex = viewerIndex,
                metadata = state.activeMetadata,
                isMetadataLoading = state.isMetadataLoading,
                glassConfig = state.glassConfig,
                onClose = { vm.closeViewer() },
                onToggleFavorite = { vm.toggleFavorite(it) },
                onRequestMetadata = { vm.loadMetadata(it) },
                onCloseMetadata = { vm.clearMetadata() },
                onDeletePhoto = { requestTrashPhotos(listOf(it)) }
            )
        }
    }
}

@Composable
private fun PermissionGateScreen(onGrantClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFFF3F7FF), Color.White)
                )
            )
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 32.dp
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF007AFF).copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color(0xFF007AFF),
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "Space",
                    color = AppleInkPrimary,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.4).sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Быстрая светлая галерея с настоящим Apple Liquid Glass, альбомами, офлайн AI и очисткой дубликатов.",
                    color = AppleInkSecondary,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(24.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(Color(0xFF007AFF))
                        .clickable { onGrantClick() }
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Открыть доступ к фото",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
