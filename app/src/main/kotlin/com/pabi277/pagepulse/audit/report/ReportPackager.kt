package com.pabi277.pagepulse.audit.report

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * ZIP export: one folder with report.html, findings.json, score-card.png
 * and the screenshots — unzipped, the report's relative image paths work.
 */
object ReportPackager {

    const val ZIP_NAME = "report.zip"

    /** Packages every file in the audit shots folder into report.zip. */
    fun packageAudit(auditDir: File): File? {
        val shots = File(auditDir, "shots")
        if (!shots.isDirectory) return null
        val files = shots.listFiles()?.filter { it.isFile }?.sortedBy { it.name }
        if (files.isNullOrEmpty()) return null
        val zip = File(auditDir, ZIP_NAME)
        ZipOutputStream(BufferedOutputStream(FileOutputStream(zip))).use { out ->
            for (f in files) {
                out.putNextEntry(ZipEntry(f.name))
                BufferedInputStream(FileInputStream(f)).use { input -> input.copyTo(out) }
                out.closeEntry()
            }
        }
        return zip
    }
}
