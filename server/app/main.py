"""Backend des Störungsmelders: vermittelt zwischen App, Sprachmodell und Firestore."""
import logging
from functools import lru_cache

import firebase_admin
from fastapi import Depends, FastAPI, Header, HTTPException, Response
from firebase_admin import auth as fb_auth
from firebase_admin import credentials, firestore
from pydantic import BaseModel, Field, field_validator

from . import config
from .klassifizierung import klassifiziere
from .ratelimit import RateLimit
from .speicher import FirestoreSpeicher, Speicher

log = logging.getLogger("stoerungsmelder")
logging.basicConfig(level=logging.INFO)

app = FastAPI(
    title="Störungsmelder",
    docs_url="/docs" if config.API_DOKU else None,
    redoc_url=None,
    openapi_url="/openapi.json" if config.API_DOKU else None,
)
rate_limit = RateLimit(config.LIMIT_PRO_MINUTE, config.LIMIT_PRO_TAG)


@lru_cache
def _firebase():
    if not config.FIREBASE_DIENSTKONTO:
        raise RuntimeError("FIREBASE_DIENSTKONTO ist nicht gesetzt")
    return firebase_admin.initialize_app(credentials.Certificate(config.FIREBASE_DIENSTKONTO))


def speicher() -> Speicher:
    return FirestoreSpeicher(firestore.client(_firebase()))


def angemeldete_person(authorization: str = Header(default="")) -> str:
    """Prüft das Firebase-ID-Token und liefert die uid. Ohne gültiges Token gibt es 401."""
    if not authorization.startswith("Bearer "):
        raise HTTPException(401, "Anmeldung erforderlich")
    try:
        return fb_auth.verify_id_token(authorization[7:], app=_firebase())["uid"]
    except Exception:
        raise HTTPException(401, "Anmeldung ungültig")


class NeueMeldung(BaseModel):
    model_config = {"extra": "forbid"}
    beschreibung: str = Field(min_length=3, max_length=config.MAX_BESCHREIBUNG)

    @field_validator("beschreibung")
    @classmethod
    def bereinigen(cls, wert: str) -> str:
        wert = wert.strip()
        if len(wert) < 3:
            raise ValueError("Beschreibung zu kurz")
        return wert


@app.get("/health")
def health():
    return {"ok": True}


@app.post("/meldungen", status_code=201)
def meldung_anlegen(
    meldung: NeueMeldung,
    response: Response,
    uid: str = Depends(angemeldete_person),
    ablage: Speicher = Depends(speicher),
):
    warten = rate_limit.pruefen(uid)
    if warten:
        raise HTTPException(429, "Zu viele Meldungen, bitte später erneut versuchen",
                            headers={"Retry-After": str(warten)})
    ergebnis = klassifiziere(meldung.beschreibung)
    gespeichert = ablage.anlegen({
        "uid": uid,
        "beschreibung": meldung.beschreibung,
        "prioritaet": ergebnis.prioritaet,
        "ki_status": ergebnis.ki_status,
        "begruendung": ergebnis.begruendung,
        "modell": ergebnis.modell,
    })
    # Nur Metadaten loggen, keine Inhalte
    log.info("Meldung %s angelegt, ki_status=%s, tokens=%s", gespeichert["id"],
             ergebnis.ki_status, ergebnis.usage.get("total_tokens"))
    return gespeichert


@app.get("/meldungen")
def eigene_meldungen(uid: str = Depends(angemeldete_person), ablage: Speicher = Depends(speicher)):
    return ablage.eigene(uid, 50)
