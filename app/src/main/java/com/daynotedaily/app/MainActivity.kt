package com.daynotedaily.app

import android.Manifest
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import java.time.*

val Ink = Color(0xFF1B312C)
val Cream get() = palette.paper
val Sage get() = palette.dark
val Mint get() = palette.light
val Muted = Color(0xFF61716A)
val Clay = Color(0xFFAE4938)
val Sand = Color(0xFFFFE8C5)

enum class Page { Today, Journal, Tasks, Money, History, Settings, LifeHub, Habits, Goals, Notes, Wellness, Budgets, Checklists }
class MainActivity : ComponentActivity() {
    private val model by viewModels<DayModel>()
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        createNotificationChannel()
        if(savedInstanceState==null) model.open(intent.action)
        palette=styles.getOrElse(preferences.getInt("palette",0)){styles.first()}
        setContent { AppRoot(model) }
    }
    override fun onStop() {
        if(!isChangingConfigurations) model.gate.close()
        super.onStop()
    }
    override fun onResume() {
        super.onResume()
        model.allowed = canNotify
        model.day = today()
    }
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        model.open(intent.action)
    }
}

class DayModel(val app: Application): AndroidViewModel(app) {
    private val db = DayNoteDb.get(app)
    val gate=Gate(this)
    var secureJob by mutableStateOf<Pair<Uri,Boolean>?>(null)
    var reportMonth=today().take(7)
    var page by mutableStateOf(Page.Today)
    var data by mutableStateOf(Records())
    var day by mutableStateOf(today())
    var selected by mutableStateOf(day)
    var month by mutableStateOf(day.take(7))
    var journal by mutableStateOf<Journal?>(null)
    var moneyForm by mutableStateOf<Expense?>(null)
    var taskForm by mutableStateOf<TaskItem?>(null)
    var busy by mutableStateOf(false)
    var ready by mutableStateOf(false)
    var allowed by mutableStateOf(false)
    var time by mutableStateOf(app.dailyTime)
    var confirm by mutableStateOf<Pair<String,()->Unit>?>(null)
    private var pending: String? = null
    fun toast(s: String) = Toast.makeText(app,s,Toast.LENGTH_SHORT).show()
    fun ask(text: String, yes: ()->Unit) { confirm = text to yes }
    private fun runJob(success: String="", finished: ()->Unit={}, failure:String="Could not finish. Check the file and free space, then try again.", op: ()->Unit) {
        if(busy) return
        busy = true
        viewModelScope.launch {
            try {
                val records = withContext(Dispatchers.IO) { op(); db.all() }
                data = records
                ready = true
                finished()
                if(success.isNotBlank()) toast(success)
            } catch(e: Exception) {
                if(e is CancellationException) throw e
                toast(failure)
            } finally { busy=false }
            if(ready) pending?.let { pending=null; open(it) }
        }
    }
    init { reload() }
    fun reload() = runJob {
        cleanPictures()
        runCatching { Reminders.reschedule(app) }
    }
    private fun cleanPictures() {
        val keep = db.journals().flatMap { it.photos }.toSet()
        app.pictures.listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }
    }
    fun open(action: String?) {
        if(action!=TASK && action!=DAILY) return
        if(!ready || busy) { pending=action; return }
        if(action==TASK) navigate(Page.Tasks) else navigate(Page.Journal,today())
    }
    fun navigate(dest: Page, date: String=day) {
        if (busy) return
        val old = journal
        val go = {
            if (old!=null) {
                val saved = data.photos
                viewModelScope.launch(Dispatchers.IO) {
                    old.photos.filter { it !in saved && !it.startsWith("content:") }.forEach { app.photo(it).delete() }
                }
            }
            journal = if(dest==Page.Journal) data.journals.find { it.date==date } ?: Journal(date) else null
            if(dest==Page.History || dest==Page.Money) { selected=date; month=date.take(7) }
            page=dest
        }
        if(old!=null && old!=(data.journals.find { it.date==old.date } ?: Journal(old.date)))
            ask("Discard unsaved changes to this entry?",go)
        else go()
    }
    fun saveNote(n: Journal) = runJob("Entry saved",{
        journal=null; selected=n.date; month=n.date.take(7)
        page=if(n.date==day) Page.Today else Page.History
    }) { db.saveJournal(n); cleanPictures() }
    fun deleteNote(n: Journal) = runJob("Entry deleted",{
        journal=null; selected=n.date; month=n.date.take(7); page=Page.History
    }) { db.deleteJournal(n.date); cleanPictures() }
    fun attach(uris: List<Uri>) {
        val note = journal ?: return
        if(uris.isEmpty()) return
        val names = mutableListOf<String>()
        runJob(finished={ journal=note.copy(photos=note.photos+names) }) {
            try { uris.forEach { names.add(app.importPhoto(it)) } }
            catch(e: Exception) { names.forEach { app.photo(it).delete() }; throw e }
        }
    }
    fun saveTask(t: TaskItem) = runJob(finished={taskForm=null}) {
        val id = db.saveTask(t)
        runCatching { Reminders.task(app,t.copy(id=id)) }.onFailure {
            viewModelScope.launch { toast("Task saved. Alarm unavailable on this device.") }
        }
    }
    fun deleteTask(t: TaskItem) = runJob("Task deleted",{taskForm=null}) {
        db.deleteTask(t.id)
        runCatching { Reminders.task(app,t.copy(done=true)) }
    }
    fun saveExpense(e: Expense) = runJob("Record saved",{
        moneyForm=null
        if(page!=Page.History) page=Page.Money
        selected=e.date; month=e.date.take(7)
    }) { db.saveExpense(e) }
    fun deleteExpense(e: Expense) = runJob("Record deleted",{moneyForm=null}) { db.deleteExpense(e.id) }
    fun saveLife(item: LifeItem) = runJob("Saved") { db.saveLife(item) }
    fun deleteLife(item: LifeItem) = runJob("Deleted") { db.deleteLife(item.id) }
    fun toggleHabit(item: LifeItem, day: String, done: Boolean) = runJob {
        require(day >= item.date); db.markHabit(item.id,day,done)
    }
    fun changeReminder(t: String) {
        time=t
        app.preferences.edit().putString("daily",t).apply()
        runCatching { Reminders.daily(app) }.onFailure { toast("Alarm unavailable") }
    }
    fun pdf(uri:Uri) {
        val key=reportMonth
        runJob("PDF saved") { app.writeReport(uri,db.all(),key) }
    }
    fun encrypt(uri:Uri,pwd:String) = runJob("Encrypted backup saved") {app.protectedBackup(uri,db,pwd,false)}
    fun restore(uri: Uri,pwd:String?=null) = runJob("Backup restored",failure="Restore failed. Check the password, backup and free space.") {
        val old = db.tasks()
        if(pwd==null) app.restoreZip(uri,db) else app.protectedBackup(uri,db,pwd,true)
        cleanPictures()
        runCatching {
            old.filter { it.alarm.isNotBlank() }.forEach { Reminders.task(app,it.copy(done=true)) }
            Reminders.reschedule(app)
        }
    }
}

