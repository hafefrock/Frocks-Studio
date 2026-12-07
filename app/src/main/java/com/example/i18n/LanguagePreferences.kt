package com.example.i18n

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.AspectRatioPreset
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.studioDataStore by preferencesDataStore(name = "frocks_studio_prefs")

enum class AppLanguage(val code: String, val shortLabel: String, val fullName: String) {
  INDONESIAN("id", "ID", "Bahasa Indonesia"),
  ENGLISH("en", "EN", "English");

  companion object {
    fun fromCode(code: String?): AppLanguage =
      when (code?.lowercase()) {
        "id",
        "in" -> INDONESIAN
        "en" -> ENGLISH
        else -> defaultFromLocale()
      }

    fun defaultFromLocale(): AppLanguage {
      val lang = Locale.getDefault().language.lowercase()
      return if (lang == "id" || lang == "in") INDONESIAN else ENGLISH
    }
  }
}

data class StudioSettingsPrefs(
  val language: AppLanguage = AppLanguage.defaultFromLocale(),
  val defaultAspectRatio: AspectRatioPreset = AspectRatioPreset.PORTRAIT_9_16,
  val defaultFps: Int = 30,
  val showSafeArea: Boolean = true,
)

class LanguagePreferences(private val context: Context) {
  private val languageKey = stringPreferencesKey("app_language")
  private val ratioKey = stringPreferencesKey("default_ratio")
  private val fpsKey = intPreferencesKey("default_fps")
  private val safeAreaKey = booleanPreferencesKey("show_safe_area")

  val languageFlow: Flow<AppLanguage> =
    context.studioDataStore.data.map { prefs ->
      AppLanguage.fromCode(prefs[languageKey])
    }

  val settingsFlow: Flow<StudioSettingsPrefs> =
    context.studioDataStore.data.map { prefs ->
      val ratioName = prefs[ratioKey]
      val ratio =
        AspectRatioPreset.entries.firstOrNull { it.name == ratioName }
          ?: AspectRatioPreset.PORTRAIT_9_16
      StudioSettingsPrefs(
        language = AppLanguage.fromCode(prefs[languageKey]),
        defaultAspectRatio = ratio,
        defaultFps = prefs[fpsKey] ?: 30,
        showSafeArea = prefs[safeAreaKey] ?: true,
      )
    }

  suspend fun setLanguage(language: AppLanguage) {
    context.studioDataStore.edit { prefs ->
      prefs[languageKey] = language.code
    }
  }

  suspend fun setDefaultAspectRatio(preset: AspectRatioPreset) {
    context.studioDataStore.edit { prefs ->
      prefs[ratioKey] = preset.name
    }
  }

  suspend fun setDefaultFps(fps: Int) {
    context.studioDataStore.edit { prefs ->
      prefs[fpsKey] = fps
    }
  }

  suspend fun setShowSafeArea(show: Boolean) {
    context.studioDataStore.edit { prefs ->
      prefs[safeAreaKey] = show
    }
  }
}
