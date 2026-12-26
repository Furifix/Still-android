package shop.realitaetcheck.still

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import java.time.LocalTime

private const val STEPS=4

/** One page of a guide: where one stands, a title with at most one line, something to do, and one way on. */
@Composable internal fun Guide(step: Int,steps: Int,light: Labs,title: (Int)->String,text: (Int)->String,next: String,skip: String?,onSkip: ()->Unit,go: (Int)->Unit,body: @Composable ColumnScope.(Int)->Unit) {
    val look=LocalLook.current
    val scope=rememberCoroutineScope()
    // The light flows here as it does in the rest of the app.
    val scene=remember { Scene() }; val tide=remember(scene) { { scene.time } }
    Flowing(scene,look.flow)
    val pull=remember { androidx.compose.animation.core.Animatable(0f) }
    BackGesture(step>0,{ q,_ -> pull.snapTo(q) },{ pull.animateTo(0f,tween(180)) }) { go(step-1); scope.launch { pull.animateTo(0f,tween(180)) } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide=maxWidth>=720.dp && maxWidth>maxHeight*1.15f
        val low=maxHeight<480.dp; val tight=maxHeight<720.dp; val large=maxWidth>=600.dp
        val back=rememberBackdrop()
        LightPatch(light,.31f,Modifier.fillMaxSize(),radius=0.dp,crop=false,center=false,quiet=1f,into=back,time=tide)
        CompositionLocalProvider(LocalTide provides tide) { Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=if(large) 40.dp else 22.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            val dots: @Composable ()->Unit={
                Row(Modifier.semantics(mergeDescendants=true) { contentDescription=tr("Schritt %s von %s",step+1,steps) },horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                    repeat(steps) { i ->
                        val wideness by androidx.compose.animation.core.animateFloatAsState(if(i==step) 24f else 7f,look.of(Springs.switch),label="dot")
                        Box(Modifier.size(wideness.dp,7.dp).background(if(i<=step) Ink else Quiet,RoundedCornerShape(4.dp)))
                    }
                }
            }
            Box(Modifier.widthIn(max=1040.dp).fillMaxWidth().heightIn(min=if(low) 48.dp else 60.dp)) {
                if(step>0) RoundButton("back",tr("Zurück"),back,Modifier.align(Alignment.CenterStart)) { go(step-1) }
                // With large letters the way out needs the room, so the dots take what is left of it.
                if(LocalDensity.current.fontScale>1.2f && skip!=null) Row(Modifier.align(Alignment.Center).fillMaxWidth().padding(start=if(step>0) 60.dp else 0.dp),verticalAlignment=Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { dots() }; TextAction(skip,color=OnLight,onClick=onSkip)
                } else {
                    Box(Modifier.align(Alignment.Center)) { dots() }
                    if(skip!=null) TextAction(skip,Modifier.align(Alignment.CenterEnd),color=OnLight,onClick=onSkip)
                }
            }
            AnimatedContent(step,Modifier.weight(1f).widthIn(max=1040.dp).fillMaxWidth().graphicsLayer { if(!look.calm) translationX=pull.value*80.dp.toPx(); alpha=1f-pull.value*.5f },transitionSpec={
                val on=if(targetState>initialState) 1 else -1
                if(look.calm) fadeIn(tween(160)) togetherWith fadeOut(tween(120)) else (slideInHorizontally(tween(360,easing=easeOut)) { it/4*on }+fadeIn(tween(260))) togetherWith (slideOutHorizontally(tween(300,easing=easeOut)) { -it/4*on }+fadeOut(tween(140)))
            },label="guide") { at ->
                val head: @Composable (Modifier)->Unit={ m -> Column(m) {
                    Title(title(at),size=if(large) 38 else 31)
                    val line=text(at)
                    if(line.isNotEmpty()) Text(line,Modifier.padding(top=12.dp).widthIn(max=480.dp),color=OnLight,style=Type.text())
                } }
                if(wide) Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(56.dp),verticalAlignment=Alignment.CenterVertically) {
                    head(Modifier.weight(1f).verticalScroll(rememberScrollState())); Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical=12.dp)) { body(at) }
                } else Column(Modifier.fillMaxSize().faded(0.dp,20.dp).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally) {
                    Column(Modifier.widthIn(max=560.dp).fillMaxWidth().padding(top=if(low) 8.dp else if(tight) 18.dp else 40.dp,bottom=24.dp)) { head(Modifier); Spacer(Modifier.height(26.dp)); body(at) }
                }
            }
            GlassAction(next,Modifier.padding(vertical=if(low) 8.dp else 18.dp).widthIn(max=480.dp).fillMaxWidth(),source=back,tint=.55f,height=if(low) 52.dp else 64.dp) { go(step+1) }
        } }
    }
}

