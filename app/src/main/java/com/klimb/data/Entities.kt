package com.klimb.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

enum class ProgramMode { FIXED, EVERGREEN }

enum class ExerciseCategory(val label: String) {
    WARM_UP("Warm-up"),
    TECHNIQUE("Technique"),
    COOL_DOWN("Cool-down"),
    RECOVERY("Recovery"),
    FINGERBOARD("Fingerboard"),
    CLIMBING("Climbing"),
    PULL("Pull"),
    PUSH("Push / Antagonist"),
    CORE("Core"),
    MOBILITY_LOWER("Lower-Body Mobility"),
    MOBILITY_UPPER("Shoulder Health"),
    BENCHMARK("Test"),
    ;

    val isMobility: Boolean get() = this == MOBILITY_LOWER || this == MOBILITY_UPPER
}

enum class Equipment(val label: String) {
    FINGERBOARD("Hangboard / fingerboard"),
    LIFTING_EDGE("No-hang lifting edge / block"),
    BOULDER_WALL("Bouldering wall"),
    ROPE_WALL("Rope / lead wall"),
    TRAINING_BOARD("Training board (Kilter, Moon, Tension…)"),
    CAMPUS_BOARD("Campus board"),
    PULL_UP_BAR("Pull-up bar / hangboard jugs"),
    RINGS("Gymnastic rings"),
    DIP_BARS("Dip bars / parallettes"),
    WEIGHTS("Weight belt / plates (weighted pull-ups, dips, hangs)"),
    DUMBBELLS("Dumbbells / barbell (overhead press, wrist curls)"),
    BENCH("Flat bench"),
    RESISTANCE_BAND("Resistance bands"),
    ;

    companion object {
        /** Une salle d'escalade classique : tout sauf le bloc de préhension, plus rare. */
        val DEFAULT: List<Equipment> = entries - LIFTING_EDGE
    }
}

/** Ce que le grimpeur pratique ; quand les deux sont cochés, force et puissance en bloc, endurance en voie. */
enum class Discipline(val label: String) {
    BOULDER("Bouldering"),
    ROUTES("Routes"),
}

/**
 * Les techniques à travailler. La première est le fil rouge de tous les blocs technique jusqu'au bilan suivant ; les
 * autres tournent dans les exercices d'échauffement. [routes] = proposé seulement à qui grimpe en voie.
 */
enum class WeakPoint(val label: String, val routes: Boolean = false) {
    FOOTWORK("Precise footwork"),
    SLAB("Slab & smearing"),
    STEEP("Steep terrain & body tension"),
    BODY_POSITION("Body positioning"),
    HEEL_TOE("Heel & toe hooks"),
    DYNAMIC("Dynamic moves"),
    CRIMPS("Crimps"),
    SLOPERS("Slopers"),
    COMPRESSION("Pinches & compression"),
    HIGH_STEPS("High steps & rock-overs"),
    MANTLES("Mantles & top-outs"),
    READING("Reading & flashing"),
    RESTING("Resting & shaking out", routes = true),
    CLIPPING("Clipping & pacing", routes = true),
    COMMITMENT("Commitment & lead falls", routes = true),
}

/**
 * Un niveau de l'échelle de bloc propre à une salle (souvent une couleur), du plus facile au plus dur. [fromFont] est la
 * cotation Font où il commence : c'est elle qui permet de traduire les cotations des séances dans les niveaux de la salle.
 */
@Serializable
data class GymLevel(val name: String, val color: Long, val fromFont: String)

/**
 * D'où vient la charge d'un exercice, à partir des max testés. FINGER/PULL/DIP 1RM : pourcentage de la charge totale
 * (poids du corps + lest) ; PRESS_1RM : du poids soulevé ; PULLUP_REPS / PUSHUP_REPS : une part du max de répétitions ;
 * FL_HOLD : une part du temps max de front lever.
 */
