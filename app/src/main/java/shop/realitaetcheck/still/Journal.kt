package shop.realitaetcheck.still

import android.app.Application
import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.compose.runtime.*
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONArray
import org.json.JSONObject
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

internal enum class Mode(val label: String) {
    GUIDED("Geführter Eintrag"), FREE("Freies Schreiben"), QUICK("Kurz innehalten"),
    /** A dream belongs to the morning it ended with. */
    DREAM("Traum")
}
/** The one clock of the app. Tests hold it still, so that every picture shows the same moment. */
internal object Clock {
    var held: java.time.LocalDateTime?=null
    fun now(): java.time.LocalDateTime=held ?: java.time.LocalDateTime.now()
    fun date(): LocalDate=now().toLocalDate()
}

/** Marks a question that Still asked in the middle of a text. */
internal const val ASKED = "› "

internal data class Note(
    val id: String = UUID.randomUUID().toString(),
    val day: String = Clock.date().toString(),
    val title: String = "",
    val body: String = "",
    val mode: Mode = Mode.FREE,
    val mood: String = "",
    val tags: String = "",
    val favorite: Boolean = false,
    val palette: Int = 0,
    val question: String = "",
    val step: Int = 0,
    val reflection: String = "",
    val completed: Boolean = false,
    val updated: Long = System.currentTimeMillis(),
    /** The mood was read from the text and may still change with it. */
    val moodRead: Boolean = false,
    /** The colour was chosen for this entry alone. */
    val ownColor: Boolean = false
) {
    val dream get() = mode==Mode.DREAM
    /** Only what the person wrote, without the questions that were asked in between. */
    val own get() = body.lineSequence().filterNot { it.startsWith(ASKED) }.joinToString("\n").trim()
    val headline get() = title.ifBlank { body.lineSequence().firstOrNull { it.isNotBlank() && !it.startsWith(ASKED) }?.trim() ?: tr(mood).ifBlank { tr("Eintrag") } }
    val hasContent get() = body.isNotBlank() || title.isNotBlank() || mood.isNotBlank()
    fun json() = JSONObject().put("id",id).put("day",day).put("title",title).put("body",body)
        .put("mode",mode.name).put("mood",mood).put("tags",tags).put("favorite",favorite)
        .put("palette",palette).put("question",question).put("step",step).put("reflection",reflection)
        .put("completed",completed).put("updated",updated).put("moodRead",moodRead).put("ownColor",ownColor)
    companion object {
        fun read(j: JSONObject): Note {
            val id = UUID.fromString(j.getString("id")).toString()
            val day = LocalDate.parse(j.getString("day")).toString()
            return Note(id,day,j.optString("title"),j.optString("body"),
                runCatching { Mode.valueOf(j.optString("mode")) }.getOrDefault(Mode.FREE),
                j.optString("mood"),j.optString("tags"),j.optBoolean("favorite"),paletteFrom(j.optInt("palette")),
                j.optString("question"),j.optInt("step").coerceAtLeast(0),j.optString("reflection"),
                j.optBoolean("completed"),j.optLong("updated"),j.optBoolean("moodRead"),j.optBoolean("ownColor"))
        }
    }
}

@Entity(tableName="sealed_entries")
internal data class SealedEntry(@PrimaryKey val id: String, val payload: ByteArray)

@Dao
internal interface JournalDao {
    @Query("SELECT * FROM sealed_entries") fun observe(): Flow<List<SealedEntry>>
    @Query("SELECT * FROM sealed_entries") suspend fun all(): List<SealedEntry>
    @Upsert suspend fun upsert(entry: SealedEntry)
    @Upsert suspend fun upsert(entries: List<SealedEntry>)
    @Query("DELETE FROM sealed_entries WHERE id = :id") suspend fun delete(id: String)
}

@Database(entities=[SealedEntry::class],version=1,exportSchema=false)
internal abstract class JournalDatabase : RoomDatabase() {
    abstract fun entries(): JournalDao
}

