package com.klimb.e2e

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.klimb.KlimbApp
import com.klimb.MainActivity
import com.klimb.data.UserProfile
import com.klimb.data.WeakPoint
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Le bilan des points faibles arrive des semaines après l'installation : aucun autre parcours ne le montre. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class WeakPointsCheckInTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private fun shown(matcher: SemanticsMatcher) = compose.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()

    @Test fun theSameWeakPointsCanBeKeptInOneTap() {
        val repo = (compose.activity.application as KlimbApp).repository
        val weakPoints = listOf(WeakPoint.SLAB, WeakPoint.DYNAMIC)
        runBlocking { repo.saveProfile(UserProfile(weakPoints = weakPoints, weakPointsCheckedOn = repo.today() - 40)) }
        compose.waitUntil(30_000) { shown(hasScrollToNodeAction()) }

        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("keep-weak-points"))
        compose.onNodeWithTag("keep-weak-points").assertWidthIsAtLeast(80.dp).performClick()
        compose.waitUntil(30_000) { !shown(hasTestTag("keep-weak-points")) }

        val saved = runBlocking { repo.profile.first()!! }
        assertEquals(weakPoints, saved.weakPoints)
        assertEquals(repo.today(), saved.weakPointsCheckedOn)
    }
}
