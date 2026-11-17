package com.danycli.gitstreakwidget

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import timber.log.Timber

object PreferencesHelper {
    private const val PREFS_NAME = "GitStreakPrefs"

    @Volatile
    private var cached: SharedPreferences? = null

    /** Swappable so the caching and recovery logic can be unit tested without the Keystore. */
    @VisibleForTesting
    internal var prefsFactoryForTest: ((Context) -> SharedPreferences)? = null

    /**
     * Returns the process-wide encrypted preferences.
     *
     * Creating the master key and opening the store is expensive and happens on every widget
     * render and worker run, so the instance is cached. If the store cannot be opened (for
     * example after a backup restore, when the Keystore key no longer matches the data), the
     * unreadable file is discarded and recreated so the app falls back to the setup state
     * instead of crashing.
     */
    @Synchronized
    fun getEncryptedSharedPreferences(context: Context): SharedPreferences {
        cached?.let { return it }

        val appContext = context.applicationContext
        val preferences = try {
            open(appContext)
        } catch (e: Exception) {
            Timber.w(e, "Encrypted preferences unreadable, recreating the store")
            appContext.deleteSharedPreferences(PREFS_NAME)
            open(appContext)
        }
        cached = preferences
        return preferences
    }

    private fun open(context: Context): SharedPreferences =
        prefsFactoryForTest?.invoke(context) ?: create(context)

    private fun create(context: Context): SharedPreferences {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        return EncryptedSharedPreferences.create(
            context,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    @VisibleForTesting
    fun clearCacheForTest() {
        cached = null
        prefsFactoryForTest = null
    }
}