internal class Vault {
    private val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    private val key: SecretKey by lazy {
        synchronized(Vault::class.java) {
            store.load(null)
            (store.getKey("still.note.v1",null) as? SecretKey) ?: KeyGenerator
                .getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run {
                    init(KeyGenParameterSpec.Builder("still.note.v1",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                        .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
                    generateKey()
                }
        }
    }

    fun seal(clear: ByteArray, purpose: String): ByteArray = Cipher.getInstance("AES/GCM/NoPadding").run {
        init(Cipher.ENCRYPT_MODE,key)
        updateAAD(purpose.toByteArray())
        iv + doFinal(clear)
    }
    fun open(sealed: ByteArray, purpose: String): ByteArray = Cipher.getInstance("AES/GCM/NoPadding").run {
        require(sealed.size >= 28)
        init(Cipher.DECRYPT_MODE,key,GCMParameterSpec(128,sealed,0,12))
        updateAAD(purpose.toByteArray())
        doFinal(sealed,12,sealed.size-12)
    }
}

internal object Backup {
    private val header = "STILLBK1".toByteArray()
    private const val iterations = 600_000
    internal const val maxSize = 32 * 1024 * 1024
    private fun derive(password: CharArray,salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(password,salt,iterations,256)
        return try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            SecretKeySpec(bytes,"AES").also { bytes.fill(0) }
        } finally { spec.clearPassword() }
    }

    fun encrypt(clear: ByteArray,password: CharArray): ByteArray {
        require(password.size >= 8 && clear.size <= maxSize-52)
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val nonce = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE,derive(password,salt),GCMParameterSpec(128,nonce))
        cipher.updateAAD(header)
        return header+salt+nonce+cipher.doFinal(clear)
    }

    /** Whether a file needs a password at all. */
    fun sealed(bytes: ByteArray) = bytes.size>=header.size && header.indices.all { bytes[it]==header[it] }

    fun decrypt(bytes: ByteArray,password: CharArray): ByteArray {
        require(bytes.size in 52..maxSize)
        val data = ByteBuffer.wrap(bytes)
        val version = ByteArray(header.size).also { data.get(it) }
        require(version.contentEquals(header))
        val salt = ByteArray(16).also { data.get(it) }
        val nonce = ByteArray(12).also { data.get(it) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE,derive(password,salt),GCMParameterSpec(128,nonce))
        cipher.updateAAD(header)
        return cipher.doFinal(bytes,data.position(),data.remaining())
    }
}

internal val Context.settingsStore by preferencesDataStore("still_preferences")
internal object Preference {
    val palette = intPreferencesKey("palette")
    val reduced = booleanPreferencesKey("reduced_motion")
    val contrast = booleanPreferencesKey("contrast")
    val lock = booleanPreferencesKey("device_lock")
    val reminders = stringPreferencesKey("reminders")
    val automatic = booleanPreferencesKey("automatic_light")
    val still = booleanPreferencesKey("still_light")
    val body = intPreferencesKey("body_step")
    val grain = floatPreferencesKey("grain")
    val glass = floatPreferencesKey("glass")
    val lockAfter = intPreferencesKey("lock_after")
    /** 0 as the phone, 1 bright, 2 dark, which is how Still starts. */
    val theme = intPreferencesKey("theme")
    val language = stringPreferencesKey("language")
    /** For testing before the shop is there: off means everything is open. */
    val paywall = booleanPreferencesKey("paywall")
    val bought = booleanPreferencesKey("pro_bought")
    val welcomed = booleanPreferencesKey("welcomed")
    /** The pages that show how Still works were seen or skipped. */
    val toured = booleanPreferencesKey("toured")
    val asked = stringPreferencesKey("ai_day")
    val nudge = booleanPreferencesKey("nudge")
    /** 0 never asked, 1 the pack of the language shall be here, 2 it shall not. */
    val ear = intPreferencesKey("ear")
    val byHour = booleanPreferencesKey("start_by_hour")
    /** Shows [Demo] in place of the journal. Only in builds for testing. */
    val demo = booleanPreferencesKey("demo")
}
internal val bodySizes = listOf(16,17,18,20,23,26)
internal val bodyNames = listOf("Klein","Eher klein","Mittel","Eher groß","Groß","Sehr groß")
internal data class Options(
    val palette: Int = DEFAULT_PALETTE, val reduced: Boolean = false, val contrast: Boolean = false,
    val lock: Boolean = false, val loaded: Boolean = false,
    val automatic: Boolean = true, val still: Boolean = false, val body: Int = 2,
    val grain: Float = .6f, val glass: Float = .3f, val lockAfter: Int = 0,
    val theme: Int = 2, val language: String = "", val paywall: Boolean = false, val bought: Boolean = false,
    val welcomed: Boolean = false, val nudge: Boolean = true, val ear: Int = 0, val byHour: Boolean = true, val toured: Boolean = false
) {
    /** Free keeps everything on the device. Pro may also ask a cloud. */
    /** Whether Pro has to be bought. While testing a switch decides, in the store [SELLING] does. */
    val walled get() = if(BuildConfig.TESTER) paywall else SELLING
    val pro get() = !walled || bought
}
/** Exactly what an AI is given to read. The question before it counts the same text. */
internal fun material(notes: List<Note>) = notes.joinToString("\n\n") { "${it.day}\n${it.own.take(5500)}" }.take(24000)
internal const val AI_PER_DAY = 20
internal val MORNING_HOURS = 4..10
internal val Context.journal: JournalDatabase get() = DatabaseSingleton.get(this)
private object DatabaseSingleton {
    private var db: JournalDatabase? = null
    @Synchronized fun get(context: Context): JournalDatabase = db ?: Room.databaseBuilder(
        context.applicationContext,JournalDatabase::class.java,"still.db"
    ).build().also { db = it }
}
private const val DRAFT = "active_draft"

