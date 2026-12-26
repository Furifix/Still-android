package shop.realitaetcheck.still

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.collectLatest
import java.time.LocalTime
import java.time.YearMonth
import kotlin.math.*

private const val PAGES=6

/** How Still is used, tried out instead of explained: every page is a small working piece of the app. */
@Composable internal fun Tour(vm: JournalModel,now: LocalTime) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    val feel=LocalHapticFeedback.current
    val hears=LocalContext.current.let { c -> remember { Voice.supported(c) } }
    var hour by remember { mutableFloatStateOf(7.5f) }
    fun close(skipped: Boolean=false) { feel.performHapticFeedback(HapticFeedbackType.Confirm); if(skipped) vm.firstWords=null; vm.option(Preference.toured,true); vm.touring=false }
    // The questions before have their own way past a page at the same spot. One tap too many there must not skip all of this, so the first page has none.
    // Right after the welcome the last page leads to the first sentence.
    val last=if(vm.firstWords==null) tr("Still öffnen") else if(vm.personal.speaks) tr("Ersten Satz sprechen") else tr("Ersten Satz schreiben")
    val light=when(page) { 0 -> lightAt(now.hour*60+now.minute).labs(); 1 -> labsOf(6); 2 -> labsOf(8); 3 -> lightAt((hour*60).toInt()).labs(); 4 -> labsOf(4); else -> labsOf(2) }
    Guide(page,PAGES,light,{ when(it) {
        0 -> tr("Wisch zur nächsten Frage.")
        1 -> tr("Sprich einfach los.")
        2 -> tr("Jeder Tag bekommt Licht.")
        3 -> tr("Morgens Träume, abends dein Tag.")
        4 -> tr("Träume finden zueinander.")
        else -> tr("Nur du kannst das lesen.")
    } },{ when(it) {
        0 -> tr("Oder schreib ganz frei.")
        1 -> tr("Ähms verschwinden von selbst.")
        2 -> tr("Zieh die Woche nach unten.")
        3 -> tr("Still öffnet, was gerade passt.")
        4 -> tr("Tippe an, was wiederkehrt.")
        else -> tr("Verschlüsselt auf deinem Gerät, ohne Konto.")
    } },if(page==PAGES-1) last else tr("Weiter"),if(page<PAGES-1 && (page>0 || vm.firstWords==null)) tr("Überspringen") else null,{ close(true) },{ to -> if(to>=PAGES) close() else if(to>=0) page=to }) { at -> when(at) {
        0 -> SwipeDemo(vm.personal)
        1 -> { SpeakDemo(); if(hears) PackLine(vm,Modifier.padding(top=16.dp)) }
        2 -> MonthDemo(vm.personal)
        3 -> HourDemo { hour=it }
        4 -> MotifDemo()
        else -> SecretDemo()
    } }
}

/** How tall a page may play: a long phone gets a larger stage, a short one still sees the button. */
@Composable private fun stageHeight(): Dp { val c=androidx.compose.ui.platform.LocalWindowInfo.current.containerSize; val h=with(LocalDensity.current) { c.height.toDp() }
    return if(c.width>c.height) (h-420.dp).coerceIn(230.dp,340.dp) else (h-500.dp).coerceIn(230.dp,370.dp) }
@Composable private fun Stagebox(modifier: Modifier=Modifier,content: @Composable BoxScope.()->Unit) =
    Box(modifier.fillMaxWidth().background(Ground.copy(alpha=if(tone.bright) .62f else .5f),RoundedCornerShape(32.dp)),content=content)

