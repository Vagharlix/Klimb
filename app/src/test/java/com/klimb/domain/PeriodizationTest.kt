package com.klimb.domain

import com.klimb.data.Benchmark
import com.klimb.data.Equipment
import com.klimb.data.ProgramMode
import com.klimb.data.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PeriodizationTest {
    private val exercises = ExerciseLibrary.byId
    private val profile = UserProfile(
        weightKg = 70.0,
        fingerMaxAddedKg = 20.0,
        pullUpMaxAddedKg = 30.0,
        programStartEpochDay = LocalDate.of(2026, 1, 5).toEpochDay(),
    )

    @Test fun phaseRatios() {
        assertEquals(listOf(4, 4, 3, 1), Periodization.allocateWeeks(12).values.toList())
        assertEquals(listOf(2, 2, 1, 1), Periodization.allocateWeeks(6).values.toList())
        assertEquals(listOf(9, 8, 5, 2), Periodization.allocateWeeks(24).values.toList())
        listOf(4, 5, 7, 9, 16, 30, 52).forEach { assertEquals(it, Periodization.allocateWeeks(it).values.sum()) }
    }

    @Test fun fixedScheduleHasDeloadsAndBenchmarks() {
        val p = profile.copy(programMode = ProgramMode.FIXED, programWeeks = 12)
        val weeks = Periodization.build(p, exercises, emptyList(), p.programStartEpochDay)
        assertEquals(12, weeks.size)
        weeks.forEach { w ->
            assertEquals(7, w.days.size)
            assertEquals((w.index + 1) % 4 == 0, w.isDeload)
            assertEquals(w.isDeload, w.days[6].isBenchmark)
        }
        assertEquals(Phase.BASE, weeks[0].phase)
        assertEquals(Phase.PEAK, weeks[11].phase)
        // Force max : 3-4 suspensions max (Lattice) avant les blocs limites.
        val maxHangsW3 = weeks[6].days[0].items.first { it.exercise.id == "fb_max_hangs_10s" }
        assertEquals(4, maxHangsW3.sets)
        assertTrue(maxHangsW3.intensity!! in 0.80..0.90)
        // Décharge : grimpe facile seulement (ni suspensions max, ni blocs limites, ni pan) et −40 % de séries en renfo.
        val deload = weeks[7]
        assertTrue(deload.days.flatMap { it.items }.none { it.exercise.id in setOf("fb_max_hangs_10s", "climb_limit_bouldering", "climb_board_session") })
        assertTrue(deload.days.filter { it.kind == SessionKind.EASY }.size == p.climbingDays - 1) // un jour de grimpe est devenu un jour de test
        val ohp = { w: Int -> weeks[w].days[1].items.first { it.exercise.id == "push_ohp" } }
        assertEquals(4, ohp(6).sets)
        assertEquals(2, ohp(7).sets)
        assertEquals(ohp(6).intensity!!, ohp(7).intensity!!, 1e-9)
    }

    @Test fun repeatersMatchProtocol() {
        val w = Periodization.build(profile, exercises, emptyList(), profile.programStartEpochDay)[1]
        val rep = w.days[0].items.first { it.exercise.id == "fb_repeaters_73" }
        assertEquals(6, rep.reps)
        assertEquals(7, rep.workSec)
        assertEquals(3, rep.repRestSec)
        assertEquals(180, rep.setRestSec)
        assertTrue(rep.intensity!! in 0.60..0.70)
        val intervals = Timers.intervals(rep)
        assertEquals(rep.sets * rep.reps, intervals.count { it.isWork })
    }

    @Test fun benchmarkUpdatesNextBlockOnly() {
        val start = profile.programStartEpochDay
        val bench = Benchmark(epochDay = start + 27, bodyWeightKg = 70.0, results = mapOf("FINGER" to 30.0, "PULL" to 40.0))
        val weeks = Periodization.build(profile, exercises, listOf(bench), start)
        fun load(w: Int) = weeks[w].days[0].items.first { it.exercise.category.name == "FINGERBOARD" }.loadText
        assertEquals(-13.5, Loads.targetAddedKg(0.625, 70.0, 20.0), 0.0)
        // Rien n'était testé avant le début : la semaine 1 ouvre par l'étalonnage.
        assertTrue(weeks[0].days[0].isBenchmark)
        // Semaine 2 : 65 % de (70 + 20) − 70 = −11,5 kg (estimation du profil).
        assertTrue(load(1), load(1).startsWith("BW − 11.5"))
        // La semaine 3 du bloc 1 suit encore l'ancien max : 67,5 % de 90 − 70 = −9,25 → −9.
        assertTrue(load(2), load(2).startsWith("BW − 9 "))
        // Le bloc 2 (force max, suspensions à 82,5 %) suit le nouveau test de 30 kg : 0,825 × 100 − 70 = 12,5.
        assertTrue(load(4), load(4).startsWith("BW + 12.5"))
    }

    @Test fun evergreenCyclesSixteenWeeks() {
        val weeks = Periodization.build(profile, exercises, emptyList(), profile.programStartEpochDay)
        assertEquals(32, weeks.size)
        assertEquals(Phase.BASE, weeks[16].phase)
        assertEquals(Phase.POWER_ENDURANCE, weeks[8].phase)
        assertEquals(Phase.PEAK, weeks[12].phase)
    }

    @Test fun guidedSessionChainsExercisesWithSetUpBreaks() {
        val day = weeksWith(Equipment.DEFAULT)[5].days[0] // Force max, jour 1
        val all = Timers.sessionIntervals(day.items)
        val timed = day.items.filter { it.isTimed }
        assertEquals(1, all.count { it.label == "GET READY" })
        assertEquals(timed.size - 1, all.count { it.label == "SET UP" && it.seconds == 60 })
        assertEquals(timed.sumOf { p -> Timers.intervals(p).count { it.isWork } }, all.count { it.isWork })
        val hang = day.items.first { it.exercise.id == "fb_max_hangs_10s" }
        assertEquals("HANG", Timers.intervals(hang)[1].label)
        assertEquals("+6.5 kg", hang.load) // 85 % de (70 + 20) − 70
        assertTrue(Timers.estimateMinutes(day.items) in 90..150)
    }

    // ---------- Matériel ----------

    private fun weeksWith(equipment: List<Equipment>) = Periodization.build(profile.copy(equipment = equipment), exercises, emptyList(), profile.programStartEpochDay)

    @Test fun substitutionChainsReferenceRealExercises() {
        Prescriber.SUBSTITUTES.forEach { (id, subs) ->
            assertNotNull(id, exercises[id])
            subs.forEach { assertNotNull("$id -> $it", exercises[it]) }
        }
    }

    @Test fun missingHangboardFallsBackToEdgeLiftsThenClimbing() {
        val noBoard = Equipment.DEFAULT - Equipment.FINGERBOARD
        val maxStrengthDay1 = weeksWith(noBoard)[5].days[0].items
        assertTrue(maxStrengthDay1.none { it.exercise.requires.flatten().contains(Equipment.FINGERBOARD) })
        val sub = maxStrengthDay1.first { it.substitutedFor == "Max Hangs 10 s (20 mm)" }
        assertEquals("climb_limit_bouldering", sub.exercise.id)

        // L'échauffement sur poutre passe sur les prises du mur.
        assertEquals("warm_wall_hangs", maxStrengthDay1.first { it.substitutedFor == "Hangboard Warm-up Ladder (8 min)" }.exercise.id)

        val withEdge = weeksWith(noBoard + Equipment.LIFTING_EDGE)[5].days[0].items
        assertEquals("fb_edge_lift_max", withEdge.first { it.substitutedFor == "Max Hangs 10 s (20 mm)" }.exercise.id)
        // Sans poutre, le test de suspension disparaît du jour de test ; celui de traction reste.
        assertEquals(listOf("bench_pullup_1rm"), weeksWith(noBoard)[3].days[6].items.filter { it.section == Section.TEST }.map { it.exercise.id })
    }

    @Test fun bodyweightOnlyStillProducesAFullPlan() {
        val weeks = weeksWith(emptyList())
        weeks.forEach { w ->
            w.days.forEach { d ->
                d.items.forEach { assertTrue(it.exercise.id, it.exercise.isAvailable(emptyList())) }
                if (d.dayNumber < 7) assertTrue("week ${w.index} day ${d.dayNumber}", d.items.isNotEmpty())
            }
            assertTrue(w.days[6].isRest) // aucun test possible sans matériel
        }
        assertTrue(weeks[0].days[0].items.any { it.exercise.category.name == "PULL" })
    }

    @Test fun hangLoadsAdaptWithoutWeights() {
        val noWeights = Equipment.DEFAULT - Equipment.WEIGHTS
        val hang = weeksWith(noWeights)[5].days[0].items.first { it.exercise.id == "fb_max_hangs_10s" }
        assertTrue(hang.loadText, hang.loadText.startsWith("Bodyweight"))
        assertEquals("pull_bodyweight_tempo", weeksWith(noWeights)[5].days[0].items.first { it.exercise.category.name == "PULL" }.exercise.id)
    }

    @Test fun dayTitlesReflectActualContent() {
        assertEquals("Max strength · limit bouldering", weeksWith(Equipment.DEFAULT)[1].days[0].title)
        assertEquals("Technique & volume", weeksWith(Equipment.DEFAULT)[1].days[2].title)
        assertEquals("Flexibility & mobility", weeksWith(Equipment.DEFAULT)[0].days[5].title)
        assertEquals("Power · board", weeksWith(Equipment.DEFAULT)[5].days[4].title)
        assertEquals("Power · steep bouldering", weeksWith(Equipment.DEFAULT - Equipment.TRAINING_BOARD)[5].days[4].title)
        val noWall = weeksWith(Equipment.DEFAULT - Equipment.BOULDER_WALL - Equipment.ROPE_WALL)
        assertTrue(noWall.flatMap { it.days }.none { d -> d.items.any { it.exercise.id.startsWith("climb_") } })
        assertTrue(noWall.flatMap { it.days }.none { it.title.contains("bouldering") || it.title.contains("Technique") })
    }
}
