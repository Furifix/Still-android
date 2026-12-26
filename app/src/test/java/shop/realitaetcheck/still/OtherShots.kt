package shop.realitaetcheck.still

import kotlin.math.max
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class TabletShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant() }
    private val s by lazy { Stage(rule) }
    @Test @Config(qualifiers="w1280dp-h800dp-land-mdpi") fun land() {
        s.start().shot("tablet-today"); s.tap("Einträge"); s.shot("tablet-journal"); s.tap("Träume"); s.shot("tablet-dreams"); s.tap("Einstellungen",1200); s.shot("tablet-settings")
    }
    @Test @Config(qualifiers="w1280dp-h800dp-land-mdpi") fun landWrite() { s.start(); s.microphone(); s.tap("Schreiben",1300); s.write(SONG); s.shot("tablet-write"); s.tap("Diktieren",400); s.hear("Und dann habe ich gemerkt, dass ich das Lied noch kenne",9f); s.run(1300); s.shot("tablet-voice") }
    @Test @Config(qualifiers="w800dp-h1280dp-port-mdpi") fun port() {
        s.start().shot("tabletport-today"); s.tap("Einträge"); s.shot("tabletport-journal"); s.tap("Heute"); s.tap("Schreiben",1300); s.write(SONG); s.shot("tabletport-write")
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class EdgeShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant() }
    private val s by lazy { Stage(rule) }
    @Test @Config(qualifiers="w390dp-h844dp-xhdpi") fun first() { Sample.plant(entries=emptyList()); s.start().shot("empty-today"); s.tap("Einträge"); s.shot("empty-journal"); s.tap("Träume"); s.shot("empty-dreams") }
    @Test @Config(qualifiers="w1280dp-h800dp-land-mdpi") fun firstOnATablet() { Sample.plant(entries=emptyList()); s.start().shot("tabletempty-today"); s.tap("Einträge"); s.shot("tabletempty-journal"); s.tap("Träume"); s.shot("tabletempty-dreams"); Assert.assertFalse(s.says("Jetzt schreiben")) }
    @Test @Config(qualifiers="w800dp-h1280dp-port-mdpi") fun firstOnATallTablet() { Sample.plant(entries=emptyList()); s.start().shot("tallempty-today"); s.tap("Einträge"); s.shot("tallempty-journal"); s.tap("Träume"); s.shot("tallempty-dreams") }
    /** Nobody has to choose: the words set the mood, and the circle in the entry changes it. */
    @Test @Config(qualifiers="w390dp-h844dp-xhdpi") fun theWordsSetTheMood() {
        Sample.plant(entries=emptyList()); s.start(); Assert.assertFalse(s.says("Unruhig")); s.tap("Schreiben",1300)
        s.write("Heute war ich entspannt und ganz ruhig, ein friedlicher Abend."); s.run(1500); s.shot("empty-write")
        Assert.assertEquals("Ruhig",s.vm.draft?.mood); Assert.assertTrue(s.vm.draft!!.moodRead)
    }
    @Test @Config(qualifiers="w390dp-h844dp-xhdpi") fun big() {
        s.start(2f).shot("big-today"); s.tap("Einträge"); s.shot("big-journal"); s.tap("Träume"); s.shot("big-dreams"); s.tap("Einstellungen",1200); s.shot("big-settings"); s.tap("Darstellung und Sprache",1200); s.shot("big-look")
    }
    @Test @Config(qualifiers="w390dp-h844dp-xhdpi") fun bigWrite() { s.start(2f); s.microphone(); s.tap("Schreiben",1300); s.write(SONG); s.shot("big-write"); s.tap("Diktieren",400); s.hear("Und dann habe ich gemerkt",9f); s.run(1300); s.shot("big-voice") }
    @Test @Config(qualifiers="w360dp-h640dp-xhdpi") fun small() { s.start().shot("small-today"); s.tap("Einträge"); s.shot("small-journal"); s.tap("Heute"); s.tap("Stimmung"); s.tap("Schreiben",1300); s.shot("small-quick") }
    @Test @Config(qualifiers="w360dp-h640dp-xhdpi") fun narrow() { s.start(1.3f); s.microphone(); s.tap("Schreiben",1300); s.write(SONG); s.shot("narrow-write"); s.tap("Diktieren",400); s.hear("Und dann",7f); s.run(1300); s.shot("narrow-voice"); s.back(); s.back(); s.shot("narrow-today") }
    @Test @Config(qualifiers="w844dp-h390dp-land-xhdpi") fun low() { s.start().shot("low-today"); s.tap("Einträge"); s.shot("low-journal"); s.tap("Heute"); s.tap("Schreiben",1300); s.write(SONG); s.shot("low-write") }
    @Test @Config(qualifiers="w390dp-h844dp-xhdpi",sdk=[31]) fun old() { s.start().shot("old-today"); s.tap("Einträge"); s.shot("old-journal") }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
class MoreShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant() }
    private val s by lazy { Stage(rule) }
    @Test fun aLockedJournalShowsNothingOfItself() {
        s.start { it.option(Preference.lock,true); it.unlocked=false }
        s.shot("phone-locked")
        Assert.assertTrue(s.says("Entsperren")); Assert.assertFalse(s.says("Schreiben")); Assert.assertFalse(s.says("24. Dezember, ruhig"))
        rule.runOnUiThread { s.vm.unlocked=true; androidx.compose.runtime.snapshots.Snapshot.sendApplyNotifications() }; s.run(1200); s.shot("phone-unlocked"); Assert.assertTrue("open again",s.says("Schreiben"))
        s.vm.option(Preference.lock,false); s.run(300)
    }
    @Test fun licences() { s.start(); s.tap("Einstellungen",1200); s.tap("Über Still"); s.shot("phone-licences") }
    @Test @Config(qualifiers="w1280dp-h800dp-land-mdpi") fun tabletPages() {
        s.start(); s.tap("Einstellungen",1200); s.tap("Darstellung und Sprache",900); s.shot("tablet-set-look"); s.tap("Deine Stimmungen",900); s.shot("tablet-set-moods"); film("tabdeep",40,100,180,320) { s.tap("Leicht",0) }; s.shot("tablet-set-mood"); s.tap("Schwer"); s.shot("tablet-set-mood2")
        s.back(); Assert.assertFalse(s.says("Fertig")); Assert.assertTrue(s.says("KI-Nachfragen")); s.shot("tablet-set-back"); s.back(); Assert.assertTrue(s.says("Sprechen"))
    }
    private fun film(name: String,vararg at: Int,act: ()->Unit) { act(); var now=0; at.forEachIndexed { i,t -> s.run((t-now).toLong()); now=t; s.shot("way-$name-$i") } }
    @Test fun aSettingOpensAsAPage() {
        s.start(); s.tap("Einstellungen",1200); s.tap("Deine Stimmungen",900); film("deep",60,140,320) { s.tap("Leicht",0) }; s.run(600); s.shot("phone-set-mood")
        s.back(); Assert.assertFalse(s.says("Fertig")); s.shot("phone-set-moods-back"); s.back()
        s.tap("Deine Fragen",900); s.tap("Eigene Frage schreiben",900); s.write("Was war heute leicht?"); s.back(); Assert.assertTrue(s.says("Verwerfen")); s.shot("phone-set-unsaved")
        s.tap("Verwerfen",900); Assert.assertFalse(s.says("Verwerfen")); Assert.assertTrue(s.says("Eigene Frage schreiben"))
    }
    /** However far the finger goes, the question stays inside its light. */
    @Test @Config(qualifiers="w1280dp-h800dp-land-mdpi") fun theQuestionStaysInside() {
        s.start(); val at=rule.onAllNodes(hasText("Freitag, 25. Dezember")).fetchSemanticsNodes().first().boundsInRoot
        val image={ n: Int -> android.graphics.BitmapFactory.decodeFile("${System.getProperty("still.shots")}/swipe-$n.png") }
        for((i,way) in listOf(-150f,150f).withIndex()) {
            rule.onAllNodes(isRoot()).onFirst().performTouchInput { down(androidx.compose.ui.geometry.Offset(640f,at.bottom+30f)); repeat(20) { moveBy(androidx.compose.ui.geometry.Offset(way/20,0f)) } }
            s.run(100); s.shot("swipe-$i",clean=true)
            // On the black between the destinations and the light nothing may show, at the height of the question.
            val strip=(94..102).flatMap { x -> (at.bottom.toInt()..at.bottom.toInt()+90).map { y -> image(i).getPixel(x,y) } }.maxOf { android.graphics.Color.red(it) }
            Assert.assertTrue("beside the light: $strip",strip<40)
            rule.onAllNodes(isRoot()).onFirst().performTouchInput { cancel() }; s.run(900)
        }
    }
    /** The gesture goes back in small steps, so the pictures show the way and not only its ends. */
    @Test fun wayBack() {
        s.start(); s.tap("Schreiben",1300); s.write(SONG)
        for((i,p) in listOf(.15f,.35f,.6f,.9f).withIndex()) { s.backTo(p); s.shot("move-back-$i"); if(i<3) s.backCancel() }
        Assert.assertTrue(s.vm.draft!=null)
    }
}

