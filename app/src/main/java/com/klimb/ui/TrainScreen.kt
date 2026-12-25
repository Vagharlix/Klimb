package com.klimb.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.klimb.data.Discipline
import com.klimb.data.Equipment
import com.klimb.data.ProgramMode
import com.klimb.data.UserProfile
import com.klimb.data.WeakPoint
import com.klimb.domain.Periodization
import com.klimb.domain.Section
import com.klimb.domain.SessionKind
import com.klimb.domain.Skills
import com.klimb.domain.Timers
import com.klimb.domain.TrainingDay
import com.klimb.domain.formatMinutes
import kotlin.math.abs

@Composable
fun TrainingScreen(onOpenSession: (week: Int, day: Int) -> Unit, onOpenPlan: () -> Unit, onSetupProfile: () -> Unit, onOpenTrainingSettings: () -> Unit) {
    val vm = klimbViewModel { TrainingViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var editEquipment by remember { mutableStateOf(false) }
    var reviewWeakPoints by remember { mutableStateOf(false) }
    LaunchedEffect(message) {
        message?.let {
            snackbar.showSnackbar(it)
            vm.clearMessage()
        }
    }
    val profile = s.profile
    when {
        s.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }

        profile == null -> EmptyProfile(onSetupProfile)

        else -> Box(Modifier.fillMaxSize()) {
            val shownWeek = s.currentWeek.coerceIn(0, (s.weeks.size - 1).coerceAtLeast(0))
            val week = s.weeks.getOrNull(shownWeek)
            val todayIndex = week?.days?.indexOfFirst { it.epochDay == s.today } ?: -1
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item {
                    ScreenHeader("Train", eyebrow = s.today.asDate("EEEE d MMM")) {
                        RoundIconButton(Icons.Filled.FitnessCenter, "Equipment", onClick = { editEquipment = true })
                    }
                }
                item { PlanStrip(s, onOpenPlan) }
                if (s.maxes.isNotEmpty()) item { MaxesCard(s.maxes) }
                item {
                    val today = week?.days?.getOrNull(todayIndex)
                    when {
                        s.currentWeek < 0 -> HeroCard("COMING UP", "Program starts ${profile.programStartEpochDay.asDate()}", "Your first week is listed below.")

                        s.currentWeek >= s.weeks.size -> HeroCard("COMPLETE", "Program finished", "Restart it or switch to a new program.") {
                            PrimaryButton("Training settings", onOpenTrainingSettings, icon = null)
                        }

                        today == null || today.isRest -> HeroCard("TODAY", "Rest day", "Sleep, eat well and let your tendons remodel.", labelColor = Leaf)

                        else -> HeroCard(
                            label = if (today.isBenchmark) "TODAY · TEST DAY" else "TODAY",
                            title = today.title,
                            subtitle = sessionMeta(today),
                            labelColor = if (today.isBenchmark) Warn else Accent,
                        ) { PrimaryButton("Start session", { onOpenSession(shownWeek, todayIndex) }, Modifier.testTag("open-today")) }
                    }
                }
                if (Skills.isCheckInDue(profile.weakPointsCheckedOn, profile.weakPointsEveryWeeks, s.today)) {
                    item { WeakPointsCheckIn(profile, s.today, onReview = { reviewWeakPoints = true }, onKeep = { vm.saveWeakPoints(profile.weakPoints) }) }
                }
                if (week != null) {
                    item { SectionLabel("This week") }
                    items(week.days.filterIndexed { i, _ -> i != todayIndex }, key = { it.epochDay }) { day ->
                        DayRow(day) { onOpenSession(shownWeek, day.dayNumber - 1) }
                    }
                }
            }
            SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
        }
    }
    if (editEquipment) EquipmentDialog(s.profile?.equipment.orEmpty(), vm::toggleEquipment) { editEquipment = false }
    if (reviewWeakPoints && profile != null) {
        WeakPointsDialog(profile, onDismiss = { reviewWeakPoints = false }) { list ->
            vm.saveWeakPoints(list)
            reviewWeakPoints = false
        }
    }
}

