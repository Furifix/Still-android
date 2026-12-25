package shop.realitaetcheck.still

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.*
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import org.junit.*
import org.junit.Assume.assumeTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.io.File
import java.time.LocalDateTime

/** Records the running app picture by picture, upright at 1080 by 1920. Each picture is 32 ms after the last. */
internal class Reel(private val s: Stage,private val dir: File) {
    private var count=0
    private val taps=StringBuilder()
    init { dir.deleteRecursively(); dir.mkdirs() }
    private fun frame() {
        s.rule.mainClock.advanceTimeBy(32); ShadowLooper.idleMainLooper()
        val window=s.rule.activity.window; val view=window.decorView
        val image=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888); var result=-1
        android.view.PixelCopy.request(window,image,{ result=it },android.os.Handler(android.os.Looper.getMainLooper()))
        repeat(200) { if(result<0) { ShadowLooper.idleMainLooper(); Thread.sleep(2) } }
        check(result==android.view.PixelCopy.SUCCESS) { "no picture: $result" }
        File(dir,"%05d.jpg".format(count++)).outputStream().use { image.compress(Bitmap.CompressFormat.JPEG,96,it) }; image.recycle()
    }
    fun hold(ms: Int) = repeat(ms/32) { frame() }
    /** Notes where the finger was, so that a film can show it, and touches 160 ms later. */
    fun tap(label: String,ms: Int) {
        val node=s.rule.onAllNodes(hasContentDescription(label) or hasText(label)).filter(hasClickAction()).onFirst()
        val at=node.fetchSemanticsNode().boundsInRoot.center
        taps.append("$count ${at.x.toInt()} ${at.y.toInt()}\n"); File(dir,"taps.txt").writeText(taps.toString())
        hold(160); node.performSemanticsAction(SemanticsActions.OnClick); hold(ms)
    }
    fun type(text: String,ms: Int=0) {
        val field=s.rule.onNode(hasSetTextAction()); var i=0
        while(i<text.length) { i=minOf(text.length,i+1); field.performSemanticsAction(SemanticsActions.SetText) { it(AnnotatedString(text.take(i))) }; frame(); if(text[i-1] in ".,") hold(130) }
        hold(ms)
    }
    fun mark(name: String) { File(dir,"marks.txt").appendText("$count $name\n") }
}

