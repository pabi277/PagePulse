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
    fun `negative lookups return false without the artifacts`() {
        val context = RuntimeEnvironment.getApplication()
        assertFalse(ShareUtils.shareAuditZip(context, "missing-audit"))
        assertFalse(ShareUtils.openAuditReport(context, "missing-audit"))
    }

    @Test
    fun `share zip and open report fire the right intents`() {
        // Both positives live in ONE method: FileProvider caches its path
        // strategy statically, and Robolectric uses a fresh dataDir per
        // method — a second positive test would resolve against stale roots.
        val context = RuntimeEnvironment.getApplication()
        val audit = auditDir("with-artifacts")
        File(audit, "report.zip").writeBytes(byteArrayOf(0x50, 0x4b, 0x03, 0x04))
        val shots = File(audit, "shots").apply { mkdirs() }
        File(shots, "report.html").writeText("<html></html>")

        assertTrue("shareAuditZip returned false", ShareUtils.shareAuditZip(context, "with-artifacts"))
        val chooser = shadowOf(context).nextStartedActivity
        assertTrue("chooser action=${chooser.action}", chooser.action == Intent.ACTION_CHOOSER)
        val send = chooser.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
        assertTrue(
            "send=$send action=${send?.action} type=${send?.type}",
            send != null &&
                send.action == Intent.ACTION_SEND &&
                send.type == "application/zip",
        )

        assertTrue("openAuditReport returned false", ShareUtils.openAuditReport(context, "with-artifacts"))
        val view = shadowOf(context).nextStartedActivity
        assertTrue("view action=${view.action}", view.action == Intent.ACTION_VIEW)
        assertTrue("view type=${view.type}", view.type == "text/html")
    }
}
