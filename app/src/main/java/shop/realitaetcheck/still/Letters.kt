package shop.realitaetcheck.still

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** How much of its time a letter has waited, from the day it was written to the day it opens. */
internal fun waited(note: Note,date: LocalDate): Float {
    val from=LocalDate.parse(note.day); val to=LocalDate.parse(note.opens)
    val whole=ChronoUnit.DAYS.between(from,to).coerceAtLeast(1)
    return (ChronoUnit.DAYS.between(from,date).toFloat()/whole).coerceIn(0f,1f)
}
internal fun remaining(note: Note,date: LocalDate): String {
    val days=ChronoUnit.DAYS.between(date,LocalDate.parse(note.opens))
    return when { days==1L -> tr("Noch eine Nacht"); days<60 -> tr("Noch %s Tage",days); days<700 -> tr("Noch %s Monate",ChronoUnit.MONTHS.between(date,LocalDate.parse(note.opens)).coerceAtLeast(2)); else -> tr("Noch %s Jahre",(days/365f).let(Math::round)) }
}

/** Letters to oneself. Each is a strip of light that fills day by day until it opens. */
@Composable internal fun Letters(scene: Scene,frame: Frame,stage: Backdrop,letters: List<Note>,personal: Personal,date: LocalDate,pro: Boolean,write: ()->Unit,open: (Note)->Unit,hold: (Note)->Unit,settings: (String)->Unit) {
    val arrived=letters.filter { it.opens.isNotBlank() && !it.sealed(date) && !it.opened }.sortedBy(Note::opens)
    val drafts=letters.filter { it.opens.isBlank() }
    val waiting=letters.filter { it.sealed(date) }.sortedBy(Note::opens)
    val read=letters.filter { it.opened }.sortedByDescending(Note::opens)
    val columns=if(frame.wide) (if(frame.large) 2 else 1) else if(frame.roomy) 2 else 1
    val side=if(frame.wide) 0.dp else frame.margin.coerceAtMost(24.dp)
    Box(Modifier.fillMaxSize().padding(start=if(frame.wide) frame.rail+12.dp else 0.dp,end=if(frame.wide) frame.right+frame.inset else 0.dp,bottom=if(frame.wide) frame.sill else frame.bar),contentAlignment=Alignment.TopCenter) {
        Column(Modifier.widthIn(max=if(columns>1) 1100.dp else 640.dp).fillMaxWidth().fillMaxHeight().padding(horizontal=side).padding(top=frame.top+(if(frame.large) 26.dp else if(frame.low) 2.dp else 8.dp))) {
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Capped(1.3f) { Text(tr("Briefe an dich"),Modifier.weight(1f).semantics { heading() },color=Ink,style=titleStyle(30,38),maxLines=1) }
                RoundButton("settings",tr("Einstellungen"),stage) { settings("") }
            }
            if(letters.isEmpty()) {
                Column(Modifier.weight(1f).faded(4.dp,18.dp).verticalScroll(rememberScrollState())) {
                    First(frame,write)
                }
                return@Column
            }
            Body(if(pro) tr("Geschrieben von dir, für später.") else tr("%s von %s Umschlägen sind verschlossen.",waiting.size,FREE_LETTERS),Modifier.padding(top=2.dp,bottom=14.dp))
            LazyVerticalGrid(GridCells.Fixed(columns),Modifier.weight(1f).faded(6.dp,18.dp),contentPadding=PaddingValues(top=6.dp,bottom=24.dp),horizontalArrangement=Arrangement.spacedBy(14.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                items(arrived,{ it.id }) { Envelope(it,personal,date,scene,{ open(it) }) { hold(it) } }
                items(drafts,{ it.id }) { Envelope(it,personal,date,scene,{ open(it) }) { hold(it) } }
                items(waiting,{ it.id }) { Envelope(it,personal,date,scene,{ open(it) }) { hold(it) } }
                if(read.isNotEmpty()) {
                    item(span={ GridItemSpan(maxLineSpan) },key="read") { Text(tr("Schon geöffnet"),Modifier.padding(top=16.dp).semantics { heading() },color=Muted,style=Type.note(620)) }
                    items(read,{ it.id }) { Envelope(it,personal,date,scene,{ open(it) }) { hold(it) } }
                }
            }
            GlassAction(tr("Neuen Brief schreiben"),Modifier.fillMaxWidth().padding(bottom=if(frame.low) 6.dp else 14.dp),"pen",stage,.45f,onClick=write)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun Envelope(note: Note,personal: Personal,date: LocalDate,scene: Scene,open: ()->Unit,hold: ()->Unit) {
    val touch=remember { MutableInteractionSource() }
    val draft=note.opens.isBlank(); val sealed=note.sealed(date); val fresh=!draft && !sealed && !note.opened
    val shape=RoundedCornerShape(28.dp)
    val head=when { draft -> tr("Noch nicht verschlossen"); fresh -> tr("Heute für dich"); sealed -> LocalDate.parse(note.opens).formatDe("d. MMMM yyyy"); else -> note.headline }
    val line=when {
        draft -> note.headline
        fresh -> tr("Geschrieben am %s",LocalDate.parse(note.day).formatDe("d. MMMM yyyy"))
        sealed -> remaining(note,date)
        else -> tr("Geschrieben am %s",LocalDate.parse(note.day).formatDe("d. MMMM yyyy"))
    }
    val palette=personal.colorOf(note)
    Box(Modifier.fillMaxWidth().heightIn(min=104.dp).pressable(touch,pressure(touch),28.dp).clip(shape).background(Unlit)
        .combinedClickable(touch,null,role=Role.Button,onLongClickLabel=tr("Weitere Aktionen"),onLongClick=hold,onClick=open).semantics(mergeDescendants=true) { contentDescription="$head, $line" }) {
        val part=when { fresh -> 1f; sealed -> .16f+.84f*waited(note,date); draft -> 0f; else -> 0f }
        // A letter carries the light it was written in. It grows from the left until the day has come.
        if(part>0f) Box(Modifier.matchParentSize()) { LightPatch(labsOf(palette),seedOf(note.day),Modifier.fillMaxHeight().fillMaxWidth(part),28.dp,center=false,quiet=.7f,crop=false) }
        Row(Modifier.fillMaxWidth().heightIn(min=104.dp).padding(horizontal=20.dp,vertical=16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
            Glyph(if(sealed) "lock" else if(draft) "pen" else "letter",color=if(note.opened) Muted else Ink,size=24.dp)
            Column(Modifier.weight(1f)) {
                Text(head,color=Ink,style=Type.text(620),maxLines=2,overflow=TextOverflow.Ellipsis)
                Text(line,color=if(sealed || fresh) OnLight else Muted,style=Type.note(),maxLines=1,overflow=TextOverflow.Ellipsis)
            }
            Glyph("chevron",color=if(sealed || fresh) OnLight else Muted,size=18.dp)
        }
    }
}

@Composable private fun First(frame: Frame,write: ()->Unit) {
    val back=rememberBackdrop()
    val ambient=LocalAmbient.current
    Box(Modifier.padding(top=18.dp).fillMaxWidth().heightIn(min=if(frame.low) 200.dp else 300.dp)) {
        LightPatch(labsOf(4),.62f,Modifier.matchParentSize(),40.dp,crop=false,center=false,quiet=1f,into=back) { ambient?.time ?: 0f }
        Column(Modifier.padding(26.dp).widthIn(max=520.dp).heightIn(min=if(frame.low) 150.dp else 248.dp),verticalArrangement=Arrangement.SpaceBetween) {
            Column {
                Title(tr("Schreib dir selbst. Lies es, wenn die Zeit da ist."),size=if(frame.roomy && !frame.low) 34 else 27)
                Text(tr("Still verschließt deinen Brief bis zu dem Tag, den du aussuchst, und sagt dir dann leise Bescheid."),Modifier.padding(top=12.dp),color=OnLight,style=Type.text())
            }
            GlassAction(tr("Ersten Brief schreiben"),Modifier.padding(top=22.dp).widthIn(max=380.dp).fillMaxWidth(),"pen",back,.45f,onClick=write)
        }
    }
    Column(Modifier.padding(top=18.dp,bottom=26.dp)) {
        letterStarts.take(3).forEachIndexed { i,q -> if(i>0) FineLine(); Text(tr(q),Modifier.padding(vertical=15.dp),color=Muted,style=Type.text()) }
    }
}

/** Four near choices and a day of one's own. */
@Composable internal fun ColumnScope.SealSheet(scene: Scene,date: LocalDate,seal: (LocalDate)->Unit) {
    val choices=listOf(tr("In einer Woche") to date.plusWeeks(1),tr("In einem Monat") to date.plusMonths(1),tr("In einem halben Jahr") to date.plusMonths(6),tr("In einem Jahr") to date.plusYears(1))
    var chosen by rememberSaveable { mutableStateOf(date.plusMonths(6).toString()) }
    var own by rememberSaveable { mutableStateOf(false) }
    var shown by rememberSaveable { mutableStateOf(YearMonth.from(date.plusMonths(1)).toString()) }
    val day=LocalDate.parse(chosen)
    if(!own) {
        choices.forEachIndexed { i,(name,to) -> RowLink(name,to.formatDe("EEEE, d. MMMM yyyy"),line=i>0,chosen=to==day) { chosen=to.toString() } }
        RowLink(tr("Eigenes Datum"),line=true) { own=true }
    } else {
        val month=YearMonth.parse(shown)
        Calendar(month,month.atDay(1),date,emptyMap(),Personal(),scene,"seal",{ 1f },row=50.dp,change={ step -> month.plusMonths(step.toLong()).let { if(it>=YearMonth.from(date)) shown=it.toString() } },ahead=true,picked=day) { chosen=it }
        TextAction(tr("Zurück zur Auswahl"),icon="previous",color=Muted) { own=false }
    }
    GlassAction(tr("Bis %s versiegeln",day.formatDe("d. MMMM yyyy")),Modifier.fillMaxWidth().padding(top=14.dp),"lock",tint=.45f) { seal(day) }
}
@Composable internal fun ColumnScope.SealedSheet(note: Note,date: LocalDate,early: ()->Unit,delete: ()->Unit,close: ()->Unit) {
    var sure by remember { mutableStateOf(false) }
    Body(tr("Er öffnet sich am %s.",LocalDate.parse(note.opens).formatDe("EEEE, d. MMMM yyyy"))+" "+remaining(note,date)+".",style=Type.text())
    Spacer(Modifier.height(20.dp))
    GlassAction(tr("Weiter warten"),Modifier.fillMaxWidth(),"lock",tint=.45f,onClick=close)
    if(!sure) TextAction(tr("Jetzt schon öffnen"),Modifier.align(Alignment.CenterHorizontally).padding(top=6.dp),color=Muted) { sure=true }
    else { Body(tr("Danach bleibt er offen. Wirklich jetzt lesen?"),Modifier.padding(top=14.dp),color=Ink); Row(horizontalArrangement=Arrangement.spacedBy(24.dp)) { TextAction(tr("Ja, öffnen"),color=Accent,onClick=early); TextAction(tr("Brief löschen"),color=Fault,onClick=delete) } }
}
@Composable internal fun ColumnScope.LetterMenu(note: Note,date: LocalDate,open: ()->Unit,delete: ()->Unit,close: ()->Unit) {
    var sure by remember { mutableStateOf(false) }
    if(!sure) {
        RowLink(if(note.opens.isBlank()) tr("Weiterschreiben") else if(note.sealed(date)) tr("Ansehen, wann er sich öffnet") else tr("Brief lesen"),leading={ Glyph(if(note.opens.isBlank()) "pen" else "letter") },arrow=null,onClick=open)
        Spacer(Modifier.height(14.dp))
        RowLink(tr("Brief löschen"),leading={ Glyph("trash",color=Fault) },arrow=null,color=Fault) { sure=true }
    } else {
        Body(tr("Dieser Brief wird dauerhaft von diesem Gerät gelöscht."),style=Type.text())
        Spacer(Modifier.height(20.dp))
        GlassAction(tr("Endgültig löschen"),Modifier.fillMaxWidth(),"trash",tint=.2f,color=Fault,onClick=delete)
        TextAction(tr("Behalten"),Modifier.align(Alignment.CenterHorizontally).padding(top=6.dp),onClick=close)
    }
}
