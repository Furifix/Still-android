package shop.realitaetcheck.still

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.*

/** Still's own ear where the device can run it, the recogniser of the system everywhere else. */
internal class SpeechInput(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null
    private var hearing: Hearing? = null
    private val main=Handler(Looper.getMainLooper())
    /** Still understands German itself, once its ear is loaded. Every other language is the phone's. */
    val fits get()=Voice.supported() && Tongue.code=="de"
    val own get()=fits && VoiceModel.ready
    init { VoiceModel.look(context) }
    var active by mutableStateOf(false)
        private set
    var finishing by mutableStateOf(false)
        private set
    var partial by mutableStateOf("")
        private set
    var levels by mutableStateOf(List(25) { 0f })
        private set

    val onDevice get() = own || Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
    val available get() = onDevice || SpeechRecognizer.isRecognitionAvailable(context)

    fun start(allowRemote: Boolean,commit: (String) -> Unit,report: (String) -> Unit) {
        if (active || finishing) return
        if (own) { listen(commit,report); return }
        if (!available || !onDevice && !allowRemote) {
            report(tr("Auf diesem Gerät ist kein lokaler Sprachdienst verfügbar.")); return
        }
        try {
            val engine = if (Build.VERSION.SDK_INT >= 31 && onDevice && !allowRemote) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                else SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = engine
            partial = ""
            levels = List(25) { 0f }
            active = true
            fun end(text: String, error: String? = null) {
                if (recognizer !== engine) return
                close()
                if (text.isNotBlank()) commit(text)
                if (error != null) report(error)
            }
            engine.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) = Unit
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) {
                    if(recognizer === engine && active) levels = levels.drop(1) + ((rmsdB+2f)/14f).coerceIn(0f,1f)
                }
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEndOfSpeech() {
                    if (recognizer === engine) { active=false; finishing=true }
                }
                override fun onError(error: Int) {
                    val text = partial
                    val message = when(error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> tr("Mikrofonzugriff wurde verweigert.")
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            tr("Deine Sprache ist beim gewählten Sprachdienst nicht verfügbar.")
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            if(text.isBlank()) tr("Es wurde keine Sprache erkannt.") else null
                        else -> tr("Die Spracherkennung wurde unterbrochen.")
                    }
                    end(text,message)
                }
                override fun onResults(results: Bundle?) = end(best(results).ifBlank { partial })
                override fun onPartialResults(partialResults: Bundle?) {
                    if(recognizer === engine) best(partialResults).takeIf { it.isNotBlank() }?.let { partial=it }
                }
                override fun onEvent(eventType: Int,params: Bundle?) = Unit
            })
            engine.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE,Tongue.locale.toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,!allowRemote)
            })
        } catch (_: Exception) {
            close()
            report(tr("Das Mikrofon konnte nicht gestartet werden."))
        }
    }
    private fun listen(commit: (String) -> Unit,report: (String) -> Unit) {
        partial=""; levels=List(25) { 0f }; active=true
        lateinit var now: Hearing
        fun here(act: () -> Unit) { main.post { if(hearing===now) act() } }
        now=Hearing({ Voice.get(context) },PhoneMic(),
            level={ v -> here { if(active) levels=levels.drop(1)+v } },
            words={ text -> here { partial=text } },
            done={ text,fault -> here {
                close()
                if(text.isNotBlank()) commit(text)
                else report(if(fault==null) tr("Es wurde keine Sprache erkannt.") else if(fault is IllegalStateException) tr("Das Mikrofon ist gerade belegt.") else tr("Die Spracherkennung konnte nicht starten."))
            } })
        hearing=now
        now.start()
    }
    private fun best(results: Bundle?) = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()

    fun stop() {
        active=false
        finishing=true
        hearing?.stop()
        recognizer?.stopListening()
    }

    fun close(): String {
        val text = partial
        val engine = recognizer
        recognizer=null
        hearing?.drop()
        hearing=null
        active=false
        finishing=false
        partial=""
        engine?.cancel()
        engine?.destroy()
        return text
    }
}
