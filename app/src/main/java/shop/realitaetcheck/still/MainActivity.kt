package shop.realitaetcheck.still

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity
import androidx.window.core.layout.WindowSizeClass
import kotlinx.coroutines.delay
import java.time.LocalDate

class MainActivity : FragmentActivity() {
    private val vm: JournalModel by viewModels()
    private var reminder by mutableIntStateOf(0)
    private var wentToBackground = false

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle=SystemBarStyle.dark(android.graphics.Color.BLACK)
        )
        window.isNavigationBarContrastEnforced=false
        if (!BuildConfig.DEBUG) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if(intent.action == "shop.realitaetcheck.still.REFLECT") reminder++
        setContent { MaterialTheme(colorScheme=inkScheme,typography=stillTypography) { StillApp(vm,reminder,::unlock) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if(intent.action == "shop.realitaetcheck.still.REFLECT") reminder++
    }

    override fun onStart() {
        super.onStart()
        if(wentToBackground && vm.options.value.lock) vm.unlocked=false
    }

    override fun onStop() {
        super.onStop()
        wentToBackground=!isChangingConfigurations
    }

    private fun unlock() {
        val authenticators=BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if(BiometricManager.from(this).canAuthenticate(authenticators)!=BiometricManager.BIOMETRIC_SUCCESS) {
            vm.message="Richte zuerst eine Geräte-PIN oder Biometrie ein."
            return
        }
        val prompt=BiometricPrompt(this,ContextCompat.getMainExecutor(this),object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { vm.unlocked=true }
        })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle("Still entsperren")
            .setAllowedAuthenticators(authenticators).build())
    }
}

private data class Destination(val id: String,val label: String)
private val destinations = listOf(Destination("today","Heute"),Destination("journal","Einträge"),Destination("reflections","Rückblick"))

