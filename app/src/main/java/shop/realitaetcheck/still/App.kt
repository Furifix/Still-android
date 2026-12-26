package shop.realitaetcheck.still

import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.rememberTextMeasurer
import android.content.*
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.*

private data class Destination(val id: String,val label: String)
private val destinations = listOf(Destination("today","Heute"),Destination("journal","Einträge"),Destination("dreams","Träume"))

/** Sizes that every page shares. */
@Immutable internal data class Frame(val width: Dp,val height: Dp,val top: Dp,val bottom: Dp,val left: Dp,val right: Dp,val wide: Boolean,val large: Boolean,val scale: Float) {
    val roomy get()=width>=600.dp
    val low get()=height<480.dp
    val margin get()=if(roomy) 32.dp else 20.dp
    /** On wide screens the destinations stand on black beside the light, as they stand below it on a phone. */
    val rail get()=if(wide) left+(if(roomy && !low) 104.dp else 84.dp) else 0.dp
    /** Where text begins inside the light. */
    val inset get()=if(roomy && !low) 32.dp else 20.dp
    /** Black around the light on wide screens. */
    val rim get()=if(!wide) 0.dp else if(low) 6.dp else 14.dp
    /** On wide screens the light keeps clear of the bars of the system, above and below. */
    val lintel get()=max(rim.value,top.value).dp
    val sill get()=max(rim.value,bottom.value).dp
    /** The same air on every side between the two actions and the edge of the light. */
    val hug get()=if(low) 10.dp else 14.dp
    /** So the corner of the light and the round end of an action share one centre. */
    val round get()=action/2+hug
    val bar get()=if(wide) 0.dp else 68.dp+bottom.coerceAtLeast(16.dp)
    val stack get()=scale>=1.5f && !wide
    val action get()=if(stack) 72.dp else if(low) 56.dp else 68.dp
    /** Right edge of the light on Heute, with the month beside it. */
    val aside get()=400.dp+right
    val stageEnd get()=if(wide && large) width-aside else if(wide) width-right-rim else width
    /** Where the light ends when a list stands beside it: the same line on all three tabs. */
    val half get()=if(large) stageEnd else rail+(stageEnd-rail)*.5f
    val gap get()=if(large) 36.dp else 24.dp
    /** From the lower edge of a wide screen to the two actions. */
    val lower get()=sill+hug
    val dockHome get()=(if(stack) action*2+10.dp else action)+hug+8.dp
    val editorAction get()=if(scale>=1.5f) 88.dp else if(low) 52.dp else 64.dp
}

/** Ambient flow, only while somebody can see it. */
@Composable internal fun Flowing(scene: Scene,active: Boolean) {
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    var awake by remember { mutableStateOf(false) }
    DisposableEffect(context,owner) {
        val power=context.getSystemService(PowerManager::class.java)
        fun check() { awake=owner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && !power.isPowerSaveMode }
        val observer=LifecycleEventObserver { _,_ -> check() }
        val receiver=object : BroadcastReceiver() { override fun onReceive(c: Context,i: Intent) = check() }
        owner.lifecycle.addObserver(observer)
        context.registerReceiver(receiver,IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED))
        check()
        onDispose { owner.lifecycle.removeObserver(observer); context.unregisterReceiver(receiver) }
    }
    if(awake && active) LaunchedEffect(Unit) {
        var last=0L
        while(true) withInfiniteAnimationFrameNanos { now ->
            if(last==0L) last=now
            // Thirty steps a second are plenty for something that takes a minute.
            if(now-last>=32_000_000L) { scene.time=(scene.time+((now-last)/1e9f).coerceAtMost(.05f))%3600f; last=now }
        }
    }
}

@Composable
internal fun StillApp(vm: JournalModel,reminder: Int,shortcuts: Shortcuts,unlock: ()->Unit) {
    val context=LocalContext.current
    val options by vm.options.collectAsStateWithLifecycle()
    val notes by vm.entries.collectAsStateWithLifecycle()
    val clock by produceState(Clock.now()) { while(true) { delay(20_000); value=Clock.now() } }
    val systemCalm=remember { Settings.Global.getFloat(context.contentResolver,Settings.Global.ANIMATOR_DURATION_SCALE,1f)==0f }
    val bright=options.theme==1 || options.theme==0 && !(Theme.held ?: isSystemInDarkTheme())
    if(options.loaded) { val want=if(bright) Bright else Dark; if(tone!==want) tone=want; Tongue.use(context,options.language) }
    LaunchedEffect(tone.bright) { (context as? android.app.Activity)?.window?.let { w -> androidx.core.view.WindowCompat.getInsetsController(w,w.decorView).run { isAppearanceLightStatusBars=tone.bright; isAppearanceLightNavigationBars=tone.bright } } }
    val look=Look(options.reduced || systemCalm,!options.still && !options.reduced && !systemCalm,options.contrast,options.grain*.4f,options.glass,bodySizes[options.body])
    val origin=remember { Origin() }
    val sheets=remember { Sheets(origin) }
    CompositionLocalProvider(LocalLook provides look,LocalSheets provides sheets,LocalOrigin provides origin) {
        if(options.loaded && options.bought) StillSubscribed(vm)
        LaunchedEffect(options.loaded,options.ear,Tongue.code) { if(options.loaded) vm.tuneVoice() }
        // Whether last night's dream is written down is known once the journal has been read. If that fails, the door opens anyway.
        LaunchedEffect(options.loaded) { if(options.loaded && vm.arrivals==0) { withTimeoutOrNull(1500) { snapshotFlow { vm.entriesReady }.first { it } }; vm.arrive(reminder>0) } }
        val room=when {
            !options.loaded -> ""
            options.lock && !vm.unlocked -> "locked"
            !options.welcomed && vm.entriesReady && vm.storageReady && notes.isEmpty() && vm.draft==null || vm.welcoming -> "welcome"
            // Whoever already has entries gets no questions, but still sees how Still works.
            vm.touring || !options.toured && (options.welcomed || vm.entriesReady && vm.storageReady) -> "tour"
            !options.welcomed && !vm.entriesReady || vm.arrivals==0 && options.byHour && clock.hour in MORNING_HOURS -> ""
            else -> "open"
        }
        // Keeps the room the system takes known from the first frame on, so no page jumps when it arrives.
        WindowInsets.safeDrawing.getTop(LocalDensity.current)
        AnimatedContent(room,Modifier.fillMaxSize().background(Ground),transitionSpec={
            // What is locked is gone at once.
            if(targetState=="locked" || initialState=="") EnterTransition.None togetherWith ExitTransition.None
            else fadeIn(tween(if(look.calm) 160 else 420,if(look.calm) 0 else 80)) togetherWith fadeOut(tween(if(look.calm) 120 else 200))
        },label="room") { at -> Box(Modifier.fillMaxSize()) { when(at) {
            "locked" -> Locked(clock.toLocalTime(),options,unlock)
            "welcome" -> Welcome(vm,options,clock.toLocalTime())
            "tour" -> Tour(vm,clock.toLocalTime())
            "open" -> Unlocked(vm,options,notes,clock.toLocalDate(),clock.toLocalTime(),reminder,shortcuts,sheets)
        } } }
    }
}

