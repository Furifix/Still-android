package shop.realitaetcheck.still.wear

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],qualifiers="de-w213dp-h213dp-round-xhdpi")
class WatchTest {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    private fun shot(name: String) {
        val window=rule.activity.window; val view=window.decorView; val image=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
        repeat(2) { var result=-1; android.view.PixelCopy.request(window,image,{ result=it },android.os.Handler(android.os.Looper.getMainLooper())); repeat(20) { if(result<0) { ShadowLooper.idleMainLooper(); Thread.sleep(5) } } }
        File(System.getProperty("still.shots")!!).apply { mkdirs() }.let { File(it,"$name.png").outputStream().use { o -> image.compress(Bitmap.CompressFormat.PNG,100,o) } }
    }
    @Test fun aMoodIsKeptWithOneTap() {
        rule.mainClock.autoAdvance=false
        var got: Mood?=null
        rule.setContent { Watch { mood,done -> got=mood; done(false) } }
        rule.mainClock.advanceTimeBy(600); shot("watch-ask")
        rule.onRoot().performTouchInput { swipeLeft(right*.9f,right*.2f,durationMillis=180) }; rule.mainClock.advanceTimeBy(1200); shot("watch-next")
        rule.onNodeWithText("Leicht").assertExists()
        rule.onRoot().performTouchInput { click() }; rule.mainClock.advanceTimeBy(1600); shot("watch-kept")
        assertEquals(Mood.LIGHT,got); rule.onNodeWithText("Festgehalten").assertExists(); rule.onNodeWithText("Kommt an, sobald dein Handy in der Nähe ist").assertExists()
    }
}
