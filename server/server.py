import json
import os
import uuid
from datetime import datetime

from fastapi import FastAPI
from pydantic import BaseModel

app = FastAPI(title="Störungsmelder")

DATEI = os.path.join(os.path.dirname(__file__), "meldungen.json")


class Meldung(BaseModel):
    beschreibung: str
    prioritaet: str


def laden():
    if not os.path.exists(DATEI):
        return []
    with open(DATEI, encoding="utf-8") as f:
        return json.load(f)


def speichern(meldungen):
    with open(DATEI, "w", encoding="utf-8") as f:
        json.dump(meldungen, f, ensure_ascii=False, indent=2)


@app.get("/meldungen")
def alle_meldungen():
    return laden()


@app.post("/meldungen")
def neue_meldung(meldung: Meldung):
    meldungen = laden()
    eintrag = {
        "id": str(uuid.uuid4()),
        "beschreibung": meldung.beschreibung,
        "prioritaet": meldung.prioritaet,
        "erstellt": datetime.now().isoformat(),
    }
    meldungen.append(eintrag)
    speichern(meldungen)
    print("Neue Meldung:", eintrag)
    return eintrag


@app.delete("/meldungen/{meldung_id}")
def meldung_loeschen(meldung_id: str):
    meldungen = [m for m in laden() if m["id"] != meldung_id]
    speichern(meldungen)
    return {"ok": True}


if __name__ == "__main__":
    import uvicorn

    uvicorn.run(app, host="0.0.0.0", port=8000)
