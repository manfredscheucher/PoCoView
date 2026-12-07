package org.bytefred.pocoview.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp

/**
 * A notice in the bar above the canvas ([NoticeBar]): [turnOff] is its "Don't show again" (stores
 * the pref), [action] an optional button (label, what it does; it also closes the notice), [links]
 * appends "Feedback welcome · Source" (the welcome notice, as ksat-chess's).
 */
class Notice(val text: String, val turnOff: () -> Unit, val action: Pair<String, () -> Unit>? = null, val links: Boolean = false)

/**
 * A slim notice above the canvas (ksat-chess's and RotSysView's): the text, an optional action,
 * "Don't show again" and a drawn close cross. It blocks nothing: information gets no dialog. The
 * text is never cut off (no line limit); on a narrow screen the buttons go below it.
 */
@Composable
fun NoticeBar(notice: Notice, onClose: () -> Unit, onDontShowAgain: () -> Unit) {
    Surface(Modifier.fillMaxWidth().testTag("notice-bar"), color = MaterialTheme.colorScheme.tertiaryContainer) {
        BoxWithConstraints {
            val buttons = @Composable {
                notice.action?.let { (label, run) ->
                    TextButton(onClick = { onClose(); run() }, modifier = Modifier.testTag("notice-action")) { Text(label) }
                }
                TextButton(onClick = onDontShowAgain, modifier = Modifier.testTag("notice-dont-show")) { Text("Don't show again") }
                TextButton(onClick = onClose, modifier = Modifier.testTag("notice-close")) { CloseCross(MaterialTheme.colorScheme.primary) }
            }
            val text = noticeText(notice)
            val style = MaterialTheme.typography.bodyMedium
            if (maxWidth >= NARROW) {
                Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(text, Modifier.weight(1f).testTag("notice-text"), style = style)
                    buttons()
                }
            } else {
                // narrow: the whole text, the buttons below it on the right
                Column(Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp)) {
                    Text(text, Modifier.padding(end = 8.dp).testTag("notice-text"), style = style)
                    Row(Modifier.align(Alignment.End)) { buttons() }
                }
            }
        }
    }
}

/** Below this width the notice text gets the full width and the buttons go below it. */
private val NARROW = 600.dp

/** The text of [notice], with the links "Feedback" (mail) and "Source" (the repository) if it has them. */
@Composable
private fun noticeText(notice: Notice): AnnotatedString {
    if (!notice.links) return AnnotatedString(notice.text)
    val uri = LocalUriHandler.current
    val links = TextLinkStyles(SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline))
    return buildAnnotatedString {
        append(notice.text + " ")
        withLink(LinkAnnotation.Clickable("feedback", links) { openUriSafely(uri, feedbackMailto()) }) { append("Feedback") }
        append(" welcome · ")
        withLink(LinkAnnotation.Clickable("source", links) { openUriSafely(uri, CODE_URL) }) { append("Source") }
    }
}

/**
 * The progress of a running operation (minimize, beautify, search, repeat runs), in the bar slot
 * above the canvas, below a notice: the canvas stays visible. Non-modal: an edit stops the run
 * (with a note), Abort or Escape stops it too and keeps the result so far.
 */
@Composable
fun ProgressBar(state: AppState, label: String) {
    Surface(Modifier.fillMaxWidth().testTag("progress-bar"), color = MaterialTheme.colorScheme.secondaryContainer) {
        Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            LinearProgressIndicator(Modifier.width(48.dp))
            Text(
                listOfNotNull(label.removeSuffix("…") + if (state.loop) " (repeat)" else "", state.progress).joinToString(" · "),
                Modifier.weight(1f).padding(start = 12.dp).testTag("progress-text"),
                style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            TextButton(onClick = state::abortOperation, modifier = Modifier.testTag("progress-abort")) { Text("Abort") }
        }
    }
}

/** The notice at start (was the Welcome dialog). */
internal const val WELCOME_NOTICE = "Welcome to PoCoView: drag the points and watch the properties change."

/** The notice after a load of [count] sets. */
internal fun setsNotice(count: Int) = "$count point sets loaded: switch with < > at the top (PageUp / PageDown)."

/** The notice of "Add point here" in the exit edges view. */
internal const val EXIT_ADD_NOTICE = "Points cannot be added in the exit edges view (it shows no cells); turn it off in the View menu."
