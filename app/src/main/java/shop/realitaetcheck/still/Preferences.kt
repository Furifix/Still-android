package shop.realitaetcheck.still

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.*

private val groups = listOf(
    "Du" to listOf("name" to "Dein Name","questions" to "Deine Fragen","moods" to "Deine Stimmungen"),
    "Schreiben" to listOf("voice" to "Spracheingabe","earlier" to "Früher an diesem Tag"),
    "App" to listOf("moment" to "Benachrichtigungen","look" to "Darstellung und Sprache","privacy" to "Privatsphäre und Daten"),
    "Mehr aus Still" to listOf("pro" to "Still Pro","companion" to "KI-Nachfragen"))
private val chapters = groups.flatMap { it.second }
private fun lockName(minutes: Int)=when(minutes) { 0 -> tr("sofort"); 1 -> tr("nach 1 Minute"); else -> tr("nach %s Minuten",minutes) }
internal fun momentLine(plan: ReminderPlan): String {
    val on=plan.slots.filter { it.enabled }
    if(on.isEmpty() || plan.days==0) return tr("Keine Erinnerung")
    val days=when(plan.days) { 127 -> tr("Täglich"); 31 -> tr("Werktags"); 96 -> tr("Am Wochenende"); else -> listOf(tr("Mo"),tr("Di"),tr("Mi"),tr("Do"),tr("Fr"),tr("Sa"),tr("So")).filterIndexed { i,_ -> plan.days and (1 shl i)!=0 }.joinToString(", ") }
    return tr("%s um %s",days,together(on.map { it.time }))
}

