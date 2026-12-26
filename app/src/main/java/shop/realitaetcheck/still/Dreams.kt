package shop.realitaetcheck.still

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.layer.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.*

/** Something that came up in more than one dream, and in which ones. */
internal data class Motif(val word: String,val dreams: Set<String>,val palette: Int)

private val small=setOf("mann","frau","leute","menschen","jemand","traum","träume","mal","tag","nacht","morgen","abend","uhr","zeit","stunde","minuten","moment","anfang","ende","seite","art","weise","ding","dinge","sache","sachen","teil","stück","gefühl","ich","er","sie","es","wir",
    "about","after","again","because","before","could","dream","dreamt","every","first","found","going","their","there","these","thing","things","think","those","through","under","until","where","which","while","would","people","someone","something","suddenly","always","really","still","around","other","being")

/**
 * What returns from dream to dream, found on the device. In German nouns carry a capital letter, which is all the
 * grammar this needs; elsewhere the longer words have to do. What the person tagged always counts.
 */
internal fun motifs(dreams: List<Note>,personal: Personal=Personal(),most: Int=7): List<Motif> {
    val german=Tongue.code=="de"
    val stop=if(german) small else small+Tongue.word("@small").split('|')
    val found=LinkedHashMap<String,Pair<String,MutableSet<String>>>()
    fun add(word: String,id: String) {
        val key=word.lowercase(Tongue.locale)
        if(key in stop) return
        // One tree and many trees are the same picture.
        val home=found.keys.firstOrNull { it==key || min(it.length,key.length)>=4 && abs(it.length-key.length)<=2 && (it.startsWith(key) || key.startsWith(it)) } ?: key
        val old=found[home]
        found[home]=(if(old!=null && old.first.length<=word.length) old.first else word) to (old?.second ?: mutableSetOf()).apply { add(id) }
    }
    dreams.sortedBy(Note::day).forEach { note ->
        note.tags.split(',').map(String::trim).filter(String::isNotBlank).forEach { add(it,note.id) }
        for(sentence in note.own.split(Regex("[.!?\\n:„“\"»«]+"))) sentence.trim().split(Regex("[^\\p{L}-]+")).filter(String::isNotBlank).forEachIndexed { i,w ->
            if(if(german) i>0 && w.length>=3 && w[0].isUpperCase() && w.drop(1).none(Char::isUpperCase) else w.length>=5) add(w,note.id)
        }
    }
    val light=dreams.associate { it.id to personal.colorOf(it) }
    return found.values.filter { it.second.size>=2 }.sortedWith(compareByDescending<Pair<String,Set<String>>> { it.second.size }.thenBy { it.first }).take(most).map { (word,ids) ->
        Motif(word.replaceFirstChar(Char::uppercase),ids,ids.mapNotNull { light[it] }.groupingBy { it }.eachCount().maxByOrNull { it.value }?.key ?: 2)
    }
}
private val returning=Once<List<Motif>>()
/** The motifs of these dreams, worked out only when something changed. */
internal fun again(dreams: List<Note>,personal: Personal)=returning.of(dreams,personal,Tongue.code) { motifs(dreams,personal) }
/** The night a dream belongs to, named after the morning it ended with. */
internal fun nightOf(note: Note,year: Boolean=false): String = LocalDate.parse(note.day).let { tr("Nacht auf %s",it.formatDe(if(year || it.year!=Clock.date().year) "EEEE, d. MMMM yyyy" else "EEEE, d. MMMM")) }

/**
 * Träume is built like Heute: the question in the light, with the two ways to answer at its foot, and beside or
 * below it the nights that are already kept. The light is the one of the latest dream.
 */
