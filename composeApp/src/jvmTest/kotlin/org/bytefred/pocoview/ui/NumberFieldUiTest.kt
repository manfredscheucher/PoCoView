package org.bytefred.pocoview.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.pocoview.core.FAMILIES
import org.bytefred.pocoview.core.loadExamples
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The compact number fields: size, typing, and the −/+ buttons (real clicks). */
@OptIn(ExperimentalTestApi::class)
class NumberFieldUiTest {
    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    @Test
    fun randomDialogNStepsAndTypes() = runComposeUiTest {
        val s = state()
        setContent { App(s, DialogKind.RANDOM) }
        val field = onNodeWithTag("number-n")
        val plus = onNodeWithTag("number-n-plus")
        val minus = onNodeWithTag("number-n-minus")
        // as high as a button, far below Material's 280 dp text field width
        val b = field.getUnclippedBoundsInRoot()
        assertEquals(40.dp, b.bottom - b.top)
        val pb = plus.getUnclippedBoundsInRoot()
        assertEquals(40.dp, pb.bottom - pb.top)
        assertTrue(b.right - b.left < 60.dp, "3 digits: ${b.right - b.left}")

        assertEquals(12, s.randomN)
        plus.performClick()
        waitForIdle()
        assertEquals(13, s.randomN)
        minus.performClick()
        minus.performClick()
        waitForIdle()
        assertEquals(11, s.randomN)

        field.performTextReplacement("200")
        waitForIdle()
        assertEquals(200, s.randomN)
        plus.assertIsNotEnabled()
        // typing out of range is not taken, Generate is off; − clamps back into range
        val generate = onNodeWithText("Generate")
        field.performTextReplacement("250")
        waitForIdle()
        assertEquals(200, s.randomN)
        generate.assertIsNotEnabled()
        minus.performClick()
        waitForIdle()
        assertEquals(200, s.randomN)
        field.assertTextEquals("200")
        generate.assertIsEnabled()
        // clearing to retype keeps the value
        field.performTextReplacement("")
        waitForIdle()
        assertEquals(200, s.randomN)
        generate.assertIsNotEnabled()
        field.performTextReplacement("0")
        waitForIdle()
        assertEquals(200, s.randomN)
        field.performTextReplacement("1")
        waitForIdle()
        minus.assertIsNotEnabled()
        plus.assertIsEnabled()
    }

    @Test
    fun gridFieldFitsNineDigits() = runComposeUiTest {
        val s = state()
        setContent { App(s, DialogKind.RANDOM) }
        val b = onNodeWithTag("number-grid").getUnclippedBoundsInRoot()
        assertTrue(b.right - b.left < 100.dp, "9 digits: ${b.right - b.left}")
        onNodeWithTag("number-grid").performTextReplacement("5000")
        waitForIdle()
        assertEquals(5000L, s.randomGrid)
        onNodeWithTag("number-grid-plus").performClick()
        waitForIdle()
        assertEquals(5001L, s.randomGrid)
    }

    @Test
    fun familyNSteps() = runComposeUiTest {
        val s = state()
        val f = FAMILIES.first { it.name == "Convex position" }
        s.examples.expanded.add("Families")
        s.examples.selected = ExampleChoice.Family(f)
        setContent { App(s, DialogKind.EXAMPLES) }
        val before = s.examples.familyN[f.id]
        onNodeWithTag("number-n-plus").performClick()
        waitForIdle()
        assertEquals((before ?: 16) + 1, s.examples.familyN[f.id])
    }

    @Test
    fun orderTypeIsPickedWithTheNumberFieldAndLoadsTheWholeFile() = runComposeUiTest {
        val s = state()
        setContent { App(s, DialogKind.EXAMPLES) }
        onNodeWithText("Database").performScrollTo().performClick()
        onNodeWithText("Order Types").performScrollTo().performClick()
        onNodeWithText("n = 7 (135)").performScrollTo().performClick()
        val field = onNodeWithTag("number-order type")
        val minus = onNodeWithTag("number-order type-minus")
        val plus = onNodeWithTag("number-order type-plus")
        val load = onNodeWithText("Load")
        field.assertTextEquals("1")
        minus.assertIsNotEnabled()
        plus.performClick()
        plus.performClick()
        field.assertTextEquals("3")
        assertEquals(3, s.examples.orderType[7])

        // out of range: red, Load off; − clamps back into range
        field.performTextReplacement("136")
        load.assertIsNotEnabled()
        plus.assertIsNotEnabled()
        assertEquals(3, s.examples.orderType[7])
        minus.performClick()
        field.assertTextEquals("135")
        load.assertIsEnabled()
        field.performTextReplacement("")
        load.assertIsNotEnabled()
        field.performTextReplacement("17")
        load.assertIsEnabled()

        load.performClick()
        waitForIdle()
        val file = loadExamples().orderTypes.first { it.n == 7 }
        assertEquals(135, s.sets.size)
        assertEquals(16, s.setIndex)
        assertEquals(file.sets[16], s.points)
        assertEquals("otypes07 · set 17/135", s.title)
        onNodeWithTag("notice-text").assertTextEquals(setsNotice(135))
        // the other order types of the file stay reachable with set i/n
        s.showSet(17)
        waitForIdle()
        assertEquals(file.sets[17], s.points)
        assertEquals("otypes07 · set 18/135", s.title)
    }

