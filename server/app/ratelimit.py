"""Rate Limit pro Person (gleitendes Fenster, im Speicher einer Instanz)."""
import threading
import time
from collections import defaultdict, deque


class RateLimit:
    def __init__(self, pro_minute: int, pro_tag: int):
        self.grenzen = [(60.0, pro_minute), (86400.0, pro_tag)]
        self.aufrufe: dict[str, deque] = defaultdict(deque)
        self.sperre = threading.Lock()

    def pruefen(self, uid: str, jetzt: float | None = None) -> int:
        """Gibt 0 zurück, wenn der Aufruf erlaubt ist, sonst die Wartezeit in Sekunden."""
        jetzt = time.time() if jetzt is None else jetzt
        with self.sperre:
            liste = self.aufrufe[uid]
            while liste and jetzt - liste[0] > 86400:
                liste.popleft()
            for fenster, grenze in self.grenzen:
                im_fenster = [t for t in liste if jetzt - t < fenster]
                if len(im_fenster) >= grenze:
                    return int(fenster - (jetzt - im_fenster[0])) + 1
            liste.append(jetzt)
            return 0
