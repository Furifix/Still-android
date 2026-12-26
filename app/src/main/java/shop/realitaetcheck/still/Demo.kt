package shop.realitaetcheck.still

import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset
import java.util.UUID

/**
 * An invented journal, so every page can be seen full. It only ever lives in memory: [JournalModel] shows it in place
 * of the real one and never writes a word of it into the storage. The same day always gives the same journal.
 */
internal object Demo {
    private class Page(val mood: String,val title: String,val body: String,val tags: String="")
    private const val LOREM="Lorem ipsum dolor sit amet, consetetur sadipscing elitr, sed diam nonumy eirmod tempor invidunt ut labore et dolore magna aliquyam erat. At vero eos et accusam et justo duo dolores et ea rebum."
    private val pages=listOf(
        Page("Ruhig","Dürüm am Kanal","Mit einem viel zu großen Dürüm auf der Mauer gesessen. Die Soße war schneller als ich.\n\nDanach noch eine Runde am Wasser, ganz ohne Kopfhörer.","Essen, Spaziergang"),
        Page("Leicht","Die Ente auf dem Dach","Eine Ente saß auf dem Autodach und hat alle Leute angeschaut, als wären wir das Problem. Ich habe den halben Weg gelacht.","Spaziergang"),
        Page("Wach","Endlich sortiert","Den Schrank ausgeräumt und drei gleiche Dosenöffner gefunden. Jetzt habe ich Energie für den Keller.","Zuhause"),
        Page("Unruhig","","Zu viele Fenster offen, am Rechner und im Kopf. Abends hat ein Tee geholfen, ein bisschen.","Arbeit"),
        Page("Gemischt","Lorem am Montag","$LOREM\n\nMehr ist heute nicht passiert, und das war auch in Ordnung.","Arbeit"),
        Page("Ruhig","","Den ganzen Nachmittag gelesen, bis das Licht weg war.","Lesen"),
        Page("Leicht","Spontan ans Meer","Zwei Stunden Zug für eine Stunde Wind. Es hat sich trotzdem gelohnt, weil niemand einen Plan hatte.","Reise, Freunde"),
        Page("Schwer","Zu lange wach","Um drei noch die Decke angeschaut. Es ist nichts passiert, es war nur alles gleichzeitig da.","Schlaf"),
        Page("Wach","Sechs Kilometer","Am Fluss gelaufen, die letzten zwei ohne auf die Uhr zu schauen. Meine Beine sagen nein, mein Kopf sagt danke.","Sport"),
        Page("Leicht","Pizza mit Ananas","Wir haben abgestimmt, und die Ananas hat gewonnen. Drei zu zwei. Ich trage das Ergebnis mit Würde.","Essen, Freunde"),
        Page("Ruhig","Regen am Fenster","Der Regen hat den Termin abgesagt, nicht ich. So einen Vormittag geschenkt zu bekommen, passiert selten.","Zuhause"),
        Page("Gemischt","","Gute Gespräche, schlechtes Karaoke, der letzte Bus.","Freunde"),
        Page("Wach","Die Idee mit dem Regal","Nachts noch gezeichnet, morgens den Kaffee drübergekippt. Die Idee hat überlebt und sieht jetzt sogar besser aus.","Zuhause, Ideen"),
        Page("Unruhig","Der verschwundene Schlüssel","Zwanzig Minuten gesucht. Er lag im Kühlschrank, neben dem Käse. Ich stelle keine Fragen mehr.","Zuhause"),
        Page("Leicht","Markttag","Eine Tüte Kirschen, ein Gespräch über Wetter und eine Gurke, die wie ein Fragezeichen aussieht.","Essen, Spaziergang"),
        Page("Ruhig","Handy aus, Kerze an","Eine Stunde lang nicht erreichbar gewesen. Es hat niemand gemerkt, und genau das war das Schöne daran.","Abend"),
        Page("Schwer","","Heute ging wenig. Morgen vielleicht wieder mehr."),
        Page("Wach","Vortrag überstanden","Die Folien haben sich in falscher Reihenfolge gezeigt, und trotzdem haben am Ende alle genickt.","Arbeit"),
        Page("Leicht","Der Hund von nebenan","Er heißt Kartoffel. Mehr muss man über diesen Tag eigentlich gar nicht wissen.","Spaziergang"),
        Page("Gemischt","Halb und halb","$LOREM Stet clita kasd gubergren, no sea takimata sanctus est.","Ideen"),
        Page("Ruhig","","Suppe gekocht und dabei nichts anderes gemacht. Nur Suppe.","Essen, Abend"),
        Page("Leicht","Tanzen in der Küche","Das Lied lief dreimal hintereinander. Beim dritten Mal kannte sogar der Wasserkocher den Text.","Musik, Zuhause"),
        Page("Unruhig","Alles auf einmal","Drei Nachrichten, zwei Anrufe und eine Taube im Treppenhaus. Die Taube war noch am vernünftigsten.","Arbeit"),
        Page("Wach","Neue Strecke","Eine Haltestelle früher ausgestiegen und eine Straße gefunden, in der alle Türen blau sind.","Spaziergang"),
        Page("Ruhig","Sonntag ohne Plan","Lange gefrühstückt, kurz gelüftet, wieder hingelegt. Mehr Erfolg passt in keinen Kalender.","Zuhause, Schlaf"))
    private class Dream(val back: Int,val mood: String,val title: String,val body: String,val reading: String="")
    // Garten, Wasser, Oma, Zug, Treppe, Haus and Katze come back in several nights, so the picture of the motifs fills up.
    private val nights=listOf(
        Dream(1,"Ruhig","Die Treppe im Garten","Eine Treppe führte mitten im Garten nach unten, und ganz unten stand Wasser, klar wie Glas. Es war warm, und ich wollte nur wissen, wie tief es ist.",
            "Die Stufen führen nach unten, und dort ist nichts Bedrohliches, sondern etwas Klares. Vielleicht zeigt sich hier Neugier auf etwas, das lange unter der Oberfläche lag."),
        Dream(3,"Leicht","Dürüm für alle","Meine Oma verkaufte Dürüm aus einem Zug, und jeder bekam einen mit Schleife."),
        Dream(4,"Unruhig","Der falsche Zug","Dann fuhr der Zug los, bevor ich eingestiegen war. Hinter den Fenstern stand überall Wasser."),
        Dream(6,"Gemischt","","Eine sprechende Katze wohnte in dem alten Haus und wollte die Miete in Knöpfen."),
        Dream(8,"Wach","Bühne","Ich sollte singen und kannte kein einziges Wort, nur meine Oma hat trotzdem geklatscht."),
        Dream(9,"Leicht","Fliegen, ganz niedrig","Ich flog so niedrig über das Haus, dass meine Schuhe den Garten berührten."),
        Dream(11,"Ruhig","","Endlos viele Bücher auf einer Treppe, und jedes war warm wie Brot."),
        Dream(13,"Schwer","Kein Zug mehr","Am Gleis fuhr kein Zug mehr, und eine Katze schüttelte langsam den Kopf."),
        Dream(15,"Wach","Der Fahrstuhl","Er fuhr seitwärts, quer durch den Garten, und hielt direkt vor meiner alten Schule."),
        Dream(17,"Leicht","","Mit Oma am Wasser, und die Enten trugen kleine Hüte.",
            "Die Szene wirkt verspielt und vertraut. Womöglich geht es weniger um die Enten als darum, wer neben dir steht."),
        Dream(19,"Unruhig","Zu viele Türen","Ein Haus mit hundert Türen, und hinter jeder begann dieselbe Treppe."),
        Dream(22,"Ruhig","Die Katze am Steuer","Sie fuhr das Boot, das Wasser war ganz still, und die Katze kannte den Weg."),
        Dream(25,"Gemischt","Lorem im Schlaf","Alle sprachen Lorem ipsum, und ich habe jedes einzelne Wort davon verstanden."),
        Dream(28,"Leicht","Kirschregen","Es regnete Kirschen in den Garten, und niemand fand das merkwürdig."),
        Dream(34,"Schwer","","Ich suchte im Haus nach einem Zimmer, das es gestern noch gab."),
        Dream(41,"Ruhig","Brief ohne Absender","Darin stand nur: Komm zum Wasser, wenn du Zeit hast."))