    @Test
    fun decimalFieldStepsRoundedAndClampedAndKeepsDecimals() = runComposeUiTest {
        val s = state()
        var v by mutableStateOf(1.05)
        setContent { DecimalField(s, "alpha", v, 0.05, 0.0..100.0, { v = it }) }
        onNodeWithTag("number-alpha").performTextReplacement("1.2")
        waitForIdle()
        assertEquals(1.2, v)
        // half typed: the value stays
        onNodeWithTag("number-alpha").performTextReplacement(".")
        waitForIdle()
        assertEquals(1.2, v)
        // −/+ by the step, rounded to its decimals (no float noise)
        onNodeWithTag("number-alpha").performTextReplacement("0.1")
        onNodeWithTag("number-alpha-plus").performClick()
        onNodeWithTag("number-alpha-plus").performClick()
        waitForIdle()
        assertEquals(0.2, v)
        onNodeWithTag("number-alpha").assertTextEquals("0.2")
        // out of range: not taken
        onNodeWithTag("number-alpha").performTextReplacement("200")
        waitForIdle()
        assertEquals(0.2, v)
    }

    /** More decimals than the step has can be typed (acceleration 0.25 with step 0.1). */
    @Test
    fun decimalFieldTakesMoreDecimalsThanTheStep() = runComposeUiTest {
        val s = state()
        var v by mutableStateOf(0.0)
        setContent { DecimalField(s, "acceleration", v, 0.1, 0.0..1.0, { v = it }) }
        onNodeWithTag("number-acceleration").performTextReplacement("0.25")
        waitForIdle()
        assertEquals(0.25, v)
        onNodeWithTag("number-acceleration").assertTextEquals("0.25")
    }

    @Test
    fun decimalFieldClampsAtTheEnds() = runComposeUiTest {
        val s = state()
        var v by mutableStateOf(0.999)
        setContent { DecimalField(s, "dT", v, 0.001, 0.0..1.0, { v = it }) }
        onNodeWithTag("number-dT-plus").performClick()
        waitForIdle()
        assertEquals(1.0, v)
        onNodeWithTag("number-dT-plus").assertIsNotEnabled()
        onNodeWithTag("number-dT-minus").performClick()
        waitForIdle()
        assertEquals(0.999, v)
    }

    /** bounddiam documents -1 (start diameter): its field takes a minus, and − reaches -1 from 0. */
    @Test
    fun boundDiamTakesMinusOne() = runComposeUiTest {
        val s = state()
        var v by mutableStateOf(0)
        setContent { NumberField(s, "bounddiam", v, -1..999_999, { v = it }) }
        onNodeWithTag("number-bounddiam-minus").performClick()
        waitForIdle()
        assertEquals(-1, v)
        onNodeWithTag("number-bounddiam-minus").assertIsNotEnabled()
        onNodeWithTag("number-bounddiam").performTextReplacement("5")
        onNodeWithTag("number-bounddiam").performTextReplacement("-1")
        waitForIdle()
        assertEquals(-1, v)
        // no minus where the range has no negative values
        var t by mutableStateOf(3)
        setContent { NumberField(s, "trials", t, PARAM_RANGE, { t = it }) }
        onNodeWithTag("number-trials").performTextReplacement("-4")
        waitForIdle()
        onNodeWithTag("number-trials").assertTextEquals("4")
    }

    @Test
    fun maxWidgetsIsANumberField() = runComposeUiTest {
        val s = state()
        var v by mutableStateOf(2)
        setContent { NumberField(s, "Max. widgets", v, 1..4, { v = it }) }
        onNodeWithTag("number-Max. widgets-plus").performClick()
        onNodeWithTag("number-Max. widgets-plus").performClick()
        waitForIdle()
        assertEquals(4, v)
        onNodeWithTag("number-Max. widgets-plus").assertIsNotEnabled()
        onNodeWithTag("number-Max. widgets").performTextReplacement("9")
        waitForIdle()
        assertEquals(4, v)
    }

    /** Reset of an optimizer box shows the reset value, also when the value itself did not change. */
    @Test
    fun resetRestoresAnInvalidField() = runComposeUiTest {
        val s = state()
        setContent { App(s, DialogKind.NONE) }
        if (Widget.OPTIMIZE !in s.openWidgets) runOnIdle { s.toggleWidget(Widget.OPTIMIZE) }
        val trials = onAllNodes(hasTestTag("number-trials"))[0]
        trials.performTextReplacement("")
        waitForIdle()
        assertEquals(10, s.minimizeSettings.trials)
        onAllNodes(hasText("Reset") and hasClickAction())[0].performClick()
        waitForIdle()
        onAllNodes(hasTestTag("number-trials"))[0].assertTextEquals("10")
    }

    private fun SemanticsNodeInteractionsProvider.onAllTags(tag: String) =
        onAllNodes(hasTestTag(tag)).fetchSemanticsNodes().size
}
