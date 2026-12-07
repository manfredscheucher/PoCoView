package org.bytefred.pocoview.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.pocoview.core.EXAMPLES
import org.bytefred.pocoview.core.FAMILIES
import org.bytefred.pocoview.core.HortonFamily
import org.bytefred.pocoview.core.ExampleGroup
import org.bytefred.pocoview.core.LambdaMatrix
import org.bytefred.pocoview.core.classSetsBuilt
import org.bytefred.pocoview.core.familyGenerations
import org.bytefred.pocoview.core.SquaredHortonFamily
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Examples dialog: supergroups and groups expand and collapse; collapsing the node that holds the selection clears it, so Load is off. */
@OptIn(ExperimentalTestApi::class)
class ExamplesDialogUiTest {
    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    @Test
    fun collapsingTheSelectionsGroupDisablesLoad() = runComposeUiTest {
        val s = state()
        setContent { App(s, DialogKind.EXAMPLES) }
        val load = onNodeWithText("Load")
        load.assertIsNotEnabled()
        onNodeWithText("Families").performClick()
        onNodeWithText(FAMILIES.first().name).performClick()
        load.assertIsEnabled()
        // collapsing another node keeps the selection
        onNodeWithText("Database").performClick()
        onNodeWithText("Database").performClick()
        load.assertIsEnabled()
        onNodeWithText("Families").performClick()
        load.assertIsNotEnabled()
        assertNull(s.examples.selected)
    }

    @Test
    fun collapsingAnOuterNodeClearsANestedSelection() {
        val ex = ExamplesState()
        val choice = ExampleChoice.Single(EXAMPLES.supergroups.first { it.id == "extremal" }.groups.first().examples.first())
        ex.toggle("SG/extremal")
        ex.toggle("G/extremal/holes")
        ex.selected = choice
        ex.toggle(FAMILIES_KEY)
        assertEquals(choice, ex.selected)
        ex.toggle("SG/extremal")
        assertNull(ex.selected)
        // the inner node stays open, so reopening the outer one shows it as it was
        assertEquals(setOf("G/extremal/holes", FAMILIES_KEY), ex.expanded.toSet())
    }

    @Test
    fun databaseNodeHoldsOrderTypesAndProjectiveClasses() = runComposeUiTest {
        val s = state()
        setContent { App(s, DialogKind.EXAMPLES) }
        val load = onNodeWithText("Load")
        // all collapsed: Database (Order Types, Projective Classes inside), the extremal sets, the families; no links node
        for (t in listOf("Database", "Extremal point sets", "Families")) onNodeWithText(t).assertExists()
        for (t in listOf("Order Types", "Projective Classes", "Links", "PoSeZo (Point Set Zoo)")) onNodeWithText(t).assertDoesNotExist()
        onNodeWithText("Database").performClick()
        assertAbove(onNodeWithText("Database"), onNodeWithText("Order Types"))
        assertAbove(onNodeWithText("Order Types"), onNodeWithText("Projective Classes"))
        assertAbove(onNodeWithText("Projective Classes"), onNodeWithText("Extremal point sets"))
        // no branding as a label anywhere in the tree
        onNodeWithText("Graz", substring = true).assertDoesNotExist()
        assertAbove(onNodeWithText("Families"), onNodeWithText("Know a set that belongs here", substring = true))
        onNodeWithText("Holes and convex gons").assertDoesNotExist()
        onNodeWithText("Extremal point sets").performClick()
        onNodeWithText("Bicolored sets").performScrollTo().performClick()
        onNodeWithText("n8-c2-no-monochromatic-3-hole").performScrollTo().performClick()
        load.assertIsEnabled()
        // collapsing the group of the selection clears it
        onNodeWithText("Bicolored sets").performScrollTo().performClick()
        load.assertIsNotEnabled()
        onNodeWithText("Order Types").performScrollTo().performClick()
        onNodeWithText("n = 5 (3)").performScrollTo().performClick()
        // the selected file: its chooser; the source (with its link) only behind the info element
        onNodeWithTag("number-order type").assertExists()
        onNodeWithText(ORDER_TYPES_SOURCE.title).assertDoesNotExist()
        onNodeWithTag("info-n = 5 (3)").performClick()
        onNodeWithText(ORDER_TYPES_SOURCE.title).performScrollTo().assertExists()
        load.performClick()
        waitForIdle()
        assertEquals(3, s.sets.size)
        assertEquals(EXAMPLES.orderTypes.first { it.n == 5 }.sets[0], s.points)
    }

