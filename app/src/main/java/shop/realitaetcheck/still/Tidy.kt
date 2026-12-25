package shop.realitaetcheck.still

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Cleans what was said without changing what was meant: sounds of thinking, words that broke off and were
 * begun again, a phrase said twice, and a correction in mid sentence. Everything happens on the device.
 */
internal object Tidy {
    private val german=setOf("äh","ähm","ähem","öh","öhm","hm","hmm","mh","mhm","ehm","eh","ähh","ähmm","hmmm","em","ems","äm")
    private val every=setOf("um","uh","uhm","erm","hmm","hm","mmm","euh","ehm","eee","yyy","ııı","eh")
    /** Words that may stand twice on purpose. */
    private val twice=setOf("sehr","ganz","nein","ja","nie","lange","viel","so","die","der","das","sie","very","no","yes","muy","très","molto","bye","ha")
    private fun bare(w: String)=w.trim { !it.isLetterOrDigit() }.lowercase()

    fun clean(raw: String,own: List<String> = emptyList(),filter: Boolean=true): String {
        if(raw.isBlank()) return ""
        var words=raw.trim().split(Regex("\\s+"))
        if(filter) {
            words=fillers(words)
            words=broken(words)
            words=repeats(words)
            words=corrections(words)
        }
        val text=(if(own.isEmpty()) words else spelled(words,own)).joinToString(" ")
        if(!filter) return text
        val said=polish(text)
        // Whoever began with a sound still begins a sentence.
        return if(raw.firstOrNull(Char::isLetter)?.isUpperCase()==true) said.replaceFirstChar(Char::uppercase) else said
    }

    private fun fillers(words: List<String>): List<String> {
        val sounds=if(Tongue.code=="de") german else every+Tongue.word("@filler").split('|')
        val out=ArrayList<String>()
        for(w in words) {
            if(bare(w) in sounds) {
                // A full stop belongs to the sentence, not to the sound.
                val end=w.lastOrNull { !it.isLetterOrDigit() }
                if(end!=null && end in ".!?" && out.isNotEmpty() && out.last().last() !in ".!?") out[out.lastIndex]=out.last().trimEnd(',')+end
            } else out+=w
        }
        return out
    }
    /** "Ich habe gest- gestern" and "wir wollten eigent eigentlich". */
    private fun broken(words: List<String>): List<String> {
        val out=ArrayList<String>()
        for((i,w) in words.withIndex()) {
            val next=words.getOrNull(i+1)?.let(::bare).orEmpty()
            val me=bare(w)
            val cut=w.endsWith("-") || w.endsWith("–") || w.endsWith("…") || w.endsWith("...")
            // "Vor- und Nachteile" is whole.
            if(cut && w.endsWith("-") && next in setOf("und","oder","bzw","and","or","y","et","e")) { out+=w; continue }
            if(cut && me.length>=1 && next.startsWith(me)) continue
            if(cut && w.endsWith("-") && next.isNotEmpty() && me.length<=3 && next.firstOrNull()==me.firstOrNull()) continue
            if(!cut && me.length>=4 && next.length>=me.length+2 && next.startsWith(me) && w.none { !it.isLetter() } && me !in known) continue
            out+=w
        }
        return out
    }
    /** Real words that also begin longer ones. Behind them the longer word stands on its own. */
    private val known=setOf("haus","hand","kind","wasser","sommer","winter","morgen","abend","nacht","arbeit","schul","schule","fuß","buch","brief","freund","eigen","selbst","ganz","wieder","unter","über","hinter","neben","zusammen","jeder","jede","meine","deine","seine","ihre","keine","eine","diese","alle","viel","voll","halb","hoch","lang","kurz","klein","groß","gute","guten","alte","neue","erst","erste","einige","manch","solch","welch","some","every","any","with","under","over","after","what","when","where","there","here","them","they","your","that","this","home","work","good","self","book")
    /** One word, or up to four, said again right away. */
    private fun repeats(words: List<String>): List<String> {
        val out=ArrayList<String>()
        for(w in words) {
            out+=w
            for(n in min(4,out.size/2) downTo 1) {
                val a=out.subList(out.size-2*n,out.size-n); val b=out.subList(out.size-n,out.size)
                if(a.map(::bare)!=b.map(::bare) || a.any { it.last() in ".!?" }) continue
                if(n==1 && bare(w) in twice) continue
                val keep=a.toList(); val last=b.last()
                repeat(n) { out.removeAt(out.lastIndex) }
                out[out.lastIndex]=keep.last().trimEnd(',')+last.drop(last.trimEnd { !it.isLetterOrDigit() }.length)
                break
            }
        }
        return out
    }
    private val turns=listOf("nein warte","nein moment","ach nein","quatsch","ich meine","ich mein","also nein","no wait","i mean","scratch that")
    /** "Am Montag, ach nein, am Dienstag": the later one counts, when both begin with the same word. */
    private fun corrections(words: List<String>): List<String> {
        var out=words
        for(turn in turns) {
            val t=turn.split(' ')
            var i=1
            while(i+t.size<out.size) {
                if(out.subList(i,i+t.size).map(::bare)==t) {
                    val head=bare(out[i+t.size])
                    val from=(i-1 downTo max(0,i-4)).firstOrNull { bare(out[it])==head && (it until i-1).none { k -> out[k].last() in ".!?" } }
                    if(from!=null) { out=out.subList(0,from)+out.subList(i+t.size,out.size); i=from }
                }
                i++
            }
        }
        return out
    }

