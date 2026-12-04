package com.example.jobmatch

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper

/** Đọc nội dung CV từ file người dùng chọn (PDF hoặc văn bản). */
object CvParser {

    fun readText(context: Context, uri: Uri): String {
        val type = context.contentResolver.getType(uri) ?: ""
        val name = uri.toString().lowercase()
        return if (type.contains("pdf") || name.endsWith(".pdf")) {
            readPdf(context, uri)
        } else {
            readPlain(context, uri)
        }
    }

    private fun readPlain(context: Context, uri: Uri): String =
        context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""

    private fun readPdf(context: Context, uri: Uri): String {
        context.contentResolver.openInputStream(uri)?.use { input ->
            PDDocument.load(input).use { doc ->
                return PDFTextStripper().getText(doc)
            }
        }
        return ""
    }
}
