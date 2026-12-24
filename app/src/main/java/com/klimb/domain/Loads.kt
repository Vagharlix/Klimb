package com.klimb.domain

import com.klimb.data.Equipment
import com.klimb.data.Exercise
import com.klimb.data.LoadBasis
import kotlin.math.abs
import kotlin.math.roundToInt

/** Transforme une part d'un max testé en charge, écrite telle que le grimpeur la met. */
object Loads {
    fun loadText(ex: Exercise, intensity: Double?, baseline: StrengthBaseline, equipment: Set<Equipment> = Equipment.entries.toSet()): String = when (ex.loadBasis) {
        LoadBasis.FINGER_1RM -> {
            val pct = intensity ?: 0.0
            if (Equipment.WEIGHTS !in equipment && targetAddedKg(pct, baseline.bodyWeightKg, baseline.fingerAddedKg) > 0) {
                // Sans lest, l'intensité monte en réduisant la profondeur de la réglette (Lattice Training).
                "Bodyweight · ${(pct * 100).roundToInt()}% – no weights: use a smaller edge until the last 2-3 s are hard"
            } else {
                addedLoadText(pct, baseline.bodyWeightKg, baseline.fingerAddedKg)
            }
        }

        LoadBasis.PULL_1RM -> addedLoadText(intensity ?: 0.0, baseline.bodyWeightKg, baseline.pullAddedKg)

        LoadBasis.DIP_1RM -> baseline.max(MaxTest.DIP)?.let { max ->
            val pct = intensity ?: 0.0
            if (Equipment.WEIGHTS !in equipment && targetAddedKg(pct, baseline.bodyWeightKg, max) > 0) {
                "Bodyweight · ${(pct * 100).roundToInt()}% – no weights: slow 3 s lowering, pause at the bottom"
            } else {
                addedLoadText(pct, baseline.bodyWeightKg, max)
            }
        } ?: UNTESTED

        LoadBasis.PRESS_1RM -> baseline.max(MaxTest.PRESS)?.let { max ->
            "≈ ${fmtKg(pressKg(intensity ?: 0.0, max))} kg (barbell, or both dumbbells together) · ${((intensity ?: 0.0) * 100).roundToInt()}%"
        } ?: UNTESTED

        LoadBasis.PULLUP_REPS -> baseline.max(MaxTest.PULLUP_REPS)?.let { "Bodyweight · ${((intensity ?: 0.0) * 100).roundToInt()}% of your ${it.roundToInt()} max reps" }
            ?: "Bodyweight"

        LoadBasis.PUSHUP_REPS -> baseline.max(MaxTest.PUSHUP_REPS)?.let { "Bodyweight · ${((intensity ?: 0.0) * 100).roundToInt()}% of your ${it.roundToInt()} max push-ups" }
            ?: "Bodyweight"

        LoadBasis.FL_HOLD -> baseline.max(MaxTest.FRONT_LEVER)?.let { "Bodyweight · ${((intensity ?: 0.0) * 100).roundToInt()}% of your ${it.roundToInt()} s tuck hold" }
            ?: "Bodyweight"

        LoadBasis.BODYWEIGHT -> "Bodyweight"

        LoadBasis.RPE -> "RPE 7-8 (2-3 reps in reserve)"

        LoadBasis.NONE -> ""
    }

    private const val UNTESTED = "RPE 7-8 (2-3 reps in reserve) – exact load after your next test day"

    /** Charge du développé = %1RM du poids soulevé, arrondie au kilo (pas des haltères). */
    fun pressKg(intensity: Double, oneRm: Double): Double = (intensity * oneRm).roundToInt().toDouble()

    /** Lest visé = %1RM × (poids du corps + lest au 1RM) − poids du corps, arrondi à 0,5 kg. */
    fun targetAddedKg(intensity: Double, bodyWeightKg: Double, maxAddedKg: Double): Double = ((intensity * (bodyWeightKg + maxAddedKg) - bodyWeightKg) * 2).roundToInt() / 2.0

    private fun addedLoadText(intensity: Double, bw: Double, maxAdded: Double): String {
        val added = targetAddedKg(intensity, bw, maxAdded)
        val pct = (intensity * 100).roundToInt()
        return if (added >= 0) "BW + ${fmtKg(added)} kg · $pct%" else "BW − ${fmtKg(abs(added))} kg assist · $pct%"
    }

    private fun fmtKg(v: Double) = if (v % 1.0 == 0.0) v.toInt().toString() else v.toString()

    private fun signedKg(v: Double) = if (v >= 0) "+${fmtKg(v)} kg" else "−${fmtKg(abs(v))} kg"

    fun shortLoad(ex: Exercise, intensity: Double?, baseline: StrengthBaseline, equipment: Set<Equipment>): String = when (ex.loadBasis) {
        LoadBasis.FINGER_1RM -> {
            val added = targetAddedKg(intensity ?: 0.0, baseline.bodyWeightKg, baseline.fingerAddedKg)
            if (Equipment.WEIGHTS !in equipment && added > 0) "BW" else signedKg(added)
        }

        LoadBasis.PULL_1RM -> signedKg(targetAddedKg(intensity ?: 0.0, baseline.bodyWeightKg, baseline.pullAddedKg))

        LoadBasis.DIP_1RM -> baseline.max(MaxTest.DIP)?.let { max ->
            val added = targetAddedKg(intensity ?: 0.0, baseline.bodyWeightKg, max)
            if (Equipment.WEIGHTS !in equipment && added > 0) "BW" else signedKg(added)
        } ?: "RPE 7-8"

        LoadBasis.PRESS_1RM -> baseline.max(MaxTest.PRESS)?.let { "${fmtKg(pressKg(intensity ?: 0.0, it))} kg" } ?: "RPE 7-8"

        LoadBasis.PULLUP_REPS, LoadBasis.PUSHUP_REPS, LoadBasis.FL_HOLD -> "BW"

        LoadBasis.BODYWEIGHT -> "BW"

        LoadBasis.RPE -> "RPE 7-8"

        LoadBasis.NONE -> ""
    }
}
