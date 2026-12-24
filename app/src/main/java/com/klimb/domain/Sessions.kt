package com.klimb.domain

import com.klimb.data.Discipline
import com.klimb.data.Equipment
import com.klimb.data.Exercise
import com.klimb.data.UserProfile
import com.klimb.data.WeakPoint

/** Place d'un bloc dans la séance ; l'écran de séance regroupe les blocs sous ces titres. */
enum class Section(val label: String) {
    WARM_UP("Warm-up"),
    TECHNIQUE("Technique"),
    MAIN("Main set"),
    STRENGTH("Strength"),
    TEST("Tests"),
    MOBILITY("Mobility"),
    COOL_DOWN("Cool-down"),
}

/**
 * Types de séance. Celles de grimpe durent de 1 h 30 à 2 h 30, surtout sur le mur ; les autres jours ont du renfo, de la
 * récup ou de la mobilité, une heure au plus.
 */
enum class SessionKind(val climbing: Boolean, val hard: Boolean = false) {
    /** Force max : poutre, bloc limite, tractions lestées. */
    STRENGTH(true, hard = true),

    /** Technique sur le point faible principal, puis volume. */
    SKILL(true),

    /** Pan (ou bloc limite en dévers), campus dans la phase puissance ; en voie, une pyramide. */
    POWER(true, hard = true),

    /** Projets et 4×4 (continuité et volume à vue en phase de base) ; en voie, intervalles et essais après travail. */
    CAPACITY(true),

    /** Grimpe de la semaine de décharge : volume facile. */
    EASY(true),
    GYM(false),
    RECOVERY(false),
    FLEXIBILITY(false),
    TEST(false),
    REST(false),
}

/** Un bloc avant d'être confronté au matériel et dosé. */
internal data class Block(val id: String, val section: Section, val sets: Int? = null)

/**
 * Construit la semaine. Sources : Climb Strong (échauffement en trois temps, poutre en 8 minutes, échelle de blocs, briques,
 * une compétence pendant ~10 séances, une séance dure suivie d'une modérée d'un autre type) ; Hörst / Hanes 2025 (bloc
 * limite : 3-5 mouvements, 1-2 cotations au-dessus du max, jamais deux jours de suite, deux fois par semaine au plus) ;
 * Lattice / BMC (poutre → bloc de force → antagonistes ; 3-4 blocs × 4-6 essais) ; données Lattice sur 2 250 grimpeurs
 * (3-4 jours, un objectif par séance) ; TrainingBeta (séances de 1 h à 2 h 30) ; Gilmore et al. 2024 (suspensions
 * légères) ; Petzl / Charlotte Durif (pyramide en voie, retour au calme).
 */
object Sessions {
    private enum class Slot { HARD, CLIMB, GYM, RECOVERY, FLEX, REST }

    /** Emplacements des jours pour [climbingDays] séances de grimpe : au moins 72 h entre deux jours à effort max (HARD). */
    private fun layout(climbingDays: Int): List<Slot> = when (climbingDays.coerceIn(MIN_DAYS, MAX_DAYS)) {
        2 -> listOf(Slot.HARD, Slot.GYM, Slot.FLEX, Slot.HARD, Slot.RECOVERY, Slot.GYM, Slot.REST)
        3 -> listOf(Slot.HARD, Slot.GYM, Slot.CLIMB, Slot.RECOVERY, Slot.HARD, Slot.FLEX, Slot.REST)
        4 -> listOf(Slot.HARD, Slot.GYM, Slot.CLIMB, Slot.RECOVERY, Slot.HARD, Slot.CLIMB, Slot.REST)
        else -> listOf(Slot.HARD, Slot.CLIMB, Slot.GYM, Slot.HARD, Slot.CLIMB, Slot.CLIMB, Slot.REST)
    }

    const val MIN_DAYS = 2
    const val MAX_DAYS = 5