/** The question card of Heute, in small. A soft fingertip shows the way until somebody has done it. */
@Composable private fun SwipeDemo(personal: Personal) {
    val look=LocalLook.current; val density=LocalDensity.current.density
    val scope=rememberCoroutineScope(); val side=remember { Sideways() }
    val pool=remember(personal.themes) { personal.questions().filter { it.length<62 }.ifEmpty { questions }.shuffled(kotlin.random.Random(personal.themes.size+3)).take(6) }
    var at by rememberSaveable { mutableIntStateOf(0) }
    val hint=remember { Animatable(0f) }
    fun turn(step: Int) { scope.launch { side.turn(step,density,look) { at+=step } } }
    LaunchedEffect(at,look.calm) { hint.snapTo(0f); if(at==0 && !look.calm) { delay(900); while(true) { hint.snapTo(0f); hint.animateTo(1f,tween(1500,easing=FastOutSlowInEasing)); delay(1100) } } }
    val shades=listOf(2,4,9,1,6,11)
    Box(Modifier.fillMaxWidth().height(stageHeight()).clip(RoundedCornerShape(32.dp)).sideways(side) { turn(it) }.semantics { customActions=listOf(CustomAccessibilityAction(tr("Andere Frage")) { turn(1); true }) }) {
        LightPatch(labsOf(shades[Math.floorMod(at,shades.size)]),.81f,Modifier.matchParentSize(),32.dp,crop=false,center=false,quiet=.8f,time=LocalTide.current)
        Box(Modifier.matchParentSize().padding(24.dp).graphicsLayer { if(at==0 && !side.x.isRunning && side.x.value==0f) translationX=-18*density*sin(hint.value*PI.toFloat()) }.shifted(side)) { Title(tr(pool[Math.floorMod(at,pool.size)]),size=30) }
        if(at==0 && !look.calm) Canvas(Modifier.matchParentSize()) {
            val t=hint.value; val seen=smooth(0f,.18f,t)*(1f-smooth(.72f,1f,t))
            if(seen>.01f) { val x=mix(size.width*.76f,size.width*.30f,smooth(.12f,.85f,t)); val y=size.height*.74f
                drawCircle(Ink.copy(alpha=.22f*seen),22*density,Offset(x,y)); drawCircle(Ink.copy(alpha=.8f*seen),22*density,Offset(x,y),style=Stroke(1.6f*density)) }
        }
        androidx.compose.animation.AnimatedVisibility(at!=0,Modifier.align(Alignment.BottomStart).padding(24.dp),enter=fadeIn(tween(300,200)),exit=fadeOut()) {
            Row(horizontalArrangement=Arrangement.spacedBy(10.dp),verticalAlignment=Alignment.CenterVertically) { Glyph("check",size=20.dp); Text(tr("Genau so."),color=Ink,style=Type.text(620)) }
        }
    }
}

