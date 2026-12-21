package com.pabi277.pagepulse.ui.share

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.pabi277.pagepulse.audit.report.ReportPackager
import java.io.File

/**
 * Outbound share, open-report, and save-to-Downloads helpers via FileProvider
 * and MediaStore.Downloads / SAF (content URIs — never file://, zero extra
 * storage permissions). Builders return null when the artifact is missing.
 */
object ShareUtils {

    private const val AUTHORITY = "com.pabi277.pagepulse.fileprovider"
    private const val SUBJECT = "PagePulse report"
    private const val ZIP_MIME = "application/zip"
    private const val MAX_HOST_LEN = 40
    private const val ID_SUFFIX_LEN = 6

    private fun auditDir(context: Context, auditId: String): File =
        File(context.filesDir, "audits/$auditId")

    private fun zipFile(context: Context, auditId: String): File =
        File(auditDir(context, auditId), ReportPackager.ZIP_NAME)

    /** Safe user-facing filename for saving `<audit>/report.zip` to Downloads. */
    fun downloadFileName(host: String?, auditId: String): String {
        val safeHost = host.orEmpty()
            .lowercase(java.util.Locale.US)
            .replace(Regex("[^a-z0-9.-]+"), "-")
            .trim('-', '.')
            .take(MAX_HOST_LEN)
            .ifBlank { "audit" }
        val suffix = auditId.filter { it.isLetterOrDigit() }.takeLast(ID_SUFFIX_LEN).ifBlank { "report" }
        return "PagePulse-$safeHost-$suffix.zip"
    }

    /** Chooser for sharing `<audit>/report.zip` (report + JSON + card + shots). */
    fun shareZipIntent(context: Context, auditId: String): Intent? {
        val zip = zipFile(context, auditId)
        if (!zip.exists()) return null
        val uri = FileProvider.getUriForFile(context, AUTHORITY, zip)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = ZIP_MIME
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

    /**
     * Save `<audit>/report.zip` into the user's Downloads folder via MediaStore
     * on API 29+ (no runtime permission). Returns the saved filename on success,
     * or null when missing / pre-Q (caller can fall back to SAF CreateDocument).
     */
    fun saveAuditZipToDownloads(context: Context, auditId: String, host: String? = null): String? {
        val zip = zipFile(context, auditId)
        if (!zip.exists() || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val fileName = downloadFileName(host, auditId)
        return runCatching {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, ZIP_MIME)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
            val wrote = resolver.openOutputStream(uri)?.use { out ->
                zip.inputStream().use { input -> input.copyTo(out) }
                true
            } ?: false
            if (!wrote) {
                resolver.delete(uri, null, null)
                return null
            }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            fileName
        }.getOrNull()
    }

    /** Copy `<audit>/report.zip` to a user-picked SAF document [destUri]. */
    fun copyZipToUri(context: Context, auditId: String, destUri: Uri): Boolean {
        val zip = zipFile(context, auditId)
        if (!zip.exists()) return false
        return runCatching {
            context.contentResolver.openOutputStream(destUri)?.use { out ->
                zip.inputStream().use { input -> input.copyTo(out) }
                true
            } ?: false
        }.getOrDefault(false)
    }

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
