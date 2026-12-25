package com.danycli.gitstreakwidget.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.danycli.gitstreakwidget.FetchError
import com.danycli.gitstreakwidget.FetchResult
import com.danycli.gitstreakwidget.R
import com.danycli.gitstreakwidget.StreakData
import com.danycli.gitstreakwidget.StreakSync
import com.danycli.gitstreakwidget.ui.theme.Danger
import com.danycli.gitstreakwidget.ui.theme.GreenButton
import com.danycli.gitstreakwidget.ui.theme.TextMuted
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val CREATE_TOKEN_URL =
    "https://github.com/settings/tokens/new?description=GitStreak&scopes=read:user"

private val USERNAME = Regex("^[a-zA-Z0-9](?:[a-zA-Z0-9]|-(?=[a-zA-Z0-9])){0,38}$")

/** Accepts what people paste: "@name" and "https://github.com/name/" too. */
internal fun cleanUsername(input: String): String = input.trim()
    .replace(Regex("^(https?://)?(www\\.)?github\\.com/", RegexOption.IGNORE_CASE), "")
    .removePrefix("@")
    .trimEnd('/')

@StringRes
internal fun usernameError(username: String): Int? = when {
    username.isEmpty() -> R.string.error_username_empty
    !USERNAME.matches(username) -> R.string.error_username_invalid
    else -> null
}

/**
 * First start and account settings. [onSignedIn] gets the data that proved the account works, so
 * nothing has to be fetched twice.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(
    currentUsername: String,
    currentToken: String,
    onSignedIn: (String, String, StreakData) -> Unit,
    onBack: (() -> Unit)? = null,
    onSignOut: () -> Unit = {}
) {
    var username by rememberSaveable { mutableStateOf(currentUsername) }
    // Not saveable: that would write the token to disk in plain text.
    var token by remember { mutableStateOf(currentToken) }
    var tokenVisible by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Int?>(null) }
    var isTokenError by remember { mutableStateOf(false) }
    var confirmSignOut by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val isEditing = onBack != null

    fun submit() {
        if (isLoading) return
        val name = cleanUsername(username)
        val pat = token.trim()
        isTokenError = false
        error = usernameError(name)
        if (error != null) return
        isLoading = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { StreakSync.fetch(name, pat) }
            isLoading = false
            when (result) {
                is FetchResult.Success -> onSignedIn(name, pat, result.data)
                is FetchResult.Error -> {
                    error = result.error.message
                    isTokenError = result.error == FetchError.BAD_TOKEN
                }
            }
        }
    }

    Scaffold(
        topBar = {
            if (onBack != null) {
                TopAppBar(
                    title = { Text(stringResource(R.string.account_title)) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                        }
                    }
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            if (!isEditing) {
                Spacer(Modifier.height(48.dp))
                Image(painterResource(R.drawable.ic_fire_mascot), null, Modifier.size(88.dp))
                Spacer(Modifier.height(24.dp))
                Text(
                    stringResource(R.string.login_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    stringResource(R.string.login_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextMuted
                )
                Spacer(Modifier.height(32.dp))
            }

            OutlinedTextField(
                value = username,
                onValueChange = { username = it; error = null },
                label = { Text(stringResource(R.string.login_username)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_github), null, Modifier.size(20.dp)) },
                supportingText = error?.takeIf { !isTokenError }?.let { { Text(stringResource(it)) } },
                isError = error != null && !isTokenError,
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(onGo = { submit() }),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = token,
                onValueChange = { token = it; error = null },
                label = { Text(stringResource(R.string.login_token)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_key), null, Modifier.size(20.dp)) },
                trailingIcon = {
                    if (token.isNotEmpty()) {
                        IconButton(onClick = { tokenVisible = !tokenVisible }) {
                            Icon(
                                painterResource(if (tokenVisible) R.drawable.ic_visibility_off else R.drawable.ic_visibility),
                                stringResource(if (tokenVisible) R.string.login_token_hide else R.string.login_token_show)
                            )
                        }
                    }
                },
                supportingText = {
                    Text(stringResource(error?.takeIf { isTokenError } ?: R.string.login_token_help))
                },
                isError = isTokenError && error != null,
                singleLine = true,
                visualTransformation = if (tokenVisible) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(onGo = { submit() }),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )
            TextButton(onClick = { uriHandler.openUri(CREATE_TOKEN_URL) }) {
                Text(stringResource(R.string.login_token_create))
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = ::submit,
                enabled = !isLoading,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GreenButton,
                    contentColor = Color.White,
                    disabledContainerColor = GreenButton.copy(alpha = 0.5f)
                ),
                modifier = Modifier.fillMaxWidth().height(52.dp)
            ) {
                if (isLoading) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = Color.White, strokeWidth = 2.5.dp)
                } else {
                    Text(
                        stringResource(if (isEditing) R.string.login_save else R.string.login_start),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
            }
            if (isEditing) {
                Spacer(Modifier.height(8.dp))
                TextButton(
                    onClick = { confirmSignOut = true },
                    colors = ButtonDefaults.textButtonColors(contentColor = Danger),
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text(stringResource(R.string.sign_out))
                }
            }
        }
    }

    if (confirmSignOut) {
        AlertDialog(
            onDismissRequest = { confirmSignOut = false },
            title = { Text(stringResource(R.string.sign_out_title)) },
            text = { Text(stringResource(R.string.sign_out_body)) },
            confirmButton = {
                TextButton(
                    onClick = { confirmSignOut = false; onSignOut() },
                    colors = ButtonDefaults.textButtonColors(contentColor = Danger)
                ) { Text(stringResource(R.string.sign_out)) }
            },
            dismissButton = {
                TextButton(onClick = { confirmSignOut = false }) { Text(stringResource(R.string.cancel)) }
            }
        )
    }
}
