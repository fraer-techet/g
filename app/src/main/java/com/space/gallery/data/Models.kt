package com.space.gallery.data

import android.net.Uri
import androidx.compose.ui.graphics.Color

enum class SmartCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val accentHex: Long
) {
    ALL("all", "Все", "Вся медиатека", 0xFFFFFFFF),
    SCREENSHOTS("screenshots", "Скриншоты", "Снимки экрана", 0xFF64D2FF),
    CAMERA("camera", "Камера", "Оригинальные кадры", 0xFFF2F2F7),
    PEOPLE("people", "Люди", "Портреты и селфи", 0xFFFF6482),
    DOCUMENTS("documents", "Документы", "Текст и заметки", 0xFFFFD60A),
    SOCIAL("social", "Соцсети", "Telegram, VK, загрузки", 0xFFBF5AF2),
    NATURE("nature", "Природа", "Небо, пейзажи, море", 0xFF30D158),
    PETS("pets", "Животные", "Питомцы", 0xFFFF9F0A),
    FOOD("food", "Еда", "Блюда и напитки", 0xFFFF6961),
    CITY("city", "Город", "Улицы и архитектура", 0xFF5AC8FA),
    TRANSPORT("transport", "Транспорт", "Авто и техника", 0xFF7D7AFF),
    WALLPAPERS("wallpapers", "Обои", "Высокое разрешение", 0xFFDA8FFF),
    LARGE("large", "Тяжёлые", "Больше 4 МБ", 0xFFFF453A);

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
 * Density-independent optical presets matching Apple iOS 26 (crystal liquid refraction)
 * and iOS 27 (refined frosted refraction). Values are in dp-equivalent optical units.
 */
enum class GlassPreset(
    val label: String,
    val refractionDp: Float,
    val chromaticDp: Float,
    val blurDp: Float,
    val tintAlpha: Float,
    val specularStrength: Float,
    val magnification: Float
) {
    IOS26_CLEAR(
        label = "iOS 26 Clear",
        refractionDp = 28f,
        chromaticDp = 4.2f,
        blurDp = 1.4f,
        tintAlpha = 0.08f,
        specularStrength = 0.92f,
        magnification = 0.085f
    ),
    IOS27_DEFAULT(
        label = "iOS 27 Glass",
        refractionDp = 22f,
        chromaticDp = 3.0f,
        blurDp = 2.6f,
        tintAlpha = 0.16f,
        specularStrength = 0.78f,
        magnification = 0.06f
    ),
    TINTED_FROST(
        label = "Tinted",
        refractionDp = 15f,
        chromaticDp = 1.8f,
        blurDp = 4.2f,
        tintAlpha = 0.34f,
        specularStrength = 0.56f,
        magnification = 0.035f
    )
}

data class GlassConfig(
    val preset: GlassPreset = GlassPreset.IOS26_CLEAR,
    val refractionDp: Float = GlassPreset.IOS26_CLEAR.refractionDp,
    val chromaticDp: Float = GlassPreset.IOS26_CLEAR.chromaticDp,
    val blurDp: Float = GlassPreset.IOS26_CLEAR.blurDp,
    val tintAlpha: Float = GlassPreset.IOS26_CLEAR.tintAlpha,
    val specularStrength: Float = GlassPreset.IOS26_CLEAR.specularStrength,
    val magnification: Float = GlassPreset.IOS26_CLEAR.magnification,
    val shaderEnabled: Boolean = true
)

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
