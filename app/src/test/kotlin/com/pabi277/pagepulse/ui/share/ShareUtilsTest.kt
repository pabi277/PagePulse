package com.pabi277.pagepulse.ui.share

import android.content.Intent
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ShareUtilsTest {

    private fun auditDir(id: String): File =
        File(RuntimeEnvironment.getApplication().filesDir, "audits/$id").apply { mkdirs() }

    @Test
    fun `share zip requires the artifact`() {
        val context = RuntimeEnvironment.getApplication()
        assertFalse(ShareUtils.shareAuditZip(context, "missing-audit"))
        val audit = auditDir("with-zip")
        File(audit, "report.zip").writeBytes(byteArrayOf(0x50, 0x4b, 0x03, 0x04))
        assertTrue(ShareUtils.shareAuditZip(context, "with-zip"))
        val next = shadowOf(context).nextStartedActivity
        assertTrue(next.action == Intent.ACTION_SEND)
        assertTrue(next.type == "application/zip")
    }

    @Test
    fun `open report requires report html`() {
        val context = RuntimeEnvironment.getApplication()
        assertFalse(ShareUtils.openAuditReport(context, "missing-audit"))
        val audit = auditDir("with-report")
        val shots = File(audit, "shots").apply { mkdirs() }
        File(shots, "report.html").writeText("<html></html>")
        assertTrue(ShareUtils.openAuditReport(context, "with-report"))
        val next = shadowOf(context).nextStartedActivity
        assertTrue(next.action == Intent.ACTION_VIEW)
        assertTrue(next.type == "text/html")
    }
}