@Composable
private fun StillApp(vm: JournalModel,reminder: Int,unlock: ()->Unit) {
    val context=LocalContext.current
    val opts by vm.options.collectAsState()
    val notes by vm.entries.collectAsState()
    val date by produceState(LocalDate.now()) { while(true) { delay(20_000); value=LocalDate.now() } }
    val screen=remember { mutableStateOf(IntSize.Zero) }
    val systemReduced=remember { Settings.Global.getFloat(context.contentResolver,Settings.Global.ANIMATOR_DURATION_SCALE,1f)==0f }
    val reduced=opts.reduced || systemReduced
    var voiceAtStart by rememberSaveable { mutableStateOf(false) }
    var autofocus by rememberSaveable { mutableStateOf(false) }
    var focus by rememberSaveable { mutableStateOf(false) }
    var selected by remember { mutableStateOf<Note?>(null) }
    var settingsBack by rememberSaveable { mutableStateOf("today") }
    val page=vm.page
    val ready=opts.loaded && (!opts.lock || vm.unlocked)
    val today=notes.filter { it.day==date.toString() }
    val question=questions[Math.floorMod(date.toEpochDay().toInt()-20811,questions.size)]
    val atmosphere=rememberAtmosphere(when {
        page=="write" -> vm.draft?.palette ?: opts.palette
        page=="journal" && selected!=null -> selected?.palette ?: opts.palette
        else -> opts.palette
    },reduced,page=="write" || page=="settings" || page=="reflections" || page=="journal" && selected!=null,opts.contrast,screen)
    val large=currentWindowAdaptiveInfo().windowSizeClass.isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_EXPANDED_LOWER_BOUND)
    val snackbar=remember { SnackbarHostState() }

    LaunchedEffect(vm.message) {
        val m=vm.message
        if(m.isNotBlank()) {
            snackbar.showSnackbar(m,duration=SnackbarDuration.Short)
            if(vm.message==m) vm.message=""
        }
    }

    var handledReminder by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(reminder,vm.storageReady,ready) {
        if(reminder!=handledReminder && vm.storageReady && ready) {
            handledReminder=reminder
            if (vm.page!="write") vm.start(Mode.GUIDED,opts.palette,question)
        }
    }
    fun begin(mode: Mode,voice: Boolean=false) {
        voiceAtStart=voice
        autofocus=!voice
        focus=false
        val existing = if (mode == Mode.GUIDED) today.firstOrNull { !it.completed } else null
        vm.start(existing?.mode ?: mode,opts.palette,question,existing)
    }
    fun back() {
        when {
            page=="write" -> vm.save(false)
            page=="settings" -> vm.navigate(settingsBack)
            page=="journal" && selected!=null -> selected=null
            else -> vm.navigate("today")
        }
    }
    BackHandler(ready && page!="today",::back)

    Box(Modifier.fillMaxSize().background(Paper).onSizeChanged { screen.value=it }) {
        Sky(atmosphere)
        if(!ready) {
            if(opts.loaded) Column(Modifier.align(Alignment.Center).padding(25.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                Glyph("lock",Modifier.size(29.dp),Gold)
                Spacer(Modifier.height(20.dp))
                Heading("Still",size=62)
                Spacer(Modifier.height(16.dp))
                Primary("Entsperren","lock",reduced=reduced,onClick=unlock)
            }
        } else {
            BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                val tablet=large && maxWidth>=780.dp && maxWidth>maxHeight
                val primary=page in destinations.map { it.id }
                val rail=tablet && primary
                Row(Modifier.fillMaxSize()) {
                    if(rail) Box(Modifier.width(110.dp).fillMaxHeight().padding(start=22.dp,end=12.dp),contentAlignment=Alignment.Center) {
                        Navigation(atmosphere,page,true,reduced) { if(it!="journal") selected=null; vm.navigate(it) }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        val showHeader = page!="write" && !(page=="journal" && selected!=null && !tablet)
                        if(showHeader) Row(Modifier.fillMaxWidth().padding(horizontal=if(tablet) 31.dp else 22.dp,vertical=5.dp),
                            verticalAlignment=Alignment.CenterVertically) {
                            if(page=="settings") IconAction("back","Zurück",onClick=::back)
                            else {
                                Glyph("orbit",Modifier.size(21.dp),Gold)
                                Spacer(Modifier.width(10.dp))
                            }
                            Text(if(page=="settings") "Einstellungen" else "Still",color=Ink,style=if(page=="today") headlineStyle(36,38) else headlineStyle(41,42))
                            Spacer(Modifier.weight(1f))
                            if(page!="settings") IconAction("settings","Einstellungen öffnen") {
                                settingsBack=page
                                vm.navigate("settings")
                            }
                        }
                        Box(Modifier.weight(1f).fillMaxWidth()) {
                            when(page) {
                                "today" -> Today(atmosphere,date,question,today,notes,tablet,reduced,vm.storageReady,
                                    recovered=vm.draft?.hasContent==true,onStart=::begin,onArchive={vm.navigate("journal")},
                                    onNote={selected=it; vm.navigate("journal")})
                                "journal" -> Archive(notes,selected?.let { s -> notes.find { it.id==s.id } },tablet,reduced,
                                    select={selected=it},edit={ autofocus=false; voiceAtStart=false; vm.start(it.mode,it.palette,it.question,it) },
                                    favorite={vm.updateEntry(it.copy(favorite=!it.favorite,updated=System.currentTimeMillis()))},
                                    delete={vm.delete(it); selected=null})
                                "reflections" -> Retrospective(notes,vm,tablet,reduced) { selected=it; vm.navigate("journal") }
                                "settings" -> PreferencesScreen(vm,opts,tablet)
                                "write" -> vm.draft?.let { note ->
                                    key(note.id) {
                                        Editor(atmosphere,note,vm,reduced,tablet,focus,autofocus,voiceAtStart,
                                            setFocus={focus=!focus}, consumeAuto={autofocus=false},consumeVoice={voiceAtStart=false},onBack=::back)
                                    }
                                }
                            }
                        }
                        if(primary && !rail && !(page=="journal" && selected!=null)) {
                            Navigation(atmosphere,page,false,reduced) {
                                if(it!="journal") selected=null
                                vm.navigate(it)
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(snackbar,Modifier.align(Alignment.BottomCenter).safeDrawingPadding().imePadding().padding(bottom=86.dp)) {
            Snackbar(containerColor=Color(0xFF23191E),contentColor=Ink) { Body(it.visuals.message,color=Ink) }
        }
    }
}

@Composable
private fun Navigation(a: Atmosphere,page: String,rail: Boolean,reduced: Boolean,go: (String)->Unit) {
    if(rail) Column(Modifier.width(75.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
        destinations.forEach { destination ->
            val chosen=destination.id==page
            val selectedAmount=animateFloatAsState(if(chosen) 1f else 0f,
                if(reduced) snap() else spring(.90f,360f),label="rail selection")
            Glass(a,Modifier.fillMaxWidth().height(64.dp),radius=18.dp,press=selectedAmount) {
                NavigationTab(destination,chosen,Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp)),false,go)
            }
        }
    } else Column(Modifier.fillMaxWidth().background(Paper),horizontalAlignment=Alignment.CenterHorizontally) {
        HorizontalDivider(color=Ink.copy(alpha=.12f))
        Row(Modifier.widthIn(max=520.dp).fillMaxWidth().padding(horizontal=10.dp),
            verticalAlignment=Alignment.CenterVertically) {
            destinations.forEach { destination ->
                NavigationTab(destination,destination.id==page,Modifier.weight(1f).heightIn(min=60.dp),true,go)
            }
        }
    }
}

@Composable
private fun NavigationTab(destination: Destination,chosen: Boolean,modifier: Modifier,showIndicator: Boolean,go: (String)->Unit) {
    val tint=if(chosen) Gold else Muted
    Column(modifier.clickable(role=Role.Tab) { go(destination.id) }
        .semantics(mergeDescendants=true) { selected=chosen }
        .padding(horizontal=4.dp,vertical=5.dp),
        horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
        if(showIndicator) Spacer(Modifier.size(13.dp,2.dp)
            .background(if(chosen) Gold else Color.Transparent,CircleShape))
        if(showIndicator) Spacer(Modifier.height(5.dp))
        Glyph(destination.id,Modifier.size(20.dp),tint)
        Spacer(Modifier.height(3.dp))
        Text(destination.label,color=if(chosen) Ink else Muted,style=textStyle(11,14,true),maxLines=2)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Today(
    a: Atmosphere,date: LocalDate,question: String,today: List<Note>,archive: List<Note>,tablet: Boolean,reduced: Boolean,
    enabled: Boolean,recovered: Boolean,onStart: (Mode,Boolean)->Unit,onArchive: ()->Unit,onNote: (Note)->Unit
) {
    val haptic=androidx.compose.ui.platform.LocalHapticFeedback.current
    var entered by remember { mutableStateOf(reduced) }
    LaunchedEffect(reduced) { entered=true }
    val rise by animateFloatAsState(if(entered || reduced) 0f else 15f,
        if(reduced) snap() else spring(.89f,135f),label="prompt rise")
    val reveal by animateFloatAsState(if(entered || reduced) 1f else .05f,
        tween(if(reduced) 0 else 420,easing=FastOutSlowInEasing),label="prompt opacity")
    fun start(mode: Mode,voice: Boolean=false) {
        haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.ContextClick)
        onStart(mode,voice)
    }
    Row(Modifier.fillMaxSize(),verticalAlignment=Alignment.CenterVertically) {
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight(),contentAlignment=Alignment.TopCenter) {
            val tall=maxHeight>=560.dp
            val height=maxHeight
            val width=maxWidth
            Column(Modifier.widthIn(max=if(tablet) 760.dp else 580.dp).fillMaxWidth()
                .verticalScroll(rememberScrollState()).heightIn(min=height)
                .padding(start=if(tablet) 62.dp else 26.dp,end=if(tablet) 60.dp else 26.dp,
                    top=if(tablet) 34.dp else if(tall) 60.dp else 19.dp,bottom=9.dp)) {
                Label(date.formatDe("EEEE, d. MMMM").uppercase(German),color=Gold)
                Spacer(Modifier.height(19.dp))
                val quoteSize=if(tablet) 87 else if(width>=380.dp) 58 else 51
                Text(question,Modifier.widthIn(max=if(tablet) 620.dp else 470.dp)
                    .graphicsLayer {
                        translationY=rise.dp.toPx()
                        alpha=reveal
                        val blur=(1f-reveal)*2.1.dp.toPx()
                        renderEffect=if(blur>.5f) BlurEffect(blur,blur,TileMode.Decal) else null
                    }.semantics { heading() },
                    color=Ink,style=headlineStyle(quoteSize,quoteSize-1).copy(lineBreak=androidx.compose.ui.text.style.LineBreak.Heading))
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                    if(today.any { it.completed }) Glyph("check",Modifier.size(15.dp),Gold)
                    else Box(Modifier.size(5.dp).background(Gold,CircleShape))
                    Body(when {
                        recovered -> "Entwurf vorhanden"
                        today.any { it.completed } -> "Heute festgehalten"
                        today.isNotEmpty() -> "Entwurf von heute"
                        else -> "Heute ist noch offen"
                    },size=13,color=Ink)
                }
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.height(if(tall || tablet) 54.dp else 22.dp))
                Column(Modifier.widthIn(max=485.dp)) {
                    Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                        WritingAction(a,if(recovered || today.any { !it.completed }) "Weiterschreiben" else "Eintrag beginnen",
                            Modifier.weight(1f),reduced,enabled) { start(Mode.GUIDED) }
                        LensAction(a,"mic","Mit Diktat beginnen",reduced,enabled=enabled) { start(Mode.GUIDED,true) }
                    }
                    Spacer(Modifier.height(4.dp))
                    FlowRow(horizontalArrangement=Arrangement.spacedBy(9.dp)) {
                        TextAction("Frei schreiben",enabled=enabled) { start(Mode.FREE) }
                        TextAction("Kurz innehalten",enabled=enabled) { start(Mode.QUICK) }
                    }
                }
            }
        }
        if(tablet) {
            Column(Modifier.width(312.dp).padding(end=24.dp,start=15.dp)) {
                Label("ZULETZT",color=Gold)
                Spacer(Modifier.height(14.dp))
                FineLine()
                if(archive.isEmpty()) {
                    Spacer(Modifier.height(17.dp))
                    Body("Hier erscheinen deine letzten Einträge.",Modifier.padding(end=25.dp))
                } else archive.take(3).forEach { n -> NoteRow(n) { onNote(n) } }
                Spacer(Modifier.height(10.dp))
                TextAction("Zu den Einträgen",icon="arrow",onClick=onArchive)
            }
        }
    }
}
