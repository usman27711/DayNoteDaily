package com.daynotedaily.app

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import java.time.YearMonth

data class Palette(val title:String,val dark:Color,val light:Color,val paper:Color)
val styles=listOf(
    Palette("Forest",Color(0xFF17604F),Color(0xFFDDEFDF),Color(0xFFF7F6EF)),
    Palette("Ocean",Color(0xff225c89),Color(0xffd2e9fb),Color(0xfff1f6fc)),
    Palette("Plum",Color(0xff744176),Color(0xffefdbf0),Color(0xfffaf3fa)),
    Palette("Sunset",Color(0xff944825),Color(0xffffdfc6),Color(0xfffff5e9)))
var palette by mutableStateOf(styles.first())
@Composable fun ThemePanel(m:DayModel) {
    Panel {
        Strong("Colour theme")
        Row(Modifier.fillMaxWidth()) {
            styles.forEachIndexed { i,s ->
                Column(Modifier.weight(1f).clip(RoundedCornerShape(15.dp))
                    .background(if(palette==s) s.light else Color.Transparent)
                    .clickable { palette=s; m.app.preferences.edit().putInt("palette",i).apply() }
                    .padding(vertical=12.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Box(Modifier.size(32.dp).background(s.dark,CircleShape),contentAlignment=Alignment.Center) {
                        if(palette==s) Icon(Icons.Outlined.Check,null,tint=Color.White)
                    }
                    Spacer(Modifier.height(6.dp));Text(s.title,fontSize=12.sp,color=Ink)
                }
            }
        }
    }
}

data class FileActions(val save:()->Unit,val restore:()->Unit,val legacy:()->Unit,
                       val report:(String)->Unit,val photos:()->Unit)
val LocalFiles=staticCompositionLocalOf<FileActions>{error("File actions missing")}
@Composable fun rememberFileActions(m:DayModel):FileActions {
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {
        if(it!=null) m.secureJob=it to false
    }
    val restore=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if(it!=null) m.secureJob=it to true
    }
    val legacy=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) m.ask("Replace all entries, photos, tasks and money records with this older ZIP backup?") { m.restore(uri) }
    }
    val pdf=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) {
        if(it!=null) m.pdf(it)
    }
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> m.attach(uris) }
    return FileActions({save.launch("DayNote-${m.day}.dnb")},{restore.launch(arrayOf("*/*"))},
        {legacy.launch(arrayOf("*/*"))},{ key -> m.reportMonth=key;pdf.launch("DayNote-$key.pdf") },
        {picker.launch(arrayOf("image/*"))})
}

@Composable fun BackupPanel(m:DayModel) {
    val actions=LocalFiles.current
    Panel {
        Strong("Encrypted backup")
        Hint("Save your entries, photos, tasks, money and Life Manager records in a password-protected .dnb file. App lock and preferences stay on this phone.")
        Primary("Create backup",Icons.Outlined.Lock,click=actions.save)
        OutlinedButton(onClick=actions.restore,modifier=Modifier.fillMaxWidth()) {Text("Restore encrypted backup")}
        TextButton(onClick=actions.legacy){Text("Restore an older ZIP backup")}
        Hint("Save a backup before uninstalling. Keep the password safe. Only restore your own files.")
    }
}
@Composable fun BackupDialog(m:DayModel,job:Pair<Uri,Boolean>) {
    var pwd by remember(job){mutableStateOf("")}
    var check by remember(job){mutableStateOf("")}
    val restore=job.second
    Dialog(onDismissRequest={m.secureJob=null},properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn)) {
        Surface(shape=corners,color=Color.White) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=gap) {
                Strong(if(restore) "Restore backup" else "Protect backup")
                Hint(if(restore) "This replaces current records and photos covered by the backup. Older backups keep Life Manager records. Export a copy first." else
                    "Use a unique password of at least 8 characters. It cannot be recovered. Cancelling leaves an empty file.")
                SecretField("Backup password",pwd){pwd=it}
                if(!restore) SecretField("Confirm password",check){check=it}
                if(check.isNotEmpty() && pwd!=check) Hint("Passwords do not match",Clay)
                Primary(if(restore) "Replace and restore" else "Encrypt & save", Icons.Outlined.Lock,
                    pwd.length>=8 && pwd.isNotBlank() && (restore||check==pwd)) {
                        m.secureJob=null
                        if(restore) m.restore(job.first,pwd) else m.encrypt(job.first,pwd)
                }
                TextButton(onClick={m.secureJob=null}) {Text("Cancel")}
            }
        }
    }
}
