package com.daynotedaily.app

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import java.io.*
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import java.util.zip.*
import org.json.*

private val imageName = Regex("[a-f0-9-]{36}[.]jpg")
private const val PHOTO_LIMIT = 8_000_000
private const val RECORD_LIMIT = 12_000_000
val Context.pictures get() = File(filesDir,"memories").also { it.mkdirs() }
fun Context.photo(name: String): File {
    require(name.matches(imageName))
    return File(pictures, name)
}
fun Context.loadPicture(name: String, width: Int): Bitmap? = runCatching {
    val open = {
        if (name.startsWith("content://")) requireNotNull(contentResolver.openInputStream(Uri.parse(name)))
        else photo(name).inputStream()
    }
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    open().use { BitmapFactory.decodeStream(it,null,options) }
    require(options.outWidth in 1..40000 && options.outHeight in 1..40000)
    options.inJustDecodeBounds = false
    options.inSampleSize = 1
    while (maxOf(options.outWidth,options.outHeight)/options.inSampleSize > width*1.5)
        options.inSampleSize *= 2
    open().use { BitmapFactory.decodeStream(it,null,options) }
}.getOrNull()

// Store a bounded, app-private JPEG. Gallery permissions are only needed during the copy.
fun Context.importPhoto(uri: Uri): String {
    require(uri.scheme=="content")
    val bitmap = if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(contentResolver,uri)) { decoder,info,_ ->
            val w = info.size.width
            val h = info.size.height
            val ratio = 1920.0 / maxOf(w,h)
            if (ratio < 1) decoder.setTargetSize(maxOf(1,(w*ratio).toInt()),maxOf(1,(h*ratio).toInt()))
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        val source = requireNotNull(loadPicture(uri.toString(),1600))
        val exif = runCatching { contentResolver.openInputStream(uri)?.use { ExifInterface(it) } }.getOrNull()
        val m = Matrix()
        val o = exif?.getAttributeInt(ExifInterface.TAG_ORIENTATION,1) ?: 1
        if(o in listOf(2,4,5,7)) m.setScale(-1f,1f)
        m.postRotate(when(o) { 3,4 -> 180f; 5,8 -> 270f; 6,7 -> 90f; else -> 0f })
        Bitmap.createBitmap(source,0,0,source.width,source.height,m,true)
    }
    val file = photo("${UUID.randomUUID()}.jpg")
    try {
        file.outputStream().buffered().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG,90,it)) }
        require(file.length() in 1L..PHOTO_LIMIT.toLong())
        return file.name
    } catch (e: Exception) { file.delete(); throw e }
    finally { bitmap.recycle() }
}