/** Every light, with the pixels around each text measured against the colour of the text. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-mdpi")
class LightShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant() }
    private val s by lazy { Stage(rule) }
    private fun lum(c: Int): Double { fun f(v: Int): Double { val x=v/255.0; return if(x<=.03928) x/12.92 else Math.pow((x+.055)/1.055,2.4) }; return .2126*f(c shr 16 and 255)+.7152*f(c shr 8 and 255)+.0722*f(c and 255) }
    private fun measure(range: Iterable<Int>,wait: Long=1500) {
        s.start { it.option(Preference.automatic,false) }
        val ink=lum(0xFFFBF4EE.toInt()); val low=ArrayList<String>()
        for(p in range) {
            s.vm.option(Preference.palette,p); s.run(wait); s.shot("light-$p")
            var image=android.graphics.BitmapFactory.decodeFile("${System.getProperty("still.shots")}/light-$p.png")
            fun place(label: String)=rule.onAllNodes(hasContentDescription(label,substring=true) or hasText(label,substring=true)).fetchSemanticsNodes().first().boundsInRoot
            fun judge(name: String,need: Double,found: List<Double>) {
                val c=(ink+.05)/(found.sorted()[(found.size*.95).toInt()]+.05)
                println("LIGHT $p $name ${"%.2f".format(java.util.Locale.ROOT,c)}")
                if(c<need) low+="$p $name ${"%.2f".format(java.util.Locale.ROOT,c)}"
            }
            /** The question's node is all the free room. Its two lines stand right below the date, and the light only grows downwards. */
            fun question(name: String) { val top=place("Freitag, 25. Dezember").bottom.toInt(); judge(name,4.5,(70..73).flatMap { y -> (20 until 340).map { x -> lum(image.getPixel(x,top+y)) } }) }
            fun check(label: String,need: Double,inside: Boolean) {
                val r=place(label)
                val found=ArrayList<Double>()
                fun row(y: Float) { for(x in r.left.toInt()+(if(inside) 24 else 0) until r.right.toInt()-(if(inside) 24 else 0)) found+=lum(image.getPixel(x.coerceIn(0,image.width-1),y.toInt().coerceIn(0,image.height-1))) }
                // Beside the letters, never through them: above and below a text, or the free band inside a button.
                if(inside) { for(k in 0..4) { row(r.top+r.height*.2f+k); row(r.top+r.height*.76f+k) } } else for(k in 0..3) { row(r.top-k); row(r.bottom+k) }
                judge(label,need,found)
            }
            question("Frage"); check("Andere Frage",4.5,false); check("Vor einem Jahr",4.5,false); check("Schreiben",4.5,true); check("Sprechen",4.5,true)
            s.touch("Freitag, 25. Dezember",1100) { click() }; s.shot("light-$p-month"); image=android.graphics.BitmapFactory.decodeFile("${System.getProperty("still.shots")}/light-$p-month.png")
            question("Frage unter dem Kalender"); s.back()
        }
        Assert.assertTrue("too little contrast: $low",low.isEmpty())
    }
    /** The title of an entry stands on its light. The rows right above and below the letters are measured. */
    @Test fun titles() {
        s.start(); s.tap("24. Dezember, ruhig",1300)
        val ink=lum(0xFFFBF4EE.toInt()); val low=ArrayList<String>()
        for(p in palettes.indices) {
            s.vm.change { it.copy(colors=mapOf("Ruhig" to p)) }; s.run(1100); s.shot("title-$p",clean=true)
            val image=android.graphics.BitmapFactory.decodeFile("${System.getProperty("still.shots")}/title-$p.png")
            val r=rule.onAllNodes(hasText("Das Licht auf der Brücke")).fetchSemanticsNodes().last().boundsInRoot
            val found=(-3..0).flatMap { k -> (0 until 305).flatMap { x -> listOf(lum(image.getPixel(r.left.toInt()+x,r.top.toInt()+k)),lum(image.getPixel(r.left.toInt()+x,r.bottom.toInt()-k))) } }.sorted()
            val c=(ink+.05)/(found[(found.size*.95).toInt()]+.05)
            println("LIGHT $p Titel ${"%.2f".format(java.util.Locale.ROOT,c)}")
            if(c<4.5) low+="$p ${"%.2f".format(java.util.Locale.ROOT,c)}"
        }
        Assert.assertTrue("too little contrast: $low",low.isEmpty())
    }
    /** The light wanders. The brightest ones are measured again and again on their way. */
    @Test fun wanderingLight() = measure(listOf(8,3,1,9,8,3,1,9,8,3),2600)
    @Test fun firstLights() = measure(0..6)
    @Test fun laterLights() = measure(7..12)
}

