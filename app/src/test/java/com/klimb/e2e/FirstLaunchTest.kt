package com.klimb.e2e

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.klimb.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.SQLiteMode

/** L'appli entière, de l'installation à la première séance ouverte : ce que les tests des moteurs ne voient pas. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class FirstLaunchTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun waitFor(tag: String) = compose.waitUntil(30_000) { compose.onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().isNotEmpty() }

    private fun back() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test fun fromAnEmptyAppToTheFirstSession() {
        waitFor("setup-profile")
        compose.onNodeWithTag("setup-profile").performClick()
        waitFor("climbing-days-4")
        compose.onNodeWithTag("climbing-days-4").performScrollTo().performClick().assertIsSelected()
        compose.onNodeWithTag("save-settings").performClick()

        waitFor("open-today")
        compose.onNodeWithTag("open-today").performScrollTo().performClick()
        waitFor("session")
        compose.onNodeWithTag("session").performScrollToNode(hasTestTag("block-1"))
        compose.onNodeWithTag("block-1").performClick()
        waitFor("exercise-steps")
        compose.onNodeWithTag("exercise-steps").assertIsDisplayed()
        back()
        back()

        compose.onNodeWithTag("tab-plan").performClick()
        waitFor("plan")
        compose.onNodeWithTag("tab-options").performClick()
        waitFor("options")
    }
}
