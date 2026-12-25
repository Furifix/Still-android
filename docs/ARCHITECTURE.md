# Architecture

Still is a single-activity Kotlin and Compose application. Material 3 Adaptive supplies window size classes. Compact windows get a continuous dark bottom bar with three labeled destinations, medium windows center the writing measure, and expanded landscape windows expose a rail and a contextual archive pane.

- `MainActivity.kt` handles the window, splash, device authentication, keyboard shortcuts, and reminder intents.
- `App.kt` composes the pages. One backdrop holds the light, the pages sit above it, and `Dock` draws the two actions that turn into the editor's actions. All predictive back handlers live here, except the one that belongs to sheets.
- `Motion.kt` holds `Scene`, the single set of animated values shared by every page, the springs, `BackGesture`, and the sheets.
- `Today.kt`, `Archive.kt`, `Dreams.kt`, `Editor.kt`, `Welcome.kt`, and `Preferences.kt` are the pages. `Review.kt` is the monthly look back that opens from the entries. `Moods.kt` holds local mood recognition, themed questions, and the personal settings. `Scribe.kt` joins typing and dictation into one text.
- `Flow.kt` and `Question.kt` set text in two steps. Words are measured once and then only positioned with arithmetic, so a question can shrink word by word and dictated text can reflow in every frame. The principle follows Pretext by Cheng Lou. No code from it is included.
- `Design.kt` holds type, color, icon, target, and control conventions. Newsreader is the editorial face for questions and titles, Instrument Sans the face for everything else.
- `Atmosphere.kt` implements two AGSL programs. The first forms an asymmetrical mesh from localized light fields on an exact black base. Texture is derived from pixel position with luminance-sensitive gain and never changes per frame. The lens samples the recorded backdrop and refracts it with a rounded signed distance, edge normals, and dark internal shading. Android 10 to 12 use radial fields and a dark surface instead. Ambient motion stops when the page is covered, in the background, or in power save mode.
- `Journal.kt` exposes state through a ViewModel and Flows. Room contains an opaque random identifier and AES-GCM ciphertext per entry. Date, status, titles, moods, tags, and content are inside the authenticated payload. Search decrypts entries in memory, and Room has no plaintext full-text index. Sensitive drafts, reflection history, and provider credentials are encrypted before persistence.
- `Language.kt` holds the nine languages. The German text in the code is the key, `assets/lang/<code>.json` holds the other side. `LanguageTest` reads the source and fails when a language misses a text or a placeholder. Mood words, negations, and fillers of a language are entries of the same file.
- Dreams are sealed entries of their own mode and share storage, search, backup, and lock with all others. They never count as the entry of a day.
- `wear/` is the watch app: one question, six moods, no text. It passes the mood to the phone over the Wear Data Layer, and the phone seals it like any entry.
- `Speech.kt` picks the way to listen. With the speech pack installed, `Ear.kt` streams microphone audio into sherpa-onnx on the device. Without it, a foreground Android SpeechRecognizer session does the work. Levels move the light, Still never writes a recording, and text goes to the current selection.
- `VoiceModel.kt` knows one small pack per language, each of which also copes with English. It downloads the pack of the app language on an unmetered network, resumes a broken download, checks a SHA-256 for each part, and removes packs that are no longer used. `Ear.kt` runs them: `StreamEar` for the streaming models by Kroko, `StretchEar` for the Polish NeMo model, which reads whole stretches between pauses. `Voice.supported` asks for arm64 and about 2.6 GB of reported memory.
- `Caught.kt` turns a photo into light. It finds three colors, keeps hue and chroma of each in 9 bits, and packs them into the number that otherwise names a palette, so neither the database nor the backup format changed. Lightness is always Still's own, which keeps words readable on every photo. The photo is never written anywhere. The same file draws a month as a picture for the share sheet. A `FileProvider` exposes nothing but that one file in the cache.
- `Constellation.kt` draws the motifs that return in dreams and the last thirty nights. `Tour.kt` is the guide after the welcome, built from the real parts of the app.
- `doorway` in `Journal.kt` decides where Still opens: at the dreams between 4 and 11 in the morning, at the day otherwise.
- `Export.kt` writes one HTML page that people can read, with the data as JSON inside, so Still can read the same file back. With a password, `Backup` seals that page.
- `Provider.kt` adapts explicit user requests to the configured HTTPS API. It validates certificate trust through Android, rejects redirects, bounds response size, and never fails over to another service.
- `Reminders.kt` schedules a single unique WorkManager check. It evaluates current local clock time and weekday and deduplicates each slot by local date. The notification content is generic and Android hides it on the lock screen.

## Privacy and reliability

Keys reside in Android Keystore. The app binds ciphertext to its record or storage purpose via authenticated associated data. Android backup is disabled. Authentication uses the device's credentials and gates the UI, while the key remains available for encrypted background storage and reminder checks. Release windows use FLAG_SECURE. Completed writes wait for successful storage and failed saves keep the draft open. Exports are created only at the destination selected through Android's Storage Access Framework. Encrypted backups use PBKDF2-HMAC-SHA256 with a fresh salt and AES-GCM with a fresh nonce and authenticated format header.

The phone and tablet use the same local data model. Still does not require an account, network access, or a resident development service. The release includes no synchronization service or analytics.

## Prepared, not connected

- Sync and sign-in exist as contracts with tests, not as a service. `Sync.kt` seals every record on the device with a random 256-bit key. A server would hold ciphertext, and that key only wrapped in the user's recovery password. Settings say plainly that this is not available yet.
- Pro is an entitlement from Google Play Billing (`still_pro`, one-time product). The product does not exist in the Play Console yet. The switch for the paywall under Still Pro is for testing and has to go before a store release.
