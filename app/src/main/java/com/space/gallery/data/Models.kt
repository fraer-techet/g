package com.space.gallery.data

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

enum class SmartCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val accentHex: Long
) {
    ALL("all", "Все фото", "Вся медиатека", 0xFF007AFF),
    SCREENSHOTS("screenshots", "Скриншоты", "Снимки экрана", 0xFF007AFF),
    CAMERA("camera", "Камера", "Оригинальные кадры", 0xFF1C1C1E),
    PEOPLE("people", "Люди", "Портреты и селфи", 0xFFFF2D55),
    DOCUMENTS("documents", "Документы", "Текст и заметки", 0xFFFF9500),
    SOCIAL("social", "Соцсети", "Telegram, VK, загрузки", 0xFFAF52DE),
    NATURE("nature", "Природа", "Небо, пейзажи, море", 0xFF34C759),
    PETS("pets", "Животные", "Питомцы", 0xFFFF9500),
    FOOD("food", "Еда", "Блюда и напитки", 0xFFFF3B30),
    CITY("city", "Город", "Улицы и архитектура", 0xFF32ADE6),
    TRANSPORT("transport", "Транспорт", "Авто и техника", 0xFF5856D6),
    WALLPAPERS("wallpapers", "Обои", "Высокое разрешение", 0xFFBF5AF2),
    LARGE("large", "Тяжёлые", "Больше 4 МБ", 0xFFFF3B30);

    val accentColor: Color get() = Color(accentHex)

    companion object {
        fun fromId(id: String): SmartCategory =
            entries.firstOrNull { it.id == id } ?: ALL
    }
}

enum class SortOrder(val label: String) {
    DATE_DESC("Сначала новые"),
    DATE_ASC("Сначала старые"),
    SIZE_DESC("Самые тяжёлые"),
    RESOLUTION_DESC("По качеству (Мп)"),
    NAME_ASC("По имени (А–Я)")
}

enum class SpaceTab(val index: Int, val label: String) {
    LIBRARY(0, "Медиатека"),
    COLLECTIONS(1, "Коллекции"),
    DUPLICATES(2, "Дубли"),
    FAVORITES(3, "Избранное")
}

enum class AccentTheme(val label: String, val hex: Long) {
    APPLE_BLUE("iOS Blue", 0xFF007AFF),
    CYAN_ICE("Ice Cyan", 0xFF0A84FF),
    INDIGO("Indigo", 0xFF5856D6),
    PINK("Rose", 0xFFFF2D55),
    ORANGE("Sunset", 0xFFFF9500),
    MINT("Mint", 0xFF00C7BE),
    GRAPHITE("Graphite", 0xFF1C1C1E);

    val color: Color get() = Color(hex)
}

enum class GridSpacingPreset(val label: String, val gapDp: Float, val cornerDp: Float) {
    APPLE_TIGHT("1.5 dp", 1.5f, 0f),
    SOFT_CARDS("5 dp", 5f, 10f),
    EDITORIAL("10 dp", 10f, 16f)
}

@Immutable
data class DeviceAlbum(
    val name: String,
    val count: Int,
    val sizeBytes: Long,
    val coverUri: Uri
)

@Immutable
data class PhotoItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val bucketName: String,
    val relativePath: String,
    val dateAddedSec: Long,
    val dateTakenMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val isFavorite: Boolean = false,
    val categories: Set<SmartCategory> = emptySet(),
    val aiTags: List<String> = emptyList(),
    val dHash: Long? = null
) {
    val effectiveTimestampMs: Long
        get() = if (dateTakenMs > 0L) dateTakenMs else dateAddedSec * 1000L

    val isScreenshot: Boolean
        get() = SmartCategory.SCREENSHOTS in categories
}

@Immutable
data class DuplicateGroup(
    val groupId: Int,
    val photos: List<PhotoItem>,
    val bestPhotoId: Long,
    val similarityPercent: Int
) {
    val redundantPhotos: List<PhotoItem>
        get() = photos.filter { it.id != bestPhotoId }

    val reclaimableBytes: Long
        get() = redundantPhotos.sumOf { it.sizeBytes }
}