@Composable internal fun SettingsLayer(scene: Scene,frame: Frame,vm: JournalModel,options: Options,ambient: Labs,leaves: Sheets,page: String,setPage: (String)->Unit,modifier: Modifier,close: ()->Unit) {
    val context=LocalContext.current
    val planFlow=remember(context) { context.settingsStore.data.map { ReminderPlan.read(it[Preference.reminders]) } }
    val plan by planFlow.collectAsStateWithLifecycle(ReminderPlan())
    val pane=frame.wide && frame.width>=840.dp
    var last by remember { mutableStateOf(page.ifEmpty { "questions" }) }
    if(page.isNotEmpty() && page!=last) last=page
    val personal=vm.personal
    val subs=mapOf(
        "name" to personal.called.trim().ifEmpty { tr("Noch keiner") },
        "questions" to (themes.keys.filter { it in personal.themes }.let { on -> if(on.size>3) listOf(tr("%s Themen",on.size)) else on.map { tr(it) } }+(if(personal.own.isEmpty()) emptyList() else listOf(if(personal.own.size==1) tr("eine eigene") else tr("%s eigene",number(personal.own.size))))).let { if(it.isEmpty()) tr("%s Fragen von Still",questions.size) else together(it) },
        "moods" to if(personal.recognise) tr("Automatisch erkannt") else tr("Von dir gewählt"),
        "moment" to momentLine(plan),
        "voice" to (if(VoiceModel.ready) tr("Nur auf diesem Gerät") else tr("Über dein Handy")),
        "pro" to (if(options.bought) tr("Freigeschaltet") else if(options.walled) tr("Persönliche Nachfragen und mehr") else if(BuildConfig.TESTER) tr("Zum Testen ist alles offen") else tr("Gerade für alle offen")),
        "earlier" to if(!personal.earlier) tr("Aus") else if(personal.spared.isEmpty()) tr("Zeigt alte Einträge") else tr("Zeigt alte Einträge, außer %s",together(moods.filter { it in personal.spared }.map { personal.nameOf(it).lowercase(Tongue.locale) })),
        "look" to listOf(tr("Wie das Handy"),tr("Hell"),tr("Dunkel"))[options.theme]+", "+languages[Tongue.code].orEmpty(),
        "privacy" to if(options.lock) tr("Verschlüsselt, gesperrt %s",lockName(options.lockAfter)) else tr("Verschlüsselt, ohne Sperre"),
        "companion" to if(vm.ai.enabled) tr("Über %s, nur wenn du es willst",tr(vm.ai.provider.label)) else tr("Aus")
    )
    val index: @Composable (Modifier)->Unit={ m -> Scrolling(frame,m) {
        Title(tr("Einstellungen"),Modifier.padding(top=8.dp,bottom=14.dp))
        groups.forEachIndexed { g,(group,inside) -> Section(tr(group),top=if(g==0) 16.dp else 30.dp); inside.forEachIndexed { i,(id,name) ->
            RowLink(tr(name),subs.getValue(id),line=i!=0,color=if(pane && id==last) Accent else Ink,trailing=if(id!="moods") null else ({
                Row(Modifier.clearAndSetSemantics {},horizontalArrangement=Arrangement.spacedBy(6.dp)) { moods.take(3).forEachIndexed { k,m -> MoodDot(personal.colorOf(m) ?: 2,.3f+.09f*k,22.dp) } }
            })) { setPage(id) }
        } }
        if(BuildConfig.TESTER) { Section(tr("Zum Testen")); SwitchRow(tr("Demo-Modus"),vm.demo,sub=if(vm.demo) tr("An: Du siehst Beispieldaten. Deine eigenen Einträge sind sicher und warten.") else tr("Füllt Still mit Beispieldaten. Deine eigenen Einträge bleiben unberührt.")) { vm.demo(it) } }
        Spacer(Modifier.height(22.dp))
        TextAction(tr("So geht Still"),icon="question") { vm.navigate("today"); vm.touring=true }
        TextAction(tr("Noch einmal einrichten"),icon="turn",color=Muted) { vm.navigate("today"); vm.welcoming=true }
        TextAction(tr("Über Still"),color=Muted) { setPage("licences") }
    } }
    val look=LocalLook.current
    val detail: @Composable (String,Modifier)->Unit={ id,m -> Scrolling(frame,m) { key(id) { when(id) {
        "name" -> Called(vm) { if(!pane) setPage("") }
        "questions" -> Questions(vm,options)
        "moods" -> Moods(vm)
        "moment" -> Moment(vm,plan)
        "earlier" -> Earlier(vm)
        "look" -> Appearance(vm,options,ambient,frame)
        "privacy" -> Privacy(vm,options)
        "voice" -> VoicePage(vm)
        "pro" -> ProPage(vm,options)
        "licences" -> About()
        else -> Companion(vm)
    } } } }
    // What a row opens is one more page from the right. Everything before it moves one place to the left.
    val scope=rememberCoroutineScope()
    val keyboard=LocalSoftwareKeyboardController.current
    val deep=remember { Animatable(0f) }
    val leaf=leaves.current
    DisposableEffect(Unit) { onDispose { leaves.drop() } }
    LaunchedEffect(leaf) { if(leaf!=null) deep.animateTo(1f,look.of(slideIn)) }
    fun shut() { val spec=leaves.current ?: return; keyboard?.hide(); scope.launch { deep.animateTo(0f,look.of(slideIn)); leaves.gone(spec) } }
    fun leave() { if(leaves.current?.dirty?.invoke()==true && !leaves.asking) { leaves.asking=true; scope.launch { deep.animateTo(1f,look.of(slideIn)) } } else shut() }
    val third: @Composable (SheetSpec,Modifier)->Unit={ spec,m -> Scrolling(frame,m.semantics { paneTitle=spec.title }) { key(spec) {
        Title(spec.title,Modifier.padding(top=8.dp,bottom=14.dp))
        if(leaves.asking) Unsaved({ leaves.asking=false },::shut)
        val content=spec.content
        content(::shut)
    } } }
    // Titles and rows pass under the button, and the glass shows them.
    val under=rememberBackdrop(); val over=rememberBackdrop(); val above=rememberBackdrop()
    CompositionLocalProvider(LocalSheets provides leaves,LocalBeside provides pane) { Box(modifier.fillMaxSize()
        // Read on the ground that stays, never on the page that moves away under the finger.
        .backwards(!pane && page.isEmpty() && leaf==null,{ p -> scene.settings.snapTo(1f-.5f*p) },{ scene.settings.animateTo(1f,look.of(Springs.grow)) }) { close() }.grown({ scene.settings.value },{ scene.settingsFrom },0.dp)) {
        val head=Modifier.padding(top=frame.top+(if(frame.low) 2.dp else 8.dp),start=(if(frame.wide) frame.left else 0.dp)+frame.margin-2.dp)
        if(pane) {
            BoxWithConstraints(Modifier.fillMaxSize().seenThrough(under)) {
                PageLight(230.dp)
                val gap=24.dp
                val column=(maxWidth-frame.left-frame.right-24.dp-gap)/2
                // Three columns of one width, of which two are seen. Nothing has to be set anew while they move.
                fun Modifier.place(i: Int)=offset(x=frame.left+12.dp).width(column).fillMaxHeight().graphicsLayer {
                    val v=deep.value.coerceIn(0f,1f)
                    if(look.calm) { translationX=(i-(if(v>.5f) 1 else 0))*(column+gap).toPx(); alpha=abs(2*v-1) }
                    else { translationX=(i-v)*(column+gap).toPx(); alpha=if(i==0) 1f-v else if(i==2) smooth(0f,.5f,v) else 1f }
                }
                val slide: AnimatedContentTransitionScope<*>.()->ContentTransform={
                    (if(look.calm) fadeIn(tween(160)) else slideInHorizontally(tween(300,easing=easeOut)) { it }) togetherWith (if(look.calm) fadeOut(tween(160)) else slideOutHorizontally(tween(300,easing=easeOut)) { -it/5 }+fadeOut(tween(110)))
                }
                Box(Modifier.place(0).then(if(leaf!=null) Modifier.clearAndSetSemantics {} else Modifier)) { index(Modifier.fillMaxSize()) }
                AnimatedContent(last,Modifier.place(1).clipToBounds(),transitionSpec=slide,label="chapter") { id -> detail(id,Modifier.fillMaxSize()) }
                if(leaf!=null) AnimatedContent(leaf,Modifier.place(2).clipToBounds(),transitionSpec=slide,label="leaf") { spec -> third(spec,Modifier.fillMaxSize()) }
            }
            RoundButton("back",if(leaf!=null) tr("Zurück zu den Einstellungen") else tr("Zurück"),under,head) { if(leaf!=null) leave() else close() }
        } else {
            Box(if(page.isEmpty()) Modifier else Modifier.clearAndSetSemantics {}) {
                Box(Modifier.fillMaxSize().seenThrough(under)) { PageLight(210.dp); index(Modifier.fillMaxSize()) }
                RoundButton("back",tr("Zurück"),under,head,onClick=close)
            }
            if(whileVisible { scene.sub.value }) Box(Modifier.fillMaxSize().backwards(page.isNotEmpty() && leaf==null,{ p -> scene.sub.snapTo(1f-p) },{ scene.sub.animateTo(1f,look.of(slideIn)) }) { setPage("") }
                .laid { scene.sub.value }.then(if(page.isEmpty() || leaf!=null) Modifier.clearAndSetSemantics {} else Modifier)) {
                Box(Modifier.fillMaxSize().seenThrough(over)) { PageLight(210.dp); detail(last,Modifier.fillMaxSize()) }
                RoundButton("back",tr("Zurück zu den Einstellungen"),over,head) { setPage("") }
            }
            if(leaf!=null) Box(Modifier.fillMaxSize().backwards(true,{ p -> deep.snapTo(1f-p) },{ deep.animateTo(1f,look.of(slideIn)) }) { leave() }
                .laid { deep.value }) {
                Box(Modifier.fillMaxSize().seenThrough(above)) { PageLight(210.dp); third(leaf,Modifier.fillMaxSize()) }
                RoundButton("back",tr("Zurück zu %s",tr(chapters.firstOrNull { it.first==last }?.second ?: tr("Einstellungen"))),above,head) { leave() }
            }
        }
        BackGesture(leaf!=null,{ p,_ -> deep.snapTo(1f-.5f*p) },{ deep.animateTo(1f,look.of(slideIn)) }) { leave() }
    } }
}
private val LocalBeside=staticCompositionLocalOf { false }
/** Beside its open page a row shows that it is the one. */
@Composable private fun opened(title: String): Color=if(LocalBeside.current && LocalSheets.current.current?.title==title) Accent else Ink
@Composable private fun Scrolling(frame: Frame,modifier: Modifier,content: @Composable ColumnScope.()->Unit) {
    Box(modifier.fillMaxHeight(),contentAlignment=Alignment.TopCenter) {
        Column(Modifier.fillMaxSize().imePadding().faded(frame.top+58.dp,20.dp).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max=600.dp).fillMaxWidth().padding(horizontal=frame.margin).padding(top=frame.top+(if(frame.low) 58.dp else 68.dp),bottom=frame.bottom+36.dp),content=content)
        }
    }
}
@Composable internal fun Section(text: String,modifier: Modifier=Modifier,top: Dp=30.dp) = Text(text,modifier.padding(top=top,bottom=4.dp).semantics { heading() },color=Muted,style=Type.note(620))
@Composable private fun Intro(title: String,text: String="") { Title(title,Modifier.padding(top=8.dp,bottom=if(text.isEmpty()) 16.dp else 10.dp)); if(text.isNotEmpty()) Body(text,Modifier.padding(bottom=16.dp)) }

