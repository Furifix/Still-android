# Still

![Still auf dem Handy](docs/screenshots/handy.webp)

Still ist ein lokales Journal für Android in neun Sprachen: Deutsch, Englisch, Spanisch, Französisch, Italienisch, Portugiesisch, Niederländisch, Polnisch und Türkisch. Es öffnet direkt mit einer Tagesfrage. Die drei Einstiegspunkte sind geführter Eintrag, freies Schreiben und ein kurzer Check-in.

In 2.0 folgt das Licht der Tageszeit und nach dem Schreiben der Stimmung des Eintrags. Die Woche auf Heute lässt sich zum Kalender aufziehen, die Frage wandert beim Schreiben und Sprechen nach oben, und jede Ebene unterstützt Androids vorausschauende Zurück-Geste. Bereits gewählte Lichter bleiben gespeichert. Seit 2.1 erkennt das Diktat Deutsch auf dem Gerät.

Neu in 2.2: Träume als eigener Bereich, neun Sprachen, helles Design, Stimmungs-Check-in auf der Uhr, Still Pro mit Abrechnung über Google Play, interaktiver Einstieg und Einträge für vergangene Tage. Das Sprachmodell liegt nicht in der APK.

Neu in 2.3: Ein einziges Sprachpaket versteht alle neun Sprachen auf dem Gerät (682 MB, einmaliger Download, ab etwa 6 GB Arbeitsspeicher). Auf anderen Geräten hilft die Spracheingabe des Handys. **Meine Daten exportieren** ist ein einziger Knopf, der Name lässt sich ändern, und die Einstellungen kommen ohne Fachbegriffe aus.

## Installieren

Still unterstützt Android 10 und neuer. Die optische AGSL-Oberfläche verwendet Android 13 oder neuer und beschleunigtes Rendering. Öffne die signierte APK auf dem Zielgerät oder installiere sie mit `adb install Still-2.3.0.apk`. Bei der Installation über eine Datei kann Android die Erlaubnis zur Installation aus dieser Quelle abfragen.

In **Einstellungen** liegen dein Name, deine Fragen und Stimmungen, Spracheingabe, Benachrichtigungen, Darstellung und Sprache, Privatsphäre und Daten sowie die KI-Nachfragen. Ein Entwurf wird während der Eingabe lokal gesichert. Er erscheint nach erneutem Öffnen hinter **Weiterschreiben**. Über **Einträge** findest du die Suche, den Kalender und Lesezeichen. Halte eine mit Passwort geschützte Datei und ihr Passwort getrennt. Ohne Passwort ist die exportierte Datei für jeden lesbar, der sie hat.

## Bauen

Vorausgesetzt sind JDK 17, Android SDK Platform 36 und Build Tools 36.0.0. Setze `ANDROID_HOME` oder lege die lokale Datei `local.properties` mit `sdk.dir=/pfad/zum/sdk` an. Gradle, AGP, Kotlin und Bibliotheken sind versioniert. Der Wrapper prüft die Prüfsumme seines Downloads.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
./gradlew :wear:assembleDebug
```

Der Debug-Build trägt die Paket-ID `shop.realitaetcheck.still.debug` und liegt neben der veröffentlichten App. Er erlaubt Aufnahmen für Tests mit synthetischen Einträgen. Der Release-Build setzt Androids Screenshot-Schutz. Für ein signiertes Release erwartet Gradle diese Umgebungsvariablen.

- `STILL_SIGNING_FILE` ist der absolute Pfad zum privaten Keystore.
- `STILL_SIGNING_ALIAS` ist der Schlüsselalias.
- `STILL_SIGNING_PASSWORD` ist das Keystore-Passwort.
- `STILL_SIGNING_KEY_PASSWORD` ist optional, wenn das Schlüsselpasswort abweicht.

Baue mit `./gradlew :app:assembleRelease`. Schlüssel und Passwörter gehören außerhalb des Projekts.

## Updates und Gerätewechsel

Die Paket-ID ist `shop.realitaetcheck.still`. Für ein Update müssen Paket-ID und Signatur zum installierten Build passen. Verwende für jedes Release denselben privaten Signaturschlüssel, erhöhe den `versionCode` und installiere das Update über die vorhandene App. Ein Release von 2.3.0 braucht den Schlüssel der veröffentlichten Versionen 1.0.0 bis 1.1.0. Bei ADB verwende `adb install -r Still-2.3.0.apk`. Deinstallieren oder **Speicherinhalt löschen** entfernt das lokale Journal und seinen Geräteschlüssel.

Erstelle vor einem Gerätewechsel oder einem Wechsel des Signaturschlüssels einen Export mit Passwort. Installiere auf dem Zielgerät und wähle **Einstellungen → Privatsphäre und Daten → Daten wieder einlesen**. Das führt Einträge über ihre IDs zusammen und erhält neuere lokale Fassungen. Die Datei enthält Einträge, Träume und Fragen. Die Gerätesperre, Erinnerungszeiten, Anbieterzugänge und Darstellung stellst du auf dem neuen Gerät separat ein. Die produktive Signatur des gelieferten Builds besitzt einen getrennten privaten Schlüssel. Wer Updates unabhängig signieren möchte, kann auf dem eigenen Gerät nach einer verschlüsselten Datensicherung einmalig zu einem selbst signierten Build wechseln.

## Projektunterlagen

- [Gestaltung](docs/DESIGN.md)
- [Architektur](docs/ARCHITECTURE.md)
- [KI-Anbieter](docs/PROVIDERS.md)
- [Prüfbericht](docs/TEST-REPORT.md)
- [Kampagnen](docs/KAMPAGNEN.md)
- Schrift- und Iconlizenzen in `licenses/`
