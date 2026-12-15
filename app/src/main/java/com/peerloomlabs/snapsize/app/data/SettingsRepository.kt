package com.peerloomlabs.snapsize.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.peerloomlabs.snapsize.app.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.Locale

private val Context.snapSizeDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "snapsize_preferences"
)

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultPhotoMaxKb: Int = 50,
    val defaultSignatureMaxKb: Int = 20,
    val autoWhitenSignature: Boolean = true,
    val ensureMinKbRange: Boolean = true,
    val isProUnlocked: Boolean = false
)

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.snapSizeDataStore)

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_PHOTO_MAX_KB = intPreferencesKey("default_photo_max_kb")
        val DEFAULT_SIG_MAX_KB = intPreferencesKey("default_sig_max_kb")
        val AUTO_WHITEN_SIGNATURE = booleanPreferencesKey("auto_whiten_signature")
        val ENSURE_MIN_KB_RANGE = booleanPreferencesKey("ensure_min_kb_range")
        val IS_PRO_UNLOCKED = booleanPreferencesKey("is_pro_unlocked")
        val PHOTO_COUNTER = intPreferencesKey("photo_output_counter")
        val SIGNATURE_COUNTER = intPreferencesKey("signature_output_counter")
    }

    val settingsFlow: Flow<UserSettings> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val themeName = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
            val theme = runCatching { ThemeMode.valueOf(themeName) }.getOrDefault(ThemeMode.SYSTEM)
            UserSettings(
                themeMode = theme,
                defaultPhotoMaxKb = prefs[Keys.DEFAULT_PHOTO_MAX_KB] ?: 50,
                defaultSignatureMaxKb = prefs[Keys.DEFAULT_SIG_MAX_KB] ?: 20,
                autoWhitenSignature = prefs[Keys.AUTO_WHITEN_SIGNATURE] ?: true,
                ensureMinKbRange = prefs[Keys.ENSURE_MIN_KB_RANGE] ?: true,
                isProUnlocked = prefs[Keys.IS_PRO_UNLOCKED] ?: false
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setDefaultPhotoMaxKb(kb: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_PHOTO_MAX_KB] = kb.coerceIn(5, 5000)
        }
    }

    suspend fun setDefaultSignatureMaxKb(kb: Int) {
        dataStore.edit { prefs ->
            prefs[Keys.DEFAULT_SIG_MAX_KB] = kb.coerceIn(4, 2000)
        }
    }

    suspend fun setAutoWhitenSignature(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.AUTO_WHITEN_SIGNATURE] = enabled
        }
    }

    suspend fun setEnsureMinKbRange(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.ENSURE_MIN_KB_RANGE] = enabled
        }
    }

    suspend fun setProUnlocked(unlocked: Boolean) {
        dataStore.edit { prefs ->
            prefs[Keys.IS_PRO_UNLOCKED] = unlocked
        }
    }

    /**
     * Generates clean sequential filenames like SnapSize_Photo_001.jpg or SnapSize_Signature_001.jpg.
     */
    suspend fun nextOutputFileName(mode: ResizerMode, format: OutputFormat): String {
        val counterKey = when (mode) {
            ResizerMode.PHOTO -> Keys.PHOTO_COUNTER
            ResizerMode.SIGNATURE -> Keys.SIGNATURE_COUNTER
        }
        var nextNumber = 1
        dataStore.edit { prefs ->
            nextNumber = ((prefs[counterKey] ?: 0) + 1).coerceAtMost(99999)
            prefs[counterKey] = nextNumber
        }
        val formattedIndex = String.format(Locale.US, "%03d", nextNumber)
        return "${mode.filePrefix}_${formattedIndex}.${format.extension}"
    }
}
