package com.merve.fotobul

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.*


internal class PhotoDatabase(context: Context, name: String = "fotobul.db") :
    SQLiteOpenHelper(context, name, null, 3) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE photos (
                uri TEXT PRIMARY KEY,
                modified INTEGER NOT NULL,
                tags TEXT NOT NULL
            )
            """.trimIndent()
        )
        createCustomTagsTable(db)
        ensureVersion3Schema(db)
    }

    // Önceki sürüm 3 kurulumlarıyla aynı şemayı korur. Arama bu tabloyu kullanmaz.
    private fun ensureVersion3Schema(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS names(uri TEXT PRIMARY KEY, modified INTEGER, name TEXT NOT NULL)")
    }

    private fun createCustomTagsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS custom_tags (
                uri TEXT PRIMARY KEY,
                tags TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            createCustomTagsTable(db)
        }
        if (oldVersion < 3) {
            ensureVersion3Schema(db)
        }
    }

    fun save(photo: PhotoRecord) {
        val values = ContentValues().apply {
            put("uri", photo.uri)
            put("modified", photo.modified)
            put("tags", photo.tags)
        }
        val id = writableDatabase.insertWithOnConflict(
            "photos", null, values, SQLiteDatabase.CONFLICT_REPLACE
        )
        check(id != -1L) { "Fotoğraf indekse kaydedilemedi." }
        // custom_tags tablosuna dokunulmaz; kullanıcı etiketleri korunur.
    }

    fun saveCustomTags(uri: String, text: String) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) {
            writableDatabase.delete("custom_tags", "uri = ?", arrayOf(uri))
        } else {
            val values = ContentValues().apply {
                put("uri", uri)
                put("tags", trimmed)
            }
            val id = writableDatabase.insertWithOnConflict(
                "custom_tags", null, values, SQLiteDatabase.CONFLICT_REPLACE
            )
            check(id != -1L) { "Etiketler kaydedilemedi." }
        }
    }

    fun getAll(): List<PhotoRecord> {
        val result = mutableListOf<PhotoRecord>()
        readableDatabase.rawQuery(
            """
            SELECT p.uri, p.modified, p.tags, c.tags
            FROM photos p
            LEFT JOIN custom_tags c ON p.uri = c.uri
            """.trimIndent(),
            null
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(
                    PhotoRecord(
                        cursor.getString(0),
                        cursor.getLong(1),
                        cursor.getString(2),
                        if (cursor.isNull(3)) null else cursor.getString(3)?.takeIf { it.isNotBlank() }
                    )
                )
            }
        }
        return result
    }
}

