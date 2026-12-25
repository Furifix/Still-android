package shop.realitaetcheck.still

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.FragmentActivity

/** Shortcuts of a hardware keyboard. Pages fill in what they can do. */
@Stable internal class Shortcuts {
    var new: ()->Unit={}
    var search: ()->Unit={}
    var finish: (()->Unit)?=null
    var neighbour: ((Int)->Unit)?=null
    /** Opened from the morning notice that asks for a dream. */
    var dream=false
}

class MainActivity : FragmentActivity() {
    private val vm: JournalModel by viewModels()
    private var reminder by mutableIntStateOf(0)
    private var leftAt = 0L
    private val shortcuts = Shortcuts()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle=SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        window.isNavigationBarContrastEnforced=false
        if (BuildConfig.PRIVATE_WINDOW) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if(savedInstanceState==null) called(intent)
        setContent { MaterialTheme(colorScheme=schemeOf(tone),typography=stillTypography) { StillApp(vm,reminder,shortcuts,::unlock) } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        called(intent)
    }
    private fun called(intent: Intent) {
        shortcuts.dream=intent.action==DREAM
        if(intent.action==REFLECT || intent.action==DREAM) reminder++
    }

    override fun onStart() {
        super.onStart()
        val options=vm.options.value
        if(leftAt>0 && options.lock && SystemClock.elapsedRealtime()-leftAt>=options.lockAfter*60_000L) vm.unlocked=false
        // Whoever comes back after a while begins anew, at the page that fits the hour.
        if(leftAt>0 && SystemClock.elapsedRealtime()-leftAt>=30*60_000L) vm.arrivals++
        if(leftAt>0) vm.tuneVoice()
        leftAt=0
    }

    /** The speech model is large. It leaves with the app and comes back with the next word. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if(level>=TRIM_MEMORY_UI_HIDDEN) Voice.release()
    }

    override fun onStop() {
        super.onStop()
        if(!isChangingConfigurations) leftAt=SystemClock.elapsedRealtime()
    }

    // The method is public on Activity, lint only sees the restricted copy in androidx.core.
    @SuppressLint("RestrictedApi") override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val ready=!vm.options.value.lock || vm.unlocked
        if(ready && event.action==KeyEvent.ACTION_DOWN && event.repeatCount==0) {
            val done=when {
                event.isCtrlPressed && event.keyCode==KeyEvent.KEYCODE_N -> { shortcuts.new(); true }
                event.isCtrlPressed && event.keyCode==KeyEvent.KEYCODE_F -> { shortcuts.search(); true }
                event.isCtrlPressed && event.keyCode==KeyEvent.KEYCODE_ENTER -> shortcuts.finish?.let { it(); true } ?: false
                event.keyCode==KeyEvent.KEYCODE_ESCAPE -> { onBackPressedDispatcher.onBackPressed(); true }
                event.keyCode==KeyEvent.KEYCODE_DPAD_LEFT -> shortcuts.neighbour?.let { it(-1); true } ?: false
                event.keyCode==KeyEvent.KEYCODE_DPAD_RIGHT -> shortcuts.neighbour?.let { it(1); true } ?: false
                else -> false
            }
            if(done) return true
        }
        return super.dispatchKeyEvent(event)
    }

    private fun unlock() {
        val authenticators=BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if(BiometricManager.from(this).canAuthenticate(authenticators)!=BiometricManager.BIOMETRIC_SUCCESS) {
            vm.message=tr("Richte zuerst eine Geräte-PIN oder Biometrie ein.")
            return
        }
        val prompt=BiometricPrompt(this,ContextCompat.getMainExecutor(this),object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { vm.unlocked=true }
        })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder().setTitle(tr("Still entsperren"))
            .setAllowedAuthenticators(authenticators).build())
    }
}
