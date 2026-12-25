package shop.realitaetcheck.still

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

internal const val SONG="Oma hat beim Abwaschen gesungen. Ganz leise, als wäre sonst niemand in der Küche."

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
class PhoneShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant() }
    private val s by lazy { Stage(rule) }

    @Test fun todayAndCalendar() {
        s.start().shot("phone-today")
        // The finger on the week, half way down
        val week=rule.onAllNodes(hasContentDescription("22. Dezember",substring=true)).onFirst()
        week.performTouchInput { down(center); for(i in 1..8) { moveBy(androidx.compose.ui.geometry.Offset(0f,34f)); advanceEventTime(16) } }
        s.run(48); s.shot("phone-calendar-pull")
        week.performTouchInput { up() }; s.run(900)
        s.shot("phone-calendar")
        s.backTo(.7f); s.shot("phone-calendar-back"); s.backCancel()
        assertTrue(s.says("Voriger Monat"))
        s.back(); assertFalse(s.says("Voriger Monat"))
    }
    @Test fun write() {
        s.start(); s.tap("Schreiben",0)
        for((i,ms) in listOf(48L,64L,96L,160L).withIndex()) { s.run(ms); s.shot("move-write-$i") }
        s.run(900); s.shot("phone-write-empty")
        s.write("$SONG\n\nIch habe das Geschirrtuch einfach weiter in der Hand gehalten und nichts gesagt. Sonst hätte sie aufgehört.")
        s.shot("phone-write")
        assertEquals("Leicht",s.vm.draft?.mood)
        s.tap("Klingt leicht"); s.shot("phone-mood"); s.back()
        s.tap("Eintragsdetails"); s.shot("phone-details"); s.back()
        s.backTo(.6f); s.shot("phone-write-back"); s.backCancel()
        assertEquals("write",s.vm.page)
        s.tap("Für heute fertig",1200); s.shot("phone-saved")
        assertEquals("today",s.vm.page)
    }
    @Test fun quick() { s.start(); s.tap("Stimmung"); s.shot("phone-quick-home"); s.tap("Schreiben",1200); s.tap("Ruhig"); s.shot("phone-quick") }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
class ArchiveShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant() }
    private val s by lazy { Stage(rule) }

    @Test fun journal() {
        s.start(); s.tap("Einträge"); s.shot("phone-journal")
        s.scrollEnd(); s.shot("phone-journal-end")
        s.tap("Einträge durchsuchen"); s.write("Spaziergang"); s.shot("phone-search")
    }
    @Test fun read() {
        s.start(); s.tap("24. Dezember, ruhig",0)
        for((i,ms) in listOf(32L,64L,96L,160L).withIndex()) { s.run(ms); s.shot("move-read-$i") }
        s.run(900); s.shot("phone-read"); s.scrollEnd(); s.shot("phone-read-end")
        s.backTo(.6f); s.shot("phone-read-back"); s.backCancel()
        s.tap("Weitere Aktionen"); s.shot("phone-actions"); s.tap("Eintrag löschen"); s.shot("phone-delete")
    }
    @Test fun review() { s.start(); s.tap("Einträge"); s.shot("phone-journal-review"); s.scrollEnd(); s.touch("Dein Dezember") { click() }; s.shot("phone-review"); assertTrue(s.says("Rückblick")) }
    @Test fun months() { s.start(); s.tap("Einträge"); s.tap("Dezember"); s.shot("phone-months"); assertTrue(s.says("Januar")) }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
class VoiceShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant() }
    private val s by lazy { Stage(rule) }
    @Test fun speak() {
        s.start(); s.microphone(); s.tap("Schreiben",1200); s.write(SONG); s.shot("move-voice-0")
        s.tap("Diktieren",0)
        s.hear("Und dann")
        for((i,ms) in listOf(64L,96L,128L,200L).withIndex()) { s.run(ms); s.hear(null,9f); s.shot("move-voice-${i+1}") }
        var text="Und dann"
        for(word in "habe ich gemerkt, dass ich das Lied noch kenne. Jede Zeile. Ich habe nicht mitgesungen, aber fast".split(" ")) { text+=" $word"; s.hear(text,if(word.length>4) 11f else 5f); s.run(96) }
        s.shot("phone-voice")
        s.hear(text,-2f); s.run(1200); s.hear(text,-2f); s.shot("phone-voice-quiet")
        s.backTo(.6f); s.shot("phone-voice-back"); s.backCancel()
        s.back(); s.shot("phone-voice-done")
        assertTrue(s.vm.draft!!.body.endsWith("aber fast"))
    }
    @Test fun first() { s.start(); s.microphone(); s.tap("Sprechen",1400); s.shot("phone-voice-first"); s.hear("Heute war es ganz still im Haus",8f); s.run(900); s.shot("phone-voice-start") }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
class SettingsShots {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    @Before fun keys() { MemoryKeys.install(); Sample.plant(Personal(themes=setOf("Familie","Dankbarkeit"),own=listOf("Was hat Oma heute erzählt?"),names=mapOf("Schwer" to "Grau"))) }
    private val s by lazy { Stage(rule) }
    private fun page(title: String,name: String,then: ()->Unit={}) { s.start(); s.tap("Einstellungen",1200); s.tap(title,1200); s.shot(name); then() }
    @Test fun index() { s.start(); s.tap("Einstellungen",1200); s.shot("phone-settings"); s.tap("Deine Fragen",1200); s.shot("phone-set-questions"); s.backTo(.6f); s.shot("phone-settings-back"); s.back(); s.tap("Deine Stimmungen",1200); s.shot("phone-set-moods"); s.tap("Leicht"); s.shot("phone-set-mood") }
    @Test fun moment() = page("Benachrichtigungen","phone-set-moment")
    @Test fun appearance() = page("Darstellung und Sprache","phone-set-look") { s.scrollEnd(); s.shot("phone-set-look-end"); assertFalse(s.says("Höherer Kontrast")); s.tap("Mehr anpassen"); s.scrollEnd(); s.shot("phone-set-look-more"); assertTrue(s.says("Höherer Kontrast")) }
    @Test fun earlier() = page("Früher an diesem Tag","phone-set-earlier")
    @Test fun privacy() = page("Privatsphäre und Daten","phone-set-privacy") { s.scrollEnd(); s.shot("phone-set-privacy-end"); s.tap("Meine Daten exportieren"); s.shot("phone-set-export"); s.tap("Mit Passwort schützen"); s.shot("phone-set-export-secret") }
    @Test fun companion() = page("KI-Nachfragen","phone-set-companion") { s.tap("KI verwenden"); s.shot("phone-set-companion-on"); s.tap("Anbieter"); s.shot("phone-set-companion-way"); s.tap("Google Gemini"); s.shot("phone-set-companion-key"); assertFalse(s.says("Modell")); s.scrollEnd(); s.tap("Mehr einstellen"); s.scrollEnd(); s.shot("phone-set-companion-more"); assertTrue(s.says("Modell")) }
}
