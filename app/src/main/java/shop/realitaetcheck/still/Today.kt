package shop.realitaetcheck.still

import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.*

/** Every day keeps the same crop of light wherever it appears. */
internal fun seedOf(day: String): Float { val x=LocalDate.parse(day).toEpochDay()*.61803f; return .1f+.8f*(x-floor(x)) }
internal fun ago(years: Int)=when(years) { 1 -> tr("Vor einem Jahr"); 2 -> tr("Vor zwei Jahren"); 3 -> tr("Vor drei Jahren"); else -> tr("Vor %s Jahren",years) }
/** An entry from this date in an earlier year, unless its mood is one the person does not want to meet again. */
internal fun earlierOf(notes: List<Note>,date: LocalDate,personal: Personal): Pair<Int,Note>? {
    if(!personal.earlier) return null
    return notes.firstNotNullOfOrNull { note ->
        val day=LocalDate.parse(note.day)
        if(day.year<date.year && day.month==date.month && day.dayOfMonth==date.dayOfMonth && note.completed && note.mood !in personal.spared) date.year-day.year to note else null
    }
}
@Composable internal fun Capped(most: Float,content: @Composable ()->Unit) {
    val d=LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(d.density,min(d.fontScale,most)),content=content)
}

/**
 * One calendar for Heute and Einträge. At 0 it shows the week of [focus], at 1 the whole month,
 * and in between it follows whatever [progress] says: a finger, a scroll or a spring.
 */