@Composable
fun DayNoteApp(m: DayModel) {
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        m.allowed = context.canNotify
    }
    LaunchedEffect(Unit) {
        if(Build.VERSION.SDK_INT>=33 && !context.preferences.getBoolean("asked",false)) {
            context.preferences.edit().putBoolean("asked",true).apply()
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        while(true) { delay(30000); m.day=today() }
    }
    val tabs = listOf(Page.Today,Page.Journal,Page.Tasks,Page.Money,Page.History)
    val icons = listOf(Icons.Outlined.Home,Icons.AutoMirrored.Outlined.MenuBook,Icons.Outlined.CheckCircle,
        Icons.Outlined.AccountBalanceWallet, Icons.Outlined.CalendarMonth)
    MaterialTheme(colorScheme = lightColorScheme(primary=Sage, onPrimary=Color.White, secondaryContainer=Mint,
        background=Cream,surface=Color.White, onBackground=Ink,onSurface=Ink,onSurfaceVariant=Muted,
        surfaceContainerHigh=Cream, surfaceContainerLowest=Color.White, outline=Muted,outlineVariant=Color(0xFFD9DFD9))) {
        BackHandler(enabled=m.busy || m.page!=Page.Today) { if(!m.busy) m.navigate(if(m.page in lifePages) Page.LifeHub else Page.Today) }
        Scaffold(containerColor=Cream,topBar={
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(start=19.dp,end=8.dp).heightIn(min=56.dp),
                verticalAlignment=Alignment.CenterVertically) {
                Icon(androidx.compose.ui.res.painterResource(R.drawable.daynote),null,Modifier.size(31.dp),tint=Color.Unspecified)
                Text("DayNote Daily",Modifier.padding(start=9.dp).weight(1f),color=Ink,fontWeight=FontWeight.Bold,fontSize=19.sp)
                IconButton(onClick={m.navigate(Page.LifeHub)}) {
                    Icon(Icons.Outlined.Apps,"All categories",tint=Sage)
                }
                Text("PRO",modifier=Modifier.background(Mint,RoundedCornerShape(9.dp)).padding(horizontal=8.dp,vertical=4.dp),fontSize=10.sp,color=Sage,fontWeight=FontWeight.Bold)
                IconButton(onClick={m.navigate(if(m.page==Page.Settings) Page.Today else Page.Settings)}) {
                    Icon(if(m.page==Page.Settings) Icons.Outlined.Close else Icons.Outlined.Settings,
                        if(m.page==Page.Settings) "Close settings" else "Settings and backup",tint=Sage)
                }
            }
        },bottomBar={
            NavigationBar(containerColor=Color.White,tonalElevation=0.dp) {
                tabs.forEachIndexed { i,p ->
                    NavigationBarItem(selected=m.page==p,onClick={
                        focus.clearFocus()
                        if(m.page!=p) m.navigate(p)
                    },icon={ Icon(icons[i],null,Modifier.size(23.dp)) },
                        label={Text(p.name,fontSize=11.sp,maxLines=1,softWrap=false)},
                        colors=NavigationBarItemDefaults.colors(selectedIconColor=Sage,selectedTextColor=Sage,
                            indicatorColor=Mint,unselectedIconColor=Muted,unselectedTextColor=Muted))
                }
            }
        }) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding(),
                contentAlignment=Alignment.TopCenter) {
                if(m.ready) key(m.page) {
                    Box(Modifier.widthIn(max=620.dp).fillMaxSize()) {
                        when(m.page) {
                            Page.Today -> Dashboard(m)
                            Page.Journal -> JournalScreen(m)
                            Page.Tasks -> TasksScreen(m)
                            Page.Money -> ExpensesScreen(m)
                            Page.History -> HistoryScreen(m)
                            Page.Settings -> SettingsScreen(m)
                            Page.LifeHub -> LifeHubScreen(m)
                            else -> LifeScreen(m)
                        }
                    }
                } else if(!m.busy) Button(onClick={m.reload()}) { Text("Reload records") }
                if(m.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            }
        }
        m.secureJob?.let { BackupDialog(m,it) }
        m.taskForm?.let { TaskEditor(m,it) }
        m.moneyForm?.let { ExpenseEditor(m,it) }
        m.confirm?.let { (text,action) ->
            AlertDialog(onDismissRequest={m.confirm=null},title={Text("Please confirm")},text={Text(text)},
                confirmButton={ TextButton(onClick={ m.confirm=null; action() }) { Text("Continue",color=Clay) } },
                dismissButton={ TextButton(onClick={m.confirm=null}) { Text("Cancel") } })
        }
        if(m.busy && m.ready) androidx.compose.ui.window.Dialog(onDismissRequest={}) {
            Surface(color=Color.White,shape=RoundedCornerShape(24.dp)) { CircularProgressIndicator(Modifier.padding(22.dp)) }
        }
    }
}
