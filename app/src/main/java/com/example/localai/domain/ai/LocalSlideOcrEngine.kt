package com.example.localai.domain.ai

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class LocalSlideOcrEngine @Inject constructor() {
    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    suspend fun extractSlideText(bitmap: Bitmap): String = suspendCancellableCoroutine { continuation ->
        val image = InputImage.fromBitmap(bitmap, 0)
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val cleanedText = cleanOcrText(visionText.text)
                if (continuation.isActive) continuation.resume(cleanedText)
            }
            .addOnFailureListener {
                if (continuation.isActive) continuation.resume("")
            }
    }

    fun cleanOcrText(rawText: String): String {
        if (rawText.isBlank()) return ""
        return rawText
            .replace(Regex("(\\w+)-\\s*\\n\\s*(\\w+)"), "$1$2") // Join words hyphenated across lines
            .replace(Regex("[\\r\\t\\v]"), " ")
            .replace(Regex(" {2,}"), " ")
            .replace(Regex(" ([,\\.\\?!;:])"), "$1")
            .trim()
    }
}
