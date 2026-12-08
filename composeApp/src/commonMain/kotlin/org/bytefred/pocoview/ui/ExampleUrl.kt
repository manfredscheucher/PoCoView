package org.bytefred.pocoview.ui

import org.bytefred.pocoview.core.EXAMPLES
import org.bytefred.pocoview.core.FAMILIES
import org.bytefred.pocoview.core.ProjectiveClassFile

/**
 * The example in the page address (web only, the same in all apps): `?example=<name>`, plus
 * `&number=<k>` (1-based [member]) for an example of several sets, null for a single set. A family
 * is `?example=<family id>&n=<n>`: its parameters in [params].
 */
data class ExampleUrl(val name: String, val member: Int? = null, val params: List<Pair<String, String>> = emptyList())

/** A requested example from the address: its [name], the raw `number` ([member], null if absent) and all parameters ([params]). */
data class ExampleUrlRequest(val name: String, val member: String?, val params: Map<String, String> = emptyMap())

/** The query part of the page address ("?a=b&c", or ""), read and replaced without a reload. */
interface PageAddress {
    var query: String
}

/** The browser's address bar on the web; elsewhere nothing (always ""). */
object PlatformPageAddress : PageAddress {
    override var query: String
        get() = pageQuery()
        set(value) = replacePageQuery(value)
}

/** The query part of the page address ("?..." or ""); "" outside the browser. */
expect fun pageQuery(): String

/** Replaces the query part of the page address (path and hash kept, no reload, no history entry); no-op outside the browser. */
expect fun replacePageQuery(query: String)

/** An example found by its link name: [members] sets (the range of `number`). */
class LinkedExample(val choice: ExampleChoice, val members: Int)

/** The parameter of a family link (its only input, as the Examples dialog calls it): `?example=horton&n=16`. */
const val FAMILY_PARAM = "n"

/** The link name of the projective classes of n points (also their file name): "projective-classes-n7". */
fun projectiveClassesLinkName(f: ProjectiveClassFile) = "projective-classes-n${f.n}"

/**
 * The example with link name [name]: a bundled single set (its "name"), an order type file (its file
 * name without extension, "otypes07"), the projective classes of n points, or a family (its id,
 * "horton"); null if there is none. These names never collide (ExampleLinkTest).
 */
fun findLinkedExample(name: String): LinkedExample? {
    EXAMPLES.examples.firstOrNull { it.name == name }?.let { return LinkedExample(ExampleChoice.Single(it), 1) }
    EXAMPLES.orderTypes.firstOrNull { it.file.substringBeforeLast('.') == name }?.let { return LinkedExample(ExampleChoice.OrderTypes(it), it.sets.size) }
    EXAMPLES.projectiveClasses.firstOrNull { projectiveClassesLinkName(it) == name }?.let {
        return LinkedExample(ExampleChoice.ProjectiveClasses(it), it.representatives.size)
    }
    return FAMILIES.firstOrNull { it.id == name }?.let { LinkedExample(ExampleChoice.Family(it), 1) }
}

/** All link names (bundled sets and families), for the collision test. */
fun exampleLinkNames(): List<String> =
    EXAMPLES.examples.map { it.name } + EXAMPLES.orderTypes.map { it.file.substringBeforeLast('.') } +
        EXAMPLES.projectiveClasses.map(::projectiveClassesLinkName) + FAMILIES.map { it.id }

private const val EXAMPLE_KEY = "example"
private const val MEMBER_KEY = "number"

/** The keys a link writes: replaced or removed together (a family's parameters too). */
private val LINK_KEYS = setOf(EXAMPLE_KEY, MEMBER_KEY, FAMILY_PARAM)

/** The example requested by [query] ("?example=...&number=..."), or null if it names none. */
fun parseExampleQuery(query: String): ExampleUrlRequest? {
    val params = queryParams(query)
    val name = params.firstOrNull { it.first == EXAMPLE_KEY }?.second?.takeIf { it.isNotEmpty() } ?: return null
    // the first value of each key, as URLSearchParams.get
    val all = params.reversed().toMap()
    return ExampleUrlRequest(name, all[MEMBER_KEY], all)
}

/**
 * [query] with its link parameters (`example`, `number`, a family's `n`) replaced by [link] (removed
 * if null); the other parameters stay as they are, in their order. Returns "" if nothing is left,
 * else "?...".
 */
fun withExampleQuery(query: String, link: ExampleUrl?): String {
    val kept = query.removePrefix("?").split('&').filter { it.isNotEmpty() && decode(it.substringBefore('=')) !in LINK_KEYS }
    val added = link?.let {
        listOf("$EXAMPLE_KEY=${encode(it.name)}") + it.params.map { (k, v) -> "${encode(k)}=${encode(v)}" } +
            listOfNotNull(it.member?.let { k -> "$MEMBER_KEY=$k" })
    }.orEmpty()
    val all = kept + added
    return if (all.isEmpty()) "" else all.joinToString("&", prefix = "?")
}

/** The decoded (key, value) pairs of [query], as URLSearchParams reads them. */
private fun queryParams(query: String): List<Pair<String, String>> =
    query.removePrefix("?").split('&').filter { it.isNotEmpty() }.map { decode(it.substringBefore('=')) to decode(it.substringAfter('=', "")) }

/** Percent-decoding of a query component ('+' is a space); a broken escape stays as it is. */
private fun decode(s: String): String {
    val bytes = ArrayList<Byte>()
    var i = 0
    while (i < s.length) {
        val c = s[i]
        val hex = if (c == '%' && i + 2 < s.length) s.substring(i + 1, i + 3).toIntOrNull(16) else null
        when {
            hex != null -> { bytes.add(hex.toByte()); i += 3 }
            c == '+' -> { bytes.add(' '.code.toByte()); i++ }
            else -> { bytes.addAll(c.toString().encodeToByteArray().toList()); i++ }
        }
    }
    return bytes.toByteArray().decodeToString()
}

/** Percent-encoding of a query component: letters, digits and "-._~" stay. */
private fun encode(s: String): String = buildString {
    for (b in s.encodeToByteArray()) {
        val c = (b.toInt() and 0xFF).toChar()
        if (c.isLetterOrDigit() && c.code < 128 || c in "-._~") append(c)
        else append('%').append((b.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0'))
    }
}
