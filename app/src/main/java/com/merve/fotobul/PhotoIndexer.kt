package com.merve.fotobul

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.common.model.DownloadConditions
import kotlinx.coroutines.*
import java.util.Locale


private val dictionary = mapOf(
    "cat" to "kedi",
    "dog" to "köpek",
    "car" to "araba otomobil",
    "food" to "yemek yiyecek",
    "person" to "insan kişi",
    "plant" to "bitki",
    "flower" to "çiçek",
    "tree" to "ağaç",
    "sky" to "gökyüzü",
    "beach" to "plaj sahil",
    "sea" to "deniz",
    "mountain" to "dağ",
    "bird" to "kuş",
    "animal" to "hayvan",
    "building" to "bina",
    "book" to "kitap",
    "bicycle" to "bisiklet",
    "computer" to "bilgisayar"
)

// İndeksleme yalnızca bir fotoğraf yeni ya da değişmişse model çalıştırır.
internal suspend fun indexPhotos(
    context: Context,
    database: PhotoDatabase,
    gallery: List<GalleryPhoto>,
    onProgress: suspend (String) -> Unit
): Int = withContext(Dispatchers.IO) {
    val existing = database.getAll().associateBy { it.uri }
    val pending = gallery.filter { existing[it.uri]?.modified != it.modified }
    if (pending.isEmpty()) return@withContext 0

    val labeler = ImageLabeling.getClient(
        ImageLabelerOptions.Builder().setConfidenceThreshold(0.5f).build()
    )
    val translator = Translation.getClient(
        TranslatorOptions.Builder()
            .setSourceLanguage(TranslateLanguage.ENGLISH)
            .setTargetLanguage(TranslateLanguage.TURKISH)
            .build()
    )
    val translationCache = mutableMapOf<String, String>()
    var failed = 0

    try {
        onProgress("Çeviri modeli hazırlanıyor...")
        Tasks.await(translator.downloadModelIfNeeded(DownloadConditions.Builder().build()))

        pending.forEachIndexed { index, photo ->
            currentCoroutineContext().ensureActive()
            onProgress("Fotoğraflar analiz ediliyor: ${index + 1}/${pending.size}")
            try {
                val image = InputImage.fromFilePath(context, Uri.parse(photo.uri))
                ModelCalls.images.incrementAndGet()
                val labels = Tasks.await(labeler.process(image))
                val tags = labels
                    .sortedByDescending { it.confidence }
                    .take(8)
                    .map { label ->
                        val english = label.text
                        dictionary[english.lowercase(Locale.ROOT)]
                            ?: translationCache.getOrPut(english) {
                                ModelCalls.translations.incrementAndGet()
                                Tasks.await(translator.translate(english))
                            }
                    }
                    .distinct()
                    .joinToString(" • ")
                database.save(PhotoRecord(photo.uri, photo.modified, tags))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed++
            }
        }
    } finally {
        labeler.close()
        translator.close()
    }
    failed
}

internal object ModelCalls {
    val images = java.util.concurrent.atomic.AtomicLong()
    val translations = java.util.concurrent.atomic.AtomicLong()
}
