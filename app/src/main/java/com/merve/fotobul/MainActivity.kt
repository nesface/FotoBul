package com.merve.fotobul

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import com.google.mlkit.common.model.DownloadConditions
import com.merve.fotobul.ui.theme.FotoBulTheme
import kotlinx.coroutines.*
import java.text.Normalizer
import java.util.Locale


private fun hasPermission(context: Context, permission: String): Boolean =
    ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED

private fun galleryPermissions(): Array<String> = when {
    Build.VERSION.SDK_INT >= 34 -> arrayOf(
        Manifest.permission.READ_MEDIA_IMAGES,
        Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
    )
    Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
    else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
}

private fun canReadGallery(context: Context): Boolean =
    galleryPermissions().any { hasPermission(context, it) }

// MediaStore sadece uygulamaya erişim izni verilen fotoğrafları döndürür.
internal fun readGallery(context: Context): List<GalleryPhoto> {
    val photos = mutableListOf<GalleryPhoto>()
    val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.DATE_MODIFIED
    )
    val cursor = context.contentResolver.query(
        collection, projection, null, null,
        "${MediaStore.Images.Media.DATE_MODIFIED} DESC"
    ) ?: error("Galeri okunamadı.")

    cursor.use {
        val idColumn = it.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
        val modifiedColumn =
            it.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
        while (it.moveToNext()) {
            val uri = ContentUris.withAppendedId(collection, it.getLong(idColumn))
            photos.add(GalleryPhoto(uri.toString(), it.getLong(modifiedColumn)))
        }
    }
    return photos
}

class MainActivity : ComponentActivity() {
    private var resumeCount by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FotoBulTheme {
                FotoBulScreen(resumeCount)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeCount++
    }
}

