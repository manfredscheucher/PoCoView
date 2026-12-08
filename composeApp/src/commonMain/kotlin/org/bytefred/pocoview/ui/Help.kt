package org.bytefred.pocoview.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import org.bytefred.pocoview.core.CROSSING_FAMILY_MAX_N
import org.bytefred.pocoview.core.STRUCTURE_LIMIT

/** The Help menu's pages, in menu order (About has its own dialog). */
enum class HelpPage(val title: String) {
    GENERAL("General"),
    PROPERTIES("Properties"),
    OPTIMIZE("Optimize"),
    WIDGETS("Widgets"),
    FORMATS("Formats"),
    SHORTCUTS("Keyboard shortcuts"),
    FURTHER_READING("Further reading"),
}

/** A Help paragraph: the compact [text], and the background behind "More info" ([more]). */
class HelpPara(val text: String, val more: String? = null)

/** A link of the Further reading page: one line each. */
class HelpLink(val title: String, val url: String, val note: String)

/**
 * One Help page in a [BigDialog]: short paragraphs, each with its background behind "More info";
 * the shortcuts page lists the keys in bold, Further reading one link per line.
 */
@Composable
fun HelpDialog(page: HelpPage, onDismiss: () -> Unit) {
    BigDialog(page.title, onDismiss, buttons = { TextButton(onClick = onDismiss) { Text("OK") } }) {
        val vScroll = rememberScrollState()
        ScrollbarBox(vScroll, Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.verticalScroll(vScroll).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (page == HelpPage.SHORTCUTS || page == HelpPage.FURTHER_READING) 4.dp else 8.dp),
            ) {
                when (page) {
                    HelpPage.SHORTCUTS -> {
                        for ((key, action) in SHORTCUTS) KeyLine(key, action)
                        Paragraph(SHORTCUTS_NOTE)
                    }
                    // the note wraps below the link at phone width
                    HelpPage.FURTHER_READING -> for (l in FURTHER_READING) FlowRow(verticalArrangement = Arrangement.Center) {
                        LinkText(l.title, l.url, MaterialTheme.typography.bodyLarge)
                        Text(": ${l.note}", Modifier.padding(vertical = 2.dp), style = MaterialTheme.typography.bodyLarge)
                    }
                    else -> for ((i, p) in helpParas(page).withIndex()) key(page, i) { HelpParagraph(p) }
                }
            }
        }
    }
}

/** A paragraph and, if it has background, "More info" that shows it below. */
@Composable
private fun HelpParagraph(p: HelpPara) {
    var open by remember { mutableStateOf(false) }
    Column {
        Paragraph(p.text)
        if (p.more != null) {
            MoreInfo(open, { open = !open })
            if (open) InfoText(p.more)
        }
    }
}

private fun helpParas(page: HelpPage): List<HelpPara> = when (page) {
    HelpPage.GENERAL -> GENERAL_TEXT
    HelpPage.PROPERTIES -> PROPERTIES_TEXT
    HelpPage.OPTIMIZE -> OPTIMIZE_TEXT
    HelpPage.WIDGETS -> WIDGETS_TEXT
    HelpPage.FORMATS -> FORMATS_TEXT
    HelpPage.SHORTCUTS, HelpPage.FURTHER_READING -> emptyList()
}

/** The text of [page] as plain strings, background included (the shortcuts page: "key: action" per key). */
internal fun helpText(page: HelpPage): List<String> = when (page) {
    HelpPage.SHORTCUTS -> SHORTCUTS.map { (key, action) -> "$key: $action" } + SHORTCUTS_NOTE
    HelpPage.FURTHER_READING -> FURTHER_READING.map { "${it.title}: ${it.note} ${it.url}" }
    else -> helpParas(page).flatMap { listOfNotNull(it.text, it.more) }
}

@Composable
private fun Paragraph(text: String) = Text(text, style = MaterialTheme.typography.bodyLarge)

