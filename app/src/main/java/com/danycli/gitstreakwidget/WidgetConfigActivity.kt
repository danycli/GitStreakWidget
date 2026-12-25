package com.danycli.gitstreakwidget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.danycli.gitstreakwidget.ui.LoginScreen
import com.danycli.gitstreakwidget.ui.theme.GitStreakWidgetTheme

/**
 * Opened by the launcher when a widget is added. Someone who is already signed in has nothing to
 * configure, so the widget is placed at once.
 */
class WidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Leaving this screen without signing in cancels the widget.
        setResult(RESULT_CANCELED)

        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val store = StreakStore.get(this)
        if (store.state.value.isSignedIn) {
            placeWidget(appWidgetId)
            return
        }

        enableDarkEdgeToEdge()
        setContent {
            GitStreakWidgetTheme {
                LoginScreen(
                    currentUsername = "",
                    currentToken = "",
                    onSignedIn = { username, token, data ->
                        store.signIn(username, token, data)
                        placeWidget(appWidgetId)
                    }
                )
            }
        }
    }

    private fun placeWidget(appWidgetId: Int) {
        // With a configuration screen, Android leaves the first drawing to the app.
        schedulePeriodicSync(this)
        StreakSync.launch(this, SyncTrigger.BACKGROUND)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        finish()
    }
}
