package com.klimb.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.klimb.domain.MaxTest
import com.klimb.domain.Prescription
import com.klimb.domain.Timers
import com.klimb.domain.formatMinutes

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionScreen(week: Int, day: Int, onOpenExercise: (Int) -> Unit, onOpenTimer: () -> Unit, onBack: () -> Unit) {
    val vm = klimbViewModel(key = "session-$week-$day") { TrainingViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var benchmarkOpen by remember { mutableStateOf(false) }
    val d = s.day(week, day)
    val w = s.weeks.getOrNull(week)
    if (d == null || w == null) {
        Column(Modifier.padding(16.dp)) {
            BackBar(onBack)
            if (s.loading) CircularProgressIndicator()
        }
        return
    }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f).testTag("session"), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { BackBar(onBack) }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "${d.epochDay.asDate("EEEE d MMM")} · Day ${d.dayNumber} · Week ${w.index + 1}",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(d.title, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 30.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                        Pill(w.phase.label, phaseColor(w.phase))
                        if (w.isDeload) Pill("Deload −40%", Sky)
                        if (!d.isRest) Pill(sessionMeta(d), MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            if (d.isRest) {
                item { Text("Full rest – sleep, eat, let tendons remodel.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            d.items.forEachIndexed { i, p ->
                if (i == 0 || d.items[i - 1].section != p.section) {
                    item(key = "section-$i") {
                        val minutes = d.items.drop(i).takeWhile { it.section == p.section }.let { Timers.estimateMinutes(it) }
                        Row(Modifier.padding(top = if (i == 0) 0.dp else 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            SectionLabel(p.section.label, Modifier.weight(1f))
                            Text("≈ ${formatMinutes(minutes)}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                item(key = "item-$i") { ExerciseCard(i + 1, p) { onOpenExercise(i) } }
            }
        }
        if (d.isBenchmark || d.items.any { it.isTimed }) {
            BottomActionBar {
                if (d.isBenchmark) {
                    PrimaryButton("Enter test results", { benchmarkOpen = true }, icon = Icons.Filled.EmojiEvents)
                    Text(
                        "Warm up well, rest fully between attempts and stop at the first rep that isn't clean. Skip any test that doesn't feel right today.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    PrimaryButton("Start guided session", {
                        vm.startSession(context, d)
                        onOpenTimer()
                    })
                    Text(
                        if (d.isClimbing) {
                            "Runs every block in order with a 1-minute set-up between them. Done with a climbing block early? Tap skip."
                        } else {
                            "Runs every exercise in order with a 1-minute set-up between them. Tap an exercise for details."
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                message?.let { Text(it, fontSize = 12.sp, color = Leaf) }
            }
        }
    }
    if (benchmarkOpen) {
        TestResultsDialog(
            tests = d.items.mapNotNull { MaxTest.forTest(it.exercise.id) },
            initial = s.baseline,
            bodyWeightKg = s.profile?.weightKg ?: 70.0,
            onDismiss = { benchmarkOpen = false },
            onSave = { results ->
                vm.saveResults(results)
                benchmarkOpen = false
            },
        )
    }
}

@Composable
private fun ExerciseCard(number: Int, p: Prescription, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(16.dp))
            .testTag("block-$number")
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        NumberBadge(number.toString(), categoryColor(p.exercise.category))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            // Le titre de partie dit déjà « Warm-up » ou « Cool-down » ; la catégorie n'apporte quelque chose que sinon.
            if (!p.section.label.startsWith(p.exercise.category.label, ignoreCase = true)) SectionLabel(p.exercise.category.label)
            Text(shortName(p.exercise.name), fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Text(p.summary, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (p.steps.isNotEmpty() && p.exercise.id !in setOf("warm_hangboard_ladder", "warm_hangboard_light")) {
                p.steps.take(4).forEach { step -> Text("• $step", fontSize = 12.sp, lineHeight = 16.sp) }
            }
            p.substitutedFor?.let { Text("Replaces ${shortName(it)}", fontSize = 12.sp, color = Sky) }
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (p.load.isNotEmpty()) Tag(p.load, emphasized = p.load.endsWith("kg"))
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Faint)
        }
    }
}
