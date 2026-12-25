package shop.realitaetcheck.still

import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.YearMonth

@Composable
internal fun NoteRow(note: Note,onClick: ()->Unit) {
    val date=LocalDate.parse(note.day)
    val color=palettes[note.palette]
    Column(Modifier.fillMaxWidth().clickable(role=Role.Button,onClick=onClick)) {
        Row(Modifier.fillMaxWidth().padding(vertical=14.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            Box(Modifier.size(42.dp,49.dp).clip(RoundedCornerShape(11.dp)).background(Color(color.night))) {
                Box(Modifier.matchParentSize().background(Brush.radialGradient(listOf(Color(color.light).copy(alpha=.85f),
                    Color(color.water),Color(color.night)),radius=92f)))
            }
            Column(Modifier.weight(1f)) {
                Label(date.formatDe("d. MMMM").uppercase(German),color=Gold)
                Text(note.title.ifBlank { note.body.lineSequence().firstOrNull { it.isNotBlank() } ?: note.mood.ifBlank { "Eintrag" } },
                    maxLines=1,overflow=TextOverflow.Ellipsis,color=Ink,style=textStyle(16,23,true))
                if(!note.completed) Body("Entwurf",size=11)
            }
            if(note.favorite) Glyph("bookmark",Modifier.size(16.dp),Gold,solid=true)
            else Glyph("chevron",Modifier.size(16.dp),Muted)
        }
        FineLine()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun Archive(
    notes: List<Note>,selected: Note?,tablet: Boolean,reduced: Boolean,select: (Note?)->Unit,
    edit: (Note)->Unit,favorite: (Note)->Unit,delete: (Note)->Unit
) {
    var search by rememberSaveable { mutableStateOf("") }
    var favorites by rememberSaveable { mutableStateOf(false) }
    var calendar by rememberSaveable { mutableStateOf(false) }
    var day by rememberSaveable { mutableStateOf<String?>(null) }
    var span by rememberSaveable { mutableStateOf("Alle") }
    val now=LocalDate.now()
    val filtered=notes.filter { note ->
        val date=LocalDate.parse(note.day)
        val period=when(span) {
            "Heute" -> date==now
            "Woche" -> date>=now.minusDays(6) && date<=now
            "Monat" -> YearMonth.from(date)==YearMonth.from(now)
            else -> true
        }
        (day==null || note.day==day) && period && (!favorites || note.favorite) &&
            (search.isBlank() || listOf(note.title,note.body,note.tags,note.mood).any { it.contains(search.trim(),true) })
    }

    val list: @Composable (Modifier)->Unit = { modifier ->
        Column(modifier.padding(horizontal=if(tablet) 22.dp else 25.dp)) {
            Spacer(Modifier.height(14.dp))
            Heading("Einträge",size=if(tablet) 57 else 48)
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
                Row(Modifier.weight(1f).clip(RoundedCornerShape(15.dp)).background(Paper.copy(alpha=.67f)).padding(horizontal=11.dp),
                    verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    Glyph("search",Modifier.size(18.dp),Muted)
                    BasicTextField(search,{ search=it },Modifier.weight(1f).defaultMinSize(minHeight=48.dp)
                        .semantics { contentDescription="Einträge suchen" },singleLine=true,textStyle=textStyle(15,22).copy(color=Ink),
                        cursorBrush=SolidColor(Gold),decorationBox={ inner ->
                            Box(Modifier.heightIn(min=48.dp),contentAlignment=Alignment.CenterStart) {
                                if(search.isBlank()) Body("Suchen",size=14)
                                inner()
                            }
                        })
                    if(search.isNotBlank()) IconAction("close","Suche leeren") { search="" }
                }
                IconAction("calendar",if(calendar) "Kalender schließen" else "Kalender öffnen",selected=calendar) { calendar=!calendar }
                IconAction("bookmark","Lesezeichen filtern",selected=favorites) { favorites=!favorites }
            }
            FlowRow(horizontalArrangement=Arrangement.spacedBy(2.dp)) {
                listOf("Alle","Heute","Woche","Monat").forEach { label ->
                    TextAction(if(span==label) "✓ $label" else label) { day=null; span=label }
                }
            }
            if(day!=null) TextAction("Filter: ${LocalDate.parse(day).formatDe("d. MMMM")} · Entfernen",icon="close") { day=null }
            LazyColumn(Modifier.fillMaxWidth().weight(1f),contentPadding=PaddingValues(bottom=20.dp)) {
                if(calendar) item("calendar") {
                    CalendarPanel(notes,day,choose={ day=it; span="Alle"; calendar=false })
                }
                if(filtered.isEmpty() && !calendar) item("empty") {
                    Spacer(Modifier.height(28.dp))
                    FineLine()
                    Spacer(Modifier.height(25.dp))
                    Heading(if(notes.isEmpty()) "Hier beginnt dein Archiv." else "Keine passenden Einträge.",size=29)
                    if(notes.isEmpty()) Body("Deine gespeicherten Einträge erscheinen hier.")
                }
                if(filtered.isNotEmpty()) filtered.groupBy { YearMonth.from(LocalDate.parse(it.day)) }.forEach { (month,entries) ->
                    item(month.toString()) {
                        Spacer(Modifier.height(16.dp))
                        Label(month.atDay(1).formatDe("MMMM yyyy").uppercase(German),color=Muted)
                        Spacer(Modifier.height(9.dp))
                        FineLine()
                    }
                    items(entries,key={it.id}) { n -> NoteRow(n) { select(n) } }
                }
            }
        }
    }
    if(tablet) {
        Row(Modifier.fillMaxSize()) {
            list(Modifier.widthIn(max=428.dp).weight(.9f).fillMaxHeight())
            Box(Modifier.weight(1.3f).fillMaxHeight()) {
                if(selected==null) Column(Modifier.align(Alignment.Center).padding(25.dp),horizontalAlignment=Alignment.CenterHorizontally) {
                    Glyph("journal",Modifier.size(26.dp),Gold)
                    Spacer(Modifier.height(18.dp))
                    Body("Wähle einen Eintrag zum Lesen.",color=Ink)
                } else Reader(selected,{ select(null) },{ edit(selected) },{ favorite(selected) },{ delete(selected) })
            }
        }
    } else {
        AnimatedContent(selected?.id!=null,transitionSpec={
            if(reduced) EnterTransition.None togetherWith ExitTransition.None
            else (fadeIn(tween(190))+expandIn(tween(300),expandFrom=Alignment.BottomCenter))
                .togetherWith(fadeOut(tween(120)))
        },label="entry reader") { reading ->
            if(reading && selected!=null) Reader(selected,{ select(null) },{ edit(selected) },{ favorite(selected) },{ delete(selected) })
            else if(!reading) Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter) {
                list(Modifier.widthIn(max=660.dp).fillMaxSize())
            }
        }
    }
}

@Composable
private fun CalendarPanel(notes: List<Note>,day: String?,choose: (String)->Unit) {
    val initial=day?.let { YearMonth.from(LocalDate.parse(it)) } ?: YearMonth.now()
    var monthKey by rememberSaveable { mutableStateOf(initial.toString()) }
    val month=YearMonth.parse(monthKey)
    val first=month.atDay(1).dayOfWeek.value-1
    val known=notes.map(Note::day).toHashSet()
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Paper.copy(alpha=.82f)).padding(5.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            IconAction("back","Vorheriger Monat") { monthKey=month.minusMonths(1).toString() }
            Box(Modifier.weight(1f),contentAlignment=Alignment.Center) { Body(month.atDay(1).formatDe("MMMM yyyy"),color=Ink) }
            IconAction("arrow","Nächster Monat") { monthKey=month.plusMonths(1).toString() }
        }
        Row(Modifier.fillMaxWidth()) {
            listOf("Mo","Di","Mi","Do","Fr","Sa","So").forEach { label ->
                Box(Modifier.weight(1f),contentAlignment=Alignment.Center) { Body(label,size=11) }
            }
        }
        repeat((first+month.lengthOfMonth()+6)/7) { week ->
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
                repeat(7) { col ->
                    val n=week*7+col-first+1
                    if(n !in 1..month.lengthOfMonth()) Spacer(Modifier.weight(1f).height(48.dp))
                    else {
                        val date=month.atDay(n)
                        val available=date.toString() in known
                        Column(Modifier.weight(1f).height(48.dp).clip(CircleShape).clickable { choose(date.toString()) }
                            .clearAndSetSemantics {
                                contentDescription=date.formatDe("d. MMMM yyyy") + if(available) ", mit Eintrag" else ", ohne Eintrag"
                                onClick { choose(date.toString()); true }
                            },horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.Center) {
                            Body(n.toString(),color=if(available) Gold else Ink,size=13)
                            if(available) Box(Modifier.size(3.dp).background(Gold,CircleShape))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Reader(note: Note,close: ()->Unit,edit: ()->Unit,favorite: ()->Unit,delete: ()->Unit) {
    var confirm by rememberSaveable(note.id) { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(horizontal=if(androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp>600) 31.dp else 22.dp)) {
        Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
            IconAction("back","Zum Archiv",onClick=close)
            Spacer(Modifier.weight(1f))
            IconAction("bookmark",if(note.favorite) "Lesezeichen entfernen" else "Lesezeichen setzen",selected=note.favorite,onClick=favorite)
            IconAction("pen","Eintrag bearbeiten",onClick=edit)
            IconAction("trash","Eintrag löschen") { confirm=true }
        }
        Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.TopCenter) {
            Column(Modifier.widthIn(max=680.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical=13.dp)) {
                Label(LocalDate.parse(note.day).formatDe("EEEE, d. MMMM yyyy").uppercase(German),color=Gold)
                Spacer(Modifier.height(13.dp))
                Heading(note.title.ifBlank { LocalDate.parse(note.day).formatDe("d. MMMM") },size=48)
                if(note.mood.isNotBlank() || note.tags.isNotBlank()) {
                    Spacer(Modifier.height(9.dp))
                    Body(listOf(note.mood,note.tags).filter(String::isNotBlank).joinToString("  ·  "),color=Muted)
                }
                Spacer(Modifier.height(18.dp))
                Column(Modifier.fillMaxWidth().background(Paper.copy(alpha=.94f),RoundedCornerShape(15.dp)).padding(18.dp)) {
                    if(note.body.isNotBlank()) Text(note.body,color=Ink,style=headlineStyle(25,34).copy(letterSpacing=0.sp))
                    else Body("Kein Text in diesem Eintrag.")
                    if(note.reflection.isNotBlank()) {
                        Spacer(Modifier.height(22.dp))
                        Label("ZUSAMMENFASSUNG",color=Gold)
                        Spacer(Modifier.height(8.dp))
                        Body(note.reflection,color=Ink,size=16)
                    }
                }
            }
        }
    }
    if(confirm) AlertDialog(onDismissRequest={confirm=false},title={Text("Eintrag löschen?")},
        text={Body("Dieser Eintrag wird dauerhaft von diesem Gerät gelöscht.")},
        confirmButton={TextButton(onClick={confirm=false;delete()}) { Text("Löschen",color=MaterialTheme.colorScheme.error) }},
        dismissButton={TextButton(onClick={confirm=false}) { Text("Abbrechen") }})
}

@Composable
internal fun Retrospective(notes: List<Note>,vm: JournalModel,tablet: Boolean,reduced: Boolean,open: (Note)->Unit) {
    var period by rememberSaveable { mutableStateOf("Woche") }
    var consent by rememberSaveable { mutableStateOf(false) }
    val today=LocalDate.now()
    val first=when(period) {
        "Heute" -> today
        "Monat" -> today.withDayOfMonth(1)
        else -> today.minusDays(6)
    }
    val key="$period · $first – $today"
    val result=vm.retrospectives[key].orEmpty()
    val included=notes.filter { LocalDate.parse(it.day) in first..today && it.completed }
    val written=included.filter { it.body.isNotBlank() }
    val themes=included.flatMap { note -> note.tags.split(',').map(String::trim).filter(String::isNotBlank).distinctBy { it.lowercase(German) } }
        .groupBy { it.lowercase(German) }.values.filter { it.size>1 }.sortedByDescending { it.size }.take(8).map { it.first() }

    Box(Modifier.fillMaxSize(),contentAlignment=Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max=if(tablet) 720.dp else 620.dp).fillMaxSize(),
            contentPadding=PaddingValues(horizontal=26.dp,vertical=22.dp)) {
            item {
                Label("${first.formatDe("d. MMMM")}  –  ${today.formatDe("d. MMMM")}".uppercase(German),color=Gold)
                Spacer(Modifier.height(13.dp))
                Heading("Dein Rückblick",size=if(tablet) 63 else 48)
                Spacer(Modifier.height(6.dp))
                Row { listOf("Heute","Woche","Monat").forEach { name ->
                    TextAction(if(period==name) "✓ $name" else name) { vm.stopAi();period=name }
                } }
                Spacer(Modifier.height(10.dp))
                FineLine()
                Spacer(Modifier.height(19.dp))
                if(included.isEmpty()) Body("Für diesen Zeitraum gibt es noch keine abgeschlossenen Einträge.",color=Ink)
                else {
                    if(themes.isNotEmpty()) {
                        Label("WIEDERKEHRENDE SCHLAGWÖRTER",color=Gold)
                        Spacer(Modifier.height(8.dp))
                        Body(themes.joinToString("  ·  "),color=Ink)
                        Spacer(Modifier.height(21.dp))
                    }
                    val moodDays=included.filter { it.mood.isNotBlank() }.take(8).reversed()
                    if(moodDays.isNotEmpty()) {
                        Label("DEINE STIMMUNGEN",color=Gold)
                        Spacer(Modifier.height(8.dp))
                        moodDays.forEach { n -> Body("${LocalDate.parse(n.day).formatDe("d. MMMM")}  ·  ${n.mood}",color=Ink) }
                        Spacer(Modifier.height(21.dp))
                    }
                    if(vm.ai.enabled && written.isNotEmpty()) TextAction(if(period=="Heute") "Tagesüberblick erstellen" else "Rückblick erstellen",
                        enabled=!vm.waiting,icon="arrow") { consent=true }
                    if(vm.waiting) Waiting(reduced) { vm.stopAi() }
                    if(result.isNotBlank()) {
                        Column(Modifier.fillMaxWidth().background(Paper,RoundedCornerShape(15.dp)).padding(17.dp)) {
                            Label("KI-RÜCKBLICK",color=Gold)
                            Spacer(Modifier.height(10.dp))
                            Body(result,color=Ink,size=16)
                        }
                        Spacer(Modifier.height(20.dp))
                    }
                    Label("AUS DEINEN EINTRÄGEN",color=Gold)
                    Spacer(Modifier.height(9.dp))
                }
            }
            items(included.take(if(period=="Monat") 12 else 10),key={it.id}) { n ->
                Column(Modifier.fillMaxWidth().clickable { open(n) }.padding(vertical=13.dp)) {
                    Label(LocalDate.parse(n.day).formatDe("d. MMMM").uppercase(German))
                    Spacer(Modifier.height(6.dp))
                    Text(n.body.trim().take(240).ifBlank { n.title.ifBlank { n.mood } },
                        color=Ink,style=headlineStyle(24,30).copy(letterSpacing=0.sp),maxLines=4,overflow=TextOverflow.Ellipsis)
                    Spacer(Modifier.height(14.dp))
                    FineLine()
                }
            }
        }
    }
    if(consent) ProviderConsent(vm.ai.copy(history=false),{ consent=false }) {
        consent=false
        vm.reflect("retrospective",written,key)
    }
}
