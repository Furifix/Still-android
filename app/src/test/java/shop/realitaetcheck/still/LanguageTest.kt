package shop.realitaetcheck.still

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import java.io.File

/** Every text of the app exists in every language, with the same gaps to fill. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class LanguageTest {
    private val context get()=ApplicationProvider.getApplicationContext<android.content.Context>()
    private val others=languages.keys-"de"
    @After fun back() { Tongue.use(context,"de") }

    @Test fun complete() {
        val source=File("src/main/java/shop/realitaetcheck/still").walk().filter { it.extension=="kt" && it.name!="Language.kt" }.joinToString("\n") { it.readText() }
        val said=Regex("\\btr\\(\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(source).map { it.groupValues[1].replace("\\\"","\"").replace("\\n","\n") }.toSet()+
            themes.keys+themes.values.flatten()+palettes.map { it.name }+bodyNames+moods+reasons+SignIn.entries.map { it.label }
        assertTrue(said.size>600)
        others.forEach { code ->
            val words=Tongue.read(context,code)
            assertEquals("$code misses",emptySet<String>(),said-words.keys)
            words.filterKeys { !it.startsWith("@") }.forEach { (de,own) ->
                assertTrue("$code: $de",own.isNotBlank()); assertEquals("$code: $de",de.split("%s").size,own.split("%s").size)
                assertEquals("$code: $de",de.first()==' ',own.first()==' '); assertEquals("$code: $de",de.last()==' ',own.last()==' ')
            }
        }
    }
    @Test fun moodIsReadInEveryLanguage() {
        mapOf("en" to listOf("We laughed so much, it was fun" to "Leicht","So much stress and I was worried" to "Unruhig","I was not sad" to null,"The funeral" to null,"A strange orange" to null),
            "es" to listOf("Un paseo tranquilo" to "Ruhig","Un día calmado" to "Ruhig","Tengo miedo y mucho estrés" to "Unruhig"),"fr" to listOf("Une promenade tranquille" to "Ruhig","Trop de stress et de colère" to "Unruhig"),
            "it" to listOf("Una passeggiata tranquilla" to "Ruhig","Una persona al bar" to null,"Ho paura, che stress" to "Unruhig"),"pt" to listOf("Um passeio tranquilo" to "Ruhig","Um dia calmo" to "Ruhig","Muito estresse e medo" to "Unruhig"),
            "nl" to listOf("Een rustige wandeling" to "Ruhig","Veel stress en zorgen" to "Unruhig"),"pl" to listOf("Spokojny spacer" to "Ruhig","Stres i strach" to "Unruhig"),
            "tr" to listOf("Sakin bir yürüyüş" to "Ruhig","Huzursuz bir gece" to "Unruhig","Çok stres ve korku" to "Unruhig")).forEach { (code,lines) ->
            Tongue.use(context,code)
            lines.forEach { (text,mood) -> assertEquals("$code: $text",mood,readMood(text)) }
        }
    }
    @Test fun fillersGoInEveryLanguage() {
        Tongue.use(context,"en"); assertEquals("I went home early.",Tidy.clean("I um went home uh early."))
        Tongue.use(context,"fr"); assertEquals("Je suis rentré tôt.",Tidy.clean("Je euh suis rentré tôt."))
        Tongue.use(context,"pl"); assertEquals("Idę do domu.",Tidy.clean("Idę yyy do domu."))
    }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[35],qualifiers="w360dp-h780dp-xhdpi")
class LanguageShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant(entries=Sample.notes+dreamSample()) }
    @After fun back() { Tongue.use(ApplicationProvider.getApplicationContext(),"de") }
    private val s by lazy { Stage(rule) }
    private fun round(code: String) {
        s.start(language=code).shot("lang-$code-today")
        s.tap(tr("Einträge")); s.shot("lang-$code-journal"); s.tap(tr("Träume")); s.shot("lang-$code-dreams")
        s.tap(tr("Einstellungen"),1200); s.shot("lang-$code-settings")
    }
    @Test fun en() = round("en")
    @Test fun es() = round("es")
    @Test fun fr() = round("fr")
    @Test fun it() = round("it")
    @Test fun pt() = round("pt")
    @Test fun nl() = round("nl")
    @Test fun pl() = round("pl")
    @Test fun turkish() = round("tr")
}
