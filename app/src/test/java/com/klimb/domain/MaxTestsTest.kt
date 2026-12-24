package com.klimb.domain

import com.klimb.data.Benchmark
import com.klimb.data.Equipment
import com.klimb.data.ExerciseCategory
import com.klimb.data.ProgramMode
import com.klimb.data.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MaxTestsTest {
    private val exercises = ExerciseLibrary.byId
    private val start = LocalDate.of(2026, 11, 2).toEpochDay()
    private val profile = UserProfile(
        weightKg = 70.0,
        fingerMaxAddedKg = 20.0,
        pullUpMaxAddedKg = 20.0,
        programMode = ProgramMode.EVERGREEN,
        programStartEpochDay = start,
    )
    private val allTested = Benchmark(epochDay = start - 3, bodyWeightKg = 70.0, results = MaxTest.entries.associate { it.key to 10.0 })

    private fun weeks(benchmarks: List<Benchmark>, equipment: List<Equipment> = Equipment.DEFAULT) =
        Periodization.build(profile.copy(equipment = equipment), exercises, benchmarks, start)

    private fun ids(d: TrainingDay) = d.items.map { it.exercise.id }
    private fun tests(d: TrainingDay) = d.items.filter { it.section == Section.TEST }.map { it.exercise.id }

    @Test fun everyTestHasItsExercise() {
        MaxTest.entries.forEach { t ->
            assertNotNull(t.testId, exercises[t.testId])
            assertEquals(ExerciseCategory.BENCHMARK, exercises.getValue(t.testId).category)
        }
        // Chaque exercice chargé suit un max testé.
        listOf("push_dips", "push_ohp", "push_deficit_pushups", "push_pike_pushups", "pull_bodyweight_tempo", "core_front_lever_tuck", "core_front_lever_adv")
            .forEach { assertNotNull(it, MaxTest.forBasis(exercises.getValue(it).loadBasis)) }
    }

    @Test fun repMaxSetsEstimateTheOneRepMax() {
        // Epley : 50 kg × 5 ≈ 58,3 kg ; dips +10 kg × 5 à 70 kg de poids de corps ≈ 93,3 kg au total → +23,5 kg.
        assertEquals(58.5, MaxTests.press1RM(50.0, 5), 0.0)
        assertEquals(23.5, MaxTests.dipAdded1RM(10.0, 5, 70.0), 0.0)
        assertEquals(40.0, MaxTests.press1RM(40.0, 1), 0.0)
        // Les longues séries sont plafonnées à 10 répétitions (les équations tiennent jusque-là).
        assertEquals(MaxTests.press1RM(40.0, 10), MaxTests.press1RM(40.0, 25), 0.0)
    }

    @Test fun deloadWeeksEndWithTwoTestDays() {
        weeks(listOf(allTested)).filter { it.isDeload }.forEach { w ->
            assertEquals(
                listOf("warm_general", "warm_shoulders", "bench_front_lever_hold", "bench_pullup_max", "bench_dip_rm", "bench_press_rm", "bench_pushup_max", "mob_doorway_pec"),
                ids(w.days[4]),
            )
            assertTrue(w.days[4].isBenchmark)
            assertEquals(listOf("bench_max_hang_5s", "bench_pullup_1rm"), tests(w.days[6]))
            // Les doigts se testent après un échauffement complet : poutre et grimpe facile.
            assertEquals(listOf("warm_general", "warm_shoulders", "warm_hangboard_ladder", "climb_easy_ladder"), ids(w.days[6]).take(4))
        }
        // Les semaines ordinaires n'ont pas de test.
        weeks(listOf(allTested)).filter { !it.isDeload }.forEach { w -> assertTrue(w.days.none { it.isBenchmark }) }
    }

    @Test fun firstWeekCalibratesWhatWasNeverTested() {
        val fresh = weeks(emptyList())[0]
        assertEquals(listOf("bench_max_hang_5s", "bench_pullup_1rm"), tests(fresh.days[0]))
        assertTrue(fresh.days[3].isBenchmark)
        assertTrue("bench_dip_rm" in ids(fresh.days[3]))
        // Seuls les tests manquants sont étalonnés ; si tout est testé, la semaine 1 est normale.
        val onlyFingers = weeks(listOf(Benchmark(epochDay = start - 10, bodyWeightKg = 70.0, results = mapOf("FINGER" to 15.0, "PULL" to 25.0))))[0]
        assertFalse(onlyFingers.days[0].isBenchmark)
        assertTrue(onlyFingers.days[3].isBenchmark)
        assertTrue(weeks(listOf(allTested))[0].days.none { it.isBenchmark })
        // Enregistrer l'étalonnage ne le fait pas disparaître de la semaine 1.
        val calibrated = weeks(listOf(Benchmark(epochDay = start, bodyWeightKg = 70.0, results = mapOf("FINGER" to 15.0))))[0]
        assertTrue(calibrated.days[0].isBenchmark)
    }

    @Test fun resultsDriveLoadsRepsAndHoldsFromTheNextDay() {
        val test = Benchmark(
            epochDay = start + 3,
            bodyWeightKg = 70.0,
            results = mapOf("DIP" to 20.0, "PUSHUP_REPS" to 30.0, "PULLUP_REPS" to 12.0, "FRONT_LEVER" to 20.0, "PRESS" to 50.0, "FINGER" to 20.0, "PULL" to 20.0),
        )
        val w = weeks(listOf(test))
        fun item(week: Int, day: Int, id: String) = w[week].days[day].items.first { it.exercise.id == id }
        // Avant le test : pas de max de dips, donc dosage à l'effort.
        assertTrue(item(0, 1, "push_deficit_pushups").reps == exercises.getValue("push_deficit_pushups").reps)
        // Semaine 2 (base) : pompes à 50 % de 30, dips à 75 % de (70 + 20) − 70, front lever groupé à 60 % de 20 s.
        assertEquals(15, item(1, 1, "push_deficit_pushups").reps)
        assertEquals("BW − 2.5 kg assist · 75%", item(1, 1, "push_dips").loadText)
        assertEquals(12, item(1, 1, "core_front_lever_tuck").workSec)
        // Phase de force : développé à 72,5 % du 1RM de 50 kg la première semaine → 36 kg.
        assertTrue(item(4, 1, "push_ohp").loadText, item(4, 1, "push_ohp").loadText.startsWith("≈ 36 kg"))
        // Sans lest, les tractions lentes font la moitié du max de répétitions.
        val noWeights = weeks(listOf(test), Equipment.DEFAULT - Equipment.WEIGHTS)
        assertEquals(6, noWeights[1].days[0].items.first { it.exercise.id == "pull_bodyweight_tempo" }.reps)
    }

    @Test fun thePressNeedsDumbbellsOrABarbell() {
        assertEquals(listOf(listOf(Equipment.DUMBBELLS)), exercises.getValue("push_ohp").requires)
        assertEquals(listOf(listOf(Equipment.DUMBBELLS)), exercises.getValue("bench_press_rm").requires)
        // Sans haltères : les pompes piquées remplacent le développé, et son test disparaît.
        val noDumbbells = weeks(listOf(allTested), Equipment.DEFAULT - Equipment.DUMBBELLS)
        val press = noDumbbells[4].days[1].items.first { it.substitutedFor == "Overhead Press" }
        assertEquals("push_pike_pushups", press.exercise.id)
        assertFalse("bench_press_rm" in ids(noDumbbells[3].days[4]))
        assertTrue("bench_dip_rm" in ids(noDumbbells[3].days[4]))
    }

    @Test fun antagonistsAreInEveryWeek() {
        weeks(listOf(allTested)).take(16).filter { !it.isDeload }.forEach { w ->
            val all = w.days.flatMap { ids(it) }
            assertTrue(w.index.toString(), all.count { exercises.getValue(it).category == ExerciseCategory.PUSH } >= 3)
            assertTrue("push_finger_extensions" in all)
            assertTrue("mob_band_external_rotation" in all)
        }
    }

    @Test fun testSummariesReadAsAttempts() {
        val day7 = weeks(listOf(allTested))[3].days[6]
        assertEquals("Up to 5 attempts · rest 3:00", day7.items.first { it.section == Section.TEST }.summary)
        assertEquals("1 all-out set", weeks(listOf(allTested))[3].days[4].items.first { it.exercise.id == "bench_pushup_max" }.summary)
    }
}
