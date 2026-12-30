package com.merve.fotobul

import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.*
import java.text.Normalizer
import java.util.Locale


internal data class GalleryPhoto(val uri: String, val modified: Long)

internal data class PhotoRecord(
    val uri: String,
    val modified: Long,
    val tags: String,
    val customTags: String? = null
) {
    // Kişisel etiket varsa kullanıcı düzeltmesi önceliklidir.
    // Yoksa otomatik etiketleri kullan.
    val searchableTags: String
        get() = customTags ?: tags
}

// Türkçe karakter, noktalama ve büyük/küçük harf normalizasyonu.
private fun normalize(text: String): String {
    return Normalizer.normalize(
        text.lowercase(Locale.forLanguageTag("tr-TR")),
        Normalizer.Form.NFD
    )
        .replace(Regex("\\p{M}+"), "")
        .replace('ı', 'i')
        .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
        .trim()
}


internal class SearchIndex(private val records: List<PhotoRecord>) {
    private val postings = mutableMapOf<String, MutableSet<Int>>()

    init {
        records.forEachIndexed { i, record ->
            normalize(record.searchableTags).split(" ").forEach { word ->
                if (word.isNotEmpty()) postings.getOrPut(word) { linkedSetOf() }.add(i)
            }
        }
    }

    fun search(query: String): List<PhotoRecord> {
        val terms = normalize(query).split(" ").filter { it.isNotEmpty() }.distinct()
        if (terms.isEmpty()) return records
        val lists = terms.map { postings[it] ?: return emptyList() }.sortedBy { it.size }
        return lists.first().filter { id -> lists.all { id in it } }.map { records[it] }
    }
}
