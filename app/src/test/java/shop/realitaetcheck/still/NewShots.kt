package shop.realitaetcheck.still

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Invented nights. */
internal fun dreamSample(): List<Note> {
    fun d(n: Int,day: String,mood: String,title: String,body: String,reading: String="")=Note(java.util.UUID(9,n.toLong()).toString(),day,title,body,Mode.DREAM,mood,palette=2,question="Wo warst du?",reflection=reading,completed=true,updated=1_700_000_000_000L+n)
    return listOf(
        d(7,"2026-12-24","Ruhig","Die Treppe im Garten","Eine Treppe führte mitten im Garten nach unten, und ganz unten stand Wasser, klar wie Glas. Oma saß auf der letzten Stufe und winkte.\n\nIch hatte keine Angst. Ich wollte nur wissen, wie tief es ist."),
        d(6,"2026-12-20","Unruhig","Der falsche Zug","Der Zug fuhr los, bevor ich mein Gepäck hatte. Vor dem Fenster war überall Wasser."),
        d(5,"2026-12-15","Leicht","","Über dem alten Haus geflogen, ganz niedrig, die Hand am Dach."),
        d(4,"2026-12-11","Wach","Bühne","Ich sollte singen und kannte kein einziges Wort. Das alte Haus war voll, und Oma hat trotzdem geklatscht."),
        d(3,"2026-12-03","Ruhig","","Eine Bibliothek mit einer endlosen Treppe. Die Bücher waren warm."),
        d(2,"2026-11-27","Schwer","Kein Zug mehr","Am Bahnhof fuhr kein Zug mehr, und der Garten hinter den Gleisen war verschneit."),
        d(1,"2026-11-19","Leicht","","Mit Oma im Garten, das Wasser im Eimer war blau."))
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
class NewShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant(entries=Sample.notes+dreamSample()) }
    private val s by lazy { Stage(rule) }
    @Test fun dreams() {
        Sample.plant(entries=Sample.notes+dreamSample()); s.start(); s.tap("Träume",2600); s.shot("new-dreams")
        s.tap(tr("%s, in %s Träumen","Garten",3)); s.shot("new-dreams-star"); assertFalse(s.says("Der falsche Zug")); s.back(); assertTrue(s.says("Der falsche Zug"))
        s.tap("Nächte",2200); s.shot("new-dreams-nights"); s.tap("Nacht auf Sonntag, 20. Dezember, unruhig"); s.shot("new-dreams-night"); assertTrue(s.says("Der falsche Zug")); assertFalse(s.says("Die Treppe im Garten")); s.tap("Alle zeigen"); assertTrue(s.says("Die Treppe im Garten"))
        s.tap("Die Treppe im Garten",1400); s.shot("new-dream-read"); s.scrollEnd(); s.shot("new-dream-read-end"); assertTrue(s.says("Traum deuten lassen"))
        assertTrue(s.vm.entries.value.none { it.dream }); s.back(); assertEquals("dreams",s.vm.page)
    }
    @Test fun dreamsBright() { Sample.plant(entries=Sample.notes+dreamSample()); s.start(bright=true); s.tap("Träume",2600); s.shot("new-dreams-bright"); s.tap("Nächte",2200); s.shot("new-dreams-bright-nights") }
    @Test @Config(qualifiers="w1280dp-h800dp-land-mdpi") fun dreamsTablet() { Sample.plant(entries=Sample.notes+dreamSample()); s.start(); s.tap("Träume",2600); s.shot("tab-dreams-sky"); s.tap("Nächte",2200); s.shot("tab-dreams-nights") }
    /** Mornings open with the dream, until it is written down. */
    @Test fun morningsBeginWithTheDream() {
        Sample.plant(); s.start(now=java.time.LocalDateTime.of(2026,12,25,7,20)); assertEquals("dreams",s.vm.page); s.shot("new-morning")
        assertEquals("today",s.vm.doorway(java.time.LocalDateTime.of(2026,12,25,18,0)))
    }
    @Test fun aWrittenDreamOpensTheDay() { Sample.plant(entries=Sample.notes+dreamSample()[0].copy(day="2026-12-25")); s.start(now=java.time.LocalDateTime.of(2026,12,25,7,20)); assertEquals("today",s.vm.page) }
    @Test fun aReadingIsAnOffer() {
        Sample.plant(entries=listOf(dreamSample()[0].copy(reflection="Vielleicht steht die Treppe für etwas, dem du dich langsam näherst. Das klare Wasser könnte heißen, dass du dabei wenig fürchtest. Was liegt gerade eine Stufe tiefer, als du sonst gehst?"))); s.start(); s.tap("Träume"); s.tap("Die Treppe im Garten",1400); s.scrollEnd(); s.shot("new-dream-meaning")
    }
    @Test fun aDreamIsWritten() {
        Sample.plant(); s.start(); s.tap("Träume"); s.shot("new-dreams-first"); s.tap("Traum aufschreiben",1400); s.shot("new-dream-empty"); s.write("Ein Zug voller Pflanzen, und ich war der Schaffner."); s.shot("new-dream-write"); s.tap("Traum festhalten",1400); s.shot("new-dreams-one")
        assertEquals("dreams",s.vm.page); assertEquals("2026-12-25",s.vm.dreams.value.single().day)
    }
    @Test fun freeAsksForPro() {
        Sample.plant(entries=dreamSample()); s.start { it.option(Preference.paywall,true) }; s.tap("Träume"); s.tap("Die Treppe im Garten",1400); s.tap("Traum deuten lassen"); s.shot("new-pro-sheet"); assertTrue(s.says("Still Pro"))
    }
    @Test fun aPastDayCanBeWritten() {
        s.start(); s.touch("23. Dezember",1500) { click() }; s.shot("new-past"); assertEquals("2026-12-23",s.vm.draft?.day); assertEquals(PAST_QUESTION,s.vm.draft?.question)
        s.write("Nachgetragen."); s.tap("Tag festhalten",1400); assertTrue(s.vm.entries.value.any { it.day=="2026-12-23" })
    }
    @Test fun aDayHeldShowsWhatCanBeDone() { s.start(); s.touch("22. Dezember",900) { longClick() }; s.shot("new-hold"); assertTrue(s.says("Eintrag löschen")) }
    @Test fun aPauseBringsAQuestion() {
        s.start(); s.tap("Schreiben",1400); s.write(SONG); assertFalse(s.says("Magst du noch weitergehen?")); s.run(PAUSE+1500); s.shot("new-nudge"); assertTrue(s.says("Magst du noch weitergehen?"))
        s.tap("Antworten"); assertTrue(s.vm.draft!!.body.contains("\n$ASKED")); s.shot("new-nudge-taken")
    }
    @Test fun theQuestionKeepsItsSize() { s.start(); s.tap("Schreiben",1500); s.shot("new-write-size") }
    @Test fun followUp() { s.start(); s.tap("Schreiben",1400); s.write(SONG); s.tap("Frag mich etwas dazu"); s.shot("new-followup"); assertTrue(s.vm.draft!!.body.startsWith(SONG)) }
    @Test fun welcome() {
        Sample.plant(entries=emptyList()); s.start(welcomed=false); s.shot("new-welcome-0"); s.write("Mika"); s.tap("Los geht’s"); s.shot("new-welcome-1"); s.tap("Familie"); s.tap("Mut"); s.shot("new-welcome-1b"); s.tap("Weiter"); s.touch("Ich spreche") { click() }; s.shot("new-welcome-2")
        s.tap("Weiter"); s.tap("Leicht"); s.shot("new-welcome-3"); s.back(); assertTrue(s.says("Schritt 3 von 4")); s.tap("Weiter"); assertTrue(s.says("Dunkel")); assertFalse(s.says("Wie das Handy")); s.tap("Weiter",1800); s.shot("new-welcome-tour"); assertTrue(s.vm.touring); assertFalse(s.says("Überspringen")); s.tap("Weiter",1600); s.tap("Überspringen",2600); s.shot("new-welcome-done")
        assertTrue(s.vm.options.value.toured); assertNull(s.vm.draft); assertEquals("Mika",s.vm.personal.called); assertEquals(setOf("Familie","Mut"),s.vm.personal.themes); assertTrue(s.vm.personal.speaks); assertTrue(s.vm.options.value.welcomed); assertTrue(s.says("Schreiben"))
    }
    /** Entries from an older version skip the questions, never the explanation. */
    @Test fun tourWithEntries() {
        s.start(welcomed=false); assertTrue(s.says("Wisch zur nächsten Frage.")); assertFalse(s.says("Schön, dass du da bist.")); s.shot("new-tour-entries")
        s.tap("Überspringen",2600); assertTrue(s.vm.options.value.toured); assertTrue(s.says("Schreiben"))
    }
    /** From the first page to the first sentence, and only then the question about reminders. */
    @Test fun firstEntry() {
        Sample.plant(entries=emptyList()); s.start(welcomed=false); s.tap("Los geht’s"); s.tap("Von allem etwas"); s.tap("Weiter"); s.tap("Leicht"); repeat(6) { s.tap("Weiter",1600) }; s.shot("new-first-last"); s.tap("Ersten Satz schreiben",2600); s.shot("new-first-words")
        assertFalse(s.vm.touring); assertEquals("Leicht",s.vm.draft!!.mood); s.write("Zum ersten Mal hier."); s.tap("Für heute fertig",3200); s.shot("new-first-kept")
        // The entry is written on real threads, which may take longer than the clock of the test.
        repeat(20) { if(!s.says("Wann hast du einen Moment nur für dich?")) { Thread.sleep(50); s.run(300) } }
        assertTrue(s.says("Wann hast du einen Moment nur für dich?")); s.touch("Abends") { click() }; assertFalse(s.says("Wann hast du einen Moment nur für dich?")); assertEquals("Leicht",s.vm.entries.value.single().mood)
    }
    private fun page(title: String,name: String) { s.start(); s.tap("Einstellungen",1200); s.tap(title,1200); s.shot(name) }
    @Test fun voicePage() { page("Spracheingabe","new-set-voice") }
    @Test fun theNameCanChange() {
        Sample.plant(Personal(called="Mika")); page("Dein Name","new-set-name"); s.write("Jo"); s.shot("new-set-name-typed"); s.tap("Fertig",1200); assertEquals("Jo",s.vm.personal.called); assertTrue(s.says("Darstellung und Sprache")); s.shot("new-settings-name")
    }
    /** A strong phone is offered Still's own ear, and the other way is a button that looks like one. */
    @Test fun theOfferToHear() {
        org.robolectric.shadows.ShadowBuild.setSupported64BitAbis(arrayOf("arm64-v8a"))
        val m=ApplicationProvider.getApplicationContext<android.content.Context>().getSystemService(android.app.ActivityManager::class.java)
        org.robolectric.Shadows.shadowOf(m).setMemoryInfo(android.app.ActivityManager.MemoryInfo().apply { totalMem=8_000_000_000L })
        try { s.start(); s.microphone(); s.tap("Sprechen",1500); s.shot("new-voice-offer"); assertTrue(s.says("Sprachpaket laden, 71 MB")); assertTrue(s.says("Spracheingabe vom Handy")) }
        finally { org.robolectric.shadows.ShadowBuild.setSupported64BitAbis(arrayOf()) }
    }
    @Test fun pro() { page("Still Pro","new-set-pro"); s.tap("Bezahlschranke"); s.shot("new-set-pro-on"); assertTrue(s.vm.options.value.paywall); assertFalse(s.vm.options.value.pro) }
    @Test fun light() {
        s.start(bright=true).shot("bright-today"); s.tap("Einträge"); s.shot("bright-journal"); s.tap("24. Dezember, ruhig",1400); s.shot("bright-read"); s.back(); s.tap("Träume"); s.shot("bright-dreams"); s.tap("Heute"); s.tap("Schreiben",1400); s.write(SONG); s.shot("bright-write"); s.back(); s.tap("Einstellungen",1200); s.shot("bright-settings")
    }
}
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35])
class ShapeShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant(entries=Sample.notes+dreamSample()) }
    private val s by lazy { Stage(rule) }
    private fun round(name: String,bright: Boolean=false) {
        s.start(bright=bright).shot("$name-today"); s.tap("Einträge"); s.shot("$name-journal"); s.tap("Träume"); s.shot("$name-dreams"); s.tap("Heute"); s.tap("Schreiben",1400); s.write(SONG); s.shot("$name-write"); s.back(); s.tap("Einstellungen",1200); s.shot("$name-settings")
    }
    @Test @Config(qualifiers="w840dp-h720dp-land-mdpi") fun foldOpen() = round("fold")
    @Test @Config(qualifiers="w673dp-h841dp-port-mdpi") fun foldUpright() = round("foldport")
    @Test @Config(qualifiers="w360dp-h880dp-xhdpi") fun foldClosed() = round("foldcover")
    @Test @Config(qualifiers="w412dp-h412dp-port-xhdpi") fun square() = round("square")
    @Test @Config(qualifiers="w1280dp-h800dp-land-mdpi") fun tabletBright() = round("tabbright",true)
    @Test @Config(qualifiers="w1280dp-h800dp-land-mdpi") fun tabletWelcome() { Sample.plant(entries=emptyList()); s.start(welcomed=false).shot("tab-welcome-0"); s.tap("Los geht’s"); s.shot("tab-welcome-1") }
}

