package org.bytefred.pocoview.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color
import kotlin.math.roundToLong
import kotlin.random.Random
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import org.bytefred.pocoview.core.ALL_PROPERTIES
import org.bytefred.pocoview.core.COORD_LIMIT
import org.bytefred.pocoview.core.CellHopMinimizer
import org.bytefred.pocoview.core.CellHopParams
import org.bytefred.pocoview.core.Encoding
import org.bytefred.pocoview.core.ExportFormat
import org.bytefred.pocoview.core.FormatException
import org.bytefred.pocoview.core.Orientations
import org.bytefred.pocoview.core.PROPERTY_SEARCH_FLOWS
import org.bytefred.pocoview.core.PropertyDef
import org.bytefred.pocoview.core.PropertyResult
import org.bytefred.pocoview.core.PropertySearchFlow
import org.bytefred.pocoview.core.Pt
import org.bytefred.pocoview.core.SearchParam
import org.bytefred.pocoview.core.Snap
import org.bytefred.pocoview.core.Ticker
import org.bytefred.pocoview.core.beautify2Coords
import org.bytefred.pocoview.core.bitsOf
import org.bytefred.pocoview.core.centeredPoints
import org.bytefred.pocoview.core.collinearPoints
import org.bytefred.pocoview.core.convexHull
import org.bytefred.pocoview.core.exitEdgeWitnesses
import org.bytefred.pocoview.core.exportPointSets
import org.bytefred.pocoview.core.importPointSets
import org.bytefred.pocoview.core.inRange
import org.bytefred.pocoview.core.isGeneralPosition
import org.bytefred.pocoview.core.minimizeCoords
import org.bytefred.pocoview.core.minimizeIntegerCoordinates
import org.bytefred.pocoview.core.minimizePatternSearch
import org.bytefred.pocoview.core.moveToInfinity
import org.bytefred.pocoview.core.orderTypeSignature
import org.bytefred.pocoview.core.randomPointSet
import org.bytefred.pocoview.core.readPointSets
import org.bytefred.pocoview.core.readText
import org.bytefred.pocoview.core.sameOrderTypeAfterMove
import org.bytefred.pocoview.core.saveFileName
import org.bytefred.pocoview.core.snapWithRefinement

/** Minimize methods (M); both keep the labeled order type. */
enum class MinimizeMethod(val label: String) {
    /** pyotlib2 `minimize_coords`: even coordinates + halve, randomize, blow up. */
    EVEN_HALVE("even + halve"),

    /** pyotlib2 `minimize_pattern_search`: perturb the points towards the center. */
    PERTURB("perturb"),
}

/** Parameters of the Minimize box; defaults as in the pyotlib2 CLI. */
data class MinimizeSettings(
    val trials: Int = 10,
    val randomize: Int = 10,
    val sheering: Boolean = false,
    val psMaxTrials: Int = 2000,
    val psScale: Int = 1,
    val psBlowup: Int = 0,
)

/** Parameters of "Minimize w.r.t. property" (old pyotlib minimizeIntegerCoordinates, script defaults). */
data class WrtSettings(
    val maxTrials: Int = 1,
    val randomize: Int = 10,
    val sheering: Boolean = false,
    val minimizeDiameter: Boolean = false,
    val symmetric: Int = 0,
)

/** Parameters of Beautify (pyotlib2 `beautify2_coords`, CLI defaults). */
data class BeautifySettings(
    val iter1: Int = 5,
    val iter2: Int = 2000,
    val minimizeAfter: Boolean = true,
)

/** "x 0…5599, y 0…4213" (empty set: "-"). */
fun rangeText(p: List<Pt>): String =
    if (p.isEmpty()) "-" else "x ${p.minOf { it.x }}…${p.maxOf { it.x }}, y ${p.minOf { it.y }}…${p.maxOf { it.y }}"

/** The panels next to the canvas; each one is a column that can be shown or hidden. */
enum class Widget(val label: String) {
    PROPERTIES("Properties"), OPTIMIZE("Optimize"), DATA("Data"), DISPLAY("Display"),
}

/** How the lines through the selected point are drawn. */
enum class IncidentLines(val label: String) { HIDE("hide"), NORMAL("normal"), HIGHLIGHT("highlight") }

enum class LayoutMode { AUTO, PORTRAIT, LANDSCAPE }

sealed interface PropState {
    data object Computing : PropState
    data class Done(val result: PropertyResult) : PropState
    data class Skipped(val reason: String) : PropState
    data class Failed(val message: String) : PropState
}

/** Per-property GUI switches: [count] = shown in the panel (and evaluated), [draw] = visualize it (if highlight is on). */
data class PropToggle(val count: Boolean, val draw: Boolean)

/**
 * A status message (shown in the toolbar). A [transient] one (pure info such as "Saved …")
 * disappears after [AppState.INFO_DURATION_MS]; the others (optimizer results, warnings) stay until
 * the next message.
 */
class StatusMessage(val text: String, val transient: Boolean)

/** An undo/redo entry: the points before the step, and whether the step refitted the view (undo and redo refit again). */
private class UndoStep(val points: List<Pt>, var refit: Boolean = false)

/**
 * All GUI state and actions. Plain Compose state + a coroutine scope; properties are
 * evaluated in a cancellable background job and cached on the order type signature
 * (all offered properties are order type invariants). Any edit cancels a running
 * operation (minimize / walk / beautify), so the operation never overwrites an edit.
 */
