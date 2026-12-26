package shop.realitaetcheck.still

import android.graphics.Paint
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.*

internal fun headerOf(note: Note)=when {
    note.mode==Mode.QUICK -> tr("Wie geht es dir gerade?")
    note.question.isNotBlank() -> note.question
    else -> tr("Schreib, was da ist.")
}
/** Content dissolves at the edges of its window and is never cut. */
internal fun Modifier.faded(top: Dp,bottom: Dp)=graphicsLayer { compositingStrategy=CompositingStrategy.Offscreen }.drawWithContent {
    drawContent()
    if(top>0.dp) drawRect(Brush.verticalGradient(if(top>40.dp) listOf(Color.Transparent,Color.Transparent,Color.Black) else listOf(Color.Transparent,Color.Black),0f,top.toPx()),size=Size(size.width,top.toPx()),blendMode=BlendMode.DstIn)
    if(bottom>0.dp) drawRect(Brush.verticalGradient(listOf(Color.Black,Color.Transparent),size.height-bottom.toPx(),size.height),Offset(0f,size.height-bottom.toPx()),Size(size.width,bottom.toPx()),blendMode=BlendMode.DstIn)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun Editor(
    scene: Scene,frame: Frame,stage: Backdrop,note: Note,vm: JournalModel,scribe: Scribe,writing: Boolean,
    focus: Boolean,toggleFocus: ()->Unit,auto: Boolean,consumeAuto: ()->Unit,options: Options,offerPro: (String)->Unit,leave: ()->Unit
) {
    val look=LocalLook.current
    val sheets=LocalSheets.current
    val keyboard=LocalSoftwareKeyboardController.current
    val requester=remember { FocusRequester() }
    val scroll=rememberScrollState()
    val personal=vm.personal
    val speech=scribe.speech
    val recording=scribe.recording && writing
    val typing=WindowInsets.isImeVisible && writing
    val quick=note.mode==Mode.QUICK
    LaunchedEffect(typing) { scene.keys.animateTo(if(typing && frame.height<1000.dp) 1f else 0f,look.of(spring(1f,320f))) }
    LaunchedEffect(typing,note.id) { if(typing && note.own.isBlank()) { delay(340); scroll.animateScrollTo(0) } }
    LaunchedEffect(auto,note.id) {
        if(auto && writing) { delay(if(look.calm) 40 else 260); runCatching { requester.requestFocus() }; keyboard?.show(); consumeAuto() }
    }
    // A pull down on Heute opens this page, a push up past its end puts it away again. Never while the keyboard is up.
    val density=LocalDensity.current
    val scope=rememberCoroutineScope()
    val going by rememberUpdatedState(leave)
    val push=remember { object: NestedScrollConnection {
        var pushed=0f
        fun set(v: Float) { pushed=v; val p=(pushed/with(density) { 300.dp.toPx() }).coerceIn(0f,1f); scope.launch { scene.open.snapTo(1f-.5f*p) } }
        override fun onPreScroll(available: Offset,source: NestedScrollSource): Offset {
            if(pushed<=0f || available.y<=0) return Offset.Zero
            val used=min(available.y,pushed); set(pushed-used); return Offset(0f,used)
        }
        override fun onPostScroll(consumed: Offset,available: Offset,source: NestedScrollSource): Offset {
            if(available.y>=0 || source!=NestedScrollSource.UserInput) return Offset.Zero
            set(pushed-available.y); return Offset(0f,available.y)
        }
        override suspend fun onPreFling(available: Velocity): Velocity {
            if(pushed<=0f) return Velocity.Zero
            val far=with(density) { pushed>110.dp.toPx() && available.y<300.dp.toPx() }
            pushed=0f
            if(far) going() else scene.open.animateTo(1f,look.of(Springs.action))
            return available
        }
    } }
    var spoke by remember { mutableStateOf(false) }
    LaunchedEffect(recording) {
        if(recording) { spoke=true; scroll.animateScrollTo(0) }
        else if(spoke) { spoke=false; if(scribe.input.selection.end==scribe.input.text.length) scroll.animateScrollTo(scroll.maxValue) }
    }
    // Whoever stops for a while may be done. One more question then stands ready, and never insists.
    var nudge by remember(note.id) { mutableStateOf<String?>(null) }
    var further by remember(note.id) { mutableIntStateOf(0) }
    var quiet by remember(note.id) { mutableIntStateOf(0) }
    LaunchedEffect(note.body,recording,writing,options.nudge) {
        nudge=null
        if(options.nudge && writing && !recording && !quick && note.own.length>=40 && note.body.length>quiet+30) { delay(PAUSE); nudge=vm.nextFollowUp(note,further); delay(60); scroll.animateScrollTo(scroll.maxValue) }
    }
    val inn: ()->Float={ arriving(scene.open.value) }
    val column=if(frame.roomy) 576.dp else 560.dp
    val foot=max(frame.bottom.value,12f).dp+12.dp+frame.editorAction
    Box(Modifier.fillMaxSize().then(if(writing) Modifier else Modifier.clearAndSetSemantics {}).graphicsLayer {
        alpha=inn().coerceIn(0f,1f); if(!look.calm) translationY=14.dp.toPx()*(1f-inn().coerceIn(0f,1f))
    }) {
        // Head: always the same three things
        Row(Modifier.align(Alignment.TopCenter).padding(top=frame.top+(if(frame.low) 2.dp else 8.dp)).widthIn(max=if(frame.roomy) 760.dp else Dp.Unspecified).fillMaxWidth().padding(horizontal=frame.margin-2.dp),verticalAlignment=Alignment.CenterVertically) {
            RoundButton("back",tr("Sichern und zurück"),stage,onClick=leave)
            if(frame.roomy) Spacer(Modifier.width(48.dp))
            Column(Modifier.weight(1f).padding(horizontal=8.dp).semantics(mergeDescendants=true) { liveRegion=LiveRegionMode.Polite },horizontalAlignment=Alignment.CenterHorizontally) {
                Capped(1.4f) {
                    if(!focus || recording) Text(if(note.dream) nightOf(note) else LocalDate.parse(note.day).titleDe("EEEE, d. MMMM"),color=Ink,style=Type.note(550),textAlign=TextAlign.Center,maxLines=1)
                    val state=when {
                        speech.finishing -> tr("Schreibt zu Ende")
                        speech.active -> if(scribe.remote) tr("Hört zu, über dein Handy") else tr("Hört zu, nur auf dem Gerät")
                        vm.busy -> tr("Sichert")
                        note.hasContent -> tr("Gesichert")
                        note.dream -> tr("Nur für dich")
                        else -> tr("Bleibt auf diesem Gerät")
                    }
                    if(!focus || recording) Text(state,color=Muted,style=Type.small(),textAlign=TextAlign.Center,maxLines=1)
                }
            }
            if(frame.roomy) RoundButton("focus",if(focus) tr("Fokusmodus beenden") else tr("Fokusmodus"),stage,selected=focus,onClick=toggleFocus)
            RoundButton("more",tr("Eintragsdetails"),stage) { keyboard?.hide(); sheets.show(tr("Dieser Eintrag")) { close -> EntryDetails(vm,scene,options,offerPro,close) } }
        }
        val chip=!quick && !typing && !recording && !focus && !frame.low && note.hasContent
        val top=frame.top+(if(frame.low) 54.dp else 60.dp)
        // One size from the first moment on. The keyboard only moves it, it never shrinks it again.
        val most=22; val least=22
        val lead=if(frame.large || frame.roomy) 40.dp else if(frame.low) 2.dp else 16.dp
        Box(Modifier.fillMaxSize().imePadding().padding(top=top,bottom=(if(typing) 28.dp+frame.editorAction else foot+12.dp)+(if(chip) 56.dp else 0.dp)),contentAlignment=Alignment.TopCenter) {
            Column(Modifier.faded(0.dp,22.dp).fillMaxSize().then(if(typing || recording) Modifier else Modifier.nestedScroll(push)).verticalScroll(scroll,enabled=!recording),horizontalAlignment=Alignment.CenterHorizontally) {
                Column(Modifier.widthIn(max=column).fillMaxWidth().padding(horizontal=if(frame.roomy) 0.dp else frame.margin+4.dp).padding(top=lead,bottom=26.dp)) {
                    if(!focus) EditorQuestion(scene,headerOf(note),most,least)
                    else SideEffect { scene.editorQuestion.text="" }
                    Column(Modifier.seen { 1f-scene.record.value/.34f }) {
                        if(!focus) {
                            if((note.mode==Mode.GUIDED || note.dream) && note.body.isBlank()) TextAction(tr("Andere Frage"),Modifier.padding(top=6.dp),!vm.waiting,"turn") { vm.reflect("next") }
                            else Spacer(Modifier.height(if(quick) 26.dp else 22.dp))
                            if(quick) MoodChoice(note.mood,personal,frame) { mood -> vm.edit { it.copy(mood=if(it.mood==mood) "" else mood,moodRead=false) } }
                        }
                        if(vm.waiting) Waiting { vm.stopAi() }
                        if(note.title.isNotBlank()) Text(note.title,Modifier.padding(bottom=8.dp),color=OnLight,style=Type.text(620))
                        // The field is only as tall as its text: a taller one would push the question out of sight as soon as the keyboard comes.
                        Box(Modifier.fillMaxWidth().heightIn(min=if(quick) 48.dp else 190.dp).pointerInput(vm.busy,recording) { if(!vm.busy && !recording) detectTapGestures { runCatching { requester.requestFocus() }; keyboard?.show() } }) { BasicTextField(scribe.input,scribe::type,Modifier.fillMaxWidth().heightIn(min=48.dp).focusRequester(requester)
                            .semantics { contentDescription=if(quick) tr("Ein Satz dazu") else tr("Eintrag schreiben") },readOnly=vm.busy || recording,
                            textStyle=textStyle(look.body,(look.body*1.6f).roundToInt()).copy(color=Ink),cursorBrush=SolidColor(Accent),
                            keyboardOptions=KeyboardOptions(capitalization=KeyboardCapitalization.Sentences),visualTransformation=askedLook,decorationBox={ inner ->
                                Box(Modifier.padding(top=if(quick) 10.dp else 0.dp)) {
                                    if(scribe.input.text.isEmpty()) Text(if(quick) tr("Hier tippen, ein Satz genügt …") else if(typing) tr("Schreib einfach los …") else tr("Hier tippen oder unten diktieren …"),Modifier.clearAndSetSemantics {},color=Muted,style=textStyle(look.body,(look.body*1.6f).roundToInt()))
                                    inner()
                                }
                            }) }
                        if(quick) FineLine(Modifier.padding(top=6.dp))
                        val asking=nudge
                        if(asking!=null && !focus) Nudge(asking,{ requester.requestFocus(); keyboard?.show(); vm.ask(asking); nudge=null },{ further++; nudge=vm.nextFollowUp(note,further) }) { nudge=null; quiet=note.body.length }
                        else if(!quick && note.own.isNotBlank() && !focus && !typing) FollowUps(vm,options,note,offerPro)
                        if(note.reflection.isNotBlank()) {
                            Text(tr("Zusammenfassung"),Modifier.padding(top=22.dp,bottom=6.dp).semantics { heading() },color=Muted,style=Type.note(620))
                            Text(note.reflection,color=Ink,style=Type.text())
                            AiFoot(vm,note.reflection) { vm.edit { it.copy(reflection="") } }
                        }
                    }
                }
            }
            if(whileVisible { scene.record.value }) Dictation(scene,scribe,Modifier.widthIn(max=column).fillMaxSize().padding(horizontal=if(frame.roomy) 0.dp else frame.margin+4.dp).padding(top=lead).seen { (scene.record.value-.1f)/.3f })
        }
        if(chip) {
            val touch=remember { MutableInteractionSource() }
            val mood=note.mood
            val place=rememberPlace()
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom=foot+14.dp).widthIn(max=column).fillMaxWidth().padding(horizontal=if(frame.roomy) 0.dp else frame.margin).seen { ((scene.open.value-.8f)/.2f).coerceIn(0f,1f)*(1f-scene.record.value*2f) }) {
                Row(Modifier.place(place).onGloballyPositioned { scene.chip=it.boundsInRoot().inflateBy(-6f) }.heightIn(min=48.dp).pressable(touch,pressure(touch),24.dp)
                    .clickable(touch,null,role=Role.Button) { place.mark(); keyboard?.hide(); sheets.show(tr("Stimmung")) { close -> MoodSheet(vm,close) } }.padding(horizontal=6.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)) {
                    if(mood.isNotBlank() || note.ownColor) MoodDot(personal.colorOf(note),.64f,28.dp)
                    Text(if(mood.isBlank()) tr("Stimmung wählen") else if(note.moodRead) tr("Klingt %s",personal.nameOf(mood).lowercase(Tongue.locale)) else personal.nameOf(mood),color=Ink,style=Type.note(550))
                    Glyph("chevron",color=OnLight,size=16.dp)
                }
            }
            DisposableEffect(Unit) { onDispose { scene.chip=Rect.Zero } }
        }
    }
}
private fun Rect.inflateBy(d: Float)=Rect(left-d,top-d,right+d,bottom+d)