@Composable internal fun Dreams(
    frame: Frame,dreams: List<Note>,personal: Personal,date: LocalDate,question: String,active: Boolean,ready: Boolean,
    turn: (Int)->Unit,write: ()->Unit,speak: ()->Unit,open: (Note)->Unit,hold: (Note)->Unit,settings: (String)->Unit
) {
    val calm=LocalLook.current.calm
    var picked by rememberSaveable { mutableStateOf("") }
    val again=remember(dreams,personal) { again(dreams,personal) }
    val motif=again.firstOrNull { it.word==picked }
    val single=dreams.any { it.day==picked }
    BackGesture(active && (motif!=null || single) && LocalSheets.current.current==null,{ _,_ -> },{}) { picked="" }
    var nightly by rememberSaveable { mutableStateOf(false) }
    // Each picture comes together once per visit, not every time it is scrolled back into view.
    val met=remember { mutableSetOf<String>() }
    val shown=if(motif!=null) dreams.filter { it.id in motif.dreams } else if(single) dreams.filter { it.day==picked } else dreams
    val hero: @Composable (Modifier)->Unit={ Night(frame,dreams,personal,date,question,active,ready,it,turn,write,speak,settings,null) }
    // With very large letters the names would not fit a picture, so they stay a line of words.
    val tabs: @Composable ()->Unit={
        if(again.isNotEmpty()) Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Words(listOf(tr("Alle"))+again.map { "${it.word} ${it.dreams.size}" },again.indexOf(motif)+1,tr("Was wiederkehrt")) { picked=if(it==0) "" else again[it-1].word }
        }
    }
    // One dream is no picture yet.
    val drawn=again.isNotEmpty() || dreams.count { it.day>date.minusDays(NIGHTS.toLong()).toString() }>=2
    fun LazyListScope.nights() {
        if(drawn) item(key="graph") { DreamGraphs(dreams,again,personal,date,nightly,{ nightly=it },if(motif!=null || single) picked else "",if(frame.low) 168.dp else if(again.size<=4) 208.dp else 252.dp,met) { picked=it } }
        if(dreams.isEmpty()) item(key="none") { Column(Modifier.padding(top=10.dp)) {
            Body(tr("Ein paar Worte nach dem Aufwachen genügen."),Modifier.padding(bottom=10.dp))
            RowLink(tr("Morgens nach dem Traum fragen"),tr("Leise, bevor er verblasst"),leading={ Glyph("clock",color=Accent) }) { settings("moment") }
            RowLink(tr("Bleibt auf diesem Gerät"),tr("Verschlüsselt und ohne Konto"),line=true,leading={ Glyph("lock",color=Accent) }) { settings("privacy") }
        } }
        shown.groupBy { it.day.take(7) }.forEach { (month,all) ->
            val first=LocalDate.parse("$month-01")
            item(key=month) { Text(first.titleDe(if(first.year==date.year) "LLLL" else "LLLL yyyy"),(if(calm) Modifier else Modifier.animateItem()).padding(top=14.dp,bottom=2.dp).semantics { heading() },color=Muted,style=Type.note(620)) }
            itemsIndexed(all,{ _,it -> it.id }) { i,note -> NoteRow(note,personal,i>0,if(calm) Modifier else Modifier.animateItem(),window=true,hold={ hold(note) }) { open(note) } }
        }
    }
    // The margin belongs to the list, not to what stands around it: smoke may drift past the edge of its picture without being cut.
    fun pad(left: Dp,right: Dp)=PaddingValues(start=left,end=right,bottom=26.dp)
    if(frame.wide) Row(Modifier.fillMaxSize()) {
        // The same light in the same place as on Heute, so changing the tab changes the question and not the room.
        hero(Modifier.padding(start=frame.rail,top=frame.lintel,bottom=frame.sill).width(frame.half-frame.rail).fillMaxHeight())
        Column(Modifier.weight(1f).fillMaxHeight().padding(top=frame.lintel+(if(frame.low) 2.dp else 16.dp),bottom=frame.sill)) {
            LazyColumn(Modifier.weight(1f).faded(4.dp,20.dp),contentPadding=pad(frame.gap,frame.gap+frame.right)) { nights() }
        }
    } else if(frame.stack || frame.height<620.dp) {
        // Very large letters: everything moves together, so the list never shrinks to a slit.
        Box(Modifier.fillMaxSize().padding(bottom=frame.bar)) {
            val place=rememberLazyListState()
            LazyColumn(Modifier.fillMaxSize().faded(0.dp,20.dp),place,contentPadding=pad(0.dp,0.dp)) {
                item(key="night") { hero(Modifier.fillMaxWidth()) }
                item(key="tabs") { Box(Modifier.padding(horizontal=frame.margin)) { tabs() } }
                item(key="nights") { Column(Modifier.padding(horizontal=frame.margin)) {
                    if(dreams.isEmpty()) Body(tr("Ein paar Worte nach dem Aufwachen genügen."),Modifier.padding(top=16.dp))
                    shown.forEachIndexed { i,note -> key(note.id) { NoteRow(note,personal,i>0,month=true,window=true,hold={ hold(note) }) { open(note) } } }
                } }
            }
            if(place.canScrollBackward) Spacer(Modifier.fillMaxWidth().height(frame.top).background(Ground.copy(alpha=.72f)))
        }
    } else Box(Modifier.fillMaxSize().padding(bottom=frame.bar)) {
        val look=LocalLook.current; val scope=rememberCoroutineScope(); val density=LocalDensity.current
        val list=rememberLazyListState()
        // The nights run on under the light. How far they have gone is how far the question has folded: one movement, never two.
        var full by remember { mutableFloatStateOf(0f) }; var way by remember { mutableFloatStateOf(0f) }
        val gone={ list.layoutInfo.visibleItemsInfo.let { all -> if(all.isEmpty()) (if(list.firstVisibleItemIndex>0) Float.MAX_VALUE else 0f) else all.first().let { if(it.index==0) -it.offset.toFloat() else Float.MAX_VALUE } } }
        val open: ()->Float=remember(list) { { if(way<=0f) 1f else (1f-gone()/way).coerceIn(0f,1f) } }
        LaunchedEffect(list) { snapshotFlow { list.isScrollInProgress }.collect { moving -> if(!moving) { val p=open(); if(p>0f && p<1f) scope.launch {
            if(p<.5f) list.animateScrollBy(way*p+1f,look.of(Springs.day))
            if(open()>0f) list.animateScrollBy(-gone(),look.of(Springs.day))
        } } } }
        val page=rememberGraphicsLayer(); val soft=rememberGraphicsLayer()
        Box(Modifier.fillMaxSize().drawWithContent {
            page.record { this@drawWithContent.drawContent() }; drawLayer(page)
            val low=full-way*(1f-open()); val near=smooth(.6f,1f,1f-open())
            if(near>.01f) hem(page,soft,low,frame.round.toPx(),near)
        },contentAlignment=Alignment.TopCenter) {
            val margin=frame.margin
            LazyColumn(Modifier.widthIn(max=640.dp+margin*2).fillMaxSize().faded(0.dp,20.dp),list,contentPadding=PaddingValues(start=margin,end=margin,top=with(density) { full.toDp() }+8.dp,bottom=26.dp)) { nights() }
        }
        Night(frame,dreams,personal,date,question,active,ready,Modifier.fillMaxWidth().scrollable(list,Orientation.Vertical,reverseDirection=true),turn,write,speak,settings,open) { f,w -> full=f; way=w }
    }
}