class AppState(
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main),
    /** Where the link of the shown example goes (the browser's address bar on the web). */
    private val address: PageAddress = PlatformPageAddress,
) {
    private var shownPoints by mutableStateOf<List<Pt>>(emptyList())
    /** The shown points; every change updates the example link in the address ([exampleUrl]). */
    var points: List<Pt>
        get() = shownPoints
        private set(value) {
            shownPoints = value
            updateExampleUrl()
        }
    /**
     * Counts the edits that may renumber the points or change their count (add, delete, undo, redo,
     * load, apply coordinates). Drags and the steps of a running operation only move points and
     * keep their numbers: they do not count (the canvas context menu stays open for them).
     */
    var pointsEdits by mutableIntStateOf(0)
        private set
    var selected by mutableStateOf<Int?>(null)
        private set
    /** Draw the structures of the properties whose visualize toggle is on; off = numbers only. */
    var highlight by mutableStateOf(false)
        private set

    /** Count and draw only the structures containing the selected point. */
    var incidentOnly by mutableStateOf(false)
        private set
    var layoutMode by mutableStateOf(LayoutMode.AUTO)

    /** Implementations and parameters chosen in the Optimize widget (also used by the M / B keys). */
    var minimizeMethod by mutableStateOf(MinimizeMethod.EVEN_HALVE)
    var minimizeSettings by mutableStateOf(MinimizeSettings())
    var wrtSettings by mutableStateOf(WrtSettings())
    var beautifySettings by mutableStateOf(BeautifySettings())

    /** qtvis minimizer parameters (Optimize widget; also used by the Enter key). */
    var cellHopParams by mutableStateOf(CellHopParams())

    /** Property search flow (old pyotlib PointWalk etc.) and its parameter values, keyed "flowId.param". */
    var searchFlowId by mutableStateOf(PROPERTY_SEARCH_FLOWS.first().id)
    val searchValues = mutableStateMapOf<String, Any>()

    fun searchValue(flow: PropertySearchFlow, param: SearchParam): Any = searchValues["${flow.id}.${param.name}"] ?: param.default

    /** Random point set settings (Point Set → Random). */
    var randomN by mutableStateOf(12)
    var randomGrid by mutableStateOf(1000L)

    /** Unapplied edit of the coordinate list (Data widget); null = shows the current points. */
    var coordinatesDraft by mutableStateOf<String?>(null)

    /** The Encodings part of the Data widget is expanded (computed only then), its (i) is open, the chosen encoding. */
    var showEncodings by mutableStateOf(false)
    var encodingsInfo by mutableStateOf(false)
    var encoding by mutableStateOf(Encoding.CHIROTOPE)

    /** The points as the Data widget's coordinate text, one `x y` or `x y color` per line. */
    fun coordinatesText(): String = points.joinToString("\n") { "${it.x} ${it.y}" + (it.color?.let { c -> " $c" } ?: "") }

    /** A Data widget edit; text equal to the points is no draft. */
    fun editCoordinates(text: String) {
        coordinatesDraft = text.takeIf { it != coordinatesText() }
    }

    /** The Data widget holds coordinates that differ from the points and are not applied. */
    val unappliedDraft: Boolean get() = coordinatesDraft.let { it != null && it != coordinatesText() }

    /** Number of focused text fields: keyboard shortcuts are off while one has focus. */
    var textFieldsFocused by mutableIntStateOf(0)

    /** The open menu's title (one for all menus), or null; keyboard shortcuts are off while a menu is open. */
    var openMenu by mutableStateOf<String?>(null)

    /** The keyboard shortcuts apply: no text field has focus and no menu is open. */
    val shortcutsActive: Boolean get() = textFieldsFocused == 0 && openMenu == null

    /** When an outside click last closed a menu (see [closeMenuByOutsideClick]). */
    private var menuClosedAt: TimeMark? = null

    /** An outside click closed the open menu; that click must not also edit the canvas. */
    fun closeMenuByOutsideClick() {
        menuClosedAt = TimeSource.Monotonic.markNow()
        openMenu = null
    }

    /**
     * Whether a canvas press only closes the menu: one is open, or it was just closed by this
     * same press (the menu's outside-click dismissal comes before the canvas sees the press).
     * The mark is used up, so only the closing press is swallowed.
     */
    fun consumeMenuPress(): Boolean {
        val justClosed = menuClosedAt?.let { it.elapsedNow() < MENU_CLICK_GUARD } == true
        menuClosedAt = null
        return openMenu != null || justClosed
    }

    /** The Help page the Help dialog shows. */
    var helpPage by mutableStateOf(HelpPage.GENERAL)

    /** What the Examples dialog shows, kept while it is closed. */
    val examples = ExamplesState()

    /** Property chosen in the Optimize widget (walk, qtvis minimizer, Enter key). */
    var optimizeProperty by mutableStateOf("hole5")

    /** View settings: point radius (px), selected point size relative to normal (%), line width (px). */
    var pointRadius by mutableStateOf(6f)
    var selectedScalePercent by mutableStateOf(100)
    var lineWidth by mutableStateOf(1f)

    /** Line arrangement color and opacity (Display widget). */
    var lineColor by mutableStateOf(DEFAULT_LINE_COLOR)
    var lineAlpha by mutableStateOf(DEFAULT_LINE_ALPHA)

    /** Highlight color per property id (chosen in "Select properties…"); default: [defaultPropertyColor]. */
    val propertyColors = mutableStateMapOf<String, Color>()

    fun colorOf(id: String): Color = propertyColors[id]
        ?: if (ALL_PROPERTIES.firstOrNull { it.id == id }?.emphasized == true) EMPHASIZED_COLOR
        else defaultPropertyColor(ALL_PROPERTIES.indexOfFirst { it.id == id })

    /** Selected point: fill and marker color. */
    var selectedColor by mutableStateOf(DEFAULT_SELECTED_COLOR)

    /** Lines through the selected point: hidden (qtvis), like the others, or highlighted. */
    var incidentLines by mutableStateOf(IncidentLines.HIDE)
    var incidentLineColor by mutableStateOf(DEFAULT_INCIDENT_LINE_COLOR)
    var incidentLineWidth by mutableStateOf(2f)

    var showLines by mutableStateOf(true)
    /**
     * Display "Exit edges only": the canvas draws the exit edges (segments, see [exitEdges]) instead
     * of the whole line arrangement. Change it with [changeExitEdgesOnly].
     */
    var exitEdgesOnly by mutableStateOf(false)
        private set
    /** The exit edges view is shown: no cells, so "Add point here" is not offered. */
    val exitEdgesView: Boolean get() = showLines && exitEdgesOnly
    /**
     * The exit edges (a, b), a < b, of the current order type while [exitEdgesOnly] is on (empty
     * otherwise, and while points are collinear). Computed in the background whenever the order
     * type changes; drags and optimizer steps that keep the order type reuse them.
     */
    var exitEdges by mutableStateOf<List<Pair<Int, Int>>>(emptyList())
        private set
    /** "Don't show again" of the notice of "Add point here" in the exit edges view: the entry is then disabled. */
    var exitAddNoticeOff by mutableStateOf(loadPref(EXIT_ADD_NOTICE_PREF) == "off")
        private set
    var showLabels by mutableStateOf(true)
    var fixOrderType by mutableStateOf(false)
    /** Display widget "Snap with grid refinement": a dropped point snaps into the aimed cell, doubling coordinates if needed ("Add point here" always does). */
    var refineGrid by mutableStateOf(false)

    /** All sets of the loaded file (multi order type files) and the shown one. */
    var sets by mutableStateOf<List<List<Pt>>>(emptyList())
        private set
    var setIndex by mutableIntStateOf(0)
        private set
    var fileName by mutableStateOf("n13-c1-min-convex-3-4-5-holes")
        private set

    /** The link of the example last opened ([openExample], without member) and its sets as loaded; null after any other load. */
    private var openedExample: ExampleUrl? = null
    private var exampleSets: List<List<Pt>> = emptyList()
    /** The example link last written to the address. */
    private var shownExampleUrl: ExampleUrl? = null

    /**
     * The link of what is shown: the opened example (with the member for several sets) while the
     * shown points are exactly that member; null after an edit or any other load.
     */
    val exampleUrl: ExampleUrl?
        get() = openedExample?.takeIf { exampleSets.getOrNull(setIndex) == points }
            ?.let { if (exampleSets.size > 1) it.copy(member = setIndex + 1) else it }

    /** Writes [exampleUrl] into the address when it changed (the start set leaves the address as it is). */
    private fun updateExampleUrl() {
        val now = exampleUrl
        if (now == shownExampleUrl) return
        shownExampleUrl = now
        address.query = withExampleQuery(address.query, now)
    }

    /** The file name for the toolbar status, with "set i/n" when the file holds several sets. */
    val title: String get() = if (sets.size > 1) "$fileName · set ${setIndex + 1}/${sets.size}" else fileName

    /** The notice shown in the bar above the canvas ([NoticeBar]), or null. */
    var notice by mutableStateOf<Notice?>(null)
        private set

    /** Shows [text] in the notice bar unless [off]; its "Don't show again" calls [turnOff]. */
    fun notify(text: String, off: Boolean, links: Boolean = false, turnOff: () -> Unit) {
        if (!off) notice = Notice(text, turnOff, links)
    }

    /** Closes the notice; [dontShowAgain] turns that kind of notice off. */
    fun closeNotice(dontShowAgain: Boolean = false) {
        if (dontShowAgain) notice?.turnOff?.invoke()
        notice = null
    }

    /** "Add point here" in the exit edges view: the notice that says why nothing is added. */
    fun exitAddNotice() = notify(EXIT_ADD_NOTICE, exitAddNoticeOff) {
        exitAddNoticeOff = true
        savePref(EXIT_ADD_NOTICE_PREF, "off")
    }

    /** Closes the notice of "Add point here" in the exit edges view (once the view is off it is stale). */
    fun dropExitAddNotice() {
        if (notice?.text == EXIT_ADD_NOTICE) notice = null
    }

    /** The notice at start (with the Feedback and Source links), unless turned off or another notice is shown. */
    fun welcomeNotice() =
        notify(WELCOME_NOTICE, loadPref(WELCOME_PREF) == "off" || notice != null, links = true) {
        savePref(WELCOME_PREF, "off")
    }

    /** The status message (see [showInfo] and [showNote]). */
    var status by mutableStateOf<StatusMessage?>(null)
        private set

    /** A load or parse error, shown in a modal error dialog until the user clears it with OK. */
    var error by mutableStateOf<String?>(null)
    var busy by mutableStateOf<String?>(null)
        private set

    /** Progress line of the running operation (shown in the operation dialog). */
    var progress by mutableStateOf<String?>(null)

    /**
     * Repeat: the running operation does not stop at the first improvement (or after one run)
     * but continues until aborted. Set by the operation's Repeat button.
     */
    var loop by mutableStateOf(false)
        private set

    /**
     * Shares of the canvas (key null) and the widget columns, changed by dragging the dividers;
     * kept apart for side by side ([wideWeights]) and stacked ([stackedWeights]).
     */
    var wideWeights by mutableStateOf<Map<Widget?, Float>>(emptyMap())
    var stackedWeights by mutableStateOf<Map<Widget?, Float>>(emptyMap())

    /** Open widget columns, in opening order. */
    val openWidgets = mutableStateListOf(Widget.PROPERTIES, Widget.OPTIMIZE)

    /** At most this many widget columns are open; opening one more closes the least recently clicked. */
    var maxColumns by mutableIntStateOf(2)
        private set

    private val lastClicked = mutableMapOf<Widget, Long>()
    private var clickCounter = 0L

    init {
        for (w in openWidgets) touchWidget(w)
    }

    /** A click into a widget column (or opening it): it becomes the most recently used one. */
    fun touchWidget(w: Widget) {
        lastClicked[w] = ++clickCounter
    }

    fun toggleWidget(w: Widget) {
        if (w in openWidgets) {
            openWidgets.remove(w)
        } else {
            openWidgets.add(w)
            touchWidget(w)
            closeExtraWidgets()
        }
    }

    fun changeMaxColumns(k: Int) {
        maxColumns = k.coerceIn(1, Widget.entries.size)
        closeExtraWidgets()
    }

    private fun closeExtraWidgets() {
        while (openWidgets.size > maxColumns) openWidgets.remove(openWidgets.minBy { lastClicked[it] ?: 0L })
    }

    /**
     * Display widget "Reset to defaults": every setting of the widget and the divider positions,
     * also forgetting the stored ones. The property switches and colors stay.
     */
    fun resetDisplay() {
        showLines = true; showLabels = true; layoutMode = LayoutMode.AUTO
        changeMaxColumns(2)
        pointRadius = 6f; selectedScalePercent = 100; lineWidth = 1f
        lineColor = DEFAULT_LINE_COLOR; lineAlpha = DEFAULT_LINE_ALPHA
        selectedColor = DEFAULT_SELECTED_COLOR
        incidentLines = IncidentLines.HIDE; incidentLineColor = DEFAULT_INCIDENT_LINE_COLOR; incidentLineWidth = 2f
        refineGrid = false
        changeExitEdgesOnly(false)
        wideWeights = emptyMap(); stackedWeights = emptyMap()
        for (key in RESET_PREFS) removePref(key)
        // other settings the reset changed (open widgets) are stored as usual
        saveDisplayPrefs(except = RESET_PREFS)
    }

    // ---- remembered display settings ---------------------------------------------------

    /** The remembered display settings, encoded as pref key -> value. */
    fun displayPrefs(): Map<String, String> = mapOf(
        LAYOUT_PREF to layoutMode.name,
        MAX_WIDGETS_PREF to maxColumns.toString(),
        OPEN_WIDGETS_PREF to openWidgets.joinToString(",") { it.name },
        POINT_SIZE_PREF to pointRadius.toString(),
        LINE_WIDTH_PREF to lineWidth.toString(),
        LINE_COLOR_PREF to lineColor.toHex(),
        LINE_ALPHA_PREF to lineAlpha.toString(),
        SELECTED_SIZE_PREF to selectedScalePercent.toString(),
        SELECTED_COLOR_PREF to selectedColor.toHex(),
        INCIDENT_LINES_PREF to incidentLines.name,
        INCIDENT_COLOR_PREF to incidentLineColor.toHex(),
        INCIDENT_WIDTH_PREF to incidentLineWidth.toString(),
        LINES_PREF to showLines.toString(),
        EXIT_EDGES_PREF to exitEdgesOnly.toString(),
        LABELS_PREF to showLabels.toString(),
        REFINE_GRID_PREF to refineGrid.toString(),
        WIDE_WEIGHTS_PREF to encodeWeights(wideWeights),
        STACKED_WEIGHTS_PREF to encodeWeights(stackedWeights),
    )

    /** What [displayPrefs] was at the last load or save: only changed settings are written. */
    private var savedDisplay: Map<String, String> = emptyMap()

    /** Stores the display settings that changed since the last save (not those in [except]). */
    fun saveDisplayPrefs(except: Set<String> = emptySet()) {
        val now = displayPrefs()
        for ((key, value) in now) if (key !in except && savedDisplay[key] != value) savePref(key, value)
        savedDisplay = now
    }

    /**
     * Stores the display settings whenever they change, a moment after the last change (a slider
     * drag is written once). Runs while the app is shown (App starts it).
     */
    suspend fun keepDisplayPrefs() {
        snapshotFlow { displayPrefs() }.collectLatest {
            delay(PREF_SAVE_DELAY_MS)
            saveDisplayPrefs()
        }
    }

    private fun loadDisplayPrefs() {
        enumPref<LayoutMode>(LAYOUT_PREF)?.let { layoutMode = it }
        intPref(MAX_WIDGETS_PREF, 1..Widget.entries.size)?.let { maxColumns = it }
        loadPref(OPEN_WIDGETS_PREF)?.let { stored ->
            val open = stored.split(',').mapNotNull { name -> Widget.entries.firstOrNull { it.name == name } }.distinct()
            openWidgets.clear()
            openWidgets.addAll(open)
            for (w in open) touchWidget(w)
            closeExtraWidgets()
        }
        floatPref(POINT_SIZE_PREF, POINT_RADIUS_RANGE)?.let { pointRadius = it }
        floatPref(LINE_WIDTH_PREF, LINE_WIDTH_RANGE)?.let { lineWidth = it }
        colorPref(LINE_COLOR_PREF)?.let { lineColor = it }
        floatPref(LINE_ALPHA_PREF, LINE_ALPHA_RANGE)?.let { lineAlpha = it }
        intPref(SELECTED_SIZE_PREF, SELECTED_SCALE_RANGE)?.let { selectedScalePercent = it }
        colorPref(SELECTED_COLOR_PREF)?.let { selectedColor = it }
        enumPref<IncidentLines>(INCIDENT_LINES_PREF)?.let { incidentLines = it }
        colorPref(INCIDENT_COLOR_PREF)?.let { incidentLineColor = it }
        floatPref(INCIDENT_WIDTH_PREF, INCIDENT_WIDTH_RANGE)?.let { incidentLineWidth = it }
        booleanPref(LINES_PREF)?.let { showLines = it }
        booleanPref(EXIT_EDGES_PREF)?.let { exitEdgesOnly = it }
        booleanPref(LABELS_PREF)?.let { showLabels = it }
        booleanPref(REFINE_GRID_PREF)?.let { refineGrid = it }
        loadPref(WIDE_WEIGHTS_PREF)?.let { wideWeights = decodeWeights(it) }
        loadPref(STACKED_WEIGHTS_PREF)?.let { stackedWeights = decodeWeights(it) }
        for (p in ALL_PROPERTIES) {
            loadPref(togglePrefKey(p.id))?.let(::decodeToggle)?.let { toggles[p.id] = it }
            colorPref(colorPrefKey(p.id))?.let { propertyColors[p.id] = it }
        }
        savedDisplay = displayPrefs()
    }

    /** Incremented to ask the canvas to fit the view to the points. */
    var fitRequest by mutableIntStateOf(0)
        private set

    val toggles = mutableStateMapOf<String, PropToggle>().apply {
        for (p in ALL_PROPERTIES) put(p.id, PropToggle(count = p.id in DEFAULT_COUNTED, draw = p.id in DEFAULT_DRAWN))
    }
    val results = mutableStateMapOf<String, PropState>()

    var collinear by mutableStateOf<Set<Int>>(emptySet())
        private set

    /** Short hash of the labeled order type (info panel). */
    var orderTypeHash by mutableStateOf("")
        private set

    private val undoStack = ArrayDeque<UndoStep>()
    private val redoStack = ArrayDeque<UndoStep>()
    var canUndo by mutableStateOf(false)
        private set
    var canRedo by mutableStateOf(false)
        private set

    private val cache = HashMap<String, PropertyResult>()
    private var signature = ""
    private var computeJob: Job? = null
    private var exitJob: Job? = null
    /**
     * The order type signature [exitEdges] are computed or being computed for (null: none), and the
     * [pointsEdits] of the last result.
     */
    private var exitSignature: String? = null
    private var exitEdits = 0
    private var opJob: Job? = null
    private var dragUndoPending = false

    /** The point sets at the last load or save; anything else is an unsaved change. */
    private var savedSets: List<List<Pt>> = emptyList()

    init {
        loadDisplayPrefs()
        setPoints(START_POINTS, recordUndo = false)
        sets = listOf(points)
        savedSets = sets
        requestFit()
    }

    /** All sets of the file with the current set's edits. */
    private fun currentSets(): List<List<Pt>> =
        if (setIndex in sets.indices) sets.toMutableList().also { it[setIndex] = points } else listOf(points)

    /** The points differ from the last load or save. */
    val pointsUnsaved: Boolean get() = currentSets() != savedSets

    /** The points are unsaved or the Data widget has an unapplied edit. */
    val unsavedChanges: Boolean get() = pointsUnsaved || unappliedDraft

    // ---- status ------------------------------------------------------------------------

    /** Pure info ("Saved …", "Loaded …"): disappears after [INFO_DURATION_MS]. */
    fun showInfo(text: String) {
        val m = StatusMessage(text, transient = true)
        stoppedNote = null
        status = m
        scope.launch {
            delay(INFO_DURATION_MS)
            if (status === m) status = null
        }
    }

    /** A result or warning: stays until the next message. */
    fun showNote(text: String?) {
        stoppedNote = null
        status = text?.let { StatusMessage(it, transient = false) }
    }

    // ---- editing ---------------------------------------------------------------------

    private fun setPoints(p: List<Pt>, recordUndo: Boolean = true) {
        if (p == points) return
        if (recordUndo) pushUndo()
        points = p
        pointsEdits++
        if (selected != null && selected!! >= p.size) selected = null
        onPointsChanged()
    }

    private fun pushUndo() {
        // an edit clears the message, except the note that it stopped an operation
        if (status !== stoppedNote) status = null
        stoppedNote = null
        undoStack.addLast(UndoStep(points))
        if (undoStack.size > 500) undoStack.removeFirst()
        redoStack.clear()
        updateUndoFlags()
    }

    private fun clearHistory() {
        undoStack.clear()
        redoStack.clear()
        updateUndoFlags()
    }

    private fun updateUndoFlags() {
        canUndo = undoStack.isNotEmpty()
        canRedo = redoStack.isNotEmpty()
    }

    fun undo() {
        cancelOperation()
        val prev = undoStack.removeLastOrNull() ?: return
        redoStack.addLast(UndoStep(points, prev.refit))
        points = prev.points
        pointsEdits++
        if (selected != null && selected!! >= points.size) selected = null
        updateUndoFlags()
        stoppedNote = null
        onPointsChanged()
        // the step refitted the view (e.g. Move to infinity): the old set may be far outside it now
        if (prev.refit) requestFit()
    }

    fun redo() {
        cancelOperation()
        val next = redoStack.removeLastOrNull() ?: return
        undoStack.addLast(UndoStep(points, next.refit))
        points = next.points
        pointsEdits++
        if (selected != null && selected!! >= points.size) selected = null
        updateUndoFlags()
        stoppedNote = null
        onPointsChanged()
        if (next.refit) requestFit()
    }

    fun select(i: Int?) {
        if (selected == i) return
        selected = i
        if (incidentOnly) recompute()
    }

    /** Called when a drag starts; the first accepted move records one undo step for the whole drag. */
    fun beginDrag(i: Int) {
        cancelOperation()
        dragUndoPending = true
        select(i)
    }

    /** Moves point [i] to [q] during a drag. Returns false if the move was rejected. */
    fun dragTo(i: Int, q: Pt): Boolean {
        if (i !in points.indices || !q.inRange() || q == points[i]) return false
        if (points.any { it.x == q.x && it.y == q.y }) return false
        // O(n^2): if no triple through i changes sign, order type and collinearities stay the same
        val sameOrderType = sameOrderTypeAfterMove(points, i, q)
        if (fixOrderType && !sameOrderType) {
            if (collinear.isEmpty()) return false
            showNote("Lock order type has no effect while points are collinear")
        }
        if (dragUndoPending) { pushUndo(); dragUndoPending = false }
        points = points.toMutableList().also { it[i] = q.copy(color = points[i].color) }
        if (!sameOrderType) onPointsChanged()
        return true
    }

    /**
     * End of a drag of point [i], released at the world position ([x], [y]). With [refineGrid] the
     * point snaps into the cell of that position (see [snapWithRefinement]); the drag stays one undo
     * step. Returns the number of coordinate doublings (the canvas zooms out by 2^k).
     */
    fun endDrag(i: Int, x: Double, y: Double): Int {
        stoppedNote = null
        if (!refineGrid || i !in points.indices || !Pt(x.roundToLong(), y.roundToLong()).inRange()) return 0
        return when (val r = snapWithRefinement(points, i, x, y, lock = fixOrderType && collinear.isEmpty())) {
            is Snap.Placed -> {
                if (r.points != points) {
                    if (dragUndoPending) { pushUndo(); dragUndoPending = false }
                    points = r.points
                    onPointsChanged()
                }
                r.doublings
            }
            Snap.OutsideLockedCell -> 0
            Snap.NoRoom -> { showNote(NO_ROOM); 0 }
        }
    }

    /**
     * "Add point here": a new point in the cell of the line arrangement that contains the world
     * position ([x], [y]), via [snapWithRefinement] whatever [refineGrid] says (one undo step).
     * Returns the number of coordinate doublings (the canvas zooms out by 2^k).
     */
    fun addPointAt(x: Double, y: Double): Int {
        if (!Pt(x.roundToLong(), y.roundToLong()).inRange()) return 0
        return when (val r = snapWithRefinement(points, null, x, y)) {
            is Snap.Placed -> {
                cancelOperation()
                setPoints(r.points)
                select(points.size - 1)
                r.doublings
            }
            else -> { showNote(NO_ROOM); 0 }
        }
    }

    fun deletePoint(i: Int) {
        if (i !in points.indices) return
        cancelOperation()
        selected = null
        setPoints(points.filterIndexed { j, _ -> j != i })
    }

    fun deleteSelected() = selected?.let(::deletePoint)

    /**
     * Why "Move to infinity" is not offered for point [i] (the menu shows it disabled with this
     * reason), or null if it is: only convex hull vertices of a set in general position.
     */
    fun moveToInfinityBlocked(i: Int): String? = when {
        points.size < 3 -> "needs 3 points"
        collinear.isNotEmpty() -> "not in general position"
        i !in convexHull(points) -> "not on the convex hull"
        else -> null
    }

    /**
     * "Move to infinity" of hull vertex [i] ([moveToInfinity]): the whole set is transformed, every
     * triple with i changes its orientation. One undo step; the view refits.
     */
    fun movePointToInfinity(i: Int) {
        if (i !in points.indices || moveToInfinityBlocked(i) != null) return
        val r = moveToInfinity(points, i) ?: run { showNote("Move to infinity: no integer coordinates within ±$COORD_LIMIT found"); return }
        cancelOperation()
        setPoints(r)
        refitAfterEdit()
    }

    /** Random set error for these parameters, or null if they are fine. */
    fun randomSetError(n: Int, size: Long): String? =
        if (n !in 1..200 || size !in 2..COORD_LIMIT) "n must be 1..200, grid 2..$COORD_LIMIT" else null

    /** Replaces the point set (and the file context) by a random set in general position. */
    fun randomSet(n: Int, size: Long) {
        randomSetError(n, size)?.let { showNote("Random set: $it"); return }
        try {
            load("random", listOf(randomPointSet(n, size)))
        } catch (e: IllegalStateException) {
            showNote(e.message)
        }
    }

    /** Replaces all points by the parsed text (`x y` per line, optional count header). */
    fun applyCoordinatesText(text: String) {
        try {
            val p = readText(text)
            if (p.any { !it.inRange() }) throw FormatException("Coordinates exceed ±$COORD_LIMIT")
            cancelOperation()
            selected = null
            setPoints(p)
            coordinatesDraft = null
            refitAfterEdit()
        } catch (e: Exception) {
            error = "Cannot apply the coordinates: ${e.message ?: "unknown format"}"
        }
    }

    fun requestFit() {
        fitRequest++
    }

    /** [requestFit] after an edit that changes the extent (Move to infinity, Apply, minimize): its undo step refits too. */
    private fun refitAfterEdit() {
        undoStack.lastOrNull()?.refit = true
        requestFit()
    }

    // ---- files -----------------------------------------------------------------------

    fun open(name: String, bytes: ByteArray) {
        try {
            load(name, readPointSets(name, bytes))
        } catch (e: Exception) {
            error = "Cannot open $name: ${e.message ?: "unknown format"}"
        }
    }

    /** The point sets in pasted [text] (Import), or null after setting [error]. */
    fun parseImport(text: String): List<List<Pt>>? =
        try {
            importPointSets(text)
        } catch (e: Exception) {
            error = "Cannot import the text: ${e.message ?: "unknown format"}"
            null
        }

    /**
     * What Load / Examples / Import / Random / Open file or closing the app wants to do once the
     * user has answered "Save changes?"; the dialog shows while it is set (ktoy's).
     */
    var pendingLeave by mutableStateOf<(() -> Unit)?>(null)
        private set

    /** Runs [action] (which replaces the points or quits), asking "Save changes?" first if there are unsaved changes. */
    fun leave(action: () -> Unit) {
        if (unsavedChanges) pendingLeave = action else action()
    }

    /** "Discard": drops the changes and goes on with the pending action. */
    fun discardAndLeave() {
        val action = pendingLeave ?: return
        pendingLeave = null
        action()
    }

    fun cancelLeave() {
        pendingLeave = null
    }

    /** Loads an example or a generated family member as the only set, switching on [showProperties]. */
    fun loadPoints(name: String, p: List<Pt>, showProperties: Collection<String> = emptyList()) {
        for (id in showProperties) toggles[id]?.let { toggles[id] = it.copy(count = true) }
        load(name, listOf(p))
    }

    /**
     * Loads the example [choice]: a family with n = [k], else member [k] (1-based) of its sets. Its
     * link goes into the address ([exampleUrl]).
     */
    fun openExample(choice: ExampleChoice, k: Int = 1) {
        when (choice) {
            is ExampleChoice.Family -> choice.family.let { f -> loadPoints("${f.id}_n${f.size(k)}", f.generate(k)) }
            is ExampleChoice.Single -> loadPoints(choice.example.name, choice.example.points, choice.example.properties)
            // the whole file, at the chosen set, so "set i/n" steps through the other order types
            is ExampleChoice.OrderTypes -> loadSets(choice.file.file, choice.file.sets, start = k - 1)
            // all classes of this n, so "set i/n" steps through them
            is ExampleChoice.ProjectiveClasses -> loadSets(projectiveClassesLinkName(choice.file), choice.file.classSets(), start = k - 1)
        }
        openedExample = if (choice is ExampleChoice.Family) ExampleUrl(choice.family.id, params = listOf(FAMILY_PARAM to "$k")) else ExampleUrl(fileName)
        exampleSets = sets
        updateExampleUrl()
    }

    /** "Example not found: <name>" for a link, shown at the top of the Examples dialog (the status line is behind it). */
    var examplesNotice by mutableStateOf<String?>(null)

    /**
     * At start: opens the example the address names (`?example=<name>&number=<k>`, a family
     * `?example=<id>&n=<n>`) instead of the start set. An invalid or out-of-range k opens member 1, an
     * invalid n the default n, each with a note; a missing one opens member 1 or the default n. An
     * unknown name sets [examplesNotice] "Example not found" and removes the link; then it returns true
     * (the caller opens Examples).
     */
    fun openLinkedExample(): Boolean {
        val request = parseExampleQuery(address.query) ?: return false
        val linked = findLinkedExample(request.name) ?: run {
            examplesNotice = "Example not found: ${request.name}"
            address.query = withExampleQuery(address.query, null)
            return true
        }
        val choice = linked.choice
        if (choice is ExampleChoice.Family) {
            val given = request.params[FAMILY_PARAM]
            val n = given?.toIntOrNull()?.takeIf { it in 1..choice.family.maxN }
            openExample(choice, n ?: DEFAULT_FAMILY_N)
            if (given != null && n == null) showNote("${request.name}: no n = $given, showing n = $DEFAULT_FAMILY_N")
        } else {
            val k = request.member?.toIntOrNull()?.takeIf { it in 1..linked.members }
            openExample(choice, k ?: 1)
            if (request.member != null && k == null) showNote("${request.name} has no number ${request.member}, showing number 1")
        }
        return false
    }

    /** Loads several sets (e.g. from `importPointSets`) like a multi-set file; set [start] (0-based) is shown. */
    fun loadSets(name: String, loaded: List<List<Pt>>, start: Int = 0) = load(name, loaded, start)

    private fun load(name: String, loaded: List<List<Pt>>, start: Int = 0) {
        require(loaded.isNotEmpty()) { "No point set to load" }
        require(start in loaded.indices) { "No set ${start + 1} in ${loaded.size}" }
        cancelOperation()
        // no example (unless [openExample] says so afterwards)
        openedExample = null
        coordinatesDraft = null
        sets = loaded
        setIndex = start
        fileName = name.substringBeforeLast('.')
        selected = null
        setPoints(loaded[start], recordUndo = false)
        clearHistory()
        savedSets = loaded
        requestFit()
        showInfo("Loaded $name: ${loaded.size} set(s), n=${loaded[0].size}")
        // a notice about what was shown before is stale now
        notice = null
        if (loaded.size > 1) notify(setsNotice(loaded.size), loadPref(SETS_NOTICE_PREF) == "off") { savePref(SETS_NOTICE_PREF, "off") }
    }

    /**
     * Shows another set of the file. Undo history is per set, so it is cleared. An unapplied Data
     * widget edit would be lost: "Save changes?" asks first (the set's point edits are kept).
     */
    fun showSet(index: Int) {
        if (index !in sets.indices || index == setIndex) return
        if (unappliedDraft) pendingLeave = { switchToSet(index) } else switchToSet(index)
    }

    private fun switchToSet(index: Int) {
        cancelOperation()
        storeCurrentSet()
        coordinatesDraft = null
        setIndex = index
        selected = null
        setPoints(sets[index], recordUndo = false)
        clearHistory()
        requestFit()
        updateExampleUrl()
    }

    private fun storeCurrentSet() {
        if (setIndex in sets.indices && sets[setIndex] != points) sets = sets.toMutableList().also { it[setIndex] = points }
    }

    /** Suggested file name for saving. */
    fun saveName(format: ExportFormat): String = saveFileName(fileName, format)

    /** All sets of the loaded file (the current set's edits included) as export / file content. */
    fun exportText(format: ExportFormat): String {
        storeCurrentSet()
        return exportPointSets(sets, format)
    }

    /** The sets being written by the file save in progress ([beginSave] .. [fileSaved]). */
    private var savingSets: List<List<Pt>>? = null

    /** The file content to save as [format]; [fileSaved] reports how the save ended. */
    fun beginSave(format: ExportFormat): ByteArray {
        val text = exportText(format)
        savingSets = sets
        return text.encodeToByteArray()
    }

    /**
     * A file save finished as [name], or was canceled or failed (null). The saved sets are the new
     * clean state; a pending action goes on once nothing is unsaved (else "Save changes?" stays), a
     * canceled or failed save cancels it.
     */
    fun fileSaved(name: String?) {
        val saved = savingSets
        savingSets = null
        if (name == null) {
            cancelLeave()
            return
        }
        if (saved != null) savedSets = saved
        showInfo("Saved $name")
        if (!unsavedChanges) discardAndLeave()
    }

    // ---- properties ------------------------------------------------------------------

    /** A user's change of a property's switches; remembered across starts. */
    fun setToggle(id: String, t: PropToggle) {
        toggles[id] = t
        savePref(togglePrefKey(id), encodeToggle(t))
        recompute()
    }

    /** A user's choice of a highlight color; remembered across starts. */
    fun setPropertyColor(id: String, c: Color) {
        propertyColors[id] = c
        savePref(colorPrefKey(id), c.toHex())
    }

    /** Show (and compute) a property in the Properties widget or not. */
    fun setShown(id: String, shown: Boolean) {
        val t = toggles[id] ?: return
        if (t.count != shown) setToggle(id, t.copy(count = shown))
    }

    fun changeHighlight(on: Boolean) {
        highlight = on
        recompute()
    }

    fun changeIncidentOnly(only: Boolean) {
        incidentOnly = only
        recompute()
    }

    private fun onPointsChanged() {
        collinear = collinearPoints(points)
        val sig = orderTypeSignature(points)
        if (sig != signature) {
            signature = sig
            orderTypeHash = fnv64(sig)
            recompute()
            updateExitEdges()
        }
    }

    fun changeExitEdgesOnly(on: Boolean) {
        exitEdgesOnly = on
        if (!on) dropExitAddNotice()
        updateExitEdges()
    }

    /** Computes [exitEdges] for the current order type if they are shown and not known yet. */
    private fun updateExitEdges() {
        if (!exitEdgesOnly || collinear.isNotEmpty() || points.size < 3) {
            exitJob?.cancel()
            exitSignature = null
            exitEdges = emptyList()
            return
        }
        // done or running for this order type
        if (exitSignature == signature) return
        // a job for another order type (e.g. a drag across a line and back) must not finish
        exitJob?.cancel()
        val p = points
        val sig = signature
        val edits = pointsEdits
        exitSignature = sig
        // renumbered points (an edit): the old edges would join the wrong ones until the new ones are there
        if (edits != exitEdits) exitEdges = emptyList()
        exitJob = scope.launch {
            // large sets (about 0.2 s for 200 points on the JVM, the browser computes on its UI thread):
            // only once a drag rests, not at every order type change on the way
            if (p.size > EXIT_EDGES_QUICK_N) delay(EXIT_EDGES_DELAY_MS)
            val edges = withContext(Dispatchers.Default) { exitEdgeWitnesses(Orientations(p)).keys.toList() }
            exitEdges = edges
            exitEdits = edits
        }
    }

    fun recompute() {
        computeJob?.cancel()
        val p = points
        val sig = signature
        val sel = if (incidentOnly) selected else null
        val generalPosition = collinear.isEmpty()
        val todo = ArrayList<Triple<PropertyDef, String, Boolean>>()
        // update every property right away (cached / skipped / computing), so the panel
        // never shows results of a different order type
        for (prop in ALL_PROPERTIES) {
            val t = toggles[prop.id] ?: continue
            if (!t.count) { results.remove(prop.id); continue }
            val draw = highlight && t.draw && prop.hasStructures
            val key = "$sig|${prop.id}|$sel|$draw"
            results[prop.id] = when {
                !generalPosition -> PropState.Skipped("not in general position")
                p.size > prop.maxN -> PropState.Skipped("n > ${prop.maxN}")
                prop.skipReason(p) != null -> PropState.Skipped(prop.skipReason(p)!!)
                else -> cache[key]?.let { PropState.Done(it) } ?: PropState.Computing.also { todo.add(Triple(prop, key, draw)) }
            }
        }
        if (todo.isEmpty()) return
        computeJob = scope.launch {
            for ((prop, key, draw) in todo) {
                results[prop.id] = try {
                    val r = evaluate(prop, p, sel, draw)
                    if (cache.size >= CACHE_SIZE) cache.clear()
                    cache[key] = r
                    PropState.Done(r)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    PropState.Failed(e.message ?: e.toString())
                }
            }
        }
    }

    private suspend fun evaluate(prop: PropertyDef, p: List<Pt>, sel: Int?, draw: Boolean) =
        withContext(Dispatchers.Default) { prop.evaluate(p, sel, draw, Ticker()) }

    // ---- operations ------------------------------------------------------------------

    /**
     * Stops a running operation. Called by every edit (the progress bar is not modal): then the note
     * "<operation>: stopped by an edit" says so, and the edit's own [pushUndo] keeps it.
     */
    fun cancelOperation(byEdit: Boolean = true) {
        val label = busy
        opJob?.cancel()
        opJob = null
        busy = null
        progress = null
        if (label != null && byEdit) {
            val m = StatusMessage("${label.removeSuffix("…")}: stopped by an edit", transient = false)
            status = m
            stoppedNote = m
        }
    }

    /**
     * The note of an operation stopped by an edit ([cancelOperation]); the edit's own [pushUndo] keeps it
     * (once), any other message, undo, redo and the end of a drag forget it.
     */
    private var stoppedNote: StatusMessage? = null

    /** Abort in the progress bar (or Escape): stops the operation, the result so far stays. */
    fun abortOperation() {
        val label = busy
        cancelOperation(byEdit = false)
        if (label != null) showNote("${label.removeSuffix("…")}: aborted")
    }

    private fun requireGeneralPosition(): Boolean {
        if (collinear.isEmpty()) return true
        showNote("The point set is not in general position (red points); fix that first")
        return false
    }

    /**
     * Runs a point-changing operation in the background. All its changes form one undo
     * step (only recorded if something changed); any edit cancels it.
     */
    private fun runOperation(
        label: String,
        block: suspend (start: List<Pt>, update: (List<Pt>) -> Unit) -> Unit,
    ) {
        if (!requireGeneralPosition()) return
        cancelOperation()
        val start = points
        var changed = false
        busy = label
        opJob = scope.launch {
            try {
                block(start) { p ->
                    if (!changed) { pushUndo(); changed = true }
                    points = p
                    onPointsChanged()
                }
                // e.g. a failed search that restored the start: no undo step
                if (changed && points == start) { undoStack.removeLastOrNull(); updateUndoFlags() }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showNote("$label failed: ${e.message ?: e}")
            } finally {
                if (opJob == coroutineContext[Job]) { busy = null; progress = null }
            }
        }
    }

    /** Minimize with the chosen method (M); [repeat]: again and again until aborted. */
    fun minimize(repeat: Boolean = false) {
        val m = minimizeMethod
        val cfg = minimizeSettings
        loop = repeat
        runCoordOptimizer("Minimize (${m.label})") { start ->
            when (m) {
                MinimizeMethod.EVEN_HALVE ->
                    minimizeCoords(start, trials = cfg.trials, randomize = cfg.randomize, sheering = cfg.sheering)
                MinimizeMethod.PERTURB ->
                    minimizePatternSearch(start, maxTrials = cfg.psMaxTrials, scale = cfg.psScale.toLong(), blowup = cfg.psBlowup).points
            }
        }
    }

    /** Beautify (pyotlib2 beautify2_coords, B); [repeat]: again and again until aborted. */
    fun beautify(repeat: Boolean = false) {
        val cfg = beautifySettings
        loop = repeat
        runCoordOptimizer("Beautify") { start ->
            beautify2Coords(start, iter1 = cfg.iter1, iter2 = cfg.iter2, minimize = cfg.minimizeAfter)
        }
    }

    /** Runs a coordinate optimizer once, or (Repeat) again and again on its result until aborted. */
    private fun runCoordOptimizer(label: String, run: suspend (List<Pt>) -> List<Pt>) =
        runOperation("$label…") { start, update ->
            val bitsBefore = bitsOf(start)
            var cur = start
            var round = 0
            do {
                round++
                progress = "run $round · range ${rangeText(cur)} · ${bitsOf(cur)} bits (start $bitsBefore)"
                val r = withContext(Dispatchers.Default) { run(cur) }
                if (r != cur) { cur = r; update(r); refitAfterEdit() }
                yield()
            } while (loop)
            showNote(if (cur == start) "$label: no change" else "$label: bits $bitsBefore -> ${bitsOf(cur)}")
        }

    /**
     * Minimize w.r.t. property (old pyotlib minimizeIntegerCoordinates with ensure_property,
     * parameters of that minimize method): the coordinates shrink while the order type may
     * change, as long as the chosen property does not get worse. A result that is worse, has
     * collinear points or does not fit is undone. With Repeat it runs again and again.
     */
    fun minimizeWrtProperty(repeat: Boolean = false) {
        val prop = ALL_PROPERTIES.firstOrNull { it.id == optimizeProperty } ?: return
        if (points.size > prop.maxN) { showNote("${prop.label}: n > ${prop.maxN}"); return }
        if (points.size < 3) { showNote("Need at least 3 points"); return }
        val cfg = wrtSettings
        loop = repeat
        val label = "Minimize w.r.t. ${prop.label}"
        runOperation("$label…") { start, update ->
            // the minimizer's ticker, so a long run of rejected moves still yields (web) and can be aborted
            val count: suspend (List<Pt>, Ticker) -> Long = { p, t -> prop.evaluate(p, null, false, t).count }
            val bitsBefore = bitsOf(start)
            val countBefore = evaluate(prop, start, null, false).count
            var cur = start
            var curCount = countBefore
            var round = 0
            var undone = 0
            var rejected = 0
            do {
                round++
                progress = "run $round · range ${rangeText(cur)} · ${bitsOf(cur)} bits · ${prop.label} $curCount (start $bitsBefore bits, $countBefore)"
                val from = cur
                val r = withContext(Dispatchers.Default) {
                    minimizeIntegerCoordinates(
                        from, maxTrials = cfg.maxTrials, randomize = cfg.randomize, sheering = cfg.sheering,
                        minimizeDiameter = cfg.minimizeDiameter, symmetric = cfg.symmetric, ensureProperty = count,
                    )
                }
                // the result comes back normalized: centered it fits into ±2^29 whenever possible
                val rc = centeredPoints(r)?.takeIf { isGeneralPosition(it) }
                val rCount = rc?.let { evaluate(prop, it, null, false).count }
                if (rc == null || rCount == null) {
                    rejected++ // collinear or too large
                } else if (rCount > curCount) {
                    undone++ // worse -> undo
                } else if (rc != cur) {
                    cur = rc; curCount = rCount; update(rc); refitAfterEdit()
                }
                yield()
            } while (loop)
            showNote(
                when {
                    cur != start -> "$label: bits $bitsBefore -> ${bitsOf(cur)}, ${prop.label} $countBefore -> $curCount"
                    undone > 0 -> "$label: result was worse, undone"
                    rejected > 0 -> "$label: result had collinear points or was too large, undone"
                    else -> "$label: no change"
                },
            )
        }
    }

    /**
     * Runs a property search flow (ports of the old pyotlib scripts, core/PropertySearch.kt)
     * for the chosen property. Configurations with the same value are taken over, worse ones
     * not; the first strictly better one ends the search unless Repeat was pressed.
     */
    fun searchProperty(repeat: Boolean = false) {
        val prop = ALL_PROPERTIES.firstOrNull { it.id == optimizeProperty } ?: return
        val flow = PROPERTY_SEARCH_FLOWS.firstOrNull { it.id == searchFlowId } ?: return
        if (points.size > prop.maxN) { showNote("${prop.label}: n > ${prop.maxN}"); return }
        if (points.size < 3) { showNote("Need at least 3 points"); return }
        val values = flow.params.associate { it.name to searchValue(flow, it) }
        loop = repeat
        runOperation("${flow.label}, ${prop.label}…") { start, update ->
            val first = evaluate(prop, start, null, false).count
            var current = first
            var reports = 0
            coroutineScope {
                // accepted configurations are applied in order on the UI side, as children of this operation
                val channel = Channel<Pair<List<Pt>, Long>>(Channel.UNLIMITED)
                launch {
                    for ((p, v) in channel) {
                        update(p)
                        progress = "${prop.label} = $v (start $first), $reports configurations examined"
                    }
                }
                withContext(Dispatchers.Default) {
                    flow.run(start, { prop.evaluate(it, null, false, Ticker()).count }, values, Random.Default) { p, v ->
                        reports++
                        if (v > current) return@run true
                        val improved = v < current
                        current = v
                        channel.trySend(p to v)
                        !(improved && !loop)
                    }
                }
                channel.close()
            }
            showNote(if (current < first) "${prop.label}: $first -> $current" else "${prop.label}: no better configuration found ($first)")
        }
    }

    /**
     * The qtvis cell-hopping minimizer ("try to minimize", Enter in qtvis) for the chosen
     * property: stops at the first configuration with a smaller value, or restores the
     * start configuration when all trials failed.
     */
    fun cellHop(propId: String, params: CellHopParams, repeat: Boolean = false) {
        val prop = ALL_PROPERTIES.firstOrNull { it.id == propId } ?: return
        loop = repeat
        if (points.size > prop.maxN) { showNote("${prop.label}: n > ${prop.maxN}"); return }
        if (points.size < 3) { showNote("Need at least 3 points"); return }
        runOperation("qtvis minimizer (${prop.label})…") { start, update ->
            val before = evaluate(prop, start, null, false).count
            var cur = start
            var round = 0
            do {
                round++
                progress = "round $round, ${prop.label} = ${evaluate(prop, cur, null, false).count} (start $before)"
                var result: List<Pt>? = null
                val from = cur
                coroutineScope {
                    // the search runs off the UI thread; accepted configurations are applied in
                    // order by one consumer, a child of this operation (canceling drops them too)
                    val channel = Channel<List<Pt>>(Channel.UNLIMITED)
                    launch { for (p in channel) update(p) }
                    result = withContext(Dispatchers.Default) {
                        CellHopMinimizer(
                            count = { prop.evaluate(it, null, false, Ticker()).count },
                            params = params,
                            onProgress = { channel.trySend(it) },
                        ).minimize(from)
                    }
                    channel.close()
                }
                result?.let { cur = it }
            } while (loop)
            val after = evaluate(prop, cur, null, false).count
            showNote(if (after >= before) "${prop.label}: no configuration below $before found" else "${prop.label}: $before -> $after")
        }
    }

    /** Waits for the running property computation and operation (used by tests). */
    suspend fun awaitIdle() {
        opJob?.join()
        computeJob?.join()
    }

    companion object {
        val DEFAULT_COUNTED = setOf("hull", "onion", "crossings", "hole3", "hole4", "hole5", "hole6")
        val DEFAULT_DRAWN = setOf("hole5")
        private const val CACHE_SIZE = 64

        /** How long a [StatusMessage.transient] message stays. */
        const val INFO_DURATION_MS = 3000L
        const val NO_ROOM = "No room for the point within ±2^29"

        private const val PREF_SAVE_DELAY_MS = 300L

        /** Up to this many points the exit edges are computed at once, above after [EXIT_EDGES_DELAY_MS]. */
        private const val EXIT_EDGES_QUICK_N = 60
        private const val EXIT_EDGES_DELAY_MS = 150L

        /** The stored settings "Reset to defaults" (Display widget) forgets. */
        private val RESET_PREFS = setOf(
            LAYOUT_PREF, MAX_WIDGETS_PREF, POINT_SIZE_PREF, LINE_WIDTH_PREF, LINE_COLOR_PREF, LINE_ALPHA_PREF,
            SELECTED_SIZE_PREF, SELECTED_COLOR_PREF, INCIDENT_LINES_PREF, INCIDENT_COLOR_PREF, INCIDENT_WIDTH_PREF,
            LINES_PREF, EXIT_EDGES_PREF, LABELS_PREF, REFINE_GRID_PREF, WIDE_WEIGHTS_PREF, STACKED_WEIGHTS_PREF,
        )

        /** Slider ranges of the Display widget (stored values are clamped to them). */
        val POINT_RADIUS_RANGE = 2f..20f
        val LINE_WIDTH_RANGE = 0.5f..5f
        val LINE_ALPHA_RANGE = 0.02f..1f
        val SELECTED_SCALE_RANGE = 100..400
        val INCIDENT_WIDTH_RANGE = 0.5f..8f
        val DEFAULT_LINE_COLOR = Color(0xFF1C1B1F)
        const val DEFAULT_LINE_ALPHA = 0.18f
        /** The set shown at start: the example n13-c1-min-convex-3-4-5-holes (its name is the initial file name). */
        val START_POINTS = listOf(
            Pt(160, 7359), Pt(1768, 6530), Pt(2592, 6679), Pt(4239, 6383), Pt(3955, 5593),
            Pt(2960, 5759), Pt(2338, 4960), Pt(2880, 4320), Pt(2960, 2520), Pt(5759, 7359),
            Pt(3076, 5497), Pt(2684, 5783), Pt(3113, 5976),
        )
        val DEFAULT_SELECTED_COLOR = Color(0xFFFF9800)

        /** Default highlight color of emphasized properties (crossing families: red, bold). */
        val EMPHASIZED_COLOR = Color(0xFFE53935)
        val DEFAULT_INCIDENT_LINE_COLOR = Color(0xFFE53935)

        private fun fnv64(s: String): String {
            var h = -0x340d631b7bdddcdbL // FNV-1a offset basis
            for (c in s) { h = h xor c.code.toLong(); h *= 0x100000001b3L }
            return h.toULong().toString(16).padStart(16, '0')
        }
    }
}