    private fun note(today: LocalDate,back: Long,name: String)=Note(UUID.nameUUIDFromBytes("demo $name".toByteArray()).toString(),today.minusDays(back).toString(),completed=true,
        updated=today.minusDays(back).atTime(20,15).toInstant(ZoneOffset.UTC).toEpochMilli())
    fun notes(today: LocalDate): List<Note> {
        // Nearly every day at first, then thinner, over more than a year.
        val days=(1L..400L).filter { d -> if(d<=70) d%7!=5L else if(d<=160) d%2==0L else d%3==0L }.toMutableList()
        // The same day a year and two years ago, for the look back.
        for(y in 1L..2L) { val d=java.time.temporal.ChronoUnit.DAYS.between(today.minusYears(y),today); if(d !in days) days+=d }
        val entries=days.mapIndexed { i,d ->
            val back=today.minusDays(d)==today.minusYears(1) || today.minusDays(d)==today.minusYears(2)
            val p=if(back) pages[0] else pages[(i*7+i/pages.size)%pages.size]
            val quick=i%11==6 && !back
            note(today,d,"entry $d").copy(title=if(quick) "" else p.title,body=if(quick) p.body.substringBefore("\n").substringBefore(". ").trimEnd('.')+"." else p.body,mood=p.mood,tags=p.tags,favorite=i%9==2,
                mode=if(quick) Mode.QUICK else if(i%3==0) Mode.FREE else Mode.GUIDED,question=if(i%3==0 || quick) "" else tr(questions[i%questions.size]),palette=moodPalettes.getValue(p.mood))
        }
        return entries+nights.map { n -> note(today,n.back.toLong(),"dream ${n.back}").copy(title=n.title,body=n.body,mood=n.mood,mode=Mode.DREAM,question=tr(dreamStarts.first()),reflection=n.reading,palette=2) }
    }
    /** What an AI would have written about these weeks, under the names [ReviewSheet] looks for. */
    fun reviews(today: LocalDate): Map<String,String> {
        val month=YearMonth.from(today); val before=month.minusMonths(1)
        val text="Es ging viel um kleine Wege: am Kanal, zum Markt, eine Haltestelle früher raus. Dazwischen liegen zwei schwere Nächte und mehrere Abende, an denen das Handy aus blieb. Essen kommt auffällig oft vor, meistens zusammen mit guter Laune."
        return mapOf("$MONTH · ${month.atDay(1)} – $today" to text,"$WEEK · ${today.minusDays(6)} – $today" to "Eine Woche mit wenig Plan und viel Spaziergang. Am leichtesten waren die Tage, an denen etwas Unerwartetes dazwischenkam.",
            "$MONTH · ${before.atDay(1)} – ${before.atEndOfMonth()}" to text)
    }
}
