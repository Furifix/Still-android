package shop.realitaetcheck.still

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import com.k2fsa.sherpa.onnx.*
import java.util.concurrent.LinkedBlockingQueue
import kotlin.concurrent.thread
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.sqrt

// Speech becomes text on the device. Sound lives in memory for a moment and is never written down.

internal const val RATE = 16_000

/** Takes sound and says at any time which words it has understood so far. */
internal interface Ear {
    fun begin()
    fun hear(sound: FloatArray)
    fun words(): String
    /** Lets the last word ring out. */
    fun finish(): String
    fun release() = Unit
}
internal interface Mic {
    fun open()
    /** Blocks until there is sound and returns how much of [into] was filled. */
    fun read(into: FloatArray): Int
    fun close()
}

/** Zipformer models of Kroko ASR, run by sherpa-onnx. They hear one language and English, and set commas and capitals themselves. */
internal class StreamEar(folder: String) : Ear {
    private val engine=OnlineRecognizer(null,config("$folder/"))
    private var stream: OnlineStream?=null
    private val settled=StringBuilder()
    override fun begin() {
        stream?.release(); settled.clear()
        stream=engine.createStream("").also { it.acceptWaveform(breath,RATE) }
    }
    override fun hear(sound: FloatArray) {
        val s=stream ?: return
        s.acceptWaveform(sound,RATE)
        while(engine.isReady(s)) engine.decode(s)
        // After a long pause the finished part is put aside, so an hour costs no more than a minute.
        if(engine.isEndpoint(s)) { val said=engine.getResult(s).text; settled.replace(0,settled.length,joined(settled.toString(),said)); engine.reset(s); s.acceptWaveform(breath,RATE) }
    }
    override fun words()=joined(settled.toString(),stream?.let { engine.getResult(it).text }.orEmpty())
    override fun finish(): String {
        val s=stream ?: return settled.toString()
        s.acceptWaveform(FloatArray(RATE*12/10),RATE); s.inputFinished()
        while(engine.isReady(s)) engine.decode(s)
        return words()
    }
    override fun release() { stream?.release(); stream=null; engine.release() }
    private companion object {
        fun config(folder: String)=OnlineRecognizerConfig(
            featConfig=FeatureConfig(sampleRate=RATE,featureDim=80),
            modelConfig=OnlineModelConfig(transducer=OnlineTransducerModelConfig(folder+"encoder.onnx",folder+"decoder.onnx",folder+"joiner.onnx"),tokens=folder+"tokens.txt",numThreads=threads),
            endpointConfig=EndpointConfig(rule1=EndpointRule(false,4f,0f),rule2=EndpointRule(true,2.4f,0f),rule3=EndpointRule(false,0f,60f)),
            enableEndpoint=true)
    }
}

/**
 * For a model that only reads whole stretches of sound. The stretch since the last pause is read again and again while it
 * grows, so words still appear while somebody speaks. A pause, or at the latest [LONGEST], settles it.
 */
internal class StretchEar(private val read: (FloatArray)->String,private val close: ()->Unit={},private val clock: ()->Long={ System.nanoTime()/1_000_000 }) : Ear {
    private val blocks=ArrayList<FloatArray>(); private val levels=ArrayList<Float>()
    private var settled=""; private var latest=""
    private var fresh=0; private var cost=0L
    override fun begin() { blocks.clear(); levels.clear(); settled=""; latest=""; fresh=0; cost=0 }
    override fun hear(sound: FloatArray) {
        blocks+=sound; levels+=loudness(sound); fresh+=sound.size
        val loud=levels.max()
        // Nobody has said anything yet. A second of silence before the first word is enough.
        if(loud<SILENT) { while(blocks.size>10) { blocks.removeAt(0); levels.removeAt(0) }; fresh=0; return }
        val pause=levels.size>=PAUSE && levels.takeLast(PAUSE).all { it<max(SILENT,loud*.35f) }
        when {
            pause && blocks.size>20 -> settle(blocks.size)
            blocks.size>=LONGEST -> settle(blocks.size-CHOICE+levels.takeLast(CHOICE).withIndex().minBy { it.value }.index+1)
            // On a slow phone it reads less often, so it never falls behind the voice.
            fresh>=max(RATE.toLong(),cost*3*RATE/1000) -> { latest=now(blocks.size); fresh=0 }
        }
    }
    private fun now(n: Int): String {
        val sound=FloatArray(breath.size+blocks.take(n).sumOf { it.size }+RATE/2); var at=breath.size
        for(i in 0 until n) { blocks[i].copyInto(sound,at); at+=blocks[i].size }
        val from=clock(); return read(sound).also { cost=clock()-from }
    }
    private fun settle(n: Int) {
        settled=joined(settled,now(n)); latest=""; fresh=0
        repeat(n) { blocks.removeAt(0); levels.removeAt(0) }
    }
    override fun words()=joined(settled,latest)
    override fun finish(): String { if(blocks.isNotEmpty() && levels.max()>=SILENT) settle(blocks.size); return words() }
    override fun release()=close()
    companion object {
        private const val SILENT=.12f
        /** Counted in tenths of a second. */
        private const val PAUSE=8; private const val LONGEST=200; private const val CHOICE=50
        fun of(folder: String): StretchEar {
            val engine=OfflineRecognizer(null,OfflineRecognizerConfig(featConfig=FeatureConfig(sampleRate=RATE,featureDim=80),
                modelConfig=OfflineModelConfig(nemo=OfflineNemoEncDecCtcModelConfig("$folder/model.int8.onnx"),tokens="$folder/tokens.txt",numThreads=threads)))
            return StretchEar({ sound -> val s=engine.createStream(); try { s.acceptWaveform(sound,RATE); engine.decode(s); engine.getResult(s).text } finally { s.release() } },engine::release)
        }
    }
}
/** The models swallow words that start with the sound. A moment of silence before them keeps them whole. */
private val breath=FloatArray(RATE*8/10)
private val threads get()=(Runtime.getRuntime().availableProcessors()/2).coerceIn(1,4)
/** Puts what was said after a pause behind what was said before. A capital after the pause closes the sentence before it. */
internal fun joined(before: String,after: String): String {
    val a=before.trim(); val b=after.trim().replace(Regex("\\s+")," ")
    return if(a.isEmpty()) b else if(b.isEmpty()) a else if(a.last().isLetterOrDigit() && b.first().isUpperCase()) "$a. $b" else "$a $b"
}

