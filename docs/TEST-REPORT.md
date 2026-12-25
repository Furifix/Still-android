# Prüfbericht

## Gestaltung und Rendering

Die Gestaltung wurde anhand der beiden bereitgestellten Referenzen und mit eigenen Bildaufbauten entwickelt. Ein typografischer Vergleich renderte Cormorant Garamond, Hedvig Letters Serif, Bodoni Moda und Newsreader. Cormorant Garamond im mittleren Schnitt blieb wegen der schmaleren, höheren Formen in der Oberfläche. Instrument Sans setzt Datum, Navigation, Eingabefelder und Bedienelemente.

Der erste Materialdurchlauf verglich die burgunderfarbene Samtnacht mit dem wärmeren Abendrot. Im zweiten Durchlauf wurde der roséfarbene Lichtpool weiter in die Fläche gezogen und die Glaskante dunkler abgestimmt. Ein weiterer Durchlauf setzte die schwächsten Bildanteile weich auf exaktes Schwarz zurück. Mikrokorn und Dithering stammen aus positionsgebundenen Funktionen im Shader. Der Animationsparameter wirkt separat auf die Verformung der Farbflächen.

Beide Shader der App wurden unabhängig als Skia-Runtime-Effekte kompiliert und gerendert. Der Kontrasttest verwendete ein 400 × 870 und ein 1120 × 700 großes Bild, fünf Phasen und fünf Farbpaletten. Über den oberen Fragebereich lag das niedrigste errechnete Verhältnis für die helle Anzeigeschrift je nach Palette zwischen 5,98:1 und 7,78:1. Zwischen 53 und 61 Prozent der Samtnacht-Hintergrundpixel waren in diesem Test exakt schwarz. Gemessen wurde der Shader-Hintergrund, kein vollständiger WCAG-Test der App.

## Builds

Der Gradle-Wrapper wurde mit JDK 17 ausgeführt. Seine Distributionsprüfsumme stimmte mit der veröffentlichten Gradle-Prüfsumme überein. Das geprüfte Release ist 1.0.1 (Versionscode 2). Der Signaturschlüssel entspricht 1.0.0. Das Android-Paket verwendet die ID `shop.realitaetcheck.still`, minSdk 29 und targetSdk 36.

## Automatisierte Prüfungen

Der abschließende Build mit `assembleRelease`, `assembleDebug`, `testDebugUnitTest` und `lintDebug` war erfolgreich. Android Lint meldete 0 Fehler und 4 Warnungen. Dazu zählen Hinweise auf Bibliotheksversionen, das verwendete KAPT und einzelne API-Aufrufe.

Fünf JVM-Tests liefen erfolgreich. Sie prüfen den Sicherungs-Roundtrip, die Ablehnung eines falschen Passworts und veränderter Sicherungsdaten, die Begrenzung eingelesener Dateigrößen, die lokalen Folgefragen sowie redigierte Anbieterfehlermeldungen. Die Release-APK wurde mit `apksigner` und `aapt` geprüft. Die signierte APK enthält beide Schriftdateien und ihre Lizenzen. Ihr Manifest schaltet System-Backups ab und deklariert Ausschlüsse für Androids Cloud-Sicherung und Geräteübertragung.

## Native Android-Prüfung

Auf dem Android-15-Emulator wurde der Debug-Build 1.0.0 installiert. Dort wurden der Startbildschirm, die Einstellungen und der geführte Editor geöffnet. Die Debug-Ausgabe bestätigte den aktiven AGSL-Hintergrund und vier aktive Glaslinsen. Die beigefügten Android-Aufnahmen zeigen Start und Editor aus diesem Durchlauf. Aus der Sichtprüfung folgten die ausgeglichenen Frageumbrüche und die dunkle Systemnavigation in 1.0.1. Die signierte Release-APK 1.0.1 wurde anschließend über die vorhandene Installation eingespielt. Android meldete eine erfolgreiche Integritätsprüfung und behielt das App-Datenverzeichnis beim Paketupdate bei. Der SHA-256-Wert der installierten base.apk stimmt mit dem Download überein.

Der Emulator meldete Hänger von Android System UI und Quickstep. Die automatisierte Oberflächenprüfung konnte dadurch den vollständigen Ablauf zum Schreiben, Speichern und Wiederöffnen nicht verlässlich abschließen. Die native Diktatstrecke, Benachrichtigungszustellung, der vollständige Dateiauswahldialog für Export und Import, Biometrie und die Tablet-Interaktionen bleiben als Gerätetests offen. Die Querformatbilder in den Materialstudien sind Shader-Studien. Eine Bewegungsaufnahme konnte nicht zuverlässig erfasst werden.

## Grenzen

- Der optionale Zugriff über Finn Memory erforderte eine interaktive Cloudflare-Anmeldung. Der produktive Browser-Gateway-Vertrag war hier nicht erreichbar. Die App besitzt einen konfigurierbaren kompatiblen Adapter für vollständige Antworten.
- Für externe KI-Anbieter sind eine erlaubte Nutzung und ein eigenes Modell beziehungsweise ein eigener Zugang erforderlich. Die App startet mit lokalen Fragen.
- Die Android-Testumgebung verwendet Software-CPU-Emulation und SwiftShader. Ergebnisse dieser Umgebung sind keine Leistungswerte für echte Samsung-Hardware.
- Die Sicherung enthält Journaldaten. Zugangsdaten und gerätegebundene Einstellungen werden separat verwaltet. Der Gerätewechsel erfolgt über Sicherungen. Live-Synchronisierung bleibt offen. Für Wiederherstellungen sind verschlüsselte Sicherungen bis 32 MiB vorgesehen.

## Update 1.1.0

- Das neue Standardmotiv Nachmittagslicht und das optionale Motiv Pflaumendämmerung beleuchten die gesamte Fläche. Vorhandene Palettenwerte bleiben gültig. Die untere Smartphone-Navigation ist eine durchgehende dunkle Leiste mit drei beschrifteten Zielen. Die Aktion zum Schreiben nutzt Glas.
- Beide AGSL-Programme wurden als Skia-Runtime-Effekte kompiliert. Über fünf Phasen und zwei Ausschnitte lag der niedrigste errechnete Kontrast der hellen Anzeigeschrift in der Stichprobe bei 4,83:1 beziehungsweise 4,84:1. Die beigefügten Bilder sind Renderstudien mit dem Shader der App und typografisch gesetzten Bedienelementen.
- Release-Build, fünf JVM-Tests und Android Lint liefen erfolgreich. Die APK behält dieselbe Paket-ID und dasselbe Signaturzertifikat wie 1.0.1. Eine vollständige Geräteprüfung dieses Updates steht aus.
