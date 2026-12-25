package shop.realitaetcheck.still

import android.graphics.Paint
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicTextField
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
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.*

internal fun headerOf(note: Note)=when {
    note.mode==Mode.QUICK -> "Wie geht es dir gerade?"
    note.question.isNotBlank() -> note.question
    else -> "Schreib, was da ist."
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
    focus: Boolean,toggleFocus: ()->Unit,auto: Boolean,consumeAuto: ()->Unit,leave: ()->Unit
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
    LaunchedEffect(auto,note.id) {
        if(auto && writing) { delay(if(look.calm) 40 else 260); runCatching { requester.requestFocus() }; keyboard?.show(); consumeAuto() }
    }
    var spoke by remember { mutableStateOf(false) }
    LaunchedEffect(recording) {
        if(recording) { spoke=true; scroll.animateScrollTo(0) }
        else if(spoke) { spoke=false; if(scribe.input.selection.end==scribe.input.text.length) scroll.animateScrollTo(scroll.maxValue) }
    }
    val inn: ()->Float={ arriving(scene.open.value) }
    val column=if(frame.roomy) 576.dp else 560.dp
    val foot=max(frame.bottom.value,12f).dp+12.dp+frame.editorAction
    Box(Modifier.fillMaxSize().then(if(writing) Modifier else Modifier.clearAndSetSemantics {}).graphicsLayer {
        alpha=inn().coerceIn(0f,1f); if(!look.calm) translationY=14.dp.toPx()*(1f-inn().coerceIn(0f,1f))
    }) {
        // Head: always the same three things
        Row(Modifier.align(Alignment.TopCenter).padding(top=frame.top+(if(frame.low) 2.dp else 8.dp)).widthIn(max=if(frame.roomy) 760.dp else Dp.Unspecified).fillMaxWidth().padding(horizontal=frame.margin-2.dp),verticalAlignment=Alignment.CenterVertically) {
            RoundButton("back","Sichern und zurück",stage,onClick=leave)
            if(frame.roomy) Spacer(Modifier.width(48.dp))
            Column(Modifier.weight(1f).padding(horizontal=8.dp).semantics(mergeDescendants=true) { liveRegion=LiveRegionMode.Polite },horizontalAlignment=Alignment.CenterHorizontally) {
                Capped(1.4f) {
                    if(!focus || recording) Text(LocalDate.parse(note.day).formatDe("EEEE, d. MMMM"),color=Ink,style=Type.note(550),textAlign=TextAlign.Center,maxLines=1)
                    val state=when {
                        speech.finishing -> "Schreibt zu Ende"
                        speech.active -> if(scribe.remote) "Hört zu, über deinen Sprachdienst" else "Hört zu, nur auf dem Gerät"
                        vm.busy -> "Sichert"
                        note.hasContent -> "Gesichert"
                        vm.ai.enabled -> note.mode.label
                        else -> "Bleibt auf diesem Gerät"
                    }
                    if(!focus || recording) Text(state,color=Muted,style=Type.small(),textAlign=TextAlign.Center,maxLines=1)
                }
            }
            if(frame.roomy) RoundButton("focus",if(focus) "Fokusmodus beenden" else "Fokusmodus",stage,selected=focus,onClick=toggleFocus)
            RoundButton("more","Eintragsdetails",stage) { keyboard?.hide(); sheets.show("Dieser Eintrag") { close -> EntryDetails(vm,close) } }
        }
        val chip=!quick && !typing && !recording && !focus && !frame.low && note.hasContent
        val top=frame.top+(if(frame.low) 54.dp else 60.dp)
        val most=if(frame.low) 22 else if(frame.roomy) 30 else 26
        val least=22
        val lead=if(frame.large || frame.roomy) 40.dp else if(frame.low) 2.dp else 16.dp
        Box(Modifier.fillMaxSize().imePadding().padding(top=top,bottom=(if(typing) 28.dp+frame.editorAction else foot+12.dp)+(if(chip) 56.dp else 0.dp)),contentAlignment=Alignment.TopCenter) {
            Column(Modifier.faded(0.dp,22.dp).fillMaxSize().verticalScroll(scroll,enabled=!recording),horizontalAlignment=Alignment.CenterHorizontally) {
                Column(Modifier.widthIn(max=column).fillMaxWidth().padding(horizontal=if(frame.roomy) 0.dp else frame.margin+4.dp).padding(top=lead,bottom=26.dp)) {
                    if(!focus) EditorQuestion(scene,headerOf(note),most,least)
                    else SideEffect { scene.editorQuestion.text="" }
                    Column(Modifier.seen { 1f-scene.record.value/.34f }) {
                        if(!focus) {
                            if(note.mode==Mode.GUIDED && note.body.isBlank()) TextAction("Andere Frage",Modifier.padding(top=6.dp),!vm.waiting,"turn") { vm.reflect("next") }
                            else Spacer(Modifier.height(if(quick) 26.dp else 22.dp))
                            if(quick) MoodChoice(note.mood,personal,frame) { mood -> vm.edit { it.copy(mood=if(it.mood==mood) "" else mood,moodRead=false) } }
                        }
                        if(vm.waiting) Waiting { vm.stopAi() }
                        if(note.title.isNotBlank()) Text(note.title,Modifier.padding(bottom=8.dp),color=OnLight,style=Type.text(620))
                        BasicTextField(scribe.input,scribe::type,Modifier.fillMaxWidth().heightIn(min=if(quick) 48.dp else 190.dp).focusRequester(requester)
                            .semantics { contentDescription=if(quick) "Ein Satz dazu" else "Eintrag schreiben" },readOnly=vm.busy || recording,
                            textStyle=textStyle(look.body,(look.body*1.6f).roundToInt()).copy(color=Ink),cursorBrush=SolidColor(Accent),
                            keyboardOptions=KeyboardOptions(capitalization=KeyboardCapitalization.Sentences),decorationBox={ inner ->
                                Box(Modifier.padding(top=if(quick) 10.dp else 0.dp)) {
                                    if(scribe.input.text.isEmpty() && !quick) Text("Hier ist Platz für deine Gedanken.",Modifier.clearAndSetSemantics {},color=Muted,style=textStyle(look.body,(look.body*1.6f).roundToInt()))
                                    inner()
                                }
                            })
                        if(quick) { FineLine(Modifier.padding(top=6.dp)); Body("Ein Satz genügt.",Modifier.padding(top=10.dp)) }
                        if(note.mode==Mode.GUIDED && vm.ai.enabled && note.body.isNotBlank() && !focus && !typing)
                            TextAction("Weiter fragen lassen",enabled=!vm.waiting,icon="turn",color=OnLight) { sheets.consent(vm.ai) { vm.reflect("deeper") } }
                        if(note.reflection.isNotBlank()) {
                            Text("Zusammenfassung",Modifier.padding(top=22.dp,bottom=6.dp).semantics { heading() },color=Muted,style=Type.note(620))
                            Text(note.reflection,color=Ink,style=Type.text())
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
                    .clickable(touch,null,role=Role.Button) { place.mark(); keyboard?.hide(); sheets.show("Stimmung") { close -> MoodSheet(vm,close) } }.padding(horizontal=6.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(11.dp)) {
                    if(mood.isNotBlank()) MoodDot(personal.colorOf(mood) ?: 6,.64f,28.dp)
                    Text(if(mood.isBlank()) "Stimmung wählen" else if(note.moodRead) "Klingt ${personal.nameOf(mood).lowercase(German)}" else personal.nameOf(mood),color=Ink,style=Type.note(550))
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
    val spoken=scribe.speech.partial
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
    Canvas(modifier.graphicsLayer { compositingStrategy=CompositingStrategy.Offscreen }.semantics { contentDescription=(input.text.take(from)+scribe.glue(spoken)).ifBlank { "Still hört zu" } }) {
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
            canvas.drawText("Sprich einfach los.",0f,y0+base,paint)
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
        Body("Antwort wird vorbereitet",Modifier.weight(1f))
        TextAction("Abbrechen",color=Accent,onClick=cancel)
    }
}

/** Asked before every single time a text leaves the device. */
internal fun Sheets.consent(settings: ProviderSettings,send: ()->Unit) {
    val host=runCatching { java.net.URI.create(settings.url).host }.getOrNull().orEmpty()
    show("Journaltext senden?") { close ->
        Body(if(settings.history) "Der gewählte Text und je nach Aufgabe bis zu vier frühere Einträge werden übertragen." else "Der gewählte Journaltext wird übertragen.",style=Type.text())
        Text("${settings.provider.label}, $host",Modifier.padding(top=12.dp,bottom=20.dp),color=Ink,style=Type.note(550))
        GlassAction("Senden",Modifier.fillMaxWidth()) { close(); send() }
        TextAction("Nicht senden",Modifier.align(Alignment.CenterHorizontally).padding(top=6.dp),onClick=close)
    }
}

@Composable internal fun ColumnScope.MoodSheet(vm: JournalModel,close: ()->Unit) {
    val note=vm.draft ?: return
    if(note.moodRead) Body("Aus deinen Worten gelesen, nur auf diesem Gerät. Deine Wahl gilt immer.",Modifier.padding(bottom=6.dp))
    moods.forEachIndexed { i,mood ->
        RowLink(vm.personal.nameOf(mood),line=i>0,leading={ MoodDot(vm.personal.colorOf(mood) ?: 6,.3f+.09f*i,36.dp) },chosen=note.mood==mood) { vm.edit { it.copy(mood=mood,moodRead=false) }; close() }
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
                .semantics { contentDescription=palette.name; selected=i==chosen },contentAlignment=Alignment.Center) {
                if(i==chosen) Canvas(Modifier.size(52.dp)) { drawCircle(Ink,size.minDimension/2-1.dp.toPx(),style=Stroke(1.5.dp.toPx())) }
                MoodDot(i,.22f+.05f*i,42.dp)
            }
        }
    }
}

@Composable private fun ColumnScope.EntryDetails(vm: JournalModel,close: ()->Unit) {
    val note=vm.draft ?: return
    val sheets=LocalSheets.current
    Field(note.title,{ value -> vm.edit { it.copy(title=value) } },"Titel")
    Field(note.tags,{ value -> vm.edit { it.copy(tags=value) } },"Schlagwörter",help="Mit Kommas trennen")
    SwitchRow("Lesezeichen",note.favorite,Modifier.padding(top=8.dp)) { on -> vm.edit { it.copy(favorite=on) } }
    FineLine()
    val mood=note.mood
    RowLink("Stimmung",if(mood.isBlank()) "Noch keine" else vm.personal.nameOf(mood)+(if(note.moodRead) ", aus dem Text gelesen" else ""),
        leading=if(mood.isBlank()) null else ({ MoodDot(vm.personal.colorOf(mood) ?: 6,.64f,32.dp) })) { sheets.show("Stimmung") { shut -> MoodSheet(vm,shut) } }
    FineLine()
    SwitchRow("Eigene Farbe",note.ownColor,sub=if(note.ownColor) palettes[note.palette].name else "Sonst folgt das Licht der Stimmung") { on -> vm.edit { it.copy(ownColor=on) } }
    if(note.ownColor) PaletteChoice(note.palette,Modifier.padding(bottom=10.dp)) { i -> vm.edit { it.copy(palette=i,ownColor=true) } }
    if(vm.ai.enabled && note.body.isNotBlank()) {
        FineLine()
        RowLink("Titel vorschlagen",enabled=!vm.waiting) { sheets.consent(vm.ai) { vm.reflect("title") } }
        RowLink("Zusammenfassung erstellen",line=true,enabled=!vm.waiting) { sheets.consent(vm.ai) { vm.reflect("summary") } }
    }
    GlassAction("Fertig",Modifier.fillMaxWidth().padding(top=16.dp),height=56.dp,tint=.2f,onClick=close)
}