/** Keeps the one loaded model. Loading takes a moment, so it starts as soon as somebody opens an entry. */
internal object Voice {
    private var ear: Ear?=null
    private var tongue=""
    /** The largest of the models takes half a gigabyte while it listens. A phone sold with three reports a little less than that. */
    private const val MEMORY=2_600_000_000L
    /** The runtime is packed for 64-bit ARM, which is every phone and tablet of the last years. */
    fun supported(context: Context)="arm64-v8a" in Build.SUPPORTED_64_BIT_ABIS &&
        ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.totalMem>=MEMORY
    @Synchronized fun get(context: Context): Ear {
        val code=VoiceModel.code
        if(tongue!=code) { ear?.let { old -> synchronized(old) { old.release() } }; ear=null }
        return ear ?: VoiceModel.folder(context,code).path.let { if(VoiceModel.packs.getValue(code).streams) StreamEar(it) else StretchEar.of(it) }.also { ear=it; tongue=code }
    }
    fun warm(context: Context) { thread(name="still-ear-warm") { runCatching { get(context) } } }
    fun release() { thread(name="still-ear-release") { val old=synchronized(this) { ear.also { ear=null } } ?: return@thread; synchronized(old) { old.release() } } }
}

internal class PhoneMic : Mic {
    private var recorder: AudioRecord?=null
    private val raw=ShortArray(RATE/10)
    // Asked for right before, in Scribe.
    @SuppressLint("MissingPermission") override fun open() {
        val least=AudioRecord.getMinBufferSize(RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
        val r=AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,RATE,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,maxOf(least,RATE*2))
        recorder=r
        check(r.state==AudioRecord.STATE_INITIALIZED) { "microphone busy" }
        r.startRecording()
        check(r.recordingState==AudioRecord.RECORDSTATE_RECORDING) { "microphone busy" }
    }
    override fun read(into: FloatArray): Int {
        val n=recorder?.read(raw,0,minOf(raw.size,into.size)) ?: -1
        check(n>=0) { "microphone lost" }
        for(i in 0 until n) into[i]=raw[i]/32768f
        return n
    }
    override fun close() { recorder?.let { runCatching { it.stop() }; it.release() }; recorder=null }
}

/** From a whisper at 0 to a raised voice at 1. */
internal fun loudness(sound: FloatArray,n: Int=sound.size): Float {
    if(n==0) return 0f
    var sum=0f; for(i in 0 until n) sum+=sound[i]*sound[i]
    return ((20*log10(sqrt(sum/n).coerceAtLeast(1e-5f))+52f)/38f).coerceIn(0f,1f)
}

/**
 * One dictation. The microphone runs at once and its sound waits in line while the model is still loading,
 * so the first words are never lost. All calls back come from background threads.
 */
internal class Hearing(private val ear: ()->Ear,private val mic: Mic,private val level: (Float)->Unit,private val words: (String)->Unit,private val done: (String,Throwable?)->Unit) {
    private val line=LinkedBlockingQueue<FloatArray>()
    @Volatile private var open=true
    @Volatile private var dropped=false
    @Volatile private var fault: Throwable?=null
    fun start() {
        thread(name="still-mic") {
            try {
                mic.open()
                val sound=FloatArray(RATE/10)
                while(open) { val n=mic.read(sound); if(n>0) { line.put(sound.copyOf(n)); level(loudness(sound,n)) } }
            } catch(e: Exception) { fault=e }
            finally { runCatching { mic.close() }; line.put(END) }
        }
        thread(name="still-ear") {
            var said=""
            try {
                val e=ear()
                synchronized(e) {
                    e.begin()
                    while(true) {
                        val sound=line.take()
                        if(sound===END || dropped) break
                        e.hear(sound)
                        val now=e.words()
                        if(now!=said) { said=now; if(!dropped) words(now) }
                    }
                    if(!dropped) said=e.finish()
                }
            } catch(e: Throwable) { fault=e; open=false }
            if(!dropped) done(said,fault)
        }
    }
    /** Hears everything that was said up to now and then ends. */
    fun stop() { open=false }
    /** Ends at once and calls nobody. */
    fun drop() { dropped=true; open=false }
    private companion object { val END=FloatArray(0) }
}