/** The guide after the welcome, tried out page by page. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
class TourShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant() }
    private val s by lazy { Stage(rule) }
    @Test fun tour() {
        Sample.plant(); s.start(); s.tap("Einstellungen",1200); s.scrollEnd(); s.tap("So geht Still",1600); s.shot("new-tour-0")
        s.touch("Wisch zur nächsten",0) { }; s.tap("Weiter",3400); s.shot("new-tour-1"); s.run(2200); s.shot("new-tour-1b"); s.tap("Weiter",1200); s.shot("new-tour-2"); s.tap("Monat zeigen",1500); s.shot("new-tour-2b")
        s.tap("Weiter",1500); s.shot("new-tour-3"); s.run(4200); s.shot("new-tour-3b"); s.tap("Weiter",4000); s.shot("new-tour-4"); s.tap("Wasser, in 4 Träumen",900); s.shot("new-tour-4b"); s.tap("Weiter",900); s.shot("new-tour-5"); s.run(2600); s.shot("new-tour-5b"); s.tap("Still öffnen",1500); assertFalse(s.vm.touring); s.shot("new-tour-end")
    }
    @Test fun tourMoves() {
        Sample.plant(); s.start(); s.vm.touring=true; s.run(1500); listOf(200L,250,250,250,250,300).forEachIndexed { i,t -> s.run(t); s.shot("way-tour-swipe-$i") }
        s.tap("Weiter",0); listOf(80L,120,160,900,700,700,700,500,250,250).forEachIndexed { i,t -> s.run(t); s.shot("way-tour-speak-$i") }
    }
    @Test @Config(qualifiers="w1280dp-h800dp-land-mdpi") fun tourTablet() { Sample.plant(); s.start(); s.vm.touring=true; s.run(1500); s.shot("tab-tour-0"); s.tap("Weiter",1500); s.tap("Weiter",1500); s.tap("Monat zeigen",1500); s.shot("tab-tour-2"); s.tap("Weiter",2500); s.shot("tab-tour-3") }
    @Test fun tourLarge() { Sample.plant(); s.start(2f); s.vm.touring=true; s.run(1500); for(i in 0..5) { s.shot("big-tour-$i"); s.tap(if(i<5) "Weiter" else "Still öffnen",2600) } }
    @Test @Config(qualifiers="w360dp-h640dp-xhdpi") fun tourSmallBright() { Sample.plant(); s.start(bright=true); s.vm.touring=true; s.run(1500); for(i in 0..5) { s.shot("small-tour-$i"); if(i==2) { s.tap("Monat zeigen",1500); s.shot("small-tour-2b") }; s.tap(if(i<5) "Weiter" else "Still öffnen",2600) } }
}

/** The setup under a finger, with the light flowing as on a phone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
class GuideMoves {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>(object : androidx.compose.ui.platform.InfiniteAnimationPolicy { override suspend fun <R> onInfiniteOperation(block: suspend ()->R): R=block() })
    @Before fun keys() { MemoryKeys.install(); Sample.plant() }
    private val s by lazy { Stage(rule) }
    private fun picture(name: String): android.graphics.Bitmap { s.shot(name); return android.graphics.BitmapFactory.decodeFile("${System.getProperty("still.shots") ?: "build/shots"}/$name.png") }
    /** How much of a strip below the stage has changed. */
    private fun apart(a: android.graphics.Bitmap,b: android.graphics.Bitmap): Double { var d=0.0; var n=0; for(y in 1220..1420 step 8) for(x in 20..760 step 8) { val p=a.getPixel(x,y); val q=b.getPixel(x,y); d+=Math.abs((p and 255)-(q and 255))+Math.abs((p shr 8 and 255)-(q shr 8 and 255))+Math.abs((p shr 16 and 255)-(q shr 16 and 255)); n++ }; return d/n }
    @Test fun lightFlows() {
        Sample.plant(entries=emptyList()); s.start(welcomed=false); val a=picture("guide-flow-0"); s.run(6000); val b=picture("guide-flow-1"); println("flow ${apart(a,b)}"); assertTrue(apart(a,b)>1.5)
    }
    @Test fun sunFollows() {
        s.start(); s.vm.touring=true; s.run(1500); repeat(3) { s.tap("Weiter",900) }
        val sky="Morgens öffnet Still deine Träume"
        // Straight up first, as somebody follows the arc. The page must not take that for scrolling.
        s.touch(sky,120) { down(androidx.compose.ui.geometry.Offset(width*.25f,height*.5f)) }
        s.touch(sky,200) { moveTo(androidx.compose.ui.geometry.Offset(width*.25f,height*.25f)) }; s.shot("guide-sun-0")
        listOf(.4f,.55f,.7f).forEach { x -> s.touch(sky,60) { moveTo(androidx.compose.ui.geometry.Offset(width*x,height*.2f)) } }; s.run(300); s.shot("guide-sun-1")
        s.touch(sky,100) { up() }; val a=s.run(300).let { picture("guide-sun-2") }; s.run(3000); val b=picture("guide-sun-3")
        // The clock below the arc stays as it was left.
        var same=0; var all=0; for(y in 860..930 step 3) for(x in 300..480 step 3) { all++; if(Math.abs((a.getPixel(x,y) and 255)-(b.getPixel(x,y) and 255))<40) same++ }; assertTrue("$same of $all",same>all*.97)
        s.touch(sky,900) { click(androidx.compose.ui.geometry.Offset(width*.25f,height*.9f)) }; s.shot("guide-sun-4")
    }
}

