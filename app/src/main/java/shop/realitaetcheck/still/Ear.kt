package shop.realitaetcheck.still

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import com.k2fsa.sherpa.onnx.*
import androidx.compose.runtime.*
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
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

/**
 * NVIDIA's Nemotron 3.5 for streaming speech, run by sherpa-onnx. One model for every language of Still, told before each
 * dictation which one to expect. It sets commas and capitals itself.
 */
internal class StillEar(folder: String) : Ear {
    private val engine=OnlineRecognizer(null,config("$folder/"))
    private var stream: OnlineStream?=null
    private val settled=StringBuilder()
    override fun begin() {
        stream?.release(); settled.clear()
        stream=engine.createStream("").also { it.setOption("language",Tongue.code); it.acceptWaveform(breath,RATE) }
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
    fun release() { stream?.release(); stream=null; engine.release() }
    companion object {
        /** The model swallows words that start with the sound. A moment of silence before them keeps them whole. */
        private val breath=FloatArray(RATE*8/10)
        /** Puts what was said after a pause behind what was said before. A capital after the pause closes the sentence before it. */
        fun joined(before: String,after: String): String {
            val a=before.trim(); val b=after.trim().replace(Regex("\\s+")," ")
            return if(a.isEmpty()) b else if(b.isEmpty()) a else if(a.last().isLetterOrDigit() && b.first().isUpperCase()) "$a. $b" else "$a $b"
        }
        fun config(folder: String)=OnlineRecognizerConfig(
            featConfig=FeatureConfig(sampleRate=RATE,featureDim=80),
            modelConfig=OnlineModelConfig(transducer=OnlineTransducerModelConfig(folder+"encoder.int8.onnx",folder+"decoder.int8.onnx",folder+"joiner.int8.onnx"),tokens=folder+"tokens.txt",
                numThreads=(Runtime.getRuntime().availableProcessors()/2).coerceIn(2,4)),
            endpointConfig=EndpointConfig(rule1=EndpointRule(false,4f,0f),rule2=EndpointRule(true,2.4f,0f),rule3=EndpointRule(false,0f,60f)),
            enableEndpoint=true)
    }
}

/** Keeps the one loaded model. Loading takes a moment, so it starts as soon as somebody opens an entry. */
internal object Voice {
    private var ear: StillEar?=null
    /** The model takes about one gigabyte while it listens. A phone sold with six reports a little less than that. */
    private const val MEMORY=5_200_000_000L
    /** The runtime is packed for 64-bit ARM, which is every phone and tablet of the last years. */
    fun supported(context: Context)="arm64-v8a" in Build.SUPPORTED_64_BIT_ABIS &&
        ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.totalMem>=MEMORY
    @Synchronized fun get(context: Context): StillEar=ear ?: StillEar(VoiceModel.folder(context).path).also { ear=it }
    fun warm(context: Context) { thread(name="still-ear-warm") { runCatching { get(context) } } }
    fun release() { thread(name="still-ear-release") { val old=synchronized(this) { ear.also { ear=null } } ?: return@thread; synchronized(old) { old.release() } } }
}

/**
 * The ear itself is large, so it is not part of the app. Whoever wants to speak loads it once. Every byte is
 * checked against the sums below before it is used, and afterwards nothing goes over the network any more.
 */
internal object VoiceModel {
    private const val FROM="https://huggingface.co/csukuangfj2/sherpa-onnx-nemotron-3.5-asr-streaming-0.6b-560ms-int8-2026-06-11/resolve/ab43d895f5985b1bbab8b6eac8607fcdc05343f3/"
    internal class Part(val name: String,val size: Long,val sum: String)
    internal val parts=listOf(
        Part("tokens.txt",131_440,"729cc103155bafa785f9cd45746cd41cabe97eab7182fc04d594129587958f8a"),
        Part("decoder.int8.onnx",14_978_075,"19f9c98fc6d0a2c33a65a43b36fdb2e914c26c0aa9764be3aebc502a1e982fb0"),
        Part("joiner.int8.onnx",9_504_438,"4101c7c679a0bc30483794b27a059e34e79232aa2068d78d51231a22c8b0d7ce"),
        Part("encoder.int8.onnx",657_601_403,"012e9321373af99021415e0b0eb3ec827b4be3153be6f30d9b448fe65e896e68"))
    val megabytes=(parts.sumOf { it.size }/1_000_000).toInt()
    /** 0 to 1 while it loads, null otherwise. */
    var progress by mutableStateOf<Float?>(null)
        private set
    var ready by mutableStateOf(false)
        private set
    private var job: Job?=null
    fun folder(context: Context)=File(context.noBackupFilesDir,"voice")
    fun look(context: Context) {
        // What an earlier version of the app has loaded is of no use any more and only takes room.
        val known=parts.flatMap { listOf(it.name,it.name+HALF) }
        folder(context).listFiles()?.filter { it.name !in known }?.forEach { it.delete() }
        ready=parts.all { File(folder(context),it.name).length()==it.size }
    }
    enum class End { GOOD, FULL, BROKEN }
    fun load(context: Context,scope: CoroutineScope,done: (End)->Unit) {
        if(ready || job?.isActive==true) return
        progress=0f
        val before=job
        job=scope.launch {
            before?.join()
            val end=try { withContext(Dispatchers.IO) {
                val folder=folder(context).also { it.mkdirs() }
                val missing=parts.sumOf { it.size }-(folder.listFiles()?.sumOf { it.length() } ?: 0L)
                if(folder.usableSpace<missing+SPARE) End.FULL else { fetch(folder,open=::reach); End.GOOD }
            } } catch(e: CancellationException) { throw e } catch(_: Exception) { End.BROKEN }
            progress=null; look(context); done(if(end==End.GOOD && !ready) End.BROKEN else end)
        }
    }
    /** The person has changed their mind, so nothing half stays behind. */
    fun stop(context: Context) {
        val old=job; old?.cancel(); progress=null
        CoroutineScope(Dispatchers.IO).launch { old?.join(); if(job===old) folder(context).listFiles()?.filter { it.name.endsWith(HALF) }?.forEach { it.delete() } }
    }
    fun remove(context: Context) { stop(context); Voice.release(); folder(context).deleteRecursively(); look(context) }
    private const val HALF=".part"
    private const val SPARE=200_000_000L
    /** The file from byte [from] on. A server that starts over anyway is read past what is already here. */
    private fun reach(name: String,from: Long): InputStream {
        val line=URL(FROM+name).openConnection() as HttpURLConnection
        line.connectTimeout=20_000; line.readTimeout=30_000
        if(from>0) line.setRequestProperty("Range","bytes=$from-")
        val stream=line.inputStream
        if(from>0 && line.responseCode!=HttpURLConnection.HTTP_PARTIAL) { var left=from; while(left>0) { val n=stream.skip(left); check(n>0) { "too short" }; left-=n } }
        return stream
    }
    /** Keeps every byte that has arrived, so a broken connection goes on where it stopped. */
    internal suspend fun fetch(folder: File,wanted: List<Part> = parts,open: (String,Long)->InputStream) {
        folder.mkdirs(); val whole=wanted.sumOf { it.size }.toFloat(); var before=0L
        for(part in wanted) {
            val file=File(folder,part.name); val half=File(folder,part.name+HALF)
            if(file.length()!=part.size) {
                val digest=MessageDigest.getInstance("SHA-256"); val bytes=ByteArray(1 shl 16)
                if(half.length()>part.size) half.delete()
                var got=0L
                if(half.exists()) half.inputStream().use { from -> while(true) { currentCoroutineContext().ensureActive(); val n=from.read(bytes); if(n<0) break; digest.update(bytes,0,n); got+=n } }
                if(got<part.size) open(part.name,got).use { from -> FileOutputStream(half,true).use { to ->
                    while(true) { currentCoroutineContext().ensureActive(); val n=from.read(bytes); if(n<0) break
                        if(got+n>part.size) { half.delete(); error("too long") }
                        got+=n; digest.update(bytes,0,n); to.write(bytes,0,n); progress=((before+got)/whole).coerceIn(0f,1f) }
                } }
                check(got==part.size) { "too short" }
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