/**
 * What is being said, set live. New words rise into their line, and when a line breaks anew every word
 * finds its place on its own. Words are measured once and then only moved. The voice itself lives in the
 * light below.
 */
@Composable private fun Dictation(scene: Scene,scribe: Scribe,modifier: Modifier) {
    val look=LocalLook.current
    val density=LocalDensity.current
    val paint=rememberFlowPaint(false)
    val input=scribe.input
    val said=scribe.speech.partial
    val spoken=remember(said) { scribe.tidied(said) }
    val from=input.selection.min; val to=input.selection.max
    val before=remember(input.text,from,paint) { prepare(input.text.take(from),paint) }
    val after=remember(input.text,to,paint) { prepare(input.text.drop(to),paint) }
    val live=remember(spoken,before,paint) { if(spoken.isBlank()) prepare("",paint) else prepare(scribe.glue(spoken),paint) }
    val words=remember(before,live,after) { Prepared(before.pieces+live.pieces+after.pieces,before.widths+live.widths+after.widths,before.gaps+live.gaps+after.gaps,before.hard+live.hard+after.hard,before.ascent,before.descent) }
    val moving=remember { Moving() }
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(look.calm) {
        var last=0L
        while(true) withInfiniteAnimationFrameNanos { now -> val dt=if(last==0L) .016f else ((now-last)/1e9f).coerceIn(.001f,.05f); moving.dt+=dt; last=now; tick++ }
    }
    val size=with(density) { look.body.sp.toPx() }
    val top: ()->Float={ (scene.editorQuestion.small?.height ?: 0f)+with(density) { 22.dp.toPx() } }
    Canvas(modifier.graphicsLayer { compositingStrategy=CompositingStrategy.Offscreen }.semantics { contentDescription=(input.text.take(from)+scribe.glue(spoken)).ifBlank { tr("Still hört zu") } }) {
        tick
        val y0=mix(scene.editorQuestion.pose?.height ?: 0f,top(),scene.record.value.coerceIn(0f,1f))
        val room=this.size.height-y0
        val leading=size*1.6f
        moving.step(words,size,leading,this.size.width,room,look.calm)
        val canvas=drawContext.canvas.nativeCanvas
        paint.textSize=size
        val base=(leading-(words.ascent+words.descent)*size)/2+words.ascent*size
        for(i in words.pieces.indices) {
            val y=moving.y[i]-moving.offset
            if(words.pieces[i].isEmpty() || y<-leading || y>room) continue
            val seen=moving.a[i]*smooth(-leading*.4f,leading*.5f,y+if(moving.offset<1f) leading else 0f)
            val ink=if(i in before.pieces.size until before.pieces.size+live.pieces.size) Accent else Ink
            paint.color=ink.copy(alpha=seen.coerceIn(0f,1f)).toArgb()
            canvas.drawText(words.pieces[i],moving.x[i],y0+y+base,paint)
        }
        if(words.pieces.all(String::isEmpty)) {
            paint.color=Muted.toArgb()
            canvas.drawText(tr("Sprich einfach los."),0f,y0+base,paint)
        }
    }
}
internal class Moving {
    var dt=.016f
    var x=FloatArray(0); var y=FloatArray(0); var a=FloatArray(0)
    var offset=0f
    private var started=false
    fun step(p: Prepared,size: Float,leading: Float,width: Float,room: Float,calm: Boolean) {
        val lines=flow(p,size,leading,width)
        val over=max(offset,lines.height-room)
        offset+=(over-offset)*(if(!started || calm) 1f else 1f-exp(-dt*4f))
        val n=p.pieces.size; val old=x.size
        if(n!=old) {
            // Words after the spoken part keep their own place in the arrays.
            x=x.copyOf(n); y=y.copyOf(n); a=a.copyOf(n)
            for(i in old until n) { x[i]=lines.x[i]; y[i]=lines.tops[lines.line[i]]+(if(started && !calm) leading*.45f else 0f); a[i]=if(started && !calm) 0f else 1f }
        }
        val k=if(calm || !started) 1f else 1f-exp(-dt*6.5f)
        for(i in 0 until n) {
            val ty=lines.tops[lines.line[i]]
            // A word that changes its line fades across instead of flying over the text.
            if(abs(ty-y[i])>leading*.6f && i<old) { x[i]=lines.x[i]; y[i]=ty; a[i]=if(calm) 1f else min(a[i],.25f) }
            x[i]+=(lines.x[i]-x[i])*k; y[i]+=(ty-y[i])*k; a[i]+=(1f-a[i])*k
        }
        started=true; dt=0f
    }
}

