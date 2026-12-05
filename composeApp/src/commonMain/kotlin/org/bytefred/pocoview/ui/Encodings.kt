package org.bytefred.pocoview.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bytefred.pocoview.core.Encoding
import org.bytefred.pocoview.core.encode

/** The projective class encoding is computed up to this many points (1.3 s at 100 points on the JVM). */
const val PROJECTIVE_CLASS_MAX_N = 100

/** The order type encoding (lex-min form and its chirotope, O(n^3) memory) is computed up to this many points. */
const val ORDER_TYPE_MAX_N = 300

/** The encoding box shows at most this many characters; Copy copies all. */
private const val ENCODING_SHOWN_CHARS = 3000

/** Short (i) text of the encodings. */
internal const val ENCODINGS_INFO = "Each is a string with one + or - per triple of points (i < j < k: left or right turn). " +
    "Chirotope: as labeled. Order type: the same for every labeling and mirror image (pyotlib2's lex-min form). " +
    "Projective class: the same for all order types reached by Move to infinity (the smallest order type of the class)."

/** Why [encoding] cannot be shown for [state]'s points, or null. */
internal fun encodingBlocked(state: AppState, encoding: Encoding): String? = when {
    state.points.size < 3 -> "needs 3 points"
    state.collinear.isNotEmpty() -> "needs general position"
    encoding == Encoding.PROJECTIVE_CLASS && state.points.size > PROJECTIVE_CLASS_MAX_N -> "up to $PROJECTIVE_CLASS_MAX_N points"
    encoding == Encoding.ORDER_TYPE && state.points.size > ORDER_TYPE_MAX_N -> "up to $ORDER_TYPE_MAX_N points"
    else -> null
}

/** What the encoding box shows: computing, a reason, or the string. */
private sealed interface EncodingText {
    data object Computing : EncodingText
    data class Blocked(val reason: String) : EncodingText
    data class Done(val text: String) : EncodingText
}

/**
 * The Encodings part of the Data widget: collapsed by default ("Show"), then a 3-way choice
 * (Chirotope, Order type, Projective class), the chosen string (selectable, Copy) and an (i).
 * Computed only while shown, for the chosen encoding, off the UI thread; an order type change
 * cancels a running computation.
 */
@Composable
internal fun EncodingsSection(state: AppState) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Encodings", style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.width(6.dp))
        InfoIcon(state.encodingsInfo, { state.encodingsInfo = !state.encodingsInfo }, "info-encodings")
        Spacer(Modifier.weight(1f))
        TextButton(onClick = { state.showEncodings = !state.showEncodings }, modifier = Modifier.testTag("encodings-toggle")) {
            Text(if (state.showEncodings) "Hide" else "Show", style = MaterialTheme.typography.labelMedium)
        }
    }
    if (state.encodingsInfo) InfoText(ENCODINGS_INFO)
    if (!state.showEncodings) return
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (e in Encoding.entries) FilterChip(
            selected = state.encoding == e,
            onClick = { state.encoding = e },
            // the order type and the projective class have a size limit
            enabled = when (e) {
                Encoding.CHIROTOPE -> true
                Encoding.ORDER_TYPE -> state.points.size <= ORDER_TYPE_MAX_N
                Encoding.PROJECTIVE_CLASS -> state.points.size <= PROJECTIVE_CLASS_MAX_N
            },
            label = { Text(e.label, style = MaterialTheme.typography.labelMedium) },
            modifier = Modifier.testTag("encoding-${e.name}"),
        )
    }
    val encoding = state.encoding
    // keyed on the labeled order type: the encodings depend on nothing else
    val shown by produceState<EncodingText>(EncodingText.Computing, state.orderTypeHash, encoding) {
        val blocked = encodingBlocked(state, encoding)
        if (blocked != null) { value = EncodingText.Blocked(blocked); return@produceState }
        value = EncodingText.Computing
        val p = state.points
        value = try {
            EncodingText.Done(withContext(Dispatchers.Default) { encode(p, encoding) })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            EncodingText.Blocked(e.message ?: e.toString())
        }
    }
    val clipboard = LocalClipboardManager.current
    Column(Modifier.fillMaxWidth().testTag("encoding-text")) {
        when (val t = shown) {
            EncodingText.Computing -> Text("computing…", style = MaterialTheme.typography.bodySmall)
            is EncodingText.Blocked -> Text("${encoding.label}: ${t.reason}", style = MaterialTheme.typography.bodySmall)
            is EncodingText.Done -> {
                val s = t.text
                SelectionContainer(Modifier.heightIn(max = 160.dp).verticalScroll(rememberScrollState())) {
                    Text(
                        if (s.length <= ENCODING_SHOWN_CHARS) s else s.take(ENCODING_SHOWN_CHARS) + "…",
                        style = MonoStyle.copy(fontSize = 11.sp),
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${s.length} characters", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(end = 8.dp))
                    TextButton(onClick = { clipboard.setText(AnnotatedString(s)); state.showInfo("Copied") }) { Text("Copy") }
                }
            }
        }
    }
}
