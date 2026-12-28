# Opzet van de AI-speler

De mod is de ogen en de handen. Het denken gebeurt in het taalmodel (wat er moet gebeuren) en later in een klein stijlmodel (hoe het eruitziet). De code staat in [src/main/java/nl/timon/aispeler](../src/main/java/nl/timon/aispeler).

| Klasse | Rol |
| --- | --- |
| `AiSpeler` | Ingang. Toetsen, chatopdrachten (`@ai`), HUD, wereldwissel, geheugen bijhouden, terrein samenvatten, verzoeken van de koppeling. |
| `Recorder`, `Sink`, `Cube`, `Labeler` | Opname. `Recorder` verzamelt per tick en per gebeurtenis, `Sink` schrijft op een eigen thread gzip-bestanden per minuut, `Cube` codeert de blokken rond de speler, `Labeler` geeft activiteitlabels met eenvoudige regels. |
| `Memory` | Blijvend geheugen per server: plekken, kisten, chunks, bezochte cellen, portalen. |
| `Planner`, `Plan` | Vraagt het taalmodel om een plan en controleert het. Alleen vaste bouwstenen, maximaal 8 stappen, grenzen op gebieden en hoogtes. |
| `Brain` | Voert een plan uit, regelt eten en een volle inventaris, en bewaakt de veiligheid. |
| `Skills` | Vaardigheden: lopen, graven, bomen hakken, kisten, eten, wachten. |
| `Hands` | Virtuele toetsen en muis. Het enige onderdeel dat het spel bedient. |
| `Recipes`, `Crafting` | Alle vanilla-recepten (werkbank, oven, steenzaag) uit de gegevens in het spel zelf, plus je receptenboek; `Crafting` rekent uit wat er in welke volgorde gemaakt moet worden en kiest per keuzevakje (bv. `#planks`) wat er is of te maken is. |
| `Workbench`, `Stations` | Craften in werkbank of inventaris, smelten in een oven (met brandstof) en zagen met de steenzaag, allemaal met muisklikken via `Hands`. |
| `Stations.MachineSmelt` | Smelten met jouw eigen smelter: invoer (met marge) in de kist met een invoerlabel ("smelter invoer"), resultaat uit de bijbehorende uitvoerkist halen en echt tellen, bijvullen als er te weinig uitkomt. |
| `Resources` | Wat niet in kisten ligt en niet te maken is zelf halen: hout bij een echte boom van die soort (natuurlijke bladeren), steensoorten, zand en grind vrijliggend en niet binnen 20 blokken van je kisten. |
| `Shulkers` | Elke shulker een eigen nummer (1, 2, 3, … nooit hergebruikt) of naam, en waar hij is (kist, neergezet, inventaris, onbekend). Gevolgd via kleur + inhoud bij elk openen; gelijke shulkers staan als "onzeker". Het ID is ook zijn label ("doe het in shulker 5 tot 11"). |
| `Log` | Uitgebreid logboek `aispeler/logboek.log` (stappen, kisten met aantallen voor en na, plannen per item, bewegingen 2x per seconde). Hooguit 2x 16 MB. |
| `Gather` | Materialen van een schematic verzamelen: onbekende kisten bekijken, ophalen uit kisten en shulkers in kisten, maken wat ontbreekt, wegleggen in gelabelde kisten/shulkers of nieuwe kisten. |
| `Pathfinder`, `World` | A* over blokken waar je kunt staan, en wat de AI van de wereld ziet. |
| `Blik`, `BlikMixin` | Merkt dat iets buiten de mod de yaw van de AI elke tik terugzet, houdt de eigen blik vast en logt (`BLIK`) wie het deed. |
| `Muur`, `Skills.Terug` | Merkt binnen 3 tot 5 seconden dat de AI vasthangt, haalt hem los en laat nieuwe routes die plek mijden. |
| `Blokken` | Soorten blokken per chunk, voor zoeken buiten de render distance. |
| `Bridge` | Lokale HTTP-koppeling op 127.0.0.1 voor een extern programma, en de webinterface (`assets/aispeler/web`, `/api/toestand`, `/api/actie`). |
| `Style` | Leert jouw stijl uit de opnames (draaisnelheid per resterende hoek, spreiding, zijwaartse afwijking, sprinten) en bepaalt daarmee elke muisstap van de AI. Opgeslagen in `aispeler/stijl.json`. |
| `ClientMods` | Informatie over andere mods: Meteor-modules (reflectie) en bij welke mod een scherm, knop, toets of configbestand hoort. |
| `Gesprek`, `Wachtrij` | Een gewoon bericht omzetten in handelingen (nu, erna, in plaats van) en de volgorde bewaren. Zie [VIDEOLEREN.md](VIDEOLEREN.md). |
| `VideoLes`, `Dichtbij` | Een les maken uit een opname plus uitleg, en bij het uitvoeren het echte blok bij de geleerde plek zoeken. |
| `mixin/*` | `MouseMixin` meet je muis en voegt die van de AI toe, `InteractMixin` meldt slaan, gebruiken, aanvallen en klikken aan de opname, `ScreenAccess` leest de plek van een menu, `BackgroundMixin` laat de AI op de achtergrond doorspelen. |

## Afspraken

- **Alleen via `Hands`.** Een vaardigheid zet nooit zelf een kijkhoek, roept geen `gameMode` aan en klikt niet buiten de gewone schermafhandeling om. Zo ziet het spel en de server precies dezelfde invoer als wanneer jij speelt, en passen opnames van jouw invoer één op één als trainingsdata.
- **Muisknoppen in 26.x.** In menu's zijn de knoppen `InputConstants.MOUSE_BUTTON_LEFT` (1) en `MOUSE_BUTTON_RIGHT` (3), niet de GLFW-nummers 0/1, en toetsen zijn SDL-scancodes (`event.isEscape()`, `isConfirmation()`). `Hands.click` vertaalt dit.
- **Muis in pixels.** De AI beweegt de muis in pixels; Minecraft rekent die om met jouw gevoeligheid, omkering en vloeiende camera. `Hands.pixels` rekent een draai in graden om naar pixels.
- **Mixins lezen alleen**, behalve `MouseMixin` (voegt AI-muisbeweging toe) en `BackgroundMixin` (alleen actief terwijl de AI speelt). `Build.java` controleert bij elke build of alle doelen nog bestaan.
- **Veiligheid wint.** `Brain.tick` controleert eerst levens, lava, vuur en lucht, daarna jouw invoer, en pas dan de taak.
- **Geheugen is een aanwijzing.** Wat in `Memory` staat wordt ter plekke opnieuw gecontroleerd.

## Volgende fasen

- **Fase 4 Litematica en MiniHUD**: een apart, klein onderdeel dat via reflectie de actieve plaatsing en vormen leest, zodat de mod zonder die mods blijft starten. Nieuwe bouwsteen `bouw_schematic`.
- **Fase 5 stijl**: een klein model dat per tick muis- en toetsinvoer voorspelt, getraind op de opnames (alleen ticks zonder `ai`-vlag). Het vervangt de vaste versnellingscurve in `Skills.turn` en de toetsbeslissingen in `Skills.Walk`. Draait via de koppeling of in de mod.
- **Fase 6 spraak**: push-to-talk naar Whisper op de MS-S1 Max, daarna dezelfde weg als `@ai`.