// ---- Dein Name -----------------------------------------------------------------------------

@Composable private fun Called(vm: JournalModel,close: ()->Unit) {
    val keyboard=LocalSoftwareKeyboardController.current
    val focus=androidx.compose.ui.platform.LocalFocusManager.current
    fun done() { keyboard?.hide(); focus.clearFocus(); close() }
    Intro(tr("Dein Name"))
    Field(vm.personal.called,{ v -> vm.change { it.copy(called=v.take(40)) } },tr("Wie soll Still dich nennen?"),hint=tr("Hier tippen, wenn du magst"),help=tr("Bleibt auf diesem Gerät"),
        keyboard=KeyboardOptions(capitalization=KeyboardCapitalization.Words,imeAction=ImeAction.Done),done=::done)
    GlassAction(tr("Fertig"),Modifier.fillMaxWidth().padding(top=18.dp),tint=.2f,height=56.dp,onClick=::done)
}

// ---- Deine Fragen --------------------------------------------------------------------------

@Composable private fun Questions(vm: JournalModel,options: Options) {
    val p=vm.personal
    val sheets=LocalSheets.current
    fun ask(old: String?) {
        val text=mutableStateOf(old.orEmpty())
        sheets.show(if(old==null) tr("Eigene Frage") else tr("Frage ändern"),dirty={ text.value.trim()!=old.orEmpty() && text.value.isNotBlank() }) { close ->
            Field(text.value,{ text.value=it.take(160) },tr("Deine Frage"),hint=tr("Hier tippen, zum Beispiel: Was war heute leicht?"),help=tr("So, wie du sie dir selbst stellen würdest"),single=false,keyboard=KeyboardOptions(capitalization=KeyboardCapitalization.Sentences))
            Spacer(Modifier.height(12.dp))
            GlassAction(tr("Frage sichern"),Modifier.fillMaxWidth(),"check",tint=.2f,enabled=text.value.isNotBlank()) {
                val value=text.value.trim()
                vm.change { it.copy(own=(if(old==null) it.own+value else it.own.map { q -> if(q==old) value else q }).distinct()) }; close()
            }
            if(old!=null) TextAction(tr("Frage entfernen"),Modifier.align(Alignment.CenterHorizontally).padding(top=6.dp),color=Fault) { vm.change { it.copy(own=it.own-old) }; close() }
        }
    }
    val feel=LocalHapticFeedback.current
    Intro(tr("Deine Fragen"),tr("Jeden Tag eine, passend zu deinen Themen."))
    Section(tr("Themen"))
    var open by rememberSaveable { mutableStateOf("") }
    // Every group is one line that folds out. The switch takes the whole group in or out, the lines below single questions.
    @Composable fun Group(name: String,all: List<String>,on: Boolean?,change: (Boolean)->Unit) {
        val shown=open==name
        val left=all.count { it !in p.hidden }
        Row(verticalAlignment=Alignment.CenterVertically) {
            RowLink(tr(name),if(left==all.size) tr("%s Fragen",all.size) else tr("%s von %s Fragen",left,all.size),Modifier.weight(1f),arrow=if(shown) "up" else "down") { open=if(shown) "" else name }
            if(on!=null) Box(Modifier.padding(start=14.dp).toggleable(on,remember { MutableInteractionSource() },null,role=Role.Switch) { feel.performHapticFeedback(if(it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff); change(it) }.semantics { contentDescription=tr(name) }.padding(vertical=10.dp)) { Knob(on) }
        }
        if(shown) Column(Modifier.padding(start=14.dp,bottom=12.dp)) { all.forEachIndexed { i,q -> key(q) {
            if(i>0) FineLine()
            SwitchRow(tr(q),q !in p.hidden,enabled=on!=false) { yes -> vm.change { it.copy(hidden=if(yes) it.hidden-q else it.hidden+q) } }
        } } }
    }
    Group(tr("Für jeden Tag"),questions,null) {}
    themes.forEach { (theme,all) -> FineLine(); Group(theme,all,theme in p.themes) { on -> vm.change { it.copy(themes=if(on) it.themes+theme else it.themes-theme) }; if(on) open=theme } }
    Section(tr("Eigene Fragen"))
    p.own.forEachIndexed { i,q -> key(q) { RowLink(q,line=i>0) { ask(q) } } }
    GlassAction(tr("Eigene Frage schreiben"),Modifier.fillMaxWidth().padding(top=14.dp),"plus",tint=.2f,height=60.dp) { ask(null) }
    Section(tr("Beim Schreiben"))
    SwitchRow(tr("Nachfragen anbieten"),options.nudge,sub=tr("Wenn du eine Weile nicht weiterschreibst")) { vm.option(Preference.nudge,it) }
}

// ---- Deine Stimmungen ----------------------------------------------------------------------

@Composable private fun Moods(vm: JournalModel) {
    val p=vm.personal
    val sheets=LocalSheets.current
    Intro(tr("Deine Stimmungen"),tr("Name und Farbe kannst du ändern."))
    moods.forEachIndexed { i,mood ->
        val palette=p.colorOf(mood) ?: 6
        RowLink(p.nameOf(mood),tr(palettes[palette].name),line=i>0,color=opened(tr(mood)),leading={ MoodDot(palette,.3f+.09f*i,42.dp) }) {
            sheets.show(tr(mood)) { close ->
                val now=vm.personal
                Field(now.names[mood] ?: tr(mood),{ value -> vm.change { it.copy(names=if(value==tr(mood)) it.names-mood else it.names+(mood to value.take(24))) } },tr("Name"),help=tr("Still nennt diese Stimmung überall so"))
                val chosen=now.colorOf(mood) ?: 6
                Text(tr("Farbe"),Modifier.padding(top=12.dp),color=Muted,style=Type.note(550))
                PaletteChoice(chosen,Modifier.padding(top=4.dp)) { c -> vm.change { it.copy(colors=if(c==moodPalettes[mood]) it.colors-mood else it.colors+(mood to c)) } }
                Body(tr(palettes[chosen].name),Modifier.padding(top=6.dp),color=Ink)
                GlassAction(tr("Fertig"),Modifier.fillMaxWidth().padding(top=18.dp),tint=.2f,height=56.dp,onClick=close)
            }
        }
    }
    Spacer(Modifier.height(10.dp)); FineLine()
    SwitchRow(tr("Aus dem Text erkennen"),p.recognise,sub=tr("Nur auf diesem Gerät. Deine Wahl gilt immer.")) { on -> vm.change { it.copy(recognise=on) } }
}

// ---- Benachrichtigungen ---------------------------------------------------------------------------

@Composable private fun Moment(vm: JournalModel,plan: ReminderPlan) {
    val context=LocalContext.current
    val sheets=LocalSheets.current
    var tick by remember { mutableIntStateOf(0) }
    val allowed=remember(tick) { Build.VERSION.SDK_INT<33 || ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED }
    val ask=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> tick++
        if(granted) scheduleReminders(context,plan) else vm.message=tr("Benachrichtigungen sind für Still deaktiviert.") }
    fun apply(next: ReminderPlan) { vm.option(Preference.reminders,next.encode()); scheduleReminders(context,next) }
    Intro(tr("Benachrichtigungen"),tr("Leise, und nie mit Worten aus deinem Journal."))
    Section(tr("Zum Schreiben"))
    if(!allowed && Build.VERSION.SDK_INT>=33 && plan.slots.any { it.enabled }) {
        Body(tr("Benachrichtigungen sind für Still noch nicht erlaubt."),color=Ink)
        TextAction(tr("Benachrichtigungen erlauben"),color=Accent) { ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }
    @Composable fun Slot(i: Int) {
        val slot=plan.slots[i]
        fun change(next: Reminder) = apply(plan.copy(slots=plan.slots.toMutableList().also { it[i]=next }))
        Row(verticalAlignment=Alignment.CenterVertically) {
            TextAction(slot.time,Modifier.widthIn(min=76.dp).semantics { contentDescription=tr("%s, Uhrzeit %s ändern",tr(slot.name),slot.time) },color=if(slot.enabled) Accent else Muted) {
                val time=mutableStateOf(LocalTime.parse(slot.time))
                sheets.show(tr(slot.name)) { close -> TimeChoice(time); GlassAction(tr("Uhrzeit übernehmen"),Modifier.fillMaxWidth().padding(top=18.dp),"check",tint=.2f) {
                    change(slot.copy(time="%02d:%02d".format(java.util.Locale.ROOT,time.value.hour,time.value.minute),enabled=true)); close()
                    if(!allowed && Build.VERSION.SDK_INT>=33) ask.launch(Manifest.permission.POST_NOTIFICATIONS)
                } }
            }
            SwitchRow(tr(slot.name),slot.enabled,Modifier.weight(1f)) { on -> change(slot.copy(enabled=on)); if(on && !allowed && Build.VERSION.SDK_INT>=33) ask.launch(Manifest.permission.POST_NOTIFICATIONS) }
        }
    }
    repeat(DREAM_SLOT) { i -> if(i>0) FineLine(); Slot(i) }
    Section(tr("Für deine Träume"))
    Slot(DREAM_SLOT)
    Section(tr("An diesen Tagen"),Modifier.padding(bottom=6.dp))
    Weekdays(plan.days) { apply(plan.copy(days=it)) }
    Spacer(Modifier.height(18.dp)); FineLine()
    SwitchRow(tr("Fertige Tage auslassen"),plan.skip,sub=tr("Keine Erinnerung, wenn du schon geschrieben hast")) { apply(plan.copy(skip=it)) }
}
@Composable private fun TimeChoice(time: MutableState<LocalTime>) {
    val now=time.value
    Text("%02d:%02d".format(java.util.Locale.ROOT,now.hour,now.minute),Modifier.fillMaxWidth().padding(top=4.dp,bottom=12.dp).semantics { liveRegion=LiveRegionMode.Polite },color=Ink,style=textStyle(52,60,550).copy(fontFeatureSettings="tnum"),textAlign=TextAlign.Center)
    val light=labsOf(lightAt(now.hour*60+now.minute).let { if(it.mix>.5f) it.to else it.from })
    StillSlider(tr("Stunde"),now.hour/23f,23,tr("%s Uhr",now.hour),.375f,light) { time.value=time.value.withHour((it*23).roundToInt()) }
    Spacer(Modifier.height(10.dp))
    StillSlider(tr("Minute"),now.minute/59f,59,"${now.minute}",.72f,light) { time.value=time.value.withMinute((it*59).roundToInt()) }
}
@Composable private fun Weekdays(mask: Int,change: (Int)->Unit) {
    val feel=LocalHapticFeedback.current
    val names=listOf(tr("Montag"),tr("Dienstag"),tr("Mittwoch"),tr("Donnerstag"),tr("Freitag"),tr("Samstag"),tr("Sonntag"))
    val short=listOf(tr("Mo"),tr("Di"),tr("Mi"),tr("Do"),tr("Fr"),tr("Sa"),tr("So"))
    Row(Modifier.widthIn(max=430.dp).fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) { names.forEachIndexed { i,name ->
        val on=mask and (1 shl i)!=0
        val touch=remember { MutableInteractionSource() }
        Box(Modifier.size(44.dp,54.dp).pressable(touch,pressure(touch),14.dp).background(if(on) Chosen else Recess,RoundedCornerShape(14.dp))
            .toggleable(on,touch,null,role=Role.Checkbox) { feel.performHapticFeedback(if(it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff); change(mask xor (1 shl i)) }.semantics { contentDescription=name },contentAlignment=Alignment.Center) {
            Capped(1.3f) { Text(short[i],Modifier.clearAndSetSemantics {},color=if(on) Ink else Dimmed,style=Type.note(if(on) 620 else 550)) }
        }
    } }
}

// ---- Früher an diesem Tag --------------------------------------------------------------------

@Composable private fun Earlier(vm: JournalModel) {
    val p=vm.personal
    Intro(tr("Früher an diesem Tag"))
    SwitchRow(tr("Alte Einträge zeigen"),p.earlier) { on -> vm.change { it.copy(earlier=on) } }
    if(p.earlier) {
        Section(tr("Nicht daran erinnern, wenn es damals so war"),Modifier.padding(bottom=2.dp))
        moods.forEachIndexed { i,mood ->
            if(i>0) FineLine()
            SwitchRow(p.nameOf(mood),mood in p.spared) { on -> vm.change { it.copy(spared=if(on) it.spared+mood else it.spared-mood) } }
        }
    }
}

// ---- Darstellung -----------------------------------------------------------------------------

@Composable private fun Appearance(vm: JournalModel,options: Options,ambient: Labs,frame: Frame) {
    val back=rememberBackdrop()
    val look=LocalLook.current
    val feel=LocalHapticFeedback.current
    Title(tr("Darstellung und Sprache"),Modifier.padding(top=8.dp,bottom=12.dp))
    val sheets=LocalSheets.current
    Text(tr("Hell oder dunkel"),color=Ink,style=Type.text(620))
    Words(listOf(tr("Wie das Handy"),tr("Hell"),tr("Dunkel")),options.theme,tr("Hell oder dunkel")) { vm.option(Preference.theme,it) }
    RowLink(tr("Sprache"),if(options.language.isEmpty()) tr("Wie das Handy, %s",languages[Tongue.code]) else languages[Tongue.code].orEmpty(),color=opened(tr("Sprache"))) { sheets.show(tr("Sprache")) { close ->
        RowLink(tr("Wie das Handy"),chosen=options.language.isEmpty()) { vm.option(Preference.language,""); close() }
        languages.forEach { (code,own) -> RowLink(own,line=true,chosen=options.language==code) { vm.option(Preference.language,code); close() } }
    } }
    FineLine()
    SwitchRow(tr("Morgens mit Träumen beginnen"),options.byHour,sub=tr("Bis dein Traum aufgeschrieben ist")) { vm.option(Preference.byHour,it) }
    Section(tr("Licht"),Modifier.padding(bottom=8.dp))
    Box(Modifier.fillMaxWidth().heightIn(min=166.dp)) {
        LightPatch(ambient,.81f,Modifier.matchParentSize(),32.dp,crop=false,center=false,quiet=.55f,into=back)
        Column(Modifier.padding(20.dp)) {
            val part=remember { val h=Clock.now().hour; if(h in 5..9) tr("heute Morgen") else if(h in 10..16) tr("gerade") else if(h in 17..20) tr("heute Abend") else tr("heute Nacht") }
            Text(tr("So sieht Still %s aus.",part),Modifier.padding(bottom=28.dp),color=Ink,style=textStyle(look.body,(look.body*1.5f).roundToInt(),550))
            Row(Modifier.heightIn(min=46.dp).glass(back,23.dp,.45f).padding(horizontal=20.dp,vertical=10.dp).clearAndSetSemantics {},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(9.dp)) { Glyph("pen",size=18.dp); Text(tr("Schreiben"),color=Ink,style=Type.note(620)) }
        }
    }
    PaletteChoice(if(options.automatic) null else options.palette,Modifier.padding(top=14.dp),first={
        Box(Modifier.size(56.dp).clickable(remember { MutableInteractionSource() },null,role=Role.RadioButton) { feel.performHapticFeedback(HapticFeedbackType.SegmentTick); vm.option(Preference.automatic,true) }
            .semantics { contentDescription=tr("Automatisch"); selected=options.automatic },contentAlignment=Alignment.Center) {
            if(options.automatic) Canvas(Modifier.size(52.dp)) { drawCircle(Ink,size.minDimension/2-1.dp.toPx(),style=Stroke(1.5.dp.toPx())) }
            listOf(MORNING,NOON,EVENING,NIGHT).forEachIndexed { i,p -> MoodDot(p,.3f+.1f*i,18.dp,Modifier.offset((if(i%2==0) -10 else 10).dp,(if(i<2) -10 else 10).dp)) }
        }
    }) { vm.option(Preference.palette,it); vm.option(Preference.automatic,false) }
    Text(if(options.automatic) tr("Automatisch, nach Tageszeit und Stimmung") else tr("%s, bis ein Eintrag seine Stimmung hat",tr(palettes[options.palette.coerceIn(palettes.indices)].name)),Modifier.padding(top=8.dp,bottom=22.dp),color=Ink,style=Type.note(550))
    StillSlider(tr("Textgröße"),options.body/5f,5,tr(bodyNames[options.body]),.375f,ambient) { vm.option(Preference.body,(it*5).roundToInt()) }
    var more by rememberSaveable { mutableStateOf(false) }
    Spacer(Modifier.height(18.dp)); FineLine()
    RowLink(tr("Mehr anpassen"),tr("Bewegung, Kontrast, Glas und Korn"),arrow=if(more) "up" else "down") { more=!more }
    if(!more) return
    StillSlider(tr("Korn"),options.grain,10,when { options.grain<.05f -> tr("Aus"); options.grain<.35f -> tr("Kaum"); options.grain<.75f -> tr("Fein"); else -> tr("Deutlich") },.167f,ambient) { vm.option(Preference.grain,it) }
    Spacer(Modifier.height(8.dp))
    StillSlider(tr("Glas"),options.glass,10,when { options.glass<.15f -> tr("Dicht"); options.glass<.45f -> tr("Rauchig"); options.glass<.8f -> tr("Klar"); else -> tr("Sehr klar") },.792f,ambient) { vm.option(Preference.glass,it) }
    Text(tr("Bewegung"),Modifier.padding(top=14.dp),color=Ink,style=Type.text(620))
    Words(listOf(tr("Fließend"),tr("Ruhig"),tr("Aus")),if(options.reduced) 2 else if(options.still) 1 else 0,tr("Bewegung")) { vm.option(Preference.reduced,it==2); vm.option(Preference.still,it==1) }
    Body(if(options.reduced) tr("Nur sanftes Überblenden") else if(options.still) tr("Das Licht ruht, Übergänge bleiben") else tr("Das Licht fließt langsam und folgt deiner Stimme"),Modifier.padding(bottom=12.dp))
    FineLine()
    SwitchRow(tr("Höherer Kontrast"),options.contrast,sub=tr("Ruhigeres Licht hinter der Schrift")) { vm.option(Preference.contrast,it) }
}

// ---- Privatsphäre und Daten -------------------------------------------------------------------

private class Transfer { var secret=CharArray(0); var working by mutableStateOf(false); fun wipe() { secret.fill('\u0000'); secret=CharArray(0) } }
@Composable private fun Privacy(vm: JournalModel,options: Options) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val sheets=LocalSheets.current
    val transfer=remember { Transfer() }
    fun export(uri: Uri?,sealed: Boolean) {
        if(uri==null) { transfer.wipe(); return }
        scope.launch {
            transfer.working=true
            try {
                val bytes=vm.export(if(sealed) transfer.secret else null)
                try {
                    withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri,"wt")?.use { it.write(bytes) } ?: error("No output") }
                    vm.message=tr("Deine Daten sind gespeichert")
                } finally { bytes.fill(0) }
            } catch(e: CancellationException) { throw e }
            catch(_: Exception) { vm.message=tr("Die Datei konnte nicht gespeichert werden.") }
            finally { transfer.wipe(); transfer.working=false }
        }
    }
    // Two ways, so a file that should have a password can never be written without one.
    val open=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/html")) { export(it,false) }
    val closed=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { export(it,true) }
    fun restore(bytes: ByteArray,password: CharArray) { scope.launch {
        transfer.working=true
        try {
            val count=vm.restore(bytes,password)
            vm.message=if(count==0) tr("Alles davon war schon da") else if(count==1) tr("1 Eintrag übernommen") else tr("%s Einträge übernommen",count)
        } catch(e: CancellationException) { throw e }
        catch(_: Exception) { vm.message=if(Backup.sealed(bytes)) tr("Das hat nicht geklappt. Prüfe das Passwort.") else tr("Diese Datei kann Still nicht lesen.") }
        finally { password.fill('\u0000'); transfer.working=false }
    } }
    val pick=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if(uri!=null) scope.launch {
            val bytes=try { withContext(Dispatchers.IO) { context.contentResolver.openInputStream(uri)?.use { it.readBounded(Backup.maxSize*3) } } } catch(e: CancellationException) { throw e } catch(_: Exception) { null }
            if(bytes==null) vm.message=tr("Diese Datei kann Still nicht lesen.")
            else if(Backup.sealed(bytes)) sheets.show(tr("Daten wieder einlesen")) { close -> Unlock { close(); restore(bytes,it) } }
            else restore(bytes,CharArray(0))
        }
    }
    Intro(tr("Privatsphäre und Daten"),tr("Nur du kannst lesen, was du schreibst."))
    Column(Modifier.fillMaxWidth().background(Recess,RoundedCornerShape(26.dp)).padding(horizontal=18.dp,vertical=10.dp)) {
        listOf("lock" to tr("Verschlüsselt auf diesem Gerät"),
            "shield" to tr("Kein Konto, kein Server, keine Auswertung"),
            "mic" to tr("Keine Tonaufnahme wird gespeichert"),
            "question" to tr("Eine KI liest nur, was du ihr selbst sendest")).forEach { (icon,line) ->
            Row(Modifier.padding(vertical=9.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) { Glyph(icon,color=Accent,size=20.dp); Body(line,Modifier.weight(1f),color=Ink) }
        }
    }
    Spacer(Modifier.height(14.dp))
    SwitchRow(tr("Still sperren"),options.lock,sub=tr("Mit Fingerabdruck, Gesicht oder PIN")) { on ->
        val allowed=BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if(!on || BiometricManager.from(context).canAuthenticate(allowed)==BiometricManager.BIOMETRIC_SUCCESS) { vm.unlocked=true; vm.option(Preference.lock,on) }
        else vm.message=tr("Richte zuerst in deinem Handy eine Bildschirmsperre ein.")
    }
    if(options.lock) {
        Body(tr("Sperren, wenn du Still verlässt"),Modifier.padding(top=4.dp))
        Words(listOf(tr("Sofort"),tr("1 Minute"),tr("5 Minuten")),listOf(0,1,5).indexOf(options.lockAfter).coerceAtLeast(0),tr("Sperrzeit")) { vm.option(Preference.lockAfter,listOf(0,1,5)[it]) }
    }
    Section(tr("Deine Daten"))
    // The invented journal is neither saved nor mixed with a real one, and nobody deletes theirs while looking at another.
    val ready=!transfer.working && vm.storageReady && !vm.demo
    if(vm.demo) Body(tr("Im Demo-Modus geht das nicht. Schalte ihn zuerst aus."),color=Ink)
    GlassAction(tr("Meine Daten exportieren"),Modifier.fillMaxWidth().padding(top=12.dp,bottom=8.dp),"export",tint=.2f,height=60.dp,enabled=ready) { sheets.show(tr("Meine Daten exportieren")) { close ->
        Export { password -> transfer.wipe(); close(); val date=Clock.date(); if(password==null) open.launch("Still-$date.html") else { transfer.secret=password; closed.launch("Still-$date.still") } }
    } }
    RowLink(tr("Daten wieder einlesen"),tr("Aus einer Datei, die du exportiert hast"),color=opened(tr("Daten wieder einlesen")),enabled=ready) { pick.launch(arrayOf("*/*")) }
    RowLink(tr("Alles löschen"),tr("Alle Einträge und Einstellungen auf diesem Gerät"),line=true,color=Fault,enabled=ready) { sheets.show(tr("Alles löschen")) { close -> EraseAll(close) } }
    Section(tr("Nachlesen"))
    RowLink(tr("Datenschutzerklärung"),color=opened(tr("Datenschutzerklärung"))) { sheets.show(tr("Datenschutzerklärung")) { PrivacyPolicy() } }
    if(transfer.working) Body(tr("Einen Moment …"),Modifier.padding(top=12.dp).semantics { liveRegion=LiveRegionMode.Polite },color=Accent)
}
@Composable private fun ColumnScope.Export(go: (CharArray?)->Unit) {
    var secret by remember { mutableStateOf(false) }
    var password by remember { mutableStateOf("") }
    var again by remember { mutableStateOf("") }
    Body(tr("Eine Datei mit allen Einträgen, Träumen und Fragen."),Modifier.padding(bottom=8.dp),style=Type.text())
    SwitchRow(tr("Mit Passwort schützen"),secret,sub=if(secret) tr("Nur Still kann die Datei öffnen, mit deinem Passwort") else tr("Ohne Passwort kann jeder die Datei lesen, der sie hat")) { secret=it }
    if(secret) {
        val keys=KeyboardOptions(keyboardType=KeyboardType.Password)
        Field(password,{ password=it },tr("Passwort"),keyboard=keys,masked=PasswordVisualTransformation(),help=tr("Mindestens acht Zeichen. Es lässt sich nicht zurücksetzen."))
        Field(again,{ again=it },tr("Passwort wiederholen"),keyboard=keys,masked=PasswordVisualTransformation(),fault=if(again.isNotEmpty() && !password.startsWith(again)) tr("Die Passwörter stimmen nicht überein") else "")
    }
    GlassAction(tr("Speicherort wählen"),Modifier.fillMaxWidth().padding(top=16.dp),"export",tint=.2f,enabled=!secret || password.length>=8 && password==again) { val out=if(secret) password.toCharArray() else null; password=""; again=""; go(out) }
}
@Composable private fun ColumnScope.Unlock(go: (CharArray)->Unit) {
    var password by remember { mutableStateOf("") }
    Body(tr("Neuere Einträge in deinem Journal bleiben erhalten."),Modifier.padding(bottom=8.dp))
    Field(password,{ password=it },tr("Passwort"),keyboard=KeyboardOptions(keyboardType=KeyboardType.Password),masked=PasswordVisualTransformation())
    GlassAction(tr("Einlesen"),Modifier.fillMaxWidth().padding(top=16.dp),tint=.2f,enabled=password.length>=8) { val out=password.toCharArray(); password=""; go(out) }
}

