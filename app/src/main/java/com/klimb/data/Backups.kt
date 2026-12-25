package com.klimb.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Enregistre et restaure des sauvegardes sous forme de fichiers JSON qui appartiennent à l'utilisateur (Téléchargements,
 * clé USB, dossier synchronisé…) : rien ne dépend d'un serveur. Avec l'enregistrement automatique, un fichier choisi est
 * réécrit quelques secondes après chaque changement ; il survit à la désinstallation et se restaure sur un autre téléphone.
 */
class Backups(private val context: Context, private val repo: Repository) {
    data class Status(val autoFile: Uri? = null, val autoFileName: String = "", val lastSaved: String = "", val error: String? = null, val canUndoRestore: Boolean = false)

    private val prefs = context.getSharedPreferences("backups", Context.MODE_PRIVATE)
    private val undoFile = File(context.filesDir, "before-restore.json")
    private val writeLock = Mutex()
    private var lastWritten: String? = null

    private val _status = MutableStateFlow(readStatus())
    val status: StateFlow<Status> = _status.asStateFlow()

    private fun readStatus() = Status(
        autoFile = prefs.getString(KEY_URI, null)?.let(Uri::parse),
        autoFileName = prefs.getString(KEY_NAME, "").orEmpty(),
        lastSaved = prefs.getString(KEY_SAVED, "").orEmpty(),
        error = prefs.getString(KEY_ERROR, null),
        canUndoRestore = undoFile.exists(),
    )

    @OptIn(FlowPreview::class)
    fun startAutoSave(scope: CoroutineScope) {
        scope.launch {
            repo.backupChanges.debounce(3_000).collect {
                if (_status.value.autoFile != null) {
                    val _ = runCatching { autoSaveNow() }
                }
            }
        }
    }

    /** Écrit une sauvegarde dans un fichier que l'utilisateur vient de choisir. */
    suspend fun saveTo(uri: Uri) = write(uri, BackupCodec.encode(repo.createBackup()))

    /** Active l'enregistrement automatique avec un fichier créé par l'utilisateur, et l'écrit tout de suite. */
    suspend fun enableAutoSave(uri: Uri, displayName: String) {
        _status.value.autoFile?.takeIf { it != uri }?.let(::release)
        context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        prefs.edit {
            putString(KEY_URI, uri.toString())
            putString(KEY_NAME, displayName)
            remove(KEY_ERROR)
        }
        lastWritten = null
        _status.value = readStatus()
        autoSaveNow()
    }

    fun disableAutoSave() {
        _status.value.autoFile?.let(::release)
        prefs.edit {
            remove(KEY_URI)
            remove(KEY_NAME)
            remove(KEY_SAVED)
            remove(KEY_ERROR)
        }
        _status.value = readStatus()
    }

    suspend fun autoSaveNow() {
        val uri = _status.value.autoFile ?: return
        val text = BackupCodec.encode(repo.createBackup())
        // Ne rien réécrire quand seul l'horodatage a changé.
        val content = text.substringAfter("\"profile\"")
        if (content == lastWritten) return
        try {
            write(uri, text)
            lastWritten = content
            prefs.edit {
                putString(KEY_SAVED, now())
                remove(KEY_ERROR)
            }
        } catch (e: Exception) {
            prefs.edit { putString(KEY_ERROR, "Couldn't write the auto-save file – choose it again.") }
        }
        _status.value = readStatus()
    }

    /** Lit et valide un fichier sans rien modifier (montré à l'utilisateur avant de restaurer). */
    suspend fun read(uri: Uri): BackupCodec.Decoded = withContext(Dispatchers.IO) {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: throw IllegalArgumentException("Couldn't open that file.")
        BackupCodec.decode(text)
    }

    /** Restaure une sauvegarde ; les données actuelles sont d'abord mises de côté pour pouvoir annuler. */
    suspend fun restore(backup: KlimbBackup) {
        val current = BackupCodec.encode(repo.createBackup())
        withContext(Dispatchers.IO) { undoFile.writeText(current) }
        repo.restore(backup)
        _status.value = readStatus()
    }

    suspend fun undoRestore() {
        val text = withContext(Dispatchers.IO) { undoFile.takeIf { it.exists() }?.readText() } ?: return
        repo.restore(BackupCodec.decode(text).backup)
        withContext(Dispatchers.IO) { undoFile.delete() }
        _status.value = readStatus()
    }

    private suspend fun write(uri: Uri, text: String) = writeLock.withLock {
        withContext(Dispatchers.IO) {
            // « wt » tronque : une sauvegarde plus courte ne doit pas laisser derrière elle la fin d'une plus longue.
            val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw IllegalStateException("Couldn't open that file for writing.")
            out.bufferedWriter().use { it.write(text) }
        }
    }

    private fun release(uri: Uri) {
        val _ = runCatching {
            context.contentResolver.releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
    }

    private fun now() = LocalDateTime.now().format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm"))

    companion object {
        private const val KEY_URI = "auto_uri"
        private const val KEY_NAME = "auto_name"
        private const val KEY_SAVED = "auto_saved"
        private const val KEY_ERROR = "auto_error"

        fun suggestedFileName(auto: Boolean): String =
            if (auto) "klimb-autosave.json" else "klimb-backup-" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd")) + ".json"
    }
}
