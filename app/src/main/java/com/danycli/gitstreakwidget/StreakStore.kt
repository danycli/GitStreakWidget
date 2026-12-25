package com.danycli.gitstreakwidget

import android.content.Context
import android.content.SharedPreferences
import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

internal const val KEY_USERNAME = "github_username"
internal const val KEY_TOKEN = "github_pat"
internal const val KEY_CACHED_DATA = "cached_streak_data"
internal const val KEY_LAST_ERROR = "last_error"

data class StreakState(
    val username: String = "",
    val token: String = "",
    val data: StreakData? = null,
    /** Why the latest refresh failed, or null if it worked. */
    val error: FetchError? = null,
    val isSyncing: Boolean = false
) {
    val isSignedIn: Boolean get() = username.isNotBlank()

    // Keep the token out of logs.
    override fun toString() = "StreakState(signedIn=$isSignedIn, error=$error, isSyncing=$isSyncing)"
}

/** The one place that holds the account and the latest data. App, widget and worker all read it. */
class StreakStore(private val prefs: SharedPreferences) {

    private val mutableState = MutableStateFlow(load())
    val state: StateFlow<StreakState> = mutableState.asStateFlow()

    private fun load() = StreakState(
        username = prefs.getString(KEY_USERNAME, null).orEmpty(),
        token = prefs.getString(KEY_TOKEN, null).orEmpty(),
        data = prefs.getString(KEY_CACHED_DATA, null)?.let(StreakData::fromJson),
        error = prefs.getString(KEY_LAST_ERROR, null)?.let { name ->
            FetchError.entries.firstOrNull { it.name == name }
        }
    )

    @Synchronized
    fun signIn(username: String, token: String, data: StreakData) {
        prefs.edit()
            .putString(KEY_USERNAME, username)
            .putString(KEY_TOKEN, token)
            .putString(KEY_CACHED_DATA, data.toJson())
            .remove(KEY_LAST_ERROR)
            .apply()
        mutableState.value = StreakState(username, token, data)
    }

    @Synchronized
    fun signOut() {
        prefs.edit().clear().apply()
        mutableState.value = StreakState()
    }

    /** Stores a result, unless the account changed while the request for [account] was running. */
    @Synchronized
    fun record(account: StreakState, result: FetchResult) {
        val current = state.value
        if (current.username != account.username || current.token != account.token) return
        when (result) {
            is FetchResult.Success -> {
                prefs.edit()
                    .putString(KEY_CACHED_DATA, result.data.toJson())
                    .remove(KEY_LAST_ERROR)
                    .apply()
                mutableState.update { it.copy(data = result.data, error = null) }
            }
            is FetchResult.Error -> {
                prefs.edit().putString(KEY_LAST_ERROR, result.error.name).apply()
                mutableState.update { it.copy(error = result.error) }
            }
        }
    }

    fun setSyncing(syncing: Boolean) = mutableState.update { it.copy(isSyncing = syncing) }

    companion object {
        @Volatile
        private var instance: StreakStore? = null

        fun get(context: Context): StreakStore = instance ?: synchronized(this) {
            instance ?: StreakStore(PreferencesHelper.getEncryptedSharedPreferences(context))
                .also { instance = it }
        }

        @VisibleForTesting
        internal fun setForTest(store: StreakStore?) {
            instance = store
        }
    }
}