@Composable
private fun FotoBulScreen(resumeCount: Int) {
    val context = LocalContext.current.applicationContext
    val database = remember { PhotoDatabase(context) }
    val scope = rememberCoroutineScope()

    var query by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Başlamak için galeri izni verin.") }
    var busy by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    var galleryCount by remember { mutableIntStateOf(0) }
    var records by remember { mutableStateOf(emptyList<PhotoRecord>()) }

    var editingPhoto by remember { mutableStateOf<PhotoRecord?>(null) }
    var editText by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        status = if (canReadGallery(context)) {
            "Galeri erişimi sağlandı."
        } else {
            "Galeri erişim izni verilmedi."
        }
        reload++
    }

    LaunchedEffect(resumeCount, reload) {
        records = emptyList()
        galleryCount = 0
        if (canReadGallery(context)) {
            try {
                val (gallery, saved) = withContext(Dispatchers.IO) {
                    val photos = readGallery(context)
                    val indexed = database.getAll().associateBy { it.uri }
                    val visible = photos.mapNotNull { photo ->
                        indexed[photo.uri]?.takeIf { it.modified == photo.modified }
                    }
                    photos to visible
                }
                galleryCount = gallery.size
                records = saved
                if (status == "Başlamak için galeri izni verin.") {
                    status = "Galeri erişimi sağlandı."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "Galeri okunamadı: ${e.message}"
            }
        }
    }

    // Arama sırasında ML Kit çağrılmaz.
    // Kişisel etiketler varsa onlar otomatik etiketlerin yerine kullanılır.
    val searchIndex = remember(records) { SearchIndex(records) }
    val results = remember(query, searchIndex) { searchIndex.search(query) }

    fun persistCustomTags(photo: PhotoRecord, text: String) {
        if (saving) return
        scope.launch {
            saving = true
            try {
                withContext(Dispatchers.IO) {
                    database.saveCustomTags(photo.uri, text)
                }
                status = if (text.isBlank()) {
                    "Otomatik etiketler geri yüklendi."
                } else {
                    "Kişisel etiketler kaydedildi."
                }
                editingPhoto = null
                reload++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                status = "Etiket kaydetme hatası: ${e.message}"
                editingPhoto = null
            } finally {
                saving = false
            }
        }
    }

    editingPhoto?.let { photo ->
        AlertDialog(
            onDismissRequest = { if (!saving) editingPhoto = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Etiketleri düzenle", fontWeight = FontWeight.Bold) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Fotoğrafa kendi etiketlerini ekle veya yanlış etiketleri düzelt. " +
                                "Etiketleri virgülle ayırabilirsin."
                    )
                    OutlinedTextField(
                        shape = RoundedCornerShape(16.dp),
                        value = editText,
                        onValueChange = { editText = it },
                        label = { Text("Türkçe etiketler") },
                        placeholder = { Text("Sümela Manastırı, Trabzon, manzara") },
                        minLines = 3,
                        maxLines = 6,
                        enabled = !saving,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Otomatik: ${photo.tags.ifBlank { "Etiket yok" }}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (photo.customTags != null) {
                        OutlinedButton(
                            onClick = { persistCustomTags(photo, "") },
                            enabled = !saving
                        ) {
                            Text("Otomatik etiketlere dön")
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { persistCustomTags(photo, editText) },
                    enabled = !saving && editText.isNotBlank()
                ) {
                    Text("Kaydet")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (!saving) editingPhoto = null },
                    enabled = !saving
                ) {
                    Text("Vazgeç")
                }
            }
        )
    }

    val colors = MaterialTheme.colorScheme
    Scaffold { padding ->
        Column(Modifier.fillMaxSize().padding(padding).imePadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(painterResource(R.drawable.fotobul_mark), null, Modifier.size(42.dp).clip(RoundedCornerShape(13.dp)))
                Spacer(Modifier.width(10.dp))
                Text("FotoBul", fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = (-0.7).sp,
                    modifier = Modifier.weight(1f))
                OutlinedButton(
                    onClick = { permissionLauncher.launch(galleryPermissions()) },
                    enabled = !busy && !saving,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Text("Galeri erişim izni", style = MaterialTheme.typography.labelMedium)
                }
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { Icon(painterResource(R.drawable.fb_search), "Fotoğraf ara", tint = colors.primary) },
                placeholder = { Text("Fotoğraf ara…", color = colors.onSurfaceVariant) },
                shape = RoundedCornerShape(22.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = colors.surface,
                    focusedContainerColor = colors.surface,
                    unfocusedBorderColor = colors.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)
            )
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Stat("Galeri", galleryCount, R.drawable.fb_gallery, Modifier.weight(1f))
                            Stat("İndeks", records.size, R.drawable.fb_stack, Modifier.weight(1f))
                            Stat("Sonuç", results.size, R.drawable.fb_search, Modifier.weight(1f), true)
                        }
                        Button(
                            onClick = {
                                if (!canReadGallery(context)) {
                                    permissionLauncher.launch(galleryPermissions())
                                } else {
                                    scope.launch {
                                        busy = true
                                        try {
                                            val gallery = withContext(Dispatchers.IO) {
                                                readGallery(context)
                                            }
                                            galleryCount = gallery.size
                                            val failed = indexPhotos(context, database, gallery) { message ->
                                                withContext(Dispatchers.Main) { status = message }
                                            }
                                            status = if (failed == 0) {
                                                "İndeks güncel!"
                                            } else {
                                                "İndeks güncellendi. $failed fotoğraf analiz edilemedi."
                                            }
                                        } catch (e: CancellationException) {
                                            throw e
                                        } catch (e: Exception) {
                                            status = "Hata: ${e.message}"
                                        } finally {
                                            busy = false
                                            reload++
                                        }
                                    }
                                }
                            },
                            enabled = !busy && !saving,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
                        ) {
                            Icon(painterResource(R.drawable.fb_scan), null, Modifier.size(20.dp))
                            Spacer(Modifier.width(9.dp))
                            Text(if (busy) "Analiz ediliyor..." else "Fotoğrafları indeksle")
                        }
                        if (busy) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(status, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                }
                if (results.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }) {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = 36.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(painterResource(R.drawable.fb_gallery), null, Modifier.size(36.dp), tint = colors.primary)
                            Text(
                                if (records.isEmpty()) "Henüz indekslenmiş fotoğraf yok."
                                else "Aramanızla eşleşen fotoğraf bulunamadı.",
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    items(results, key = { it.uri }) { photo ->
                        PhotoCard(photo, enabled = !busy && !saving) {
                            editingPhoto = photo
                            editText = photo.searchableTags
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Stat(label: String, count: Int, icon: Int, modifier: Modifier, highlight: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = if (highlight) colors.primaryContainer else colors.surface
    ) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(painterResource(icon), null, Modifier.size(16.dp), tint = colors.primary)
                Spacer(Modifier.width(5.dp))
                Text(label, style = MaterialTheme.typography.labelMedium)
            }
            Text(count.toString(), fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PhotoCard(photo: PhotoRecord, enabled: Boolean, onEdit: () -> Unit) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, photo.uri, photo.modified) {
        value = withContext(Dispatchers.IO) {
            try {
                val uri = Uri.parse(photo.uri)
                if (Build.VERSION.SDK_INT >= 29) {
                    context.contentResolver.loadThumbnail(uri, Size(300, 300), null)
                } else {
                    val options = BitmapFactory.Options().apply { inSampleSize = 4 }
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, options)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                null
            }
        }
    }

    val colors = MaterialTheme.colorScheme
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = colors.surface),
        border = BorderStroke(1.dp, colors.outlineVariant)
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1.18f), contentAlignment = Alignment.Center) {
            bitmap?.let { image ->
                Image(
                    bitmap = image.asImageBitmap(),
                    contentDescription = photo.searchableTags,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
            } ?: Icon(painterResource(R.drawable.fb_gallery), "Fotoğraf", tint = colors.outline)
        }
        val preview = remember(photo.searchableTags) {
            photo.searchableTags.split('•', ',', ';', '\n')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .take(2)
                .joinToString(" • ") { if (it.length > 15) it.take(14) + "…" else it }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = preview.ifBlank { "Etiket yok" },
                modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium,
                minLines = 2, maxLines = 2, overflow = TextOverflow.Ellipsis
            )
            IconButton(onClick = onEdit, enabled = enabled, modifier = Modifier.size(48.dp)) {
                Icon(
                    painterResource(R.drawable.fb_pencil),
                    contentDescription = "Etiketleri düzenle",
                    modifier = Modifier.size(18.dp),
                    tint = if (enabled) colors.primary else colors.outline
                )
            }
        }
    }
}