internal class JournalModel(private val app: Application) : AndroidViewModel(app) {
    private val vault = Vault()
    private val dao = app.journal.entries()
    private val secrets = app.getSharedPreferences("still_sealed",Context.MODE_PRIVATE)
    private val writes = kotlinx.coroutines.sync.Mutex()
    private val navigator = mutableStateOf("today")
    var page: String get() = navigator.value
        private set(value) { navigator.value = value }
    var draft by mutableStateOf<Note?>(null)
        private set
    private var cursorEntry: String? = null
    private var cursorStart: Int = 0
    private var cursorEnd: Int = 0

    fun selection(note: Note): androidx.compose.ui.text.TextRange {
        if (cursorEntry != note.id) return androidx.compose.ui.text.TextRange(note.body.length)
        return androidx.compose.ui.text.TextRange(cursorStart.coerceIn(0,note.body.length),cursorEnd.coerceIn(0,note.body.length))
    }

    fun rememberSelection(id: String,start: Int,end: Int) {
        cursorEntry = id
        cursorStart = start
        cursorEnd = end
    }
    var message by mutableStateOf("")
    var busy by mutableStateOf(false)
        private set
    var unlocked by mutableStateOf(false)
    var storageReady by mutableStateOf(false)
        private set
    var editorReturn by mutableStateOf("today")
        private set
    var personal by mutableStateOf(Personal())
        private set
    private var recovery = false
    private var needsSave = false
    private var aiJob: Job? = null
    var waiting by mutableStateOf(false)
        private set
    /** The last thing an AI has said, so it can be reported. It is not kept. */
    var aiSaid by mutableStateOf("")
        private set
    var retrospectives by mutableStateOf<Map<String,String>>(emptyMap())
        private set
    /** The journal has been read once. Before that nobody can tell an empty one from a slow one. */
    var entriesReady by mutableStateOf(false)
        private set
    /** Shows the welcome again, from the settings. */
    var welcoming by mutableStateOf(false)
    /** Shows how Still is used, after the welcome and from the settings. */
    var touring by mutableStateOf(false)
    /** Set when the welcome ends with the first sentence. Holds the mood that was chosen there, or nothing. */
    var firstWords: String?=null
    /** The first page has been chosen. Counts up when somebody comes back after a while. */
    var arrivals by mutableIntStateOf(0)
    private var seen = emptyList<Note>()
    /** Mornings begin with the dream, until it is written down. The rest of the day belongs to the journal. */
    fun doorway(now: LocalDateTime = Clock.now()) = if (options.value.byHour && options.value.welcomed && now.hour in MORNING_HOURS &&
        seen.none { it.dream && it.completed && it.day == now.toLocalDate().toString() }) "dreams" else "today"
    fun arrive(called: Boolean) { if (page != "write" && page != "settings") page = if (called) "today" else doorway(); arrivals++ }
    var connectionStatus by mutableStateOf("")
        private set
    var ai by mutableStateOf(ProviderSettings())
        private set

