package com.pabi277.pagepulse.data

import java.io.File
import java.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * App-private audit history: filesDir/audits/index.json. Synchronous file IO
 * — callers dispatch to Dispatchers.IO (AppFlow: filesDir JSON, no DB).
 *
 * Concurrency & durability (audit fix M1, 2026-12-21): every reader/writer
 * serialises through one process-wide lock (instances are created ad hoc in
 * ViewModels and the re-audit worker, so a per-instance lock would not
 * protect the shared file), and writes land via tmp-file + atomic rename so
 * a crash mid-write can never leave a corrupt index behind.
 */
class AuditIndex(private val root: File) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val indexFile: File get() = File(root, "index.json")
    private val tmpFile: File get() = File(root, "index.json.tmp")

    /** Newest first. Missing file → empty list. Unreadable/corrupt → throws IOException-ish to the caller. */
    fun read(): List<AuditRecord> = synchronized(LOCK) { readLocked() }

    fun write(records: List<AuditRecord>) {
        synchronized(LOCK) { writeLocked(records) }
    }

    fun upsert(record: AuditRecord) {
        synchronized(LOCK) {
            val current = readLocked()
            val existing = current.firstOrNull { it.id == record.id }
            // Re-persists of the same audit (report sync, flag) keep the
            // original creation time so history order never shuffles.
            val merged = if (existing != null) {
                record.copy(createdAtEpochMs = existing.createdAtEpochMs)
            } else {
                record
            }
            writeLocked(current.filterNot { it.id == record.id } + merged)
        }
    }

    fun delete(id: String) {
        synchronized(LOCK) {
            writeLocked(readLocked().filterNot { it.id == id })
            // Per-audit folder (screenshots/report) is cleaned up alongside the index row.
            File(root, id).deleteRecursively()
        }
    }

    /** Removes every audit record and all stored artifact folders. */
    fun clearAll() {
        synchronized(LOCK) { root.deleteRecursively() }
    }

    private fun readLocked(): List<AuditRecord> {
        if (!indexFile.exists()) return emptyList()
        val text = indexFile.readText()
        val parsed = try {
            json.decodeFromString(AuditIndexFile.serializer(), text)
        } catch (e: SerializationException) {
            throw IOException("corrupt index.json", e)
        } catch (e: IllegalArgumentException) {
            throw IOException("corrupt index.json", e)
        }
        return parsed.records.sortedByDescending { it.createdAtEpochMs }
    }

    private fun writeLocked(records: List<AuditRecord>) {
        root.mkdirs()
        val ordered = records.sortedByDescending { it.createdAtEpochMs }
        val payload = json.encodeToString(
            AuditIndexFile.serializer(),
            AuditIndexFile(records = ordered),
        )
        // Write beside the target, then swap atomically — a crash between the
        // two lines leaves the previous index fully intact.
        tmpFile.writeText(payload)
        if (!tmpFile.renameTo(indexFile)) {
            // rename-over-existing can fail on some filesystems; retry after
            // removing the old file (still no torn in-place write).
            indexFile.delete()
            if (!tmpFile.renameTo(indexFile)) {
                tmpFile.delete()
                throw IOException("could not replace index.json")
            }
        }
    }

    companion object {
        /** One lock for the single shared index file across all instances. */
        private val LOCK = Any()
    }
}
