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

## Update 2.0.0

Die Oberfläche ist neu. Paket-ID, Datenbank, Einstellungen, Schlüsselspeicher und die Nummern der Lichter 0 bis 6 sind unverändert. Geprüft wurde der Debug-Build `shop.realitaetcheck.still.debug` (2.0.0-test, Versionscode 4), mit dem Debug-Schlüssel signiert.

- `assembleDebug`, `testDebugUnitTest` und `lintDebug` liefen erfolgreich. 50 Tests bestanden. Android Lint meldet 0 Fehler und 20 Warnungen, überwiegend Hinweise auf neuere Bibliotheksversionen.
- 32 der Tests öffnen die echte Compose-Oberfläche unter Robolectric mit nativer Grafik und speichern Bilder: Handy 390 × 844 und 360 × 640, Handy quer, Tablet hoch und quer, Systemschrift 130 und 200 Prozent, leeres Journal, gesperrtes Journal und Android 12 ohne AGSL. Robolectric hat keine Systemleisten. Die App bekommt deren Abstände im Test, Uhr und Gestenleiste sind in den Bildern nachgezeichnet.
- Die Zurück-Geste wurde über den Back-Dispatcher mit Beginn, Fortschritt, Abbruch und Abschluss ausgelöst: Editor, Diktat, geöffneter Eintrag, Kalender und Einstellungen.
- Kontrast in allen 13 Lichtern, gemessen in den Bildern an den Rändern der Schrift: Frage auf Heute, Textlinks, Knöpfe und Eintragstitel erreichen mindestens 4,5:1. Der niedrigste Wert ist 4,59:1. Das ist eine Stichprobe und kein vollständiger WCAG-Test.
- Weitere Tests prüfen Textfluss, Stimmungserkennung, Tageszeit, das Lesen älterer Datensätze und die feste Schriftskala.

Offen, weil hier kein Gerät und kein Emulator verfügbar war: Bildrate und Akku, das Gefühl der Zurück-Geste am Finger, Haptik, echte Spracherkennung, Biometrie, Zustellung von Erinnerungen, Dateiauswahl, TalkBack und das Update über eine installierte 1.1.0 mit echtem Signierschlüssel. Ein Release-Build wurde nicht erstellt.

## Update 2.1.0

- Das Diktat arbeitet auf Geräten mit arm64 vollständig auf dem Gerät: Kroko DE (Streaming-Zipformer) mit sherpa-onnx 2.0.4. Das Modell liegt in der APK, Ton verlässt das Gerät nicht. In einer Stichprobe aus 30 deutschen FLEURS-Aufnahmen (450 Sekunden, vorgelesene Sprache) lag die Wortfehlerrate bei 8,7 Prozent, gemessen auf einem Linux-Rechner und nicht auf einem Tablet. Auf anderen Geräten bleibt der Sprachdienst von Android zuständig.
- Neu geordnet: Heute, Einträge und Rückblick auf dem Tablet, alle Ansichten ohne Einträge, Menüs aus dem berührten Symbol, Einstellungen von rechts, Wechsel zwischen den Bereichen mit kurzer Blende, bewegtes Licht.
- Bewegungen wurden Bild für Bild aus der echten Compose-Oberfläche gespeichert. Der Kontrast wurde in allen 13 Lichtern gemessen, bei vier davon zusätzlich zu mehreren Zeitpunkten der Bewegung. Der niedrigste Wert ist 4,60:1.
- 67 Tests bestanden, Android Lint meldet 0 Fehler und 6 Warnungen.
- Der Testbuild `preview` nutzt die Paket-ID des Debug-Builds, ist mit dem Debug-Schlüssel signiert und nicht debugbar.

Offen ohne Gerät: Bildrate und Akku, Mikrofon und Spracherkennung auf echter Hardware, Haptik, Biometrie, TalkBack und das Update über eine installierte 1.1.0.

![Handy](screenshots/heute.webp)

![Tablet](screenshots/tablet-heute.webp)

## Update 2.1.1

- Eine Frage, die zur Seite gewischt wird, endet am Rand ihres Lichts und läuft nicht mehr auf das Schwarz daneben.
- Einträge und Rückblick zeigen auf dem Tablet ohne Einträge große Kalender und Wochenfenster statt einer Schreibkarte.
- In den Einstellungen öffnet jede Zeile eine Seite von rechts. Auf dem Tablet rückt der Rest um eine Spalte nach links. Ungesicherte Eingaben werden vor dem Verlassen erfragt.
- Neues App-Icon: zwei Anführungszeichen im Licht zweier Stimmungen auf Schwarz. Benachrichtigungen zeigen dieselbe Form einfarbig.
- 69 Tests bestanden (vor dem Tausch der Icon-Dateien), danach App-Bau und Lint mit 0 Fehlern.