/** A shortcut: the key in bold, then what it does. */
@Composable
private fun KeyLine(key: String, action: String) {
    Text(
        buildAnnotatedString {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(key) }
            append(": $action")
        },
        style = MaterialTheme.typography.bodyLarge,
    )
}

/** What PoCoView is for, at the top of the General help page. */
const val WELCOME_TEXT = "PoCoView shows a point set in the plane and its properties. Drag the points to change it."

private val GENERAL_TEXT = listOf(
    HelpPara(WELCOME_TEXT),
    HelpPara(
        "Click a point to select it, drag it to move it. Drag empty space to pan, use the wheel or pinch " +
            "to zoom. Right-click (on a touch screen: long press) a point for its menu, empty space for " +
            "Add point here. Undo and Redo are in the Edit menu.",
        "A click on empty space deselects; the point menu selects or deletes the point. A new point goes " +
            "into exactly the cell of the line arrangement under the pointer.",
    ),
    HelpPara(
        "Move to infinity (point menu, convex hull points only): the point leaves through infinity and comes " +
            "back on the other side; the whole set is transformed.",
        "A projective transformation: every triple with this point turns the other way, all others stay. " +
            "The result is another order type of the same projective class (Data widget, Encodings). Undo " +
            "takes it back.",
    ),
    HelpPara(
        "Three points on a line get a red ring; the properties wait until that is fixed.",
        "Points have integer coordinates, the y axis points up. They are numbered from 0 in the order of " +
            "the coordinate list; View > Point labels hides or shows the numbers.",
    ),
    HelpPara(
        "Lock order type keeps the order type: a dragged point cannot cross a line through two other points.",
        "The order type says, for every three points, whether they turn left or right. The line " +
            "arrangement is the line through every pair of points; its cells are the regions in which a " +
            "point can move without changing the order type. The lines through the selected point are " +
            "hidden by default, so you see its cell; Lines through it in the Display widget changes that.",
    ),
    HelpPara(
        "Colors: a third word after x and y in the Data widget, for example 3 5 R. R, B and G are drawn " +
            "red, blue and green.",
        "Also lower case; other words get the normal point color. The monochromatic properties use these colors.",
    ),
    HelpPara(
        "The Point Set menu has Examples, Import, Random, Export, Open file, Save file and pictures (SVG, Ipe).",
        "Formats: Help > Formats. Links to collections and papers: Help > Further reading. On the web, the " +
            "address bar holds a link to the opened example.",
    ),
    HelpPara(
        "Before replacing changed points, PoCoView asks whether to save them.",
        "On the desktop, closing the app asks too. An unapplied edit in the Data widget is never saved, only discarded.",
    ),
)

private val PROPERTIES_TEXT = listOf(
    HelpPara(
        "The Properties widget shows the properties picked in View > Select properties… (or the button " +
            "at the bottom of the widget).",
        "Most depend only on the order type, the monochromatic ones also on the colors, and all need " +
            "general position. Triangulations is off by default because it is slow (exponential).",
    ),
    HelpPara(
        "Highlight draws them, for example the 5-holes as filled polygons. Incident only keeps those that " +
            "contain the selected point.",
        "Highlight is off by default; it draws every property whose switch is on. At most $STRUCTURE_LIMIT " +
            "structures per property are drawn. The color of each property is set in Select properties…",
    ),
    HelpPara("Convex hull: the number of points on the convex hull."),
    HelpPara("Onion layers: how often the convex hull can be peeled off until no point is left."),
    HelpPara("Crossing number: the crossings of all segments between the points (= convex 4-gons)."),
    HelpPara(
        "Exit edges: the edges whose orientations determine the order type.",
        "Their witness point can cross them alone; their orientations determine the order type. With " +
            "Incident only: the edges that have the selected point as witness.",
    ),
    HelpPara("Crossing family: the largest set of pairwise crossing segments (drawn red and bold). Up to $CROSSING_FAMILY_MAX_N points."),
    HelpPara("k-holes: empty convex k-gons, no point inside, k = 3 to 7."),
    HelpPara("Convex k-gons: k points in convex position, k = 4 to 7."),
    HelpPara("Triangulations: the number of triangulations, only up to 16 points."),
    HelpPara(
        "Monochromatic: holes and islands of one color, for colored points.",
        "Convex k-holes, k = 3 to 5, are empty convex k-gons with vertices of one color; general k-holes, " +
            "k = 4, 5, are the same for simple polygons that need not be convex. A k-island, k = 4 to 6, is " +
            "k points of one color with no other point in their convex hull.",
    ),
)

