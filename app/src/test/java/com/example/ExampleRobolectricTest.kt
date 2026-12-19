package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.auth.EgyptPhoneValidator
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule(order = 0)
    val firebaseInitRule = object : ExternalResource() {
        override fun before() {
            val context = ApplicationProvider.getApplicationContext<Context>()
            if (FirebaseApp.getApps(context).isEmpty()) {
                FirebaseApp.initializeApp(
                    context,
                    FirebaseOptions.Builder()
                        .setApplicationId("1:544409963934:android:05796695afa9d4a3571a8f")
                        .setApiKey("AIzaSyDummyTestKeyForRobolectric")
                        .setProjectId("gen-lang-client-0274495224")
                        .build()
                )
            }
        }
    }

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `read string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("الفيومي ترانسبورت", appName)
    }

    @Test
    fun `egypt phone validator normalizes valid mobile prefixes to E164`() {
        assertEquals("+201012345678", EgyptPhoneValidator.normalizeToE164("01012345678"))
        assertEquals("+201112345678", EgyptPhoneValidator.normalizeToE164("+201112345678"))
        assertEquals("+201212345678", EgyptPhoneValidator.normalizeToE164("1212345678"))
        assertEquals("+201512345678", EgyptPhoneValidator.normalizeToE164("201512345678"))
        assertNull(EgyptPhoneValidator.normalizeToE164("01312345678"))
        assertNull(EgyptPhoneValidator.normalizeToE164("010123"))
        assertEquals("+2010••••••78", EgyptPhoneValidator.maskE164("+201012345678"))
    }

    @Test
    fun `main activity shows onboarding before auth and phone flow`() {
        composeRule.waitUntil(timeoutMillis = 10_000L) {
            composeRule.onAllNodesWithTag("welcome_intro_skip_button").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("welcome_intro_skip_button").performClick()

        composeRule.waitUntil(timeoutMillis = 5_000L) {
            composeRule.onAllNodesWithTag("google_sign_in_button").fetchSemanticsNodes().isNotEmpty()
        }

        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeRule.onNodeWithTag("phone_sign_in_button").assertIsDisplayed()
        composeRule.onNodeWithTag("passkey_sign_in_button").assertIsDisplayed()

        composeRule.onNodeWithTag("phone_sign_in_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("أهلاً بيك في الفيومي").assertIsDisplayed()
        composeRule.onNodeWithTag("phone_number_input").performTextInput("0130000")
        composeRule.onNodeWithTag("phone_next_button").performClick()
        composeRule.onNodeWithText("يرجى إدخال رقم موبايل مصري صحيح (مثال: 01012345678)")
            .assertIsDisplayed()
    }
}
