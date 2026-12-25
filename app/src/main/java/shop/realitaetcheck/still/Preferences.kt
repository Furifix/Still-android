package shop.realitaetcheck.still

import android.Manifest
import android.app.TimePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
internal fun PreferencesScreen(vm: JournalModel,options: Options,tablet: Boolean) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var expand by rememberSaveable { mutableStateOf("") }
    val planFlow=remember(context) { context.settingsStore.data.map { ReminderPlan.read(it[Preference.reminders]) } }
    val plan by planFlow.collectAsState(ReminderPlan())
    var permissionTick by remember { mutableIntStateOf(0) }
    val allowed=remember(permissionTick) {
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED
    }
    val notifications=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionTick++
        if(!granted) vm.message="Benachrichtigungen sind für Still deaktiviert."
        else scheduleReminders(context,plan)
    }
    fun applyPlan(next: ReminderPlan) {
        vm.option(Preference.reminders,next.encode())
        scheduleReminders(context,next)
    }

    var transfer by remember { mutableStateOf("") }
    var selecting by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    fun export(uri: Uri?,format: String) {
        selecting=false
        if(uri==null) { password=""; return }
        val secret=password.toCharArray()
        password=""
        confirmation=""
        scope.launch {
            working=true
            try {
                val bytes=vm.export(format,secret)
                try {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri,"wt")?.use { it.write(bytes) }
                            ?: error("No output")
                    }
                    vm.message="Datei gespeichert"
                } finally { bytes.fill(0) }
            } catch(e: CancellationException) { throw e }
            catch (_: Exception) { vm.message="Die Datei konnte nicht gespeichert werden." }
            finally { secret.fill('\u0000');working=false }
        }
    }
    val json=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { export(it,"json") }
    val markdown=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/markdown")) { export(it,"markdown") }
    val backup=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { export(it,"backup") }
    val restore=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        selecting=false
        if(uri==null) { password=""; return@rememberLauncherForActivityResult }
        val secret=password.toCharArray()
        password=""
        scope.launch {
            working=true
            try {
                val bytes=withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { it.readBounded(Backup.maxSize) } ?: error("No input")
                }
                val count=vm.restore(bytes,secret)
                vm.message=if(count==1) "1 Eintrag übernommen" else "$count Einträge übernommen"
            } catch(e: CancellationException) { throw e }
            catch (_: Exception) { vm.message="Wiederherstellung fehlgeschlagen. Prüfe Datei und Passwort." }
            finally { secret.fill('\u0000');working=false }
        }
    }

    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter) {
        Column(Modifier.widthIn(max=if(tablet) 680.dp else 560.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(start=26.dp,end=26.dp,top=16.dp,bottom=28.dp)) {
            Label("DARSTELLUNG",color=Gold)
            Spacer(Modifier.height(9.dp))
            palettes.forEachIndexed { index,p ->
                Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clip(RoundedCornerShape(10.dp)).clickable(
                    role=Role.RadioButton,onClick={ vm.option(Preference.palette,index) }
                ).semantics { selected=options.palette==index }.padding(horizontal=5.dp),
                    horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.size(29.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(p.night),Color(p.water),Color(p.light)))))
                    Body(p.name,Modifier.weight(1f),color=Ink)
                    if(options.palette==index) Glyph("check",Modifier.size(17.dp),Gold)
                }
            }
            FineLine(Modifier.padding(top=6.dp,bottom=3.dp))
            SettingToggle("Bewegung reduzieren",options.reduced) { vm.option(Preference.reduced,it) }
            SettingToggle("Höherer Kontrast",options.contrast) { vm.option(Preference.contrast,it) }
            FineLine(Modifier.padding(vertical=8.dp))
            Label("PRIVATSPHÄRE",color=Gold)
            SettingToggle("App-Sperre",options.lock) { turnOn ->
                val allowedAuth=BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
                if(!turnOn || BiometricManager.from(context).canAuthenticate(allowedAuth)==BiometricManager.BIOMETRIC_SUCCESS) {
                    vm.unlocked=true
                    vm.option(Preference.lock,turnOn)
                } else vm.message="Richte zuerst eine Geräte-PIN oder Biometrie ein."
            }
            Body("Verwendet deine Geräte-PIN oder Biometrie.",size=12)
            Spacer(Modifier.height(12.dp))
            FineLine()
            Section("Erinnerungen",expand=="remind") { expand=if(expand=="remind") "" else "remind" }
            if(expand=="remind") {
                if(!allowed && Build.VERSION.SDK_INT>=33) TextAction("Benachrichtigungen erlauben") {
                    notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                plan.slots.forEachIndexed { index,slot ->
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Body(slot.name,Modifier.weight(1f),color=Ink)
                        TextAction(slot.time) {
                            val time=LocalTime.parse(slot.time)
                            TimePickerDialog(context,{ _,hour,minute ->
                                val next=plan.slots.toMutableList()
                                next[index]=slot.copy(time=LocalTime.of(hour,minute).format(DateTimeFormatter.ofPattern("HH:mm")))
                                applyPlan(plan.copy(slots=next))
                            },time.hour,time.minute,true).show()
                        }
                        Switch(slot.enabled,{ enabled ->
                            val next=plan.slots.toMutableList()
                            next[index]=slot.copy(enabled=enabled)
                            applyPlan(plan.copy(slots=next))
                            if(enabled && !allowed && Build.VERSION.SDK_INT>=33) notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },Modifier.semantics { contentDescription=slot.name })
                    }
                }
                Days(plan.days) { applyPlan(plan.copy(days=it)) }
                SettingToggle("Bei fertigem Eintrag auslassen",plan.skip) { applyPlan(plan.copy(skip=it)) }
                Body("Android kann Erinnerungen verzögern. Nach mehr als zwei Stunden entfällt die Erinnerung.",size=12)
                Spacer(Modifier.height(13.dp))
                FineLine()
            }
            Section("KI-Schreibbegleitung",expand=="provider") { expand=if(expand=="provider") "" else "provider" }
            if(expand=="provider") {
                ProviderForm(vm)
                Spacer(Modifier.height(13.dp))
                FineLine()
            }
            Section("Export & Sicherung",expand=="files") { expand=if(expand=="files") "" else "files" }
            if(expand=="files") {
                Body("JSON und Markdown enthalten lesbaren Journaltext. Eine Sicherung schützt ihn mit deinem Passwort.",size=13)
                val enabled=!working && !selecting
                TextAction("Als JSON exportieren",enabled=enabled) { transfer="json" }
                TextAction("Als Markdown exportieren",enabled=enabled) { transfer="markdown" }
                TextAction("Verschlüsselte Sicherung erstellen",enabled=enabled,icon="lock") { transfer="backup" }
                TextAction("Sicherung wiederherstellen",enabled=enabled) { transfer="restore" }
                if(working) Body("Datei wird verarbeitet …",color=Gold)
                FineLine()
            }
        }
    }
    if(transfer.isNotBlank()) {
        val protected=transfer in listOf("backup","restore")
        val making=transfer=="backup"
        fun dismiss() { transfer="";password="";confirmation="" }
        AlertDialog(onDismissRequest=::dismiss,title={Text(when(transfer) {
            "backup" -> "Sicherung verschlüsseln"
            "restore" -> "Sicherung wiederherstellen"
            else -> "Journaltext exportieren?"
        })},text={
            Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                Body(when(transfer) {
                    "restore" -> "Die Sicherung ergänzt dein Journal. Neuere lokale Fassungen bleiben erhalten."
                    "backup" -> "Wähle ein Passwort mit mindestens acht Zeichen. Zum Wiederherstellen brauchst du es erneut."
                    else -> "Die Datei enthält lesbaren Journaltext. Wähle einen privaten Speicherort."
                })
                if(protected) OutlinedTextField(password,{password=it},label={Text("Passwort")},singleLine=true,
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),visualTransformation=PasswordVisualTransformation())
                if(making) OutlinedTextField(confirmation,{confirmation=it},label={Text("Passwort wiederholen")},singleLine=true,
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),visualTransformation=PasswordVisualTransformation())
            }
        },confirmButton={
            TextButton(enabled=!protected || password.length>=8 && (!making || password==confirmation),onClick={
                val command=transfer
                transfer=""
                selecting=true
                val date=LocalDate.now()
                when(command) {
                    "json" -> json.launch("Still-$date.json")
                    "markdown" -> markdown.launch("Still-$date.md")
                    "backup" -> backup.launch("Still-$date.still")
                    else -> restore.launch(arrayOf("*/*"))
                }
            }) { Text("Datei wählen") }
        },dismissButton={TextButton(onClick=::dismiss) { Text("Abbrechen") }})
    }
}

