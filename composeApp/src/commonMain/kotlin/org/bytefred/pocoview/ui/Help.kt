package org.bytefred.pocoview.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp

/** The Help menu's pages, in menu order (About has its own dialog). */
enum class HelpPage(val title: String) {
    GENERAL("General"),
    PROPERTIES("Properties"),
    OPTIMIZE("Optimize"),
    WIDGETS("Widgets"),
    FORMATS("Formats"),
    SHORTCUTS("Keyboard shortcuts"),
}

/** One Help page in a [BigDialog]: plain paragraphs; the shortcuts page lists the keys in bold. */
@Composable
fun HelpDialog(page: HelpPage, onDismiss: () -> Unit) {
    BigDialog(page.title, onDismiss, buttons = { TextButton(onClick = onDismiss) { Text("OK") } }) {
        val vScroll = rememberScrollState()
        ScrollbarBox(vScroll, Modifier.weight(1f).fillMaxWidth()) {
            Column(
                Modifier.verticalScroll(vScroll).padding(end = 12.dp),
                verticalArrangement = Arrangement.spacedBy(if (page == HelpPage.SHORTCUTS) 4.dp else 12.dp),
            ) {
                if (page == HelpPage.SHORTCUTS) {
                    for ((key, action) in SHORTCUTS) KeyLine(key, action)
                    Paragraph(SHORTCUTS_NOTE)
                } else {
                    for (text in helpText(page)) Paragraph(text)
                }
            }
        }
    }
}

