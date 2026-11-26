package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "battrack_prefs")

enum class ThemeMode { SYSTEM, LIGHT, DARK }

enum class AppColorPalette(val label: String, val previewHex: Long) {
    PITCH_GREEN("Pitch Green", 0xFF0B6E4F),
    STADIUM_BLUE("Stadium Blue", 0xFF1565C0),
    FLOODLIGHT_INDIGO("Floodlight Indigo", 0xFF4527A0),
    CRIMSON_TURF("Crimson Turf", 0xFFB71C1C),
    EMERALD_TEAL("Emerald Teal", 0xFF00695C)
}

data class UserPreferences(
    val onboardingDone: Boolean = false,
    val signedIn: Boolean = false,
    val isGuest: Boolean = true,
    val displayName: String = "Meera (Scorer)",
    val phoneOrEmail: String = "",
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val dynamicColorEnabled: Boolean = false,
    val colorPalette: AppColorPalette = AppColorPalette.PITCH_GREEN,
    val largeKeyMode: Boolean = false,
    val oneHandedMode: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val soundEnabled: Boolean = false,
    val dataSaver: Boolean = false,
    val languageCode: String = "en"
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val SIGNED_IN = booleanPreferencesKey("signed_in")
        val IS_GUEST = booleanPreferencesKey("is_guest")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val CONTACT = stringPreferencesKey("contact")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        val COLOR_PALETTE = stringPreferencesKey("color_palette")
        val LARGE_KEY_MODE = booleanPreferencesKey("large_key_mode")
        val ONE_HANDED_MODE = booleanPreferencesKey("one_handed_mode")
        val HAPTICS = booleanPreferencesKey("haptics_enabled")
        val SOUND = booleanPreferencesKey("sound_enabled")
        val DATA_SAVER = booleanPreferencesKey("data_saver")
        val LANGUAGE = stringPreferencesKey("language_code")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        UserPreferences(
            onboardingDone = prefs[Keys.ONBOARDING_DONE] ?: false,
            signedIn = prefs[Keys.SIGNED_IN] ?: false,
            isGuest = prefs[Keys.IS_GUEST] ?: true,
            displayName = prefs[Keys.DISPLAY_NAME] ?: "Meera (Scorer)",
            phoneOrEmail = prefs[Keys.CONTACT] ?: "",
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrDefault(ThemeMode.LIGHT)
            } ?: ThemeMode.LIGHT,
            dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: false,
            colorPalette = prefs[Keys.COLOR_PALETTE]?.let {
                runCatching { AppColorPalette.valueOf(it) }.getOrDefault(AppColorPalette.PITCH_GREEN)
            } ?: AppColorPalette.PITCH_GREEN,
            largeKeyMode = prefs[Keys.LARGE_KEY_MODE] ?: false,
            oneHandedMode = prefs[Keys.ONE_HANDED_MODE] ?: false,
            hapticsEnabled = prefs[Keys.HAPTICS] ?: true,
            soundEnabled = prefs[Keys.SOUND] ?: false,
            dataSaver = prefs[Keys.DATA_SAVER] ?: false,
            languageCode = prefs[Keys.LANGUAGE] ?: "en"
        )
    }

    suspend fun completeOnboarding() {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = true }
    }

    suspend fun signIn(name: String, contact: String, isGuest: Boolean) {
        context.dataStore.edit {
            it[Keys.ONBOARDING_DONE] = true
            it[Keys.SIGNED_IN] = true
            it[Keys.IS_GUEST] = isGuest
            it[Keys.DISPLAY_NAME] = name.ifBlank { if (isGuest) "Guest Viewer" else "Meera (Scorer)" }
            it[Keys.CONTACT] = contact
        }
    }

    suspend fun signOut() {
        context.dataStore.edit {
            it[Keys.SIGNED_IN] = false
            it[Keys.IS_GUEST] = true
        }
    }

    suspend fun updateTheme(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun updateColorPalette(palette: AppColorPalette) {
        context.dataStore.edit {
            it[Keys.COLOR_PALETTE] = palette.name
            it[Keys.DYNAMIC_COLOR] = false
        }
    }

    suspend fun setLargeKeyMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.LARGE_KEY_MODE] = enabled }
    }

    suspend fun setOneHandedMode(enabled: Boolean) {
        context.dataStore.edit { it[Keys.ONE_HANDED_MODE] = enabled }
    }

    suspend fun setHaptics(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTICS] = enabled }
    }

    suspend fun setSound(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SOUND] = enabled }
    }

    suspend fun setDataSaver(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DATA_SAVER] = enabled }
    }

    suspend fun setLanguage(code: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = code }
    }
}