@Composable
private fun SettingToggle(label: String,checked: Boolean,change: (Boolean)->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=51.dp),verticalAlignment=Alignment.CenterVertically) {
        Body(label,Modifier.weight(1f).padding(end=9.dp),color=Ink)
        Switch(checked,change,Modifier.semantics { contentDescription=label })
    }
}
@Composable
private fun Section(label: String,active: Boolean,click: ()->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=57.dp).clickable(onClick=click,role=Role.Button),
        verticalAlignment=Alignment.CenterVertically) {
        Text(label,Modifier.weight(1f),color=Ink,style=textStyle(16,23,true))
        Glyph(if(active) "close" else "chevron",Modifier.size(17.dp),Gold)
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Days(mask: Int,change: (Int)->Unit) {
    FlowRow(horizontalArrangement=Arrangement.spacedBy(2.dp)) {
        listOf("Mo","Di","Mi","Do","Fr","Sa","So").forEachIndexed { index,day ->
            val bit=1 shl index
            val chosen=mask and bit!=0
            Box(Modifier.size(45.dp,48.dp).clip(RoundedCornerShape(12.dp))
                .background(if(chosen) Gold.copy(alpha=.21f) else Color.Transparent)
                .clickable(role=Role.Checkbox) { change(mask xor bit) }.semantics { selected=chosen },
                contentAlignment=Alignment.Center) { Body(day,color=if(chosen) Gold else Ink,size=12) }
        }
    }
}

@Composable
private fun ProviderForm(vm: JournalModel) {
    val settings=vm.ai
    var value by remember(settings) { mutableStateOf(settings) }
    var timeout by remember(settings) { mutableStateOf(settings.timeout.toString()) }
    var menu by remember { mutableStateOf(false) }
    var showKey by remember { mutableStateOf(false) }
    fun update(next: ProviderSettings) { value=next }
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Body("Still bietet lokale Fragen. Externe KI wird für einzelne Aufgaben nach deiner Freigabe angefragt.",size=13)
        SettingToggle("Externe KI verwenden",value.enabled) { update(value.copy(enabled=it)) }
        Box {
            TextAction(value.provider.label,icon="chevron") { menu=true }
            DropdownMenu(expanded=menu,onDismissRequest={menu=false}) {
                Provider.entries.forEach { p -> DropdownMenuItem(text={Text(p.label)},onClick={
                    menu=false
                    if(p!=value.provider) update(ProviderSettings(provider=p,enabled=value.enabled,url=when(p) {
                        Provider.NVIDIA -> "https://integrate.api.nvidia.com/v1"
                        Provider.GEMINI -> "https://generativelanguage.googleapis.com/v1beta"
                        else -> ""
                    }))
                }) }
            }
        }
        OutlinedTextField(value.url,{ update(value.copy(url=it,permitted=false)) },Modifier.fillMaxWidth(),singleLine=true,
            label={Text("HTTPS-Basisadresse")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Uri))
        OutlinedTextField(value.model,{ update(value.copy(model=it)) },Modifier.fillMaxWidth(),singleLine=true,label={Text("Modell")})
        OutlinedTextField(value.key,{ update(value.copy(key=it)) },Modifier.fillMaxWidth(),singleLine=true,label={Text("API-Schlüssel")},
            visualTransformation=if(showKey) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),
            trailingIcon={ IconAction("reflections",if(showKey) "Schlüssel verbergen" else "Schlüssel anzeigen") { showKey=!showKey } })
        OutlinedTextField(timeout,{ timeout=it.filter(Char::isDigit).take(3) },Modifier.fillMaxWidth(),singleLine=true,
            label={Text("Zeitlimit in Sekunden")},supportingText={Text("5 bis 120 Sekunden")},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
        SettingToggle("Frühere Einträge einbeziehen",value.history) { update(value.copy(history=it)) }
        SettingToggle("Nutzung dieses Anbieters ist erlaubt",value.permitted) { update(value.copy(permitted=it)) }
        Body("Prüfe Alters-, Regions- und Datenschutzregeln sowie die erlaubte API-Nutzung. Bei Finns Browser-KI muss auch der jeweilige Dienst diesen Zugriff erlauben.",size=12)
        val parsed=timeout.toIntOrNull()?.takeIf { it in 5..120 }
        val host=runCatching { java.net.URI.create(value.url.trim()) }.getOrNull()
        val valid=parsed!=null && value.permitted && value.model.isNotBlank() && host?.scheme=="https" && host.host!=null &&
            host.userInfo==null && host.query==null && host.fragment==null
        TextAction("Verbindung testen",enabled=valid && !vm.waiting) { vm.testProvider(value.copy(timeout=parsed?:35)) }
        if(vm.connectionStatus.isNotBlank()) Body(vm.connectionStatus,color=Gold)
        TextAction("KI-Einstellungen speichern",enabled=!value.enabled || valid) {
            vm.saveProvider(value.copy(timeout=parsed?:35,url=value.url.trim(),model=value.model.trim()))
        }
    }
}

internal fun java.io.InputStream.readBounded(limit: Int): ByteArray {
    val output=java.io.ByteArrayOutputStream()
    val buffer=ByteArray(8192)
    while(true) {
        val length=read(buffer)
        if(length<0) return output.toByteArray()
        require(output.size()+length<=limit)
        output.write(buffer,0,length)
    }
}
