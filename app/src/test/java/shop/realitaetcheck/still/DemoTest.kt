package shop.realitaetcheck.still

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.time.LocalDate

/** The demo fills every page and leaves the real journal exactly as it was. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],qualifiers="w390dp-h844dp-xhdpi")
class DemoTest {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    private val app get()=ApplicationProvider.getApplicationContext<android.app.Application>()
    private val draft=Note(day="2026-12-25",body="Halb fertig, und echt.")
    @Before fun keys() { MemoryKeys.install(); Sample.plant(draft=draft) }
    private val s by lazy { Stage(rule) }
    private fun until(what: String,ok: ()->Boolean) { val end=System.currentTimeMillis()+15_000; while(!ok() && System.currentTimeMillis()<end) { ShadowLooper.idleMainLooper(); Thread.sleep(10) }; assertTrue(what,ok()) }
    private fun turn(vm: JournalModel,on: Boolean) { until("free") { !vm.busy && vm.storageReady }; vm.demo(on); until("demo $on") { vm.demo==on && !vm.busy } }
    /** Everything sealed on the device, byte for byte. */
    private fun kept()=runBlocking { app.journal.entries().all() }.associate { it.id to it.payload.toList() } to app.getSharedPreferences("still_sealed",0).all.toMap()

    @Test fun theRealJournalStaysUntouched() {
        s.start(); val vm=s.vm; val before=kept(); assertEquals(draft.id,vm.draft?.id)
        try {
            turn(vm,true); until("full") { vm.entries.value.size>100 }
            assertNull(vm.draft); assertTrue(vm.entries.value.none { n -> Sample.notes.any { it.id==n.id } })
            val first=vm.entries.value.first()
            vm.updateEntry(first.copy(title="Geändert")); until("changed") { vm.entries.value.any { it.title=="Geändert" } }
            vm.delete(first); until("deleted") { vm.entries.value.none { it.id==first.id } }
            vm.start(Mode.FREE,0,""); vm.edit { it.copy(body="Nur zum Spielen") }; vm.save(true); until("written") { vm.entries.value.any { it.body=="Nur zum Spielen" } }
            vm.change { it.copy(called="Niemand") }; vm.forgetRetrospective(vm.retrospectives.keys.first()); until("free") { !vm.busy }; repeat(20) { ShadowLooper.idleMainLooper(); Thread.sleep(10) }
            assertTrue(runCatching { runBlocking { vm.export(null) } }.isFailure); assertTrue(runCatching { runBlocking { vm.restore(ByteArray(0),CharArray(0)) } }.isFailure)
            assertEquals(before,kept())
            // Another start of the app comes back into the demo, and out of it into the real journal.
            val again=JournalModel(app); until("again") { again.demo && again.entries.value.size>100 }; assertNull(again.draft)
            turn(again,false); until("real again") { again.entries.value.size==Sample.notes.size }
            turn(vm,false); until("real") { vm.entries.value.map(Note::id).toSet()==Sample.notes.map(Note::id).toSet() }
            assertEquals(draft.id,vm.draft?.id); assertEquals(draft.body,vm.draft?.body); assertEquals("",vm.personal.called); assertTrue(vm.retrospectives.isEmpty()); assertEquals(before,kept())
        } finally { turn(vm,false) }
    }
    @Test fun everyDayGivesAFullJournal() {
        for(day in listOf("2026-12-26","2027-01-01","2028-02-29","2027-03-31").map(LocalDate::parse)) {
            val all=Demo.notes(day); val dreams=all.filter(Note::dream)
            assertEquals(all.size,all.map(Note::id).toSet().size); assertTrue(all.all { it.day<day.toString() && it.completed && it.body.isNotBlank() })
            assertEquals(LIGHTS,motifs(dreams).size); assertTrue(all.map(Note::mood).toSet()==moods.toSet()); assertTrue(all.any { it.day==day.minusYears(1).toString() })
            assertEquals(all,Demo.notes(day))
        }
        println("motifs "+motifs(Demo.notes(Sample.now.toLocalDate()).filter(Note::dream)).joinToString { "${it.word} ${it.dreams.size}" })
    }
    @Test fun pages() {
        s.start(); try {
            s.tap("Einstellungen",1500); s.scrollEnd(); s.shot("demo-off")
            turn(s.vm,true); s.run(1200); s.shot("demo-on"); s.back(); s.shot("demo-today")
            s.touch("Freitag, 25. Dezember",1600) { click() }; s.shot("demo-calendar"); s.back()
            s.tap("Einträge",1200); s.shot("demo-journal"); s.tap("Träume",3400); s.shot("demo-dreams"); s.tap("Nächte",2600); s.shot("demo-nights")
        } finally { turn(s.vm,false) }
    }
    @Test fun reading() {
        s.start(); try {
            turn(s.vm,true); s.run(1200); s.tap("Einträge",1200); s.tap("24. Dezember, ruhig",1200); s.shot("demo-read"); s.back()
            s.scrollEnd(); s.touch("Dein Dezember") { click() }; s.run(600); s.shot("demo-review"); assertTrue(s.says("Rückblick"))
        } finally { turn(s.vm,false) }
    }
    @Test @Config(qualifiers="w1280dp-h800dp-land-mdpi") fun tablet() {
        s.start(); try { turn(s.vm,true); s.run(1200); s.shot("demo-tablet-today"); s.tap("Einträge",1200); s.shot("demo-tablet-journal"); s.tap("Träume",3400); s.shot("demo-tablet-dreams") } finally { turn(s.vm,false) }
    }
}