/** The paragraphs of [page] as plain text (the shortcuts page: "key: action" per key). */
internal fun helpText(page: HelpPage): List<String> = when (page) {
    HelpPage.GENERAL -> GENERAL_TEXT
    HelpPage.PROPERTIES -> PROPERTIES_TEXT
    HelpPage.OPTIMIZE -> OPTIMIZE_TEXT
    HelpPage.WIDGETS -> WIDGETS_TEXT
    HelpPage.FORMATS -> FORMATS_TEXT
    HelpPage.SHORTCUTS -> SHORTCUTS.map { (key, action) -> "$key: $action" } + SHORTCUTS_NOTE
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

private val GENERAL_TEXT = listOf(
    WELCOME_TEXT + " The order type of a point set says, for every three points, whether they turn left or right.",
    "Points have integer coordinates, the y axis points up. They are numbered from 0 in the order of the " +
        "coordinate list; View > Point labels hides or shows the numbers. Three points on a line get a red ring: the " +
        "set is not in general position, and the properties and optimizers wait until that is fixed.",
    "Click a point to select it, drag it to move it; a click on empty space deselects. Drag empty space " +
        "to pan, zoom with the wheel or by pinching. Right-click a point or long press it on a touch screen " +
        "to select or delete it. Right-click empty space, or long press it on a touch screen, for Add point " +
        "here: the new point goes into exactly that cell of the line arrangement. Undo and Redo are in the " +
        "Edit menu.",
    "The line arrangement is the line through every pair of points. Its cells are the regions in which a " +
        "point can move without changing the order type. Lock order type keeps a dragged point inside its " +
        "cell, so the order type stays the same. The lines through the selected point are hidden by " +
        "default, so you see its cell; Lines through it in the Display widget changes that.",
    "A point can have a color, a third word after x and y in the Data widget, for example 3 5 R. Points " +
        "with R, B or G, also lower case, are drawn red, blue or green, all others in the normal point color. The " +
        "monochromatic properties use these colors.",
    "In the Point Set menu, Examples... has the Database with all order types of 3 to 7 points, Extremal " +
        "point sets from the literature, Families generated for the n you choose, and Links. A selected " +
        "entry shows its description, then its sources. Import... reads pasted text, Random... makes a " +
        "random set and Export... gives the text to copy. Open file... and Save file... read and write " +
        "files, see Help > Formats. Export SVG... and Export Ipe... save a picture.",
    "If the points have changed since they were loaded or saved, PoCoView asks whether to save them before " +
        "it replaces them. On the desktop, closing the app asks too. An unapplied edit in the Data widget " +
        "is never saved, only discarded.",
)

private val PROPERTIES_TEXT = listOf(
    "The Properties widget lists the properties picked in View > Select properties... or with the button " +
        "at the bottom of the widget. Most depend only on the order type, the monochromatic ones also on " +
        "the colors, and all need general position. Triangulations is off by default because it is slow.",
    "Highlight draws the structures of every property whose switch is on, for example the 5-holes as " +
        "filled polygons. It is off by default. At most 3000 structures per property are drawn. The " +
        "color of each property is set in Select properties... as well.",
    "Incident only counts and draws only the structures that contain the selected point.",
    "Convex hull: the number of points on the convex hull.",
    "Onion layers: how often the convex hull can be peeled off until no point is left.",
    "Crossing number: the crossings of the complete straight-line graph, which equals the number of " +
        "convex 4-gons.",
    "Exit edges: the edges whose witness point can cross them alone; their orientations determine the " +
        "order type. With Incident only: the edges that have the selected point as witness.",
    "Crossing family: the largest set of pairwise crossing segments, drawn red and bold. Up to 50 points.",
    "k-holes: empty convex k-gons, no point inside, k = 3 to 7.",
    "Convex k-gons: k points in convex position, k = 4 to 7.",
    "Triangulations: the number of triangulations. Exponential, so only up to 16 points.",
    "Monochromatic properties need a color for every point. Convex k-holes, k = 3 to 5, are empty convex " +
        "k-gons with vertices of one color; general k-holes, k = 4, 5, are the same for simple polygons " +
        "that need not be convex. A k-island, k = 4 to 6, is k points of one color with no other point " +
        "in their convex hull.",
)

private val OPTIMIZE_TEXT = listOf(
    "Each box of the Optimize widget has its own parameters, Reset to restore them, a run button and " +
        "Repeat, which runs again and again until you press Abort. A run is one undo step.",
    "Minimize, key M, makes the coordinates smaller and keeps the order type. Even + halve moves the " +
        "points to even coordinates and halves them, perturb moves them towards their center.",
    "Minimize w.r.t. property makes the coordinates smaller while the order type may change, as long as " +
        "the chosen property does not get larger. A worse result is undone.",
    "Beautify, key B, keeps the order type and avoids thin triangles and very different distances. " +
        "Minimize after shrinks the coordinates afterwards.",
    "Search looks for a smaller value of the chosen property; the order type may change. Equal values are " +
        "taken over, larger ones not, and it stops at the first improvement.",
    "The qtvis minimizer, key Enter, moves points from cell to cell until the chosen property gets " +
        "smaller. If it finds nothing, the start configuration comes back.",
)

private val WIDGETS_TEXT = listOf(
    "Widgets are columns next to the canvas, below it on a narrow window. The toolbar, the View menu and " +
        "the keys 1 to 4 show and hide them. By default at most 2 are open, see Max. widgets in the " +
        "Display widget; opening another one closes the one you clicked least recently. All dividers can " +
        "be dragged. The open widgets, the divider positions, the Display settings and the shown " +
        "properties are remembered for the next start.",
    "Properties: the picked properties and their values, see Help > Properties.",
    "Optimize: the optimizers, see Help > Optimize.",
    "Data: n, the coordinate range, whether the set is in general position, and the order type hash. " +
        "The coordinates are a text field, one x y or x y color per line: edit them and press Apply, or " +
        "Revert. Up to 30 points it also shows the lambda matrix: row i, column j is the number of " +
        "points left of the line from point i to point j.",
    "Display: how points and lines are drawn, Exit edges only, the selected point, Snap with grid " +
        "refinement, Max. widgets and Layout. Reset to defaults resets all of them and the divider positions.",
    "Exit edges only (also in the View menu) is off by default. With Line arrangement on, it draws only " +
        "the exit edges instead of all lines. The edge ab is an exit edge with witness c if no other point " +
        "p makes the line ap separate b from c or the line bp separate a from c. When points move " +
        "continuously, the first three points to become collinear are always an exit edge and its " +
        "witness, so the order type cannot change before a point crosses an exit edge: the exit graph " +
        "(all exit edges) shows the order type unambiguously. For 4 or more points it has at most two " +
        "thirds of all edges, but it is not always the smallest graph that does this. From the paper " +
        "Minimal representations of order types by geometric graphs, https://arxiv.org/abs/1908.05124. " +
        "The view shows no cells, so Add point here does not add a point there: a dialog says why, or, " +
        "after Don't show again, the entry is disabled. The lines through the selected point setting " +
        "does not apply.",
    "Snap with grid refinement is off by default. Without it, a dropped point goes to the nearest grid " +
        "point, which may lie outside the cell you aimed at. With it, the point goes to a grid point next " +
        "to the pointer inside that cell. If there is none, all coordinates are doubled until there is " +
        "one; the picture stays the same. Add point here always works like this.",
)

private val FORMATS_TEXT = listOf(
    "JSON: {\"points\": [[x, y], [x, y, \"R\"], ...]}, one set per line. A single set may also span " +
        "several lines. Other keys are ignored. JSON files end in .json.",
    "Text: one point per line, x y or x y color. For several sets, each set starts with a line holding " +
        "its number of points. Numbers may be separated by spaces, commas or semicolons, lines starting " +
        "with # are comments. Text files end in .txt, .asc or .psz.",
    "A color is one word without spaces, commas or semicolons, for example R or B. Coordinates are " +
        "integers from -2^29 to 2^29.",
    "Open file... reads JSON, text and the files of the order type database: .b08, .b16 and .b32, also " +
        "as .pb08, .pb16 and .pb32. These hold unsigned little-endian numbers x1 y1 x2 y2 ... with 1, 2 " +
        "or 4 bytes each, and n comes from the file name, for example otypes05.b08 or points_n12.b08. " +
        "Import... reads pasted JSON or text.",
    "Save file... writes JSON or text, the text with the line holding n before every set. Export... shows " +
        "the same JSON or text, all sets, to copy. Export SVG... and Export Ipe... save a picture of the current set, drawn " +
        "with the Display settings.",
    "A file with several sets shows one set at a time: < and > in the toolbar or PageUp and PageDown step " +
        "through it, and Save file... writes all of them.",
)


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
