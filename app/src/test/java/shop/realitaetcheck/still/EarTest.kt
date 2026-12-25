package shop.realitaetcheck.still

import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.sin

/** The way from sound to words, with a played microphone and a played model. */
class EarTest {
    /** Gives [blocks] blocks and then waits, as a microphone in a silent room. */
    private class Tape(private val blocks: Int,private val onEnd: ()->Unit={}) : Mic {
        @Volatile var closed=false; private var n=0
        override fun open() = Unit
        override fun read(into: FloatArray): Int { if(n==blocks) onEnd(); if(n++>=blocks) { Thread.sleep(5); return 0 }; into.fill(n.toFloat()); return into.size }
        override fun close() { closed=true }
    }
    /** Understands one word per block. */
    private class Clerk(private val slow: Long=0) : Ear {
        val heard=ArrayList<Float>()
        override fun begin() { heard.clear() }
        override fun hear(sound: FloatArray) { Thread.sleep(slow); heard+=sound[0] }
        override fun words()=heard.joinToString(" ") { "w${it.toInt()}" }
        override fun finish()=words()+"."
    }
    private fun wait(l: CountDownLatch) = assertTrue("took too long",l.await(5,TimeUnit.SECONDS))

    @Test fun nothingIsLostWhileTheModelLoads() {
        val end=CountDownLatch(1); val played=CountDownLatch(1); var said=""; var fault: Throwable?=null
        val mic=Tape(6) { played.countDown() }
        val h=Hearing({ Thread.sleep(300); Clerk() },mic,{},{},{ text,f -> said=text; fault=f; end.countDown() })
        h.start(); wait(played); h.stop(); wait(end)
        assertEquals("w1 w2 w3 w4 w5 w6.",said); assertNull(fault); assertTrue(mic.closed)
    }
    @Test fun aSlowModelStillHearsEverythingAfterStop() {
        val end=CountDownLatch(1); val played=CountDownLatch(1); var said=""
        val h=Hearing({ Clerk(20) },Tape(12) { played.countDown() },{},{},{ text,_ -> said=text; end.countDown() })
        h.start(); wait(played); h.stop(); wait(end); assertTrue(said.endsWith("w12."))
    }
    @Test fun droppedMeansSilent() {
        val played=CountDownLatch(1); var called=false; val mic=Tape(3) { played.countDown() }
        val h=Hearing({ Clerk() },mic,{},{},{ _,_ -> called=true })
        h.start(); wait(played); h.drop(); Thread.sleep(200); assertFalse(called); assertTrue(mic.closed)
    }
    @Test fun aBusyMicrophoneIsReportedAndEnds() {
        val end=CountDownLatch(1); var fault: Throwable?=null
        val mic=object : Mic { override fun open() = error("microphone busy"); override fun read(into: FloatArray)=0; override fun close() = Unit }
        Hearing({ Clerk() },mic,{},{},{ _,f -> fault=f; end.countDown() }).start(); wait(end); assertTrue(fault is IllegalStateException)
    }
    @Test fun aModelThatCannotLoadClosesTheMicrophone() {
        val end=CountDownLatch(1); var fault: Throwable?=null; val mic=Tape(1000)
        Hearing({ throw UnsatisfiedLinkError("no engine") },mic,{},{},{ _,f -> fault=f; end.countDown() }).start(); wait(end); Thread.sleep(100)
        assertTrue(fault is UnsatisfiedLinkError); assertTrue(mic.closed)
    }
    @Test fun aPauseClosesTheSentence() {
        assertEquals("Ich war müde. Dann kam Post",joined("Ich war müde","Dann kam  Post"))
        assertEquals("Ich war müde und still",joined("Ich war müde "," und still")); assertEquals("Ja. Nein",joined("Ja.","Nein")); assertEquals("Ja",joined("","Ja")); assertEquals("Ja",joined("Ja"," "))
    }
    @Test fun loudnessRunsFromSilenceToAVoice() {
        fun tone(a: Float)=loudness(FloatArray(1600) { a*sin(it*.3f) })
        assertEquals(0f,loudness(FloatArray(1600)),0f); assertEquals(0f,loudness(FloatArray(0)),0f)
        assertTrue(tone(.01f)<tone(.05f)); assertTrue(tone(.05f)<tone(.3f)); assertTrue(tone(.9f)<=1f)
    }
    private fun sound(level: Float)=FloatArray(1600) { level*sin(it*.3f) }
    /** Reads stretches: writes down how many loud blocks it was given. */
    private fun counter(reads: MutableList<Int>)=StretchEar({ s -> val n=(s.size-12_800-8_000)/1600; val loud=(0 until n).count { b -> loudness(s.copyOfRange(12_800+b*1600,12_800+(b+1)*1600))>.3f }; reads+=loud; "L$loud" },clock={ 0L })
    @Test fun wordsAppearWhileSomebodySpeaks() {
        val reads=ArrayList<Int>(); val e=counter(reads); e.begin()
        repeat(40) { e.hear(sound(0f)) }; assertTrue("silence is not read",reads.isEmpty())
        repeat(25) { e.hear(sound(.3f)) }; assertTrue(reads.size>=2); assertTrue(e.words().startsWith("L"))
        repeat(12) { e.hear(sound(0f)) }; assertEquals("a pause settles it once","L25",e.words())
        repeat(10) { e.hear(sound(.3f)) }; assertEquals("L25. L10",e.finish())
    }
    @Test fun aLongStretchLosesNothing() {
        val reads=ArrayList<Int>(); val e=counter(reads); e.begin()
        repeat(470) { i -> e.hear(sound(if(i%37==36) .2f else .3f)) }
        val said=Regex("\\d+").findAll(e.finish()).sumOf { it.value.toInt() }; assertEquals(470,said); assertTrue(reads.max()<=200)
        e.begin(); assertEquals("",e.words())
    }
}
