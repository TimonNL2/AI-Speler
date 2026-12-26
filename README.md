# AI-speler

[![Bouwen en release](https://github.com/TimonNL2/AI-Speler/actions/workflows/build.yml/badge.svg)](https://github.com/TimonNL2/AI-Speler/actions/workflows/build.yml)
[![Nieuwste versie](https://img.shields.io/github/v/release/TimonNL2/AI-Speler?label=versie)](https://github.com/TimonNL2/AI-Speler/releases/latest)
![Minecraft 26.3](https://img.shields.io/badge/Minecraft-26.3-62B47A) ![Fabric](https://img.shields.io/badge/Fabric-client-DBD0B4) ![Java 25](https://img.shields.io/badge/Java-25-E76F00)

Een AI-speler voor Minecraft. Je zegt in gewone taal wat hij moet doen, bijvoorbeeld `@ai hak 3 stacks hout`, en hij doet het zelf: met toetsen en muisbewegingen, net zoals jij speelt. Op de achtergrond neemt hij op hoe jij speelt, zodat hij later jouw stijl kan leren.

- **Volledig clientside.** Geen servermod nodig, werkt naast Meteor, Litematica en MiniHUD.
- **Speelt zoals jij.** Alleen virtuele toetsen en muis, met jouw gevoeligheid en toetsbindingen.
- **Je pc blijft vrij.** Hij speelt door terwijl Minecraft op de achtergrond staat.
- **Alles lokaal.** Het taalmodel draait op je eigen server (Ollama of LM Studio); opnames blijven op je eigen schijf.

> **Status:** testversie. Gebouwd en automatisch getest, maar nog niet uitgebreid in het spel gebruikt. Zie [STATUS.md](STATUS.md) en [CHANGELOG.md](CHANGELOG.md).

## Downloaden

Download de JAR bij [**Releases**](https://github.com/TimonNL2/AI-Speler/releases). Bovenaan staat altijd de nieuwste versie. Een versie met het label *Pre-release* is een testversie die nog niet in `main` staat. Elke versie heeft een eigen nummer en blijft staan, dus je kunt altijd terug naar een oudere JAR. Je hoeft niets te bouwen.

## Wat hij kan

| Onderdeel | Wat het doet |
| --- | --- |
| Opname (fase 1) | Start vanzelf als je een wereld opent. Aan- en uitzetten en zien of hij loopt doe je in de webinterface (F12); in het spel zie je er niets van. Neemt per tick je toetsen, muisbeweging per frame, kijkhoek en positie op, plus blokken breken en plaatsen, menu-klikken, inventaris, kisten, status, de blokken rond je, je instellingen, welke Meteor-modules je aanzet en hoe, en wat je met andere mods doet (hun sneltoetsen, knoppen in hun menu's en wanneer ze hun instellingen opslaan). Labelt automatisch wat je doet: hakken, graven, vliegen, bouwen, sorteren, eten, vechten, lopen of stil. |
| Geheugen per server (fase 2) | Plekken die je een naam geeft, kisten en hun inhoud (bijgewerkt bij elke keer openen), verkend terrein per chunk (ondergrond, bomen, water, lava, ertsen), waar je vaak bent en nether-portalen. Blijft bewaard na herstarten. |
| Opdrachten (fase 3) | `@ai <wat je wilt>` in de chat gaat nooit naar de server. Het taalmodel in Ollama maakt er een plan van uit vaste bouwstenen; de mod controleert het plan en vraagt bevestiging bij graven. |
| Virtuele handen | De AI loopt met padzoeken, graaft gebieden laag voor laag, hakt bomen, haalt en brengt spullen naar kisten en eet als hij honger heeft. Alles via toetsen en muis, met jouw gevoeligheid en toetsbindingen. |
| Jouw stijl (fase 5, eerste stap) | Leert uit je opnames hoe snel en precies jij met de muis draait en hoe vaak je sprint. De AI doet dat daarna net zo. Gaat vanzelf; `@ai stijl` laat zien wat hij geleerd heeft. |
| Zelf spelen (`@ai zelf <doel>`) | Voor doelen waar geen vaardigheid voor is. Het taalmodel kiest steeds een paar kleine stappen, ziet wat er gebeurde en past zich aan tot het doel bereikt is. Wat lukt, onthoudt hij als eigen vaardigheid voor de volgende keer. Breken vraagt één keer "ja" per doel; Shift+F10 stopt alles. |
| Meekijken | Hij kijkt altijd mee terwijl je speelt en herkent zelf klussen (minen, water weghalen, bouwen, hout hakken), farms en machines. Zeg je erbij wat je gaat doen, dan weet hij het preciezer: `@ai ik ga naar de xp farm voor mijn tools, kijk je mee` onthoudt de plek, je weg erheen, je houding en waarvoor je er komt; `@ai ik ga het water in die minihud box weghalen` leert hoe jij die klus aanpakt. |
| Op de achtergrond | Je kunt je pc gewoon gebruiken: Minecraft hoeft niet het actieve venster te zijn terwijl de AI speelt. Zie [hoe dat werkt](#doorspelen-op-de-achtergrond). |
| Webinterface | Druk F12 in het spel: in je browser zie je wat de AI doet, zijn plan, je opname, geheugen en opnames, en je kunt met de AI praten, opdrachten geven, pauzeren en stoppen. Alleen op je eigen pc, met een geheime sleutel in de link. |
| Lokale koppeling | Een apart programma op je pc kan zien wat er gebeurt en toetsen en muis sturen. Zie [docs/KOPPELING.md](docs/KOPPELING.md) en [extern/aispeler.py](extern/aispeler.py). |

Nog niet: zelf bouwen met Litematica-schematics (materialen verzamelen en craften kan wel), een groter stijlmodel voor hele bewegingen (rest van fase 5) en spraak (fase 6).

## Installeren

1. Zet de JAR in je `mods`-map naast Fabric API (Minecraft 26.3, Fabric Loader 0.19.5 of nieuwer). Bij Prism: rechtsklik op de instance, *Map openen*, dan `mods`.
2. Zorg dat er een taalmodel-server in je thuisnetwerk draait: llama.cpp, Ollama of LM Studio. De mod vindt hem zelf en kiest zelf het beste model. Zie [docs/TAALMODEL.md](docs/TAALMODEL.md).
3. Start Minecraft. Heeft je server nog geen model en is het Ollama, typ dan `@ai model installeren` (of F12, *Aanbevolen model installeren*); Ollama downloadt dan `qwen4:35b-a3b` (37 GB).

Daarna werkt `@ai hak 3 stacks hout`.

**Welk model?** Met 64 GB videogeheugen raad ik `qwen4:35b-a3b` aan: het nieuwste Qwen-model, kan tools gebruiken, en is snel omdat er per woord maar 3 miljard parameters actief zijn. Het past met ruimte over voor de context. Een kleiner alternatief is `qwen3.6:35b` (23 GB). Draai je llama.cpp met Qwen3, dan is dat ook prima. Wil je toch iets anders, vul het dan in op de webinterface.

### Instellingen (niet nodig)

Alles staat goed als standaard. Wil je toch iets veranderen, doe dat op de webinterface (F12) of in `config/timon-aispeler/instellingen.json`:

```json
{
  "adres": "http://localhost:11434/v1",
  "model": "",
  "sleutel": "",
  "voorvoegsel": "@ai",
  "wachttijdSeconden": 120,
  "opnameStandaardAan": true,
  "maxOpnameMbPerServer": 4096,
  "opnameMap": "",
  "toegestaneServers": []
}
```

- `adres`: llama.cpp (poort 8080), Ollama (poort 11434) of LM Studio (poort 1234). Staat het op de standaard, dan zoekt de mod zelf. Draait Ollama op een andere pc, zet daar `OLLAMA_HOST=0.0.0.0` en vul hier het adres in.
- `model`: leeg betekent dat de mod zelf het beste geïnstalleerde model kiest.
- `opnameMap`: waar de opnames komen. Leeg betekent `<minecraft>/aispeler/opnames`; vul bijvoorbeeld `D:/minecraft-opnames` in om ze op een andere schijf te zetten. Bij Prism is `<minecraft>` de map `.minecraft` van je instance.

## Gebruiken

| Toets | Doet |
| --- | --- |
| F6 | Opname aan of uit |
| Shift + F6 | Laatste 5 minuten opname weggooien |
| F10 | Starten en pauzeren: wacht een plan op "ja", dan begint hij; is hij bezig, dan pauzeert hij; gepauzeerd, dan gaat hij verder. Shift+F10 stopt alles (ook de rode knop "Stop AI" in de webinterface). De muis pauzeert hem niet meer |
| F12 | Webinterface openen in je browser (Shift + F12: link kopiëren) |
| (zelf kiezen) | Hoek A / B aanwijzen voor een gebied |

Opdrachten in de chat:

- `@ai hak bomen tot ik 3 stacks heb`, `@ai ga naar de basis`, `@ai graaf de markering uit`, `@ai haal 32 brood uit de kist`
- `@ai onthoud basis` (deze plek), `@ai vergeet basis`, `@ai plekken`
- `@ai dit is mijn nieuwe base` (of `mijn nieuwe base is op x y z`): voortaan werk ik daar. Terug: `@ai mijn base is weer base1`
- `@ai ik ga naar de xp farm voor mijn tools, kijk je mee` (daarna `@ai hier` als je er bent, of gewoon even blijven staan)
- `@ai ik ga het water in die minihud box weghalen`, `@ai ik ga die schematic bouwen`, `@ai ik ga dat minen` (daarna `@ai klaar`)
- `@ai haal het water weg in de minihud box`, `@ai gebruik xp farm`
- `@ai craft alle items van deze schematic` (Litematica-plaatsing geselecteerd; elk item in een eigen nieuwe kist)
- `@ai zet met v flight aan en vlieg 20 blokken naar het noorden en 3 omhoog`
- `@ai mine het gebied in de minihud box uit`, `@ai graaf de litematica selectie uit` (daarna `@ai ja`)
- `@ai hoek` (kijk naar een blok; twee keer voor A en B), `@ai hoek wis`
- `@ai ja` / `@ai nee` (plan bevestigen), `@ai pauze`, `@ai verder`, `@ai overslaan`, `@ai stop`
- `@ai opname aan|uit|weg 10`, `@ai status`, `@ai server toestaan|weigeren`, `@ai web`, `@ai model installeren`, `@ai stijl`, `@ai stijl leren`

Zodra je zelf een bewegingstoets of muisknop indrukt of je muis beweegt, pauzeert hij. `@ai verder` laat hem doorgaan.

### Veiligheid

- Bij weinig levens (3 hartjes), vuur, lava of bijna geen lucht stopt hij meteen.
- Hij breekt geen blok naast lava en geen blok onder zijn voeten als hij dan dieper dan twee blokken valt.
- Padzoeken gaat om lava, vuur, magma, cactussen en poedersneeuw heen en valt nooit meer dan drie blokken.
- Gereedschap met minder dan 9 duurzaamheid gebruikt hij niet meer.
- Op een onbekende server staan AI-opdrachten uit tot je `@ai server toestaan` zegt. **Bots zijn op veel servers verboden**; gebruik dit alleen op je eigen server of waar de eigenaar het toestaat. Singleplayer mag altijd. De opname werkt overal; die blijft lokaal.

### Doorspelen op de achtergrond

Terwijl de AI (of het externe programma) speelt, zorgt de mod dat Minecraft niet pauzeert als je naar een ander venster gaat, en dat vasthouden van de aanvaltoets blijft werken zonder dat de muis in het venster gevangen zit. Muisbewegingen van de AI gaan dan via dezelfde formule als Minecraft voor je muis gebruikt. Je echte muis en toetsenbord bewegen nooit mee. Toetsen die je in een ander programma typt tellen niet als overnemen. Zodra de AI klaar is gedraagt Minecraft zich weer normaal.

## Waar staat wat

| Map | Inhoud |
| --- | --- |
| `aispeler/opnames/<server>/<sessie>/deel-0001.ndjson.gz` | Opnames, één bestand per minuut. Formaat: [docs/OPNAMEFORMAAT.md](docs/OPNAMEFORMAAT.md). |
| `aispeler/geheugen/<server>.json` | Geheugen per server of wereld. |
| `config/timon-aispeler/instellingen.json` | Instellingen. |
| `config/timon-aispeler/koppeling.json` | Adres en sleutel voor het externe programma. Niet delen. |

**Hoe groot?** Een uur spelen is ongeveer 10 tot 15 MB (gemeten met nagebootste opnames; ongecomprimeerd ongeveer 50 MB). 100 uur is dus ongeveer 1,5 GB. Per server geldt de grens `maxOpnameMbPerServer` (standaard 4 GB); daarboven verdwijnen de oudste sessies.

Servers staan als anonieme sleutel opgeslagen, nooit met hun adres. Chat en namen van andere spelers worden niet opgenomen, en je eigen chatberichten ook niet: alleen commando's. Van `/`-commando's alleen het eerste woord (bijvoorbeeld `/fly`), omdat er privéberichten in kunnen staan; client-commando's die met `.` of `#` beginnen helemaal. Toetsen die je typt in de chat, een bord of een boek worden niet opgenomen. Bekijk je opnames met `python extern/opname_lezen.py <minecraft>/aispeler/opnames`.

## Bouwen

```sh
java Build.java
```

Vereist JDK 25. GitHub Actions doet hetzelfde bij elke pull request, en maakt bij elke nieuwe versie op `main` een release (versie uit `Build.java`, releasetekst uit het bovenste stuk van `CHANGELOG.md`). Downloadt Minecraft 26.3, Fabric Loader en Fabric API met vaste SHA-256-controles (zie `dependencies.lock`), controleert dat alle mixin-doelen in Minecraft bestaan, compileert, draait de controles en schrijft de JAR naar `build/`.

## Meer lezen

| Document | Over |
| --- | --- |
| [docs/ARCHITECTUUR.md](docs/ARCHITECTUUR.md) | Hoe de mod in elkaar zit |
| [docs/OPNAMEFORMAAT.md](docs/OPNAMEFORMAAT.md) | Wat er in de opnames staat |
| [docs/TAALMODEL.md](docs/TAALMODEL.md) | Het taalmodel: llama.cpp, Ollama of LM Studio |
| [docs/KOPPELING.md](docs/KOPPELING.md) | Een eigen programma koppelen |
| [docs/TESTEN.md](docs/TESTEN.md) | Testen in het spel |
| [docs/CLIENTTEST.md](docs/CLIENTTEST.md) | Automatische test in een echte Minecraft-client |
| [CHANGELOG.md](CHANGELOG.md) | Wat er per versie veranderde |

## Een nieuwe versie uitbrengen

Elke JAR die je uitdeelt krijgt een eigen nummer; een nummer wordt nooit hergebruikt.

1. Verhoog `VERSION` in `Build.java`, `VERSION` in `AiSpeler.java` en `version` in `fabric.mod.json`.
2. Zet bovenaan `CHANGELOG.md` een stuk `## <versie>` met de wijzigingen. De workflow faalt als dat nummer niet gelijk is aan de versie.
3. Push naar een werkbranch: de workflow maakt testversie `v<versie>` (pre-release). Bestaat dat nummer al, dan maakt hij niets en waarschuwt hij.
4. Merge naar `main`: de workflow maakt de echte release `v<versie>` met de JAR.
