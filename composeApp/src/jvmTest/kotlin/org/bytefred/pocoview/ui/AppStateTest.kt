package org.bytefred.pocoview.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.runBlocking
import org.bytefred.pocoview.core.CellHopParams
import org.bytefred.pocoview.core.ExportFormat
import org.bytefred.pocoview.core.Pt
import org.bytefred.pocoview.core.orderTypeSignature
import org.bytefred.pocoview.core.exportPointSets
import org.bytefred.pocoview.core.importPointSets
import org.bytefred.pocoview.core.writeJson
import org.bytefred.pocoview.core.writeText
import org.bytefred.pocoview.core.writeTextSets
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AppStateTest {
    private val square = listOf(Pt(0, 0), Pt(10, 0), Pt(10, 10), Pt(0, 10))
    private val pentagon = listOf(Pt(0, 0), Pt(10, 0), Pt(13, 9), Pt(5, 15), Pt(-3, 9))

    private fun state() = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default))

    // the tests share one in-memory pref store: each starts empty
    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    private fun AppState.load(p: List<Pt>) = open("t.txt", writeText(p).encodeToByteArray())

    private fun twoSets() = (writeText(square) + writeText(pentagon)).encodeToByteArray()

    private fun AppState.done(id: String) = assertIs<PropState.Done>(results[id], "$id: ${results[id]}").result

    @Test
    fun countAndIncidentMode() = runBlocking<Unit> {
        val s = state()
        s.load(pentagon + Pt(5, 6))
        s.awaitIdle()
        val total = s.done("hole3").count
        assertNull(s.done("hole3").incident)
        s.setToggle("hole3", PropToggle(count = true, draw = true))
        s.changeHighlight(true)
        s.changeIncidentOnly(true)
        s.select(5)
        s.awaitIdle()
        val r = s.done("hole3")
        assertEquals(total, r.count)
        // the interior point forms an empty triangle with every pair of hull points: C(5,2)
        assertEquals(10L, r.incident)
        assertTrue(r.structures!!.all { 5 in it.vertices })
    }

    @Test
    fun countModeComputesNoStructures() = runBlocking<Unit> {
        val s = state()
        s.load(pentagon)
        s.changeHighlight(false)
        s.awaitIdle()
        assertNull(s.done("hole5").structures)
        assertEquals(1L, s.done("hole5").count)
    }

    @Test
    fun dragIsOneUndoStepAndFixOrderTypeRejects() {
        val s = state()
        s.load(square)
        s.beginDrag(0)
        assertTrue(s.dragTo(0, Pt(1, 1)))
        assertTrue(s.dragTo(0, Pt(2, 1)))
        s.undo()
        assertEquals(square, s.points)
        s.redo()
        assertEquals(Pt(2, 1), s.points[0])

        s.fixOrderType = true
        val sig = orderTypeSignature(s.points)
        s.beginDrag(0)
        // across the diagonal through points 1 and 3: changes the order type
        assertFalse(s.dragTo(0, Pt(9, 9)))
        assertEquals(sig, orderTypeSignature(s.points))
    }

    @Test
    fun addSelectsTheNewPointAndDeleteKeepsSelectionValid() {
        val s = state()
        s.load(square)
        assertEquals(0, s.addPointAt(5.0, 3.0))
        assertEquals(square + Pt(5, 3), s.points)
        assertEquals(4, s.selected)
        s.deleteSelected()
        assertNull(s.selected)
        assertEquals(square, s.points)
    }

    @Test
    fun multiSetFileNavigationKeepsEdits() {
        val s = state()
        s.open("two.asc", twoSets())
        assertEquals(2, s.sets.size)
        s.showSet(1)
        assertEquals(pentagon, s.points)
        s.beginDrag(0)
        s.dragTo(0, Pt(1, 0))
        s.showSet(0)
        assertEquals(Pt(1, 0), s.sets[1][0], "edited set 2 must be kept")
    }

    @Test
    fun collinearSetSkipsProperties() = runBlocking<Unit> {
        val s = state()
        s.load(listOf(Pt(0, 0), Pt(1, 1), Pt(2, 2), Pt(5, 0)))
        s.awaitIdle()
        assertEquals(setOf(0, 1, 2), s.collinear)
        assertIs<PropState.Skipped>(s.results["hole3"])
    }

    @Test
    fun coordinateOptimizersKeepOrderType() = runBlocking<Unit> {
        val s = state()
        s.randomSet(10, 1_000_000)
        val sig = orderTypeSignature(s.points)
        s.beautifySettings = BeautifySettings(iter2 = 200)
        for (m in MinimizeMethod.entries) {
            s.minimizeMethod = m
            s.minimize()
            s.awaitIdle()
            assertEquals(sig, orderTypeSignature(s.points), m.name)
        }
        s.beautify()
        s.awaitIdle()
        assertEquals(sig, orderTypeSignature(s.points), "beautify")
        assertTrue(s.points.maxOf { maxOf(it.x, it.y) } < 1_000_000)
    }

    @Test
    fun undoDoesNotCrossSets() {
        // regression: undo after "next" restored set 0 into set 1
        val s = state()
        s.open("two.asc", twoSets())
        s.beginDrag(0)
        s.dragTo(0, Pt(1, 0))
        s.showSet(1)
        assertFalse(s.canUndo)
        s.undo()
        assertEquals(pentagon, s.points)
        s.showSet(0)
        assertEquals(Pt(1, 0), s.points[0])
    }

    @Test
    fun rejectedDragRecordsNoUndoAndNoDuplicates() {
        val s = state()
        s.load(square)
        s.fixOrderType = true
        s.beginDrag(0)
        assertFalse(s.dragTo(0, Pt(9, 9)))
        assertFalse(s.canUndo)
        s.fixOrderType = false
        assertFalse(s.dragTo(0, Pt(10, 0)), "must not move onto another point")
    }

    @Test
    fun binaryLoadThenSaveReadsBack() {
        val s = state()
        // two 4-point sets, one byte per coordinate
        s.open("otypes04.b08", ByteArray(16) { listOf(0, 0, 10, 0, 10, 10, 0, 10)[it % 8].toByte() })
        assertEquals(listOf(square, square), s.sets)
        s.addPointAt(5.0, 3.0)
        for (fmt in ExportFormat.entries) {
            val name = s.saveName(fmt)
            assertEquals("otypes04.${fmt.extension}", name)
            val back = state()
            back.open(name, s.exportText(fmt).encodeToByteArray())
            assertEquals(s.sets, back.sets)
            assertEquals(s.points, back.points)
        }
    }

    @Test
    fun saveAndExportWriteAllSetsWithEdits() {
        for (fmt in ExportFormat.entries) {
            val s = state()
            s.open("two.asc", twoSets())
            s.showSet(1)
            s.beginDrag(0)
            s.dragTo(0, Pt(1, 0))
            val edited = listOf(Pt(1, 0)) + pentagon.drop(1)
            // export while set 2 is shown: its edit must be in the output, set 1 too
            val text = s.exportText(fmt)
            assertEquals(exportPointSets(listOf(square, edited), fmt), text, fmt.name)
            val back = state()
            back.open(s.saveName(fmt), text.encodeToByteArray())
            assertEquals(listOf(square, edited), back.sets, fmt.name)
            assertEquals(setsNotice(2), back.notice?.text)
        }
    }

    @Test
    fun loadedSetsNoticeOnlyForSeveralSets() {
        val s = state()
        s.open("two.asc", twoSets())
        assertEquals(setsNotice(2), s.notice?.text)
        s.closeNotice()
        s.load(square)
        assertNull(s.notice)
        s.open("two.asc", twoSets())
        s.loadPoints("x", pentagon)
        assertNull(s.notice)
        // "Don't show again" is remembered
        s.open("two.asc", twoSets())
        s.closeNotice(dontShowAgain = true)
        assertEquals("off", loadPref(SETS_NOTICE_PREF))
        s.open("two.asc", twoSets())
        assertNull(s.notice)
    }

    @Test
    fun staleNoticesClose() {
        val s = state()
        s.changeExitEdgesOnly(true)
        s.exitAddNotice()
        assertEquals(EXIT_ADD_NOTICE, s.notice?.text)
        // the view turned off
        s.changeExitEdgesOnly(false)
        assertNull(s.notice)
        // a load
        s.exitAddNotice()
        s.load(square)
        assertNull(s.notice)
        // the welcome notice does not replace another one
        s.open("two.asc", twoSets())
        s.welcomeNotice {}
        assertEquals(setsNotice(2), s.notice?.text)
    }

    @Test
    fun importOfSeveralSetsLoadsAll() {
        val s = state()
        val pasted = "{\"points\": [[0, 0], [10, 0], [10, 10], [0, 10]]}\n" + writeJson(pentagon)
        s.loadSets("imported", importPointSets(pasted))
        assertEquals(listOf(square, pentagon), s.sets)
        assertEquals(0, s.setIndex)
        assertEquals(square, s.points)
        assertEquals(setsNotice(2), s.notice?.text)
        s.showSet(1)
        assertEquals(pentagon, s.points)
        s.loadSets("imported", importPointSets(writeTextSets(listOf(pentagon, square, square))))
        assertEquals(3, s.sets.size)
        assertEquals(setsNotice(3), s.notice?.text)
        assertEquals(pentagon, s.points)
    }

    @Test
    fun editCancelsRunningOperation() = runBlocking<Unit> {
        val s = state()
        s.randomSet(12, 1000)
        s.optimizeProperty = "crossings"
        s.searchFlowId = "brownian"
        s.searchProperty(repeat = true)
        assertTrue(s.busy != null)
        s.addPointAt(100_000.0, 100_001.0)
        assertNull(s.busy)
        val after = s.points
        s.awaitIdle()
        assertEquals(after, s.points)
    }

    @Test
    fun badFilesGiveErrorsNotCrashes() {
        val s = state()
        val before = s.points
        for ((name, bytes) in listOf(
            "bad.asc" to "-3\n1 2\n".encodeToByteArray(),
            "x0.b08" to ByteArray(4),
            "bad.json" to "[[1.5, 2]]".encodeToByteArray(),
        )) {
            s.error = null
            s.open(name, bytes)
            assertTrue(s.error!!.startsWith("Cannot open $name: "), s.error)
        }
        s.error = null
        s.applyCoordinatesText("-3\n")
        assertTrue(s.error!!.startsWith("Cannot apply the coordinates: "), s.error)
        assertEquals(before, s.points)
    }

    @Test
    fun badImportSetsTheErrorAndLoadsNothing() {
        val s = state()
        val before = s.points
        assertNull(s.parseImport("1 2\nx y\n"))
        assertTrue(s.error!!.startsWith("Cannot import the text: "), s.error)
        assertNull(s.pendingLeave)
        assertEquals(before, s.points)
        s.error = null
        assertEquals(listOf(square), s.parseImport(writeText(square)))
        assertNull(s.error)
    }

    @Test
    fun incidentOnlyOffCountsNoIncident() = runBlocking<Unit> {
        val s = state()
        s.load(pentagon + Pt(5, 6))
        s.changeHighlight(true)
        s.setToggle("hole3", PropToggle(count = true, draw = true))
        s.select(5)
        s.awaitIdle()
        assertNull(s.done("hole3").incident)
        assertEquals(s.done("hole3").count.toInt(), s.done("hole3").structures!!.size)
        s.setShown("hole3", false)
        assertNull(s.results["hole3"])
    }

    @Test
    fun cellHopMinimizerRunsAsOneUndoStep() = runBlocking<Unit> {
        val s = state()
        s.load(listOf(Pt(900, 500), Pt(783, 783), Pt(500, 900), Pt(217, 783), Pt(100, 500), Pt(217, 217), Pt(500, 100), Pt(783, 217)))
        s.cellHop("crossings", CellHopParams())
        s.awaitIdle()
        assertTrue(s.status!!.text.startsWith("Crossing number: 70 ->"), s.status?.text)
        s.undo()
        assertFalse(s.canUndo)
    }

    @Test
    fun failedCellHopLeavesNoUndoStep() = runBlocking<Unit> {
        val s = state()
        // triangle + 2 interior points: 1 crossing, the optimum for n = 5
        s.load(listOf(Pt(0, 0), Pt(1000, 0), Pt(500, 1000), Pt(450, 300), Pt(560, 320)))
        val before = s.points
        s.cellHop("crossings", CellHopParams(trials = 1))
        s.awaitIdle()
        assertTrue(s.status!!.text.contains("no configuration below 1"), s.status?.text)
        assertEquals(before, s.points)
        assertFalse(s.canUndo)
    }

    @Test
    fun propertySearchStopsAtFirstImprovement() = runBlocking<Unit> {
        val s = state()
        for (flow in listOf("pointwalk", "brownian")) {
            // convex octagon: 70 crossings, the maximum
            s.load(listOf(Pt(900, 500), Pt(783, 783), Pt(500, 900), Pt(217, 783), Pt(100, 500), Pt(217, 217), Pt(500, 100), Pt(783, 217)))
            s.optimizeProperty = "crossings"
            s.searchFlowId = flow
            s.searchProperty()
            s.awaitIdle()
            assertTrue(s.status!!.text.startsWith("Crossing number: 70 ->"), "$flow: ${s.status?.text}")
            assertTrue(s.canUndo)
        }
    }

    @Test
    fun minimizeWrtPropertyNeverGetsWorse() = runBlocking<Unit> {
        val s = state()
        val r = kotlin.random.Random(3)
        repeat(4) {
            var p: List<Pt>
            do p = List(9) { Pt(r.nextLong(0, 1_000_000), r.nextLong(0, 1_000_000)) } while (!org.bytefred.pocoview.core.isGeneralPosition(p))
            s.load(p)
            s.optimizeProperty = "crossings"
            s.wrtSettings = s.wrtSettings.copy(maxTrials = 2)
            s.awaitIdle()
            val before = s.done("crossings").count
            val bitsBefore = org.bytefred.pocoview.core.bitsOf(s.points)
            s.minimizeWrtProperty()
            s.awaitIdle()
            assertTrue(org.bytefred.pocoview.core.isGeneralPosition(s.points), s.status?.text)
            assertTrue(s.done("crossings").count <= before, s.status?.text)
            assertTrue(org.bytefred.pocoview.core.bitsOf(s.points) <= bitsBefore, s.status?.text)
            assertTrue(s.status!!.text.startsWith("Minimize w.r.t."), s.status?.text)
        }
    }

    @Test
    fun widgetColumnsCloseLeastRecentlyClicked() {
        val s = state()
        assertEquals(listOf(Widget.PROPERTIES, Widget.OPTIMIZE), s.openWidgets.toList())
        assertEquals(2, s.maxColumns)
        s.touchWidget(Widget.PROPERTIES) // Optimize is now the least recently clicked
        s.toggleWidget(Widget.DISPLAY)
        assertEquals(listOf(Widget.PROPERTIES, Widget.DISPLAY), s.openWidgets.toList())
        s.toggleWidget(Widget.DATA) // Properties clicked before Display was opened
        assertEquals(listOf(Widget.DISPLAY, Widget.DATA), s.openWidgets.toList())
        s.changeMaxColumns(3)
        s.toggleWidget(Widget.PROPERTIES)
        assertEquals(listOf(Widget.DISPLAY, Widget.DATA, Widget.PROPERTIES), s.openWidgets.toList())
        s.touchWidget(Widget.DISPLAY)
        s.changeMaxColumns(1) // lowering k closes the least recently clicked ones at once
        assertEquals(listOf(Widget.DISPLAY), s.openWidgets.toList())
        s.toggleWidget(Widget.DISPLAY)
        assertTrue(s.openWidgets.isEmpty())
        s.changeMaxColumns(0)
        assertEquals(1, s.maxColumns)
    }

    @Test
    fun displayDefaults() {
        val s = state()
        s.selectedColor = androidx.compose.ui.graphics.Color.Blue
        s.incidentLines = IncidentLines.HIGHLIGHT
        s.pointRadius = 15f
        s.showLines = false; s.showLabels = false; s.layoutMode = LayoutMode.PORTRAIT
        s.changeMaxColumns(4)
        for (w in Widget.entries) if (w !in s.openWidgets) s.toggleWidget(w)
        s.resetDisplay()
        assertTrue(s.showLines && s.showLabels)
        assertEquals(LayoutMode.AUTO, s.layoutMode)
        assertEquals(2, s.maxColumns)
        assertEquals(2, s.openWidgets.size)
        assertEquals(IncidentLines.HIDE, s.incidentLines)
        assertEquals(AppState.DEFAULT_SELECTED_COLOR, s.selectedColor)
        assertEquals(6f, s.pointRadius)
    }

    @Test
    fun startsWithManfredsSet() {
        val s = state()
        assertEquals(AppState.START_POINTS, s.points)
        assertEquals(13, s.points.size)
        assertTrue(s.collinear.isEmpty())
    }

    @Test
    fun replaceWaitsForSaveChangesAfterAnEdit() {
        val s = state()
        s.deletePoint(0)
        val before = s.points
        s.leave { s.loadPoints("x", listOf(Pt(0, 0), Pt(1, 0), Pt(0, 1))) }
        assertEquals(before, s.points)
        s.discardAndLeave()
        assertEquals(3, s.points.size)
        assertNull(s.pendingLeave)
    }

    @Test
    fun rangeTextPerAxis() {
        assertEquals("x 0…5, y -2…7", rangeText(listOf(Pt(0, -2), Pt(5, 7))))
        assertEquals("-", rangeText(emptyList()))
    }

    @Test
    fun randomReplacesTheFileContext() {
        val s = state()
        s.open("two.asc", twoSets())
        assertEquals(2, s.sets.size)
        s.randomSet(8, 1000)
        assertEquals(1, s.sets.size)
        assertEquals(8, s.points.size)
        assertEquals("random", s.fileName)
        assertFalse(s.canUndo)
        assertTrue(s.randomSetError(0, 1000) != null)
    }

    @Test
    fun triangulationsOffByDefaultExampleSwitchesThemOn() = runBlocking<Unit> {
        val s = state()
        assertFalse(s.toggles.getValue("triangulations").count)
        s.loadPoints("ex", pentagon, showProperties = listOf("triangulations"))
        s.awaitIdle()
        assertTrue(s.toggles.getValue("triangulations").count)
        assertEquals(5L, s.done("triangulations").count)
    }

    @Test
    fun wrtPropertyRespectsMaxN() {
        val s = state()
        s.loadPoints("h", org.bytefred.pocoview.core.HortonFamily.generate(64))
        s.optimizeProperty = "triangulations"
        s.minimizeWrtProperty()
        assertNull(s.busy)
        assertTrue(s.status!!.text.contains("n >"), s.status?.text)
    }

    @Test
    fun shortcutsAreOffWhileAMenuIsOpenOrTyping() {
        val s = state()
        assertTrue(s.shortcutsActive)
        s.openMenu = "View"
        assertFalse(s.shortcutsActive)
        s.openMenu = null
        s.textFieldsFocused = 1
        assertFalse(s.shortcutsActive)
    }

    @Test
    fun titleShowsTheSetOfAMultiSetFile() {
        val s = state()
        s.open("one.txt", writeText(square).encodeToByteArray())
        assertEquals("one", s.title)
        s.open("two.asc", twoSets())
        assertEquals("two · set 1/2", s.title)
        s.showSet(1)
        assertEquals("two · set 2/2", s.title)
    }
}
