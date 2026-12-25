package shop.realitaetcheck.still

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

internal fun number(n: Int)=listOf("null","einem","zwei","drei","vier","fünf","sechs","sieben","acht","neun","zehn","elf","zwölf").getOrElse(n) { n.toString() }
internal fun onDays(n: Int)=if(n==1) "An einem Tag" else "An ${number(n)} Tagen"
/** One sentence of the person's own, never invented and never cut in the middle. */
internal fun quoteOf(notes: List<Note>): Pair<String,Note>? = notes.sortedByDescending { it.favorite }.firstNotNullOfOrNull { note ->
    note.body.split(Regex("(?<=[.!?])\\s+|\n+")).map(String::trim).filter { it.length in 24..110 }.maxByOrNull { it.length.coerceAtMost(70)*1000-it.length }?.let { it.trimEnd('.') to note }
}
/** The moods of the time in plain words. */
internal fun moodSentence(notes: List<Note>,period: String,personal: Personal): String {
    val days=notes.filter { it.mood.isNotBlank() }.distinctBy(Note::day).sortedBy(Note::day)
    if(days.isEmpty()) return ""
    fun name(n: Note)=personal.nameOf(n.mood).lowercase(German)
    if(period=="Heute") return "Heute klingt es ${name(days.last())}."
    if(period=="Woche") return days.mapIndexed { i,n -> val d=LocalDate.parse(n.day).formatDe("EEEE"); if(i==0) "Am $d warst du ${name(n)}" else "am $d ${name(n)}" }.joinToString(", ")+"."
    val most=days.groupBy(::name).maxBy { it.value.size }
    return if(days.size<3) days.joinToString(", ") { name(it).replaceFirstChar(Char::uppercase) }+"." else "An ${number(most.value.size)} von ${number(days.size)} Tagen warst du ${most.key}."
}