/**
 * Four short questions, then how Still works ([Tour]), then the first sentence. Every answer changes something that can be seen at once.
 * Reminders are asked for after the first entry, when it is clear what they are for ([ReminderOffer]).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun Welcome(vm: JournalModel,options: Options,now: LocalTime) {
    val context=LocalContext.current
    val feel=LocalHapticFeedback.current
    val keyboard=LocalSoftwareKeyboardController.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var mood by rememberSaveable { mutableStateOf("") }
    var tongues by rememberSaveable { mutableStateOf(false) }
    val p=vm.personal
    val hears=remember { Voice.supported(context) }
    fun finish() {
        keyboard?.hide(); feel.performHapticFeedback(HapticFeedbackType.Confirm)
        vm.firstWords=mood; vm.touring=true
        vm.option(Preference.welcomed,true); vm.welcoming=false
    }
    fun go(to: Int) {
        keyboard?.hide()
        if(to>=STEPS) finish() else if(to>=0) step=to
    }
    val light=if(mood.isNotEmpty()) labsOf(p.colorOf(mood) ?: 6) else lightAt(now.hour*60+now.minute).labs()
    val name=p.called
    Guide(step,STEPS,light,{ when(it) {
        0 -> tr("Schön, dass du da bist.")
        1 -> if(name.isBlank()) tr("Was beschäftigt dich gerade?") else tr("%s, was beschäftigt dich gerade?",name)
        2 -> tr("Wie erzählst du lieber?")
        else -> tr("Und wie geht es dir jetzt?")
    } },{ when(it) {
        1 -> tr("Danach richten sich deine Fragen.")
        2 -> tr("Beides geht immer.")
        3 -> tr("Das Licht folgt deiner Stimmung.")
        else -> ""
    } },if(step==0) tr("Los geht’s") else if(step==1 && p.themes.isEmpty()) tr("Von allem etwas") else tr("Weiter"),
        if(step==0 || step==STEPS-1) null else tr("Auslassen"),{ go(step+1) },::go) { at -> when(at) {
        0 -> {
            Field(name,{ v -> vm.change { it.copy(called=v.take(40)) } },tr("Wie soll Still dich nennen?"),hint=tr("Hier tippen, wenn du magst"),done={ go(1) })
            RowLink(tr("Sprache"),languages[Tongue.code].orEmpty(),arrow=if(tongues) "up" else "down") { tongues=!tongues }
            AnimatedVisibility(tongues) { Column { languages.forEach { (code,own) -> RowLink(own,line=true,chosen=code==Tongue.code) { vm.option(Preference.language,code); tongues=false } } } }
        }
        1 -> FlowRow(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) { themes.keys.forEach { t -> Pick(tr(t),t in p.themes) { vm.change { it.copy(themes=if(t in it.themes) it.themes-t else it.themes+t) } } } }
        2 -> Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
            Big("pen",tr("Ich schreibe"),tr("In Ruhe, mit den Fingern"),!p.speaks) { vm.change { it.copy(speaks=false) } }
            Big("mic",tr("Ich spreche"),tr("Ähms lässt Still weg"),p.speaks) { vm.change { it.copy(speaks=true) } }
            if(hears) { PackLine(vm,Modifier.padding(top=8.dp)); if(!VoiceModel.ready) Body(tr("Kommt einmal von %s. Danach geht Sprechen ohne Internet.",VoiceModel.from),color=OnLight) }
        }
        else -> {
            FlowRow(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) { moods.forEachIndexed { i,m -> Pick(p.nameOf(m),m==mood,{ MoodDot(p.colorOf(m) ?: 6,.3f+.09f*i,26.dp) }) { mood=if(mood==m) "" else m } } }
            Text(tr("Hell oder dunkel?"),Modifier.padding(top=24.dp),color=Ink,style=Type.text(620))
            Words(listOf(tr("Dunkel"),tr("Hell")),if(tone.bright) 1 else 0,tr("Hell oder dunkel?"),onLight=true) { vm.option(Preference.theme,if(it==1) 1 else 2) }
        }
    } }
}

/** Comes once, after the first entry. */
@Composable internal fun ColumnScope.ReminderOffer(vm: JournalModel,close: ()->Unit) {
    val context=LocalContext.current; val feel=LocalHapticFeedback.current
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    Body(tr("Still erinnert dich dann leise."),Modifier.padding(bottom=14.dp),style=Type.text())
    Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
        listOf("07:30" to tr("Morgens, bevor es losgeht"),"12:30" to tr("Mittags, zwischendurch"),"21:00" to tr("Abends, wenn es ruhig wird")).forEach { (time,label) -> Big("clock",label,tr("%s Uhr",time),false) {
            val plan=ReminderPlan().let { it.copy(slots=it.slots.mapIndexed { i,s -> if(i==2) s.copy(time=time,enabled=true) else s }) }
            vm.option(Preference.reminders,plan.encode()); scheduleReminders(context,plan)
            if(Build.VERSION.SDK_INT>=33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            feel.performHapticFeedback(HapticFeedbackType.Confirm); close()
        } }
    }
    TextAction(tr("Lieber ohne Erinnerung"),Modifier.align(Alignment.CenterHorizontally).padding(top=8.dp),onClick=close)
}

