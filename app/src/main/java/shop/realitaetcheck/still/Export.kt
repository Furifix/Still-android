package shop.realitaetcheck.still

import java.time.LocalDate

/**
 * The whole journal as one page that every browser opens, today and in twenty years. The same file carries the complete data
 * for Still itself, so nobody has to know or choose a file format.
 */
internal object Keepsake {
    private const val OPEN="<script type=\"application/json\" id=\"still\">"
    private const val CLOSE="</script>"
    private fun safe(text: String)=buildString(text.length) { text.forEach { append(when(it) { '&' -> "&amp;"; '<' -> "&lt;"; '>' -> "&gt;"; '"' -> "&quot;"; else -> it }) } }

    fun page(notes: List<Note>,personal: Personal,history: Map<String,String>,data: String,today: LocalDate): String = buildString {
        fun line(tag: String,text: String,kind: String="") { if(text.isNotBlank()) append("<$tag${if(kind.isEmpty()) "" else " class=\"$kind\""}>${safe(text.trim())}</$tag>\n") }
        append("<!DOCTYPE html>\n<html lang=\"${Tongue.code}\"><head><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">\n")
        // The page may load nothing and run nothing. What is private stays in the file.
        append("<meta http-equiv=\"Content-Security-Policy\" content=\"default-src 'none'; style-src 'unsafe-inline'\"><meta name=\"referrer\" content=\"no-referrer\">\n")
        append("<title>${safe(tr("Mein Journal"))}</title>\n<style>$STYLE</style></head><body>\n")
        line("h1",tr("Mein Journal")); line("p",tr("Gesichert am %s",today.formatDe("d. MMMM yyyy")),"quiet")
        listOf(tr("Einträge") to notes.filterNot { it.dream },tr("Träume") to notes.filter { it.dream }).forEach { (name,all) ->
            if(all.isEmpty()) return@forEach
            line("h2",name)
            all.forEach { n ->
                append("<article>\n")
                line("p",listOf(LocalDate.parse(n.day).titleDe("EEEE, d. MMMM yyyy"),if(n.mood.isBlank()) "" else personal.nameOf(n.mood),n.tags).filter(String::isNotBlank).joinToString(" · "),"quiet")
                line("h3",n.title); line("p",tr(n.question),"asked")
                n.body.split(Regex("\n{2,}")).forEach { block -> block.lines().groupConsecutive { it.startsWith(ASKED) }.forEach { (asked,lines) ->
                    line("p",lines.joinToString("\n") { it.removePrefix(ASKED) },if(asked) "asked" else "") } }
                if(n.reflection.isNotBlank()) { line("p",tr("Von der KI geschrieben"),"quiet"); line("p",n.reflection,"aside") }
                append("</article>\n")
            }
        }
        if(history.isNotEmpty()) { line("h2",tr("Rückblicke")); history.forEach { (period,text) -> append("<article>\n"); line("p",period,"quiet"); line("p",text); append("</article>\n") } }
        append(OPEN).append(data.replace("<","\\u003c")).append(CLOSE).append("\n</body></html>\n")
    }
    private fun <T> List<T>.groupConsecutive(key: (T)->Boolean): List<Pair<Boolean,List<T>>> {
        val out=ArrayList<Pair<Boolean,ArrayList<T>>>()
        forEach { val k=key(it); if(out.lastOrNull()?.first==k) out.last().second+=it else out+=k to arrayListOf(it) }
        return out
    }
    /** The data inside a page of [page], or a file that is nothing but data, as earlier versions wrote it. */
    fun data(bytes: ByteArray): String {
        val text=bytes.decodeToString().removePrefix("\uFEFF")
        if(text.trimStart().startsWith("{")) return text
        val from=text.indexOf(OPEN); require(from>=0); val start=from+OPEN.length
        return text.substring(start,text.indexOf(CLOSE,start).also { require(it>=0) })
    }
    private const val STYLE=":root{color-scheme:light dark}body{max-width:38rem;margin:0 auto;padding:3rem 1.25rem 5rem;font:1.06rem/1.62 Georgia,serif;background:#faf6f1;color:#2b2320}"+
        "h1{font-size:2.1rem;font-weight:500;margin:0}h2{font-size:1.5rem;font-weight:500;margin:3.5rem 0 0}h3{font-size:1.2rem;margin:.2rem 0 .6rem}p{margin:.6rem 0;white-space:pre-line;overflow-wrap:anywhere}"+
        "article{padding:1.6rem 0;border-top:1px solid #8884;break-inside:avoid-page}h2+article{border:0}.quiet{font:.9rem/1.5 system-ui,sans-serif;color:#75655d}.asked{font-style:italic;color:#8a4b3c}.aside{padding-left:1rem;border-left:2px solid #8886}"+
        "@media(prefers-color-scheme:dark){body{background:#0d0a0b;color:#f1e8e2}.quiet{color:#b3a39b}.asked{color:#e0a48f}}"
}
