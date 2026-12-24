package com.klimb.domain

import com.klimb.data.Benchmark
import com.klimb.data.LoadBasis
import com.klimb.data.UserProfile
import kotlin.math.roundToInt

/**
 * Les max sur lesquels repose le programme. Chacun a son exercice de test, fait les jours de test (fin de chaque semaine de
 * décharge, et étalonnage la première semaine pour ce qui n'a jamais été testé), et règle dès le lendemain les charges,
 * répétitions ou temps de maintien des exercices qui s'en servent.
 */
enum class MaxTest(val testId: String, val label: String, val unit: String, val input: Input, val upperBody: Boolean) {
    FINGER("bench_max_hang_5s", "5 s max hang, 20 mm", "kg added", Input.ADDED_KG, false),
    PULL("bench_pullup_1rm", "Weighted pull-up 1RM", "kg added", Input.ADDED_KG, false),
    FRONT_LEVER("bench_front_lever_hold", "Tuck front lever hold", "s", Input.SECONDS, true),
    PULLUP_REPS("bench_pullup_max", "Max strict pull-ups", "reps", Input.REPS, true),
    DIP("bench_dip_rm", "Dips 1RM (estimated)", "kg added", Input.BODYWEIGHT_RM, true),
    PRESS("bench_press_rm", "Overhead press 1RM (estimated)", "kg", Input.WEIGHT_RM, true),
    PUSHUP_REPS("bench_pushup_max", "Max push-ups", "reps", Input.REPS, true),
    ;

    /** Comment se saisit le résultat : un seul nombre, ou charge + répétitions pour une série au max. */
    enum class Input { ADDED_KG, REPS, SECONDS, BODYWEIGHT_RM, WEIGHT_RM }

    val key: String get() = name

    companion object {
        val UPPER_BODY: List<MaxTest> = entries.filter { it.upperBody }
        val FINGERS_AND_PULL: List<MaxTest> = entries.filter { !it.upperBody }

        fun forTest(exerciseId: String): MaxTest? = entries.firstOrNull { it.testId == exerciseId }

        fun forBasis(basis: LoadBasis): MaxTest? = when (basis) {
            LoadBasis.FINGER_1RM -> FINGER
            LoadBasis.PULL_1RM -> PULL
            LoadBasis.DIP_1RM -> DIP
            LoadBasis.PRESS_1RM -> PRESS
            LoadBasis.PULLUP_REPS -> PULLUP_REPS
            LoadBasis.PUSHUP_REPS -> PUSHUP_REPS
            LoadBasis.FL_HOLD -> FRONT_LEVER
            else -> null
        }
    }
}

data class StrengthBaseline(
    val fingerAddedKg: Double,
    val pullAddedKg: Double,
    val bodyWeightKg: Double,
    /** Max testés (tous les tests, doigts et tractions compris une fois testés). */
    val maxes: Map<MaxTest, Double> = emptyMap(),
) {
    fun max(test: MaxTest?): Double? = when (test) {
        null -> null
        MaxTest.FINGER -> fingerAddedKg
        MaxTest.PULL -> pullAddedKg
        else -> maxes[test]
    }
}

object MaxTests {
    /**
     * 1RM estimé d'une série au max : Epley, 1RM ≈ charge × (1 + répétitions / 30). Ces équations tiennent jusqu'à ~10
     * répétitions (LeSuer et al. 1997), les séries plus longues sont donc plafonnées là.
     */
    fun epley(load: Double, reps: Int): Double = if (reps <= 1) load else load * (1 + reps.coerceAtMost(10) / 30.0)

    /** Les dips déplacent tout le corps : charge totale = poids du corps + lest ; le résultat est stocké en kg de lest. */
    fun dipAdded1RM(addedKg: Double, reps: Int, bodyWeightKg: Double): Double = round05(epley(bodyWeightKg + addedKg, reps) - bodyWeightKg)

    fun press1RM(kg: Double, reps: Int): Double = round05(epley(kg, reps))

    private fun round05(v: Double) = (v * 2).roundToInt() / 2.0

    /** Dernier résultat de chaque test enregistré avant [day] (un résultat compte à partir du lendemain). */
    fun latest(benchmarks: List<Benchmark>, day: Long): Map<MaxTest, Double> = MaxTest.entries.mapNotNull { t ->
        benchmarks.filter { it.epochDay < day && t.key in it.results }.maxByOrNull { it.epochDay }
            ?.let { t to it.results.getValue(t.key) }
    }.toMap()

    /** La force du grimpeur le jour [day] : max testés, sinon les estimations du profil pour les doigts et les tractions. */
    fun baselineOn(profile: UserProfile, benchmarks: List<Benchmark>, day: Long): StrengthBaseline {
        val maxes = latest(benchmarks, day)
        val bw = benchmarks.filter { it.epochDay < day }.maxByOrNull { it.epochDay }?.bodyWeightKg ?: profile.weightKg
        return StrengthBaseline(
            fingerAddedKg = maxes[MaxTest.FINGER] ?: profile.fingerMaxAddedKg,
            pullAddedKg = maxes[MaxTest.PULL] ?: profile.pullUpMaxAddedKg,
            bodyWeightKg = bw,
            maxes = maxes,
        )
    }

    /** Tests sans résultat avant le début du programme : la première semaine les étalonne. */
    fun untestedAt(benchmarks: List<Benchmark>, programStart: Long): Set<MaxTest> = MaxTest.entries.toSet() - latest(benchmarks, programStart).keys
}
