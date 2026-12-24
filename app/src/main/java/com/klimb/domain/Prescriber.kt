package com.klimb.domain

import com.klimb.data.Equipment
import com.klimb.data.Exercise
import com.klimb.data.ExerciseCategory
import com.klimb.data.LoadBasis
import kotlin.math.max
import kotlin.math.roundToInt

/** De l'exercice prévu à ce qui est vraiment fait : matériel présent, volume de la semaine, max du grimpeur. */
object Prescriber {
    /**
     * Remplaçants, dans l'ordre, quand il manque le matériel d'un exercice. Chacun travaille la même qualité d'aussi près que
     * possible (ex. suspensions max → levés au bloc de préhension → bloc limite).
     */
    val SUBSTITUTES: Map<String, List<String>> = mapOf(
        "fb_max_hangs_10s" to listOf("fb_edge_lift_max", "climb_limit_bouldering"),
        "fb_repeaters_73" to listOf("fb_edge_lift_repeaters", "climb_arc"),
        "fb_density_hangs" to listOf("fb_edge_lift_repeaters", "climb_arc"),
        "climb_arc" to listOf("fb_repeaters_73", "fb_edge_lift_repeaters"),
        "climb_limit_bouldering" to listOf("climb_board_session", "climb_projecting", "fb_max_hangs_10s", "fb_edge_lift_max"),
        "climb_board_session" to listOf("climb_limit_bouldering", "climb_projecting"),
        "climb_route_pyramid" to listOf("climb_projecting", "climb_volume_bricks"),
        "climb_volume_bricks" to listOf("climb_route_volume"),
        "climb_route_volume" to listOf("climb_volume_bricks"),
        "climb_flash_volume" to listOf("climb_route_volume"),
        "climb_easy_ladder" to listOf("climb_easy_routes"),
        "climb_easy_routes" to listOf("climb_easy_ladder"),
        "climb_ramp_up" to listOf("climb_ramp_routes"),
        "climb_ramp_routes" to listOf("climb_ramp_up"),
        "warm_hangboard_ladder" to listOf("warm_wall_hangs"),
        "warm_hangboard_light" to listOf("warm_wall_hangs"),
        "climb_4x4" to listOf("climb_route_intervals", "fb_repeaters_73", "fb_edge_lift_repeaters"),
        "climb_route_intervals" to listOf("climb_4x4", "climb_arc", "fb_repeaters_73", "fb_edge_lift_repeaters"),
        "climb_campus_ladders" to listOf("climb_limit_bouldering", "pull_explosive", "pull_inverted_rows"),
        "climb_projecting" to listOf("climb_limit_bouldering", "fb_max_hangs_10s", "fb_edge_lift_max"),
        "pull_weighted_volume" to listOf("pull_bodyweight_tempo", "pull_band_rows", "pull_inverted_rows"),
        "pull_weighted_strength" to listOf("pull_bodyweight_tempo", "pull_band_rows", "pull_inverted_rows"),
        "pull_explosive" to listOf("pull_inverted_rows"),
        "push_ohp" to listOf("push_pike_pushups"),
        "push_dips" to listOf("push_deficit_pushups"),
        "core_front_lever_tuck" to listOf("core_hollow_body"),
        "core_front_lever_adv" to listOf("core_dragonflag", "core_hollow_body"),
        "core_front_lever_raises" to listOf("core_dragonflag", "core_pike_compression"),
        "core_dragonflag" to listOf("core_hollow_body"),
        "core_hanging_leg_raise" to listOf("core_pike_compression"),
        "mob_jefferson_curl" to listOf("mob_seated_pike"),
        "mob_band_external_rotation" to listOf("mob_sidelying_er"),
        "mob_scap_pullups" to listOf("mob_scap_pushups"),
    )