    /** Séances de grimpe de chaque phase, la plus importante d'abord (les N premières sont retenues). */
    private fun priorities(phase: Phase): List<SessionKind> = when (phase) {
        Phase.BASE -> listOf(SessionKind.STRENGTH, SessionKind.SKILL, SessionKind.CAPACITY, SessionKind.SKILL, SessionKind.CAPACITY)
        Phase.MAX_STRENGTH -> listOf(SessionKind.STRENGTH, SessionKind.SKILL, SessionKind.POWER, SessionKind.CAPACITY, SessionKind.SKILL)
        Phase.POWER_ENDURANCE -> listOf(SessionKind.STRENGTH, SessionKind.CAPACITY, SessionKind.POWER, SessionKind.SKILL, SessionKind.SKILL)
        Phase.PEAK -> listOf(SessionKind.STRENGTH, SessionKind.POWER, SessionKind.SKILL, SessionKind.CAPACITY, SessionKind.SKILL)
    }

    /** Le type de séance de chaque jour d'une semaine ordinaire. */
    fun weekKinds(phase: Phase, climbingDays: Int): List<SessionKind> {
        val slots = layout(climbingDays)
        val climbs = slots.indices.filter { slots[it] == Slot.HARD || slots[it] == Slot.CLIMB }
        val kinds = priorities(phase).take(climbs.size)
        val hard = kinds.filter { it.hard }.toMutableList()
        val others = kinds.filterNot { it.hard }.toMutableList()
        val out = arrayOfNulls<SessionKind>(7)
        climbs.filter { slots[it] == Slot.HARD }.forEach { if (hard.isNotEmpty()) out[it] = hard.removeAt(0) }
        climbs.filter { out[it] == null }.forEach { out[it] = others.removeFirstOrNull() ?: hard.removeFirstOrNull() }
        return slots.mapIndexed { i, s ->
            when (s) {
                Slot.GYM -> SessionKind.GYM
                Slot.RECOVERY -> SessionKind.RECOVERY
                Slot.FLEX -> SessionKind.FLEXIBILITY
                Slot.REST -> SessionKind.REST
                else -> out[i]!!
            }
        }
    }

    /** Séance en voie ou non : si les deux sont cochés, force et puissance en bloc, le reste en voie. */
    fun onRoutes(kind: SessionKind, disciplines: List<Discipline>): Boolean = when {
        Discipline.ROUTES !in disciplines -> false
        Discipline.BOULDER !in disciplines -> kind != SessionKind.STRENGTH
        else -> kind == SessionKind.SKILL || kind == SessionKind.CAPACITY
    }

    internal class PhasePlan(val hang: String, val pull: String, val coreA: String, val coreB: String, val pushA: String, val pushB: String)

    internal fun phasePlan(phase: Phase): PhasePlan = when (phase) {
        Phase.BASE -> PhasePlan("fb_repeaters_73", "pull_weighted_volume", "core_front_lever_tuck", "core_hanging_leg_raise", "push_deficit_pushups", "push_dips")
        Phase.MAX_STRENGTH -> PhasePlan("fb_max_hangs_10s", "pull_weighted_strength", "core_front_lever_adv", "core_dragonflag", "push_ohp", "push_dips")
        Phase.POWER_ENDURANCE -> PhasePlan("fb_max_hangs_10s", "pull_explosive", "core_front_lever_raises", "core_pike_compression", "push_ohp", "push_deficit_pushups")
        Phase.PEAK -> PhasePlan("fb_max_hangs_10s", "pull_explosive", "core_hollow_body", "core_hanging_leg_raise", "push_deficit_pushups", "push_reverse_wrist_curl")
    }

    /** Tout ce qu'une semaine doit savoir du grimpeur. */
    internal class Week(
        val profile: UserProfile,
        val phase: Phase,
        val weekIndex: Int,
        val weekInBlock: Int,
        val start: Long,
        val baselineOn: (Long) -> StrengthBaseline,
        val exercises: Map<String, Exercise>,
        val equipment: Set<Equipment>,
        val calibrate: Set<MaxTest>,
    ) {
        val deload = weekInBlock == Periodization.BLOCK_WEEKS
        val volume = when {
            phase == Phase.PEAK -> minOf(if (deload) Periodization.DELOAD_VOLUME else 1.0, Periodization.TAPER_VOLUME)
            deload -> Periodization.DELOAD_VOLUME
            else -> 1.0
        }

        /** L'intensité monte régulièrement sur le bloc ; la décharge garde celle de la semaine 3. */
        val intensityOffset = (minOf(weekInBlock, 3) - 2) * Periodization.WEEKLY_INTENSITY_STEP
        val focus = Skills.focus(profile.weakPoints, weekIndex)
        val plan = phasePlan(phase)
        val hasWall = Equipment.BOULDER_WALL in equipment || Equipment.ROPE_WALL in equipment
    }

