import pytest
from fastapi.testclient import TestClient

from app import main
from app.klassifizierung import Ergebnis
from app.ratelimit import RateLimit


class FakeSpeicher:
    def __init__(self):
        self.daten = []

    def anlegen(self, daten):
        eintrag = {**daten, "id": str(len(self.daten)), "erstellt": f"2026-11-30T12:00:{len(self.daten):02d}"}
        self.daten.append(eintrag)
        return {k: v for k, v in eintrag.items() if k not in ("uid", "modell")}

    def eigene(self, uid, anzahl):
        return [{k: v for k, v in m.items() if k not in ("uid", "modell")}
                for m in self.daten if m["uid"] == uid][:anzahl]


@pytest.fixture
def client(monkeypatch):
    ablage = FakeSpeicher()
    aktuelle = {"uid": "person-a"}
    main.app.dependency_overrides[main.speicher] = lambda: ablage
    main.app.dependency_overrides[main.angemeldete_person] = lambda: aktuelle["uid"]
    monkeypatch.setattr(main, "rate_limit", RateLimit(5, 50))
    monkeypatch.setattr(main, "klassifiziere", lambda text: Ergebnis("mittel", "ok", "Test"))
    yield TestClient(main.app), aktuelle
    main.app.dependency_overrides.clear()


def test_ohne_token_401():
    antwort = TestClient(main.app).get("/meldungen")
    assert antwort.status_code == 401


def test_anlegen_und_nur_eigene_sehen(client):
    c, aktuelle = client
    assert c.post("/meldungen", json={"beschreibung": "Licht im Flur defekt"}).status_code == 201
    aktuelle["uid"] = "person-b"
    assert c.get("/meldungen").json() == []
    aktuelle["uid"] = "person-a"
    assert len(c.get("/meldungen").json()) == 1


def test_zu_lange_beschreibung_422(client):
    c, _ = client
    assert c.post("/meldungen", json={"beschreibung": "a" * 1001}).status_code == 422


def test_prioritaet_vom_client_wird_abgelehnt(client):
    c, _ = client
    antwort = c.post("/meldungen", json={"beschreibung": "Licht defekt", "prioritaet": "hoch"})
    assert antwort.status_code == 422


def test_rate_limit_429(client):
    c, _ = client
    codes = [c.post("/meldungen", json={"beschreibung": f"Meldung {i}"}).status_code for i in range(6)]
    assert codes[:5] == [201] * 5 and codes[5] == 429


def test_api_doku_abgeschaltet():
    assert TestClient(main.app).get("/docs").status_code == 404
