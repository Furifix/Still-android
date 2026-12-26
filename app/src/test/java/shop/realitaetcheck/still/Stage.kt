package shop.realitaetcheck.still

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.*
import androidx.activity.ComponentActivity
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.rules.ActivityScenarioRule
import kotlinx.coroutines.runBlocking
import org.robolectric.Shadows
import org.robolectric.RuntimeEnvironment
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowSpeechRecognizer
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.security.*
import java.security.Provider as SecurityProvider
import java.security.cert.Certificate
import java.security.spec.AlgorithmParameterSpec
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.*
import javax.crypto.*
import javax.crypto.spec.SecretKeySpec

/** Stands in for the phone's key store, in memory. */
internal class MemoryKeys: SecurityProvider("AndroidKeyStore",1.0,"test") {
    init { put("KeyStore.AndroidKeyStore",Store::class.java.name); put("KeyGenerator.AES",Maker::class.java.name) }
    companion object { val keys=HashMap<String,Key>(); fun install() { if(Security.getProvider("AndroidKeyStore")==null) Security.addProvider(MemoryKeys()) } }
    class Maker: KeyGeneratorSpi() {
        private var name=""
        override fun engineInit(random: SecureRandom?) = Unit
        override fun engineInit(params: AlgorithmParameterSpec?,random: SecureRandom?) { name=(params as android.security.keystore.KeyGenParameterSpec).keystoreAlias }
        override fun engineInit(size: Int,random: SecureRandom?) = Unit
        override fun engineGenerateKey(): SecretKey=SecretKeySpec(ByteArray(32).also { SecureRandom().nextBytes(it) },"AES").also { keys[name]=it }
    }
    class Store: KeyStoreSpi() {
        override fun engineGetKey(alias: String,password: CharArray?)=keys[alias]
        override fun engineLoad(stream: InputStream?,password: CharArray?) = Unit
        override fun engineContainsAlias(alias: String)=alias in keys
        override fun engineAliases(): Enumeration<String> = Collections.enumeration(keys.keys)
        override fun engineSize()=keys.size
        override fun engineIsKeyEntry(alias: String)=alias in keys
        override fun engineIsCertificateEntry(alias: String)=false
        override fun engineGetCertificate(alias: String?): Certificate?=null
        override fun engineGetCertificateChain(alias: String?): Array<Certificate>?=null
        override fun engineGetCertificateAlias(cert: Certificate?): String?=null
        override fun engineGetCreationDate(alias: String?)=Date()
        override fun engineDeleteEntry(alias: String) { keys.remove(alias) }
        override fun engineSetKeyEntry(alias: String,key: Key,password: CharArray?,chain: Array<out Certificate>?) { keys[alias]=key }
        override fun engineSetKeyEntry(alias: String,key: ByteArray?,chain: Array<out Certificate>?) = Unit
        override fun engineSetCertificateEntry(alias: String?,cert: Certificate?) = Unit
        override fun engineStore(stream: OutputStream?,password: CharArray?) = Unit
    }
}

