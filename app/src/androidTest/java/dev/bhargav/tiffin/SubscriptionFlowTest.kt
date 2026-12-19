package dev.bhargav.tiffin

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SubscriptionFlowTest {
    @get:Rule val compose = createEmptyComposeRule()
    private val prefs get() = InstrumentationRegistry.getInstrumentation().targetContext
        .getSharedPreferences("tiffin-v1", Context.MODE_PRIVATE)

    @Before fun reset() { assertTrue(prefs.edit().clear().commit()) }

    @Test fun thirdColdLaunchTriggersOnceAndRotationPreservesIt() {
        repeat(2) { i ->
            ActivityScenario.launch(MainActivity::class.java).use {
                waitFor("Janaki’s Kitchen")
                assertEquals(i + 1, prefs.getInt("launches", 0))
                compose.onNodeWithText("Lunch, sorted.").assertDoesNotExist()
            }
        }
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            waitFor("Lunch, sorted.")
            compose.onNodeWithText("₹1 is charged now.", substring = true).assertIsDisplayed()
            scenario.recreate()
            waitFor("Lunch, sorted.")
            assertEquals(3, prefs.getInt("launches", 0))
            compose.onNodeWithText("Continue browsing", substring = true).performClick()
            waitFor("Janaki’s Kitchen")
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            waitFor("Janaki’s Kitchen")
            compose.onNodeWithText("Lunch, sorted.").assertDoesNotExist()
        }
    }

    @Test fun purchasePersistsAcrossActivityRecreationAndFreshLaunch() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            openFirstKitchen()
            compose.onNodeWithText("Subscribe").performClick()
            waitFor("Start ₹1 demo trial")
            compose.onNodeWithText("Start ₹1 demo trial").performClick()
            waitFor("DEMO SUBSCRIPTION ACTIVE")
            assertTrue(prefs.getLong("trialAt", 0) > 0)
            scenario.recreate()
            waitFor("DEMO SUBSCRIPTION ACTIVE")
            compose.onNodeWithText("Subscribe").assertDoesNotExist()
        }
        ActivityScenario.launch(MainActivity::class.java).use {
            openFirstKitchen()
            waitFor("DEMO SUBSCRIPTION ACTIVE")
            compose.onNodeWithText("Lunch, sorted.").assertDoesNotExist()
        }
    }

    private fun openFirstKitchen() {
        waitFor("Janaki’s Kitchen")
        compose.onNodeWithText("Janaki’s Kitchen").performClick()
        waitFor("This week’s menu")
    }

    private fun waitFor(text: String) = compose.waitUntil(timeoutMillis = 15_000) {
        compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty()
    }
}

