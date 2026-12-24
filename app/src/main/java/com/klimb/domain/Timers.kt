package com.klimb.domain

import com.klimb.data.Exercise
import com.klimb.data.ExerciseCategory
import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.roundToInt

@Serializable
data class TimerInterval(
    val label: String,
    val detail: String,
    val seconds: Int,
    val isWork: Boolean,
    val exercise: String = "",
    val set: Int = 0,
    val sets: Int = 0,
    val cues: List<String> = emptyList(),
)

fun formatDuration(sec: Int): String = if (sec < 60) "${sec}s" else "%d:%02d".format(sec / 60, sec % 60)

/** « 45 min », « 1 h 30 ». */
fun formatMinutes(min: Int): String = if (min < 60) "$min min" else "${min / 60} h %02d".format(min % 60)

/** Découpe les exercices dosés en intervalles d'effort et de repos, joués par le minuteur. */
object Timers {
    /** Ce que fait le grimpeur pendant un effort, affiché en grand sur le minuteur. */
    fun workLabel(ex: Exercise): String = when {
        ex.id.startsWith("fb_edge") -> "LIFT"
        ex.category == ExerciseCategory.FINGERBOARD || ex.id == "bench_max_hang_5s" -> "HANG"
        ex.category == ExerciseCategory.CLIMBING -> "CLIMB"
        ex.category == ExerciseCategory.WARM_UP -> "WARM UP"
        ex.category == ExerciseCategory.TECHNIQUE -> "DRILL"
        ex.category == ExerciseCategory.COOL_DOWN -> "COOL DOWN"
        ex.category == ExerciseCategory.RECOVERY -> "EASY"
        ex.category == ExerciseCategory.CORE || ex.category.isMobility -> if (ex.workSec > 0) "HOLD" else "WORK"
        else -> "WORK"
    }

    /** Blocs chronométrés par essais : 3 min entre deux essais, 5 min entre deux blocs. */
    val ATTEMPTS = setOf("climb_limit_bouldering", "climb_board_session")

    /** Blocs qui ont leur propre minuteur : l'échauffement sur poutre et les briques. */
    val CUSTOM_TIMERS = setOf("warm_hangboard_ladder", "warm_hangboard_light", "climb_volume_bricks")

    fun customSummary(p: Prescription): String = when (p.exercise.id) {
        "climb_volume_bricks" -> "${p.sets} rounds · climb 13 min + strength 5 min"
        "warm_hangboard_light" -> "4-minute ladder, minute by minute"
        else -> "8-minute ladder, minute by minute"
    }

    fun intervals(p: Prescription): List<TimerInterval> {
        val ex = p.exercise
        val cues = (p.steps.ifEmpty { ex.cues }).take(5)
        fun iv(label: String, detail: String, sec: Int, work: Boolean, set: Int) = TimerInterval(label, detail, sec, work, ex.name, set, p.sets, cues)
        val out = mutableListOf(iv("GET READY", ex.name, 10, false, 1))
        when {
            ex.id == "warm_hangboard_ladder" || ex.id == "warm_hangboard_light" -> {
                ladder(full = ex.id == "warm_hangboard_ladder").forEachIndexed { i, (label, detail, sec) ->
                    out += iv(label, detail, sec, label != "REST", i + 1)
                }
                return out
            }

            ex.id == "climb_volume_bricks" -> {
                for (r in 1..p.sets) {
                    val step = p.steps.getOrNull(r - 1)
                    out += iv("CLIMB", "Round $r/${p.sets} · " + (step?.substringAfter(": ")?.substringBefore(", then") ?: "6-8 problems"), 13 * 60, true, r)
                    out += iv("STRENGTH", "Round $r/${p.sets} · " + (step?.substringAfter("then ", "strength set") ?: "strength set"), 5 * 60, true, r)
                }
                return out
            }

            p.isBlock -> {
                out += iv(workLabel(ex), ex.name, p.minutes * 60, true, 1)
                return out
            }
        }
        val work = workLabel(ex)
        for (s in 1..p.sets) {
            if (p.workSec > 0) {
                for (r in 1..p.reps) {
                    val rep = when {
                        ex.id in ATTEMPTS -> "Problem $s/${p.sets} · attempt $r/${p.reps}"
                        ex.id == "climb_4x4" -> "Problem $s/${p.sets} · lap $r/${p.reps}"
                        p.reps > 1 -> "Set $s/${p.sets} · rep $r/${p.reps}"
                        else -> "Set $s/${p.sets}"
                    }
                    out += iv(work, rep, p.workSec, true, s)
                    if (r < p.reps && p.repRestSec > 0) out += iv("REST", if (ex.id in ATTEMPTS) "Next: attempt ${r + 1}" else "Next: rep ${r + 1}", p.repRestSec, false, s)
                }
            } else {
                out += iv(work, "Set $s/${p.sets} · ${p.reps} reps", max(20, p.reps * 4), true, s)
            }
            if (s < p.sets && p.setRestSec > 0) {
                out += iv("REST", if (ex.id in ATTEMPTS || ex.id == "climb_4x4") "Next: problem ${s + 1}" else "Next: set ${s + 1}", p.setRestSec, false, s + 1)
            }
        }
        return out
    }