/** Below the light the nights grow a little darker and lose their sharpness, along its round edge. */
private fun DrawScope.hem(page: GraphicsLayer,soft: GraphicsLayer,low: Float,round: Float,much: Float) {
    val u=density; val area=Rect(0f,0f,size.width,min(size.height,low+40*u))
    fun shape(canvas: Canvas,down: Float,blur: Float,color: Color) = canvas.nativeCanvas.drawRoundRect(-6*u,-round*2,size.width+6*u,low+down,round,round,
        android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { this.color=color.toArgb(); maskFilter=android.graphics.BlurMaskFilter(blur,android.graphics.BlurMaskFilter.Blur.NORMAL) })
    if(android.os.Build.VERSION.SDK_INT>=31) {
        // Half the pixels each way: what is blurred does not need more.
        soft.renderEffect=BlurEffect(1.6f*u,1.6f*u,TileMode.Decal)
        soft.record(size=IntSize((size.width/2).roundToInt(),(area.height/2).roundToInt())) { drawRect(Ground); scale(.5f,.5f,Offset.Zero) { drawLayer(page) } }
        val canvas=drawContext.canvas
        canvas.saveLayer(area,Paint().apply { alpha=much }); scale(2f,2f,Offset.Zero) { drawLayer(soft) }
        canvas.saveLayer(area,Paint().apply { blendMode=BlendMode.DstIn }); shape(canvas,8*u,7*u,Color.Black); canvas.restore(); canvas.restore()
    }
    shape(drawContext.canvas,5*u,11*u,Ground.copy(alpha=.72f*much))
}

