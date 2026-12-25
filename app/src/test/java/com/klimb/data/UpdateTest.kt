package com.klimb.data

import android.app.Application
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.SQLiteMode

/** Une base réellement écrite par la 1.0.0 s'ouvre toujours, avec ses données : ce qu'une mise à jour de Room pourrait casser. */
@RunWith(AndroidJUnit4::class)
@SQLiteMode(SQLiteMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class)
class UpdateTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test fun anUpdateKeepsTheDataOfTheFirstVersion() = runBlocking {
        val file = context.getDatabasePath("klimb.db").apply { parentFile!!.mkdirs() }
        SQLiteDatabase.openOrCreateDatabase(file, null).use { old ->
            javaClass.getResource("/klimb-1.0.0.sql")!!.readText().lines().filter { it.isNotBlank() }.forEach(old::execSQL)
            old.version = 1
        }
        val db = KlimbDatabase.create(context)
        val repo = Repository(context, db)
        repo.seedIfNeeded()
        val p = repo.profile.first()!!
        assertEquals(70.0, p.weightKg, 0.0)
        assertEquals(Discipline.entries, p.disciplines)
        assertEquals(listOf(WeakPoint.SLAB, WeakPoint.DYNAMIC), p.weakPoints)
        assertEquals(listOf("Yellow", "Green", "Blue", "Red", "Dark blue", "White"), p.gymScale.map { it.name })
        assertEquals("Red" to "Blue", p.gymMax to p.gymFlash)
        assertEquals(listOf(20_767L, 20_795L, 20_797L, 20_812L), repo.benchmarks.first().map { it.epochDay })
        assertEquals(mapOf("FINGER" to 18.0, "PULL" to 22.5), repo.benchmarks.first()[2].results)
        db.close()
    }
}
