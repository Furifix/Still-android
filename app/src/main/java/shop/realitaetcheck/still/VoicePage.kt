package shop.realitaetcheck.still

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp

/** Offers Still's own ear when somebody wants to speak for the first time. */
@Composable internal fun ColumnScope.VoiceOffer(vm: JournalModel,ready: ()->Unit,later: ()->Unit) {
    val here=remember { booleanArrayOf(true) }
    DisposableEffect(Unit) { onDispose { here[0]=false } }
    Body(tr("Dafür lädt Still einmal ein Sprachpaket, am besten im WLAN. Danach wird jedes Wort nur auf diesem Gerät erkannt, auch ohne Internet."),style=Type.text())
    Body(tr("Es kommt von Hugging Face. Aus deinem Journal geht dabei nichts hinaus."),Modifier.padding(top=10.dp,bottom=18.dp))
    val part=VoiceModel.progress
    if(part==null) GlassAction(tr("Sprachpaket laden, %s MB",VoiceModel.megabytes),Modifier.fillMaxWidth(),"mic") { vm.loadVoice { if(here[0]) ready() } }
    else Loading(vm,part)
    GlassAction(tr("Erst mal die Spracheingabe vom Handy nutzen"),Modifier.fillMaxWidth().padding(top=12.dp),tint=.12f,height=60.dp,onClick=later)
}
@Composable private fun Loading(vm: JournalModel,part: Float) {
    Column(Modifier.semantics(mergeDescendants=true) { liveRegion=LiveRegionMode.Polite; progressBarRangeInfo=ProgressBarRangeInfo(part,0f..1f) }) {
        Box(Modifier.fillMaxWidth().height(10.dp).background(Recess,RoundedCornerShape(5.dp))) { Box(Modifier.fillMaxWidth(part.coerceIn(.02f,1f)).fillMaxHeight().background(Accent,RoundedCornerShape(5.dp))) }
        Body(tr("%s von %s MB geladen. Du kannst inzwischen weiterschreiben.",(part*VoiceModel.megabytes).toInt(),VoiceModel.megabytes),Modifier.padding(top=8.dp))
    }
    TextAction(tr("Laden abbrechen"),color=Muted) { vm.stopVoice() }
}

@Composable internal fun ColumnScope.VoicePage(vm: JournalModel) {
    val p=vm.personal
    Title(tr("Spracheingabe"),Modifier.padding(top=8.dp,bottom=10.dp))
    Body(tr("Sprich, wie du denkst. Still schreibt mit und räumt dabei leise auf."),Modifier.padding(bottom=16.dp))
    SwitchRow(tr("Füllwörter weglassen"),p.tidy,sub=tr("Äh, ähm, abgebrochene und doppelte Wörter")) { on -> vm.change { it.copy(tidy=on) } }
    Section(tr("Eigene Wörter"))
    Body(tr("Namen, Fachbegriffe und Wörter, die nur du benutzt. Still schreibt sie dann so, wie du sie hier schreibst."),Modifier.padding(bottom=4.dp))
    var word by remember { mutableStateOf("") }
    fun add() { val w=word.trim(); if(w.isNotEmpty()) { vm.change { it.copy(words=(listOf(w)+it.words).distinctBy { x -> x.lowercase(Tongue.locale) }.take(200)) }; word="" } }
    Field(word,{ word=it.take(60) },tr("Neues Wort"),hint=tr("Hier tippen, zum Beispiel einen Namen"),keyboard=KeyboardOptions(autoCorrectEnabled=false,imeAction=androidx.compose.ui.text.input.ImeAction.Done),done=::add,
        trailing=if(word.isBlank()) null else ({ TextAction(tr("Merken"),Modifier.padding(horizontal=12.dp),color=Accent,onClick=::add) }))
    p.words.forEachIndexed { i,w -> key(w) { RowLink(w,line=i>0,arrow="close") { vm.change { it.copy(words=it.words-w) } } } }
    Section(tr("Sprachpaket"))
    val context=androidx.compose.ui.platform.LocalContext.current
    val fits=remember { Voice.supported(context) }
    val part=VoiceModel.progress
    when {
        !fits -> Body(tr("Stills eigene Spracherkennung läuft auf diesem Gerät nicht. Still nutzt deshalb die Spracheingabe vom Handy."))
        part!=null -> Loading(vm,part)
        VoiceModel.ready -> { Body(tr("Still versteht dich auf diesem Gerät, auch ohne Internet. Keine Aufnahme wird gespeichert oder verschickt."),color=Ink); TextAction(tr("Sprachpaket entfernen, %s MB",VoiceModel.megabytes),color=Fault,icon="trash") { vm.removeVoice() } }
        else -> { Body(tr("Damit versteht Still alle seine Sprachen direkt auf diesem Gerät, auch ohne Internet. Bis dahin hilft die Spracheingabe vom Handy.")); GlassAction(tr("Sprachpaket laden, %s MB",VoiceModel.megabytes),Modifier.fillMaxWidth().padding(top=12.dp),"mic",tint=.2f,height=60.dp) { vm.loadVoice() } }
    }
}
