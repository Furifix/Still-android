package shop.realitaetcheck.still

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.material3.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URLEncoder

internal const val SOURCE="https://github.com/Furifix/Still-android"
/** Free help in every country, listed by an independent group. */
private const val HELP="https://findahelpline.com"

internal fun Context.browse(address: String) { runCatching { startActivity(Intent(Intent.ACTION_VIEW,Uri.parse(address)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }

/** The policy travels with the app, so it can be read without the internet. Whoever runs Still is filled in from anbieter.properties. */
internal fun policy(context: Context): String=context.assets.open(if(Tongue.code=="de") "datenschutz.de.md" else "datenschutz.en.md").bufferedReader().use { it.readText() }.provided()
internal fun String.provided()=listOf("[NAME]" to BuildConfig.OWNER,"[ANSCHRIFT]" to BuildConfig.OWNER_ADDRESS,"[E-MAIL]" to BuildConfig.OWNER_MAIL).fold(this) { text,(gap,value) -> if(value.isBlank()) text else text.replace(gap,value) }

@Composable internal fun ColumnScope.PrivacyPolicy() {
    val context=LocalContext.current
    val text by produceState("") { value=withContext(Dispatchers.IO) { policy(context) } }
    SelectionContainer { Column { text.lineSequence().filter(String::isNotBlank).forEach { line -> when {
        line.startsWith("# ") -> Unit
        line.startsWith("## ") -> Text(line.drop(3),Modifier.padding(top=24.dp,bottom=6.dp).semantics { heading() },color=Ink,style=Type.text(620))
        line.startsWith("* ") -> Row(Modifier.padding(bottom=6.dp)) { Text("•",Modifier.width(18.dp).clearAndSetSemantics {},color=Muted,style=Type.note()); Text(bold(line.drop(2)),color=Muted,style=Type.note()) }
        else -> Text(bold(line),Modifier.padding(bottom=8.dp),color=Muted,style=Type.note())
    } } } }
}
internal fun bold(line: String)=buildAnnotatedString { line.split("**").forEachIndexed { i,part -> if(i%2==1) withStyle(SpanStyle(fontWeight=FontWeight(650))) { append(part) } else append(part) } }

/** Stands under everything an AI has written. */
@Composable internal fun AiFoot(vm: JournalModel,said: String,modifier: Modifier=Modifier,remove: (()->Unit)?=null) {
    val sheets=LocalSheets.current
    Column(modifier) {
        Body(tr("Von einer KI geschrieben. Das kann falsch sein und ist kein ärztlicher Rat."),Modifier.padding(top=10.dp))
        AiReport(vm,said,sheets)
        if(remove!=null) TextAction(tr("Entfernen"),icon="trash",color=Muted,onClick=remove)
    }
}
@Composable internal fun AiReport(vm: JournalModel,said: String,sheets: Sheets=LocalSheets.current) =
    TextAction(tr("KI-Antwort melden"),icon="shield",color=Muted) { sheets.show(tr("KI-Antwort melden")) { close -> Report(vm.ai,said,close) } }

internal val reasons=listOf("Verletzend oder gefährlich","Falsch","Passt nicht zu meinem Text","Etwas anderes")
/** What goes into a report. The answer itself only goes along when somebody wants it to. */
internal fun reportText(settings: ProviderSettings,reason: String,said: String?)=listOfNotNull("Grund: $reason","KI: ${settings.provider.label}, ${settings.model}","Still ${BuildConfig.VERSION_NAME}",said?.let { "Antwort:\n$it" }).joinToString("\n")
@Composable private fun ColumnScope.Report(settings: ProviderSettings,said: String,close: ()->Unit) {
    val context=LocalContext.current
    val mail=BuildConfig.OWNER_MAIL
    var why by remember { mutableIntStateOf(0) }
    var along by remember { mutableStateOf(false) }
    Body(tr("Was stimmt mit der Antwort nicht?"),Modifier.padding(bottom=4.dp),style=Type.text())
    reasons.forEachIndexed { i,reason -> RowLink(tr(reason),line=i>0,chosen=i==why) { why=i } }
    if(mail.isNotBlank() && said.isNotBlank()) SwitchRow(tr("Antwort mitschicken"),along,Modifier.padding(top=8.dp),sub=tr("Sie kann etwas aus deinem Text verraten")) { along=it }
    Body(if(mail.isNotBlank()) tr("Es öffnet sich eine E-Mail, die du selbst abschickst.") else tr("Es öffnet sich eine öffentliche Seite. Schreib dort nichts Privates hinein."),Modifier.padding(top=12.dp))
    GlassAction(tr("Weiter"),Modifier.fillMaxWidth().padding(top=14.dp)) {
        val text=reportText(settings,reasons[why],said.takeIf { along && mail.isNotBlank() })
        fun code(s: String)=URLEncoder.encode(s,"UTF-8").replace("+","%20")
        if(mail.isNotBlank()) runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO,Uri.parse("mailto:$mail?subject=${code("Still: KI-Antwort")}&body=${code(text)}"))) }
        else context.browse("$SOURCE/issues/new?title=${code("KI-Antwort")}&body=${code(text)}")
        close()
    }
}

@Composable internal fun HelpLine(modifier: Modifier=Modifier) {
    val context=LocalContext.current
    Column(modifier) {
        Body(tr("Still ist ein Tagebuch und ersetzt keine Hilfe. Bei Gefahr wähle den Notruf."))
        TextAction(tr("Kostenlose Hilfe in deinem Land"),color=Accent,trailing="chevron") { context.browse(HELP) }
    }
}

/** Android itself empties the app: entries, dreams, keys, settings, speech pack. Nothing can be forgotten that way. */
@Composable internal fun ColumnScope.EraseAll(close: ()->Unit) {
    val context=LocalContext.current
    var sure by remember { mutableStateOf(false) }
    Body(tr("Einträge, Träume, Rückblicke, Einstellungen und das Sprachpaket werden von diesem Gerät gelöscht. Es gibt keine Kopie, und niemand kann sie zurückholen."),style=Type.text())
    Body(tr("Dateien, die du exportiert hast, bleiben, wo du sie abgelegt hast."),Modifier.padding(top=8.dp,bottom=8.dp))
    SwitchRow(tr("Ja, alles löschen"),sure) { sure=it }
    GlassAction(tr("Endgültig löschen"),Modifier.fillMaxWidth().padding(top=12.dp),"trash",enabled=sure,color=Fault) { context.getSystemService(ActivityManager::class.java).clearApplicationUserData() }
    TextAction(tr("Lieber nicht"),Modifier.align(Alignment.CenterHorizontally).padding(top=6.dp),onClick=close)
}
