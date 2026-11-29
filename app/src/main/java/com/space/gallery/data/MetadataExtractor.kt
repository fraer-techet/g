package com.space.gallery.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.Color
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MetadataExtractor(private val context: Context) {

    private val dateFormatter = SimpleDateFormat("d MMMM yyyy, HH:mm", Locale("ru"))

    suspend fun extract(photo: PhotoItem): PhotoMetadata = withContext(Dispatchers.IO) {
        var make: String? = null
        var model: String? = null
        var iso: String? = null
        var exposure: String? = null
        var aperture: String? = null
        var focal: String? = null
        var gps: String? = null
        var exifWidth = photo.width
        var exifHeight = photo.height

        try {
            context.contentResolver.openInputStream(photo.uri)?.use { stream ->
                val exif = ExifInterface(stream)
                make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim()
                model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim()
                iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY)
                    ?: exif.getAttribute(ExifInterface.TAG_ISO_SPEED_RATINGS)
                exposure = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.let { raw ->
                    val v = raw.toDoubleOrNull()
                    if (v != null && v > 0 && v < 1.0) "1/${(1.0 / v).toInt()} с"
                    else if (v != null) String.format(Locale.US, "%.2f с", v)
                    else raw
                }
                aperture = exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { "f/$it" }
                focal = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, -1.0)
                    .takeIf { it > 0.0 }
                    ?.let { String.format(Locale.US, "%.1f мм", it) }

                val latLong = exif.latLong
                if (latLong != null) {
                    gps = String.format(Locale.US, "%.5f, %.5f", latLong[0], latLong[1])
                }

                if (exifWidth <= 0 || exifHeight <= 0) {
                    exifWidth = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0)
                    exifHeight = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
                }
            }
        } catch (_: Exception) {
            // Non-EXIF PNG/WEBP safely ignored
        }

        val cameraFull = when {
            !make.isNullOrBlank() && !model.isNullOrBlank() -> {
                if (model!!.startsWith(make!!, ignoreCase = true)) model else "$make $model"
            }
            !model.isNullOrBlank() -> model
            !make.isNullOrBlank() -> make
            else -> null
        }

        val lensParts = listOfNotNull(focal, aperture, exposure, iso?.let { "ISO $it" })
        val lensSummary = lensParts.takeIf { it.isNotEmpty() }?.joinToString(" · ")

        val mp = (exifWidth.toLong() * exifHeight.toLong()) / 1_000_000.0
        val mpText = if (mp >= 0.1) String.format(Locale.US, "%.1f Мп", mp) else "—"
        val dimText = if (exifWidth > 0 && exifHeight > 0) "$exifWidth × $exifHeight" else "Неизвестно"

        val palette = extractPalette(photo)

        PhotoMetadata(
            displayName = photo.displayName,
            relativePath = photo.relativePath.ifBlank { photo.bucketName },
            dimensions = dimText,
            megapixels = mpText,
            fileSize = formatFileSize(photo.sizeBytes),
            mimeType = photo.mimeType.uppercase(Locale.US).removePrefix("IMAGE/"),
            dateFormatted = dateFormatter.format(Date(photo.effectiveTimestampMs)),
            cameraModel = cameraFull,
            lensSpecs = lensSummary,
            iso = iso?.let { "ISO $it" },
            exposureTime = exposure,
            aperture = aperture,
            focalLength = focal,
            gpsCoordinates = gps,
            paletteColors = palette
        )
    }

    private fun extractPalette(photo: PhotoItem): List<Color> {
        return try {
            val opts = BitmapFactory.Options().apply { inSampleSize = 16 }
            val bmp = context.contentResolver.openInputStream(photo.uri)?.use {
                BitmapFactory.decodeStream(it, null, opts)
            } ?: return emptyList()

            val small = Bitmap.createScaledBitmap(bmp, 8, 8, true)
            if (small != bmp) bmp.recycle()

            val buckets = linkedMapOf<Int, Int>()
            for (y in 0 until 8) {
                for (x in 0 until 8) {
                    val px = small.getPixel(x, y)
                    // Quantize to 32-step buckets to find distinct dominant tones
                    val r = (android.graphics.Color.red(px) / 32) * 32 + 16
                    val g = (android.graphics.Color.green(px) / 32) * 32 + 16
                    val b = (android.graphics.Color.blue(px) / 32) * 32 + 16
                    val quantized = android.graphics.Color.rgb(
                        r.coerceAtMost(255),
                        g.coerceAtMost(255),
                        b.coerceAtMost(255)
                    )
                    buckets[quantized] = (buckets[quantized] ?: 0) + 1
                }
            }
            small.recycle()

            buckets.entries
                .sortedByDescending { it.value }
                .take(5)
                .map { Color(it.key) }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
