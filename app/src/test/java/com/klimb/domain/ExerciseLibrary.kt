package com.klimb.domain

import com.klimb.data.Exercise
import kotlinx.serialization.json.Json
import java.io.File

/** La vraie bibliothèque d'exercices embarquée, lue sur le disque : les tests planifient avec ce que l'appli livre. */
object ExerciseLibrary {
    private val asset = listOf("src/main/assets", "app/src/main/assets").map { File(it, "exercises.json") }.first { it.exists() }
    val byId: Map<String, Exercise> = Json.decodeFromString<List<Exercise>>(asset.readText()).associateBy { it.id }
}
