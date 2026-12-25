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
        Sample.plant(entries=Sample.notes+dreamSample()); s.start(); s.tap("Träume"); s.shot("new-dreams")
        s.tap("Garten 3"); s.shot("new-dreams-star"); assertFalse(s.says("Der falsche Zug")); s.back(); assertTrue(s.says("Der falsche Zug")); s.tap("Die Treppe im Garten",1400); s.shot("new-dream-read"); s.scrollEnd(); s.shot("new-dream-read-end"); assertTrue(s.says("Traum deuten lassen"))
        assertTrue(s.vm.entries.value.none { it.dream }); s.back(); assertEquals("dreams",s.vm.page)
    }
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
        s.tap("Weiter"); s.touch("Abends") { click() }; s.shot("new-welcome-3"); s.tap("Weiter"); s.tap("Leicht"); s.shot("new-welcome-4"); s.back(); assertTrue(s.says("Schritt 4 von 6")); s.tap("Weiter"); s.tap("Weiter"); s.shot("new-welcome-5"); s.tap("Still öffnen",2600); s.shot("new-welcome-done")
        assertEquals("Mika",s.vm.personal.called); assertEquals(setOf("Familie","Mut"),s.vm.personal.themes); assertTrue(s.vm.personal.speaks); assertTrue(s.vm.options.value.welcomed); assertTrue(s.says("Schreiben"))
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
        try { s.start(); s.microphone(); s.tap("Sprechen",1500); s.shot("new-voice-offer"); assertTrue(s.says("Sprachpaket laden, 682 MB")); assertTrue(s.says("Erst mal die Spracheingabe vom Handy nutzen")) }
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