    /** L'échauffement sur poutre de Climb Strong, minute par minute (la version légère s'arrête après la 4e). */
    private fun ladder(full: Boolean): List<Triple<String, String, Int>> = buildList {
        for (i in 1..6) add(Triple("PULL-UP", "Minute 1 · 1 pull-up every 10 s ($i/6)", 10))
        add(Triple("HANG", "Minute 2 · large edge 20 s", 20))
        add(Triple("REST", "Minute 2", 40))
        add(Triple("HANG", "Minute 3 · large edge 20 s", 20))
        add(Triple("PULL-UP", "Minute 3 · 2 pull-ups", 10))
        add(Triple("REST", "Minute 3", 30))
        add(Triple("HANG", "Minute 4 · medium edge 10 s", 10))
        add(Triple("REST", "Minute 4", 10))
        add(Triple("HANG", "Minute 4 · medium edge 10 s", 10))
        if (!full) return@buildList
        add(Triple("REST", "Minute 4", 30))
        add(Triple("HANG", "Minute 5 · small edge 5 s", 5))
        add(Triple("REST", "Minute 5", 20))
        add(Triple("HANG", "Minute 5 · medium edge 10 s", 10))
        add(Triple("REST", "Minute 5", 25))
        add(Triple("HANG", "Minute 6 · large edge 20 s", 20))
        add(Triple("PULL-UP", "Minute 6 · 3 pull-ups", 15))
        add(Triple("REST", "Minute 6", 25))
        for (i in 1..4) {
            add(Triple("HANG", "Minute 7 · small edge 5 s ($i/4)", 5))
            add(Triple("REST", "Minute 7", if (i < 4) 5 else 25))
        }
        for (i in 1..4) {
            add(Triple("HANG", "Minute 8 · small edge 5 s, elbows at 90° ($i/4)", 5))
            if (i < 4) add(Triple("REST", "Minute 8", 5))
        }
    }

    /** Toute une séance à la suite : un compte à rebours, puis 60 s d'installation avant chaque nouvel exercice. */
    fun sessionIntervals(items: List<Prescription>): List<TimerInterval> = items.filter { it.isTimed }.flatMapIndexed { i, p ->
        val single = intervals(p)
        if (i == 0) single else listOf(single.first().copy(label = "SET UP", detail = "Next: ${p.exercise.name}", seconds = 60)) + single.drop(1)
    }

    /** Durée approximative : efforts et repos, plus ~1 min d'installation par exercice. */
    fun estimateMinutes(items: List<Prescription>): Int =
        if (items.isEmpty()) 0 else ((items.sumOf { p -> intervals(p).drop(1).sumOf { it.seconds } } + items.size * 60) / 60.0).roundToInt().coerceAtLeast(5)
}