private val OPTIMIZE_TEXT = listOf(
    HelpPara(
        "Each box of the Optimize widget has its parameters, Reset, a run button and Repeat, which runs " +
            "until you press Abort. A run is one undo step.",
        "While it runs, a bar above the canvas shows the progress and Abort (or Esc); the canvas stays " +
            "visible. Any edit stops the run, and the status says so.",
    ),
    HelpPara(
        "Minimize (key M): smaller coordinates, same order type.",
        "Even + halve moves the points to even coordinates and halves them, perturb moves them towards their center.",
    ),
    HelpPara(
        "Minimize w.r.t. property: smaller coordinates; the order type may change, the property does not get larger.",
        "A worse result is undone.",
    ),
    HelpPara(
        "Beautify (key B): same order type, no thin triangles or very different distances.",
        "Minimize after shrinks the coordinates afterwards.",
    ),
    HelpPara(
        "Search: looks for a smaller value of the property; the order type may change.",
        "Equal values are taken over, larger ones not, and it stops at the first improvement.",
    ),
    HelpPara(
        "qtvis minimizer (key Enter): moves points from cell to cell until the property gets smaller.",
        "If it finds nothing, the start configuration comes back.",
    ),
)

private val WIDGETS_TEXT = listOf(
    HelpPara(
        "Widgets are columns next to the canvas, below it on a narrow window. The toolbar, the View menu " +
            "and the keys 1 to 4 show and hide them.",
        "By default at most 2 are open, see Max. widgets in the Display widget; opening another one closes " +
            "the one you clicked least recently. All dividers can be dragged. The open widgets, the divider " +
            "positions, the Display settings and the shown properties are remembered for the next start.",
    ),
    HelpPara("Properties: the picked properties and their values, see Help > Properties."),
    HelpPara("Optimize: the optimizers, see Help > Optimize."),
    HelpPara(
        "Data: n, the coordinate range, general position, the order type hash, and the coordinates to " +
            "edit (Apply, Revert).",
        "One x y or x y color per line. Up to $LAMBDA_MATRIX_MAX_N points it also shows the lambda matrix: " +
            "row i, column j is the number of points left of the line from point i to point j.",
    ),
    HelpPara(
        "Encodings (in Data, Show): the chirotope as labeled, the order type and the projective class, each as " +
            "a string of + and -; Copy copies it.",
        "$ENCODINGS_INFO The order type is computed up to $ORDER_TYPE_MAX_N points, the projective class up to $PROJECTIVE_CLASS_MAX_N.",
    ),
    HelpPara("Display: how points and lines are drawn, the selected point, editing and the layout; Reset to defaults resets all."),
    HelpPara(
        "$EXIT_EDGES_LABEL: draws only the exit edges instead of all lines (with Line arrangement on).",
        "$EXIT_EDGES_INFO Paper: Help > Further reading. The exit graph is not always the smallest graph that determines the order type. " +
            "Also in the View menu, off by default. The Lines through it setting does not apply. After Don't " +
            "show again on its notice, Add point here is disabled in this view.",
    ),
    HelpPara(
        "$REFINE_GRID_LABEL (off by default): a dropped point stays in the cell you aimed at.",
        "Without it, a dropped point goes to the nearest grid point, which may lie outside that cell. $REFINE_GRID_INFO",
    ),
)

