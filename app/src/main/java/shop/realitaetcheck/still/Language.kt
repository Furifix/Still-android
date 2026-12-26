package shop.realitaetcheck.still

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.runtime.*
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A language is one file in assets/lang: the German text of the app on the left, its own on the right. */
internal val languages = linkedMapOf("de" to "Deutsch","en" to "English","es" to "Español","fr" to "Français","it" to "Italiano","pt" to "Português","nl" to "Nederlands","pl" to "Polski","tr" to "Türkçe")

/** What Still speaks right now. Changing it redraws everything that is on screen. */
internal object Tongue {
    var code by mutableStateOf("de")
        private set
    private var words by mutableStateOf<Map<String,String>>(emptyMap())
    var locale: Locale by mutableStateOf(German)
        private set
    /** An empty choice follows the phone. A phone that speaks none of ours gets English. */
    fun pick(choice: String,system: Locale=Locale.getDefault())=choice.takeIf { it in languages } ?: system.language.takeIf { it in languages } ?: "en"
    fun use(context: Context,choice: String) {
        val next=pick(choice)
        if(next==code && (next=="de" || words.isNotEmpty())) return
        words=if(next=="de") emptyMap() else runCatching { read(context,next) }.getOrDefault(emptyMap())
        locale=if(next=="de") German else Locale.getDefault().takeIf { it.language==next } ?: Locale.forLanguageTag(next)
        code=next
    }
    fun read(context: Context,code: String): Map<String,String> {
        val j=JSONObject(context.assets.open("lang/$code.json").bufferedReader().use { it.readText() })
        return j.keys().asSequence().associateWith(j::getString)
    }
    fun word(german: String)=words[german] ?: german
}
/** The German text is the key. What has no translation yet stays readable in German. */
internal fun tr(german: String,vararg values: Any?): String {
    val text=Tongue.word(german)
    return if(values.isEmpty()) text else runCatching { String.format(Tongue.locale,text,*values) }.getOrDefault(text)
}
private val formats=java.util.concurrent.ConcurrentHashMap<Triple<String,Locale,String>,DateTimeFormatter>()
/** Dates in the order each language knows. The patterns are written the German way. */
internal fun LocalDate.formatDe(pattern: String): String {
    val locale=Tongue.locale; val key=Triple(Tongue.code,locale,pattern)
    // Reading a pattern is slow, and a list asks for the same few again and again while it scrolls.
    formats[key]?.let { return format(it) }
    val own=if(Tongue.code=="de" || pattern.length<5 && !pattern.contains('d')) pattern.replace("MMMM",if(pattern.contains('d') || Tongue.code=="de") "MMMM" else "LLLL")
        else DateFormat.getBestDateTimePattern(locale,pattern.filter(Char::isLetter))
    return format(DateTimeFormatter.ofPattern(own,locale).also { formats[key]=it })
}
/** The same date at the start of a line or as a title: many languages write months and days small, a title never. */
internal fun LocalDate.titleDe(pattern: String)=formatDe(pattern).replaceFirstChar { it.titlecase(Tongue.locale) }
