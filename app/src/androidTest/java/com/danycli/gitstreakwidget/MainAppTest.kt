package com.danycli.gitstreakwidget

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.danycli.gitstreakwidget.ui.LoginScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MainAppTest {

    @get:Rule
    val compose = createComposeRule()

    private fun showLogin() = compose.setContent {
        LoginScreen(currentUsername = "", currentToken = "", onSignedIn = { _, _, _ -> })
    }

    @Test
    fun emptyUsernameIsRejected() {
        showLogin()
        compose.onNodeWithText("Enter your GitHub username").assertDoesNotExist()
        compose.onNodeWithText("Start tracking").performScrollTo().performClick()
        compose.onNodeWithText("Enter your GitHub username").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun invalidUsernameIsRejected() {
        showLogin()
        compose.onNodeWithText("GitHub username").performTextInput("-invalid")
        compose.onNodeWithText("Start tracking").performScrollTo().performClick()
        compose.onNodeWithText("That is not a valid GitHub username").performScrollTo().assertIsDisplayed()
    }
}