// ---- KI-Nachfragen -------------------------------------------------------------------------------

@Composable private fun Companion(vm: JournalModel) {
    val saved=vm.ai
    val sheets=LocalSheets.current
    val web=androidx.compose.ui.platform.LocalUriHandler.current
    // Whoever has never chosen starts with an empty place, not with somebody's server.
    var value by remember(saved) { mutableStateOf(saved) }
    val chosen=value.provider.easy || value.url.isNotBlank() || value.model.isNotBlank() || value.provider!=Provider.COMPATIBLE
    var own by remember(saved) { mutableStateOf(chosen) }
    var show by remember { mutableStateOf(false) }
    var more by rememberSaveable { mutableStateOf(false) }
    Intro(tr("KI-Nachfragen"),tr("Eine KI liest einen Text und fragt genauer nach. Sie bekommt nur, was du ihr selbst sendest."))
    if(!vm.options.collectAsStateWithLifecycle().value.pro) { Body(tr("Die KI gehört zu Still Pro."),color=Ink); return }
    val next=value.copy(url=value.url.trim(),model=value.model.trim(),key=value.key.trim())
    SwitchRow(tr("KI verwenden"),value.enabled) { on -> value=value.copy(enabled=on); if(!on || saved.permitted && saved.model.isNotBlank()) vm.saveProvider(saved.copy(enabled=on)) }
    if(!value.enabled) return
    FineLine()
    RowLink(tr("Anbieter"),if(chosen || own) tr(value.provider.label) else tr("Wähle, welche KI dir antwortet"),color=opened(tr("Anbieter"))) { sheets.show(tr("Anbieter")) { close ->
        @Composable fun Way(p: Provider,line: Boolean) = RowLink(tr(p.label),line=line,chosen=(chosen || own) && p==value.provider) { if(p!=value.provider || !chosen) value=p.fresh(); own=true; close() }
        listOf(Provider.GEMINI,Provider.GROQ,Provider.NVIDIA).forEachIndexed { i,p -> Way(p,i>0) }
        Section(tr("Für eigene Server"))
        listOf(Provider.OLLAMA,Provider.COMPATIBLE,Provider.FINN).forEachIndexed { i,p -> Way(p,i>0) }
    } }
    if(!chosen && !own) return
    val easy=value.provider.easy
    val done=next==saved
    val host=runCatching { java.net.URI.create(next.url) }.getOrNull()
    val address=host?.scheme=="https" && host.host!=null && host.userInfo==null && host.query==null && host.fragment==null
    @Composable fun Address() = Field(value.url,{ value=value.copy(url=it,permitted=false) },tr("Adresse"),hint="https://",keyboard=KeyboardOptions(keyboardType=KeyboardType.Uri,autoCorrectEnabled=false),
        fault=if(value.url.length>8 && !address) tr("Die Adresse braucht https:// und keine Zugangsdaten") else "")
    @Composable fun ModelName() = Field(value.model,{ value=value.copy(model=it) },tr("Modell"),hint=tr("Name des Modells beim Anbieter"),keyboard=KeyboardOptions(autoCorrectEnabled=false))
    if(!easy) { Address(); ModelName() }
    Field(value.key,{ value=value.copy(key=it) },if(easy) tr("Dein Schlüssel") else tr("Schlüssel, falls nötig"),masked=if(show) VisualTransformation.None else PasswordVisualTransformation(),keyboard=KeyboardOptions(keyboardType=KeyboardType.Password),help=tr("Wird verschlüsselt auf diesem Gerät gespeichert"),
        trailing={ TextAction(if(show) tr("Verbergen") else tr("Zeigen"),Modifier.padding(horizontal=10.dp),color=Muted) { show=!show } })
    if(easy) TextAction(tr("Schlüssel bei %s holen",value.provider.label),color=Accent,trailing="chevron") { runCatching { web.openUri(value.provider.keys) } }
    if(saved.key.isNotBlank()) TextAction(tr("Schlüssel entfernen"),color=Fault,icon="trash") { vm.saveProvider(saved.copy(key="",enabled=false)) }
    if(value.provider==Provider.GEMINI) Body(tr("In Europa erlaubt Google das nur mit einem bezahlten Zugang und ab 18 Jahren."),Modifier.padding(top=8.dp))
    Spacer(Modifier.height(8.dp))
    SwitchRow(tr("Regeln des Anbieters gelesen"),value.permitted,sub=tr("Mindestalter und Umgang mit deinen Texten")) { value=value.copy(permitted=it) }
    FineLine()
    SwitchRow(tr("Frühere Einträge mitsenden"),value.history,sub=tr("Bis zu vier, damit die Fragen besser passen")) { if(done) vm.saveProvider(saved.copy(history=it)) else value=value.copy(history=it) }
    if(easy) {
        FineLine()
        RowLink(tr("Mehr einstellen"),arrow=if(more) "up" else "down") { more=!more }
        if(more) ModelName()
    }
    val valid=address && next.permitted && next.model.isNotBlank() && (!easy || next.key.isNotBlank())
    if(vm.connectionStatus.isNotBlank()) Body(vm.connectionStatus,Modifier.padding(top=12.dp).semantics { liveRegion=LiveRegionMode.Polite },color=Ink)
    GlassAction(if(done) tr("Verbunden") else tr("Verbinden"),Modifier.fillMaxWidth().padding(top=14.dp),if(done) "check" else null,tint=.2f,enabled=valid && !done && !vm.waiting) { vm.connectProvider(next) }
    Body(tr("Höchstens %s Mal am Tag.",AI_PER_DAY),Modifier.padding(top=12.dp,bottom=8.dp))
    AiReport(vm,vm.aiSaid)
    HelpLine(Modifier.padding(top=8.dp))
}

