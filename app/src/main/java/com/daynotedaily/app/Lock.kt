package com.daynotedaily.app

import android.app.Activity
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.*
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*

class Gate(private val model:DayModel) {
    val prefs=model.app.preferences
    var enabled by mutableStateOf(prefs.contains("pin"))
    var locked by mutableStateOf(enabled)
    var bio by mutableStateOf(prefs.getBoolean("bio",false))
    var mode by mutableStateOf("")
    var working by mutableStateOf(false)
    var error by mutableStateOf("")
    var generation=0
    var signal:CancellationSignal?=null
    fun close() {
        generation++
        signal?.cancel()
        signal=null
        mode="";error=""
        if(enabled) locked=true
    }
    fun show(action:String) {error="";mode=action}
    fun submit(pin:String, confirm:String) {
        if(working) return
        val action=mode
        if(pin.length!=6) {error="Enter all 6 digits.";return}
        if(action=="Create PIN" && confirm!=pin) {error="PINs do not match.";return}
        val wait=prefs.getLong("wait",0)-System.currentTimeMillis()
        if(wait>0) {error="Try again in ${(wait+999)/1000} seconds.";return}
        val started=generation
        working=true
        model.viewModelScope.launch {
            try {
                val old=prefs.getString("pin",null)
                val record=withContext(Dispatchers.Default) {
                    if(action=="Create PIN" && old==null) pinRecord(pin)
                    else old?.takeIf { matchesPin(pin,it) }
                }
                if(record==null) {
                    val n=prefs.getInt("failures",0)+1
                    prefs.edit().putInt("failures",n).putLong("wait", if(n>=5) System.currentTimeMillis()+30000 else 0L).apply()
                    error=if(n>=5) "Too many attempts. Wait 30 seconds." else "Incorrect PIN."
                } else if(started==generation) {
                    val edit=prefs.edit().remove("wait").remove("failures")
                    when(action) {
                        "Create PIN" -> edit.putString("pin",record)
                        "Disable lock" -> edit.remove("pin").remove("bio")
                        "Enable fingerprint" -> edit.putBoolean("bio",true)
                    }
                    check(edit.commit())
                    bio=prefs.getBoolean("bio",false)
                    enabled=prefs.contains("pin")
                    locked=false;show("")
                }
            } catch(e:Exception) {error="Could not verify PIN. Please retry."}
            finally {working=false}
        }
    }
    @Suppress("DEPRECATION")
    fun fingerprint(a:Activity) {
        if(Build.VERSION.SDK_INT<28 || !bio || !locked) return
        val session=generation
        signal?.cancel()
        val token=CancellationSignal()
        signal=token
        runCatching {
            BiometricPrompt.Builder(a).setTitle("Unlock DayNote Daily")
                .setSubtitle("Use your phone’s biometrics")
                .setNegativeButton("Use PIN",a.mainExecutor) { _,_-> }
                .build().authenticate(token,a.mainExecutor,object: BiometricPrompt.AuthenticationCallback(){
                    override fun onAuthenticationSucceeded(result:BiometricPrompt.AuthenticationResult) {
                        if(generation==session && !token.isCanceled && locked) {
                            locked=false;error=""
                            prefs.edit().remove("wait").remove("failures").apply()
                        }
                    }
                    override fun onAuthenticationError(code:Int, message:CharSequence) {
                        if(generation==session) error="Use your PIN or retry biometrics."
                    }
                })
        }.onFailure {error="Biometrics unavailable. Use PIN."}
    }
}

@Composable fun SecretField(label:String,value:String,digits:Boolean=false,change:(String)->Unit) {
    OutlinedTextField(value,{ s -> change(if(digits) s.filter { it in '0'..'9' }.take(6) else s.take(128)) },
        Modifier.fillMaxWidth(),label={Text(label)},singleLine=true,shape=RoundedCornerShape(14.dp),
        keyboardOptions=KeyboardOptions(keyboardType=if(digits) KeyboardType.NumberPassword else KeyboardType.Password),
        visualTransformation=PasswordVisualTransformation())
}
@Composable fun PinPanel(g:Gate,activity:Activity?=null) {
    var pin by remember(g.mode) { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val setup=g.mode=="Create PIN"
    Column(Modifier.widthIn(max=440.dp).verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=gap) {
        Icon(Icons.Outlined.Lock,null,tint=Sage,modifier=Modifier.size(36.dp))
        Strong(if(g.locked) "Unlock DayNote Daily" else g.mode)
        Hint(if(setup) "Choose a 6-digit PIN. Keep it safe. There is no PIN reset." else "Enter your DayNote PIN.")
        SecretField("6-digit PIN",pin,true){pin=it;g.error=""}
        if(setup) SecretField("Confirm PIN",repeat,true){repeat=it}
        if(g.error.isNotEmpty()) Hint(g.error,Clay)
        Primary(if(g.working) "Checking…" else if(g.locked) "Unlock" else "Confirm",Icons.Outlined.LockOpen,!g.working) {g.submit(pin,repeat)}
        if(g.locked && g.bio && activity!=null) OutlinedButton(onClick={g.fingerprint(activity)},modifier=Modifier.fillMaxWidth()) {
            Icon(Icons.Outlined.Fingerprint,null);Text(" Use fingerprint")
        }
        if(!g.locked) TextButton(onClick={g.show("")},enabled=!g.working) {Text("Cancel")}
    }
}
@Composable fun SecurityPanel(g:Gate) {
    Panel {
        Strong("App lock")
        Hint(if(g.enabled) "Locks when DayNote leaves the screen." else "Keep records private with a 6-digit PIN.")
        if(!g.enabled) Primary("Set PIN",Icons.Outlined.Lock){g.show("Create PIN")}
        else {
            if(Build.VERSION.SDK_INT>=28) {
                Row(verticalAlignment=Alignment.CenterVertically) {
                    Text("Fingerprint / biometrics",Modifier.weight(1f))
                    Switch(g.bio,{ on ->
                        if(on) g.show("Enable fingerprint")
                        else {g.bio=false;g.prefs.edit().remove("bio").apply()}
                    })
                }
                Hint("Any enrolled biometric accepted by Android can unlock DayNote.")
            }
            Primary("Lock now",Icons.Outlined.Lock){g.close()}
            TextButton(onClick={g.show("Disable lock")}){Text("Disable lock",color=Clay)}
        }
    }
    if(g.mode.isNotEmpty()) Dialog(onDismissRequest={if(!g.working) g.show("")},
        properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn)) {
        Surface(shape=corners,color=Color.White){ PinPanel(g) }
    }
}

@Composable fun AppRoot(m:DayModel) {
    val a=LocalContext.current as Activity
    val g=m.gate
    SideEffect {
        val flag=WindowManager.LayoutParams.FLAG_SECURE
        if(g.enabled || g.mode.isNotEmpty()) a.window.addFlags(flag) else a.window.clearFlags(flag)
    }
    val holder=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    val files=rememberFileActions(m)
    if(g.locked) MaterialTheme(colorScheme=lightColorScheme(primary=Sage)) {
        Box(Modifier.fillMaxSize().background(Cream).safeDrawingPadding().imePadding(),contentAlignment=Alignment.Center) {
            PinPanel(g,a)
        }
    } else holder.SaveableStateProvider("main") {
        CompositionLocalProvider(LocalFiles provides files) { DayNoteApp(m) }
    }
}
