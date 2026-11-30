"""Evaluation der KI-Prioritätsvorschläge (Teil D, wiederverwendbar für Aufgabe 3).

Führt jeden Fall des Testsets mehrfach über dieselbe Funktion aus, die auch das Backend nutzt,
und schreibt Einzelergebnisse und Kennzahlen in eine JSON-Datei.

Aufruf aus dem Ordner server/:
    python -m eval.evaluate --testset eval/testset.json --wiederholungen 3

Anbieter und Modell kommen aus der .env (KI_BASE_URL, KI_MODELL, KI_API_KEY).
"""
import argparse
import json
import statistics
import time
from collections import Counter
from datetime import datetime, timezone
from pathlib import Path

import httpx

from app import config
from app.klassifizierung import ANTWORT_SCHEMA, klassifiziere


def json_parsebar(roh: str) -> bool:
    try:
        return isinstance(json.loads(roh), dict)
    except (ValueError, TypeError):
        return False


def ausfuehren(faelle: list[dict], wiederholungen: int) -> list[dict]:
    laeufe = []
    with httpx.Client(timeout=config.KI_TIMEOUT_S) as client:
        for fall in faelle:
            for lauf in range(1, wiederholungen + 1):
                start = time.perf_counter()
                e = klassifiziere(fall["beschreibung"], client)
                dauer = time.perf_counter() - start
                laeufe.append({
                    "id": fall["id"],
                    "typ": fall["typ"],
                    "lauf": lauf,
                    "erwartet": fall["erwartet"],
                    "prioritaet": e.prioritaet,
                    "ki_status": e.ki_status,
                    "json_parsebar": json_parsebar(e.rohantwort),
                    "schema_gueltig": e.ki_status == "ok",
                    "treffer": e.prioritaet == fall["erwartet"],
                    "dauer_s": round(dauer, 2),
                    "usage": e.usage,
                    "rohantwort": e.rohantwort,
                })
                print(f"{fall['id']:>3} Lauf {lauf}: {e.prioritaet:<10} {e.ki_status:<20} {dauer:5.1f} s")
    return laeufe


def auswerten(faelle: list[dict], laeufe: list[dict]) -> dict:
    n = len(laeufe)
    je_fall = {}
    for fall in faelle:
        eigene = [l for l in laeufe if l["id"] == fall["id"]]
        werte = Counter(l["prioritaet"] for l in eigene)
        je_fall[fall["id"]] = {
            "typ": fall["typ"],
            "art": fall.get("art", ""),
            "erwartet": fall["erwartet"],
            "ergebnisse": [l["prioritaet"] for l in eigene],
            "treffer": sum(l["treffer"] for l in eigene),
            "konsistent": len(werte) == 1,
        }
    tokens = [l["usage"] for l in laeufe if l["usage"]]

    def mittel(feld):
        werte = [u.get(feld) for u in tokens if u.get(feld) is not None]
        return round(statistics.mean(werte), 1) if werte else None

    return {
        "laeufe": n,
        "anteil_json_parsebar": round(sum(l["json_parsebar"] for l in laeufe) / n, 3),
        "anteil_schema_gueltig": round(sum(l["schema_gueltig"] for l in laeufe) / n, 3),
        "anteil_treffer": round(sum(l["treffer"] for l in laeufe) / n, 3),
        "anteil_faelle_konsistent": round(sum(f["konsistent"] for f in je_fall.values()) / len(je_fall), 3),
        "ki_status": dict(Counter(l["ki_status"] for l in laeufe)),
        "dauer_s_median": round(statistics.median(l["dauer_s"] for l in laeufe), 2),
        "tokens_mittel": {
            "prompt_tokens": mittel("prompt_tokens"),
            "completion_tokens": mittel("completion_tokens"),
            "total_tokens": mittel("total_tokens"),
        },
        "je_fall": je_fall,
    }


def main():
    parser = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    parser.add_argument("--testset", default="eval/testset.json")
    parser.add_argument("--wiederholungen", type=int, default=3)
    parser.add_argument("--ausgabe", default=None)
    args = parser.parse_args()

    testset = json.loads(Path(args.testset).read_text(encoding="utf-8"))
    faelle = testset["faelle"]
    laeufe = ausfuehren(faelle, args.wiederholungen)
    ergebnis = {
        "zeitpunkt": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "testset": testset.get("name", args.testset),
        "modell": config.KI_MODELL,
        "basis_url": config.KI_BASE_URL,
        "timeout_s": config.KI_TIMEOUT_S,
        "schema": ANTWORT_SCHEMA,
        "kennzahlen": auswerten(faelle, laeufe),
        "laeufe": laeufe,
    }
    ziel = Path(args.ausgabe or f"eval/ergebnisse/ergebnis_{config.KI_MODELL.replace(':', '_')}_"
                f"{datetime.now():%Y%m%d_%H%M}.json")
    ziel.parent.mkdir(parents=True, exist_ok=True)
    ziel.write_text(json.dumps(ergebnis, ensure_ascii=False, indent=2), encoding="utf-8")
    k = ergebnis["kennzahlen"]
    print(f"\nJSON parsebar {k['anteil_json_parsebar']:.0%}, schemagültig {k['anteil_schema_gueltig']:.0%}, "
          f"Treffer {k['anteil_treffer']:.0%}, konsistente Fälle {k['anteil_faelle_konsistent']:.0%}")
    print(f"Ergebnis: {ziel}")


if __name__ == "__main__":
    main()
