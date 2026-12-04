package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "fpscope_prefs")

enum class FpsEngineMode(val label: String) {
  HYBRID_FRAMEMETRICS("FrameMetrics + Choreographer"),
  CHOREOGRAPHER_ONLY("Choreographer VSync"),
}

data class UserSettings(
  val themePreference: ThemePreference = ThemePreference.AMOLED_DARK,
  val fpsEngineMode: FpsEngineMode = FpsEngineMode.HYBRID_FRAMEMETRICS,
  val preferHighRefreshRate: Boolean = true,
  val overlayEnabled: Boolean = false,
)

class UserPreferencesRepository(private val context: Context) {

  private object Keys {
    val THEME = stringPreferencesKey("theme_preference")
    val FPS_ENGINE = stringPreferencesKey("fps_engine_mode")
    val HIGH_REFRESH = booleanPreferencesKey("prefer_high_refresh_rate")
    val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
  }

  val settingsFlow: Flow<UserSettings> =
    context.dataStore.data.map { prefs ->
      val theme =
        prefs[Keys.THEME]?.let { raw ->
          runCatching { ThemePreference.valueOf(raw) }.getOrNull()
        } ?: ThemePreference.AMOLED_DARK
      val engine =
        prefs[Keys.FPS_ENGINE]?.let { raw ->
          runCatching { FpsEngineMode.valueOf(raw) }.getOrNull()
        } ?: FpsEngineMode.HYBRID_FRAMEMETRICS
      UserSettings(
        themePreference = theme,
        fpsEngineMode = engine,
        preferHighRefreshRate = prefs[Keys.HIGH_REFRESH] ?: true,
        overlayEnabled = prefs[Keys.OVERLAY_ENABLED] ?: false,
      )
    }

  suspend fun setThemePreference(preference: ThemePreference) {
    context.dataStore.edit { it[Keys.THEME] = preference.name }
  }

  suspend fun setFpsEngineMode(mode: FpsEngineMode) {
    context.dataStore.edit { it[Keys.FPS_ENGINE] = mode.name }
  }

  suspend fun setPreferHighRefreshRate(enabled: Boolean) {
    context.dataStore.edit { it[Keys.HIGH_REFRESH] = enabled }
  }

  suspend fun setOverlayEnabled(enabled: Boolean) {
    context.dataStore.edit { it[Keys.OVERLAY_ENABLED] = enabled }
  }
}