## Update 2.2.0

- 135 Tests in der App und 1 Test in der Uhr-App bestanden. Android Lint meldet 0 Fehler, 6 Warnungen in der App und 7 in der Uhr-App.
- Neun Sprachen: Ein Test liest den Quelltext und vergleicht jeden Text mit jeder Sprachdatei, auch Platzhalter und Leerzeichen am Rand. Heute, Einträge, Träume und Einstellungen wurden in allen acht neuen Sprachen als Bilder gespeichert und stichprobenartig angesehen. Die Übersetzungen hat noch niemand gegengelesen, der die Sprache als Muttersprache spricht.
- Gesten: Ein Test zieht Einstellungsseiten nach rechts zu und schiebt das Schreiben nach oben weg. Dabei fiel auf, dass die Seite unter dem Finger mitlief und nur der halbe Weg zählte. Behoben.
- Größe: Die Test-APK für arm64 hat 35 MB, vorher 129 MB. Komprimiert sind es 13,6 MB, das ist eine Schätzung für den Download aus Google Play. Das Sprachmodell lädt Still beim ersten Diktat.
- Formate: Klappgeräte offen, hoch und geschlossen, quadratisch, Tablet quer und hoch, hell und dunkel, als Bilder aus Robolectric.
- Die App-Bilder und die Testbuilds entstehen aus demselben Quelltext. Die mit R8 verkleinerte APK wurde gebaut, aber auf keinem Gerät gestartet.

Offen ohne Gerät: Start der verkleinerten APK, Verbindung zwischen Uhr und Handy, Kauf über Google Play, Download des Sprachmodells auf dem Handy, Antwort einer echten KI, Mikrofon, Haptik, Biometrie, TalkBack, Bildrate, Akku und das Update über eine installierte 1.1.0.

Nur vorbereitet: Konto und Sync. Vor einer Veröffentlichung müssen das Produkt `still_pro` in der Play Console angelegt, der Testschalter für die Bezahlschranke entfernt und die Lizenz des Sprachmodells geklärt werden.

## Update 2.3.0

- 141 Tests in der App, alle bestanden. Beim ersten vollständigen Lauf schlug einer fehl, weil er noch den alten Wortlaut einer Fehlermeldung erwartete. Nach der Anpassung wurde diese Testklasse erneut ausgeführt.
- Ein Sprachmodell für alle neun Sprachen: NVIDIA Nemotron 3.5 ASR (560 ms, int8) mit sherpa-onnx 2.0.4. Wortfehlerrate mit je 10 vorgelesenen FLEURS-Sätzen, gemessen auf einem Linux-Server: Spanisch 3,8 %, Deutsch 5,4 bis 6,2 % (6 Sätze), Italienisch 8,1 %, Portugiesisch 8,8 %, Französisch 11,4 %, Englisch 11,8 %, Türkisch 15,6 %, Polnisch 16,6 %, Niederländisch 21,0 %. Die Stichproben sind klein, und anders geschriebene Zahlen zählen als Fehler. Das alte deutsche Modell lag auf denselben sechs Sätzen bei 3,1 %.
- Aufwand auf demselben Server: etwa 0,28 der Echtzeit mit zwei Kernen und knapp 1 GB Arbeitsspeicher. Das sagt nichts Sicheres über ein Handy aus. Still bietet das Sprachpaket erst ab 5,2 GB gemeldetem Arbeitsspeicher und nur auf arm64 an.
- Das Modell verschluckte die ersten Wörter, wenn der Ton sofort begann. Mit 0,8 Sekunden Stille vor dem Start und nach jeder Pause waren die Sätze in der Probe vollständig. Der letzte Punkt fehlt oft.
- Export: Ein Test schreibt die Datei, liest sie wieder ein und prüft auch Passwort, falsches Passwort und ältere JSON-Dateien. Die Seite wurde in Chromium hell und dunkel angesehen.
- Android Lint meldet 0 Fehler und je 7 Warnungen in der App und der Uhr-App. Der Test der Uhr-App ist bestanden. Beide Testbuilds wurden gebaut, aber auf keinem Gerät gestartet.
- Der Download setzt nach einem Abbruch fort. Das prüft ein Test mit nachgestellten Daten, nicht der echte Download auf einem Handy.

Offen ohne Gerät: Tempo, Akku und Wärme des Sprachmodells auf einem Handy, Mikrofon, der Download von 682 MB, die Dateiauswahl beim Export, die vorbelegten KI-Modelle mit echtem Schlüssel und alles, was bei 2.2.0 als offen steht. Die Übersetzungen hat noch niemand gegengelesen, der die Sprache als Muttersprache spricht.

Der Bereich Konto und Sync ist in den Einstellungen ausgeblendet, bis es einen Server gibt.

## Update 2.4.0

