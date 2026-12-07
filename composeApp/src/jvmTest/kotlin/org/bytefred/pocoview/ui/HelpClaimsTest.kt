package org.bytefred.pocoview.ui

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.bytefred.pocoview.core.ALL_PROPERTIES
import org.bytefred.pocoview.core.CROSSING_FAMILY_MAX_N
import org.bytefred.pocoview.core.LOAD_EXTENSIONS
import org.bytefred.pocoview.core.MonochromaticGeneralHoleProperty
import org.bytefred.pocoview.core.MonochromaticProperty
import org.bytefred.pocoview.core.PolygonProperty
import org.bytefred.pocoview.core.STRUCTURE_LIMIT
import org.bytefred.pocoview.core.TriangulationProperty
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The numbers the Help pages state, checked against the code (as ktoy's HelpClaimsTest). */
class HelpClaimsTest {
    private val general = helpText(HelpPage.GENERAL).joinToString(" ")
    private val properties = helpText(HelpPage.PROPERTIES).joinToString(" ")
    private val widgets = helpText(HelpPage.WIDGETS).joinToString(" ")
    private val formats = helpText(HelpPage.FORMATS).joinToString(" ")

    private fun assertSays(text: String, claim: String) = assertTrue(claim in text, "Help should say \"$claim\"")

    /** "k = 3 to 7" for a range of k, "k = 4, 5" for two values. */
    private fun kText(ks: List<Int>): String =
        if (ks.size == 2) "k = ${ks[0]}, ${ks[1]}" else "k = ${ks.first()} to ${ks.last()}"

    @Test
    fun limits() {
        assertSays(properties, "At most $STRUCTURE_LIMIT structures per property")
        assertSays(properties, "Up to $CROSSING_FAMILY_MAX_N points")
        assertSays(properties, "only up to ${TriangulationProperty().maxN} points")
        assertSays(widgets, "Up to $LAMBDA_MATRIX_MAX_N points it also shows the lambda matrix")
        assertSays(widgets, "The order type is computed up to $ORDER_TYPE_MAX_N points, the projective class up to $PROJECTIVE_CLASS_MAX_N.")
    }

    @Test
    fun kRanges() {
        val polygons = ALL_PROPERTIES.filterIsInstance<PolygonProperty>()
        val mono = ALL_PROPERTIES.filterIsInstance<MonochromaticProperty>()
        assertSays(properties, "k-holes: empty convex k-gons, no point inside, " + kText(polygons.filter { it.emptyOnly }.map { it.k }))
        assertSays(properties, "Convex k-gons: k points in convex position, " + kText(polygons.filter { !it.emptyOnly }.map { it.k }))
        assertSays(properties, "Convex k-holes, " + kText(mono.filter { it.holesOnly }.map { it.k }) + ",")
        assertSays(properties, "general k-holes, " + kText(ALL_PROPERTIES.filterIsInstance<MonochromaticGeneralHoleProperty>().map { it.k }) + ",")
        assertSays(properties, "k-island, " + kText(mono.filter { !it.holesOnly }.map { it.k }) + ",")
    }

    /** No institution/project branding in the Help text; Further reading names the links plainly (2026-12-07). */
    @Test
    fun noBranding() {
        for (page in HelpPage.entries) for (t in helpText(page)) {
            val visible = t.replace(Regex("https?://\\S+"), "")
            for (b in listOf("Graz", "EuroGIGA", "ComPoSe")) assertTrue(b !in visible, "${page.name}: $t")
        }
    }

    @BeforeTest
    fun clearPrefs() = clearInMemoryPrefs()

    @Test
    fun widgets() {
        assertSays(widgets, "keys 1 to ${Widget.entries.size}")
        val maxColumns = AppState(CoroutineScope(SupervisorJob() + Dispatchers.Default)).maxColumns
        assertSays(widgets, "By default at most $maxColumns are open")
        for (w in Widget.entries) assertTrue(helpText(HelpPage.WIDGETS).any { it.startsWith("${w.label}: ") }, "Widgets page explains ${w.label}")
    }

    @Test
    fun everyLoadableExtensionIsListed() {
        for (ext in LOAD_EXTENSIONS) assertSays(formats, ".$ext")
    }

    /**
     * Help, Welcome and About: ASCII only, plus "…" (menu entries that open a dialog), "−" (the menus
     * use both, and the web font has them) and accented letters (names such as Füredi, 2026-12-07). Parentheses are fine where justified (Manfred, 2026-11-30).
     */
    @Test
    fun plainText() {
        val texts = HelpPage.entries.associate { it.title to helpText(it).joinToString(" ") } +
            mapOf(
                "Welcome" to WELCOME_TEXT, "About" to ABOUT, "Snap info" to REFINE_GRID_INFO,
                "Exit edges info" to EXIT_EDGES_INFO, "Exit edges notice" to EXIT_ADD_NOTICE, "Welcome notice" to WELCOME_NOTICE, "Sets notice" to setsNotice(2),
            )
        for ((name, text) in texts) {
            assertEquals("", text.filter { it.code !in 32..126 && it != '…' && it != '−' && !it.isLetter() }, "non-ASCII characters in $name")
            assertTrue("...." !in text, "four dots in $name")
        }
    }
}
