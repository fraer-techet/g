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
    private val prefs = context.getSharedPreferences("space_gallery_v6_prefs", Context.MODE_PRIVATE)
    private val cachePrefs = context.getSharedPreferences("space_analysis_cache", Context.MODE_PRIVATE)

    fun loadFavorites(): Set<Long> {
        val raw = prefs.getStringSet("favorite_ids", emptySet()) ?: emptySet()
        return raw.mapNotNull { it.toLongOrNull() }.toSet()
    }

    fun saveFavorites(ids: Set<Long>) {
        prefs.edit().putStringSet("favorite_ids", ids.map { it.toString() }.toSet()).apply()
    }

    fun loadGridColumns(): Int = prefs.getInt("grid_columns", 3).coerceIn(2, 5)

    fun saveGridColumns(columns: Int) {
        prefs.edit().putInt("grid_columns", columns.coerceIn(2, 5)).apply()
    }

    fun loadGlassConfig(): GlassConfig {
        val presetName = prefs.getString("glass_preset", GlassPreset.IOS26_CRYSTAL.name)
        val preset = GlassPreset.entries.firstOrNull { it.name == presetName } ?: GlassPreset.IOS26_CRYSTAL

        val accentName = prefs.getString("accent_theme", AccentTheme.APPLE_BLUE.name)
        val accent = AccentTheme.entries.firstOrNull { it.name == accentName } ?: AccentTheme.APPLE_BLUE

        val spacingName = prefs.getString("grid_spacing", GridSpacingPreset.APPLE_TIGHT.name)
        val spacing = GridSpacingPreset.entries.firstOrNull { it.name == spacingName } ?: GridSpacingPreset.APPLE_TIGHT

        return GlassConfig(
            preset = preset,
            refractionDp = prefs.getFloat("glass_refraction_dp", preset.refractionDp),
            chromaticDp = prefs.getFloat("glass_chromatic_dp", preset.chromaticDp),
            blurDp = prefs.getFloat("glass_blur_dp", preset.blurDp),
            centerFrostAlpha = prefs.getFloat("glass_center_frost", preset.centerFrostAlpha),
            specularStrength = prefs.getFloat("glass_spec", preset.specularStrength),
            magnification = prefs.getFloat("glass_mag", preset.magnification),
            bevelWidthDp = prefs.getFloat("glass_bevel_dp", preset.bevelWidthDp),
            shaderEnabled = prefs.getBoolean("glass_shader_enabled", true),
            accentTheme = accent,
            gridSpacing = spacing,
            showDateHeaders = prefs.getBoolean("show_date_headers", true),
            showGridBadges = prefs.getBoolean("show_grid_badges", true),
            showQuickFilterBar = prefs.getBoolean("show_quick_filter_bar", true),
            dockHeightDp = prefs.getFloat("dock_height_dp", 62f),
            dockCornerDp = prefs.getFloat("dock_corner_dp", 31f)
        )
    }

    fun saveGlassConfig(config: GlassConfig) {
        prefs.edit()
            .putString("glass_preset", config.preset.name)
            .putFloat("glass_refraction_dp", config.refractionDp)
            .putFloat("glass_chromatic_dp", config.chromaticDp)
            .putFloat("glass_blur_dp", config.blurDp)
            .putFloat("glass_center_frost", config.centerFrostAlpha)
            .putFloat("glass_spec", config.specularStrength)
            .putFloat("glass_mag", config.magnification)
            .putFloat("glass_bevel_dp", config.bevelWidthDp)
            .putBoolean("glass_shader_enabled", config.shaderEnabled)
            .putString("accent_theme", config.accentTheme.name)
            .putString("grid_spacing", config.gridSpacing.name)
            .putBoolean("show_date_headers", config.showDateHeaders)
            .putBoolean("show_grid_badges", config.showGridBadges)
            .putBoolean("show_quick_filter_bar", config.showQuickFilterBar)
            .putFloat("dock_height_dp", config.dockHeightDp)
            .putFloat("dock_corner_dp", config.dockCornerDp)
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
            if (analysis.dHash != null) put("hash", analysis.dHash)
        }
        cachePrefs.edit().putString("p_$photoId", json.toString()).apply()
    }

    fun clearAnalysisCache() {
        cachePrefs.edit().clear().apply()
    }
}