    /** What the pages show: the real journal, or the invented one of the demo. Null until that is known, so neither flashes up in place of the other. */
    private class Shown(val notes: List<Note>?)
    private val stage = MutableStateFlow<Shown?>(null)
    private val latest = compareByDescending<Note> { it.day }.thenByDescending { it.updated }
    /** While the demo is on, nothing that is sealed on the device is read or changed, except the way to the AI. */
    private val staged get() = stage.value?.notes != null
    private val props = java.util.concurrent.ConcurrentHashMap<String,String>()
    var demo by mutableStateOf(false)
        private set
    private fun play(on: Boolean,own: Personal) {
        props.clear()
        if (on) { props["personal"] = own.json().toString(); props["retrospectives"] = JSONObject(Demo.reviews(Clock.date())).toString() }
        stage.value = Shown(if(on) Demo.notes(Clock.date()).sortedWith(latest) else null)
        demo = on
    }
    /** Changes the invented journal. False when the real one is shown. */
    private fun played(change: (List<Note>)->List<Note>): Boolean {
        if (!staged) return false
        stage.update { s -> Shown(s?.notes?.let(change)?.sortedWith(latest)) }
        return true
    }
    /** Turns the demo on or off. The real journal stays sealed where it is and is simply shown again afterwards. */
    fun demo(on: Boolean) {
        if (busy || !storageReady || on == demo || !BuildConfig.TESTER) return
        busy = true
        stopAi()
        viewModelScope.launch {
            // Whatever is still being written gets written first, into the journal it belongs to.
            writes.lock()
            try {
                app.settingsStore.edit { it[Preference.demo]=on }
                play(on,personal)
                draft = null; needsSave = false; recovery = false
                recall()
                message = if(on) tr("Demo-Modus ist an. Deine eigenen Einträge kommen zurück, sobald du ihn ausschaltest.") else tr("Demo-Modus ist aus. Deine eigenen Einträge sind wieder da.")
            } catch(e: CancellationException) { throw e }
            catch (_: Exception) { message = tr("Der Demo-Modus ließ sich nicht umschalten.") }
            finally { busy = false; writes.unlock() }
        }
    }

    val options = app.settingsStore.data.map {
        Options(it[Preference.palette]?:DEFAULT_PALETTE,it[Preference.reduced]?:false,it[Preference.contrast]?:false,it[Preference.lock]?:false,true,
            // Whoever picked a palette before 2.0 keeps it until they choose otherwise.
            it[Preference.automatic]?:(it[Preference.palette]==null),it[Preference.still]?:false,(it[Preference.body]?:2).coerceIn(bodySizes.indices),
            (it[Preference.grain]?:.6f).coerceIn(0f,1f),(it[Preference.glass]?:.3f).coerceIn(0f,1f),it[Preference.lockAfter]?:0,
            (it[Preference.theme]?:2).coerceIn(0,2),it[Preference.language].orEmpty(),it[Preference.paywall]?:false,it[Preference.bought]?:false,
            it[Preference.welcomed]?:false,it[Preference.nudge]?:true,it[Preference.ear]?:0,it[Preference.byHour]?:true,it[Preference.toured]?:false)
    }.stateIn(viewModelScope,SharingStarted.Eagerly,Options())