/** The page of the dreams: how its picture comes together, and how its head makes room for the nights. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
class DreamHeadShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant(entries=Sample.notes+dreamSample()) }
    private val s by lazy { Stage(rule) }
    private fun size(label: String)=rule.onNode(hasContentDescription(label)).fetchSemanticsNode().let { n -> n.boundsInRoot.let { androidx.compose.ui.geometry.Rect(it.left/n.layoutInfo.density.density,it.top/n.layoutInfo.density.density,it.right/n.layoutInfo.density.density,it.bottom/n.layoutInfo.density.density) } }
    @Test fun comesTogether() { s.start(); s.tap("Träume",0); listOf(150L,350,400,400,400,400,500,600,900).forEachIndexed { i,t -> s.run(t); s.shot("way-sky-$i") } }
    private fun drag(by: Float) { rule.onAllNodes(isRoot()).onFirst().performTouchInput { down(androidx.compose.ui.geometry.Offset(width*.5f,height*.82f)); repeat(12) { moveBy(androidx.compose.ui.geometry.Offset(0f,by*density/12),16) }; repeat(6) { advanceEventTime(40); move() } }; s.run(48) }
    private fun lift() { rule.onAllNodes(isRoot()).onFirst().performTouchInput { up() }; s.run(700) }
    private fun fold(name: String) {
        s.tap("Träume",3900); s.shot("$name-open"); val open=size("Traum aufschreiben"); assertTrue(s.says("Andere Frage"))
        drag(-70f); s.shot("$name-1"); lift(); assertTrue("$open",size("Traum aufschreiben").top>=open.top-1f)
        drag(-150f); s.shot("$name-2"); lift(); drag(-420f); lift(); s.shot("$name-closed")
        for(l in listOf("Traum aufschreiben","Traum erzählen","Einstellungen")) { val r=size(l); assertTrue("$l $r",r.width>=47.5f && r.height>=47.5f) }
        assertFalse(s.says("Andere Frage")); assertTrue(size("Traum aufschreiben").top<open.top-60f)
        s.scrollEnd(); s.shot("$name-end")
        repeat(5) { rule.onAllNodes(isRoot()).onFirst().performTouchInput { swipeDown(top+height*.35f,bottom-height*.15f,120) }; s.run(600) }
        assertEquals(open,size("Traum aufschreiben")); assertTrue(s.says("Andere Frage"))
    }
    /** Seen again and again while the finger moves: the page never stands still, and older weeks come from below. */
    @Test fun weeksTurn() { s.start(); s.tap("Einträge",1200); drag(-420f); lift(); s.shot("way-week-a"); drag(-160f); listOf(16L,48,64,300).forEachIndexed { i,t -> s.run(t); s.shot("way-week-$i") }; lift() }
    /** On a dense screen soft light and smoke are painted with fewer pixels. Nothing may look different for it. */
    @Test @Config(qualifiers="w360dp-h780dp-xxhdpi") fun dense() { s.start(); s.shot("dense-today"); s.tap("Träume",1200); s.run(4200); s.shot("dense-dreams"); s.tap("Nächte",2600); s.shot("dense-nights"); drag(-420f); lift(); s.shot("dense-under") }
    @Test @Config(qualifiers="w360dp-h780dp-xxhdpi") fun denseBright() { s.start(bright=true); s.shot("denseday-today"); s.tap("Träume",1200); s.run(4200); s.shot("denseday-dreams") }
    @Test fun folds() { s.start(); fold("fold"); s.scrollEnd(); s.tap("Traum aufschreiben",1400); assertNotNull(s.vm.draft); assertEquals(Mode.DREAM,s.vm.draft!!.mode) }
    @Test @Config(qualifiers="w360dp-h720dp-xhdpi") fun foldsSmallBright() { s.start(1.3f,bright=true); fold("foldsmall") }
    @Test @Config(qualifiers="w800dp-h1280dp-port-mdpi") fun foldsTall() { Sample.plant(entries=Sample.notes+(0..3).flatMap { k -> dreamSample().map { it.copy(id=java.util.UUID(20L+k,java.util.UUID.fromString(it.id).leastSignificantBits).toString(),day=java.time.LocalDate.parse(it.day).minusDays(k*40L).toString()) } }); s.start(); fold("foldtall") }
    @Test @Config(qualifiers="w360dp-h640dp-xhdpi") fun small() { s.start(); s.shot("room-today"); s.tap("Einträge",1200); s.shot("room-journal"); s.tap("Träume",3900); s.shot("room-dreams"); s.scrollEnd(); s.shot("room-dreams-end") }
}

