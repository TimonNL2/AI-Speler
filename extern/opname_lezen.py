"""Leest opnames van de AI-speler en laat per sessie zien wat erin zit.

    python opname_lezen.py <minecraft>/aispeler/opnames

Toont per sessie: duur, aantal ticks, tijd per activiteit (hakken, graven, vliegen, ...),
gebroken en geplaatste blokken en de grootte op schijf. Dit is ook een startpunt voor
het trainen van het stijlmodel: iedere regel is één JSON-object (zie docs/OPNAMEFORMAAT.md).
"""
import gzip
import json
import sys
from collections import Counter
from pathlib import Path


def regels(sessie):
    for deel in sorted(sessie.glob("deel-*.ndjson.gz")):
        with gzip.open(deel, "rt", encoding="utf-8") as f:
            for regel in f:
                try:
                    yield json.loads(regel)
                except json.JSONDecodeError:
                    pass  # laatste regel van een afgebroken deel


def samenvatting(sessie):
    soorten, labels = Counter(), Counter()
    ticks, eerste, laatste = 0, None, None
    for r in regels(sessie):
        t = r.get("t")
        soorten[t] += 1
        if t == "tik":
            ticks += 1
            eerste = r["ns"] if eerste is None else eerste
            laatste = r["ns"]
        elif t == "label":
            labels[r["activiteit"]] += r["tot"] - r["van"]
    grootte = sum(p.stat().st_size for p in sessie.glob("*.gz"))
    duur = (laatste - eerste) / 1e9 if eerste is not None else 0
    print(f"{sessie.parent.name}/{sessie.name}: {duur/60:.1f} min, {ticks} ticks, {grootte/1e6:.1f} MB")
    for label, n in labels.most_common():
        print(f"   {label:10s} {n/20/60:6.1f} min")
    print(f"   breek {soorten['breek']}, plaats {soorten['plaats']}, klik {soorten['klik']}, kubus {soorten['kubus']}")


if __name__ == "__main__":
    basis = Path(sys.argv[1] if len(sys.argv) > 1 else "aispeler/opnames")
    for sessie in sorted(p for p in basis.glob("*/*") if p.is_dir()):
        samenvatting(sessie)
