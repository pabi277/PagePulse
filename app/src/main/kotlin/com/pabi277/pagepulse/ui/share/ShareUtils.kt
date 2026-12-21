package com.pabi277.pagepulse.ui.share

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.pabi277.pagepulse.audit.report.ReportPackager
import java.io.File

/**
 * Outbound share / open-report intents via FileProvider (content URIs —
 * never file://). Each helper returns false when the artifact is missing.
 */
object ShareUtils {

    private const val AUTHORITY = "com.pabi277.pagepulse.fileprovider"

    private fun auditDir(context: Context, auditId: String): File =
        File(context.filesDir, "audits/$auditId")

    /** Share `<audit>/report.zip` (report + JSON + score card + shots). */
    fun shareAuditZip(context: Context, auditId: String): Boolean {
        val zip = File(auditDir(context, auditId), ReportPackager.ZIP_NAME)
        if (!zip.exists()) return false
        return shareFile(context, zip, "application/zip", "PagePulse report")
    }

    /** Open `<audit>/shots/report.html` in the user's browser. */
    fun openAuditReport(context: Context, auditId: String): Boolean {
        val html = File(File(auditDir(context, auditId), "shots"), "report.html")
        if (!html.exists()) return false
        val uri = FileProvider.getUriForFile(context, AUTHORITY, html)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/html")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    private fun shareFile(context: Context, file: File, mime: String, subject: String): Boolean {
        val uri = FileProvider.getUriForFile(context, AUTHORITY, file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, subject)
        return runCatching { context.startActivity(chooser) }.isSuccess
    }
}