@Composable internal fun Calendar(month: YearMonth,focus: LocalDate,date: LocalDate,days: Map<String,List<Note>>,personal: Personal,scene: Scene,page: String,progress: ()->Float,modifier: Modifier=Modifier,row: Dp=60.dp,onLight: Boolean=false,tile: Dp?=null,change: ((Int)->Unit)?=null,hold: ((String)->Unit)?=null,ahead: Boolean=false,picked: LocalDate?=null,openDay: (String)->Unit) {
    val look=LocalLook.current
    val first=remember(month) { month.atDay(1).minusDays(month.atDay(1).dayOfWeek.value-1L) }
    val rows=remember(month) { ceil((month.atDay(1).dayOfWeek.value-1+month.lengthOfMonth())/7f).toInt() }
    val mine=((focus.toEpochDay()-first.toEpochDay())/7).toInt().coerceIn(0,rows-1)
    val whole=whileVisible(progress)
    val names=listOf(tr("Mo"),tr("Di"),tr("Mi"),tr("Do"),tr("Fr"),tr("Sa"),tr("So"))
    val head=if(change!=null) 48.dp else 0.dp
    Layout(modifier=modifier.fillMaxWidth().semantics { isTraversalGroup=true },contents=listOf(
        { if(whole && change!=null) Row(Modifier.height(48.dp).seen { smooth(.78f,1f,progress()) },verticalAlignment=Alignment.CenterVertically) {
            Text(month.atDay(1).titleDe(if(month.year==date.year) "MMMM" else "MMMM yyyy"),Modifier.weight(1f).semantics { heading() },color=Ink,style=Type.text(620))
            Flat("previous",tr("Voriger Monat")) { change(-1) }
            Flat("chevron",tr("Nächster Monat"),Modifier.offset(x=13.dp)) { change(1) }
        } },
        { if(whole) Weekdays(names,-1,onLight,tile!=null,Modifier.seen { smooth(.78f,1f,progress()) }) },
        { Weekdays(names,if(focus==date) date.dayOfWeek.value-1 else -1,onLight,tile!=null,Modifier.seen { 1f-smooth(0f,.35f,progress()) }) },
        { if(whole) for(r in 0 until rows) key(first.plusDays(r*7L)) {
            Week(r,first.plusDays(r*7L),month,date,days,personal,scene,page,onLight,tile,{ if(r==mine) 1f else smooth(.05f,.7f,progress()) },progress,hold,ahead,picked,openDay)
        } else androidx.compose.animation.AnimatedContent(first.plusDays(mine*7L),Modifier.fillMaxWidth(),transitionSpec={
            // Scrolling through the entries turns the weeks like a counter, in the direction of the finger.
            val from=if(targetState<initialState) 1 else -1
            val turn=if(look.calm) androidx.compose.animation.fadeIn(tween(100)) togetherWith androidx.compose.animation.fadeOut(tween(80))
                else (androidx.compose.animation.slideInVertically(tween(380,easing=FastOutSlowInEasing)) { it*from }+androidx.compose.animation.fadeIn(tween(300,60))) togetherWith (androidx.compose.animation.slideOutVertically(tween(380,easing=FastOutSlowInEasing)) { -it*from }+androidx.compose.animation.fadeOut(tween(240)))
            turn using androidx.compose.animation.SizeTransform(clip=false)
        },label="week") { start ->
            Week(mine,start,month,date,days,personal,scene,page,onLight,tile,{ 1f },progress,hold,ahead,picked,openDay)
        } }
    )) { (title,above,below,weeks),constraints ->
        val p=progress().coerceIn(-.05f,1.05f)
        val free=constraints.copy(minWidth=0,minHeight=0)
        val rowPx=row.toPx(); val headPx=head.toPx(); val labelPx=26.dp.toPx()
        val t=title.map { it.measure(free) }; val u=above.map { it.measure(free) }; val l=below.map { it.measure(free) }
        val w=weeks.map { it.measure(free) }
        val closed=80.dp.toPx(); val open=headPx+labelPx+rows*rowPx-(row-(tile ?: 52.dp)).toPx()
        layout(constraints.maxWidth,mix(closed,open,p).roundToInt()) {
            t.forEach { it.place(0,0) }
            u.forEach { it.place(0,headPx.roundToInt()) }
            l.forEach { it.place(0,(57.dp.toPx()+p*30.dp.toPx()).roundToInt()) }
            w.forEachIndexed { i,placed ->
                val r=if(w.size==1) mine else i
                val y=mix((r-mine)*rowPx,headPx+labelPx+r*rowPx,p)
                // Weeks above come out of the dark and never cross the line of modes.
                placed.placeWithLayer(0,y.roundToInt()) { alpha=if(r==mine) 1f else smooth(-rowPx*.3f,rowPx*.1f,y) }
            }
        }
    }
}
@Composable private fun Flat(icon: String,label: String,modifier: Modifier=Modifier,onClick: ()->Unit) {
    val touch=remember { MutableInteractionSource() }
    Box(modifier.size(48.dp).pressable(touch,pressure(touch),24.dp).clickable(touch,null,role=Role.Button,onClick=onClick).semantics { contentDescription=label },contentAlignment=Alignment.Center) { Glyph(icon,size=20.dp) }
}
@Composable private fun Weekdays(names: List<String>,today: Int,onLight: Boolean,broad: Boolean,modifier: Modifier) = Capped(1.3f) {
    Days7(broad,modifier.clearAndSetSemantics {}) { i,_ -> Text(names[i],Modifier.fillMaxWidth(),color=if(i==today) Ink else if(onLight) Softened else Muted,style=Type.small(550),textAlign=TextAlign.Center,maxLines=1) }
}
/** Seven columns whose outer windows sit flush with the margins. Broad windows share the width, 10 dp apart. Where it is narrow, windows shrink before they touch. */
@Composable private fun Days7(broad: Boolean,modifier: Modifier=Modifier,cell: @Composable (Int,Dp)->Unit) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val window=if(broad) max(34.dp,(maxWidth-60.dp)/7) else ((maxWidth-48.dp)/7).coerceIn(30.dp,42.dp)
        val step=(maxWidth-window)/6
        repeat(7) { i -> Box(Modifier.offset(x=step*i-(step-window)/2).width(step)) { cell(i,window) } }
    }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable private fun Week(index: Int,start: LocalDate,month: YearMonth,date: LocalDate,days: Map<String,List<Note>>,personal: Personal,scene: Scene,page: String,onLight: Boolean,tile: Dp?,alpha: ()->Float,progress: ()->Float,hold: ((String)->Unit)?,ahead: Boolean,picked: LocalDate?,openDay: (String)->Unit) {
    // The finger always finds 52 dp. The window keeps its shape and may be a little smaller.
    val cell=tile ?: 52.dp
    Days7(tile!=null,Modifier.seen(alpha).semantics { traversalIndex=index.toFloat() }) { i,window ->
        val high=tile ?: window*(52f/42f)
        val round=if(tile==null) window/3f else min(window,high)/3.4f
        val day=start.plusDays(i.toLong())
        val note=days[day.toString()]?.firstOrNull()
        val inside=YearMonth.from(day)==month
        val now=day==date
        val touch=remember { MutableInteractionSource() }
        val said=day.formatDe("d. MMMM")+(if(now) tr(", heute") else "")+(note?.let { ", "+(if(it.mood.isBlank()) tr("Eintrag") else personal.nameOf(it.mood).lowercase(Tongue.locale)) } ?: if(ahead) "" else tr(", kein Eintrag"))
        // Days that have come can still be written, days to come cannot.
        val live=if(ahead) day.isAfter(date) else !day.isAfter(date)
        Box(Modifier.fillMaxWidth().height(cell).graphicsLayer { if(!inside) this.alpha=1f-.72f*progress().coerceIn(0f,1f) }
            .then(if(live) Modifier.pressable(touch,pressure(touch),round).combinedClickable(touch,null,role=Role.Button,onClickLabel=if(ahead) tr("Diesen Tag wählen") else if(note!=null) tr("Eintrag lesen") else tr("Eintrag schreiben"),
                onLongClickLabel=if(hold==null) null else tr("Weitere Aktionen"),onLongClick=hold?.let { act -> { act(day.toString()) } }) { openDay(day.toString()) } else Modifier)
            .semantics(mergeDescendants=true) { contentDescription=said },contentAlignment=Alignment.Center) {
            // On black every day that has come is a window. It stays dark until somebody writes.
            Box(Modifier.size(window,high).then(if(note==null && inside && !onLight && live) Modifier.background(Unlit,RoundedCornerShape(round)) else Modifier).onGloballyPositioned { if(note!=null) scene.windows["$page/$day"]=it.boundsInRoot() },contentAlignment=Alignment.Center) {
                if(note!=null) LightPatch(labsOf(personal.colorOf(note)),seedOf(day.toString()),Modifier.fillMaxSize(),round,level=1.05f)
                if(if(ahead) day==picked else now) Spacer(Modifier.fillMaxSize().border(1.5.dp,Accent,RoundedCornerShape(round)))
                Capped(1.35f) { Text(day.dayOfMonth.toString(),Modifier.clearAndSetSemantics {},color=if(note!=null || now && !ahead || day==picked || ahead && live) Ink else if(onLight) Softened else Quiet,style=Type.note(620),maxLines=1) }
            }
        }
    }
}

