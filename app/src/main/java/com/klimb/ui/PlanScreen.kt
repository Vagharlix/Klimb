package com.klimb.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.klimb.data.ProgramMode
import com.klimb.domain.Phase
import com.klimb.domain.TrainingWeek

private data class PlanBlock(val phase: Phase, val cycle: Int, val weeks: List<TrainingWeek>)

@Composable
fun PlanScreen(onOpenSession: (week: Int, day: Int) -> Unit, onSetupProfile: () -> Unit) {
    val vm = klimbViewModel(key = "plan") { TrainingViewModel(it) }
    val s by vm.state.collectAsStateWithLifecycle()
    val profile = s.profile
    // Les semaines consécutives d'une même phase forment un bloc (4 semaines en mode evergreen).
    val blocks = remember(s.weeks) {
        s.weeks.fold(mutableListOf<PlanBlock>()) { acc, w ->
            val last = acc.lastOrNull()
            if (last != null && last.phase == w.phase && last.cycle == w.cycle) {
                acc[acc.lastIndex] = last.copy(weeks = last.weeks + w)
            } else {
                acc += PlanBlock(w.phase, w.cycle, listOf(w))
            }
            acc
        }
    }
    val currentBlock = blocks.indexOfFirst { b -> b.weeks.any { it.index == s.currentWeek } }
    val openBlocks = remember(currentBlock) { mutableStateMapOf(currentBlock to true) }
    val openWeeks = remember { mutableStateMapOf<Int, Boolean>() }

    if (s.loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    if (profile == null) {
        EmptyProfile(onSetupProfile)
        return
    }
    LazyColumn(Modifier.testTag("plan"), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                ScreenHeader("Plan", eyebrow = if (profile.programMode == ProgramMode.EVERGREEN) "Evergreen 16-week cycle" else "${profile.programWeeks}-week program")
                Text(
                    "${climbingSummary(profile)}. Tap a block, then a week, for details.",
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        blocks.forEachIndexed { bi, block ->
            if (profile.programMode == ProgramMode.EVERGREEN && (bi == 0 || blocks[bi - 1].cycle != block.cycle)) {
                item(key = "cycle-${block.cycle}") { SectionLabel("Cycle ${block.cycle + 1}", Modifier.padding(top = 8.dp)) }
            }
            item(key = "block-$bi") {
                val status = when {
                    block.weeks.last().index < s.currentWeek -> "Done"
                    bi == currentBlock -> "Now"
                    bi == currentBlock + 1 -> "Next"
                    else -> "Later"
                }
                PlanBlockCard(
                    block = block,
                    status = status,
                    open = openBlocks[bi] == true,
                    onToggle = { openBlocks[bi] = openBlocks[bi] != true },
                ) {
                    block.weeks.forEach { w ->
                        PlanWeekRow(w, s, openWeeks[w.index] == true, { openWeeks[w.index] = openWeeks[w.index] != true }, onOpenSession)
                    }
                }
            }
        }
        item {
            Row(
                Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, RoundedCornerShape(14.dp)).padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.EmojiEvents, contentDescription = null, tint = Warn)
                Text(
                    "Each block ends with a test on Sunday of its deload week. Your results set the loads for the next block.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun PlanBlockCard(block: PlanBlock, status: String, open: Boolean, onToggle: () -> Unit, weeks: @Composable () -> Unit) {
    val first = block.weeks.first()
    val last = block.weeks.last()
    val color = phaseColor(block.phase)
    val shape = RoundedCornerShape(16.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface, shape)
            .then(if (status == "Now") Modifier.border(1.dp, Color(0xFF4A3F7A), shape) else Modifier),
    ) {
        Row(
            Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(6.dp, 56.dp).background(color.copy(alpha = if (status == "Done") 0.5f else 1f), RoundedCornerShape(3.dp)))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(block.phase.label, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Text(
                    "Weeks ${first.index + 1}–${last.index + 1} · ${first.startEpochDay.asDate("d MMM")} – ${(last.startEpochDay + 6).asDate("d MMM")}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(block.phase.focus, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Pill(
                status,
                if (status == "Now") {
                    Accent
                } else if (status == "Done") {
                    Leaf
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
        }
        AnimatedVisibility(open) {
            Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 10.dp)) { weeks() }
        }
    }
}

@Composable
private fun PlanWeekRow(w: TrainingWeek, s: TrainingState, open: Boolean, onToggle: () -> Unit, onOpenSession: (Int, Int) -> Unit) {
    val done = w.index < s.currentWeek
    val now = w.index == s.currentWeek
    val color = phaseColor(w.phase)
    HorizontalDivider(color = Hairline)
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onToggle).padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(12.dp)
                .background(
                    if (done) {
                        color.copy(alpha = 0.6f)
                    } else if (now) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        Color.Transparent
                    },
                    CircleShape,
                )
                .border(2.dp, if (now) MaterialTheme.colorScheme.onSurface else color, CircleShape),
        )
        Text("Week ${w.index + 1}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Text(
            w.startEpochDay.asDate("d MMM") + if (w.isDeload) " · volume −40 %" else "",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        when {
            w.days.any { it.isBenchmark } -> Pill("Test days", Warn)
            now -> Pill("This week", Accent)
            done -> Pill("Done", Leaf)
        }
        Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, contentDescription = null, tint = Faint)
    }
    AnimatedVisibility(open) {
        Column(Modifier.padding(start = 22.dp, bottom = 6.dp)) {
            w.days.forEachIndexed { i, d ->
                Row(
                    Modifier.fillMaxWidth().clickable(enabled = !d.isRest) { onOpenSession(w.index, i) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(d.epochDay.asDate("EEE"), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(width = 44.dp, height = 18.dp))
                    Text(d.title, fontSize = 14.sp, modifier = Modifier.weight(1f), color = if (d.isRest) Faint else MaterialTheme.colorScheme.onSurface)
                    if (!d.isRest) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Faint, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
