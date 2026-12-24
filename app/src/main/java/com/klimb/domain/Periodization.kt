package com.klimb.domain

import com.klimb.data.Benchmark
import com.klimb.data.Exercise
import com.klimb.data.ProgramMode
import com.klimb.data.UserProfile
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToLong

/**
 * Périodisation par blocs, déterministe.
 *  - Durée fixe : phases réparties à 35/35/20/10 % (arrondi au plus grand reste, au moins 1 semaine chacune).
 *  - Evergreen : cycle sans fin de 16 semaines, quatre blocs de 4 semaines.
 *  - Une semaine sur quatre est une décharge : volume −40 %, intensité maintenue (Pritchard et al. 2015 Strength Cond J 37:72 ;
 *    remodelage du collagène des tendons : Magnusson, Langberg & Kjaer 2010 Nat Rev Rheumatol 6:262).
 *  - Affûtage : volume −50 %, intensité maintenue (Bosquet et al. 2007 Med Sci Sports Exerc 39:1358).
 *  - Jours de test en fin de décharge (jour 5 : front lever, tractions, dips, développé, pompes ; jour 7 : suspension max et
 *    traction lestée), et étalonnage en semaine 1 pour tout max jamais testé avant le début du programme.
 */
object Periodization {
    const val BLOCK_WEEKS = 4
    const val EVERGREEN_WEEKS = 16
    const val DELOAD_VOLUME = 0.6
    const val TAPER_VOLUME = 0.5
    const val WEEKLY_INTENSITY_STEP = 0.025

    val PHASE_RATIOS: List<Pair<Phase, Double>> = listOf(
        Phase.BASE to 0.35,
        Phase.MAX_STRENGTH to 0.35,
        Phase.POWER_ENDURANCE to 0.20,
        Phase.PEAK to 0.10,
    )

    fun allocateWeeks(totalWeeks: Int): Map<Phase, Int> {
        val n = totalWeeks.coerceAtLeast(PHASE_RATIOS.size)
        val raw = PHASE_RATIOS.map { (phase, r) -> phase to n * r }
        val alloc = raw.associate { (phase, v) -> phase to max(1, floor(v).toInt()) }.toMutableMap()
        var diff = n - alloc.values.sum()
        // Arrondi pour que le bruit des flottants ne départage rien ; le tri stable garde l'ordre des phases à reste égal.
        val byFraction = raw.sortedByDescending { (_, v) -> ((v - floor(v)) * 1e6).roundToLong() }.map { it.first }
        var i = 0
        while (diff > 0) {
            val phase = byFraction[i++ % byFraction.size]
            alloc[phase] = alloc.getValue(phase) + 1
            diff--
        }
        while (diff < 0) {
            val phase = alloc.filter { it.value > 1 }.maxBy { it.value }.key
            alloc[phase] = alloc.getValue(phase) - 1
            diff++
        }
        return PHASE_RATIOS.associate { (phase, _) -> phase to alloc.getValue(phase) }
    }

    fun weekIndexOn(profile: UserProfile, epochDay: Long): Int = Math.floorDiv(epochDay - profile.programStartEpochDay, 7L).toInt()

    fun isDeload(weekIndex: Int): Boolean = (weekIndex + 1) % BLOCK_WEEKS == 0

    /** Phase d'une semaine du programme, ou null si elle tombe hors d'un programme à durée fixe. */
    fun phaseForWeek(profile: UserProfile, weekIndex: Int): Phase? {
        if (weekIndex < 0) return null
        return when (profile.programMode) {
            ProgramMode.EVERGREEN -> PHASE_RATIOS[(weekIndex % EVERGREEN_WEEKS) / BLOCK_WEEKS].first

            ProgramMode.FIXED -> {
                var end = 0
                allocateWeeks(profile.programWeeks).entries.firstOrNull { (_, weeks) ->
                    end += weeks
                    weekIndex < end
                }?.key
            }
        }
    }

    fun weeksToShow(profile: UserProfile, today: Long): Int = when (profile.programMode) {
        ProgramMode.FIXED -> profile.programWeeks.coerceAtLeast(PHASE_RATIOS.size)

        ProgramMode.EVERGREEN -> {
            val current = weekIndexOn(profile, today).coerceAtLeast(0)
            (current / EVERGREEN_WEEKS + 2) * EVERGREEN_WEEKS
        }
    }

    fun build(profile: UserProfile, exercises: Map<String, Exercise>, benchmarks: List<Benchmark>, today: Long): List<TrainingWeek> {
        val calibrate = MaxTests.untestedAt(benchmarks, profile.programStartEpochDay)
        return (0 until weeksToShow(profile, today)).map { w -> buildWeek(profile, w, exercises, benchmarks, if (w == 0) calibrate else emptySet()) }
    }

    private fun buildWeek(profile: UserProfile, w: Int, exercises: Map<String, Exercise>, benchmarks: List<Benchmark>, calibrate: Set<MaxTest>): TrainingWeek {
        val phase = phaseForWeek(profile, w) ?: Phase.PEAK
        val weekInBlock = w % BLOCK_WEEKS + 1
        val start = profile.programStartEpochDay + w * 7L
        return TrainingWeek(
            index = w,
            cycle = w / EVERGREEN_WEEKS,
            weekInBlock = weekInBlock,
            phase = phase,
            isDeload = isDeload(w),
            startEpochDay = start,
            days = Sessions.days(
                Sessions.Week(
                    profile, phase, w, weekInBlock, start, { day -> MaxTests.baselineOn(profile, benchmarks, day) },
                    exercises, profile.equipment.toSet(), calibrate,
                ),
            ),
        )
    }
}
