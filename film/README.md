# Die Filme von Still

Alle Filme kommen aus einer Datei, `komma.js`. Der Held ist das Komma aus dem Icon: Es hält den Tag an, wird zum Cursor, wird zum Tag im Kalender und wächst in die nächste Farbe.

## Rendern

Einmal vorbereiten: Node, Python mit numpy, ffmpeg, dann im Ordner `film`: `npm i playwright` und `npx playwright install chromium`.

```
python3 film/rendern.py                  alles
python3 film/rendern.py ganz-quer-de     nur ein Film
```

Die Filme liegen danach in `film/fertig/`. Mit Grafikkarte vorher `ANGLE=d3d11` (Windows), `metal` (Mac) oder `gl` (Linux) setzen. `PROBEN=32` macht die Bewegungsunschärfe feiner.
Nach einer Änderung am Bild den Ordner `film/bilder/<name>-x<tempo>` löschen, fertige Bilder werden sonst wiederverwendet.

Ansehen ohne Rendern: `python3 -m http.server` im Hauptordner, dann `http://localhost:8000/film/komma.html?film=ganz&format=quer&sprache=de`.

## Welche Filme

| Name | Länge | Haken | Zeigt | Wofür |
|---|---|---|---|---|
| ganz-quer | 16,7 s | Der Tag rast, ein Komma hält ihn an | alles | Video im Play Store (über YouTube) |
| ganz-hoch | 16,7 s | wie oben | alles | Reels, TikTok, Shorts, Anzeige |
| sprechen-hoch | 6,4 s | Zu müde zum Tippen, dann sprich. | Stimme wird Text | Anzeige für Leute, die Tagebuch immer aufgeben |
| monat-hoch | 5,7 s | Wie war dein November, weißt du es noch? | Der Monat als Bild | Anzeige zum Monatsende |
| traum-hoch | 8,2 s | Um sieben geträumt, um acht vergessen. | Träume und Rauch | Morgens posten |
| satz-hoch | 7,9 s | Kein Roman, ein Satz. | Schreiben, dann der Monat | Anzeige für Anfänger |
| android-hoch | 6,3 s | Schönes kommt zuerst fürs iPhone, diesmal nicht. | Die App auf dem Handy | Kommentare: „Android oder iPhone?“ |
| preis-hoch | 7,6 s | Null Euro, und was kriege ich? | Was kostenlos ist, dazu Still Pro als späteres Abo | Anzeige |
| privat-hoch | 5,9 s | Kein Konto, keine Werbung. | Die App auf dem Handy | Anzeige für Leute, die Apps misstrauen |

Jeder Film steht für sich. Alle gibt es auf Deutsch und Englisch.

## Tempo

`tempo.json` sagt für jeden Film, wie viel schneller er läuft als aufgeschrieben. Bild und Ton lesen dieselbe Zahl und bleiben zusammen. 1.5 heißt anderthalbmal so schnell. `preis` läuft langsamer, weil dort am meisten zu lesen ist. Im Browser ausprobieren: `&tempo=1.7` an die Adresse hängen.

## Ein Vorbild je Film

Jeder Film folgt im Stil genau einem Vorbild. Für alle Komma-Filme ist das der Film ElevenLabs × Bézier (@bezier_lab): ein Gegenstand trägt alles, ein Wort je Bild, volle Farbflächen, runde Übergänge, etwa alle 1,8 Sekunden ein großer Wechsel.
Für einen neuen Film zuerst das Vorbild messen: `python3 film/vorbild.py <Link oder Datei> <name>`. Das legt einen Bilderbogen in `film/vorbild/` und nennt Wechsel und Pausen. Übernommen werden Tempo, Aufbau und Art der Bewegung, nie Bilder, Ton, Text oder Marke.

## Ablauf des ganzen Films

Die Zeiten sind die aufgeschriebenen. Geteilt durch das Tempo ergeben sie die Zeit im fertigen Film.

| Zeit | Bild | Ton |
|---|---|---|
| 0,0 bis 2,5 | Aprikose. Vier Zeilen Alltag laufen immer schneller | Puls, der schneller wird |
| 2,5 bis 4,1 | Das Komma fällt hinein, die Buchstaben weichen aus und fliegen weg | Ein Schlag, dann Ruhe |
| 4,1 bis 6,0 | „Setz ein Komma,“ Das Komma landet hinter dem Wort und wächst | Erster Akkord |
| 6,0 bis 9,3 | Blau. Das Komma tippt „Heute war leicht wie lange nicht“ | Tasten |
| 9,3 bis 12,3 | Aprikose. Striche einer Stimme werden Buchstaben | Kleine Töne statt Sprache |
| 12,3 bis 15,5 | Die Fläche war ein Tag. Rückwärts bis zum ganzen Monat | Töne steigen auf |
| 15,5 bis 18,9 | Schwarz. Die Träume im Rauch aus der App | Weite Fläche |
| 18,9 bis 22,3 | Zitrone. Das Handy mit fünf echten Seiten | Weiches Wischen |
| 22,3 bis 25,0 | Zwei Kommata werden das Zeichen von Still | Zwei Töne |

Der Ton ist in `ton.py` ausgerechnet, ohne fremde Musik und ohne Stimme. Die Texte stehen oben in `komma.js` und in `HAKEN`.
Alle Einträge und Träume sind erfunden. Was die Filme zeigen, kann die App. Kein Preis, keine Nutzerzahlen, kein Heilversprechen, kein iPhone.
