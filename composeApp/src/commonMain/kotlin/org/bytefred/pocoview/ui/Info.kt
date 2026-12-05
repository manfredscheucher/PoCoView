package org.bytefred.pocoview.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

/**
 * The info element (the same in all of Manfred's apps): a small circled "i" next to an item. A
 * click opens or closes the expert text ([InfoText]) inline below the item, never a dialog. The
 * compact text stays in front, the background goes behind it.
 */
@Composable
fun InfoIcon(open: Boolean, onToggle: () -> Unit, tag: String = "info") {
    Box(
        Modifier.size(20.dp)
            .border(1.dp, if (open) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, CircleShape)
            .clickable(onClick = onToggle)
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) { Text("i", style = MaterialTheme.typography.labelMedium) }
}

/** The text of an open [InfoIcon] or [MoreInfo], below its item; [extra] e.g. source links. */
@Composable
fun InfoText(text: String?, modifier: Modifier = Modifier, extra: @Composable () -> Unit = {}) {
    Column(modifier.padding(vertical = 2.dp).testTag("info-text")) {
        text?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        extra()
    }
}

/** The text-button form of the info element, where there is room ("More info" / "Less info"). */
@Composable
fun MoreInfo(open: Boolean, onToggle: () -> Unit, tag: String = "more-info") {
    TextButton(onClick = onToggle, modifier = Modifier.testTag(tag)) {
        Text(if (open) "Less info" else "More info", style = MaterialTheme.typography.labelMedium)
    }
}
