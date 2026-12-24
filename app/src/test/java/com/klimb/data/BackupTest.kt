package com.klimb.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupTest {
    private val profile = UserProfile(
        weightKg = 66.5, climbingDays = 4, disciplines = Discipline.entries, boulderMax = "7A", routeOnsight = "6c",
        weakPoints = listOf(WeakPoint.SLAB, WeakPoint.DYNAMIC), weakPointsCheckedOn = 20_400,
        gymScale = listOf(GymLevel("Rouge", 0xFFFA5252, "6B+"), GymLevel("Bleu foncé", 0xFF1C3FAA, "7A")), gymMax = "Rouge", gymFlash = "Rouge",
    )
    private val backup = KlimbBackup(profile = profile, benchmarks = listOf(Benchmark(3, 20_000, 66.5, mapOf("FINGER" to 12.0))))

    private fun error(text: String) = runCatching { BackupCodec.decode(text) }.exceptionOrNull()

    @Test fun survivesARoundTrip() {
        val decoded = BackupCodec.decode(BackupCodec.encode(backup))
        assertEquals(backup, decoded.backup)
        assertFalse(decoded.fromMango)
    }

    /** Fichier réellement écrit par Mango 1.2 : seule la partie escalade est reprise. */
    @Test fun takesTheClimbingPartOfAMangoBackup() {
        val text = javaClass.getResource("/mango-backup-v3.json")!!.readText()
        val summary = BackupCodec.summary(BackupCodec.decode(text))
        assertEquals(BackupSummary("2026-12-20 18:00", hasProfile = true, benchmarks = 2, fromMango = true), summary)
        val b = BackupCodec.decode(text).backup
        assertEquals(66.5, b.profile!!.weightKg, 0.0)
        assertEquals(listOf(WeakPoint.SLAB, WeakPoint.HEEL_TOE), b.profile!!.weakPoints)
        assertEquals("Rouge", b.profile!!.gymMax)
        assertEquals(mapOf("FINGER" to 12.0, "PULL" to 25.5), b.benchmarks.first().results)
    }

    /** À partir du format 4, Mango range l'escalade dans un objet « climbing » de la même forme qu'avant. */
    @Test fun readsTheClimbingObjectOfNewerMangoBackups() {
        val old = """{"app":"Mango","format":3,"profile":{"weightKg":61.0,"climbingDays":5},"benchmarks":[]}"""
        assertEquals(5, BackupCodec.decode("""{"app":"Mango","format":4,"profile":{"age":30},"climbing":$old}""").backup.profile!!.climbingDays)
        assertTrue(error("""{"app":"Mango","format":4,"profile":{"age":30}}""")!!.message!!.contains("no climbing data"))
    }

    @Test fun upgradesTheFirstMangoFormats() {
        val b = BackupCodec.decode(
            """{"app":"Mango","format":1,"profile":{"goal":"SPORT_CLIMBING","equipment":["PULL_UP_BAR","WEIGHTS"]},
              "benchmarks":[{"id":3,"epochDay":20000,"fingerMaxAddedKg":12.0,"pullUpMaxAddedKg":25.5,"bodyWeightKg":68.0}]}""",
        ).backup
        assertEquals(listOf(Discipline.ROUTES), b.profile!!.disciplines)
        assertEquals(listOf(Equipment.PULL_UP_BAR, Equipment.WEIGHTS, Equipment.DUMBBELLS), b.profile!!.equipment)
        assertEquals(mapOf("FINGER" to 12.0, "PULL" to 25.5), b.benchmarks.single().results)
    }

    @Test fun refusesAnythingElse() {
        listOf("hello", "[]", """{"app":"Other"}""", """{"app":"Klimb","format":99}""").forEach { assertTrue(it, error(it) is IllegalArgumentException) }
    }
}
