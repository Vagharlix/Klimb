package com.klimb.domain

import com.klimb.data.GymLevel
import com.klimb.data.UserProfile

/**
 * L'échelle de bloc propre à une salle (couleurs, numéros…), du plus facile au plus dur. Chaque niveau couvre les cotations
 * Font depuis son [GymLevel.fromFont] jusqu'au départ du suivant ; le dernier couvre son départ et les deux cotations d'après.
 */
class GymScale(levels: List<GymLevel>) {
    val levels: List<GymLevel> = levels.filter { Grades.isFont(it.fromFont) }.sortedBy { Grades.FONT.indexOf(it.fromFont) }

    /** Au moins deux niveaux, sinon il n'y a rien à traduire. */
    val isUsable: Boolean get() = levels.size >= 2

    private fun lo(i: Int) = Grades.FONT.indexOf(levels[i].fromFont)
    private fun hi(i: Int) = if (i < levels.lastIndex) maxOf(lo(i), lo(i + 1) - 1) else minOf(Grades.FONT.lastIndex, lo(i) + 2)

    fun indexOf(name: String): Int = levels.indexOfFirst { it.name.equals(name, ignoreCase = true) }

    /** Niveau qui contient une cotation Font ; plus facile que le premier → le premier, plus dure que le dernier → le dernier. */
    fun levelOf(font: String): Int {
        val f = Grades.FONT.indexOf(font).coerceAtLeast(0)
        return levels.indices.lastOrNull { lo(it) <= f } ?: 0
    }

    /** La cotation Font du milieu d'un niveau : ce que « mon max est rouge » vaut dans les calculs. */
    fun font(level: Int): String = Grades.FONT[(lo(level) + hi(level)) / 2]

    companion object {
        /** Couleurs proposées pour ajouter un niveau (nom, ARGB). */
        val COLOURS: List<Pair<String, Long>> = listOf(
            "Yellow" to 0xFFFFD43B, "Orange" to 0xFFFF922B, "Green" to 0xFF51CF66, "Light blue" to 0xFF74C0FC,
            "Blue" to 0xFF339AF0, "Dark blue" to 0xFF1C3FAA, "Purple" to 0xFF9775FA, "Pink" to 0xFFF783AC,
            "Red" to 0xFFFA5252, "Brown" to 0xFF8D6E63, "Grey" to 0xFFADB5BD, "Black" to 0xFF212529, "White" to 0xFFF8F9FA,
        )

        /** Un circuit de couleurs courant pour démarrer ; chaque salle a le sien, l'utilisateur le corrige. */
        val EXAMPLE: List<GymLevel> = listOf(
            "Yellow" to "4",
            "Green" to "5",
            "Blue" to "6A",
            "Red" to "6B+",
            "Black" to "7A",
            "White" to "7B",
        ).map { (name, from) -> GymLevel(name, COLOURS.first { it.first == name }.second, from) }
    }
}

/**
 * Les cotations de bloc telles que le grimpeur les lit dans sa salle : en Font, ou dans les niveaux de la salle. Les écarts
 * des sources (« 2 à 4 niveaux sous ton max ») se calculent en V, puis s'affichent en Font ou dans les niveaux
 * correspondants. Au-dessus du max, l'échelle de la salle compte en niveaux : le suivant ou les deux suivants.
 */
class BoulderGrades private constructor(val maxFont: String, flashFont: String, private val scale: GymScale?, private val maxLevel: Int) {
    val m: Int = Grades.v(maxFont)
    val f: Int = Grades.v(flashFont).coerceAtMost(m)
    val usesGymScale: Boolean get() = scale != null

    /** Le max tel que le grimpeur le connaît : « 7A » ou « Red ». */
    val maxLabel: String get() = scale?.levels?.get(maxLevel)?.name ?: maxFont

    fun range(vLow: Int, vHigh: Int): String {
        val s = scale ?: return Grades.fontRange(vLow, vHigh)
        val a = s.levelOf(Grades.font(vLow))
        val b = s.levelOf(Grades.font(vHigh.coerceAtLeast(vLow), hardest = true))
        return names(s, a..b)
    }

    /** « at 5+ to 6B+ » ou « in Green or Blue ». */
    fun at(vLow: Int, vHigh: Int): String = (if (scale == null) "at " else "in ") + range(vLow, vHigh)

    /** Une cotation par bloc : « : 5+, 5, 5+ », ou « in Green » quand ils sont tous du même niveau. */
    fun list(fonts: List<String>): String {
        val s = scale ?: return ": " + fonts.joinToString(", ")
        val levels = fonts.map { s.levels[s.levelOf(it)].name }
        return if (levels.distinct().size == 1) " in ${levels.first()}" else ": " + levels.joinToString(", ")
    }

    /** Blocs limites : 1 à 2 cotations au-dessus du max, ou le ou les deux niveaux suivants de la salle. */
    fun aboveMax(): String {
        val s = scale ?: return Grades.fontRange(m + 1, m + 2)
        val from = (maxLevel + 1).coerceAtMost(s.levels.lastIndex)
        return names(s, from..(maxLevel + 2).coerceIn(from, s.levels.lastIndex)) + if (maxLevel == s.levels.lastIndex) " (the hardest you have)" else ""
    }

    private fun names(s: GymScale, r: IntRange): String {
        val n = r.map { s.levels[it].name }
        return when (n.size) {
            1 -> n[0]
            2 -> "${n[0]} or ${n[1]}"
            else -> "${n.first()} to ${n.last()}"
        }
    }

    companion object {
        fun of(p: UserProfile): BoulderGrades {
            val scale = GymScale(p.gymScale).takeIf { it.isUsable } ?: return BoulderGrades(p.boulderMax, p.boulderFlash, null, -1)
            val max = scale.indexOf(p.gymMax).takeIf { it >= 0 } ?: scale.levelOf(p.boulderMax)
            val flash = scale.indexOf(p.gymFlash).takeIf { it >= 0 } ?: scale.levelOf(p.boulderFlash)
            return BoulderGrades(scale.font(max), scale.font(minOf(flash, max)), scale, max)
        }
    }
}