    internal fun days(w: Week): List<TrainingDay> {
        val kinds = weekKinds(w.phase, w.profile.climbingDays)
        val calibration = w.calibrate.isNotEmpty()
        val upperTests = MaxTest.UPPER_BODY.filter { !calibration || it in w.calibrate }
        val fingerTests = MaxTest.FINGERS_AND_PULL.filter { !calibration || it in w.calibrate }
        var gymDays = 0
        return kinds.mapIndexed { offset, kind ->
            fun normal(): TrainingDay {
                val k = if (w.deload && kind.climbing) SessionKind.EASY else kind
                return session(w, offset, k, gymRound = if (k == SessionKind.GYM) gymDays++ else 0)
            }
            when {
                // Semaine d'étalonnage : ce qui n'a jamais été testé l'est d'abord, les charges suivent dès le lendemain.
                calibration && offset == 0 && fingerTests.isNotEmpty() -> testDay(w, offset, fingerTests, ::normal)

                calibration && offset == 3 && upperTests.isNotEmpty() -> testDay(w, offset, upperTests, ::normal)

                // Décharge : peu de volume, les max sont donc testés frais en fin de semaine pour le bloc suivant.
                w.deload && offset == 4 -> testDay(w, offset, MaxTest.UPPER_BODY, ::normal)

                w.deload && offset == 6 -> testDay(w, offset, MaxTest.FINGERS_AND_PULL, ::normal)

                else -> normal()
            }
        }
    }

    private fun session(w: Week, offset: Int, kind: SessionKind, gymRound: Int): TrainingDay {
        val epochDay = w.start + offset
        if (kind == SessionKind.REST) return TrainingDay(epochDay, offset + 1, "Rest", emptyList(), isRest = true, kind = kind)
        val routes = onRoutes(kind, w.profile.disciplines)
        val blocks = when {
            kind.climbing && !w.hasWall -> noWall(w)
            kind == SessionKind.STRENGTH -> strength(w)
            kind == SessionKind.SKILL -> skill(w, routes)
            kind == SessionKind.POWER -> power(w, routes)
            kind == SessionKind.CAPACITY -> capacity(w, routes)
            kind == SessionKind.EASY -> easy(w, routes)
            kind == SessionKind.GYM -> gym(w, gymRound)
            kind == SessionKind.RECOVERY -> recovery(w)
            else -> flexibility(w)
        }
        val items = prescribe(w, offset, blocks, routes)
        return TrainingDay(epochDay, offset + 1, title(kind, items, routes, w), items, kind = kind)
    }

    /** Un jour de test avec les [tests] que permet le matériel, ou [otherwise] si aucun n'est possible. */
    private fun testDay(w: Week, offset: Int, tests: List<MaxTest>, otherwise: () -> TrainingDay): TrainingDay {
        val fingers = tests.any { !it.upperBody }
        val testBlocks = tests.map { Block(it.testId, Section.TEST) }
        val items = prescribe(w, offset, testBlocks, routes = false)
        if (items.isEmpty()) return otherwise()
        val warmUp = buildList {
            add(Block("warm_general", Section.WARM_UP))
            add(Block("warm_shoulders", Section.WARM_UP))
            if (fingers) {
                add(Block("warm_hangboard_ladder", Section.WARM_UP))
                if (w.hasWall) add(Block("climb_easy_ladder", Section.WARM_UP))
            }
        }
        val after = if (fingers) listOf(Block("cool_down", Section.COOL_DOWN)) else listOf(Block("mob_doorway_pec", Section.COOL_DOWN))
        val all = prescribe(w, offset, warmUp, false) + items + prescribe(w, offset, after, false)
        val title = if (fingers) "Test Day – Fingers & Pull-up" else "Test Day – Upper Body"
        return TrainingDay(w.start + offset, offset + 1, title, all, isBenchmark = true, kind = SessionKind.TEST)
    }

    // ---------------- Modèles de séance ----------------