@Composable internal fun MoodChoice(chosen: String,personal: Personal,frame: Frame,choose: (String)->Unit) {
    val feel=LocalHapticFeedback.current
    val rows=if(frame.stack) moods.chunked(1) else if(frame.width>frame.height && frame.roomy) moods.chunked(3) else moods.chunked(2)
    Column(Modifier.padding(bottom=18.dp)) { rows.forEach { row -> Row(Modifier.fillMaxWidth()) { row.forEach { mood ->
        val on=mood==chosen
        val touch=remember { MutableInteractionSource() }
        Row(Modifier.weight(1f).heightIn(min=if(frame.height<740.dp) 60.dp else 70.dp).pressable(touch,pressure(touch),26.dp).clickable(touch,null,role=Role.RadioButton) { feel.performHapticFeedback(HapticFeedbackType.SegmentTick); choose(mood) }
            .semantics { selected=on },verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            Box(Modifier.offset(x=(-4).dp).size(52.dp),contentAlignment=Alignment.Center) {
                if(on) Canvas(Modifier.fillMaxSize()) { drawCircle(Ink,size.minDimension/2-1.dp.toPx(),style=Stroke(1.5.dp.toPx())) }
                MoodDot(personal.colorOf(mood) ?: 6,.3f+.09f*moods.indexOf(mood),44.dp)
            }
            Text(personal.nameOf(mood),Modifier.weight(1f,false),color=Ink,style=Type.text(if(on) 620 else 550))
            if(on) Glyph("check",color=Ink,size=18.dp)
        }
    } } } }
}

