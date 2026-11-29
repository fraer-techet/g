package com.space.gallery.data

import android.net.Uri
import androidx.compose.ui.graphics.Color

enum class SmartCategory(
    val id: String,
    val title: String,
    val subtitle: String,
    val accentHex: Long
) {
    ALL("all", "Все фото", "Вся медиатека", 0xFFFFFFFF),
    SCREENSHOTS("screenshots", "Скриншоты", "Снимки экрана", 0xFF7DD3FC),
    CAMERA("camera", "Камера", "Оригинальные снимки", 0xFFE2E8F0),
    PEOPLE("people", "Люди", "Портреты и селфи", 0xFFFDA4AF),
    DOCUMENTS("documents", "Документы", "Текст, чеки, заметки", 0xFFFDE047),
    SOCIAL("social", "Соцсети", "Telegram, VK, загрузки", 0xFFC4B5FD),
    NATURE("nature", "Природа", "Пейзажи, небо, море", 0xFF86EFAC),
    PETS("pets", "Животные", "Питомцы и звери", 0xFFFDBA74),
    FOOD("food", "Еда", "Блюда и напитки", 0xFFFCA5A5),
    CITY("city", "Город и ночь", "Архитектура и улицы", 0xFF93C5FD),
    TRANSPORT("transport", "Транспорт", "Авто и техника", 0xFFA5B4FC),
    WALLPAPERS("wallpapers", "Обои и арт", "Высокое разрешение", 0xFFF0ABFC),
    LARGE("large", "Тяжёлые", "Файлы больше 4 МБ", 0xFFFB7185);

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
    FEED(0, "Лента"),
    SMART(1, "Space"),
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

    val megapixels: Double
        get() = (width.toLong() * height.toLong()) / 1_000_000.0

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

enum class GlassPreset(
    val label: String,
    val refraction: Float,
    val chromatic: Float,
    val blurAmount: Float,
    val tintAlpha: Float,
    val specularStrength: Float
) {
    IOS26_CLEAR("iOS 26 Clear", 26f, 2.8f, 3.2f, 0.08f, 0.72f),
    IOS27_DEFAULT("iOS 27 Default", 22f, 2.1f, 5.0f, 0.17f, 0.58f),
    TINTED_FROST("Tinted Frost", 14f, 1.2f, 7.5f, 0.34f, 0.42f)
}

data class GlassConfig(
    val preset: GlassPreset = GlassPreset.IOS27_DEFAULT,
    val refraction: Float = GlassPreset.IOS27_DEFAULT.refraction,
    val chromatic: Float = GlassPreset.IOS27_DEFAULT.chromatic,
    val blurAmount: Float = GlassPreset.IOS27_DEFAULT.blurAmount,
    val tintAlpha: Float = GlassPreset.IOS27_DEFAULT.tintAlpha,
    val specularStrength: Float = GlassPreset.IOS27_DEFAULT.specularStrength,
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