/**
 * The question about last night. Its light and its two actions stand exactly as on Heute. With a [fold] it follows the list
 * below: from 1 to 0 the question leaves and both actions travel up into the first line. [tell] gets the full height and how much of it goes.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Night(frame: Frame,dreams: List<Note>,personal: Personal,date: LocalDate,question: String,active: Boolean,ready: Boolean,modifier: Modifier,turn: (Int)->Unit,write: ()->Unit,speak: ()->Unit,settings: (String)->Unit,fold: (()->Float)?,tell: (Float,Float)->Unit={ _,_ -> }) {
    val back=rememberBackdrop()
    val ambient=LocalAmbient.current
    val look=LocalLook.current
    val density=LocalDensity.current.density
    val scope=rememberCoroutineScope()
    val side=remember { Sideways() }
    val last=dreams.firstOrNull()
    var bed by remember { mutableStateOf(Rect.Zero) }
    fun another(step: Int) { scope.launch { side.turn(step,density,look) { turn(step) } } }
    val inset=if(frame.wide) frame.inset else frame.margin
    Box(modifier) {
        LightPatch(labsOf(last?.let { personal.colorOf(it) } ?: 2),last?.let { seedOf(it.day) } ?: .62f,Modifier.matchParentSize(),if(frame.wide) frame.round else 0.dp,crop=false,center=false,bottom=frame.round,quiet=1f,bed=bed,into=back) { ambient?.time ?: 0f }
        if(fold!=null) {
            val open=fold; val kept=remember { floatArrayOf(0f) }
            val asking=whileVisible(open)
            Layout(modifier=Modifier.fillMaxWidth().clipToBounds(),contents=listOf(
                { Box(Modifier.fillMaxWidth().padding(start=frame.margin,end=frame.margin+56.dp).heightIn(min=48.dp),contentAlignment=Alignment.CenterStart) {
                    val whole=tr("Nacht auf %s",date.formatDe("EEEE, d. MMMM"))
                    if(asking) Text(if(whole.length>34) tr("Nacht auf %s",date.formatDe("EE, d. MMMM")) else whole,Modifier.seen { smooth(.45f,.85f,open()) },color=OnLight,style=Type.text(550))
                    Text(date.formatDe("EE, d. MMMM"),Modifier.padding(end=112.dp).seen { 1f-smooth(.05f,.4f,open()) }.then(if(asking) Modifier.clearAndSetSemantics {} else Modifier.semantics { heading() }),color=OnLight,style=Type.text(550),maxLines=1,overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                } },
                { RoundButton("settings",tr("Einstellungen"),back) { settings("") } },
                { if(asking) Box(Modifier.fillMaxWidth().seen { smooth(.4f,1f,open()) }.sideways(side,active) { another(it) }) {
                    Column(Modifier.fillMaxWidth().padding(horizontal=inset).padding(top=18.dp,bottom=14.dp).shifted(side)) {
                        Title(question,Modifier.widthIn(max=600.dp).onGloballyPositioned { p -> if(open()>=1f) {
                            val at=p.positionInRoot()-back.origin
                            bed=Rect(-4000f,at.y-26*density,8000f,at.y+p.size.height+30*density)
                        } },size=if(frame.roomy && !frame.low) 44 else 30)
                        TextAction(tr("Andere Frage"),Modifier.padding(top=4.dp),icon="turn") { if(!side.fade.isRunning) another(1) }
                    }
                } },
                { Way(tr("Schreiben"),tr("Traum aufschreiben"),"pen",back,.45f,ready,frame.action/2,open,write); Way(tr("Sprechen"),tr("Traum erzählen"),"mic",back,.15f,ready,frame.action/2,open,speak) }
            )) { (line,gear,ask,ways),constraints ->
                val p=open(); val w=constraints.maxWidth
                fun Dp.n()=roundToPx()
                val free=constraints.copy(minWidth=0,minHeight=0)
                val top=(frame.top+8.dp).n(); val small=48.dp.n()
                val l=line.map { it.measure(free) }; val g=gear.map { it.measure(free) }; val q=ask.map { it.measure(free) }
                val head=max(small,l.maxOf { it.height })
                q.firstOrNull()?.let { kept[0]=it.height.toFloat() }
                val asked=q.firstOrNull()?.height?.toFloat() ?: kept[0]
                val high=frame.action.n(); val hug=frame.hug.n(); val gap=10.dp.n(); val half=(w-2*hug-gap)/2
                val full=top+head+asked+high+hug; val low=(top+head+10.dp.n()).toFloat()
                tell(full.toFloat(),full-low)
                val size=mix(small.toFloat(),high.toFloat(),p).roundToInt(); val broad=mix(small.toFloat(),half.toFloat(),p).roundToInt()
                val b=ways.map { it.measure(Constraints.fixed(broad,size)) }
                val right=w-frame.margin.n()-small
                layout(w,mix(low,full,p).roundToInt()) {
                    l.forEach { it.place(0,top+(head-it.height)/2) }
                    q.forEach { it.place(0,top+head-((1-p)*asked*.35f).roundToInt()) }
                    g.forEach { it.place(right,top) }
                    b.forEachIndexed { i,it -> it.place(mix((right-(2-i)*(small+4.dp.n())).toFloat(),(hug+i*(half+gap)).toFloat(),p).roundToInt(),mix(top.toFloat(),full-hug-high,p).roundToInt()) }
                }
            }
        } else Column(Modifier.fillMaxWidth().then(if(frame.wide) Modifier.fillMaxHeight() else Modifier).padding(top=if(frame.wide) (if(frame.low) 6.dp else 16.dp) else frame.top+8.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal=inset),verticalAlignment=Alignment.CenterVertically) {
                // Where the full weekday would break the line, its short form does.
                val night=tr("Nacht auf %s",date.formatDe("EEEE, d. MMMM"))
                Text(if(frame.wide && !frame.large || night.length>34) tr("Nacht auf %s",date.formatDe("EE, d. MMMM")) else night,Modifier.weight(1f),color=OnLight,style=Type.text(550))
                RoundButton("settings",tr("Einstellungen"),back) { settings("") }
            }
            if(frame.large) Spacer(Modifier.height(frame.height*.16f))
            Box(Modifier.fillMaxWidth().then(if(frame.wide) Modifier.weight(1f) else Modifier).sideways(side,active) { another(it) }) {
                Column(Modifier.fillMaxWidth().padding(horizontal=inset).padding(top=if(frame.low) 2.dp else 18.dp,bottom=if(frame.low) 0.dp else 14.dp).shifted(side)) {
                    Title(question,Modifier.widthIn(max=if(frame.large) 660.dp else 600.dp).onGloballyPositioned { p ->
                        val at=p.positionInRoot()-back.origin
                        bed=Rect(-4000f,at.y-26*density,8000f,at.y+p.size.height+30*density)
                    },size=if(frame.roomy && !frame.low && (!frame.wide || frame.large)) 44 else 30)
                    TextAction(tr("Andere Frage"),Modifier.padding(top=4.dp),icon="turn") { if(!side.fade.isRunning) another(1) }
                }
            }
            Capture(back,frame,ready,write,speak)
        }
    }
}

/** One of the two actions while the page above the nights folds: a wide button with its name, or a round one with its sign. */
@Composable private fun Way(label: String,said: String,icon: String,source: Backdrop,tint: Float,enabled: Boolean,round: Dp,open: ()->Float,go: ()->Unit) {
    val touch=remember { MutableInteractionSource() }; val press=pressure(touch); val feel=LocalHapticFeedback.current; val place=rememberPlace()
    Box(Modifier.place(place).pressable(touch,press,round).glass(source,round,if(enabled) tint else 0f) { press.value }
        .clickable(touch,null,enabled=enabled,role=Role.Button) { place.mark(); feel.performHapticFeedback(HapticFeedbackType.ContextClick); go() }.semantics { contentDescription=said },contentAlignment=Alignment.Center) {
        Row(verticalAlignment=Alignment.CenterVertically) {
            val shade=if(enabled) Ink else Quiet
            Glyph(icon,color=shade,size=20.dp)
            Text(label,Modifier.clipToBounds().layout { m,c -> val t=m.measure(Constraints()); val k=smooth(.3f,.9f,open()); val gap=10.dp.roundToPx()
                layout(((t.width+gap)*k).roundToInt().coerceAtMost(c.maxWidth),t.height) { t.place((gap*k).roundToInt(),0) } }.seen { smooth(.5f,.95f,open()) },color=shade,style=Type.text(620),maxLines=1,softWrap=false)
        }
    }
}

