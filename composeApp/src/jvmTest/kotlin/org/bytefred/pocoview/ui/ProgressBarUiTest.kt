package org.bytefred.pocoview.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.pocoview.core.Pt
import org.bytefred.pocoview.core.randomPointSet
import kotlin.random.Random
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * A running operation shows a non-modal bar above the canvas (progress, Abort) instead of a dialog;
 * Abort or Escape stop it, an edit stops it with a note, and the run stays one undo step.
 */
@OptIn(ExperimentalTestApi::class)
class ProgressBarUiTest {
    private val start = randomPointSet(14, 1000, Random(5))

    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default)).apply { loadPoints("t", start) }

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun ComposeUiTest.startRepeat(s: AppState) {
        setContent { App(s, DialogKind.NONE) }
        runOnIdle { s.beautify(repeat = true) }
        waitUntil(timeoutMillis = 5_000) { onAllNodes(hasTestTag("progress-bar")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test
    fun aBarNotADialogAndAbortKeepsTheResult() = runComposeUiTest {
        val s = state()
        startRepeat(s)
        // the canvas stays visible and reachable: no dialog over it
        onNodeWithTag("canvas").assertExists()
        assertTrue(onAllNodes(hasTestTag("progress-text")).fetchSemanticsNodes().isNotEmpty())
        onNodeWithTag("progress-abort").performClick()
        waitForIdle()
        onNodeWithTag("progress-bar").assertDoesNotExist()
        assertNull(s.busy)
        assertEquals("Beautify: aborted", s.status?.text)
    }

    @Test
    fun escapeAbortsARun() = runComposeUiTest {
        val s = state()
        startRepeat(s)
        onNodeWithTag("canvas").performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        assertNull(s.busy)
        onNodeWithTag("progress-bar").assertDoesNotExist()
    }

    @Test
    fun aDragDuringARepeatRunStopsItWithANoteAndUndoGoesBack() = runComposeUiTest {
        val s = state()
        startRepeat(s)
        // the run has made a step (its undo step)
        waitUntil(timeoutMillis = 10_000) { s.canUndo }
        runOnIdle {
            s.beginDrag(0)
            val p = s.points[0]
            s.dragTo(0, Pt(p.x + 1, p.y + 1))
        }
        waitForIdle()
        assertNull(s.busy)
        assertEquals("Beautify: stopped by an edit", s.status?.text)
        onNodeWithTag("progress-bar").assertDoesNotExist()
        // the drag, then the whole run
        runOnIdle { s.undo(); s.undo() }
        assertEquals(start, s.points)
    }

    /** M, B and Enter start no second run while one runs (the run goes on, no "stopped" note). */
    @Test
    fun keysStartNothingDuringARun() = runComposeUiTest {
        val s = state()
        startRepeat(s)
        val label = s.busy
        for (k in listOf(Key.M, Key.B, Key.Enter)) onNodeWithTag("canvas").performKeyInput { pressKey(k) }
        waitForIdle()
        assertEquals(label, s.busy)
        assertTrue(s.status?.text?.contains("stopped") != true)
        onNodeWithTag("progress-abort").performClick()
    }

    /** After undo the note stays shown, but the next edit clears it as any message. */
    @Test
    fun theStopNoteDoesNotOutliveTheNextEdit() = runComposeUiTest {
        val s = state()
        startRepeat(s)
        waitUntil(timeoutMillis = 10_000) { s.canUndo }
        runOnIdle { s.undo() }
        assertEquals("Beautify: stopped by an edit", s.status?.text)
        runOnIdle { s.deletePoint(0) }
        assertNull(s.status)
    }

    @Test
    fun undoDuringARunRestoresTheStart() = runComposeUiTest {
        val s = state()
        startRepeat(s)
        waitUntil(timeoutMillis = 10_000) { s.canUndo }
        runOnIdle { s.undo() }
        waitForIdle()
        assertNull(s.busy)
        assertEquals(start, s.points)
    }
}
