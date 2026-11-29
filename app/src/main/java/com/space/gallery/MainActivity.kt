package com.space.gallery

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.space.gallery.data.PhotoItem
import com.space.gallery.data.SortOrder
import com.space.gallery.data.SpaceTab
import com.space.gallery.ui.glass.LiquidGlassDropdownMenu
import com.space.gallery.ui.glass.LiquidGlassSurface
import com.space.gallery.ui.glass.LiquidGlassTabBar
import com.space.gallery.ui.glass.liquidGlassBackdrop
import com.space.gallery.ui.glass.rememberLiquidGlassBackdropState
import com.space.gallery.ui.screens.DuplicatesScreen
import com.space.gallery.ui.screens.GlassSettingsOverlay
import com.space.gallery.ui.screens.PhotoGridFeed
import com.space.gallery.ui.screens.PhotoViewerScreen
import com.space.gallery.ui.screens.SmartSpaceScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color(0xFF050507),
                    surface = Color(0xFF0D0F16),
                    primary = Color.White,
                    onPrimary = Color.Black,
                    onBackground = Color.White,
                    onSurface = Color.White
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

    var sortMenuOpen by remember { mutableStateOf(false) }
    var glassSettingsOpen by remember { mutableStateOf(false) }
    var pendingDeleteIds by remember { mutableStateOf<Set<Long>>(emptySet()) }

    val requiredPermissions = remember {
        when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES
            )
            else -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE
            )
        }
    }

    fun checkMediaPermission(): Boolean {
        val primaryGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_IMAGES) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        }
        val partialGranted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
        return primaryGranted || partialGranted
    }

    var hasPermission by remember { mutableStateOf(checkMediaPermission()) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasPermission = checkMediaPermission()
        if (hasPermission) {
            vm.loadGallery()
        }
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
            val pi = MediaStore.createTrashRequest(
                context.contentResolver,
                photos.map { it.uri },
                true
            )
            trashLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
        } else {
            photos.forEach { photo ->
                try {
                    context.contentResolver.delete(photo.uri, null, null)
                } catch (_: Exception) {
                }
            }
            vm.onPhotosDeleted(ids)
        }
    }

    LaunchedEffect(hasPermission) {
        if (hasPermission) {
            vm.loadGallery()
        }
    }

    LaunchedEffect(glassSettingsOpen) {
        backdropState.activeOverlay = glassSettingsOpen
    }

    if (!hasPermission) {
        PermissionGateScreen(
            onGrantClick = { permissionLauncher.launch(requiredPermissions) }
        )
        return
    }

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val contentTopPadding = statusTop + 82.dp
    val contentBottomPadding = navBottom + 106.dp

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050507))
    ) {
        // =====================================================================
        // LAYER 1: LIVE CONTENT BACKDROP WITH REAL-TIME AGSL LIQUID GLASS SHADER
        // =====================================================================
        Box(
            modifier = Modifier
                .fillMaxSize()
                .liquidGlassBackdrop(backdropState, state.glassConfig)
        ) {
            // Subtle obsidian radial ambient glow
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color(0xFF141824), Color(0xFF050507)),
                            radius = 1200f
                        )
                    )
            )

            if (state.isLoading && state.allPhotos.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp)
                }
            } else {
                AnimatedContent(
                    targetState = state.selectedTab,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "spaceTabContent"
                ) { tab ->
                    when (tab) {
                        SpaceTab.FEED -> PhotoGridFeed(
                            photos = state.filteredPhotos,
                            selectedCategory = state.selectedCategory,
                            categoryCounts = state.categoryCounts,
                            gridColumns = state.gridColumns,
                            topPadding = contentTopPadding,
                            bottomPadding = contentBottomPadding,
                            showCategoryChips = true,
                            emptyTitle = "Фотографии не найдены",
                            emptySubtitle = "Попробуй сменить категорию или очистить поиск",
                            onSelectCategory = { vm.selectCategory(it) },
                            onPhotoClick = { idx -> vm.openViewer(state.filteredPhotos, idx) }
                        )

                        SpaceTab.SMART -> SmartSpaceScreen(
                            state = state,
                            topPadding = contentTopPadding,
                            bottomPadding = contentBottomPadding,
                            onOpenCategory = { vm.selectCategory(it, switchToFeed = true) },
                            onOpenDuplicates = { vm.selectTab(SpaceTab.DUPLICATES) },
                            onRescan = { vm.loadGallery(forceRescan = true) }
                        )

                        SpaceTab.DUPLICATES -> DuplicatesScreen(
                            state = state,
                            topPadding = contentTopPadding,
                            bottomPadding = contentBottomPadding,
                            onToggleSelect = { vm.toggleDuplicateSelection(it) },
                            onSelectAllRedundant = { vm.selectAllRedundantDuplicates() },
                            onTrashSelected = { requestTrashPhotos(it) },
                            onPreviewGroup = { list, idx -> vm.openViewer(list, idx) }
                        )

                        SpaceTab.FAVORITES -> PhotoGridFeed(
                            photos = state.favoritePhotos,
                            selectedCategory = state.selectedCategory,
                            categoryCounts = state.categoryCounts,
                            gridColumns = state.gridColumns,
                            topPadding = contentTopPadding,
                            bottomPadding = contentBottomPadding,
                            showCategoryChips = false,
                            emptyTitle = "В избранном пока пусто",
                            emptySubtitle = "Открой любое фото и нажми на сердце в нижней панели",
                            onSelectCategory = {},
                            onPhotoClick = { idx -> vm.openViewer(state.favoritePhotos, idx) }
                        )
                    }
                }
            }
        }

        // =====================================================================
        // LAYER 2: TOP FLOATING LIQUID GLASS HEADER BAR (SEARCH + SORT + OPTICS)
        // =====================================================================
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp)
                    .onGloballyPositioned { coords ->
                        backdropState.topBarRect = coords.boundsInRoot()
                    },
                cornerRadius = 29.dp,
                config = state.glassConfig,
                overShaderBackdrop = true
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (state.isSearchActive) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (state.searchQuery.isEmpty()) {
                                Text(
                                    text = "Поиск: скриншот, кот, еда, IMG...",
                                    color = Color.White.copy(alpha = 0.42f),
                                    fontSize = 14.sp
                                )
                            }
                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = { vm.setSearchQuery(it) },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                cursorBrush = SolidColor(Color.White),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        GlassHeaderIconButton(
                            icon = Icons.Rounded.Close,
                            contentDescription = "Закрыть поиск",
                            onClick = { vm.setSearchActive(false) }
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "SPACE",
                                color = Color.White,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 2.4.sp
                            )
                            if (state.scanProgress.isScanning) {
                                Spacer(modifier = Modifier.width(10.dp))
                                CircularProgressIndicator(
                                    color = Color.White.copy(alpha = 0.7f),
                                    strokeWidth = 1.6.dp,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        GlassHeaderIconButton(
                            icon = Icons.Rounded.Search,
                            contentDescription = "Поиск",
                            onClick = {
                                vm.selectTab(SpaceTab.FEED)
                                vm.setSearchActive(true)
                            }
                        )
                        if (state.selectedTab == SpaceTab.FEED) {
                            Spacer(modifier = Modifier.width(4.dp))
                            GlassHeaderIconButton(
                                icon = Icons.Rounded.GridView,
                                contentDescription = "Сетка",
                                onClick = { vm.cycleGridColumns() }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            GlassHeaderIconButton(
                                icon = Icons.Rounded.Sort,
                                contentDescription = "Сортировка",
                                onClick = { sortMenuOpen = !sortMenuOpen }
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        GlassHeaderIconButton(
                            icon = Icons.Rounded.Tune,
                            contentDescription = "Оптика стекла",
                            onClick = {
                                sortMenuOpen = false
                                glassSettingsOpen = true
                            }
                        )
                    }
                }
            }

            // Glass Sort Dropdown anchored neatly below top pill
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                LiquidGlassDropdownMenu(
                    expanded = sortMenuOpen,
                    items = SortOrder.entries,
                    selectedItem = state.sortOrder,
                    itemLabel = { it.label },
                    onSelect = { vm.setSortOrder(it) },
                    onDismiss = { sortMenuOpen = false },
                    config = state.glassConfig
                )
            }
        }

        // =====================================================================
        // LAYER 3: BOTTOM FLOATING LIQUID GLASS TAB BAR WITH DRAGGABLE LENS
        // =====================================================================
        LiquidGlassTabBar(
            selectedTab = state.selectedTab,
            onSelectTab = {
                sortMenuOpen = false
                vm.selectTab(it)
            },
            duplicateBadgeCount = state.totalRedundantCount,
            backdropState = backdropState,
            config = state.glassConfig,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 18.dp, end = 18.dp, bottom = navBottom + 14.dp)
        )

        // =====================================================================
        // LAYER 4: LIQUID GLASS OPTICS SETTINGS OVERLAY
        // =====================================================================
        GlassSettingsOverlay(
            visible = glassSettingsOpen,
            config = state.glassConfig,
            onDismiss = { glassSettingsOpen = false },
            onSelectPreset = { vm.applyGlassPreset(it) },
            onUpdateConfig = { vm.updateGlassConfig(it) }
        )

        // =====================================================================
        // LAYER 5: FULLSCREEN PHOTO VIEWER + EXIF METADATA SHEET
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
private fun GlassHeaderIconButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(38.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.08f))
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = Color.White,
            modifier = Modifier.size(19.dp)
        )
    }
}

@Composable
private fun PermissionGateScreen(onGrantClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF171B28), Color(0xFF050507)),
                    radius = 1000f
                )
            )
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        LiquidGlassSurface(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 32.dp,
            tintColor = Color(0xFF0E1018)
        ) {
            Column(
                modifier = Modifier.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.12f))
                        .border(1.dp, Color.White.copy(alpha = 0.3f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = "SPACE",
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 4.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Умная галерея с оптикой Liquid Glass, офлайн AI-категориями и мгновенным поиском дубликатов.",
                    color = Color.White.copy(alpha = 0.65f),
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
                Spacer(modifier = Modifier.height(24.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White)
                        .clickable { onGrantClick() }
                        .padding(vertical = 15.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Открыть доступ к фото",
                        color = Color.Black,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
