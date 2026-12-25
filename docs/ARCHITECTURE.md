# Architecture

Still is a single-activity Kotlin and Compose application. Material 3 Adaptive supplies window size classes. Compact windows get a continuous dark bottom bar with three labeled destinations, medium windows center the writing measure, and expanded landscape windows expose a rail and a contextual archive pane.

- `MainActivity.kt` handles the window, splash, device authentication, keyboard shortcuts, and reminder intents.
- `App.kt` composes the pages. One backdrop holds the light, the pages sit above it, and `Dock` draws the two actions that turn into the editor's actions. All predictive back handlers live here, except the one that belongs to sheets.
- `Motion.kt` holds `Scene`, the single set of animated values shared by every page, the springs, `BackGesture`, and the sheets.
- `Today.kt`, `Archive.kt`, `Review.kt`, `Editor.kt`, and `Preferences.kt` are the pages. `Moods.kt` holds local mood recognition, themed questions, and the personal settings. `Scribe.kt` joins typing and dictation into one text.
- `Flow.kt` and `Question.kt` set text in two steps. Words are measured once and then only positioned with arithmetic, so a question can shrink word by word and dictated text can reflow in every frame. The principle follows Pretext by Cheng Lou. No code from it is included.
- `Design.kt` holds type, color, icon, target, and control conventions. Newsreader is the editorial face for questions and titles, Instrument Sans the face for everything else.
- `Atmosphere.kt` implements two AGSL programs. The first forms an asymmetrical mesh from localized light fields on an exact black base. Texture is derived from pixel position with luminance-sensitive gain and never changes per frame. The lens samples the recorded backdrop and refracts it with a rounded signed distance, edge normals, and dark internal shading. Android 10 to 12 use radial fields and a dark surface instead. Ambient motion stops when the page is covered, in the background, or in power save mode.
- `Journal.kt` exposes state through a ViewModel and Flows. Room contains an opaque random identifier and AES-GCM ciphertext per entry. Date, status, titles, moods, tags, and content are inside the authenticated payload. Search decrypts entries in memory, and Room has no plaintext full-text index. Sensitive drafts, reflection history, and provider credentials are encrypted before persistence.
- `Speech.kt` is a foreground Android SpeechRecognizer session. RMS callbacks move the light. The recognizer provides audio handling and transcription, and Still never writes a recording. Results and partial text use the current text selection for insertion.
- `Provider.kt` adapts explicit user requests to the configured HTTPS API. It validates certificate trust through Android, rejects redirects, bounds response size, and never fails over to another service.
- `Reminders.kt` schedules a single unique WorkManager check. It evaluates current local clock time and weekday and deduplicates each slot by local date. The notification content is generic and Android hides it on the lock screen.

## Privacy and reliability

Keys reside in Android Keystore. The app binds ciphertext to its record or storage purpose via authenticated associated data. Android backup is disabled. Authentication uses the device's credentials and gates the UI, while the key remains available for encrypted background storage and reminder checks. Release windows use FLAG_SECURE. Completed writes wait for successful storage and failed saves keep the draft open. Exports are created only at the destination selected through Android's Storage Access Framework. Encrypted backups use PBKDF2-HMAC-SHA256 with a fresh salt and AES-GCM with a fresh nonce and authenticated format header.

The phone and tablet use the same local data model. Still does not require an account, network access, or a resident development service. The release includes no synchronization service or analytics.