private val FORMATS_TEXT = listOf(
    HelpPara(
        "JSON: {\"points\": [[x, y], [x, y, \"R\"], ...]}, one set per line. JSON files end in .json.",
        "A single set may also span several lines. Other keys are ignored.",
    ),
    HelpPara(
        "Text: one point per line, x y or x y color. Text files end in .txt, .asc or .psz.",
        "For several sets, each set starts with a line holding its number of points. Numbers may be " +
            "separated by spaces, commas or semicolons, lines starting with # are comments.",
    ),
    HelpPara("Coordinates are integers from -2^29 to 2^29; a color is one word, for example R or B."),
    HelpPara(
        "Open file… also reads the order type database files .b08, .b16 and .b32 (also .pb08, .pb16, .pb32).",
        "These hold unsigned little-endian numbers x1 y1 x2 y2 ... with 1, 2 or 4 bytes each; n comes from " +
            "the file name, for example otypes05.b08 or points_n12.b08.",
    ),
    HelpPara(
        "Save file… writes JSON or text, all sets of the file. Export… shows the same text to copy, " +
            "Export SVG… and Export Ipe… save a picture of the current set.",
        "The text has the line holding n before every set. Import… reads pasted JSON or text. The " +
            "pictures are drawn with the Display settings.",
    ),
    HelpPara("A file with several sets shows one at a time: < > in the toolbar or PageUp / PageDown step through it."),
)

/** Help > Further reading: the links the app refers to, one line each. */
internal val FURTHER_READING = listOf(
    HelpLink("Order type database", ORDER_TYPE_DATABASE_URL, "all order types of small point sets"),
    HelpLink("PoSeZo", "https://www.eurogiga-compose.eu/posezo.php", "the Point Set Zoo: interesting point sets and families"),
    HelpLink("Exit edges", EXIT_EDGES_PAPER_URL, EXIT_EDGES_PAPER),
    HelpLink("pyotlib2", PYOTLIB2_URL, "the Python library whose optimizers PoCoView ports"),
)

internal const val ORDER_TYPE_DATABASE_URL = "http://www.ist.tugraz.at/staff/aichholzer/research/rp/triangulations/ordertypes/"
internal const val PYOTLIB2_URL = "https://github.com/manfredscheucher/pyotlib2"

/**
 * The keyboard shortcuts page: key and action. doc/USER_GUIDE.md has the same keys; its mouse part
 * has one row per gesture (also click and two fingers).
 */
private val SHORTCUTS = listOf(
    "Esc" to "deselect, or close the open menu",
    "Del or Backspace" to "delete the selected point",
    "Ctrl+O" to "open a file",
    "Ctrl+S" to "save to a file",
    "Ctrl+Z" to "undo",
    "Ctrl+Shift+Z or Ctrl+Y" to "redo",
    "+ / -" to "zoom in / out",
    "Home or 0" to "fit",
    "F" to "lock order type",
    "L" to "line arrangement",
    "H" to "highlight",
    "I" to "incident only",
    "1 to 4" to "show or hide Properties, Optimize, Data, Display",
    "M" to "minimize",
    "B" to "beautify",
    "Enter" to "qtvis minimizer",
    "PageUp or ," to "previous set of the file",
    "PageDown or ." to "next set of the file",
    "Mouse" to "click a point to select it, drag it to move it, drag empty space to pan, wheel or pinch to " +
        "zoom, right-click a point for its menu, empty space for Add point here (on a touch screen: long press)",
)

private const val SHORTCUTS_NOTE = "On a Mac, Cmd works like Ctrl and Ctrl+click like a right-click. The keys " +
    "do nothing while you type in a field or a menu is open, except Esc, Ctrl+O and Ctrl+S."
