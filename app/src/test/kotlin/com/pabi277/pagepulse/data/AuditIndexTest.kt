package com.pabi277.pagepulse.data

import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AuditIndexTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private fun index() = AuditIndex(File(tmp.root, "audits"))

    @Test
    fun `missing index reads as empty`() {
        assertTrue(index().read().isEmpty())
    }

    @Test
    fun `write then read round-trips newest first`() {
        val idx = index()
        idx.write(
            listOf(
                AuditRecord("old", "https://a.com", 100L, 50, 3),
                AuditRecord("new", "https://b.com", 200L, 80, 1),
            ),
        )
        val rows = idx.read()
        assertEquals(listOf("new", "old"), rows.map { it.id })
        assertEquals(80, rows[0].feelScore)
        assertEquals(3, rows[1].findingCount)
    }

    @Test
    fun `upsert replaces same id`() {
        val idx = index()
        idx.upsert(AuditRecord("1", "https://a.com", 100L))
        idx.upsert(AuditRecord("1", "https://a.com", 100L, feelScore = 66))
        val rows = idx.read()
        assertEquals(1, rows.size)
        assertEquals(66, rows[0].feelScore)
    }

    @Test
    fun `delete removes row and audit folder`() {
        val idx = index()
        idx.upsert(AuditRecord("gone", "https://a.com", 100L))
        val folder = File(tmp.root, "audits/gone")
        folder.mkdirs()
        File(folder, "shot.png").writeBytes(byteArrayOf(1, 2, 3))
        idx.delete("gone")
        assertTrue(idx.read().isEmpty())
        assertFalse(folder.exists())
    }

    @Test(expected = IOException::class)
    fun `corrupt index reports IOException`() {
        val root = File(tmp.root, "audits").apply { mkdirs() }
        File(root, "index.json").writeText("{ not json")
        AuditIndex(root).read()
    }

    // --- Durability & concurrency (audit fix M1, 2026-12-21) ---

    @Test
    fun `upsert keeps the original creation time`() {
        val idx = index()
        idx.upsert(AuditRecord("1", "https://a.com", 100L, feelScore = 50))
        idx.upsert(AuditRecord("1", "https://a.com", 999L, feelScore = 80))
        val rows = idx.read()
        assertEquals(1, rows.size)
        assertEquals(100L, rows[0].createdAtEpochMs)
        assertEquals(80, rows[0].feelScore)
    }

    @Test
    fun `write leaves no temp file behind`() {
        val idx = index()
        idx.write(listOf(AuditRecord("1", "https://a.com", 100L)))
        assertFalse(File(tmp.root, "audits/index.json.tmp").exists())
        assertEquals(1, idx.read().size)
    }

    @Test
    fun `concurrent upserts never lose records`() {
        val idx = index()
        val threads = (0 until 8).map { t ->
            Thread {
                for (i in 0 until 24) {
                    idx.upsert(AuditRecord("id-$t-$i", "https://a.com", (t * 100 + i).toLong()))
                }
            }
        }
        threads.forEach { it.start() }
        threads.forEach { it.join() }
        assertEquals(8 * 24, idx.read().size)
    }
}
