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
    Body(tr("Mit einem Sprachpaket versteht Still dich auch ohne Internet. Aus deinem Journal geht dabei nichts hinaus."),Modifier.padding(bottom=18.dp),style=Type.text())
    val part=VoiceModel.progress
    if(part==null) GlassAction(tr("Sprachpaket laden, %s MB",VoiceModel.megabytes),Modifier.fillMaxWidth(),"mic") { vm.loadVoice() }
    else Loading(vm,part)
    if(part==null) Body(tr("Kommt einmal von %s. Danach geht Sprechen ohne Internet.",VoiceModel.from),Modifier.padding(top=8.dp))
    // It may also have been on its way already.
    LaunchedEffect(VoiceModel.ready) { if(VoiceModel.ready && here[0]) ready() }
    GlassAction(tr("Spracheingabe vom Handy"),Modifier.fillMaxWidth().padding(top=12.dp),tint=.12f,height=60.dp,onClick=later)
}
@Composable private fun Loading(vm: JournalModel,part: Float) {
    Column(Modifier.semantics(mergeDescendants=true) { liveRegion=LiveRegionMode.Polite; progressBarRangeInfo=ProgressBarRangeInfo(part,0f..1f) }) {
        Meter(part)
        Body(tr("Sprachpaket, %s von %s MB",(part*VoiceModel.megabytes).toInt(),VoiceModel.megabytes),Modifier.padding(top=8.dp))
    }
    TextAction(tr("Laden abbrechen"),color=Muted) { vm.stopVoice() }
}

@Composable internal fun ColumnScope.VoicePage(vm: JournalModel) {
    val p=vm.personal
    Title(tr("Spracheingabe"),Modifier.padding(top=8.dp,bottom=10.dp))
    SwitchRow(tr("Füllwörter weglassen"),p.tidy,sub=tr("Äh, ähm, abgebrochene und doppelte Wörter")) { on -> vm.change { it.copy(tidy=on) } }
    Section(tr("Eigene Wörter"))
    var word by remember { mutableStateOf("") }
    fun add() { val w=word.trim(); if(w.isNotEmpty()) { vm.change { it.copy(words=(listOf(w)+it.words).distinctBy { x -> x.lowercase(Tongue.locale) }.take(200)) }; word="" } }
    Field(word,{ word=it.take(60) },tr("Neues Wort"),hint=tr("Zum Beispiel ein Name"),keyboard=KeyboardOptions(autoCorrectEnabled=false,imeAction=androidx.compose.ui.text.input.ImeAction.Done),done=::add,
        trailing=if(word.isBlank()) null else ({ TextAction(tr("Merken"),Modifier.padding(horizontal=12.dp),color=Accent,onClick=::add) }))
    p.words.forEachIndexed { i,w -> key(w) { RowLink(w,line=i>0,arrow="close") { vm.change { it.copy(words=it.words-w) } } } }
    Section(tr("Sprachpaket"))
    val context=androidx.compose.ui.platform.LocalContext.current
    val fits=remember { Voice.supported(context) }
    val part=VoiceModel.progress
    when {
        !fits -> Body(tr("Auf diesem Gerät nutzt Still die Spracheingabe vom Handy."))
        part!=null -> Loading(vm,part)
        VoiceModel.ready -> { Body(tr("%s und Englisch, nur auf diesem Gerät und ohne Internet.",languages[Tongue.code]),color=Ink); TextAction(tr("Sprachpaket entfernen, %s MB",VoiceModel.megabytes),color=Fault,icon="trash") { vm.removeVoice() } }
        else -> { Body(tr("Für %s und Englisch, nur auf diesem Gerät.",languages[Tongue.code])); Body(tr("Kommt einmal von %s. Danach geht Sprechen ohne Internet.",VoiceModel.from)); GlassAction(tr("Sprachpaket laden, %s MB",VoiceModel.megabytes),Modifier.fillMaxWidth().padding(top=12.dp),"mic",tint=.2f,height=60.dp) { vm.loadVoice() } }
    }
}
