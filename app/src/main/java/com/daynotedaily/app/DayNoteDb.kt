package com.daynotedaily.app

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.math.BigDecimal
import java.text.NumberFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

val moods = listOf("😄 Great","🙂 Good","😐 Okay","😔 Low","😣 Hard")
val questions = listOf("Aaj kya hua?", "Aaj kya achieve kiya?", "Aaj kya seekha?", "Din ka best moment", "Kya mushkil aayi?", "Kal ka plan")
val noteColumns = listOf("events","achievement","learned","best","challenge","tomorrow")
fun today() = LocalDate.now().toString()
fun String.pretty(pattern: String = "EEE, d MMM yyyy") =
    LocalDate.parse(this).format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
fun String.clock() = LocalTime.parse(this).format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))
fun String.monthName() = YearMonth.parse(this).format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
fun String.rupeesToPaisa(): Long? = runCatching {
    require(matches(Regex("[0-9]{1,10}([.][0-9]{1,2})?")))
    BigDecimal(this).movePointRight(2).longValueExact().takeIf { it > 0 }
}.getOrNull()
fun Long.rs(): String = "Rs " + NumberFormat.getNumberInstance(Locale.US).apply {
    maximumFractionDigits = 2
    minimumFractionDigits = if (this@rs % 100L == 0L) 0 else 2
}.format(BigDecimal.valueOf(this, 2))

data class Journal(
    val date: String, val answers: List<String> = List(6){""},
    val mood: String = "", val photos: List<String> = emptyList()
) {
    val preview get() = answers.firstOrNull { it.isNotBlank() } ?: if (photos.isNotEmpty()) "Photo memory" else mood
    val empty get() = mood.isBlank() && photos.isEmpty() && answers.all { it.isBlank() }
}
data class TaskItem(val id: Long = 0, val title: String = "", val due: String = today(),
                    val done: Boolean = false, val alarm: String = "", val category: String = "General",
                    val priority: String = "Normal", val details: String = "")
data class Expense(val id: Long=0, val title: String="", val amount: Long=0, val kind: String="Expense",
                   val category: String="General", val date: String=today())
data class Records(val journals: List<Journal> = emptyList(), val tasks: List<TaskItem> = emptyList(),
                   val expenses: List<Expense> = emptyList(), val life: LifeData? = null) {
    fun period(prefix: String) = Records(journals.filter { it.date.startsWith(prefix) },
        tasks.filter { it.due.startsWith(prefix) }, expenses.filter { it.date.startsWith(prefix) })
    val spent get() = expenses.filter { it.kind=="Expense" }.sumOf { it.amount }
    val income get() = expenses.filter { it.kind=="Income" }.sumOf { it.amount }
    val done get() = tasks.count { it.done }
    val photos get() = journals.flatMap { it.photos }.toSet()
    val empty get() = journals.isEmpty() && tasks.isEmpty() && expenses.isEmpty()
}

