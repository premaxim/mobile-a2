# Störungsmelder

Android-App (Kotlin, Jetpack Compose) zum Melden von Störungen. Ein eigenes Backend (FastAPI)
prüft die Anmeldung, lässt ein lokales Sprachmodell (Ollama) eine Priorität vorschlagen, validiert
die Antwort und speichert die Meldung in Cloud Firestore (`europe-west3`). Jede Person sieht nur
ihre eigenen Meldungen. Der Stand des ursprünglichen Vibe-Coding-Prototyps ist der Tag `prototyp`.

## Einrichtung

### 1. Firebase (Spark-Tarif, ohne Kreditkarte)

1. In der [Firebase-Konsole](https://console.firebase.google.com) ein Projekt anlegen.
2. **Firestore Database** erstellen, Standort `europe-west3 (Frankfurt)`, Produktionsmodus.
   Unter *Regeln* den Inhalt von `firestore.rules` einfügen und veröffentlichen.
3. **Authentication** aktivieren, Anbieter **E-Mail/Passwort** einschalten.
4. Android-App mit dem Paketnamen `de.hs.stoerungsmelder` hinzufügen und `google-services.json`
   nach `android/app/` legen (wird nicht eingecheckt).
5. *Projekteinstellungen → Dienstkonten → Neuen privaten Schlüssel generieren*. Die JSON-Datei
   außerhalb des Repositorys ablegen und den Pfad in `.env` bei `FIREBASE_DIENSTKONTO` eintragen.

### 2. Sprachmodell

```bash
ollama pull qwen2.5:7b
```

### 3. Backend

```bash
cp .env.example .env        # Werte anpassen
cd server
python3 -m venv .venv && . .venv/bin/activate
pip install -r requirements.txt
python -m pytest -q
python -m uvicorn app.main:app --host 127.0.0.1 --port 8000
```

### 4. App

Ordner `android/` in Android Studio öffnen und starten. Unverschlüsseltes HTTP ist nur im
Debug-Build erlaubt, Release-Builds verlangen HTTPS.

- **Emulator:** `SERVER_URL=http://10.0.2.2:8000`, Backend mit `--host 127.0.0.1` starten.
- **Echtes Gerät im selben WLAN:** `SERVER_URL=http://<IP des Rechners>:8000`, Backend mit
  `--host 0.0.0.0` starten. Nach einer Änderung der `.env` die App neu bauen.

## Schnittstelle

| Methode | Pfad | Beschreibung |
|---|---|---|
| `POST` | `/meldungen` | Meldung anlegen, Body `{"beschreibung": "..."}`, Header `Authorization: Bearer <ID-Token>` |
| `GET` | `/meldungen` | Eigene Meldungen (höchstens 50) |
| `GET` | `/health` | Lebenszeichen |

Die Priorität ist `hoch`, `mittel`, `niedrig` oder `unbewertet`, wenn das Modell nicht oder
ungültig geantwortet hat (`ki_status`: `ok`, `ungueltig`, `zeitueberschreitung`,
`nicht_erreichbar`).
