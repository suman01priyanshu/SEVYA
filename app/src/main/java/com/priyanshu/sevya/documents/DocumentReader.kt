package com.priyanshu.sevya.documents

import android.content.Context
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Xml
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.zip.ZipInputStream
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * On-device document extraction for PDF (render + OCR), DOCX and TXT.
 * PDF processing is capped to eight pages to protect memory and processing time.
 */
object DocumentReader {
    private const val MAX_CHARS = 50000
    private const val MAX_PDF_PAGES = 8
    private const val MAX_RENDER_EDGE = 1600

    fun read(context: Context, uri: Uri): String {
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val name = displayName(context, uri).lowercase()
        val extracted = when {
            mime == "application/pdf" || name.endsWith(".pdf") -> readPdf(context, uri)
            mime == "text/plain" || name.endsWith(".txt") -> readText(context, uri)
            mime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ||
                name.endsWith(".docx") -> readDocx(context, uri)
            else -> throw IllegalArgumentException("Supported formats: PDF, DOCX and TXT.")
        }.trim()
        if (extracted.isBlank()) throw IllegalArgumentException("Is document mein readable text nahi mila.")
        return extracted.take(MAX_CHARS)
    }

    private fun displayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) return cursor.getString(index).orEmpty()
            }
        }
        return uri.lastPathSegment.orEmpty()
    }

    private fun readText(context: Context, uri: Uri): String {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("Text file open nahi ho paayi.")
        return input.bufferedReader(Charsets.UTF_8).use { reader ->
            val out = StringBuilder()
            val buffer = CharArray(4096)
            while (out.length < MAX_CHARS) {
                val count = reader.read(buffer, 0, minOf(buffer.size, MAX_CHARS - out.length))
                if (count <= 0) break
                out.append(buffer, 0, count)
            }
            out.toString()
        }
    }

    private fun readDocx(context: Context, uri: Uri): String {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IllegalArgumentException("DOCX file open nahi ho paayi.")
        val out = StringBuilder()
        ZipInputStream(input).use { zip ->
            var entry = zip.nextEntry
            while (entry != null && out.length < MAX_CHARS) {
                if (entry.name == "word/document.xml") {
                    val parser = Xml.newPullParser()
                    parser.setInput(zip, "UTF-8")
                    var event = parser.eventType
                    while (event != org.xmlpull.v1.XmlPullParser.END_DOCUMENT && out.length < MAX_CHARS) {
                        if (event == org.xmlpull.v1.XmlPullParser.START_TAG && parser.name == "t") {
                            out.append(parser.nextText()).append(' ')
                        } else if (event == org.xmlpull.v1.XmlPullParser.END_TAG && parser.name == "p") {
                            out.append('\n')
                        }
                        event = parser.next()
                    }
                    break
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        if (out.isEmpty()) throw IllegalArgumentException("DOCX ke andar readable document text nahi mila.")
        return out.toString()
    }

    private fun readPdf(context: Context, uri: Uri): String {
        val descriptor = context.contentResolver.openFileDescriptor(uri, "r")
            ?: throw IllegalArgumentException("PDF file open nahi ho paayi.")
        val renderer = PdfRenderer(descriptor)
        val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val devanagari = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        val out = StringBuilder()
        try {
            val pagesToRead = minOf(renderer.pageCount, MAX_PDF_PAGES)
            for (index in 0 until pagesToRead) {
                val page = renderer.openPage(index)
                try {
                    val scale = minOf(1f, MAX_RENDER_EDGE.toFloat() / max(page.width, page.height).toFloat())
                    val width = max(1, (page.width * scale).roundToInt())
                    val height = max(1, (page.height * scale).roundToInt())
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    try {
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        val image = InputImage.fromBitmap(bitmap, 0)
                        val pieces = mutableListOf<String>()
                        try { Tasks.await(latin.process(image)).text.trim().takeIf { it.isNotBlank() }?.let { pieces.add(it) } }
                        catch (_: Exception) { }
                        try { Tasks.await(devanagari.process(image)).text.trim().takeIf { it.isNotBlank() }?.let { pieces.add(it) } }
                        catch (_: Exception) { }
                        if (pieces.isNotEmpty()) out.append("Page ").append(index + 1).append('\n')
                            .append(pieces.distinct().joinToString("\n")).append("\n\n")
                    } finally {
                        bitmap.recycle()
                    }
                } finally {
                    page.close()
                }
                if (out.length >= MAX_CHARS) break
            }
            if (renderer.pageCount > pagesToRead) {
                out.append("\nOnly the first ").append(pagesToRead).append(" pages were read from this PDF.")
            }
        } finally {
            latin.close()
            devanagari.close()
            renderer.close()
            descriptor.close()
        }
        if (out.isEmpty()) throw IllegalArgumentException("PDF pages se readable text extract nahi hua.")
        return out.toString()
    }
}