// Keep the original daynote.db and migrate the starter tables in place.
class DayNoteDb private constructor(context: Context) : SQLiteOpenHelper(context, "daynote.db", null, 4) {
    companion object {
        @Volatile private var instance: DayNoteDb? = null
        fun get(context: Context): DayNoteDb = instance ?: synchronized(this) {
            instance ?: DayNoteDb(context.applicationContext).also { instance = it }
        }
    }
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE journal(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT UNIQUE, events TEXT, achievement TEXT, learned TEXT, mood TEXT, best TEXT, challenge TEXT, tomorrow TEXT, photo TEXT)""")
        db.execSQL("""CREATE TABLE tasks(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, due TEXT, done INTEGER DEFAULT 0)""")
        db.execSQL("""CREATE TABLE expenses(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, amount REAL, kind TEXT, category TEXT, date TEXT)""")
        onUpgrade(db,1,4)
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN alarm TEXT DEFAULT ''")
            db.execSQL("ALTER TABLE expenses ADD COLUMN paisa INTEGER")
            db.execSQL("UPDATE expenses SET paisa=CAST(ROUND(amount * 100) AS INTEGER)")
        }
        if(oldVersion < 3) {
            db.execSQL("CREATE TABLE life_items(id TEXT PRIMARY KEY NOT NULL, kind TEXT NOT NULL, title TEXT NOT NULL, category TEXT NOT NULL, note TEXT NOT NULL, date TEXT NOT NULL, value INTEGER NOT NULL, target INTEGER NOT NULL)")
            db.execSQL("CREATE TABLE habit_days(id TEXT NOT NULL, date TEXT NOT NULL, PRIMARY KEY(id,date))")
        }
        if(oldVersion < 4) {
            db.execSQL("ALTER TABLE tasks ADD COLUMN category TEXT NOT NULL DEFAULT 'General'")
            db.execSQL("ALTER TABLE tasks ADD COLUMN priority TEXT NOT NULL DEFAULT 'Normal'")
            db.execSQL("ALTER TABLE tasks ADD COLUMN details TEXT NOT NULL DEFAULT ''")
        }
    }
    fun saveLife(item: LifeItem) {
        item.checked()
        val cv = ContentValues().apply {
            put("id",item.id); put("kind",item.kind.name); put("title",item.title)
            put("category",item.category); put("note",item.note); put("date",item.date)
            put("value",item.value); put("target",item.target)
        }
        check(writableDatabase.insertWithOnConflict("life_items",null,cv,SQLiteDatabase.CONFLICT_REPLACE) != -1L)
    }
    fun deleteLife(id: String) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("habit_days","id=?",arrayOf(id))
            db.delete("life_items","id=?",arrayOf(id))
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
    fun markHabit(id: String,date: String,done: Boolean) {
        if(done) {
            val cv=ContentValues().apply { put("id",id); put("date",date) }
            writableDatabase.insertWithOnConflict("habit_days",null,cv,SQLiteDatabase.CONFLICT_IGNORE)
        } else writableDatabase.delete("habit_days","id=? AND date=?",arrayOf(id,date))
    }
    fun life() = LifeData(read("SELECT id,kind,title,category,note,date,value,target FROM life_items ORDER BY date DESC,title") {
        LifeItem(getString(0),LifeKind.valueOf(getString(1)),getString(2),getString(3),getString(4),getString(5),getLong(6),getLong(7))
    },read("SELECT id,date FROM habit_days") { HabitDay(getString(0),getString(1)) })
    fun saveJournal(note: Journal) {
        val cv = ContentValues().apply {
            put("date", note.date)
            noteColumns.forEachIndexed { i,k -> put(k, note.answers[i]) }
            put("mood", note.mood)
            put("photo", note.photos.joinToString("|"))
        }
        check(writableDatabase.insertWithOnConflict("journal",null,cv,SQLiteDatabase.CONFLICT_REPLACE) != -1L)
    }
    fun deleteJournal(date: String) { writableDatabase.delete("journal","date=?",arrayOf(date)) }
    fun journals(): List<Journal> = read("SELECT date,events,achievement,learned,best,challenge,tomorrow,mood,photo FROM journal ORDER BY date DESC") {
        Journal(getString(0), (1..6).map { getString(it).orEmpty() }, getString(7).orEmpty(),
            getString(8).orEmpty().split("|").filter { it.isNotEmpty() })
    }
    fun saveTask(t: TaskItem): Long = putRow("tasks",t.id, ContentValues().apply {
        put("title",t.title); put("due",t.due); put("done",if(t.done) 1 else 0); put("alarm",t.alarm)
        put("category",t.category); put("priority",t.priority); put("details",t.details)
    })
    fun tasks(): List<TaskItem> = read("SELECT id,title,due,done,alarm,category,priority,details FROM tasks ORDER BY done,due,alarm,id DESC") {
        TaskItem(getLong(0),getString(1),runCatching { LocalDate.parse(getString(2)).toString() }.getOrDefault(today()),
                 getInt(3)==1,getString(4).orEmpty(),getString(5),getString(6),getString(7))
    }
    fun deleteTask(id: Long) { writableDatabase.delete("tasks","id=?",arrayOf(id.toString())) }
    fun saveExpense(e: Expense): Long = putRow("expenses",e.id,ContentValues().apply {
        put("title",e.title); put("amount",e.amount/100.0); put("paisa", e.amount)
        put("kind",e.kind); put("category",e.category); put("date",e.date)
    })
    fun expenses(): List<Expense> = read("SELECT id,title,paisa,kind,category,date FROM expenses ORDER BY date DESC,id DESC") {
        Expense(getLong(0),getString(1),getLong(2),getString(3),getString(4).orEmpty(),getString(5))
    }
    fun deleteExpense(id: Long) { writableDatabase.delete("expenses","id=?",arrayOf(id.toString())) }
    private fun putRow(table: String, id: Long, values: ContentValues): Long {
        if (id==0L) return writableDatabase.insertOrThrow(table,null,values)
        check(writableDatabase.update(table,values,"id=?",arrayOf(id.toString()))==1)
        return id
    }
    private fun <T> read(sql: String, from: Cursor.() -> T): List<T> =
        readableDatabase.rawQuery(sql,null).use { c -> buildList { while(c.moveToNext()) add(c.from()) } }
    fun all() = Records(journals(),tasks(),expenses(),life())
    fun restore(records: Records) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            listOf("journal","tasks","expenses").forEach { db.delete(it,null,null) }
            records.journals.forEach { saveJournal(it) }
            records.tasks.forEach { saveTask(it.copy(id=0)) }
            records.expenses.forEach { saveExpense(it.copy(id=0)) }
            records.life?.checked()?.let { life ->
                db.delete("habit_days",null,null)
                db.delete("life_items",null,null)
                life.items.forEach { saveLife(it) }
                life.days.forEach { markHabit(it.id,it.date,true) }
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }
}