@Composable private fun Locked(now: LocalTime,options: Options,unlock: ()->Unit) {
    val back=rememberBackdrop()
    val light=if(options.automatic) lightAt(now.hour*60+now.minute).labs() else labsOf(options.palette)
    Box(Modifier.fillMaxSize()) {
        LightPatch(light,.81f,Modifier.fillMaxSize(),radius=0.dp,crop=false,center=false,quiet=1f,into=back)
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(20.dp),verticalArrangement=Arrangement.SpaceBetween) {
            Title(tr("Dein Journal ist gesperrt."),Modifier.padding(top=64.dp).widthIn(max=420.dp))
            GlassAction(tr("Entsperren"),Modifier.widthIn(max=420.dp).fillMaxWidth(),"lock",back,.5f,onClick=unlock)
        }
    }
}

@Composable
private fun Unlocked(vm: JournalModel,options: Options,notes: List<Note>,date: LocalDate,now: LocalTime,reminder: Int,shortcuts: Shortcuts,sheets: Sheets) {
    val origins=LocalOrigin.current
    val leaves=remember { Sheets(origins,pages=true) }
    val context=LocalContext.current
    val look=LocalLook.current
    val feel=LocalHapticFeedback.current
    val keyboard=LocalSoftwareKeyboardController.current
    val focus=LocalFocusManager.current
    val density=LocalDensity.current
    val scope=rememberCoroutineScope()
    val personal=vm.personal
    val page=vm.page
    val writing=page=="write"
    val scene=remember { Scene().apply { scope.launch {
        if(writing) open.snapTo(1f)
        if((if(writing) vm.editorReturn else page)!="today") home.snapTo(0f)
        if(page=="settings") settings.snapTo(1f)
    } } }
    val scribe=remember { Scribe(context,vm) }
    var settingsBack by rememberSaveable { mutableStateOf("today") }
    var settingsPage by rememberSaveable { mutableStateOf("") }
    var readingId by rememberSaveable { mutableStateOf<String?>(null) }
    var origin by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var dayFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var monthOpen by rememberSaveable { mutableStateOf(false) }
    val dreams by vm.dreams.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableStateOf(Mode.GUIDED) }
    var turned by rememberSaveable { mutableIntStateOf(0) }
    var focusMode by rememberSaveable { mutableStateOf(false) }

    // The page below the editor or the settings, and the last one that was not Heute.
    val base=when(page) { "write" -> vm.editorReturn; "settings" -> settingsBack; else -> page }
    var other by rememberSaveable { mutableStateOf(if(base=="today") "journal" else base) }
    if(base!="today" && other!=base) other=base

    val reading=notes.firstOrNull { it.id==readingId } ?: dreams.firstOrNull { it.id==readingId }
    var lastRead by remember { mutableStateOf<Note?>(null) }
    if(reading!=null) lastRead=reading
    var lastDraft by remember { mutableStateOf<Note?>(null) }
    vm.draft?.takeIf { writing }?.let { lastDraft=it }

    val daylight=lightAt(now.hour*60+now.minute)
    val ambient=if(options.automatic) daylight.labs() else labsOf(options.palette)
    val ambientPalette=if(options.automatic) (if(daylight.mix>.5f) daylight.to else daylight.from) else options.palette
    // Reading all dreams takes a moment. It happens aside, before anybody opens the page.
    LaunchedEffect(dreams,personal) { kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { again(dreams,personal) } }
    val today=notes.filter { it.day==date.toString() }
    val pool=personal.questions()
    val daily=tr(questionOf(pool,date,turned))
    val question=when(mode) { Mode.FREE -> tr("Schreib, was da ist."); Mode.QUICK -> tr("Wie geht es dir gerade?"); else -> daily }

    // Motion follows the page, never the other way round.
    LaunchedEffect(writing) { scene.open.enter(writing,look.of(Springs.action)) }
    LaunchedEffect(base) {
        val to=if(base=="today") 1f else 0f
        if(scene.home.value!=to) {
            // The new page is built while it is still invisible. Built during the fade it would swallow the fade.
            scene.home.snapTo(scene.home.value.coerceIn(.01f,.99f))
            repeat(2) { withFrameNanos {} }
            scene.home.animateTo(to,tween(if(look.calm) 160 else 300,easing=LinearEasing))
        }
    }
    var beside by remember { mutableStateOf(other) }
    LaunchedEffect(other) {
        if(other!=beside) {
            if(scene.home.value<.4f) scene.swap.animateTo(0f,tween(110,easing=LinearEasing)) else scene.swap.snapTo(0f)
            beside=other
            repeat(2) { withFrameNanos {} }
        }
        scene.swap.animateTo(1f,tween(if(look.calm) 120 else 200,easing=LinearOutSlowInEasing))
    }
    LaunchedEffect(Unit) { scene.dawn.animateTo(1f,tween(if(look.calm) 160 else 1500,easing=CubicBezierEasing(.2f,.6f,.2f,1f))) }
    // The light sinks behind the calendar in its own slow time, however fast the finger was.
    LaunchedEffect(look.calm) {
        var last=0L
        snapshotFlow { scene.month.value.coerceIn(0f,1f) }.collectLatest { m ->
            if(look.calm) scene.dusk.snapTo(m)
            else while(abs(m-scene.dusk.value)>.002f) withFrameNanos { now -> val dt=((now-last)/1e9f).coerceIn(0f,.05f); last=now; dt }
                .let { dt -> scene.dusk.snapTo(scene.dusk.value+(m-scene.dusk.value)*(1f-exp(-dt*2.4f))) }
        }
    }
    LaunchedEffect(scribe.recording) { scene.record.animateTo(if(scribe.recording) 1f else 0f,look.of(Springs.record)) }
    LaunchedEffect(monthOpen) { scene.month.animateTo(if(monthOpen) 1f else 0f,look.of(Springs.day)) }
    LaunchedEffect(page=="settings") { scene.settings.enter(page=="settings",look.of(if(page=="settings") Springs.grow else Springs.shrink)) }
    LaunchedEffect(settingsPage.isNotEmpty()) { scene.sub.enter(settingsPage.isNotEmpty(),look.of(slideIn)) }
    LaunchedEffect(readingId!=null) { scene.day.enter(readingId!=null,look.of(Springs.day)) }

    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        vm.message=if(granted) tr("Mikrofon ist bereit. Tippe oder halte Sprechen.") else tr("Still darf das Mikrofon nicht nutzen.")
    }
    SideEffect {
        scribe.requestPermission={ permission.launch(Manifest.permission.RECORD_AUDIO) }
        scribe.hush={ keyboard?.hide() }
        scribe.offer={ sheets.show(tr("Still versteht dich selbst")) { close -> VoiceOffer(vm,{ close(); scribe.voice() },{ close(); scribe.voice() }) } }
        scribe.disclose={ sheets.show(tr("Spracheingabe vom Handy")) { close ->
            Body(tr("Dein Handy schreibt hier mit. Es kann deine Stimme an den Anbieter seiner Spracheingabe senden, zum Beispiel an Google."),style=Type.text())
            Spacer(Modifier.height(20.dp))
            GlassAction(tr("Einverstanden, los geht’s"),Modifier.fillMaxWidth(),"mic") { close(); scribe.agree() }
        } }
    }
    val owner=LocalLifecycleOwner.current
    DisposableEffect(owner,scribe) {
        val observer=LifecycleEventObserver { _,event -> if(event==Lifecycle.Event.ON_STOP) scribe.keep() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer); scribe.keep() }
    }
    vm.draft?.let { draft -> LaunchedEffect(draft.id,draft.body) { scribe.sync(draft) } }
    LaunchedEffect(writing,scribe.speakSoon,vm.draft?.id) {
        val draft=vm.draft
        if(writing && scribe.speakSoon && draft!=null) { scribe.speakSoon=false; scribe.sync(draft); scribe.voice() }
    }
    // The mood waits until the hand rests, so the light never flickers with every word.
    LaunchedEffect(vm.draft?.body,vm.draft?.mood,personal.recognise,writing) {
        val draft=vm.draft
        if(writing && draft!=null && personal.recognise && (draft.mood.isBlank() || draft.moodRead)) {
            delay(600)
            val found=readMood(draft.own).orEmpty()
            if(found!=draft.mood) vm.edit { it.copy(mood=found,moodRead=found.isNotEmpty()) }
        }
    }

    var dreamTurn by rememberSaveable { mutableIntStateOf(0) }
    val dreamQuestion=tr(dreamStarts[Math.floorMod(date.toEpochDay().toInt()+dreamTurn,dreamStarts.size)])
    var focusSoon by remember { mutableStateOf(false) }
    var pane0 by remember { mutableStateOf(false) }
    LaunchedEffect(writing) { if(writing) scribe.warm() }
    fun settings(from: String,chapter: String="") { scene.settingsFrom=origins.take(); settingsBack=from; settingsPage=chapter; if(chapter.isNotEmpty()) scope.launch { scene.sub.snapTo(1f) }; vm.navigate("settings") }
    fun begin(kind: Mode,voice: Boolean=false,soon: Boolean=false,day: LocalDate=date) {
        if(!vm.storageReady || vm.busy) return
        focusSoon=soon && !voice && kind!=Mode.QUICK
        scribe.speakSoon=voice
        focusMode=false
        val open=if(kind==Mode.DREAM) dreams.firstOrNull { it.day==day.toString() && !it.completed } else if(kind==Mode.GUIDED) notes.firstOrNull { it.day==day.toString() && !it.completed } else null
        vm.start(open?.mode ?: kind,ambientPalette,when { kind==Mode.QUICK -> ""; kind==Mode.DREAM -> dreamQuestion; day!=date -> tr(PAST_QUESTION); else -> question },open,day)
    }
    LaunchedEffect(vm.storageReady,vm.busy) { if(vm.storageReady && !vm.busy) vm.firstWords?.let { mood ->
        vm.firstWords=null; begin(Mode.GUIDED,voice=personal.speaks,soon=true)
        if(mood.isNotEmpty()) vm.edit { it.copy(mood=mood,palette=personal.colorOf(mood) ?: it.palette) }
    } }
    fun offerPro(reason: String) { sheets.show(tr("Still Pro")) { close -> ProSheet(vm,reason,close) } }
    fun leave() {
        if(scribe.recording) scribe.keep()
        scribe.speakSoon=false
        keyboard?.hide(); focus.clearFocus()
        vm.save(false)
    }
    fun finish() {
        val note=vm.draft ?: return
        if(vm.busy || !writing) return
        if(scribe.recording) scribe.keep()
        if(vm.draft?.hasContent!=true) return
        val read=vm.draft!!.let { d -> if(personal.recognise && (d.mood.isBlank() || d.moodRead)) readMood(d.own).orEmpty() else d.mood }
        val automatic=note.mood.isBlank() || note.moodRead
        vm.edit { d -> d.copy(mood=read,moodRead=automatic && read.isNotEmpty(),palette=if(d.ownColor) d.palette else personal.colorOf(read) ?: d.palette) }
        focus.clearFocus(); keyboard?.hide()
        feel.performHapticFeedback(HapticFeedbackType.Confirm)
        // The first entry shows what a reminder would be for. Before it the question would have come too early.
        val first=notes.isEmpty() && dreams.isEmpty()
        vm.save(true) { if(first) scope.launch {
            if(ReminderPlan.read(context.settingsStore.data.first()[Preference.reminders]).slots.any { it.enabled }) return@launch
            delay(1200); sheets.show(tr("Wann hast du einen Moment nur für dich?")) { close -> ReminderOffer(vm,close) }
        } }
    }
    fun open(note: Note,from: String) { origin=from; readingId=note.id; if(from=="") scene.windows.remove("/${note.day}") }
    fun edit(note: Note) { focusSoon=false; scribe.speakSoon=false; focusMode=false; vm.start(note.mode,note.palette,note.question,note) }
    fun tab(target: String) {
        if(target!="journal") { readingId=null; dayFilter=null; searching=false; query="" }
        if(target!=page) vm.navigate(target)
    }
    fun openDay(day: String,from: String) {
        val found=notes.filter { it.day==day }
        val then=LocalDate.parse(day)
        when {
            found.size==1 -> open(found.first(),from)
            found.size>1 -> { dayFilter=day; tab("journal") }
            !then.isAfter(date) -> begin(Mode.GUIDED,soon=true,day=then)
        }
    }
    fun holdDay(day: String) {
        val found=notes.filter { it.day==day }; val then=LocalDate.parse(day)
        if(then.isAfter(date)) return
        feel.performHapticFeedback(HapticFeedbackType.LongPress)
        if(found.size==1) sheets.entry(found.first(),::edit,{ vm.updateEntry(it.copy(favorite=!it.favorite,updated=System.currentTimeMillis())) },{ if(readingId==it.id) readingId=null; vm.delete(it) })
        else sheets.show(then.titleDe("EEEE, d. MMMM")) { close ->
            found.forEachIndexed { i,note -> RowLink(note.headline,line=i>0,leading={ MoodDot(personal.colorOf(note),seedOf(note.day),32.dp) }) { close(); if(pane0) tab("journal"); open(note,"") } }
            RowLink(if(found.isEmpty()) tr("Eintrag für diesen Tag schreiben") else tr("Noch einen Eintrag schreiben"),line=found.isNotEmpty(),leading={ Glyph("pen",color=Accent) },arrow=null) { close(); focusSoon=true; vm.start(Mode.GUIDED,ambientPalette,if(then==date) question else tr(PAST_QUESTION),null,then) }
        }
    }

    LaunchedEffect(vm.arrivals) { if(vm.arrivals>1 && !writing && page!="settings" && readingId==null && sheets.current==null && !searching && !scribe.recording) tab(vm.doorway()) }
    var handledReminder by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(reminder,vm.storageReady) {
        if(reminder!=handledReminder && vm.storageReady) { handledReminder=reminder; if(vm.page!="write") { if(shortcuts.dream) { shortcuts.dream=false; tab("dreams"); begin(Mode.DREAM,soon=true) } else begin(Mode.GUIDED) } }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val bars=WindowInsets.safeDrawing.exclude(WindowInsets.ime).asPaddingValues()
        val wide=maxWidth>=640.dp && maxWidth>maxHeight
        val frame=Frame(maxWidth,maxHeight,bars.calculateTopPadding(),bars.calculateBottomPadding(),bars.calculateLeftPadding(LayoutDirection.Ltr),
            bars.calculateRightPadding(LayoutDirection.Ltr),wide,maxWidth>=1000.dp && maxHeight>=560.dp,density.fontScale)
        val pane=frame.wide && frame.width>=840.dp
        SideEffect { pane0=pane }
        val ime=WindowInsets.ime
        val stage=rememberBackdrop()
        val light=rememberLight(); val headLight=rememberLight()
        val draft=if(writing) vm.draft else lastDraft
        val moodPalette=draft?.let { if(it.ownColor) it.palette else personal.colorOf(it.mood) }
        val labs=animateLabs(if(writing && moodPalette!=null) labsOf(moodPalette) else ambient,look.calm)
        val level=scribe.speech.levels.lastOrNull() ?: 0f
        val voice=animateFloatAsState(if(!scribe.speech.active) 0f else if(look.calm) .35f else .30f+level*.70f,Springs.voice,label="voice")
        val seed by animateFloatAsState(if(draft?.mode==Mode.QUICK && writing) .47f else .81f,snap(),label="seed")
        // Over the settings nobody sees the light flow, and every step of it would draw their pages again.
        Flowing(scene,look.flow && page!="settings")
        val glow=remember(labs) { Ambient(labs) { scene.time } }

        val under=Modifier.graphicsLayer {
            val s=scene.settings.value
            alpha=if(s>=.999f) 0f else 1f-.6f*smooth(.1f,.8f,s)
        }.then(if(page=="settings" || sheets.current!=null) Modifier.clearAndSetSemantics {} else Modifier)
        CompositionLocalProvider(LocalAmbient provides glow) {
        Box(under.fillMaxSize()) {
            Spacer(Modifier.fillMaxSize().backdrop(stage) {
                if(scene.settings.value>=.999f) return@backdrop
                val c=scene.open.value; val cc=c.coerceIn(0f,1f); val h=scene.home.value; val r=scene.record.value.coerceIn(0f,1f); val m=scene.dusk.value.coerceIn(0f,1f)
                val floor=size.height-ime.getBottom(this)
                val bottom=mix(size.height-(if(frame.wide) frame.sill else frame.bar).toPx(),floor,cc)
                val right=mix(frame.stageEnd.toPx(),size.width,cc)
                val radius=frame.round.toPx()*(1f-cc)
                val rise=scene.dawn.value
                val target=mix(.42f,.34f,r)
                val strength=mix(h*(1f-.1f*m)*(beneath(scene.day.value))*mix(.35f,1f,rise),.95f,cc)
                // The opened calendar pushes the light down, so the question below it keeps a dark ground.
                val sink=mix(if(base=="today" || cc<=.001f) max(.3f*m,.55f*(1f-rise)) else .92f,target,cc)
                val left=mix(frame.rail.toPx(),0f,cc)
                val above=if(frame.wide) mix(frame.lintel.toPx(),0f,cc) else -44.dp.toPx()
                val chip=if(cc>.9f && r<.1f) scene.chip else Rect.Zero
                // Einträge keeps a last glow of the same light at its head. Träume has a light of its own.
                val rest=(if(beside=="dreams" || pane && notes.isNotEmpty()) 0f else 1f)*(1f-h)*(1f-cc)*scene.swap.value*beneath(scene.day.value)
                if(rest>.01f) glowAtHead(headLight,labs.value,scene.time,rest,look)
                light(Rect(left,above,right,bottom),Beam(labs.value,seed,strength,sink,voice=voice.value*r,time=scene.time,grain=look.grain,top=if(frame.wide) radius else 0f,bottom=radius,bed=chip,contrast=look.contrast))
                // Whatever way the light takes, the question keeps a calm ground.
                val calm=h*(1f-cc)*(1f-m)
                if(calm>.01f) drawRect(Brush.verticalGradient(0f to Ground.copy(alpha=.30f*calm),.6f to Ground.copy(alpha=.30f*calm),1f to Color.Transparent,startY=0f,endY=size.height*.56f),Offset(max(left,0f),max(above,0f)),Size(right-max(left,0f),size.height*.56f))
            })

            // Pages below the editor
            val covered: ()->Float={ leaving(scene.open.value)*(if(pane && lastRead?.dream!=true) 1f else beneath(scene.day.value)) }
            if(whileVisible(covered)) Box(Modifier.fillMaxSize().seen(covered).then(if(writing || reading!=null && (!pane || reading.dream)) Modifier.clearAndSetSemantics {} else Modifier)) {
                if(whileVisible { scene.home.value }) Box(Modifier.fillMaxSize().graphicsLayer { alpha=coming(scene.home.value); if(!look.calm) translationY=-18.dp.toPx()*scene.open.value }) {
                    Today(scene,frame,stage,date,now,question,mode,{ mode=it },notes,personal,active=base=="today" && !writing,monthOpen,{ monthOpen=it },holdDay=::holdDay,
                        dreamt=if(now.hour in MORNING_HOURS && dreams.none { it.day==date.toString() }) ({ begin(Mode.DREAM,soon=true) }) else null,
                        turn={ turned+=it; mode=Mode.GUIDED },write={ begin(mode,soon=true) },openDay={ openDay(it,"today"); if(pane && readingId!=null) tab("journal") },open={ open(it,""); if(pane) tab("journal") },
                        settings={ chapter -> settings("today",chapter) })
                }
                if(whileVisible { 1f-scene.home.value }) Box(Modifier.fillMaxSize().seen { parting(scene.home.value)*scene.swap.value }) {
                    key(beside) {
                        if(beside=="journal") Archive(scene,frame,stage,notes,personal,date,searching,{ searching=it; if(!it) query="" },query,{ query=it },dayFilter,{ dayFilter=it },
                            if(pane) reading else null,pane,vm=vm,holdDay=::holdDay,openDay={ day -> openDay(day,"journal") },open={ open(it,if(searching) "" else "journal") },edit=::edit,
                            favorite={ vm.updateEntry(it.copy(favorite=!it.favorite,updated=System.currentTimeMillis())) },
                            delete={ readingId=null; vm.delete(it) },write={ begin(Mode.GUIDED,soon=true) },settings={ settings("journal",it) })
                        else Dreams(frame,dreams,personal,date,dreamQuestion,base=="dreams" && !writing && reading==null,vm.storageReady && !vm.busy,turn={ dreamTurn+=it },write={ begin(Mode.DREAM,soon=true) },speak={ begin(Mode.DREAM,voice=true) },open={ if(it.completed) open(it,"") else edit(it) },
                            hold={ held -> feel.performHapticFeedback(HapticFeedbackType.LongPress); sheets.entry(held,::edit,{ vm.updateEntry(it.copy(favorite=!it.favorite,updated=System.currentTimeMillis())) },{ vm.delete(it) }) },settings={ settings("dreams",it) })
                    }
                }
                Navigation(frame,base,Modifier.graphicsLayer { if(!look.calm) translationY=20.dp.toPx()*scene.open.value },::tab)
            }

            // One entry, grown out of its day
            val shown=reading ?: lastRead
            if(shown!=null && (!pane || shown.dream) && whileVisible { scene.day.value }) Reader(scene,frame,shown,personal,if(shown.dream) dreams else notes,origin,Modifier.seen { leaving(scene.open.value) },active=reading!=null && !writing,
                close={ readingId=null },edit={ edit(shown) },favorite={ vm.updateEntry(shown.copy(favorite=!shown.favorite,updated=System.currentTimeMillis())) },
                delete={ readingId=null; vm.delete(shown) },turn={ readingId=it.id },
                below=if(shown.dream) ({ Reading(shown,dreams,personal,vm,options.pro,::offerPro) { settings("dreams","companion") } }) else if(shown.reflection.isNotBlank()) ({ AiFoot(vm,shown.reflection) }) else null)

            if(draft!=null && whileVisible { scene.open.value }) Editor(scene,frame,stage,draft,vm,scribe,writing,focusMode,{ focusMode=!focusMode },focusSoon,{ focusSoon=false },options,::offerPro,::leave)
            QuestionMorph(scene,frame,base=="today",writing)
            Dock(scene,frame,stage,base,writing,reading!=null,draft,date,personal.speaks,scribe,vm.storageReady && !vm.busy,vm.draft?.hasContent==true || mode==Mode.GUIDED && today.any { !it.completed },ime,
                write={ feel.performHapticFeedback(HapticFeedbackType.ContextClick); begin(mode,soon=true) },finish=::finish,speak={ begin(mode,voice=true) })
        }

        // Settings, their pages, and what each back gesture reveals
        if(whileVisible { scene.settings.value }) SettingsLayer(scene,frame,vm,options,ambient,leaves,settingsPage,{ settingsPage=it },
            Modifier.then(if(sheets.current!=null) Modifier.clearAndSetSemantics {} else Modifier)) { settingsPage=""; vm.navigate(settingsBack) }

        Notice(vm,frame,writing,base,ime)

        // Back, from the outermost page to the innermost. Exactly one of these is on at a time.
        val free=sheets.current==null
        val top=page!="write" && page!="settings" && free
        val journalBusy=base=="journal" && (searching || dayFilter!=null)
        val inReader=readingId!=null && (!pane || reading?.dream==true)
        BackGesture(top && base!="today" && !inReader && !journalBusy,{ p,_ -> scene.home.snapTo(p*.8f) },{ scene.home.animateTo(0f,tween(180)) }) { tab("today") }
        BackGesture(top && !inReader && journalBusy,{ _,_ -> },{}) { if(searching) { searching=false; query="" } else dayFilter=null }
        BackGesture(top && base=="today" && !inReader && monthOpen,{ p,_ -> scene.month.snapTo(1f-.8f*p) },{ scene.month.animateTo(1f,look.of(Springs.day)) }) { monthOpen=false }
        BackGesture(top && inReader,{ p,_ -> scene.day.snapTo(1f-.72f*p) },{ scene.day.animateTo(1f,look.of(Springs.day)) }) { readingId=null }
        BackGesture(page=="settings" && free && leaves.current==null && (settingsPage.isEmpty() || pane),{ p,_ -> scene.settings.snapTo(1f-.3f*p) },
            { scene.settings.animateTo(1f,look.of(Springs.grow)) }) { settingsPage=""; vm.navigate(settingsBack) }
        BackGesture(page=="settings" && free && leaves.current==null && settingsPage.isNotEmpty() && !pane,{ p,_ -> scene.sub.snapTo(1f-.5f*p) },
            { scene.sub.animateTo(1f,look.of(slideIn)) }) { settingsPage="" }
        BackGesture(writing && free && !scribe.recording,{ p,_ -> keyboard?.hide(); scene.open.snapTo(1f-.78f*p) },{ scene.open.animateTo(1f,look.of(Springs.action)) }) { leave() }
        BackGesture(writing && free && scribe.recording,{ p,_ -> scene.record.snapTo(1f-.8f*p) },{ scene.record.animateTo(1f,look.of(Springs.record)) }) { scribe.keep() }
        SheetHost(sheets,frame.wide)
        }

        SideEffect {
            shortcuts.new={ if(page!="write") begin(Mode.FREE,soon=true) }
            shortcuts.search={ if(page!="write") { tab("journal"); readingId=null; searching=true } }
            shortcuts.finish=if(writing) ::finish else null
            shortcuts.neighbour=if(reading!=null && page!="write" && page!="settings" && !searching) { step -> neighbour(notes,reading,step)?.let { readingId=it.id } } else null
        }
    }
}

