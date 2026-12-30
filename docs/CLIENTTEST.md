# Testen in een echte Minecraft-client

Naast `java Build.java`, dat de mod bouwt en de controles in `Tests.java` draait, is er een test in een echte Minecraft 26.3-client. Daarin bedient de AI kisten, shulkers, de werkbank en een smelter met zijn virtuele handen, net als bij jou. Hij draait zonder scherm (Xvfb, softwarerendering), in singleplayer of op een losse server in hetzelfde proces, met kunstmatige vertraging op de verbinding.

## Wat je nodig hebt

- JDK 25 (in de scripts: `/tmp/jdk/jdk-25.0.1+8`)
- `xvfb-run` en Mesa (llvmpipe)
- Netwerk naar `piston-meta.mojang.com`, `piston-data.mojang.com`, `libraries.minecraft.net`, `resources.download.minecraft.net` en `maven.fabricmc.net`

## Stappen

1. `python3 tools/clienttest/setup.py` haalt de client, de bibliotheken, de assets (zonder geluid), Fabric Loader, Fabric API en de Fabric client-gametest-API op naar `/tmp/mc`.
2. `tools/clienttest/all.sh` bouwt de mod, bouwt de testmod (`src/clienttest`), start de client en zet de uitslag onderaan.

De uitslag staat in `/tmp/ct/run.log` als regels `CLIENTTEST OK ...` en `CLIENTTEST FOUT ...`. Het logboek van de AI staat in `/tmp/mc/run/aispeler/logboek.log` en screenshots in `/tmp/mc/run/screenshots`.

## Instellingen (omgevingsvariabelen)

| Variabele | Betekenis |
|---|---|
| `SERVER=true` | Losse server (dedicated) in plaats van singleplayer |
| `LAG=150` | Vertraging op de verbinding in ms (heen en terug samen) |
| `TESTS=...` | Komma-lijst: `craft`, `shulker`, `keten`, `pumpkin`, `alles`, `inshulkers`, `vol`, `doelvol`, `mix`, `verbinding`, `muur`, `draai`. Leeg = de eerste drie |
| `MIN=45` | Minuten die de grote Pumpkin-opdracht mag duren |
| `SHOTS=60` | Elke zoveel seconden een screenshot zolang de AI bezig is |
| `T=3600` | Harde tijdslimiet in seconden voor de hele run |
| `SMT=true` | Eerst kijken of de smelter zelf werkt (zand erin, glas eruit) |

De tests `pumpkin`, `alles`, `inshulkers`, `vol`, `doelvol` en `mix` lezen schematics uit `/tmp/schem` (andere map: `-Daispeler.schems=...`). Die bestanden staan niet in Git.

## Wat de tests doen

- **craft, shulker, keten**: 4 kisten craften; een neergezette shulker krijgt een ID en de AI doet er iets in; de hele keten schematic → voorraad uit kisten en uit een shulker in een kist → craften → shulkers vullen → shulkers in de kist met een label.
- **pumpkin**: de materialenlijst van een grote schematic (1/32 van de aantallen). De voorraad staat verspreid: ver weg, in een hutje achter een deur, op een platform, over water, in een shulker in een kist, en een shulker in je eigen inventaris. Er staan bomen, en een kopie van Timons smelter (alle furnaces en zij-hoppers vol brown carpet, invoerkist boven, uitvoerkist onder). Een paar dingen ontbreken met opzet.
- **alles**: alles ligt al in kisten.
- **inshulkers**: de voorraad zit alleen in shulkers in kisten; die moeten terug in hun kist.
- **vol**: de inventaris zit vol rommel als de opdracht begint.
- **doelvol**: de kist met het label is bijna vol; er is een tweede kist met hetzelfde label.
- **mix**: de helft van de soorten ligt klaar, voor de rest liggen grondstoffen; iets wat niet bestaat staat op de lijst; halverwege F10 (pauze) en weer F10; daarna haalt "iemand anders" een kist leeg.
- **muur**: lopend uit een U van steen, uit een mijngang vanuit een sprong, vliegend uit een U met een dak en over een rij walls. Hij mag nergens langer dan 7 s op dezelfde plek hangen.
- **bulk**, **bulkdiep**: hoeveel stone of deepslate per uur, en per tik waar de tijd blijft; daarna weer uit de gang.
- **bulkwater**: steen met waterbronnen, 3 keer water vlak voor hem, en 70 s weg zoals bij het wegleggen.
- **bulklava**: lava die pas verschijnt als hij ervoor staat. Hij maakt het dicht en gaat ergens anders verder, zonder schade.
- **draai**: een halve draai tijdens het vliegen, ook als iets de yaw elke tik terugzet.
- **nis**: uit een nis van 2 breed onder een laag dak met trapdoors, zoals in een xp farm.
- **verbinding** (alleen met `SERVER=true`): de verbinding valt midden in de opdracht weg, daarna opnieuw verbinden en "@ai verder".

## Wat hier niet getest kan worden

- Litematica zelf: de materialenlijst komt via een testhaak (`ClientMods.testMaterials`) uit het schematicbestand.
- Meteor (vliegen) en andere mods van Timon.
- De dupers bij de smelter. In de kopie staat de hoppervergrendeling stil (die hangt bij Timon aan de rest van zijn opstelling), daarom haalt de test 8 fakkels weg (`-Daispeler.smelterOrigineel=true` laat ze staan).
- Echte spelers en een echte server met plugins.