/** The ways between the pages, picture by picture. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-mdpi")
class WayShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant() }
    private val s by lazy { Stage(rule) }
    private fun film(name: String,vararg at: Int,act: ()->Unit) { act(); var now=0; at.forEachIndexed { i,t -> s.run((t-now).toLong()); now=t; s.shot("way-$name-$i") } }
    @Test fun question() { s.start(); film("question",80,200,340,520,800,1200,1800) { s.tap("Andere Frage",0) } }
    @Test fun calendar() { s.start(); film("calendar",80,200,400,700,1100,1800) { s.touch("Freitag, 25. Dezember",0) { click() } } }
    @Test fun settings() { s.start(); film("settings",30,90,160,240,360,600) { s.touch("Einstellungen",0) { click() } }; film("chapter",30,80,140,220,320) { s.tap("Deine Fragen",0) } }
    @Test fun menu() { s.start(); s.tap("24. Dezember, ruhig",1400); film("menu",30,90,160,240,360,600) { s.touch("Weitere Aktionen",0) { click() } }; film("menuback",40,110,200,320) { s.back(0) } }
    @Test fun tabs() { s.start(); film("tabs",60,120,180,240,320,420) { s.tap("Einträge",0) }; film("tabs2",60,120,180,240,320,420) { s.tap("Träume",0) } }
    @Test fun light() { s.start(); film("light",100,3000,6000,9000,12000) {} }
    /** How many of a hundred points in the picture of the dreams have changed visibly after two seconds. */
    private fun stir(name: String): Int {
        fun picture(k: Int): android.graphics.Bitmap { s.shot("way-$name-$k"); return android.graphics.BitmapFactory.decodeFile("${System.getProperty("still.shots") ?: "build/shots"}/way-$name-$k.png") }
        val a=picture(0); s.run(2000); val b=picture(1); var moved=0; var all=0
        for(y in 400 until 600 step 4) for(x in 24 until 366 step 4) {
            fun sum(i: android.graphics.Bitmap): Int { var n=0; for(v in 0..3) for(u in 0..3) { val c=i.getPixel(x+u,y+v); n+=(c shr 16 and 255)+(c shr 8 and 255)+(c and 255) }; return n/16 }
            val p=sum(a); val q=sum(b); if(max(p,q)>90) { all++; if(kotlin.math.abs(p-q)>24) moved++ }
        }
        return if(all==0) -1 else moved*100/all
    }
    private fun dreaming() { Sample.plant(entries=Sample.notes+dreamSample()); s.start() }
    @Test fun theSmokeWavers() { dreaming(); s.tap("Träume",3200); val sky=stir("sky"); s.tap("Nächte",2600); val nights=stir("nights"); println("smoke $sky $nights"); assertTrue("$sky $nights",sky>=25 && nights>=25) }
    @Test fun theSmokeRestsWhenAsked() { dreaming(); s.vm.option(Preference.still,true); s.tap("Träume",3200); val sky=stir("restsky"); s.tap("Nächte",2600); val nights=stir("restnights"); assertTrue("$sky $nights",sky==0 && nights==0); s.vm.option(Preference.still,false); s.run(200) }
    @Test @Config(qualifiers="w1280dp-h800dp-land-mdpi") fun tablet() {
        s.start(); film("tabsettings",60,160,300,600) { s.touch("Einstellungen",0) { click() } }; film("tabchapter",30,100,180,320) { s.tap("Darstellung und Sprache",0) }
        s.tap("Zurück"); s.tap("Einträge"); film("tabmenu",60,160,300,600) { s.touch("Weitere Aktionen",0) { click() } }
    }
}
