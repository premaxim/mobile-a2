"""Speicherung der Meldungen in Cloud Firestore (Region europe-west3)."""
from typing import Protocol

from google.cloud import firestore as gfs


class Speicher(Protocol):
    def anlegen(self, daten: dict) -> dict: ...
    def eigene(self, uid: str, anzahl: int) -> list[dict]: ...


class FirestoreSpeicher:
    def __init__(self, client):
        self.sammlung = client.collection("meldungen")

    def anlegen(self, daten: dict) -> dict:
        ref = self.sammlung.document()
        ref.set({**daten, "erstellt": gfs.SERVER_TIMESTAMP})
        gespeichert = ref.get().to_dict()
        return _ausgabe(ref.id, gespeichert)

    def eigene(self, uid: str, anzahl: int) -> list[dict]:
        docs = self.sammlung.where(filter=gfs.FieldFilter("uid", "==", uid)).stream()
        liste = [_ausgabe(d.id, d.to_dict()) for d in docs]
        liste.sort(key=lambda m: m["erstellt"], reverse=True)
        return liste[:anzahl]


def _ausgabe(doc_id: str, d: dict) -> dict:
    erstellt = d.get("erstellt")
    return {
        "id": doc_id,
        "beschreibung": d["beschreibung"],
        "prioritaet": d["prioritaet"],
        "ki_status": d["ki_status"],
        "begruendung": d.get("begruendung", ""),
        "erstellt": erstellt.isoformat() if hasattr(erstellt, "isoformat") else str(erstellt),
    }
