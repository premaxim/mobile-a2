# Störungsmelder

Android-App (Kotlin, Jetpack Compose) zum Melden von Störungen. Die App schlägt per Gemini eine Priorität vor; ein kleiner Python-Server speichert die Meldungen.

## Starten

1. `.env.example` nach `.env` kopieren und `GEMINI_API_KEY` eintragen.
2. Server:
   ```bash
   cd server
   python3 -m venv .venv && . .venv/bin/activate
   pip install -r requirements.txt
   python server.py
   ```
   Läuft auf Port 8000 (`curl http://localhost:8000/meldungen`).
3. App: Ordner `android/` in Android Studio öffnen und auf dem Emulator starten.
