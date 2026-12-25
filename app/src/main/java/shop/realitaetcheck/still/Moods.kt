package shop.realitaetcheck.still

import org.json.JSONArray
import org.json.JSONObject

internal val moods = listOf("Ruhig","Leicht","Wach","Schwer","Unruhig","Gemischt")
internal val moodPalettes = mapOf("Ruhig" to 2,"Leicht" to 9,"Wach" to 12,"Schwer" to 10,"Unruhig" to 11,"Gemischt" to 6)

private val signs = linkedMapOf(
    "Leicht" to listOf("gesungen","gelacht","schön","leicht","froh","freu","sonne","dankbar","lustig","umarm"),
    "Schwer" to listOf("streit","müde","traurig","allein","vermiss","schwer","gewein","weine","verlor"),
    "Unruhig" to listOf("stress","angst","nervös","hektik","wütend","zu viel","sorge"),
    "Wach" to listOf("geschafft","idee","energie","gelaufen","neugier","los geht","angefangen"),
    "Ruhig" to listOf("ruhig","spazier","langsam","atme","ausgeruht","gelesen","still")
)
private val negated = Regex("(nicht|kein|keine|nie) (\\S+ )?$")
/** Words that only look like a sign: "vielleicht" is not light, "Freund" is not joy. */
private val falseFriends = listOf("vielleicht","schwester","freund","freitag","unruhig")

/** Reads the mood on the device from plain word stems. Null when the text gives no hint. */
internal fun readMood(text: String): String? {
    var s=text.lowercase(German)
    falseFriends.forEach { word -> s=s.replace(word,if(word=="unruhig") "nervös" else "·".repeat(word.length)) }
    var best: String?=null; var top=0; var tie=false
    for((mood,stems) in signs) {
        var n=0
        for(stem in stems) {
            var i=s.indexOf(stem)
            while(i>=0) {
                if(!negated.containsMatchIn(s.substring((i-24).coerceAtLeast(0),i))) n++
                i=s.indexOf(stem,i+1)
            }
        }
        if(n>top) { top=n; best=mood; tie=false } else if(n>0 && n==top) tie=true
    }
    return if(best==null) null else if(tie) "Gemischt" else best
}

internal val themes = linkedMapOf(
    "Familie" to listOf("Was hat heute jemand aus deiner Familie gesagt?","Wem aus deiner Familie möchtest du etwas erzählen?","Was habt ihr heute zusammen gemacht?","Welche Familiengeschichte ist dir heute eingefallen?"),
    "Dankbarkeit" to listOf("Wofür bist du heute dankbar?","Wer hat dir heute den Tag leichter gemacht?","Was war heute gut, ohne dass du etwas dafür getan hast?","Was hast du, das du oft vergisst?"),
    "Arbeit" to listOf("Was hast du heute geschafft?","Was von der Arbeit nimmst du mit nach Hause?","Wann ging es dir heute leicht von der Hand?","Was darf morgen liegen bleiben?"),
    "Freundschaft" to listOf("An wen hast du heute gedacht?","Bei wem möchtest du dich mal wieder melden?","Worüber habt ihr zuletzt gelacht?","Wer hat dir heute zugehört?")
)

/** What belongs to the person: their questions, their names for moods. Kept sealed like the entries. */
internal data class Personal(
    val themes: Set<String> = emptySet(),val own: List<String> = emptyList(),val hidden: Set<String> = emptySet(),
    val names: Map<String,String> = emptyMap(),val colors: Map<String,Int> = emptyMap(),
    val recognise: Boolean = true,val earlier: Boolean = true,val spared: Set<String> = setOf("Schwer")
) {
    fun nameOf(mood: String)=names[mood]?.ifBlank { null } ?: mood
    fun colorOf(mood: String)=colors[mood] ?: moodPalettes[mood]
    /** A colour chosen for one entry wins, then its mood, then the light it was written in. */
    fun colorOf(note: Note)=if(note.ownColor) note.palette else colorOf(note.mood) ?: note.palette
    fun questions(): List<String> {
        val all=shop.realitaetcheck.still.questions+shop.realitaetcheck.still.themes.filterKeys { it in themes }.values.flatten()+own
        return all.filter { it !in hidden }.ifEmpty { shop.realitaetcheck.still.questions }
    }
    fun json(): JSONObject=JSONObject().put("themes",JSONArray(themes)).put("own",JSONArray(own)).put("hidden",JSONArray(hidden))
        .put("names",JSONObject(names)).put("colors",JSONObject(colors)).put("recognise",recognise).put("earlier",earlier).put("spared",JSONArray(spared))
    companion object {
        private fun JSONObject.list(key: String)=optJSONArray(key)?.let { a -> List(a.length()) { a.getString(it) } }
        fun read(j: JSONObject)=Personal(
            j.list("themes").orEmpty().filter { it in shop.realitaetcheck.still.themes }.toSet(),j.list("own").orEmpty().map { it.take(160) }.filter(String::isNotBlank).distinct(),j.list("hidden").orEmpty().toSet(),
            j.optJSONObject("names")?.let { n -> moods.filter(n::has).associateWith { n.getString(it).take(24) } }.orEmpty(),
            j.optJSONObject("colors")?.let { c -> moods.filter(c::has).associateWith { c.getInt(it).coerceIn(palettes.indices) } }.orEmpty(),
            j.optBoolean("recognise",true),j.optBoolean("earlier",true),j.list("spared")?.filter { it in moods }?.toSet() ?: setOf("Schwer"))
    }
}