/** Somebody speaks. The sounds of thinking light up, shrink and are gone. Between stars stands what goes. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun SpeakDemo() {
    val look=LocalLook.current
    val raw=tr("*Ähm* heute war *äh* ein richtig guter Tag, *also* wir waren am See.")
    val words=remember(raw) { buildList { var off=false; raw.split(' ').forEach { w -> val open=w.startsWith("*"); if(open) off=true; add(w.replace("*","") to off); if(w.trimEnd(',','.').endsWith("*") && (!open || w.length>1)) off=false } } }
    val clean=remember(words) { words.filterNot { it.second }.joinToString(" ") { it.first }.replaceFirstChar(Char::uppercase) }
    var said by remember(raw) { mutableIntStateOf(if(look.calm) words.size else 0) }
    var tidy by remember(raw) { mutableStateOf(look.calm) }
    val wave=rememberInfiniteTransition(label="wave").animateFloat(0f,2*PI.toFloat(),infiniteRepeatable(tween(1900,easing=LinearEasing)),label="wave")
    LaunchedEffect(raw,look.calm) { if(!look.calm) while(true) { said=0; tidy=false; delay(700); while(said<words.size) { said++; delay(210) }; delay(420); tidy=true; delay(3600) } }
    Stagebox(Modifier.clearAndSetSemantics { contentDescription=clean }) { Column(Modifier.fillMaxWidth().heightIn(min=stageHeight()).padding(24.dp)) {
        val loud by animateFloatAsState(if(!look.calm && said in 1 until words.size) 1f else 0f,tween(380),label="loud")
        Canvas(Modifier.fillMaxWidth().height(stageHeight()*.24f)) {
            val n=29; val step=size.width/n
            repeat(n) { i -> val edge=sin(PI.toFloat()*(i+.5f)/n)
                val v=.12f+loud*edge*(.35f+.65f*abs(sin(wave.value*2+i*.9f)*cos(wave.value+i*.37f)))
                val h=max(3*density,size.height*v.coerceAtMost(1f)); drawRoundRect(mixColor(Quiet,Accent,loud*edge),Offset(step*i+step*.28f,(size.height-h)/2),Size(step*.44f,h),CornerRadius(step*.22f)) }
        }
        Spacer(Modifier.height(20.dp))
        FlowRow { words.forEachIndexed { i,(word,off) -> key(i) {
            androidx.compose.animation.AnimatedVisibility(i<said && !(off && tidy),enter=fadeIn(tween(260)),exit=if(off && tidy) fadeOut(tween(260))+shrinkHorizontally(tween(420,120,FastOutSlowInEasing)) else fadeOut(tween(200))) {
                Text((if(tidy && i==words.indexOfFirst { !it.second }) word.replaceFirstChar(Char::uppercase) else word)+" ",color=if(off) Accent else Ink,style=Type.quote(),maxLines=1,softWrap=false)
            }
        } } }
    } }
}
private fun mixColor(a: Color,b: Color,t: Float)=lerp(a,b,t.coerceIn(0f,1f))

/** The calendar itself, with a few days somebody might have had. */
@Composable private fun MonthDemo(personal: Personal) {
    val look=LocalLook.current; val scope=rememberCoroutineScope()
    val scene=remember { Scene() }
    val date=remember { Clock.date() }
    val days=remember { val kinds=listOf("Ruhig","Leicht","Wach","Schwer","Ruhig","Gemischt","Leicht"); (1L..27L).filter { it%7!=3L && it%5!=4L }.map { Note(id="tour$it",day=date.minusDays(it).toString(),mood=kinds[(it%7).toInt()],completed=true) }.groupBy(Note::day) }
    var open by rememberSaveable { mutableStateOf(false) }
    var tried by rememberSaveable { mutableStateOf(false) }
    fun set(to: Boolean) { tried=true; open=to; scope.launch { scene.month.animateTo(if(to) 1f else 0f,look.of(Springs.day)) } }
    LaunchedEffect(Unit) { if(open) scene.month.snapTo(1f) }
    // It opens a little by itself and lets go again, until somebody pulls.
    LaunchedEffect(tried,look.calm) { if(!tried && !open && !look.calm) while(true) { delay(1300); scene.month.animateTo(.2f,tween(620,easing=FastOutSlowInEasing)); scene.month.animateTo(0f,spring(.7f,160f)); delay(900) } }
    Stagebox(Modifier.pull(true,220.dp,{ p -> tried=true; scene.month.snapTo(((if(open) 1f else 0f)+p).coerceIn(-.03f,1.05f)) }) { p,far -> set(if(far) p>0 else open) }) { Column(Modifier.padding(start=18.dp,end=18.dp,top=20.dp,bottom=8.dp),horizontalAlignment=Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.clearAndSetSemantics {}) {
            // The same air between two weeks as between two days.
            val row=((maxWidth-48.dp)/7).coerceIn(30.dp,42.dp)*(52f/42f)+8.dp
            Calendar(YearMonth.from(date),date,date,days,personal,scene,"tour",{ scene.month.value },row=row) { set(!open) }
        }
        val touch=remember { MutableInteractionSource() }
        Box(Modifier.size(64.dp,48.dp).pressable(touch,pressure(touch),20.dp).clickable(touch,null,role=Role.Button) { set(!open) }.semantics { contentDescription=if(open) tr("Nur die Woche zeigen") else tr("Monat zeigen") },contentAlignment=Alignment.Center) {
            Glyph("down",Modifier.graphicsLayer { rotationZ=180f*scene.month.value.coerceIn(0f,1f) },size=24.dp)
        }
    } }
}