    /** Échauffement complet avant un effort max : général, épaules, poutre, grimpe facile, dalle et pieds, montée en intensité. */
    private fun fullWarmUp(routes: Boolean) = listOf(
        Block("warm_general", Section.WARM_UP),
        Block("warm_shoulders", Section.WARM_UP),
        Block("warm_hangboard_ladder", Section.WARM_UP),
        Block(if (routes) "climb_easy_routes" else "climb_easy_ladder", Section.WARM_UP),
        Block("climb_slab_feet", Section.WARM_UP),
        Block(if (routes) "climb_ramp_routes" else "climb_ramp_up", Section.WARM_UP),
    )

    /** Échauffement plus court des séances modérées : général, poutre légère, grimpe facile. */
    private fun lightWarmUp(routes: Boolean) = listOf(
        Block("warm_general", Section.WARM_UP),
        Block("warm_hangboard_light", Section.WARM_UP),
        Block(if (routes) "climb_easy_routes" else "climb_easy_ladder", Section.WARM_UP),
    )

    private val coolDown = Block("cool_down", Section.COOL_DOWN)

    /** A : poutre (3-4 suspensions max, ou répétées en phase de base), bloc limite, tractions lestées. */
    private fun strength(w: Week) = fullWarmUp(routes = false) + listOf(
        Block(w.plan.hang, Section.MAIN, sets = if (w.plan.hang == "fb_max_hangs_10s") 4 else null),
        Block("climb_limit_bouldering", Section.MAIN),
        Block(w.plan.pull, Section.STRENGTH, sets = 4),
        coolDown,
    )

    /** B : technique sur le point faible principal, puis volume (briques en bloc, kilométrage en voie). */
    private fun skill(w: Week, routes: Boolean) = lightWarmUp(routes) + listOf(
        Block("climb_skill_block", Section.TECHNIQUE),
        Block(if (routes) "climb_route_volume" else "climb_volume_bricks", Section.MAIN),
        coolDown,
    )

    /** C : pan (campus en phase puissance), courte série d'antagonistes ; en voie, une pyramide. */
    private fun power(w: Week, routes: Boolean) = fullWarmUp(routes) + buildList {
        if (routes) {
            add(Block("climb_route_pyramid", Section.MAIN))
        } else {
            add(Block("climb_board_session", Section.MAIN))
            if (w.phase == Phase.POWER_ENDURANCE) add(Block("climb_campus_ladders", Section.MAIN))
        }
        if (w.phase != Phase.POWER_ENDURANCE || routes) add(Block(w.plan.pushB, Section.STRENGTH, sets = 3))
        add(coolDown)
    }

    /** D : phase de base → volume à vue + continuité ; ensuite → projets + 4×4 (en voie : essais après travail + intervalles). */
    private fun capacity(w: Week, routes: Boolean) = lightWarmUp(routes) + buildList {
        add(Block("climb_drill_block", Section.TECHNIQUE))
        if (w.phase == Phase.BASE) {
            add(Block(if (routes) "climb_route_volume" else "climb_flash_volume", Section.MAIN))
            add(Block("climb_arc", Section.MAIN))
        } else {
            add(Block("climb_projecting", Section.MAIN))
            add(Block(if (routes) "climb_route_intervals" else "climb_4x4", Section.MAIN))
        }
        add(coolDown)
    }

    /** Grimpe de décharge : technique et volume facile, rien près de la limite. */
    private fun easy(w: Week, routes: Boolean) = lightWarmUp(routes) + listOf(
        Block("climb_slab_feet", Section.TECHNIQUE),
        Block("climb_skill_block", Section.TECHNIQUE),
        Block("climb_easy_volume", Section.MAIN),
        coolDown,
    )

    /** Aucun mur : doigts, tirage et gainage à la place de la grimpe. */
    private fun noWall(w: Week) = listOf(
        Block("warm_general", Section.WARM_UP),
        Block("warm_shoulders", Section.WARM_UP),
        Block("warm_hangboard_light", Section.WARM_UP),
        Block(w.plan.hang, Section.MAIN),
        Block(w.plan.pull, Section.STRENGTH),
        Block(w.plan.coreA, Section.STRENGTH),
        Block("mob_scap_pullups", Section.MOBILITY),
        coolDown,
    )

