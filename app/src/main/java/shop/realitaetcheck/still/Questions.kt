package shop.realitaetcheck.still

import java.time.LocalDate
import kotlin.random.Random

// The German text of a question is also its name: hidden questions and translations are found by it. Never reword one, add another.

/** Asked whatever somebody has chosen. */
internal val questions = listOf(
    "Was ist dir heute im Kopf geblieben?",
    "Welchen kleinen Moment möchtest du festhalten?",
    "Was hat dir heute Energie gegeben?",
    "Was hat mehr Raum eingenommen, als du wolltest?",
    "Wann hast du heute kurz aufgeatmet?",
    "Welches Gespräch klingt noch nach?",
    "Was war heute anders als erwartet?",
    "Was würdest du von diesem Tag gerne mitnehmen?",
    "Was beschäftigt dich gerade?",
    "Wann hast du dich heute ganz bei dir gefühlt?",
    "Was hättest du heute gut gebrauchen können?",
    "Was möchtest du für morgen offenlassen?",
    "Was ist dir erst im Rückblick aufgefallen?",
    "Welche Kleinigkeit hat einen Unterschied gemacht?",
    "Was hast du heute übersehen, bis es still wurde?",
    "Welches Bild von heute würdest du aufhängen?",
    "Wonach hat dieser Tag gerochen, geklungen oder geschmeckt?",
    "Was hast du heute zum ersten Mal gemacht oder gedacht?",
    "Was hast du heute gesagt, das du auch so gemeint hast?",
    "Wobei hast du heute die Zeit vergessen?",
    "Welche Überschrift bekommt dieser Tag?",
    "Was hast du heute für dich behalten?",
    "Was hat dich heute überrascht?",
    "Wie würdest du heute in drei Sätzen erzählen?",
    "Welcher Teil des Tages gehörte nur dir?"
)

/** What somebody can add. The names are kept in their settings, so they stay as they are. */
internal val themes = linkedMapOf(
    "Dankbarkeit" to listOf("Wofür bist du heute dankbar?","Wer hat dir heute den Tag leichter gemacht?","Was war heute gut, ohne dass du etwas dafür getan hast?","Was hast du, das du oft vergisst?",
        "Welches kleine Glück war heute umsonst?","Wem hast du heute noch nicht Danke gesagt?","Was an deinem Zuhause magst du gerade?"),
    "Gefühle" to listOf("Wo im Körper spürst du diesen Tag?","Welches Gefühl war heute am lautesten?","Was brauchst du gerade am meisten?","Was hast du heute heruntergeschluckt?",
        "Was hat dir heute gutgetan?","Wann warst du heute strenger mit dir als nötig?","Wenn deine Stimmung ein Wetter wäre, welches?"),
    "Familie" to listOf("Was hat heute jemand aus deiner Familie gesagt?","Wem aus deiner Familie möchtest du etwas erzählen?","Was habt ihr heute zusammen gemacht?","Welche Familiengeschichte ist dir heute eingefallen?",
        "Was hast du von deinen Eltern übernommen?","Worüber lacht nur ihr?","Was möchtest du anders machen als zu Hause?"),
    "Freundschaft" to listOf("An wen hast du heute gedacht?","Bei wem möchtest du dich mal wieder melden?","Worüber habt ihr zuletzt gelacht?","Wer hat dir heute zugehört?",
        "Bei wem musst du dich nicht erklären?","Was schätzt jemand an dir, das du selbst kaum siehst?","Welche Freundschaft hat sich verändert?"),
    "Liebe" to listOf("Wann hast du dich heute jemandem nah gefühlt?","Was möchtest du einem Menschen sagen, den du liebst?","Woran merkst du, dass dich jemand gernhat?","Welche Geste ist dir im Gedächtnis geblieben?",
        "Was hast du über Nähe gelernt?","Was vermisst du?"),
    "Arbeit" to listOf("Was hast du heute geschafft?","Was von der Arbeit nimmst du mit nach Hause?","Wann ging es dir heute leicht von der Hand?","Was darf morgen liegen bleiben?",
        "Worauf bist du heute ein bisschen stolz?","Welche Aufgabe schiebst du vor dir her, und warum?","Was hast du heute gelernt?"),
    "Mut" to listOf("Was hast du dich heute getraut?","Wozu möchtest du öfter Nein sagen?","Was würdest du tun, wenn niemand zuschaut?","Welcher Schritt wäre klein genug für morgen?",
        "Wovor hattest du früher Angst und heute nicht mehr?","Wofür lohnt es sich, unbequem zu sein?"),
    "Schlaf und Körper" to listOf("Wie hast du geschlafen?","Was hat dein Körper heute gebraucht?","Wann hast du dich heute lebendig gefühlt?","Was hilft dir, abends runterzukommen?",
        "Was hast du heute für dich getan?","Woran merkst du, dass du eine Pause brauchst?"),
    "Ideen" to listOf("Welche Idee lässt dich nicht los?","Was möchtest du gerne mal ausprobieren?","Was würdest du bauen, schreiben oder malen, wenn du Zeit hättest?","Was hat dich heute neugierig gemacht?",
        "Welchen Satz von heute möchtest du behalten?","Was wäre die verrückte Version deines Plans?"),
    "Erinnerungen" to listOf("Welcher Ort von früher fällt dir heute ein?","Was hätte dich mit zehn an deinem heutigen Tag gefreut?","Welches Lied bringt dich sofort zurück?","Was war vor einem Jahr ganz anders?",
        "Welche Erinnerung möchtest du nicht verlieren?","Wer hat dich geprägt, ohne es zu wissen?"),
    "Loslassen" to listOf("Was darf heute hierbleiben?","Was kannst du gerade nicht ändern?","Wem möchtest du verzeihen, vielleicht dir selbst?","Welchen Gedanken hast du heute zu oft gedacht?",
        "Was wird leichter, wenn du es aufschreibst?","Was hat heute nicht geklappt und ist trotzdem in Ordnung?"),
    "Zukunft" to listOf("Worauf freust du dich?","Was soll in einem Monat anders sein?","Was möchtest du nächste Woche öfter tun?","Wie sieht ein guter Tag für dich aus?",
        "Was würde dein älteres Ich dir heute raten?","Was fängt gerade erst an?")
)

