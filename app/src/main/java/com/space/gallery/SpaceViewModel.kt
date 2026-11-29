package com.space.gallery

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.space.gallery.data.DeviceAlbum
import com.space.gallery.data.DuplicateDetector
import com.space.gallery.data.DuplicateGroup
import com.space.gallery.data.GlassConfig
import com.space.gallery.data.GlassPreset
import com.space.gallery.data.MediaRepository
import com.space.gallery.data.MetadataExtractor
import com.space.gallery.data.PhotoItem
import com.space.gallery.data.PhotoMetadata
import com.space.gallery.data.ScanProgress
import com.space.gallery.data.SmartCategory
import com.space.gallery.data.SmartOrganizer
import com.space.gallery.data.SortOrder
import com.space.gallery.data.SpacePreferences
import com.space.gallery.data.SpaceTab
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SpaceUiState(
    val allPhotos: List<PhotoItem> = emptyList(),
    val filteredPhotos: List<PhotoItem> = emptyList(),
    val deviceAlbums: List<DeviceAlbum> = emptyList(),
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val selectedDuplicateIds: Set<Long> = emptySet(),
    val selectedGridPhotoIds: Set<Long> = emptySet(),
    val categoryCounts: Map<SmartCategory, Int> = emptyMap(),
    val categorySizes: Map<SmartCategory, Long> = emptyMap(),
    val selectedTab: SpaceTab = SpaceTab.LIBRARY,
    val selectedCategory: SmartCategory = SmartCategory.ALL,
    val selectedAlbum: String? = null,
    val sortOrder: SortOrder = SortOrder.DATE_DESC,
    val searchQuery: String = "",
    val isSearchActive: Boolean = false,
    val gridColumns: Int = 3,
    val isLoading: Boolean = false,
    val scanProgress: ScanProgress = ScanProgress(),
    val glassConfig: GlassConfig = GlassConfig(),
    val viewerPhotos: List<PhotoItem> = emptyList(),
    val viewerInitialIndex: Int? = null,
    val activeMetadata: PhotoMetadata? = null,
    val isMetadataLoading: Boolean = false
) {
    val favoritePhotos: List<PhotoItem>
        get() = allPhotos.filter { it.isFavorite }

    val totalReclaimableDuplicateBytes: Long
        get() = duplicateGroups.sumOf { it.reclaimableBytes }

    val totalRedundantCount: Int
        get() = duplicateGroups.sumOf { it.redundantPhotos.size }
}

class SpaceViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = SpacePreferences(application)
    private val repository = MediaRepository(application)
    private val organizer = SmartOrganizer(application, prefs)
    private val metadataExtractor = MetadataExtractor(application)

    private val _uiState = MutableStateFlow(
        SpaceUiState(
            gridColumns = prefs.loadGridColumns(),
            glassConfig = prefs.loadGlassConfig()
        )
    )
    val uiState: StateFlow<SpaceUiState> = _uiState.asStateFlow()

    private var favoriteIds: MutableSet<Long> = prefs.loadFavorites().toMutableSet()
    private var scanJob: Job? = null

    fun loadGallery(forceRescan: Boolean = false) {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            val rawPhotos = repository.loadAllPhotos(favoriteIds)

            rawPhotos.filter { it.isFavorite }.forEach { favoriteIds.add(it.id) }
            prefs.saveFavorites(favoriteIds)

            val quickClassified = rawPhotos.map { photo ->
                photo.copy(categories = organizer.applyFastHeuristics(photo))
            }

            applyAndEmit(quickClassified, isLoading = false)
            startSmartAnalysis(quickClassified, forceRescan = forceRescan)
        }
    }

    private fun startSmartAnalysis(photos: List<PhotoItem>, forceRescan: Boolean) {
        scanJob?.cancel()
        if (photos.isEmpty()) return

        scanJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    scanProgress = ScanProgress(
                        isScanning = true,
                        stageTitle = "Space AI...",
                        processed = 0,
                        total = photos.size
                    )
                )
            }

            val analyzed = organizer.analyzeLibrary(
                photos = photos,
                forceRescan = forceRescan
            ) { processed, total, batch ->
                if (batch != null) {
                    val synced = batch.map { p -> p.copy(isFavorite = p.id in favoriteIds) }
                    applyAndEmit(
                        photos = synced,
                        scanProgress = ScanProgress(
                            isScanning = true,
                            stageTitle = "Анализ $processed / $total",
                            processed = processed,
                            total = total
                        )
                    )
                } else {
                    _uiState.update {
                        it.copy(
                            scanProgress = ScanProgress(
                                isScanning = true,
                                stageTitle = "Анализ $processed / $total",
                                processed = processed,
                                total = total
                            )
                        )
                    }
                }
            }

            val finalSynced = analyzed.map { p -> p.copy(isFavorite = p.id in favoriteIds) }
            val groups = DuplicateDetector.findDuplicateGroups(finalSynced, maxDistance = 5)
            val preselected = groups.flatMap { it.redundantPhotos }.map { it.id }.toSet()

            applyAndEmit(
                photos = finalSynced,
                duplicateGroups = groups,
                selectedDuplicateIds = preselected,
                scanProgress = ScanProgress(
                    isScanning = false,
                    stageTitle = "Готово",
                    processed = finalSynced.size,
                    total = finalSynced.size
                )
            )
        }
    }

    private fun applyAndEmit(
        photos: List<PhotoItem>,
        isLoading: Boolean = _uiState.value.isLoading,
        duplicateGroups: List<DuplicateGroup> = _uiState.value.duplicateGroups,
        selectedDuplicateIds: Set<Long> = _uiState.value.selectedDuplicateIds,
        scanProgress: ScanProgress = _uiState.value.scanProgress
    ) {
        val counts = mutableMapOf<SmartCategory, Int>()
        val sizes = mutableMapOf<SmartCategory, Long>()
        counts[SmartCategory.ALL] = photos.size
        sizes[SmartCategory.ALL] = photos.sumOf { it.sizeBytes }

        for (cat in SmartCategory.entries) {
            if (cat == SmartCategory.ALL) continue
            val matched = photos.filter { cat in it.categories }
            counts[cat] = matched.size
            sizes[cat] = matched.sumOf { it.sizeBytes }
        }

        val albums = photos
            .groupBy { it.bucketName }
            .map { (bucket, list) ->
                DeviceAlbum(
                    name = bucket,
                    count = list.size,
                    sizeBytes = list.sumOf { it.sizeBytes },
                    coverUri = list.first().uri
                )
            }
            .sortedByDescending { it.count }

        _uiState.update { state ->
            val filtered = filterAndSort(
                photos = photos,
                category = state.selectedCategory,
                album = state.selectedAlbum,
                query = state.searchQuery,
                sortOrder = state.sortOrder
            )
            state.copy(
                allPhotos = photos,
                filteredPhotos = filtered,
                deviceAlbums = albums,
                duplicateGroups = duplicateGroups,
                selectedDuplicateIds = selectedDuplicateIds,
                categoryCounts = counts,
                categorySizes = sizes,
                isLoading = isLoading,
                scanProgress = scanProgress
            )
        }
    }

    private fun filterAndSort(
        photos: List<PhotoItem>,
        category: SmartCategory,
        album: String?,
        query: String,
        sortOrder: SortOrder
    ): List<PhotoItem> {
        val q = query.trim().lowercase()
        val filtered = photos.filter { photo ->
            val albumOk = album == null || photo.bucketName == album
            val catOk = album != null || category == SmartCategory.ALL || category in photo.categories
            val queryOk = if (q.isEmpty()) true else {
                photo.displayName.lowercase().contains(q) ||
                    photo.bucketName.lowercase().contains(q) ||
                    photo.relativePath.lowercase().contains(q) ||
                    photo.aiTags.any { it.lowercase().contains(q) } ||
                    photo.categories.any { it.title.lowercase().contains(q) }
            }
            albumOk && catOk && queryOk
        }

        return when (sortOrder) {
            SortOrder.DATE_DESC -> filtered.sortedByDescending { it.effectiveTimestampMs }
            SortOrder.DATE_ASC -> filtered.sortedBy { it.effectiveTimestampMs }
            SortOrder.SIZE_DESC -> filtered.sortedByDescending { it.sizeBytes }
            SortOrder.RESOLUTION_DESC -> filtered.sortedByDescending { it.width.toLong() * it.height.toLong() }
            SortOrder.NAME_ASC -> filtered.sortedBy { it.displayName.lowercase() }
        }
    }

    fun selectTab(tab: SpaceTab) {
        _uiState.update { it.copy(selectedTab = tab, selectedGridPhotoIds = emptySet()) }
    }

    fun selectCategory(category: SmartCategory, switchToLibrary: Boolean = false) {
        _uiState.update { state ->
            val filtered = filterAndSort(state.allPhotos, category, null, state.searchQuery, state.sortOrder)
            state.copy(
                selectedCategory = category,
                selectedAlbum = null,
                filteredPhotos = filtered,
                selectedGridPhotoIds = emptySet(),
                selectedTab = if (switchToLibrary) SpaceTab.LIBRARY else state.selectedTab
            )
        }
    }

    fun openAlbum(albumName: String) {
        _uiState.update { state ->
            val filtered = filterAndSort(state.allPhotos, SmartCategory.ALL, albumName, state.searchQuery, state.sortOrder)
            state.copy(
                selectedCategory = SmartCategory.ALL,
                selectedAlbum = albumName,
                filteredPhotos = filtered,
                selectedGridPhotoIds = emptySet(),
                selectedTab = SpaceTab.LIBRARY
            )
        }
    }

    fun clearLibraryFilter() {
        selectCategory(SmartCategory.ALL, switchToLibrary = false)
    }

    fun setSortOrder(order: SortOrder) {
        _uiState.update { state ->
            val filtered = filterAndSort(state.allPhotos, state.selectedCategory, state.selectedAlbum, state.searchQuery, order)
            state.copy(sortOrder = order, filteredPhotos = filtered)
        }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { state ->
            val filtered = filterAndSort(state.allPhotos, state.selectedCategory, state.selectedAlbum, query, state.sortOrder)
            state.copy(searchQuery = query, filteredPhotos = filtered)
        }
    }

    fun setSearchActive(active: Boolean) {
        _uiState.update { state ->
            val newQuery = if (!active) "" else state.searchQuery
            val filtered = filterAndSort(state.allPhotos, state.selectedCategory, state.selectedAlbum, newQuery, state.sortOrder)
            state.copy(isSearchActive = active, searchQuery = newQuery, filteredPhotos = filtered)
        }
    }

    fun setGridColumns(columns: Int) {
        val clamped = columns.coerceIn(2, 5)
        prefs.saveGridColumns(clamped)
        _uiState.update { it.copy(gridColumns = clamped) }
    }

    fun cycleGridColumns() {
        val next = when (_uiState.value.gridColumns) {
            2 -> 3
            3 -> 4
            4 -> 5
            else -> 3
        }
        setGridColumns(next)
    }

    fun toggleGridSelection(photoId: Long) {
        _uiState.update { state ->
            val next = state.selectedGridPhotoIds.toMutableSet()
            if (photoId in next) next.remove(photoId) else next.add(photoId)
            state.copy(selectedGridPhotoIds = next)
        }
    }

    fun clearGridSelection() {
        _uiState.update { it.copy(selectedGridPhotoIds = emptySet()) }
    }

    fun favoriteSelectedGridPhotos() {
        val ids = _uiState.value.selectedGridPhotoIds
        if (ids.isEmpty()) return
        val allAlreadyFav = ids.all { it in favoriteIds }
        if (allAlreadyFav) {
            favoriteIds.removeAll(ids)
        } else {
            favoriteIds.addAll(ids)
        }
        prefs.saveFavorites(favoriteIds)
        val updated = _uiState.value.allPhotos.map { p ->
            if (p.id in ids) p.copy(isFavorite = p.id in favoriteIds) else p
        }
        applyAndEmit(updated)
        clearGridSelection()
    }

    fun toggleFavorite(photoId: Long) {
        if (photoId in favoriteIds) favoriteIds.remove(photoId) else favoriteIds.add(photoId)
        prefs.saveFavorites(favoriteIds)

        val updated = _uiState.value.allPhotos.map { p ->
            if (p.id == photoId) p.copy(isFavorite = photoId in favoriteIds) else p
        }
        val updatedViewer = _uiState.value.viewerPhotos.map { p ->
            if (p.id == photoId) p.copy(isFavorite = photoId in favoriteIds) else p
        }
        applyAndEmit(updated)
        _uiState.update { it.copy(viewerPhotos = updatedViewer) }
    }

    fun toggleDuplicateSelection(photoId: Long) {
        _uiState.update { state ->
            val next = state.selectedDuplicateIds.toMutableSet()
            if (photoId in next) next.remove(photoId) else next.add(photoId)
            state.copy(selectedDuplicateIds = next)
        }
    }

    fun selectAllRedundantDuplicates() {
        val allRedundant = _uiState.value.duplicateGroups
            .flatMap { it.redundantPhotos }
            .map { it.id }
            .toSet()
        _uiState.update { it.copy(selectedDuplicateIds = allRedundant) }
    }

    fun openViewer(photos: List<PhotoItem>, index: Int) {
        _uiState.update {
            it.copy(
                viewerPhotos = photos,
                viewerInitialIndex = index.coerceIn(0, (photos.size - 1).coerceAtLeast(0)),
                activeMetadata = null
            )
        }
    }

    fun closeViewer() {
        _uiState.update { it.copy(viewerInitialIndex = null, activeMetadata = null) }
    }

    fun loadMetadata(photo: PhotoItem) {
        viewModelScope.launch {
            _uiState.update { it.copy(isMetadataLoading = true, activeMetadata = null) }
            val meta = metadataExtractor.extract(photo)
            _uiState.update { it.copy(isMetadataLoading = false, activeMetadata = meta) }
        }
    }

    fun clearMetadata() {
        _uiState.update { it.copy(activeMetadata = null, isMetadataLoading = false) }
    }

    fun applyGlassPreset(preset: GlassPreset) {
        val updated = _uiState.value.glassConfig.copy(
            preset = preset,
            refractionDp = preset.refractionDp,
            chromaticDp = preset.chromaticDp,
            blurDp = preset.blurDp,
            centerFrostAlpha = preset.centerFrostAlpha,
            specularStrength = preset.specularStrength,
            magnification = preset.magnification,
            bevelWidthDp = preset.bevelWidthDp
        )
        prefs.saveGlassConfig(updated)
        _uiState.update { it.copy(glassConfig = updated) }
    }

    fun updateGlassConfig(transform: (GlassConfig) -> GlassConfig) {
        val updated = transform(_uiState.value.glassConfig)
        prefs.saveGlassConfig(updated)
        _uiState.update { it.copy(glassConfig = updated) }
    }

    fun resetSettingsDefaults() {
        val def = GlassConfig()
        prefs.saveGlassConfig(def)
        setGridColumns(3)
        _uiState.update { it.copy(glassConfig = def) }
    }

    fun onPhotosDeleted(deletedIds: Set<Long>) {
        favoriteIds.removeAll(deletedIds)
        prefs.saveFavorites(favoriteIds)
        val remaining = _uiState.value.allPhotos.filterNot { it.id in deletedIds }
        val groups = DuplicateDetector.findDuplicateGroups(remaining, maxDistance = 5)
        val remainingSelectedDup = _uiState.value.selectedDuplicateIds - deletedIds
        applyAndEmit(
            photos = remaining,
            duplicateGroups = groups,
            selectedDuplicateIds = remainingSelectedDup
        )
        _uiState.update { state ->
            val newViewer = state.viewerPhotos.filterNot { it.id in deletedIds }
            state.copy(
                selectedGridPhotoIds = state.selectedGridPhotoIds - deletedIds,
                viewerPhotos = newViewer,
                viewerInitialIndex = if (newViewer.isEmpty()) null else state.viewerInitialIndex?.coerceAtMost(newViewer.lastIndex)
            )
        }
    }
}
