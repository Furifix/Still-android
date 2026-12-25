# Apple App Store: Vorbereitung (Stand 25.12.2026)

Es gibt noch keine iOS App. Alles hier gilt für eine iOS Fassung mit denselben Funktionen. Code Stellen zeigen auf die Android Vorlage.

## 1. App Privacy Details

Quelle: https://developer.apple.com/app-store/app-privacy-details/
„Erhoben“ heißt: Daten verlassen das Gerät und du oder Partner können länger darauf zugreifen, als die Anfrage braucht.

| Datentyp | Vorschlag | Begründung | Vorlage |
|---|---|---|---|
| Tracking | Nein | keine Werbung, keine Datenhändler | app/build.gradle |
| User Content, Other | angeben: App Funktionalität, nicht mit Identität verknüpft | KI Anbieter kann Text speichern | Provider.kt |
| Health and Fitness, Health | angeben, wie oben | Stimmung und Träume im Text | Journal.kt |
| Sensitive Info | prüfen lassen | freier Text kann alles enthalten | |
| Audio Data | angeben, falls Apple Spracherkennung mit Server genutzt wird. Bei reinem On Device nein | | Speech.kt |
| Purchases | Nein, solange kein eigener Server | | Pro.kt |
| Identifiers, Diagnostics, Location, Contacts, Photos | Nein | | |

Die Ausnahme für freiwillige Angaben passt nicht sicher. Darum angeben.

## 2. Privacy Manifest

Datei PrivacyInfo.xcprivacy. Quelle: https://developer.apple.com/documentation/bundleresources/privacy-manifest-files (die Seite ließ sich nicht lesen, Schlüsselnamen aus Modellwissen, vor Abgabe prüfen).

* NSPrivacyTracking: false. NSPrivacyTrackingDomains: leer.
* NSPrivacyCollectedDataTypes: wie Tabelle oben.
* NSPrivacyAccessedAPITypes: UserDefaults (CA92.1), Speicherplatz für den Paketdownload (E174.1), Dateizeitstempel nur falls genutzt (C617.1).
* Jede fremde Bibliothek (sherpa onnx, ONNX Runtime) braucht gegebenenfalls ein eigenes Manifest.

## 3. Richtlinien

Quelle: https://developer.apple.com/app-store/review/guidelines/

| Regel | Stand | Was |
|---|---|---|
| 5.1.1(i) Datenschutz | fehlt | Link in App Store Connect und in der App. Löschen und Widerruf beschreiben |
| 5.1.1(ii) Einwilligung | Vorlage gut | Zustimmung vor jedem Senden übernehmen. Widerruf leicht machen |
| 5.1.1(iii) Datensparsamkeit | gut | System Fotoauswahl nutzen, keine Vollrechte |
| 5.1.1(v) Kontolöschung | nicht anwendbar | kein Konto |
| 5.1.2(i) KI von Dritten | Vorlage gut, ergänzen | Anbieter nennen, ausdrückliche Erlaubnis vorher. Das tut Consent (Editor.kt:318). Rückblick Text korrigieren |
| 3.1.2 Abos | bauen | StoreKit, Titel, Dauer, Preis, Verlängerung, Wiederherstellen, Links zu Datenschutz und Nutzungsbedingungen (EULA) auf der Kaufseite und in den Store Angaben. Laufzeit mindestens 7 Tage, fortlaufender Nutzen |
| 3.1.1 | beachten | Freischalten nur per In App Kauf |
| 1.2 Nutzerinhalte und KI | bauen | Filter, Melden, Kontakt |
| 1.4.1 Medizin | beachten | keine Heilversprechen, Hinweis auf ärztlichen Rat |
| Purpose Strings | bauen | Mikrofon, Spracherkennung, Kamera, Face ID |

Altersfreigabe: Fragebogen ehrlich zu KI beantworten. Ziel 18+ wie bei Play. Verschlüsselung: Export Compliance in App Store Connect beantworten (AES zum Schutz eigener Daten). EU Händlerstatus angeben.

## 4. Screenshots

Quelle: https://developer.apple.com/help/app-store-connect/reference/app-information/screenshot-specifications
1 bis 10 je Größe, PNG oder JPEG, ohne Alpha.

| Gerät | Hochformat |
|---|---|
| iPhone 6,9 Zoll | 1260 x 2736, 1290 x 2796 oder 1320 x 2868 |
| iPhone 6,5 Zoll | 1284 x 2778 oder 1242 x 2688 |
| iPad 13 Zoll | 2064 x 2752 oder 2048 x 2732 |
| Watch | zum Beispiel 416 x 496 oder 422 x 514 |

Praktisch: 6,9 Zoll liefern, iPad nur wenn die App auf iPad läuft. Die Seite nennt 6,1 Zoll ebenfalls als Pflicht. In App Store Connect prüfen.

## 5. Nur ein Anwalt kann klären

Wie in GOOGLE-PLAY.md Abschnitt 6. Zusätzlich die EULA (Apple Standard oder eigene) und die CC BY SA Modelle unter den App Store Bedingungen.
