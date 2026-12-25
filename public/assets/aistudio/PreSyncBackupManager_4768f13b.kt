package com.example.data.lansync

import android.content.Context
import com.example.core.LocalCryptoHelper
import com.example.core.SecuritySanitizer
import java.io.File
import java.util.UUID

/**
 * Rolling automatic pre-sync backup store (keeps latest 10 AES-256-GCM encrypted snapshots).
 * Backups are written strictly inside app-private storage (`filesDir/lan_sync_backups`)
 * before any LAN Sync commit or backup restore overwrites local data.
 */
class PreSyncBackupManager(
    private val backupDir: File,
    private val maxBackups: Int = DEFAULT_MAX_BACKUPS,
) {
    companion object {
        const val DEFAULT_MAX_BACKUPS = 10
        private const val INDEX_FILE_NAME = "backups_index.json"

        fun fromContext(context: Context): PreSyncBackupManager =
            PreSyncBackupManager(File(context.filesDir, "lan_sync_backups"))
    }

    private fun ensureDir() {
        if (!backupDir.exists()) {
            backupDir.mkdirs()
        }
    }

    @Synchronized
    fun createBackup(
        snapshot: LanSyncSnapshot,
        reason: String,
    ): Result<PreSyncBackupMeta> {
        return try {
            ensureDir()
            val id = "bkp_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
            val safeFileName = "${SecuritySanitizer.sanitizeId(id)}.enc"
            val json = LanSyncJson.snapshotAdapter.toJson(snapshot)
            val sealed = LocalCryptoHelper.encrypt(json)
            if (sealed.isBlank()) {
                return Result.failure(IllegalStateException("Failed to encrypt pre-sync backup."))
            }

            val targetFile = File(backupDir, safeFileName)
            targetFile.writeText(sealed, Charsets.UTF_8)

            val meta = PreSyncBackupMeta(
                id = id,
                createdAtMillis = System.currentTimeMillis(),
                reason = SecuritySanitizer.sanitizeText(reason, 80, allowNewlines = false).ifBlank { "Pre-sync snapshot" },
                recordCount = snapshot.totalRecordCount,
                fileName = safeFileName
            )

            val updated = (listOf(meta) + readIndexInternal())
                .sortedByDescending { it.createdAtMillis }
            val kept = updated.take(maxBackups)
            val evicted = updated.drop(maxBackups)
            evicted.forEach { old ->
                runCatching { resolveBackupFile(old.fileName)?.delete() }
            }
            writeIndexInternal(kept)
            Result.success(meta)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @Synchronized
    fun listBackups(): List<PreSyncBackupMeta> {
        ensureDir()
        return readIndexInternal()
            .filter { resolveBackupFile(it.fileName)?.exists() == true }
            .sortedByDescending { it.createdAtMillis }
    }

    @Synchronized
    fun loadBackup(backupId: String): Result<LanSyncSnapshot> {
        return try {
            ensureDir()
            val meta = readIndexInternal().firstOrNull { it.id == backupId }
                ?: return Result.failure(IllegalArgumentException("Backup not found."))
            val file = resolveBackupFile(meta.fileName)
                ?: return Result.failure(IllegalArgumentException("Invalid backup path."))
            if (!file.exists()) {
                return Result.failure(IllegalArgumentException("Backup file no longer exists."))
            }
            val stored = file.readText(Charsets.UTF_8)
            val plain = LocalCryptoHelper.decryptStrict(stored).getOrElse { err ->
                return Result.failure(IllegalStateException("Could not decrypt backup: ${err.message}", err))
            }
            val snapshot = LanSyncJson.snapshotAdapter.fromJson(plain)
                ?: return Result.failure(IllegalArgumentException("Backup data is corrupted."))
            Result.success(snapshot)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    @Synchronized
    fun deleteBackup(backupId: String) {
        ensureDir()
        val current = readIndexInternal()
        val target = current.firstOrNull { it.id == backupId } ?: return
        runCatching { resolveBackupFile(target.fileName)?.delete() }
        writeIndexInternal(current.filterNot { it.id == backupId })
    }

    private fun resolveBackupFile(fileName: String): File? {
        if (fileName.isBlank() || fileName.contains('/') || fileName.contains('\\') || fileName.contains("..")) {
            return null
        }
        val canonicalDir = backupDir.canonicalFile
        val candidate = File(canonicalDir, fileName).canonicalFile
        return if (candidate.parentFile == canonicalDir) candidate else null
    }

    private fun readIndexInternal(): List<PreSyncBackupMeta> {
        val indexFile = File(backupDir, INDEX_FILE_NAME)
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val raw = indexFile.readText(Charsets.UTF_8)
            LanSyncJson.backupIndexAdapter.fromJson(raw)?.backups.orEmpty()
        }.getOrDefault(emptyList())
    }

    private fun writeIndexInternal(backups: List<PreSyncBackupMeta>) {
        val indexFile = File(backupDir, INDEX_FILE_NAME)
        val json = LanSyncJson.backupIndexAdapter.toJson(PreSyncBackupIndex(backups))
        indexFile.writeText(json, Charsets.UTF_8)
    }
}
