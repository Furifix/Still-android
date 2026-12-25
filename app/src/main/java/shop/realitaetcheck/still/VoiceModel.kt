package shop.realitaetcheck.still

import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.runtime.*
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.*
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorInputStream

/**
 * One small ear per language, not part of the app. Each hears its own language and English. Every byte is checked
 * against the sums below before it is used, and afterwards nothing goes over the network any more.
 */
internal object VoiceModel {
    /** A file, or a piece of a larger one that starts [at] some byte. */
    internal class Part(val name: String,val size: Long,val sum: String,val at: Long=0,val from: String="")
    /** What comes over the line, and the files the ear is made of. They differ where the source packs them together. */
    internal class Pack(val parts: List<Part>,val streams: Boolean=true,val files: List<Part> = parts) { val megabytes=(parts.sumOf { it.size }/1_000_000).toInt() }

    private const val HUB="https://huggingface.co/"
    private const val GERMAN=HUB+"csukuangfj/sherpa-onnx-streaming-zipformer-de-kroko-2025-08-06/resolve/887db3d083240198c2d2b99fb66cfcfe6948ced8/"
    private const val KROKO=HUB+"Banafo/Kroko-ASR/resolve/d45212aeb212dd66083dd22710c9954f40ff8cc1/"
    /** Kroko keeps the four files of a language one behind the other in a single one. */
    private fun kroko(file: String,tokensAt: Long,tokens: Long,tokensSum: String,joinerAt: Long,joinerSum: String,decoderAt: Long,decoder: Long,decoderSum: String,encoderAt: Long,encoder: Long,encoderSum: String)=Pack(listOf(
        Part("tokens.txt",tokens,tokensSum,tokensAt,KROKO+file),Part("joiner.onnx",336_817,joinerSum,joinerAt,KROKO+file),
        Part("decoder.onnx",decoder,decoderSum,decoderAt,KROKO+file),Part("encoder.onnx",encoder,encoderSum,encoderAt,KROKO+file)))
    internal val packs=mapOf(
        "de" to Pack(listOf(
            Part("tokens.txt",5_606,"86e8370994ff2c01149ba8c4f8709aa93cdc18914b27a717e291e96faf39a6eb",0,GERMAN+"tokens.txt"),
            Part("joiner.onnx",336_817,"28356bff070aea51ab1d725a3278e81d19f9300f860d3248a7014292264df15a",0,GERMAN+"joiner.onnx"),
            Part("decoder.onnx",617_489,"94a29592b403c53fa2231b478637da1ab4abcef7f5e46e432098416a4a3ed562",0,GERMAN+"decoder.onnx"),
            Part("encoder.onnx",70_091_557,"6e83993d6967ec7a3498b055b7e85ace85b5d64d1b1e8773cb29a43a11f5edb5",0,GERMAN+"encoder.onnx"))),
        "en" to kroko("Kroko-EN-Community-64-L-Streaming-001.data",
            155_833_123,6_218,"52b6eda67d5b046551a40f89afb994549d71e03c19e1e57d0549be202fb57c9b",155_496_302,"1ae2e9cf4e80fd57a26023c3d6f74a6e26bf3e799061b6b8e7c3ca961851bbba",154_878_809,617_489,"6ab9ff12eaea3c759c2cda414320dcd0e263eaf71b9cff6eca9f814544907708",145,154_878_660,"d9e1fc347fe75eb0656c89bbccedaf18c0520835334154b8fb389757edd91788"),
        "es" to kroko("Kroko-ES-Community-64-L-Streaming-001.data",
            155_833_122,6_385,"1be5e0a58e05d06d327df4c6b7b5e4f8aba01da6981eb016fcaceafc6a56680f",155_496_301,"e853cdafc3033d57676f5a4474f3af419753ed55e6eef63067746c1e6184e0e9",154_878_809,617_488,"cc3a91fc9f2572540ac045da2e19d70351c55bbfee03d3405fb24f3477c428cc",145,154_878_660,"c667079ec2bfafd51e1a76ea31e47249ad202482e760974caffca391a8fc0b6c"),
        "fr" to kroko("Kroko-FR-Community-128-L-Streaming-001.data",
            155_830_084,6_197,"4416e94e9322203a580830c9a8a14e89959882f512b8fdda10d7fe3182097eb7",155_493_263,"576457f9178393caf735424622512a245a7a56728c411371e775b53d9f388f37",154_875_771,617_488,"9170390fa27fad099bbd02cd87742cbe144cc20b2edaabceefd6588bb0a2bd46",144,154_875_623,"35c0b69e48b8b984b46bf625713623f52cf125536030099d67636a8a8b4a9e5e"),
        "it" to kroko("Kroko-IT-Community-128-L-Streaming-001.data",
            155_830_086,6_107,"6c1ce19563e9fa59cc05ad921ccc31106497c1e2895346e2aa3fa936a103ed39",155_493_265,"da71c122bf96cbc076a0745f052969a4f6821cad7d1305168e077afbfea5fb76",154_875_772,617_489,"470d7de8cda6f9de19e1421a0aded49662ebc423680ac839dca3fdcf77943802",145,154_875_623,"2945455ab3f0107b243bbd54c63e9a985c94569a501a860b33337a8c75b6c77f"),
        "pt" to kroko("Kroko-PT-Community-64-L-Streaming-001.data",
            155_833_125,6_235,"e9b9b588c138558388c9a53385007082f58130a0ceddce8df6a4aed032162b3f",155_496_304,"de7afbc23e7e55af7fed85780690b8f883c62b881fe14d546d9677151581962f",154_878_812,617_488,"2380832dbb1867779a550aea3948776d6a53ffa1cccd075bb7592ebaf21b7638",148,154_878_660,"336b9a62fd37d8b94855fcbe0414000aa5f1bd75d4cb907e112bd6b7ef97c52e"),
        "nl" to kroko("Kroko-NL-Community-64-L-Streaming-001.data",
            155_833_120,6_241,"157f0d8363aa1d179eebbe5948db07d19f56711328ba0561376e87d5cb68ee9e",155_496_299,"4813be19995e1188b4b144e69ecb23d2e26e47f7d21b263443e647d8d7edc156",154_878_807,617_488,"e5f8003008d4f00b52f0f16fb76544218957115e2b12a6397a89ec6bfe0e21f9",143,154_878_660,"200616faee86985fee53f16073f8aa2b745988ef7a1dc7825271c464193d0266"),
        "tr" to kroko("Kroko-TR-Community-64-L-Streaming-001.data",
            155_833_123,5_423,"c7e93bbc0f57852154df4e52005ae163d653f3daf0d1dbeb4f75a3ffa4b25c57",155_496_302,"aa49f0e96e4ef5ea408cb09f4b2ef5785995513b21fd8f04675d2f5f0ffcd1f3",154_878_809,617_489,"08f317129a6ffed14f8755e61d50b1df6ac1cc5af3bdd832b7ea93961199217e",145,154_878_660,"d36d8abbcbd9d87c5446f296b59a9fce26ccd87c7edb278f61631ef3d02803a2"),
        // No streaming model of this size knows Polish, so this one reads stretch by stretch.
        "pl" to Pack(listOf(Part("pack.tar.bz2",102_261_698,"2116eebbfc923ee3332a244e8c933ccc1b7e6783070f7bf842d0b5fc64f6ae33",0,
            "https://github.com/k2-fsa/sherpa-onnx/releases/download/asr-models/sherpa-onnx-nemo-fast-conformer-ctc-be-de-en-es-fr-hr-it-pl-ru-uk-20k-int8.tar.bz2")),false,listOf(
            Part("model.int8.onnx",132_445_134,"e3ea888bcc90cafdeeedeea26f6e8ca2186d8af7939236e0eb246206f5098c00"),
            Part("tokens.txt",24_057,"bc7068b51c00a995dd9562385768b45a9f8ca41fffa5cb11137bdbcc04e7f6f0"))))

