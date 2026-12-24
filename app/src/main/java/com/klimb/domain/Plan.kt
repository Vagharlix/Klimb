package com.klimb.domain

import com.klimb.data.Exercise
import com.klimb.data.ExerciseCategory

enum class Phase(val label: String, val focus: String) {
    BASE("Base / Capacity", "Volume, capillarisation and connective-tissue conditioning"),
    MAX_STRENGTH("Max Strength", "Neuromuscular recruitment at 80-90 % intensity"),
    POWER_ENDURANCE("Power / Endurance", "Goal-specific power or anaerobic capacity"),
    PEAK("Taper / Peak", "Volume reduced ~50 %, intensity maintained"),
}

data class Prescription(
    val exercise: Exercise,
    val sets: Int,
    val reps: Int,
    val workSec: Int,
    val repRestSec: Int,
    val setRestSec: Int,
    val intensity: Double?,
    val loadText: String,
    /** Nom de l'exercice prévu que celui-ci remplace, faute de matériel. */
    val substitutedFor: String? = null,
    /** Charge en abrégé pour les étiquettes : « +6.5 kg », « −5 kg », « BW », « RPE 7-8 » ou vide. */
    val load: String = "",
    /** Durée prévue d'un bloc libre (grimpe facile, technique…) ; 0 = chronométré par séries et repos. */
    val minutes: Int = 0,
    /** Étapes écrites pour ce grimpeur (cotations, points faibles). */
    val steps: List<String> = emptyList(),
    val section: Section = Section.MAIN,
) {
    /** Un bloc libre d'une durée donnée, avec un compte à rebours au lieu de séries. */
    val isBlock: Boolean get() = minutes > 0 && workSec == 0 && setRestSec == 0

    val isTimed: Boolean get() = workSec > 0 || setRestSec > 0 || minutes > 0

    val isTest: Boolean get() = exercise.category == ExerciseCategory.BENCHMARK

    val summary: String
        get() = buildString {
            if (isBlock || exercise.id in Timers.CUSTOM_TIMERS) {
                append(if (exercise.id in Timers.CUSTOM_TIMERS) Timers.customSummary(this@Prescription) else "≈ ${formatMinutes(minutes)}")
                return@buildString
            }
            append(
                when {
                    isTest && sets == 1 -> "1 all-out set"
                    isTest && exercise.id == MaxTest.FRONT_LEVER.testId -> "Best of $sets attempts"
                    isTest -> "Up to $sets attempts"
                    exercise.id in Timers.ATTEMPTS -> "$sets problems × $reps attempts"
                    exercise.id == "climb_4x4" -> "$sets problems × $reps laps"
                    workSec > 0 && reps > 1 -> "$sets × $reps × ${formatDuration(workSec)}"
                    workSec > 0 -> "$sets × ${formatDuration(workSec)}"
                    else -> "$sets × $reps reps"
                },
            )
            if (repRestSec > 0 && exercise.id in Timers.ATTEMPTS) {
                append(" · rest ${formatDuration(repRestSec)} / ${formatDuration(setRestSec)}")
                return@buildString
            }
            if (repRestSec > 0) append(" (${formatDuration(repRestSec)} off)")
            if (setRestSec > 0) append(" · rest ${formatDuration(setRestSec)}")
        }
}

data class TrainingDay(
    val epochDay: Long,
    val dayNumber: Int,
    val title: String,
    val items: List<Prescription>,
    val isBenchmark: Boolean = false,
    val isRest: Boolean = false,
    val kind: SessionKind? = null,
) {
    val isClimbing: Boolean get() = kind?.climbing == true || (kind == SessionKind.TEST && items.any { it.exercise.id.startsWith("climb_") })
}

data class TrainingWeek(val index: Int, val cycle: Int, val weekInBlock: Int, val phase: Phase, val isDeload: Boolean, val startEpochDay: Long, val days: List<TrainingDay>)