/** A pool of light behind the head of a black page, dark enough for every title. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.glowAtHead(light: androidx.compose.ui.graphics.drawscope.DrawScope.(Rect,Beam)->Unit,labs: Labs,time: Float,level: Float,look: Look) {
    val h=260.dp.toPx()
    light(Rect(0f,-60.dp.toPx(),size.width,h),Beam(labs,.31f,.60f*level,sink=0f,quiet=.7f,time=time,grain=look.grain,contrast=look.contrast))
    drawRect(Brush.verticalGradient(0f to Ground.copy(alpha=.30f),.35f to Ground.copy(alpha=.58f),1f to Ground,startY=0f,endY=h),size=Size(size.width,h+1f))
}

/** Earlier entries lie to the left, as in a calendar. */
internal fun neighbour(notes: List<Note>,note: Note,step: Int): Note? {
    val index=notes.indexOfFirst { it.id==note.id }
    return if(index<0) null else notes.getOrNull(index-step)
}

@Composable private fun Navigation(frame: Frame,page: String,modifier: Modifier,go: (String)->Unit) {
    val feel=LocalHapticFeedback.current
    fun choose(id: String) { if(id!=page) feel.performHapticFeedback(HapticFeedbackType.SegmentTick); go(id) }
    Box(modifier.fillMaxSize()) {
        if(frame.wide) Column(Modifier.align(Alignment.CenterStart).padding(start=frame.left).width(frame.rail-frame.left).selectableGroup(),verticalArrangement=Arrangement.spacedBy(if(frame.low) 4.dp else 20.dp)) {
            destinations.forEach { d ->
                val on=d.id==page
                val touch=remember { MutableInteractionSource() }
                Column(Modifier.fillMaxWidth().height(68.dp).pressable(touch,pressure(touch),20.dp).selectable(on,touch,null,role=Role.Tab) { choose(d.id) },
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp,Alignment.CenterVertically)) { Destination(d,on) }
            }
        } else Row(Modifier.align(Alignment.BottomCenter).padding(bottom=frame.bottom.coerceAtLeast(16.dp)).widthIn(max=560.dp).fillMaxWidth().padding(horizontal=20.dp).selectableGroup()) {
            destinations.forEach { d ->
                val on=d.id==page
                Column(Modifier.weight(1f).height(68.dp).selectable(on,remember { MutableInteractionSource() },null,role=Role.Tab) { choose(d.id) },
                    horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(5.dp,Alignment.CenterVertically)) { Destination(d,on) }
            }
        }
    }
}
@Composable private fun Destination(d: Destination,on: Boolean) {
    val shade by animateColorAsState(if(on) Ink else if(LocalLook.current.contrast) Muted else tone.destination,tween(200),label="destination")
    Glyph(d.id,color=shade,size=25.dp)
    // Navigation labels stop growing at 1.3, the bar keeps its place.
    val d2=LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d2.density,min(d2.fontScale,1.3f))) { Text(tr(d.label),color=shade,style=Type.small(if(on) 620 else 550),maxLines=1) }
}