// ---- Über Still ------------------------------------------------------------------------------------

@Composable private fun About() {
    Title(tr("Über Still"),Modifier.padding(top=8.dp,bottom=10.dp))
    Body(tr("Version %s",BuildConfig.VERSION_NAME),color=Ink)
    val sheets=LocalSheets.current; val context=LocalContext.current
    Spacer(Modifier.height(10.dp))
    RowLink(tr("Datenschutzerklärung"),color=opened(tr("Datenschutzerklärung"))) { sheets.show(tr("Datenschutzerklärung")) { PrivacyPolicy() } }
    if(BuildConfig.OWNER_MAIL.isNotBlank()) RowLink(tr("Schreib uns"),BuildConfig.OWNER_MAIL,line=true) { runCatching { context.startActivity(android.content.Intent(android.content.Intent.ACTION_SENDTO,Uri.parse("mailto:"+BuildConfig.OWNER_MAIL))) } }
    RowLink(tr("Quellcode"),"GitHub",line=true) { context.browse(SOURCE) }
    if(BuildConfig.OWNER.isNotBlank()) { Section(tr("Impressum")); Body(BuildConfig.OWNER+"\n"+BuildConfig.OWNER_ADDRESS,color=Ink) }
    Section(tr("Wenn es dir nicht gut geht")); HelpLine()
    Section(tr("Womit Still gebaut ist"))
    Licences()
}
@Composable private fun Licences() {
    val context=LocalContext.current
    val texts by produceState(emptyList<Pair<String,String>>()) { value=withContext(Dispatchers.IO) { context.assets.list("").orEmpty().filter { it.endsWith(".txt") }.map { it.removeSuffix(".txt").replace("-OFL"," (OFL)") to context.assets.open(it).bufferedReader().use { r -> r.readText() } } } }
    texts.forEach { (name,text) -> Text(name,Modifier.padding(top=14.dp,bottom=6.dp).semantics { heading() },color=Ink,style=Type.text(620)); Body(text.trim(),style=Type.small()) }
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