enum class LoadBasis { FINGER_1RM, PULL_1RM, DIP_1RM, PRESS_1RM, PULLUP_REPS, PUSHUP_REPS, FL_HOLD, BODYWEIGHT, RPE, NONE }

/** Le grimpeur : ce dont découlent chaque séance, chaque charge et chaque cotation. */
@Serializable
@Entity(tableName = "user_profile")
data class UserProfile(
    @PrimaryKey val id: Int = 1,
    val weightKg: Double = 70.0,
    /** Lest (kg) au 1RM sur réglette de 20 mm ; négatif = allégé. */
    val fingerMaxAddedKg: Double = 10.0,
    /** Lest (kg) au 1RM de traction ; négatif = allégé. */
    val pullUpMaxAddedKg: Double = 20.0,
    val programMode: ProgramMode = ProgramMode.EVERGREEN,
    val programWeeks: Int = 12,
    val programStartEpochDay: Long = 0,
    /** Ce que possède la salle ; le programme s'adapte dès que ça change. */
    val equipment: List<Equipment> = Equipment.DEFAULT,
    /** Séances de grimpe par semaine (2 à 5) ; les autres jours ont des séances plus courtes de renfo, récup ou mobilité. */
    val climbingDays: Int = 3,
    val disciplines: List<Discipline> = listOf(Discipline.BOULDER),
    /** Bloc le plus dur enchaîné récemment et le plus dur flashé, échelle de Fontainebleau (« 6B+ »). */
    val boulderMax: String = "6B+",
    val boulderFlash: String = "6A+",
    /** Voie la plus dure enchaînée récemment et la plus dure à vue, échelle française (« 6c »). */
    val routeMax: String = "6c",
    val routeOnsight: String = "6b",
    /** Techniques à travailler, la principale en premier. */
    val weakPoints: List<WeakPoint> = emptyList(),
    /** Jour du dernier bilan des points faibles (0 = jamais) et fréquence à laquelle Klimb le redemande. */
    val weakPointsCheckedOn: Long = 0,
    val weakPointsEveryWeeks: Int = 4,
    /** L'échelle de bloc propre à la salle (couleurs…), du plus facile au plus dur ; vide = cotations Font. */
    val gymScale: List<GymLevel> = emptyList(),
    /** Niveau max et niveau flashé sur cette échelle (noms) ; boulderMax / boulderFlash en découlent. */
    val gymMax: String = "",
    val gymFlash: String = "",
)

@Serializable
@Entity(tableName = "exercises")
data class Exercise(
    @PrimaryKey val id: String,
    val name: String,
    val category: ExerciseCategory,
    val description: String,
    val cues: List<String> = emptyList(),
    val sets: Int,
    val reps: Int,
    val workSec: Int = 0,
    val repRestSec: Int = 0,
    val setRestSec: Int = 0,
    /** Fraction du 1RM de la charge totale (poids du corps + lest). */
    val intensity: Double? = null,
    val loadBasis: LoadBasis = LoadBasis.NONE,
    /** Matériel nécessaire : chaque groupe doit être couvert par au moins un élément (ex. [[BOULDER_WALL, ROPE_WALL]]). */
    val requires: List<List<Equipment>> = emptyList(),
    val source: String = "",
    /** Durée prévue d'un bloc libre (grimpe facile, technique…) ; 0 = chronométré par séries et repos. */
    val minutes: Int = 0,
    /** Consignes étape par étape ; [com.klimb.domain.SessionSteps] peut les personnaliser (cotations, points faibles). */
    val steps: List<String> = emptyList(),
) {
    fun isAvailable(equipment: Collection<Equipment>): Boolean = requires.all { group -> group.any { it in equipment } }
}

@Serializable
@Entity(tableName = "benchmarks")
data class Benchmark(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val epochDay: Long,
    val bodyWeightKg: Double,
    /** Résultats des tests du jour, par clé de [com.klimb.domain.MaxTest] (kg de lest, kg, répétitions ou secondes). */
    val results: Map<String, Double> = emptyMap(),
)