@Composable internal fun Today(
    scene: Scene,frame: Frame,stage: Backdrop,date: LocalDate,now: java.time.LocalTime,question: String,mode: Mode,setMode: (Mode)->Unit,notes: List<Note>,personal: Personal,active: Boolean,
    monthOpen: Boolean,setMonth: (Boolean)->Unit,holdDay: (String)->Unit,dreamt: (()->Unit)?,turn: (Int)->Unit,write: ()->Unit,openDay: (String)->Unit,open: (Note)->Unit,settings: (String)->Unit
) {
    val look=LocalLook.current
    val density=LocalDensity.current.density
    val scope=rememberCoroutineScope()
    val days=remember(notes) { notes.groupBy(Note::day) }
    var shown by rememberSaveable { mutableStateOf(YearMonth.from(date).toString()) }
    val folded by remember { derivedStateOf { scene.month.value<.01f } }
    LaunchedEffect(folded,date) { if(folded) shown=YearMonth.from(date).toString() }
    val calendar=!frame.large && !frame.low
    val memory=remember(notes,date,personal) { earlierOf(notes,date,personal) }
    val row=if(frame.height<740.dp) 57.dp else 60.dp
    fun another(step: Int) { scope.launch { scene.side.turn(step,density,look) { turn(step) } } }

    Box(Modifier.fillMaxSize().pull(active,220.dp,{ p ->
        // With the month open the same finger first puts it away again, the way it came.
        if(monthOpen && p<0) scene.month.snapTo((1f+p).coerceIn(0f,1f)) else scene.open.snapTo((p*.9f).coerceIn(0f,.36f))
    }) { p,far ->
        if(monthOpen && p<0) { if(far) setMonth(false); scene.month.animateTo(if(far) 0f else 1f,look.of(Springs.day)) }
        else if(far && p>0) write() else scene.open.animateTo(0f,look.of(Springs.action))
    }.semantics { customActions=listOf(CustomAccessibilityAction(tr("Schreiben")) { write(); true }) }) {
        Column(Modifier.fillMaxHeight().width(frame.stageEnd).padding(start=if(frame.wide) frame.rail+frame.inset else frame.margin,end=if(frame.wide) frame.inset else frame.margin,
            top=if(frame.wide) frame.lintel+(if(frame.low) 6.dp else 16.dp) else frame.top+8.dp,bottom=if(frame.wide) frame.lower+frame.action+(if(frame.low) 6.dp else 12.dp) else frame.bar+frame.dockHome+4.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Box(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
                    Words(listOf(tr("Mit Frage"),tr("Frei"),tr("Stimmung")),when(mode) { Mode.GUIDED -> 0; Mode.FREE -> 1; else -> 2 },tr("Art des Eintrags")) { setMode(listOf(Mode.GUIDED,Mode.FREE,Mode.QUICK)[it]) }
                }
                RoundButton("settings",tr("Einstellungen"),stage) { settings("") }
            }
            if(calendar) {
                Spacer(Modifier.height(if(frame.height<740.dp) 10.dp else 22.dp))
                val month=YearMonth.parse(shown)
                Calendar(month,date,date,days,personal,scene,"today",{ scene.month.value },
                    Modifier.widthIn(max=430.dp).pull(active,row*4,{ p -> scene.month.snapTo(((if(monthOpen) 1f else 0f)+p).coerceIn(-.03f,1.05f)) }) { p,far ->
                        val target=if(far) p>0 else monthOpen
                        setMonth(target)
                        scene.month.animateTo(if(target) 1f else 0f,look.of(Springs.day))
                    }.semantics { customActions=listOf(CustomAccessibilityAction(if(monthOpen) tr("Nur die Woche zeigen") else tr("Monat zeigen")) { setMonth(!monthOpen); true }) },
                    row,true,hold=holdDay,change={ step -> shown=month.plusMonths(step.toLong()).toString() },openDay=openDay)
            }
            if(frame.large) Spacer(Modifier.height(frame.height*.09f))
            if(personal.called.isNotBlank() && !frame.low && (frame.large || frame.height>=780.dp)) Text(greeting(now,personal.called),Modifier.seen { (1f-scene.open.value*4f)*(1f-smooth(0f,.4f,scene.month.value)) }.padding(top=if(calendar) 14.dp else 0.dp),color=Ink,style=Type.text(620))
            // The date doubles as the visible way to the calendar.
            val touch=remember { MutableInteractionSource() }
            Row(Modifier.seen { 1f-scene.open.value*4f }.padding(top=if(calendar) (if(frame.height<780.dp || personal.called.isNotBlank()) 0.dp else 14.dp) else 0.dp).heightIn(min=if(calendar) 48.dp else 32.dp).padding(bottom=if(frame.stack) 8.dp else if(frame.roomy && !frame.low) 6.dp else 0.dp)
                .then(if(calendar) Modifier.pressable(touch,pressure(touch),14.dp).clickable(touch,null,role=Role.Button,onClickLabel=if(monthOpen) tr("Kalender schließen") else tr("Kalender öffnen")) { setMonth(!monthOpen) } else Modifier),
                verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)) {
                Text(date.titleDe("EEEE, d. MMMM"),color=OnLight,style=Type.text(550))
                if(calendar) Glyph("down",Modifier.graphicsLayer { rotationZ=180f*scene.month.value.coerceIn(0f,1f) },OnLight,17.dp)
            }
            val most=if(frame.roomy && !frame.low) 44 else 30
            Box(Modifier.fillMaxWidth().weight(1f).sideways(scene.side,active && mode==Mode.GUIDED) { another(it) }) {
                HomeQuestion(scene,question,most,{ if(calendar) scene.month.value else 0f },Modifier.fillMaxSize().widthIn(max=if(frame.large) 660.dp else 600.dp)) {
                    val fades=Modifier.seen { 1f-smooth(0f,.5f,scene.month.value) }
                    if(mode==Mode.GUIDED && !monthOpen) TextAction(tr("Andere Frage"),fades,enabled=true,icon="turn") { if(!scene.side.fade.isRunning) another(1) }
                    if(dreamt!=null && !monthOpen) TextAction(tr("Hast du geträumt?"),fades,icon="dreams",onClick=dreamt)
                    else if(memory!=null && !monthOpen && !frame.low && !frame.stack) TextAction(ago(memory.first),fades,icon="previous") { open(memory.second) }
                }
            }
        }
        if(frame.large) Aside(frame,notes,date,days,personal,scene,holdDay,openDay,open,settings)
    }
}