    @Test
    fun loadsASingleSet() = runComposeUiTest {
        val s = state()
        setContent { App(s, DialogKind.EXAMPLES) }
        onNodeWithText("Extremal point sets").performClick()
        // the group header, not the Crossing number property of the widget behind the dialog
        onNode(hasText("Crossing number") and hasClickAction()).performScrollTo().performClick()
        onNodeWithText("n12-c1-min-crossing-number-153").performScrollTo().performClick()
        onNodeWithText("Load").performClick()
        waitForIdle()
        assertEquals(EXAMPLES.examples.first { it.name == "n12-c1-min-crossing-number-153" }.points, s.points)
    }

    @Test
    fun aSetShowsItsDescriptionAndItsSourcesBehindInfo() = runComposeUiTest {
        setContent { App(state(), DialogKind.EXAMPLES) }
        onNodeWithText("Extremal point sets").performClick()
        onNodeWithText("Holes and convex gons").performScrollTo().performClick()
        val e = EXAMPLES.examples.first { it.name == "n13-c1-min-convex-3-4-5-holes" }
        onNode(hasText(e.name) and hasText(e.description)).performScrollTo().assertExists()
        onNodeWithText(e.links.first().title).assertDoesNotExist()
        onNodeWithTag("info-${e.name}").performScrollTo().performClick()
        // note and reference, then the links in file order
        val order = listOf(e.note!! + "\n" + e.reference!!) + e.links.map { it.title }
        for ((a, b) in order.zipWithNext()) assertAbove(onNodeWithText(a), onNodeWithText(b))
    }

    @Test
    fun loadsASquaredHortonSet() = runComposeUiTest {
        val s = state()
        setContent { App(s, DialogKind.EXAMPLES) }
        onNodeWithText("Families").performClick()
        onNodeWithText(SquaredHortonFamily.name).performScrollTo().performClick()
        onNodeWithTag("number-n").performScrollTo().performTextReplacement("50")
        onNodeWithText("Load").performClick()
        waitForIdle()
        assertEquals(SquaredHortonFamily.generate(64), s.points)
    }

    @Test
    fun familiesConvexFirstReferencesBehindInfo() = runComposeUiTest {
        setContent { App(state(), DialogKind.EXAMPLES) }
        onNodeWithText("Families").performClick()
        assertEquals("Convex position", FAMILIES.first().name)
        assertAbove(onNodeWithText("Convex position"), onNodeWithText(HortonFamily.name))
        // no subtitle that only repeats the name
        assertEquals(null, FAMILIES.first().description)
        onNodeWithText("points in convex position", substring = true).assertDoesNotExist()
        val f = HortonFamily
        onNodeWithText(f.name).performClick()
        // what it is and where it is from: behind the (i), no line in front
        onNodeWithText(f.description!!, substring = true).assertDoesNotExist()
        onNodeWithTag("number-n").assertExists()
        onNodeWithText(f.references.first().text).assertDoesNotExist()
        onNodeWithTag("info-${f.name}").performClick()
        onNodeWithText(f.description!!, substring = true).assertExists()
        onNodeWithText(f.references.first().text).performScrollTo().assertExists()
    }

    /** Choosing a family or changing its n computes nothing (Horton was slow to select); only Load generates. */
    @Test
    fun choosingAFamilyComputesNothing() = runComposeUiTest {
        val s = state()
        setContent { App(s, DialogKind.EXAMPLES) }
        onNodeWithText("Families").performClick()
        val before = familyGenerations
        for (f in FAMILIES) {
            onNodeWithText(f.name).performScrollTo().performClick()
            onNodeWithTag("number-n-plus").performScrollTo().performClick()
            onNodeWithTag("number-n-minus").performClick()
            waitForIdle()
        }
        assertEquals(before, familyGenerations)
        onNodeWithText("Load").performClick()
        waitForIdle()
        assertEquals(before + 1, familyGenerations)
    }

