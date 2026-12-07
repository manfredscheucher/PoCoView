package org.bytefred.pocoview.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.pocoview.core.Pt
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The app name in the menu bar and the file name, n and messages in the toolbar (no status bar). */
@OptIn(ExperimentalTestApi::class)
class HeaderUiTest {
    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun SemanticsNodeInteraction.text() =
        fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text)?.joinToString("") { it.text }

    @Test
    fun headerAndToolbarStatus() = runComposeUiTest {
        val s = state()
        setContent { App(s, DialogKind.NONE) }
        // the desktop build shows the app name without the web subtitle
        onNodeWithText("PoCoView").assertIsDisplayed()
        val status = onNodeWithTag("toolbar-status")
        status.assertIsDisplayed()
        assertEquals("n13-c1-min-convex-3-4-5-holes  ·  n = 13", status.text())

        s.showInfo("Saved x.json")
        waitForIdle()
        assertEquals("n13-c1-min-convex-3-4-5-holes  ·  n = 13  ·  Saved x.json", status.text())

        val line = listOf(Pt(0, 0), Pt(1, 1), Pt(2, 2), Pt(0, 5))
        s.loadSets("two", listOf(line, line))
        s.showSet(1)
        waitForIdle()
        assertEquals("two · set 2/2  ·  n = 4  ·  NOT in general position", status.text()?.substringBefore("  ·  Loaded"))
    }

    @Test
    fun setNavigationStaysOnOneRowOnAPhone() = runComposeUiTest {
        val s = state()
        setContent { Box(Modifier.size(390.dp, 844.dp)) { App(s, DialogKind.NONE) } }
        val sq = listOf(Pt(0, 0), Pt(10, 0), Pt(0, 10), Pt(10, 10))
        s.loadSets("four", List(4) { sq })
        waitForIdle()
        val back = onNodeWithText("<").fetchSemanticsNode().boundsInRoot
        val next = onNodeWithText(">").fetchSemanticsNode().boundsInRoot
        assertEquals(back.top, next.top, 0.5f)
        assertTrue(next.left > back.left)
    }

    @Test
    fun aboutShowsVersionInformationOnClick() = runComposeUiTest {
        setContent { App(state(), DialogKind.ABOUT) }
        onNodeWithText("github.com/manfredscheucher/PoCoView", substring = true).assertExists()
        onNodeWithText("Related links").assertExists()
        // the feedback box is the last thing in the dialog
        val feedback = onNodeWithText("Interesting point configurations, ideas or general feedback?").fetchSemanticsNode().positionInRoot.y
        assertTrue(feedback > onNodeWithText("License texts").fetchSemanticsNode().positionInRoot.y)
        onNodeWithText("Built: ", substring = true).assertDoesNotExist()
        onNodeWithText("Version information").performClick()
        waitForIdle()
        onNodeWithText("Built: ", substring = true).assertExists()
        onNodeWithText("Hide version information").performClick()
        waitForIdle()
        onNodeWithText("Built: ", substring = true).assertDoesNotExist()
    }

    @Test
    fun welcomeIsANoticeWithExamples() = runComposeUiTest {
        val s = state()
        setContent { App(s) }
        // with the Feedback and Source links, as ksat-chess's
        onNodeWithTag("notice-text").assertTextEquals("$WELCOME_NOTICE Feedback welcome · Source")
        onNodeWithTag("notice-action").assertTextEquals("Examples").performClick()
        waitForIdle()
        // the Examples dialog is open, the notice closed
        onNodeWithText("Load").assertIsDisplayed()
        onNodeWithTag("notice-bar").assertDoesNotExist()
    }

    @Test
    fun welcomeDontShowAgainIsRemembered() = runComposeUiTest {
        setContent { App(state()) }
        onNodeWithTag("notice-dont-show").performClick()
        waitForIdle()
        onNodeWithTag("notice-bar").assertDoesNotExist()
        assertEquals("off", loadPref(WELCOME_PREF))
    }
}
