package org.bytefred.pocoview.ui

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.pocoview.core.EXAMPLES
import org.bytefred.pocoview.core.HortonFamily
import org.bytefred.pocoview.core.Pt
import org.bytefred.pocoview.core.writeText
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Example links (doc/GUI_SPEC.md, 2026-12-08): the address names the opened example, and opens it. */
@OptIn(ExperimentalTestApi::class)
class ExampleLinkTest {
    /** The page address of a test: its query and how often it was written. */
    private class FakeAddress(initial: String = "") : PageAddress {
        var writes = 0
        override var query: String = initial
            set(value) { field = value; writes++ }
    }

    private fun state(address: PageAddress) = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default), address)

    private val single = EXAMPLES.examples.first()
    private val orderTypes = EXAMPLES.orderTypes.first { it.sets.size > 2 }
    private val otName = orderTypes.file.substringBeforeLast('.')
    private val classes = EXAMPLES.projectiveClasses.first { it.representatives.size > 1 }

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    @Test
    fun openingAndSteppingWriteTheLink() {
        val a = FakeAddress("?lang=de")
        val s = state(a)
        // the start set leaves the address as it is
        assertEquals(0, a.writes)
        s.openExample(ExampleChoice.Single(single))
        assertEquals("?lang=de&example=${single.name}", a.query)
        s.openExample(ExampleChoice.OrderTypes(orderTypes), 2)
        assertEquals("?lang=de&example=$otName&number=2", a.query)
        s.showSet(2)
        assertEquals("?lang=de&example=$otName&number=3", a.query)
        s.showSet(0)
        assertEquals("?lang=de&example=$otName&number=1", a.query)
        s.openExample(ExampleChoice.ProjectiveClasses(classes), 2)
        assertEquals("?lang=de&example=projective-classes-n${classes.n}&number=2", a.query)
        s.openExample(ExampleChoice.Family(HortonFamily), 9)
        assertEquals("?lang=de&example=horton&n=9", a.query)
    }

    @Test
    fun editsAndOtherLoadsRemoveTheLink() {
        val a = FakeAddress()
        val s = state(a)
        s.openExample(ExampleChoice.OrderTypes(orderTypes), 2)
        s.deletePoint(0)
        assertEquals("", a.query)
        // an unedited member is the example again; the edited one stays without link
        s.showSet(2)
        assertEquals("?example=$otName&number=3", a.query)
        s.showSet(1)
        assertEquals("", a.query)
        // a drag
        s.openExample(ExampleChoice.Single(single))
        s.beginDrag(0)
        val p = s.points[0]
        assertTrue(s.dragTo(0, Pt(p.x + 1, p.y)) || s.dragTo(0, Pt(p.x - 1, p.y)))
        assertEquals("", a.query)
        // a file, a random set
        s.openExample(ExampleChoice.Single(single))
        s.open("t.txt", writeText(listOf(Pt(0, 0), Pt(1, 0), Pt(0, 1))).encodeToByteArray())
        assertEquals("", a.query)
        s.openExample(ExampleChoice.Single(single))
        s.randomSet(5, 100)
        assertEquals("", a.query)
    }

    @Test
    fun linkOpensTheExample() {
        val a = FakeAddress("?example=$otName&number=3")
        val s = state(a)
        assertFalse(s.openLinkedExample())
        assertEquals(otName, s.fileName)
        assertEquals(2, s.setIndex)
        assertEquals(orderTypes.sets[2], s.points)
        assertEquals("?example=$otName&number=3", a.query)

        val b = FakeAddress("?example=${single.name}")
        val t = state(b)
        assertFalse(t.openLinkedExample())
        assertEquals(single.points, t.points)
        assertEquals("?example=${single.name}", b.query)
    }

    @Test
    fun badMemberOpensTheFirstWithANote() {
        for (i in listOf("0", "${orderTypes.sets.size + 1}", "x", "")) {
            val a = FakeAddress("?example=$otName&number=$i")
            val s = state(a)
            assertFalse(s.openLinkedExample())
            assertEquals(0, s.setIndex)
            assertEquals("$otName has no number $i, showing number 1", s.status?.text)
            assertEquals("?example=$otName&number=1", a.query)
        }
    }

    @Test
    fun familyLink() {
        val a = FakeAddress("?example=horton&n=9")
        val s = state(a)
        assertFalse(s.openLinkedExample())
        assertEquals(HortonFamily.generate(9), s.points)
        assertEquals("?example=horton&n=9", a.query)
        // missing n: the default, no note; a bad n: the default with a note
        val b = FakeAddress("?example=convex")
        val t = state(b)
        t.openLinkedExample()
        assertEquals(DEFAULT_FAMILY_N, t.points.size)
        assertEquals("?example=convex&n=$DEFAULT_FAMILY_N", b.query)
        for (n in listOf("0", "x", "${HortonFamily.maxN + 1}")) {
            val c = FakeAddress("?example=horton&n=$n")
            val u = state(c)
            u.openLinkedExample()
            assertEquals("horton: no n = $n, showing n = $DEFAULT_FAMILY_N", u.status?.text)
            assertEquals("?example=horton&n=$DEFAULT_FAMILY_N", c.query)
        }
    }

    /** Bundled names and family ids share the `example` namespace. */
    @Test
    fun linkNamesAreUnique() {
        val names = exampleLinkNames()
        assertEquals(names.size, names.toSet().size, names.groupBy { it }.filterValues { it.size > 1 }.keys.toString())
        for (n in names) assertEquals(n, findLinkedExample(n)?.let { l ->
            when (val c = l.choice) {
                is ExampleChoice.Single -> c.example.name
                is ExampleChoice.OrderTypes -> c.file.file.substringBeforeLast('.')
                is ExampleChoice.ProjectiveClasses -> projectiveClassesLinkName(c.file)
                is ExampleChoice.Family -> c.family.id
            }
        })
    }

    @Test
    fun unknownNameNotesAndOpensExamples() = runComposeUiTest {
        val a = FakeAddress("?x=1&example=no-such-set")
        val s = state(a)
        setContent { App(s) }
        waitForIdle()
        onNodeWithText("Examples").assertExists()
        onNodeWithText("Load").assertExists()
        // the notice is in the dialog (the status line is behind it) and goes with it
        onNodeWithTag("examples-notice").assertTextEquals("Example not found: no-such-set")
        assertEquals("?x=1", a.query)
        // still the start set
        assertEquals(AppState.START_POINTS, s.points)
        onNodeWithText("Cancel").performClick()
        waitForIdle()
        assertNull(s.examplesNotice)
    }

    @Test
    fun appOpensTheLinkedExampleAtStart() = runComposeUiTest {
        val a = FakeAddress("?example=projective-classes-n${classes.n}&number=2")
        val s = state(a)
        setContent { App(s) }
        waitForIdle()
        onNodeWithTag("toolbar-status").assertTextContains("projective-classes-n${classes.n} · set 2/${classes.representatives.size}", substring = true)
        onNodeWithText("Load").assertDoesNotExist()
        // > in the toolbar steps to the next class
        onNodeWithText(">").performClick()
        waitForIdle()
        assertEquals("?example=projective-classes-n${classes.n}&number=3", a.query)
    }
}
