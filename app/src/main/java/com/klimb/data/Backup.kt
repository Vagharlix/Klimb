package com.klimb.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Une sauvegarde complète et lisible des données du grimpeur. La bibliothèque d'exercices n'y est pas : elle est livrée avec l'appli. */
@Serializable
data class KlimbBackup(
    val format: Int = BackupCodec.FORMAT,
    val app: String = "Klimb",
    val appVersion: String = "",
    val createdAt: String = "",
    val profile: UserProfile? = null,
    val benchmarks: List<Benchmark> = emptyList(),
)

/** Ce que contient une sauvegarde, montré avant de la restaurer. */
data class BackupSummary(val createdAt: String, val hasProfile: Boolean, val benchmarks: Int, val fromMango: Boolean)

/**
 * Lit et écrit les fichiers de sauvegarde. Klimb était l'onglet d'entraînement de Mango (le planificateur de repas) : ses
 * fichiers sont donc lus aussi, mais seuls le profil d'escalade et les résultats de tests en sont repris.
 */
object BackupCodec {
    const val FORMAT = 1
    const val MIME = "application/json"
    private const val NOT_A_BACKUP = "This file is not a Klimb or Mango backup."

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    data class Decoded(val backup: KlimbBackup, val fromMango: Boolean)

    fun encode(backup: KlimbBackup): String = json.encodeToString(KlimbBackup.serializer(), backup)

    /** Analyse un fichier de sauvegarde ; lève une [IllegalArgumentException] au message lisible si ce n'en est pas un. */
    fun decode(text: String): Decoded {
        val root = runCatching { json.parseToJsonElement(text) as JsonObject }.getOrElse { throw IllegalArgumentException(NOT_A_BACKUP) }
        val app = (root["app"] as? JsonPrimitive)?.contentOrNull
        val source = when (app) {
            "Klimb" -> root
            "Mango" -> climbingPartOfMango(root)
            else -> throw IllegalArgumentException(NOT_A_BACKUP)
        }
        val backup = try {
            json.decodeFromJsonElement(KlimbBackup.serializer(), source)
        } catch (e: Exception) {
            throw IllegalArgumentException(NOT_A_BACKUP)
        }
        require(backup.format <= FORMAT) { "This backup comes from a newer Klimb – update the app first." }
        return Decoded(backup, fromMango = app == "Mango")
    }

    /**
     * Jusqu'à son format 3, Mango gardait l'escalade et la nourriture dans un seul profil ; à partir du format 4, ce qu'il
     * conserve de l'escalade est rangé dans un objet « climbing » de cette même forme ancienne.
     */
    private fun climbingPartOfMango(root: JsonObject): JsonObject {
        val format = (root["format"] as? JsonPrimitive)?.intOrNull ?: 1
        if (format >= 4) {
            val climbing = root["climbing"] as? JsonObject
                ?: throw IllegalArgumentException("This Mango backup has no climbing data. Use one saved with Mango 1, or export it from Mango's options.")
            return climbingPartOfMango(climbing)
        }
        return buildMap<String, JsonElement> {
            put("app", JsonPrimitive("Klimb"))
            put("format", JsonPrimitive(FORMAT))
            root["createdAt"]?.let { put("createdAt", it) }
            (root["profile"] as? JsonObject)?.let { put("profile", upgradeProfile(it, format)) }
            (root["benchmarks"] as? JsonArray)?.let { list -> put("benchmarks", JsonArray(list.map { upgradeBenchmark(it.jsonObject) })) }
        }.let(::JsonObject)
    }

    private fun upgradeProfile(p: JsonObject, format: Int): JsonObject {
        val out = p.toMutableMap()
        // Avant le format 2, « free weights » comprenait aussi les haltères du développé.
        val equipment = p["equipment"] as? JsonArray
        if (format < 2 && equipment != null) {
            val names = equipment.map { it.jsonPrimitive.content }
            if ("WEIGHTS" in names && "DUMBBELLS" !in names) out["equipment"] = JsonArray(equipment + JsonPrimitive("DUMBBELLS"))
        }
        // Avant le format 3, aucun réglage d'escalade : un objectif « sport climbing » veut dire voies.
        if ("disciplines" !in p && (p["goal"] as? JsonPrimitive)?.contentOrNull == "SPORT_CLIMBING") {
            out["disciplines"] = JsonArray(listOf(JsonPrimitive("ROUTES")))
        }
        return JsonObject(out)
    }

    /** Les premières versions de Mango rangeaient doigts et tractions dans leurs propres champs, pas par test. */
    private fun upgradeBenchmark(b: JsonObject): JsonObject {
        if ("results" in b) return b
        val results = buildMap {
            (b["fingerMaxAddedKg"] as? JsonPrimitive)?.let { put("FINGER", it) }
            (b["pullUpMaxAddedKg"] as? JsonPrimitive)?.let { put("PULL", it) }
        }
        return JsonObject(b + ("results" to JsonObject(results)))
    }

    fun summary(d: Decoded) = BackupSummary(d.backup.createdAt, d.backup.profile != null, d.backup.benchmarks.size, d.fromMango)
}