/** What makes the journal somebody's own. Shown until the first entry exists. */
@Composable internal fun ColumnScope.Beginnings(settings: (String)->Unit) {
    RowLink(tr("Fragen, die zu dir passen"),tr("Familie, Arbeit, Freundschaft oder eigene"),leading={ Glyph("turn",color=Accent) }) { settings("questions") }
    RowLink(tr("Leise erinnern lassen"),tr("Einmal am Tag, nur wenn du willst"),line=true,leading={ Glyph("clock",color=Accent) }) { settings("moment") }
    RowLink(tr("Bleibt auf diesem Gerät"),tr("Verschlüsselt und ohne Konto"),line=true,leading={ Glyph("lock",color=Accent) }) { settings("privacy") }
}

/** On a tablet the month stands beside the light, with the last days below it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable private fun BoxScope.Aside(frame: Frame,notes: List<Note>,date: LocalDate,days: Map<String,List<Note>>,personal: Personal,scene: Scene,holdDay: (String)->Unit,openDay: (String)->Unit,open: (Note)->Unit,settings: (String)->Unit) {
    var shown by rememberSaveable { mutableStateOf(YearMonth.from(date).toString()) }
    val month=YearMonth.parse(shown)
    Column(Modifier.align(Alignment.TopEnd).width(frame.aside).fillMaxHeight().padding(start=36.dp,end=36.dp+frame.right,top=frame.lintel+16.dp,bottom=frame.sill+8.dp)) {
        Calendar(month,date,date,days,personal,scene,"today",{ 1f },row=57.dp,hold=holdDay,change={ step -> shown=month.plusMonths(step.toLong()).toString() },openDay=openDay)
        Spacer(Modifier.height(if(frame.height<760.dp) 16.dp else 26.dp))
        if(notes.isEmpty()) {
            Text(tr("Jeder Tag bekommt das Licht seiner Stimmung."),Modifier.padding(bottom=10.dp),color=Ink,style=Type.text(620))
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) { Beginnings(settings) }
        } else {
            Text(tr("Letzte Tage"),Modifier.padding(bottom=6.dp).semantics { heading() },color=Muted,style=Type.note(620))
            BoxWithConstraints(Modifier.weight(1f)) {
                val each=78.dp*LocalDensity.current.fontScale.coerceIn(1f,1.6f)
                val fit=(maxHeight/each).toInt().coerceIn(1,5)
                Column { notes.take(fit).forEachIndexed { i,note -> key(note.id) {
                    val touch=remember { MutableInteractionSource() }
                    if(i>0) FineLine()
                    Row(Modifier.fillMaxWidth().height(each-1.dp).pressable(touch,pressure(touch),18.dp).combinedClickable(touch,null,role=Role.Button,onLongClickLabel=tr("Weitere Aktionen"),onLongClick={ holdDay(note.day) }) { open(note) },verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                        LightPatch(labsOf(personal.colorOf(note)),seedOf(note.day),Modifier.size(52.dp),16.dp,center=false)
                        Column(Modifier.weight(1f)) {
                            Text(note.headline,color=Ink,style=Type.text(620),maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                            Body(LocalDate.parse(note.day).titleDe("EEEE")+(if(note.mood.isBlank()) "" else ", "+personal.nameOf(note.mood).lowercase(Tongue.locale)),lines=1)
                        }
                    }
                } } }
            }
        }
    }
}
