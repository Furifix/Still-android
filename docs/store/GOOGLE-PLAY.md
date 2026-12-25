# Google Play: Antworten und Checkliste (Stand 25.12.2026)

Pfade ohne Ordner meinen app/src/main/java/shop/realitaetcheck/still/. Die Antworten sind Vorschläge. Verbindlich ist, was die Play Console beim Ausfüllen fragt.

## 1. Datenflüsse laut Code

| Daten | Ziel | Auslöser | Code |
|---|---|---|---|
| Einträge, Träume, Stimmungen | nur Gerät, AES GCM | Schreiben | Journal.kt (Vault, JournalDatabase), Sicherung aus: AndroidManifest.xml:8 und res/xml/still_data_extraction.xml |
| Text, Datum, Schlüssel | Gemini, Groq, NVIDIA oder eigener Server, nur HTTPS | „Einmal senden“ | Provider.kt:13 bis 19 und 97 bis 137, Editor.kt:315 bis 339, Journal.kt Funktionen reflect und interpret |
| Testsatz, Schlüssel | derselbe Anbieter | „Verbinden“ | Journal.kt connectProvider |
| IP, Dateiabruf | huggingface.co, github.com | zuerst nur nach Tippen auf „Sprachpaket laden“, danach auch automatisch im WLAN, etwa nach einem Sprachwechsel | VoiceModel.kt, VoicePage.kt, Welcome.kt PackLine, Journal.kt tuneVoice |
| Ton | nur Gerät (eigenes Ohr) | Mikrofon | Ear.kt (PhoneMic, Hearing), Speech.kt:37 |
| Ton | Android Spracherkennung, evtl. Server des Anbieters | nach Hinweis | Speech.kt:42 bis 87, Scribe.kt:66 bis 67, App.kt:255 |
| Kaufdaten | Google Play Billing 8.3.0 | Pro Seite oder laufendes Abo | Pro.kt:30 bis 71, app/build.gradle |
| Stimmung, Datum, Zeit | Wear Data Layer zum Telefon | Antippen auf der Uhr | wear CheckIn send(), Wrist.kt, AndroidManifest.xml:21 |
| Foto | nur Gerät | Licht einfangen | Caught.kt:127 bis 135 |
| Monatsbild, Exportdatei | Ziel nach Wahl des Nutzers | Teilen, Export | Caught.kt:216 bis 222, Export.kt, Preferences.kt:400 |
| Benachrichtigungen | nur Gerät | Erinnerung | Reminders.kt:68 bis 102 |

Nicht gefunden: eigene Server, Werbung, Analyse, Crashberichte, Konto. Sync.kt ist nicht angeschlossen (NoServer).

## 2. Data safety Formular

Regel: „Erhoben“ ist alles, was das Gerät verlässt. „Geteilt“ gilt nicht, wenn der Nutzer die Übertragung selbst auslöst und erwartet oder ausdrücklich zustimmt. Quelle: https://support.google.com/googleplay/android-developer/answer/10787469

| Feld | Antwort | Begründung | Code |
|---|---|---|---|
| Erhebt oder teilt die App Nutzerdaten? | Ja | KI Texte und Spracheingabe können das Gerät verlassen | Provider.kt, Speech.kt |
| Verschlüsselt bei der Übertragung? | Ja | Nur HTTPS, Klartext verboten | AndroidManifest.xml:12, Provider.kt:104 |
| Konto erstellen? | Nein, keine Anmeldung | Kein Konto vorhanden | Sync.kt NoServer |
| Löschung beantragen möglich? | Nein (vorsichtig) | Wir halten keine Daten. Bei Anbietern können wir nicht löschen | Journal.kt delete löscht nur lokal |
| App Aktivität: Andere nutzergenerierte Inhalte | Erhoben Ja, Geteilt Nein, optional, nicht flüchtig, Zweck App Funktionalität | Journaltext an KI nach Zustimmung. Konservativ, obwohl wir nichts erhalten | Editor.kt:315 |
| Gesundheit: Gesundheitsinfos | Erhoben Ja, Geteilt Nein, optional, Zweck App Funktionalität | Texte und Träume können Befinden enthalten. Anwalt kann anders werten | Provider.kt, Journal.kt interpret |
| Audio: Sprachaufnahmen | Erhoben Ja, Geteilt Nein, optional, Zweck App Funktionalität | Nur beim Ausweichweg über den Systemdienst. Vorsichtige Angabe | Speech.kt:42 |
| Finanzen: Kaufverlauf | Nein, solange kein eigener Server | Google wickelt ab, die App sendet nichts an uns | Pro.kt |
| Standort, Kontakte, Kalender, Nachrichten, Web | Nein | Keine Rechte, kein Code | AndroidManifest.xml |
| Fotos und Videos | Nein | Nur auf dem Gerät | Caught.kt |
| Persönliche Angaben (Name, E-Mail) | Nein | Name bleibt lokal | Journal.kt |
| App Leistung, Geräte IDs | Nein, vorher prüfen | Die Billing Bibliothek kann Diagnose an Google senden. Zusammengeführtes Manifest und Googles Hinweise zu Billing prüfen | app/build.gradle |

IP beim Paketdownload ist kein eigener Datentyp, solange sie nicht zur Ortung dient. Uhr: Die Datenschicht ist laut Google Ende zu Ende verschlüsselt und zählt dann nicht als Erhebung. Diesen Punkt habe ich nicht an der Google Quelle geprüft.

Kommt der eigene Server: Kaufverlauf, Nutzer ID, Texte neu angeben, Löschweg ergänzen.

## 3. Seite „App Inhalte“

