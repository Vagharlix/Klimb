package com.klimb.data

import android.content.Context
import androidx.room.withTransaction
import com.klimb.domain.Grades
import com.klimb.domain.GymScale
import com.klimb.domain.Sessions
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Source unique des données. Le programme n'est jamais stocké : les moteurs de `domain` le déduisent de ces données. */
class Repository(private val context: Context, private val db: KlimbDatabase) {
    private val json = Json { ignoreUnknownKeys = true }
    private val seeded = CompletableDeferred<Unit>()
    private val profileDao = db.profileDao()
    private val benchmarkDao = db.benchmarkDao()

    val profile: Flow<UserProfile?> = profileDao.observe()
    val exercises: Flow<List<Exercise>> = db.exerciseDao().observeAll()
    val benchmarks: Flow<List<Benchmark>> = benchmarkDao.observeAll()

    fun today(): Long = LocalDate.now().toEpochDay()

    /**
     * Les exercices sont des données de référence : relus à chaque démarrage pour que les mises à jour atteignent les
     * installations existantes.
     */
    suspend fun seedIfNeeded() = withContext(Dispatchers.IO) {
        try {
            val text = context.assets.open("exercises.json").bufferedReader().use { it.readText() }
            db.exerciseDao().insertAll(json.decodeFromString<List<Exercise>>(text))
            seeded.complete(Unit)
        } catch (e: Exception) {
            seeded.completeExceptionally(e)
            throw e
        }
    }

    // ---------------- Profil ----------------

    suspend fun saveProfile(p: UserProfile) {
        val default = UserProfile()
        profileDao.upsert(
            p.copy(
                programStartEpochDay = if (p.programStartEpochDay == 0L) today() else p.programStartEpochDay,
                programWeeks = p.programWeeks.coerceIn(4, 52),
                climbingDays = p.climbingDays.coerceIn(Sessions.MIN_DAYS, Sessions.MAX_DAYS),
                disciplines = Discipline.entries.filter { it in p.disciplines }.ifEmpty { default.disciplines },
                boulderMax = p.boulderMax.takeIf(Grades::isFont) ?: default.boulderMax,
                boulderFlash = p.boulderFlash.takeIf(Grades::isFont) ?: default.boulderFlash,
                routeMax = p.routeMax.takeIf(Grades::isFrench) ?: default.routeMax,
                routeOnsight = p.routeOnsight.takeIf(Grades::isFrench) ?: default.routeOnsight,
                weakPoints = p.weakPoints.distinct(),
                weakPointsEveryWeeks = p.weakPointsEveryWeeks.coerceIn(2, 12),
            ).withGymScale(),
        )
    }

    /**
     * L'échelle de la salle, nettoyée : niveaux nommés avec un départ en Font, du plus facile au plus dur, sans doublon. À partir
     * de deux niveaux, le max et le flash sont des niveaux et les cotations Font en découlent (le pan et les autres calculs
     * continuent donc de marcher) ; sinon l'échelle est abandonnée et on reste en Font.
     */
    private fun UserProfile.withGymScale(): UserProfile {
        val levels = gymScale.map { it.copy(name = it.name.trim()) }
            .filter { it.name.isNotEmpty() && Grades.isFont(it.fromFont) }
            .distinctBy { it.name.lowercase() }
        val scale = GymScale(levels)
        if (!scale.isUsable) return copy(gymScale = emptyList(), gymMax = "", gymFlash = "")
        val max = scale.indexOf(gymMax).takeIf { it >= 0 } ?: scale.levelOf(boulderMax)
        val flash = (scale.indexOf(gymFlash).takeIf { it >= 0 } ?: scale.levelOf(boulderFlash)).coerceAtMost(max)
        return copy(
            gymScale = scale.levels,
            gymMax = scale.levels[max].name,
            gymFlash = scale.levels[flash].name,
            boulderMax = scale.font(max),
            boulderFlash = scale.font(flash),
        )
    }

    private suspend fun requireProfile() = profileDao.get() ?: throw IllegalStateException("Create your profile first")

    /** Le matériel peut changer à tout moment ; le programme en est déduit à la volée. */
    suspend fun updateEquipment(equipment: Collection<Equipment>) = profileDao.upsert(requireProfile().copy(equipment = Equipment.entries.filter { it in equipment }))

    /** Points faibles revus aujourd'hui : les blocs technique suivent la nouvelle liste, le prochain bilan se compte d'aujourd'hui. */
    suspend fun updateWeakPoints(weakPoints: List<WeakPoint>) = profileDao.upsert(requireProfile().copy(weakPoints = weakPoints.distinct(), weakPointsCheckedOn = today()))

    /** Résultats d'un jour de test (par clé) ; le programme s'adapte dès le lendemain. Ceux d'un même jour sont fusionnés. */
    suspend fun addBenchmark(results: Map<String, Double>) {
        val p = requireProfile()
        require(results.isNotEmpty()) { "Enter at least one result" }
        val today = today()
        val sameDay = benchmarkDao.getAll().lastOrNull { it.epochDay == today }
        if (sameDay != null) {
            benchmarkDao.update(sameDay.copy(results = sameDay.results + results, bodyWeightKg = p.weightKg))
        } else {
            benchmarkDao.insert(Benchmark(epochDay = today, bodyWeightKg = p.weightKg, results = results))
        }
    }

    // ---------------- Sauvegarde ----------------

    /** Tout ce que couvre une sauvegarde ; émet à chaque changement (alimente l'enregistrement automatique). */
    val backupChanges: Flow<Unit> = combine(profile, benchmarks) { _, _ -> }

    suspend fun createBackup(): KlimbBackup = withContext(Dispatchers.IO) {
        KlimbBackup(
            appVersion = appVersion(),
            createdAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")),
            profile = profileDao.get(),
            benchmarks = benchmarkDao.getAll(),
        )
    }

    private fun appVersion(): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
    } catch (e: Exception) {
        ""
    }

    /** Remplace le profil et les résultats de tests par ceux d'une sauvegarde. */
    suspend fun restore(b: KlimbBackup) = withContext(Dispatchers.IO) {
        seeded.await()
        db.withTransaction {
            benchmarkDao.clear()
            benchmarkDao.insertAll(b.benchmarks.map { it.copy(id = 0) })
            // Nettoyé comme un enregistrement normal : un fichier modifié à la main ne laisse pas un profil impossible.
            b.profile?.let { saveProfile(it) }
        }
    }
}
