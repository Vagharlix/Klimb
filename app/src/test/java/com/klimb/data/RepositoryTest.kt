package com.klimb.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Le dépôt sur une vraie base SQLite : ce que Room, ses convertisseurs et les transactions font des données. */
@RunWith(AndroidJUnit4::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@Config(sdk = [34])
class RepositoryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val db = Room.inMemoryDatabaseBuilder(context, KlimbDatabase::class.java).build()
    private val repo = Repository(context, db)

    @After fun close() = db.close()

    @Test fun aMangoBackupBecomesTheAthletesData() = runBlocking {
        repo.seedIfNeeded()
        repo.saveProfile(UserProfile(weightKg = 90.0))
        repo.addBenchmark(mapOf("FINGER" to 1.0))
        val mango = BackupCodec.decode(javaClass.getResource("/mango-backup-v3.json")!!.readText()).backup
        repo.restore(mango)
        assertEquals(mango.profile, repo.profile.first())
        assertEquals(mango.benchmarks.map { it.results }, repo.benchmarks.first().map { it.results })
        assertEquals(mango.profile, repo.createBackup().profile)
    }

    @Test fun savingCleansTheGymScaleAndDerivesFontGrades() = runBlocking {
        val levels = listOf(GymLevel("White", 0, "7B+"), GymLevel(" Red ", 0, "6B+"), GymLevel("red", 0, "7A"), GymLevel("", 0, "4"))
        repo.saveProfile(UserProfile(gymScale = levels, gymMax = "Red", gymFlash = "White", climbingDays = 9))
        val p = repo.profile.first()!!
        assertEquals(listOf("Red", "White"), p.gymScale.map { it.name })
        // Le flash ne dépasse jamais le max.
        assertEquals("Red" to "Red", p.gymMax to p.gymFlash)
        assertEquals("6C+", p.boulderMax)
        assertEquals(5, p.climbingDays)
        assertTrue(p.programStartEpochDay > 0)
    }

    @Test fun resultsOfTheSameDayAreMerged() = runBlocking {
        repo.saveProfile(UserProfile())
        repo.addBenchmark(mapOf("FINGER" to 10.0))
        repo.addBenchmark(mapOf("PULL" to 20.0))
        assertEquals(mapOf("FINGER" to 10.0, "PULL" to 20.0), repo.benchmarks.first().single().results)
    }
}
