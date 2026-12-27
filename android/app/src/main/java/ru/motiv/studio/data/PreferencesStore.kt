package ru.motiv.studio.data

import android.content.Context
import ru.motiv.studio.model.AppLanguage
import ru.motiv.studio.model.ExportFormat
import ru.motiv.studio.model.ThemeMode
import ru.motiv.studio.model.UserProfile
import ru.motiv.studio.model.UserSettings

class PreferencesStore(context: Context) {
    private val p = context.getSharedPreferences("motiv_prefs", Context.MODE_PRIVATE)

    fun loadSettings(): UserSettings = UserSettings(
        themeMode = runCatching { ThemeMode.valueOf(p.getString("themeMode", ThemeMode.HYBRID.name)!!) }.getOrDefault(ThemeMode.HYBRID),
        language = runCatching { AppLanguage.valueOf(p.getString("language", AppLanguage.RU.name)!!) }.getOrDefault(AppLanguage.RU),
        haptics = p.getBoolean("haptics", true),
        sliderHints = p.getBoolean("sliderHints", true),
        autoCheckUpdates = p.getBoolean("autoCheckUpdates", true),
        defaultExportFormat = runCatching { ExportFormat.valueOf(p.getString("defaultExportFormat", ExportFormat.PNG.name)!!) }.getOrDefault(ExportFormat.PNG),
        saveOriginals = p.getBoolean("saveOriginals", true),
        gridDefault = p.getBoolean("gridDefault", false),
        onboardingDone = p.getBoolean("onboardingDone", false),
        name = p.getString("name", "Творец") ?: "Творец",
        avatarId = p.getInt("avatarId", 0),
        memberSince = p.getLong("memberSince", System.currentTimeMillis())
    )

    fun saveSettings(s: UserSettings) {
        p.edit()
            .putString("themeMode", s.themeMode.name).putString("language", s.language.name)
            .putBoolean("haptics", s.haptics).putBoolean("sliderHints", s.sliderHints)
            .putBoolean("autoCheckUpdates", s.autoCheckUpdates).putString("defaultExportFormat", s.defaultExportFormat.name)
            .putBoolean("saveOriginals", s.saveOriginals).putBoolean("gridDefault", s.gridDefault)
            .putBoolean("onboardingDone", s.onboardingDone).putString("name", s.name).putInt("avatarId", s.avatarId)
            .putLong("memberSince", s.memberSince).apply()
    }

    fun loadProfile(): UserProfile = UserProfile(
        photosOpened = p.getInt("st_photos", 0), exports = p.getInt("st_exports", 0), projectsCreated = p.getInt("st_projects", 0),
        aiOps = p.getInt("st_ai", 0), filtersUsed = p.getInt("st_filters", 0), retouchesApplied = p.getInt("st_retouches", 0),
        favoriteTool = p.getString("st_favorite", "—") ?: "—", aiToolUses = p.getInt("st_ai_tool", 0)
    )

    fun saveProfile(s: UserProfile) {
        p.edit().putInt("st_photos", s.photosOpened).putInt("st_exports", s.exports).putInt("st_projects", s.projectsCreated)
            .putInt("st_ai", s.aiOps).putInt("st_filters", s.filtersUsed).putInt("st_retouches", s.retouchesApplied)
            .putString("st_favorite", s.favoriteTool).putInt("st_ai_tool", s.aiToolUses).apply()
    }
}