/** How far the pack of the language is, in one quiet line. */
@Composable internal fun PackLine(vm: JournalModel,modifier: Modifier=Modifier) {
    val part=VoiceModel.progress; val all=VoiceModel.megabytes
    AnimatedContent(if(VoiceModel.ready) 2 else if(part!=null) 1 else 0,modifier,transitionSpec={ fadeIn(tween(220)) togetherWith fadeOut(tween(120)) },label="pack") { state -> when(state) {
        2 -> Row(Modifier.heightIn(min=48.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) { Glyph("check",size=18.dp); Text(tr("Dein Sprachpaket ist da."),color=Ink,style=Type.note(620)) }
        1 -> Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
            Column(Modifier.weight(1f).semantics(mergeDescendants=true) { progressBarRangeInfo=ProgressBarRangeInfo(part ?: 0f,0f..1f) },verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text(tr("Sprachpaket, %s von %s MB",((part ?: 1f)*all).toInt(),all),color=Ink,style=Type.note(550)); Meter(part ?: 1f)
            }
            TextAction(tr("Abbrechen"),color=OnLight) { vm.stopVoice() }
        }
        else -> TextAction(tr("Sprachpaket laden, %s MB",all),icon="mic") { vm.loadVoice() }
    } }
}
@Composable internal fun Meter(part: Float,modifier: Modifier=Modifier) {
    val at by androidx.compose.animation.core.animateFloatAsState(part.coerceIn(.02f,1f),LocalLook.current.of(Springs.day),label="meter")
    Box(modifier.fillMaxWidth().height(8.dp).background(Recess.copy(alpha=.72f),RoundedCornerShape(4.dp))) { Box(Modifier.fillMaxWidth(at.coerceIn(.02f,1f)).fillMaxHeight().background(Accent,RoundedCornerShape(4.dp))) }
}

@Composable private fun Pick(label: String,on: Boolean,lead: (@Composable ()->Unit)?=null,choose: ()->Unit) {
    val touch=remember { MutableInteractionSource() }
    val feel=LocalHapticFeedback.current
    val fill by animateColorAsState(if(on) Ink else Recess.copy(alpha=.62f),tween(200),label="fill")
    Row(Modifier.heightIn(min=52.dp).pressable(touch,pressure(touch),26.dp).background(fill,RoundedCornerShape(26.dp))
        .clickable(touch,null,role=Role.Checkbox) { feel.performHapticFeedback(HapticFeedbackType.SegmentTick); choose() }.semantics { selected=on }.padding(horizontal=18.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        lead?.invoke()
        Text(label,color=if(on) Ground else Ink,style=Type.text(620))
    }
}
@Composable private fun Big(icon: String,title: String,text: String,on: Boolean,choose: ()->Unit) {
    val touch=remember { MutableInteractionSource() }
    val feel=LocalHapticFeedback.current
    val fill by animateColorAsState(if(on) Ink else Recess.copy(alpha=.62f),tween(200),label="fill")
    Row(Modifier.fillMaxWidth().heightIn(min=68.dp).pressable(touch,pressure(touch),24.dp).background(fill,RoundedCornerShape(24.dp))
        .clickable(touch,null,role=Role.RadioButton) { feel.performHapticFeedback(HapticFeedbackType.SegmentTick); choose() }.semantics { selected=on }.padding(horizontal=20.dp,vertical=12.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
        val shade=if(on) Ground else Ink
        Glyph(icon,color=shade,size=24.dp)
        Column(Modifier.weight(1f)) { Text(title,color=shade,style=Type.text(620)); if(text.isNotEmpty()) Text(text,color=if(on) Ground.copy(alpha=.8f) else OnLight,style=Type.note()) }
        if(on) Glyph("check",color=shade,size=20.dp)
    }
}
