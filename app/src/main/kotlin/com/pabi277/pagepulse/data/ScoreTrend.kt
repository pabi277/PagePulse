package com.pabi277.pagepulse.data

/**
 * History trend: for one audit, the score change vs the previous audit of
 * the same URL (null when either side has no score). Pure — unit-tested.
 */
object ScoreTrend {

    fun delta(records: List<AuditRecord>, record: AuditRecord): Int? {
        val mine = record.feelScore ?: return null
        val previous = records
            .filter {
                it.url == record.url &&
                    it.createdAtEpochMs < record.createdAtEpochMs &&
                    it.feelScore != null
            }
            .maxByOrNull { it.createdAtEpochMs }
            ?: return null
        return mine - (previous.feelScore ?: return null)
    }
}