    val code get()=Tongue.code.takeIf { it in packs } ?: "en"
    /** Whose server the pack comes from. It sees the address of the phone, so it is named before. */
    val from get()=if(code=="pl") "GitHub" else "Hugging Face"
    val megabytes get()=packs.getValue(code).megabytes
    private var loading by mutableStateOf("")
    private var part by mutableFloatStateOf(0f)
    private var whole by mutableStateOf("")
    /** 0 to 1 while the pack of the language that is set loads, null otherwise. */
    val progress get()=if(loading==code) part else null
    val ready get()=whole==code
    private var job: Job?=null
    /** Lets a test show what a phone would. */
    internal fun pretend(progress: Float?=null,ready: Boolean=false) { loading=if(progress==null) "" else code; part=progress ?: 0f; whole=if(ready) code else "" }

    fun folder(context: Context,code: String=this.code)=File(File(context.noBackupFilesDir,"voice"),code)
    /** An earlier version of Still had its one large pack here, so the person wants to be heard. */
    var upgraded=false
        private set
    /** Looks what is there and clears what no longer serves. */
    fun look(context: Context) {
        val home=File(context.noBackupFilesDir,"voice")
        val old=home.listFiles { f -> f.isFile }.orEmpty()
        if(old.any { it.name=="encoder.int8.onnx" }) upgraded=true
        old.forEach { it.delete() }
        whole=if(packs.getValue(code).files.all { File(folder(context),it.name).length()==it.size }) code else ""
        // The ear of another language goes as soon as the right one is there, never before.
        if(ready) home.listFiles { f -> f.isDirectory && f.name!=code && f.name!=loading }?.forEach { it.deleteRecursively() }
    }
    /** Whether a download costs nothing here. */
    fun free(context: Context): Boolean { val line=context.getSystemService(ConnectivityManager::class.java); return line.activeNetwork!=null && !line.isActiveNetworkMetered }
    enum class End { GOOD, FULL, BROKEN }
    fun load(context: Context,scope: CoroutineScope,done: (End)->Unit) {
        val code=code; val pack=packs.getValue(code)
        if(ready || loading==code && job?.isActive==true) return
        val before=job; before?.cancel()
        loading=code; part=0f
        job=scope.launch {
            before?.join()
            val end=try { withContext(Dispatchers.IO) {
                val folder=folder(context,code).also { it.mkdirs() }
                val missing=pack.parts.sumOf { it.size }+(if(pack.files===pack.parts) 0L else pack.files.sumOf { it.size })-(folder.listFiles()?.sumOf { it.length() } ?: 0L)
                if(folder.usableSpace<missing+SPARE) End.FULL else {
                    val packed=pack.files!==pack.parts
                    fetch(folder,pack.parts,::reach) { part=if(packed) it*.92f else it }
                    if(packed) { unpack(File(folder,pack.parts[0].name),pack.files) { part=.92f+it*.08f }; File(folder,pack.parts[0].name).delete() }
                    End.GOOD
                }
            } } catch(e: CancellationException) { throw e } catch(_: Exception) { End.BROKEN }
            if(loading==code) loading=""
            look(context); done(if(end==End.GOOD && this@VoiceModel.code==code && !ready) End.BROKEN else end)
        }
    }
    /** The person has changed their mind, so nothing half stays behind. */
    fun stop(context: Context) {
        val old=job; old?.cancel(); loading=""; val left=folder(context)
        CoroutineScope(Dispatchers.IO).launch { old?.join(); if(job===old && !ready) left.deleteRecursively() }
    }
    fun remove(context: Context) { val old=job; old?.cancel(); loading=""; Voice.release(); File(context.noBackupFilesDir,"voice").deleteRecursively(); look(context) }
    private const val HALF=".part"
    private const val SPARE=150_000_000L
    /** The part from byte [got] on. A server that starts over anyway is read past what is already here. */
    private fun reach(part: Part,got: Long): InputStream {
        val line=URL(part.from).openConnection() as HttpURLConnection
        line.connectTimeout=20_000; line.readTimeout=30_000
        val start=part.at+got
        if(start>0) line.setRequestProperty("Range","bytes=$start-${part.at+part.size-1}")
        val stream=line.inputStream
        if(start>0 && line.responseCode!=HttpURLConnection.HTTP_PARTIAL) { var left=start; while(left>0) { val n=stream.skip(left); check(n>0) { "too short" }; left-=n } }
        return stream
    }
    /** Keeps every byte that has arrived, so a broken connection goes on where it stopped. */
    internal suspend fun fetch(folder: File,wanted: List<Part>,open: (Part,Long)->InputStream,tell: (Float)->Unit={}) {
        folder.mkdirs(); val all=wanted.sumOf { it.size }.toFloat(); var before=0L
        for(part in wanted) {
            val file=File(folder,part.name); val half=File(folder,part.name+HALF)
            if(file.length()!=part.size) {
                val digest=MessageDigest.getInstance("SHA-256"); val bytes=ByteArray(1 shl 16)
                if(half.length()>part.size) half.delete()
                var got=0L
                if(half.exists()) half.inputStream().use { from -> while(true) { currentCoroutineContext().ensureActive(); val n=from.read(bytes); if(n<0) break; digest.update(bytes,0,n); got+=n } }
                if(got<part.size) open(part,got).use { from -> FileOutputStream(half,true).use { to ->
                    // Never more than the part: behind it the next one may follow in the same file.
                    while(got<part.size) { currentCoroutineContext().ensureActive(); val n=from.read(bytes,0,minOf(bytes.size.toLong(),part.size-got).toInt()); if(n<0) break
                        got+=n; digest.update(bytes,0,n); to.write(bytes,0,n); tell(((before+got)/all).coerceIn(0f,1f)) }
                } }
                check(got==part.size) { "too short" }
                if(digest.hex()!=part.sum) { half.delete(); error("wrong sum") }
                check(half.renameTo(file)) { "not moved" }
            }
            before+=part.size
        }
    }
    /** Takes the [wanted] files out of a tar.bz2 and leaves the rest. */
    internal suspend fun unpack(archive: File,wanted: List<Part>,tell: (Float)->Unit={}) {
        val left=wanted.associateBy { it.name }.toMutableMap(); val all=wanted.sumOf { it.size }.toFloat(); var done=0L
        try { BZip2CompressorInputStream(archive.inputStream().buffered(1 shl 16)).use { from ->
            val head=ByteArray(512); val bytes=ByteArray(1 shl 16)
            fun fill(n: Int): Boolean { var at=0; while(at<n) { val k=from.read(head,at,n-at); if(k<0) return false; at+=k }; return true }
            while(left.isNotEmpty() && fill(512) && head[0]!=0.toByte()) {
                fun text(at: Int,n: Int)=String(head,at,n,Charsets.US_ASCII).substringBefore('\u0000').trim()
                val size=text(124,12).toLong(8); val part=left[text(0,100).substringAfterLast('/')]?.takeIf { it.size==size }
                val half=part?.let { File(archive.parentFile,it.name+HALF) }; val to=half?.let { FileOutputStream(it) }; val digest=MessageDigest.getInstance("SHA-256")
                var rest=size
                try { while(rest>0) { currentCoroutineContext().ensureActive(); val n=from.read(bytes,0,minOf(bytes.size.toLong(),rest).toInt()); check(n>0) { "too short" }; rest-=n
                    if(to!=null) { to.write(bytes,0,n); digest.update(bytes,0,n); done+=n; tell(done/all) } } } finally { to?.close() }
                if(part!=null) { check(digest.hex()==part.sum) { "wrong sum" }; check(half!!.renameTo(File(archive.parentFile,part.name))) { "not moved" }; left.remove(part.name) }
                val pad=((512-size%512)%512).toInt(); if(pad>0) check(fill(pad)) { "too short" }
            }
        }; check(left.isEmpty()) { "not everything inside" } } catch(e: Exception) { if(e !is CancellationException) archive.delete(); throw e }
    }
    private fun MessageDigest.hex()=digest().joinToString("") { "%02x".format(java.util.Locale.ROOT,it) }
}
