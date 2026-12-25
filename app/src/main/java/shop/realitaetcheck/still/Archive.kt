package shop.realitaetcheck.still

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.relocation.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.focus.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.*

@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun NoteRow(note: Note,personal: Personal,line: Boolean,modifier: Modifier=Modifier,chosen: Boolean=false,month: Boolean=false,window: Boolean=false,tall: Dp=85.dp,hold: (()->Unit)?=null,onClick: ()->Unit) {
    val day=LocalDate.parse(note.day)
    val touch=remember { MutableInteractionSource() }
    val place=rememberPlace()
    val stacked=LocalDensity.current.fontScale>=1.5f
    Column(modifier.fillMaxWidth()) {
        if(line) FineLine()
        Row(Modifier.place(place).fillMaxWidth().heightIn(min=tall).pressable(touch,pressure(touch),16.dp).combinedClickable(touch,null,role=Role.Button,onLongClickLabel=if(hold==null) null else tr("Weitere Aktionen"),onLongClick=hold?.let { act -> { place.mark(); act() } },onClick=onClick)
            .semantics { if(chosen) selected=true }.padding(vertical=14.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
            // A night keeps the light it had, as a day does in the calendar.
            if(window) Capped(1.35f) { Box(Modifier.size(52.dp).semantics(mergeDescendants=true) { contentDescription=day.formatDe("EEEE, d. MMMM") },contentAlignment=Alignment.Center) {
                LightPatch(labsOf(personal.colorOf(note)),seedOf(note.day),Modifier.matchParentSize(),15.dp,level=1.05f)
                Text(day.dayOfMonth.toString(),color=Ink,style=Type.text(620),maxLines=1)
            } }
            else Capped(1.5f) { Column(Modifier.width(42.dp).semantics(mergeDescendants=true) { contentDescription=day.formatDe("EEEE, d. MMMM") },horizontalAlignment=Alignment.CenterHorizontally) {
                Text(day.dayOfMonth.toString(),color=if(chosen) Accent else Ink,style=Type.head(),maxLines=1)
                Text(day.formatDe(if(month) "MMM" else "EE").removeSuffix("."),color=Muted,style=Type.small(),maxLines=1)
            } }
            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(1.dp)) {
                Text(note.headline,color=Ink,style=Type.text(620),maxLines=if(stacked) 2 else 1,overflow=TextOverflow.Ellipsis)
                val rest=note.own.replace('\n',' ').let { if(note.title.isBlank()) it.drop(note.headline.length).trim() else it }
                val preview=listOf(if(note.mood.isBlank() || note.headline==note.mood) "" else personal.nameOf(note.mood)+".",if(note.completed) "" else tr("Entwurf."),rest).filter(String::isNotBlank).joinToString(" ")
                if(preview.isNotBlank()) Body(preview,lines=if(stacked) 2 else 1)
            }
            if(note.favorite) Glyph("bookmark",Modifier.semantics { contentDescription=tr("Mit Lesezeichen") },Accent,16.dp,filled=true)
        }
    }
}

