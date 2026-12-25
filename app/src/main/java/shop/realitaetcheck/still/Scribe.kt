package shop.realitaetcheck.still

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.*
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.core.content.ContextCompat

/** The text under the hand: typed or spoken, always inserted at the cursor. */
@Stable internal class Scribe(private val context: Context,private val vm: JournalModel) {
    val speech=SpeechInput(context.applicationContext)
    var input by mutableStateOf(TextFieldValue())
        private set
    private var id=""
    var remote by mutableStateOf(false)
        private set
    var requestPermission: ()->Unit={}
    var disclose: ()->Unit={}
    /** Offers Still's own ear once. Afterwards the phone's own recogniser is good enough until somebody wants it. */
    var offer: ()->Unit={}
    var offered=false
    var hush: ()->Unit={}
    /** Set between asking for the editor with voice and the editor being there. */
    var speakSoon by mutableStateOf(false)
    val recording get()=speech.active || speech.finishing

    fun sync(note: Note) {
        if(note.id!=id) { id=note.id; input=TextFieldValue(note.body,vm.selection(note)) }
        else if(note.body!=input.text) input=TextFieldValue(note.body,TextRange(note.body.length))
    }
    fun type(value: TextFieldValue) {
        val changed=value.text!=input.text
        input=value
        vm.rememberSelection(id,value.selection.start,value.selection.end)
        if(changed) vm.edit { it.copy(body=value.text) }
    }
    /** Without the sounds of thinking and with the person's own words spelled their way. */
    fun tidied(raw: String)=Tidy.clean(raw,vm.personal.words,vm.personal.tidy)
    fun insert(said: String) {
        val raw=tidied(said)
        if(raw.isBlank()) return
        val from=input.selection.min; val to=input.selection.max
        val text=glue(raw)
        type(TextFieldValue(input.text.replaceRange(from,to,text),TextRange(from+text.length)))
    }
    /** Adds the spaces a spoken phrase needs around it. */
    fun glue(raw: String): String {
        val from=input.selection.min; val to=input.selection.max
        val prefix=if(from>0 && !input.text[from-1].isWhitespace()) " " else ""
        val suffix=if(to<input.text.length && !input.text[to].isWhitespace()) " " else ""
        return prefix+raw.trim()+suffix
    }

    /** Loads the model while the page opens, for everybody who speaks to Still. */
    fun warm() { if(speech.own && allowed) Voice.warm(context) }
    val allowed get()=ContextCompat.checkSelfPermission(context,Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
    fun listen() { hush(); speech.start(remote,::insert) { vm.message=it } }
    fun agree() { remote=true; if(allowed) listen() else requestPermission() }
    fun voice() {
        when {
            speech.active -> speech.stop()
            speech.finishing -> Unit
            speech.fits && !VoiceModel.ready && !offered -> { offered=true; offer() }
            speech.onDevice -> { remote=false; if(allowed) listen() else requestPermission() }
            speech.available -> if(remote && allowed) listen() else disclose()
            else -> vm.message=tr("Dein Handy hat keine Spracheingabe. Über das Mikrofon deiner Tastatur kannst du trotzdem sprechen.")
        }
    }
    fun keep() { insert(speech.close()) }
    fun drop() { speech.close() }
}