@Composable internal fun Waiting(cancel: ()->Unit) {
    val calm=LocalLook.current.calm
    val turn=rememberInfiniteTransition(label="waiting")
    val phase=if(calm) null else turn.animateFloat(0f,1f,infiniteRepeatable(tween(1700),RepeatMode.Reverse),label="breath")
    Row(Modifier.fillMaxWidth().semantics { liveRegion=LiveRegionMode.Polite },verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
        Canvas(Modifier.size(14.dp)) { drawCircle(Accent.copy(alpha=.45f+(phase?.value ?: .5f)*.55f),size.minDimension*(.32f+(phase?.value ?: .5f)*.18f)) }
        Body(tr("Antwort wird vorbereitet"),Modifier.weight(1f))
        TextAction(tr("Abbrechen"),color=Accent,onClick=cancel)
    }
}

/** How long somebody may think before Still offers one more question. */
internal const val PAUSE = 14_000L
private val askedLook = androidx.compose.ui.text.input.VisualTransformation { androidx.compose.ui.text.input.TransformedText(asked(it.text,false),androidx.compose.ui.text.input.OffsetMapping.Identity) }

/** One more question, offered and never pressed on anybody. */
@Composable private fun Nudge(question: String,take: ()->Unit,other: ()->Unit,enough: ()->Unit) {
    Column(Modifier.fillMaxWidth().padding(top=10.dp).background(Recess,androidx.compose.foundation.shape.RoundedCornerShape(24.dp)).padding(start=18.dp,end=18.dp,top=16.dp,bottom=6.dp).semantics { liveRegion=LiveRegionMode.Polite }) {
        Text(tr("Magst du noch weitergehen?"),color=Muted,style=Type.small(620))
        Text(question,Modifier.padding(top=5.dp),color=Ink,style=Type.text(620))
        Row(horizontalArrangement=Arrangement.spacedBy(20.dp)) {
            TextAction(tr("Antworten"),color=Accent,icon="pen",onClick=take)
            TextAction(tr("Andere"),icon="turn",onClick=other)
            TextAction(tr("Reicht so"),color=Muted,onClick=enough)
        }
    }
}
/** Free asks from Still's own box, at random. Pro may also ask an AI that has read this text. */
@Composable private fun FollowUps(vm: JournalModel,options: Options,note: Note,offerPro: (String)->Unit) {
    val sheets=LocalSheets.current
    Column(Modifier.padding(top=4.dp)) {
        TextAction(tr("Frag mich etwas dazu"),enabled=!vm.waiting,icon="question",color=OnLight) { vm.reflect("next") }
        if(vm.ai.enabled || !options.pro) TextAction(tr("Persönliche Nachfrage der KI"),enabled=!vm.waiting,icon=if(options.pro) "turn" else "lock",color=OnLight) {
            if(options.pro) sheets.consent(vm.ai,note.own.length) { vm.reflect("deeper") } else offerPro(tr("Persönliche Nachfragen gehören zu Still Pro."))
        }
        if(vm.aiSaid.isNotBlank() && vm.aiSaid in note.body) AiReport(vm,vm.aiSaid,sheets)
    }
}

