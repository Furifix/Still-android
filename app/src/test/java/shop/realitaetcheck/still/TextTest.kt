package shop.realitaetcheck.still

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Plain numbers: every word ten wide, every gap two. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk=[35],application=android.app.Application::class)
class TextTest {
    private fun words(n: Int,breaks: Set<Int> = emptySet())=Prepared(Array(n) { "wort" },FloatArray(n) { 10f },FloatArray(n) { 2f },BooleanArray(n) { it in breaks },.8f,.2f)
    private fun set(n: Int,width: Float,breaks: Set<Int> = emptySet())=flow(words(n,breaks),1f,20f,width)

    @Test fun linesBreakWhereTheWidthEnds() {
        val l=set(7,34f)
        assertArrayEquals(intArrayOf(0,0,0,1,1,1,2),l.line)
        assertArrayEquals(floatArrayOf(0f,12f,24f,0f,12f,24f,0f),l.x,.001f)
        assertEquals(3,l.count); assertEquals(60f,l.height,.001f)
    }
    @Test fun aParagraphStartsANewLine() = assertArrayEquals(intArrayOf(0,0,1,1),set(4,100f,setOf(1)).line)
    @Test fun aWordWiderThanTheLineStillGetsOne() = assertEquals(3,set(3,5f).count)
    @Test fun anEmptyTextIsNoLine() = assertEquals(0,set(0,100f).count)
    @Test fun theQuestionFitsAndLeavesNoWordAlone() {
        for(n in 1..14) for(width in listOf(200f,330f,900f)) {
            val pose=headline(words(n),width,400f,6f,1f,{ it*12f })
            assertTrue("$n/$width",pose.height<=400.5f)
            for(i in 0 until n) assertTrue("$n/$width",pose.lines.x[i]+10f*pose.size<=width+1f)
            val last=(0 until n).count { pose.lines.line[it]==pose.lines.count-1 }
            val most=(0 until pose.lines.count).maxOf { r -> (0 until n).count { pose.lines.line[it]==r } }
            if(n>=4 && pose.lines.count==2) assertTrue("$n/$width: $last of $most",last>=most/2)
        }
    }
    @Test fun aShortQuestionTakesThreeLinesAtMost() = assertTrue(headline(words(6),330f,2000f,15f,1f,{ it*12f }).lines.count<=3)

    @Test fun moodsAreReadFromPlainWords() {
        assertEquals("Leicht",readMood("Oma hat beim Abwaschen gesungen."))
        assertEquals("Schwer",readMood("Ich war traurig und müde."))
        assertEquals("Unruhig",readMood("Unruhig heute, viel Stress."))
        assertEquals("Wach",readMood("Endlich geschafft."))
        assertEquals("Ruhig",readMood("Ein langsamer Spaziergang."))
        assertNull(readMood("Der Bus kam um acht."))
        assertNull(readMood(""))
    }
    @Test fun lookalikesAndDenialsAreNoSigns() {
        assertNull(readMood("Vielleicht am Freitag mit meiner Schwester und einem Freund."))
        assertNull(readMood("Ich war nicht traurig."))
    }
    @Test fun lightFollowsTheHour() {
        fun at(h: Int,m: Int=0)=lightAt(h*60+m)
        assertEquals(0f,at(3).mix,0f); assertEquals(at(3).from,at(23,30).from)
        assertEquals(palettes[8].name,palettes[at(12).from].name)
        assertEquals(3,at(18,20).from); assertEquals(7,at(7).from); assertEquals(0,at(2).from)
        for(m in 0 until 1440) assertTrue(lightAt(m).mix in 0f..1f)
        // No jump: within one minute the mix moves by a sixtieth at most, or a full turn has ended.
        for(m in 1 until 1440) { val a=lightAt(m-1); val b=lightAt(m); if(a.from==b.from && a.to==b.to) assertTrue(kotlin.math.abs(a.mix-b.mix)<.02f) }
    }
    @Test fun aPersonStaysThePersonAfterSaving() {
        val p=Personal(setOf("Familie"),listOf("Was hat Oma erzählt?"),setOf("Was war gut?"),mapOf("Schwer" to "Grau"),mapOf("Wach" to 4),false,false,setOf("Schwer","Unruhig"))
        assertEquals(p,Personal.read(JSONObject(p.json().toString())))
        assertEquals(Personal(),Personal.read(JSONObject()))
        assertEquals("Grau",p.nameOf("Schwer")); assertEquals(4,p.colorOf("Wach")); assertEquals(2,p.colorOf("Ruhig"))
    }
    @Test fun anEntryFromTheFirstVersionOpensUnchanged() {
        // Written by 1.1.0: neither of the two new fields exists.
        val old=JSONObject("""{"id":"3f0c1f9e-6a55-4d0e-8a60-0f1f0b6f8a11","day":"2026-02-03","title":"Probe","body":"Synthetischer Text","mode":"GUIDED","mood":"Ruhig","tags":"Test","favorite":true,"palette":5,"question":"Frage?","step":2,"reflection":"","completed":true,"updated":17}""")
        val n=Note.read(old)
        assertEquals(5,n.palette); assertEquals("Ruhig",n.mood); assertTrue(n.favorite && n.completed); assertEquals(17L,n.updated)
        assertFalse(n.moodRead); assertFalse(n.ownColor)
        assertEquals(n,Note.read(JSONObject(n.json().toString())))
    }
    @Test fun theSevenFirstPalettesKeepTheirNumbers() =
        assertEquals(listOf("Samtnacht","Goldstunde","Blaue Stunde","Abendrot","Morgenwald","Nachmittagslicht","Pflaumendämmerung"),palettes.take(7).map { it.name })
    /** Every size in the sans comes from Type. Only the entry's own text and the clock may name one. */
    @Test fun oneScaleForAllText() {
        val allowed=Regex("textStyle\\((look\\.body|52,|size: Int|(13|15|17|20|24),(18|22|24|28|33),(weight|550)\\))")
        val found=java.io.File("src/main/java/shop/realitaetcheck/still").listFiles()!!.filter { it.extension=="kt" }.flatMap { f ->
            f.readLines().filter { l -> Regex("\\btextStyle\\(").findAll(l).any { !allowed.matchesAt(l,it.range.first) } }.map { "${f.name}: ${it.trim().take(90)}" } }
        assertEquals(emptyList<String>(),found)
    }
}
