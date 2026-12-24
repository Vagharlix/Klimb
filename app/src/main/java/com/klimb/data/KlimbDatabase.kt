package com.klimb.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.Update
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Dao
interface ProfileDao {
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observe(): Flow<UserProfile?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun get(): UserProfile?

    @Upsert
    suspend fun upsert(profile: UserProfile)
}

@Dao
interface ExerciseDao {
    @Query("SELECT * FROM exercises")
    fun observeAll(): Flow<List<Exercise>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(exercises: List<Exercise>)
}

@Dao
interface BenchmarkDao {
    @Query("SELECT * FROM benchmarks ORDER BY epochDay")
    fun observeAll(): Flow<List<Benchmark>>

    @Query("SELECT * FROM benchmarks ORDER BY epochDay")
    suspend fun getAll(): List<Benchmark>

    @Insert
    suspend fun insert(benchmark: Benchmark)

    @Insert
    suspend fun insertAll(benchmarks: List<Benchmark>)

    @Update
    suspend fun update(benchmark: Benchmark)

    @Query("DELETE FROM benchmarks")
    suspend fun clear()
}

class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter fun fromStrings(v: List<String>): String = json.encodeToString(v)

    @TypeConverter fun toStrings(v: String): List<String> = json.decodeFromString(v)

    @TypeConverter fun fromEquipment(v: List<Equipment>): String = json.encodeToString(v)

    @TypeConverter fun toEquipment(v: String): List<Equipment> = json.decodeFromString(v)

    @TypeConverter fun fromRequirements(v: List<List<Equipment>>): String = json.encodeToString(v)

    @TypeConverter fun toRequirements(v: String): List<List<Equipment>> = json.decodeFromString(v)

    @TypeConverter fun fromResults(v: Map<String, Double>): String = json.encodeToString(v)

    @TypeConverter fun toResults(v: String): Map<String, Double> = json.decodeFromString(v)

    @TypeConverter fun fromDisciplines(v: List<Discipline>): String = json.encodeToString(v)

    @TypeConverter fun toDisciplines(v: String): List<Discipline> = json.decodeFromString(v)

    @TypeConverter fun fromWeakPoints(v: List<WeakPoint>): String = json.encodeToString(v)

    @TypeConverter fun toWeakPoints(v: String): List<WeakPoint> = json.decodeFromString(v)

    @TypeConverter fun fromGymScale(v: List<GymLevel>): String = json.encodeToString(v)

    @TypeConverter fun toGymScale(v: String): List<GymLevel> = json.decodeFromString(v)
}

@Database(entities = [UserProfile::class, Exercise::class, Benchmark::class], version = 1, exportSchema = false)
@TypeConverters(Converters::class)
abstract class KlimbDatabase : RoomDatabase() {
    abstract fun profileDao(): ProfileDao
    abstract fun exerciseDao(): ExerciseDao
    abstract fun benchmarkDao(): BenchmarkDao

    companion object {
        // Pas de repli destructif : une migration oubliée doit se voir, jamais effacer un historique d'entraînement.
        fun create(context: Context): KlimbDatabase = Room.databaseBuilder(context, KlimbDatabase::class.java, "klimb.db").build()
    }
}