/** A photo gives its colours to a day, and a month becomes a picture. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
class CaughtShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant() }
    @After fun empty() { givenPhoto=null }
    private val s by lazy { Stage(rule) }
    private fun evening()=android.graphics.Bitmap.createBitmap(600,800,android.graphics.Bitmap.Config.ARGB_8888).also { b ->
        val c=android.graphics.Canvas(b); val p=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        p.shader=android.graphics.LinearGradient(0f,0f,0f,520f,intArrayOf(0xFF24335F.toInt(),0xFF8A4E6C.toInt(),0xFFE9803F.toInt(),0xFFFFD28A.toInt()),null,android.graphics.Shader.TileMode.CLAMP); c.drawRect(0f,0f,600f,520f,p)
        p.shader=android.graphics.LinearGradient(0f,520f,0f,800f,0xFF7A4A4A.toInt(),0xFF0E1530.toInt(),android.graphics.Shader.TileMode.CLAMP); c.drawRect(0f,520f,600f,800f,p)
        p.shader=null; p.color=0xFFFFF0C4.toInt(); c.drawCircle(380f,430f,46f,p)
    }
    private fun catching(name: String,font: Float=1f,bright: Boolean=false) {
        s.start(font,bright); s.tap("Schreiben",1400); s.write("Am Wasser gesessen, bis der Tag weg war."); s.shot("$name-page"); s.touch("Stimmung wählen",1200) { click() }; s.shot("$name-moods")
        givenPhoto=null; s.tap("Licht einfangen",1200); s.shot("$name-ask"); s.back(); s.run(900)
        givenPhoto=evening(); if(!s.says("Licht einfangen")) s.touch("Stimmung wählen",1200) { click() }; s.tap("Licht einfangen",700); s.shot("$name-0"); listOf(500L,600,600,900).forEachIndexed { i,t -> s.run(t); s.shot("$name-${i+1}") }
        s.tap("Dieses Licht nehmen",1600); s.shot("$name-taken"); assertTrue(isCaught(s.vm.draft!!.palette)); assertTrue(s.vm.draft!!.ownColor)
    }
    @Test fun caught() = catching("new-catch")
    @Test fun caughtBright() = catching("new-catch-bright",bright=true)
    @Test fun caughtLarge() = catching("new-catch-big",2f)
    @Test fun month() { s.start(); s.tap("Einträge"); s.tap("Dezember",1200); s.shot("new-months"); s.tap("Dezember als Bild teilen",1500); s.shot("new-share") }
}
