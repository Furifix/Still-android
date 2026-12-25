# Gestaltung

Still zeigt eine Frage, ein Licht und wenig dazwischen. Das Licht gehört zum Inhalt: Vor dem Schreiben folgt es der Tageszeit, danach der Stimmung des Eintrags. Es kommt als Fenster im Kalender, als Kreis bei den Stimmungen und als Fläche im geöffneten Eintrag wieder.

## Formen

- Eine Stimmung ist immer ein Kreis.
- Ein Tag ist immer ein rundes Fenster (42 × 52 dp, Radius 14). Im Rückblick wird es zur Kapsel (42 × 68 dp).
- Geräuchertes Glas liegt nur auf Handlungen: Schreiben, Sprechen, Abschluss und runde Knöpfe. Text, Listen und die Leiste mit Geführt, Frei und Kurz stehen ohne Glas.
- Der eigene Schalter trägt eine ruhige Farbe. Die Lichtverläufe der Regler unterscheiden sich voneinander.

## Schrift

Newsreader setzt Fragen und Seitentitel, Instrument Sans alles andere. Größen in sp:

| Newsreader | Handy | Tablet |
|---|---|---|
| Frage auf Heute | bis 30 | bis 44 |
| Frage beim Schreiben | bis 26 | bis 30 |
| Frage beim Sprechen und mit Tastatur | 22 | 22 |
| Seitentitel und Titel eines Eintrags | 30 | 30, neben einer zweiten Spalte 38 |
| Lange Titel eines Eintrags | 26 | 26 |

Instrument Sans kennt vier Größen (`Type` in `Design.kt`). Gleicher Rang heißt gleiche Größe:

| Name | Größe | Wofür |
|---|---|---|
| small | 13 | Navigation, Wochentage, zweite Zeile unter einem Datum |
| note | 15 | Daten, Hinweise, Gruppenüberschriften, Textlinks |
| text | 17 | Zeilen, alle Knöpfe, Auswahl, Lesetext |
| head | 20 | die eine betonte Zeile eines Blatts, Tageszahl in der Liste |

Außerhalb stehen nur der Eintrag selbst (Regler Textgröße), das Zitat der Woche (24) und die Uhr (52). Zwei Knöpfe nebeneinander teilen sich immer eine Größe; wird es eng, werden beide zusammen kleiner. Ein Test verhindert Größen außerhalb der Skala.

Der Text folgt der Schriftgröße des Systems und dem Regler Textgröße. Ab 150 Prozent stehen Schreiben und Sprechen untereinander.

## Licht

`palettes` in `Atmosphere.kt` enthält 13 Lichter. Die Nummern 0 bis 6 sind unverändert, damit gespeicherte Einträge ihre Farbe behalten.

| Tageszeit | Licht | | Stimmung | Licht |
|---|---|---|---|---|
| 5 bis 10 Uhr | Morgen | | Ruhig | Blaue Stunde |
| 10 bis 17 Uhr | Tag | | Leicht | Warmes Apricot |
| 17 bis 21 Uhr | Abendrot | | Wach | Grünes Licht |
| 21 bis 5 Uhr | Samtnacht | | Schwer | Dunkles Blau |
| | | | Unruhig | Glut |
| | | | Gemischt | Pflaumendämmerung |

Die Grundfläche ist #000000. Das Korn liegt nur auf dem Licht und bleibt an seiner Stelle. Beim Sprechen antwortet das Licht auf die Lautstärke.

## Bewegung

Alle Wege laufen über `Scene` in `Motion.kt`. Federn lassen sich jederzeit unterbrechen.

| Geste | Wirkung | Sichtbarer Weg |
|---|---|---|
| Woche nach unten ziehen | Kalender klappt auf | Datum antippen |
| Seite nach oben ziehen | Schreiben beginnt | Schreiben |
| Frage zur Seite wischen | andere Frage | Andere Frage |
| Mikrofon halten | Aufnahme, solange gehalten | Sprechen antippen |
| Eintrag zur Seite wischen | Nachbartag | Links am Ende des Eintrags |
| Blatt nach unten ziehen | Blatt schließt | Schließen |

Löschen ist nie eine Wischgeste.

**Zurück.** Jede Ebene nimmt an Androids vorausschauender Zurück-Geste teil und zeigt beim Ziehen ihr Ziel: Kalender, Eintrag, Schreiben, Aufnahme, Einstellungen, Unterseiten, Blätter und die Tabs. Loslassen schließt, Zurückschieben bricht ab. Eine laufende Aufnahme behält dabei ihren Text. Auf Heute übernimmt Android die Geste und zeigt den Startbildschirm.

**Text.** `Flow.kt` trennt Messen und Setzen. `prepare()` misst jedes Wort einmal, `flow()` rechnet danach nur noch mit Zahlen. Darum kann jedes Wort der Frage einzeln an seinen neuen Platz gleiten, und der diktierte Text bricht in jedem Bild neu um. Die Idee stammt von [Pretext](https://github.com/chenglou/pretext) von Cheng Lou, einer Bibliothek für den Browser. Still enthält davon keinen Code.

**Ruhe.** „Aus“ unter Bewegung und Androids Einstellung zum Entfernen von Animationen ersetzen Wege durch Überblendungen. Der Energiesparmodus, der Hintergrund und verdeckte Flächen halten das Licht an.