- 167 Tests in der App und 1 in der Uhr-App, alle bestanden. Android Lint meldet 0 Fehler, 8 Warnungen in der App und 7 in der Uhr-App. Beide Testbuilds wurden gebaut, aber auf keinem Gerät gestartet.
- Ein kleines Sprachpaket je Sprache statt eines großen für alle. Wortfehlerrate mit je 10 vorgelesenen FLEURS-Sätzen auf einem Linux-Server, erst die eigene Sprache, dann Englisch mit demselben Paket: Deutsch 6,6 / 23,7 %, Spanisch 4,3 / 25,1 %, Französisch 9,2 / 25,6 %, Italienisch 3,8 / 16,1 %, Portugiesisch 8,9 / 32,7 %, Niederländisch 11,4 / 17,5 %, Türkisch 9,7 / 15,2 %, Polnisch 10,9 / 8,5 %. Das englische Paket lag bei 7,6 %. Die Stichproben sind klein. Einzelne englische Wörter in einem deutschen Satz wurden nicht gesondert gemessen.
- Der Teil für das polnische Paket ist mit nachgestellten Daten geprüft, nicht mit dem echten Modell in der App.
- Licht einfangen: Tests prüfen, dass ein Sonnenuntergang seine Farben behält, ein graues Foto grau bleibt, kein Foto ein helleres Licht ergibt als Stills eigene und dass ein Eintrag das Licht über Speichern und Sicherung behält. Kamera, Fotoauswahl und Teilen-Menü öffnen sich nur auf einem Gerät und sind hier nicht geprüft.
- Einführung, Traum-Sternbild und Nächte wurden als Bilder angesehen: Handy, kleines Handy hell, Tablet und Systemschrift 200 Prozent. Die Bewegungen wurden Bild für Bild gespeichert.
- `Films.kt` nimmt die laufende App als Bildfolge auf. Es läuft nur, wenn `STILL_FILM` einen Ordner nennt.

Offen ohne Gerät: alles, was bei 2.3.0 als offen steht, dazu der automatische Download im WLAN und das Tempo der neuen Sprachpakete. Die Übersetzungen hat noch niemand gegengelesen, der die Sprache als Muttersprache spricht.

### Nachtrag: Einstieg, Rechte, Größe

- 202 Tests in der App und 1 in der Uhr-App, alle bestanden. Der erste Durchlauf brach ab, weil der Rechner zu wenig Arbeitsspeicher hatte. Danach liefen alle Testklassen in zwei Hälften vollständig durch.
- Android Lint meldet 0 Fehler und 13 Warnungen in der App.
- Der Einstieg hat vier Fragen und endet beim ersten Satz. Nach einer Erinnerung fragt Still erst nach dem ersten Eintrag. Ein Test geht den ganzen Weg.
- Neu geprüft: Datenschutzerklärung in der App, Alles löschen, KI-Antwort melden, Einwilligung vor jedem Senden, Schlüssel entfernen.
- Die verkleinerte Test-APK ist 32,7 MB statt 34,9 MB groß. Die Sprachbibliothek ist dafür fest eingebunden (sherpa-onnx, statische Fassung). Sie wurde nicht auf einem Gerät gestartet.
- Das Profil für einen schnelleren Start ist eingebaut. Ob der Start schneller wird, ist nicht gemessen.

### Nachtrag: Glas ohne eigene Farbe

- Der Regenbogenrand und die rosa Tönung sind weg. Das Glas zeigt nur noch die Farben, die dahinter liegen. Verglichen wurden Bilder vorher und nachher: Heute, Schreiben, Träume, hell und Tablet.

### Nachtrag: Rauch und Demo-Modus

- 210 Tests in der App, kein Fehler. 12 davon nehmen Filme auf und laufen nur mit `STILL_FILM`, hier also nicht. Zwei Demo-Tests kamen nach dem vollen Durchlauf dazu und liefen einzeln.
- Der Rauch in Motive und Nächte wabert. Ein Test vergleicht zwei Bilder im Abstand von zwei Sekunden, ein zweiter prüft, dass der Rauch bei „Ruhig“ steht. Die Bewegung wurde auf Bildfolgen angesehen, nicht auf einem Handy. Wie flüssig sie dort läuft, ist nicht gemessen.
- Der Rauch läuft an den Seiten weich aus, vorher war er dort abgeschnitten. Kein Traum liegt mehr auf einem Namen.
- Der Demo-Modus füllt Heute, Einträge, Rückblick und Träume, auf Handy und Tablet angesehen. Ein Test legt echte Einträge und einen Entwurf an, schreibt, ändert und löscht in der Demo, startet neu und schaltet aus: Datenbank und versiegelter Speicher sind danach Byte für Byte gleich.
- Export, Import und Alles löschen sind in der Demo gesperrt. Im Release-Build fehlt der Schalter.
