package shop.realitaetcheck.still

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.*
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate
import java.util.UUID

/** The pictures for the stores and the film: the real app, in German and in English, with an invented December. */
internal object StoreSample {
    private fun note(day: String,mood: String,title: String,body: String,question: String="",tags: String="",dream: Boolean=false)=
        Note(UUID.nameUUIDFromBytes("$day$dream".toByteArray()).toString(),day,title,body,if(dream) Mode.DREAM else Mode.GUIDED,mood,tags,palette=if(dream) 2 else 0,question=question,completed=true,updated=1_700_000_000_000L+LocalDate.parse(day).toEpochDay())
    private val english=listOf(
        note("2026-12-24","Ruhig","The light on the bridge","The way home across the bridge. It was already dark, and the water held the lights from the other side quite calmly.\n\nI did not really have time for it. That is exactly why it stayed with me, I think. Ten minutes in which nobody wanted anything from me.\n\nTomorrow I will take the long way again.","When did you breathe out today?","Walk, Evening"),
        note("2026-12-22","Leicht","Lea calls","Almost an hour. In the end we both forgot why she had called."),
        note("2026-12-21","Wach","Monday, still good","Up early, coffee standing, and then the presentation simply worked."),
        note("2026-12-19","Leicht","","Cookies with Jonas. Three trays, one burnt, and flour all the way to the hall."),
        note("2026-12-18","Schwer","Awake too long","Still looking at the ceiling at three. Nothing happened, it was just all there at once."),
        note("2026-12-16","Wach","New running shoes","Six kilometres along the canal, the last two without looking at the watch."),
        note("2026-12-15","Gemischt","","Dad on the phone. He says he is fine and then talks about the doctor for twenty minutes."),
        note("2026-12-13","Leicht","Everyone at one table","The tree is crooked and stays that way."),
        note("2026-12-12","Ruhig","","Read all afternoon until the light was gone."),
        note("2026-12-10","Unruhig","Thursday","Too many windows open, on the screen and in my head."),
        note("2026-12-09","Leicht","","Snow on the balcony, for four minutes."),
        note("2026-12-08","Wach","The idea with the shelf","Drew it at night. Ask at the shop tomorrow."),
        note("2026-12-06","Ruhig","Chocolate in the boot","Just like before."),
        note("2026-12-05","Schwer","","Not much worked today."),
        note("2026-12-04","Gemischt","The office party","Good talks, bad karaoke, the last train."),
        note("2026-12-02","Leicht","","The baker knows my name now."),
        note("2026-12-01","Ruhig","The first candle","Candle on, phone off."),
        note("2025-12-25","Ruhig","The first snow, and nobody wanted to go in","We stood in the yard for half an hour.")
    )
    private val nights=listOf(
        note("2026-12-24","Ruhig","The stairs in the garden","In the middle of the garden, stairs led down, and at the very bottom there was water, clear as glass. Grandma sat on the last step and waved.\n\nI was not afraid.",dream=true),
        note("2026-12-20","Unruhig","The wrong train","The train left before I had my luggage. There was water everywhere outside the window.",dream=true),
        note("2026-12-15","Leicht","","Flew over the old house, very low, one hand on the roof.",dream=true),
        note("2026-12-11","Wach","The stage","I was supposed to sing and did not know a single word. The old house was full, and Grandma clapped anyway.",dream=true),
        note("2026-12-03","Ruhig","","A library with endless stairs. The books were warm.",dream=true),
        note("2026-11-27","Schwer","No more trains","No train left the station any more, and the garden behind the tracks was full of snow.",dream=true),
        note("2026-11-19","Leicht","","In the garden with Grandma, the water in the bucket was blue.",dream=true)
    )
    fun entries(language: String)=if(language=="en") english+nights else Sample.notes+dreamSample()
    fun writing(language: String)=if(language=="en") "Walked home the long way today. The market was almost empty, and the man with the oranges gave me two. I ate them on the steps by the river." else "Heute den langen Weg nach Hause genommen. Der Markt war fast leer, und der Mann mit den Orangen hat mir zwei geschenkt. Ich habe sie auf der Treppe am Fluss gegessen."
}

abstract class StoreRound(private val language: String) {
    @get:Rule val rule=createAndroidComposeRule<ComponentActivity>()
    private val s by lazy { Stage(rule) }
    @Before fun plant() { MemoryKeys.install(); Tongue.use(androidx.test.core.app.ApplicationProvider.getApplicationContext(),language); Sample.plant(entries=StoreSample.entries(language)) }
    private fun picture(name: String)=s.shot("store-$language-$name")
    @Test fun day() { s.start(language=language); picture("heute"); s.tap(tr("Einträge"),2200); picture("kalender"); s.tap(tr("Träume"),2800); picture("traeume") }
    @Test fun writing() { s.start(language=language); s.tap(tr("Schreiben"),1500); s.write(StoreSample.writing(language)); s.run(2500); picture("schreiben") }
    @Test fun speaking() { s.start(language=language); s.microphone(); s.tap(tr("Sprechen"),1400); s.hear(StoreSample.writing(language),8f); s.run(900); s.hear(null,5f); s.run(500); picture("sprechen") }
    @Test fun reading() { s.start(language=language); s.vm.entries.value.first { it.day=="2026-12-24" && !it.dream }.let { n -> s.tap(tr("Einträge"),1800); s.tap(n.title,2200) }; picture("lesen") }
    @Test fun bright() { s.start(bright=true,language=language); picture("hell-heute"); s.tap(tr("Träume"),2800); picture("hell-traeume") }
    @Test @Config(qualifiers="w1280dp-h800dp-land-hdpi") fun tablet() { s.start(language=language); picture("tablet-heute"); s.tap(tr("Einträge"),2400); picture("tablet-kalender"); s.tap(tr("Träume"),2800); picture("tablet-traeume") }
    @Test @Config(qualifiers="w1280dp-h800dp-land-hdpi") fun tabletWriting() { s.start(language=language); s.tap(tr("Schreiben"),1500); s.write(StoreSample.writing(language)); s.run(2500); picture("tablet-schreiben") }
}
@RunWith(RobolectricTestRunner::class) @Config(sdk=[35],qualifiers="w411dp-h890dp-420dpi") class StoreShotsGerman: StoreRound("de")
@RunWith(RobolectricTestRunner::class) @Config(sdk=[35],qualifiers="w411dp-h890dp-420dpi") class StoreShotsEnglish: StoreRound("en")