| Feld | Antwort | Begründung |
|---|---|---|
| Datenschutzerklärung | öffentliche URL, kein PDF, ohne Ländersperre | `homepage/web/datenschutz.html` und `en/privacy.html` hosten |
| Werbung | Nein | keine Werbebibliothek in app/build.gradle |
| App Zugriff | Alle Funktionen ohne Login. Für Prüfer: Testschlüssel oder Anleitung zur KI hinterlegen. Sperre ist standardmäßig aus | KI braucht eigenen Schlüssel (Preferences.kt:511) |
| Inhaltsbewertung | IARC ehrlich ausfüllen: keine Gewalt, keine Nutzerinteraktion, KI Texte nennen, Käufe ja | |
| Zielgruppe | nur 18 und älter | Gemini verlangt 18, keine Kinderfunktionen |
| Nachrichten App | Nein | |
| Behörden App | Nein | |
| Finanzfunktionen | Keine | |
| Gesundheits Apps | „Stressmanagement, Entspannung, geistige Fitness“ | Stimmungen und Reflexion. „Mental and Behavioral Health“ nur wählen, wenn du Hilfe oder Beratung bewirbst. Das könnte als medizinisch gelten |
| Werbe ID | Nein | im zusammengeführten Manifest prüfen |
| Berechtigungen | keine Erklärungsformulare erwartet | INTERNET, ACCESS_NETWORK_STATE, RECORD_AUDIO, POST_NOTIFICATIONS |

## 4. Checkliste der Richtlinien

| Richtlinie | Stand | Was |
|---|---|---|
| Nutzerdaten https://support.google.com/googleplay/android-developer/answer/10144311 | erledigt | Erklärung in der App, Hinweis vor KI und Spracheingabe |
| Data safety (Link oben) | Entwickler | Formular ausfüllen |
| KI Inhalte https://support.google.com/googleplay/android-developer/answer/13985936 | erledigt | „KI-Antwort melden“ unter jeder Antwort. Ohne E-Mail in `legal/anbieter.properties` öffnet sich dafür GitHub, mit E-Mail eine Nachricht an dich |
| Gesundheits Erklärung https://support.google.com/googleplay/android-developer/answer/14738291 | Entwickler | Jede App muss sie ausfüllen. Hinweis „kein medizinischer Rat“ ergänzen |
| Abos https://support.google.com/googleplay/android-developer/answer/9900533 | erledigt bis auf Bedingungen | Preis, Zeitraum, Verlängerung, Kündigung, Datenschutz und was frei bleibt stehen auf dem Angebot. Nutzungsbedingungen brauchst du noch |
| Kontolöschung https://support.google.com/googleplay/android-developer/answer/13327111 | nicht anwendbar | kein Konto |
| Zielgruppe https://support.google.com/googleplay/android-developer/answer/9867159 | Entwickler | 18+ wählen |
| Kontotyp https://support.google.com/googleplay/android-developer/answer/13634885 | Entwickler | Organisation nur für medizinische und Forschungs Apps. Stressmanagement braucht keine |
| Testpflicht https://support.google.com/googleplay/android-developer/answer/14151465 | Entwickler | Private Konten nach dem 13.11.2023: geschlossener Test mit mindestens 12 Testern, 14 Tage am Stück, dann Produktion beantragen |
| Händlerstatus EU (DSA) | Entwickler | Mit Abo bist du Händler. Anschrift und Kontakt werden öffentlich angezeigt |

## 5. Store Grafiken

Quelle: https://support.google.com/googleplay/android-developer/answer/9866151

| Teil | Maß |
|---|---|
| Icon | 512 x 512, PNG 32 Bit, höchstens 1024 KB |
| Feature Grafik | 1024 x 500, JPEG oder PNG 24 Bit ohne Alpha |
| Telefon | 2 bis 8 Bilder, je Seite 320 bis 3840 px, empfohlen mindestens 4 in 1080 x 1920, höchstens 8 MB, lange Seite höchstens 2,3 mal die kurze |
| Tablet | mindestens 4, 1080 bis 7680 px, 16:9 oder 9:16 |
| Wear OS | 1:1, mindestens 384 x 384, nur App Oberfläche, keine Rahmen |

Release Builds sperren Screenshots (MainActivity.kt:45). Bilder mit dem Preview oder Debug Build machen.

## 6. Nur ein Anwalt kann klären

* Ob du für reine Gerätedaten Verantwortlicher bist, und ob KI mit eigenem Schlüssel deine Verarbeitung ist.
* Art. 9 DSGVO: reicht „Einmal senden“ als ausdrückliche Einwilligung.
* Übermittlung in Drittländer und welche Grundlage je Anbieter gilt.
* Gemini: Die Bedingungen erlauben für Nutzer in EWR, Schweiz und UK nur bezahlte Dienste und verlangen 18 Jahre (https://aistudio.google.com/docs/terms). Die App bietet Gemini mit eigenem, oft kostenlosem Schlüssel an.
* NVIDIA und Groq: ob die kostenlosen Zugänge in einer veröffentlichten App erlaubt sind. Nicht geprüft.
* Impressum (DDG), AGB, Widerrufsrecht beim Abo, Kündigungsbutton bei Verkauf über eigene Seite.
* AI Act Art. 50 (Kennzeichnung), ob eine Datenschutz Folgenabschätzung oder ein Datenschutzbeauftragter nötig ist (spätestens beim eigenen Server prüfen).
* Abgrenzung zum Medizinprodukt, wenn mit seelischer Gesundheit geworben wird.
* Lizenzpflichten der Sprachmodelle (CC BY SA) bei einem bezahlten Produkt.
