package org.bytefred.pocoview.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/*
 * Small icons drawn on a Canvas (as ksat-chess's and RotSysView's): the web font lacks symbol
 * glyphs such as "✓" and "✕" (a box, and a font download attempt), so icons are geometry.
 */

/** A drawn x, 12 dp (RotSysView's close cross): the notice bar and the widget headers. */
@Composable
fun CloseCross(color: Color) {
    Canvas(Modifier.size(12.dp).semantics { contentDescription = "Close" }) {
        val w = 1.6.dp.toPx()
        drawLine(color, Offset(0f, 0f), Offset(size.width, size.height), w, StrokeCap.Round)
        drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), w, StrokeCap.Round)
    }
}

/** A tick (ksat-chess's), the check mark of a menu toggle. */
@Composable
fun CheckGlyph(color: Color, size: Dp = 12.dp) {
    Canvas(Modifier.size(size).semantics { contentDescription = "Checked" }) {
        val w = this.size.width
        val path = Path().apply { moveTo(w * 0.15f, w * 0.55f); lineTo(w * 0.42f, w * 0.8f); lineTo(w * 0.85f, w * 0.25f) }
        drawPath(path, color, style = Stroke(w * 0.16f, cap = StrokeCap.Round))
    }
}
