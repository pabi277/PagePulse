package com.pabi277.pagepulse.ui.share

import android.content.Intent
import androidx.core.content.IntentCompat
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShareUtilsTest {

    private fun auditDir(id: String): File =
        File(RuntimeEnvironment.getApplication().filesDir, "audits/$id").apply { mkdirs() }

    @Test
    fun `missing artifacts yield null intents and false launches`() {
        val context = RuntimeEnvironment.getApplication()
        assertFalse(ShareUtils.shareAuditZip(context, "missing-audit"))
        assertFalse(ShareUtils.openAuditReport(context, "missing-audit"))
        // Builders are the testable surface (Robolectric has no system UI
        // to host a chooser, so launching is covered by the false paths).
        org.junit.Assert.assertNull(ShareUtils.shareZipIntent(context, "missing-audit"))
        org.junit.Assert.assertNull(ShareUtils.openReportIntent(context, "missing-audit"))
    }

    @Test
    fun `share and open intents carry granted content uris`() {
        // One method for both positives: FileProvider caches its path
        // strategy statically and Robolectric uses a fresh dataDir per
        // method — a second positive test would resolve stale roots.
        val context = RuntimeEnvironment.getApplication()
        val audit = auditDir("with-artifacts")
        File(audit, "report.zip").writeBytes(byteArrayOf(0x50, 0x4b, 0x03, 0x04))
        val shots = File(audit, "shots").apply { mkdirs() }
        File(shots, "report.html").writeText("<html></html>")

        val chooser = ShareUtils.shareZipIntent(context, "with-artifacts")
        assertNotNull(chooser)
        assertEquals(Intent.ACTION_CHOOSER, chooser!!.action)
        val send = IntentCompat.getParcelableExtra(chooser, Intent.EXTRA_INTENT, Intent::class.java)
        assertNotNull(send)
        assertEquals(Intent.ACTION_SEND, send!!.action)
        assertEquals("application/zip", send.type)
        val stream = IntentCompat.getParcelableExtra(send, Intent.EXTRA_STREAM, android.net.Uri::class.java)
        assertNotNull(stream)
        assertEquals("com.pabi277.pagepulse.fileprovider", stream!!.authority)
        assertTrue(send.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)

        val view = ShareUtils.openReportIntent(context, "with-artifacts")
        assertNotNull(view)
        assertEquals(Intent.ACTION_VIEW, view!!.action)
        assertEquals("text/html", view.type)
        assertEquals("com.pabi277.pagepulse.fileprovider", view.data!!.authority)
        assertTrue(view.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test
    fun `download filename sanitizes host and missing zip returns null`() {
        val context = RuntimeEnvironment.getApplication()
        assertEquals(
            "PagePulse-pabi277.github.io-849164.zip",
            ShareUtils.downloadFileName("pabi277.github.io", "a1797849164"),
        )
        assertEquals("PagePulse-audit-report.zip", ShareUtils.downloadFileName(null, "___"))
        org.junit.Assert.assertNull(ShareUtils.saveAuditZipToDownloads(context, "missing-audit", "example.com"))
    }
}
