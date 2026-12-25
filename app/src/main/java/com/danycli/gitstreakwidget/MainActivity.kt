package com.danycli.gitstreakwidget

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.danycli.gitstreakwidget.ui.DashboardScreen
import com.danycli.gitstreakwidget.ui.LoginScreen
import com.danycli.gitstreakwidget.ui.theme.GitStreakWidgetTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableDarkEdgeToEdge()
        setContent {
            GitStreakWidgetTheme { MainApp() }
        }
    }

    override fun onResume() {
        super.onResume()
        // Every return to the app refreshes it, and the widget with it.
        StreakSync.launch(this, SyncTrigger.APP_OPEN)
    }
}

internal fun ComponentActivity.enableDarkEdgeToEdge() {
    val dark = SystemBarStyle.dark(Color.TRANSPARENT)
    enableEdgeToEdge(statusBarStyle = dark, navigationBarStyle = dark)
}

@Composable
fun MainApp() {
    val context = LocalContext.current
    val store = remember { StreakStore.get(context) }
    val state by store.state.collectAsState()
    var editingAccount by rememberSaveable { mutableStateOf(false) }

    if (state.isSignedIn && !editingAccount) {
        DashboardScreen(
            state = state,
            onRefresh = { StreakSync.launch(context, SyncTrigger.MANUAL) },
            onEditAccount = { editingAccount = true }
        )
    } else {
        BackHandler(enabled = editingAccount) { editingAccount = false }
        LoginScreen(
            currentUsername = state.username,
            currentToken = state.token,
            onBack = { editingAccount = false }.takeIf { state.isSignedIn },
            onSignOut = {
                store.signOut()
                editingAccount = false
                GitWidget.updateAll(context)
            },
            onSignedIn = { username, token, data ->
                store.signIn(username, token, data)
                editingAccount = false
                GitWidget.updateAll(context)
            }
        )
    }
}