    /** E : antagonistes, gainage et soin des tendons, sans rien qui fatigue les doigts pour la grimpe du lendemain. */
    private fun gym(w: Week, round: Int) = listOf(
        Block("warm_general", Section.WARM_UP),
        Block(if (round == 0) w.plan.pushA else w.plan.pushB, Section.STRENGTH),
        Block(if (round == 0) w.plan.pushB else w.plan.pushA, Section.STRENGTH),
        Block(if (round == 0) w.plan.coreA else w.plan.coreB, Section.STRENGTH),
        Block("push_reverse_wrist_curl", Section.STRENGTH),
        Block("push_finger_extensions", Section.STRENGTH),
        Block("mob_band_external_rotation", Section.MOBILITY),
    )

    /** F : cardio facile, suspensions légères, mobilité ; certains points faibles ajoutent hanches ou gainage. */
    private fun recovery(w: Week) = buildList {
        add(Block("rec_easy_cardio", Section.WARM_UP))
        add(Block("fb_low_intensity", Section.MAIN))
        add(Block("mob_thoracic_rotation", Section.MOBILITY))
        add(Block("mob_90_90", Section.MOBILITY))
        val weak = w.profile.weakPoints
        if (WeakPoint.HIGH_STEPS in weak || WeakPoint.BODY_POSITION in weak) add(Block("mob_frog_stretch", Section.MOBILITY))
        add(Block("mob_wall_slides", Section.MOBILITY))
        if (WeakPoint.STEEP in weak || WeakPoint.COMPRESSION in weak) add(Block("core_hollow_body", Section.STRENGTH))
        add(Block("mob_doorway_pec", Section.MOBILITY))
    }

    /** G : longs maintiens pour hanches, ischios et épaules, plus de la compression. */
    private fun flexibility(w: Week) = listOf(
        Block("warm_general", Section.WARM_UP),
        Block("mob_jefferson_curl", Section.MOBILITY),
        Block("mob_frog_stretch", Section.MOBILITY),
        Block("mob_middle_split", Section.MOBILITY),
        Block("mob_couch_stretch", Section.MOBILITY),
        Block("mob_pancake", Section.MOBILITY),
        Block("mob_cossack_squat", Section.MOBILITY),
        Block("mob_german_hang", Section.MOBILITY),
        Block("mob_thoracic_rotation", Section.MOBILITY),
        Block("core_pike_compression", Section.STRENGTH),
    )

    // ---------------- Dosage et personnalisation ----------------

    private fun prescribe(w: Week, offset: Int, blocks: List<Block>, routes: Boolean): List<Prescription> {
        val baseline = w.baselineOn(w.start + offset)
        return blocks
            .mapNotNull { b -> Prescriber.resolve(b.id, w.exercises, w.equipment)?.let { ex -> Triple(b, ex, w.exercises[b.id]?.takeIf { it.id != ex.id }) } }
            .distinctBy { it.second.id }
            .map { (b, ex, planned) ->
                val p = Prescriber.prescribe(ex, planned, w.volume, w.intensityOffset, baseline, w.equipment, setsOverride = b.sets.takeIf { planned == null })
                SessionSteps.personalise(p.copy(section = b.section), w.profile, w.focus, routes)
            }
    }

    private fun title(kind: SessionKind, items: List<Prescription>, routes: Boolean, w: Week): String {
        val ids = items.map { it.exercise.id }.toSet()
        return when (kind) {
            SessionKind.STRENGTH -> if ("climb_limit_bouldering" in ids) "Max strength · limit bouldering" else "Max strength · fingers & pull"

            SessionKind.SKILL -> if (routes) "Technique & mileage · routes" else "Technique & volume"

            SessionKind.POWER -> when {
                "climb_route_pyramid" in ids -> "Route pyramid"
                "climb_board_session" in ids -> "Power · board"
                else -> "Power · steep bouldering"
            }

            SessionKind.CAPACITY -> when {
                w.phase == Phase.BASE -> if (routes) "Endurance · routes" else "Endurance · volume & ARC"
                routes -> "Redpoints & intervals · routes"
                else -> "Projects & 4×4"
            }

            SessionKind.EASY -> if (routes) "Easy routes (deload)" else "Easy climbing (deload)"

            SessionKind.GYM -> "Antagonists & core"

            SessionKind.RECOVERY -> "Active recovery"

            SessionKind.FLEXIBILITY -> "Flexibility & mobility"

            else -> Prescriber.titleFor(items)
        }.let { if (kind.climbing && !w.hasWall) Prescriber.titleFor(items) else it }
    }
}