    /** Everything that is kept, dreams included. */
    private val all = combine(dao.observe().map { rows ->
        rows.map { Note.read(JSONObject(vault.open(it.payload,"entry:${it.id}").decodeToString())) }.sortedWith(latest)
    }.flowOn(Dispatchers.IO).catch { message = tr("Das Journal konnte nicht geöffnet werden.") },stage.filterNotNull()) { real,shown -> shown.notes ?: real }
        .onEach { seen = it; entriesReady = true }
        .stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val entries = all.map { rows -> rows.filterNot(Note::dream) }.stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())
    val dreams = all.map { rows -> rows.filter(Note::dream) }.stateIn(viewModelScope,SharingStarted.Eagerly,emptyList())

    init {
        viewModelScope.launch {
            try {
                val on = BuildConfig.TESTER && runCatching { app.settingsStore.data.first()[Preference.demo] }.getOrNull() == true
                if (on) play(true,runCatching { withContext(Dispatchers.IO) { readPersonal() } }.getOrDefault(Personal())) else stage.value = Shown(null)
                recall()
                storageReady = true
            } catch (_: Exception) { message = tr("Der lokale Speicher konnte nicht geöffnet werden.") }
        }
    }
    private suspend fun recall() {
        personal = withContext(Dispatchers.IO) { readPersonal() }
        val restored = withContext(Dispatchers.IO) {
            readSecret(DRAFT)?.let { Note.read(JSONObject(it)) } to
                (readSecret("provider")?.let { ProviderSettings.read(JSONObject(it)) } ?: ProviderSettings())
        }
        draft = restored.first
        ai = restored.second
        retrospectives = withContext(Dispatchers.IO) { readRetrospectives() }
        recovery = draft != null
        needsSave = recovery
    }

    private fun readSecret(name: String): String? = if (staged && name != "provider") props[name] else secrets.getString(name,null)?.let {
        vault.open(android.util.Base64.decode(it,android.util.Base64.NO_WRAP),name).decodeToString()
    }
    private fun setSecret(name: String,value: String?): Boolean {
        if (staged && name != "provider") { if (value == null) props.remove(name) else props[name] = value; return true }
        val edit = secrets.edit()
        if (value == null) edit.remove(name) else edit.putString(name,android.util.Base64.encodeToString(
            vault.seal(value.toByteArray(),name),android.util.Base64.NO_WRAP))
        return edit.commit()
    }

    fun <T> option(key: Preferences.Key<T>,value: T) {
        viewModelScope.launch { app.settingsStore.edit { it[key]=value } }
    }

    fun navigate(target: String) {
        if (page == "write" && target != "write" && needsSave) { save(false,target); return }
        page = target
        stopAi()
    }

    fun start(mode: Mode,palette: Int, question: String,existing: Note? = null,day: LocalDate = Clock.date()) {
        if (!storageReady || busy) return
        val old = draft
        if (needsSave && old != null && old.id != existing?.id && (!recovery || existing != null || old.day != day.toString() || old.dream != (mode==Mode.DREAM))) {
            save(false,page) { start(mode,palette,question,existing,day) }
            return
        }
        stopAi()
        editorReturn = if (page == "write" || page == "settings") "today" else page
        if (!recovery || old == null || existing != null && old.id != existing.id || existing == null && (old.day != day.toString() || old.dream != (mode==Mode.DREAM))) {
            draft = existing ?: Note(day=day.toString(),mode=mode,palette=palette,question=if(mode == Mode.FREE) "" else question)
            needsSave = false
        }
        recovery = false
        page = "write"
    }

    private var draftWrite: Job? = null
    fun edit(transform: (Note) -> Note) {
        val current = draft ?: return
        if (busy) return
        val changed = transform(current).copy(updated=System.currentTimeMillis())
        if (changed == current) return
        draft = changed
        needsSave = true
        draftWrite = viewModelScope.launch {
            writes.lock()
            try { withContext(Dispatchers.IO) { check(setSecret(DRAFT,changed.json().toString())) } }
            catch (_: Exception) { message = tr("Der Entwurf konnte nicht gesichert werden.") }
            finally { writes.unlock() }
        }
    }

    fun save(completed: Boolean,target: String = editorReturn,after: (() -> Unit)? = null) {
        if (busy) return
        val current = draft ?: return
        if (!needsSave && !completed) { page=target; return }
        busy = true
        stopAi()
        viewModelScope.launch {
            writes.lock()
            try {
                withContext(Dispatchers.IO) {
                    if (current.hasContent) {
                        val note = current.copy(completed=current.completed || completed)
                        if (!played { all -> all.filter { it.id != note.id }+note }) dao.upsert(encrypt(note))
                    }
                    check(setSecret(DRAFT,null))
                }
                needsSave = false
                recovery = false
                draft=null
                page=target
                if (staged && current.hasContent) message = tr("Demo-Modus: Dieser Eintrag wird nicht behalten.")
                else if (completed) message = kept(current,entries.value.isEmpty())
                busy = false
                after?.invoke()
            } catch (_: Exception) { message=tr("Speichern fehlgeschlagen. Dein Entwurf bleibt geöffnet.") }
            finally { busy=false; writes.unlock() }
        }
    }

    private fun encrypt(note: Note) = SealedEntry(note.id,vault.seal(note.json().toString().toByteArray(),"entry:${note.id}"))

    fun updateEntry(note: Note) {
        if (played { all -> all.map { if(it.id == note.id) note else it } }) return
        viewModelScope.launch {
            try { withContext(Dispatchers.IO) { dao.upsert(encrypt(note)) } }
            catch (_: Exception) { message=tr("Änderung konnte nicht gespeichert werden.") }
        }
    }

    fun delete(note: Note) {
        viewModelScope.launch {
            writes.lock()
            try {
                withContext(Dispatchers.IO) {
                    if (draft?.id == note.id) check(setSecret(DRAFT,null))
                    if (!played { all -> all.filter { it.id != note.id } }) dao.delete(note.id)
                }
                if(draft?.id == note.id) { draft=null; needsSave=false; recovery=false }
                message = if(note.dream) tr("Traum gelöscht") else tr("Eintrag gelöscht")
            } catch (_: Exception) { message=tr("Löschen fehlgeschlagen.") }
            finally { writes.unlock() }
        }
    }

    private fun readPersonal() = readSecret("personal")?.let { Personal.read(JSONObject(it)) } ?: Personal()
    fun change(transform: (Personal)->Personal) {
        val next = transform(personal)
        if (next == personal) return
        personal = next
        viewModelScope.launch {
            writes.lock()
            try { withContext(Dispatchers.IO) { check(setSecret("personal",next.json().toString())) } }
            catch (_: Exception) { message = tr("Einstellungen konnten nicht gespeichert werden.") }
            finally { writes.unlock() }
        }
    }

    fun saveProvider(settings: ProviderSettings) {
        viewModelScope.launch { if(!keepProvider(settings)) message = tr("Einstellungen konnten nicht gespeichert werden.") }
    }
    private suspend fun keepProvider(settings: ProviderSettings) = try {
        withContext(Dispatchers.IO) { check(setSecret("provider",settings.json().toString())) }
        ai = settings; true
    } catch(e: CancellationException) { throw e } catch (_: Exception) { false }

    /** Tries the way to the AI with an invented sentence and keeps it only if it works. */
    fun connectProvider(settings: ProviderSettings) {
        if (waiting) return
        connectionStatus = tr("Verbindung wird geprüft …")
        aiJob = viewModelScope.launch {
            try {
                waiting = true
                callProvider(settings,"Antworte kurz auf diese Testfrage: Welche Farbe hat das Beispielwort Blau?")
                connectionStatus = if(keepProvider(settings)) tr("Verbunden. Alles bereit.") else tr("Einstellungen konnten nicht gespeichert werden.")
            } catch (e: CancellationException) { connectionStatus=tr("Prüfung abgebrochen"); throw e }
            catch (e: Exception) { connectionStatus = providerError(e) }
            finally { waiting = false }
        }
    }

    fun reflect(action: String, notes: List<Note> = emptyList(),retrospectiveKey: String = "") {
        if (waiting) return
        val current = draft
        if (action == "next" && current != null) {
            if (current.body.isBlank()) edit { it.copy(question=(if(it.dream) dreamStarts else personal.questions()).map { q -> tr(q) }.filter { q -> q!=it.question }.ifEmpty { questions.map { q -> tr(q) } }.random(),step=it.step+1) }
            else ask(nextFollowUp(current))
            return
        }
        if (!ai.enabled || !options.value.pro) return
        val settings = ai
        val source = if (action == "retrospective") notes else listOfNotNull(current)
        val prior = if (settings.history && action != "retrospective") (if(current?.dream==true) dreams else entries).value.filter { it.id != current?.id }.take(4) else emptyList()
        val material = material((source+prior).distinctBy { it.id })
        if (material.isBlank()) return
        val task = when(action) {
            "deeper" -> "Stelle genau eine kurze, konkrete Rückfrage zum jüngsten Text. Sprich die Person mit du an."
            "title" -> "Schlage genau einen schlichten, kurzen Titel vor. Gib nur den Titel aus."
            "summary" -> "Fasse den heutigen Eintrag in höchstens drei kurzen Sätzen zusammen."
            else -> "Schreibe einen knappen Rückblick. Nenne belegte Momente, Aktivitäten und gegebenenfalls wiederkehrende Themen. Erfinde keine Details."
        }
        aiJob = viewModelScope.launch {
            try {
                waiting = true
                if (!mayAsk()) { message = tr("Für heute sind deine %s KI-Anfragen aufgebraucht. Morgen geht es weiter.",AI_PER_DAY); return@launch }
                val response = callProvider(settings,reflectionPrompt(task,material))
                aiSaid = if(action=="deeper") response.lineSequence().first { it.isNotBlank() }.trim().take(240) else response
                when(action) {
                    "deeper" -> ask(aiSaid)
                    "title" -> edit { it.copy(title=response.lineSequence().first().trim('"','„','“').take(100)) }
                    "summary" -> edit { it.copy(reflection=response.take(1500)) }
                    else -> {
                        val updated = withContext(Dispatchers.IO) {
                            val all = readRetrospectives().toMutableMap()
                            all[retrospectiveKey] = response
                            check(setSecret("retrospectives",JSONObject(all).toString()))
                            all.toMap()
                        }
                        retrospectives = updated
                    }
                }
            } catch(e: CancellationException) { throw e }
            catch(e: Exception) { message=providerError(e) }
            finally { waiting=false }
        }
    }

    /** What Still would ask next about this text. It changes with every step and every entry. */
    fun nextFollowUp(note: Note,further: Int = 0) = tr(if(note.dream) dreamFollowUp(note.step+further,note.id.hashCode()) else localFollowUp(note.own,note.step+further,note.id.hashCode()))
    /** Fetches the pack of the language that is set, where the person wants one and the way there costs nothing. */
    fun tuneVoice() {
        VoiceModel.look(app)
        if (!options.value.loaded || !Voice.supported(app)) return
        if (VoiceModel.upgraded && options.value.ear == 0) option(Preference.ear,1)
        else if (options.value.ear == 1 && !VoiceModel.ready && VoiceModel.free(app)) VoiceModel.load(app,viewModelScope) {}
    }
    fun loadVoice(done: ()->Unit = {}) { option(Preference.ear,1); fetchVoice(done) }
    private fun fetchVoice(done: ()->Unit) = VoiceModel.load(app,viewModelScope) { end -> when(end) {
        VoiceModel.End.GOOD -> done()
        VoiceModel.End.FULL -> message = tr("Für das Sprachpaket ist nicht genug Speicher frei.")
        VoiceModel.End.BROKEN -> message = tr("Das Laden wurde unterbrochen. Beim nächsten Versuch geht es dort weiter.")
    } }
    fun stopVoice() { option(Preference.ear,2); VoiceModel.stop(app) }
    fun removeVoice() { option(Preference.ear,2); VoiceModel.remove(app) }
    /** Sets a question under what is already written. The person's own words above it stay as they are. */
    fun ask(question: String) = edit { it.copy(body=(if(it.body.isBlank()) "" else it.body.trimEnd()+"\n\n")+ASKED+question+"\n",step=it.step+1) }
    /** Counts the requests of a day, so no cloud ever gets expensive by accident. */
    private suspend fun mayAsk(): Boolean {
        val today = Clock.date().toString(); var free = false
        app.settingsStore.edit { p ->
            val used = p[Preference.asked]?.split('|')?.takeIf { it.size==2 && it[0]==today }?.get(1)?.toIntOrNull() ?: 0
            free = used < AI_PER_DAY
            if (free) p[Preference.asked] = "$today|${used+1}"
        }
        return free
    }
    /** A reading of one kept dream, only when asked for and only with that dream. */
    fun interpret(note: Note) {
        if(waiting || !ai.enabled || !options.value.pro) return
        val settings = ai
        val prior = if(settings.history) dreams.value.filter { it.id!=note.id }.take(4) else emptyList()
        val material = material(listOf(note)+prior)
        aiJob = viewModelScope.launch {
            try {
                waiting = true
                if(!mayAsk()) { message = tr("Für heute sind deine %s KI-Anfragen aufgebraucht. Morgen geht es weiter.",AI_PER_DAY); return@launch }
                val response = callProvider(settings,reflectionPrompt(DREAM_TASK,material)).take(1500)
                aiSaid = response
                updateEntry((dreams.value.firstOrNull { it.id==note.id } ?: return@launch).copy(reflection=response,updated=System.currentTimeMillis()))
            } catch(e: CancellationException) { throw e }
            catch(e: Exception) { message=providerError(e) }
            finally { waiting=false }
        }
    }

    fun forgetRetrospective(key: String) { viewModelScope.launch {
        retrospectives = withContext(Dispatchers.IO) { val left=readRetrospectives()-key; check(setSecret("retrospectives",JSONObject(left).toString())); left }
    } }
    fun stopAi() { aiJob?.cancel(); aiJob=null; waiting=false }
    private fun readRetrospectives(): Map<String,String> {
        val history = readSecret("retrospectives")?.let(::JSONObject) ?: return emptyMap()
        return history.keys().asSequence().associateWith { history.getString(it) }
    }

    /** Everything in one file. With a [password] only Still can open it, without one every browser can. */
    suspend fun export(password: CharArray?): ByteArray = withContext(Dispatchers.IO) {
        check(!staged)
        val rows = dao.all().map { Note.read(JSONObject(vault.open(it.payload,"entry:${it.id}").decodeToString())) }.toMutableList()
        readSecret(DRAFT)?.let { Note.read(JSONObject(it)) }?.takeIf { it.hasContent }?.let { live ->
            rows.removeAll { it.id == live.id }
            rows.add(live)
        }
        val ordered = rows.sortedWith(compareBy<Note> { it.day }.thenBy { it.updated })
        val history = readRetrospectives()
        val own = readPersonal()
        val json = JSONObject().put("version",1).put("entries",JSONArray().apply { ordered.forEach { put(it.json()) } })
            .put("retrospectives",JSONObject(history)).put("personal",own.json()).toString()
        if(password!=null) Backup.encrypt(json.toByteArray(),password) else Keepsake.page(ordered,own,history,json,Clock.date()).toByteArray()
    }

    suspend fun restore(bytes: ByteArray,password: CharArray): Int {
        check(!staged)
        val restored = withContext(Dispatchers.IO) {
            val raw = if(Backup.sealed(bytes)) Backup.decrypt(bytes,password) else Keepsake.data(bytes).toByteArray()
            try {
                val json = JSONObject(raw.decodeToString())
                require(json.getInt("version")==1)
                val array = json.getJSONArray("entries")
                val notes = List(array.length()) { Note.read(array.getJSONObject(it)) }.distinctBy { it.id }
                val history = readRetrospectives().toMutableMap()
                json.optJSONObject("retrospectives")?.let { imported ->
                    imported.keys().forEach { key -> history.putIfAbsent(key,imported.getString(key)) }
                }
                val count = app.journal.withTransaction {
                    val existing = dao.all().associate { it.id to Note.read(JSONObject(vault.open(it.payload,"entry:${it.id}").decodeToString())).updated }
                    val accepted = notes.filter { (existing[it.id] ?: Long.MIN_VALUE) < it.updated }
                    dao.upsert(accepted.map(::encrypt))
                    accepted.size
                }
                check(setSecret("retrospectives",JSONObject(history).toString()))
                // Restored questions and mood names only fill an untouched set, they never replace one.
                json.optJSONObject("personal")?.let { if(readPersonal()==Personal()) check(setSecret("personal",Personal.read(it).json().toString())) }
                count to history.toMap()
            } finally { raw.fill(0) }
        }
        retrospectives = restored.second
        personal = withContext(Dispatchers.IO) { readPersonal() }
        return restored.first
    }
}
