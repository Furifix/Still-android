package shop.realitaetcheck.still

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*

/** Whatever a gesture opens, the same gesture the other way round closes. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
class GestureTest {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant() }
    private val s by lazy { Stage(rule) }
    private fun drag(from: Offset,by: Offset,let: Boolean=true) {
        rule.onAllNodes(isRoot()).onFirst().performTouchInput { down(Offset(from.x*density,from.y*density)); repeat(20) { moveBy(Offset(by.x*density/20,by.y*density/20),16) }; if(let) up() }
        s.run(if(let) 1400 else 60)
    }
    @Test fun settingsGoBackToTheRight() {
        s.start(); s.tap("Einstellungen",1200); s.tap("Darstellung und Sprache",1200)
        assertTrue(s.says("Zurück zu den Einstellungen"))
        drag(Offset(120f,190f),Offset(-150f,0f)); assertTrue("the other way does nothing",s.says("Zurück zu den Einstellungen"))
        drag(Offset(120f,190f),Offset(40f,0f)); assertTrue("too short stays",s.says("Zurück zu den Einstellungen"))
        s.tap("Sprache",1200); assertTrue(s.says("Zurück zu Darstellung und Sprache")); drag(Offset(80f,190f),Offset(130f,0f)); assertFalse(s.says("Zurück zu Darstellung und Sprache"))
        drag(Offset(80f,190f),Offset(130f,0f),false); s.shot("gesture-settings"); rule.onAllNodes(isRoot()).onFirst().performTouchInput { up() }; s.run(1400)
        assertEquals("settings",s.vm.page)
        assertFalse("the page is gone",s.says("Zurück zu den Einstellungen"))
        drag(Offset(80f,190f),Offset(130f,0f)); assertEquals("today",s.vm.page)
    }
    @Test fun writingOpensDownAndClosesUp() {
        s.start(); drag(Offset(195f,520f),Offset(0f,200f)); assertEquals("write",s.vm.page)
        drag(Offset(195f,620f),Offset(0f,-60f)); assertEquals("write",s.vm.page)
        drag(Offset(195f,620f),Offset(0f,-260f)); assertEquals("today",s.vm.page)
    }
}
