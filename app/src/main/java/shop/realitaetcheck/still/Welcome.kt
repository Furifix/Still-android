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
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import java.time.LocalTime

private const val STEPS=6

/** Six short questions. Every answer changes something that can be seen at once: the light, the words, the first question. */
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun Welcome(vm: JournalModel,options: Options,now: LocalTime) {
    val context=LocalContext.current
    val look=LocalLook.current
    val feel=LocalHapticFeedback.current
    val keyboard=LocalSoftwareKeyboardController.current
    val scope=rememberCoroutineScope()
    var step by rememberSaveable { mutableIntStateOf(0) }
    var mood by rememberSaveable { mutableStateOf("") }
    var time by rememberSaveable { mutableStateOf("") }
    var tongues by rememberSaveable { mutableStateOf(false) }
    val pull=remember { androidx.compose.animation.core.Animatable(0f) }
    val p=vm.personal
    val permission=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    fun finish() {
        keyboard?.hide(); feel.performHapticFeedback(HapticFeedbackType.Confirm)
        if(time.isNotEmpty()) {
            val plan=ReminderPlan().let { it.copy(slots=it.slots.mapIndexed { i,s -> if(i==2) s.copy(time=time,enabled=true) else s }) }
            vm.option(Preference.reminders,plan.encode()); scheduleReminders(context,plan)
            if(Build.VERSION.SDK_INT>=33) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        vm.option(Preference.welcomed,true); vm.welcoming=false
    }
    fun go(to: Int) { keyboard?.hide(); if(to>=STEPS) finish() else if(to>=0) step=to }
    BackGesture(step>0,{ q,_ -> pull.snapTo(q) },{ pull.animateTo(0f,tween(180)) }) { step--; scope.launch { pull.animateTo(0f,tween(180)) } }
    val light=if(mood.isNotEmpty()) labsOf(p.colorOf(mood) ?: 6) else lightAt(now.hour*60+now.minute).labs()
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide=maxWidth>=720.dp && maxWidth>maxHeight*1.15f
        val low=maxHeight<480.dp
        val back=rememberBackdrop()
        LightPatch(light,.31f,Modifier.fillMaxSize(),radius=0.dp,crop=false,center=false,quiet=1f,into=back)
        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(horizontal=if(maxWidth>=600.dp) 40.dp else 22.dp),horizontalAlignment=Alignment.CenterHorizontally) {
            Row(Modifier.widthIn(max=1040.dp).fillMaxWidth().heightIn(min=if(low) 48.dp else 60.dp),verticalAlignment=Alignment.CenterVertically) {
                if(step>0) RoundButton("back",tr("Zurück"),back) { go(step-1) } else Spacer(Modifier.size(48.dp))
                Row(Modifier.weight(1f).semantics(mergeDescendants=true) { contentDescription=tr("Schritt %s von %s",step+1,STEPS) },horizontalArrangement=Arrangement.spacedBy(7.dp,Alignment.CenterHorizontally)) {
                    repeat(STEPS) { i -> Box(Modifier.size(if(i==step) 24.dp else 7.dp,7.dp).background(if(i<=step) Ink else Quiet,RoundedCornerShape(4.dp))) }
                }
                Box(Modifier.widthIn(min=48.dp)) { if(step in 1 until STEPS-1) TextAction(tr("Auslassen"),color=OnLight) { go(step+1) } }
            }
            AnimatedContent(step,Modifier.weight(1f).widthIn(max=1040.dp).fillMaxWidth().graphicsLayer { if(!look.calm) translationX=pull.value*80.dp.toPx(); alpha=1f-pull.value*.5f },transitionSpec={
                val on=if(targetState>initialState) 1 else -1
                if(look.calm) fadeIn(tween(160)) togetherWith fadeOut(tween(120)) else (slideInHorizontally(tween(360,easing=easeOut)) { it/4*on }+fadeIn(tween(260))) togetherWith (slideOutHorizontally(tween(300,easing=easeOut)) { -it/4*on }+fadeOut(tween(140)))
            },label="welcome") { at ->
                val name=p.called
                val title=when(at) {
                    0 -> tr("Schön, dass du da bist.")
                    1 -> if(name.isBlank()) tr("Was beschäftigt dich gerade?") else tr("%s, was beschäftigt dich gerade?",name)
                    2 -> tr("Wie erzählst du lieber?")
                    3 -> tr("Wann hast du einen Moment nur für dich?")
                    4 -> tr("Und wie geht es dir jetzt?")
                    else -> if(name.isBlank()) tr("Das hier gehört nur dir.") else tr("%s, das hier gehört nur dir.",name)
                }
                val text=when(at) {
                    0 -> tr("Still ist ein Ort für das, was vom Tag übrig bleibt. Ein paar Fragen, dann passt er zu dir.")
                    1 -> tr("Danach richten sich deine Fragen. Wähle, was passt, auch mehreres.")
                    2 -> tr("Beides geht immer. Dein Weg steht auf Heute vorn.")
                    3 -> tr("Still erinnert dich dann mit einer leisen Frage. Nie öfter.")
                    4 -> tr("Das Licht in Still folgt deiner Stimmung. Probier es aus.")
                    else -> tr("Alles, was du schreibst, wird auf diesem Gerät verschlüsselt. Wir können es nicht lesen und niemand sonst bekommt es von uns.")
                }
                val head: @Composable (Modifier)->Unit={ m -> Column(m) {
                    Title(title,size=if(wide || maxWidthOf(this@BoxWithConstraints)>=600.dp) 38 else 31)
                    Text(text,Modifier.padding(top=12.dp).widthIn(max=480.dp),color=OnLight,style=Type.text())
                } }
                val body: @Composable (Modifier)->Unit={ m -> Column(m) { when(at) {
                    0 -> {
                        Field(name,{ v -> vm.change { it.copy(called=v.take(40)) } },tr("Wie soll Still dich nennen?"),hint=tr("Hier tippen, wenn du magst"),help=tr("Bleibt auf diesem Gerät"),done={ go(1) })
                        RowLink(tr("Sprache"),languages[Tongue.code].orEmpty(),arrow=if(tongues) null else "down") { tongues=!tongues }
                        if(tongues) languages.forEach { (code,own) -> RowLink(own,line=true,chosen=code==Tongue.code) { vm.option(Preference.language,code); tongues=false } }
                    }
                    1 -> FlowRow(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) { themes.keys.forEach { t -> Pick(tr(t),t in p.themes) { vm.change { it.copy(themes=if(t in it.themes) it.themes-t else it.themes+t) } } } }
                    2 -> Column(verticalArrangement=Arrangement.spacedBy(12.dp)) {
                        Big("pen",tr("Ich schreibe"),tr("In Ruhe, mit den Fingern"),!p.speaks) { vm.change { it.copy(speaks=false) } }
                        Big("mic",tr("Ich spreche"),tr("Still schreibt mit und lässt Ähms weg"),p.speaks) { vm.change { it.copy(speaks=true) } }
                    }
                    3 -> Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
                        listOf("07:30" to tr("Morgens, bevor es losgeht"),"12:30" to tr("Mittags, zwischendurch"),"21:00" to tr("Abends, wenn es ruhig wird"),"" to tr("Lieber ohne Erinnerung")).forEach { (t,label) -> Big(if(t.isEmpty()) "close" else "clock",label,if(t.isEmpty()) "" else tr("%s Uhr",t),time==t) { time=t } }
                    }
                    4 -> {
                        FlowRow(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) { moods.forEachIndexed { i,m -> Pick(p.nameOf(m),m==mood,{ MoodDot(p.colorOf(m) ?: 6,.3f+.09f*i,26.dp) }) { mood=if(mood==m) "" else m } } }
                        Text(tr("Hell oder dunkel?"),Modifier.padding(top=24.dp),color=Ink,style=Type.text(620))
                        Words(listOf(tr("Wie das Handy"),tr("Hell"),tr("Dunkel")),options.theme,tr("Hell oder dunkel?"),onLight=true) { vm.option(Preference.theme,it) }
                    }
                    else -> {
                        listOf("lock" to tr("Verschlüsselt mit einem Schlüssel, der dieses Gerät nicht verlässt."),"shield" to tr("Kein Konto, keine Werbung, keine Auswertung."),"mic" to tr("Still speichert keine Tonaufnahmen."))
                            .forEach { (icon,line) -> Row(Modifier.padding(vertical=8.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) { Glyph(icon,size=21.dp); Text(line,Modifier.weight(1f),color=Ink,style=Type.text()) } }
                        val first=remember(p.themes) { tr(p.themes.flatMap { themes[it].orEmpty() }.ifEmpty { questions }.random()) }
                        Column(Modifier.padding(top=16.dp).fillMaxWidth().background(Recess.copy(alpha=.72f),RoundedCornerShape(26.dp)).padding(20.dp)) {
                            Text(if(p.themes.isEmpty()) tr("So könnte es anfangen") else tr("So könnte es anfangen, passend zu dir"),color=Muted,style=Type.small(620))
                            Text(first,Modifier.padding(top=6.dp),color=Ink,style=Type.quote())
                        }
                    }
                } } }
                if(wide) Row(Modifier.fillMaxSize(),horizontalArrangement=Arrangement.spacedBy(56.dp),verticalAlignment=Alignment.CenterVertically) {
                    head(Modifier.weight(1f).verticalScroll(rememberScrollState())); body(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical=12.dp))
                } else Column(Modifier.fillMaxSize().faded(0.dp,20.dp).verticalScroll(rememberScrollState()),horizontalAlignment=Alignment.CenterHorizontally) {
                    Column(Modifier.widthIn(max=560.dp).padding(top=if(low) 8.dp else 40.dp,bottom=24.dp)) { head(Modifier); Spacer(Modifier.height(26.dp)); body(Modifier) }
                }
            }
            GlassAction(when(step) { 0 -> tr("Los geht’s"); STEPS-1 -> tr("Still öffnen"); 1 -> if(p.themes.isEmpty()) tr("Von allem etwas") else tr("Weiter"); else -> tr("Weiter") },
                Modifier.padding(vertical=if(low) 8.dp else 18.dp).widthIn(max=480.dp).fillMaxWidth(),source=back,tint=.55f,height=if(low) 52.dp else 64.dp) { go(step+1) }
        }
    }
}
private fun maxWidthOf(scope: BoxWithConstraintsScope)=scope.maxWidth

