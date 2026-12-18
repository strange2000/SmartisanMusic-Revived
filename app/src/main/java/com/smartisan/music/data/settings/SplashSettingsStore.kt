package com.smartisan.music.data.settings

import android.content.Context
import android.net.Uri

private const val SplashSettingsPreferencesName = "splash_settings"
private const val SplashStyleKey = "splash_style"
private const val SplashCustomImageKey = "splash_custom_image"
private const val SplashCustomFileName = "splash_custom.img"

/** The startup artwork shown for a short moment while the app content loads. */
enum class SplashStyle(
    val preferenceValue: String,
    val labelRes: Int,
) {
    Classic("classic", com.smartisan.music.R.string.splash_classic),
    Vinyl("vinyl", com.smartisan.music.R.string.splash_vinyl),
    Anime("anime", com.smartisan.music.R.string.splash_anime),
    Custom("custom", com.smartisan.music.R.string.splash_custom),
    ;

    companion object {
        fun fromPreference(value: String?): SplashStyle =
            entries.firstOrNull { it.preferenceValue == value } ?: Classic
    }
}

/**
 * Persists the chosen startup artwork in synchronous preferences so MainActivity can read it
 * before the first composition. A user-picked image is copied into app-private storage (rather
 * than keeping only a content URI), so it survives restarts regardless of URI permission grants.
 */
class SplashSettingsStore(context: Context) {
    private val appContext = context.applicationContext
    private val preferences =
        appContext.getSharedPreferences(SplashSettingsPreferencesName, Context.MODE_PRIVATE)
    private val customImageFile by lazy { java.io.File(appContext.filesDir, SplashCustomFileName) }

    fun currentStyle(): SplashStyle =
        SplashStyle.fromPreference(preferences.getString(SplashStyleKey, null))

    fun setStyle(style: SplashStyle) {
        preferences.edit().putString(SplashStyleKey, style.preferenceValue).apply()
    }

    fun hasCustomImage(): Boolean =
        preferences.getBoolean(SplashCustomImageKey, false) && customImageFile.exists()

    /** Absolute path of the imported custom image, or null when none has been imported. */
    fun customImagePath(): String? = if (hasCustomImage()) customImageFile.absolutePath else null

    /** Copy the picked image into app storage. Returns true on success. */
    fun importCustomImage(uri: Uri): Boolean =
        runCatching {
            val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return false
            customImageFile.writeBytes(bytes)
            preferences.edit().putBoolean(SplashCustomImageKey, true).apply()
            true
        }.getOrDefault(false)
}
