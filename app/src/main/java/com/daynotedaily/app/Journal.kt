package com.daynotedaily.app

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.*

@Composable fun Photo(name: String, large: Boolean=false) {
    val context = LocalContext.current
    val bmp by produceState<ImageBitmap?>(null,name,large) {
        value = withContext(Dispatchers.IO) { context.loadPicture(name,if(large) 1600 else 300)?.asImageBitmap() }
    }
    val mod = if(large) Modifier.fillMaxWidth().heightIn(max=500.dp) else Modifier.size(120.dp).clip(RoundedCornerShape(16.dp))
    if(bmp!=null) Image(bmp!!,"Journal photo",mod,contentScale=if(large) ContentScale.Fit else ContentScale.Crop)
    else Box(mod.background(Mint),contentAlignment=Alignment.Center) { Icon(Icons.Outlined.Image,"Photo",tint=Sage) }
}
@Composable fun JournalScreen(m: DayModel) {
    val note=m.journal ?: return
    val picker=LocalFiles.current.photos
    var large by remember { mutableStateOf<String?>(null) }
    val existing=m.data.journals.any { it.date==note.date }
    key(note.date) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(margins),verticalArrangement=gap) {
            SectionTitle(if(note.date==m.day) "Today’s journal" else "Daily journal")
            DateButton(note.date) { if(it!=note.date) m.navigate(Page.Journal,it) }
            Panel {
                Label("ENTRY PROGRESS",Sage)
                val filled=note.answers.count {it.isNotBlank()} + if(note.mood.isNotBlank()) 1 else 0
                Strong("$filled of 7 reflection fields completed")
                LinearProgressIndicator(progress={filled/7f},modifier=Modifier.fillMaxWidth())
                Hint("Fill as much as you like. Your photos are optional.")
            }
            Panel {
                Strong("Aaj ka mood")
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                    moods.forEach { mood ->
                        val active = mood==note.mood
                        Column(Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if(active) Mint else Cream)
                            .clickable { m.journal=note.copy(mood=if(active) "" else mood) }.padding(vertical=10.dp),
                            horizontalAlignment=Alignment.CenterHorizontally) {
                            Text(mood.substringBefore(" "),fontSize=23.sp)
                            Text(mood.substringAfter(" "),fontSize=11.sp,color=if(active) Sage else Ink,fontWeight=FontWeight.Medium)
                        }
                    }
                }
            }
            Panel {
                Label("REFLECTIONS",Sage)
                questions.forEachIndexed { i,label ->
                    OutlinedTextField(note.answers[i],{ text ->
                        m.journal=note.copy(answers=note.answers.toMutableList().also { it[i]=text })
                    },Modifier.fillMaxWidth(),label={Text(label,fontSize=14.sp)},minLines=if(i==0) 4 else 2,shape=RoundedCornerShape(14.dp))
                }
            }
            Panel {
                Strong("Photos")
                if(note.photos.isNotEmpty()) {
                    LazyRow(horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        items(note.photos) { name ->
                            Box(Modifier.clickable { large=name }) {
                                Photo(name)
                                IconButton(onClick={m.journal=note.copy(photos=note.photos-name)},
                                    modifier=Modifier.align(Alignment.TopEnd).padding(4.dp).size(34.dp).background(Ink.copy(.8f), CircleShape)) {
                                    Icon(Icons.Outlined.Close,"Remove photo",tint=Color.White,modifier=Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
                OutlinedButton(onClick={picker()},modifier=Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.AddPhotoAlternate,null); Spacer(Modifier.width(8.dp)); Text("Add photos")
                }
                Hint("DayNote keeps smaller copies on this phone.")
            }
            Primary(if(existing) "Save changes" else "Save entry",Icons.Outlined.Check,!note.empty) { m.saveNote(note) }
            if(existing) TextButton(onClick={m.ask("Delete this journal entry and its saved photos?") {m.deleteNote(note)} },
                modifier=Modifier.fillMaxWidth()) { Text("Delete entry",color=Clay) }
        }
    }
    large?.let { name ->
        Dialog(onDismissRequest={large=null}) {
            Column(horizontalAlignment=Alignment.CenterHorizontally) {
                Photo(name,true)
                Button(onClick={large=null}) { Text("Close") }
            }
        }
    }
}
@Composable fun SettingsScreen(m: DayModel) {
    val c=LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(margins),verticalArrangement=gap) {
        SectionTitle("Settings","DayNote Pro  •  All features unlocked")
        Label("PRIVACY & ACCESS",Sage)
        SecurityPanel(m.gate)
        Label("PERSONALIZATION",Sage)
        ThemePanel(m)
        Label("DATA & BACKUP",Sage)
        val life=m.data.life ?: LifeData()
        Panel {
            Strong("Saved data")
            Hint("${m.data.journals.size} journals · ${m.data.photos.size} photos")
            Hint("${m.data.tasks.size} tasks · ${m.data.expenses.size} transactions")
            Hint("${life.items.size} Life Manager records · ${life.days.size} habit check-ins")
        }
        BackupPanel(m)
        Label("NOTIFICATIONS",Sage)
        Panel {
            Row(verticalAlignment=Alignment.CenterVertically) {
                Strong("Daily reminder",Modifier.weight(1f))
                Switch(checked=m.time.isNotEmpty(),onCheckedChange={m.changeReminder(if(it) "20:00" else "")})
            }
            Hint("“Usman, aaj ka din record kar lo!”")
            if(m.time.isNotEmpty()) Primary(m.time.clock(), Icons.Outlined.Schedule) {
                pickTime(c,m.time) { m.changeReminder(it) }
            }
            if(!m.allowed) {
                Hint("Notifications are off. Enable them for journal and task reminders.",Clay)
                OutlinedButton(onClick={
                    c.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,c.packageName))
                }) { Text("Notification settings") }
            }
            Hint("Android may delay reminders to save battery.")
        }
        Panel {
            Strong("DayNote Daily  2.1.0")
            Hint("Offline  •  No account  •  No internet permission")
            Hint("App lock protects access to DayNote. Encryption applies to .dnb backups.")
        }
    }
}
