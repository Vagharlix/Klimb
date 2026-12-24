package com.klimb.domain

import kotlin.math.roundToInt

/**
 * Cotations françaises : Fontainebleau pour le bloc, échelle française pour les voies. Les sources donnent les écarts de bloc
 * en cotations V (« 2 à 4 niveaux sous ton max ») : le calcul se fait donc en V puis revient en Font ; les écarts de voie
 * se comptent en crans français (6a → 6a+ → 6b…).
 */
object Grades {
    val FONT = listOf(
        "4", "4+", "5", "5+", "6A", "6A+", "6B", "6B+", "6C", "6C+", "7A", "7A+", "7B", "7B+",
        "7C", "7C+", "8A", "8A+", "8B", "8B+", "8C", "8C+", "9A",
    )
    val FRENCH = listOf(
        "4a", "4b", "4c", "5a", "5b", "5c", "6a", "6a+", "6b", "6b+", "6c", "6c+", "7a", "7a+", "7b", "7b+",
        "7c", "7c+", "8a", "8a+", "8b", "8b+", "8c", "8c+", "9a", "9a+", "9b", "9b+", "9c",
    )

    /** Cotation V de chaque cotation Font (équivalence usuelle). */
    private val FONT_TO_V = listOf(0, 0, 1, 2, 3, 3, 4, 4, 5, 5, 6, 7, 8, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17)
    private val MAX_V = FONT_TO_V.last()

    fun isFont(g: String) = g in FONT
    fun isFrench(g: String) = g in FRENCH

    fun v(font: String): Int = FONT_TO_V[FONT.indexOf(font).coerceAtLeast(0)]

    /** Cotation Font la plus facile (ou la plus dure) de cotation V [v]. */
    fun font(v: Int, hardest: Boolean = false): String {
        val target = v.coerceIn(0, MAX_V)
        val indices = FONT_TO_V.indices.filter { FONT_TO_V[it] == target }
        return FONT[if (hardest) indices.last() else indices.first()]
    }

    /** « 5+ to 6B+ » pour V2-V4, « 6A–6A+ » pour une seule cotation V, « 7A » quand elle ne correspond qu'à une cotation Font. */
    fun fontRange(vLow: Int, vHigh: Int): String {
        val lo = vLow.coerceIn(0, MAX_V)
        val hi = vHigh.coerceIn(lo, MAX_V)
        val from = font(lo)
        val to = font(hi, hardest = true)
        return when {
            from == to -> from
            lo == hi -> "$from–$to"
            else -> "$from to $to"
        }
    }

    fun route(grade: String, steps: Int): String {
        val i = FRENCH.indexOf(grade).coerceAtLeast(0)
        return FRENCH[(i + steps).coerceIn(0, FRENCH.lastIndex)]
    }

    fun routeRange(grade: String, from: Int, to: Int): String {
        val a = route(grade, from)
        val b = route(grade, to)
        return if (a == b) a else "$a to $b"
    }

    /**
     * L'échelle d'échauffement en bloc de Climb Strong : des blocs faciles dont la somme des cotations atteint le max, puis trois
     * blocs rapides qui l'atteignent aussi, puis deux à allure normale.
     */
    data class Ladder(val easy: List<String>, val quick: List<String>, val steady: List<String>)

    fun ladder(maxFont: String): Ladder {
        val m = v(maxFont)
        val easyGrades = when {
            m >= 5 -> listOf(2, 1)
            m >= 3 -> listOf(1, 0)
            else -> listOf(0, 0)
        }
        val easy = mutableListOf<Int>()
        var sum = 0.0
        while ((sum < m || easy.size < 3) && easy.size < 8) {
            val g = easyGrades[easy.size % 2]
            easy += g
            sum += g.coerceAtLeast(1)
        }
        val a = ((m - 3) / 3.0).roundToInt().coerceAtLeast(0)
        val b1 = (m / 2).coerceAtLeast(0)
        val b2 = (m - b1).coerceAtLeast(b1)
        return Ladder(
            easy = easy.map { font(it) },
            quick = listOf(a, a + 1, a + 2).map { font(it) },
            steady = listOf(font(b1), font(b2, hardest = b1 == b2)),
        )
    }
}
