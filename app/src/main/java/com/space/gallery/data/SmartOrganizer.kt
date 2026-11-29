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
import kotlin.math.max
import kotlin.math.min

class SmartOrganizer(
    private val context: Context,
    private val prefs: SpacePreferences
) {
    private val labeler by lazy {
        val options = ImageLabelerOptions.Builder()
            .setConfidenceThreshold(0.58f)
            .build()
        ImageLabeling.getClient(options)
    }

    private val screenRatio: Float by lazy {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(dm)
        val maxD = max(dm.widthPixels, dm.heightPixels).coerceAtLeast(1)
        val minD = min(dm.widthPixels, dm.heightPixels).coerceAtLeast(1)
        maxD.toFloat() / minD.toFloat()
    }

    /**
     * Stage 1: Instant zero-I/O rule-based classification (runs in <50ms for thousands of photos).
     */
    fun applyFastHeuristics(photo: PhotoItem): Set<SmartCategory> {
        val cats = mutableSetOf<SmartCategory>()
        val pathLower = "${photo.relativePath}/${photo.bucketName}/${photo.displayName}".lowercase()
        val nameLower = photo.displayName.lowercase()

        // Screenshots detection
        val isScreenshotByPath = pathLower.contains("screenshot") ||
            pathLower.contains("скриншот") ||
            pathLower.contains("screen_capture") ||
            nameLower.startsWith("screenshot") ||
            nameLower.startsWith("screen_")

        val isScreenshotByFormat = photo.mimeType == "image/png" &&
            photo.width > 0 && photo.height > 0 &&
            kotlin.math.abs((max(photo.width, photo.height).toFloat() / min(photo.width, photo.height).toFloat()) - screenRatio) < 0.08f &&
            !pathLower.contains("camera")

        if (isScreenshotByPath || isScreenshotByFormat) {
            cats.add(SmartCategory.SCREENSHOTS)
        }

        // Camera photos
        if (pathLower.contains("dcim/camera") ||
            photo.bucketName.equals("Camera", ignoreCase = true) ||
            nameLower.startsWith("img_") ||
            nameLower.startsWith("pxl_") ||
            nameLower.startsWith("mvimg_")
        ) {
            if (SmartCategory.SCREENSHOTS !in cats) {
                cats.add(SmartCategory.CAMERA)
            }
        }

        // Messengers & Social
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

        // Wallpapers / High-res art
        if (pathLower.contains("wallpaper") ||
            pathLower.contains("обои") ||
            (photo.height > photo.width && photo.height >= 2000 && SmartCategory.CAMERA !in cats && SmartCategory.SCREENSHOTS !in cats)
        ) {
            cats.add(SmartCategory.WALLPAPERS)
        }

        // Heavy files (> 4 MB)
        if (photo.sizeBytes >= 4L * 1024L * 1024L) {
            cats.add(SmartCategory.LARGE)
        }

        return cats
    }

    /**
     * Stage 2 & 3: Deep analysis (Offline ML Kit Image Labeling + 64-bit Perceptual dHash).
     * Uses signature-based cache so already analyzed photos load instantaneously.
     */
    suspend fun analyzeLibrary(
        photos: List<PhotoItem>,
        forceRescan: Boolean = false,
        onProgress: (processed: Int, total: Int, updatedBatch: List<PhotoItem>) -> Unit
    ): List<PhotoItem> = withContext(Dispatchers.Default) {
        if (forceRescan) {
            prefs.clearAnalysisCache()
        }

        val result = photos.toMutableList()
        val total = result.size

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
                val bmp = decodeThumbnail(item.uri, targetSize = 224)
                var dHash: Long? = null
                val aiCats = mutableSetOf<SmartCategory>()
                val aiTags = mutableListOf<String>()

                if (bmp != null) {
                    try {
                        dHash = DuplicateDetector.computeDHash(bmp)
                        val inputImage = InputImage.fromBitmap(bmp, 0)
                        val labels = labeler.process(inputImage).await()
                        for (label in labels) {
                            aiTags.add(label.text)
                            mapLabelToCategory(label.text)?.let { aiCats.add(it) }
                        }
                    } catch (_: Exception) {
                        // Safe fallback if a corrupted image cannot be processed
                    } finally {
                        bmp.recycle()
                    }
                }

                val mergedCats = baseCats + aiCats
                prefs.saveCachedAnalysis(
                    item.id,
                    CachedAnalysis(
                        categories = mergedCats,
                        aiTags = aiTags.take(6),
                        dHash = dHash,
                        signature = signature
                    )
                )
                result[i] = item.copy(
                    categories = mergedCats,
                    aiTags = aiTags.take(6),
                    dHash = dHash
                )
            }

            if ((i + 1) % 12 == 0 || i == total - 1) {
                onProgress(i + 1, total, result.toList())
            }
        }
        result
    }

    private fun decodeThumbnail(uri: Uri, targetSize: Int): Bitmap? {
        return try {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return null

            var sampleSize = 1
            while (boundsOpts.outWidth / sampleSize > targetSize * 2 &&
                boundsOpts.outHeight / sampleSize > targetSize * 2
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun mapLabelToCategory(rawLabel: String): SmartCategory? {
        val t = rawLabel.lowercase()
        return when {
            t in setOf("person", "face", "selfie", "smile", "portrait", "eyelash", "hair", "beard", "fashion", "crowd", "team") ->
                SmartCategory.PEOPLE
            t in setOf("dog", "cat", "pet", "animal", "bird", "mammal", "wildlife", "insect", "horse", "fish") ->
                SmartCategory.PETS
            t in setOf("food", "drink", "meal", "dish", "cuisine", "fruit", "coffee", "dessert", "fast food", "cake", "pizza", "vegetable") ->
                SmartCategory.FOOD
            t in setOf("nature", "sky", "cloud", "tree", "forest", "mountain", "beach", "sea", "ocean", "sunset", "flower", "plant", "snow", "water", "lake", "river", "landscape") ->
                SmartCategory.NATURE
            t in setOf("paper", "text", "document", "handwriting", "book", "receipt", "font", "poster", "newspaper", "screenshot", "diagram") ->
                SmartCategory.DOCUMENTS
            t in setOf("car", "vehicle", "motorcycle", "wheel", "tire", "bus", "train", "airplane", "bicycle", "boat", "ship") ->
                SmartCategory.TRANSPORT
            t in setOf("building", "architecture", "city", "street", "road", "skyscraper", "night", "bridge", "tower", "neon", "urban") ->
                SmartCategory.CITY
            else -> null
        }
    }
}
