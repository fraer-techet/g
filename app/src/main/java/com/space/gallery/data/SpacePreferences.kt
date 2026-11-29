package com.space.gallery.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class CachedAnalysis(
    val categories: Set<SmartCategory>,
    val aiTags: List<String>,
    val dHash: Long?,
    val signature: Long
)

class SpacePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("space_gallery_prefs", Context.MODE_PRIVATE)
    private val cachePrefs = context.getSharedPreferences("space_analysis_cache", Context.MODE_PRIVATE)

    fun loadFavorites(): Set<Long> {
        val raw = prefs.getStringSet("favorite_ids", emptySet()) ?: emptySet()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun saveFavorites(ids: Set<Long>) {
        prefs.edit().putStringSet("favorite_ids", ids.map { it.toString() }.toSet()).apply()
    }

    fun loadGridColumns(): Int = prefs.getInt("grid_columns", 3).coerceIn(2, 4)

    fun saveGridColumns(columns: Int) {
        prefs.edit().putInt("grid_columns", columns.coerceIn(2, 4)).apply()
    }

    fun loadGlassConfig(): GlassConfig {
        val presetName = prefs.getString("glass_preset", GlassPreset.IOS27_DEFAULT.name)
        val preset = GlassPreset.entries.firstOrNull { it.name == presetName } ?: GlassPreset.IOS27_DEFAULT
        return GlassConfig(
            preset = preset,
            refraction = prefs.getFloat("glass_refraction", preset.refraction),
            chromatic = prefs.getFloat("glass_chromatic", preset.chromatic),
            blurAmount = prefs.getFloat("glass_blur", preset.blurAmount),
            tintAlpha = prefs.getFloat("glass_tint", preset.tintAlpha),
            specularStrength = prefs.getFloat("glass_spec", preset.specularStrength),
            shaderEnabled = prefs.getBoolean("glass_shader_enabled", true)
        )
    }

    fun saveGlassConfig(config: GlassConfig) {
        prefs.edit()
            .putString("glass_preset", config.preset.name)
            .putFloat("glass_refraction", config.refraction)
            .putFloat("glass_chromatic", config.chromatic)
            .putFloat("glass_blur", config.blurAmount)
            .putFloat("glass_tint", config.tintAlpha)
            .putFloat("glass_spec", config.specularStrength)
            .putBoolean("glass_shader_enabled", config.shaderEnabled)
            .apply()
    }

    fun getCachedAnalysis(photoId: Long, signature: Long): CachedAnalysis? {
        val raw = cachePrefs.getString("p_$photoId", null) ?: return null
        return try {
            val json = JSONObject(raw)
            if (json.optLong("sig", -1L) != signature) return null
            val catsArr = json.optJSONArray("cats") ?: JSONArray()
            val cats = buildSet {
                for (i in 0 until catsArr.length()) {
                    add(SmartCategory.fromId(catsArr.getString(i)))
                }
            }
            val tagsArr = json.optJSONArray("tags") ?: JSONArray()
            val tags = buildList {
                for (i in 0 until tagsArr.length()) {
                    add(tagsArr.getString(i))
                }
            }
            val hasHash = json.optBoolean("hasHash", false)
            val dHash = if (hasHash) json.optLong("hash") else null
            CachedAnalysis(cats, tags, dHash, signature)
        } catch (_: Exception) {
            null
        }
    }

    fun saveCachedAnalysis(photoId: Long, analysis: CachedAnalysis) {
        val json = JSONObject().apply {
            put("sig", analysis.signature)
            put("cats", JSONArray(analysis.categories.map { it.id }))
            put("tags", JSONArray(analysis.aiTags))
            put("hasHash", analysis.dHash != null)
            if (analysis.dHash != null) {
                put("hash", analysis.dHash)
            }
        }
        cachePrefs.edit().putString("p_$photoId", json.toString()).apply()
    }

    fun clearAnalysisCache() {
        cachePrefs.edit().clear().apply()
    }
}