    // ---- Words of one's own ----------------------------------------------------------------

    /** Finds the person's own words, also where the ear cut them into pieces or heard them slightly wrong. */
    private fun spelled(words: List<String>,own: List<String>): List<String> {
        val targets=own.map { it to key(it) }.filter { it.second.length>=3 }.sortedByDescending { it.second.length }
        if(targets.isEmpty()) return words
        val out=ArrayList<String>(); var i=0
        while(i<words.size) {
            var hit=0; var text=""
            search@ for(n in min(4,words.size-i) downTo 1) {
                val part=words.subList(i,i+n)
                if(part.dropLast(1).any { it.last() in ".!?,;:" }) continue
                val heard=key(part.joinToString(""))
                for((word,k) in targets) if(near(heard,k,n>1)) {
                    val last=part.last(); hit=n
                    // Endings like a genitive s are kept by comparing without them.
                    text=part.first().takeWhile { !it.isLetterOrDigit() }+word+last.drop(last.trimEnd { !it.isLetterOrDigit() }.length); break@search
                }
            }
            if(hit>0) { out+=text; i+=hit } else out+=words[i++]
        }
        return out
    }
    /** How a word sounds, roughly: what German and English spell in several ways becomes one sign. */
    internal fun key(word: String): String {
        var s=word.lowercase().filter { it.isLetterOrDigit() }
        for((a,b) in listOf("sch" to "S","sh" to "S","ch" to "K","ck" to "k","ph" to "f","th" to "t","dt" to "t","qu" to "kw","x" to "ks","ß" to "s","tz" to "z","v" to "f","w" to "f","y" to "i","ie" to "i","ee" to "i","ea" to "i","ei" to "ai","eu" to "oi","äu" to "oi","ä" to "e","ö" to "o","ü" to "u","c" to "k","ah" to "a","eh" to "e","oh" to "o","uh" to "u","ih" to "i")) s=s.replace(a,b)
        return buildString { for(c in s) if(isEmpty() || last()!=c) append(c) }
    }
    private fun near(a: String,b: String,joined: Boolean): Boolean {
        if(a==b) return true
        if(b.length<5 || abs(a.length-b.length)>2) return false
        // The beginning has to fit. Otherwise a rare word would swallow a common one.
        if(a.firstOrNull()!=b.firstOrNull()) return false
        return distance(a,b)<=(if(b.length>=9) 2 else if(joined || b.length>=6) 1 else 0)
    }
    private fun distance(a: String,b: String): Int {
        var row=IntArray(b.length+1) { it }
        for(i in a.indices) { val next=IntArray(b.length+1); next[0]=i+1
            for(j in b.indices) next[j+1]=min(min(next[j]+1,row[j+1]+1),row[j]+(if(a[i]==b[j]) 0 else 1)); row=next }
        return row[b.length]
    }

    private fun polish(text: String): String {
        var t=text.replace(Regex("\\s+([,.;:!?])"),"$1").replace(Regex(",\\s*,+"),",").replace(Regex(",([.!?])"),"$1").replace(Regex("([.!?])\\s*,"),"$1").trim().trimStart(',','.',' ')
        t=t.replace(Regex("([.!?]\\s+)(\\p{Ll})")) { it.groupValues[1]+it.groupValues[2].uppercase() }
        return t
    }
}