@Composable internal fun Retrospective(scene: Scene,frame: Frame,stage: Backdrop,notes: List<Note>,vm: JournalModel,date: LocalDate,open: (Note)->Unit,find: (String)->Unit,settings: (String)->Unit,write: ()->Unit) {
    var period by rememberSaveable { mutableStateOf("Woche") }
    val sheets=LocalSheets.current
    val look=LocalLook.current
    val scope=rememberCoroutineScope()
    val side=remember { Sideways() }
    val density=LocalDensity.current.density
    val personal=vm.personal
    val periods=listOf("Heute","Woche","Monat")
    val first=when(period) { "Heute" -> date; "Monat" -> date.withDayOfMonth(1); else -> date.minusDays(6) }
    // This key names stored reviews since 1.0. It must not change.
    val key="$period · $first – $date"
    val result=vm.retrospectives[key].orEmpty()
    val included=remember(notes,period,date) { notes.filter { LocalDate.parse(it.day) in first..date && it.completed } }
    val written=included.filter { it.body.isNotBlank() }
    val days=remember(included) { included.groupBy(Note::day) }
    val tags=remember(included) { included.flatMap { note -> note.tags.split(',').map(String::trim).filter(String::isNotBlank).distinctBy { it.lowercase(German) } }
        .groupBy { it.lowercase(German) }.values.filter { it.size>1 }.sortedByDescending { it.size }.take(8).map { it.first() to it.size } }
    fun choose(next: String) { vm.stopAi(); period=next }
    val scroll=rememberScrollState()
    LaunchedEffect(period) { scroll.scrollTo(0) }
    val quote=remember(written) { quoteOf(written) }
    // On a wide tablet the sentence of the week stands in the light of its day.
    val beside=frame.large && frame.wide && quote!=null
    // Without one the days take the whole width, and what belongs to them stands below or beside.
    val spread=frame.large && frame.wide && quote==null
    val tall=frame.roomy && !frame.wide && frame.height>1000.dp && notes.isEmpty()
    Row(Modifier.fillMaxSize().padding(start=if(frame.wide) frame.rail+(if(frame.low) 0.dp else 12.dp) else 0.dp,end=if(frame.wide) frame.right else 0.dp,bottom=if(frame.wide) 0.dp else frame.bar)) {
    Box(Modifier.weight(1f).fillMaxHeight(),contentAlignment=if(frame.wide) Alignment.TopStart else Alignment.TopCenter) {
        Column(Modifier.fillMaxSize().sideways(side) { step -> val next=periods.getOrNull(periods.indexOf(period)+step)
            if(next!=null) scope.launch { side.turn(step,density,look) { choose(next) } } else scope.launch { side.x.animateTo(0f,look.of(Springs.sideways)) } }
            .faded(frame.top+4.dp,18.dp).verticalScroll(scroll),horizontalAlignment=if(frame.wide) Alignment.Start else Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max=if(spread) 1400.dp else if(tall) 748.dp else 640.dp).fillMaxWidth().padding(start=if(frame.large && frame.wide) 0.dp else frame.margin.coerceAtMost(28.dp),end=frame.margin.coerceAtMost(28.dp))
            .padding(top=frame.top+(if(frame.large) 26.dp else if(frame.low) 2.dp else 8.dp),bottom=34.dp)) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Capped(1.4f) { Title(when(period) { "Heute" -> "Dein Tag"; "Monat" -> "Dein ${date.formatDe("MMMM")}"; else -> "Deine Woche" },Modifier.weight(1f),if(frame.large) 38 else 30) }
                RoundButton("settings","Einstellungen",stage) { settings("") }
            }
            Words(listOf("Tag","Woche","Monat"),periods.indexOf(period),"Zeitraum",Modifier.padding(top=8.dp,bottom=16.dp)) { i -> val step=if(i>periods.indexOf(period)) 1 else -1; scope.launch { side.turn(step,density,look) { choose(periods[i]) } } }
            Column(Modifier.shifted(side)) {
                val days7: @Composable ()->Unit={ when(period) {
                    "Woche" -> Row(Modifier.widthIn(max=if(spread || tall) 1400.dp else 430.dp).fillMaxWidth(),horizontalArrangement=if(spread || tall) Arrangement.spacedBy(14.dp) else Arrangement.SpaceBetween) { repeat(7) { i ->
                        val day=date.minusDays(6L-i); val note=days[day.toString()]?.firstOrNull()
                        val touch=remember { MutableInteractionSource() }
                        val round=if(spread || tall) 34.dp else 21.dp
                        val capsule=if(spread || tall) Modifier.fillMaxWidth().height(frame.height*(if(tall) .17f else .34f)) else Modifier.size(42.dp,68.dp)
                        Column((if(spread || tall) Modifier.weight(1f) else Modifier.widthIn(min=44.dp)).then(if(note!=null) Modifier.pressable(touch,pressure(touch),round).clickable(touch,null,role=Role.Button) { open(note) } else Modifier)
                            .semantics(mergeDescendants=true) { contentDescription=day.formatDe("EEEE")+", "+(note?.let { personal.nameOf(it.mood).lowercase(German).ifBlank { "Eintrag" } } ?: "kein Eintrag") },horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(9.dp)) {
                            if(note!=null) LightPatch(labsOf(personal.colorOf(note)),seedOf(note.day),capsule,round,center=false)
                            else Spacer(capsule.background(Unlit,RoundedCornerShape(round)).then(if(day==date) Modifier.border(1.5.dp,Accent,RoundedCornerShape(round)) else Modifier))
                            Capped(1.3f) { Text(day.formatDe("EE").removeSuffix("."),Modifier.clearAndSetSemantics {},color=if(note!=null || day==date) Ink else Quiet,style=Type.small(if(note!=null || day==date) 620 else 550)) }
                        }
                    } }
                    "Monat" -> Calendar(YearMonth.from(date),date,date,days,personal,scene,"reflections",{ 1f },if(spread || tall) Modifier else Modifier.widthIn(max=430.dp),if(spread || tall) 84.dp else 52.dp,tile=if(spread || tall) 74.dp else null) { day -> days[day]?.firstOrNull()?.let(open) }
                    else -> days[date.toString()]?.firstOrNull()?.let { note -> LightPatch(labsOf(personal.colorOf(note)),seedOf(note.day),Modifier.fillMaxWidth().height(150.dp),32.dp,center=false) }
                } }
                val lead=if(spread) 0.dp else 30.dp
                val words: @Composable ColumnScope.()->Unit={
                if(notes.isEmpty()) { Text(when(period) { "Heute" -> "Dieser Tag ist noch offen."; "Monat" -> "Ein Monat, und noch ist jeder Tag offen."; else -> "Sieben Tage, und noch ist jeder offen." }+" Mit deinem ersten Eintrag geht hier das erste Licht an.",Modifier.padding(top=lead),color=Ink,style=Type.text()); if(!spread && !tall) TextAction("Jetzt schreiben",Modifier.padding(top=6.dp),icon="pen",color=Accent,onClick=write) }
                else if(included.isEmpty()) Text(if(period=="Heute") "Heute ist noch nichts abgeschlossen. Dein Tag erscheint hier, sobald du ihn festhältst." else "Aus dieser Zeit ist noch nichts abgeschlossen.",Modifier.padding(top=lead),color=Ink,style=Type.text())
                quote?.takeIf { !beside }?.let { (quote,note) ->
                    val touch=remember { MutableInteractionSource() }
                    Column(Modifier.padding(top=26.dp).fillMaxWidth().pressable(touch,pressure(touch),16.dp).clickable(touch,null,role=Role.Button,onClickLabel="Eintrag lesen") { open(note) }) {
                        Text("„$quote“",color=Ink,style=Type.quote())
                        if(period!="Heute") Body(LocalDate.parse(note.day).formatDe(if(period=="Woche") "EEEE" else "EEEE, d. MMMM"),Modifier.padding(top=7.dp))
                    }
                }
                moodSentence(included,period,personal).takeIf(String::isNotBlank)?.let { Text(it,Modifier.padding(top=24.dp),color=Ink,style=Type.text()) }
                if(result.isNotBlank()) {
                    Text("Von deiner Schreibbegleitung",Modifier.padding(top=26.dp,bottom=6.dp).semantics { heading() },color=Muted,style=Type.note(620))
                    Text(result,color=Ink,style=Type.text())
                }
                if(vm.waiting) Waiting { vm.stopAi() }
                else if(vm.ai.enabled && written.isNotEmpty()) TextAction(if(result.isBlank()) "Rückblick schreiben lassen" else "Neu schreiben lassen",Modifier.padding(top=8.dp),icon="turn",color=Accent) { sheets.consent(vm.ai.copy(history=false)) { vm.reflect("retrospective",written,key) } }
                }
                val rest: @Composable ColumnScope.()->Unit={
                if(notes.isEmpty()) { if(!spread) FineLine(); Beginnings(settings) }
                tags.forEach { (tag,n) -> RowLink(tag,onDays(n),line=true) { find(tag) } }
                earlierOf(notes,date,personal)?.let { (years,note) -> RowLink(ago(years),note.headline,line=true) { open(note) } }
                if(included.isNotEmpty() && period!="Heute") {
                    Text(if(period=="Woche") "Aus deiner Woche" else "Aus deinem Monat",Modifier.padding(top=if(spread) 0.dp else if(beside) 34.dp else 64.dp,bottom=4.dp).semantics { heading() },color=Muted,style=Type.note(620))
                    included.take(if(period=="Monat") 12 else 10).forEachIndexed { i,note -> key(note.id) { NoteRow(note,personal,i>0) { open(note) } } }
                }
                }
                if(!spread) { days7(); words(); Spacer(Modifier.height(24.dp)); rest() }
                else {
                    if(period=="Woche") { days7(); Spacer(Modifier.height(30.dp)) }
                    Row(horizontalArrangement=Arrangement.spacedBy(48.dp)) {
                        if(period=="Woche") { Column(Modifier.weight(1f),content=words); Column(Modifier.weight(1f),content=rest) }
                        else { Column(Modifier.weight(1.25f)) { days7(); if(period=="Heute") { if(included.isNotEmpty()) Spacer(Modifier.height(24.dp)); words() } }
                            Column(Modifier.weight(1f)) { if(period!="Heute") { words(); Spacer(Modifier.height(18.dp)) }; rest() } }
                    }
                }
            }
        }
        }
    }
    if(beside && quote!=null) Stage(quote,personal,open,Modifier.weight(1.15f).fillMaxHeight().padding(vertical=frame.rim).padding(end=frame.rim).graphicsLayer { alpha=side.fade.value })
    }
}
/** One sentence of the person's own in the light of its day. */
@Composable private fun Stage(quote: Pair<String,Note>,personal: Personal,open: (Note)->Unit,modifier: Modifier) {
    val note=quote.second
    LightStage(labsOf(personal.colorOf(note)),seedOf(note.day),modifier,{ back -> GlassAction("Eintrag lesen",Modifier.widthIn(min=200.dp),null,back,.25f) { open(note) } }) {
        Text(LocalDate.parse(note.day).formatDe("EEEE, d. MMMM"),color=Ink,style=Type.note(550))
        Text("„${quote.first}“",Modifier.padding(top=8.dp).widthIn(max=480.dp),color=Ink,style=Type.quote())
    }
}
