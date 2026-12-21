package com.pabi277.pagepulse.audit.report

import java.io.File
import java.util.zip.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReportPackagerTest {

    @get:Rule
    val tmp = TemporaryFolder()

    @Test
    fun `packages every shots file into report zip at audit root`() {
        val audit = tmp.newFolder("a123")
        val shots = File(audit, "shots").apply { mkdirs() }
        File(shots, "w360.png").writeBytes(byteArrayOf(1, 2, 3))
        File(shots, "report.html").writeText("<html></html>")
        File(shots, "findings.json").writeText("[]")
        File(shots, "score-card.png").writeBytes(byteArrayOf(9))

        val zip = ReportPackager.packageAudit(audit)
        assertNotNull(zip)
        assertEquals(File(audit, "report.zip"), zip)
        ZipFile(zip).use { zf ->
            val names = zf.entries().toList().map { it.name }.sorted()
            assertEquals(
                listOf("findings.json", "report.html", "score-card.png", "w360.png"),
                names,
            )
            val html = zf.getInputStream(zf.getEntry("report.html")).readBytes()
            assertEquals("<html></html>", String(html))
        }
    }

    @Test
    fun `missing shots dir returns null and writes nothing`() {
        val audit = tmp.newFolder("a456")
        assertTrue(ReportPackager.packageAudit(audit) == null)
        assertFalse(File(audit, ReportPackager.ZIP_NAME).exists())
    }

    @Test
    fun `empty shots dir returns null`() {
        val audit = tmp.newFolder("a789")
        File(audit, "shots").mkdirs()
        assertTrue(ReportPackager.packageAudit(audit) == null)
    }
}
