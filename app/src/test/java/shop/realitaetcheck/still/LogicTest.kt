package shop.realitaetcheck.still

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.time.LocalDate
import java.time.LocalTime

class TidyTest {
    private fun clean(s: String,vararg own: String)=Tidy.clean(s,own.toList())
    @Test fun soundsOfThinkingAreGone() = assertEquals("Ich war heute im Park.",clean("Ich ähm war äh heute im Park ähm."))
    @Test fun brokenWordsAreGone() { assertEquals("Ich habe gestern geschlafen",clean("Ich habe gest- gestern geschlafen")); assertEquals("Wir wollten eigentlich los",clean("Wir wollten eigent eigentlich los")) }
    @Test fun wholeWordsStay() { assertEquals("Vor- und Nachteile",clean("Vor- und Nachteile")); assertEquals("Das Haus Hausnummer drei",clean("Das Haus Hausnummer drei")); assertEquals("Es war sehr sehr schön",clean("Es war sehr sehr schön")) }
    @Test fun repeatsAreSaidOnce() = assertEquals("Ich wollte nach Hause",clean("Ich wollte ich wollte nach nach Hause"))
    @Test fun aCorrectionCounts() = assertEquals("Wir treffen uns am Dienstag",clean("Wir treffen uns am Montag ach nein am Dienstag"))
    @Test fun ownWordsAreSpelledTheirWay() { assertEquals("Ich arbeite an WeScale weiter",clean("Ich arbeite an wie Skale weiter","WeScale")); assertEquals("Das ist Glimmertag.",clean("Das ist glimmer Tag.","Glimmertag")) }
    @Test fun nothingIsInvented() { val t="Heute war ein guter Tag, und morgen wird es besser."; assertEquals(t,clean(t,"Glimmertag","Kaleidoskopie")); assertEquals("",clean("ähm")) }
    @Test fun offMeansOff() = assertEquals("ähm ja",Tidy.clean("ähm ja",emptyList(),false))
}
class QuestionTest {
    @Test fun everyDayAnotherQuestion() {
        val pool=questions; val from=LocalDate.of(2026,1,1); val seen=(0L until pool.size).map { questionOf(pool,from.plusDays(it),0) }
        assertTrue("too many twins: ${pool.size-seen.toSet().size}",(1 until seen.size).none { seen[it]==seen[it-1] }); assertTrue(seen.toSet().size>pool.size/2)
        assertNotEquals(questionOf(pool,from,0),questionOf(pool,from,1))
    }
    @Test fun noQuestionStandsTwice() { val all=questions+themes.values.flatten(); assertEquals(all.size,all.toSet().size); assertTrue(all.all { it.endsWith("?") && it.length<=160 }) }
    @Test fun aFollowUpIsNotTheLastOne() { for(i in 0..12) assertNotEquals(localFollowUp("Ein Text ohne Thema.",i,7),localFollowUp("Ein Text ohne Thema.",i+1,7)) }
    @Test fun ownWordsWithoutTheQuestions() { val n=Note(body="Erstens.\n\n${ASKED}Und dann?\nZweitens."); assertFalse(n.own.contains("Und dann")); assertTrue(n.own.contains("Zweitens")); assertEquals("Erstens.",n.headline) }
    @Test fun noticesNeverSpeakOfEntries() { for(h in 0..23) assertTrue(called(LocalTime.of(h,0),LocalDate.of(2026,3,3)).length<60) }
}
class DreamTest {
    private fun dream(n: Int,body: String,tags: String="",mood: String="")=Note(id=java.util.UUID(2,n.toLong()).toString(),day="2026-01-0$n",mode=Mode.DREAM,body=body,tags=tags,mood=mood)
    @Test fun whatReturnsIsFound() {
        val m=motifs(listOf(dream(1,"Ich stand auf einer Treppe am Wasser."),dream(2,"Lauter Treppen, und unten lag das Meer."),dream(3,"Wieder das Wasser. Niemand war da.")))
        assertEquals(listOf("Treppe","Wasser"),m.map { it.word }.sorted()); assertTrue(m.all { it.dreams.size==2 })
    }
    @Test fun oneDreamIsNoPattern() = assertTrue(motifs(listOf(dream(1,"Das Haus, das Haus und noch ein Haus."))).isEmpty())
    @Test fun smallWordsStayOut() = assertTrue(motifs(listOf(dream(1,"Da war ein Mann."),dream(2,"Der andere Mann ging."))).isEmpty())
    @Test fun tagsCountAsPictures() = assertEquals(listOf("Fliegen"),motifs(listOf(dream(1,"a","Fliegen"),dream(2,"b","fliegen"))).map { it.word })
    @Test fun aDreamKeepsItsKindAndAsksInItsOwnWay() { val d=dream(4,"Ein Zug."); assertTrue(d.dream); for(i in 0..12) assertNotEquals(dreamFollowUp(i,3),dreamFollowUp(i+1,3)) }
}
@RunWith(RobolectricTestRunner::class) @Config(sdk=[35])
class SyncTest {
    private val key=SyncSeal.fresh(); private val seal=SyncSeal(key)
    private fun note(n: Int,body: String,at: Long)=Note(id=java.util.UUID(1,n.toLong()).toString(),day="2026-01-01",body=body,updated=at)
    /** A server that keeps what it is given and nothing else. */
    private class Server { val rows=HashMap<String,SealedRecord>(); fun put(r: List<SealedRecord>) = r.forEach { rows[it.id]=it }; fun all()=rows.values.toList() }
    @Test fun theServerSeesNoWord() { val r=seal.seal(note(1,"Geheimer Satz",5)); assertFalse(r.payload.decodeToString().contains("Geheim")); assertEquals("Geheimer Satz",seal.open(r)!!.body) }
    @Test fun anotherKeyOrAChangedRecordFails() {
        val r=seal.seal(note(1,"x",5)); assertThrows(Exception::class.java) { SyncSeal(SyncSeal.fresh()).open(r) }
        assertThrows(Exception::class.java) { seal.open(SealedRecord(r.id,6,false,r.payload)) }; assertThrows(Exception::class.java) { seal.open(SealedRecord(r.id,5,true,r.payload)) }
    }
    @Test fun theKeyTravelsOnlyWrapped() { val w=SyncSeal.wrap(key,"ein langes Passwort".toCharArray()); assertArrayEquals(key,SyncSeal.unwrap(w,"ein langes Passwort".toCharArray())); assertThrows(Exception::class.java) { SyncSeal.unwrap(w,"ein anderes".toCharArray()) } }
    @Test fun twoDevicesEndUpEqual() {
        val server=Server(); var a=listOf(note(1,"von A",10)); var b=listOf(note(2,"von B",12))
        fun sync(mine: List<Note>,last: Long): List<Note> { val m=merge(mine,emptyMap(),server.all(),last,seal); server.put(m.send); return ((mine.associateBy { it.id }+m.keep.associateBy { it.id })-m.remove).values.toList() }
        a=sync(a,0); b=sync(b,0); a=sync(a,20)
        assertEquals(a.map { it.body }.toSet(),b.map { it.body }.toSet()); assertEquals(2,a.size)
    }
    @Test fun bothVersionsSurviveAConflict() {
        val m=merge(listOf(note(1,"A schreibt",30)),emptyMap(),listOf(seal.seal(note(1,"B schreibt",40))),20,seal)
        assertEquals(setOf("A schreibt","B schreibt"),m.keep.map { it.body }.toSet()); assertEquals(2,m.keep.map { it.id }.toSet().size)
    }
    @Test fun aDeletedEntryStaysDeleted() {
        val n=note(1,"weg",10); val m=merge(emptyList(),mapOf(n.id to 15L),listOf(seal.seal(n)),5,seal); assertTrue(m.keep.isEmpty()); assertTrue(m.send.single().gone)
        assertEquals(setOf(n.id),merge(listOf(n),emptyMap(),m.send,12,seal).remove)
    }
}
class WristTest {
    private val id=java.util.UUID(3,3).toString()
    @Test fun aMoodFromTheWatchBecomesAnEntry() { val n=moodNote("/still/mood/$id","Leicht","2026-01-04",1_767_500_000_000L)!!; assertEquals(id,n.id); assertEquals(Mode.QUICK,n.mode); assertEquals("2026-01-04",n.day); assertTrue(n.completed) }
    @Test fun strangersAreNotStored() { assertNull(moodNote("/other/$id","Leicht","2026-01-04",1_767_500_000_000L)); assertNull(moodNote("/still/mood/x","Leicht","2026-01-04",1_767_500_000_000L)); assertNull(moodNote("/still/mood/$id","<b>","2026-01-04",1_767_500_000_000L)); assertNull(moodNote("/still/mood/$id","Leicht","2026-01-04",0)) }
}
class ModelFetchTest {
    private fun sum(b: ByteArray)=MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }
    private val good=ByteArray(200_000) { (it%251).toByte() }
    private fun dir(): File=Files.createTempDirectory("voice").toFile()
    @Test fun onlyWholePartsStay() = runBlocking {
        val d=dir(); VoiceModel.fetch(d,listOf(VoiceModel.Part("a",good.size.toLong(),sum(good)))) { _,_ -> good.inputStream() }
        assertArrayEquals(good,File(d,"a").readBytes()); assertFalse(File(d,"a.part").exists())
        VoiceModel.fetch(d,listOf(VoiceModel.Part("a",good.size.toLong(),sum(good)))) { _,_ -> error("must not load again") }
    }
    @Test fun aBrokenLineGoesOnWhereItStopped() = runBlocking {
        val d=dir(); val part=listOf(VoiceModel.Part("a",good.size.toLong(),sum(good))); val asked=ArrayList<Long>()
        try { VoiceModel.fetch(d,part) { _,from -> asked+=from; good.copyOf(70_000).inputStream() }; fail() } catch(_: IllegalStateException) { }
        assertFalse(File(d,"a").exists())
        VoiceModel.fetch(d,part) { _,from -> asked+=from; good.copyOfRange(from.toInt(),good.size).inputStream() }
        assertEquals(listOf(0L,70_000L),asked); assertArrayEquals(good,File(d,"a").readBytes())
    }
    @Test fun aForeignFileIsThrownAway() {
        val d=dir(); assertThrows(IllegalStateException::class.java) { runBlocking { VoiceModel.fetch(d,listOf(VoiceModel.Part("a",good.size.toLong(),sum(good)))) { _,_ -> ByteArray(good.size).inputStream() } } }
        assertFalse(File(d,"a").exists()); assertFalse(File(d,"a.part").exists())
    }
}
