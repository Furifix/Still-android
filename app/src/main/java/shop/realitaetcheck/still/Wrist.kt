package shop.realitaetcheck.still

import com.google.android.gms.wearable.*
import kotlinx.coroutines.runBlocking
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

/** A mood the watch has sent, as an entry. Null for anything this app would not have sent itself. */
internal fun moodNote(path: String,mood: String,day: String,at: Long): Note? {
    val id=path.removePrefix("/still/mood/").takeIf { it!=path }?.let { runCatching { UUID.fromString(it).toString() }.getOrNull() } ?: return null
    if(mood !in moods || at !in 1_600_000_000_000L..System.currentTimeMillis()+86_400_000L) return null
    val date=runCatching { LocalDate.parse(day) }.getOrNull() ?: Instant.ofEpochMilli(at).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    return Note(id=id,day=date.toString(),mode=Mode.QUICK,mood=mood,palette=moodPalettes[mood] ?: 6,completed=true,updated=at)
}

/** Takes a mood from the watch, seals it like every other entry, and only then removes it from the way. */
class WristService : WearableListenerService() {
    override fun onDataChanged(events: DataEventBuffer) {
        for(event in events) {
            if(event.type!=DataEvent.TYPE_CHANGED) continue
            val item=event.dataItem; val data=runCatching { DataMapItem.fromDataItem(item).dataMap }.getOrNull() ?: continue
            val note=moodNote(item.uri.path.orEmpty(),data.getString("mood").orEmpty(),data.getString("day").orEmpty(),data.getLong("at")) ?: continue
            // This runs on a thread of its own that Android keeps awake.
            runCatching {
                runBlocking { journal.entries().upsert(SealedEntry(note.id,Vault().seal(note.json().toString().toByteArray(),"entry:${note.id}"))) }
                Wearable.getDataClient(this).deleteDataItems(item.uri)
            }
        }
    }
}