@Composable private fun Pick(label: String,on: Boolean,lead: (@Composable ()->Unit)?=null,choose: ()->Unit) {
    val touch=remember { MutableInteractionSource() }
    val feel=LocalHapticFeedback.current
    Row(Modifier.heightIn(min=52.dp).pressable(touch,pressure(touch),26.dp).background(if(on) Ink else Recess.copy(alpha=.62f),RoundedCornerShape(26.dp))
        .clickable(touch,null,role=Role.Checkbox) { feel.performHapticFeedback(HapticFeedbackType.SegmentTick); choose() }.semantics { selected=on }.padding(horizontal=18.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        lead?.invoke()
        Text(label,color=if(on) Ground else Ink,style=Type.text(620))
    }
}
@Composable private fun Big(icon: String,title: String,text: String,on: Boolean,choose: ()->Unit) {
    val touch=remember { MutableInteractionSource() }
    val feel=LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth().heightIn(min=68.dp).pressable(touch,pressure(touch),24.dp).background(if(on) Ink else Recess.copy(alpha=.62f),RoundedCornerShape(24.dp))
        .clickable(touch,null,role=Role.RadioButton) { feel.performHapticFeedback(HapticFeedbackType.SegmentTick); choose() }.semantics { selected=on }.padding(horizontal=20.dp,vertical=12.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
        val shade=if(on) Ground else Ink
        Glyph(icon,color=shade,size=24.dp)
        Column(Modifier.weight(1f)) { Text(title,color=shade,style=Type.text(620)); if(text.isNotEmpty()) Text(text,color=if(on) Ground.copy(alpha=.8f) else OnLight,style=Type.note()) }
        if(on) Glyph("check",color=shade,size=20.dp)
    }
}