@Immutable
data class PhotoMetadata(
    val displayName: String,
    val relativePath: String,
    val dimensions: String,
    val megapixels: String,
    val fileSize: String,
    val mimeType: String,
    val dateFormatted: String,
    val cameraModel: String?,
    val lensSpecs: String?,
    val iso: String?,
    val exposureTime: String?,
    val aperture: String?,
    val focalLength: String?,
    val gpsCoordinates: String?,
    val paletteColors: List<Color>
)

/**
 * Physically split Apple iOS 26 / iOS 27 Liquid Glass Presets:
 * - Outer curved bevel = ultra-clear thick liquid lens with dramatic edge bending + RGB prism
 * - Inner dome = readable translucent Apple frost so dark icons/text stay razor sharp over ANY photo
 */
enum class GlassPreset(
    val label: String,
    val refractionDp: Float,
    val chromaticDp: Float,
    val blurDp: Float,
    val centerFrostAlpha: Float,
    val specularStrength: Float,
    val magnification: Float,
    val bevelWidthDp: Float
) {
    IOS26_CRYSTAL(
        label = "iOS 26 Clear",
        refractionDp = 38f,
        chromaticDp = 6.0f,
        blurDp = 2.0f,
        centerFrostAlpha = 0.44f,
        specularStrength = 1.0f,
        magnification = 0.12f,
        bevelWidthDp = 22f
    ),
    IOS27_LIQUID(
        label = "iOS 27 Glass",
        refractionDp = 30f,
        chromaticDp = 4.2f,
        blurDp = 3.2f,
        centerFrostAlpha = 0.56f,
        specularStrength = 0.90f,
        magnification = 0.08f,
        bevelWidthDp = 19f
    ),
    APPLE_MILK(
        label = "Frosted",
        refractionDp = 18f,
        chromaticDp = 2.0f,
        blurDp = 4.5f,
        centerFrostAlpha = 0.72f,
        specularStrength = 0.72f,
        magnification = 0.04f,
        bevelWidthDp = 16f
    )
}

@Immutable
data class GlassConfig(
    val preset: GlassPreset = GlassPreset.IOS26_CRYSTAL,
    val refractionDp: Float = GlassPreset.IOS26_CRYSTAL.refractionDp,
    val chromaticDp: Float = GlassPreset.IOS26_CRYSTAL.chromaticDp,
    val blurDp: Float = GlassPreset.IOS26_CRYSTAL.blurDp,
    val centerFrostAlpha: Float = GlassPreset.IOS26_CRYSTAL.centerFrostAlpha,
    val specularStrength: Float = GlassPreset.IOS26_CRYSTAL.specularStrength,
    val magnification: Float = GlassPreset.IOS26_CRYSTAL.magnification,
    val bevelWidthDp: Float = GlassPreset.IOS26_CRYSTAL.bevelWidthDp,
    val shaderEnabled: Boolean = true,
    val accentTheme: AccentTheme = AccentTheme.APPLE_BLUE,
    val gridSpacing: GridSpacingPreset = GridSpacingPreset.APPLE_TIGHT,
    val showDateHeaders: Boolean = true,
    val showGridBadges: Boolean = true,
    val showQuickFilterBar: Boolean = true,
    val dockHeightDp: Float = 62f,
    val dockCornerDp: Float = 31f
)

@Immutable
data class ScanProgress(
    val isScanning: Boolean = false,
    val stageTitle: String = "",
    val processed: Int = 0,
    val total: Int = 0
) {
    val fraction: Float
        get() = if (total > 0) (processed.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
}

fun formatFileSize(bytes: Long): String {
    if (bytes < 1024L) return "$bytes Б"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format("%.1f КБ", kb)
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format("%.2f МБ", mb)
    val gb = mb / 1024.0
    return String.format("%.2f ГБ", gb)
}
