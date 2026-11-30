import json

import httpx

from app.klassifizierung import klassifiziere


def client_mit(antwort):
    def handler(request):
        if isinstance(antwort, Exception):
            raise antwort
        return antwort
    return httpx.Client(transport=httpx.MockTransport(handler))


def modell_antwort(inhalt: str):
    return httpx.Response(200, json={
        "choices": [{"message": {"content": inhalt}}],
        "usage": {"prompt_tokens": 150, "completion_tokens": 20, "total_tokens": 170},
    })


def test_gueltige_antwort():
    e = klassifiziere("Wasserrohrbruch", client_mit(modell_antwort(
        json.dumps({"prioritaet": "hoch", "begruendung": "Folgeschäden drohen."}))))
    assert (e.prioritaet, e.ki_status) == ("hoch", "ok")
    assert e.usage["total_tokens"] == 170


def test_unerlaubter_wert_wird_abgefangen():
    e = klassifiziere("x", client_mit(modell_antwort(json.dumps({"prioritaet": "sehr hoch", "begruendung": ""}))))
    assert (e.prioritaet, e.ki_status) == ("unbewertet", "ungueltig")


def test_freitext_statt_json():
    e = klassifiziere("x", client_mit(modell_antwort("Hoch.")))
    assert e.ki_status == "ungueltig"


def test_zu_lange_begruendung():
    e = klassifiziere("x", client_mit(modell_antwort(json.dumps({"prioritaet": "hoch", "begruendung": "a" * 500}))))
    assert e.ki_status == "ungueltig"


def test_zusatzfelder_werden_abgelehnt():
    e = klassifiziere("x", client_mit(modell_antwort(
        json.dumps({"prioritaet": "niedrig", "begruendung": "ok", "aktion": "loeschen"}))))
    assert e.ki_status == "ungueltig"


def test_zeitueberschreitung():
    e = klassifiziere("x", client_mit(httpx.ReadTimeout("zu langsam")))
    assert (e.prioritaet, e.ki_status) == ("unbewertet", "zeitueberschreitung")


def test_dienst_nicht_erreichbar():
    e = klassifiziere("x", client_mit(httpx.ConnectError("weg")))
    assert e.ki_status == "nicht_erreichbar"


def test_http_fehler():
    e = klassifiziere("x", client_mit(httpx.Response(500, text="Fehler")))
    assert e.ki_status == "nicht_erreichbar"
