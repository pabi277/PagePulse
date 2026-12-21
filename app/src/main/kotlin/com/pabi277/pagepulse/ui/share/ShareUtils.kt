package com.pabi277.pagepulse.ui.share

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.pabi277.pagepulse.audit.report.ReportPackager
import java.io.File

/**
 * Outbound share / open-report intents via FileProvider (content URIs —
 * never file://). Builders return null when the artifact is missing so
 * tests can assert intent content without launching activities.
 */
object ShareUtils {

    private const val AUTHORITY = "com.pabi277.pagepulse.fileprovider"
    private const val SUBJECT = "PagePulse report"

    private fun auditDir(context: Context, auditId: String): File =
        File(context.filesDir, "audits/$auditId")

    /** Chooser for sharing `<audit>/report.zip` (report + JSON + card + shots). */
    fun shareZipIntent(context: Context, auditId: String): Intent? {
        val zip = File(auditDir(context, auditId), ReportPackager.ZIP_NAME)
        if (!zip.exists()) return null
        val uri = FileProvider.getUriForFile(context, AUTHORITY, zip)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, SUBJECT)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, SUBJECT)
    }

    /** VIEW intent for `<audit>/shots/report.html`. */
    fun openReportIntent(context: Context, auditId: String): Intent? {
        val html = File(File(auditDir(context, auditId), "shots"), "report.html")
        if (!html.exists()) return null
        val uri = FileProvider.getUriForFile(context, AUTHORITY, html)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/html")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun shareAuditZip(context: Context, auditId: String): Boolean =
        shareZipIntent(context, auditId)?.let { intent ->
            runCatching { context.startActivity(intent) }.isSuccess
        } ?: false

    fun openAuditReport(context: Context, auditId: String): Boolean =
        openReportIntent(context, auditId)?.let { intent ->
            runCatching { context.startActivity(intent) }.isSuccess
        } ?: false

    /** Share one PNG screenshot (e.g. from Terminal `shots` gallery) via FileProvider. */
    fun shareImage(context: Context, imageFile: File): Boolean {
        if (!imageFile.exists()) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(context, AUTHORITY, imageFile)
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(send, "Share screenshot"))
        }.isSuccess
    }
}
