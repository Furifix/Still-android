# Datenschutzerklärung für die App Still

Stand: 25.12.2026

Diese Erklärung gilt für die Android App Still (Paketname shop.realitaetcheck.still) und die zugehörige Uhren App für Wear OS.

## 1. Verantwortlicher

[NAME]
[ANSCHRIFT]
E-Mail: [E-MAIL]

## 2. Das Wichtigste

* Deine Einträge, Träume und Stimmungen bleiben auf deinem Gerät.
* Still braucht kein Konto.
* Wir betreiben derzeit keinen Server für die App.
* Still enthält keine Werbung und keine Analyse.
* Daten verlassen dein Gerät nur in den Fällen aus den Abschnitten 6 bis 11 (Sprachpaket, Spracheingabe, KI, Käufe, Uhr, Teilen und Export).

## 3. Was auf deinem Gerät bleibt

Gespeichert werden: Einträge, Träume, Titel, Stimmungen, Schlagwörter, Datum, Entwürfe, eigene Fragen und Wörter, Rückblicke, Antworten der KI, dein Name in der App, Einstellungen und dein KI Schlüssel.

Einträge, Entwürfe, Rückblicke, persönliche Angaben und der KI Schlüssel werden mit AES verschlüsselt. Der Schlüssel dafür liegt im Android Keystore. Einfache Einstellungen wie Farbe, Sprache oder Zeitpunkte für Erinnerungen werden ohne diese zusätzliche Verschlüsselung gespeichert.

Die Sicherung von Android in die Cloud und die Übertragung auf ein neues Gerät sind für Still ausgeschaltet. Du kannst Still mit Fingerabdruck, Gesicht oder PIN sperren. Die Prüfung macht Android. Wir erhalten keine biometrischen Daten.

Stimmungen aus deinem Text erkennt Still nur auf dem Gerät.

Wir selbst haben auf diese Daten keinen Zugriff.

## 4. Mikrofon

Still nutzt das Mikrofon nur, wenn du die Spracheingabe startest. Mit dem eigenen Sprachpaket wird deine Stimme nur auf dem Gerät in Text umgewandelt. Der Ton liegt kurz im Arbeitsspeicher und wird nicht gespeichert.

Ohne Sprachpaket nutzt Still die Spracherkennung deines Geräts. Siehe Abschnitt 7.

## 5. Kamera, Fotos, Benachrichtigungen

**Licht einfangen:** Du kannst ein Foto aufnehmen oder auswählen. Die Aufnahme macht die Kamera App deines Geräts. Die Auswahl läuft über die Fotoauswahl von Android. Still berechnet auf dem Gerät drei Farben. Still speichert das Foto nicht und sendet es nicht.

**Benachrichtigungen:** Erinnerungen entstehen nur auf deinem Gerät. Du kannst sie jederzeit abschalten. Still prüft dafür auf dem Gerät, ob du an dem Tag schon geschrieben hast.

## 6. Internet und Sprachpakete

Ein Sprachpaket ist eine Datei mit einem Spracherkennungsmodell. Still lädt es von Hugging Face (Hugging Face, Inc., USA). Das polnische Paket kommt von GitHub (GitHub, Inc., USA). Dabei sieht der jeweilige Server deine IP Adresse, den Zeitpunkt, die angefragte Datei und technische Angaben zur Verbindung. Deine Einträge werden dabei nicht gesendet.

Das Laden beginnt, wenn du es antippst. Es kann auch von allein beginnen: Wenn du nach der Einrichtung die Spracheingabe von Still nutzen kannst, lädt Still das Paket deiner Sprache in einem Netz ohne Datenlimit. Du kannst das Laden abbrechen und das Paket in den Einstellungen entfernen.

Rechtsgrundlage: Art. 6 Abs. 1 lit. b DSGVO.

## 7. Spracheingabe deines Geräts

Ist kein Sprachpaket da, nutzt Still die Spracherkennung von Android. Kann dein Gerät Sprache selbst erkennen, bleibt der Ton dort. Sonst fragt Still vorher um dein Einverständnis. Dann kann der Anbieter der Spracherkennung deine Stimme erhalten, zum Beispiel Google. Für diese Verarbeitung gelten die Regeln dieses Anbieters.

