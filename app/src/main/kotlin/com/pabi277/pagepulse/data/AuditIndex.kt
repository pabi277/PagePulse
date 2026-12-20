package com.pabi277.pagepulse.data

import java.io.File
import java.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/**
 * App-private audit history: filesDir/audits/index.json. Synchronous file IO
 * — callers dispatch to Dispatchers.IO (AppFlow: filesDir JSON, no DB).
 */
class AuditIndex(private val root: File) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val indexFile: File get() = File(root, "index.json")

    /** Newest first. Missing file → empty list. Unreadable/corrupt → throws IOException-ish to the caller. */
    fun read(): List<AuditRecord> {
        if (!indexFile.exists()) return emptyList()
        val text = try {
            indexFile.readText()
        } catch (e: IOException) {
            throw e
        }
        val parsed = try {
            json.decodeFromString(AuditIndexFile.serializer(), text)
        } catch (e: SerializationException) {
            throw IOException("corrupt index.json", e)
        } catch (e: IllegalArgumentException) {
            throw IOException("corrupt index.json", e)
        }
        return parsed.records.sortedByDescending { it.createdAtEpochMs }
    }

    fun write(records: List<AuditRecord>) {
        root.mkdirs()
        val ordered = records.sortedByDescending { it.createdAtEpochMs }
        indexFile.writeText(json.encodeToString(AuditIndexFile.serializer(), AuditIndexFile(records = ordered)))
    }

    fun upsert(record: AuditRecord) {
        val current = read().filterNot { it.id == record.id }
        write(current + record)
    }

    fun delete(id: String) {
        write(read().filterNot { it.id == id })
        // Per-audit folder (screenshots/report) is cleaned by the report
        // storage once phase 5 lands; for now drop it if present.
        File(root, id).deleteRecursively()
    }
}