/** Two glass actions that change their work, never their place in the hand. */
@Composable private fun Dock(
    scene: Scene,frame: Frame,stage: Backdrop,base: String,writing: Boolean,reading: Boolean,draft: Note?,date: LocalDate,speaks: Boolean,scribe: Scribe,ready: Boolean,unfinished: Boolean,ime: WindowInsets,
    write: ()->Unit,finish: ()->Unit,speak: ()->Unit
) {
    val density=LocalDensity.current
    val height=with(density) { frame.height.toPx() }; val width=with(density) { frame.width.toPx() }
    val homeWidth=with(density) { (frame.stageEnd-frame.rail-frame.hug*2).toPx() }
    val editorWidth=with(density) { min(frame.width.toPx()-2*frame.margin.toPx(),if(frame.roomy) 576.dp.toPx() else 560.dp.toPx()) }
    val first=if(unfinished) tr("Weiterschreiben") else tr("Schreiben")
    val homeWords=wordsOf(first,tr("Sprechen"),homeWidth-with(density) { 10.dp.toPx() },frame.stack)
    val voiceWords=wordsOf(tr("Verwerfen"),tr("Übernehmen"),editorWidth-with(density) { 12.dp.toPx() },false)
    val done=if(draft?.dream==true) tr("Traum festhalten") else if(draft!=null && draft.day!=date.toString()) tr("Tag festhalten") else tr("Für heute fertig")
    val doneWords=wordsOf(done,"",editorWidth-with(density) { 12.dp.toPx()+frame.editorAction.toPx() },true)
    fun rects(): Pair<Rect,Rect> = with(density) {
        val c=scene.open.value; val r=scene.record.value
        val x0=(frame.rail+frame.hug).toPx()
        val w0=homeWidth
        val h0=frame.action.toPx(); val gap0=10.dp.toPx()
        val y0=height-frame.bar.toPx()-(if(frame.wide) frame.lower else frame.hug).toPx()-h0
        val a0: Rect; val b0: Rect
        if(frame.stack) { a0=Rect(Offset(x0,y0-h0-gap0),Size(w0,h0)); b0=Rect(Offset(x0,y0),Size(w0,h0)) }
        else { val first=homeWords.first; a0=Rect(Offset(x0,y0),Size(first,h0)); b0=Rect(Offset(x0+first+gap0,y0),Size(w0-first-gap0,h0)) }
        val w1=editorWidth
        val x1=(frame.width.toPx()-w1)/2; val h1=frame.editorAction.toPx(); val gap1=12.dp.toPx()
        val lift=ime.getBottom(this)
        val y1=height-max(lift+16.dp.toPx(),max(frame.bottom.toPx(),12.dp.toPx())+12.dp.toPx())-h1
        val second=mix(h1,max(w1-gap1-voiceWords.first,voiceWords.last),r)
        val a1=Rect(Offset(x1,y1),Size(w1-gap1-second,h1)); val b1=Rect(Offset(x1+w1-second,y1),Size(second,h1))
        fun blend(p: Rect,q: Rect)=Rect(mix(p.left,q.left,c),mix(p.top,q.top,c),mix(p.right,q.right,c),mix(p.bottom,q.bottom,c))
        blend(a0,a1) to blend(b0,b1)
    }
    if(!writing && !whileVisible { max(coming(scene.home.value)*(1f-scene.day.value),scene.open.value) }) return
    val home: ()->Float={ leaving(scene.open.value) }
    val editor: ()->Float={ arriving(scene.open.value)*(1f-scene.record.value*2.2f) }
    val record: ()->Float={ arriving(scene.open.value)*(scene.record.value*1.8f-.8f) }
    val recording=scribe.recording && writing
    val canWrite=ready && (if(writing) draft?.hasContent==true || recording else !reading)
    val gone=if(!writing && (base!="today" || reading)) Modifier.clearAndSetSemantics {} else Modifier
    Box(Modifier.fillMaxSize().seen { max(scene.open.value,coming(scene.home.value)*beneath(scene.day.value)) }.then(gone)) {
        Action({ rects().first },stage,tint={ mix(if(speaks) .1f else .5f,mix(.45f,.1f,scene.record.value),scene.open.value) },
            label=if(recording) tr("Verwerfen") else if(writing) done else if(unfinished) tr("Weiterschreiben") else tr("Schreiben"),enabled=canWrite,
            tap={ if(recording) scribe.drop() else if(writing) finish() else write() }) {
            Face("pen",first,home,homeWords.size,ready)
            Face(null,done,editor,doneWords.size,draft?.hasContent==true)
            Face("close",tr("Verwerfen"),record,voiceWords.size,true)
        }
        var held by remember { mutableStateOf(false) }
        Action({ rects().second },stage,tint={ mix(if(speaks) .5f else .1f,mix(.1f,.5f,scene.record.value),scene.open.value) },
            label=if(recording) tr("Übernehmen") else if(writing) tr("Diktieren") else tr("Sprechen"),enabled=ready && (writing || !reading) && !scribe.speech.finishing,
            tap={ if(writing) scribe.voice() else speak() },
            hold={ held=true; if(writing) { if(!scribe.recording) scribe.voice() } else speak() },
            release={ if(held) { held=false; scribe.speakSoon=false; if(scribe.speech.active) scribe.speech.stop() } }) {
            Face("mic",tr("Sprechen"),home,homeWords.size,ready)
            Face("mic","",editor,17f,true)
            Face("check",tr("Übernehmen"),record,voiceWords.size,true)
        }
    }
}
/** The width of the left button, the most the right one may take for itself, and the one text size that both labels share. */
internal data class Labels(val first: Float,val last: Float,val size: Float)
/** Two buttons side by side always speak in the same size. When it gets tight both step down together, the wider word gets the wider button. */
@Composable private fun wordsOf(a: String,b: String,room: Float,apart: Boolean): Labels {
    val measure=rememberTextMeasurer(); val density=LocalDensity.current
    return remember(a,b,room,apart,density) {
        val around=with(density) { (22+9+2*12).dp.toPx() }
        fun need(word: String,size: Float)=if(word.isEmpty()) 0f else around+measure.measure(word,Type.text(620).copy(fontSize=size.sp),softWrap=false,maxLines=1).size.width
        var size=17f
        while(size>11f && (if(apart) max(need(a,size),need(b,size)) else need(a,size)+need(b,size))>room) size-=.5f
        val x=need(a,size); Labels(x+max(0f,room-x-need(b,size))/2,min(room*.55f,room-x),size)
    }
}
@Composable private fun Face(icon: String?,label: String,alpha: ()->Float,size: Float,enabled: Boolean) {
    if(!whileVisible(alpha)) return
    val shade=if(enabled) Ink else Dimmed
    // While the button is still growing or shrinking its words scale with it instead of being cut.
    Row(Modifier.fillMaxSize().seen(alpha).clearAndSetSemantics {}.layout { content,limits ->
        val words=content.measure(androidx.compose.ui.unit.Constraints(maxHeight=limits.maxHeight))
        val w=limits.maxWidth; val h=limits.maxHeight
        val fit=if(label.isEmpty()) 1f else ((w-20.dp.toPx())/words.width.coerceAtLeast(1)).coerceIn(.3f,1f)
        layout(w,h) { words.placeWithLayer((w-words.width)/2,(h-words.height)/2) { scaleX=fit; scaleY=fit } }
    },Arrangement.spacedBy(9.dp,Alignment.CenterHorizontally),Alignment.CenterVertically) {
        if(icon!=null) Glyph(icon,color=shade,size=22.dp)
        if(label.isNotEmpty()) Text(label,color=shade,style=Type.text(620).copy(fontSize=size.sp),maxLines=1,softWrap=false)
    }
}
@Composable private fun Action(rect: ()->Rect,stage: Backdrop,tint: ()->Float,label: String,enabled: Boolean,tap: ()->Unit,hold: (()->Unit)?=null,release: ()->Unit={},content: @Composable BoxScope.()->Unit) {
    val touch=remember { MutableInteractionSource() }
    val press=pressure(touch)
    val feel=LocalHapticFeedback.current
    val scope=rememberCoroutineScope()
    val place=rememberPlace()
    val onTap by rememberUpdatedState(tap); val onHold by rememberUpdatedState(hold); val onRelease by rememberUpdatedState(release); val on by rememberUpdatedState(enabled)
    // Steps are enough for the tint, the lens is rebuilt when it changes.
    val shade by remember { derivedStateOf { (tint()*24).roundToInt()/24f } }
    Box(Modifier.at(rect).place(place).pressable(touch,press,34.dp).glass(stage,44.dp,shade) { press.value }
        .focusable(enabled,touch)
        .semantics(mergeDescendants=true) {
            role=Role.Button; contentDescription=label
            if(enabled) onClick { onTap(); true } else disabled()
        }
        .onKeyActivate { if(on) onTap() }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down=awaitFirstDown(); down.consume()
                if(!on) return@awaitEachGesture
                val pressed=PressInteraction.Press(down.position)
                scope.launch { touch.emit(pressed) }
                var early=false
                val up=if(onHold==null) waitForUpOrCancellation().also { early=true } else withTimeoutOrNull(350) { waitForUpOrCancellation().also { early=true } }
                if(up!=null) { up.consume(); place.mark(); onTap() }
                else if(!early) {
                    feel.performHapticFeedback(HapticFeedbackType.LongPress)
                    onHold?.invoke()
                    while(true) { val e=awaitPointerEvent(); e.changes.forEach { it.consume() }; if(e.changes.none { it.pressed }) break }
                    onRelease()
                }
                scope.launch { touch.emit(PressInteraction.Release(pressed)) }
            }
        },content=content)
}
private fun Modifier.onKeyActivate(act: ()->Unit)=onKeyEvent {
    val hit=it.key==Key.Enter || it.key==Key.NumPadEnter || it.key==Key.DirectionCenter || it.key==Key.Spacebar
    if(hit && it.type==KeyEventType.KeyUp) act()
    hit
}

