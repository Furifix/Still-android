package shop.realitaetcheck.still

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** One file for reading, for keeping and for coming back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
class KeepsakeTest {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    private val sly=Sample.notes[0].copy(id=java.util.UUID(5,5).toString(),title="</script><script>alert(1)</script>",body="Zeile & <b>eins</b>\n\n${ASKED}Und dann?\nJa \"genau\".")
    @Before fun keys() { MemoryKeys.install(); Sample.plant(Personal(called="Mika"),entries=Sample.notes+dreamSample()+sly) }
    private val s by lazy { Stage(rule) }

    @Test fun aPageIsReadableAndComesBackWhole() {
        s.start(); val all=(s.vm.entries.value+s.vm.dreams.value).sortedBy { it.id }
        val page=runBlocking { s.vm.export(null) }; val text=page.decodeToString()
        java.io.File(System.getProperty("still.shots") ?: "build/shots").also { it.mkdirs() }.resolve("export.html").writeBytes(page)
        assertTrue(text.contains("Das Licht auf der Brücke")); assertTrue(text.contains("Die Treppe im Garten")); assertTrue(text.contains("Zeile &amp; &lt;b&gt;eins&lt;/b&gt;")); assertTrue(text.contains("<p class=\"asked\">Und dann?</p>"))
        assertEquals("one script and nothing a text has smuggled in",1,Regex("<script").findAll(text).count()); assertFalse(text.contains("alert(1)</script>"))
        val data=JSONObject(Keepsake.data(page)); val kept=data.getJSONArray("entries")
        assertEquals(all,List(kept.length()) { Note.read(kept.getJSONObject(it)) }.sortedBy { it.id }); assertEquals("Mika",data.getJSONObject("personal").getString("called"))
        assertEquals("nothing is doubled",0,runBlocking { s.vm.restore(page,CharArray(0)) })
        Sample.plant(entries=emptyList())
        assertEquals(all.size,runBlocking { s.vm.restore(page,CharArray(0)) })
    }
    @Test fun aPasswordClosesTheFile() {
        s.start(); val word="ein langes Wort"
        val file=runBlocking { s.vm.export(word.toCharArray()) }
        assertTrue(Backup.sealed(file)); assertFalse(file.decodeToString().contains("Brücke"))
        assertThrows(Exception::class.java) { runBlocking { s.vm.restore(file,"ein anderes Wort".toCharArray()) } }
        Sample.plant(entries=emptyList()); assertTrue(runBlocking { s.vm.restore(file,word.toCharArray()) }>10)
    }
    @Test fun plainDataOfEarlierVersionsIsStillRead() {
        s.start(); val old=JSONObject().put("version",1).put("entries",org.json.JSONArray().put(sly.copy(id=java.util.UUID(6,6).toString()).json())).toString(2).toByteArray()
        assertEquals(1,runBlocking { s.vm.restore(old,CharArray(0)) }); assertThrows(Exception::class.java) { runBlocking { s.vm.restore("Einkaufszettel".toByteArray(),CharArray(0)) } }
    }
}
