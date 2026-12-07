package org.bytefred.pocoview.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

/** Inner padding left and right of the number in a number field. */
private val FIELD_PADDING = 6.dp

/** Height of the field and of its −/+ buttons (Material's OutlinedTextField is 56 dp). */
private val FIELD_HEIGHT = 40.dp

/** The range of an optimizer parameter that has no range of its own. */
val PARAM_RANGE = 0..999_999

/**
 * A compact integer input (ktoy's StepsPerSecInput + NumberField): "label:", "−", a low field with a
 * 1 dp gray border as high as the buttons and as wide as the longest value in [range], "+".
 * The field keeps what the user types (a local buffer, so a half-typed or cleared value is not
 * overwritten); only values in [range] reach [onValue]. A leading minus can be typed if [range]
 * has negative values (bounddiam: -1). The border turns red while the text is not
 * a number in [range]. The buttons change the value by 1,
 * clamped to [range]. [onValid] gets whether the text is a valid value after every edit (a dialog
 * can then turn its action off).
 *
 * Test tags: "number-<label>" on the field, "number-<label>-minus"/"-plus" on the buttons.
 */
@Composable
fun NumberField(
    state: AppState, label: String, value: Int, range: IntRange, onValue: (Int) -> Unit,
    modifier: Modifier = Modifier, onValid: (Boolean) -> Unit = {},
) {
    var text by remember { mutableStateOf(value.toString()) }
    // a −/+ click or a change from outside: show the new value (typing does not fight itself)
    LaunchedEffect(value) { if (text.toIntOrNull() != value) text = value.toString() }
    val digits = maxOf(range.first.toString().length, range.last.toString().length)
    val parsed = text.toIntOrNull()
    val valid = parsed != null && parsed in range
    fun edit(v: String) {
        text = v.filterIndexed { i, c -> c.isDigit() || (c == '-' && i == 0 && range.first < 0) }.take(digits)
        val n = text.toIntOrNull()
        val ok = n != null && n in range
        if (ok) onValue(n!!)
        onValid(ok)
    }
    fun step(by: Int) {
        val v = ((parsed ?: value).toLong() + by).coerceIn(range.first.toLong(), range.last.toLong()).toInt()
        text = v.toString()
        onValue(v)
        onValid(true)
    }
    val current = parsed ?: value
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("$label:", Modifier.padding(end = 2.dp), style = MaterialTheme.typography.bodyMedium)
        StepButton("−", current > range.first, "number-$label-minus") { step(-1) }
        NumberBox(state, text, ::edit, digits, KeyboardType.Number, invalid = !valid, tag = "number-$label")
        StepButton("+", current < range.last, "number-$label-plus") { step(1) }
    }
}

/**
 * A compact decimal input: [NumberField] for a Double, "label:", "−", the low bordered field, "+".
 * The buttons change the value by [step], rounded to the decimals of [step] (no 0.30000000000000004)
 * and clamped to [range]; the field is as wide as the longest value of [range] with these decimals.
 * Only parseable numbers in [range] reach [onValue]; the border is red otherwise.
 */
@Composable
fun DecimalField(
    state: AppState, label: String, value: Double, step: Double, range: ClosedFloatingPointRange<Double>, onValue: (Double) -> Unit,
    modifier: Modifier = Modifier,
) {
    var text by remember { mutableStateOf(value.toString()) }
    LaunchedEffect(value) { if (text.toDoubleOrNull() != value) text = value.toString() }
    val decimals = decimalsOf(step)
    val chars = maxOf(range.start, range.endInclusive).toLong().toString().length + 1 + decimals
    val parsed = text.toDoubleOrNull()
    val valid = parsed != null && parsed in range
    fun step(by: Double) {
        val v = roundTo((parsed ?: value) + by, decimals).coerceIn(range)
        text = v.toString()
        onValue(v)
    }
    val current = parsed ?: value
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        Text("$label:", Modifier.padding(end = 2.dp), style = MaterialTheme.typography.bodyMedium)
        StepButton("−", current > range.start, "number-$label-minus") { step(-step) }
        NumberBox(
            state, text,
            { v ->
                // more decimals than the step may be typed (the field scrolls)
                text = v.filter { it.isDigit() || it == '.' }.take(DECIMAL_MAX_CHARS)
                text.toDoubleOrNull()?.takeIf { it in range }?.let(onValue)
            },
            chars, KeyboardType.Decimal, invalid = !valid, tag = "number-$label",
        )
        StepButton("+", current < range.endInclusive, "number-$label-plus") { step(step) }
    }
}

/** At most this many characters can be typed into a [DecimalField]. */
private const val DECIMAL_MAX_CHARS = 12

/** The number of decimals of [step] (0.05: 2). */
private fun decimalsOf(step: Double): Int {
    var d = 0
    while (d < 9 && abs(step * 10.0.pow(d) - (step * 10.0.pow(d)).roundToLong()) > 1e-9) d++
    return d
}

private fun roundTo(v: Double, decimals: Int): Double {
    val f = 10.0.pow(decimals)
    return (v * f).roundToLong() / f
}

/** A "−"/"+" button of a [NumberField], as high as the field. */
@Composable
private fun StepButton(label: String, enabled: Boolean, tag: String, onClick: () -> Unit) = OutlinedButton(
    onClick = onClick,
    enabled = enabled,
    contentPadding = PaddingValues(0.dp),
    modifier = Modifier.size(FIELD_HEIGHT).testTag(tag),
) { Text(label) }

/** The low bordered field (ktoy's NumberField): [chars] digits wide, red border when [invalid]. */
@Composable
private fun NumberBox(
    state: AppState, text: String, onText: (String) -> Unit, chars: Int, keyboard: KeyboardType,
    invalid: Boolean, tag: String,
) {
    val measurer = rememberTextMeasurer()
    val style = MonoStyle
    val textPx = remember(chars, style) { measurer.measure("0".repeat(chars), style).size.width }
    // + 2 dp for the cursor after the last digit
    val width = with(LocalDensity.current) { textPx.toDp() } + FIELD_PADDING * 2 + 2.dp
    BasicTextField(
        value = text,
        onValueChange = onText,
        singleLine = true,
        textStyle = style,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        modifier = Modifier.width(width).height(FIELD_HEIGHT).testTag(tag)
            .textFocus(state),
        // the text centered vertically instead of fixed padding, so a larger font scale does not clip it
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxSize()
                    .border(1.dp, if (invalid) MaterialTheme.colorScheme.error else Color(0xFF888888), RoundedCornerShape(4.dp))
                    .padding(horizontal = FIELD_PADDING),
                contentAlignment = Alignment.CenterStart,
            ) { inner() }
        },
    )
}
