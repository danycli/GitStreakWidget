package com.danycli.gitstreakwidget

import android.content.Context
import androidx.annotation.VisibleForTesting
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneId

/**
 * What asked for a refresh, and how old the data may be (in minutes) before it is worth a request:
 * [pendingMaxAge] while today has no contribution yet, [countedMaxAge] once the streak is safe.
 */
enum class SyncTrigger(val pendingMaxAge: Int, val countedMaxAge: Int) {
    BACKGROUND(pendingMaxAge = 10, countedMaxAge = 55),
    UNLOCK(pendingMaxAge = 2, countedMaxAge = 15),
    APP_OPEN(pendingMaxAge = 1, countedMaxAge = 1),
    MANUAL(pendingMaxAge = 0, countedMaxAge = 0)
}

/** The only code path that refreshes the streak, so app and widget can never disagree. */
object StreakSync {

    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @VisibleForTesting
    internal var fetch: (String, String) -> FetchResult = { username, token ->
        StreakRepository().fetch(username, token)
    }

    /** Refreshes in a scope that outlives the screen, so leaving the app does not lose the result. */
    fun launch(context: Context, trigger: SyncTrigger) {
        val appContext = context.applicationContext
        scope.launch { sync(appContext, trigger) }
    }

    /** Returns the error if the refresh failed. The widgets are redrawn whatever happens. */
    suspend fun sync(context: Context, trigger: SyncTrigger): FetchError? = withContext(Dispatchers.IO) {
        val store = StreakStore.get(context)
        try {
            mutex.withLock {
                val account = store.state.value
                if (!account.isSignedIn || !isStale(account.data, trigger)) return@withLock null
                store.setSyncing(true)
                val result = fetch(account.username, account.token)
                store.record(account, result)
                (result as? FetchResult.Error)?.error
            }
        } finally {
            store.setSyncing(false)
            GitWidget.updateAll(context)
        }
    }

    internal fun isStale(
        data: StreakData?,
        trigger: SyncTrigger,
        now: Instant = Instant.now(),
        zone: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        if (data == null) return true
        val fetchedAt = Instant.ofEpochMilli(data.fetchedAt)
        val today = now.atZone(zone).toLocalDate()
        // A new day, or a clock that was set back.
        if (fetchedAt.atZone(zone).toLocalDate() != today || fetchedAt > now) return true
        val maxAge = if (data.committedOn(today)) trigger.countedMaxAge else trigger.pendingMaxAge
        return now >= fetchedAt.plusSeconds(maxAge * 60L)
    }
}