/** Affiché quand les points faibles n'ont jamais été saisis, puis toutes les quelques semaines (Options → Climbing). */
@Composable
private fun WeakPointsCheckIn(profile: UserProfile, today: Long, onReview: () -> Unit, onKeep: () -> Unit) {
    SectionCard {
        SectionLabel("Your weak points", color = Leaf)
        if (profile.weakPointsCheckedOn == 0L && profile.weakPoints.isEmpty()) {
            Text("Which techniques do you want to work on? Technique blocks and warm-up drills are built around them.", fontSize = 14.sp)
        } else {
            val weeks = ((today - profile.weakPointsCheckedOn) / 7).coerceAtLeast(1)
            Text("$weeks weeks since you last checked. Still the same?", fontSize = 14.sp)
            if (profile.weakPoints.isNotEmpty()) {
                Text(profile.weakPoints.mapIndexed { i, w -> "${i + 1}. ${w.label}" }.joinToString("  "), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            PrimaryButton(if (profile.weakPoints.isEmpty()) "Pick them" else "Update", onReview, Modifier.weight(1f).testTag("review-weak-points"), icon = null)
            if (profile.weakPoints.isNotEmpty()) TextButton(onClick = onKeep, modifier = Modifier.testTag("keep-weak-points")) { Text("Still the same") }
        }
    }
}

@Composable
private fun WeakPointsDialog(profile: UserProfile, onDismiss: () -> Unit, onSave: (List<WeakPoint>) -> Unit) {
    var list by remember { mutableStateOf(profile.weakPoints) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Weak points") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Tap in order of priority – the first one is the main focus of your technique sessions.", style = MaterialTheme.typography.bodySmall)
                WeakPointPicker(list, routes = Discipline.ROUTES in profile.disciplines) { list = it }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(list) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Vue d'ensemble : un segment par semaine du cycle, la semaine en cours en relief. */
@Composable
private fun PlanStrip(s: TrainingState, onOpenPlan: () -> Unit) {
    val profile = s.profile ?: return
    val evergreen = profile.programMode == ProgramMode.EVERGREEN
    val cycleStart = if (evergreen) (s.currentWeek.coerceAtLeast(0) / Periodization.EVERGREEN_WEEKS) * Periodization.EVERGREEN_WEEKS else 0
    val cycle = s.weeks.drop(cycleStart).take(if (evergreen) Periodization.EVERGREEN_WEEKS else s.weeks.size)
    val current = s.weeks.getOrNull(s.currentWeek)
    val nextTest = s.weeks.drop(s.currentWeek.coerceAtLeast(0)).flatMap { it.days }
        .firstOrNull { it.isBenchmark && it.epochDay >= s.today }
    SectionCard(Modifier.clickable(onClick = onOpenPlan)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (current != null) "Week ${current.index + 1 - cycleStart} of ${cycle.size} · " else "Your plan",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
            )
            if (current != null) {
                Text(current.phase.label, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = phaseColor(current.phase), modifier = Modifier.weight(1f), maxLines = 1)
            } else {
                Box(Modifier.weight(1f))
            }
            Text("Full plan ›", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Accent)
        }
        Row(Modifier.fillMaxWidth().height(20.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
            cycle.forEach { w ->
                val isCurrent = w.index == s.currentWeek
                Box(
                    Modifier
                        .weight(1f)
                        .height(
                            if (isCurrent) {
                                18.dp
                            } else if (w.isDeload) {
                                6.dp
                            } else {
                                10.dp
                            },
                        )
                        .then(if (isCurrent) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(3.dp)) else Modifier)
                        .background(phaseColor(w.phase).copy(alpha = if (w.index < s.currentWeek) 0.45f else 0.9f), RoundedCornerShape(3.dp)),
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            cycle.map { it.phase }.distinct().forEach { phase ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Box(Modifier.size(8.dp).background(phaseColor(phase), RoundedCornerShape(2.dp)))
                    Text(phase.label.substringBefore(" /").substringBefore(" "), fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Box(Modifier.weight(1f))
            nextTest?.let { Text("Test ${it.epochDay.asDate("EEE d MMM")}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}

@Composable
private fun DayRow(day: TrainingDay, onClick: () -> Unit) {
    val mobilityOnly = day.kind == SessionKind.FLEXIBILITY || day.kind == SessionKind.RECOVERY
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val badge = Modifier.size(38.dp)
        if (day.isRest) {
            Box(badge.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape), contentAlignment = Alignment.Center) {
                Text(day.epochDay.asDate("d"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Faint)
            }
        } else {
            val (bg, fg) = when {
                day.isBenchmark -> Warn.copy(alpha = 0.16f) to Warn
                mobilityOnly -> MaterialTheme.colorScheme.secondaryContainer to Leaf
                else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurface
            }
            Box(badge.background(bg, CircleShape), contentAlignment = Alignment.Center) {
                Text(day.epochDay.asDate("d"), fontSize = 13.sp, fontWeight = FontWeight.Bold, color = fg)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(day.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            val detail = if (day.isRest) {
                "Recover"
            } else {
                // La durée, puis le cœur de la séance (sans l'échauffement ni le retour au calme).
                val core = day.items.filter { it.section != Section.WARM_UP && it.section != Section.COOL_DOWN }.ifEmpty { day.items }
                "≈ ${formatMinutes(Timers.estimateMinutes(day.items))} · " + core.take(2).joinToString(", ") { shortName(it.exercise.name) }
            }
            Text("${day.epochDay.asDate("EEE")} · $detail", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Faint)
    }
    HorizontalDivider(color = Hairline)
}

@Composable
private fun EquipmentDialog(selected: List<Equipment>, onToggle: (Equipment) -> Unit, onDone: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text("Equipment at your gym") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "The whole schedule adapts instantly: missing equipment is replaced by the closest evidence-based alternative.",
                    style = MaterialTheme.typography.bodySmall,
                )
                EquipmentPicker(selected, onToggle)
            }
        },
        confirmButton = { TextButton(onClick = onDone) { Text("Done") } },
    )
}

/** Dernier max de chaque test, avec l'écart depuis le précédent. */
@Composable
private fun MaxesCard(rows: List<MaxRow>) {
    SectionCard {
        SectionLabel("Your maxes", color = Warn)
        rows.forEach { r ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(r.test.label, fontSize = 14.sp, modifier = Modifier.weight(1f))
                r.previous?.let { prev ->
                    val diff = r.value - prev
                    if (abs(diff) >= 0.05) {
                        Text(
                            (if (diff > 0) "▲ " else "▼ ") + maxText(r.test, abs(diff)).removePrefix("+"),
                            fontSize = 12.sp,
                            color = if (diff > 0) Leaf else Danger,
                            modifier = Modifier.padding(end = 8.dp),
                        )
                    }
                }
                Text(maxText(r.test, r.value), fontSize = 14.sp, fontWeight = FontWeight.Bold)
            }
        }
        Text("Tested at the end of every deload week; the next block's loads, reps and holds follow.", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
