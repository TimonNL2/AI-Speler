# AI-speler

Een clientside Fabric-mod voor Minecraft 26.3 (Java 25): een AI-speler die je in gewone taal zegt wat hij moet doen, en die het spel daarna zelf bedient zoals jij dat doet, met toetsen en muisbewegingen. Op de achtergrond neemt hij op hoe jij speelt, zodat hij later jouw stijl kan leren. Volledig los van AutoPilot en Baritone.

> Status 0.1.1: gebouwd en getest met 70 automatische controles. **Nog niet in het spel zelf getest.** Zie [STATUS.md](STATUS.md) en het [testprotocol](docs/TESTEN.md).

## Wat hij kan

| Onderdeel | Wat het doet |
| --- | --- |
| Opname (fase 1) | Start vanzelf als je een wereld opent. Linksboven knippert een rood blokje zolang hij opneemt; staat hij uit, dan zie je "opname uit (F6)". Elke tick: toetsen, ruwe muisbeweging per frame, kijkhoek, positie, snelheid, slot en het blok in je vizier. Verder: blokken breken en plaatsen met gereedschap, klikken in menu's, inventaris, kisten, leven, honger, elytra, gevaar, een kubus van 9×9×9 blokken rond je, en je instellingen (gevoeligheid, FOV, toetsen). Automatische labels: hakken, graven, vliegen, bouwen, sorteren, eten, vechten, lopen, stil (hakken tijdens het vliegen blijft hakken, met "vliegend" erbij). Ook alle ruwe toetsaanslagen en muisklikken, je eigen commando's (zoals `.toggle flight`) en welke Meteor-modules aan- of uitgaan, met hoe: sneltoets, klik in het Meteor-menu of commando. |
| Geheugen per server (fase 2) | Plekken die je een naam geeft, kisten en hun inhoud (bijgewerkt bij elke keer openen), verkend terrein per chunk (ondergrond, bomen, water, lava, ertsen), waar je vaak bent en nether-portalen. Blijft bewaard na herstarten. |
| Opdrachten (fase 3) | `@ai <wat je wilt>` in de chat gaat nooit naar de server. Het taalmodel op je MS-S1 Max maakt er een plan van uit vaste bouwstenen; de mod controleert het plan en vraagt bevestiging bij graven. |
| Virtuele handen | De AI loopt met padzoeken, graaft gebieden laag voor laag, hakt bomen, haalt en brengt spullen naar kisten en eet als hij honger heeft. Alles via toetsen en muis, met jouw gevoeligheid en toetsbindingen. |
| Op de achtergrond | Je kunt je pc gewoon gebruiken: Minecraft hoeft niet het actieve venster te zijn terwijl de AI speelt. Zie [hoe dat werkt](#doorspelen-op-de-achtergrond). |
| Lokale koppeling | Een apart programma op je pc kan zien wat er gebeurt en toetsen en muis sturen. Zie [docs/KOPPELING.md](docs/KOPPELING.md) en [extern/aispeler.py](extern/aispeler.py). |

Nog niet: bouwen met Litematica en MiniHUD-vormen (fase 4), jouw stijl nadoen met een getraind model (fase 5) en spraak (fase 6).

## Installeren

1. Download [AiSpeler-0.1.1-mc26.3.jar](downloads/0.1.1/AiSpeler-0.1.1-mc26.3.jar) (controlesom in `downloads/0.1.1/SHA256SUMS.txt`) of bouw hem zelf (zie hieronder).
2. Zet hem in je `mods`-map naast Fabric API, voor Minecraft 26.3 met Fabric Loader 0.19.5 of nieuwer.
3. Start Minecraft één keer. Pas daarna `config/timon-aispeler/instellingen.json` aan:

```json
{
  "adres": "http://ms-s1:11434/v1",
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

`opnameMap` is waar de opnames komen. Leeg betekent `<minecraft>/aispeler/opnames`; vul bijvoorbeeld `D:/minecraft-opnames` in om ze op een andere schijf te zetten (gebruik `/` of `\\` in het pad). Bij Prism is `<minecraft>` de map `.minecraft` van je instance. Kan de mod niet in die map schrijven, dan neemt hij op in de standaardmap en zegt dat in de chat.

`adres` is het OpenAI-compatibele adres van Ollama (poort 11434) of LM Studio (poort 1234) op de MS-S1 Max. Laat `model` leeg om het eerste model te nemen dat de server aanbiedt, of vul de naam in, bijvoorbeeld je Qwen-model. Zet Ollama open op je netwerk met `OLLAMA_HOST=0.0.0.0`.

## Gebruiken

| Toets | Doet |
| --- | --- |
| F6 | Opname aan of uit |
| Shift + F6 | Laatste 5 minuten opname weggooien |
| F10 | Noodstop: de AI laat alles los en stopt |
| (zelf kiezen) | Hoek A / B aanwijzen voor een gebied |

Opdrachten in de chat:

- `@ai hak bomen tot ik 3 stacks heb`, `@ai ga naar de basis`, `@ai graaf de markering uit`, `@ai haal 32 brood uit de kist`
- `@ai onthoud basis` (deze plek), `@ai vergeet basis`, `@ai plekken`
- `@ai hoek` (kijk naar een blok; twee keer voor A en B), `@ai hoek wis`
- `@ai ja` / `@ai nee` (plan bevestigen), `@ai pauze`, `@ai verder`, `@ai overslaan`, `@ai stop`
- `@ai opname aan|uit|weg 10`, `@ai status`, `@ai server toestaan|weigeren`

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

Vereist JDK 25. Downloadt Minecraft 26.3, Fabric Loader en Fabric API met vaste SHA-256-controles (zie `dependencies.lock`), controleert dat alle mixin-doelen in Minecraft bestaan, compileert, draait de controles en schrijft de JAR naar `build/`.

## Opzet

Zie [docs/ARCHITECTUUR.md](docs/ARCHITECTUUR.md).
