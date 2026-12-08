package org.bytefred.pocoview.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.bytefred.pocoview.core.EXAMPLES
import org.bytefred.pocoview.core.Example
import org.bytefred.pocoview.core.ExampleGroup
import org.bytefred.pocoview.core.ExampleLink
import org.bytefred.pocoview.core.ExampleSupergroup
import org.bytefred.pocoview.core.FAMILIES
import org.bytefred.pocoview.core.OrderTypeFile
import org.bytefred.pocoview.core.PointSetFamily
import org.bytefred.pocoview.core.ProjectiveClassFile

/** What is selected in the Examples dialog: a family (generated with n) or a bundled set. */
sealed interface ExampleChoice {
    data class Family(val family: PointSetFamily) : ExampleChoice
    data class Single(val example: Example) : ExampleChoice
    data class OrderTypes(val file: OrderTypeFile) : ExampleChoice
    data class ProjectiveClasses(val file: ProjectiveClassFile) : ExampleChoice
}

/**
 * What the Examples dialog remembers between openings ([AppState.examples]): the expanded nodes
 * (everything starts collapsed), the selection, the n per family, the open info elements and the
 * scroll position. Reopening shows the tree exactly as it was left.
 */
class ExamplesState {
    val expanded = mutableStateListOf<String>()
    var selected by mutableStateOf<ExampleChoice?>(null)
    val familyN = mutableStateMapOf<String, Int>()
    /** The chosen order type (1-based) per n. */
    val orderType = mutableStateMapOf<Int, Int>()
    /** The chosen projective class (1-based) per n. */
    val projectiveClass = mutableStateMapOf<Int, Int>()
    /** The leaves whose info is open. */
    val info = mutableStateListOf<String>()
    val scroll = ScrollState(0)

    /** Opens or closes a tree node; closing the node that holds the selection clears it (Load is off then). */
    fun toggle(key: String) {
        if (key !in expanded) expanded.add(key)
        else {
            expanded.remove(key)
            if (selected?.let { key in treeKeys(it) } == true) selected = null
        }
    }

    fun toggleInfo(key: String) {
        if (key in info) info.remove(key) else info.add(key)
    }
}

/** The tree keys of a supergroup and of a group in it. */
internal fun supergroupKey(sg: ExampleSupergroup) = "SG/" + sg.id
internal fun groupKey(sg: ExampleSupergroup, g: ExampleGroup) = "G/" + sg.id + "/" + g.id
internal const val FAMILIES_KEY = "Families"

/** A supergroup with one group shows that group directly (no node that only holds one more node). */
private val ExampleSupergroup.flat get() = groups.size == 1

/** The keys of the tree nodes that hold [choice]: collapsing one of them hides it. */
private fun treeKeys(choice: ExampleChoice): List<String> = when (choice) {
    is ExampleChoice.Family -> listOf(FAMILIES_KEY)
    else -> EXAMPLES.supergroups.flatMap { sg ->
        sg.groups.filter { g ->
            (choice is ExampleChoice.Single && choice.example in g.examples) ||
                (choice is ExampleChoice.OrderTypes && choice.file in g.orderTypes) ||
                (choice is ExampleChoice.ProjectiveClasses && choice.file in g.projectiveClasses)
        }.flatMap { g -> listOfNotNull(supergroupKey(sg).takeIf { !sg.flat }, groupKey(sg, g)) }
    }
}

/** Indentation per tree level. */
private val INDENT = 16.dp

/**
 * The generated families (first: the most basic sets) and the bundled sets ([EXAMPLES]: Database
 * with Order Types and Projective Classes, then groups by what the sets are; a supergroup with one
 * group would be flattened), all collapsible, names only. A leaf is a radio button with its short
 * description; its sources and background are behind its info element. The selected family shows
 * its n, the selected order type file the number of the order type. Nothing is computed before
 * Load, which replaces the current set (after "Save changes?", [AppState.leave]). The feedback box
 * is last: what there is comes first.
 */
