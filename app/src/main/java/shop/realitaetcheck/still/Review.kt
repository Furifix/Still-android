package shop.realitaetcheck.still

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import java.time.LocalDate
import java.time.YearMonth

/** These two name stored reviews since 1.0. They are never translated on disk. */
internal const val WEEK="Woche"
internal const val MONTH="Monat"

internal fun number(n: Int)=if(Tongue.code!="de") n.toString() else listOf("null","einem","zwei","drei","vier","fünf","sechs","sieben","acht","neun","zehn","elf","zwölf").getOrElse(n) { n.toString() }
internal fun onDays(n: Int)=if(n==1) tr("An einem Tag") else tr("An %s Tagen",number(n))
/** One sentence of the person's own, never invented and never cut in the middle. */
internal fun quoteOf(notes: List<Note>): Pair<String,Note>? = notes.sortedByDescending { it.favorite }.firstNotNullOfOrNull { note ->
    note.own.split(Regex("(?<=[.!?])\\s+|\n+")).map(String::trim).filter { it.length in 24..110 }.maxByOrNull { it.length.coerceAtMost(70)*1000-it.length }?.let { it.trimEnd('.') to note }
}
/** The moods of the time in plain words. */
internal fun moodSentence(notes: List<Note>,period: String,personal: Personal): String {
    val days=notes.filter { it.mood.isNotBlank() }.distinctBy(Note::day).sortedBy(Note::day)
    if(days.isEmpty()) return ""
    fun name(n: Note)=personal.nameOf(n.mood).lowercase(Tongue.locale)
    if(period==WEEK) return days.mapIndexed { i,n -> val d=LocalDate.parse(n.day).formatDe("EEEE"); if(i==0) tr("Am %s warst du %s",d,name(n)) else tr("am %s %s",d,name(n)) }.joinToString(", ")+"."
    val most=days.groupBy(::name).maxBy { it.value.size }
    return if(days.size<3) days.joinToString(", ") { name(it).replaceFirstChar(Char::uppercase) }+"." else tr("An %s von %s Tagen warst du %s.",number(most.value.size),number(days.size),most.key)
}

/** Looks back on a month or its last week: one own sentence, the moods in words, what came up again. */
@Composable internal fun ColumnScope.ReviewSheet(vm: JournalModel,notes: List<Note>,month: YearMonth,date: LocalDate,open: (Note)->Unit,find: (String)->Unit) {
    var asking by remember { mutableStateOf(false) }
    val personal=vm.personal
    val options by vm.options.collectAsState()
    var period by rememberSaveable { mutableStateOf(MONTH) }
    val last=if(YearMonth.from(date)==month) date else month.atEndOfMonth()
    val first=if(period==MONTH) month.atDay(1) else last.minusDays(6)
    val key="$period · $first – $last"
    val result=vm.retrospectives[key].orEmpty()
    val included=remember(notes,key) { notes.filter { LocalDate.parse(it.day) in first..last && it.completed } }
    val written=included.filter { it.own.isNotBlank() }
    val tags=remember(included) { included.flatMap { note -> note.tags.split(',').map(String::trim).filter(String::isNotBlank).distinctBy { it.lowercase(Tongue.locale) } }
        .groupBy { it.lowercase(Tongue.locale) }.values.filter { it.size>1 }.sortedByDescending { it.size }.take(6).map { it.first() to it.size } }
    DisposableEffect(Unit) { onDispose { vm.stopAi() } }
    Words(listOf(month.atDay(1).titleDe("MMMM"),if(last==date) tr("Letzte sieben Tage") else tr("Letzte Woche davon")),if(period==MONTH) 0 else 1,tr("Zeitraum"),Modifier.padding(bottom=8.dp)) { vm.stopAi(); period=if(it==0) MONTH else WEEK }
    if(included.isEmpty()) Text(tr("Aus dieser Zeit ist noch nichts abgeschlossen."),color=Ink,style=Type.text())
    quoteOf(written)?.let { (quote,note) ->
        val touch=remember { MutableInteractionSource() }
        Column(Modifier.fillMaxWidth().pressable(touch,pressure(touch),16.dp).clickable(touch,null,role=Role.Button,onClickLabel=tr("Eintrag lesen")) { open(note) }) {
            Text(tr("„%s“",quote),color=Ink,style=Type.quote())
            Body(LocalDate.parse(note.day).titleDe("EEEE, d. MMMM"),Modifier.padding(top=7.dp))
        }
    }
    moodSentence(included,period,personal).takeIf(String::isNotBlank)?.let { Text(it,Modifier.padding(top=18.dp,bottom=10.dp),color=Ink,style=Type.text()) }
    tags.forEach { (tag,n) -> RowLink(tag,onDays(n),line=true) { find(tag) } }
    if(result.isNotBlank()) {
        Text(tr("Von der KI geschrieben"),Modifier.padding(top=22.dp,bottom=6.dp).semantics { heading() },color=Muted,style=Type.note(620))
        Text(result,color=Ink,style=Type.text())
        AiFoot(vm,result) { vm.forgetRetrospective(key) }
    }
    if(vm.waiting) Waiting { vm.stopAi() }
    else if(asking) Column(Modifier.padding(top=20.dp)) { Consent(vm.ai.copy(history=false),material(written).length,{ asking=false; vm.reflect("retrospective",written,key) },{ asking=false },written.size) }
    else if(vm.ai.enabled && options.pro && written.isNotEmpty()) TextAction(if(result.isBlank()) tr("Rückblick schreiben lassen") else tr("Neu schreiben lassen"),Modifier.padding(top=8.dp),icon="turn",color=Accent) {
        asking=true
    }
}
