# Still

Still ist ein lokales, deutschsprachiges Journal für Android. Es öffnet direkt mit einer Tagesfrage. Die drei Einstiegspunkte sind geführter Eintrag, freies Schreiben und ein kurzer Check-in.

In 1.1.0 bringen **Nachmittagslicht** und **Pflaumendämmerung** das Licht über die gesamte Fläche. Auf dem Handy bündelt eine dunkle Leiste die drei Ziele **Heute**, **Einträge** und **Rückblick**. Bereits gewählte Atmosphären bleiben gespeichert.

## Installieren

Still unterstützt Android 10 und neuer. Die optische AGSL-Oberfläche verwendet Android 13 oder neuer und beschleunigtes Rendering. Öffne die signierte APK auf dem Zielgerät oder installiere sie mit `adb install Still-1.1.0.apk`. Bei der Installation über eine Datei kann Android die Erlaubnis zur Installation aus dieser Quelle abfragen.

In **Einstellungen** liegen Darstellung, Gerätesperre, Erinnerungen, Anbieter und Datensicherung. Ein Entwurf wird während der Eingabe lokal gesichert. Er erscheint nach erneutem Öffnen hinter **Weiterschreiben**. Über **Einträge** findest du die Suche, den Kalender und Lesezeichen. Halte die verschlüsselte Sicherungsdatei und ihr Passwort getrennt.

## Bauen

Vorausgesetzt sind JDK 17, Android SDK Platform 36 und Build Tools 36.0.0. Setze `ANDROID_HOME` oder lege die lokale Datei `local.properties` mit `sdk.dir=/pfad/zum/sdk` an. Gradle, AGP, Kotlin und Bibliotheken sind versioniert. Der Wrapper prüft die Prüfsumme seines Downloads.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

Der Debug-Build erlaubt Aufnahmen für Tests mit synthetischen Einträgen. Der Release-Build setzt Androids Screenshot-Schutz. Für ein signiertes Release erwartet Gradle diese Umgebungsvariablen.

- `STILL_SIGNING_FILE` ist der absolute Pfad zum privaten Keystore.
- `STILL_SIGNING_ALIAS` ist der Schlüsselalias.
- `STILL_SIGNING_PASSWORD` ist das Keystore-Passwort.
- `STILL_SIGNING_KEY_PASSWORD` ist optional, wenn das Schlüsselpasswort abweicht.

Baue mit `./gradlew :app:assembleRelease`. Schlüssel und Passwörter gehören außerhalb des Projekts.

## Updates und Gerätewechsel

Die Paket-ID ist `shop.realitaetcheck.still`. Für ein Update müssen Paket-ID und Signatur zum installierten Build passen. Verwende für jedes Release denselben privaten Signaturschlüssel, erhöhe den `versionCode` und installiere das Update über die vorhandene App. 1.1.0 verwendet dieselbe Signatur wie die hier bereitgestellten 1.0.0 und 1.0.1. Bei ADB verwende `adb install -r Still-1.1.0.apk`. Deinstallieren oder **Speicherinhalt löschen** entfernt das lokale Journal und seinen Geräteschlüssel.

Erstelle vor einem Gerätewechsel oder einem Wechsel des Signaturschlüssels eine verschlüsselte Sicherung. Installiere auf dem Zielgerät und wähle **Einstellungen → Export & Sicherung → Sicherung wiederherstellen**. Wiederherstellung führt Einträge über ihre IDs zusammen und erhält neuere lokale Fassungen. Die Sicherung enthält Journaldaten. Die Gerätesperre, Erinnerungszeiten, Anbieterzugänge und Darstellung stellst du auf dem neuen Gerät separat ein. Die produktive Signatur des gelieferten Builds besitzt einen getrennten privaten Schlüssel. Wer Updates unabhängig signieren möchte, kann auf dem eigenen Gerät nach einer verschlüsselten Datensicherung einmalig zu einem selbst signierten Build wechseln.

## Projektunterlagen

- [Architektur](docs/ARCHITECTURE.md)
- [KI-Anbieter](docs/PROVIDERS.md)
- [Prüfbericht](docs/TEST-REPORT.md)
- Schrift- und Iconlizenzen in `licenses/`
