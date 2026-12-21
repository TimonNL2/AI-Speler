"""Kleine Python-koppeling met de AI-speler-mod.

De mod draait in Minecraft en schrijft bij het starten het adres en de sleutel naar
<minecraft>/config/timon-aispeler/koppeling.json. Dit bestand leest dat en praat met de mod.
Alleen de standaardbibliotheek van Python is nodig.

Voorbeelden:
    python aispeler.py toestand
    python aispeler.py opdracht "hak 64 stammen"
    python aispeler.py rondkijken          # draait de speler langzaam een rondje (demo van muis en toetsen)
    python aispeler.py stop
"""
import json
import os
import sys
import time
import urllib.request
from pathlib import Path


def zoek_koppeling():
    kandidaten = [os.environ.get("AISPELER_KOPPELING", "")]
    appdata = os.environ.get("APPDATA")
    if appdata:
        kandidaten.append(os.path.join(appdata, ".minecraft", "config", "timon-aispeler", "koppeling.json"))
    kandidaten.append(str(Path.home() / ".minecraft" / "config" / "timon-aispeler" / "koppeling.json"))
    kandidaten.append(str(Path.home() / "Library" / "Application Support" / "minecraft" / "config" / "timon-aispeler" / "koppeling.json"))
    for pad in kandidaten:
        if pad and os.path.isfile(pad):
            with open(pad, encoding="utf-8") as f:
                return json.load(f)
    raise SystemExit("koppeling.json niet gevonden. Start Minecraft met de mod, of zet AISPELER_KOPPELING naar het bestand.")


class AiSpeler:
    def __init__(self):
        k = zoek_koppeling()
        self.adres = k["adres"]
        self.sleutel = k["sleutel"]

    def _verzoek(self, pad, data=None):
        body = None if data is None else json.dumps(data).encode("utf-8")
        req = urllib.request.Request(self.adres + pad, data=body, method="GET" if data is None else "POST")
        req.add_header("Authorization", "Bearer " + self.sleutel)
        if body is not None:
            req.add_header("Content-Type", "application/json")
        # Geen proxy: de mod luistert alleen op 127.0.0.1.
        opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
        try:
            with opener.open(req, timeout=5) as r:
                return json.loads(r.read().decode("utf-8"))
        except urllib.error.HTTPError as e:
            return json.loads(e.read().decode("utf-8"))

    def toestand(self):
        """Alles wat de speler nu ziet en heeft: positie, kijkhoek, leven, inventaris, het blok in het vizier, open menu."""
        return self._verzoek("/toestand")

    def invoer(self, toetsen=None, muis=None, tik=None, hotbar=None, duur=40, **extra):
        """Virtuele toetsen en muis, net als een mens.

        toetsen: {"VOORUIT": True, "SPRINT": True, ...} blijft ingedrukt tot je False stuurt of 'duur' ticks voorbij zijn.
                 Namen: VOORUIT ACHTERUIT LINKS RECHTS SPRING SNEAK SPRINT AANVAL GEBRUIK GOOI WISSEL_HAND INVENTARIS
        muis:    [dx, dy] in pixels, met jouw gevoeligheid (positief = rechts / omlaag kijken)
        tik:     ["GEBRUIK"] één keer kort drukken
        hotbar:  0..8
        duur:    na zoveel ticks zonder nieuwe invoer laat de mod alles los (veiligheid als dit programma vastloopt)
        extra:   klik_slot=<index>, shift=True, sluit_menu=True
        """
        data = {"duur": duur}
        if toetsen: data["toetsen"] = toetsen
        if muis: data["muis"] = list(muis)
        if tik: data["tik"] = list(tik)
        if hotbar is not None: data["hotbar"] = hotbar
        data.update(extra)
        return self._verzoek("/invoer", data)

    def opdracht(self, tekst):
        """Zelfde als '@ai <tekst>' in de chat."""
        return self._verzoek("/opdracht", {"tekst": tekst})

    def plan(self, plan):
        """Een eigen plan met dezelfde bouwstenen als het taalmodel gebruikt (zie docs/KOPPELING.md)."""
        return self._verzoek("/plan", plan)

    def stop(self):
        return self._verzoek("/stop", {})


def rondkijken(ai):
    """Demo: kijkt in 4 seconden een rondje, met afremmen zoals een mens."""
    for i in range(80):
        stap = 30 * (1 - abs(i - 40) / 40) + 2
        print(ai.invoer(muis=[stap, 0], duur=10))
        time.sleep(0.05)


if __name__ == "__main__":
    ai = AiSpeler()
    actie = sys.argv[1] if len(sys.argv) > 1 else "toestand"
    if actie == "toestand":
        print(json.dumps(ai.toestand(), indent=2, ensure_ascii=False))
    elif actie == "opdracht":
        print(ai.opdracht(" ".join(sys.argv[2:])))
    elif actie == "rondkijken":
        rondkijken(ai)
    elif actie == "stop":
        print(ai.stop())
    else:
        print(__doc__)