@Composable internal fun Archive(
    scene: Scene,frame: Frame,stage: Backdrop,notes: List<Note>,personal: Personal,date: LocalDate,searching: Boolean,setSearching: (Boolean)->Unit,query: String,setQuery: (String)->Unit,
    dayFilter: String?,setDayFilter: (String?)->Unit,selected: Note?,pane: Boolean,vm: JournalModel,holdDay: (String)->Unit,openDay: (String)->Unit,open: (Note)->Unit,edit: (Note)->Unit,favorite: (Note)->Unit,delete: (Note)->Unit,write: ()->Unit,settings: (String)->Unit
) {
    val look=LocalLook.current
    val density=LocalDensity.current
    val sheets=LocalSheets.current
    val scope=rememberCoroutineScope()
    val feel=LocalHapticFeedback.current
    val days=remember(notes) { notes.groupBy(Note::day) }
    var monthKey by rememberSaveable { mutableStateOf(YearMonth.from(dayFilter?.let(LocalDate::parse) ?: date).toString()) }
    val month=YearMonth.parse(monthKey)
    var marked by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(dayFilter) { dayFilter?.let { monthKey=YearMonth.from(LocalDate.parse(it)).toString() } }
    val whole=searching || marked
    val shown=remember(notes,monthKey,query,searching,marked,dayFilter) { notes.filter { note ->
        (whole || YearMonth.from(LocalDate.parse(note.day))==month) && (!marked || note.favorite) && (dayFilter==null || whole || note.day==dayFilter) &&
            (!searching || query.isBlank() || listOf(note.title,note.own,note.tags,note.mood,personal.nameOf(note.mood)).any { it.contains(query.trim(),true) })
    } }
    val fold=remember { Animatable(1f) }
    val list=rememberLazyListState()
    val side=remember { Sideways() }
    // Before the first entry a tablet has nothing to read beside the month, so the month itself takes the room.
    val first=notes.isEmpty() && (pane && frame.large || frame.roomy && !pane && frame.height>1000.dp)
    val weeks=ceil((month.atDay(1).dayOfWeek.value-1+month.lengthOfMonth())/7f).toInt()
    val row=if(first) ((if(pane) frame.height-frame.top-max(frame.bottom,frame.rim)-150.dp else frame.height*.46f)/weeks).coerceIn(57.dp,124.dp) else if(frame.height<740.dp || pane) 57.dp else 60.dp
    val travel=with(density) { (row*4+28.dp).toPx() }
    LaunchedEffect(monthKey) { list.scrollToItem(0); if(fold.value<1f) fold.animateTo(1f,look.of(Springs.day)) }
    // Scrolling down folds the month into the week of the entry on top. Pulling at the top opens it again.
    val folding=remember(travel) { object : NestedScrollConnection {
        override fun onPreScroll(available: Offset,source: NestedScrollSource): Offset {
            if(available.y>=0 || fold.value<=0f) return Offset.Zero
            val next=(fold.value+available.y/travel).coerceAtLeast(0f); val used=(next-fold.value)*travel
            scope.launch(start=kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { fold.snapTo(next) }
            return Offset(0f,used)
        }
        override fun onPostScroll(consumed: Offset,available: Offset,source: NestedScrollSource): Offset {
            if(available.y<=0 || fold.value>=1f) return Offset.Zero
            val next=(fold.value+available.y/travel).coerceAtMost(1f); val used=(next-fold.value)*travel
            scope.launch(start=kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { fold.snapTo(next) }
            return Offset(0f,used)
        }
        override suspend fun onPreFling(available: Velocity): Velocity {
            if(fold.value<=0f || fold.value>=1f) return Velocity.Zero
            fold.animateTo(if(available.y<-300) 0f else if(available.y>300) 1f else fold.value.roundToInt().toFloat(),look.of(Springs.day))
            return available
        }
    } }
    val focusDay by remember(shown,monthKey) { derivedStateOf {
        shown.getOrNull(list.firstVisibleItemIndex)?.let { LocalDate.parse(it.day) } ?: if(YearMonth.from(date)==month) date else month.atDay(1)
    } }
    fun turn(step: Int) { scope.launch { side.turn(step,density.density,look) { setDayFilter(null); monthKey=month.plusMonths(step.toLong()).toString() } } }
    fun actions(note: Note) { feel.performHapticFeedback(HapticFeedbackType.LongPress); sheets.entry(note,edit,favorite,delete) }

    val page: @Composable (Modifier)->Unit={ modifier -> Column(modifier.padding(top=frame.top+(if(pane) 10.dp else if(frame.low) 2.dp else 8.dp))) {
        if(searching) SearchField(stage,query,setQuery) { setSearching(false) }
        else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            val touch=remember { MutableInteractionSource() }
            val place=rememberPlace()
            Row(Modifier.weight(1f).place(place).heightIn(min=48.dp).then(if(marked) Modifier else Modifier.pressable(touch,pressure(touch),14.dp).clickable(touch,null,role=Role.Button,onClickLabel=tr("Monat wählen")) {
                place.mark()
                sheets.show(tr("Monat wählen")) { close -> Months(notes,month,date,personal) { monthKey=it.toString(); setDayFilter(null); close() } }
            }),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                Capped(1.3f) { Text(if(marked) tr("Gemerkt") else month.atDay(1).titleDe("MMMM"),Modifier.weight(1f,false).semantics { heading() },color=Ink,style=titleStyle(30,38),maxLines=1) }
                if(!marked) { if(month.year!=date.year) Body(month.year.toString()); Glyph("down",color=Muted,size=20.dp) }
            }
            RoundButton("search",tr("Einträge durchsuchen"),stage) { setSearching(true) }
            RoundButton("bookmark",if(marked) tr("Alle Einträge zeigen") else tr("Nur Lesezeichen"),stage,selected=marked) { marked=!marked }
        }
        Spacer(Modifier.height(if(frame.low) 4.dp else 18.dp))
        Column(Modifier.weight(1f).nestedScroll(folding).shifted(side)) {
            if(!whole && !frame.low) Calendar(month,focusDay,date,days,personal,scene,"journal",{ fold.value },Modifier.sideways(side) { turn(it) }.semantics {
                customActions=listOf(CustomAccessibilityAction(tr("Voriger Monat")) { turn(-1); true },CustomAccessibilityAction(tr("Nächster Monat")) { turn(1); true })
            },row,tile=if(first) row-10.dp else null,hold=holdDay,openDay=openDay)
            if(dayFilter!=null && !whole) TextAction(LocalDate.parse(dayFilter).titleDe("EEEE, d. MMMM"),Modifier.padding(top=8.dp),icon="close",color=Accent) { setDayFilter(null) }
            if(shown.isEmpty()) Column(Modifier.padding(top=26.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                val fresh=notes.isEmpty() && !searching && !marked
                if(!(fresh && first && pane)) Text(when {
                    notes.isEmpty() -> tr("Dein erster Tag bekommt hier sein Licht.")
                    searching && query.isNotBlank() -> tr("Zu „%s“ steht nichts in deinem Journal.",query.trim())
                    marked -> tr("Noch kein Eintrag gemerkt.")
                    else -> tr("Im %s hast du nichts geschrieben.",month.atDay(1).formatDe("MMMM"))
                },color=Ink,style=Type.text(550))
                if(notes.isEmpty() && !first) TextAction(tr("Jetzt schreiben"),icon="pen",color=Accent,onClick=write)
                if(fresh && !(first && pane)) { Spacer(Modifier.height(8.dp)); FineLine(); Column(Modifier.weight(1f,false).verticalScroll(rememberScrollState())) { Beginnings(settings); Spacer(Modifier.height(24.dp)) } }
            }
            Spacer(Modifier.height(if(whole) 0.dp else 14.dp))
            // The rows share the height below the open calendar, so the lower edge falls between two days and never through one.
            var room by remember { mutableIntStateOf(0) }
            val tall=with(density) { val h=room.toDp().value; val n=if(h<100f) 0 else ceil(h/86f).toInt().let { if(h/it>=77f) it else it-1 }
                if(n==0 || density.fontScale>=1.5f) 85.dp else (h/n-1f).coerceIn(76f,130f).dp }
            LazyColumn(Modifier.fillMaxSize().onSizeChanged { if(fold.value>=1f && !whole) room=it.height }.faded(if(whole) 0.dp else 10.dp,18.dp),list,contentPadding=PaddingValues(bottom=28.dp)) {
                itemsIndexed(shown,key={ _,n -> n.id }) { i,note ->
                    val fresh=whole && (i==0 || shown[i-1].day.take(7)!=note.day.take(7))
                    if(fresh) Text(LocalDate.parse(note.day).titleDe("MMMM yyyy"),Modifier.padding(top=if(i==0) 6.dp else 24.dp,bottom=2.dp).semantics { heading() },color=Muted,style=Type.note(620))
                    NoteRow(note,personal,i>0 && !fresh,Modifier.animateItem(),note.id==selected?.id && pane,tall=tall,hold={ actions(note) }) { open(note) }
                }
                // What the month was like, in one sentence, with the way to more.
                if(!whole && dayFilter==null) moodSentence(shown.filter(Note::completed),MONTH,personal).takeIf(String::isNotBlank)?.let { line -> item(key="words") {
                    Spacer(Modifier.height(10.dp))
                    RowLink(tr("Dein %s",month.atDay(1).formatDe("MMMM")),line,line=true) { sheets.show(tr("Rückblick")) { close -> ReviewSheet(vm,notes,month,date,{ close(); open(it) }) { tag -> close(); setSearching(true); setQuery(tag) } } }
                } }
            }
        }
    } }
    if(pane && first) Row(Modifier.fillMaxSize().padding(start=frame.rail+12.dp,end=frame.right+frame.rim)) {
        page(Modifier.weight(1f).fillMaxHeight().padding(bottom=frame.bottom))
        Column(Modifier.padding(start=48.dp).width(beginnings-20.dp).fillMaxHeight().faded(frame.top+4.dp,18.dp).verticalScroll(rememberScrollState()).padding(top=frame.top+92.dp,bottom=frame.bottom+24.dp)) {
            Text(tr("Dein erster Tag bekommt hier sein Licht."),Modifier.padding(bottom=12.dp),color=Ink,style=Type.text(620))
            Beginnings(settings)
        }
        Spacer(Modifier.width(20.dp))
    } else if(pane) Row(Modifier.fillMaxSize()) {
        // The entry stands where the question stands on Heute, and the month stays where it was.
        val current=selected ?: shown.firstOrNull()
        Box(Modifier.padding(start=frame.rail,top=frame.lintel,bottom=frame.sill).width(frame.half-frame.rail).fillMaxHeight()) {
            if(current!=null) androidx.compose.animation.Crossfade(current.id,animationSpec=tween(if(look.calm) 120 else 240),label="entry") { id ->
                notes.firstOrNull { it.id==id }?.let { note -> ReadingPage(note,personal,notes,frame,true,null,{ edit(note) },{ favorite(note) },{ sheets.entry(note,edit,favorite,delete) },{ open(it) },below=if(note.reflection.isNotBlank() && !note.dream) ({ AiFoot(vm,note.reflection) }) else null) }
            }
        }
        page(Modifier.weight(1f).fillMaxHeight().padding(start=frame.gap,end=frame.gap+frame.right,bottom=frame.bottom))
    } else page(Modifier.fillMaxSize().padding(start=if(frame.wide) frame.rail+12.dp else 0.dp,bottom=if(frame.wide) 0.dp else frame.bar).wrapContentWidth().widthIn(max=if(first) 748.dp else 560.dp).fillMaxWidth().padding(horizontal=frame.margin.coerceAtMost(24.dp)))
}

/** Beside a month that has the room to itself. */
private val beginnings=356.dp

@Composable private fun SearchField(stage: Backdrop,query: String,change: (String)->Unit,close: ()->Unit) {
    val requester=remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        BasicTextField(query,change,Modifier.weight(1f).focusRequester(requester).semantics { contentDescription=tr("Einträge durchsuchen") },singleLine=true,textStyle=Type.text().copy(color=Ink),cursorBrush=SolidColor(Accent),decorationBox={ inner ->
            Row(Modifier.heightIn(min=52.dp).clip(RoundedCornerShape(26.dp)).background(Recess).border(1.dp,Quiet.copy(alpha=.55f),RoundedCornerShape(26.dp)).padding(horizontal=18.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                Glyph("search",color=Muted,size=20.dp)
                Box(Modifier.weight(1f)) { if(query.isEmpty()) Body(tr("Wort, Schlagwort oder Stimmung"),Modifier.clearAndSetSemantics {},style=Type.text(),lines=1); inner() }
            }
        })
        RoundButton("close",tr("Suche schließen"),stage,onClick=close)
    }
}

/** Every month since the first entry, newest on top, and the list stands where the person is. */
@OptIn(ExperimentalFoundationApi::class)
@Composable private fun ColumnScope.Months(notes: List<Note>,current: YearMonth,date: LocalDate,personal: Personal,choose: (YearMonth)->Unit) {
    val counts=remember(notes) { notes.groupBy { YearMonth.from(LocalDate.parse(it.day)) } }
    val now=YearMonth.from(date)
    val all=remember(notes,current,date) { val last=listOfNotNull(counts.keys.maxOrNull(),current,now).max(); val first=listOfNotNull(counts.keys.minOrNull(),current,now.minusMonths(11)).min()
        generateSequence(last) { it.minusMonths(1) }.takeWhile { it>=first }.toList() }
    val here=remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    LaunchedEffect(Unit) { if(all.indexOf(current)>5) here.bringIntoView() }
    val sheets=LocalSheets.current
    if(counts[current].orEmpty().isNotEmpty()) {
        RowLink(tr("%s als Bild teilen",current.atDay(1).titleDe("MMMM")),tr("Nur Farben, keine Worte"),leading={ Glyph("share",color=Accent) }) { sheets.show(tr("Als Bild teilen")) { ShareMonth(current,counts[current].orEmpty(),personal) } }
        Spacer(Modifier.height(14.dp))
    }
    all.forEachIndexed { i,m ->
        val found=counts[m].orEmpty()
        val turn=i>0 && all[i-1].year!=m.year
        if(turn) Text(m.year.toString(),Modifier.padding(top=22.dp,bottom=2.dp).semantics { heading() },color=Muted,style=Type.note(620))
        RowLink(m.atDay(1).titleDe("MMMM"),if(found.isEmpty()) tr("Noch leer") else if(found.size==1) tr("Ein Eintrag") else tr("%s Einträge",found.size),if(m==current) Modifier.bringIntoViewRequester(here) else Modifier,line=i>0 && !turn,chosen=m==current,color=if(found.isEmpty() && m!=current) Muted else Ink,
            trailing={ Row(horizontalArrangement=Arrangement.spacedBy((-6).dp)) { found.map(personal::colorOf).distinct().take(3).forEachIndexed { k,p -> MoodDot(p,.3f+.2f*k,22.dp) } } }) { choose(m) }
    }
}

internal fun Sheets.entry(note: Note,edit: (Note)->Unit,favorite: (Note)->Unit,delete: (Note)->Unit) {
    show(LocalDate.parse(note.day).titleDe("EEEE, d. MMMM")) { close ->
        RowLink(tr("Bearbeiten"),leading={ Glyph("pen") },arrow=null) { close(); edit(note) }
        RowLink(if(note.favorite) tr("Lesezeichen entfernen") else tr("Lesezeichen setzen"),line=true,leading={ Glyph("bookmark",filled=note.favorite) },arrow=null) { close(); favorite(note) }
        Spacer(Modifier.height(18.dp))
        RowLink(if(note.dream) tr("Traum löschen") else tr("Eintrag löschen"),leading={ Glyph("trash",color=Fault) },arrow=null,color=Fault) { show(if(note.dream) tr("Traum löschen?") else tr("Eintrag löschen?")) { shut ->
            Body(tr("Das lässt sich nicht rückgängig machen."),style=Type.text())
            Spacer(Modifier.height(20.dp))
            GlassAction(tr("Endgültig löschen"),Modifier.fillMaxWidth(),"trash",tint=.2f,color=Fault) { shut(); delete(note) }
            TextAction(tr("Behalten"),Modifier.align(Alignment.CenterHorizontally).padding(top=6.dp),onClick=shut)
        } }
    }
}

/** The day's window grows until its light is the head of the page. Going back shrinks it into the same window. */
@Composable internal fun Reader(scene: Scene,frame: Frame,note: Note,personal: Personal,notes: List<Note>,origin: String,modifier: Modifier,active: Boolean,close: ()->Unit,edit: ()->Unit,favorite: ()->Unit,delete: ()->Unit,turn: (Note)->Unit,below: (@Composable ()->Unit)?=null) {
    val look=LocalLook.current
    val scope=rememberCoroutineScope()
    val density=LocalDensity.current
    val sheets=LocalSheets.current
    val feel=LocalHapticFeedback.current
    val side=remember { Sideways() }
    val scroll=remember(note.id) { ScrollState(0) }
    val closing by rememberUpdatedState(close)
    var pulled by remember { mutableFloatStateOf(0f) }
    val pull=remember(note.id) { object : NestedScrollConnection {
        val span=with(density) { 420.dp.toPx() }
        fun set(v: Float) {
            val far=with(density) { 110.dp.toPx() }
            if((pulled>far)!=(v>far) && v>far) feel.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)
            pulled=v.coerceAtLeast(0f); val p=1f-pulled/span
            scope.launch { scene.day.snapTo(p.coerceIn(.2f,1f)) }
        }
        override fun onPreScroll(available: Offset,source: NestedScrollSource): Offset {
            if(pulled<=0f || available.y>=0) return Offset.Zero
            val used=max(available.y,-pulled); set(pulled+used); return Offset(0f,used)
        }
        override fun onPostScroll(consumed: Offset,available: Offset,source: NestedScrollSource): Offset {
            if(available.y<=0 || source!=NestedScrollSource.UserInput) return Offset.Zero
            set(pulled+available.y); return Offset(0f,available.y)
        }
        override suspend fun onPreFling(available: Velocity): Velocity {
            if(pulled<=0f) return Velocity.Zero
            val far=with(density) { pulled>110.dp.toPx() || pulled>24.dp.toPx() && available.y>500.dp.toPx() }
            pulled=0f
            if(far) closing() else scene.day.animateTo(1f,look.of(Springs.day))
            return available
        }
    } }
    val step: (Int)->Unit={ d -> val next=neighbour(notes,note,d)
        if(next!=null) scope.launch { side.turn(d,density.density,look) { turn(next) } } else scope.launch { side.x.animateTo(0f,look.of(Springs.sideways)) } }
    Box(modifier.fillMaxSize().then(if(active) Modifier else Modifier.clearAndSetSemantics {}).drawBehind { drawRect(Ground.copy(alpha=smooth(.15f,.85f,scene.day.value))) }
        .then(if(active) Modifier.nestedScroll(pull).sideways(side) { step(it) } else Modifier)) {
        ReadingPage(note,personal,notes,frame,false,scene,edit,favorite,{ sheets.entry(note,{ edit() },{ favorite() },{ delete() }) },turn,origin,side,scroll,close,below)
    }
}

@Composable internal fun ReadingPage(note: Note,personal: Personal,notes: List<Note>,frame: Frame,pane: Boolean,scene: Scene?,edit: ()->Unit,favorite: ()->Unit,more: ()->Unit,turn: (Note)->Unit,origin: String="",side: Sideways?=null,scroll: ScrollState=remember(note.id) { ScrollState(0) },close: ()->Unit={},below: (@Composable ()->Unit)?=null) {
    val look=LocalLook.current
    val density=LocalDensity.current
    val back=rememberBackdrop()
    val light=rememberLight()
    val labs=animateLabs(labsOf(personal.colorOf(note)),look.calm)
    val day=LocalDate.parse(note.day)
    val title=note.title.ifBlank { note.question.ifBlank { day.formatDe("d. MMMM") } }
    var head by remember(note.id) { mutableIntStateOf(with(density) { 300.dp.roundToPx() }) }
    // Where the title stands. The light gives way below it, in every colour.
    var bed by remember(note.id) { mutableStateOf(Rect.Zero) }
    val grown: ()->Float={ scene?.day?.value ?: 1f }
    val ambient=LocalAmbient.current
    val text: ()->Float={ if(look.calm) grown() else smooth(.72f,1f,grown()) }
    val edge=if(pane) 0.dp else frame.top
    Box(Modifier.fillMaxSize()) {
        Spacer(Modifier.fillMaxSize().backdrop(back) {
            val p=grown(); val q=p.coerceIn(0f,1f)
            val low=if(pane) 0f else -44.dp.toPx()
            val full=Rect(0f,low-scroll.value,size.width,head.toFloat()-scroll.value)
            val start=scene?.windows?.get("$origin/${note.day}") ?: Rect(Offset(size.width/2-90.dp.toPx(),size.height*.42f),Size(180.dp.toPx(),130.dp.toPx()))
            val box=if(look.calm || q>=1f && p<=1.001f) full else Rect(mix(start.left,full.left,p),mix(start.top,full.top,p),mix(start.right,full.right,p),mix(start.bottom,full.bottom,p))
            val r=mix(14.dp.toPx(),(if(pane) frame.round else 40.dp).toPx(),q)
            val level=(if(look.calm) q else 1f)*(if(scene!=null && origin.isEmpty()) smooth(0f,.25f,q) else 1f)
            val ground=if(bed.width<=0f) Rect.Zero else bed.translate(0f,-scroll.value+(1f-text().coerceIn(0f,1f))*200.dp.toPx())
            if(box.bottom>0f) light(box,Beam(labs.value,seedOf(note.day),level*1.02f,quiet=q,time=ambient?.time ?: 0f,grain=look.grain,crop=1f-q,center=0f,top=r,bottom=r,bed=ground,contrast=look.contrast))
        })
        Column(Modifier.fillMaxSize().then(if(side!=null) Modifier.shifted(side) else Modifier).seen(text).faded(if(pane) 0.dp else edge+66.dp,if(pane) 24.dp else 0.dp).verticalScroll(scroll),horizontalAlignment=Alignment.CenterHorizontally) {
            val inside=Modifier.widthIn(max=if(pane) 780.dp else 640.dp).fillMaxWidth().padding(horizontal=if(pane) frame.inset else frame.margin+4.dp)
            Column(Modifier.fillMaxWidth().onSizeChanged { head=it.height }.padding(top=edge+(if(pane) 96.dp else if(frame.low) 58.dp else 112.dp),bottom=30.dp).heightIn(min=if(pane) frame.height*.26f else if(frame.low) 90.dp else 150.dp),verticalArrangement=Arrangement.Bottom,horizontalAlignment=Alignment.CenterHorizontally) {
                Text((if(note.dream) nightOf(note) else day.titleDe(if(day.year==Clock.date().year) "EEEE, d. MMMM" else "EEEE, d. MMMM yyyy"))+(if(note.mood.isBlank()) "" else ", "+personal.nameOf(note.mood).lowercase(Tongue.locale)),inside,color=Ink,style=Type.note(550))
                Text(title,inside.padding(top=6.dp).semantics { heading() }.onGloballyPositioned { p -> val at=p.positionInRoot()-back.origin+Offset(0f,scroll.value.toFloat()); bed=Rect(-4000f,at.y-with(density) { 26.dp.toPx() },8000f,at.y+p.size.height+with(density) { 30.dp.toPx() }) },color=Ink,style=titleStyle(if(title.length>44) 26 else if(pane) 38 else 30))
            }
            Column(inside.padding(top=30.dp,bottom=40.dp+frame.bottom)) {
                if(note.title.isNotBlank() && note.question.isNotBlank()) Text(note.question,Modifier.padding(bottom=16.dp),color=Muted,style=Type.text(550))
                if(note.body.isNotBlank()) Text(asked(note.body,true),color=Ink,style=textStyle(look.body,(look.body*1.62f).roundToInt()))
                else if(note.mood.isNotBlank()) Text(tr("%s. Mehr stand an diesem Tag nicht da.",personal.nameOf(note.mood)),color=Ink,style=textStyle(look.body))
                if(note.reflection.isNotBlank() && !note.dream) {
                    Text(tr("Zusammenfassung"),Modifier.padding(top=30.dp,bottom=6.dp).semantics { heading() },color=Muted,style=Type.note(620))
                    Text(note.reflection,color=Ink,style=Type.text())
                }
                below?.invoke()
                val tags=note.tags.split(',').map(String::trim).filter(String::isNotBlank)
                val foot=listOf(when(tags.size) { 0 -> ""; 1 -> tr("Mit dem Schlagwort %s.",tags[0]); else -> tr("Mit den Schlagwörtern %s.",together(tags)) },if(note.completed) "" else tr("Noch ein Entwurf.")).filter(String::isNotBlank).joinToString(" ")
                if(foot.isNotBlank()) Body(foot,Modifier.padding(top=34.dp))
                val before=neighbour(notes,note,-1); val next=neighbour(notes,note,1)
                if(before!=null || next!=null) {
                    Spacer(Modifier.height(22.dp)); FineLine()
                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                        if(before!=null) TextAction(LocalDate.parse(before.day).formatDe("d. MMMM"),Modifier.semantics { contentDescription=tr("Eintrag davor, ")+LocalDate.parse(before.day).formatDe("d. MMMM") },icon="previous",color=Muted) { turn(before) } else Spacer(Modifier)
                        if(next!=null) TextAction(LocalDate.parse(next.day).formatDe("d. MMMM"),Modifier.semantics { contentDescription=tr("Eintrag danach, ")+LocalDate.parse(next.day).formatDe("d. MMMM") },trailing="chevron",color=Muted) { turn(next) }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top=edge+(if(pane) 18.dp else if(frame.low) 2.dp else 8.dp),start=if(pane) 18.dp else frame.margin-2.dp,end=if(pane) 18.dp else frame.margin-2.dp).seen(text),horizontalArrangement=Arrangement.spacedBy(4.dp)) {
            if(!pane) RoundButton("back",tr("Zurück"),back,onClick=close)
            Spacer(Modifier.weight(1f))
            RoundButton("bookmark",if(note.favorite) tr("Lesezeichen entfernen") else tr("Lesezeichen setzen"),back,selected=note.favorite,onClick=favorite)
            RoundButton("pen",tr("Bearbeiten"),back,onClick=edit)
            RoundButton("more",tr("Weitere Aktionen"),back,onClick=more)
        }
    }
}
internal fun together(all: List<String>)=if(all.size<2) all.firstOrNull().orEmpty() else all.dropLast(1).joinToString(", ")+tr(" und ")+all.last()

/** The questions Still asked in the middle of a text step back behind the person's own words. */
internal fun asked(body: String,plain: Boolean)=androidx.compose.ui.text.buildAnnotatedString {
    body.split('\n').forEachIndexed { i,line ->
        if(i>0) append('\n')
        if(line.startsWith(ASKED)) { pushStyle(androidx.compose.ui.text.SpanStyle(color=Muted,fontWeight=androidx.compose.ui.text.font.FontWeight(550))); append(if(plain) line.removePrefix(ASKED) else line); pop() } else append(line)
    }
}