/** An invented December. Nobody wrote any of this. */
internal object Sample {
    val now: LocalDateTime=LocalDateTime.of(2026,12,25,18,20)
    private fun note(day: String,mood: String,title: String,body: String,tags: String="",favorite: Boolean=false,question: String="",mode: Mode=Mode.GUIDED)=
        Note(UUID.nameUUIDFromBytes(day.toByteArray()).toString(),day,title,body,mode,mood,tags,favorite,0,question,0,"",true,1_700_000_000_000L+LocalDate.parse(day).toEpochDay())
    val notes=listOf(
        note("2026-12-24","Ruhig","Das Licht auf der Brücke","Der Weg zurück über die Brücke. Es war schon dunkel, und das Wasser hat die Lichter von drüben ganz ruhig gehalten.\n\nIch hatte eigentlich keine Zeit dafür. Genau deshalb ist es hängen geblieben, glaube ich. Zehn Minuten, in denen niemand etwas von mir wollte.\n\nMorgen nehme ich wieder den langen Weg.","Spaziergang, Abend",true,"Wann hast du heute kurz aufgeatmet?"),
        note("2026-12-22","Leicht","Lea ruft an","Fast eine Stunde. Am Ende haben wir beide vergessen, warum sie eigentlich angerufen hatte. Sie zieht im März nach Bremen, und zum ersten Mal klang das nicht nach weit weg.","Spaziergang, Lea"),
        note("2026-12-21","Wach","Montag, trotzdem gut","Früh raus, Kaffee im Stehen, und dann lief die Präsentation einfach. Auf dem Heimweg zwei Stationen früher ausgestiegen.","Arbeit, Spaziergang, Abend"),
        note("2026-12-19","Leicht","","Plätzchen mit Jonas. Drei Bleche, ein verbranntes, und Mehl bis in den Flur."),
        note("2026-12-18","Schwer","Zu lange wach","Um drei noch die Decke angeschaut. Es ist nichts passiert, es war nur alles gleichzeitig da.","Schlaf"),
        note("2026-12-16","Wach","Neue Laufschuhe","Sechs Kilometer am Kanal, die letzten zwei ohne auf die Uhr zu schauen."),
        note("2026-12-15","Gemischt","","Papa am Telefon. Er sagt, es geht ihm gut, und erzählt dann zwanzig Minuten vom Arzt.","Familie"),
        note("2026-12-13","Leicht","Dritter Advent","Alle an einem Tisch, sogar Mehmet. Der Baum steht schief und bleibt so."),
        note("2026-12-12","Ruhig","","Den ganzen Nachmittag gelesen, bis das Licht weg war."),
        note("2026-12-10","Unruhig","Donnerstag","Zu viele Fenster offen, am Rechner und im Kopf."),
        note("2026-12-09","Leicht","","Schnee auf dem Balkon, vier Minuten lang."),
        note("2026-12-08","Wach","Die Idee mit dem Regal","Nachts noch gezeichnet. Morgen im Baumarkt fragen."),
        note("2026-12-06","Ruhig","Nikolaus","Schokolade im Stiefel, wie früher."),
        note("2026-12-05","Schwer","","Heute ging wenig."),
        note("2026-12-04","Gemischt","Weihnachtsfeier","Gute Gespräche, schlechtes Karaoke, der letzte Zug."),
        note("2026-12-02","Leicht","","Der Bäcker kennt jetzt meinen Namen."),
        note("2026-12-01","Ruhig","Erstes Türchen","Kerze an, Handy aus."),
        note("2026-11-28","Wach","Umzugskartons","Vierzehn Stück, alle beschriftet."),
        note("2026-11-20","Ruhig","","Nebel bis mittags."),
        note("2025-12-25","Ruhig","Der erste Schnee, und keiner wollte rein","Wir standen eine halbe Stunde auf dem Hof. Omas Handschuhe waren mir zu klein.","Familie")
    )
    fun plant(personal: Personal?=null,draft: Note?=null,entries: List<Note> = notes) {
        val app=ApplicationProvider.getApplicationContext<Application>()
        val vault=Vault()
        runBlocking { app.journal.entries().all().forEach { app.journal.entries().delete(it.id) }; app.journal.entries().upsert(entries.map { SealedEntry(it.id,vault.seal(it.json().toString().toByteArray(),"entry:${it.id}")) }) }
        val edit=app.getSharedPreferences("still_sealed",0).edit().clear()
        fun put(name: String,value: String)=edit.putString(name,android.util.Base64.encodeToString(vault.seal(value.toByteArray(),name),android.util.Base64.NO_WRAP))
        personal?.let { put("personal",it.json().toString()) }
        draft?.let { put("active_draft",it.json().toString()) }
        edit.commit()
    }
}