Rechtsgrundlage: deine Einwilligung, Art. 6 Abs. 1 lit. a und Art. 9 Abs. 2 lit. a DSGVO.

## 8. Freiwillige KI Funktionen

Die KI ist ausgeschaltet, bis du sie selbst einrichtest. Du wählst den Anbieter und trägst deinen eigenen Schlüssel oder deine eigene Serveradresse ein.

Zur Wahl stehen:
* Google Gemini (Google)
* Groq (Groq, Inc., USA)
* NVIDIA (NVIDIA Corporation, USA)
* Ollama, ein OpenAI kompatibler Server oder ein eigener Server

**Vor jedem Senden eines Textes fragt Still dich.** Erst mit „Einmal senden“ geht etwas hinaus.

Gesendet werden:
* der Text und sein Datum
* dein Schlüssel zur Anmeldung beim Anbieter
* wenn du „Frühere Einträge mitsenden“ einschaltest, bis zu vier frühere Einträge oder Träume
* beim Rückblick alle abgeschlossenen Texte des gewählten Zeitraums, bis zu einer festen Höchstlänge

Name, Titel, Stimmung und Schlagwörter werden nicht als eigene Angaben mitgesendet. Was du selbst in den Text schreibst, wird mitgesendet.

Beim Verbinden schickt Still zur Prüfung einen erfundenen Testsatz mit deinem Schlüssel.

Die Verbindung ist mit HTTPS verschlüsselt. Der Anbieter kann den Text lesen. Er sieht auch deine IP Adresse. Er verarbeitet die Daten nach seinen eigenen Regeln, möglicherweise außerhalb der EU, etwa in den USA. Er kann sie speichern oder auswerten. Lies seine Regeln vor der Nutzung. Manche Anbieter nutzen Texte aus kostenlosen Zugängen zum Verbessern ihrer Modelle und lassen Menschen mitlesen.

Texte aus einem Journal können Angaben zur Gesundheit, zum Sexualleben, zur Religion oder zur politischen Meinung enthalten. Rechtsgrundlage ist deshalb deine ausdrückliche Einwilligung, Art. 6 Abs. 1 lit. a und Art. 9 Abs. 2 lit. a DSGVO. Du kannst sie jederzeit für die Zukunft widerrufen: Sende nichts mehr oder schalte „KI verwenden“ aus. Bereits Gesendetes musst du beim Anbieter löschen lassen.

Antworten der KI können falsch sein. Sie sind kein medizinischer oder psychologischer Rat. Still trifft keine automatisierten Entscheidungen über dich.

## 9. Still Pro und Käufe über Google Play

Still Pro ist als Abo vorgesehen. Den Kauf wickelt Google Play ab (Google Ireland Limited). Wir erhalten keine Kartendaten. Die App fragt bei Google ab, ob ein Abo läuft, und speichert auf dem Gerät nur, dass es freigeschaltet ist. Google verarbeitet dabei Daten nach seiner eigenen Datenschutzerklärung: https://policies.google.com/privacy. Die Kaufbibliothek von Google kann dafür technische Daten an Google senden. In der Play Console sehen wir Angaben zu Bestellungen, wie Google sie Entwicklern bereitstellt.

Rechtsgrundlage: Art. 6 Abs. 1 lit. b und c DSGVO.

## 10. Uhr

Auf der Uhr wählst du eine Stimmung. Die Uhr übergibt Stimmung, Datum und Zeitpunkt über die Wear Datenschicht der Google Play Dienste an dein Telefon. Je nach Verbindung kann das auch über Server von Google laufen. Nach dem Speichern auf dem Telefon wird der Übergabeeintrag gelöscht. Die Uhren App speichert kein Journal.

## 11. Teilen und Export

Du kannst einen Monat als Bild teilen. Das Bild zeigt Farben, den Monatsnamen und „Still“, keine Texte. Du kannst alle Daten als Datei exportieren und wieder einlesen. Den Speicherort wählst du. Liegt er bei einem Cloud Dienst, gelten dessen Regeln.

