package com.merve.fotobul

import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Test

class GalleryBenchmark {
    @Test fun measure() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val gallery = readGallery(ctx)
        val local = gallery.filter { it.uri.substringAfterLast("/").toInt() in 53..69 }
        val all = local + gallery.filter { it.uri.substringAfterLast("/").toInt() in 71..198 }
        check(local.size == 17 && all.size == 145)
        val file = ctx.filesDir.resolve("metrics145.csv")
        file.writeText("trial,stage,ns,images,translations,count\n")
        val name = "benchmark145.db"
        repeat(5) { trial ->
            suspend fun measureStage(stage: String, block: suspend () -> Int) {
                val a = ModelCalls.images.get()
                val b = ModelCalls.translations.get()
                val start = System.nanoTime()
                val count = block()
                val ns = System.nanoTime() - start
                file.appendText("$trial,$stage,$ns,${ModelCalls.images.get()-a},${ModelCalls.translations.get()-b},$count\n")
            }
            ctx.deleteDatabase(name)
            PhotoDatabase(ctx,name).use { db ->
                measureStage("E1") { indexPhotos(ctx,db,local) {} }
                check(db.getAll().size == 17)
                measureStage("E3") { indexPhotos(ctx,db,all) {} }
                check(db.getAll().size == 145)
                measureStage("E4") { indexPhotos(ctx,db,all) {} }
                val index = SearchIndex(db.getAll())
                measureStage("E2") { index.search("köpek").size }
                check(index.search("KOPEK") == index.search("köpek"))
                db.saveCustomTags(local.first().uri,"kar mavi")
            }
            measureStage("E5") {
                PhotoDatabase(ctx,name).use { db ->
                    val records = db.getAll()
                    check(SearchIndex(records).search("mavi kâr").any { it.uri == local.first().uri })
                    records.size
                }
            }
        }
        ctx.deleteDatabase(name)
        ctx.openOrCreateDatabase(name,0,null).use {
            it.execSQL("CREATE TABLE photos(uri TEXT PRIMARY KEY, modified INTEGER NOT NULL, tags TEXT NOT NULL)")
            it.execSQL("INSERT INTO photos VALUES ('test',1,'kedi')")
            it.version = 1
        }
        PhotoDatabase(ctx,name).use {
            check(it.getAll().single().tags == "kedi")
            it.saveCustomTags("test","köpek")
            check(it.getAll().single().searchableTags == "köpek")
            it.saveCustomTags("test"," ")
            check(it.getAll().single().searchableTags == "kedi")
            check(it.readableDatabase.version == 3)
        }
        ctx.deleteDatabase(name)
        Unit
    }
}