/** Asked while somebody writes. */
internal val followUps = listOf(
    "Was genau ist dir daran wichtig?",
    "An welchen Augenblick denkst du dabei zuerst?",
    "Was hast du in dem Moment gebraucht?",
    "Was möchtest du davon in Erinnerung behalten?",
    "Was daran würdest du jemandem erzählen?",
    "Was würdest du beim nächsten Mal anders machen?",
    "Was ist dir daran erst später aufgefallen?",
    "Wie hat sich das angefühlt?",
    "Wer war noch dabei?",
    "Was war kurz davor?",
    "Was hat dich daran überrascht?",
    "Was hast du nicht gesagt?",
    "Womit hängt das zusammen?",
    "Was bleibt davon bis morgen?",
    "Was würde eine gute Freundin dazu sagen?",
    "Seit wann ist das so?",
    "Was wäre das Gegenteil davon?",
    "Welches Detail fehlt noch?",
    "Was wünschst du dir dazu?",
    "Und was noch?"
)

private val relevantQuestions = listOf(
    listOf("gespräch","telefon","erzählt") to "Was ist dir von diesem Gespräch geblieben?",
    listOf("arbeit","team","büro") to "Gab es bei der Arbeit einen Moment, der nachwirkt?",
    listOf("spaziergang","wald","draußen") to "Was ist dir draußen besonders aufgefallen?",
    listOf("müde","pause","geschlafen") to "Wann hättest du heute eine Pause gebrauchen können?",
    listOf("gefreut","schön","gelacht") to "Was hat den Moment für dich besonders gemacht?",
    listOf("streit","gestritten","diskutiert") to "Was hättest du gerne noch gesagt?",
    listOf("mama","papa","oma","opa","schwester","bruder") to "Was verbindet euch gerade?",
    listOf("angst","sorge","nervös") to "Was würde dir jetzt ein kleines Stück Sicherheit geben?",
    listOf("gelernt","prüfung","schule","uni") to "Was davon ging leichter als gedacht?",
    listOf("musik","konzert","lied") to "Was hat die Musik mit dir gemacht?"
)

/** First what fits the words, then the others in an order of their own for every [seed], so two days never ask alike. */
internal fun localFollowUp(body: String,step: Int,seed: Int=0): String {
    val lower=body.lowercase(German)
    val observed=relevantQuestions.filter { (words,_) -> words.any { it in lower } }
    val rest=followUps.shuffled(Random(seed))
    return if(step<observed.size) observed[step].second else rest[Math.floorMod(step-observed.size,rest.size)]
}

/** Every question comes once before one comes again, in an order that looks like chance and stays put for the day. */
internal fun questionOf(pool: List<String>,date: LocalDate,turned: Int=0): String {
    val n=date.toEpochDay().toInt()-20811+turned
    return pool.shuffled(Random(Math.floorDiv(n,pool.size)*31+7))[Math.floorMod(n,pool.size)]
}

/** The ends by which a dream can be pulled back. */
internal val dreamStarts = listOf(
    "Was ist das Letzte, das du gesehen hast?",
    "Mit welchem Gefühl bist du aufgewacht?",
    "Wo warst du?",
    "Wer war bei dir?",
    "Was weißt du noch von deinem Traum?",
    "Was war anders als in Wirklichkeit?"
)
private val dreamFollowUps = listOf(
    "Was kam davor?",
    "Was hast du in dem Moment gefühlt?",
    "Woran erinnert dich dieser Ort?",
    "Wen aus deinem Leben hättest du dort erwartet?",
    "Welche Farbe oder welches Licht war da?",
    "Was wolltest du gerade tun?",
    "Was hat dich im Traum gar nicht gewundert?",
    "Kennst du etwas davon aus einem anderen Traum?",
    "Wie hätte er weitergehen sollen?",
    "Was davon ist dir gestern begegnet?"
)
internal fun dreamFollowUp(step: Int,seed: Int): String = dreamFollowUps.shuffled(Random(seed)).let { it[Math.floorMod(step,it.size)] }
internal const val PAST_QUESTION = "Was möchtest du von diesem Tag festhalten?"
