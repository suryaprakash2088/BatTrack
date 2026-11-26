package com.example.data.export

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

enum class ExportFormat(
    val extension: String,
    val mimeType: String,
    val shortLabel: String,
    val displayLabel: String
) {
    CSV(
        extension = "csv",
        mimeType = "text/csv",
        shortLabel = "CSV",
        displayLabel = "CSV Spreadsheet (.csv)"
    ),
    JSON(
        extension = "json",
        mimeType = "application/json",
        shortLabel = "JSON",
        displayLabel = "JSON Backup (.json)"
    )
}

data class ExportedMatchFile(
    val file: File,
    val uri: Uri,
    val format: ExportFormat,
    val fileName: String
)

object MatchFileExporter {

    private const val EXPORTS_DIR = "exports"

    fun writeExportFile(
        context: Context,
        baseFileName: String,
        format: ExportFormat,
        content: String
    ): ExportedMatchFile {
        val sanitizedBase = baseFileName
            .lowercase()
            .replace(Regex("[^a-z0-9_-]+"), "_")
            .trim('_')
            .ifBlank { "battrack_match_export" }
        val fileName = "$sanitizedBase.${format.extension}"
        val exportsDir = File(context.cacheDir, EXPORTS_DIR).apply { mkdirs() }
        val file = File(exportsDir, fileName)
        file.writeText(content, Charsets.UTF_8)

        val authority = "${context.packageName}.fileprovider"
        val uri = FileProvider.getUriForFile(context, authority, file)
        return ExportedMatchFile(
            file = file,
            uri = uri,
            format = format,
            fileName = fileName
        )
    }

    fun buildShareIntent(
        exported: ExportedMatchFile,
        subject: String,
        chooserTitle: String
    ): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = exported.format.mimeType
            putExtra(Intent.EXTRA_STREAM, exported.uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            clipData = ClipData.newRawUri(exported.fileName, exported.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun exportAndShare(
        context: Context,
        baseFileName: String,
        format: ExportFormat,
        content: String,
        subject: String,
        chooserTitle: String
    ): ExportedMatchFile {
        val exported = writeExportFile(context, baseFileName, format, content)
        val shareIntent = buildShareIntent(exported, subject, chooserTitle)
        try {
            context.startActivity(shareIntent)
        } catch (_: ActivityNotFoundException) {
            // File is still written and ready at exported.uri if no share handler exists.
        } catch (_: android.util.AndroidRuntimeException) {
            shareIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { context.startActivity(shareIntent) }
        }
        return exported
    }
}
