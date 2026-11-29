package com.space.gallery.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.DisplayMetrics
import android.view.WindowManager
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

class SmartOrganizer(
    private val context: Context,
    private val prefs: SpacePreferences
) {
    private val labeler by lazy {
        ImageLabeling.getClient(
            ImageLabelerOptions.Builder().setConfidenceThreshold(0.58f).build()
        )
    }

    private val screenRatio: Float by lazy {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(dm)
        max(dm.widthPixels, dm.heightPixels).coerceAtLeast(1).toFloat() /
            min(dm.widthPixels, dm.heightPixels).coerceAtLeast(1).toFloat()
    }

    fun applyFastHeuristics(photo: PhotoItem): Set<SmartCategory> {
        val cats = mutableSetOf<SmartCategory>()
        val pathLower = "${photo.relativePath}/${photo.bucketName}/${photo.displayName}".lowercase()
        val nameLower = photo.displayName.lowercase()

        val isScreenshotByPath = pathLower.contains("screenshot") ||
            pathLower.contains("скриншот") ||
            pathLower.contains("screen_capture") ||
            nameLower.startsWith("screenshot") ||
            nameLower.startsWith("screen_")

        val isScreenshotByFormat = photo.mimeType == "image/png" &&
            photo.width > 0 && photo.height > 0 &&
            abs((max(photo.width, photo.height).toFloat() / min(photo.width, photo.height).toFloat()) - screenRatio) < 0.08f &&
            !pathLower.contains("camera")

        if (isScreenshotByPath || isScreenshotByFormat) cats.add(SmartCategory.SCREENSHOTS)

        if (pathLower.contains("dcim/camera") ||
            photo.bucketName.equals("Camera", ignoreCase = true) ||
            nameLower.startsWith("img_") ||
            nameLower.startsWith("pxl_") ||
            nameLower.startsWith("mvimg_")
        ) {
            if (SmartCategory.SCREENSHOTS !in cats) cats.add(SmartCategory.CAMERA)
        }

        if (pathLower.contains("telegram") ||
            pathLower.contains("whatsapp") ||
            pathLower.contains("vk") ||
            pathLower.contains("instagram") ||
            pathLower.contains("tiktok") ||
            pathLower.contains("pinterest") ||
            pathLower.contains("discord") ||
            pathLower.contains("download")
        ) {
            cats.add(SmartCategory.SOCIAL)
        }

        if (pathLower.contains("wallpaper") ||
            pathLower.contains("обои") ||
            (photo.height > photo.width && photo.height >= 2000 && SmartCategory.CAMERA !in cats && SmartCategory.SCREENSHOTS !in cats)
        ) {
            cats.add(SmartCategory.WALLPAPERS)
        }

        if (photo.sizeBytes >= 4L * 1024L * 1024L) cats.add(SmartCategory.LARGE)
        return cats
    }

    /**
     * Runs on Dispatchers.IO with larger batch intervals (every 80 items) so UI thread
     * never recomposes mid-scroll and maintains locked 120 FPS.
     */
    suspend fun analyzeLibrary(
        photos: List<PhotoItem>,
        forceRescan: Boolean = false,
        onProgress: (processed: Int, total: Int, updatedBatch: List<PhotoItem>?) -> Unit
    ): List<PhotoItem> = withContext(Dispatchers.IO) {
        if (forceRescan) prefs.clearAnalysisCache()

        val result = photos.toMutableList()
        val total = result.size
        var newlyAnalyzed = 0

        for (i in result.indices) {
            val item = result[i]
            val signature = item.sizeBytes xor (item.dateAddedSec shl 16)
            val baseCats = applyFastHeuristics(item)

            val cached = if (!forceRescan) prefs.getCachedAnalysis(item.id, signature) else null
            if (cached != null) {
                result[i] = item.copy(
                    categories = baseCats + cached.categories,
                    aiTags = cached.aiTags,
                    dHash = cached.dHash
                )
            } else {
                val bmp = decodeThumbnail(item.uri, targetSize = 180)
                var dHash: Long? = null
                val aiCats = mutableSetOf<SmartCategory>()
                val aiTags = mutableListOf<String>()

                if (bmp != null) {
                    try {
                        dHash = DuplicateDetector.computeDHash(bmp)
                        val labels = labeler.process(InputImage.fromBitmap(bmp, 0)).await()
                        for (label in labels) {
                            aiTags.add(label.text)
                            mapLabelToCategory(label.text)?.let { aiCats.add(it) }
                        }
                    } catch (_: Exception) {
                    } finally {
                        bmp.recycle()
                    }
                }

                val mergedCats = baseCats + aiCats
                prefs.saveCachedAnalysis(
                    item.id,
                    CachedAnalysis(mergedCats, aiTags.take(6), dHash, signature)
                )
                result[i] = item.copy(categories = mergedCats, aiTags = aiTags.take(6), dHash = dHash)
                newlyAnalyzed++
                if (newlyAnalyzed % 4 == 0) yield()
            }

            if ((i + 1) % 100 == 0 || i == total - 1) {
                onProgress(i + 1, total, if (newlyAnalyzed > 0 || i == total - 1) result.toList() else null)
            }
        }
        result
    }

    private fun decodeThumbnail(uri: Uri, targetSize: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            while (bounds.outWidth / sample > targetSize * 2 && bounds.outHeight / sample > targetSize * 2) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        } catch (_: Exception) {
            null
        }
    }

    private fun mapLabelToCategory(raw: String): SmartCategory? {
        val t = raw.lowercase()
        return when {
            t in setOf("person", "face", "selfie", "smile", "portrait", "eyelash", "hair", "beard", "fashion", "crowd") ->
                SmartCategory.PEOPLE
            t in setOf("dog", "cat", "pet", "animal", "bird", "mammal", "wildlife", "insect", "horse", "fish") ->
                SmartCategory.PETS
            t in setOf("food", "drink", "meal", "dish", "cuisine", "fruit", "coffee", "dessert", "fast food", "cake", "pizza") ->
                SmartCategory.FOOD
            t in setOf("nature", "sky", "cloud", "tree", "forest", "mountain", "beach", "sea", "ocean", "sunset", "flower", "plant", "snow", "water", "landscape") ->
                SmartCategory.NATURE
            t in setOf("paper", "text", "document", "handwriting", "book", "receipt", "font", "poster", "newspaper", "screenshot", "diagram") ->
                SmartCategory.DOCUMENTS
            t in setOf("car", "vehicle", "motorcycle", "wheel", "tire", "bus", "train", "airplane", "bicycle", "boat") ->
                SmartCategory.TRANSPORT
            t in setOf("building", "architecture", "city", "street", "road", "skyscraper", "night", "bridge", "tower", "neon", "urban") ->
                SmartCategory.CITY
            else -> null
        }
    }
}
