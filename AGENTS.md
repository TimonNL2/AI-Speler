# Werkwijze voor AI-speler (Claude, Codex en mensen)

Losse, volledig clientside Fabric-mod voor Minecraft 26.3 en JDK 25. Projecttaal Nederlands. Lees eerst [STATUS.md](STATUS.md) en [docs/ARCHITECTUUR.md](docs/ARCHITECTUUR.md).

- Bouwen en testen: `java Build.java` (JDK 25). Breid de controles in `src/test/java/nl/timon/aispeler/Tests.java` uit bij nieuw gedrag.
- Deze mod hangt niet af van AutoPilot of Baritone en mag die ook niet aansturen.
- De AI bedient het spel alleen via `Hands` (virtuele toetsen en muis in pixels). Geen directe kijkhoek, geen `gameMode`-aanroepen in vaardigheden.
- Veiligheid (levens, lava, vuur, lucht, jouw invoer, toegestane servers) gaat altijd voor.
- Zet nooit opnames, geheugenbestanden, `koppeling.json`, serveradressen of echte coördinaten in Git.
- Werk STATUS.md bij met wat er veranderde, wat getest is en wat nog in het spel getest moet worden.
- Nieuwe versie: verhoog de versie op drie plekken (zie README, "Een nieuwe versie uitbrengen") en zet een stuk bovenaan CHANGELOG.md. Na merge naar main maakt GitHub Actions de release. Zet geen JAR's in Git.
