package com.klimb.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.klimb.data.Discipline
import com.klimb.data.Equipment
import com.klimb.data.GymLevel
import com.klimb.data.UserProfile
import com.klimb.data.WeakPoint
import com.klimb.domain.Grades
import com.klimb.domain.GymScale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Les niveaux de la salle, du plus facile au plus dur : toucher pour renommer, changer la couleur ou la cotation de départ. */
@Composable
fun GymScaleEditor(levels: List<GymLevel>, onChange: (List<GymLevel>) -> Unit) {
    var editing by remember { mutableStateOf<Int?>(null) }
    fun sorted(list: List<GymLevel>) = list.sortedBy { Grades.FONT.indexOf(it.fromFont) }
    GroupedCard {
        levels.forEachIndexed { i, l ->
            if (i > 0) HorizontalDivider(color = Hairline)
            Row(
                Modifier.fillMaxWidth().clickable { editing = i }.padding(14.dp, 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                LevelSwatch(l.color)
                Text(l.name, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Text("from ${l.fromFont}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Faint)
            }
        }
        HorizontalDivider(color = Hairline)
        TextButton(onClick = { editing = -1 }, modifier = Modifier.padding(horizontal = 4.dp)) {
            Icon(Icons.Filled.Add, contentDescription = null)
            Text("Add a level", modifier = Modifier.padding(start = 6.dp))
        }
    }
    Text(
        "Easiest first. Give each level the Font grade it starts at – most gyms post a chart, and a guess is fine: " +
            "Klimb only uses it to pick which of your levels to climb.",
        fontSize = 12.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    editing?.let { i ->
        val current = levels.getOrNull(i)
        val next = Grades.FONT.getOrNull(levels.maxOfOrNull { Grades.FONT.indexOf(it.fromFont) + 2 } ?: 0) ?: Grades.FONT.last()
        LevelDialog(
            initial = current ?: GymLevel("", GymScale.COLOURS.first().second, next),
            onDismiss = { editing = null },
            onDelete = current?.let {
                {
                    onChange(levels - it)
                    editing = null
                }
            },
            onSave = { level ->
                onChange(sorted(if (current == null) levels + level else levels.map { if (it == current) level else it }))
                editing = null
            },
        )
    }
}

@Composable
private fun LevelSwatch(color: Long, size: Int = 18, selected: Boolean = false) {
    Box(
        Modifier
            .size(size.dp)
            .background(Color(color), CircleShape)
            .border(if (selected) 3.dp else 1.dp, if (selected) Accent else MaterialTheme.colorScheme.outline, CircleShape),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LevelDialog(initial: GymLevel, onDismiss: () -> Unit, onDelete: (() -> Unit)?, onSave: (GymLevel) -> Unit) {
    var name by remember { mutableStateOf(initial.name) }
    var color by remember { mutableLongStateOf(initial.color) }
    var from by remember { mutableStateOf(initial.fromFont) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial.name.isEmpty()) "New level" else "Level") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    GymScale.COLOURS.forEach { (colourName, argb) ->
                        Box(
                            Modifier.clickable {
                                // Choisir une couleur nomme le niveau comme elle, sauf si l'utilisateur a tapé son propre nom.
                                if (name.isBlank() || GymScale.COLOURS.any { it.first == name }) name = colourName
                                color = argb
                            },
                        ) { LevelSwatch(argb, size = 32, selected = argb == color) }
                    }
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Dropdown("Starts at (Font)", from, Grades.FONT.map { it to it }) { from = it }
                onDelete?.let { TextButton(onClick = it) { Text("Delete this level", color = Danger) } }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(GymLevel(name.trim(), color, from)) }, enabled = name.isNotBlank()) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

fun climbingSummary(p: UserProfile): String = buildList {
    add("${p.climbingDays} sessions / week")
    add(p.disciplines.joinToString(" & ") { it.label.lowercase() })
    if (Discipline.BOULDER in p.disciplines) add(p.gymMax.ifEmpty { p.boulderMax })
    if (Discipline.ROUTES in p.disciplines) add(p.routeMax)
}.joinToString(" · ")

/**
 * Points faibles par ordre de priorité : toucher pour ajouter à la fin, toucher encore pour retirer. Le premier est le fil
 * rouge des séances technique jusqu'au bilan suivant, les autres tournent dans les exercices d'échauffement.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WeakPointPicker(selected: List<WeakPoint>, routes: Boolean, onChange: (List<WeakPoint>) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WeakPoint.entries.filter { routes || !it.routes || it in selected }.forEach { w ->
                val rank = selected.indexOf(w)
                FilterChip(
                    selected = rank >= 0,
                    onClick = { onChange(if (rank >= 0) selected - w else selected + w) },
                    label = { Text(if (rank >= 0) "${rank + 1} · ${w.label}" else w.label) },
                )
            }
        }
        Text(
            when (selected.size) {
                0 -> "Tap in order of priority. Until you pick some, technique blocks rotate through footwork, body positioning, slab and dynamic moves."
                1 -> "Main focus: ${selected[0].label}. Keep a skill for about ten sessions before moving on (Climb Strong)."
                else -> "Main focus: ${selected[0].label} in every technique block; ${selected.drop(1).joinToString(", ") { it.label }} in the warm-up drills, one per week."
            },
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EquipmentPicker(selected: List<Equipment>, onToggle: (Equipment) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Equipment.entries.forEach { e ->
            FilterChip(selected = e in selected, onClick = { onToggle(e) }, label = { Text(e.label) })
        }
    }
}

@Composable
fun <T> Dropdown(label: String, current: String, options: List<Pair<T, String>>, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth(), colors = outlinedAccent()) {
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(current)
            }
            Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { (value, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = {
                    onSelect(value)
                    open = false
                })
            }
        }
    }
}
