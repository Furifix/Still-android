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
    private fun part(name: String="a",at: Long=0)=VoiceModel.Part(name,good.size.toLong(),sum(good),at)
    @Test fun onlyWholePartsStay() = runBlocking {
        val d=dir(); val told=ArrayList<Float>(); VoiceModel.fetch(d,listOf(part()),{ _,_ -> good.inputStream() }) { told+=it }
        assertArrayEquals(good,File(d,"a").readBytes()); assertFalse(File(d,"a.part").exists()); assertEquals(1f,told.last(),0f); assertEquals(told.sorted(),told)
        VoiceModel.fetch(d,listOf(part()),{ _,_ -> error("must not load again") })
    }
    @Test fun aBrokenLineGoesOnWhereItStopped() = runBlocking {
        val d=dir(); val asked=ArrayList<Long>()
        try { VoiceModel.fetch(d,listOf(part()),{ _,got -> asked+=got; good.copyOf(70_000).inputStream() }); fail() } catch(_: IllegalStateException) { }
        assertFalse(File(d,"a").exists())
        VoiceModel.fetch(d,listOf(part()),{ _,got -> asked+=got; good.copyOfRange(got.toInt(),good.size).inputStream() })
        assertEquals(listOf(0L,70_000L),asked); assertArrayEquals(good,File(d,"a").readBytes())
    }
    /** Several parts lie in one large file. Nothing of the next one may come along. */
    @Test fun aPieceEndsWhereItEnds() = runBlocking {
        val d=dir(); VoiceModel.fetch(d,listOf(part()),{ _,_ -> (good+good).inputStream() }); assertArrayEquals(good,File(d,"a").readBytes())
    }
    @Test fun aForeignFileIsThrownAway() {
        val d=dir(); assertThrows(IllegalStateException::class.java) { runBlocking { VoiceModel.fetch(d,listOf(part()),{ _,_ -> ByteArray(good.size).inputStream() }) } }
        assertFalse(File(d,"a").exists()); assertFalse(File(d,"a.part").exists())
    }
    @Test fun aPackedArchiveOpens() = runBlocking {
        val d=dir()
        fun head(name: String,size: Int)=ByteArray(512).also { h -> "x/$name".toByteArray().copyInto(h); "%011o".format(size).toByteArray().copyInto(h,124) }
        fun pad(n: Int)=ByteArray((512-n%512)%512)
        val other=ByteArray(700) { 3 }
        val tar=head("README",other.size)+other+pad(other.size)+head("m.onnx",good.size)+good+pad(good.size)+ByteArray(1024)
        fun pack(name: String)=File(d,name).also { f -> org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream(f.outputStream()).use { it.write(tar) } }
        VoiceModel.unpack(pack("a.bz2"),listOf(part("m.onnx"))); assertArrayEquals(good,File(d,"m.onnx").readBytes()); assertFalse(File(d,"README").exists())
        val bad=pack("b.bz2"); try { VoiceModel.unpack(bad,listOf(part("missing"))); fail() } catch(_: IllegalStateException) { }; assertFalse(bad.exists())
    }
    @Test fun everyLanguageHasASmallEar() { assertEquals(languages.keys,VoiceModel.packs.keys); VoiceModel.packs.forEach { (c,p) -> assertTrue(c,p.megabytes in 60..170); p.files.forEach { assertEquals(c,64,it.sum.length) } } }
}
class SkyTest {
    private fun m(n: Int)=List(n) { i -> Motif("Wort$i",(0..(n-i)/2+1).map { "d${(it*3+i)%9}" }.toSet(),i%7) }
    /** Light and name of one never lie on those of another, on a narrow phone as on a tablet. */
    @Test fun nothingOverlaps() { for(n in 1..7) for((w,h) in listOf(300f to 190f,346f to 224f,520f to 224f)) for(label in listOf(60f,96f)) {
        val stars=constellation(m(n),List(n) { label },w,h); assertTrue(stars.size==n || n>4)
        for(i in stars.indices) { val a=stars[i]; assertTrue("$n $w $a",a.x-a.r>=-.5f && a.x+a.r<=w+.5f && a.y-a.r>=-.5f && a.y+a.r+LABEL<=h+4f)
            for(j in i+1 until stars.size) { val b=stars[j]; val dx=kotlin.math.abs(a.x-b.x); val apart=dx>=(maxOf(2*a.r,label)+maxOf(2*b.r,label))/2 || (if(a.y<b.y) b.y-b.r-(a.y+a.r+LABEL) else a.y-a.r-(b.y+b.r+LABEL))>=-1f; assertTrue("n=$n w=$w h=$h label=$label $a $b",apart) } }
    } }
    @Test fun theSameDreamsGiveTheSameSky() = assertEquals(constellation(m(6),List(6) { 70f },340f,224f),constellation(m(6),List(6) { 70f },340f,224f))
    /** The dreams between the lights stay inside, off every light, and where they were last time. */
    @Test fun dreamsStandBetweenTheLights() { val motifs=m(6); val names=List(6) { 70f }; val notes=List(9) { Note(id="d$it",mode=Mode.DREAM) }
        for((w,h) in listOf(300f to 208f,346f to 208f,520f to 252f)) { val stars=constellation(motifs,names,w,h); val found=sparks(notes,motifs,stars,names,w,h)
            assertTrue(found.isNotEmpty()); assertEquals(found,sparks(notes,motifs,stars,names,w,h))
            found.forEach { d -> assertTrue("$w $d",d.x in 0f..w && d.y in 0f..h); stars.forEach { assertTrue("$w $d $it",kotlin.math.hypot(d.x-it.x,d.y-it.y)>=it.r-1f) } } }
    }
    /** No dream lies on a name, and each one that stands in the sky has all its smoke. */
    @Test fun dreamsKeepOffTheNames() { val dreams=Demo.notes(java.time.LocalDate.of(2026,12,25)).filter(Note::dream); val motifs=motifs(dreams)
        for((w,h) in listOf(300f to 252f,350f to 252f,372f to 252f,520f to 252f)) for(label in listOf(44f,62f)) { val names=List(motifs.size) { label }; val stars=constellation(motifs,names,w,h); val found=sparks(dreams,motifs,stars,names,w,h)
            assertTrue(found.isNotEmpty() && found.sumOf { it.of.size }<=WAYS)
            found.forEach { d -> stars.forEachIndexed { i,s -> assertFalse("$w $label $d $s",kotlin.math.abs(d.x-s.x)<names[i]/2+1 && d.y>s.y+s.r+2 && d.y<s.y+s.r+LABEL) } } }
    }
    @Test fun moreDreamsMakeABiggerLight() { val s=constellation(m(6),List(6) { 70f },340f,224f); assertTrue(s.first().r>s.last().r) }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class CaughtTest {
    private fun picture(vararg bands: Int)=IntArray(48*48) { bands[(it/48)*bands.size/48] }
    @Test fun aSunsetBecomesItsOwnLight() {
        val c=catchLight(picture(0xFF1B2A5A.toInt(),0xFFE8742C.toInt(),0xFFFFD98A.toInt()),48)
        assertTrue(isCaught(c.palette)); val v=labsOf(c.palette).v
        // Blue stays in the depth, orange carries, yellow shines.
        assertTrue(v[5]<-.03f); assertTrue(v[7]>.05f && v[8]>.05f); assertTrue(v[14]>.03f)
        assertEquals(3,c.spots.size); c.spots.forEach { assertTrue(it.x in 0f..1f && it.y in 0f..1f) }
    }
    /** However loud or pale the photo, words must stay readable: no caught light is brighter than Still's own. */
    @Test fun noPhotoMakesWordsUnreadable() {
        val most=FloatArray(6) { r -> palettes.indices.maxOf { labsOf(it).v[r*3] } }
        listOf(picture(-1),picture(0xFF000000.toInt()),picture(0xFFFFFF00.toInt(),0xFFFF00FF.toInt(),0xFF00FFFF.toInt()),picture(0xFF808080.toInt())).forEach { p ->
            val v=labsOf(catchLight(p,48).palette).v; for(r in 0..5) assertTrue("$r ${v[r*3]} ${most[r]}",v[r*3]<=most[r]+.03f); assertTrue(v.all { it.isFinite() }) }
    }
    @Test fun aGreyPhotoStaysGrey() { val v=labsOf(catchLight(picture(0xFF333333.toInt(),0xFF888888.toInt(),0xFFDDDDDD.toInt()),48).palette).v; for(r in 0..5) assertTrue(kotlin.math.hypot(v[r*3+1],v[r*3+2])<.02f) }
    @Test fun itSurvivesTheJournalAndABackup() {
        val light=catchLight(picture(0xFF1B2A5A.toInt(),0xFFE8742C.toInt(),0xFFFFD98A.toInt()),48).palette
        val note=Note(palette=light,ownColor=true,mood="Schwer",body="Am Wasser."); val back=Note.read(note.json())
        assertEquals(light,back.palette); assertEquals(light,Personal().colorOf(back)); assertEquals("Eingefangenes Licht",paletteName(back.palette))
    }
    @Test fun olderAndBrokenNumbersStillGiveAPalette() { assertEquals(palettes.lastIndex,paletteFrom(99)); assertEquals(0,paletteFrom(-5)); palettes.indices.forEach { assertEquals(it,paletteFrom(it)) } }
}
