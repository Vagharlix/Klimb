package com.klimb.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.klimb.data.Equipment
import com.klimb.data.ExerciseCategory
import com.klimb.domain.Timers
import com.klimb.domain.formatDuration
import com.klimb.domain.formatMinutes

@Composable
fun ExerciseScreen(week: Int, day: Int, index: Int, onOpenTimer: () -> Unit, onBack: () -> Unit) {
    val vm = klimbViewModel(key = "exercise-$week-$day-$index") { TrainingViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val d = s.day(week, day)
    val p = d?.items?.getOrNull(index)
    if (d == null || p == null) {
        Column(Modifier.padding(16.dp)) {
            BackBar(onBack)
            if (s.loading) CircularProgressIndicator()
        }
        return
    }
    val ex = p.exercise
    Column(Modifier.fillMaxSize()) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(16.dp, 4.dp, 16.dp, 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            BackBar(onBack, trailing = "${index + 1} of ${d.items.size}")
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel(ex.category.label, color = categoryColor(ex.category))
                Text(ex.name, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 30.sp)
                p.substitutedFor?.let { Text("Replaces $it – equipment not available", fontSize = 13.sp, color = Sky) }
            }
            val work = Timers.workLabel(ex)
            if (p.isBlock || ex.id in Timers.CUSTOM_TIMERS) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Duration", "≈ ${formatMinutes(Timers.estimateMinutes(listOf(p)) - 1)}", Modifier.weight(1f), highlight = true)
                    StatTile("Part", p.section.label, Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val problems = ex.id in Timers.ATTEMPTS || ex.id == "climb_4x4"
                        StatTile(if (problems) "Problems" else "Sets", p.sets.toString(), Modifier.weight(1f))
                        if (problems) {
                            StatTile(if (ex.id == "climb_4x4") "Laps each" else "Attempts each", p.reps.toString(), Modifier.weight(1f))
                        } else if (p.workSec > 0) {
                            StatTile(if (p.reps > 1) "$work × ${p.reps}" else work, formatDuration(p.workSec), Modifier.weight(1f))
                        } else {
                            StatTile("Reps", p.reps.toString(), Modifier.weight(1f))
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(
                            when {
                                ex.id in Timers.ATTEMPTS -> "Rest try / problem"
                                ex.id == "climb_4x4" -> "Rest lap / problem"
                                p.repRestSec > 0 -> "Rest rep / set"
                                else -> "Rest"
                            },
                            when {
                                p.repRestSec > 0 -> "${formatDuration(p.repRestSec)} / ${formatDuration(p.setRestSec)}"
                                p.setRestSec > 0 -> formatDuration(p.setRestSec)
                                else -> "—"
                            },
                            Modifier.weight(1f),
                        )
                        if (ex.category == ExerciseCategory.CLIMBING && p.load.isEmpty()) {
                            StatTile("Each go", "≈ ${formatDuration(p.workSec)}", Modifier.weight(1f))
                        } else {
                            StatTile(
                                p.intensity?.let { "Load · ${(it * 100).toInt()} %" } ?: "Load",
                                p.load.ifEmpty { "—" },
                                Modifier.weight(1f),
                                highlight = p.load.endsWith("kg"),
                            )
                        }
                    }
                    if (p.loadText.contains("no weights") || p.loadText.contains("assist")) {
                        Text(p.loadText, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (p.steps.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel("Steps", Modifier.testTag("exercise-steps"))
                    p.steps.forEachIndexed { i, step ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("${i + 1}", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = categoryColor(ex.category))
                            Text(step, fontSize = 15.sp, lineHeight = 21.sp)
                        }
                    }
                }
            }
            if (ex.cues.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionLabel(if (p.steps.isNotEmpty()) "Keep in mind" else "How to")
                    ex.cues.forEach { cue ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Icon(Icons.Filled.Check, contentDescription = null, tint = Leaf, modifier = Modifier.size(18.dp))
                            Text(cue, fontSize = 15.sp, lineHeight = 21.sp)
                        }
                    }
                }
            }
            GroupedCard {
                ExpandableRow("Why this exercise") { Text(ex.description, fontSize = 14.sp, lineHeight = 20.sp) }
                HorizontalDivider(color = Hairline)
                val needs = ex.requires.joinToString(" + ") { group -> group.joinToString(" or ") { it.label } }
                ExpandableRow("Equipment", trailing = ex.requires.firstOrNull()?.firstOrNull()?.label ?: "None") {
                    Text(needs.ifEmpty { "No equipment needed." }, fontSize = 14.sp)
                }
                HorizontalDivider(color = Hairline)
                ExpandableRow("Sources") { Text(ex.source, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        if (p.isTimed) {
            BottomActionBar {
                PrimaryButton("Start timer", {
                    vm.startExercise(context, p)
                    onOpenTimer()
                }, icon = Icons.Filled.Timer)
            }
        }
    }
}
