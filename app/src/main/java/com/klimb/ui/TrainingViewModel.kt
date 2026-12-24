package com.klimb.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import com.klimb.data.Equipment
import com.klimb.data.Repository
import com.klimb.data.UserProfile
import com.klimb.data.WeakPoint
import com.klimb.domain.MaxTest
import com.klimb.domain.MaxTests
import com.klimb.domain.Periodization
import com.klimb.domain.Prescription
import com.klimb.domain.StrengthBaseline
import com.klimb.domain.Timers
import com.klimb.domain.TrainingDay
import com.klimb.domain.TrainingWeek
import com.klimb.domain.formatMinutes
import com.klimb.timer.WorkoutTimerService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class TrainingState(
    val loading: Boolean = true,
    val profile: UserProfile? = null,
    val weeks: List<TrainingWeek> = emptyList(),
    val currentWeek: Int = 0,
    val today: Long = 0,
    val baseline: StrengthBaseline? = null,
    /** Dernier résultat de chaque max testé, et celui d'avant (progression). */
    val maxes: List<MaxRow> = emptyList(),
) {
    fun day(week: Int, day: Int): TrainingDay? = weeks.getOrNull(week)?.days?.getOrNull(day)
}

data class MaxRow(val test: MaxTest, val value: Double, val day: Long, val previous: Double?)

/** Partagé par les écrans semaine, séance, exercice et programme ; le programme est calculé à la volée. */
class TrainingViewModel(repo: Repository) : KlimbViewModel(repo) {
    val state = combine(repo.profile, repo.exercises, repo.benchmarks) { p, exercises, benchmarks ->
        val today = repo.today()
        if (p == null || exercises.isEmpty()) {
            TrainingState(loading = p != null, profile = p, today = today)
        } else {
            val current = Periodization.weekIndexOn(p, today)
            val maxes = MaxTest.entries.mapNotNull { t ->
                val history = benchmarks.filter { t.key in it.results }.sortedBy { it.epochDay }
                history.lastOrNull()?.let { MaxRow(t, it.results.getValue(t.key), it.epochDay, history.dropLast(1).lastOrNull()?.results?.get(t.key)) }
            }
            TrainingState(
                loading = false,
                profile = p,
                weeks = Periodization.build(p, exercises.associateBy { it.id }, benchmarks, today),
                currentWeek = current,
                today = today,
                baseline = MaxTests.baselineOn(p, benchmarks, today + 1),
                maxes = maxes,
            )
        }
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TrainingState())

    fun toggleEquipment(e: Equipment) = launchSafe {
        val current = state.value.profile?.equipment ?: return@launchSafe
        repo.updateEquipment(if (e in current) current - e else current + e)
    }

    fun saveWeakPoints(list: List<WeakPoint>) = launchSafe {
        repo.updateWeakPoints(list)
        toast(if (list.isEmpty()) "Saved – technique blocks rotate through the basics" else "Saved – technique blocks now focus on ${list.first().label.lowercase()}")
    }

    fun saveResults(results: Map<String, Double>) = launchSafe {
        repo.addBenchmark(results)
        toast("Results saved – loads, reps and holds adapt from tomorrow")
    }

    fun startExercise(context: Context, p: Prescription) {
        WorkoutTimerService.start(context, p.exercise.name, Timers.intervals(p))
    }

    fun startSession(context: Context, day: TrainingDay) {
        WorkoutTimerService.start(context, day.title, Timers.sessionIntervals(day.items))
    }
}

fun sessionMeta(day: TrainingDay): String {
    val unit = if (day.isClimbing) "block" else "exercise"
    return "${day.items.size} $unit${if (day.items.size == 1) "" else "s"} · ≈ ${formatMinutes(Timers.estimateMinutes(day.items))}"
}

/** « Weighted Pull-ups (Max Strength) » → « Weighted Pull-ups » dans les listes serrées. */
fun shortName(name: String) = name.substringBefore(" (")

@Composable
fun EmptyProfile(onSetupProfile: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Klimb", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        Text(
            "A climbing plan built around your grades, your maxes and your gym. Works offline.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(vertical = 12.dp),
        )
        PrimaryButton("Set up my plan", onSetupProfile, Modifier.testTag("setup-profile"), icon = null)
    }
}