/** A day in seven seconds. A finger on it holds the hour. */
@Composable private fun HourDemo(tell: (Float)->Unit) {
    val look=LocalLook.current; val feel=LocalHapticFeedback.current
    var t by remember { mutableFloatStateOf(if(look.calm) .08f else 0f) }
    var held by remember { mutableStateOf(false) }
    // It moves by itself until somebody takes it. From then on it stays where it was put.
    var touched by rememberSaveable { mutableStateOf(false) }
    var goal by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(touched,look.calm) { if(!touched && !look.calm) { var last=0L; while(true) withFrameNanos { n -> if(last!=0L) t=(t+(n-last)/8.5e9f)%1.12f; last=n } } }
    // Runs after the finger so closely that nobody notices, and glides over when the touch is far away.
    LaunchedEffect(touched) { if(touched) snapshotFlow { goal }.collectLatest { to ->
        if(look.calm) t=to else { var last=0L; while(abs(to-t)>.0005f) withFrameNanos { n -> val dt=if(last==0L) .008f else ((n-last)/1e9f).coerceAtMost(.05f); last=n; t+=(to-t)*(1f-exp(-dt*28f)) }; t=to }
    } }
    val lift by animateFloatAsState(if(held) 1f else 0f,look.of(Springs.day),label="lift")
    fun take(to: Float) { t=t.coerceIn(0f,1f); goal=to.coerceIn(0f,1f); touched=true }
    val x=t.coerceIn(0f,1f); val hour=6f+16.5f*x
    val dreams=hour<11f
    LaunchedEffect((hour*2).toInt()) { tell(hour) }
    LaunchedEffect(dreams,held) { if(held) feel.performHapticFeedback(HapticFeedbackType.SegmentTick) }
    val palette=labsOf(if(hour<9.5f) MORNING else if(hour<16) NOON else if(hour<20.5f) EVENING else NIGHT)
    Stagebox(Modifier
        .clearAndSetSemantics { contentDescription=tr("Morgens öffnet Still deine Träume, danach dein Tagebuch.") }) { Column(Modifier.padding(22.dp)) {
        // The whole sky takes the finger at once. Waiting for a sideways move would leave the way up the arc to the scrolling page.
        BoxWithConstraints(Modifier.fillMaxWidth().height(stageHeight()-110.dp).pointerInput(Unit) { awaitEachGesture {
            val down=awaitFirstDown(); down.consume()
            val ball=64.dp.toPx(); val way=size.width-ball
            fun at(x: Float)=(x-ball/2)/way
            // Taken near the ball, it keeps its place under the finger. Elsewhere it comes to it.
            val now=t.coerceIn(0f,1f); val off=if(abs(at(down.position.x)-now)*way<ball*.75f) at(down.position.x)-now else 0f
            held=true; feel.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate); take(at(down.position.x)-off)
            try { while(true) { val c=awaitPointerEvent().changes.firstOrNull { it.id==down.id } ?: break; if(!c.pressed) { c.consume(); break }; c.consume(); take(at(c.position.x)-off) } } finally { held=false }
        } }) {
            val w=maxWidth; val h=maxHeight; val dot=64.dp
            fun place(v: Float)=DpOffset((w-dot)*v,(h-dot)*(1f-sin(PI.toFloat()*v)*.86f))
            Canvas(Modifier.fillMaxSize()) {
                val path=Path(); for(i in 0..60) { val p=place(i/60f); val px=(p.x+dot/2).toPx(); val py=(p.y+dot/2).toPx(); if(i==0) path.moveTo(px,py) else path.lineTo(px,py) }
                drawPath(path,Ink.copy(alpha=.28f),style=Stroke(1.6f*density,cap=StrokeCap.Round,pathEffect=PathEffect.dashPathEffect(floatArrayOf(1f*density,8*density))))
                val c=place(x).let { Offset((it.x+dot/2).toPx(),(it.y+dot/2).toPx()) }
                val r=(78+22*lift)*density; drawCircle(Brush.radialGradient(listOf(palette.glow().copy(alpha=(.5f+.2f*lift).coerceIn(0f,1f)),Color.Transparent),c,r),r,c)
            }
            LightPatch(palette,.42f,Modifier.offset { val p=place(x); IntOffset(p.x.roundToPx(),p.y.roundToPx()) }.size(dot).graphicsLayer { scaleX=1f+.14f*lift; scaleY=scaleX },dot/2,center=false,level=1.05f,time=LocalTide.current)
            Text("%02d:%02d".format(java.util.Locale.ROOT,hour.toInt(),((hour%1)*4).toInt()*15),Modifier.align(Alignment.BottomCenter),color=Ink,style=Type.quote().copy(fontFeatureSettings="tnum"))
        }
        Row(Modifier.padding(top=18.dp).fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
            listOf(Triple("dreams",tr("Träume"),dreams),Triple("today",tr("Heute"),!dreams)).forEach { (icon,label,on) ->
                val lit by animateFloatAsState(if(on) 1f else 0f,look.of(Springs.day),label="lit")
                Row(Modifier.weight(1f).heightIn(min=56.dp).clip(RoundedCornerShape(28.dp)).clickable(null,null) { take(if(icon=="dreams") .1f else .62f) }.background(lerp(Recess.copy(alpha=.7f),Ink,lit.coerceIn(0f,1f)),RoundedCornerShape(28.dp)).padding(horizontal=12.dp,vertical=12.dp),horizontalArrangement=Arrangement.spacedBy(10.dp,Alignment.CenterHorizontally),verticalAlignment=Alignment.CenterVertically) {
                    val shade=if(lit>.5f) Ground else Ink; if(LocalDensity.current.fontScale<1.4f) Glyph(icon,color=shade,size=20.dp,filled=true); Text(label,color=shade,style=Type.text(620),maxLines=1)
                }
            }
        }
    } }
}