/** Says what happened, close to where it happened, and leaves on its own. */
@Composable private fun Notice(vm: JournalModel,frame: Frame,writing: Boolean,base: String,ime: WindowInsets) {
    var text by remember { mutableStateOf("") }
    LaunchedEffect(vm.message) {
        val m=vm.message
        if(m.isNotBlank()) { text=m; delay(if(m.length>60) 6000 else 3600); if(vm.message==m) vm.message="" }
    }
    val raise=if(writing) frame.editorAction+36.dp else if(base=="today" && vm.page=="today") frame.bar+frame.dockHome+12.dp else frame.bar+16.dp
    val calm=LocalLook.current.calm
    Box(Modifier.fillMaxSize().windowInsetsPadding(ime).padding(bottom=raise+(if(writing || frame.wide) frame.bottom else 0.dp),start=20.dp,end=20.dp),contentAlignment=Alignment.BottomCenter) {
        AnimatedVisibility(vm.message.isNotBlank(),enter=fadeIn(tween(200))+(if(calm) EnterTransition.None else slideInVertically(tween(260)) { it/3 }),exit=fadeOut(tween(180))) {
            Text(text,Modifier.widthIn(max=480.dp).floating(24.dp).padding(horizontal=20.dp,vertical=13.dp).semantics { liveRegion=LiveRegionMode.Polite },
                color=Ink,style=Type.note(550))
        }
    }
}
