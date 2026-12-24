package com.klimb.domain

import com.klimb.data.UserProfile
import com.klimb.data.WeakPoint

/** Écrit les étapes de chaque bloc pour un grimpeur : ses cotations, les niveaux de sa salle, ses points faibles. */
internal object SessionSteps {
    /** Cotations, points faibles et contexte de la séance, écrits dans les étapes du bloc. */
    fun personalise(p: Prescription, pr: UserProfile, focus: Pair<WeakPoint, WeakPoint>, routes: Boolean): Prescription {
        val g = BoulderGrades.of(pr)
        val m = g.m
        val f = g.f
        val ro = pr.routeOnsight
        val rm = pr.routeMax
        val (main, second) = focus
        val mainDrill = Skills.drill(main)
        val secondDrill = Skills.drill(second)
        val ladder = Grades.ladder(g.maxFont)
        val id = p.exercise.id
        var name = p.exercise.name
        val steps: List<String>? = when (id) {
            "climb_easy_ladder" -> listOf(
                "${ladder.easy.size} easy problems${g.list(ladder.easy)} – slow and controlled",
                "Downclimb every problem",
                "Silent feet: no noise when a foot lands",
            )

            "climb_easy_routes" -> listOf(
                "1 easy route at ${Grades.route(ro, -6)}",
                "Then a route at ${Grades.routeRange(ro, -5, -4)} twice in a row: first slow and precise, then smooth and quick",
                "A light pump at most",
            )

            "climb_slab_feet" -> buildList {
                add("3-4 slabs or vertical problems ${g.at(f - 3, f - 1)}")
                add("Look at each foothold for 2 s before you place the foot")
                add("Smear and trust the feet, heels low")
                if (second in FEET) add("Focus · ${secondDrill.title}: ${secondDrill.steps.first()}")
            }

            "climb_ramp_up" -> listOf(
                "3 problems back to back, quick and explosive${g.list(ladder.quick)}",
                "Rest 3 min",
                "2 problems at normal pace on the wall you'll use next${g.list(ladder.steady)}",
            )

            "climb_ramp_routes" -> listOf(
                "2 routes stepping up: ${Grades.route(ro, -3)}, then ${Grades.route(ro, -1)}",
                "Rest 5 min after each",
                "Move smoothly – no pump yet",
            )

            "climb_limit_bouldering" -> listOf(
                if (g.usesGymScale) {
                    "${p.sets} problems in ${g.aboveMax()} – the 1 or 2 levels above your max (${g.maxLabel})"
                } else {
                    "${p.sets} problems at ${g.aboveMax()} – 1 to 2 grades above your max (${g.maxLabel})"
                },
                "Work sections of 3-5 moves at your absolute max – sending isn't the goal",
                "${p.reps} attempts per problem: 3 min between attempts, 5 min between problems",
                "Stop as soon as your power drops",
            )

            "climb_board_session" -> listOf(
                "${p.sets} short problems around ${Grades.fontRange(m - 1, m)} on the board's own grades – they run harder than the gym's",
                "${p.reps} attempts each, 8 moves at most per problem",
                "3 min between attempts, 5 min between problems",
                "Stop when a move feels worse than on the previous attempt",
            )

            "climb_projecting" -> if (routes) {
                listOf(
                    "Redpoint burns on a route at ${Grades.routeRange(rm, 0, 1)}",
                    "Work the crux sections, then link – full rest between burns",
                    "Stop before fatigue spoils the moves",
                )
            } else {
                listOf(
                    "Projects ${g.at(f + 1, m)}: ${p.sets} rounds of ~5 min",
                    "Full rest between goes",
                    "Stop before fatigue spoils the moves",
                )
            }

            "climb_4x4" -> listOf(
                "4 problems ${g.at(m - 4, m - 2)} – 2 to 4 grades below your max",
                "Climb each problem ${p.reps} times back to back",
                "Rest 4 min between problems; stop if your technique falls apart",
            )

            "climb_arc" -> listOf(
                if (routes) {
                    "Laps on routes at ${Grades.routeRange(ro, -6, -4)}, ${p.workSec / 60} min without stopping"
                } else {
                    "Traverses or up-and-down laps ${g.at(f - 4, f - 3)}, ${p.workSec / 60} min without stopping"
                },
                "Pump 3-4/10: you can still talk",
                "Rest 5 min between rounds",
            )

            "climb_route_intervals" -> listOf(
                "Routes at ${Grades.routeRange(ro, -3, -2)}",
                "Climb ~3 min, rest the same time, ${p.sets} times",
                "Steady pace, efficient clips",
            )

            "climb_route_pyramid" -> listOf(
                "Step up: ${Grades.route(ro, -2)}, ${Grades.route(ro, -1)}, then $ro",
                "Then 3 routes at ${Grades.routeRange(ro, 0, 1)} – your onsight level",
                "Rest 5-10 min between routes, longer before the hardest",
            )

            "climb_route_volume" -> listOf(
                "6-8 routes at ${Grades.routeRange(ro, -2, 0)}",
                "Rest while your partner climbs",
                "Pick ${mainDrill.pick}",
            )

            "climb_volume_bricks" -> listOf(
                "Round 1: 6-8 problems ${g.at(f - 1, f + 1)}, then 4 × 6 hanging knee raises",
                "Round 2: 6-8 problems, then 4 × 8 push-ups",
                "Round 3: 6-8 problems, then 4 × 8 inverted rows",
            ).take(p.sets) + "Pick ${mainDrill.pick}"

            "climb_flash_volume" -> listOf(
                "10-15 problems ${g.at(f - 1, f)}: one or two goes each",
                "1-2 min between problems; move on if one doesn't go",
                "Mix angles and hold types – include ${mainDrill.pick}",
            )

            "climb_easy_volume" -> listOf(
                if (routes) "Routes at ${Grades.routeRange(ro, -4, -2)}" else "Problems ${g.at(f - 3, f - 1)}",
                "Move well and finish fresh – this is a deload week",
                "Pick ${mainDrill.pick}",
            )

            "climb_skill_block" -> {
                name = "Technique · ${mainDrill.title}"
                mainDrill.steps + "Easy terrain (${if (routes) Grades.routeRange(ro, -4, -2) else g.range(f - 3, f - 1)}) so all your attention goes to the movement"
            }

            "climb_drill_block" -> {
                name = "Drill · ${secondDrill.title}"
                secondDrill.steps.take(2)
            }

            "warm_hangboard_ladder", "warm_hangboard_light" -> if (WeakPoint.CRIMPS in pr.weakPoints) {
                p.exercise.steps + "Half crimp on the ${if (id == "warm_hangboard_light") "medium edge" else "medium and small edges"} – crimps are a weak point"
            } else {
                null
            }

            "fb_low_intensity" ->
                if (WeakPoint.CRIMPS in pr.weakPoints) p.steps.ifEmpty { p.exercise.steps } + "Alternate half crimp and open hand" else null

            else -> null
        }
        return p.copy(
            exercise = if (name != p.exercise.name) p.exercise.copy(name = name) else p.exercise,
            steps = steps ?: p.steps.ifEmpty { p.exercise.steps },
        )
    }

    /** Points faibles qui se travaillent en dalle et en vertical facile pendant l'échauffement. */
    private val FEET = setOf(WeakPoint.FOOTWORK, WeakPoint.SLAB, WeakPoint.HIGH_STEPS, WeakPoint.BODY_POSITION, WeakPoint.MANTLES)
}