/** Only runs when somebody wants a film: STILL_FILM names the folder, with photos in "in". */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w400dp-h711dp-port-432dpi")
abstract class Films {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    protected val home=System.getenv("STILL_FILM")?.let(::File)
    internal val s by lazy { Stage(rule) }
    internal fun reel(name: String)=Reel(s,File(home,name))
    @Before fun ready() { assumeTrue(home!=null); MemoryKeys.install(); Sample.plant(entries=Sample.notes+dreamSample()) }
    @After fun empty() { givenPhoto=null }
    protected fun light(id: String,day: Int,text: String) {
        s.start(now=LocalDateTime.of(2026,12,day,18,20)); s.tap("Schreiben",1400); s.write(text); s.touch("Stimmung wählen",900) { click() }
        val r=reel("light$id"); givenPhoto=BitmapFactory.decodeFile(File(home,"in/$id.jpg").path)
        s.tap("Licht einfangen",0); r.mark("photo"); r.hold(3100); r.tap("Dieses Licht nehmen",0); r.mark("taken"); r.hold(1900)
    }
    protected fun question(name: String,question: String,answer: String) {
        s.start(); s.vm.start(Mode.GUIDED,0,question); s.run(1600)
        val r=reel(name); r.hold(2300); r.mark("write"); r.type(answer,1900); r.mark("done"); r.tap("Für heute fertig",2300)
    }
}
// Four classes, so that four cores can draw at once: a picture with moving light takes about two seconds each.
class FilmsA: Films() {
    @Test fun rain()=light("171",25,"Stau, Regen, und im Radio lief unser Lied.")
    @Test fun leaves()=light("167",20,"Umweg durch den Park. Die Blätter knistern noch.")
    @Test fun dream() {
        s.start(now=LocalDateTime.of(2026,12,25,7,2)); s.tap("Träume",0); val r=reel("dream"); r.hold(3600); r.mark("star")
        r.tap(tr("%s, in %s Träumen","Garten",3),1900); r.mark("nights"); s.back(0); r.hold(500); r.tap("Nächte",2600)
    }
}
class FilmsB: Films() {
    @Test fun blossom()=light("82",17,"Vor der Bibliothek blüht schon etwas.")
    @Test fun evening()=light("195",23,"Zu lange geblieben. Zum Glück.")
    /** Four kinds of days, as Still would light them, under a thumb. */
    @Test @Config(qualifiers="w400dp-h711dp-port-216dpi") fun thumb() {
        Theme.held=true; rule.mainClock.autoAdvance=false; File(home,"thumb").deleteRecursively()
        rule.setContent { CompositionLocalProvider(LocalLook provides Look()) {
            var t by remember { mutableFloatStateOf(0f) }
            LaunchedEffect(Unit) { var first=0L; while(true) withFrameNanos { n -> if(first==0L) first=n; t=(n-first)/1e9f } }
            // Light, heavy, calm, awake: each opens from the thumb over the one before.
            Box(Modifier.fillMaxSize().background(Color.Black)) { listOf("Leicht" to 2.1f,"Schwer" to 4.3f,"Ruhig" to 6.1f,"Wach" to 7.9f).forEach { (mood,from) ->
                if(t>=from) LightPatch(labsOf(Personal().colorOf(mood) ?: 0),.36f+from*.05f,Modifier.fillMaxSize().drawWithContent {
                    val p=((t-from)/1.15f).coerceIn(0f,1f); val e=1f-(1f-p)*(1f-p)*(1f-p)
                    val at=Offset(size.width*.5f,size.height*.7f)
                    clipPath(Path().apply { addOval(Rect(at,e*size.height*.95f)) }) { this@drawWithContent.drawContent() }
                },0.dp,crop=false,center=false,level=1.1f) { t*.9f }
            } }
        } }
        reel("thumb").hold(10_600)
    }
}
class FilmsC: Films() {
    @Test fun talk()=question("q1","Welches Gespräch klingt noch nach?","Fast eine Stunde mit Lea telefoniert. Am Ende haben wir beide nur noch gelacht.")
    @Test fun breath()=question("q2","Wann hast du heute kurz aufgeatmet?","Am Fenster, als es endlich ruhig war. Nur der Tee und ich.")
}
class FilmsD: Films() {
    @Test fun kept()=question("q3","Was hast du heute für dich behalten?","Dass ich müde bin. Alle dachten, es läuft.")
    @Test fun mine()=question("q4","Welcher Teil des Tages gehörte nur dir?","Die Runde am Kanal vor der Arbeit. Kalte Luft, und ich war sofort wach.")
}
class FilmsE: Films() {
    @Test fun month() {
        s.start(); val r=reel("month"); r.hold(400); r.tap("Einträge",1500); r.mark("list"); r.tap("Dezember",900); r.tap("Dezember als Bild teilen",0); r.mark("card"); r.hold(2600)
    }
    /** A whole year, a column for each month, as one picture. Which day belongs to which place is written next to it. */
    @Test fun year() {
        Theme.held=true; rule.mainClock.autoAdvance=false; File(home,"year").deleteRecursively()
        val r=kotlin.random.Random(11); val days=(1..12).map { java.time.YearMonth.of(2027,it).lengthOfMonth() }; val list=moods; var last=list[0]
        val year=days.map { n -> List(n) { if(r.nextInt(12)==0) null else { if(r.nextInt(3)>0) last=list[listOf(0,1,2,1,0,3,4,5,2,1)[r.nextInt(10)]]; last } } }
        rule.setContent { CompositionLocalProvider(LocalLook provides Look()) { Box(Modifier.fillMaxSize().background(Color.Black)) {
            year.forEachIndexed { m,month -> month.forEachIndexed { d,mood -> if(mood!=null)
                LightPatch(labsOf(Personal().colorOf(mood) ?: 0),(m*31+d)*.37f,Modifier.offset((34+m*27.8f).dp,(170+d*13.6f).dp).size(24.4.dp,10.8.dp),3.5.dp,center=false,level=1.1f) { 0f } } }
        } } }
        reel("year").hold(64)
        File(home,"year/days.txt").writeText(year.joinToString("\n") { m -> m.joinToString("") { if(it==null) "." else list.indexOf(it).toString() } })
    }
}