/** Half awake, the voice is quicker than the thumb. So both ways stand side by side and weigh the same. */
@Composable private fun Capture(source: Backdrop,frame: Frame,ready: Boolean,write: ()->Unit,speak: ()->Unit) {
    val ways: @Composable (Modifier)->Unit={ m ->
        GlassAction(tr("Schreiben"),m.semantics { contentDescription=tr("Traum aufschreiben") },"pen",source,.45f,ready,frame.action,onClick=write)
        GlassAction(tr("Sprechen"),m.semantics { contentDescription=tr("Traum erzählen") },"mic",source,.15f,ready,frame.action,onClick=speak)
    }
    val room=Modifier.fillMaxWidth().padding(start=frame.hug,end=frame.hug,bottom=frame.hug)
    if(frame.stack) Column(room,verticalArrangement=Arrangement.spacedBy(10.dp)) { ways(Modifier.fillMaxWidth()) }
    else Row(room,horizontalArrangement=Arrangement.spacedBy(10.dp)) { ways(Modifier.weight(1f)) }
}

/** What stands below a dream: what it shares with others, and on request a reading of it. */
@Composable internal fun Reading(note: Note,dreams: List<Note>,personal: Personal,vm: JournalModel,pro: Boolean,offerPro: (String)->Unit,connect: ()->Unit) {
    val sheets=LocalSheets.current
    val shared=remember(note,dreams,personal) { motifs(dreams,personal,99).filter { note.id in it.dreams }.take(3).map(Motif::word) }
    Column {
        if(shared.isNotEmpty()) Body(if(shared.size==1) tr("%s kam auch in einem anderen Traum vor.",shared[0]) else tr("%s kamen auch in anderen Träumen vor.",together(shared)),Modifier.padding(top=26.dp),color=OnLight)
        fun ask() { if(!pro) offerPro(tr("Deutungen gehören zu Still Pro.")) else if(!vm.ai.enabled) connect() else sheets.consent(vm.ai,note.own.length) { vm.interpret(note) } }
        if(note.reflection.isNotBlank()) {
            Text(tr("Eine mögliche Deutung"),Modifier.padding(top=30.dp,bottom=6.dp).semantics { heading() },color=Muted,style=Type.note(620))
            Text(note.reflection,color=Ink,style=Type.text())
            Body(tr("Was er bedeutet, weißt nur du."),Modifier.padding(top=10.dp))
            AiFoot(vm,note.reflection)
        }
        if(vm.waiting) Waiting { vm.stopAi() }
        else if(note.own.isNotBlank()) FlowRowActions {
            TextAction(if(note.reflection.isBlank()) tr("Traum deuten lassen") else tr("Noch einmal deuten"),icon=if(pro) "dreams" else "lock",color=Accent) { ask() }
            if(note.reflection.isNotBlank()) TextAction(tr("Deutung entfernen"),color=Muted) { vm.updateEntry(note.copy(reflection="",updated=System.currentTimeMillis())) }
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun FlowRowActions(content: @Composable ()->Unit) = FlowRow(Modifier.padding(top=14.dp),horizontalArrangement=Arrangement.spacedBy(20.dp)) { content() }