/** Runs the real app, without a phone. Time only moves when a test says so. */
internal class Stage(val rule: AndroidComposeTestRule<ActivityScenarioRule<ComponentActivity>,ComponentActivity>) {
    lateinit var vm: JournalModel
    val shortcuts=Shortcuts()
    fun start(font: Float=1f,bright: Boolean=false,language: String="de",welcomed: Boolean=true,now: LocalDateTime=Sample.now,setup: (JournalModel)->Unit={}): Stage {
        Theme.held=!bright
        RuntimeEnvironment.setFontScale(font)
        runCatching { androidx.work.WorkManager.initialize(ApplicationProvider.getApplicationContext(),androidx.work.Configuration.Builder().build()) }
        Clock.held=now
        rule.mainClock.autoAdvance=false
        vm=JournalModel(ApplicationProvider.getApplicationContext())
        // Storage works on its own threads. Wait for it, not for a guessed time.
        val end=System.currentTimeMillis()+20_000
        while((!vm.storageReady || !vm.options.value.loaded) && System.currentTimeMillis()<end) { ShadowLooper.idleMainLooper(); Thread.sleep(10) }
        // The settings outlive a test. A lock left on by one would hide the app from all that follow.
        vm.option(Preference.lock,false); vm.option(Preference.language,language); vm.option(Preference.welcomed,welcomed); vm.option(Preference.toured,welcomed); vm.option(Preference.theme,if(bright) 1 else 2); setup(vm)
        while((vm.options.value.language!=language || vm.options.value.welcomed!=welcomed || vm.options.value.toured!=welcomed || vm.options.value.theme!=(if(bright) 1 else 2) || !vm.entriesReady) && System.currentTimeMillis()<end) { ShadowLooper.idleMainLooper(); Thread.sleep(10) }
        settle()
        rule.setContent { StillApp(vm,0,shortcuts,{}) }
        bars()
        // Long enough for the light to come up and the question to rise.
        run(2400)
        return this
    }
    private val px get()=rule.activity.resources.displayMetrics.density
    /** Robolectric has no system bars. The app gets the room they take on a phone, and the pictures show where they are. */
    private var bars=intArrayOf(0,0,0)
    private fun bars() {
        val c=rule.activity.resources.configuration; val low=c.screenHeightDp<480
        bars=if(low) intArrayOf(24,24,44) else if(c.screenWidthDp>=600) intArrayOf(24,24,0) else intArrayOf(36,24,0)
        val (top,bottom,left)=bars.map { (it*px).toInt() }
        val insets=android.view.WindowInsets.Builder()
            .setInsets(android.view.WindowInsets.Type.statusBars(),android.graphics.Insets.of(0,top,0,0))
            .setInsets(android.view.WindowInsets.Type.navigationBars(),android.graphics.Insets.of(0,0,0,bottom))
            .setInsets(android.view.WindowInsets.Type.displayCutout(),android.graphics.Insets.of(left,if(left>0) 0 else top,0,0)).build()
        rule.runOnUiThread { rule.activity.window.decorView.dispatchApplyWindowInsets(insets) }
        settle()
    }
    private fun paintBars(image: Bitmap) {
        val ink=if(android.graphics.Color.luminance(image.getPixel(2,2))>.5f) 0xFF241512.toInt() else -1
        val c=android.graphics.Canvas(image); val p=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color=ink; textSize=14*px; typeface=android.graphics.Typeface.DEFAULT_BOLD }
        c.drawText("18:20",(24+bars[2])*px,(bars[0]/2f+5)*px,p)
        val w=image.width; c.drawRoundRect(w-46*px,(bars[0]/2f-5)*px,w-24*px,(bars[0]/2f+5)*px,3*px,3*px,p)
        if(bars[0]==36) { p.color=0xFF1A1A1A.toInt(); c.drawCircle(w/2f,18*px,11*px,p); p.color=ink }
        val h=image.height; c.drawRoundRect(w/2f-54*px,h-13*px,w/2f+54*px,h-9*px,2*px,2*px,p)
    }
    fun settle() { repeat(12) { ShadowLooper.idleMainLooper(); Thread.sleep(8) } }
    fun run(ms: Long) { settle(); var left=ms; while(left>0) { rule.mainClock.advanceTimeBy(minOf(64,left)); left-=64 }; settle(); rule.mainClock.advanceTimeByFrame() }
    fun shot(name: String,clean: Boolean=false) {
        val window=rule.activity.window; val view=window.decorView
        val image=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
        // No frame is drawn while the clock runs here. The first copy draws what has piled up, the second one is what a phone shows.
        var result=-1
        repeat(2) {
            result=-1
            android.view.PixelCopy.request(window,image,{ result=it },android.os.Handler(android.os.Looper.getMainLooper()))
            repeat(20) { if(result<0) { ShadowLooper.idleMainLooper(); Thread.sleep(5) } }
        }
        check(result==android.view.PixelCopy.SUCCESS) { "no picture: $result" }
        if(!clean) paintBars(image)
        val dir=File(System.getProperty("still.shots") ?: "build/shots").apply { mkdirs() }
        File(dir,"$name.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    fun tap(label: String,run: Long=900) { rule.onAllNodes(hasContentDescription(label) or hasText(label)).filter(hasClickAction()).onFirst().performSemanticsActionClick(); run(run) }
    private fun SemanticsNodeInteraction.performSemanticsActionClick()=performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.OnClick)
    fun says(label: String)=rule.onAllNodes(hasContentDescription(label) or hasText(label)).fetchSemanticsNodes().isNotEmpty()
    fun touch(label: String,after: Long=700,gesture: TouchInjectionScope.()->Unit) { rule.onAllNodes(hasContentDescription(label,substring=true) or hasText(label,substring=true)).onFirst().performTouchInput(gesture); run(after) }
    fun write(text: String) { rule.onNode(hasSetTextAction()).performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetText) { it(androidx.compose.ui.text.AnnotatedString(text)) }; run(1500) }
    /** The recogniser of the phone, played by the test. */
    fun hear(text: String?,level: Float=7f) {
        val shadow=Shadows.shadowOf(ShadowSpeechRecognizer.getLatestSpeechRecognizer())
        shadow.triggerOnRmsChanged(level)
        if(text!=null) shadow.triggerOnPartialResults(android.os.Bundle().apply { putStringArrayList(android.speech.SpeechRecognizer.RESULTS_RECOGNITION,arrayListOf(text)) })
        settle()
    }
    fun microphone() {
        Shadows.shadowOf(ApplicationProvider.getApplicationContext<Application>()).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        ShadowSpeechRecognizer.setIsOnDeviceRecognitionAvailable(true)
    }
    private fun event(progress: Float)=androidx.activity.BackEventCompat(8f,400f,progress,androidx.activity.BackEventCompat.EDGE_LEFT)
    fun backTo(progress: Float) { rule.activity.onBackPressedDispatcher.dispatchOnBackStarted(event(0f)); settle(); for(i in 1..5) { rule.activity.onBackPressedDispatcher.dispatchOnBackProgressed(event(progress*i/5)); settle(); rule.mainClock.advanceTimeByFrame() } }
    fun backCancel() { rule.activity.onBackPressedDispatcher.dispatchOnBackCancelled(); run(900) }
    fun back(run: Long=1200) { rule.activity.onBackPressedDispatcher.onBackPressed(); run(run) }
    fun scrollEnd() { rule.onAllNodes(hasScrollAction()).fetchSemanticsNodes(); repeat(3) { rule.onAllNodes(isRoot()).onFirst().performTouchInput { swipeUp(bottom-height*.3f,top+height*.12f,120) }; run(500) } }
}