private fun Records.json(): ByteArray {
    val entries = journals.map { n ->
        JSONObject().put("date",n.date).put("mood",n.mood).put("photos",JSONArray(n.photos)).apply {
            noteColumns.forEachIndexed { i,k -> put(k,n.answers[i]) }
        }
    }
    val todos = tasks.map { t ->
        JSONObject().put("title",t.title).put("due",t.due).put("alarm",t.alarm).put("done",t.done)
            .put("category",t.category).put("priority",t.priority).put("details",t.details)
    }
    val transactions = expenses.map { e ->
        JSONObject().put("title",e.title).put("date",e.date).put("paisa",e.amount)
            .put("kind",e.kind).put("category",e.category)
    }
    return JSONObject().put("format","DayNoteDaily/1").put("journal",JSONArray(entries))
        .put("tasks",JSONArray(todos)).put("money",JSONArray(transactions))
        .apply { life?.let { l -> put("life",JSONObject().put("items",JSONArray(l.items.map { i ->
            JSONObject().put("id",i.id).put("kind",i.kind.name).put("title",i.title).put("category",i.category)
                .put("note",i.note).put("date",i.date).put("value",i.value).put("target",i.target)
        })).put("days",JSONArray(l.days.map { d -> JSONObject().put("id",d.id).put("date",d.date) }))) } }
        .toString().toByteArray().also { require(it.size <= RECORD_LIMIT) }
}
private fun JSONArray.objects() = (0 until length()).map { getJSONObject(it) }
private fun JSONObject.day(key: String) = getString(key).also {
    require(it.length==10 && LocalDate.parse(it).year in 1..9999)
}
private fun parseData(data: String): Records {
    val obj = JSONObject(data)
    require(obj.getString("format")=="DayNoteDaily/1")
    val notes = obj.getJSONArray("journal").objects().map { n ->
        val photos = n.getJSONArray("photos")
        Journal(n.day("date"),noteColumns.map { n.getString(it) },n.getString("mood"),
            (0 until photos.length()).map { photos.getString(it).also { path -> require(path.matches(imageName)) } })
    }
    require(notes.map { it.date }.distinct().size == notes.size)
    val tasks = obj.getJSONArray("tasks").objects().map { t ->
        val alarm = t.getString("alarm")
        if (alarm.isNotEmpty()) require(alarm.length==5 && LocalTime.parse(alarm).toString()==alarm)
        TaskItem(title=t.getString("title"),due=t.day("due"),alarm=alarm,done=t.getBoolean("done"),
            category=t.optString("category","General"),priority=t.optString("priority","Normal"),details=t.optString("details",""))
    }
    val transactions = obj.getJSONArray("money").objects().map { e ->
        Expense(title=e.getString("title"),date=e.day("date"),amount=e.getLong("paisa"),
            kind=e.getString("kind"),category=e.getString("category")).also {
            require(it.kind in listOf("Expense","Income") && it.amount in 1L..999999999999L)
        }
    }
    val life = if(obj.has("life")) obj.getJSONObject("life").let { l ->
        LifeData(l.getJSONArray("items").objects().map { i ->
            LifeItem(i.getString("id"),LifeKind.valueOf(i.getString("kind")),i.getString("title"),
                i.getString("category"),i.getString("note"),i.day("date"),i.getLong("value"),i.getLong("target"))
        },l.getJSONArray("days").objects().map { HabitDay(it.getString("id"),it.day("date")) }).checked()
    } else null
    return Records(notes,tasks,transactions,life)
}
fun Context.exportZip(uri: Uri, data: Records) {
    val raw = data.json()
    val photos = data.photos.sorted()
    photos.forEach { require(photo(it).isFile) }
    ZipOutputStream(requireNotNull(contentResolver.openOutputStream(uri,"wt")).buffered()).use { zip ->
        zip.putNextEntry(ZipEntry("records.json"))
        zip.write(raw)
        zip.closeEntry()
        photos.forEach { name ->
            zip.putNextEntry(ZipEntry("memories/$name"))
            photo(name).inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
        zip.putNextEntry(ZipEntry("complete"))
        zip.write(1)
        zip.closeEntry()
    }
}
private fun ZipInputStream.extract(name: String, limit: Int, out: OutputStream) {
    require(nextEntry?.name == name)
    val buffer = ByteArray(32768)
    var total = 0
    while(true) {
        val n = read(buffer)
        if(n < 0) break
        total += n
        require(total <= limit)
        out.write(buffer,0,n)
    }
    closeEntry()
}
// Stage every photo under a new name and check the archive before replacing any rows.
fun Context.restoreZip(uri: Uri, db: DayNoteDb) {
    val staged = mutableMapOf<String,String>()
    try {
        val records = ZipInputStream(requireNotNull(contentResolver.openInputStream(uri)).buffered()).use { zip ->
            val raw = ByteArrayOutputStream()
            zip.extract("records.json", RECORD_LIMIT, raw)
            val data = parseData(raw.toString("UTF-8"))
            data.photos.sorted().forEach { key ->
                val target = photo("${UUID.randomUUID()}.jpg")
                staged[key] = target.name
                require(target.parentFile!!.usableSpace > PHOTO_LIMIT*2L)
                target.outputStream().use { zip.extract("memories/$key", PHOTO_LIMIT, it) }
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(target.path,bounds)
                require(bounds.outMimeType=="image/jpeg" && bounds.outWidth in 1..3000 && bounds.outHeight in 1..3000)
            }
            val marker = ByteArrayOutputStream()
            zip.extract("complete",1,marker)
            require(marker.toByteArray().contentEquals(byteArrayOf(1)) && zip.nextEntry==null)
            data.copy(journals = data.journals.map { n -> n.copy(photos=n.photos.map { staged.getValue(it) }) })
        }
        db.restore(records)
    } catch(e: Exception) {
        staged.values.forEach { photo(it).delete() }
        throw e
    }
}

fun Context.protectedBackup(uri:Uri,db:DayNoteDb,password:String,restore:Boolean) {
    val temp=File.createTempFile("daynote-cache-", ".tmp",cacheDir)
    try {
        if(restore) {
            requireNotNull(contentResolver.openInputStream(uri)).buffered().use { input ->
                temp.outputStream().buffered().use { Vault.read(input,it,password) }
            }
            restoreZip(Uri.fromFile(temp),db)
        } else {
            exportZip(Uri.fromFile(temp),db.all())
            requireNotNull(contentResolver.openOutputStream(uri,"wt")).buffered().use { output ->
                temp.inputStream().buffered().use { Vault.write(it,output,password) }
            }
        }
    } finally { temp.delete() }
}
