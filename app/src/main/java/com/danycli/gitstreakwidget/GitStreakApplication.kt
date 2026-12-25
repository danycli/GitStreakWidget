package com.danycli.gitstreakwidget

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import timber.log.Timber

class GitStreakApplication : Application() {

    /**
     * Refreshes when the phone is unlocked, which is right before someone looks at the widget.
     * Android delivers this only while the process is alive, so it adds to the periodic job and
     * does not replace it.
     */
    private val unlockReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!GitWidget.isPlaced(context)) return
            val state = StreakStore.get(context).state.value
            if (state.isSignedIn && StreakSync.isStale(state.data, SyncTrigger.UNLOCK)) {
                requestSync(context, SyncTrigger.UNLOCK)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) Timber.plant(Timber.DebugTree())
        registerReceiver(unlockReceiver, IntentFilter(Intent.ACTION_USER_PRESENT))
    }
}
