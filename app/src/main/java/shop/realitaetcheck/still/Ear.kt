package shop.realitaetcheck.still

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import com.k2fsa.sherpa.onnx.*
import androidx.compose.runtime.*
import java.io.File
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.LinkedBlockingQueue
import kotlinx.coroutines.*
import kotlin.concurrent.thread
import kotlin.math.log10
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
}
internal interface Mic {
    fun open()
    /** Blocks until there is sound and returns how much of [into] was filled. */
    fun read(into: FloatArray): Int
    fun close()
}

/** A streaming German model by Kroko, run by sherpa-onnx. It sets commas, full stops and capitals itself. */
internal class GermanEar(folder: String) : Ear {
    private val engine=OnlineRecognizer(null,config("$folder/"))
    private var stream: OnlineStream?=null
    private val settled=StringBuilder()
    override fun begin() { stream?.release(); stream=engine.createStream(""); settled.clear() }
    override fun hear(sound: FloatArray) {
        val s=stream ?: return
        s.acceptWaveform(sound,RATE)
        while(engine.isReady(s)) engine.decode(s)
        // After a long pause the finished part is put aside, so an hour costs no more than a minute.
        if(engine.isEndpoint(s)) { settle(engine.getResult(s).text); engine.reset(s) }
    }
    private fun settle(text: String) { val t=text.trim(); if(t.isNotEmpty()) { if(settled.isNotEmpty()) settled.append(' '); settled.append(t) } }
    override fun words(): String {
        val now=stream?.let { engine.getResult(it).text.trim() }.orEmpty()
        return if(settled.isEmpty()) now else if(now.isEmpty()) settled.toString() else "$settled $now"
    }
    override fun finish(): String {
        val s=stream ?: return settled.toString()
        s.acceptWaveform(FloatArray(RATE*8/10),RATE); s.inputFinished()
        while(engine.isReady(s)) engine.decode(s)
        return words()
    }
    fun release() { stream?.release(); stream=null; engine.release() }
    companion object {
        fun config(folder: String)=OnlineRecognizerConfig(
            featConfig=FeatureConfig(sampleRate=RATE,featureDim=80),
            modelConfig=OnlineModelConfig(transducer=OnlineTransducerModelConfig(folder+"encoder.onnx",folder+"decoder.onnx",folder+"joiner.onnx"),tokens=folder+"tokens.txt",numThreads=2),
            endpointConfig=EndpointConfig(rule1=EndpointRule(false,4f,0f),rule2=EndpointRule(true,2.4f,0f),rule3=EndpointRule(false,0f,60f)),
            enableEndpoint=true)
    }
}

/** Keeps the one loaded model. Loading takes a moment, so it starts as soon as somebody opens an entry. */
internal object Voice {
    private var ear: GermanEar?=null
    /** The runtime is packed for 64-bit ARM, which is every phone and tablet of the last years. */
    fun supported()="arm64-v8a" in Build.SUPPORTED_64_BIT_ABIS
    @Synchronized fun get(context: Context): GermanEar=ear ?: GermanEar(VoiceModel.folder(context).path).also { ear=it }
    fun warm(context: Context) { thread(name="still-ear-warm") { runCatching { get(context) } } }
    fun release() { thread(name="still-ear-release") { val old=synchronized(this) { ear.also { ear=null } } ?: return@thread; synchronized(old) { old.release() } } }
}

/**
 * The ear itself is large, so it is not part of the app. Whoever wants to speak loads it once. Every byte is
 * checked against the sums below before it is used, and afterwards nothing goes over the network any more.
 */
internal object VoiceModel {
    private const val FROM="https://huggingface.co/csukuangfj/sherpa-onnx-streaming-zipformer-de-kroko-2025-08-06/resolve/887db3d083240198c2d2b99fb66cfcfe6948ced8/"
    internal class Part(val name: String,val size: Long,val sum: String)
    internal val parts=listOf(
        Part("tokens.txt",5_606,"86e8370994ff2c01149ba8c4f8709aa93cdc18914b27a717e291e96faf39a6eb"),
        Part("decoder.onnx",617_489,"94a29592b403c53fa2231b478637da1ab4abcef7f5e46e432098416a4a3ed562"),
        Part("joiner.onnx",336_817,"28356bff070aea51ab1d725a3278e81d19f9300f860d3248a7014292264df15a"),
        Part("encoder.onnx",70_091_557,"6e83993d6967ec7a3498b055b7e85ace85b5d64d1b1e8773cb29a43a11f5edb5"))
    val megabytes=(parts.sumOf { it.size }/1_000_000).toInt()
    /** 0 to 1 while it loads, null otherwise. */
    var progress by mutableStateOf<Float?>(null)
        private set
    var ready by mutableStateOf(false)
        private set
    private var job: Job?=null
    fun folder(context: Context)=File(context.noBackupFilesDir,"voice")
    fun look(context: Context) { ready=parts.all { File(folder(context),it.name).length()==it.size } }
    fun load(context: Context,scope: CoroutineScope,done: (Boolean)->Unit) {
        if(ready || job?.isActive==true) return
        progress=0f
        job=scope.launch {
            val good=try { withContext(Dispatchers.IO) { fetch(folder(context)) { from -> URL(FROM+from).openStream() } }; true }
                catch(e: CancellationException) { progress=null; throw e } catch(_: Exception) { false }
            progress=null; look(context); done(good && ready)
        }
    }
    fun stop() { job?.cancel(); job=null; progress=null }
    fun remove(context: Context) { stop(); Voice.release(); folder(context).deleteRecursively(); look(context) }
    /** Keeps what is already complete, so a broken connection only costs the last part. */
    internal suspend fun fetch(folder: File,wanted: List<Part> = parts,open: (String)->java.io.InputStream) {
        folder.mkdirs(); val whole=wanted.sumOf { it.size }.toFloat(); var before=0L
        for(part in wanted) {
            val file=File(folder,part.name); val half=File(folder,part.name+".part")
            if(file.length()!=part.size) {
                val digest=MessageDigest.getInstance("SHA-256"); var got=0L
                open(part.name).use { from -> half.outputStream().use { to ->
                    val bytes=ByteArray(1 shl 16)
                    while(true) { currentCoroutineContext().ensureActive(); val n=from.read(bytes); if(n<0) break
                        got+=n; check(got<=part.size) { "too long" }; digest.update(bytes,0,n); to.write(bytes,0,n); progress=((before+got)/whole).coerceIn(0f,1f) }
                } }
                val sum=digest.digest().joinToString("") { "%02x".format(java.util.Locale.ROOT,it) }
                if(sum!=part.sum) { half.delete(); error("wrong sum") }
                check(half.renameTo(file)) { "not moved" }
            }
            before+=part.size
        }
    }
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