/** Asked before every single time a text leaves the device. */
internal fun Sheets.consent(settings: ProviderSettings,length: Int,send: ()->Unit) {
    show(tr("Diesen Text an die KI senden?")) { close -> Consent(settings,length,{ close(); send() },close) }
}
@Composable internal fun ColumnScope.Consent(settings: ProviderSettings,length: Int,send: ()->Unit,stay: ()->Unit,texts: Int=1) {
    val host=runCatching { java.net.URI.create(settings.url).host }.getOrNull().orEmpty()
    var more by remember { mutableStateOf(false) }
    Body(if(texts>1) tr("%s Texte aus dieser Zeit verlassen dafür dein Gerät, zusammen %s Zeichen.",texts,length) else if(settings.history) tr("Der Text und bis zu vier frühere Einträge verlassen dafür dein Gerät.") else tr("Nur dieser Text verlässt dafür dein Gerät, %s Zeichen.",length.coerceAtMost(5500)),style=Type.text())
    Text(tr("Er geht an %s.",listOf(settings.provider.label,host).filter(String::isNotBlank).joinToString(", ")),Modifier.padding(top=10.dp),color=Ink,style=Type.note(550))
    TextAction(tr("Was heißt das für meine Daten?"),icon="shield",color=Accent,trailing=if(more) null else "down") { more=!more }
    if(more) Column(Modifier.padding(bottom=6.dp),verticalArrangement=Arrangement.spacedBy(9.dp)) {
        Body(tr("Unterwegs ist der Text verschlüsselt, der Anbieter kann ihn aber lesen."))
        Body(tr("Gesendet werden nur Text und Datum. Name, Stimmung und Schlagwörter bleiben hier."))
        Body(tr("Ob er ihn speichert oder auswertet, steht in seinen Bedingungen."))
        HelpLine()
    }
    GlassAction(tr("Einmal senden"),Modifier.fillMaxWidth().padding(top=10.dp),onClick=send)
    TextAction(tr("Lieber nicht"),Modifier.align(Alignment.CenterHorizontally).padding(top=6.dp),onClick=stay)
}