    /** The projective classes: listed and selected without computing; Load brings all classes of n, canonically labeled. */
    @Test
    fun projectiveClassesComputeNothingUntilLoad() = runComposeUiTest {
        val s = state()
        setContent { App(s, DialogKind.EXAMPLES) }
        onNodeWithText("Database").performClick()
        onNodeWithText("Projective Classes").performClick()
        val before = classSetsBuilt
        onNodeWithText("n = 7 (11)").performScrollTo().performClick()
        onNodeWithTag("number-class-plus").performScrollTo().performClick()
        onNodeWithTag("number-class-plus").performClick()
        onNodeWithTag("info-n = 7 (11)").performClick()
        onNodeWithText(ORDER_TYPES_SOURCE.title).performScrollTo().assertExists()
        // the explanation is once at the group (its (i)), not on every leaf
        onNodeWithText(PROJECTIVE_CLASSES_INFO).assertDoesNotExist()
        onNodeWithTag("info-Projective Classes").performScrollTo().performClick()
        onNodeWithText(PROJECTIVE_CLASSES_INFO).performScrollTo().assertExists()
        waitForIdle()
        assertEquals(before, classSetsBuilt)
        onNodeWithText("Load").performClick()
        waitForIdle()
        assertEquals(before + 1, classSetsBuilt)
        val f = EXAMPLES.projectiveClasses.first { it.n == 7 }
        assertEquals(11, s.sets.size)
        assertEquals(f.classSets()[2], s.points)
        assertEquals(LambdaMatrix.of(f.sets[f.representatives[2] - 1]).lexMin().matrix, LambdaMatrix.of(s.points))
    }

    /** Each single set shows its size as a tag, and its colors where the group is not about them. */
    @Test
    fun setsShowTheirTags() = runComposeUiTest {
        setContent { App(state(), DialogKind.EXAMPLES) }
        onNodeWithText("Extremal point sets").performClick()
        onNodeWithText("Bicolored sets").performScrollTo().performClick()
        onNodeWithText("n = 22").performScrollTo().assertExists()
        onNodeWithText("2 colors").assertDoesNotExist()
        val e = EXAMPLES.examples.first { it.name == "n22-c2-no-monochromatic-4-hole" }
        assertEquals(listOf("n = 22", "2 colors"), tags(e, ExampleGroup("other", "Other")))
    }

    @Test
    fun openItemsShowTheCheckNeededTag() = runComposeUiTest {
        setContent { App(state(), DialogKind.EXAMPLES) }
        val tagsShown = { onAllNodesWithTag("check-needed").fetchSemanticsNodes().size }
        // no group title is open; two of the nine holes sets carry their source in the name (doc/CHECK_NEEDED.md)
        onNodeWithText("Database").performClick()
        onNodeWithText("Extremal point sets").performClick()
        assertEquals(0, tagsShown())
        onNodeWithText("Holes and convex gons").performScrollTo().performClick()
        assertEquals(2, tagsShown())
    }

    @Test
    fun anInvalidNumberDoesNotBlockAnotherChoice() = runComposeUiTest {
        setContent { App(state(), DialogKind.EXAMPLES) }
        val load = onNodeWithText("Load")
        onNodeWithText("Families").performClick()
        onNodeWithText(HortonFamily.name).performClick()
        onNodeWithTag("number-n").performTextReplacement("0")
        load.assertIsNotEnabled()
        onNodeWithText(FAMILIES.first().name).performClick()
        load.assertIsEnabled()
    }

    /** [a] is drawn above [b]. */
    private fun assertAbove(a: SemanticsNodeInteraction, b: SemanticsNodeInteraction) {
        val ta = a.fetchSemanticsNode().boundsInRoot.top
        val tb = b.fetchSemanticsNode().boundsInRoot.top
        assertTrue(ta < tb, "expected above: $ta < $tb")
    }
}
