package shop.realitaetcheck.still

import java.time.LocalDate
import java.time.LocalTime

// How Still speaks. Short, warm, never more than one sentence and a half, and nothing it does not know.

/** Said after an entry is closed. */
internal fun kept(note: Note,first: Boolean=false,time: LocalTime=Clock.now().toLocalTime()): String {
    if(note.letter) return if(note.opens.isBlank()) tr("Dein Brief ist gesichert.") else tr("Versiegelt bis zum %s.",LocalDate.parse(note.opens).formatDe("d. MMMM yyyy"))
    val day=LocalDate.parse(note.day)
    return when {
        day!=Clock.date() -> tr("Für den %s festgehalten.",day.formatDe("d. MMMM"))
        first -> tr("Festgehalten. Dein erster Tag hat Licht.")
        note.mood=="Schwer" || note.mood=="Unruhig" -> tr("Festgehalten. Gut, dass es nicht nur in dir bleibt.")
        time.hour in 4..10 -> tr("Festgehalten. Komm gut in den Tag.")
        time.hour>=19 || time.hour<4 -> tr("Festgehalten. Der Tag darf jetzt gehen.")
        else -> tr("Für heute festgehalten.")
    }
}
/** Said on Heute, above the question, by someone who knows the hour and perhaps a name. */
internal fun greeting(time: LocalTime,name: String): String {
    val word=when(time.hour) { in 4..10 -> tr("Guten Morgen"); in 11..16 -> tr("Hallo"); in 17..21 -> tr("Guten Abend"); else -> tr("Noch wach") }
    return if(name.isBlank()) word else "$word, $name"
}