/** The sky of the dreams with a few that somebody might have had. It comes together, then shows what a touch brings forward. */
@Composable private fun MotifDemo() {
    val look=LocalLook.current
    val date=remember { Clock.date() }
    val dreams=remember { (1L..7L).map { Note(id="sky$it",day=date.minusDays(it*3).toString(),mode=Mode.DREAM,completed=true) } }
    val again=remember { listOf(Triple(tr("Wasser"),listOf(1,3,5,7),1),Triple(tr("Garten"),listOf(1,4,7),8),Triple(tr("Zug"),listOf(2,3),6),Triple(tr("Haus"),listOf(4,6),4),Triple(tr("Katze"),listOf(2,6),9))
        .map { (word,of,palette) -> Motif(word,of.map { "sky$it" }.toSet(),palette) } }
    var picked by rememberSaveable { mutableStateOf("") }
    var touched by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(touched,look.calm) { if(!touched && !look.calm) { delay(4400); while(true) for(m in again.take(3)) { picked=m.word; delay(2100); picked=""; delay(1300) } } }
    Stagebox { Capped(1.2f) { Sky(dreams,again,picked,Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=16.dp).height(stageHeight()),false) { touched=true; picked=it } } }
}

/** One sentence as its writer sees it, and as it lies on the phone. */
@Composable private fun SecretDemo() {
    val look=LocalLook.current; val feel=LocalHapticFeedback.current
    val text=tr("Heute war ich zum ersten Mal wieder am See und habe laut gelacht.")
    var closed by rememberSaveable { mutableStateOf(false) }
    var touched by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if(!touched) { delay(1500); if(!touched) closed=true } }
    val way by animateFloatAsState(if(closed) 1f else 0f,tween(if(look.calm) 1 else 1100,easing=LinearEasing),label="way")
    val noise=remember(text) { val r=kotlin.random.Random(7); val signs="aX7qe9Rk2ZmH4uPw8sVt3nBf6yLg5cJd"; List(4) { String(CharArray(text.length) { i -> if(text[i]==' ' && r.nextInt(5)>0) ' ' else signs[r.nextInt(signs.length)] }) } }
    val shown=remember(way,text) { val n=text.length; buildString { for(i in 0 until n) { val at=((way*1.35f-i/n.toFloat())/.35f).coerceIn(0f,1f); append(if(at<=0f) text[i] else noise[(at*3.99f).toInt()][i]) } } }
    val touch=remember { MutableInteractionSource() }
    Stagebox(Modifier.pressable(touch,pressure(touch),32.dp).clickable(touch,null,role=Role.Button) { touched=true; closed=!closed; feel.performHapticFeedback(HapticFeedbackType.Confirm) }
        .clearAndSetSemantics { contentDescription=if(closed) tr("So liegt es auf dem Handy") else text; role=Role.Button; onClick { touched=true; closed=!closed; true } }) { Column(Modifier.heightIn(min=stageHeight()).padding(24.dp),verticalArrangement=Arrangement.SpaceBetween) {
        // Signs nobody is meant to read. At the largest text they would push the line that explains them out of sight.
        Capped(1.35f) { Box { Text(text+"\n",Modifier.alpha(0f),style=Type.quote()); Text(shown,color=lerp(Ink,OnLight,way),style=Type.quote()) } }
        Row(Modifier.padding(top=20.dp),horizontalArrangement=Arrangement.spacedBy(12.dp),verticalAlignment=Alignment.CenterVertically) {
            Glyph("lock",color=if(closed) Accent else Ink,size=22.dp)
            Crossfade(closed,animationSpec=tween(300),label="who") { Text(if(it) tr("So liegt es auf dem Handy") else tr("So liest du es"),color=Ink,style=Type.note(620)) }
        }
    } }
}
