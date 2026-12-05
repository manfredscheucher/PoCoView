package org.bytefred.pocoview.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/**
 * A notice in the bar above the canvas ([NoticeBar]): [turnOff] is its "Don't show again" (stores
 * the pref), [action] an optional button (label, what it does; it also closes the notice).
 */
class Notice(val text: String, val turnOff: () -> Unit, val action: Pair<String, () -> Unit>? = null)

/**
 * A slim notice above the canvas (as ArrView's): one short line, an optional action, "Don't show
 * again" and a close button (a drawn cross: the web font has no cross glyph). It blocks nothing:
 * information gets no dialog.
 */
@Composable
fun NoticeBar(notice: Notice, onClose: () -> Unit, onDontShowAgain: () -> Unit) {
    Surface(Modifier.fillMaxWidth().testTag("notice-bar"), color = MaterialTheme.colorScheme.tertiaryContainer) {
        Row(Modifier.padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                notice.text, Modifier.weight(1f).testTag("notice-text"),
                style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            notice.action?.let { (label, run) ->
                TextButton(onClick = { onClose(); run() }, modifier = Modifier.testTag("notice-action")) { Text(label) }
            }
            TextButton(onClick = onDontShowAgain, modifier = Modifier.testTag("notice-dont-show")) { Text("Don't show again") }
            IconButton(onClick = onClose, modifier = Modifier.testTag("notice-close")) { CloseIcon() }
        }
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

/** A drawn cross, 12 dp, in the content color. */
@Composable
private fun CloseIcon() {
    val color = LocalContentColor.current
    Canvas(Modifier.size(12.dp)) {
        val w = 1.5.dp.toPx()
        drawLine(color, Offset.Zero, Offset(size.width, size.height), w, StrokeCap.Round)
        drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), w, StrokeCap.Round)
    }
}

/** The notice at start (was the Welcome dialog). */
internal const val WELCOME_NOTICE = "Welcome to PoCoView: drag the points and watch the properties change."

/** The notice after a load of [count] sets. */
internal fun setsNotice(count: Int) = "$count point sets loaded: switch with < > at the top (PageUp / PageDown)."

/** The notice of "Add point here" in the exit edges view. */
internal const val EXIT_ADD_NOTICE = "Points cannot be added in the exit edges view (it shows no cells); turn it off in the View menu."
