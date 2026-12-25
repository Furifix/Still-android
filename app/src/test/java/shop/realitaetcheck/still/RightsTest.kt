package shop.realitaetcheck.still

import androidx.test.core.app.ApplicationProvider
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** What is promised to the reader about their texts holds in the code. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class RightsTest {
    private val context get()=ApplicationProvider.getApplicationContext<android.content.Context>()
    @After fun back() { Tongue.use(context,"de") }

    @Test fun theQuestionCountsWhatIsSent() {
        val notes=listOf(Note(id="a",day="2026-12-01",body="Kurz."),Note(id="b",day="2026-12-02",body="x".repeat(9000)))
        val sent=material(notes)
        assertTrue(sent.startsWith("2026-12-01\nKurz.")); assertEquals(5500,sent.count { it=='x' })
        assertEquals(24000,material(List(9) { notes[1].copy(id="$it") }).length)
    }
    @Test fun aReportKeepsTheAnswerBack() {
        val ai=Provider.GEMINI.fresh().copy(key="geheim")
        assertFalse("Privates" in reportText(ai,"Falsch",null)); assertTrue("Privates" in reportText(ai,"Falsch","Privates"))
        assertFalse("geheim" in reportText(ai,"Falsch","Privates"))
    }
    @Test fun thePolicyIsInTheApp() {
        listOf("de","en","fr").forEach { code -> Tongue.use(context,code)
            val text=policy(context); assertTrue(code,text.length>3000)
            assertTrue(code,if(code=="de") "Datenschutzerklärung" in text else "Privacy" in text)
        }
    }
    @Test fun boldTextLosesItsStars() { assertEquals("Vor jedem Senden fragt Still.",bold("**Vor jedem Senden** fragt Still.").text) }
}

/** The pages about data and money, as they look. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
class RightsShots {
    @get:Rule val rule=androidx.compose.ui.test.junit4.createAndroidComposeRule<androidx.activity.ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant(entries=Sample.notes+dreamSample().map { if(it.day=="2026-12-24") it.copy(reflection="Vielleicht geht es um Neugier: Du willst wissen, wie tief es ist, und hast keine Angst.") else it }) }
    private val s by lazy { Stage(rule) }
    private fun page(name: String) { s.start(); s.tap(tr("Einstellungen")); s.tap(name) }
    @Test fun privacy() { page("Privatsphäre und Daten"); s.scrollEnd(); s.shot("rights-privacy"); s.tap("Datenschutzerklärung",1200); s.shot("rights-policy"); assertTrue(s.says("Datenschutzerklärung")); s.back(); s.tap("Alles löschen",1200); s.shot("rights-erase"); assertEquals(27,s.vm.entries.value.size+s.vm.dreams.value.size) }
    @Test fun about() { page("Über Still"); s.scrollEnd(); s.shot("rights-about"); assertTrue(s.says("Quellcode")); assertTrue(s.says("Kostenlose Hilfe in deinem Land")) }
    @Test fun report() { s.start(); s.tap("Träume",1800); s.tap("Die Treppe im Garten",1600); s.scrollEnd(); s.shot("rights-reading"); s.tap("KI-Antwort melden",1200); s.shot("rights-report"); assertTrue(s.says("Verletzend oder gefährlich")) }
}
