# Alles für die Stores

Stand 25.12.2026. Was hier fertig liegt, was noch du machen musst und was nur ein Anwalt klären kann.

## Fertig

| Was | Wo |
|---|---|
| Titel, Kurztext, Beschreibung, Neuigkeiten, Apple Untertitel und Stichworte in 9 Sprachen | `texte/<sprache>.json` |
| Google Bilder: Feature Grafik 1024 x 500, 6 Telefonbilder 1080 x 1920, 4 Tabletbilder 1920 x 1080, Deutsch und Englisch | `bilder/google/` |
| Icon 512 x 512 | `bilder/google/icon-512.png` |
| Apple Bilder 1320 x 2868 als Entwurf. Sie zeigen die Android App. Mit einer iPhone Version müssen die App Bilder ausgetauscht werden | `bilder/apple-entwurf/` |
| Antworten für das Data safety Formular und die App Inhalte | `GOOGLE-PLAY.md` |
| Angaben für den App Store | `APPLE.md` |
| Datenschutzerklärung Deutsch und Englisch, auch offline in der App | `../../legal/` |

Bilder neu bauen: Texte in `texte/` ändern, dann `node docs/store/bau/bauen.js`. Die App Bilder in `app/` kommen aus dem Test `StoreShots`.
Übersetzungen außer Deutsch und Englisch hat kein Muttersprachler geprüft.

## Das machst du vor der Veröffentlichung

1. `legal/anbieter.properties` ausfüllen: Name, Anschrift, E-Mail. Das steht danach in der App, auf der Homepage und in der Erklärung. Ohne diese Angaben baut Gradle kein Paket für Google Play (`bundleRelease`).
2. Homepage online stellen und die Adresse von `datenschutz.html` in der Play Console eintragen.
3. Data safety, Gesundheitserklärung, Altersfreigabe und Zielgruppe 18+ ausfüllen, Vorlage in `GOOGLE-PLAY.md`.
4. Privates Entwicklerkonto nach dem 13.11.2023: geschlossener Test mit 12 Leuten, 14 Tage am Stück.
5. Mit Abo bist du in der EU Händler. Anschrift und Kontakt werden dann im Store gezeigt.
6. Pro ist im Release für alle offen, weil es noch nichts zu kaufen gibt (`SELLING` in `Pro.kt`). Erst umstellen, wenn das Abo in der Play Console angelegt ist und der Server für die KI steht.
7. Kommt der Server, gehören die Absätze aus `SERVER-DE.md` und `SERVER-EN.md` in die Erklärung, und Data safety ändert sich.

## In der App erledigt

* Datenschutzerklärung in den Einstellungen, unter „Über Still“ und auf der Kaufseite
* „KI-Antwort melden“ unter jeder KI Antwort, dazu der Hinweis, dass sie falsch sein kann und kein ärztlicher Rat ist
* Vor dem Rückblick steht, wie viele Texte und Zeichen das Gerät verlassen
* Sprachpaket lädt erst nach dem Antippen, mit Größe und Herkunft
* Alles löschen, Rückblicke löschen, KI Schlüssel entfernen
* Kostenlose Hilfe im eigenen Land, Quellcode, Impressum
* Der Schalter zum Testen der Bezahlschranke fehlt im Release

## Nur ein Anwalt

Einwilligung nach Art. 9 DSGVO, Übermittlung in Drittländer, Bedingungen von Gemini, Groq und NVIDIA, Impressum, AGB und Widerruf beim Abo, AI Act, Abgrenzung zum Medizinprodukt, CC BY SA der Sprachmodelle. Dieses Paket ist keine Rechtsberatung und garantiert keine Freigabe durch Google oder Apple.
