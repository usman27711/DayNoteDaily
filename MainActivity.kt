package com.daynotedaily.app

import android.app.*
import android.content.*
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.work.*
import kotlinx.coroutines.flow.*
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit

private val Ink = Color(0xFF242722)
private val Cream = Color(0xFFF7F5F0)
private val Sage = Color(0xFF667C68)
private val Muted = Color(0xFF85877F)

class MainActivity : ComponentActivity() {
    private lateinit var db: DayNoteDb
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        db = DayNoteDb(this)
        createNotificationChannel()
        setContent { DayNoteApp(db) }
    }
    private fun createNotificationChannel() {
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("daynote_daily", "Daily journal reminder", NotificationManager.IMPORTANCE_DEFAULT)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }
}

class DayNoteDb(context: Context) : android.database.sqlite.SQLiteOpenHelper(context, "daynote.db", null, 1) {
    override fun onCreate(db: android.database.sqlite.SQLiteDatabase) {
        db.execSQL("""CREATE TABLE journal(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT UNIQUE, events TEXT, achievement TEXT, learned TEXT, mood TEXT, best TEXT, challenge TEXT, tomorrow TEXT, photo TEXT)""")
        db.execSQL("""CREATE TABLE tasks(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, due TEXT, done INTEGER DEFAULT 0)""")
        db.execSQL("""CREATE TABLE expenses(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, amount REAL, kind TEXT, category TEXT, date TEXT)""")
    }
    override fun onUpgrade(db: android.database.sqlite.SQLiteDatabase, oldVersion: Int, newVersion: Int) {}
    fun saveJournal(date:String, values:List<String>) {
        val c = writableDatabase
        val cv = android.content.ContentValues().apply {
            put("date", date)
            listOf("events","achievement","learned","mood","best","challenge","tomorrow","photo").forEachIndexed { i,k -> put(k, values.getOrElse(i){""}) }
        }
        c.insertWithOnConflict("journal", null, cv, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun journals(): List<Journal> {
        val out= mutableListOf<Journal>()
        readableDatabase.rawQuery("SELECT date,events,mood FROM journal ORDER BY date DESC", null).use { c ->
            while(c.moveToNext()) out.add(Journal(c.getString(0), c.getString(1) ?: "", c.getString(2) ?: ""))
        }; return out
    }
    fun addTask(title:String, due:String) { writableDatabase.execSQL("INSERT INTO tasks(title,due) VALUES(?,?)", arrayOf(title,due)) }
    fun tasks(): List<TaskItem> {
        val out= mutableListOf<TaskItem>()
        readableDatabase.rawQuery("SELECT id,title,due,done FROM tasks ORDER BY done,due",null).use { c ->
            while(c.moveToNext()) out.add(TaskItem(c.getLong(0),c.getString(1),c.getString(2) ?: "",c.getInt(3)==1))
        }; return out
    }
    fun toggleTask(id:Long, done:Boolean) { writableDatabase.execSQL("UPDATE tasks SET done=? WHERE id=?", arrayOf(if(done)1 else 0,id)) }
    fun deleteTask(id:Long) { writableDatabase.delete("tasks","id=?", arrayOf(id.toString())) }
    fun addExpense(title:String, amount:Double, kind:String, category:String) {
        writableDatabase.execSQL("INSERT INTO expenses(title,amount,kind,category,date) VALUES(?,?,?,?,?)",
            arrayOf(title,amount,kind,category,today()))
    }
    fun expenses(): List<Expense> {
        val out= mutableListOf<Expense>()
        readableDatabase.rawQuery("SELECT id,title,amount,kind,category,date FROM expenses ORDER BY id DESC",null).use { c ->
            while(c.moveToNext()) out.add(Expense(c.getLong(0),c.getString(1),c.getDouble(2),c.getString(3),c.getString(4),c.getString(5)))
        }; return out
    }
}
data class Journal(val date:String,val events:String,val mood:String)
data class TaskItem(val id:Long,val title:String,val due:String,val done:Boolean)
data class Expense(val id:Long,val title:String,val amount:Double,val kind:String,val category:String,val date:String)
fun today() = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun DayNoteApp(db:DayNoteDb) {
    var tab by remember { mutableStateOf(0) }
    var refresh by remember { mutableIntStateOf(0) }
    var reminder by remember { mutableStateOf("20:00") }
    val journals = remember(refresh) { db.journals() }
    val tasks = remember(refresh) { db.tasks() }
    val expenses = remember(refresh) { db.expenses() }
    val context = androidx.compose.ui.platform.LocalContext.current
    MaterialTheme(colorScheme = lightColorScheme(primary=Sage, background=Cream, surface=Color.White, onSurface=Ink)) {
        Scaffold(containerColor=Cream, topBar = {
            TopAppBar(title={ Column { Text("DayNote Daily",fontWeight=FontWeight.Bold); Text("Your life, one day at a time",fontSize=11.sp,color=Muted) } },
                colors=TopAppBarDefaults.topAppBarColors(containerColor=Cream))
        }, bottomBar = {
            NavigationBar(containerColor=Color.White) {
                listOf("Today","Journal","Tasks","Expenses").forEachIndexed { i,s ->
                    NavigationBarItem(selected=tab==i,onClick={tab=i},icon={
                        Icon(when(i){0->Icons.Default.Home;1->Icons.Default.Book;2->Icons.Default.CheckCircle;else->Icons.Default.AccountBalanceWallet},null)
                    },label={Text(s)})
                }
            }
        }) { pad ->
            Column(Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp)) {
                when(tab) {
                    0 -> Dashboard(db,journals,tasks,expenses,{tab=1},{tab=2},{tab=3})
                    1 -> JournalScreen(db,journals,{refresh++})
                    2 -> TasksScreen(db,tasks,{refresh++})
                    3 -> ExpensesScreen(db,expenses,{refresh++})
                }
                Spacer(Modifier.height(24.dp))
                if(tab==0) ReminderCard(reminder,{ reminder=it; scheduleReminder(context,it) })
            }
        }
    }
}
@Composable fun SectionTitle(title:String, subtitle:String="") {
    Text(title,fontSize=23.sp,fontWeight=FontWeight.Bold,color=Ink)
    if(subtitle.isNotBlank()) Text(subtitle,color=Muted,fontSize=13.sp)
}
@Composable fun Panel(content:@Composable ColumnScope.()->Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White,RoundedCornerShape(20.dp)).padding(16.dp),content=content)
}
@Composable fun Dashboard(db:DayNoteDb,journals:List<Journal>,tasks:List<TaskItem>,expenses:List<Expense>,journal:()->Unit,task:()->Unit,expense:()->Unit) {
    val done=tasks.count{it.done}; val balance=expenses.sumOf{if(it.kind=="Income")it.amount else -it.amount}
    Text("GOOD EVENING  ✦",fontSize=11.sp,color=Sage,fontWeight=FontWeight.Bold)
    Spacer(Modifier.height(6.dp)); SectionTitle("How was your day?")
    Text(SimpleDateFormat("EEEE, d MMMM yyyy",Locale.getDefault()).format(Date()),color=Muted)
    Spacer(Modifier.height(18.dp))
    Panel {
        Text("Today's snapshot",fontWeight=FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            Stat("Tasks done","$done / ${tasks.size}")
            Stat("Journal entries","${journals.size}")
            Stat("Net balance", "Rs ${"%.0f".format(balance)}")
        }
    }
    Spacer(Modifier.height(14.dp))
    SectionTitle("Quick actions")
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        ActionTile("Write journal",Icons.Default.Edit,Modifier.weight(1f),journal)
        ActionTile("Add task",Icons.Default.AddTask,Modifier.weight(1f),task)
    }
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        ActionTile("Add expense",Icons.Default.Payments,Modifier.weight(1f),expense)
        ActionTile("View records",Icons.Default.CalendarMonth,Modifier.weight(1f),journal)
    }
    Spacer(Modifier.height(14.dp))
    Panel {
        Text("A gentle reminder",fontWeight=FontWeight.SemiBold)
        Text("Small moments become your story. Take a minute to record today.",color=Muted,fontSize=13.sp)
    }
}
@Composable fun Stat(label:String,value:String) { Column { Text(value,fontWeight=FontWeight.Bold,fontSize=18.sp); Text(label,fontSize=11.sp,color=Muted) } }
@Composable fun ActionTile(label:String,icon:androidx.compose.ui.graphics.vector.ImageVector,modifier:Modifier,click:()->Unit) {
    Column(modifier.background(Color.White,RoundedCornerShape(18.dp)).clickable(onClick=click).padding(14.dp)) {
        Icon(icon,null,tint=Sage); Spacer(Modifier.height(10.dp)); Text(label,fontWeight=FontWeight.SemiBold,fontSize=13.sp)
    }
}
@Composable fun Field(label:String,value:String,onChange:(String)->Unit, lines:Int=2) {
    Column {
        Text(label,fontWeight=FontWeight.SemiBold,fontSize=14.sp)
        Spacer(Modifier.height(5.dp))
        OutlinedTextField(value,onChange,modifier=Modifier.fillMaxWidth(),placeholder={Text("Write here...",color=Muted)},minLines=lines)
    }
}
@Composable fun JournalScreen(db:DayNoteDb,records:List<Journal>,refresh:()->Unit) {
    var events by remember { mutableStateOf("") }; var achievement by remember { mutableStateOf("") }
    var learned by remember { mutableStateOf("") }; var mood by remember { mutableStateOf("🙂 Good") }
    var best by remember { mutableStateOf("") }; var challenge by remember { mutableStateOf("") }
    var tomorrow by remember { mutableStateOf("") }; var photo by remember { mutableStateOf("") }
    val picker= rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> photo=uri?.toString() ?: photo }
    SectionTitle("Today's journal","A little record of your life")
    Spacer(Modifier.height(12.dp))
    Panel {
        Text(today(),color=Sage,fontWeight=FontWeight.Bold)
        Field("What happened today?",events,{events=it},3)
        Field("What did I achieve?",achievement,{achievement=it})
        Field("What did I learn?",learned,{learned=it})
        Text("How did I feel?",fontWeight=FontWeight.SemiBold)
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            listOf("😄 Great","🙂 Good","😐 Okay","😔 Low").forEach { FilterChip(selected=mood==it,onClick={mood=it},label={Text(it)}) }
        }
        Field("Best moment",best,{best=it})
        Field("Challenges",challenge,{challenge=it})
        Field("Tomorrow's plan",tomorrow,{tomorrow=it})
        OutlinedButton(onClick={picker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))}) {
            Icon(Icons.Default.AddPhotoAlternate,null); Spacer(Modifier.width(6.dp)); Text(if(photo.isBlank())"Attach a photo" else "Photo selected")
        }
        Button(onClick={db.saveJournal(today(),listOf(events,achievement,learned,mood,best,challenge,tomorrow,photo));refresh()},modifier=Modifier.fillMaxWidth()) { Text("Save today's entry") }
    }
    Spacer(Modifier.height(16.dp)); SectionTitle("Previous entries")
    records.forEach { Panel { Text(it.date,fontWeight=FontWeight.Bold); Text(it.events.ifBlank{"No event details"}); Text(it.mood,color=Muted) }; Spacer(Modifier.height(8.dp)) }
}
@Composable fun TasksScreen(db:DayNoteDb,tasks:List<TaskItem>,refresh:()->Unit) {
    var title by remember { mutableStateOf("") }; var due by remember { mutableStateOf(today()) }
    SectionTitle("My tasks","Plan it. Do it. Remember it.")
    Panel {
        Field("Task name",title,{title=it},1); Field("Due date (YYYY-MM-DD)",due,{due=it},1)
        Button(onClick={if(title.isNotBlank()){db.addTask(title,due);title="";refresh()}},modifier=Modifier.fillMaxWidth()) { Text("Add task") }
    }
    Spacer(Modifier.height(14.dp))
    tasks.forEach { t ->
        Panel {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Checkbox(t.done,{db.toggleTask(t.id,it);refresh()})
                Column(Modifier.weight(1f)) { Text(t.title,fontWeight=FontWeight.SemiBold); Text("Due: ${t.due}",color=Muted,fontSize=12.sp) }
                IconButton(onClick={db.deleteTask(t.id);refresh()}) { Icon(Icons.Default.Delete,null,tint=Muted) }
            }
        }; Spacer(Modifier.height(8.dp))
    }
}
@Composable fun ExpensesScreen(db:DayNoteDb,items:List<Expense>,refresh:()->Unit) {
    var title by remember { mutableStateOf("") }; var amount by remember { mutableStateOf("") }
    var kind by remember { mutableStateOf("Expense") }; var category by remember { mutableStateOf("General") }
    val income=items.filter{it.kind=="Income"}.sumOf{it.amount}; val spent=items.filter{it.kind=="Expense"}.sumOf{it.amount}
    SectionTitle("Money records","Keep track of where it goes.")
    Panel {
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            FilterChip(kind=="Expense",{kind="Expense"},label={Text("Expense")})
            FilterChip(kind=="Income",{kind="Income"},label={Text("Income")})
        }
        Field("Description",title,{title=it},1)
        OutlinedTextField(amount,{amount=it},label={Text("Amount (Rs)")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),modifier=Modifier.fillMaxWidth())
        Field("Category",category,{category=it},1)
        Button(onClick={val n=amount.toDoubleOrNull();if(title.isNotBlank()&&n!=null&&n>0){db.addExpense(title,n,kind,category);title="";amount="";refresh()}},modifier=Modifier.fillMaxWidth()) { Text("Save record") }
    }
    Spacer(Modifier.height(12.dp))
    Panel { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Stat("Income","Rs ${"%.0f".format(income)}"); Stat("Expenses","Rs ${"%.0f".format(spent)}"); Stat("Balance","Rs ${"%.0f".format(income-spent)}") } }
    Spacer(Modifier.height(12.dp)); SectionTitle("Recent records")
    items.forEach { e -> Panel { Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { Column { Text(e.title,fontWeight=FontWeight.SemiBold); Text("${e.category} • ${e.date}",fontSize=11.sp,color=Muted) }; Text("${if(e.kind=="Income")"+" else "−"} Rs ${"%.0f".format(e.amount)}",fontWeight=FontWeight.Bold,color=if(e.kind=="Income")Sage else Ink) } }; Spacer(Modifier.height(7.dp)) }
}
@Composable fun ReminderCard(time:String,onSave:(String)->Unit) {
    var hour by remember { mutableStateOf(time.substringBefore(":")) }; var minute by remember { mutableStateOf(time.substringAfter(":")) }
    Panel {
        Text("Evening journal reminder",fontWeight=FontWeight.SemiBold)
        Text("Choose when DayNote should remind you to write.",color=Muted,fontSize=12.sp)
        Row(verticalAlignment=Alignment.CenterVertically) {
            OutlinedTextField(hour,{hour=it.filter(Char::isDigit).take(2)},label={Text("Hour")},modifier=Modifier.weight(1f),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
            Text(" : ")
            OutlinedTextField(minute,{minute=it.filter(Char::isDigit).take(2)},label={Text("Minute")},modifier=Modifier.weight(1f),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
        }
        Button(onClick={val h=hour.toIntOrNull();val m=minute.toIntOrNull();if(h != null && m != null && h in 0..23 && m in 0..59)onSave("%02d:%02d".format(h,m))},modifier=Modifier.fillMaxWidth()) { Text("Save reminder") }
    }
}
fun scheduleReminder(context:Context,time:String) {
    val parts=time.split(":"); val h=parts[0].toIntOrNull()?:20; val m=parts[1].toIntOrNull()?:0
    val now=Calendar.getInstance(); val target=Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY,h);set(Calendar.MINUTE,m);set(Calendar.SECOND,0);if(timeInMillis<=now.timeInMillis)add(Calendar.DAY_OF_YEAR,1) }
    val delay=target.timeInMillis-now.timeInMillis
    val request=OneTimeWorkRequestBuilder<ReminderWorker>().setInitialDelay(delay,TimeUnit.MILLISECONDS).build()
    WorkManager.getInstance(context).enqueueUniqueWork("daynote_evening",ExistingWorkPolicy.REPLACE,request)
}
class ReminderWorker(ctx:Context,params:WorkerParameters):Worker(ctx,params) {
    override fun doWork():Result {
        val manager=applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val n=if(android.os.Build.VERSION.SDK_INT>=26) Notification.Builder(applicationContext,"daynote_daily") else Notification.Builder(applicationContext)
        manager.notify(1001,n.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle("DayNote Daily").setContentText("How was your day? Take a moment to write today's story.").setAutoCancel(true).build())
        return Result.success()
    }
}
