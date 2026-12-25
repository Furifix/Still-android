# KI-Nachfragen

Lokale Fragen funktionieren offline. Externe KI ist bei der Installation aus und gehört zu Still Pro. Pro darf sie höchstens 20-mal am Tag fragen. Vor jedem Senden zeigt Still, wohin welcher Text geht und was das für die Daten heißt. In **Einstellungen → KI-Nachfragen** wählst du einen Anbieter und trägst deinen Schlüssel ein. Adresse und Modell sind für NVIDIA, Gemini und Groq vorbelegt. Das Modell steht unter **Mehr einstellen**, eine Adresse fragt Still nur bei eigenen Servern ab. **Verbinden** sendet einen synthetischen Satz über die Farbe Blau und speichert erst, wenn eine Antwort kam. Die vorbelegten Modellnamen stammen aus den öffentlichen Listen der Anbieter und wurden nicht mit einem echten Schlüssel ausprobiert. Beim späteren Senden zeigt Still den Anbieter und den Host zur Freigabe an.

| Anbieter | Beispiel für die Basisadresse | App-Pfad |
| --- | --- | --- |
| OpenAI-kompatibel | `https://<dein-host>/v1` | `/chat/completions` |
| Ollama | `https://<dein-privater-host>` | `/api/chat` |
| NVIDIA NIM | `https://integrate.api.nvidia.com/v1` | `/chat/completions` |
| Gemini | `https://generativelanguage.googleapis.com/v1beta` | `/models/<modell>:generateContent` |
| Groq | `https://api.groq.com/openai/v1` | `/chat/completions` |
| Eigener Server (Browser-KI) | `https://<autorisierter-gateway-host>/v1` | `/chat/completions` mit einer Textnachricht |

Verwende bei Ollama eine autorisierte private Adresse mit einem vom Gerät als vertrauenswürdig anerkannten TLS-Zertifikat. Belasse den Modelldienst im privaten Netz. Das Gateway von Finn benötigt eine selbst verifizierte Basisadresse und die für dieses Gerät freigegebene Berechtigung. Der Cloudflare-Login für Finn Memory erfordert interaktive Authentifizierung. Der produktive Gateway-Vertrag und die Jobs-API waren für diese Entwicklung nicht zugänglich. Die Browser-KI-Option unterstützt den kompatiblen POST-Aufruf. Die App hat keine fest eingetragene Gateway-Adresse.

Prüfe für deinen Anbieter und dein Konto die geltenden Alters-, Lizenz-, Verfügbarkeits- und Datenschutzregeln, bevor du den Schalter für die erlaubte Nutzung bestätigst. Das gilt auch für die Dienste hinter einem Browser-Gateway. Bei NIM gelten die Quoten und Vertragsbedingungen des jeweiligen Zugangs. Ein im Client eingegebener Schlüssel ist gerätegebunden verschlüsselt, steht aber zur Laufzeit im Prozess zur Verfügung. Verwende einen separat widerrufbaren, eingeschränkten Schlüssel.

Still fragt nur nach einer expliziten Freigabe einer konkreten Aufgabe persönliche Inhalte an. Ein Schreibvorgang überträgt keinen Journaltext. Freigegebene Einzelaktionen können bei aktivierter Option bis zu vier frühere Texte einbeziehen. Ein Rückblick verwendet die angezeigte Auswahl fertiger Einträge für den Zeitraum. Sehr lange Inhalte werden begrenzt. Die App wartet auf echte vollständige Antworten und speichert Tagebuchzusammenfassungen und erzeugte Rückblicke lokal verschlüsselt. Sie überträgt keine Audiodateien an diese Schnittstellen.
