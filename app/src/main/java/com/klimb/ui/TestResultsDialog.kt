package com.klimb.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.klimb.domain.Loads
import com.klimb.domain.MaxTest
import com.klimb.domain.MaxTests
import com.klimb.domain.StrengthBaseline

/**
 * Résultats d'un jour de test. Un test à nombre unique prend la valeur ; une série au max prend la charge et les répétitions
 * et montre le 1RM estimé (Epley). Un test laissé vide est sauté : son max précédent reste.
 */
@Composable
fun TestResultsDialog(tests: List<MaxTest>, initial: StrengthBaseline?, bodyWeightKg: Double, onDismiss: () -> Unit, onSave: (Map<String, Double>) -> Unit) {
    val values = remember { mutableStateMapOf<MaxTest, Double>() }
    val reps = remember { mutableStateMapOf<MaxTest, Double>() }
    fun set(map: MutableMap<MaxTest, Double>, t: MaxTest, v: Double?) {
        if (v == null) map.remove(t) else map[t] = v
    }
    fun result(t: MaxTest): Double? {
        val v = values[t] ?: return null
        return when (t.input) {
            MaxTest.Input.BODYWEIGHT_RM -> reps[t]?.takeIf { it >= 1 }?.let { MaxTests.dipAdded1RM(v, it.toInt(), bodyWeightKg) }
            MaxTest.Input.WEIGHT_RM -> reps[t]?.takeIf { it >= 1 && v > 0 }?.let { MaxTests.press1RM(v, it.toInt()) }
            MaxTest.Input.REPS, MaxTest.Input.SECONDS -> v.takeIf { it > 0 }
            MaxTest.Input.ADDED_KG -> v
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Test results") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Fill in what you tested; leave the rest empty. Loads, reps and holds adapt from tomorrow.", style = MaterialTheme.typography.bodySmall)
                tests.forEach { t ->
                    val previous = initial?.max(t)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(t.label, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        when (t.input) {
                            MaxTest.Input.ADDED_KG -> OptionalNumberField("Added load (negative = assisted)", values[t], { set(values, t, it) }, "kg", allowNegative = true)

                            MaxTest.Input.REPS -> OptionalNumberField("Reps", values[t], { set(values, t, it) }, "reps")

                            MaxTest.Input.SECONDS -> OptionalNumberField("Hold", values[t], { set(values, t, it) }, "s")

                            MaxTest.Input.BODYWEIGHT_RM, MaxTest.Input.WEIGHT_RM -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OptionalNumberField(
                                    if (t.input == MaxTest.Input.BODYWEIGHT_RM) "Added load" else "Weight",
                                    values[t],
                                    { set(values, t, it) },
                                    "kg",
                                    Modifier.weight(1f),
                                    allowNegative = t.input == MaxTest.Input.BODYWEIGHT_RM,
                                )
                                OptionalNumberField("Reps", reps[t], { set(reps, t, it) }, "reps", Modifier.weight(1f))
                            }
                        }
                        val now = result(t)
                        Text(
                            buildString {
                                if (now != null && t.input in setOf(MaxTest.Input.BODYWEIGHT_RM, MaxTest.Input.WEIGHT_RM)) append("≈ 1RM ${maxText(t, now)} · ")
                                append(if (previous != null) "previous ${maxText(t, previous)}" else "not tested yet")
                            },
                            fontSize = 12.sp,
                            color = if (now != null && previous != null && now > previous) Leaf else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(tests.mapNotNull { t -> result(t)?.let { t.key to it } }.toMap()) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Champ numérique qui peut rester vide (test sauté). */
@Composable
private fun OptionalNumberField(
    label: String,
    value: Double?,
    onChange: (Double?) -> Unit,
    suffix: String,
    modifier: Modifier = Modifier,
    allowNegative: Boolean = false,
) {
    var text by remember { mutableStateOf(value?.let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() } ?: "") }
    OutlinedTextField(
        value = text,
        onValueChange = { v ->
            val clean = v.replace(',', '.').filter { it.isDigit() || it == '.' || (allowNegative && it == '-') }
            text = clean
            onChange(clean.toDoubleOrNull())
        },
        label = { Text(label) },
        suffix = { Text(suffix) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier.fillMaxWidth(),
    )
}

fun maxText(t: MaxTest, v: Double): String {
    val n = if (v % 1.0 == 0.0) v.toInt().toString() else "%.1f".format(v)
    return when (t.input) {
        MaxTest.Input.ADDED_KG, MaxTest.Input.BODYWEIGHT_RM -> (if (v >= 0) "+" else "") + "$n kg"
        MaxTest.Input.WEIGHT_RM -> "$n kg"
        MaxTest.Input.REPS -> if (v == 1.0) "1 rep" else "$n reps"
        MaxTest.Input.SECONDS -> "$n s"
    }
}
