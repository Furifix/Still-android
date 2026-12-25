package shop.realitaetcheck.still

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.delay
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Editor(
    a: Atmosphere,note: Note,vm: JournalModel,reduced: Boolean,tablet: Boolean,focus: Boolean,
    auto:Boolean,voiceAuto:Boolean,setFocus:()->Unit,consumeAuto:()->Unit,consumeVoice:()->Unit,onBack:()->Unit
) {
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val keyboard=LocalSoftwareKeyboardController.current
    val focusManager=LocalFocusManager.current
    val requester=remember { FocusRequester() }
    val speech=remember { SpeechInput(context.applicationContext) }
    var voiceDisclosure by rememberSaveable { mutableStateOf(false) }
    var remote by rememberSaveable { mutableStateOf(false) }
    var details by rememberSaveable { mutableStateOf(false) }
    var aiDisclosure by rememberSaveable { mutableStateOf<String?>(null) }
    var input by remember { mutableStateOf(TextFieldValue(note.body,vm.selection(note))) }
    LaunchedEffect(note.body) {
        if(note.body!=input.text) input=TextFieldValue(note.body,TextRange(note.body.length))
    }
    fun insert(raw: String) {
        if(raw.isBlank()) return
        val from=input.selection.min
        val to=input.selection.max
        val prefix=if(from>0 && !input.text[from-1].isWhitespace()) " " else ""
        val suffix=if(to<input.text.length && !input.text[to].isWhitespace()) " " else ""
        val text=prefix+raw.trim()+suffix
        val next=input.text.replaceRange(from,to,text)
        input=TextFieldValue(next,TextRange(from+text.length))
        vm.rememberSelection(note.id,input.selection.start,input.selection.end)
        vm.edit { it.copy(body=next) }
    }
    val preserve by rememberUpdatedState<(String)->Unit>(::insert)
    fun startVoice() {
        keyboard?.hide()
        speech.start(remote,{ preserve(it) },{ vm.message=it })
    }
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        if(allowed) startVoice() else vm.message="Mikrofonzugriff wurde verweigert. Du kannst weiterschreiben."
    }
    fun requestVoice() {
        if(ContextCompat.checkSelfPermission(context,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED) startVoice()
        else permission.launch(Manifest.permission.RECORD_AUDIO)
    }
    fun voice() {
        when {
            speech.active -> speech.stop()
            speech.finishing -> Unit
            speech.onDevice -> { remote=false; requestVoice() }
            speech.available -> voiceDisclosure=true
            else -> vm.message="Hier ist kein Sprachdienst installiert. Diktat über die Tastatur bleibt möglich."
        }
    }
    LaunchedEffect(auto) {
        if(auto && note.mode != Mode.QUICK) {
            requester.requestFocus()
            delay(65)
            keyboard?.show()
            consumeAuto()
        } else if(auto) consumeAuto()
    }
    LaunchedEffect(voiceAuto) {
        if(voiceAuto) { consumeVoice(); voice() }
    }
    val recording=speech.active || speech.finishing
    fun leave() {
        if(recording) insert(speech.close())
        keyboard?.hide()
        onBack()
    }
    BackHandler(enabled=recording) { insert(speech.close()) }
    DisposableEffect(owner,speech) {
        val observer=LifecycleEventObserver { _, event ->
            if(event==Lifecycle.Event.ON_STOP) preserve(speech.close())
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            preserve(speech.close())
        }
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal=if(tablet) 31.dp else 15.dp,vertical=5.dp),
            verticalAlignment=Alignment.CenterVertically) {
            IconAction("back","Entwurf sichern und zurück",onClick=::leave)
            Column(Modifier.weight(1f).padding(start=4.dp)) {
                Body(if(focus) LocalDate.parse(note.day).formatDe("d. MMMM") else note.mode.label,color=Ink,size=14)
                if(!focus) Body("Entwurf · lokal",size=11)
            }
            if(tablet) IconAction("focus",if(focus) "Fokusmodus beenden" else "Fokusmodus",selected=focus,onClick=setFocus)
            IconAction("settings","Eintragsdetails",selected=details) { keyboard?.hide(); details=true }
        }
        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.TopCenter) {
            Column(Modifier.widthIn(max=760.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                .padding(start=if(tablet) 38.dp else 26.dp,end=if(tablet) 38.dp else 26.dp,top=12.dp,bottom=19.dp)) {
                if(!focus) {
                    Label(LocalDate.parse(note.day).formatDe("EEEE, d. MMMM").uppercase(German),color=Gold)
                    Spacer(Modifier.height(15.dp))
                    val header=when {
                        note.mode==Mode.QUICK -> "Wie geht es dir gerade?"
                        note.question.isNotBlank() -> note.question
                        else -> "Schreib, was da ist."
                    }
                    AnimatedContent(header,transitionSpec={
                        if(reduced) EnterTransition.None togetherWith ExitTransition.None
                        else (fadeIn(tween(265,delayMillis=65))+slideInVertically(tween(350)) { it/9 })
                            .togetherWith(fadeOut(tween(120))).using(SizeTransform(clip=false))
                    },label="question") { Heading(it,size=if(tablet) 51 else 38) }
                    Spacer(Modifier.height(12.dp))
                    if(note.mode==Mode.GUIDED) FlowRow(horizontalArrangement=Arrangement.spacedBy(3.dp)) {
                        TextAction("Andere Frage",enabled=!vm.waiting) { vm.reflect("next") }
                        if(vm.ai.enabled && note.body.isNotBlank()) TextAction("Vertiefen",enabled=!vm.waiting) { aiDisclosure="deeper" }
                    }
                    if(note.mode==Mode.QUICK) FlowRow(horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                        moods.forEach { mood ->
                            TextAction(if(note.mood==mood) "✓ $mood" else mood) {
                                vm.edit { it.copy(mood=if(it.mood==mood) "" else mood) }
                            }
                        }
                    }
                    if(vm.waiting) Waiting(reduced) { vm.stopAi() }
                }
                FineLine(Modifier.padding(top=4.dp,bottom=15.dp))
                Box(Modifier.fillMaxWidth().background(Color.Black.copy(alpha=.65f),RoundedCornerShape(16.dp))) {
                    Column(Modifier.fillMaxWidth().padding(horizontal=12.dp,vertical=12.dp)) {
                        if(note.title.isNotBlank()) {
                            Text(note.title,color=Gold,style=textStyle(15,21,true))
                            Spacer(Modifier.height(9.dp))
                        }
                        BasicTextField(input,{ value ->
                            input=value
                            vm.rememberSelection(note.id,value.selection.start,value.selection.end)
                            if(value.text!=note.body) vm.edit { it.copy(body=value.text) }
                        },Modifier.fillMaxWidth().heightIn(min=if(note.mode==Mode.QUICK) 115.dp else 165.dp)
                            .focusRequester(requester).semantics { contentDescription="Eintrag schreiben" },
                            readOnly=vm.busy,textStyle=textStyle(18,30).copy(color=Ink),cursorBrush=SolidColor(Gold),
                            keyboardOptions=KeyboardOptions(capitalization=KeyboardCapitalization.Sentences),
                            decorationBox={ inner ->
                                Box {
                                    if(input.text.isEmpty()) Body(if(note.mode==Mode.QUICK) "Ein Satz genügt." else "Hier ist Platz für deine Gedanken.",color=Muted,size=17)
                                    inner()
                                }
                            })
                    }
                }
                if(note.reflection.isNotBlank()) {
                    Spacer(Modifier.height(20.dp))
                    Label("ZUSAMMENFASSUNG",color=Gold)
                    Spacer(Modifier.height(8.dp))
                    Body(note.reflection,color=Ink,size=16)
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(horizontal=if(tablet) 34.dp else 22.dp,vertical=8.dp),contentAlignment=Alignment.Center) {
            Column(Modifier.widthIn(max=688.dp).fillMaxWidth()) {
                AnimatedVisibility(recording,enter=fadeIn(tween(if(reduced) 0 else 210)),exit=fadeOut(tween(if(reduced) 0 else 160))) {
                    Column(Modifier.fillMaxWidth().background(Paper,RoundedCornerShape(18.dp)).padding(12.dp)) {
                        Label(if(speech.finishing) "TRANSKRIPTION …" else "MIKROFON AKTIV",color=Gold)
                        Waveform(speech.levels)
                        if(speech.partial.isNotBlank()) Body(speech.partial,color=Ink)
                        Row {
                            TextAction("Abbrechen") { speech.close() }
                            TextAction("Text übernehmen",enabled=speech.partial.isNotBlank()) { insert(speech.close()) }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) {
                    LensAction(a,if(recording) "stop" else "mic",if(recording) "Diktat stoppen" else "Diktieren",reduced,onClick=::voice)
                    val haptic=LocalHapticFeedback.current
                    Primary("Für heute fertig","check",Modifier.weight(1f),reduced,note.hasContent && !vm.busy) {
                        if(recording) insert(speech.close())
                        focusManager.clearFocus()
                        keyboard?.hide()
                        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.Confirm)
                        vm.save(true)
                    }
                }
            }
        }
    }
    if(voiceDisclosure) AlertDialog(onDismissRequest={voiceDisclosure=false},title={Text("Diktat über deinen Sprachdienst")},
        text={Body("Für Deutsch steht hier kein lokaler Sprachdienst bereit. Der Android-Sprachdienst kann deine Stimme zur Erkennung an seinen Anbieter übertragen. Still legt keine Audiodatei an.")},
        confirmButton={TextButton(onClick={voiceDisclosure=false;remote=true;requestVoice()}) { Text("Diktat starten") }},
        dismissButton={TextButton(onClick={voiceDisclosure=false}) { Text("Abbrechen") }})
    if(details) EntryDetails(note,vm,{ details=false }) { action -> details=false;aiDisclosure=action }
    if(aiDisclosure!=null) ProviderConsent(vm.ai,{ aiDisclosure=null }) {
        val action=aiDisclosure
        aiDisclosure=null
        if(action!=null) vm.reflect(action)
    }
}

@Composable
private fun Waveform(levels: List<Float>) {
    Canvas(Modifier.fillMaxWidth().height(34.dp).clearAndSetSemantics {}) {
        val spacing=size.width/(levels.size+1)
        levels.forEachIndexed { index,level ->
            val x=(index+1)*spacing
            val h=2.dp.toPx()+level*size.height*.43f
            drawLine(Gold,Offset(x,size.height/2-h),Offset(x,size.height/2+h),2.dp.toPx(),StrokeCap.Round)
        }
    }
}

@Composable
internal fun Waiting(reduced: Boolean,cancel: ()->Unit) {
    val transition=rememberInfiniteTransition(label="waiting")
    val phase by transition.animateFloat(0f,1f,infiniteRepeatable(tween(if(reduced) 1 else 1700),RepeatMode.Reverse),label="breath")
    Row(Modifier.fillMaxWidth().padding(vertical=4.dp),verticalAlignment=Alignment.CenterVertically,
        horizontalArrangement=Arrangement.spacedBy(9.dp)) {
        Canvas(Modifier.size(24.dp)) {
            val p=if(reduced) .5f else phase
            drawCircle(Gold.copy(alpha=.35f+p*.45f),radius=size.minDimension*(.30f+p*.10f),style=Stroke(1.dp.toPx()))
            drawCircle(Gold,radius=2.dp.toPx())
        }
        Body("Antwort wird vorbereitet …",Modifier.weight(1f),size=12)
        TextAction("Abbrechen",onClick=cancel)
    }
}

@Composable internal fun ProviderConsent(settings: ProviderSettings,dismiss: ()->Unit,send: ()->Unit) {
    val host=runCatching { java.net.URI.create(settings.url).host }.getOrNull().orEmpty()
    AlertDialog(onDismissRequest=dismiss,title={Text("Journaltext senden?")},
        text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Body(settings.provider.label,color=Ink)
            Body(host)
            Body(if(settings.history) "Der gewählte Text und je nach Aufgabe bis zu vier frühere Einträge werden übertragen."
                else "Der gewählte Journaltext wird übertragen.")
        }},confirmButton={TextButton(onClick=send) { Text("Senden") }},
        dismissButton={TextButton(onClick=dismiss) { Text("Abbrechen") }})
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun EntryDetails(note: Note,vm: JournalModel,close: ()->Unit,ai: (String)->Unit) {
    AlertDialog(onDismissRequest=close,title={Text("Eintragsdetails")},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(note.title,{ value->vm.edit { it.copy(title=value) } },Modifier.fillMaxWidth(),
                label={Text("Titel")},singleLine=true)
            OutlinedTextField(note.tags,{ value->vm.edit { it.copy(tags=value) } },Modifier.fillMaxWidth(),
                label={Text("Schlagwörter")},supportingText={Text("Durch Kommas trennen")},singleLine=true)
            Label("STIMMUNG")
            FlowRow { moods.forEach { m ->
                TextAction(if(note.mood==m) "✓ $m" else m) { vm.edit { it.copy(mood=if(it.mood==m) "" else m) } }
            } }
            Label("ATMOSPHÄRE")
            FlowRow { palettes.forEachIndexed { index,p ->
                TextAction(if(note.palette==index) "✓ ${p.name}" else p.name) { vm.edit { it.copy(palette=index) } }
            } }
            TextAction(if(note.favorite) "Lesezeichen entfernen" else "Lesezeichen setzen",icon="bookmark") {
                vm.edit { it.copy(favorite=!it.favorite) }
            }
            if(vm.ai.enabled && note.body.isNotBlank()) {
                TextAction("Titel vorschlagen") { ai("title") }
                TextAction("Zusammenfassung erstellen") { ai("summary") }
            }
        }
    },confirmButton={TextButton(onClick=close) { Text("Fertig") }})
}
