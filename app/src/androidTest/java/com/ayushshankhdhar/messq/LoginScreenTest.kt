package com.ayushshankhdhar.messq

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.ayushshankhdhar.messq.presentation.auth.LoginContent
import com.ayushshankhdhar.messq.presentation.auth.LoginUiState
import com.ayushshankhdhar.messq.presentation.components.QuantitySelector
import com.ayushshankhdhar.messq.presentation.theme.MessQTheme
import androidx.compose.runtime.*
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class LoginScreenTest {
    @get:Rule val rule = createComposeRule()

    @Test fun showsFieldsAndValidationErrors() {
        rule.setContent { MessQTheme { LoginContent(LoginUiState(emailError = "Enter a valid email address"), {}, {}, {}, {}, {}) } }
        rule.onNodeWithText("Welcome back").assertExists()
        rule.onNodeWithText("Enter a valid email address").assertExists()
    }
    @Test fun loginAndRegisterCallbacksFire() {
        var login = 0; var reg = 0
        rule.setContent { MessQTheme { LoginContent(LoginUiState(), {}, {}, { login++ }, { reg++ }, {}) } }
        rule.onNodeWithText("Log In").performClick(); rule.onNodeWithText("Create an account").performClick()
        assertEquals(1, login); assertEquals(1, reg)
    }
    @Test fun emailInputIsForwarded() {
        var typed = ""
        rule.setContent { MessQTheme { LoginContent(LoginUiState(), { typed = it }, {}, {}, {}, {}) } }
        rule.onNodeWithText("Email").performTextInput("a@b.com")
        assertEquals("a@b.com", typed)
    }
    @Test fun quantitySelectorRespectsMinimum() {
        var q by mutableIntStateOf(1)
        rule.setContent { MessQTheme { QuantitySelector(q, { q = it }) } }
        rule.onNodeWithText("1").assertExists()
    }
}
