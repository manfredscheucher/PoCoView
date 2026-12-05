package org.bytefred.pocoview.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.pocoview.core.Encoding
import org.bytefred.pocoview.core.Pt
import org.bytefred.pocoview.core.randomPointSet
import kotlin.random.Random
import kotlin.test.BeforeTest
import kotlin.test.Test

/** The Encodings part of the Data widget: collapsed until shown, the three strings (pyotlib2 values), the reasons. */
@OptIn(ExperimentalTestApi::class)
class EncodingsUiTest {
    private val seven = listOf(0, 0, 13, 2, 21, 11, 15, 20, 4, 17, 8, 9, 12, 7).chunked(2).map { Pt(it[0].toLong(), it[1].toLong()) }

    private fun state(p: List<Pt> = seven) = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default)).apply { loadPoints("t", p) }

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun ComposeUiTest.show(s: AppState) {
        setContent { WidgetContent(s, Widget.DATA) {} }
        onNodeWithTag("encodings-toggle").performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.awaitText(text: String) {
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithTextCount(text) > 0 }
    }

    private fun ComposeUiTest.onAllNodesWithTextCount(text: String) =
        onAllNodes(hasText(text)).fetchSemanticsNodes().size

    @Test
    fun collapsedByDefaultThenTheThreeEncodings() = runComposeUiTest {
        val s = state()
        setContent { WidgetContent(s, Widget.DATA) {} }
        onNodeWithTag("encoding-text").assertDoesNotExist()
        onNodeWithTag("encodings-toggle").performClick()
        awaitText("++++++++++-----++++++++--++++++++++")
        onNodeWithTag("encoding-ORDER_TYPE").performClick()
        awaitText("----------------------+--+++++-+---")
        onNodeWithTag("encoding-PROJECTIVE_CLASS").performClick()
        awaitText("------------------------+----++++++")
        onNodeWithText("35 characters").assertExists()
    }

    @Test
    fun moveToInfinityKeepsTheProjectiveClassEncoding() = runComposeUiTest {
        val s = state()
        show(s)
        onNodeWithTag("encoding-PROJECTIVE_CLASS").performClick()
        awaitText("------------------------+----++++++")
        runOnIdle { s.movePointToInfinity(0) }
        awaitText("------------------------+----++++++")
        onNodeWithTag("encoding-ORDER_TYPE").performClick()
        // another order type of the same class
        waitUntil(timeoutMillis = 5_000) { onAllNodesWithTextCount("----------------------+--+++++-+---") == 0 && onAllNodesWithTextCount("computing…") == 0 }
    }

    @Test
    fun reasonsInsteadOfStrings() = runComposeUiTest {
        val s = state(seven + Pt(26, 4))
        show(s)
        awaitText("Chirotope: needs general position")
        runOnIdle { s.loadPoints("big", randomPointSet(101, 100_000, Random(1))) }
        waitForIdle()
        onNodeWithTag("encoding-PROJECTIVE_CLASS").assertIsNotEnabled()
        runOnIdle { s.encoding = Encoding.PROJECTIVE_CLASS }
        awaitText("Projective class: up to $PROJECTIVE_CLASS_MAX_N points")
    }
}