@Composable
internal fun ExamplesDialog(state: AppState, close: () -> Unit) {
    val ex = state.examples
    val open = ex.expanded
    var selected by ex::selected
    // Load is off while the typed n or order type number is not valid
    var numberOk by remember { mutableStateOf(true) }
    // the notice is about the link that opened the dialog only
    DisposableEffect(Unit) { onDispose { state.examplesNotice = null } }
    fun select(choice: ExampleChoice) {
        if (selected != choice) numberOk = true
        selected = choice
    }
    fun load() {
        val choice = selected ?: return
        // a family's n, else the number of the chosen order type or class
        val k = when (choice) {
            is ExampleChoice.Family -> ex.familyN[choice.family.id] ?: DEFAULT_FAMILY_N
            is ExampleChoice.Single -> 1
            is ExampleChoice.OrderTypes -> ex.orderType[choice.file.n] ?: 1
            is ExampleChoice.ProjectiveClasses -> ex.projectiveClass[choice.file.n] ?: 1
        }
        state.leave { state.openExample(choice, k); close() }
    }
    BigDialog(
        "Examples",
        onDismiss = close,
        buttons = {
            TextButton(onClick = close) { Text("Cancel") }
            TextButton(onClick = ::load, enabled = selected != null && numberOk) { Text("Load") }
        },
    ) {
        // "Example not found" of a link: here, the status line is behind the dialog
        state.examplesNotice?.let { ExamplesNotice(it) }
        ScrollColumn(Modifier.fillMaxSize(), ex.scroll) {
            // the families first: the most basic sets ("Convex position")
            TreeHeader(FAMILIES_KEY, FAMILIES_KEY in open, depth = 0) { ex.toggle(FAMILIES_KEY) }
            HorizontalDivider()
            if (FAMILIES_KEY in open) for (f in FAMILIES) {
                val choice = ExampleChoice.Family(f)
                val infoKey = "F/" + f.id
                // what it is behind the (i), not as a line in front (as in the other apps)
                TreeLeaf(f.name, null, 1, selected == choice, infoKey in ex.info, { ex.toggleInfo(infoKey) }) { select(choice) }
                if (infoKey in ex.info) {
                    LeafInfo(1, listOfNotNull(f.description, f.details).joinToString("\n"), f.references.map { ExampleLink(it.text, it.url ?: "", null) })
                }
                if (selected == choice) Row(Modifier.padding(start = INDENT + LEAF_TEXT_START, bottom = 8.dp)) {
                    NumberField(state, "n", ex.familyN[f.id] ?: DEFAULT_FAMILY_N, 1..f.maxN, { ex.familyN[f.id] = it }, onValid = { numberOk = it })
                }
            }
            for (sg in EXAMPLES.supergroups) {
                val level = if (sg.flat) 0 else 1
                if (!sg.flat) {
                    val sgKey = supergroupKey(sg)
                    TreeHeader(sg.title, sgKey in open, depth = 0, sg.checkNeeded) { ex.toggle(sgKey) }
                    HorizontalDivider()
                    if (sgKey !in open) continue
                }
                for (g in sg.groups) {
                    val key = groupKey(sg, g)
                    // a group-level (i) where the explanation holds for every entry (ArrView's), so the leaves do not repeat it
                    val groupInfo = PROJECTIVE_CLASSES_INFO.takeIf { g.projectiveClasses.isNotEmpty() }
                    val groupInfoKey = "G/$key"
                    TreeHeader(g.title, key in open, depth = level, g.checkNeeded, groupInfo, groupInfoKey in ex.info, { ex.toggleInfo(groupInfoKey) }) {
                        ex.toggle(key)
                    }
                    HorizontalDivider(Modifier.padding(start = INDENT * level))
                    if (key !in open) continue
                    for (e in g.examples.sortedBy { it.points.size }) {
                        val choice = ExampleChoice.Single(e)
                        val infoKey = "E/" + e.name
                        TreeLeaf(e.name, e.description, level + 1, selected == choice, infoKey in ex.info, { ex.toggleInfo(infoKey) }, tags(e, g), e.checkNeeded) { select(choice) }
                        if (infoKey in ex.info) LeafInfo(level + 1, listOfNotNull(e.note, e.reference).joinToString("\n").ifEmpty { null }, e.links)
                    }
                    for (f in g.orderTypes) {
                        val choice = ExampleChoice.OrderTypes(f)
                        val infoKey = "O/" + f.file
                        TreeLeaf("n = ${f.n} (${f.sets.size})", null, level + 1, selected == choice, infoKey in ex.info, { ex.toggleInfo(infoKey) }) { select(choice) }
                        if (infoKey in ex.info) LeafInfo(level + 1, null, listOf(ORDER_TYPES_SOURCE) + f.links)
                        if (selected == choice) SetChooser(state, "order type", f.sets.size, level + 1, ex.orderType[f.n] ?: 1, { numberOk = it }) {
                            ex.orderType[f.n] = it
                        }
                    }
                    for (f in g.projectiveClasses) {
                        val choice = ExampleChoice.ProjectiveClasses(f)
                        val infoKey = "P/" + f.n
                        val count = f.representatives.size
                        TreeLeaf("n = ${f.n} ($count)", null, level + 1, selected == choice, infoKey in ex.info, { ex.toggleInfo(infoKey) }) { select(choice) }
                        if (infoKey in ex.info) LeafInfo(level + 1, null, listOf(ORDER_TYPES_SOURCE) + f.links)
                        if (selected == choice) SetChooser(state, "class", count, level + 1, ex.projectiveClass[f.n] ?: 1, { numberOk = it }) {
                            ex.projectiveClass[f.n] = it
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            FeedbackBox("Know a set that belongs here, or have general feedback?")
        }
    }
}

/** The n a family starts with (dialog and links). */
internal const val DEFAULT_FAMILY_N = 16

/** Where a leaf's text starts, relative to its depth's indentation (after the radio button). */
private val LEAF_TEXT_START = 56.dp

/**
 * A clickable, expand/collapse tree node with a drawn arrow (no glyph: the web font lacks them);
 * the top level ([depth] 0) has the larger titleLarge font; [checkNeeded] adds the [CheckNeeded] tag, and
 * [info] an (i) after the title whose text opens inline below the header.
 */
@Composable
private fun TreeHeader(
    label: String, open: Boolean, depth: Int, checkNeeded: Boolean = false,
    info: String? = null, infoOpen: Boolean = false, onInfo: () -> Unit = {}, onToggle: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .clickable { onToggle() }
            .padding(start = INDENT * depth)
            // the 32 dp target of the (i) is 8 dp higher than the title line: same row height either way
            .padding(vertical = if (info != null) 8.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TreeArrow(open)
        // gives way and stays as wide as its text, so the tag and the (i) stay right after it
        TightText(
            label,
            Modifier.weight(1f, fill = false).padding(start = 8.dp),
            style = if (depth == 0) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
        )
        if (checkNeeded) CheckNeeded()
        if (info != null) InfoIcon(infoOpen, onInfo, "info-$label")
    }
    if (info != null && infoOpen) InfoText(info, Modifier.padding(start = INDENT * depth + 20.dp, end = 8.dp, bottom = 4.dp))
}

/** A triangle pointing right (collapsed) or down (expanded), as ArrView's and RotSysView's. */
@Composable
private fun TreeArrow(open: Boolean) {
    val color = MaterialTheme.colorScheme.onSurface
    Canvas(Modifier.size(12.dp)) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            if (open) {
                moveTo(0.05f * w, 0.25f * h)
                lineTo(0.95f * w, 0.25f * h)
                lineTo(0.5f * w, 0.85f * h)
            } else {
                moveTo(0.25f * w, 0.05f * h)
                lineTo(0.85f * w, 0.5f * h)
                lineTo(0.25f * w, 0.95f * h)
            }
            close()
        }
        drawPath(path, color)
    }
}

/**
 * A leaf: a radio button (a click selects it), the name with its small [tags], its one-line [summary]
 * below, and the info element right after them; [checkNeeded] adds the [CheckNeeded] tag after the name.
 */
@Composable
private fun TreeLeaf(
    name: String, summary: String?, depth: Int, selected: Boolean, infoOpen: Boolean, onInfo: () -> Unit,
    tags: List<String> = emptyList(), checkNeeded: Boolean = false, onSelect: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .selectable(selected = selected, onClick = onSelect, role = Role.RadioButton)
            .padding(start = INDENT * depth, end = 8.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            // the tags and the (i) right after the name (as in the other apps); name and tags share a
            // narrow row without squeezing each other, a wrapped name stays as wide as its text
            Row(verticalAlignment = Alignment.CenterVertically) {
                NameAndTags(Modifier.weight(1f, fill = false), { TightText(name, style = MaterialTheme.typography.bodyLarge) }) {
                    if (tags.isNotEmpty()) Text(
                        tags.joinToString(" · "),
                        Modifier.padding(start = 12.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (checkNeeded) CheckNeeded()
                InfoIcon(infoOpen, onInfo, "info-$name")
            }
            summary?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

/** The open info of a leaf at [depth]: [text], then its sources (one per line, each URL once). */
@Composable
private fun LeafInfo(depth: Int, text: String?, links: List<ExampleLink>) {
    InfoText(text, Modifier.padding(start = INDENT * depth + LEAF_TEXT_START, end = 8.dp, bottom = 4.dp)) {
        for (l in links.distinctBy { it.title + it.url }) {
            if (l.url.isEmpty()) Text(l.title, style = MaterialTheme.typography.labelSmall)
            else LinkText(l.title, l.url, MaterialTheme.typography.labelSmall)
        }
    }
}

/**
 * The (i) of the Projective Classes group. The classes are precomputed; Load relabels each representative
 * to its lex-min form, so the labels differ from the order type files.
 */
internal const val PROJECTIVE_CLASSES_INFO =
    "Projective classes: order types that turn into each other by moving convex hull points to infinity. " +
        "Each class is shown by its smallest order type (pyotlib2's lex-min), with the points labeled as in " +
        "that canonical form."

/** The source of the order type files, only behind the (i) of their leaves (never a label). */
internal val ORDER_TYPES_SOURCE = ExampleLink("Source: order type database, TU Graz", ORDER_TYPE_DATABASE_URL, null)

/** The tags of a single set: its size, and its colors unless the group is about them ("Bicolored sets"). */
internal fun tags(e: Example, g: ExampleGroup): List<String> {
    val colors = e.points.mapNotNull { it.color }.distinct().size
    return listOfNotNull("n = ${e.points.size}", "$colors colors".takeIf { colors > 1 && g.id != "bicolored" })
}

/** Which set of the selected file to load: "order type: − [17] + of 135", "class: − [3] + of 11". */
@Composable
private fun SetChooser(
    state: AppState, label: String, count: Int, depth: Int, index: Int, onValid: (Boolean) -> Unit, onIndex: (Int) -> Unit,
) {
    Row(Modifier.padding(start = INDENT * depth + LEAF_TEXT_START, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        NumberField(state, label, index, 1..count, onIndex, onValid = onValid)
        Text(" of $count", style = MaterialTheme.typography.bodyMedium)
    }
}

/** A notice line at the top of the Examples dialog ("Example not found: <name>"). */
@Composable
private fun ExamplesNotice(text: String) =
    Text(text, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp).testTag("examples-notice"))