**Achtung:** Ein Export ohne Passwort ist für jeden lesbar, der die Datei hat. Ein Export mit Passwort ist verschlüsselt. Das Passwort lässt sich nicht zurücksetzen.

## 12. Wenn du uns schreibst

Wir verarbeiten deine E-Mail Adresse und deine Nachricht, um zu antworten. Rechtsgrundlage ist Art. 6 Abs. 1 lit. f DSGVO. Wir löschen die Nachricht, wenn die Sache erledigt ist und keine Pflicht zur Aufbewahrung besteht.

## 13. Empfänger und Länder außerhalb der EU

Empfänger sind nur die oben genannten Stellen, und nur im jeweiligen Fall. Bei Anbietern in den USA können Behörden unter Umständen auf Daten zugreifen. Grundlage für Übermittlungen sind je nach Anbieter ein Angemessenheitsbeschluss (EU US Data Privacy Framework), Standardvertragsklauseln oder deine ausdrückliche Einwilligung nach Art. 49 Abs. 1 lit. a DSGVO. Wir verkaufen keine Daten.

## 14. Speicherdauer und Löschen

Daten auf deinem Gerät bleiben, bis du sie löschst. Einzelne Einträge und Träume löschst du in der App. Alles auf einmal löschst du über die Android Einstellungen unter Apps, Still, Speicher, „Daten löschen“, oder durch Deinstallieren. Exportierte Dateien und geteilte Bilder musst du selbst löschen. Daten bei KI Anbietern, Google, Hugging Face oder GitHub löschst du nach deren Regeln.

## 15. Kinder

Still richtet sich nicht an Kinder. Die KI Funktionen sind nur für Personen ab 18 Jahren gedacht. Beachte auch das Mindestalter deines Anbieters.

## 16. Deine Rechte

Du hast das Recht auf Auskunft, Berichtigung, Löschung, Einschränkung, Datenübertragbarkeit und Widerspruch (Art. 15 bis 21 DSGVO). Eine Einwilligung kannst du jederzeit für die Zukunft widerrufen. Schreib an [E-MAIL]. Für Daten, die nur auf deinem Gerät liegen, haben wir nichts, was wir herausgeben oder löschen könnten.

Du kannst dich bei einer Datenschutzaufsicht beschweren, zum Beispiel an deinem Wohnort.

Du musst keine Daten angeben. Ohne die freiwilligen Funktionen kannst du Still trotzdem zum Schreiben nutzen.

## 17. Erst gültig, wenn verfügbar: KI im Abo über unseren Server

**Dieser Abschnitt gilt noch nicht.** Er gilt erst, wenn die Funktion in der App angeboten wird. Vorher werden die Platzhalter ausgefüllt.

* Dein Text geht erst nach deiner Zustimmung an unseren Server bei [HOSTER, LAND] und von dort an [KI ANBIETER, LAND].
* Verarbeitet werden: Text, Datum, Sprache, Nachweis des Kaufs, Zähler der Anfragen, IP Adresse.
* Zweck: Antwort liefern, Abo prüfen, Missbrauch verhindern.
* Texte und Antworten werden [nicht gespeichert / FRIST]. Technische Protokolle werden nach [FRIST] gelöscht. Sie enthalten keine Texte.
* Die Texte werden nicht zum Training genutzt. [Nur behaupten, wenn vertraglich gesichert.]
* Mit Dienstleistern bestehen Verträge zur Auftragsverarbeitung nach Art. 28 DSGVO.
* Rechtsgrundlagen: Art. 6 Abs. 1 lit. b, Art. 9 Abs. 2 lit. a, für den Schutz vor Missbrauch Art. 6 Abs. 1 lit. f DSGVO.

## 18. Änderungen

Ändert sich die App, passen wir diese Erklärung an. Es gilt die Fassung mit dem neuesten Datum. Vor neuen Übertragungen deiner Daten fragen wir dich in der App.