@Composable internal fun ColumnScope.MoodSheet(vm: JournalModel,close: ()->Unit) {
    val note=vm.draft ?: return
    if(note.moodRead) Body(tr("Aus deinen Worten gelesen, nur auf diesem Gerät."),Modifier.padding(bottom=6.dp))
    moods.forEachIndexed { i,mood ->
        RowLink(vm.personal.nameOf(mood),line=i>0,leading={ MoodDot(vm.personal.colorOf(mood) ?: 6,.3f+.09f*i,36.dp) },chosen=note.mood==mood) { vm.edit { it.copy(mood=mood,moodRead=false) }; close() }
    }
    val sheets=LocalSheets.current; val own=note.palette.takeIf { note.ownColor }
    Spacer(Modifier.height(18.dp))
    RowLink(tr("Licht einfangen"),tr("Farben aus einem Foto"),leading={ if(own!=null && isCaught(own)) MoodDot(own,.42f,36.dp) else Box(Modifier.size(36.dp),contentAlignment=Alignment.Center) { Glyph("camera",color=Accent) } }) {
        sheets.show(tr("Licht einfangen")) { shut -> CatchLight(own,{ vm.edit { it.copy(ownColor=false,palette=vm.personal.colorOf(it.mood) ?: palettes.indices.first) }; shut() }) { light -> vm.edit { it.copy(palette=light,ownColor=true) }; shut() } }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun PaletteChoice(chosen: Int?,modifier: Modifier=Modifier,first: (@Composable ()->Unit)?=null,choose: (Int)->Unit) {
    val feel=LocalHapticFeedback.current
    FlowRow(modifier.offset(x=(-6).dp),horizontalArrangement=Arrangement.spacedBy(2.dp),verticalArrangement=Arrangement.spacedBy(2.dp)) {
        first?.invoke()
        palettes.forEachIndexed { i,palette ->
            val touch=remember { MutableInteractionSource() }
            Box(Modifier.size(56.dp).pressable(touch,pressure(touch),28.dp).clickable(touch,null,role=Role.RadioButton) { feel.performHapticFeedback(HapticFeedbackType.SegmentTick); choose(i) }
                .semantics { contentDescription=tr(palette.name); selected=i==chosen },contentAlignment=Alignment.Center) {
                if(i==chosen) Canvas(Modifier.size(52.dp)) { drawCircle(Ink,size.minDimension/2-1.dp.toPx(),style=Stroke(1.5.dp.toPx())) }
                MoodDot(i,.22f+.05f*i,42.dp)
            }
        }
    }
}

@Composable private fun ColumnScope.EntryDetails(vm: JournalModel,scene: Scene,options: Options,offerPro: (String)->Unit,close: ()->Unit) {
    val note=vm.draft ?: return
    val sheets=LocalSheets.current
    Field(note.title,{ value -> vm.edit { it.copy(title=value) } },tr("Titel"))
    Field(note.tags,{ value -> vm.edit { it.copy(tags=value) } },tr("Schlagwörter"),help=tr("Mit Kommas trennen"))
    val day=LocalDate.parse(note.day)
    RowLink(tr("Tag"),day.titleDe("EEEE, d. MMMM yyyy"),leading={ Glyph("day") }) { sheets.show(tr("Zu welchem Tag gehört er?")) { shut ->
        var shown by remember { mutableStateOf(java.time.YearMonth.from(day)) }
        val today=Clock.date()
        Calendar(shown,today,today,emptyMap(),vm.personal,scene,"details",{ 1f },row=58.dp,change={ step -> shown.plusMonths(step.toLong()).let { if(it<=java.time.YearMonth.from(today)) shown=it } }) { to -> vm.edit { it.copy(day=to) }; shut() }
    } }
    SwitchRow(tr("Lesezeichen"),note.favorite) { on -> vm.edit { it.copy(favorite=on) } }
    FineLine()
    val mood=note.mood
    RowLink(tr("Stimmung"),if(mood.isBlank()) tr("Noch keine") else vm.personal.nameOf(mood)+(if(note.moodRead) tr(", aus dem Text gelesen") else ""),
        leading=if(mood.isBlank()) null else ({ MoodDot(vm.personal.colorOf(mood) ?: 6,.64f,32.dp) })) { sheets.show(tr("Stimmung")) { shut -> MoodSheet(vm,shut) } }
    FineLine()
    SwitchRow(tr("Eigene Farbe"),note.ownColor,sub=if(note.ownColor) paletteName(note.palette) else tr("Sonst folgt das Licht der Stimmung")) { on -> vm.edit { it.copy(ownColor=on) } }
    if(note.ownColor) PaletteChoice(note.palette,Modifier.padding(bottom=10.dp)) { i -> vm.edit { it.copy(palette=i,ownColor=true) } }
    if(vm.ai.enabled && note.body.isNotBlank()) {
        FineLine()
        fun send(what: String) { if(options.pro) sheets.consent(vm.ai,note.own.length) { vm.reflect(what) } else offerPro(tr("Titel und Zusammenfassungen schreibt die KI in Still Pro.")) }
        RowLink(tr("Titel vorschlagen lassen"),enabled=!vm.waiting) { send("title") }
        RowLink(tr("Zusammenfassen lassen"),line=true,enabled=!vm.waiting) { send("summary") }
    }
    GlassAction(tr("Fertig"),Modifier.fillMaxWidth().padding(top=16.dp),height=56.dp,tint=.2f,onClick=close)
}