    /** Premier exercice de la chaîne faisable avec le matériel présent, ou null. */
    fun resolve(id: String, exercises: Map<String, Exercise>, equipment: Set<Equipment>): Exercise? =
        (listOf(id) + SUBSTITUTES[id].orEmpty()).firstNotNullOfOrNull { exercises[it]?.takeIf { e -> e.isAvailable(equipment) } }

    private val SHORT_LABEL = mapOf(
        ExerciseCategory.FINGERBOARD to "Fingers",
        ExerciseCategory.CLIMBING to "Climbing",
        ExerciseCategory.PULL to "Pull",
        ExerciseCategory.PUSH to "Antagonists",
        ExerciseCategory.CORE to "Core",
    )

    /** Titre tiré du contenu réel de la séance : il reste juste après des remplacements. */
    fun titleFor(items: List<Prescription>): String {
        val labels = items.mapNotNull { SHORT_LABEL[it.exercise.category] }.distinct()
        val hasMobility = items.any { it.exercise.category.isMobility }
        return when {
            labels.isEmpty() -> "Mobility & Flexibility"
            hasMobility && labels.size == 1 -> "${labels.single()} & Mobility"
            else -> labels.take(3).joinToString(" + ")
        }
    }

    /** Un exercice d'une séance : séries selon le volume de la semaine, charge / répétitions / maintien selon les max. */
    internal fun prescribe(
        ex: Exercise,
        planned: Exercise?,
        volume: Double,
        intensityOffset: Double,
        baseline: StrengthBaseline,
        equipment: Set<Equipment>,
        setsOverride: Int? = null,
    ): Prescription {
        val baseSets = setsOverride ?: ex.sets
        // Les suspensions légères et la grimpe de décharge sont déjà faciles : elles gardent leur durée.
        val scaled = ex.category !in UNSCALED && ex.id != "fb_low_intensity" && ex.id != "climb_easy_volume"
        val sets = if (scaled) max(1, (baseSets * volume).roundToInt()) else baseSets
        // La grimpe libre (volume, pyramides…) raccourcit aussi en décharge et en affûtage, jamais sous 15 min.
        val minutes = if (scaled && ex.minutes > 0) max(minOf(15, ex.minutes), (ex.minutes * volume).roundToInt()) else ex.minutes
        val share = ex.loadBasis in setOf(LoadBasis.PULLUP_REPS, LoadBasis.PUSHUP_REPS, LoadBasis.FL_HOLD)
        val intensity = ex.intensity?.let { (it + intensityOffset).coerceIn(if (share) 0.2 else 0.4, if (share) 0.9 else 0.95) }
        val max = baseline.max(MaxTest.forBasis(ex.loadBasis))
        var reps = ex.reps
        var workSec = ex.workSec
        if (max != null && intensity != null) {
            when (ex.loadBasis) {
                LoadBasis.PULLUP_REPS -> reps = (max * intensity).roundToInt().coerceIn(2, 12)
                LoadBasis.PUSHUP_REPS -> reps = (max * intensity).roundToInt().coerceIn(3, 30)
                LoadBasis.FL_HOLD -> workSec = (max * intensity).roundToInt().coerceIn(4, 20)
                else -> {}
            }
        }
        return Prescription(
            ex, sets, reps, workSec, ex.repRestSec, ex.setRestSec, intensity,
            Loads.loadText(ex, intensity, baseline, equipment), substitutedFor = planned?.name,
            load = Loads.shortLoad(ex, intensity, baseline, equipment),
            minutes = minutes,
        )
    }

    /** Catégories que la décharge et l'affûtage ne réduisent jamais. */
    private val UNSCALED = setOf(
        ExerciseCategory.WARM_UP,
        ExerciseCategory.TECHNIQUE,
        ExerciseCategory.COOL_DOWN,
        ExerciseCategory.RECOVERY,
        ExerciseCategory.MOBILITY_LOWER,
        ExerciseCategory.MOBILITY_UPPER,
        ExerciseCategory.BENCHMARK,
    )
}
