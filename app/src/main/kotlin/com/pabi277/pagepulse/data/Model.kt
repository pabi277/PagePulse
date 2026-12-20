package com.pabi277.pagepulse.data

import kotlinx.serialization.Serializable

/**
 * One row of the audit index (filesDir/audits/index.json). Fields grow with
 * later phases (score, screenshots…) — defaults keep old JSON readable.
 */
@Serializable
data class AuditRecord(
    val id: String,
    val url: String,
    val createdAtEpochMs: Long,
    val feelScore: Int? = null,
    val findingCount: Int = 0,
    val title: String? = null,
)

@Serializable
data class AuditIndexFile(
    val version: Int = 1,
    val records: List<AuditRecord> = emptyList(),
)
