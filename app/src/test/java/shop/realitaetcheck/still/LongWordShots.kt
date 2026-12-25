package shop.realitaetcheck.still

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** The long ways through the app in languages with long words. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[35],qualifiers="w360dp-h780dp-xhdpi")
class LongWordShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant(entries=Sample.notes+dreamSample()) }
    @After fun back() { Tongue.use(ApplicationProvider.getApplicationContext(),"de") }
    private val s by lazy { Stage(rule) }
    private fun way(code: String) {
        s.start(language=code); s.tap(tr("Einstellungen"),1200)
        listOf("Benachrichtigungen" to "moment","Darstellung und Sprache" to "look","Privatsphäre und Daten" to "privacy","KI-Nachfragen" to "companion","Dein Name" to "name","Still Pro" to "pro").forEach { (name,file) -> s.tap(tr(name),1200); s.shot("long-$code-$file"); s.back() }
    }
    @Test fun polish() = way("pl")
    @Test fun turkish() = way("tr")
    @Test fun french() = way("fr")
    @Test fun welcome() { Sample.plant(entries=emptyList()); s.start(language="pl",welcomed=false).shot("long-pl-welcome-0"); s.tap(tr("Los geht’s")); s.shot("long-pl-welcome-1") }
    @Test fun write() { s.start(language="pt"); s.tap(tr("Schreiben"),1400); s.write("Um dia calmo, fui caminhar perto do rio e pensei bastante."); s.shot("long-pt-write") }
}
