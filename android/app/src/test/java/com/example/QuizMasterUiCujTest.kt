package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.ui.QuizMasterApp
import com.example.ui.theme.QuizMasterTheme
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class QuizMasterUiCujTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: QuizMasterApplication

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        runBlocking {
            app.container.repository.logout()
            app.container.repository.setDarkTheme(false)
        }
    }

    private fun launchApp() {
        composeRule.setContent {
            QuizMasterTheme(darkTheme = false) {
                QuizMasterApp(container = app.container)
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `auth screen toggles register fields and light dark mode`() {
        launchApp()

        composeRule.onNodeWithTag("auth_mode_login").assertIsDisplayed()
        composeRule.onNodeWithTag("auth_mode_register").performClick()
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("auth_name_input").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("role_student_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("role_instructor_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("auth_theme_toggle").assertExists()
    }

    @Test
    fun `student demo login opens quizzes tab and starts quiz flow`() {
        launchApp()

        composeRule.onNodeWithTag("demo_student_button").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("quiz_card_11").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Quiz 1 - Android Components & Compose").assertIsDisplayed()

        composeRule.onNodeWithTag("start_quiz_button_11").performScrollTo().performClick()
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.onAllNodesWithTag("option_card_102").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("option_card_102").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("next_question_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Question 2 of 4 • 2 pts").assertIsDisplayed()
    }
}
