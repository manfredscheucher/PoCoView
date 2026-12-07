package org.bytefred.pocoview.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The info element (the same in all of Manfred's apps): a small circled "i" next to an item. A
 * click opens or closes the expert text ([InfoText]) inline below the item, never a dialog. The
 * compact text stays in front, the background goes behind it.
 */
@Composable
fun InfoIcon(open: Boolean, onToggle: () -> Unit, tag: String = "info") {
    val color = MaterialTheme.colorScheme.primary
    // RotSysView's look (18 dp circle in primary, filled while open) with ArrView's 32 dp target (fingers)
    Box(
        Modifier.size(INFO_TARGET).clip(CircleShape).clickable(role = Role.Button, onClick = onToggle)
            .semantics { contentDescription = if (open) "Less info" else "More info" }
            .testTag(tag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(18.dp).border(1.5.dp, color, CircleShape).then(if (open) Modifier.background(color, CircleShape) else Modifier),
            contentAlignment = Alignment.Center,
        ) {
            Text("i", color = if (open) MaterialTheme.colorScheme.onPrimary else color, fontSize = 11.sp, fontWeight = FontWeight.Bold, lineHeight = 11.sp)
        }
    }
}

/** The touch target of an [InfoIcon]. */
internal val INFO_TARGET = 32.dp

/**
 * The text of an open [InfoIcon] or [MoreInfo], below its item, in RotSysView's surfaceVariant box;
 * [extra] e.g. source links.
 */
@Composable
fun InfoText(text: String?, modifier: Modifier = Modifier, extra: @Composable () -> Unit = {}) {
    Column(
        modifier.fillMaxWidth().padding(vertical = 2.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp))
            // a thin border: the box stands out on white panels and on the light gray dialogs alike
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp).testTag("info-text"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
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
