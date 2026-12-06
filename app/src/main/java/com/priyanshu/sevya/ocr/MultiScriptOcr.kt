package com.priyanshu.sevya.ocr

import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * Runs both bundled script recognizers so Hindi (Devanagari) and Latin text
 * can be extracted from the same image. A partial recognizer success is kept.
 * Both models are bundled with the app; no first-use model download is required.
 */
object MultiScriptOcr {
    fun process(
        image: InputImage,
        onSuccess: (String) -> Unit,
        onFailure: () -> Unit
    ) {
        val latin = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        val devanagari = TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
        val latinTask = latin.process(image)
        val devanagariTask = devanagari.process(image)

        Tasks.whenAllComplete(latinTask, devanagariTask)
            .addOnSuccessListener { completed ->
                val extracted = completed.mapNotNull { task ->
                    if (!task.isSuccessful) null
                    else try {
                        (task.result as? Text)?.text?.trim()?.takeIf { it.isNotBlank() }
                    } catch (_: Exception) { null }
                }.distinct()
                if (extracted.isEmpty()) onFailure()
                else onSuccess(extracted.joinToString("\n"))
            }
            .addOnFailureListener { onFailure() }
            .addOnCompleteListener {
                latin.close()
                devanagari.close()
            }
    }
}
