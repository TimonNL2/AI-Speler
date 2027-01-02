# AI-speler · actuele overdracht

Het bovenste bericht is het meest recente.

## 2027-01-02, versie 0.15.65.210

- `Mine.collect` terug van 40 naar 20 blokken. Clienttest helling, na 134 s: 62 gravel met 40, 106 gravel met 20. Verder gelijk aan .209.

## 2027-01-02, versie 0.15.65.209

- Porties: `Gather.piek` rekent uit hoeveel vakken er tegelijk nodig zijn, daarna opzoeken wat past (eerst halveren). Tussendoor-werk tijdens het smelten: `metSmelter`, `kanBij`, `bijZaak`; alleen craften of zagen met kisten binnen 64 blokken van de smelter.
- Grote ritten: `legeShulkers`, `kanWeg`, `veldShulker`, `veldWeg`. Een shulker van onderweg krijgt een volgnummer; `Gather.veld` herkent hem daarmee.
- Packed ice: `Gather.heel` als de seed ice spikes of frozen peaks binnen bereik geeft; anders ice.
- Smelter zonder uitvoer: niet bijvullen, invoer terughalen, melden, en na de pauze eerst met 64 proberen.
- Nieuw: `tools/traag/Traag.java` vat de log samen (waar gaat de tijd heen).
- Getest: Build.java (877) en clienttests helling, klei, groterit, portie, heelijs, smelterbij, smelterstil. In het spel nog te zien: alles hierboven. .207 (netherite) zit hier niet in.
- Open: farm zelf aan- en uitzetten (lever), creepers weglokken terwijl de smelter loopt.

## 2027-01-02, versie 0.15.65.208

- .206 in het spel: 402 gray_concrete in ongeveer 6,5 minuut vanaf een vaste plek, maar 2 en 8 blokken niet teruggezien nadat hij van zijn plek weg was. Concrete raapt nu op bij terugkomst en na het dichtmaken, en een mislukt pad naar de plek telt pas na 8 pogingen.
- Getest: Build.java (872) en clienttests concrete en concreteveel (nu met een verplaatsing halverwege): 70/70, niets kwijt. In het spel nog te zien. .207 (netherite) zit hier niet in.

## 2027-01-02, versie 0.15.65.206

- De volle kist van timons cobblestone farm sloeg hij over door de lava van de farm zelf. LavaOk: door timon goedgekeurde kisten (aispeler/lava-mag.txt). Alleen voor het openen en pakken; vliegen en landen blijven World.hot gebruiken.
- Gather.spares: goede shovels tellen niet als dubbel tijdens een lijst.
- Getest: Build.java. In het spel nog te zien.

## 2027-01-02, versie 0.15.65.205

- Skills.bestTool gaf elk item in de hotbar .01 extra, ook met snelheid 1. Zo won een water bucket of netherite_pickaxe bij clay. Nu alleen bij echt gereedschap. Resources.makeShovels: tweede poging stone.
- Getest: Build.java en clienttests schep en concrete.

## 2027-01-02, versie 0.15.65.204

- Concrete ging per blok (7,6 s, timon: "steeds 1 voor 1 en steeds een nieuw plekje"). Nieuwe klasse Concrete: twee kuiltjes in natuurlijke grond, een vast mikpunt voor neerzetten en hakken, losse items hooguit per 128 oprapen. Vindt hij geen plek, of staat zelf graven uit, dan doet Stations.Strip het per blok zoals eerst.
- Getest: Build.java en clienttests concrete en concreteveel (server, 150 ms): 535 in 302 s (die run was nog zonder de fix voor het dichtmaken), daarna 70 in 42 s en losse stuks in 4 tot 6 s, kuiltjes weer dicht.
- Nog te zien in het spel: een volle tas halverwege, en mobs tijdens het converten.

## 2027-01-02, versie 0.15.65.203

- timon zag hem clay hakken met een water bucket in de hand. Nergens haalde of maakte hij een shovel: Skills.bestTool gaf -1 en Mine hield de hand zoals die was. Resources.noShovel/makeShovels, vooraf in Gather en halverwege in Dig; Skills.handSlot kiest een lege hand.
- Clienttest "schep". In het spel nog te zien.

## 2027-01-02, versie 0.15.65.202

- cut_copper bleef op .201 overgeslagen ("ik mis 122x copper_ore"): 22 ores in de kist trokken het recept naar ores. Crafting.plan rekent nu zonder te kleine orevoorraad als hij dan raw mist.
- Getest: alleen Build.java. Copper mijnen is in het spel nog nooit gezien.
- Tweede testlijst op .201 (34 min, 0 nieuwe chests, gestopt omdat timon de bot overnam): orange_concrete, white_stained_glass, short_grass, poplar_stairs en mud_bricks gelukt, moss_block 11 van 16. "boven de opening uit" werkte twee keer in het spel.
- Nog open: terug naar een werkplek onder de grond vindt geen route (moss, 16:00), TunnelTo naar lush caves "geen veilige gang", 40 s zonder voortgang bij mud, oude shulker op zijn kant die niet opengaat.

## 2027-01-02, versie 0.15.65.201

- Eerste testlijst met andere materials op .200: glass, packed_ice, hopper en target gelukt; orange_concrete, cut_copper, poplar_stairs en short_grass niet. 0 nieuwe chests, 26 minuten.
- Resources.blockFor: raw_copper (DEEP, gang op y 48) en short_grass; Biomes: poplar_log in dappled_forest. Wide.Roam.LEEG onthoudt een uur waar iets niet lag.
- Stations.Strip (concrete): vullen() regelt de bucket vóór het neerzetten, WheatPlot.verderop zoekt open gras, pour wacht op weggelopen water. WheatPlot.meer rekent bone meal uit.
- .200 bewees de oorzaak van de dichte shulker: het deksel wees naar een andere shulker. Skills.floorAim voorkomt dat bij nieuwe.
- Getest: Build.java (865) en clienttests concrete en grasje. Copper mijnen en poplar zoeken alleen met een losse controle; in het spel nog te zien.
- Nog open: werkbank -1768 63 -2988 ging een keer niet open ("Het recept gaf niets"), terugvliegen naar een werkplek onder de grond.

## 2027-01-02, versie 0.15.65.200

- 2-1 05:58-06:17 niets weggelegd: na DigOut.toSurface stond hij op y 60 in de opening van de grot, en WorldMap.plan leidde de vlucht naar huis weer door de grot omlaag. DigOut gaat nu eerst naar DigOut.boven (4 boven het land, hooguit 24 omhoog).
- Skills.floorAim: shulkers op de vloer klikken. Skills.Open.deksel logt waar het deksel heen wijst. Waarom de shulker om 04:35 niet openging is niet bewezen; met een blok op het deksel pakt hij nu een andere.
- AiSpeler.zonderVoorvoegsel: "@ai verzamel ..." via de koppeling ging naar het taalmodel in plaats van Plan.quickList.
- Getest: Build.java (862) en clienttests grotuit, volgat en shulkerdicht. In het spel nog te zien.

## 2027-01-02, versie 0.15.65.199

- Daggrens van 8 chests telde alleen chests voor een volle tas; doelkisten, tweede helften en kisten per soort niet. OwnChests.counts en mayAdd(n) tellen nu alles behalve de eigen opslag, "plaats een chest" en verplaatste kisten. Extra vangnet in Skills.PlaceAt.
- Gather.kistSchuld: gaat één kist niet open, dan gaat dezelfde soort door met een andere kist (hooguit 4 keer zonder winst). Doelkisten die niet opengingen komen achteraan. Alleen Build.java, niet in het spel gezien.
- Getest: Build.java (859) en clienttests kistgrens, kistenvloed en volletas.
- Volgende stap: heen en weer vliegen met een volle tas, en .199 in het spel testen met andere materials. Stone farm b is gestopt op verzoek van timon.

## 2027-01-02, versie 0.15.65.198

- Na een vlucht met 6,9 levens en zonder eten ging hij terug dezelfde grot in. Brain.eerstHerstel zet nu Herstel voor het werk, Brain.foodAlong vult eten bij voor een reis, en Defend loopt naar skeletons toe.
- Getest: Build.java en clienttests geeneten, zwaardweg en heks.

## 2027-01-02, versie 0.15.65.197

- Polished andesite overgeslagen met een volle tas (13 bows). Gather.toolKind kent nu ook bow en crossbow, en Gather.clearInv legt dubbel gereedschap als eerste weg.
- Getest: Build.java en clienttests bowtas en volletas.

## 2027-01-01, versie 0.15.65.196

- Bijna dood in een grot (drie zombies en een witch): Skills.weapon keek alleen in de hotbar, en daar zaten bows. Defend haalt het wapen nu met ToHotbar.wapen uit de tas. Skills.binnenWeg bepaalt wanneer hij onder een dak vlucht.
- Getest: Build.java en clienttests zwaardweg en heks.

## 2027-01-01, versie 0.15.65.195

- Deepslate lukte niet meer sinds hij zelf een chest in de mijn zette: Resources.nearBases en Gather.baseSpots houden 80 blokken rond elke bekende kist vrij. Eigen chests (OwnChests, met de andere helft) tellen daar niet meer voor; een base blijft beschermd door de andere chests, labels en plekken.
- Resources.Dig stopt bij steen na 90 s zonder winst zodra er geen gang meer is, zodat Seek verder graaft. Gather.defer werkt ook tijdens zelf halen.
- Getest: Build.java en clienttests leegplek en bulkdiep. Een eigen chest midden in de mijn is alleen met een losse controle getest.
- Namen die op " vindplaats" eindigen gaan altijd naar Memory.vindplaatsen (ook bij "onthoud" en bij het laden), dus ze tellen niet mee voor de 64 plekken. Alleen Build.java.

## 2027-01-01, versie 0.15.65.194

- Gather.obtainTrips telde alle ritten van de hele opdracht en stopte na 12 (deepslate bricks en polished deepslate overgeslagen). Gather.goedeReis: vanaf 96 stuks telt een rit niet mee.
- Skills.Eat: eerst kijken of er gegeten is, en een harde grens van 240 tikken over alle takken heen.
- Getest: Build.java en clienttests linkerhand en phantoms (eten). Het niet meer overslaan moet in het spel blijken.

## 2027-01-01, versie 0.15.65.193

- Deepslate bricks werd overgeslagen: onthouden plek leeg, 10 keer verkennen, klaar. Resources.Seek graaft nu met TunnelTo 44 blokken verder (Seek.verderop, hooguit 4 kanten, niet bij een base) en vervangt de vindplaats.
- Memory.vindplaatsen los van plekken (46 ritten braken af op "Maximaal 64 plekken"). De nieuwste van de twee wint, dus oude zelf gevonden plekken in de plekkenlijst worden vanzelf ingehaald.
- De melding over lava bij een kist noemt nu de plek, zodat Gather de goede kist overslaat.
- Getest: Build.java (850) en clienttest leegplek. In het spel nog te zien bij deepslate.

## 2027-01-01, versie 0.15.65.192

- Stone farm b stopte twee keer op shulker boxes (menu open na het slapen; in een grot geen route naar de shells). Gather: eerst DigOut.toSurface en naar de base, dan 4 tegelijk met crafting table erbij; grens van 30 per lijst is nu 200. Skills.Chest en Skills.Store sluiten een ander menu eerst, hooguit 3 keer.
- Getest: Build.java en clienttest geenshulker (dichtbij huis). Het stuk uit de grot en het menu na het slapen zijn nog niet apart getest. Gezien in de test: een tweede shulker naast de vorige neerzetten kost soms 4 s ("geen mikpunt"), daarna lukt een andere plek.

## 2027-01-01, versie 0.15.65.191

- Dood door een witch in een grot (1-1 05:55). Skills.witch plus Defend: erop af lopen en slaan, gaat voor vluchten, eten en herstellen; na 15 s niet bereikt 20 s vluchten. Hoog in de lucht niet.
- Na de dood: Brain.eerst zet de opdracht via de wachtrij opzij en haalt eerst de spullen. De opdracht stopt ook niet meer in de tikken voor het doodsscherm.
- Getest: Build.java en clienttests heks (3 controles), spullen en phantoms. Nog te zien in het spel: een Gather-lijst die na doodgaan verdergaat.
- Stone farm b stopte 31-12 13:43 met "geen nieuwe shulkerbox": shells gepakt, tas vol, shells weggelegd. Gather.voorShulker houdt shells en chests in de tas zolang hij een shulker box maakt; alleen mislukte pogingen op rij tellen nog (eerst stopte de hele lijst na 4 over alle dagen). Alleen Build.java; in het spel nog te zien.

## 2027-01-01, versie 0.15.65.190

- Hands slaat nooit op een iron golem in het richtkruis (dat hij hem raakte is een vermoeden). Sweep: pogingen tellen opnieuw na wegleggen.
- In het spel gezien op .189: "ruim je kisten op" haalde ruim 380 losse chests weg; geen verlies van inhoud gevonden.
- Getest: Build.java en clienttest "kistenvloed". De golem is niet apart getest. Open: een boze iron golem telt nog niet als gevaar; Sweep logt bij een volle tas niet wat er uit de chest ging.

## 2026-12-31, versie 0.15.65.189

- Kistenexplosie (nacht van 28 op 29-12, 395 plekken): Brain.stashTask legde met Integer.MAX_VALUE weg, en dan laat Skills.Chest gereedschap en eten zitten. Met een tas vol dubbel gereedschap bleef elke nieuwe chest leeg. Nagespeeld met de oude code in de clienttest ("geklikt 0" in een nieuwe lege dubbelkist).
- OwnChests.java: lijst van zelf geplaatste chests, hooguit 8 per etmaal, eerst een eigen chest met plek, en de opdracht "ruim je kisten op" (Sweep).
- Getest: Build.java en clienttest "kistenvloed". Nog in het spel te zien: opruimen tussen honderden dicht op elkaar staande chests.

## 2026-12-31, versie 0.15.65.188

- NieuwePick.java: nieuwe silk touch pickaxe als de oude niet meer op het anvil kan, midden in een lijst (die staat zolang opzij), hooguit 75 minuten. Gestart vanuit Brain.repair, alleen in de overworld.
- Resources.MetSilk: stone hakken stopt als de silk touch pickaxe op is. Gesprek.praat negeert "zonder mending". Workbench.schuin: landen voor een crafting table. Resources: wooden pickaxe als er niets anders is (een eindeloze lus, in de test gevonden).
- Getest: Build.java en clienttests nieuwepick (22 s), heelsteen, opknappen, eigengear. In het spel nog te zien: NieuwePick midden in een lijst, en landen voor een crafting table (niet apart getest).

## 2026-12-31, versie 0.15.65.187

- Opknappen.java: silk touch pickaxe zonder Mending repareren met diamonds op het anvil, vanzelf bij 15% over. "zonder mending" bij een los stuk gear.
- Getest: Build.java en clienttest "opknappen" (diamonds bij zich, anvil dichtbij). Diamonds uit een kist halen, levels halen en de reis naar het anvil moeten nog in het spel blijken.

## 2026-12-31, versie 0.15.65.186

- Hij stond stil met honger: eten in de linkerhand telde als eten bij zich, maar Skills.Eat vond het niet. Nu eet hij het op, en elke mislukte poging krijgt een pauze.
- Getest: Build.java en clienttest "linkerhand".

## 2026-12-30, versie 0.15.65.185

- Stone met silk touch heel hakken (Resources.stoneHeel, silkPick), eerst maken wat al in de tas zit, juiste kist overslaan (Gather.plekIn).
- Getest: Build.java en clienttest "heelsteen". De lijst kiest in de clienttest zelf voor stone hakken; het hele rondje van hakken tot inpakken moet nog in het spel blijken.
- Open: de smelter gaf in het spel maar ongeveer een derde van de invoer terug.

- Een duidelijke opdracht start meteen, ook als er nog iets ouds in de wachtrij ligt. Alleen Build.java gedraaid.

## 2026-12-30, versie 0.15.65.184

- Uit een grot met een volle tas (Skills.Mine.volMag in DigOut) en een kleine opslag bij afsluiten (Blokken.snel, bestand "blokkenbij").
- Getest: Build.java (opslaan, afsluiten, weer laden) en de clienttest "volgat". Hoe lang afsluiten duurt met de grote kaart moet nog in het spel blijken.

## 2026-12-30, 0.15.65.183

- Gezien op .181 (een uur cobblestone): 38,6 min hakken, 8,9 wegleggen, 7,2 reizen, 5,1 overig; 5 keer een gang bij hetzelfde water, en gangen opgegeven met "te weinig erbij in 60 s" en "ik kom niet bij mijn gang".
- Veranderd in Galerij: NAT (water onthouden, deze sessie), water en bereik in de keuze van de gang, alarm voor water of lava alleen op zijn plek in de gang. In Resources.Dig telt gangT alleen tikken dat hij hakt.
- Getest: Build.java (818 controles) en met 100 ms vertraging de clienttests "bulkwater" (nieuw: 3 keer water in de gang, 70 s weg en terug) en "bulklava" (geen schade).
- Nog in het spel te meten: items per uur en de GALERIJ-regels met "gestopt". Dat de tijdteller de oorzaak was van "te weinig erbij" is uit de code afgeleid, niet in het log van .181 nagekeken.

## 2026-12-30, versie 0.15.65.182

- Volle tas met het item zelf eerst inpakken (Gather.volMetZelf), teller loopt door na wegleggen (Dig.weggelegd), naar huis vanuit een grot (Brain.storage).
- Getest: clienttest "volletas" (beide delen) en Build.java. De weg naar huis vanuit een grot is alleen gebouwd en moet nog in het spel blijken.

- Clay, glowstone en snow niet met silk touch: hij kreeg blokken en telde clay_ball op 0 (cyan_terracotta van stone farm b).
- "Draait rondjes" komt niet meer in de log als er in die 10 s wel iets bijkwam (hakken in de gang van 3x3). Alleen Build.java gedraaid.
- Getest: Build.java en de clienttest "eigengear".

## 2026-12-30, 0.15.65.181

- Met alleen een silk touch pickaxe hakte hij stone met de shovel (bestTool gaf niets terug): nu altijd de juiste soort tool.
- Dig.noPick kijkt daarom zelf naar silk touch: voor cobblestone maakt hij nog steeds eerst een andere pickaxe.
- "je gear zijn van jou" vult eigenGear aan in plaats van te vervangen.
- Getest: Build.java en de clienttests "eigengear", "zijdezacht" (nieuw) en "bulk".

## 2026-12-30, 0.15.65.180

- Nieuw: Galerij.java, gebruikt in Resources.Dig vanaf 96 blokken steen zonder box. Lukt het niet, dan de oude manier (Skills.Mine); 25 blokken verderop probeert hij het opnieuw. BreekAccess leest alleen de pauze na een blok.
- Gemeten (nieuwe clienttest "bulk", "bulkdiep"): stone 5.770 -> 8.209 per uur, deepslate 7.781. Zonder Haste is ongeveer 9.000 het maximum: 3 tikken per blok plus 5 tikken vaste pauze.
- Lava: een plak mag niet als er lava binnen 5 blokken is, en elke tik kijkt hij 3 blokken om zich heen. Clienttest "bulklava" (100 ms vertraging): 5 keer lava vlak voor hem, elke keer dichtgemaakt, geen schade.
- Niet getest: echt terrein met grotten en mobs in de donkere gang, en een hele lijst in het spel.
- Volgende stap: tijd rond het hakken (reizen, wegleggen) met de metingen uit het spel.

## 2026-12-30, 0.15.65.179

- Gezien op .177/.178: beide eigen netherite pickaxes lagen in kisten (één als "dubbel gereedschap", één door een plan van het taalmodel) en hij mocht ze niet terugpakken.
- Owned.blijft (niet wegleggen), Owned.terug en Chest.eigen (alleen exact gelijke eigen gear terug), Plan.EigenGear met een kist.
- Getest: Build.java en de clienttest "eigengear" (nieuw).

## 2026-12-30, 0.15.65.178

- De laatste netherite upgrade template thuis blijft liggen (Brain.templatesHome; een template ver weg telt niet mee). "craft netherite_upgrade_smithing_template" gebruikt nu GearSet.DupTemplate.
- Een tweede pickaxe met dezelfde fortune of silk touch wordt niet meer naar netherite gebracht (Gear.dubbel).
- WheatPlot.verderop: gras tot 160 blokken verderop als er bij de opslag niets is.
- WheatPlot: een gelukte klik telde als mislukt en na de eerste oogst bleef hij op zijn eigen veldje staan; allebei weg, en hij mag er 45 minuten over doen.
- Getest: Build.java (810 controles) en de clienttest "veldje" (nieuw). De templates en pickaxes zijn niet in de client of het spel getest.

## 2026-12-30, 0.15.65.177

- Gezien op .176: nieuwe lava op zijn eigen weg terug in de nether; dezelfde route steeds opnieuw, geen gang mogelijk omdat hij zweefde, daarna gestopt. Ook koos hij een portaal boven het bedrock.
- Nieuw: DigOut.naar (zoekt over de geladen wereld en WorldMap, vliegt en hakt, nooit langs lava, vlak bij lava stap voor stap), gebruikt in Nether.home na het eigen spoor. Nether.back neemt een portaal aan de andere kant van het bedrock alleen met een spoor erheen. Brain.lavaEscape: boven land en niet vliegend laat hij zich zakken.
- Getest: Build.java (809 controles) en de clienttests "omleiding" en "omweg" (nieuw, allebei zonder schade door lava) en "verdwaald". Niet getest: over 300 blokken of door stukken die niet geladen zijn; dat moet in het spel blijken.
- Nog open: bij het graven naar debris zonder veilige beginplek probeert hij te lang nieuwe plekken.

## 2026-12-30, 0.15.65.176

- Gezien op .174: dood door phantoms. Hij vluchtte 3 minuten omhoog, at niet (gebruiktoets ingedrukt, eten bleef gelijk) en zocht zijn spullen daarna op de hoogte waar hij doodging, niet op de grond eronder.
- Nieuw: Schuil (dak binnen 32 blokken, anders een gat met deksel; zonder pickaxe alleen dirt; zonder vliegen een trapje eruit) en Raap (spullen onder de plek van doodgaan, gear eerst). Skills.hostile telt Phantom mee, Flee geeft door aan Schuil, Eat draait echt weg van het blok, Brain.foodChest liever met 16 of meer stuks en tot 1500 blokken bij eten 10 of lager.
- Getest: Build.java (808 controles) en de clienttests "phantoms", "schuilgat" en "spullen" (nieuw). Niet getest: phantoms tijdens het vliegen, het wegdraaien bij eten en ver weg eten halen; die moeten in het spel blijken.

## 2026-12-30, 0.15.65.175

- Gezien op .174: bij het wegleggen van 41 shulkers vast bij één shulker; 26 bleven staan, telden bij het natellen als kwijt en hij begon alles opnieuw te halen (73 items).
- Veranderd: Gather.putAway (vast = deze shulker overslaan, pas van de lijst als hij echt in de kist ligt), hooguit twee extra rondes (storeFails, storeRounds), recount haalt niets opnieuw als een kist of shulker niet te zien is.
- "Om 17x bucket mis ik 302x iron_ingot": hij wilde ingots uit nuggets maken en die nuggets uit omgesmolten gereedschap. Beide weg (Recipes.meltsGear, Crafting.fewNuggets).
- Getest: Build.java (803 controles) en de clienttest "ingesloten" (nieuw): één shulker onbereikbaar, de andere twee in de kist, niets dubbel gehaald. Niet getest: het vastlopen tijdens het vliegen zelf, en ijzer halen in het spel.

## 2026-12-30, 0.15.65.174

- Gezien op .173: 1 vak vrij, 3 keer "Niets om weg te leggen", 37 keer een bucket willen craften met een volle tas, water_bucket overgeslagen.
- Veranderd: Gather.roomFor, keepFor en clearMore, Brain.forceRoom, Wide.Room en de controle op een lege bucket in Wide.fluid.
- Getest: Build.java en de clienttest "buckets" (nieuw): 34 vakken grondstoffen voor een later item, 6 water buckets geleverd. Daar maakte de gewone opslag de ruimte; Brain.forceRoom zelf kwam niet aan de beurt. Niet getest in het spel.

- Zelf getypte coördinaten bij "ga naar" gelden in de wereld waar hij is; eerder weigerde hij in de nether als er thuis iets op dat punt lag (Plan.GaNaar.getypt).
- Een nieuwe "ga naar" vervangt de vorige in plaats van hem in de wachtrij te zetten (AiSpeler.begin, alleenReis). Ander werk gaat nog wel opzij en komt daarna terug.
- Getest: Build.java. Niet getest in het spel.

## 2026-12-30, 0.15.65.173

- Gebruik deze, niet .172: die release sloeg na een verkeerde wereld de kist 3 dagen over (gezien in de clienttest, hier opgelost in Gather).

## 2026-12-30, 0.15.65.172

- Gezien op .170: portaal na 20 s opgegeven, daarna toch erdoor; 5 minuten birch zoeken in de nether, 2850 blokken van het portaal; daarna een onbereikbaar portaal gekozen.
- Veranderd: Resources.Nether (leaving, arrived, portalOrder, nextPortal, ownWay, expectT op 0 na een mislukking), Gather.astray, Brain.dimChanged.
- Getest: Build.java (800 controles) en de clienttest "verdwaald" (nieuw): midden in een stap in de nether gezet, stap gestopt, door het portaal terug, lijst af. Niet getest: portaal dat te laat werkt, terug langs een spoor van meer dan 300 blokken, het volgende portaal proberen. Nog niet op de laptop gezet.

## 2026-12-30, 0.15.65.171

- Gezien op .170: met 394 cobblestone en 3 oude diamond armor de nether in, tas te snel vol.
- Veranderd: Brain.netherBag en netherJunk (nieuw), Resources.Nether fase 0 (eerst wegleggen, dan eten, dan het portaal).
- Getest: Build.java (797 controles). Niet getest in het spel en nog niet op de laptop gezet.

## 2026-12-30, 0.15.65.170

- Gezien op .169: nog steeds "Ik ken er 0 lege"; de lege in "stone farm" zijn vooral white, en die kleur staat zelf op de lijst.
- Veranderd: Gather (sureEmpty, spareEmpty, overEmpty, mayFill; "ligt al in de doelkist" voor elke kleur), AiSpeler (geheugensleutel "<id>@leeg" naast "shulker:leeg").
- Getest: Build.java (796 controles). Niet getest in het spel.

## 2026-12-30, 0.15.65.169

- In het spel gezien op .168: met 1,6 levens uit de nether naar huis gevlogen, gegeten en hersteld, alle gear nog. Stone farm b loopt weer.
- Veranderd: Brain (wacht zonder opdracht): bij weinig levens niet steeds opnieuw vluchten als er geen mobs zijn en eten niet kan.
- Veranderd: Gather.emptySource, spareEmpty, mayFill en Brain.emptyShulkers. "Ik ken er 0 lege" kwam doordat de lijst zelf een white_shulker_box vraagt: toen telde geen enkele lege shulker in de doelkist mee (96 stuks).
- Getest: Build.java (795 controles). Niet getest in het spel.

## 2026-12-30, 0.15.65.168

- Veranderd: Gevaar (nieuw, aispeler/gevaar.txt), Muur.extra en Muur.kruist tellen die plekken mee, Brain (melden bij schade, vluchten alleen met mobs in de buurt).
- Getest: Build.java. Niet getest in het spel.

## 2026-12-30, 0.15.65.167

- Veranderd: Brain.Herstel (nieuw, in plaats van de noodstop bij 6 levens, hooguit 3 keer per 20 minuten), Brain.fetchFood, Resources.Nether (eerst eten, leaveNether). Gezien op .166 om 01:55-01:57: quartz halen zonder eten, piglins en hoglins, van 19 naar 1,6 levens, en de noodstop brak zijn eigen terugvlucht af.
- Getest: Build.java. Niet getest in het spel.

## 2026-12-30, 0.15.65.166

- Veranderd: Reconnect (nieuw), AiSpeler (leave, tick, join). Gezien: op 29-12 16:36 en 30-12 00:23 "Connection reset", daarna stil tot iemand het spel opnieuw startte.
- Getest: Build.java. Niet getest in het spel.

## 2026-12-30, 0.15.65.165

- Veranderd: Wide.Lava (klaar bij een volle tas met 4+ volle buckets), Gather (reizen voor niet-stapelbare items tellen niet mee), Brain.fullBag (eerst bestaande kisten), surplus (minder armor), sortAway (geen buckets terug in een kist). Gezien op .164: item 28 van 40 (voorbij de comparator), 0 vrij, 10 water buckets, 9 vakken logs, 3 diamond armor; 8 keer "geen vak vrij om te craften".
- Getest: Build.java. Niet getest in het spel.

## 2026-12-29, 0.15.65.164

- Veranderd: Stations.MachineSmelt (PENDING weg bij klaar, eerst uitvoer bekijken, SLOW 30 minuten), Gear.Wear en Gear.upgrade (beter eigen armor wisselen), Brain (wearT). Gezien op .163: 410/408 stone in 74 s, daarna "39x zonder uitvoer: hij staat stil" en alles in een losse furnace; netherite chestplate, leggings en boots in de tas, diamond aan.
- Getest: Build.java. Niet getest in het spel.

## 2026-12-29, 0.15.65.163

- Veranderd: Skills.OnFail (bleef na OPSLAG_NODIG voor altijd vol melden), Brain.storage (vals alarm bij 3+ vrije vakken), Brain.emptyShulkers, Brain.stashTask (plek na het halen), PlaceAt (farSteps), tas in de log. Gezien op .162: van 05:58 tot 16:35 dezelfde ronde van 83 s op de comparator, 469x "tas is vol", 134x "te ver". De tas zelf stond niet in de log; dat er plek was is afgeleid uit de code en uit "alles is gereedschap".

- Veranderd: Squids (depth, airNeeded: hoe dieper hoe eerder omhoog; doel hooguit 12 diep; onder een rand meteen terug naar open water), Brain (toetsen los voor het omhoog zwemmen). Aanleiding: lucht tot 50-55 op .144/.145. Dat een vastgehouden toets hem onder hield is afgeleid uit de code, niet gezien.
- Veranderd: Gather.makeDouble (tweede kist met dezelfde kant naar voren, via PlaceAt.facing), Gather.unskipText met AiSpeler ("zet X weer aan" zonder taalmodel en zonder lopende lijst).
- Getest: Build.java. Niet getest in het spel.
- Lava: Wide.lavaSpot accepteert in de overworld alleen lava onder open lucht. Bewust zo gelaten: scheppen in grotten of de nether brengt de netherite gear in gevaar; eerst in de log kijken waarom het zoeken aan de oppervlakte niets vond.

## 2026-12-28, 0.15.65.162

- Veranderd: Owned.ownTool en gearAll, Skills.mine (eigen netherite is niet van timon) en netheriteTool, Skills.Chest.room, Gear.LeaveHome (volle kisten overslaan). Gezien op .160: "geen goede pickaxe voor ancient_debris" met een netherite pickaxe in de hand, en 3 volle kisten met elk 101 klikken.
- Getest: Build.java. Niet getest in het spel. Letten op: gebruikt en repareert hij alleen zijn eigen netherite tools.

## 2026-12-28, 0.15.65.161

- Veranderd: Stations.Smelt (stilstand na 30 en 60 s, logregels OVEN), fuelValue (geen crimson of warped). Gezien op .160: 5 van de 9 stukken netherite, een reis van 11 minuten met 16 debris; de furnace stopte bij 12 van 24 en later bij 0 van 12, en 12 debris bleven achter.
- Getest: Build.java. Niet getest in het spel. Dat het hout uit de nether de oorzaak is, is afgeleid uit de code, niet gezien; de regel OVEN "al 30 s niets" laat het zien.

## 2026-12-28, 0.15.65.160

- Veranderd: Gear.Netherite (reis pas als er niets meer te maken is, opbrengst over reizen heen geteld, debris is kostbaar), GearSet (in de nether eerst terug), Resources.Dig (tries, lavaBelow). Gezien op .159: 0 debris in 8 minuten, drie keer hetzelfde stuk, hangen boven lava, daarna 6 minuten tas legen bij kisten op het netherdak.
- Getest: Build.java. Niet getest in het spel.

## 2026-12-28, 0.15.65.159

- Veranderd: Skills.Repair (work, noGain, levensgrens ook bij gereedschap), Skills.Defend.tired, Brain (niet verdedigen tijdens repareren met 12 levens of meer). Gezien op .158: 9 minuten in de xp farm, level 8 naar 44, slijtage van de pickaxe bleef 1306.
- Getest: Build.java. Niet getest in het spel.

## 2026-12-28, 0.15.65.158

- Veranderd: Resources.Dig (WALKED, fresh, probe, again, noRoute, debrisRoute), Gear.Netherite (eerst terug uit de nether, een reis met opbrengst telt niet als mislukt), GearSet (eigen set met diamond stukken is niet klaar). Gezien op .157: 8 debris in 87 minuten; na 14:16 steeds dezelfde gangen (4078 gangstappen, 328 keer hakken), 81 debris gezien en 0 over, 158 keer "geen veilige route" na 40.000 stappen, en daarna "geen template meer" omdat hij nog in de nether stond.
- Getest: Build.java. Niet getest in het spel.
- Open: 39 keer een gangstap zonder pad (hij duwt tegen netherrack op een trap omlaag); wordt nu opnieuw geprobeerd, de oorzaak is niet gevonden.

## 2026-12-28 13:45, 0.15.65.157

- Veranderd: Resources.Dig (begin, elsewhere, entry: andere beginplek voor de gang naar ancient debris; terugweg eerst naar die plek), Gear.LeaveHome (meer kisten proberen, anders niet vertrekken). Gezien op .155: bij het portaal gaf strip() in geen enkele richting een gang, twee reizen van 8 en 3 seconden zonder debris.
- Getest: Build.java. Niet getest in het spel. De regel "hier kan geen gang beginnen" in het log noemt de reden.
- Open: waarom het bij het portaal niet kan is nog niet bekend (kist in de buurt, iets gebouwds, soul sand of lava).

## 2026-12-28 13:30, 0.15.65.156

- Veranderd: Skills.Fly (preciezer aankomen bij precision onder .6, midden(), geen KLAAR zonder verplaatsing), Brain.muur (uitzonderingen gelden alleen als er geen reis loopt), tools/kaart/Kaart.java leest een stuk van de kaart.
- Getest: Build.java, clienttest `TESTS=muur,nis`. In de nagebouwde nis kostte de uitgang eerst 14 tot 29 s, nu 7 tot 9 s. Niet getest: de echte xp farm met de vliegsnelheid van de client op de laptop.

## 2026-12-28 13:20, 0.15.65.155

- Veranderd: Blik.java en BlikMixin. Gezien op .153 vanaf 11:48 (Flight ging net aan): de yaw stond bij elke tik weer op dezelfde waarde, dus hij kwam nooit verder dan één stap van 38 graden en vloog alle vluchten naar het westen achteruit (5,9 in plaats van 24 blokken per seconde). Drie tikken achter elkaar teruggezet: dan zet Blik vóór het vizier en vóór het bewegen de eigen blik terug. Dit is de enige plek die de yaw rechtstreeks zet, en alleen naar waar de AI al keek.
- Getest: Build.java en clienttest `TESTS=draai,muur` (draai met een nagemaakte vergrendeling).
- Gezien in het spel (13:09): BLIK noemt `Flight.onPostTick` van Vesper. Heenvluchten weer 44 en 49 s, 0 keer achteruit.

## 2026-12-28 13:05, 0.15.65.154

- Veranderd: GearSet.partial (eigen set: complete stukken alvast naar netherite, daarna weer enchanten), Gear.tooPoor (alleen wachten op villagers bij te weinig emeralds), Stations.BLOCKED (grindstone waar hij niet bij kan: andere of zelf neerzetten). Gezien op .153: 8 van 9 stukken compleet als diamond, vast op de boots (feather falling 4, mending); 41 van 100 min wachten op een book dat niemand verkoopt, 24x "geen weg" naar de grindstone. Open: kijkrichting blijft vast op een hoek sinds 11:50 (eigen thread). Niet getest in het spel: .154.

## 2026-12-28 11:00, 0.15.65.153

- Veranderd: Muur.Wacht telt pas vanaf het begin van een reis (op .151 41 van de 46 ingrepen met de reden "al 3 seconden", in de bekeken voorbeelden zonder toetsen); Stations.Sell merkt een blok tussen hem en de villager; Skills.Walk wacht korter na "geen pad".
- Getest: Build.java en clienttest `TESTS=muur` (die laatste vóór de wijziging in Stations.Sell). Niet getest: verkopen in het spel.

## 2026-12-28 11:10, 0.15.65.152

- Veranderd: Owned.owns telt van gelijke stukken zoveel als er gemaakt zijn (was: geen een zodra er meer bij me zijn), Owned.carried idem; de grindstone blijft streng (Stations.Grind met Owned.carriedNow). Gezien op .151: 5 gelijke leggings met alle enchants, na elke voltooide leggings weer "leggings: craften" en 7 diamonds minen. Niet getest in het spel: .152.

## 2026-12-28 09:55, 0.15.65.151

- Veranderd: Muur.java (bewaking los van de taaktitel, onthoudt waar hij vastliep; Muur.beurt laat elke lopende route vervallen), Brain.muur, Skills.Terug, Blokken.java (soorten blokken per chunk, `<server>-blokken-<dimensie>.bin.gz`), Wide.Roam gebruikt die eerst. Skills.Walk: springen is geen vooruitgang meer; World.feet rekent vanaf de grond; Resources.TunnelTo landt eerst. WorldMap: vak boven een fence of wall is dicht.
- Getest: Build.java en de clienttest `TESTS=muur` (lopen, mijngang vanuit een sprong, vliegen, walls, bewaking 1 en 3 keer).
- Niet getest: in het spel met Meteor Flight, de echte mijnreis, en zoeken via Blokken.

## 2026-12-28 09:45, 0.15.65.150

- Veranderd: Resources.Deep leegt de tas vóór elke reis bij minder dan 10 vrije vakken (clearStep: puin weg, dan Resources.storeHome), en gaat na een volle tas onder de grond terug naar dezelfde plek (hooguit 4 keer). makeRoom wacht na een mislukte Toss.
- Gezien op .149: drie reizen met 0 diamonds; in de gang 3x "Geen ruimte om iets weg te gooien" in 0,2 s. De bot stond niet stil.
- Getest: Build.java. Niet getest in het spel: .150.

## 2026-12-28 09:15, 0.15.65.149

- Veranderd: GearSet.bulky/"tas legen" vóór enchanten en minen; Resources.Deep vertrekt niet zonder plek; Brain.emeraldsTask verkoopt eerst wat hij heeft en haalt alleen wat past. Gezien op .147: 1024 iron bij zich, 36 mijnreizen met 0 diamonds, na 07:48 geen verkoop meer. Getest op .147: iron uit de testkist-shulker halen en verkopen werkt (tot 60 emeralds per ronde, daarna zijn de villagers uitverkocht). Niet getest: .148 en .149 in het spel.

## 2026-12-28 09:30, 0.15.65.148

- Veranderd: alles tegen stilstaan door een volle tas. Brain.storage: na de vlucht naar huis nu ook echt wegleggen (emptyBag); homeTrips telt pas opnieuw als dat lukte. Brain.fullBag wacht alleen als de tas vol blijft en gaat terug naar het werk. stashTask(keep, build): ook buiten de base zelf kisten maken, één kist als de tweede niet lukt, plek tot 16 blokken. reserveChests: 2 chests bij me. surplus: dubbel gereedschap, eten en lege shulkers. dropCheap: één goedkope stapel weg vanaf poging 2. fullFail: stap mislukt door een volle tas wordt eerst opgeruimd en herhaald. Gather en GearSet melden een volle tas zelf.
- Getest: Build.java. Niet getest in het spel: alles hierboven.
- Open: een tas zonder leeg vak, zonder chests en met alleen waardevolle spullen kan nog alleen wachten en opnieuw proberen.

## 2026-12-28 07:40, 0.15.65.147

- Veranderd: Brain.fullBag (volle tas pauzeert nooit meer: kist bijzetten, dan steeds langer wachten en opnieuw); stashTask maakt eerst vakken vrij en haalt bekende kisten; vanaf 48 blokken van huis eerst naar huis. emeraldsTask ziet iron in shulkers en in oude testkisten (Brain.tradeIron), oorzaak van "maar 1 emerald". Resources.Deep.MINED: lege mijnplekken niet opnieuw, 6 plekken per ronde. GearSet: na een ronde zonder alle enchants eerst books kopen in plaats van minen. Skills.Chest: volle tas meteen melden en daarna de kist opnieuw openen. Resources.Dig gooit ook bij diamonds puin weg; GearSet mint alleen met plek en wacht op uitverkochte villagers. tools/bewaker/bewaker.ps1: bewaakt het log zonder AI.
- Getest: Build.java (752 controles), bewaker met nagemaakte logs. Niet getest in het spel: alles hierboven. Oorzaken nagekeken in het log van 27/28-12: 10 mijnreizen stopten allemaal met "inventaris is vol; 0x diamond", 1727 iron blocks zaten in een shulker in een doelkist, 745 emeralds nodig.

## 2026-12-27 21:05, 0.15.65.146

- Veranderd: GearSet dupliceert templates tot todo+1. timon (20:59): de bot mag zijn diamonds voor zijn eigen gear gebruiken, zolang hij minstens 1 template overhoudt. De gear-opdracht pakte 41 diamonds en 1 template uit base-kisten. Niet getest: .146.

## 2026-12-27 20:30, 0.15.65.145

- Veranderd: Brain tossN-limiet; openWaterAbove laat niet-volle blokken door; Gather "portie te klein" niet voor niet-stapelbare items. Gezien op .144: 5263x Toss mislukt in 9 min; squids: lucht 55 doordat DigOut een omweg koos terwijl recht omhoog vrij was; 17 lava buckets in de tas met 2 vrije vakken. Getest op .144: overslaan stopt de grondstof-stap, zand van overgeslagen concrete weggelegd. Open: obsidian zoekt lava aan de oppervlakte terwijl hij een lavameer kent; geen kist met plek: zelf een kist in de rij zetten; schep op. Niet getest: .145.

## 2026-12-27 19:00, 0.15.65.144

- Veranderd: Squids.Hunt kiest alleen squids met open water erboven (Brain.openWaterAbove), geen glow_squid voor ink_sac, giveUp na mislukte Go; Gather.setSkip stopt ook als het lopende lijstitem het overgeslagen item is; listed/wanted/clearInv laten overgeslagen items los. Getest op .143: bovenblijven werkt, 14 ink in 55 s, daarna naar squids onder de rivierbodem (lucht 50, met de hand eruit). Niet getest: .144.

## 2026-12-27 18:45, 0.15.65.143

- Veranderd: Brain.openWaterAbove (geen DigOut in open water, ook niet bij de noodstop onder 60 lucht); na bovenkomen bij squids/spullen blijven tot max-20 lucht; squids omhoog bij 150. Gather.unskipSaved en geen aantal bij overslaan. Getest op .142: geen op en neer meer, 26 ink sacs in 2 min, maar lucht tot -5 (20 naar 13 levens) doordat hij zonder adem te halen weer dook en een omweg naar boven nam. Niet getest: .143.

## 2026-12-27 18:15, 0.15.65.142

- Veranderd: Brain fetchLoot-regel geldt ook voor titels met "squid"; Brain telt onderwater-starts (10 per minuut = unstick); Squids.Hunt laat een squid na 30 s. Gezien op .141: gray concrete, squids jagen, 607x "onder water tijdens een taak" in 16 min met 234-256 lucht, 0 ink sacs (timon: "hij loopt steeds vast in het water"). Niet getest: .142.

## 2026-12-27 16:40, 0.15.65.141

- Veranderd: Resources.Dig maakt bij noPick n stone pickaxes (rest/120+1, max 6) via supply, iron alleen als terugval. Gezien op .140: na elke 131 blokken 5 min verloren (3 iron ingots smelten). Getest op .140: bows kopen met zelf verdiende emeralds werkt; in kistenrij een extra dubbele "stone farm". Open: makeDouble kijkt niet of de kant vrij is (kist met sign op de noordkant). Niet getest: .141.

## 2026-12-27 15:30, 0.15.65.140

- Veranderd: Gather.makeDouble slaat dubbele kisten over in plaats van te stoppen en craft zelf een kist; makeDouble gaat voor newChest; newChests-limiet 8. Gezien op .139: "stone farm" -1742 bleef enkel, "geen kist om dubbel te maken". Open: lege white_shulker_box in doelkisten tellen niet mee (staat op overslaan). Niet getest: .140.

## 2026-12-27 15:10, 0.15.65.139

- Veranderd: Gather.halfFull voor labelChestWithRoom en looseChest. Gezien op .138: alle "stone farm"-kisten vol; na de ene helft koos hij de andere helft van dezelfde kist. Open: al weggelegde lege white_shulker_box telt hij niet mee (plan zegt nog 48); bij alle doelkisten vol niet 101 klikken per ronde maar melden en een kist bijzetten. Niet getest: .139.

## 2026-12-27 15:00, 0.15.65.138

- Veranderd: Gather kiest voor losse shulker_box-items een nieuwe kist als de vorige vol is (seenFull of geen vrije plek), ook na een mislukte ronde. Gezien op .137: white_shulker_box 22/48, daarna 3x geen voortgang bij een volle "stone farm"-kist. Getest op .137: overslaan blijft na herstart. Open: ophalen vliegt 300 blokken voor 2 ores (bij een kist met een wither). Niet getest: .138.

## 2026-12-27 14:45, 0.15.65.137

- Veranderd: Brain.storage gaat ver van huis meteen naar huis; storeLabel weigert kisten verder dan 64 van huis. Gezien op .136: 7 keer weggelegd in vreemde kisten tot vlak bij een wither, crafter 0/352 in 40 min (tas vol oak_log, porties 88, 44, 1). Getest op .136: pickaxe maken werkt. Open: porties plannen op vrije plekken, ophalen opnieuw proberen bij huis. Niet getest: .137.

## 2026-12-27 14:00, 0.15.65.136

- Veranderd: Resources.Dig.noPick + pickaxe maken; Gather skip bewaard in overslaan.txt en stopt batchItem; FlyRoute.noWay onder de grond meteen DigOut.toSurface; richtingen in Gesprek- en Coach-prompt. Getest op .135: vluchten lopend weg werkte; oorzaak 0/768 stone was alleen een Silk Touch pickaxe. Niet getest: .136. Open: creepers op afstand houden tijdens reizen, "farm N cobblestone" telt de inventaris mee.

## 2026-12-27 13:30, 0.15.65.135

- Veranderd: Skills.Flee: onder de grond eerst DigOut.toSurface, zonder vliegruimte tot 3 keer lopend weg (Walk). Gezien op .134: creeper en skeleton in een grot, naar 2-3,6 hp, bleef hangen; spel gesloten. Ook gezien: stone afgraven gaf 0 (3 rondes van 0/768), oorzaak onbekend. Open: stone uit een eigen groeve in plaats van grotten. Niet getest: .135.

## 2026-12-27 13:00, 0.15.65.134

- Veranderd: Plan.Leg shulker#<n> zet activeTarget op de genoemde kist. Gezien op .133: "zet shulker 286 in kist stone farm" geweigerd door de bescherming. Niet getest: .134.

## 2026-12-27 12:45, 0.15.65.133

- Veranderd: Plan.Aantrekken (Gear.Wear) via chat, Terughalen eindigt met Wear. Gezien op .132: geen crash, Terughalen startte zelf, 6 stapels zelf opgedoken, rest met de hand; helmet, pickaxe, shovel, axe, shears, bows en 2 shulkers kwijt. Open: sneller naar lucht onder water, Terughalen de tunnel in, zonder opdracht naar land in plaats van op en neer dobberen, niet hakken onder water. Niet getest: .133.

## 2026-12-27 12:15, 0.15.65.132

- Veranderd: fetchLoot alleen met een plan, Brain.current geeft null zonder plan (NPE in .131 bij inloggen onder water), automatisch Terughalen na inloggen met lege tas binnen 96 blokken van de doodsplek. Niet getest: .132.

## 2026-12-27 12:00, 0.15.65.131

- Veranderd: chat "haal je spullen op" (getLastDeathLocation), Terughalen raapt op 9 plekken op, lucht-grens bij taak met "spullen" = 100, noodstop bij lucht < 60 wordt DigOut/zwemmen, needAir duiker 1/2 of 14 hp. Gezien op .130: Respawn zelf geklikt (werkt), daarna 85 keer omhoog gezwommen met 245/300 lucht, spullen niet bereikt. Niet getest: .131.

## 2026-12-27 11:45, 0.15.65.130

- Veranderd: Brain.respawn (DeathScreen: na 3 s de Respawn-knop klikken via Hands.clickScreen; daarna Plan.Terughalen = reizen naar de doodsplek en oprapen). Gezien op .129: verdronken bij stone hakken onder water (lucht op, 9 hp, geen eten; noodstops van buitenaf onderbraken het omhoog hakken). Open: onder water niet hakken zonder weg naar lucht, eerder bovenkomen, niet werken onder 14 hp zonder eten, schade bij repareren in de xp farm. Niet getest: .130.

## 2026-12-27 10:45, 0.15.65.129

- Veranderd: Gather.inventory slaat niet-lege shulkers over; huge() ook cobbled_deepslate >2048 en cobblestone >4096. Gezien op .128: chest klaar (3752), ~2300/uur, geen vastlopers; 44/97 soorten. Open: volle tas met bulkspullen gaat los in een gewone kist. Niet getest: .129.

## 2026-12-27 10:05, 0.15.65.128

- Veranderd: Skills.Defend faalt onder 10 hp; Brain zet geen nieuwe Defend onder 10 hp; Flee ook zonder openUp onder 8 hp (taak- en guardpad). Gezien op .126: repareren in de xp farm, 16 naar 2,7 hp in 100 s tussen 4 guardians, niet gegeten. Nog in het spel testen: een reparatie bij lage levens. Niet getest: .128.

## 2026-12-27 09:50, 0.15.65.127

- Veranderd: Workbench.Craft "some" = al iets gemaakt, dan b<=0 is klaar in plaats van mislukt. Gezien op .126: chest ~2800/uur (was ~1500), geen 25 s-stilstand meer; chest uitgesteld bij 1846/3752 door "niet genoeg ingrediënten". Niet getest: .127.

## 2026-12-27 09:40, 0.15.65.126

- Veranderd: Gather.doneItem, clearInv legt ook klaar afgeleverde lijstitems weg; Workbench.Craft stopt na 3x "0 erbij". Gezien op .124 (stone farm b vanaf de base, eerste uur): 2 soorten klaar, chest ~1500/uur, 21x 25 s stil bij oak planks (tas vol), houtvluchten van ~97 logs naar een kist 750 blokken weg. Open: shulkers vullen bij verre kisten. Niet getest: .126.

## 2026-12-27 08:30, 0.15.65.125

- Veranderd: Quarry fase 1, regel "onder de grond buiten de chunk" niet binnen 2 blokken van de eigen schacht. Gezien op .124: halfvolle shulkers aanvullen werkt (285 van 1160 naar 1728, 333 naar 1073); daarna 214 keer schacht op/neer (schacht x -1678 in de buurchunk). Open: teller telde 586 niet mee; MEEKIJKEN ziet een op-en-neer-lus niet. Niet getest: .125.

## 2026-12-27 06:30, 0.15.65.124

- Veranderd: Gather start telt bij noRecount de inhoud van shulkers in de tas niet als binnen, en een halfvolle lijstshulker komt niet in mineAtStart. Gezien op .123: "Al klaar: 424", 72 rondes niets weggelegd, terug naar .122. Niet getest: .124.

## 2026-12-27 05:40, 0.15.65.123

- Veranderd: Gather.partial + usable (bij noRecount ook een shulker met alleen lijstitems en 4+ vrije vakken), Quarry haalt vóór het wegleggen een halfvolle deepslate-shulker uit de doelkist. Gezien op .122: 3 uur zelfstandig, 6859 deepslate (~2300/uur), shulkers 336-338 elk 393-580. Open: shulkers mee de mijn in en daar vullen (grotere ladingen). Niet getest: .123.

## 2026-12-27 02:20, 0.15.65.122

- Veranderd: Gather.base = memory.home(dim) als die er is; laterFirst zet huge() (blue ice >32, packed ice >288) achteraan. Gezien op .120: stone farm b 3 uur op blue ice (48k ice), 5 soorten erbij, 56 open; opnieuw gestart ver weg telde 0 kisten. Niet getest: .122.

## 2026-12-27 01:10, 0.15.65.121

- Veranderd: AiSpeler leeg-na-volle-kennis 10 ticks i.p.v. 40. Gezien op .120: "ruim de testkisten op" zonder hulp in 508 s, shulkers 320/321 in "test spullen", 12 van 29 kisten afgebroken (allemaal leeg), 15 lege kisten geweigerd door spookregels (shulker#...), 2 met echte spullen. Open: item na "lag er niet" meteen overslaan (1,5 min herhaald). Niet getest: .121.

## 2026-12-27 00:55, 0.15.65.120

- Veranderd: tidyTests slaat labels die met "test spullen" beginnen over. Niet getest: .120.

## 2026-12-27 00:45, 0.15.65.119

- Veranderd: Plan.TestOpruimen + Brain.tidyTests (Gather met onlyFrom/stockOnly/noRecount naar "test spullen", per testkist live leeghalen en alleen leeg afbreken + forgetAt, restjes daarna ook in shulkers). Gather.fetch/available gebruiken bij onlyFrom alleen die kisten voor lijstitems. clearInv houdt seeds, bone meal en hoes. Niet getest: .119 (eerst kijken of hij geen gevulde shulker of spullen van timon pakt).

## 2026-12-27 00:25, 0.15.65.118

- Veranderd: WheatPlot 12 s geen verandering = nieuw veldje (de algemene stilstandcheck van 25 s kwam eerst), lava/vuur binnen 6 = geen veldje. Gezien op .116: 4/18 target zonder hulp, ~45 wheat per 10 min, stopte na 1-3 oogsten. Niet getest: .118.

## 2026-12-27 00:10, 0.15.65.117

- Veranderd: Gather begin (geen junk = geen wegleggen vooraf), Plan.Leg zet activeTarget op de genoemde kist en faalt als er niets af ging. Gezien op .110: 8 min kringetje bij de deepslate-kisten met 1 vrij vak; "leg alle cobbled_deepslate in kist deepslate" 72x geweigerd en toch "Klaar". Niet getest: .117.

## 2026-12-26 23:58, 0.15.65.116

- Veranderd: signLabel wordt niet meer aangeroepen (timon: "daarvoor hebben we de tags"). Wens timon: in de nieuwe storage alleen shulkers in de kisten, nooit losse items, en elke shulker na gebruik terug op zijn plek. Nog te bouwen. Niet getest: .116.

## 2026-12-26 23:50, 0.15.65.115

- Veranderd: AiSpeler.signLabel (wandbord aan de kist of bord erbovenop, alleen als het label nog "opslag" is), shulkerArea 33x33. Niet getest: .115.

## 2026-12-26 23:35, 0.15.65.114

- Veranderd: Skills.shulkerArea (plek "shulkerplek", 13x13x3, dichtst bij het midden) gaat voor in freeSpot; PlaceAt gaat met Go naar een plek > 8 blokken. Wens van timon: shulkers in zijn nieuwe storage op één plek neerzetten, niet in kisten, allemaal open naar boven. Niet getest: .114 (in het spel nakijken dat ze naar boven opengaan).

## 2026-12-26 23:20, 0.15.65.113

- Veranderd: DigOut einde-check (binnen 3 blokken van het einde of open lucht, anders opnieuw zoeken), centreren voor een verticaal stuk (afwijking > 0,15). Gezien op .110: na "ga naar base1" 3 min vast op y -5 in de eigen schacht, "buiten" na 1 s. Niet getest: .113.

## 2026-12-26 23:05, 0.15.65.112

- Veranderd: WheatPlot.side (staplek 2 naast het midden, vaste vloer), handtekening van het veldje, 30 s gelijk of 18 overgeslagen = nieuw veldje. Gezien op .110: 4 wheat geoogst, daarna een vak weer dirt (vertrapt) en 2 min stil. Niet getest: .112.

## 2026-12-26 22:55, 0.15.65.111

- Veranderd: Gather farOff/UNREACHABLE niet bij "ging dicht"/"vol", nieuw bestand onbereikbaar2.txt (oude bans weg), bulk fits free-10, Brain.sortAway fallback (grootste lijstitem met 4+ vakken terug). Gezien op .109: 832 oak logs in één keer, daarna 5 goede kisten verbannen (ook de smelteruitvoer), pauze. Op .110 oogst wheat zonder hulp. Niet getest: .111.

## 2026-12-26 22:40, 0.15.65.110

- Veranderd: WheatPlot.last (exact veldje), midden erop staan, Click-fout = vak overslaan. Gezien op .109: 8 gezaaid, 19 bone meal, daarna slapen en "niet raken", nieuwe poging 1 blok verschoven. Niet getest: .110.

## 2026-12-26 22:20, 0.15.65.109

- Veranderd: WheatPlot.Click (eigen rechtsklik zonder safeHand), findPlot r<=40 zonder block entities/usable binnen 6, statische eigen-veldjes, naast het veld staan. Gezien op .108: geploegd, maar 0 gezaaid (UseBlock wisselde naar een veilig vak). Open: "voeg kisten samen" (losse items in shulkers, lege kisten breken), shulker op nummer verplaatsen, kistgeheugen na pakken. Niet getest: .109.

## 2026-12-26 22:00, 0.15.65.108

- Veranderd: nieuw WheatPlot (3x3 gras/dirt, hoe, seeds, bone meal, oogsten met Mine); Gather start het als wheat ontbreekt. Gezien op .107: slime farm 2 45/46, vines zelf met nieuwe shears; villages uit de seed: 13 kandidaten, geen enkel village (formule of server-instelling klopt niet). Niet getest: .108.

## 2026-12-26 21:35, 0.15.65.107

- Veranderd: Resources shears-check ook voor vine/short_grass/tall_grass; Wide.usableShears vraagt > 8 duurzaamheid. Gezien op .105: vines met de diamond axe, 0/4, shears 232/238. Niet getest: .107.

## 2026-12-26 21:20, 0.15.65.106

- Veranderd: Biomes.village (random spread 34/8/salt 10387312, biome plains/meadow/desert/savanna/snowy_plains/taiga) voor hay_block. Gezien op .105: bord werkt (1,5 s), 18 melons zelf uit een jungle, hay zocht savannas zonder village. Open: alle wereld-items in één tocht (vines in dezelfde jungle). Niet getest: .106 (niet elke kandidaat is echt een village).

## 2026-12-26 21:00, 0.15.65.105

- Veranderd: Brain typt Skills.Sign.pending in een AbstractSignEditScreen (taken tikken niet bij een vreemd scherm). Gezien op .103: bord geplaatst, scherm open, na een minuut dicht, leeg bord bij slime farm 2; emeralds verkopen werkt (1 per 4 ingots). Niet getest: .104/.105.

## 2026-12-26 20:45, 0.15.65.104

- Veranderd: Biomes.WHERE melon/vine/hay_block; emerald-pad via Resources.supply("iron_ingot"). Gezien op .102 (één opdracht, zonder hulp): 0 van 4; emeralds faalden (alleen losse ingots), wereldzoeken bleef in dezelfde strook zonder jungle. Open: bord nog nooit gezet, hele iron-shulkers terugleggen, parser. Niet getest: .104.

## 2026-12-26 20:25, 0.15.65.103

- Veranderd: Owned.plain weigert shulkers met CONTAINER-inhoud. Gezien op .99: paarse shulker 117 (1719 iron_block uit de nether-opslag) werd wit geverfd en in "slime farm 2" gelegd. Open: hele iron-block-shulkers terugleggen na gebruik; parser "en N item in shulkers" en "vers" in een kistnaam. Niet getest: .103.

## 2026-12-26 20:10, 0.15.65.102

- Veranderd: Gather passes < 3 (was 1 laatste ronde); bows-pad verdient emeralds met Stations.Sell iron_ingot. Gezien: slime farm 2 42/46 zelf. Open: volle tas bij wisselen van lijst, eigen spoor terug bij "geen route", "ga naar" over dimensies, losse items in de doelkist tellen, een geëindigde onvolledige lijst zelf hervatten. Niet getest: .102.

## 2026-12-26 19:50, 0.15.65.101

- Veranderd: Resources.blockFor kent melon, vine, hay_block; silkNeeded melon; shears voor vine. Gezien op .99: slime farm 2 40/46, melon/target(wheat)/vine meteen overgeslagen. Niet getest: .101 (of Wide ze vindt; villages kunnen onder de bouwregel vallen).

## 2026-12-26 19:20, 0.15.65.100

- Veranderd: Gather bordcontrole zoekt de kist op label in Memory; Resources.Nether.back negeert cameAt zonder nether_portal binnen 3 blokken. Gezien op .99: eerste echte MEEKIJKEN-ingreep hielp (vast in de nether, open_ruimte); bord nog nooit gezet; terug naar de inlogplek i.p.v. het portaal. Open: eigen spoor terugvliegen bij "geen vrije weg", "ga naar base1" vanuit de nether, losse items in de doelkist niet geteld (white_shulker_box opnieuw gemaakt), oude "ga naar" hervat. Niet getest: .100.

## 2026-12-26 18:45, 0.15.65.99

- Veranderd: bordcontrole in Gather staat los van het told-blok en logt "heeft al een bord". Gezien op .97/.98: geen bordstap in het log. Slime farm 2: 18 van 46 soorten in 7 min. Niet getest: .99.

## 2026-12-26 18:30, 0.15.65.98

- Veranderd: Skills.Chest take met 0 gepakt en 0 vrij geeft OPSLAG_NODIG. Gezien op .97: 4 goede kisten 3 dagen overgeslagen, 6 soorten overgeslagen. Open: "niets weg te leggen" met 322 ice/512 oak_log/290 stone bij wisselen van lijst. Niet getest: .98.

## 2026-12-26 18:10, 0.15.65.97

- Veranderd: Skills.Sign (PlaceAt + charTyped in AbstractSignEditScreen); Gather zet een bord bij een nieuwe doelkist en eenmaal per opdracht bij een doelkist zonder bord. Niet getest: .97 (bordscherm, of PlaceAt de kist opent).

## 2026-12-26 17:55, 0.15.65.96

- Veranderd: Gather geeft OPSLAG_NODIG als de tas na het wegleggen bij de start nog vol is. Gezien op .94: lijst ver weg met 0 vrij sloeg items over. Niet getest: .95/.96.

## 2026-12-26 17:45, 0.15.65.95

- Veranderd: Brain.storage compact maken (COMPACT-paren, alleen als het doel op de lijst staat) voor de tocht naar huis; lege shulkers mee terug. Niet getest: .95.

## 2026-12-26 17:30, 0.15.65.94

- Veranderd: Brain.storage gaat bij herhaald "vol" en > 150 blokken van huis naar huis en terug (max 3 keer kort na elkaar). Gezien op .92: lijst stopte bij ice hakken ver weg met volle tas. Niet getest: .93/.94.

## 2026-12-26 17:15, 0.15.65.93

- Veranderd: Brain.coachTick heeft een algemene waakhond (180 s zonder verandering heft de skip op, log "MEEKIJKEN 3 min niets veranderd"). Niet getest: .93; in het spel nagaan dat MEEKIJKEN echt ingrijpt.

## 2026-12-26 16:30, 0.15.65.92

- Veranderd: Stations.Smelt faalt na 180 s zonder voortgang; Brain.coachTick slaat een stilstaande oven (Smelt.stalled, 120 s) niet meer over. Gezien: twee keer vast op een gewone furnace, Coach keek niet mee (stationary-skip). Niet getest: .92.

## 2026-12-26 16:15, 0.15.65.91

- Veranderd: PENDING-restje <= 32 is geen stilstand. Getest op .90: 25 van 94 soorten in 10 min, geen vastloper; valse stilstand door 25 restjes. Open: marge-restje in de smelter terwijl hij wegvliegt (dupers). Niet getest: .91.

## 2026-12-26 15:45, 0.15.65.90

- Veranderd: MachineSmelt markSlow alleen bij 0 uitvoer. Gezien op .88: 36/41 smooth stone → losse furnace, daar vast op 8/69. Niet getest: .90.

## 2026-12-26 15:20, 0.15.65.89

- Veranderd: Verplaats roept memory.target niet meer aan. Getest op .88: blijft bij de smelter als de uitvoerkist niet te bereiken is (werkte meteen). Open: geen mob/End-plan voor ontbrekende ingrediënten, shulkers craften met volle tas, lege shulkers in een kist i.p.v. de tas, grotere smelterporties. Niet getest: .89.

## 2026-12-26 15:00, 0.15.65.88

- Veranderd: MachineSmelt faalt niet op "niet zien of bereiken" zolang PENDING invoer heeft (< 10 min). Gezien op .87: smelter goed (307 in 1,5 min), daarna onbereikbare uitvoerkist, bot vloog 300 blokken weg, smelter gaf ongesmolten stone. Niet getest: .88. Open: kisten met een wither ernaast overslaan, ongesmolten uitvoer melden.

## 2026-12-26 14:40, 0.15.65.87

- Veranderd: MachineSmelt markeert de smelter niet als stil bij >= 90% uitvoer; slow() logt de reden. Gezien: 109/110 smooth stone zette de grote smelter 2 uur uit (smelter-stil.txt, ook na herstart). Niet getest: .87. Open: grotere porties en ander werk tijdens het smelten.

## 2026-12-26 14:15, 0.15.65.86

- Veranderd: Quarry slaat eigen shulkers met "materialen" in de reden over (de client ziet de inhoud van een geplaatste shulker niet). Getest: stone farm b liep tot de lege shulkers op waren (1 vol). Open: trage smelter (1847 s stil van 2270 s), los opslaan als shulkers op zijn. Niet getest: .85/.86 oprapen.

## 2026-12-26 13:40, 0.15.65.85

- Veranderd: Quarry raapt eigen shulkers op na het wegleggen (vrije plekken >= 4); OwnShulkers.remove pas na oprapen of als het blok weg is. Getest op .83: opslagronde 1218 in shulker 286; oprapen faalde op volle tas en de lijst werd leeg. Niet getest: .84 dichtmaken, .85.

## 2026-12-26 13:20, 0.15.65.84

- Veranderd: Quarry plugt open waterbronnen (PlaceAt cobbled deepslate, max 40 per chunk), hover-pad alleen in eigen chunk. Getest op .82/.83: vijverregel werkt; derde chunk liep onder op y -6; lus "eerst naar boven" boven de oude schacht. Eindstand 12:00: 11868. Niet getest: .84.

## 2026-12-26 13:00, 0.15.65.83

- Veranderd: Quarry slaat een chunk zonder droge schachtplek over. Getest op .81: valse "ondergelopen" door staand water (in .82 aangepast), vijver boven chunk -114,-197. Niet getest: .82/.83.

## 2026-12-26 12:50, 0.15.65.82

- Veranderd: Quarry muur rond elke vloeistof, wet telt alleen stromend, schacht alleen in eigen chunk, DigOut uit een oude chunk. Getest op .79/.81: tweede chunk liep op y -29 onder; daarna 898x "schacht staat bij" met de oude schacht. Niet getest: .82.

## 2026-12-26 12:35, 0.15.65.81

- Veranderd: Skills.OwnShulkers (PlaceAt voegt toe, pickUpShulker haalt weg), Quarry ruimt alleen die op. .80 zou shulkers van timon hebben opgepakt (niet geïnstalleerd). Niet getest: .81.

## 2026-12-26 12:20, 0.15.65.80

- Veranderd: Quarry fase 5 pakt neergezette lege shulkers binnen 32 blokken van de base op. Getest op .79: schone opslagronde in 31 s, 1160 in shulker 285, dubbele kist gelukt, totaal 10851. Niet getest: .80.

## 2026-12-26 12:05, 0.15.65.79

- Veranderd: putGuard staat een neergezette shulker toe, Chest.FULL/seenFull in Gather. Getest op .78: opslaan alleen in deepslate-kisten; 2974 teruggebracht met de nieuwe haal-opdracht (9691 in de kisten); eigen pakshulker geweigerd. Niet getest: .79.

## 2026-12-26 11:45, 0.15.65.78

- Veranderd: Gather.noRecount slaat ook eerdere pakketten en doelkist-inhoud over; Quarry.active(); Plan.Verplaats + quickMove (test erbij). Getest op .77: derde keer deepslate in gewone kisten door shulker 284 van een eerdere ronde. Niet getest: .78.

## 2026-12-26 11:10, 0.15.65.77

- Veranderd: emptyOne "Eerst ruimte" zonder KEEP-items, putGuard laat cobbled deepslate tijdens Quarry alleen in de doelkist. Getest op .76: terug de mijn in na repareren werkt; .75 legde deepslate in gewone kisten. Niet getest: .77.

## 2026-12-26 10:45, 0.15.65.76

- Veranderd: Descend zakt binnen 4 blokken van de schacht, hover-pad alleen bij een kolom tot onder TOP. Getest op .75: bleef op y 101 naast de schacht hangen. Niet getest: .76.

## 2026-12-26 10:20, 0.15.65.75

- Veranderd: emptyOne met ruimte en opruimen, Descend zakt eerst tot het maaiveld. Getest op .73/.74: eerste oude shulker leeggemaakt en gevuld met 1112 (VERPLAATST pas daarna); nieuwe chunk ten oosten; totaal 6381. Niet getest: .75.

## 2026-12-26 09:55, 0.15.65.74

- Veranderd: Quarry randmuur tegen water, chunk "ondergelopen" overslaan (Walk.wetStuck), Skills.stayDownUntil tegen "Naar boven" in Go. Getest op .73: omlaag tot y -27 werkte; daarna liep de ruimte onder water. Niet getest: .74.

## 2026-12-26 09:30, 0.15.65.73

- Veranderd: Descend zakt onder TOP altijd door, Quarry fase 1 in de ruimte, Brain farmRetries na 20 naar huis. Getest op .71/.72: vast op y -13 in de 26 diepe ruimte. Niet getest: .73.

## 2026-12-26 09:10, 0.15.65.72

- Veranderd: Quarry inRoom, Coach-acties beperkt bij Quarry, cod/salmon boven 128 weg. Getest op .71: 5269 totaal, ~1600/h door onnodig uit de mijn klimmen en vastzitten bij lava/water dichtmaken. Niet getest: .72.

## 2026-12-26 08:45, 0.15.65.71

- Veranderd: emptyOne zonder packetItem-uitsluiting, deadChests. Getest op .69: pakken klikte 0 keer bij shulkers die er wel lagen (vermoedelijk eigen pakketten). Niet getest: .71.

## 2026-12-26 08:35, 0.15.65.70

- Veranderd: Gather.noRecount voor Quarry, ruimte maken voor de mijn, travel-doel op hoogte bij ongeladen chunk. Getest op .68: dubbele kist gelukt aan de westkant (oostkant groeide niet samen); 3938 totaal. Niet getest: .69/.70.

## 2026-12-26 08:20, 0.15.65.69

- Veranderd: Brain.emptyOne (per kist, echte inhoud), Chest.lastPut. Getest op .67: 8 kandidaten, maar het pakken per item vond niets en verplaatst.txt kreeg te vroeg regels. Niet getest: .69.

## 2026-12-26 08:05, 0.15.65.68

- Veranderd: makeDouble zonder verplichte loopstap, Quarry-opruimen bij <10 vrij. Getest op .65/.67: terug na repareren volledig zelf (6 min), opslaan onderweg. Niet getest: .68.

## 2026-12-26 07:55, 0.15.65.67

- Veranderd: emptyShulkers ook in eigen testkisten (Brain.botTest), iron blocks uitgesloten. Niet getest in het spel.

## 2026-12-26 07:45, 0.15.65.66

- Veranderd: emptyShulkers kijkt naar de inhoud, alleen kisten zonder label. Getest op .65: volledige ronde zonder hulp (1157 weggelegd, kist zelf dubbel gemaakt, terug door de eigen ruimte), 0 kandidaten om leeg te maken. Niet getest: .66.

## 2026-12-26 07:35, 0.15.65.65

- Veranderd: Descend zakt onder de schachtmond door tot de vloer. Getest op .63: terugkomen faalde zodra de schacht in de eigen ruimte uitkwam. Niet getest: .65.

## 2026-12-26 07:25, 0.15.65.64

- Veranderd: Quarry totaal bewaard, goede schachten (g) blijven, schacht zonder voortgang opgegeven, geen terugvlucht na repareren. Getest op .62: terug door de schacht na repareren werkte; mobs bij het gat lieten hem de goede schacht opgeven; nieuwe schacht liep in een grot. Niet getest: .64.

## 2026-12-26 07:10, 0.15.65.63

- Veranderd: ongeopende labelkist telt mee, Quarry meteen los, LEEGMAKEN-log. Getest op .61: eerste opslagronde 1032 los in de kist; 3 kisten neergezet; shulkers leegmaken startte niet. Niet getest: .63.

## 2026-12-26 06:55, 0.15.65.62

- Veranderd: Quarry terug door de schacht na een onderbreking. Getest op .60: minen werkt (ongeveer 4100 per uur tijdens het hakken), schacht in via de valbeveiliging zonder schade, zelf gerepareerd; terug na repareren zocht hij een grotroute. Niet getest: .62.

## 2026-12-26 06:45, 0.15.65.61

- Veranderd: Quarry slaat opgegeven schachten ook over als hij erboven hangt. Getest op .60: geen eigen plan meer na een fout (goed); bleef de natte schacht proberen. Niet getest: .61.

## 2026-12-26 06:35, 0.15.65.60

- Veranderd: putGuard beschermt doelkisten van andere opdrachten, blijf-af-kisten en niet-aanraken-plekken; geen taalmodelplan bij Quarry/FarmLoop; Quarry geeft een natte schacht op. Getest op .59: landen naast de schacht faalde (water). Niet getest: .60.

## 2026-12-26 06:20, 0.15.65.59

- Veranderd: Quarry Descend landt naast het gat en loopt erin. Getest op .58: centreren vliegend schoot heen en weer. Niet getest: .59.

## 2026-12-26 06:10, 0.15.65.58

- Veranderd: Quarry Descend centreert precies. Getest op .57: schacht teruggevonden, inventaris eerst leeg; hing op de rand. Niet getest: .58.

## 2026-12-26 05:50, 0.15.65.57

- Veranderd: Quarry terugweg door de eigen schacht (op .56 viel hij erin en bleef hangen met "Hier land ik niet"). Niet getest in het spel.

## 2026-12-26 05:15, 0.15.65.56

- Veranderd: Quarry opslaan, terugweg, puin, laagvolgorde. Getest in het spel op .55: chunk kiezen en schacht werken; opslaan en terugweg niet (nu gefixt). Niet getest: .56.

## 2026-12-26 05:00, 0.15.65.55

- Veranderd: chunk-keuze Quarry. Getest in het spel op .54: elke chunk afgekeurd (nu gefixt). Niet getest: .55.

## 2026-12-26 04:45, 0.15.65.54

- Veranderd: vierkant van chunks, onbereikbaar-fix. Getest in het spel op .50 (test22, los): 64/64 in 24 min. Niet getest: Quarry.

## 2026-12-26 04:30, 0.15.65.53

- Veranderd: Quarry (deepslate per chunk), shulkers leegmaken. Niet getest in het spel; let op log MIJN en VERPLAATST.

## 2026-12-26 04:15, 0.15.65.52

- Veranderd: farm-opdracht, base wisselen met één zin. Getest: parser (Tests). In het spel nog testen.

## 2026-12-26 Van base wisselen met één zin (nog geen versie)

- "@ai dit is mijn nieuwe base" (ook "... genaamd eiland", "mijn nieuwe base is op x y z", "mijn base is weer base1", "waar is mijn base"). Werkt zonder taalmodel en ook tijdens een klus; de keuze staat per dimensie in het geheugen van die server.
- Alles wat de base opzoekt gebruikt nu `Memory.home`. Zonder keuze blijft het zoals het was: base1, base, basis, thuis.
- Bij een gekozen base telt alleen een kistenrij binnen 128 blokken en eigen opslag binnen 200 blokken daarvan. Anders komt er een nieuwe bij die base; de oude blijft bekend.
- Van meerdere handelsplekken kiest hij de dichtste bij de gekozen base.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-26 04:00, 0.15.65.51

- Veranderd: bookshelves kopen. Niet getest in het spel.

## 2026-12-26 03:50, 0.15.65.50

- Veranderd: steen weggooien bij een volle inventaris, onbereikbare kist onthouden.
- Getest in het spel op .49 (test21, los): 60/64 in 31 min; jukeboxes overgeslagen door een volle inventaris; daarna vast onder de grond. Niet getest: .50.

## 2026-12-26 02:30, 0.15.65.49

- Veranderd: grondstoffen van de lijst blijven bij hem bij opruimen.
- Getest in het spel op .48 (test20, afgebroken voor timon): opruimen bij begin werkt, maar legde ook 24 cobwebs weg (nu gefixt). Cobwebs in grotten kosten veel pickaxe. Niet getest: .49.

## 2026-12-26 01:10, 0.15.65.48

- Veranderd: zie CHANGELOG (ruimte bij begin, vol in gang, gang-fout per item, naar huis bij stoppen, label kist ernaast, brand zonder lava).
- Getest in het spel op .47 (test19): 0/7, volle inventaris liet de cobwebs vastlopen en de gang-fout stopte de lijst. Niet getest: .48.

## 2026-12-25 In brand zonder lava (nog geen versie)

- Vliegend in brand startte in de overworld steeds de ontsnapping uit lava, ook als er geen lava was (geraakt door een brandende zombie). Nu alleen met echte lava onder of naast hem; in de nether blijft het zoals het was.
- Zonder lava of vuur dichtbij gaat hij gewoon door tot het vuur uit is, zonder noodstop, en mag hij nu ook brandend voor mobs vluchten.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-26 00:45, 0.15.65.47

- Veranderd: string uit cobwebs behalve voor bows, onbereikbare kisten blijven onthouden.
- Getest in het spel op .46 (test18, los): 59/62 items in één opdracht, 22 min; los in een zelf neergezette kist werkt; leather 1 netherreis. Open: looms (string), vlammen-lus zonder lava. Niet getest: .47.

## 2026-12-26 00:30, 0.15.65.46

- Veranderd: los-lijst zet zelf de doelkist neer. Getest in het spel op .45: "los" herkend, maar stopte zonder kist. In het spel nog testen.

## 2026-12-26 00:20, 0.15.65.45

- Veranderd: lijst "los" in de doelkist. Getest: alleen de parser (Tests). In het spel nog testen.

## 2026-12-26 00:05, 0.15.65.44

- Veranderd: terug naar de base bij stoppen.
- Getest in het spel op .43 (test17): 0/7, de shulker shells bij base1 waren weg (oorzaak onbekend, niet door de bot volgens het logboek). Schapen zoeken veel beter (18 wool in 4 min). Niet getest: .44.

## 2026-12-25 23:55, 0.15.65.43

- Veranderd: zie CHANGELOG (schapen zoeken, netherreis voor de hele lijst, onbereikbare kist).
- Getest in het spel op .42 (test16): 83/84 items in één opdracht, 37 min; schapen scheren werkt. Open: vals "inventaris vol" bij het laatste bed, sugar cane traag. Niet getest: alles van .43.

## 2026-12-25 23:15, 0.15.65.42

- Veranderd: zie CHANGELOG (schapen scheren, werkbank in de lucht, portaal na weglokken, leather).
- Getest in het spel op .41 (test15): 2/7. Hout in één tocht en leather uit de nether werkten. Een creeper bij het portaal stopte de rest. Niet getest: alles van .42, vooral schapen scheren (log SCHAAP).

## 2026-12-25 22:35, 0.15.65.41

- Veranderd: zie CHANGELOG (leather, wool, lege farm, smelter-marge, hout in één keer).
- Getest in het spel op .40 (test14): 7/7 in één opdracht, 15,5 min. Vliegen in plaats van lopen en omhoog door bladeren werkten. Niet getest: alles van .41.

## 2026-12-25 22:10, 0.15.65.40

- Veranderd: zie CHANGELOG (bamboo, porties, sword, vliegen, gat, vluchten).
- Getest in het spel op .39 (test13): 6/7 soorten in één opdracht, 51 min, zelf gerepareerd, geen vergeten shulker. Paintings 1/8 (dyes voor wool tekort). Niet in het spel getest: alles van .40, let op LOPEN "bladerdak boven mij", UITGANG "keer geen vrije weg", VEILIG "klaar met vluchten".

## 2026-12-25 Niet meer ver lopen, sneller uit een gat, echt weg van mobs (nog geen versie)

- Lopen: bij een pad van meer dan 40 stappen gaat hij vliegen zodra er open lucht is. Onder een natuurlijk bladerdak gaat hij recht omhoog erdoorheen, of naar de dichtstbijzijnde open plek (eerst zocht hij die in de richting van het doel). Lukt het plannen in de open lucht niet, dan eerst hoger en vandaar opnieuw.
- Drie keer "geen vrije weg" op dezelfde plek (ook over meerdere vluchten): meteen uit het gat, helemaal naar boven.
- Vluchten: tot 19 levens (was 16), en met mobs dichtbij hooguit drie keer verder weg. Lukt dat niet, dan 25 s niet opnieuw vluchten maar vechten.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-25 21:20, 0.15.65.39

- Veranderd: outChest-plek alleen vergeten als hij zichtbaar is, noBambooSticks, farm-melding.
- Getest in het spel op .38 (test12): 7/7 soorten in één opdracht, 38 min (22 min echt werk). "zet shulker N in kist X" werkt, ook uit een andere kist. Open: lang lopen/zwemmen naar huis onder bladeren, verre jungle logs voor ladders, leather in kleine porties.

## 2026-12-25 20:40, 0.15.65.38

- Veranderd: Gather.CHEAP niet uit verre kisten. Nog testen: item frames.

## 2026-12-25 20:30, 0.15.65.37

- Veranderd: homeAtEnd, verre kist overslaan, shulker-verplaatsen op naam en uit een kist, bow-telling.
- Getest in het spel op .36: dispensers 4/4 via bows ruilen (193 s); repareren in de xp farm werkt; test11 6/7 in 582 s in één opdracht. Mis: item frames (verre kist achter een blokkade). Nog testen: shulker 269 naar test11.

## 2026-12-25 20:05, 0.15.65.36

- Veranderd: bow-ruil haalt emeralds, strikt terugleggen van shulkers, silk touch niet op stone voor cobblestone.
- Getest in het spel op .34/.35 (test10): 6/7 soorten, gray concrete 16/16 op .35. Mis: dispensers (geen ruilpoging). Open: leather in delen uit de nether, terracotta in een oven (235 s), twee kisten test10, "vers" pakt books, xp farm zonder mobs.

## 2026-12-25 19:10, 0.15.65.35

- Veranderd: Strip side-stappen, Gather vangt fouten per stap, RepairAll ruimt de offhand op. Getest in het spel op .34: bucket halen en nat maken werkt (11/16), daarna NPE. Nog testen: concrete tot het eind.

## 2026-12-25 18:55, 0.15.65.34

- Veranderd: noBow, Strip verplaatst en haalt een bucket, Gather gooit puin weg bij een volle inventaris.
- Getest in het spel op .33 (zonder ingrijpen): 5/7 soorten in 48,5 min, 21,5 min stil. Mis: gray concrete (bucket, plek), dispensers (volle inventaris). Nog open: wachten op 1 ingot bij de smelter, lang uit de mineshaft klimmen, vlucht-vecht-lus bij 15-17 hp.

## 2026-12-25 17:55, 0.15.65.33

- Veranderd: storeLabel, nearest zonder hoppers/lava, leg-met-coördinaten, breek zonder ja. Getest in het spel op .30/.32: 8 testkisten in een rij, 7 cobwebs weg. Open: t1 kwam in test1 terecht, test7/t9/t12/ai test/tweede test4 niet meegenomen, shulker 196 kwijt.

## 2026-12-25 17:40, 0.15.65.32

- Veranderd: base opruimen begint met naar base1 vliegen. Nog testen in het spel.

## 2026-12-25 17:35, 0.15.65.31

- Veranderd: Pak met plek checkt doelkist/niet aanraken. Getest in het spel op .30: Mending en repareren van alle tools in een opdracht (17:15-17:28), wachten bij de smelter tot het eind. Gezien: 64 iron ingots uit "materials" via coördinaten van het taalmodel (teruggelegd).

## 2026-12-25 17:15, 0.15.65.30

- Veranderd: Wait.active() zet Meekijken stil. Getest in het spel op .29: repareren van sword en beide pickaxes in de xp farm werkt. Nog testen: smelter-wachten tot het eind.

## 2026-12-25 16:55, 0.15.65.29

- Veranderd: Repair.dry na twee lege farmrondes; Kit.spare 50 voor betoverde tools. Getest in het spel op .28: 3x Mending gekocht en op Fortune pickaxe, silk touch pickaxe en sword gezet. xp farm gaf geen mobs (oorzaak onbekend).

## 2026-12-25 16:45, 0.15.65.28

- Veranderd: MendTools koopt eerst, smelt ore eerst; ToHotbar sluit een open menu; bestTool spaart versleten tools en silk touch op ores. Getest in het spel op .27: kisten (60 emeralds) en verkopen werken; kopen faalde op het open villagermenu. Nog testen: kopen, anvil, repareren.

## 2026-12-25 16:30, 0.15.65.27

- Veranderd: MendTools verkoopt en koopt eerst, repareert tussendoor en mined pas daarna. Getest in het spel op .25: iron blocks uit een shulker gepakt en tot ingots gecraft. Nog testen: dit.

## 2026-12-25 16:20, 0.15.65.26

- Veranderd: MendTools pakt uit meerdere kisten. Getest in het spel op .24: eten in de gang, uit de mijn, emeralds en iron uit de eerste kist en zelfverdediging werken. Nog testen: meerdere kisten, iron blocks.

## 2026-12-25 16:15, 0.15.65.25

- Veranderd: MendTools gebruikt iron blocks uit de kisten. Nog testen in het spel.

## 2026-12-25 16:10, 0.15.65.24

- Veranderd: Eat ontwijkt klikbare blokken en pauzeert na mislukken. Gezien op .23: 40 keer "Eten lukte niet" tegen redstone ore. Nog testen: eten in een smalle gang, UITGANG op .23/.24.

## 2026-12-25 16:00, 0.15.65.23

- Veranderd: DigOut voortgangswacht en te lange eigen weg overslaan. Getest in het spel op .22: emeralds-kist gevonden; vast in eigen mijn (springen tegen redstone ore). Nog testen: dit.

## 2026-12-25 15:55, 0.15.65.22

- Veranderd: takeOk laat ruilspullen door tijdens MendTools; ruimte maken houdt iron en emeralds bij zich. Getest in het spel op .21: naar de base voor de kisten werkt. Nog testen: emeralds en iron uit de kisten.

## 2026-12-25 15:45, 0.15.65.21

- Veranderd: MendTools telt onbekende kisten pas bij de base. Getest in het spel op .20: uit de mijngang komen werkt. Nog testen: kisten bekijken.

## 2026-12-25 15:40, 0.15.65.20

- Veranderd: DigOut valt terug op een trap na twee mislukte vrije stappen; MendTools bekijkt onbekende kisten bij base1, telt iron ore mee, geen coal met de grote smelter.
- Getest: 710 controles. Nog in het spel testen: uit de eigen mijngang komen, emeralds uit kisten vinden.

## 2026-12-25 15:20, 0.15.65.19

- Veranderd: MendTools pakt emeralds en iron uit de kisten voordat het gaat minen.
- Getest: alle controles. Nog in het spel testen: "@ai zet mending op je tools" met emeralds in de kisten.

## 2026-12-25 15:10, 0.15.65.18

- Veranderd: bewaker zonder opdracht (gear, fa61a5d), kistenrij kleiner/verder, shulkers niet bij de smelter, geen shulker boxes uit de eigen doelkist, breek-commando zonder "op".
- Getest: 710 controles. Aanleiding: om 15:00 van 20 naar 3 levens zonder opdracht (zombies, besturing van buiten).
- Nog in het spel testen: zonder opdracht bij een zombie (VEILIG "zonder opdracht"), kistenrij op een vlak stuk.

## 2026-12-25 Verdedigen, vluchten en eten ook zonder opdracht (nog geen versie)

- Aanleiding: zonder opdracht (besturing via de bridge) stond de bot 70 s naast twee zombies en zakte van 20 naar 3 levens. `Brain.guard` past nu ook op hem zonder opdracht, bij pauze en tijdens besturing van buiten: vluchten, terugslaan, creepers weglokken en eten.
- Alleen als de bot of de bridge hem het laatst bestuurde, of als er 30 s na het inloggen nog niemand aan de toetsen zat. Een bewegingstoets geeft de speler meteen terug aan jou. Ben je een minuut weg, dan grijpt hij alleen in bij 12 levens of minder als je geraakt wordt.
- Vluchten gaat nu bij 12 levens of minder met een mob dichtbij (was 9), of bij 16 met vier mobs. Kan hij niet omhoog (dak, vliegen uit), dan vecht hij. Een open kist gaat eerst dicht.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-25 0.15.65.17

- timon:
  - bows trade hij bij de fletcher, string uit cobwebs alleen als losse string op de lijst staat;
  - na het opruimen eerst zijn tools repareren.
- "Zet mending op je tools" is nieuw van de gear-branch.
- Getest: alleen met de controles in Build (708).

## 2026-12-25 Mending op de eigen tools en alles repareren (nog geen versie)

- Nieuwe opdracht "@ai zet mending op je tools" (`MendTools`): mined raw iron, smelt en verkoopt het, koopt bookshelves en Mending books, zet ze op zijn diamond tools en bow en repareert alles bij de xp farm. Zolang dit loopt pakt hij geen materiaal uit kisten. Uitzondering: het doorspoelen van de smelter mag cobblestone uit een kist halen.
- "@ai repareer" doet nu alles met Mending in één bezoek, met de tool in de offhand en het sword in de hand. Automatisch repareren neemt andere tools mee die voor 40% op zijn, en kiest geen stuk zonder Mending meer.
- "@ai maak diamond tools" haalt nog wel diamonds, lapis, books en emeralds uit bekende kisten.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-25 0.15.65.16

Opruimen op 0.15.65.15:
- shulkers 189, 257, 259 en 260 in kisten;
- testkist t1 in de rij, test1 met hulp;
- t8 mislukte. Oorzaken:
  - de rijplek lag in een bebouwde strook;
  - 28 vrije vakken nodig;
  - een open menu werd leeggehaald.

Testronde 10 en 11:
- black glass is compleet via squids;
- string uit cobwebs werkt (1/1).

timon (14:35): de shulkers 192, 193, 196 en 88 mogen ook worden opgeruimd, 194 en 195 met wither roses niet. De grote smelter mag weer.

Getest: alleen met de controles in Build (705).

## 2026-12-25 lopen langs fences en neerzetten van opzij (nog geen versie)

- Een fence, wall of dichte fence gate telt bij het looppad als muur: hij loopt eromheen. Een houten gate doet hij nog steeds open.
- Komt hij lopend niet bij een plek binnen 12 blokken, dan vliegt hij na de tweede poging eroverheen.
- Neerzetten: ook mikken op de vloer onder de plek, en lukt dat niet, dan gaat hij ergens staan waar het wel kan.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-25 0.15.65.15

- Veranderd: "smelter uit" geldt ook voor de kisten van de smelter. Gezien in testronde 10: hij haalde cobblestone uit de uitvoerkist.
- Getest: alleen met de controles in Build.

## 2026-12-25 0.15.65.14

Opruimen van base1, op vraag van timon:
- zijn eigen testshulkers en testkisten gaan naar de rij;
- timons shulkers blijven staan: de pumpkin-shulkers 192 t/m 196 (194 en 195 zitten vol wither roses) en 88.

Testronde 9: niets bij, door gravel met Fortune en gray dye via eyeblossom. Beide zijn in deze versie opgelost.

Getest: alleen met de controles in Build (704). Het verplaatsen van kisten is nog niet in het spel getest.

## 2026-12-25 0.15.65.13

timon wil een opgeruimde base1: kisten op een rij en shulkers in kisten. Zijn eigen kisten en shulkers blijven staan. Zijn grote smelter was half opgeblazen, waarschijnlijk door een creeper. Hij repareert hem zelf, en tot hij iets anders zegt staat "smelter uit" aan.

- Getest: alleen met de controles in Build (703).
- Nog in het spel testen:
  - ruim de base op;
  - de kistenrij;
  - squids;
  - creepers.

## 2026-12-25 creepers bij gebouwen (nog geen versie)

- Aanleiding: de helft van de smelter opgeblazen terwijl de bot er 's nachts stil naast hing. Vliegend verdedigde hij zich nooit.
- Nieuw (`Creepers.java`): komt een creeper binnen 12 blokken bij iets gebouwds, dan gaat hij omhoog, lokt hem naar open grond (minstens 10 blokken vrij) en vecht daar. Lukt dat niet, dan blijft hij 40 blokken hoog tot de creeper weg is.
- Vechten: slaat zodra een mob binnen bereik is in plaats van te wachten tot hij vlakbij staat.
- Grens: alleen tijdens een opdracht en als hij kan vliegen. Zonder opdracht of op pauze doet hij niets.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-25 testronde 8, cobwebs en gaten (nog geen versie)

- Cobwebs: een plek waar hij niet bij komt, of die zijn AI overslaat, slaat hij de hele sessie over (24 blokken eromheen). Na 8 minuten of 3 keer vast ook. Eerst mineshafts tot 70 blokken diep, pas daarna diepere.
- Een gang loopt niet meer over een fence, rail, torch of cobweb.
- Zelf graven en zoeken: komt hij niet van zijn plek, dan eerst uit het gat en pas daarna plekken afstrepen.
- Uit een gang: tot 3 stappen tegelijk hakken.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-25 0.15.65.12

Testronde 8 op 0.15.65.11, FL002 precision loader (20 soorten, 428 items): 16 van 20 in 96 minuten, zonder hulp. Gestopt omdat de tijd om was.
- Ontbrak:
  - gray concrete (in deze versie gebouwd);
  - gray dye en black glass: geen ink sac;
  - dispensers: te weinig string.
- Traag:
  - cobwebs, 25 min;
  - de eerste netherreis vanuit een gat, 0 ore;
  - 7 houtvluchten.
- Het in de kist leggen van de shulker is niet getest.

## 2026-12-25 vuurplekken na een herstart (nog geen versie)

- Ores naast vuur dat niet uitging staan nu in het geheugen van de server (`vuur`, per dimensie, 30 dagen), dus ook na een herstart slaat hij ze over.
- Fout gevonden: eigen opslag, eigen gear, enchants per kist, hete plekken en het spoor naar buiten werden wel opgeslagen maar na een herstart nooit ingelezen. Nu wel, en een controle kijkt voor elk veld of het wordt ingelezen.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-25 0.15.65.11

Testronde 7 op 0.15.65.10, "shulkerbox loaders 1x8" (400 items): 14 van 15 soorten in 47 minuten, zonder hulp.
- Werkte:
  - smelter uit;
  - een eigen furnace;
  - de nether heen en terug in 51 s.
- Fout:
  - de doelkist mislukte één keer en hij probeerde het niet opnieuw;
  - 8 dispensers ontbraken door een onbereikbare verre kist.
- Beide zijn opgelost in deze versie. Nog in het spel testen.

## 2026-12-25 0.15.65.10

Testronde 6 op 0.15.65.9 (shulker loader naar test5), gestopt na 10 min:
- hij telde de shulkers in test4 mee en ging test4 leeghalen;
- de shulker_box ging in een shulker;
- string en ink sac ontbraken.

Getest: alleen met de controles in Build (664). Nog in het spel testen:
- een hele nieuwe lijst;
- string uit cobwebs;
- de eigen furnace;
- smelter uit/aan.

## 2026-12-25 nether quartz en terugweg (nog geen versie)

- Ores naast vuur dat niet uitging slaat hij ook op een volgende reis over (tot een herstart). Aders zonder vuur gaan voor, uitslaan duurt hooguit 25 s, en na twee mislukte keren probeert hij het niet meer.
- Uit de nether neemt hij een achtste meer mee dan nodig (minstens 8).
- "nether_quartz_ore" als item: met een Silk Touch pickaxe.
- Losse kist (dorp) waar hij niet snel bij kan: na 10 s overslaan.
- Terug uit de nether: het spoor onthoudt waar hij vloog en raakt op lange reizen het begin niet meer kwijt. Nog een keer vliegen gaat voor een gang.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-25 0.15.65.9

- Veranderd:
  - de bot blijft bij de grote smelter tot die klaar is;
  - hij onthoudt een stilstaande smelter na een herstart;
  - de doelkisten van andere lijsten blijven heel, ook hun lege shulkers;
  - black dye maakt hij via ink sac;
  - hij kan logs strippen met een axe.
- Getest: alleen met de controles in Build (660 geslaagd).
- Nog in het spel testen:
  - strippen;
  - de smelter na een herstart;
  - wachten bij de smelter;
  - een hele lijst zonder hulp.

## 2026-12-25 0.15.65.8

Testronde 5 op 0.15.65.7: "auto shulker loader 2x2" (27 soorten, 336 items), 24 van 27 in 52 min. Bij het verzamelen was geen hulp nodig.
- Wat werkte:
  - een lijst die in de nether begon, ging eerst naar huis;
  - de terugweg uit de nether ging vliegend;
  - ore tellen klopte;
  - coal haalde hij zelf;
  - zijn eigen invoer haalde hij terug uit de smelter;
  - geen opslag-lus meer.
- Ontbrak:
  - string, voor de dispensers;
  - stripped wood, want hij strippen met een axe kent hij niet;
  - black dye: hij kent alleen het recept met wither rose.
- Eén crash op de tweede terugweg uit de nether. Die is in deze versie opgelost.
- Nog niet getest: een gevecht 's nachts.

## 2026-12-25 0.15.65.7

Testronde 4 op 0.15.65.6:
- Cobblestone farm compleet: 433 items in 7 shulkers, in 1 u 56 min.
  - Er waren nog 10 ingrepen nodig: brandstof, opslag, de weg terug uit de nether en tellen.
- 4 cobweb in 4,5 min (was 23 min).
- Geen gevechten gehad, dus verdedigen en vluchten zijn nog niet getest.

Deze versie fixt de ingrepen. Nog in het spel te testen.

## 2026-12-25 testronde 4, minen en terugweg (nog geen versie)

- Shears bijna op: hij haalt of craft nieuwe, bij leaves en bij cobweb.
- Ore met Silk Touch alleen als er geen andere pickaxe is, en het ore-blok telt mee als opbrengst.
- Terug uit de nether: vliegen, anders langs zijn eigen spoor vanaf het portaal (`Crumbs.toPortal`), anders door een gang.
- Uit een gang: zijn eigen trap loopt hij op in plaats van te vliegen.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-25 rest van testronde 3 (nog geen versie)

- Meekijken grijpt niet in terwijl de smelter loopt: die bewaakt zelf de tijd.
- In een huis: eerst te voet door de deur naar buiten, pas daarna een weg zoeken of hakken.
- Leaves: nieuw, met shears (ook craften), niet bij de basis.
- Quartz en andere nether blocks: ligt het niet binnen 48 blokken, dan zoekt hij in alles wat daar geladen is.
- Vliegtoets doet niets: eerst een open menu sluiten, en na 3 keer een minuut lopen.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-25 0.15.65.5

Testronde 3 op 0.15.65.4 (laptop, alt):
- 4 cobweb gelukt, wel in 1406 s.
- 2 lava buckets gelukt.
- Bijsturen tijdens een lijst, "hoe ver ben je", herstarten en "verder" werkten.
- Cobblestone farm: 16 van 22 soorten na 48 min, toen gestopt.
  - Glass mislukte, door een oven met hoppers.
  - Gevecht in een dorp: hp zakte naar 7.

Deze versie fixt dat. Nog in het spel te testen.

## 2026-12-25 vechten en cobweb, testronde 3 (nog geen versie)

- Gezien: gevecht "klaar" terwijl er zombies dichtbij stonden (19 naar 7 levens). Oorzaak: een zombie is voor de client maar af en toe "agressief". Nu tellen alle vijandige mobs binnen 8 blokken die hij ziet.
- Nieuw `Skills.Flee`: bij 9 levens of minder, of een sissende creeper, 24 blokken omhoog, eten, en verder bij 16 levens. De noodstop bij 6 levens komt pas als dat niet hielp.
- In een farm slaat hij alleen terug als hij geraakt wordt.
- Cobweb: vast onder de grond betekende altijd "naar de open lucht", dus helemaal omhoog. Tijdens cobwebs rekent hij nu de gang opnieuw. Dit is de vermoedelijke oorzaak; de logregel "via boven" zegt voortaan waarom.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-25 0.15.65.3

0.15.65.2 hakte twee kleine oaks bij de base. Deze versie houdt bomen hakken ver van de base. Nog in het spel te testen.

## 2026-12-25 bomen bij de basis (nog geen versie)

- Gezien op 0.15.65.2: `Skills.Chop` hakte twee oaks vlak bij de basis. Chop kende geen basislijst, `Dig` wel.
- Nu: nooit binnen 64 blokken van kisten, labels of een plek met de naam base/smelter, en nooit een boom binnen 2 blokken van iets gebouwds. Alleen in je eigen MiniHUD-box mag het wel.
- `Resources.nearBases` kijkt nu ook naar labels en die plekken, en alleen in deze dimensie.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-25 0.15.65.2

Testronde 2 op 0.15.65.1 (laptop, alt):
- Zonder hulp gelukt:
  - 4 cobweb, maar wel 1374 s;
  - 6 obsidian, veilig;
  - 2 water buckets;
  - een schematic die 289 blokken van base1 begon, na één ingreep voor shulkers;
  - via "via":"gesprek": torches en dan base1, ladders tussendoor, "laat X maar zitten", "hoe ver ben je" en "blijf van de slime farm af".
- Glass lukte niet: timons smelter stond stil.

Deze versie fixt de gevonden fouten. Nog in het spel te testen: alles hiervan.

## 2026-12-25 fixes testronde 2, bewegen en zoeken (nog geen versie)

- Gang (`TunnelTo`): begint midden op het blok, rekent na een mislukte stap opnieuw en graaft dan één stap per keer, zonder sprongetjes vliegen.
- Cobweb: ligt de volgende binnen 90 blokken op ongeveer dezelfde diepte, dan graaft hij er rechtstreeks heen.
- Zoeken onthoudt de vindplaats ("lava vindplaats" enzovoort) en gaat daar eerst heen voordat hij gaat verkennen.
- Korte vluchten bij de basis gaan niet meer door de handelshal: een ingang met een dak telt alleen als je er echt onder zit.
- Een kist die er niet meer staat vergeet hij zodra dat stuk wereld geladen is, en hij gaat er niet heen.
- Na een gevecht 5 s doorwerken, tenzij hij opnieuw geraakt wordt.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-25 0.15.65.1

Testronde 1 op 0.15.65 (laptop, alt):
- Zonder hulp gelukt: 64 sand (270 s), 16 pumpkin seeds (180 s), 2 lava buckets vanaf vaste grond, en timons eigen zin met de waystone-schematic (14/16 in 675 s; alleen waxed copper ontbrak).
- Fouten A t/m M staan in de fixlijst van de testronde. Deze versie fixt ze, behalve:
  - K: netherreizen per item;
  - F: "Het recept gaf niets".

Nog in het spel te testen: alles uit deze versie, plus de vijf checks voor praten en leren.

## 2026-12-25 fixes testronde 1, bewegen en zoeken (nog geen versie)

- Cobweb: het zoeken naar een gang ging eerst de hele oppervlakte af (`Dig.Route` met gewicht 1). Nu recht op het doel af, vanaf een plek zonder water, sand of gravel.
- Sand langs een oever: na 10 keer "geen pad" of 10 s in het water laat hij dat stuk voorgoed. Nog een ronde alleen als de vorige echt wat opleverde.
- Lava en water buckets: eerst de lege buckets, dan pas zoeken. Schept wat het dichtst bij zijn kijkrichting ligt en loopt precies naar het midden van het blok.
- Verdedigen werkte nooit: de server stuurt niet door op wie een mob het gemunt heeft. Hij kijkt nu wie hem raakte en welke mob aanvalt. Vlak bij lava loopt hij eerst weg.
- Nieuw: obsidian (water over een lavaplas gieten, alleen hakken wat nergens aan lava grenst) en water_bucket (niet binnen 6 blokken van lava).
- Verre reizen: biomes tot 3000 blokken, en een nieuwe aanpak van het taalmodel mag niet verder dan dat.
- Getest: bouw en controles, nog niet in het spel. Obsidian en verdedigen bij lava de eerste keer meekijken.

## 2026-12-25 leren van video's en gewoon praten (nog zonder versienummer)

- Branch `claude/project-thread-0iqv91`, gebouwd op 0.15.65. Uitleg: [docs/VIDEOLEREN.md](docs/VIDEOLEREN.md).
- Nieuw: `VideoLes`, `Dichtbij`, `Gesprek`, `Wachtrij`, webvak "Leren". Zelf verbanden leggen staat standaard uit.
- Getest: bouw en controles, webpagina met nagemaakte mod, lezen van drie echte opnames (ook Minecraft in een venster).
- Getest op het echte taalmodel (`tools/proef`): eerst 13 van 19 zinnen goed, na verbeteren 99 van 105. Wat het model vaak verkeerd koos, zet `Gesprek.recht` recht.
- In het spel getest op 0.15.65.1: twee opdrachten in één zin, iets tussendoor en daarna verder, een item laten zitten, "hoe ver ben je" en afblijven van een kist. Alles goed.
- Daarna gefixt, nog niet in het spel getest: de tijd bij "hoe ver ben je" na iets tussendoor, een gewone furnace in plaats van de smelter, en werk van vóór het opstarten begint pas na "verder".
- Nog niet in het spel getest: een video neerzetten bij de echte mod, een les uitvoeren, kopen bij een villager vanuit een les.

## 2026-12-24 0.15.65

- 0.15.64 (zoeken, vastlopen, lava, cobweb) en 0.15.63.1 (Gather en kisten) samengevoegd. Getest: bouw en controles, nog niet in het spel.

## 2026-12-24 0.15.64

- Doel (timon 23:43): alles waar Claude op 24-12 bij moest ingrijpen lost de bot zelf op.
- Oorzaak van de ingrepen "andere plek": `Resources.Seek` gaf `unstick` en `gained` niet door. Meekijken merkte dus niet dat er niets bijkwam en kon geen andere plek kiezen. `Skills.Go` had ook geen `unstick`.
- Nieuw: `Wide.java` (Scan over geladen chunks, Roam met verkennen, Lava, Webs). `Brain` grijpt in bij rondjes draaien. `Coach.Watch` merkt rondjes binnen 24 blokken. OVERSLAAN kwam bij een lijst nooit aan de beurt (na OPNIEUW was het maximum bereikt).
- Getest: bouw en controles, nog niet in het spel. Eerst proberen: `@ai verzamel 64 sand`, `2 lava_bucket` (meekijken), `4 cobweb`, `16 pumpkin_seeds`.

## 2026-12-24 0.15.63.1

Getest op Stonehaven met 0.15.62 (laptop, alt):
- pumpkin-lijst: 30 van 50 soorten in 35 min (gestopt op verzoek);
- slime farm: met 2 ingrepen;
- Pumpkin 2x2: compleet in 30 min, op 16 pumpkin seeds na.

Deze versie fixt de ingrepen uit het Gather-deel (zie CHANGELOG). Nog in het spel te testen: alles uit 0.15.63 en 0.15.63.1. Bewegen (sand onder water, rondjes draaien) en Coach liggen bij de gear-thread.

## 2026-12-24 0.15.63

- Aanleiding uit de pumpkin-ronde: 1889 dirt overgeslagen ("Geen vrijliggend dirt") en 92 birch_log in 463 s.
- Oorzaken: `Resources.Seek` kende voor dirt alleen chunks met kale dirt als bodem, en maar één plek. `Skills.Chop` hakte eerst alle leaves rond elke stam.
- Aangepast: `Seek.grows/cost/more`, `Dig.patch`, `Chop` met `Mine.through` en `pickOnly`.
- Getest: bouw en controles, nog niet in het spel. Meten: stammen per minuut (was 12) en dirt per minuut.

## 2026-12-24 0.15.62

- Aanleiding uit het spel: de schacht stopte 2 van de 2 keer met "ik kom niet midden op het blok", omdat hij 1 tot 2 blokken naast de plek landde. Op 0.15.59 lukte het wel (y 64 naar -3 in 53 s); die code is niet veranderd, dus het hing af van waar hij landde.
- Aangepast: `Resources.Shaft` neemt het blok waar hij staat zolang hij nog niet hakt.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-24 0.15.61

- Aanleiding uit het spel: de bot heeft drie eigen diamond pickaxes, maar geen Fortune en geen Silk Touch (Fortune kwam toevallig van de table op de shovel). Voor de materialen heeft hij beide nodig.
- Nieuw: `Plan.PICKS`, `GearSet.picks`, `Gear.picks` (alleen de twee books, dan het anvil).
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-24 0.15.60

- Aanleiding uit het spel: vanaf de xp farm vergat hij alle 16 labels van zijn eigen opslag. Oorzaak: `ClientLevel.hasChunk` is altijd waar, dus een niet geladen chunk telde als lucht. Dat zat op 36 plekken, ook bij de lava-controle van kisten.
- Aangepast: overal `World.has` (vraagt de chunk source), `OwnStore.lost` herstelt labels in de eigen rijen.
- Nieuwe hoofdtaak van timon: een lijst zo groot als de pumpkin schematic in ongeveer 1,5 uur. De armor set ligt stil. De pumpkin-thread meet de tijd per materiaal, daarna volgen de versnellingen.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-24 0.15.59

- Aanleiding uit het spel: op y -55 geen weg omhoog terwijl de eigen trap vlakbij lag, en de controle na 6 s brak het naar buiten gaan af.
- Nieuw: `Crumbs` (spoor omlaag, bewaard in het geheugen). `DigOut.ground` rekent in de eigen schacht met de rand eromheen; anders dacht hij onderin de schacht al buiten te zijn.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-24 0.15.58

- Aanleiding uit het spel: de schacht begon niet ("ik zak niet"), de eigen opslag koos een nieuwe plek, en een nieuwe tools-opdracht telde de tools van de vorige keer niet mee.
- Aangepast: `Resources.Shaft` (landen, centreren, `onGround`), `OwnStore.fit/whole/boxes`, `Memory.eigenGear` met `Owned.carried` en `Plan.EigenGear`.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-24 0.15.57

- Aanleiding: een mijnreis van 601 s voor 2 diamonds (239 s trap omlaag, 3 gangen van 50 blokken, 132 s terug).
- Nieuw: `Resources.Shaft` (recht omlaag, met controle per blok), `Dig.rank` (stappen per ore), terug via `DigOut.toSurface`, `Deep.ground` kiest op verwachte tijd.
- Getest: bouw en controles, nog niet in het spel. Eerste test van de schacht met iemand erbij.

## 2026-12-24 0.15.56

- `Gear.prep` haalt opvulblokken via `OwnStore.fetch` (gezien: 68 dirt uit kisten van de speler). Getest: bouw en controles.

## 2026-12-24 0.15.55

- Aanleiding uit het spel: de shovel-opdracht op 0.15.51 mislukte (crafting table 30 keer op dezelfde plek, noodplan werd een gear set, vast onder de grond).
- Aangepast: `Workbench.Craft` (`NOSPOT`), `Plan.enlarges`, `GearSet.reserved`, `DigOut.first` en de trap als tweede poging, `Resources.Deep` (eerst boven).
- `eigen` in gearorder.json is de gear die de speler al had, dus juist niet van de bot; `gemaakt` is wat de bot maakte.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-24 0.15.54

- Aanleiding uit het spel: 3 van de 4 paren in de eigen opslag waren losse chests. `PlaceAt.facing` dwingt de kijkrichting af, `OwnStore.joined/redo` herkent en herstelt losse paren.
- Getest: bouw en controles, nog niet in het spel.

## 2026-12-24 0.15.53

- Aanleiding uit het spel: een diamonds-reis zonder opbrengst door een volle inventaris (8 stapels eten), en 6 s zweven vlak bij de crafting table.
- Aangepast: `GearSet.needless` (vóór de reis opbergen), `Dig.makeRoom` (puin weg midden in de gang), `Workbench.Craft` (`toTable`).
- Getest: bouw en controles. Nog te bevestigen (0.15.54 probeert een route eromheen): de eerste uitgang bij de xp farm na het inloggen (12 s achteruit tegen een blok, daarna lost hij het zelf op).

## 2026-12-24 0.15.52

- In het spel met 0.15.51: de eigen opslag staat er (4x3), maar met hulp: geen plek gevonden, tweede helft gemist door gras, hout van twee verre plekken.
- Aangepast: `OwnStore` (halve kisten, plek zoeken), `PlaceAt` (gras wegslaan), `Plan.Maak` (alles uit één kist), `Sleep` (onbereikbaar bed overslaan), enchants in /toestand.
- Getest: bouw en controles. Nog open: 6 s stilstand bij het craften van chests en de eerste mislukte uitgang bij de xp farm.

## 2026-12-24 0.15.51

- Nieuw: `Plan.pieceOrder` (één stuk met enchants naar keuze) loopt via `GearSet` met `stuk`, `wens` en `plek`; `Gear.wish` vervangt voor dat stuk de vaste lijst `WANT` zolang de opdracht loopt.
- Nieuw: `OwnStore` (eigen opslag, label "ai boeken", plek en vorm in het geheugen onder `eigenOpslag`), `Gear.keepBook` en `Gear.surplus` (welke books door de grindstone gaan).
- Getest: bouw en controles. Nog in het spel testen: de eigen opslag neerzetten, books hergebruiken, de vervangende shovel voor timon maken en in zijn shulker leggen.

## 2026-12-24 0.15.50

- Aanleiding: `Gear` haalde enchanted diamond tools van timon uit kisten en `Stations.Grind` haalde de enchants van zijn shovel af, in een lus door een curse. Versies 0.15.42 t/m 0.15.49 niet meer gebruiken voor gear-opdrachten.
- Nieuw: `Owned` houdt bij wat de bot in deze opdracht zelf maakte (in gearorder.json, `gemaakt`). `Enchant`, `Grind` en `Anvil` weigeren al het andere. `Skills.Chest` pakt geen items met enchants, behalve met `enchantedToo()`. Recepten en smelters gebruiken alleen `Owned.plain`.
- Log: "GEAR grindstone ... → ...", "GEAR anvil ...", "KIST pakken ... [enchants]" en "KISTGEAR" als de enchanted inhoud van een kist verandert.
- Een half afgemaakte opdracht van voor 0.15.50 heeft geen lijst: die stukken bewerkt hij niet meer. Geef de opdracht opnieuw.
- Getest: bouw en controles (`owned()` in Tests). Nog in het spel testen: een hele gear-opdracht, met een eigen enchanted tool van de speler in de kist ernaast.

## 2026-12-24 0.15.49

- Nieuw: `raw_iron` en `coal` in `Resources.blockFor` en `DEEP`, `Kit.simple` (stone pickaxes), `Smelt` vraagt zelf om furnace en coal, `Crafting` kiest raw iron als er niets van iron is.
- Getest: bouw en controles. Nog in het spel testen: iron minen en smelten.

## 2026-12-24 0.15.48

- In het spel bevestigd met 0.15.47: 12 van de 15 diamonds zonder hulp, en de weg terug door zijn eigen gang.
- Verbeterd: `Skills.tableSpot` en `niche` (werkbank in een gang), `Skills.Replan` rond `Plan.Maak`, `Memory.hotAt`, `Deep` stopt zonder goede pickaxe.
- Open: 3x "Geen pad gevonden naar Gang in", loste hij zelf op.
- Getest: bouw en controles. Nog in het spel testen: craften in een gang, en een andere kist kiezen bij lava.

## 2026-12-24 0.15.47

- Gezien op de laptop (0.15.46): pickaxe brak tijdens recht omhoog hakken op y 16, daarna met de hand zwevend hakken zonder dat er iets brak.
- Verbeterd: `DigOut.Search.openOnly`, trap met de hand via `TunnelTo`, tijdslimiet in `Mine`, volgorde in `Resources.Kit.before`, `Workbench.Craft` haalt zelf een crafting table.
- Getest: bouw en controles. Nog in het spel testen: uit een mijn komen met en zonder pickaxe.

## 2026-12-24 0.15.46

- Gezien op de laptop: iron pickaxe op y 3 bijna op, geen crafting table, hij kwam niet meer weg.
- Nieuw: `Resources.Kit` (`before` in `Deep`, `here` in `Dig`), `Resources.supply`, `Skills.tightSpot` (werkbank in een smalle trap), `Mine.hand` (gangen en `DigOut`). `bestTool` spaart alleen enchanted en netherite.
- Getest: bouw en controles. Nog in het spel testen: craften in een trap, en de voorbereiding voor een mijnreis.

## 2026-12-24 0.15.45

- Gezien op de laptop: `Coach` brak de trap naar diamond-diepte halverwege af. Verbeterd: `Dig.gained` geeft -1 tijdens een gang, `Brain.Yield` meet verplaatsing voor de opbrengst apart, `Brain.breaking` telt hakken niet als stilstand.
- De stilstandtijden (TIJD, PAUZE) zijn daardoor niet te vergelijken met oudere versies.
- Getest: bouw en controles. Nog in het spel testen: gang naar diamonds zonder onderbreking.

## 2026-12-24 0.15.44

- Nieuw: `Brain.pieceTask` en `Brain.stockTask`, gebruikt in `Gear` voor stukken gear en lapis, zodat hij niet onnodig ver vliegt.
- Getest: bouw en controles. Nog in het spel testen: diamond tools op het tweede account.

## 2026-12-24 0.15.43.1

- Veranderd: `Brain` case `Plan.Maak` plant eerst met kisten binnen `Gather.RANGE`, pas daarna tot 2000 blocks. Getest: bouw en controles. Nog in het spel: iron pickaxe/chest craften bij base1 zonder verre reis.

## 2026-12-24 0.15.43

- Verbeterd na 0.15.42.2: `Resources.blockFor` (glowstone en snow_block via dust en snowballs), `Dig.find` (glowstone tot 56 blokken omhoog), `Skills.underwater` (clay, kelp, sea_pickle).
- Getest: bouw en controles. Nog in het spel testen: glowstone, snowball, kelp en sea_pickle.

## 2026-12-24 0.15.42.2

- Veranderd: `Resources.blockFor` en `Biomes.WHERE` voor glowstone, sugar_cane, cactus, pumpkin, kelp, sea_pickle, snow_block. Getest: bouw en controles. Nog in het spel: testrondes met deze items (kelp en sea pickle onder water, sugar cane naast water).

## 2026-12-24 0.15.42.1

- Veranderd: `Routes.learn(Path...)`; `adoptMemory` schrijft `<naam>.van`; stijl/routes leren telt de oude opnamemap mee. Oorzaak: na overnemen leerde hij routes alleen uit de nieuwe (lege) opnamemap en overschreef 537 KB met 786 bytes. Getest: bouw en controles. Nog in het spel: routes blijven heel na herstart met de alt.

## 2026-12-24 0.15.42

- Tijdelijke regel van timon (24-12): de bot gebruikt zijn netherite tools en wapens nu niet, later wel (`netheriteLenen`, standaard uit).
- Nieuw: `Plan.GearSet.diamond` en `Plan.gearOrders` (tools voor zichzelf en een extra armor set in één opdracht).
- Veranderd: `Skills.mineId`, gebruikt in `Skills.Chest` (pakken), `bestTool`, `weapon`, `Repair`, `Gather.spares`, `Resources.hasSilk` en `Plan.Pak`; `Resources.pickaxe` maakt een iron pickaxe.
- Gevolg: eigen netherite tools die `GearSet` thuis in een kist legt, pakt hij niet terug.
- Getest: bouw en controles.
- Beperking: valt het spel uit tijdens de eerste stap van een dubbele gear-opdracht, dan gaat "verder" alleen met die stap door; de tweede moet dan opnieuw gegeven worden.
- Nog in het spel testen: diamond tools en extra armor set op het tweede account, testronde 3.

## 2026-12-24 0.15.41.2

- Veranderd: `Config.netheriteLenen` (standaard uit) met opdracht "netherite lenen aan/uit". Getest: bouw en controles.

## 2026-12-24 0.15.41.1

- Veranderd: `Skills.lendSilk` en `Skills.mine` (netherite overslaan); Gather en de kistscan gebruiken die. Getest: bouw en controles. Nog in het spel: alt zonder netherite, ice met een diamond Silk Touch pickaxe.

## 2026-12-24 0.15.41

- Gezien: na het afsluiten bleef een half kaartbestand (.tmp) over en waren de laatste minuten van de kaart weg.
- Veranderd: `WorldMap.save` bij het afsluiten op de hoofdthread, `WorldMap.leftover` ruimt halve bestanden op.
- Getest: bouw en controles.
- Nog in het spel testen: afsluiten en kijken of er geen .tmp overblijft; testronde 3 zodra timon de laptop klaar heeft.

## 2026-12-24 0.15.40.1

- Veranderd: `adoptMemory` kopieert geen `.tmp`-bestanden. Getest: bouw en controles. Nog in het spel: eerste login met de alt.

## 2026-12-24 0.15.40

- Gezien op 0.15.39: testronde 2 gaf 6 van de 6 soorten zonder hulp, 1347 s waarvan 361 s stil. Op de terugweg van quartz 5 keer vast in een gang van 184 stappen; vliegend was hij er in 12 s.
- Veranderd: `Skills.Else` in `Resources.Nether` (eerst vliegen, dan een gang), `Skills.Chest` wacht op bevestiging van de server.
- Getest: bouw en controles.
- Nog in het spel testen: testronde 3. Het spel ligt stil tot timon de laptop klaar heeft.

## 2026-12-24 0.15.39.1

- Veranderd: `AiSpeler.adoptMemory` (geheugennaam per serveradres, oud geheugen per account wordt gekopieerd; `.ip`-bestand per geheugen); `Gather.silkChest` meet vanaf de basis binnen `RANGE` en legt de geleende pickaxe terug.
- Getest: bouw en controles (overnemen van geheugen met tijdelijke map). Testronde 2 op 0.15.39 in het spel: 6 van 6 zonder hulp.
- Nog in het spel testen: eerste login met een alt (geheugen overgenomen?), pickaxe terugleggen na ice.

## 2026-12-24 0.15.39

- Gezien op 0.15.37: testronde 1 gaf 4 van de 6 soorten zonder hulp, 940 s waarvan 302 s stil. Quartz 32 van 32, maar 2 minuten stil naast lava op de terugweg; zijn eigen AI loste dat op met loskomen.
- Veranderd: `FlyRoute.clearOf` bij herhaald "lava of vuur voor me", `Plan.Leg` met aantal.
- Getest: bouw en controles.
- Nog in het spel testen: testronde 2 en 3 (het spel is vrij, nethertrips alleen als er iemand meekijkt).

## 2026-12-24 0.15.38

- Gezien op 0.15.36/0.15.37: na 50 moss zelf uit de grot naar boven (2 minuten, geen hulp). Moss, clay en powder snow uit de testlijst lukten zelf. Warped stem 0 van 4: hij liep tegen een wand en gaf op.
- Veranderd: `Skills.Chop` (vliegen, `unstick`, andere boom), `Skills.Unstuck` (opstijgen), `Skills.PickUp` (vliegen als lopen niet lukt).
- Getest: bouw en controles.
- Nog in het spel testen: warped stem in de testlijst.

## 2026-12-24 0.15.37.1

- Veranderd: kistscan telt "tool:silk_touch"; `Gather.silkChest` en een Silk Touch-ophaalstap voor zelf halen.
- Getest: bouw en controles.
- Nog in het spel testen: ice in de lijst-opdracht zonder Silk Touch op zak (kist moet een keer geopend zijn met de mod).

## 2026-12-24 0.15.37

- Gezien op 0.15.35: een shulker achter een hek bleef liggen na het breken, en een volle kist gaf "Niets weggelegd" zonder een andere kist te kiezen.
- Veranderd: `Skills.pickUpShulker` (lopen, vliegen, van bovenaf), `Mine.pickup` (vliegen als er geen pad is), `Plan.Leg` met `Skills.Store` voor de rest.
- Getest: bouw en controles.
- Nog in het spel testen: beide gevallen hierboven.

## 2026-12-24 0.15.36.1

- Veranderd: `Plan.Lijst` + `Plan.quickList`; `Brain` start daarmee `Gather` met shulkers en doelkist; `Gather.fresh` slaat voorraad over voor lijst-items en grondstoffen.
- Getest: bouw en controles (nieuwe controle: lijst-opdracht).
- Nog in het spel testen: testronde met de gemengde lijst, drie keer op rij zonder hulp.

## 2026-12-24 0.15.36

- Gezien op 0.15.34: moss 22 van 22 zelf gehaald. Daarna vast in een grot met water, "geen route op de kaart", en tegen het plafond blijven zwemmen; met de hand bevrijd.
- Veranderd: `DigOut` kan nu helemaal naar boven (`toSurface`, `best`), gebruikt door `Skills.Go`, `FlyRoute`, de redder onder water en Coach. Kisten pas na 3 keer missen overslaan.
- Open: bij twee kisten stond het vizier precies de andere kant op. Oorzaak onbekend; de OPENEN-regel logt nu kijkrichting en doelrichting.
- Getest: bouw en controles (zoeken naar boven zonder het spel).
- Nog in het spel testen: terug naar boven na een grot, ook met water.

## 2026-12-24 0.15.35

- Gezien op 0.15.34.1: ice, powder snow, warped gate en sign lukten zelf. Moss stopte op 3 van 25, een shulker op de grond kwam 4 keer niet in het vizier.
- Veranderd: `Resources.Dig.unstick` en nieuwe rondes, `Find.caves`, `Dig.NATURAL` met moss carpet, `Skills.lookAt` en `Skills.safeHand` op alle plekken met een rechtsklik op een blok (niet bij farms: daar hoort het item erbij). `DigOut` telt het startvak niet meer mee.
- Getest: bouw en controles.
- Nog in het spel testen: moss in één keer, shulker op de grond openen.

## 2026-12-24 0.15.34.1

- Veranderd: `Skills.risky`/`safeSlot`; `Skills.Open` wisselt naar een veilig hotbarvak voor GEBRUIK.
- Getest: bouw en controles.
- Nog in het spel testen: kist openen met een volle bucket in de hand.

## 2026-12-24 0.15.34

- Gezien op 0.15.33: seed klopt, langs het portaal vliegen gaat goed, maar bij een echte netherreis 6 s stil voor het portaal ("deze stap gaat een portaal in").
- Veranderd: `Resources.Nether.tick` (bij het doelportaal mag hij erin), `Skills.PickUp` na `breek_blok`. 0.15.33.1 samengevoegd.
- Getest: bouw en controles.
- Nog in het spel testen: netherreis zonder stilstand bij het portaal, breek_blok met oprapen.

## 2026-12-24 0.15.33.1

- Veranderd: `Gather.start` leest pakket-shulkers in doelkisten uit het shulkergeheugen; `Skills.Chop.findTree` accepteert wart blocks en shroomlight; Chop zoekt per seconde.
- Getest: bouw en controles.
- Nog in het spel testen: "verzamel 4 warped_stem"; hoofdopdracht telt shulker #180.

## 2026-12-24 0.15.33

- Samengevoegd: 0.15.32 en 0.15.31.1. Getest: bouw en controles. In het spel testen: zie beide versies hieronder.

## 2026-12-24 0.15.32

- Gezien op 0.15.28: tijdens het wegleggen naast een portaal erdoor gegaan, en daarna ongeveer 3000 blokken door de nether naar de coördinaten van een shulker in de overworld. Geen schade.
- Veranderd: `Brain.dimChanged/wrongWorld` (stap hoort bij een wereld), `Resources.Nether.undo/cameAt/expectT`, portaal is dicht op `WorldMap`, controle in `Brain.safeMove`, `Brain.notHere`.
- Getest: bouw en controles.
- Nog in het spel testen: een gewone nether-reis heen en terug (portaal in en uit), en vliegen vlak langs een portaal.

## 2026-12-24 0.15.31.1

- Veranderd: `Gather.start` telt `@shulker`-inhoud van doelkisten; `Gather` mengt verre voorraad alleen voor ontbrekende grondstoffen; `Skills.freeSpot` mijdt portalen.
- Getest: bouw en controles.
- Nog in het spel testen: hoofdopdracht met een handmatig gevulde shulker in "materials"; comparators zonder verre vlucht.

## 2026-12-24 0.15.31

- Gezien (logs van de dag): ice, moss_block, powder_snow_bucket, clay en warped_stem mislukten elke keer, omdat hij alleen in de buurt zocht. UITGANG werkte 9 van de 9 keer.
- Veranderd: `Biomes` (biomes uit de seed met de worldgen van Minecraft zelf, op de achtergrond), `Resources.Find` (naar de biome en daar opnieuw), `Resources.Scoop` (powder snow), opdracht `seed`.
- Getest: bouw en controles. De berekening is los gedraaid en komt overeen met eerdere metingen met cubiomes (frozen_peaks en grove). Eerste keer ongeveer 5 s op de achtergrond, een zoekbeurt onder 1 s.
- Nog in het spel testen: `@ai seed ...` (controleert zichzelf met de biome waar hij staat), ice, moss (gang naar een lush cave), powder snow, warped_stem.

## 2026-12-24 0.15.30

- Opdracht: materialen halen moet eerst altijd werken; de armor set wacht.
- Veranderd: `Gather.recount/Count/gaps` (natellen aan het eind), `Gather.spares` en `Brain.toolStore` (dubbel gereedschap opbergen).
- Getest: bouw en controles.
- Nog in het spel testen: logregel "nageteld in", en of hij een tekort alsnog haalt; "dubbel gereedschap wegleggen".

## 2026-12-24 0.15.29

- Opdracht: alleen bouwen wat de materialen en de armor set nodig hebben; leren van video's komt later.
- Veranderd: `GearSet.fetchSet/remember` (stukken van de set uit een kist terugpakken bij "verder"), `Stations.Trade.PRICES/seenPrice`.
- Getest: bouw en controles.
- Nog in het spel testen: "@ai verder" met de 4 stukken nog in de chest, Depth Strider 3 kopen na emeralds bijverdienen, daarna de nether-reis en netherite.

## 2026-12-24 0.15.28

- Opdracht: het eigen taalmodel alles leren wat een sessie nu nog met de hand doet.
- Veranderd: `Kennis` (regels per onderwerp, in `Planner.ask` en `Coach.prompt`), `Coach.command/taught/problems`, `Brain.teach/goHome`, vindplaatsen in `Resources.Dig`.
- Getest: bouw en controles.
- Nog in het spel testen: `@ai andere plek` tijdens het minen, `@ai hulplijst`, terugkeer na een verzamelklus, een tweede keer clay halen bij de onthouden plek.
- Nog open: aan het eind de chest openen en natellen; losse gereedschappen opbergen voor een reis.

## 2026-12-24 0.15.27

- Opdracht: de bewaking hoort in de mod en bij het eigen taalmodel, niet bij een sessie op de pc.
- Was er al: loskomen na 6 s, andere plek na 25/40/90 s, en na twee mislukkingen een vrij plan van het taalmodel (niet in de nether; de bot stond dan stil).
- Veranderd: `Coach` (meten, kiezen, onthouden, vraag aan het taalmodel), `Brain.coachTick/coachFailed`, `Task.gained/defer`, `Planner.once`.
- Getest: bouw en controles.
- Nog in het spel testen: logregels MEEKIJKEN, of het taalmodel een bruikbare keuze geeft, en of hij niet ingrijpt terwijl het werk goed gaat.
- Bekend: buiten de nether staat hij bij een vrij plan van het taalmodel nog stil tot het antwoord er is.

## 2026-12-24 0.15.26

- Gezien op 0.15.23: ruim 3 minuten vast in een zelf uitgehakt gat in de nether; ongeveer 650 keer "geen route op de kaart", geen poging om zich eruit te hakken.
- Veranderd: `DigOut` (zoekt en hakt een weg naar open ruimte; vanuit `FlyRoute` en `Brain`), `Dig.builtId/NATURAL`, `Mine` loopt in de nether niet verder dan 6 blokken, een ader bevat geen al geprobeerde ores meer.
- Getest: bouw en controles (holte, lava erboven, nergens veilig, al buiten).
- Nog in het spel testen: uit een holte in de nether komen (logregels UITGANG), moss halen.

## 2026-12-24 0.15.25.1

- Veranderd: `Resources.Dig` zoekt hooguit één keer per seconde voordat hij opgeeft.
- Getest: bouw en controles.
- Nog in het spel testen: moss_block afgraven op een bekende plek.

## 2026-12-24 0.15.25

- Gezien op 0.15.23: quartz 16 per minuut; bij "mikken" was de aanvalstoets maar 58% van de tijd ingedrukt. Twee pauzes van 13 en 17 s: vizier 1 graad naast de rand van het blok.
- Veranderd: `Mine` met één robuust mikpunt (`aimUse`, 0,2 graad), `steep`, `relocating`, `noThrough`; `Dig` met opbrengst per minuut (`poor`), aders eerst en vuur per ore.
- Getest: bouw en controles.
- Nog in het spel testen: quartz per minuut en het aandeel van de aanvalstoets vergelijken.

## 2026-12-24 0.15.24.1

- Veranderd: `Gather.totalFor` (ontbrekend, tussenproduct of toObtain, het grootste).
- Getest: bouw en controles.
- Nog in het spel testen: logregel "totaal zelf halen" voor moss_block, ice en quartz.

## 2026-12-24 0.15.24

- Veranderd: `Plan.quickCollect`; `Plan.Maak` zonder craftstappen stopt na het ophalen.
- Getest: bouw en controles.
- Nog in het spel testen: "verzamel 200 clay_ball" (meer dan er in de kisten ligt), clay per minuut noteren.

## 2026-12-24 0.15.23

- Veranderd: `Brain.Yield` (voortgang per taak), `Seq/Optional.unstick`, `Mine` gaat van zweven naar vaste grond en laat een blok los waar hij te lang op slaat.
- Getest: bouw en controles (ook 40 s en 90 s zonder opbrengst).
- Nog in het spel testen: clay in een rivier; zoek in het log op VOORTGANG en "zwevend gaat te traag".

## 2026-12-24 0.15.22

- Veranderd: `Skills.diver`, `Mine.wet` (clay, Respiration), `Mine.flyTo` voor drops, `Dig.ok`, `Brain.needAir`. Voorheen zwom hij al na 2 s onder water omhoog en sloeg `Dig` clay naast water over.
- Getest: bouw en controles.
- Nog in het spel testen: clay in een rivier (diepte 2 tot 5), lucht en drops in de gaten houden.

## 2026-12-24 0.15.21

- Gezien op 0.15.20: quartz 154 s, 0 ore; `Mine` wilde steeds lopen naar een plek terwijl de ore al binnen bereik zat.
- Veranderd: `Mine.through` (blok ervoor weghakken, regels van `Dig`), `Mine.toSpot/spotFor` (plek met zicht, via `FlyRoute`), `Walk.quick`, `pickup` laat onbereikbare spullen liggen, `Open.FAILS`, `Sleep` vliegt, `Brain.dry`.
- Getest: bouw en controles.
- Nog in het spel testen: moss of dirt in de overworld, dan quartz bij een plek zonder lava; daarna slapen.

## 2026-12-24 0.15.20.1

- Veranderd: `Gather` telt het totaal voor zelf halen met `toObtain(all)` in plaats van `all.missing()`.
- Getest: bouw en controles.
- Nog in het spel testen: één netherreis voor alle quartz van de schematic.

## 2026-12-24 0.15.20

- Gemeten in het log van die ochtend: 42% van de opdrachttijd stond hij stil (vooral smelter, vastzittend vliegen, bows kopen, zand en dirt).
- Veranderd: `MachineSmelt.defer/collect` en `Gather.smelting`, `Gather.order`, zelf halen voor de hele lijst ook in de overworld, `Trade.seller` en `OFFERS` met items, `Mine` na 2 s stil naar `later`, `Brain` eerst opnieuw en dan pas het taalmodel, TIJD-regel per opdracht.
- Getest: bouw en controles (418).
- Nog in het spel testen: een lijst met glass plus iets anders (gaat hij door en haalt hij het glass later op?), zand halen, bows kopen; daarna de TIJD-regel vergelijken.

## 2026-12-24 0.15.19

- Veranderd: `Brain.safeMove` na elke tik over de ingedrukte toetsen (vangt ook wat buiten de routeplanner om beweegt: `Walk`, `Follow`, `Unstuck`, `Rise`, `Assume`, `UseSpot`, `Mine` en de lokale koppeling); `Hands.pressRaw` weigert vliegen uit te zetten zonder grond; `Plug` niet meer zwevend.
- Getest: bouw en controles.
- Nog in het spel testen: gewoon lopen en minen in de overworld zonder valse "deze stap eindigt in lava"; daarna de nether.

## 2026-12-24 0.15.17

- Veranderd: `Land.floor` (landen alleen boven veilige grond), `Skills.shore/landGrade/toGround`, `Walk` begint niet in de lucht, `Brain.strictLand`, `Dig.footing/overLava`. Bevat 0.15.16.1.
- Getest: bouw en controles.
- Nog in het spel testen: landen en lopen vanuit de lucht in de overworld; daarna quartz op een plek zonder lava in de buurt.

## 2026-12-24 0.15.16.1

- Veranderd: `mine_erts` met een ander item dan diamond/lapis wordt `Plan.Maak`; `Plan.Maak quartz` loopt via `Gather`.
- Getest: bouw en controles (nieuwe controle: mine_erts quartz).
- Nog in het spel testen: "verzamel 900 quartz" via de netherreis.

## 2026-12-24 0.15.16

- Veranderd: `FlyRoute` zonder route nooit rechtdoor (`noRoute`), `acrossRoof`, `near` met een half dicht doel.
- Getest: bouw en controles.
- Nog in het spel testen: alles van 0.15.15 en 0.15.16 (laag plafond, randen, stijgen, onbereikbaar doel).

## 2026-12-24 0.15.15

- Veranderd: `Fly.onLine`, `roomToLine` en `detour` (rechte vluchten buiten de planner om); `WorldMap` met bredere marge en een voorkeur voor ruimte rondom.
- Getest: bouw en controles.
- Nog in het spel testen: vliegen op een plek met een laag plafond en randen (niet boven lava), en een stijgende route.

## 2026-12-24 0.15.14

- Veranderd: `Resources.own` (diamonds, lapis, ancient debris) mag met zelfgraven uit. Bevat 0.15.13.1.
- Getest: bouw en controles.
- Nog in het spel testen: de gear-opdracht vanaf Depth Strider 3 tot en met netherite.

## 2026-12-24 0.15.13.1

- Veranderd: `Gather.emptySource` (lege shulkers ook uit doelkisten); `Resources` geen netherreis zonder `digAllowed`.
- Getest: bouw en controles.
- Nog in het spel testen: inpakken met lege shulkers uit de kist materials. Open: ontbrekend item blokkeert inpakken van klare items; breek_blok raapt shulker niet op; smelter bleef op 8/9.

## 2026-12-24 0.15.13

- Veranderd: `Fly` is klaar als hij binnen .45 blok van het punt stilhangt (de toetsen deden daar niets meer, 5 s per punt).
- Getest: bouw en controles. 0.15.12 in de overworld: 0 chunks ontbreken na 10 s, nieuwe chunk er hooguit 72 ms over, 215 blokken in 9 s, omleggen zonder stops.
- Nog in het spel testen: korte vlucht in de nether; blok voor blok zonder pauzes.

## 2026-12-24 0.15.12

- Veranderd: `WorldMap.tick/collect` (wachtrij, nieuwe chunks eerst, 8 ms per tik zolang er iets ontbreekt), `WorldMap.current`, `FlyRoute.smooth` toetst de hele rest van de route (`allClear`).
- Getest: bouw en controles.
- Nog in het spel testen: de KAART-regels met ontbrekende chunks en de traagste tijd tijdens een snelle vlucht; haperingen in de FPS.

## 2026-12-24 0.15.11

- Veranderd: `Brain.burningAbove` start ook de lava-ontsnapping; `WorldMap.dimOf` (netherkaart laadde nooit na een herstart).
- Getest: bouw en controles. 0.15.8 deed het goed in een testvlucht in de overworld.
- Nog in het spel testen: bij het starten "KAART minecraft:the_nether: ... stukken geladen"; vliegen in de nether.

## 2026-12-24 0.15.10

- Veranderd: `Fly.lookAhead` (minstens 8 blokken) voor `Fly` en `Follow`; controle in de richting van de vaart; inhouden voor niet geladen chunks.
- Getest: bouw en controles.
- Nog in het spel testen: vliegen in de nether langs een lavafall.

## 2026-12-24 0.15.9

- Veranderd: `Brain.lavaEscape` herschreven (`WorldMap.shore`, pas klaar op land); `Brain.lavaFloor` na elke taakstap; `fallCatch` direct boven lava.
- Getest: bouw en controles.
- Nog in het spel testen: ontsnappen uit lava. Niet expres in lava gaan om dit te testen.

## 2026-12-24 0.15.8

- Veranderd: `Skills.Whereabouts` (ineens verplaatst) en `offLine` in `FlyRoute`; `Walk` maakt een nieuw pad als hij verplaatst of van zijn pad af is.
- Getest: bouw en controles.
- Nog in het spel testen: een lange vlucht zonder valse "ineens verplaatst" in het log, en een echte rubber-band.

## 2026-12-24 0.15.7

- Veranderd: `WorldMap.ABOVE_LAVA` = 5 overal gelijk (`lavaGap` in kaart en `Fly.hotAhead`); `FlyRoute.smooth` plant vooruit en slaat punten over; `Fly.through` remt niet bij tussenpunten.
- Getest: bouw en controles.
- Nog in het spel testen: lange vlucht over een lavameer zonder stops.

## 2026-12-24 0.15.6

- Veranderd: `BlockChangeMixin` zet elke blokverandering meteen op `WorldMap` (`changed`/`set`); scannen met tijdslimiet en opnieuw bij een herladen chunk; `Follow` kijkt vooruit naar lava (`Fly.hotAhead`); `Pathfinder.besideDanger`; `Dig.stepsFor` hakt stappen samen (`batchEnd`), na een mislukte gang weer per stap. Bevat 0.15.5.3.
- Getest: bouw en controles.
- Nog in het spel testen: alles hierboven, vooral de mixin bij het opstarten en de gang in de nether.

## 2026-12-24 0.15.5.3

- Veranderd: `Plan.Pak` kreeg een optionele `plek`; `Skills.Open` stapt opzij als hij op de kist staat.
- Getest: bouw en controles.
- Nog in het spel testen: haal_uit_kist met plek; kist openen als hij erop staat. Open: na een geslaagd herstelplan voert hij de oorspronkelijke stap nog eens uit.

## 2026-12-24 0.15.5.2

- Veranderd: `MachineSmelt.clearOut` (uitvoerkist met 1500+ andere items eerst leeghalen en wegleggen); `stashTask` zet bij de basis een dubbelkist (`doubleSide`), maakt kisten zo nodig.
- Getest: bouw en controles.
- Nog in het spel testen: leeghalen van de uitvoerkist, dubbelkist neerzetten bij de basis.

## 2026-12-24 0.15.5.1

- Veranderd: `Recipes.smeltable` (vanilla smeltrecepten); `Machine.smelts` vereist dat; `Skills.Chest.putGuard` weigert niet-smeltbare items in een invoerkist; `Brain.label` geeft machinekisten de rol invoer/uitvoer zodat `Store` ze overslaat.
- Getest: bouw en controles (nieuwe controle: powered rail niet, quartz block wel).
- Nog in het spel testen: wegleggen bij de smelter, smooth quartz via de smelter.

## 2026-12-24 · BEZIG · 0.15.5 kaart tot de render distance

- **Door** Claude
- **Oorzaak van de nether-boom (0.15.1)** Het plannen duurde langer dan 4 s en daarna vloog hij blind rechtdoor ("plannen duurde te lang, rechtdoor"), steeds opnieuw. Opgelost met 0.15.3 (proefvlucht) en 0.15.4 (binnen 1 s, deelroutes).
- **Wat veranderde** `WorldMap.tick` tot de render distance en de hele hoogte, bewaren op de achtergrond, `FlyRoute` en `Unstuck` ook omlaag.
- **Getest** `java Build.java`. Nog niet in het spel.

## 2026-12-24 0.15.4.1

- Veranderd: haal_uit_kist zocht alleen binnen 256 blokken in de huidige dimensie ("Ik weet geen kist met nether_bricks" terwijl de kist bekend was). Nu tot 4000 blokken met eerst een vlucht erheen; andere dimensie wordt gemeld.
- Getest: bouw en controles.
- Nog in het spel testen: nether bricks ophalen uit de verre nether-voorraad.

## 2026-12-24 · BEZIG · 0.15.4 route binnen 1 seconde

- **Door** Claude
- **Wat veranderde** `WorldMap.plan`: elke cel één keer nakijken, `PLAN_MS`, deelroutes; `FlyRoute` plant verder aan het eind van een deelroute.
- **Getest** `java Build.java`: 400 blocks door een nagemaakt bos in ongeveer 0,2 s. Nog niet in het spel.

## 2026-12-24 · BEZIG · 0.15.3 proefvlucht met de echte hitbox

- **Door** Claude
- **Aanleiding** timon zag de bot in de nether lang tegen een boom aan vliegen.
- **Wat veranderde** `WorldMap.clear` rekent met de lichaamsbreedte; `FlyRoute.bodyFree` toetst de volgende 8 blocks met `noCollision`; botsen = opnieuw plannen; `Follow` laat los bij botsen.
- **Getest** `java Build.java`. Nog niet in het spel.
- **Nog open** Bloktype en vorm ook bewaren voor stukken die niet geladen zijn; `Dig` en `Mine` via dezelfde proefvlucht.

## 2026-12-24 · BEZIG · 0.15.2 kaart en korte vliegroutes

- **Door** Claude
- **Aanleiding** timon wil dat de wereld zo is ingekaart dat de bot altijd weet welk blok waar is.
- **Wat veranderde** `WorldMap` (water, sneller verversen, `near`), `FlyRoute.near`, `Walk` plant het korte stukje pas bij het begin. Kaartbestand: negatief aantal = nieuw formaat met water; oude bestanden blijven leesbaar.
- **Getest** `java Build.java`. Nog niet in het spel.
- **Nog open** `Dig`, `Follow` en de tussenstukken in `Mine` gebruiken de kaart nog niet.

## 2026-12-24 · BEZIG · 0.15.1 water en ronddraaiende camera

- **Door** Claude
- **Aanleiding** timon zag de bot vastzitten in water met een camera die snel ronddraaide. Log: van de kant gelopen, padpunten voorbijgeschoten, 230 graden draaien in 1,5 s.
- **Wat veranderde** `Pathfinder` (water in is duur), `Walk` (voorbij een punt = volgende, niet draaien in de lucht, `toShore`), `Unstuck` (eerst richten, horizontaal klaar). 0.14.2 van de pumpkin-branch erbij.
- **Getest** `java Build.java`. Nog niet in het spel.

## 2026-12-24 · BEZIG · 0.15.0 altijd alle gevraagde enchants

- **Door** Claude
- **Aanleiding** timon: altijd alle enchants die hij vraagt, met extra diamond gear; op de chestplate gewoon Protection 4.
- **Wat veranderde** `Gear.lacks`, `hopeless`, `completes`; `GearSet.missing` als poort vóór netherite; geen tijdslimiet meer op het enchanten; Thorns bij `NEVER`.
- **Getest** `java Build.java`. Nog niet in het spel.
- **Nog testen in het spel** Boots met Depth Strider 3 afmaken, daarna de nether-reis en netherite.

## 2026-12-24 · KLAAR · 0.14.2 nether-items als laatste, verder van de base

- **Door** Claude (thread pumpkin-materialen)
- **Aanleiding** Test met 0.14.1. De comparator kwam alfabetisch voor de overworld-items en ging voor 9 quartz naar de nether. Dirt groef hij op ongeveer 50 blocks van base1.
- **Wat veranderde**
  - `Gather.laterFirst` zet items achteraan waarvoor `netherish` geldt (quartz, comparator, observer, nether bricks, warped, crimson, soul).
  - De log toont het nether-totaal.
  - `Dig.nearBase`: 80 blocks.
- **Getest** `java Build.java`.

## 2026-12-24 · KLAAR · 0.14.1 overworld-doelen in de nether, quartz in één reis

- **Door** Claude (thread pumpkin-materialen)
- **Aanleiding** Test met 0.14.0. "ga naar" met de coördinaten van base1 vanuit de nether: een vlucht van 1300 blocks. Hij ging naar de nether voor 36 quartz voor één item. `Trade` telde de emeralds in het betaalvak niet mee.
- **Wat veranderde**
  - `Brain.overworldOnly`: een plek met die naam in de overworld, of een kist of plek binnen 16 blocks daar en niets hier → `failing`.
  - `Gather`: bij een nether-materiaal is het aantal = wat het hele plan van de resterende items mist (`Crafting.plan`), tot de ruimte vol is.
  - `Trade`: de betaalvakken en de cursor tellen mee.
- **Getest** `java Build.java`.
- **Nog open** De smelter haalde 9 van 18 smooth quartz eruit en zag de rest als ontbrekend. Sell meldt soms ten onrechte "geen meer".

## 2026-12-24 · KLAAR · 0.14.0 schematicnaam, kopen zonder emeralds

- **Door** Claude (thread pumpkin-materialen)
- **Aanleiding** Test van 0.13.5: "van de schematic NAAM" gaf naam "de", en daarna de geselecteerde schematic (17.422 items). "koop 10 bow" bleef villagers langslopen zonder emeralds. Spawn eggs stonden nog in het overzicht.
- **Wat veranderde** `Plan.materials` slaat stopwoorden over en zoekt dan verder naar "schematic NAAM". `Brain` filtert met `Gather.notMaterial` ook in de melding. `Trade` stopt bij 0 emeralds.
- **Getest** `java Build.java` (395 controles, nieuwe controle voor de naam).

## 2026-12-24 · BEZIG · 0.13.6 laatste iron verkopen

- **Door** Claude
- **Aanleiding** Met 0.13.5 kocht de bot zelf bookshelves, Protection 4 en Mending; vier diamond stukken met Mending zijn klaar. Depth Strider 3 lukte niet door te weinig emeralds, terwijl er nog 39 iron was.
- **Wat veranderde** `Sell.have` en `Trade` tellen de ruilvakken mee; `GearSet` doet één extra ronde als er een enchant mist.
- **Getest** `java Build.java`. Nog niet in het spel.
- **Nog testen in het spel** Depth Strider 3 kopen, daarna de nether-reis voor 14 ancient debris en de stap naar netherite.

## 2026-12-24 · BEZIG · 0.13.5 veiliger en vlotter inkopen

- **Door** Claude
- **Aanleiding** Met 0.13.4 lukten ruimte maken, books uit chests en iron verkopen (192 iron, 48 emeralds). Daarna bleven toetsen hangen in de hal, zocht hij bookshelves bij toolsmiths en vloog hij richting een chest naast lava.
- **Wat veranderde** `Memory.heet` en `Brain.takeOk`, `Walk.stop`, `Trade` (bookshelf), `Station.reach` (vakken vrijhouden), `Gear.shop`.
- **Getest** `java Build.java`. Nog niet in het spel.

## 2026-12-24 · BEZIG · 0.13.4 inkopen voor een set

- **Door** Claude
- **Aanleiding** Met 0.13.3 werkte de farmplek, maar het inkopen mislukte door een volle inventory en te weinig gewone books. Hij wilde daarna zonder Mending door naar netherite.
- **Wat veranderde** `Gear.shop` (volgorde, books uit kisten, bookshelves), `GearSet` stopt zonder Mending, `Brain.chestsWith`.
- **Getest** `java Build.java`. Nog niet in het spel.

## 2026-12-24 · BEZIG · 0.13.3 terug op de farmplek

- **Door** Claude
- **Aanleiding** Met 0.13.2 werkte de weg van de farmplek naar de table, grindstone en anvil, maar terug op de plek bleef hij 30 s heen en weer schuiven. `verder` ging ook onnodig 24 diamonds minen.
- **Wat veranderde** `Assume.face`, `Go.outside`, `spare` in `GearSet`, ruimte maken voor het minen, `Deep` stopt als de inventory vol is.
- **Getest** `java Build.java`. Nog niet in het spel.

## 2026-12-24 · BEZIG · 0.13.2 uit de nis in de xp farm

- **Door** Claude
- **Aanleiding** Eerste `maak een extra armor set` op Stonehaven (0.13.1): diamonds minen (275 s), craften en de eerste enchants lukten, daarna kwam hij niet van de farmplek bij de chest en de table.
- **Wat veranderde** `Rise.of` en `Assume.finePath` (hitbox-marges), `Brain.known` (alleen overworld en `takeOk`), volgorde in `Unwear`.
- **Getest** `java Build.java`. In het spel werkten in 0.13.0 en 0.13.1: 5 diamonds minen, 117 lapis minen en het einde van een route.
- **Nog testen in het spel** De set afmaken met `verder`.

## 2026-12-24 · BEZIG · 0.13.1 rondjes aan het eind van een route

- **Door** Claude
- **Aanleiding** Gezien in het spel met 0.13.0: `Skills.Follow` cirkelde een minuut om het laatste routepunt.
- **Wat veranderde** Langzaam aanvliegen bij het laatste punt; vooruitgang telt als dichterbij komen.
- **Getest** `java Build.java`. Nog niet in het spel.

## 2026-12-24 · BEZIG · 0.13.0 mijntrap gerepareerd

- **Door** Claude
- **Aanleiding** Eerste test van `mine 5 diamonds` op Stonehaven (0.11.1): vast op y 6 in een lus van `Toss`, en hij bleef boven aan de trap staan.
- **Wat veranderde** `Dig.strip` geeft nu een pad dat via `stepsFor` stap voor stap gaat; `Toss` gooit ook schuin omhoog; wachttijd na mislukken; `Dig.away`; `Defend` wisselt opnieuw naar het wapen. Samengevoegd met 0.12.0.
- **Getest** `java Build.java`. Een plek zoeken, terug omhoog door de gang en terugvliegen werkten in het spel.
- **Nog testen in het spel** `mine 5 diamonds`, `mine 32 lapis`, daarna een extra armor set.

## 2026-12-24 · KLAAR · 0.12.0 pumpkin: geen spawn eggs, bows kopen

- **Door** Claude (thread pumpkin-materialen)
- **Aanleiding** timon wil vanmiddag alle materialen voor Pumpkin_Dispensing_Variant, en straks alles met één @ai-opdracht. De lijst telde 25 wither_skeleton_spawn_egg en soul_fire mee. Voor 10 dispensers ontbreekt string en er is geen spider farm.
- **Wat veranderde**
  - `Gather.notMaterial` filtert spawn eggs, fire, soul_fire, air, water, lava en bubble_column uit de lijst.
  - `Gather`: een dispenser met string die ontbreekt → `Trade.item(bow)` bij de villager-hal (plek met villager/trading/handel/librarian in de naam), als er emeralds zijn.
- **Getest** `java Build.java`.
- **Nog open voor één opdracht** nether-voorraad in één reis (een neergezette shulker meenemen), moss met bone meal, powder snow met een bucket, emeralds zelf verdienen met iron voordat hij koopt, en de lege shulkers die hij niet ziet ("Ik ken er 0 lege").

## 2026-12-24 · BEZIG · 0.11.4 geen Knockback

- **Door** Claude
- **Wat veranderde** `Gear.NEVER` (Fire Aspect, Knockback, curses) en `Gear.reroll`: netherite stukken en stukken met Mending gaan nooit door de grindstone.
- **Getest** `java Build.java`. Nog niet in het spel.

## 2026-12-24 · BEZIG · 0.11.3 reservestukken en alle enchants

- **Door** Claude
- **Aanleiding** timon: extra diamond gear, enchanten op de table, rerollen met de grindstone, combineren op het anvil, Mending na alle enchants, dan pas netherite.
- **Wat veranderde** `Gear.tick`: stukken enchanten → `donors` (hooguit 3 rolls per stuk) → `shop` → `donors` (tot 8) → `books` → Mending. `WANT` bevat nu alle doelen. `REPAIR_COST` 31 is de grens voor alles behalve Mending. `GearSet` mint ook diamonds voor de reservestukken.
- **Getest** `java Build.java`. Nog niet in het spel.

## 2026-12-24 · BEZIG · 0.11.2 samengevoegd met 0.10.12

- **Door** Claude
- **Wat veranderde** `claude/webinterface` (0.10.12) samengevoegd in `claude/project-thread-qzddmf`. Vanaf hier verder op die branch; de pumpkin schematic gebruikt 0.12.x.
- **Getest** `java Build.java`.

## 2026-12-24 · BEZIG · 0.11.1 zelf minen, eigen gear thuis

- **Door** Claude
- **Aanleiding** timon: "zorg dat hij ook diamonds en lapis kan mijnen". En timons eigen netherite gear mag niet verloren gaan in de nether.
- **Wat veranderde**
  - `Resources.Deep`: mijnreis in de overworld, met `Dig` in diepe stand (`lo/hi/level`). Mag ook als zelfgraven uit staat, want hij blijft 110 blocks van alles wat hij kent. `Plan.Mijn`, `Plan.mineOrder`.
  - `GearSet`: diamonds minen bij tekort; volgorde bij een extra set is nu diamond stukken, dan eigen gear in een kist (`prepareTrip`), debris, eigen gear terug (`ownBack`), netherite. De kisten staan in `gearorder.json`.
  - `Brain.tick` haalt een TitleScreen over een levende wereld weg.
- **Getest** `java Build.java`. Nog niet in het spel.
- **Nog testen in het spel** eerst `mine 5 diamonds`, dan het wegleggen en terugpakken van de eigen gear, dan pas de nether.

## 2026-12-24 · BEZIG · 0.11.0 hele gear sets met één opdracht

- **Door** Claude
- **Aanleiding** timon: een netherite set duurde 5 uur met Claude erbij. Het moet binnen 2 uur en rechtstreeks via de bot. Begin met extra armor sets, later de materialen voor schematics.
- **Wat veranderde**
  - `GearSet` (nieuw) + `Plan.GearSet` + `Plan.gearOrder(tekst)`: per set debris → templates → `Gear` → `Gear.Netherite` → afleveren (`Brain.gearStore`). Stand in `aispeler/gearorder.json`; "verder" leest die. Regels `TIJD` in het logboek per stap.
  - `Gear` werkt in rondes: alles enchanten, alle books kopen, alles op het anvil. `only` bepaalt welke stukken bij de set horen (bij een extra set niet de eigen stukken).
  - `Gear.Netherite` maakt ingots in één keer, met brandstof en furnace vooraf, en stopt met een reden als iets op is.
  - `Brain.emeraldsTask`, `Skills.Rise` (uit een nis omhoog), `Smelt` legt niets in zonder brandstof, `TunnelTo` gooit puin weg.
- **Getest** `java Build.java`. Nog niet in het spel.
- **Nog testen in het spel** één extra armor set van begin tot eind, met de tijd per stap; `Rise` in de xp farm.
- **Nog open** diamonds zelf minen; dezelfde aanpak voor materialen van schematics.

## 2026-12-24 · KLAAR · 0.10.12 bekende chunks, items kopen

- **Door** Claude
- **Aanleiding** Pumpkin-materialen voor vanmiddag. Sand, dirt, clay en ice mislukten gisteren binnen 0,1 s: hij zocht alleen in de box, terwijl hij 77 sand-chunks kende. Bows voor de dispensers moeten bij de fletcher gekocht worden.
- **Wat veranderde**
  - `Resources.Seek.of`: zonder genoemde plek, en als zelf graven aanstaat, kiest hij de dichtstbijzijnde `Memory.Chunk` met dat block als `ground` of in `ores`. Die chunk ligt op minstens 32 blocks van mij, op meer dan 64 blocks van een bekende kist, en binnen 2000 blocks.
  - `Stations.Trade.item(id, n, hall)`: elke villager met een beroep, en hij logt de prijs. Opdracht `koop n item` (zonder level).
- **Getest** `java Build.java`.
- **Nog testen in het spel** sand en dirt halen buiten de box, en bows kopen.

## 2026-12-24 · KLAAR · 0.10.11 verkopen, kopen, samenvoegen vanaf 0

- **Door** Claude
- **Aanleiding** timon wil emeralds door iron te ruilen. Voor Sweeping Edge op het sword moeten eerst twee books van level 2 samen, want het sword heeft al 5 anvil-beurten gehad.
- **Wat veranderde**
  - `Stations.Sell`: elke villager behalve librarian, none en nitwit. Hij zoekt een ruil met cost A = het item (≤ 10), zonder cost B, met als resultaat emerald. Dan shift-klik op het resultaat. Opdracht `verkoop N item` (N = emeralds), `Plan.Verkoop`.
  - Opdracht `koop n enchant level` gebruikt `Trade` (`Plan.Koop`).
  - `Books`: voegt samen als het samengevoegde book meer oplevert dan elk book los, ook als het stuk de enchant nog niet heeft. Het nodige level is `REPAIR_COST` van stuk + book + 8 (max 39).
- **Getest** `java Build.java`.
- **Nog testen in het spel** verkopen bij de toolsmiths en armorers in de hal.

## 2026-12-24 · KLAAR · 0.10.10 books samenvoegen

- **Door** Claude
- **Aanleiding** Sharpness 5 was binnen bereik: het sword had Sharpness 4, en er lagen de books [sharpness 3] en [fortune 2, sharpness 3]. Samenvoegen ging alleen bij books met één enchant.
- **Wat veranderde**
  - `Books` fase 1 voegt samen als een stuk precies level + 1 heeft, en als het samengevoegde book meer oplevert dan elk book los (`gain(kind, have, add)` op maps).
  - Het book met de minste enchants komt links.
  - "weggooien"-fails worden gewist na een gelukte "levels halen".
- **Getest** `java Build.java`.
- **Nog open** "kort vliegen" vanaf de farm-plek vliegt recht omhoog tegen het plafond.

## 2026-12-24 · KLAAR · 0.10.9 landen voor de plek

- **Door** Claude
- **Aanleiding** Gevonden door de test: zwevend is y 0,02 hoger, dus het hoofd raakt het plafond boven de doorgang. Staand past hij erdoor.
- **Wat veranderde**
  - `Assume`: vliegt hij nog binnen 0,6 van de hoogte, dan sneak tot hij op de grond staat (max 2 s). Daarna `Land`, hooguit 3 keer.
  - `finePath` gebruikt de hitbox op spot.y.
- **Getest** `java Build.java`.

## 2026-12-24 · KLAAR · 0.10.8 fijn pad naar de plek

- **Door** Claude
- **Aanleiding** Test van 0.10.7: `Assume` mislukte 6x. Het lichaam bleef ook in as-modus aan een hekpaal haken.
- **Wat veranderde** `Assume.finePath()`: een BFS over een raster van 0,1 block (±3 blocks rond de plek) met `level.noCollision` voor de echte hitbox. Hij volgt alleen de knikken, met sneak. Lukt het niet, dan valt hij terug op de as-modus.
- **Getest** `java Build.java`.
- **Nog testen in het spel** van de nis naar de plek zonder script.

## 2026-12-24 · KLAAR · 0.10.7 ophalen met volle inventory

- **Door** Claude
- **Aanleiding** Test: "lapis halen" met een volle inventory liep eindeloos door ("Niets gepakt" telde als gelukt). Gooien in het gat onder de nis kaatste terug.
- **Wat veranderde**
  - `Books`: als er iets gehaald moet worden en minder dan 2 vakken vrij zijn, eerst `Toss(2, drop)`. "books halen" en "lapis halen" zonder toename tellen als mislukt.
  - `Toss`: zoekt een richting met 2,5 block vrij (achter, opzij, voor). Is er geen, dan mislukt het.
- **Getest** `java Build.java`.

## 2026-12-24 · KLAAR · 0.10.6 kort vliegen zonder looppad

- **Door** Claude
- **Aanleiding** Test van 0.10.4: vanaf de farm-plek gaf het zoeken naar een pad naar de table en het anvil steeds "geen pad". Daardoor mislukte enchanten 4 keer.
- **Wat veranderde**
  - `Walk`: geen pad, doel < 12 blocks en `Fly.canFly`? Dan zoekt `hopCell()` een vrije cel van 2 hoog binnen `within` en vliegt hij erheen (`Fly.to` precise .3), hooguit 2 keer.
  - `Books`: als een anvil-stap mislukt op "pad", markeert hij die niet als bad (hooguit 4 keer).
- **Getest** `java Build.java`.
- **Nog testen in het spel** van de plek naar de table en het anvil.

## 2026-12-24 · KLAAR · 0.10.5 na het slapen te voet terug

- **Door** Claude
- **Aanleiding** Test: na het slapen in een villager-huisje zette hij vliegen aan en duwde hij tegen het plafond tot alle pogingen mislukten.
- **Wat veranderde** Vóór `Sleep` zet hij een `Walk` op de stapel, naar de grond onder de plek waar hij stond.
- **Getest** `java Build.java`.

## 2026-12-24 · KLAAR · 0.10.4 val in de xp farm voorkomen

- **Door** Claude
- **Aanleiding** Test van 0.10.2. `Assume.gap()` koos een kolom zonder bodem en hij liep erin: een val van ongeveer 115 blocks in zee. Daarna telde `Assume` als klaar (alleen horizontaal gemeten), en "levels halen" wachtte door tot de noodstop voor lucht.
- **Wat veranderde**
  - `gap()`: hij zoekt van boven naar beneden het landingspunt. Dat moet binnen 0.6 van spot.y liggen, zonder vloeistof.
  - Omlaag gaat alleen vliegend (`Fly.to` om vliegen aan te zetten) en met sneak boven het midden.
  - `Assume` is klaar als |y - spot.y| ≤ 0.6, en mislukt als hij lager staat.
  - `Repair` mislukt meteen bij > 1.5 van de spot of in water.
  - `Brain.fallCatch`: bij vy < -0.8 met > 6 lucht eronder zet hij vliegen aan met de vliegtoets.
  - Onder water tijdens een niet-watertaak: omhoog bij lucht < max - 40.
- **Getest** `java Build.java`.
- **Nog testen in het spel** van de trapdoor naar de plek; een val (vliegen gaat aan).

## 2026-12-24 · KLAAR · 0.10.3 shulker altijd terug

- **Door** Claude
- **Aanleiding** "books halen" uit een shulker eindigde met "Inventaris vol" (OPSLAG_NODIG). `OnFail` ruimde alleen bij MISLUKT op, dus de shulker bleef in de inventory.
- **Wat veranderde**
  - `OnFail` ruimt op bij elke afloop behalve BEZIG en KLAAR.
  - Lukt terugleggen niet, dan zet `fromShulker` de shulker neer op een vrije plek en meldt hij waar.
- **Getest** `java Build.java`.
- **Nog open** `leg_in_kist` stopt na één volle kist.

## 2026-12-24 · KLAAR · 0.10.2 trapdoor, bruikbare books, lapis

- **Door** Claude
- **Aanleiding** Test van 0.10.1. Hij stond op een dichte trapdoor boven de farm-plek, en 6x `Assume` mislukte. Een book met "efficiency 4, sharpness 3" werd overal geweigerd.
- **Wat veranderde**
  - `Assume`: als y hoger is dan plek + 0.6, zoekt `gap()` een open kolom binnen 2 blocks. Hij stuurt erheen en sneakt alleen als hij vliegt.
  - `Books.gain`: wat niet past (`applies`) of botst (`conflicts`), telt niet mee. Iets ongewensts dat wel past, geeft -1. Fase 1 sorteert op winst.
  - Lapis tot 64 bij het halen van plain books. `fails` voor "levels halen" wordt gewist na een gelukte poging.
- **Getest** `java Build.java` (365 controles).

## 2026-12-24 · KLAAR · 0.10.1 books: wegleggen bij de base, drops bij de table

- **Door** Claude
- **Aanleiding** Test van 0.9.98: eindeloos "books wegleggen" in een volle chest bij de farm, en een portie na 5 books door guardian-drops.
- **Wat veranderde**
  - `Books`: books die `useless` zijn gaan via `storeTask` weg zodra hij verder dan 128 blocks van de farm is. "Niets weggelegd" telt als mislukt (max 3).
  - `Toss` krijgt een eigen filter. `Books.drop` = puin + guardian-drops, alleen bij de table en tot net genoeg vrij.
  - Naar fase 1 bij 20 gemaakt, of bij level 20-29 met een nuttig book (`anyUseful` slaat mislukte combinaties over), of bij een volle inventory.
  - Het anvil haalt nu ook levels tot 48.
- **Getest** `java Build.java` (364 controles).
- **Nog testen in het spel** een hele ronde base → farm → base zonder hand-script.

## 2026-12-24 · KLAAR · 0.10.0 xp farm: zakken, op de plek, 48 levels

- **Door** Claude
- **Aanleiding** Test van 0.9.98 in de xp farm.
- **Wat veranderde**
  - `Walk`: vliegend in de lucht binnen 2.5 blocks van het doel → sneak tot hij staat.
  - `Assume`: 10 ticks zonder voortgang → één as tegelijk (z of x om en om).
  - `Books` haalt levels tot 48.
- **Getest** `java Build.java`.
- **Nog testen in het spel** van de hoek bij de tafel naar de kill-plek, zonder hand-script.

## 2026-12-24 · KLAAR · 0.9.99 loskomen alleen bij bewegen

- **Door** Claude
- **Aanleiding** Test: "druk_toets" op de xp-farm-plek gaf na 10 s `Unstuck`, en de camera draaide 150° weg.
- **Wat veranderde**
  - `Brain.boxed` telt alleen als er in de laatste 2 s een bewegingstoets vastgehouden werd (`Hands.moving`).
  - `Unstuck` draait aan het eind terug naar de kijkhoek van het begin.
- **Getest** `java Build.java`.

## 2026-12-24 · KLAAR · 0.9.98 zakken als landen niet lukt

- **Door** Claude
- **Aanleiding** Test van 0.9.96: na de tafel in de xp farm bleef `Walk` vliegend op y 162 hangen. Na 3 mislukte `Land`-pogingen deed hij niets.
- **Wat veranderde** `Walk`: in de lucht zonder pad en nog vliegend → sneak vasthouden, na 6 s mislukken.
- **Getest** `java Build.java`.
- **Nog testen in het spel** van de hoek bij de tafel naar de kill-plek.

## 2026-12-24 · KLAAR · 0.9.97 books in porties

- **Door** Claude
- **Aanleiding** Review van 0.9.96: enchanted books stapelen niet, dus met 63 books zou de inventory vollopen.
- **Wat veranderde**
  - `Books`: porties van 20, of eerder als er minder dan 4 vakken vrij zijn. Daarna het anvil.
  - Books die `useless` zijn gaan in een chest binnen 32 blocks. Wat in `KEEP` staat (Sharpness, Efficiency, Feather Falling, Sweeping Edge, Aqua Affinity) houdt hij.
  - `Plan.Boeken(alleenOpZetten)` met de opdracht "books op de gear".
- **Getest** `java Build.java`.

## 2026-12-24 · KLAAR · 0.9.96 books enchanten

- **Door** Claude
- **Aanleiding** Om 03:05 was de hele set netherite. Er is tijd over om dichter bij de lijst te komen (Feather Falling, Aqua Affinity, Sweeping Edge, Sharpness 5, Efficiency 5), zonder emeralds.
- **Wat veranderde**
  - `Gear.Books` met `Plan.Boeken`: books halen, `Enchant.onlyTop`, en levels met armor aan.
  - Anvil met `useful` (`OK` per soort stuk) en Sharpness-books samenvoegen.
  - `Anvil` controleert het resultaat (niets kwijt, iets erbij) en heeft `maxCost`.
  - `Unwear` gebruikt `throwStack`.
- **Getest** `java Build.java` (363 controles, met een nieuwe controle op `Books.OK`).
- **Nog testen in het spel** alles hiervan.

## 2026-12-24 · KLAAR · 0.9.95 NO_ROUTE alleen na echt zoeken

- **Door** Claude
- **Aanleiding** Test van 0.9.94, 25 van de 34 debris: naast gravel mislukte elke route na 1 stap, en alle debris kwamen in `NO_ROUTE`.
- **Wat veranderde**
  - `NO_ROUTE` pas bij meer dan 2000 bekeken stappen.
  - `TunnelTo` heeft max g 450 en 400.000 stappen.
  - `Toss` met `Hands.throwStack` (ContainerInput.THROW, knop 1), eerst achterom kijken, 10 vakken vrij.
- **Getest** `java Build.java`.

## 2026-12-24 · KLAAR · 0.9.94 niet stikken in gravel

- **Door** Claude
- **Aanleiding** Bij 24 van de 34 debris viel er in de gang gravel op zijn hoofd. Hij reageerde niet en zakte van 19 naar 6 levens; met de hand bevrijd.
- **Wat veranderde**
  - `Brain.unbury`: bij `isInWall` het beste gereedschap pakken en aanval vasthouden op het block waar het hoofd of de voeten in zitten. Dit gebeurt meteen na `lavaEscape`, met of zonder opdracht.
  - `diggable` en `Route.pass` weigeren een cel met een `FallingBlock` erboven.
- **Getest** `java Build.java`.
- **Nog testen in het spel** vrijhakken (komt hopelijk niet meer voor).

## 2026-12-24 · KLAAR · 0.9.93 gang-opdracht, niet wegvliegen

- **Door** Claude
- **Aanleiding** Review van 0.9.92: bij "geen veilige gang" gaf `TunnelTo` klaar terug, en dan vloog de volgende stap vanuit de gang langs lava. In de nether was er ook geen opdracht om alleen door een gang te gaan.
- **Wat veranderde**
  - `TunnelTo` mislukt met "Ik stop:" (geen herhaling, geen taalmodel).
  - `Plan.Gang` met de opdracht "door een gang naar x y z".
- **Getest** `java Build.java`.
- **Nog testen in het spel** gang naar het portaal.

## 2026-12-24 · KLAAR · 0.9.92 netherrack weg, gang terug

- **Door** Claude
- **Aanleiding** Test van 0.9.91: 34 stappen in 40 s, 9 van de 34 debris, zonder te herstarten. Wel liep de inventaris vol met netherrack, en de weg terug omhoog naar het portaal gaat langs lava.
- **Wat veranderde**
  - `Resources.Toss`: bij minder dan 4 vrije vakken weggooien, tot er 6 vrij zijn.
  - `TunnelTo`: A* (max g 260, 200.000 stappen) en `stepsFor`. `Nether` fase 2 gebruikt het als hij meer dan 8 blocks onder de aankomst zit.
- **Getest** `java Build.java`.
- **Nog testen in het spel** weggooien, en de gang terug naar het portaal.

## 2026-12-24 · KLAAR · 0.9.91 niet wachten op netherrack

- **Door** Claude
- **Aanleiding** Test van 0.9.90: stap voor stap graven werkt, 6 van de 34 debris. Na elke stap wachtte `Mine.pickup` tot 25 s op netherrack die hij niet kon pakken.
- **Wat veranderde**
  - `Mine.noPickup` voor gangstappen. `Mine.pickOnly` voor debris, hooguit 6 s, en dan geen `collect` onderweg.
  - `Dig.NO_ROUTE` blijft bewaard zolang het spel draait.
- **Getest** `java Build.java`.
- **Nog testen in het spel** doorgraven zonder te herstarten.

## 2026-12-24 · KLAAR · 0.9.90 eerst de gang, dan de debris

- **Door** Claude
- **Aanleiding** Test van 0.9.89: `Dig` maakte de debris-`Mine` en tikte die in dezelfde tick als de `steps`. Hij bleef staan met "lopen naar blok" naar de debris.
- **Wat veranderde**
  - Na het maken van de `Mine` meteen terug als er `steps` zijn.
  - `doing` komt uit `steps` of `route`.
  - `Later.doing` en `Later.unstick` geven door aan de taak erbinnen.
- **Getest** `java Build.java`.
- **Nog testen in het spel** de hele gang tot de debris.

## 2026-12-24 · KLAAR · 0.9.89 gang stap voor stap

- **Door** Claude
- **Aanleiding** Test van 0.9.88: de route werkt (23 stappen in 0,15 s), maar `Mine` zette onbereikbare cellen op "later" en ging door met diepere cellen ("geen pad").
- **Wat veranderde**
  - `Route.stepCells`: per stap een `Mine` van die cellen, en dan `Walk` naar `path[i]` (0,45).
  - Mislukt een stap, dan opnieuw rekenen (`reroutes`, 3 keer).
  - Ook `unstick` rekent opnieuw.
- **Getest** `java Build.java`.
- **Nog testen in het spel** de hele gang tot de debris.

## 2026-12-24 · KLAAR · 0.9.88 A* naar debris

- **Door** Claude
- **Aanleiding** Test van 0.9.87: veilig (geen lava, geen vuur), van y 38 naar y 30. Daarna "geen debris" terwijl hij er 17 veilig zag: de gangzoeker vanaf de debris stopte te vroeg, en `strip` vond geen 6 treden.
- **Wat veranderde**
  - `Dig.Route`: A* van mijn voeten naar een block naast de debris, verdeeld over tikken (`pending`), hooguit 40.000 stappen per debris, g ≤ 90.
  - `strip`: treden omlaag of rechtdoor, minstens 2 stappen.
- **Getest** `java Build.java`.
- **Nog testen in het spel** route en hakken naar de debris, en terug.

## 2026-12-24 · KLAAR · 0.9.87 begin vlakbij, nooit naast lava lopen

- **Door** Claude
- **Aanleiding** Test van 0.9.86: de trap werkt, maar hij stond 1,5 s in lava (levens 19-20). Hij liep naar een ver begin van een gang, raakte in brand, en vluchtte de lava in. Ook liep het spel 17 s vast.
- **Wat veranderde**
  - `reachableAir`: hooguit 6 stappen, en niets binnen 3 van lava of binnen 1 van vuur.
  - `World.danger` in de nether: ook naast lava of vuur.
  - Vluchten uit vuur kiest een veilige plek, of blijft staan.
  - `bfsTunnel` hooguit 3000 vakjes. `burnt` 5 in plaats van 10 blocks.
- **Getest** `java Build.java`.
- **Nog testen in het spel** debris graven vanuit de gang.

## 2026-12-24 · KLAAR · 0.9.86 gang te lopen

- **Door** Claude
- **Aanleiding** Test van 0.9.85: de trap begon, maar het onderste block stond eerst in de lijst, hij keek de verkeerde kant op, de gang was een schacht, en hij vloog in de gang.
- **Wat veranderde**
  - `strip` en `bfsTunnel` van boven naar beneden.
  - `bfsTunnel` alleen horizontale stappen met dy van -1 tot 1, en ruimte voor het hoofd.
  - `Mine`: mikken op het midden van het block bij een mikpunt vlak bij de ogen. `noFly` voor gangen.
  - `strip` begint niet in `built`.
- **Getest** `java Build.java`.
- **Nog testen in het spel** trap naar y 15 en de gang naar debris.

## 2026-12-24 · KLAAR · 0.9.85 bereikbare gang naar debris

- **Door** Claude
- **Aanleiding** Test van 0.9.84: hij zag 46 debris (geen anti-xray), maar de gang begon in een dichte holte. Hij hing en koos steeds dezelfde plek.
- **Wat veranderde**
  - `reachableAir` (flood fill van 48 blocks vanaf mijn voeten) voor het begin van de gang.
  - `strip` richt op de dichtstbijzijnde debris en begint op de grond.
  - `unstick` in `Dig`, `Nether`, `Gather` en `Netherite`: daar slaat hij een plek over.
  - Een mislukte `Mine` zet de plek bij `tried`.
- **Getest** `java Build.java`.
- **Nog testen in het spel** gang graven naar debris.

## 2026-12-24 · KLAAR · 0.9.84 debris: gang graven op y 15

- **Door** Claude
- **Aanleiding** Fase 2: "Geen vrijliggend ancient_debris gevonden" (0). Daarna stuurde het taalmodel hem naar een fortress en naar het lavameer. Ook nam hij templates en gold mee de nether in.
- **Wat veranderde**
  - `Dig.findDebris` met `bfsTunnel` (2 hoog, max 32, `diggable`: niet binnen 2 van lava).
  - `strip`: trap naar y 15 en 24 rechtdoor, veiligste richting.
  - Geen taalmodel-herstel in de nether.
  - `Netherite`: eerst debris (`Brain.known`), en waardevolle spullen in een chest binnen 32.
- **Getest** `java Build.java` (geen controle voor de gang zelf: BlockPos kan niet in de testklassen).
- **Nog testen in het spel** alles hiervan, met de lava-veiligheid voorop.

## 2026-12-24 · KLAAR · 0.9.83 kistgeheugen niet leeg, xp farm slaan

- **Door** Claude
- **Aanleiding** Test van 0.9.82:
  - Twee volle chests stonden als leeg in het geheugen.
  - "haal 42 levels" sloeg niet.
  - Hij hing op weg naar het bed.
  - Hij kon geen books meer krijgen.
- **Wat veranderde**
  - `remember`: alleen ChestMenu, ShulkerBoxMenu, HopperMenu of DispenserMenu met het juiste aantal vakken. "Leeg" na volle stand pas na 40 tikken.
  - `UseSpot` voor de xp farm gaat naar `Repair.levels`.
  - `Sleep`: na 10 s zonder vooruitgang doorgaan.
  - `Gear.extra`: books maken.
- **Getest** `java Build.java`.
- **Nog testen in het spel** chests die eerder als leeg in het geheugen stonden opnieuw openen.

## 2026-12-24 · KLAAR · 0.9.82 librarians onthouden, trap opnieuw

- **Door** Claude
- **Aanleiding** Test van 0.9.81: precies kopen werkt (5 Unbreaking 3 voor 78 emeralds). De trap in de hal mislukte 1 op de 3 keer, en dan sloeg hij alle extra's over ("geen librarian").
- **Wat veranderde**
  - `Trade.OFFERS` (per villager-UUID, zolang het spel draait).
  - Opnieuw naar de hal als hij er niet is (`reroutes`).
  - `Skills.leg`: terug naar het vorige punt en preciezer opnieuw.
  - Volgorde van de extra's naar belang.
- **Getest** `java Build.java`.
- **Nog testen in het spel** trap in de hal, librarians onthouden.

## 2026-12-24 · KLAAR · 0.9.81 één book per klik, alles in één ronde

- **Door** Claude
- **Aanleiding** Test van 0.9.80: Efficiency 4 voor de shovel werd gekocht, maar 3 keer (shift-klik). Per book ging hij heen en weer. Verder vulsel gegooid in de hal, eten mislukt met een chest in het richtkruis, een hopper als "kist", en "geen pad" naar het anvil vanaf de kill-plek.
- **Wat veranderde**
  - `Trade`: gewone klik op het resultaat, dan in een leeg vak.
  - `Gear.extras` en `extra`: eerst per (enchant, level) alle books kopen, dan alles op het anvil, met een anvil binnen 24 blocks als dat er is.
  - Geen vulsel als alles Mending heeft.
  - `Eat.opens`, en eten op voedingswaarde.
  - `Anvil.GOOD` (plek waar het lukte), na "geen pad" opnieuw proberen.
  - `chestNear` alleen voor chests en barrels.
- **Getest** `java Build.java`.
- **Nog testen in het spel** extra enchants in één ronde, één book per klik, eten bij een chest.

## 2026-12-24 · KLAAR · 0.9.80 extra enchants

- **Door** Claude
- **Aanleiding** timon wil alles fully enchanted, en ancient debris pas als laatste. Na 0.9.79 had elk stuk Mending, maar het meeste miste nog Unbreaking, en de shovel had niets anders.
- **Wat veranderde**
  - `Gear.WANT`, `nextExtra` en `extra`: book kopen met `Trade(ench, minLv, 1, hal)`, dan het anvil met dat book. Het stuk herkent hij aan zijn huidige enchants.
  - Na 2 mislukte pogingen slaat hij een enchant over.
  - Daarna trekt hij alles weer aan.
- **Getest** `java Build.java` (362 controles, met een nieuwe controle op `WANT`).
- **Nog testen in het spel** books kopen en op het anvil zetten.

## 2026-12-24 · KLAAR · 0.9.79 anvil dichterbij, books tellen

- **Door** Claude
- **Aanleiding** Test van 0.9.78: anvil bij de eerste poging goed (6 books op 6 stukken), en de route de hal in en uit ook. Vanaf de kill-plek kon hij het anvil niet openen, en hij ging met 6 Mending-books op zak toch nog books kopen.
- **Wat veranderde** `Anvil.reachAny`: na een mislukte Open loopt hij tot 1,3 blok van het anvil (maximaal 2 keer). `Gear.toBuy`: Mending-books die hij al heeft tellen mee.
- **Getest** `java Build.java`. Al getest in het spel: anvil, alle armor aan, en de route de hal in en uit (0.9.78).
- **Nog testen in het spel** anvil vanaf de kill-plek.

## 2026-12-24 · KLAAR · 0.9.78 ruilen netjes, naar buiten

- **Door** Claude
- **Aanleiding** Test van 0.9.77: de Mending-ruil werkte (6 books), en de route de hal in ook. Wel opende hij de verkeerde villager, kwam hij niet de hal uit, vloog hij voor vulsel naar base1 en legde hij rommel in een chest in de hal.
- **Wat veranderde**
  - `Trade`: `opened` komt uit het richtkruis bij het openen; klikken pas na 2 tikken op het doel.
  - `chainFor(skip)`: eerst naar buiten (omgekeerd, vanaf het dichtstbijzijnde punt), dan opnieuw kiezen.
  - `fetchTask(..., within)`: vulsel binnen 64 blocks. Rommel alleen binnen 16 blocks van de xp farm.
- **Getest** `java Build.java`. Al getest in het spel: Mending kopen en de route de hal in (0.9.77).

## 2026-12-24 · KLAAR · 0.9.77 verder via de ingang

- **Door** Claude
- **Aanleiding** Test van 0.9.75: vanaf de tafel sloeg hij de ingang over, en "Op de plek gaan staan" schoof 30 s heen en weer. Stand: 8 van 9 stukken enchanted.
- **Wat veranderde** `Skills.chainFor`: van binnen naar het eindpunt (binnen 4 blocks) gaat hij vanaf het dichtstbijzijnde punt. `levelsTask` reist eerst naar de spot en roept dan `Assume` aan.
- **Getest** `java Build.java`. In het spel nog testen.

## 2026-12-24 · KLAAR · 0.9.76 rommel in de kist

- **Door** Claude
- **Aanleiding** Test van 0.9.74: "ruimte maken" gooide 17 prismarine crystals weg en raapte ze meteen weer op, 3 keer per seconde.
- **Wat veranderde** `Brain.chestNear(r)`. `Gear.unwear` doet eerst `Skills.Chest(put, junk)` naar een kist binnen 10 blocks, met hooguit 2 pogingen. Bij het weggooien gaan de grootste stapels voor.
- **Getest** `java Build.java`. In het spel nog testen. Al getest in het spel (0.9.74): enchanten van helmet, chestplate en leggings.

## 2026-12-24 · KLAAR · 0.9.75 ingangen en ruilen

- **Door** Claude
- **Aanleiding** Test van 0.9.73: de librarian werd te vroeg afgewezen, hij bleef 45 s tegen een muur mikken, en de villager hall en de farmtafel waren niet te bereiken.
- **Wat veranderde**
  - `Skills.chains` en `chainFor`: ingang-ketens per naam zonder volgnummer. `Go` gebruikt ze naar binnen en naar buiten, met `Fly.precise` 0,2/0,3. `levelsTask` gebruikt gewoon `travel`.
  - `Stations.Trade`: minimaal 10 checks (1,5 s) wachten, het aanbod loggen, en bij mislukt richten (4 s) `Walk(1,2)`. Na 3 keer de volgende villager.
- **Getest** `java Build.java`. In het spel nog testen.

## 2026-12-24 · KLAAR · 0.9.74 ruimte maken

- **Door** Claude
- **Aanleiding** Test van 0.9.73: enchanten werkt (helmet: protection 4, unbreaking 3, respiration 3), maar uittrekken mislukte bij 36/36 vakken vol.
- **Wat veranderde** `Gear.junk` en `Unwear(null)` (ruimte maken): de stapel oppakken en buiten het venster klikken. `Gear.unwear` maakt eerst ruimte.
- **Getest** `java Build.java`. Enchant-knoppen getest in het spel (0.9.73). In het spel nog testen: ruilen, het anvil en het weggooien.

## 2026-12-23 · KLAAR · 0.9.73 precies vliegen, slaan door de kier

- **Door** Claude
- **Aanleiding** Test van 0.9.71: de schacht is één block breed en hij hing 0,1 block ernaast. Daarna zweefde hij 0,6 block naast de plek en sloeg hij 60 s niets.
- **Wat veranderde**
  - `Fly.precise(p)`; de ingang-punten gebruiken 0,15.
  - `Brain.levelsTask` zonder spot: `Fly.to` naar de farmplek met 0,2.
  - `Repair.hit`: kandidaten ook zonder zichtlijn (+4 in de afstand). Hij slaat bij elke Enemy in het richtkruis en kijkt anders afwisselend in de richting uit de spot.
- **Getest** `java Build.java`. In het spel nog testen.

## 2026-12-23 · KLAAR · 0.9.72 farm-ingang als route

- **Door** Claude
- **Aanleiding** Test van 0.9.71: hij daalde recht omlaag en bleef op het dak staan, boven de guardians.
- **Wat veranderde** `Brain.levelsTask`: alle plekken met "ingang" binnen 24 blocks van de farm, gesorteerd op naam. Naar de eerste reist hij met Go, de rest vliegt hij met `Fly.to`.
- **Getest** `java Build.java`. In het spel nog testen.

## 2026-12-23 · KLAAR · 0.9.71 geen uit-aan-lus

- **Door** Claude
- **Aanleiding** Test van 0.9.70: bij 7 levels wisselde hij eindeloos tussen uittrekken en aantrekken.
- **Wat veranderde** `Gear.unwear` staat nu vlak voor grindstone, enchanten en anvil, na de controle op levels en lapis.
- **Getest** `java Build.java`. In het spel nog testen.

## 2026-12-23 · KLAAR · 0.9.70 veilig levels halen

- **Door** Claude
- **Aanleiding** Test van 0.9.69: levels kwamen er wel bij (0 naar 7 in 15 s), maar zonder armor en met de axe zakten zijn levens naar 5. Hij kwam binnen via de verkeerde kant. Sticks wilde hij van bamboo maken.
- **Wat veranderde**
  - `Gear.toFarm`: eerst `Wear` (alle armor, ook zonder enchants), en wachten bij minder dan 12 levens.
  - `Repair.levels`: zwaard naar de hotbar en stoppen bij 8 levens of minder.
  - `Gear`: `Unwear` voor een gedragen stuk. Voor "levels halen" zijn 8 pogingen toegestaan.
  - `Brain.levelsTask`: plek "ingang", eerst 8 blocks erboven, dan omlaag.
  - `Brain.make(Maak)` gebruikt een straal van 2000. `Crafting.choose` rekent +1 voor bamboo.
- **Getest** `java Build.java`, 361 controles. In het spel nog testen.

## 2026-12-23 · KLAAR · 0.9.69 stilstaan in de xp farm

- **Door** Claude
- **Aanleiding** Test van 0.9.67: in de xp farm bleef het op level 0. Elke 10 s tilde LOSKOMEN hem 4 blocks omhoog, en hij had geen zwaard in de hotbar.
- **Wat veranderde** `Brain.stationary(run)` kijkt naar de titel (xp-farm, Enchanten, Anvil, Ruilen, Smithing, Grindstone, Op de plek gaan staan) en is uitgezonderd van boxed en de 25 s-stilstand. `Repair.levels` zet een zwaard of axe met ToHotbar in de hotbar.
- **Getest** `java Build.java`, 361 controles. In het spel nog testen.

## 2026-12-23 · KLAAR · 0.9.68 netherite, voorbereiden, omgeving

- **Door** Claude
- **Aanleiding** timon (23:17-23:24): eerst de set compleet en aan, debris als laatste. Inventaris vol bij de xp farm (guardian drops). "Het moet lijken alsof je echt in de wereld kijkt."
- **Wat veranderde**
  - `Gear.prep`: eerst ophalen en craften, daarna de vrije vakken vullen met dirt.
  - `Gear.Netherite` (`Plan.Netherite`, "@ai netherite"), `Gear.Unwear` en `Stations.Smith`.
  - `Dig` voor ancient_debris: y 8-24, r 64, `tunnel(max 8)` met hotNear 2 per block. `Resources.blockFor` en `NETHER` kennen ancient_debris.
  - `Crafting.choose` slaat uitpakken over zonder het block.
  - Nieuw `Senses`: de logregel OMGEVING.
- **Getest** `java Build.java`, 361 controles, waaronder: een netherite ingot vraagt om ancient debris. In het spel nog testen.

## 2026-12-23 · KLAAR · 0.9.67 gear maken, enchanten, ruilen

- **Door** Claude
- **Aanleiding** timon (23:09-23:18): na de dood in de lava wil hij morgenochtend volledig enchanted gear hebben, en daarna netherite. Hij geeft toestemming voor alles, zonder vragen. Geen Fire Aspect. Eerst de complete set aan, ancient debris als laatste. Blijf uit de buurt van lava.
- **Wat veranderde**
  - Nieuw `Gear`, met `Plan.Uitrusting` en de opdracht "@ai gear": per stuk halen of craften, dan grindstone als er een slechte enchant op zit, enchanten (lapis en levels ≥ 30), een Mending-boek kopen en dat op het anvil zetten. Daarna `Gear.Wear`. Na 3 mislukte pogingen gaat hij door naar het volgende stuk.
  - `Stations.Enchant`, `Anvil`, `Grind` en `Trade`. Trade zoekt librarians binnen 40 blocks van de plek met "villager" in de naam.
  - `Skills.Repair.levels(n)` slaat in de xp farm tot level n.
  - `Brain.fetchTask`, `levelsTask` en `placeLike`.
  - `WorldMap.cellCost`: lava tot 12 blocks onder een cel is verboden, tot 24 blocks is duur. `Fly.hotAhead` kijkt ook 12 blocks naar beneden.
  - Lava-ontsnapping: eerst naar de kant (binnen 24 blocks).
- **Getest** `java Build.java`, 360 controles. In het spel nog testen: alles van Gear. De posities op het scherm (enchant-knoppen en ruillijst) zijn nog niet nagemeten.

## 2026-12-23 · KLAAR · 0.9.66 niet meer door lava vliegen

- **Door** Claude
- **Aanleiding** Ronde 45: de vliegroute ging dwars door een lavafall. Hij viel in het lavameer eronder en ging dood, met verlies van timons uitrusting. De lijn telde als vrij, omdat onbekend als vrij gold en er geen marge rond lava was.
- **Wat veranderde**
  - `Fly.hotAhead` kijkt elke tik in de echte wereld vooruit langs de lijn naar het doel, over remweg + 2,5 blocks (minstens 3), met een marge van 1 block rond het lichaam. Wat al naast hem ligt, telt niet mee. Vindt hij iets, dan stopt hij, roept hij `WorldMap.markDanger` aan en mislukt de vlucht, zodat `FlyRoute` opnieuw plant.
  - `WorldMap.cellCost`: gevaar binnen 1 block van een cel maakt die cel verboden.
  - `WorldMap.clear`: gevaar met een marge rondom. Vanuit `FlyRoute.of` telt onbekend als niet vrij.
  - De route begint bij de echte startplek, niet bij het midden van de cel.
  - `Fly.escaping` voor het vliegen uit de lava.
- **Getest** `java Build.java`, 360 controles, waaronder een route die afstand houdt van een lavafall. In het spel nog testen, eerst in de overworld.

## 2026-12-23 · KLAAR · 0.9.65 uit een lavameer vliegen

- **Door** Claude
- **Aanleiding** Ronde 45: hij viel op de terugweg van de nether bricks in het lavameer van de nether. Hij bleef in leven door te eten, maar kwam er niet uit, want `dry()` vond niets binnen 6 blocks.
- **Wat veranderde**
  - `Brain.markSafe` onthoudt de laatste plek waar hij veilig op de grond stond, per dimensie.
  - In de lava zonder droge plek, en als hij kan vliegen: `Fly.to` naar die plek (2 blocks erboven, binnen 64 blocks) of anders 8 blocks omhoog.
- **Getest** `java Build.java`. In het spel nog testen. Ook nog uitzoeken hoe hij erin viel.

## 2026-12-23 · KLAAR · 0.9.64 gangetje naar ore in een muur

- **Door** Claude
- **Aanleiding** timon (22:41): "als quartz in een muur zit moet hij er ook naartoe hakken om er te komen".
- **Wat veranderde**
  - `Dig.find` neemt nu ook ore die niet aan de lucht grenst, als `Dig.tunnel` een rechte gang van hoogstens 3 blocks vindt. Die gang gaat niet naar beneden en niet door vloeistof, gravel, sand, onbreekbare of erg harde blocks. Elk block in de gang telt 40 mee in de afstand.
  - Nieuw `Skills.Mine.tunnel`: die blocks breekt hij wat ze ook zijn, van buiten naar binnen, en vóór de rest.
- **Getest** `java Build.java`, 359 controles. In het spel nog testen: quartz in de nether.

## 2026-12-23 · KLAAR · 0.9.63 kaart en vliegroutes

- **Door** Claude
- **Aanleiding** timon (22:32): "zorg dat hij op de achtergrond iets heeft waarin elk blokje en dingetje in de wereld in kaart gebracht kan worden zodat hij ook alles beter begrijpt". Doel (22:34): alle materials van een schematic als pumpkin_dispensing_variant in ongeveer een half uur in een chest.
- **Wat veranderde**
  - Nieuw `WorldMap`: per sectie twee bitsets (dicht en gevaar), elke tik één chunk rond de speler. De directe omgeving om de 5 s opnieuw, de rest om de 60 s. In de overworld ±64 rond de speler, in de nether de hele hoogte.
  - Opslag in `geheugen/<server>-kaart-<dim>.bin.gz`, om de 5 minuten en bij het verlaten.
  - `WorldMap.plan`: A* in cellen van 2 blocks met 26 buren, zonder hoekjes af te snijden. Onbekend kost 2,5, vlak boven gevaar 4, dicht of gevaar is verboden. Daarna uitgedund tot rechte stukken.
  - `Skills.FlyRoute`: `Go` gebruikt het bij vliegen als de rechte lijn volgens de kaart niet vrij is. Plannen gaat async (max 4 s), daarna vliegt hij stuk voor stuk en plant hij bij een mislukking opnieuw (3x).
- **Getest** `java Build.java`, 359 controles, waaronder een vliegroute om een muur heen. In het spel nog testen: de opbouw van de kaart, hoeveel tijd een tik kost, en de route naar de nether bricks.

## 2026-12-23 · KLAAR · 0.9.62 algemeen: vastzitten sneller zien, eerst wat al kan

- **Door** Claude
- **Aanleiding** timon (22:31) wil dat hij nooit meer vastloopt, sneller is en straks ook andere schematics automatisch doet. In de logboeken van rondes 36 tot en met 43 kost vastlopen bij bewegen de meeste tijd, zoals tegen een plafond duwen, heen en weer schuiven of tegen een wandje springen. Dat zag de watchdog niet, want die keek alleen of hij bewoog.
- **Wat veranderde**
  - `Brain.boxed`: hij zit vast als hij 10 s binnen 2 blocks blijft, zonder verandering in de inventaris en zonder voortgang in titel en `doing()`.
    - Eerste keer: `Skills.Unstuck`. Met ruimte boven zich gaat hij omhoog, anders opzij naar het vrije vak in de buurt met de meeste ruimte erboven. Daarna `reset` van de taak.
    - Opnieuw op dezelfde plek binnen 90 s: `unstick` of mislukken.
    - Uitgezonderd zijn wachttaken, taken met een open menu en taken met "wacht" in `doing()`.
  - `Gather.start` sorteert de items: eerst wat met de lokale voorraad helemaal kan, dan de rest, en wat kort geleden mislukte als laatste.
- **Getest** `java Build.java`, 358 controles. In het spel nog testen: losschieten bij plafonds en de nieuwe volgorde.

## 2026-12-23 · KLAAR · 0.9.61 blijven eten

- **Door** Claude
- **Aanleiding** timon (22:24): "zorg ook dat hij blijft eten als de hunger low is".
- **Wat veranderde**
  - Brain eet bij een honger van 14 of minder, of bij minder dan 18 levens als de honger niet vol is. Bij een honger van 6 of minder eet hij ook als er een bijzaak loopt.
  - Heeft hij geen eten bij zich, dan haalt hij hooguit eens per 2 minuten 32 eten uit de dichtstbijzijnde bekende chest, binnen 300 blocks.
  - `Skills.food` slaat eten over waar je ziek van wordt.
- **Getest** `java Build.java`, 358 controles. In het spel nog testen.

## 2026-12-23 · KLAAR · 0.9.60 plafonds bij minen, bed in de open lucht

- **Door** Claude
- **Aanleiding** Ronde 43 (0.9.59):
  - dirt 1711 van 2076 (968 erbij, met een shovel, alleen in de box);
  - comparator 20 van 34, 33 van 51 soorten;
  - geen enkele keer in brand: een vuur dat niet uitging, sloeg hij twee keer over;
  - de flint and steel haalde hij zelf uit een chest.
  - Nog fout: tegen plafonds duwen bij quartz, de nether bricks-route, en het slaaphutje.
- **Wat veranderde**
  - `Mine`: bij overslaan door een time-out haalt hij de blocks binnen 2 blocks ook van de lijst. Na 3 keer overslaan achter elkaar mislukt de taak, zodat `Dig` een andere plek kiest.
  - `Skills.bed`: bedden zonder open lucht erboven krijgen 10.000 strafpunten.
- **Getest** `java Build.java`, 358 controles. Nog open:
  - de route terug van de nether bricks (eerst y 88, dan langs de schacht boven het portaal);
  - heen-en-weer schuiven als stilstand herkennen;
  - niet voor een paar dirt naar de nether gaan.

## 2026-12-23 · KLAAR · 0.9.59 vuur dat blijft, losse shulkers meetellen

- **Door** Claude
- **Aanleiding** Ronde 42 (0.9.56 tot en met 0.9.58): 15 comparators erbij, nu 19 van 34.
  - 0.9.57 sloeg het vuur uit en haalde 14 quartz.
  - In 0.9.58 brandde hij 5 keer bij hetzelfde vuur.
  - Hij zat vast onder een netherrack-plafond.
  - De flint and steel kwam niet mee: er ligt nergens flint.
  - shulker_box telde als 0 van 4.
- **Wat veranderde**
  - `Dig`: blijft er na `Douse` nog vuur binnen 3 blocks, dan gaat die plek naar `burnt`. `burnt` is nu statisch.
  - `Mine.targets()`.
  - `Gather.start` telt de lege shulkers (`shulker:leeg`) in de doelkist mee als al klaar voor shulker_box.
- **Getest** `java Build.java`, 358 controles. Nog open:
  - vastzitten onder een plafond in de nether;
  - terug naar het portaal via de open schacht;
  - dirt en nether bricks zijn niet aan de beurt gekomen.

## 2026-12-23 · KLAAR · 0.9.58 flint and steel mee voor het portaal

- **Door** Claude
- **Aanleiding** Een uitgevallen portaal aansteken werkte alleen als er toevallig een flint and steel in de hotbar zat.
- **Wat veranderde**
  - `Gather.flintFirst` zet vóór elke tocht naar de nether een optionele stap (`Skills.Optional`): ophalen, of craften van iron_ingot en flint.
  - `relight` haalt de flint and steel met `ToHotbar` uit de inventaris naar de hotbar.
- **Getest** `java Build.java`, 358 controles, waaronder: flint and steel van iron ingot en flint. In het spel nog testen.

## 2026-12-23 · KLAAR · 0.9.57 vuur uitslaan, portaal aansteken

- **Door** Claude
- **Aanleiding** timon (20:52): "hij moet het [vuur] gewoon weg hakken". Het portaal in de box was waarschijnlijk door een creeper uitgegaan; hij wil dat de AI een bekend portaal met een heel frame weer aansteekt met flint and steel. timon stak het zelf weer aan.
- **Wat veranderde**
  - `Dig.hotNear` kijkt alleen nog naar lava en magma, niet meer naar vuur.
  - `Dig.fires` zoekt vuur binnen 5 blocks van het cluster en zet daar een `Skills.Douse` voor. Douse gaat erheen, richt laag op het vuur en slaat.
  - `Nether.relight` werkt als er geen portaalblok binnen 8 blocks is. Is er obsidian onder de plek, dan neemt hij flint and steel uit de hotbar en klikt hij op de bovenkant van die obsidian, hooguit 3 keer. Anders volgt een melding en wordt het portaal als `DEAD` gemarkeerd.
  - `realPortal` zoekt het portaalblok bij de onthouden plek.
- **Getest** `java Build.java`, 357 controles. In het spel nog testen:
  - vuur uitslaan bij quartz;
  - het aansteken, en alleen als het portaal echt uit staat.
  Flint and steel moet in de hotbar zitten. Zelf ophalen of maken zit er nog niet in.

## 2026-12-23 · KLAAR · 0.9.56 dode portalen, dirt met een shovel

- **Door** Claude
- **Aanleiding** Ronde 41 (0.9.55): 4 comparators en de eerste quartz. Het portaal in de box naar het netherdak stond uit (een leeg frame); het is niet zelf aangestoken.
  - Dirt sloeg hij helemaal over: hij wilde 6 dirt van het dak halen en het portaal werkte niet.
  - Grass_block groef hij met silk touch: traag, en het leverde grass_block op in plaats van dirt.
  - Nether bricks: op y 118 bleef hij onder het plafond boven het portaal hangen.
- **Wat veranderde**
  - `Resources.DEAD`: een portaal dat niet naar de nether bracht, kiest hij deze sessie niet meer.
  - `Gather.netherSource` eist een werkend portaal aan dezelfde kant van het bedrock als de chest.
  - `silkNeeded` geldt niet meer voor grass_block.
  - Nether-cruise op y 88.
- **Getest** `java Build.java`, 357 controles. Nog open:
  - slapen vóór de reis en niet bij het portaal;
  - het slaaphutje uit via de deur;
  - losse shulker boxes meetellen;
  - quartz alleen waar een pad heen is.

## 2026-12-23 · KLAAR · 0.9.55 uit het portaal en weer in, hoger door de nether

- **Door** Claude
- **Aanleiding** Ronde 40 (0.9.54): birch_trapdoor, shulker_box en wither_rose zijn klaar, dus 33 van de 51. De portaalkeuze in de nether was steeds goed en hij sliep 4 keer.
  - Vast: 4 keer onder een fungus-boom op y 96 (nether bricks), en 3 minuten in een portaal.
  - Quartz-ore op y 61-62 zonder pad, naast fire.
  - Dirt: het dakportaal bracht hem 5 keer niet naar de nether.
- **Wat veranderde**
  - `Nether.enter`: na 6 s in het portaal zonder dimensiewissel loopt hij met `outside()` uit het portaal en daarna weer in.
  - `cruise` vliegt in de nether onder het dak op y 118.
- **Getest** `java Build.java`, 357 controles. Nog open:
  - quartz alleen met een looproute;
  - vast onder leaves: leaves boven zich weghakken;
  - losse shulker_boxes in de doelkist meetellen (er werden er 4 te veel gemaakt);
  - "geen vrije plek": verderop zoeken;
  - de eigen crafting table in het birch-bos opruimen.

## 2026-12-23 · KLAAR · 0.9.54 portaal terug aan de goede kant

- **Door** Claude
- **Aanleiding** Ronde 39 (0.9.52 en 0.9.53):
  - piston, sticky_piston, repeater en redstone_torch zijn klaar, dus 30 van de 51;
  - wither_rose 1725 van 2076, nether_bricks 975 van 3440, birch_trapdoor 18 van 70;
  - slapen werkte twee keer, en leaves eerst werkte ook;
  - op de terugweg onder het netherdak koos `Nether.back` het dakportaal, met een val en lava tot gevolg. `lavaEscape` werkte.
- **Wat veranderde** `Nether.back`: eerst alleen portalen aan dezelfde kant van y 128, daarna pas de rest.
- **Getest** `java Build.java`, 357 controles. Nog open uit ronde 39:
  - plafonds, zoals het slaaphutje en de fungus-boom bij de nether bricks: eerst zakken en eromheen;
  - eerst craften wat uit voorraad kan, daarna pas de tochten;
  - vastzitten tegen een wandje van 2 hoog;
  - een volle inventaris naar base1;
  - quartz bij fire;
  - clay, sand, moss en ice niet gevonden.

## 2026-12-23 · KLAAR · 0.9.53 slapen 's nachts, eerst leaves

- **Door** Claude
- **Aanleiding** timon vroeg om 19:02 dat hij steeds slaapt als het nacht is en hij de base moet verlaten, en om 19:03 dat hij bij een boom eerst de leaves hakt.
- **Wat veranderde**
  - `Skills.night` gebruikt `isDarkOutside` of onweer in de overworld.
  - `Skills.bed` zoekt een vrij bed binnen 48 blocks met een bekende chest binnen 12 blocks, dus geen bed van een villager.
  - `Skills.Sleep` gaat erheen, rechtsklikt en wacht tot het ochtend is. Na 20 s in bed zonder ochtend gaat hij eruit en werkt hij door. Na 3 klikken zonder te slapen of na 90 s gaat hij ook door.
  - `Brain` laat de Sleep-taak doorlopen terwijl `InBedChatScreen` open is.
  - `Chop` breekt eerst de niet-persistente leaves naast de stammen. De wachttijd per boom gaat van 15 naar 30 s.
- **Getest** `java Build.java`, 357 controles. In het spel nog testen: slapen in het bed bij base1 en leaves bij birch.

## 2026-12-23 · KLAAR · 0.9.52 armor repareren in de xp farm

- **Door** Claude
- **Aanleiding** timon (18:51) zag dat zijn armor bijna kapot was. Hij maakte een video van hoe hij de xp farm gebruikt: op een platform hoog in de lucht, vlak bij de farm, met zijn sword de mobs slaan die onder het hout uitkomen. Hij liet ook weten dat de chest naast de lava al vol zat.
- **Wat veranderde**
  - `Brain.repair` kijkt nu ook naar de vier armor-slots.
  - `Skills.Repair(EquipmentSlot, spot)` houdt het wapen vast en slaat tot de armor weer gerepareerd is. Het slaan zelf zit in `hit()`, dat gereedschap en armor delen.
- **Getest** `java Build.java`, 357 controles. In het spel nog testen: plek "xp farm" opslaan en de reparatie zelf.

## 2026-12-23 · KLAAR · 0.9.51 uit de lava, wegleggen veilig

- **Door** Claude
- **Aanleiding** Ronde 38: bij een volle inventaris koos `Store` de chest naast de lava van timons iron farm. De noodstop in lava stopte alles, en `/invoer` weigerde toetsen in lava, dus het personage bleef in de lava staan. Het spel is meteen gesloten. timon haalt het personage er zelf uit.
- **Wat veranderde**
  - `Brain.lavaEscape` gaat voor alles, ook zonder plan, en zoekt met `dry()` een droge plek binnen 6 blocks: kijken, springen, vooruit en sprinten. Pas na 20 s volgt de noodstop.
  - `/invoer` weigert niet meer in lava of bij weinig levens.
  - `Store.choose` slaat `World.hot` en `UNREACHABLE` over.
  - Gather stopt niet als één poging om een shulker te maken mislukt.
  - `Chop.rejected` en `treeMisses` zijn statisch.
- **Getest** `java Build.java`, 357 controles. In het spel nog testen: uit lava komen (liefst niet echt), wegleggen, bomen.

## 2026-12-23 · KLAAR · 0.9.50 lava bij chests, bomen, mislukte items achteraan

- **Door** Claude
- **Aanleiding** Ronde 37 (0.9.48 en 0.9.49).
  - Goed: 2 tochten naar de tree farm met 89 oak logs, 3 tochten naar het netherdak met 743 dirt, en 59 pistons.
  - Fout: hij vloog de iron farm in, waar lava naast een chest zit; 24 keer dezelfde boom; quartz 0; nether bricks liepen vast tegen een muur op y 96; geen clay gevonden bij de rivierplek.
  - Elke nieuwe start begon met wat eerder mislukte.
- **Wat veranderde**
  - `Skills.Chest`: lava of fire binnen 64 blocks gezien → `Open.UNREACHABLE`, en de taak mislukt.
  - `World.hot`: ±3 opzij, van -2 tot +4 in hoogte.
  - `Chop.rejectTree`: de kolom boven en onder de boom.
  - Telt missers per onderste stam.
  - `Gather.FAILED` en `laterFirst`: zetten wat de laatste 30 minuten mislukte achteraan.
- **Getest** `java Build.java`, 357 controles. In het spel nog testen: al het bovenstaande. Nog open:
  - de route naar de nether bricks;
  - aankomen in het portaal (bleef op y 81 hangen);
  - oak in één keer ophalen;
  - na een mislukte tocht naar dirt graven in de box.

## 2026-12-23 · KLAAR · 0.9.49 chests op afstand

- **Door** Claude
- **Aanleiding** In ronde 37 opende timon zijn chests met logs bij zijn tree farm. Daar liggen ongeveer 12.600 oak logs, op ongeveer 750 blocks. Gather gebruikte alleen chests binnen 300 blocks.
- **Wat veranderde** `Gather.far()`: een chest in dezelfde dimensie, verder dan `RANGE` en hooguit `FAR` (2000) weg.
  - Die telt alleen mee in `available(c, true)`, dus pas als het lokale plan iets mist.
  - In `fetch` komt hij als laatste aan de beurt, met eerst `Resources.cruise`.
- **Getest** `java Build.java`, 357 controles. In het spel nog testen: een tocht naar de tree farm voor oak logs.

## 2026-12-23 · KLAAR · 0.9.48 terugvechten, bomen overslaan, silk touch

- **Door** Claude
- **Aanleiding** In ronde 36 werd hij in het birch forest aangevallen. Hij deed niets terug en koos daarna steeds dezelfde 2 logs. timon heeft een silk touch pickaxe voor ice.
- **Wat veranderde**
  - `Skills.attacker` en `Skills.attackers` vinden vijandige mobs die mij als doel hebben of mij net raakten. Ze slaan geen mobs met een naam en geen tamme dieren over het hoofd.
  - `Skills.Defend` kiest een wapen in de hotbar, richt met Hands en slaat bij een volle slag.
  - `Brain` zet Defend vooraan. Bij levens ≤ 6 stopt hij alleen als niemand meer aanvalt (of bij levens ≤ 2).
  - `Chop` keurt een boom af die twee keer niets opleverde.
  - `bestTool` geeft silk touch voorrang bij `silkNeeded`-blokken en niet bij andere blokken.
  - `Resources` geeft ice, packed ice en blue ice, maar alleen met silk touch.
  - Ronde 36 maakte de chest "materials" een double chest.
  - Hij hakte oak omdat hij timons oak logs niet kent: hij kent alleen chests die ooit geopend zijn.
- **Getest** `java Build.java`, 357 controles. In het spel nog testen:
  - terugvechten;
  - het overslaan van bomen;
  - ice met silk touch.

## 2026-12-23 · KLAAR · 0.9.47 plekken voor materialen, double chest

- **Door** Claude
- **Aanleiding** timon (17:07): gebruik Chunkbase met zijn seed om te zien waar de biomes liggen, zorg dat alle materials er komen, en maak "materials" een double chest. Chunkbase is vanuit de cloud niet bereikbaar. Daarom gebruik ik cubiomes (C, van GitHub) met de seed. Volgens die tool liggen de biomes zo:
  - een rivier op ongeveer 100 blocks;
  - birch op ongeveer 500;
  - jungle op ongeveer 700;
  - een bamboo jungle op ongeveer 1700;
  - ijs pas op 1600 tot 3900;
  - in de nether een warped forest op ongeveer 80 blocks van het portaal.
  Coördinaten staan niet in Git.
- **Wat veranderde**
  - "onthoud <naam> op x y z" bewaart een plek op afstand.
  - `Resources.Seek`: eerst probeert hij het lokaal of in de box. Lukt dat niet, dan gaat hij naar een plek met de naam van het materiaal en probeert het daar.
  - `blockFor`: warped_stem en crimson_stem horen bij `NETHER` en worden met Chop gehaald; bamboo is erbij gekomen.
  - `Gather.makeDouble`: hij gaat voor de chest staan en zet ernaast een tweede.
- **Getest** `java Build.java`, 356 controles. In het spel nog testen: al het bovenstaande. Nog open: string (timon: trade bows bij een fletcher; daarvoor is nog geen trade-vaardigheid) en ice (vraagt silk touch).

## 2026-12-23 · KLAAR · 0.9.46 netherdak

- **Door** Claude
- **Aanleiding** timon (17:03) speelde zelf en ging door een tweede portaal naar het netherdak. Daar staan ook chests. De mod onthield het portaal en die chests. Er ligt daar niets van wat de pumpkin nog mist (alleen cobblestone, bottles, leather, porkchop).
- **Wat veranderde**
  - `Resources.portal(c, roof)` kiest tussen een portaal naar het dak (nether-y vanaf 128) en een gewoon portaal.
  - `Gather.netherTrip` maakt per soort (dak of eronder) een aparte reis.
  - `cruise` vliegt op het dak op y 132 of hoger.
  - Erts graven gaat altijd via een gewoon portaal.
- **Getest** `java Build.java`, 356 controles. In het spel nog niet getest.

## 2026-12-23 · KLAAR · 0.9.45 quartz verder van vuur

- **Door** Claude
- **Aanleiding** In ronde 35 koos hij dezelfde quartz-ader naast het portaal, op 3 tot 4 blokken van fire. Daar stond hij 11 keer in brand en zakte zijn leven tot 18,8. `World.hot` keek maar 2 blokken opzij. Daarna nam timon het over.
- **Wat veranderde** `Dig.fireNear` kijkt 5 blokken opzij, van 2 onder tot 4 boven, en ook binnen het groepje. `Dig.burnt` houdt bij waar hij in brand vloog; 10 blokken daaromheen graaft hij niet meer.
- **Getest** `java Build.java`, 356 controles. In het spel nog testen: quartz graven.

## 2026-12-23 · KLAAR · 0.9.44 ronde 34: 26 van 51

- **Door** Claude
- **Aanleiding** Ronde 34 met 0.9.43 duurde 24 minuten zonder onderbreking, en daarna waren 26 van de 51 soorten klaar. Hij zette zelf de chest "materials" neer en vulde 4 shulkers. Het portaal ging 4 keer goed. Wat misging:
  - Quartz: 0, omdat hij 10 keer in hetzelfde vuur liep.
  - Nether bricks: hij liep vast op y 67.
  - Dirt: 0, omdat de box buiten zijn zoekbereik van 48 blokken lag.
  - "materials" raakte zijn label kwijt, omdat `forgetAt` het label van de lege plek weghaalde.
  - 106 en 107 bleven in "ai test" liggen.
  - Zijn eigen crafting table bleef staan.
- **Wat veranderde**
  - `Resources.cruise` en `Leg`: omhoog naar y 95, horizontaal erheen, dan omlaag. Een mislukt stuk slaat hij over. Dit geldt heen en terug.
  - `Dig.find`: met een gebied zoekt hij het hele gebied af, en kandidaten met `World.hot` slaat hij over.
  - `Gather.newChest`: het label zet hij pas na het neerzetten.
  - Bij het opslaan verhuist hij pakketten uit andere kisten naar de doelkist.
  - `Workbench.OWN` onthoudt zijn eigen crafting tables; aan het eind breekt hij ze af.
- **Getest** `java Build.java`, 356 controles. In het spel nog testen: al het bovenstaande. De bestaande chest "materials" moet je één keer opnieuw labelen.

## 2026-12-23 · KLAAR · 0.9.43 vergeten wat er niet ligt

- **Door** Claude
- **Aanleiding** Ronde 33 met 0.9.42. Shulker 107 was vol en hij moest een nieuwe maken. Zijn eigen werkbank maken lukte, zoals bedoeld. Daarna wilde hij 4 spruce planks voor de chest halen uit een kist die er volgens het geheugen 56 had. Hij pakte er 0. Dat ging vier keer zo, en toen kwam de stop "kon geen nieuwe shulkerbox maken". De kist "materials" kwam er niet, en het logboek zei niet waarom.
- **Wat veranderde**
  - `Memory.forget` en `Skills.Chest`: pakt hij niets terwijl er niets passends in de kist zat, dan haalt hij die items voor die kist uit het geheugen.
  - `Gather.newChest` maakt een chest als er geen te halen is, en logt waarom het mislukt.
  - `Workbench` meldt waar de eigen werkbank staat.
- **Getest** `java Build.java`, 356 controles. In het spel nog testen: de pumpkin-ronde.

## 2026-12-23 · KLAAR · 0.9.42 werkbank, portaal, dirt, doelkist

- **Door** Claude
- **Aanleiding** Ronde 32 met 0.9.40: 9 van de 51 soorten klaar.
  - De AI zette een kei op timons ingebouwde werkbank en kon daarna niet meer craften. Waarschijnlijk drukte hij op rechtsklik terwijl hij de sluiptoets vasthield om omlaag te vliegen.
  - Hij landde bovenop het portaal en vond geen pad.
  - In de box vond hij geen "vrijliggende dirt", want daar ligt gras.
  - Er was geen kist "materials", dus shulker 107 bleef staan.
- **Wat veranderde**
  - `Hands.tap(GEBRUIK)` laat SNEAK los als het doel een blok-entity of een bruikbaar blok is, en klikt dan niet.
  - `Workbench`: een werkbank die je niet kunt bereiken komt in `BAD`. Zonder werkbank maakt hij er zelf een in de 2x2.
  - `Resources.Nether.beside`: hij gaat naar een plek naast het portaal.
  - `Dig.is`: dirt mag ook grass_block zijn.
  - `Gather`: `newChest` en `labelChestWithRoom`; hij zet de doelkist meteen aan het begin neer.
- **Getest** `java Build.java`, 356 controles. In het spel nog testen: al het bovenstaande, in de volgende pumpkin-ronde.

## 2026-12-23 · KLAAR · 0.9.41 smelter doorspoelen

- **Door** Claude
- **Aanleiding** timon (16:08): soms blijven er items in de machine hangen. Dan moet er een buffer in, zoals 5 stacks cobblestone; dat spoelt de rest weg. Fuel hoeft niet, dat regelen de carpet dupers.
- **Wat veranderde** `MachineSmelt.flush`. Is er al wat uitgekomen en blijft het daarna 30 s stil, dan doet hij één keer maximaal 320 cobblestone in de invoer. Die haalt hij uit de dichtstbijzijnde kist met keien, nooit uit de in- of uitvoerkist van de smelter. Daarna wacht hij nog 60 s, en pas dan volgt de terugval naar de gewone oven (`SLOW`).
- **Getest** `java Build.java`, 356 controles. In het spel nog testen: doorspoelen bij een smelter die blijft hangen.

## 2026-12-23 · KLAAR · 0.9.40 netherreis gerepareerd

- **Door** Claude
- **Aanleiding** Ronde 31 met 0.9.39. Gather koos 46 cobblestone_slab uit een netherkist, omdat `available` de netherkisten altijd meetelde. In de nether bleef hij in het portaal staan (`inPortal` wachtte eeuwig), en na 25 s greep de watchdog in. Daarna startte Gather "Ophalen: 126x cobblestone" in de nether en vloog naar overworld-coördinaten. De bewaking stopte hem, en er was geen schade. Bij het portaal stapte de Walk "klaar" naast het portaal in plaats van erin.
- **Wat veranderde**
  - `Gather.available(c, nether)`: de netherkisten tellen alleen mee als het plan met de lokale voorraad iets mist.
  - `Gather.tick`: staat hij in de verkeerde dimensie, dan eerst `Resources.Nether.back`.
  - `Resources.Nether`:
    - `enter()` loopt met een Walk van 0,1 tot de dimensie wisselt, en geeft het na 20 s op;
    - `outside()` stapt na aankomst, aan beide kanten, uit het portaal;
    - na de Go zonder dichtbij-fout gaat hij gewoon door met binnengaan.
- **Getest** `java Build.java`, 356 controles. In het spel nog testen: de hele netherreis naar timons kisten.

## 2026-12-23 · KLAAR · 0.9.39 smelter rustiger, eigen kist "materials"

- **Door** Claude
- **Aanleiding** Pumpkin-ronde 30. Hij had 8 coal nodig en deed 10 coal_ore in de smelter, maar er kwamen er maar 5 uit. Daarna opende hij ruim 4 minuten lang elke 6,6 s de uitvoerkist. timon zag dat het de hele tijd gebeurde. Waarschijnlijk hebben een paar ovens geen brandstof meer; dat is niet nagekeken. timon (15:50): alles van de schematic moet in shulkers, in een kist "materials" die de AI zelf neerzet.
- **Wat veranderde**
  - `MachineSmelt` wacht 1+3·n s, met een maximum van 20 s.
  - Hij stopt op tijd: 60 s na de laatste opbrengst, of 120 s zonder opbrengst. Bijvullen doet hij dan alleen als er nog niets kwam.
  - Ging het te traag, dan zet hij `SLOW` (smelter + invoer, 20 min), en daarmee kiest `Gather` een gewone oven.
  - `Gather.putAway` zet een nieuwe kist neer als er geen kist met het label en met plek is. Dat gaat met `spot`, eventueel `fetch` voor een chest, `PlaceAt`, en het label in het geheugen. Het maximum is 4.
- **Getest** `java Build.java`, 356 controles. In het spel nog testen: de pumpkin met de kist "materials", de smelter die terugvalt op een oven, en de nether-kisten.

## 2026-12-23 · KLAAR · 0.9.38 nether-kisten als voorraad

- **Door** Claude
- **Aanleiding** timon (15:44): de nether bricks en netherrack in zijn nether-kisten bij de wither-skeleton-farm mag hij gebruiken. De mod kende die kisten al: samen ruim 2600 nether bricks en ongeveer 3900 netherrack. Gather telde alleen kisten in de dimensie waar hij zelf was.
- **Wat veranderde**
  - `Gather.netherSource`: een nether-kist telt als bron als ik in de overworld ben, een portaal ken en de kist binnen 2000 blokken van de uitgang ligt.
  - `Gather.fetch`: wat niet in de overworld ligt, bundelt hij tot één `Resources.Nether.doing(...)`. Die doet Go naar de kist, dan Chest of fromShulker, en dat per kist.
  - `Resources.Nether`: krijgt een werk-supplier, en gaat terug bij minder dan 12 levens.
- **Getest** `java Build.java`, 356 controles. In het spel nog testen: de reis van ongeveer 1400 blokken door de nether, ophalen in delen als de inventaris vol raakt, en de terugweg.

## 2026-12-23 · KLAAR · 0.9.37 quartz uit de nether

- **Door** Claude
- **Aanleiding** timon (14:33): "ik wil dat hij voortaan ook in de nether dan quartz enzo gaat halen", en "hij mag alle spullen in elke shulker gebruiken". Het doel is alle materialen voor pumpkin_version.
- **Wat veranderde**
  - `Resources.blockFor("quartz")` geeft nether_quartz_ore, en er is een `NETHER`-set.
  - `Resources.obtain`:
    - in de nether graaft hij direct met `Dig`, weg van de netherkisten;
    - in de overworld gebruikt hij `Resources.Nether`: Go naar het dichtstbijzijnde portaal uit het geheugen, het portaal in, wachten op de nether, Dig, terug naar de aankomstplek, en wachten op de overworld.
- **Getest** `java Build.java`, 356 controles. In het spel nog testen:
  - de hele netherreis op Stonehaven;
  - of de pathfinder het portaalblok in loopt;
  - of er vrijliggend quartz is binnen 48 blokken van de aankomst.

## 2026-12-23 · KLAAR · 0.9.36 28e ronde op Stonehaven

- **Door** Claude
- **Aanleiding** In ronde 28 kwamen de schematics niet aan bod, omdat de testbewaking te streng was. Wel vonden we open lava vlak boven een voorraadkist van de iron farm. Daar ging hij in ronde 27 in brand. Slapen werkt als hij dicht genoeg bij het bed staat, en daarna draaide hij gewoon mee.
- **Wat veranderde** `World.hot`: lava, vuur of magma binnen 2 blokken opzij, van 1 onder tot 3 boven. Zulke kisten slaat hij als bron over, in `Gather.source` en in `Brain.takeOk` (alle voorraadzoekers). Ook de eerste melding van `Gather` is verduidelijkt.
- **Getest** `java Build.java`, 355 controles. In het spel nog testen: "tree farm shulker loaders" afmaken zonder die kist, en een pakket aanvullen.

## 2026-12-23 · KLAAR · 0.9.35 27e ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 27 met 0.9.34, met een bewuste onderbreking. Hij hervatte goed: "Van een eerdere poging ligt al klaar in shulker 104", en er werd niets dubbel gemaakt. Shulkers maken en neerzetten werkte. Daarna stopte "Noodstop: vuur of lava" de opdracht op 586 van 709 items, zonder levensverlies. Waar dat vuur vandaan kwam, is onbekend. Hakken onder bladeren lukte niet, want hij kwam niet hoger.
- **Wat veranderde**
  - `Brain`: bij brand (niet in lava) een `Walk` weg van het dichtstbijzijnde vuur, lava, magma of kampvuur, en dan door. Na 10 s, of na meer dan 4 levens verlies, alsnog de noodstop.
  - `Brain.hazard` zet het blok en de plek in de melding en in het logboek (VEILIG).
  - `Gather.start` maakt een neergezet pakket met ruimte weer de huidige shulker (`outChest "*"`).
- **Getest** `java Build.java`, 355 controles. In het spel nog testen: brand ontwijken en dan verder, en een pakket aanvullen. Nog open: hakken als bladeren in de weg zitten.

## 2026-12-23 · KLAAR · 0.9.34 26e ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 26 met 0.9.33. "stone farm storage" leverde 587 van 668 items in 4 min 22 s. Wat ontbrak kwam door quartz, ijs, klei, string en birch die er niet waren. Hij ging niet verder met shulker 102 uit ronde 25: die was na de stop van buitenaf nooit als pakket gemarkeerd. "tree farm shulker loaders" stopte na 18 s met "Geen vrije plek om de shulker neer te zetten", tijdens het maken van een shulker. Shulker 77 bleef beschermd met "pakket 77", en uit "ai test" werd niets gepakt.
- **Wat veranderde** `Gather.Deposit` markeert de shulker meteen met `packetOf`. `Skills.freeSpot` zoekt in ringen tot 6 blokken. Shulkers maken mag nu 6 keer, met maximaal 4 keer mislukken.
- **Getest** `java Build.java`, 355 controles. In het spel: "tree farm shulker loaders" opnieuw, en een onderbroken opdracht hervatten.

## 2026-12-23 · KLAAR · 0.9.33 25e ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 25 met 0.9.32. "auto sorter v8 x4" leverde 321 van 325 items in 3 min. Alleen 4 comparators ontbraken, omdat er geen quartz was. Na het slapen draaide hij gewoon mee, zonder herstart. "stone farm storage" stopte de bewaking op 198 van 668 items, toen hij uit een shulker wilde pakken die de bewaking niet mocht. Terracotta zocht hij 3 keer, met "niet bij je basis" in de melding, terwijl hij alleen in de box zocht.
- **Wat veranderde** `Gather` haalt iets maar één keer zelf (`tries >= 1`). `Resources.Dig` noemt de box in de melding als er een gebied is.
- **Getest** `java Build.java`, 355 controles. In het spel: "stone farm storage" afmaken.

## 2026-12-23 · KLAAR · 0.9.32 24e ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 24: na het slapen bleef de kijkrichting vastzitten. Alle kisten gaven "niet in het vizier". "auto sorter v8 x4" en "stone farm storage" mislukten daardoor na 30 s, zonder iets te verplaatsen. Na een herstart draaide hij weer.
- **Wat veranderde** `MouseMixin` geeft de AI-beweging alleen door als Minecraft die frame echt met de muis draait (muis vast, venster actief, geen scherm). Anders blijft hij staan voor `Hands.fallback`. Eerst zette `drain` altijd `injected`, waardoor fallback oversloeg en de beweging verloren ging. `Gather`: hout zelf halen wordt maar één keer geprobeerd.
- **Getest** `java Build.java`, 355 controles. In het spel: ronde 25 (dezelfde twee schematics).

## 2026-12-23 · KLAAR · 0.9.31 23e ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 23 (0.9.30) liep zonder pauze of mislukte stap. A: 4 chests in 10 s. B: 16 zand smelten in 19 s. C: 8 acacia planks in 6 s, uit acacia_wood in de kisten, dus zonder hakken. D: de auto crafter, met 11 van 16 items in een nieuwe gecrafte shulker. Er ontbrak quartz en koper. Voor A gebruikte hij de acacia planks uit de doelkist "ai test".
- **Wat veranderde** `Memory.doelLabels`: `Brain` onthoudt het label van elke Materialen- en Wegleggen-bestemming. `mayTake` weigert kisten met zo'n label.
- **Getest** `java Build.java`, 355 controles.

## 2026-12-23 · KLAAR · 0.9.30 22e ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 22: in 77 s 32 acacia planks in "ai test". Hij hakte alleen stammen binnen de box (y 84-89), zonder "geen pad". Daarna nog twee dingen. Hij meldde "2 van 4 gehakt" terwijl er nog stammen op de grond lagen. Daarop stelde het taalmodel een vraag, waardoor hij 20 s pauzeerde tot "verder".
- **Wat veranderde** `Chop`: vindt hij geen boom meer, dan raapt hij eerst tot 15 s de losse stammen binnen 12 blokken op. `Brain.helped` laat `Vraag`-stappen weg; blijft er dan niets over, dan gaat hij door zoals bij geen hulp.
- **Getest** `java Build.java`, 355 controles.

## 2026-12-23 · KLAAR · 0.9.29 21e ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 21: "zelf graven uit" noemde de box goed, en craft pauzeerde niet meer ("dat haal ik zelf in je MiniHUD-box"). Hij pakte eerst 4 acacia_log uit de kisten en vloog naar een acacia in de box. Hij landde op de bladeren (y 93) en wilde stammen op y 91 en 92 hakken, boven de box. 17 keer "geen pad", na 24 s gestopt. Er is niets gehakt.
- **Wat veranderde** `Chop`: met een gebied alleen stammen die er zelf in liggen. Eerst `Walk` naar de onderste stam (landt eerst). Na 15 s zonder stam erbij wordt de boom afgewezen en zoekt hij een andere.
- **Getest** `java Build.java`, 355 controles. In het spel: ronde 22.

## 2026-12-23 · KLAAR · 0.9.28 twintigste ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 20: "craft 32 acacia planks en doe ze in de kist met tag ai test" ging meteen op pauze ("mis ik 4x acacia_log"), terwijl er acacia in de MiniHUD-box staat. De `pause(...); yield null` in `Brain.make` werden niet geraakt door het doorlopen uit 0.9.27.
- **Wat veranderde** Alle `pause`+`yield null` in `Brain.make` zijn nu `Skills.failing(...)` (behalve een vraag). Daardoor geldt opnieuw proberen en overslaan ook daar. `Maak` haalt ontbrekende grondstoffen zelf via `Resources.obtain` (vrij, of alleen in de MiniHUD-box). Het antwoord op "zelf graven uit/aan" noemt de box.
- **Getest** `java Build.java`, 355 controles. In het spel: ronde 21.

## 2026-12-23 · KLAAR · 0.9.27 doorlopen in plaats van pauzeren, hakken in de MiniHUD-box

- **Door** Claude
- **Aanleiding** Ronde 19 (720k sand duper, 977 items): 767 items kwamen in 2 shulkers in "ai test", in 6,5 minuut. Er mislukte geen stap en er bleef geen shulker achter. timon dacht dat hij gepauzeerd was, maar hij was klaar en het spel stond nog open. timon wil dat hij altijd doorloopt ("het maakt niet uit hoe lang hij erover doet") en mag in zijn MiniHUD-box hakken.
- **Wat veranderde** `Brain`: een mislukte stap wordt één keer opnieuw opgebouwd en geprobeerd, en daarna overgeslagen in plaats van `pause`. `unhelped` gaat ook door. Een menu dat een minuut openstaat wordt gesloten. Pauzeren blijft voor veiligheid en jouw toetsen. `Chop.in(area)` en `Dig.area`: `Gather` haalt zelf binnen de eerste MiniHUD-box (overworld) als zelfGraven uit staat.
- **Getest** `java Build.java`, 355 controles. In het spel: hakken in de box nog te testen.

## 2026-12-23 · KLAAR · 0.9.26 achttiende ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 18: hervatten werkte ("Van een eerdere poging ligt al klaar in shulker 94, 95"). Er werd niets gegraven, hij wachtte op verse coal en maakte 152 torches, en 2220 van de 2255 items kwamen in de kist. Wel lag shulker 94 na het breken als item op de grond (één blok lager), terwijl de melding "in kist gelegd" zei. Shulker 20 van timon kwam een blok verderop terecht en bleef staan. Beide zijn door ons opgeraapt en teruggelegd. "breek het blok op x y z" ging naar het taalmodel.
- **Wat veranderde** `pickUpShulker`: wacht alleen op dezelfde hoogte en loopt anders naar het blok zelf, met een time-out van 20 s. `Gather.putAway`: meldt stored pas na succes (strict), en bij een fout zegt hij waar de shulker is (blok, inventaris, of item op de grond) en gaat hij door. `fromShulker` neemt `PlaceAt.elsewhere` over, en de opruimtaak pakt een nog neergezette shulker eerst op. Er is nu een snel commando "breek (het blok) op x y z".
- **Getest** `java Build.java`, 355 controles. In het spel: ronde 19.

## 2026-12-23 · KLAAR · 0.9.25 zelf halen weer standaard aan, ver van de basis

- **Door** Claude
- **Aanleiding** In 0.9.24 stond zelf graven standaard uit. Dat botst met timon (22-12): ontbrekend birch hout zelf hakken en steensoorten zelf halen.
- **Wat veranderde** `Config.zelfGraven` staat standaard aan. `Resources.Dig.nearBase` gebruikt nu 48 blokken (was 20). Nieuw is `Resources.Dig.built`: geen blok met iets gebouwds binnen 2 blokken. `Chop` hakt al alleen bomen met niet-persistente bladeren. In de testinstantie "ai test" blijft het uit.
- **Getest** `java Build.java`, 355 controles. In het spel: hakken en graven ver van de basis nog niet getest op Stonehaven (eerst een plek van timon).

## 2026-12-23 · KLAAR · 0.9.24 zeventiende ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 17: "lege shulkers in de buurt" vond de drie zoekgeraakte shulkers, elk één blok naast de bedoelde plek, en "ruim lege shulkers op" pakte ze op. "leg shulker 94 terug in de kist bij ..." probeerde weg te leggen zonder hem eerst op te pakken. De Hoglin farm begon opnieuw en wilde 17 dirt afgraven (gestopt voor het eerste blok).
- **Wat veranderde** `Config.zelfGraven` (standaard uit, chat "zelf graven aan/uit"): `Gather` haalt niets zelf uit de wereld als het uit staat. Brain `Leg shulker#X`: is de shulker neergezet en heb ik hem niet bij me, dan eerst `pickUpShulker`. `Memory.pakketVan` + `packetsFor` + `contents`: `Gather.start` telt pakketten van dezelfde schematic als al gedaan en neemt neergezette mee naar de kist met label. Commando "pakket <ids> voor <schematic>".
- **Getest** `java Build.java`, 355 controles. In het spel: ronde 18.

## 2026-12-23 · KLAAR · 0.9.23 zestiende ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 16, Hoglin farm (2255 items). Smooth stone smelten met wachten op verse uitvoer werkte: 274 van 274. Maar van de 4 gecrafte shulkers is er maar één terug te vinden. Na "plek niet te raken" volgde steeds "Geen shulkerbox voor de materialen bij me". De opdracht stopte bij item 8 en shulker 94 bleef op de grond staan. Na "Ik stop" volgde toch "Klaar.", en de eindmelding noemde een verkeerde plek.
- **Wat veranderde** `PlaceAt` klikt alleen als `look` op het mikpunt staat. Is het item weg en staat het blok niet op de plek, dan zoekt hij binnen 6 blokken een nieuw blok van dat item (dat er bij de start niet stond). Dat geeft hij via `PlaceAt.MOVED` door aan `Gather.Deposit`, dat de plek omzet. `Gather.stop` rondt af met terugleggen en wegleggen in de kist met label als er gevulde shulkers staan. `Brain` zegt na een deels gelukte opdracht geen "Klaar.". Er zijn chatcommando's voor lege, onbekende shulkers in de buurt (tonen en oppakken via `Breek`).
- **Getest** `java Build.java`, 354 controles. In het spel: ronde 17 (eerst de zoekgeraakte shulkers zoeken).

## 2026-12-23 · KLAAR · 0.9.22 veertiende ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 14: "craft 2 hopper minecarts en doe ze in de kist met tag ai test" lukte in 16 s. Smelten lukte niet: "zand" werd niet herkend. Met "sand" ging het zand in de invoerkist, maar de uitvoerkist ging 12 keer niet open (hij hing erboven, bij de invoerkist). Herhaalpogingen vulden steeds bij: 128 zand.
- **Wat veranderde** `Open.overBox`: vliegend boven een kist alleen als daar 2 blokken ruimte zijn, anders schuin ernaast (1 tot 2 blokken, voorkant vrij). `MachineSmelt.PENDING` (per uitvoerkist, 20 min): onthoudt wat erin zit en niet opgehaald is; geen nieuwe invoer als dat genoeg is, niet bijvullen na een uitvoerfout, na 3 keer "niet zien of bereiken" stoppen met een duidelijke melding. `Plan.SMELT_NL` voor Nederlandse namen.
- **Getest** `java Build.java`, 354 controles. In het spel: ronde 15 (het zand van ronde 14 zit nog in de smelter, het glas hoort in de uitvoerkist).

## 2026-12-23 · KLAAR · 0.9.21 ronde 12 en 13 op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 12: de auto crafter in gewone woorden lukte in 76 s. De shulker kwam in de kist "ai test", er was geen hapering. Ronde 13: pumpkin farm (593 items) liep door in 3:17, en 388 items gingen in 2 shulkers. Er ontbreekt vooral grass_block, want dat ligt niet in de kisten. Hij groef niets af. Haperingen: hij wilde een shulker neerzetten op de plek waar hij zelf stond, en twee keer gaf "Niets gepakt" een extra rondje.
- **Wat veranderde** `PlaceAt` stapt opzij (2 blokken, staanplek gecontroleerd) als zijn eigen lichaam de plek raakt. `Chest`: bij pakken zonder enige treffer één keer een seconde wachten en opnieuw kijken.
- **Getest** `java Build.java`, 353 controles. In het spel: ronde 14. Smelten via de smelter is in ronde 13 niet aan bod gekomen.

## 2026-12-23 · KLAAR · 0.9.20 elfde ronde op Stonehaven, haperingen gebundeld

- **Door** Claude
- **Aanleiding** Ronde 11: de opdracht werd goed gelezen ("kist ai test"), maar een shulker craften mislukte vier keer: "De werkbank ging niet open". Hij stond ongeveer 4,5 blok van de werkbank. Daarna stopte hij met de verkeerde reden "geen lege shulkerbox". Lopen naar base1: 7 keer vast. Uit ronde 8 tot 10: twee keer "draait rondjes" bij een kist, en mikken mislukt als er iets voor stond (dat liep vanzelf goed).
- **Wat veranderde** `Workbench.Craft`: elke 2 s zonder menu `Walk` dichterbij (1,8 en daarna 1,2 blok, tot 3 keer), met een logregel over waar hij op richt en op welke afstand. `Gather`: na een mislukte shulker-craft de reden onthouden, na 2 keer stoppen met die reden. `Skills.Walk`: geeft op na 2 keer vast als vliegen kan (Go vliegt dan). `Skills.look`: houdt de richting vast als het mikpunt recht boven of onder hem is.
- **Getest** `java Build.java`, 353 controles. In het spel: ronde 12.

## 2026-12-23 · KLAAR · 0.9.19 tiende ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 10: zelf een kist met label "ai test" neergezet. De opdracht in gewone woorden werd verkeerd gelezen: kist "ai", shulkerlabel "test". Met een rechtstreeks plan lukte het in 37 s: 15 items in shulker 89, in de kist "ai test". Wel haalde hij items uit shulker 88, een pakket dat nog op de grond stond.
- **Wat veranderde** `Plan.storeChest` neemt een label van meer woorden of tussen aanhalingstekens heel (tot het einde, een leesteken of "en/daarna/dan"). `Memory.mayTake` weigert ook een neergezet pakket.
- **Getest** `java Build.java`, 353 controles (twee woorden, aanhalingstekens, reeks sh1 tot sh5). In het spel: ronde 11.

## 2026-12-23 · KLAAR · 0.9.18 negende ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 9 (0.9.17): de auto crafter lukte in 39 s, 15 items in één gecrafte shulker, alleen waxed_copper_bulb mist (geen koper). Er werd niets uit pakketten of volle shulkers gehaald. Daarnaast: het personage stond stil onder water terwijl de client openstond, en de nieuwe shulker kreeg het nummer van een shulker met dezelfde inhoud in een kist.
- **Wat veranderde** `Brain.lifeguard`: zonder opdracht en onder water met minder dan driekwart lucht houdt hij de springtoets vast, tenzij jij een bewegingstoets indrukt. `Shulkers.observe`: een neergezette shulker neemt geen nummer over van een shulker die zeker in een kist ligt.
- **Getest** `java Build.java`, 350 controles. In het spel: nog te doen voor de redder.

## 2026-12-23 · KLAAR · 0.9.17 achtste ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 8: "pakket 84 tot 87" werkte en precies 3 zwart glas ging in de shulker. Daarna: crash in `Seq.titel` (lege lijst), een volle shulker uit een kist gepakt als "shulker_box", een stap die zwart glas uit een pakket wilde halen, en de shulker die na één item terugging omdat er 5 glas over was.
- **Wat veranderde** `Seq` veilig bij een lege lijst. `Gather.available` telt shulkers in kisten niet als grondstof; shulker craften plant zonder shulkers en alleen met stappen. `Memory.shulkerStock`/`packetsIn` trekken de inhoud van pakket-shulkers af (Gather.fetch, Brain.sources). `Deposit` meldt alleen vol als er minder in ging dan gevraagd.
- **Getest** `java Build.java`, 349 controles (pakket telt niet als voorraad, blijft na herstart). In het spel: ronde 9.

## 2026-12-23 · KLAAR · 0.9.16 zevende ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 7: 8 zwart glas (shulker op de tweede plek neergezet) en 2 crafters in shulker 10 lukten. De auto crafter: "geen vrije plek" terwijl hij vloog, materiaal uit pakketten van eerdere rondes, en 8 zwart glas weggelegd waar 3 gevraagd was.
- **Wat veranderde** `Memory.pakketten` (+ `Memory.current`, `packetItem`): Gather markeert zelf gevulde shulkers (zonder doel-label) als pakket; de kistmomentopname telt hun inhoud niet als voorraad en `fromShulker` pakt ze niet. Commando "pakket <ids>" / "geen pakket <ids>". `freeSpot` zoekt vanaf de grond als hij niet op de grond staat. `Skills.Chest` splitst ook bij wegleggen een stapel.
- **Getest** `java Build.java`, 346 controles. In het spel: ronde 8.

## 2026-12-23 · KLAAR · 0.9.15 zesde ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 6: shulker 19 ligt terug. De auto crafter faalde weer op "De plek voor de shulker is te ver" (zwart glas, comparators), 4 keer vanaf dezelfde stilstaande plek.
- **Wat veranderde** `PlaceAt` loopt bij een onbereikbare vloer eerst één keer dichterbij en logt plek, afstand en mikstralen. `fromShulker` probeert tot drie vrije plekken (`freeSpot` met overslaan).
- **Bekend, nog niet opgelost** Gather kan materiaal halen uit een shulker die bij een vorige opdracht als pakket is gevuld; en na "Deels gelukt" zegt hij nog "Klaar".
- **Getest** `java Build.java`, 346 controles. In het spel: ronde 7.

## 2026-12-23 · KLAAR · 0.9.14 vijfde ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 5: "ga naar base1" landt nu. Shulker 19 terugleggen lukte niet ("Ik ken geen plek met de naam -1776 64 -2987"). De auto crafter haalde de wither rose dichtbij, maar het neerzetten van die shulker faalde direct ("te ver"); 9 van 16 items, samenvatting zei "7 van 7".
- **Wat veranderde** `Plan.quickShulkerBack` + Leg met item "shulker#ID" (kist op coördinaten, anders laatst bekende kist, anders opslag). `leg_in_kist` accepteert coördinaten als plek. `fromShulker` loopt naar de vrije plek als die buiten bereik ligt. Gather-samenvatting begint met "Deels gelukt" als er soorten ontbreken.
- **Getest** `java Build.java`, 346 controles. In het spel: ronde 6 op Stonehaven.

## 2026-12-23 · KLAAR · 0.9.13 vierde ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 4 in "ai test": 32 zand smelten in shulker 6 lukte (na 30 s rondjes bij de invoerkist), de steenbrikkentoren (482 items) lukte maar liet een opgehaalde shulker in de inventaris, de auto crafter vloog 300 blokken weg voor 1 wither rose (gestopt). "ga naar base1" bleef 27 blokken boven de plek hangen.
- **Wat veranderde** `Gather.fetch` sorteert losse bronnen en shulkers samen op afstand (+24 voor een shulker). `Skills.fromShulker` in `OnFail`: bij een fout gaat de shulker terug. `World.usable` met steenzaag, slijpsteen, aambeeld, weefgetouw, kartografie- en smeedtafel. `Open` vliegt direct boven de kist als hij al vliegt. `GaNaar` vliegt na aankomst omlaag en landt alleen vlak boven vaste grond.
- **Getest** `java Build.java`, 344 controles. In het spel: ronde 5 op Stonehaven.

## 2026-12-23 · KLAAR · 0.9.12 derde ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 3 in "ai test": 4 chests (planken uit één shulker) en de kleinste schematic (18 pistons in een shulker, terug in de kist) lukten. "smelt 32 sand en doe het glas in shulker 6" kwam niet bij de invoerkist op de verhoging (rondjes springen), pakte toch 32 oud glas uit de uitvoer en meldde "Klaar". De bevestiging van een schematic noemde de lijst niet.
- **Wat veranderde** `Stations.MachineSmelt` controleert dat de invoer echt uit de inventaris ging (anders opnieuw, na twee keer mislukt). `Skills.Open` vliegt (als dat kan) boven de kist als mikken/lopen niet lukt. De bevestiging van een Materialen-plan toont soorten, totaal en de grootste posten.
- **Getest** `java Build.java`, 344 controles. In het spel: ronde 4 op Stonehaven.

## 2026-12-23 · KLAAR · 0.9.11 tweede ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Ronde 2 in "ai test": 4 chests, 16 zand smelten en 4 hoppers in shulker 10 lukten. "smelt 64 sand en doe het glas in shulker 6" smolt niets (pakte bestaand glas) en legde 82 in plaats van 64 weg. Planken kwamen 1 per kist uit vier kisten, en een dubbele kist telde dubbel.
- **Wat veranderde** `Plan.quickSmelt` met bestemming = Verwerk + Wegleggen. Gather `Deposit` legt hoogstens het nog gevraagde aantal weg. `Skills.Chest` pakt bij meer dan de helft van een stapel de hele stapel en legt het overschot terug. `Brain.sources` telt een dubbele kist één keer en de Maak-stap neemt liever één bron met genoeg (tot 16 blokken verder).
- **Getest** `java Build.java`, 344 controles. Verder direct in "ai test" op Stonehaven (Timon wil daar testen, niet in de eigen testclient).

## 2026-12-23 · KLAAR · 0.9.10 eerste ronde op Stonehaven

- **Door** Claude
- **Aanleiding** Eerste test op Timons server in de instance "ai test" (met zijn toestemming, zijn account): "craft 10 furnaces en doe ze in shulker 10" lukte. "craft 4 chests" deed niets (telde de 4 in zijn inventaris mee) en "smelt 16 sand" haalde geen zand; beide zeiden "Klaar". Met de furnaces al op zak keek Gather eerst in 10 onbekende kisten.
- **Wat veranderde** `Skills.craft`/`missing` en de Maak-stap maken N erbij (het item zelf telt niet als voorraad); de Maak-stap plant met inventaris plus bekende kisten (`Crafting.plan` raw), zodat hij planken uit een kist pakt in plaats van stammen te vragen. `Skills.Chest.strict()`: niets verplaatst = mislukt, gebruikt in Maak en Verwerk. Verwerk haalt eerst de invoer uit kisten en gebruikt `Stations.MachineSmelt` (wacht en vult bij) met het product uit `Plan.SMELT`. Gather slaat onbekende kisten over als alles al bij hem is.
- **Getest** `java Build.java`, 344 controles. Clienttest "basis": 4 chests erbij met 4 op zak en planken in een kist; "smelt 16 sand" → 16 glas.
- **Nog in het spel testen** Ronde 2 op Stonehaven.

## 2026-12-23 · KLAAR · 0.9.9 reparaties na Timons test op zijn server

- **Door** Claude
- **Aanleiding** Timon testte 0.9.8 op zijn server: "craft 10 furnaces in shulker 10" lukte pas de tweede keer, en smelten stopte zijn zand in een verkeerde kist. Logboek en twee video's bekeken.
- **Oorzaken** (1) `Plan.Maak` haalde alles uit de dichtstbijzijnde kist met het item, ook als daar te weinig lag (65 van 80). (2) `World.aimUse` koos een mikpunt vlak bij de rand van de kist, zodat een kleine afwijking de buurkist raakte. (3) `Machines.match` leerde naast een oven elk "erin, eruit" als smelter (shulkerbox erin, shells eruit), en `Plan.Verwerk` koos die boven de kisten met label "smelter invoer/uitvoer".
- **Wat veranderde** `Brain.sources` verdeelt over meer kisten. `aimUse` geeft voorkeur aan een mikpunt waar ±0,1 blok afwijking nog op hetzelfde blok valt. `Machines.smeltInput` (alleen wat in een oven kan) voor leren en kiezen; Verwerk neemt eerst de gelabelde smelter als geen machine het recept kent. Nieuw snelpad `Plan.quickSmelt`: "smelt N X (en doe het in …)" → met bestemming Gather met het smeltproduct, anders Verwerk. `withDestination` legt bij Verwerk het product weg, niet de invoer.
- **Getest** `java Build.java`, 344 controles. Clienttest "basis" (server, 150 ms): kistenmuur van dubbele kisten met 65 + 15 cobblestone → 10 furnaces in een shulker; "smelt 64 sand en doe het in een shulker" → 64 glas via de gelabelde smelter, niets in de verkeerde kist; menu's dicht.
- **Nog in het spel testen** Op zijn server in de instance "ai test".

## 2026-12-23 · KLAAR · 0.9.8 getest in een echte Minecraft-client op een server

- **Door** Claude
- **Aanleiding** Timon (21:25-22:32): pakken ging goed maar niet in de juiste shulker, een kist ging open in plaats van de werkbank, craften en menu's sluiten liep stroef, hij hakte hout terwijl er hout in een shulker lag. "Ga zelf door tot het werkt", en hij speelt op een server. Hij gaf de schematic Pumpkin_Dispensing_Variant, zijn smelter (bovenste dubbele kist invoer, onderste uitvoer, ovens en zij-hoppers vol bruin tapijt) en vijf andere schematics voor scenario's.
- **Hoe getest** Nieuwe testopstelling in `tools/clienttest` en `src/clienttest` (zie docs/CLIENTTEST.md): een echte client zonder scherm, met een losse server in hetzelfde proces en 150 ms vertraging. De mod krijgt de opdracht als chatzin en bedient alles via `Hands`. De testcode zet alleen de wereld klaar en kijkt achteraf in de kisten. De schematics van Timon staan niet in Git.
- **Gevonden en gerepareerd** Menu-klikken op een server (dubbele items in het raster, klikken wachten op `stateId`). Item bleef aan de muis (terugleggen in een harnasvak). Werkbank op een hopper of vóór een kist. Mikken tussen hoppers (`Open` loopt dichterbij en accepteert de andere kisthelft). Watchdog stopte de hele opdracht (nu `unstick`, alleen dat item). Volle inventaris (eerst wegleggen wat niet nodig is). ToHotbar met volle hotbar (SWAP). Shulkerbox als materiaal (los in de kist). Opdracht weg na verbinding verbreken (`Brain.lost`, "@ai verder"/F10). Voorraad tot 1400 blokken ver (nu binnen 300 blokken van het begin, `-Daispeler.bereik`). De 30-secondentimer van `Open` liep tijdens lange tochten. Smelter gaf te snel op. Dubbele kist werd half onthouden. Shulker neerzetten naast een werkbank opende de werkbank. Schematicnamen met spaties, punten en plus.
- **Getest** `java Build.java`, 340 controles. In de client op de server, eindronde in één gedeelde wereld: craft, shulker, keten (schematic → shulkers → kist met label, voorraadshulker terug in zijn kist), alles in kisten 22/22, alleen in shulkers 13/13, volle inventaris 13/13, doelkist bijna vol 25/25 (in de tweede kist met hetzelfde label), gemengd (F10 pauzeert en hervat, 8/8 aanwezige soorten, ontbrekende gemeld), verbinding (na opnieuw verbinden afgemaakt). Pumpkin met verspreide voorraad (afstand, hoogte, water, kist achter een deur, shulkers in kisten, smelten via Timons smelter): 45 van 49; de ontbrekende zijn de expres niet klaargelegde shulkerbox en slime block, de wither roses uit zijn eigen shulker, en glass pane door de fout met de dubbele kist (gerepareerd). Herhaling met beide laatste reparaties in een nieuwe wereld: alle 42 soorten die te maken waren geleverd; de 7 andere zijn gemeld (geen steen, cobblestone, shulker shells, slime en de wither roses uit zijn eigen shulker). Menu's waren aan het eind steeds dicht.
- **Niet getest** Litematica zelf (de test geeft de materialenlijst via een testhaak), Meteor en vliegen, de dupers van de smelter (in de testkopie zijn 8 wandfakkels weggehaald en het tapijt met de hand gevuld), Timons echte server en plugins, mijnen (de platte wereld heeft geen steen).
- **Nog in het spel testen** De hele keten op zijn server met zijn eigen kisten en smelter.

## 2026-12-22 · KLAAR · 0.9.7 schematic → shulkers → kist met label

- **Door** Claude
- **Aanleiding** Timon (21:32) wil elk shulker-ID kunnen noemen, en in één opdracht: materialen van een schematic met een naam halen en craften, alles in shulkerboxes, en die shulkers daarna in de kist met een label.
- **Wat veranderde** `Plan.storeChest` haalt "stop de shulkers in de kist met tag Y" uit de zin, voordat het shulkerlabel gelezen wordt. `Plan.norm` maakt van "shulker boxes" één woord. `Materialen` en `Wegleggen` hebben een veld `kist`, en het taalmodel kan dat ook geven. `Gather` (veld `storeIn`) legt aan het eind de neergezette shulkers van deze opdracht (`ours`) in de dichtstbijzijnde kist met dat label en plek (`freeSlots`, met `planned`). Daarbij keert hij niet terug naar de kist van herkomst. Het overzicht vooraf noemt het aantal nodige shulkers en het aantal bekende lege. Zijn de lege op, dan craft hij er een (maximaal 4 keer), en anders stopt hij met het aantal dat nog nodig is. De schematicnaam wordt herkend na "met de naam" en ook bij "schemetic".
- **Getest** `java Build.java`, 335 controles, waaronder acht formuleringen (Timons zin letterlijk, nummers, reeksen, lijsten).
- **Nog in het spel testen** De hele keten met een paar lege shulkers en een gelabelde kist. Volle kist: gaat hij door naar de volgende met hetzelfde label?

## 2026-12-22 · KLAAR · 0.9.6 bestemming na craften, werkbank en nakijken

- **Door** Claude
- **Aanleiding** Timon testte "craft 64 chests en doe ze in shulker sh1": pakken ging goed, maar er ging een kist open in plaats van de werkbank, er werd niets gecraft en niets in sh1 gedaan.
- **Oorzaken** (1) `Plan.quickCraft` maakte alleen een `Maak`-stap; het deel "doe ze in shulker sh1" viel weg. (2) `Workbench.Craft` drukte elke 10 tikken op gebruiken, ook als het vizier nog op een kist naast de werkbank stond. (3) Na het klikken op het resultaat telde hij de craft mee zonder te kijken of de items er waren.
- **Wat veranderde** Nieuwe stap `Plan.Wegleggen` (items, shulkers, label) met `Plan.destination` en `Plan.withDestination`; Brain voert hem uit met `Gather` (die al shulkers op ID vindt, ook in kisten, en terugzet). `Leg` met een shulker-ID gaat ook via Gather. Werkbank: alleen klikken met de werkbank in het vizier, verkeerd menu sluiten en loggen. Craft telt pas na echte toename; Maak kijkt na en craft de rest nog één keer.
- **Getest** `java Build.java`, 325 controles (bestemming herkennen, plan krijgt wegleggen-stap). Logboek van zijn test niet gelezen: zijn pc was niet verbonden.
- **Nog in het spel testen** "craft 64 chests en doe ze in shulker sh1" met een kist naast de werkbank.

## 2026-12-22 · KLAAR · 0.9.5 lege shulkers zonder ID

- **Door** Claude
- **Aanleiding** Timon (21:22): nieuwe shulkers kregen het ID sh1 en hielden dat als er iets in ging. Hij wil dat lege shulkers geen ID hebben en pas een eigen ID krijgen als ze gebruikt worden.
- **Oorzaak** In 0.9.3 werd een oud label op afdruk (kleur + inhoud) het ID. Een lege rode shulker heeft de afdruk "red_shulker_box", dus elke nieuwe lege rode kreeg sh1. `syncShulker` schreef ook ID's op lege afdrukken.
- **Wat veranderde** `Shulkers.observe` geeft een lege afdruk geen nieuw ID en neemt er geen over van een andere plek (alleen dezelfde plek). Labels op een lege afdruk worden niet meer gemaakt en ook niet meer gebruikt. `Memory.nameShulkerAt` geeft een naam aan één neergezette lege shulker. Er is een migratie (`shulkerVersie` 2) die lege records en labels op lege afdrukken opruimt. De samenvatting van Gather noemt de gebruikte nummers.
- **Getest** `java Build.java`, 320 controles (lege krijgt geen ID, gevuld krijgt een nieuw nummer, leeggehaald op dezelfde plek houdt zijn nummer, oud sh1-label werkt niet op een lege, migratie).
- **Nog in het spel testen** Een lege shulker neerzetten en vullen: krijgt hij een nieuw nummer? En is de tooltip van een lege shulker leeg?

## 2026-12-22 · KLAAR · 0.9.4 doelshulker terugleggen

- **Door** Claude
- **Wat veranderde** `Gather` onthoudt uit welke kist een doelshulker kwam (`returnTo`). Is hij vol (Deposit) of is de lijst klaar, dan wordt hij opgepakt (`Skills.area`) en teruggelegd (`Chest`, op ID). Geeft de bekende inhoud geen vrij vak (`freeSlots`, 27/54), dan blijft hij staan en zegt de AI waar.
- **Getest** `java Build.java`, 315 controles. Er is geen eigen test, want dit hangt aan het spel.
- **Nog in het spel testen** Verzamelen in "shulker 5 tot 11" terwijl die in een kist zitten: neerzetten, vullen en terug in de kist. Probeer ook een volle kist.

## 2026-12-22 · KLAAR · 0.9.3 materialenlijst in de webui, shulkernummers, kistendatabase

- **Door** Claude
- **Aanleiding** Timon (21:00-21:05): materialenlijst in de webui met aanpassen en overslaan, alle kisten onthouden met wat erin zit, elke shulker een eigen ID (automatisch vanaf 1, in het spel en in de webui aan te passen) in plaats van shulkerlabels, en "in shulker 5 tot 11".
- **Laatste test (0.9.1, 20:18-20:27)** Er was nog geen logboek, want hij speelde nog met 0.9.1. Uit de opname: twee keer ~10 s stil bij "Ophalen" zonder een kist te openen. Oorzaak: het padzoeken vond de startknoop al goed (gemeten vanaf het midden van het blok), dus het pad was leeg, `Walk` zag dat als "geen pad", en `Open` probeerde het 4x. Nu stapt hij naar het midden van het blok. Pakken, craften en wegleggen werkten in die test wel.
- **Wat veranderde** `Shulkers` (observe/rename/unique, nummers via `shulkerTeller`, nooit hergebruikt). `Memory.observeShulkers` gebeurt bij elk kistmenu, elke neergezette shulker en elke seconde voor de inventaris. Het ID wordt gesynchroniseerd naar `shulkerLabels` en het plaatslabel, en `shulkerNiet` is "niet aanraken". Het shulkermenu heeft een ID-vak en een knop gebruiken/niet aanraken. `Gather.table/setWant/setSkip` en revisit zijn nieuw. Er zijn webacties materiaal, shulker_naam en shulker_uit, en webkaarten Materialenlijst (volle breedte) en Shulkers. `sameLabel` ziet "shulker 5" en "5" als hetzelfde. MAX_CHESTS is 20000.
- **Getest** `java Build.java`, 315 controles (nummering, verplaatsen kist → inventaris → neergezet en gevuld met hetzelfde ID, onzeker bij gelijke, geen hergebruik, uniek, "shulker 5 tot 11", oud label wordt ID). De webinterface is getest met nepdata in Chromium: tabel, aanpassen en hernoemen sturen de juiste acties, zonder JS-fouten.
- **Nog in het spel testen** Nummers bij het openen van een kist met shulkers, het ID-vak in het shulkermenu, de webui tijdens verzamelen (aanpassen en overslaan), en "doe het in shulker 5 tot 11". Doelshulkers in een kist worden eruit gehaald en neergezet, maar niet teruggelegd.

## 2026-12-22 · KLAAR · 0.9.2 deuren, eigen smelter, zelf hakken/graven, logboek

- **Door** Claude
- **Aanleiding** Timons test met 0.9.1 (video): hij liep vast en moest losgemaakt worden. Daarnaast vroeg Timon om bulk craften met de juiste aantallen, zijn smelter ("smelter invoer" en "smelter uitvoer", die soms items vasthoudt), ontbrekend hout en steen zelf halen, per item doorgaan tot het aantal klopt, en een uitgebreid logboek.
- **Oorzaak vastlopen** Op de video stond hij ~16 s met zijn gezicht tegen de muur van een dorpshuis, bij "Ophalen: 4x activator rail". De kist stond binnen, achter een dichte deur. Het padzoeken zag deuren als muur, dus kon hij niet binnenkomen (zelfde kist als in de test van 0.9.0).
- **Wat veranderde** Deuren en hekken zijn begaanbaar voor `Walk` (`World.door`): open en daarna weer dicht. `Open` stopt na 30 s dichtbij, en `Open.UNREACHABLE` laat Gather die kist overslaan. `Memory.role`/`labelledMachines` geven eigen labels met invoer/uitvoer de juiste rol. Nieuw zijn `Stations.MachineSmelt` (marge, echt tellen, bijvullen), `Resources` (Chop per soort met een natuurlijke-bladeren-check, Dig) en `Gather.toObtain`. `Crafting.pick` kiest bij niets op voorraad een stam en geen hout. `Chest` pakt precies het aantal. `Workbench` legt in één keer. Het logboek staat in `Log`.
- **Getest** `java Build.java`, 306 controles (rollen, paren, marge, plan zonder brandstof met smelter, berkenstammen, andesiet afgraven in plaats van craften).
- **Nog in het spel testen** Deur van het dorpshuis, de smelter (marge en bijvullen; of brandstof vanzelf gaat weet ik niet), hout hakken bij een berk, andesiet afgraven buiten de basis, en het logboek uitlezen na de test.

## 2026-12-22 · KLAAR · 0.9.1 bewegen: landen voor lopen, remweg, mikken door gras

- **Door** Claude
- **Aanleiding** Timons test met 0.9.0 (video, console, opname en pauzes.log): "er klopt nog niet veel van, vooral met het bewegen".
- **Bewijs uit de opname** Een halve minuut pendelen over 12 blokken terwijl flight aan stond: telkens 0,7 s vooruit met sprint tot 0,7 blok per tik, dan loslaten en 5 tot 7 blokken uitglijden (ongeveer 0,91 per tik). Daarvoor 25 s stil voor een kist in hoog gras.
- **Oorzaken** (1) `Skills.Walk` (via `Open`/`toSee`, ook in Mine) liep een pad af met Meteor Flight aan. (2) `Fly.brakeDistance` ging uit van 2,5 tikken remweg. (3) `World.aimFrom` mikte op vlakken van een vol blok (een kistdeksel ligt op 0,875) en gras blokkeerde de straal, dus `toSee` vond geen doel.
- **Wat veranderde** Walk landt eerst (Land, hooguit 3 pogingen) en wacht tot hij staat. Fly meet het uitglijden (`glide`, start 0,91) en remt op v·k/(1-k). `World.candidates(c, eye, pos)` gebruikt de echte vorm met 3x3 punten per zijkant. `sees` laat zacht spul zonder botsing door, en `softInWay` laat Open, Mine en UseBlock het eerst wegslaan.
- **Getest** `java Build.java`, 294 controles (de remwegtest past nu bij de meting).
- **Nog in het spel testen** Kisten bekijken in de kistenrij en in het gras, en naar een kist op 10-30 blokken vliegen zonder te pendelen.

## 2026-12-22 · KLAAR · 0.9.0 klikken in menu's, alle recepten, oven/steenzaag, kisten verkennen

- **Door** Claude
- **Aanleiding** Timons test 19:43 (0.8.9): opent kisten maar pakt niets; barrel "niet genoeg ingrediënten"; draait daarna rondjes. Timon (19:45-19:50): hij moet weten wat in kisten en shulkers in kisten zit, alle recepten kennen, labels algemeen (niet alleen sh1..sh5); rest eerst, losse bordjes daarna.
- **Bewijs** pauzes.log: 7x "1 klikken maar niets verplaatst"; opname: kisten geopend met de items erin, maar geen enkele klik van de AI (wel 95 directe QUICK_MOVEs in 0.8.7). Bytecode `AbstractContainerScreen.mouseClicked`: alleen knop 1/3 (InputConstants.MOUSE_BUTTON_LEFT/RIGHT) doet iets; `Hands.click` stuurde 0 (GLFW). Ook toetsen zijn in 26.x SDL-scancodes (Escape 41, Enter 40).
- **Wat veranderde**
  - `Hands.click` vertaalt 0/1 naar MOUSE_BUTTON_LEFT/RIGHT en MOD_SHIFT; `clickAt`, `scroll` erbij. LabelBox/LabelBoxMixin gebruiken `isConfirmation/isEscape`; Recorder F3 via `InputConstants.KEY_F3`.
  - `Recipes`: vanilla-recepten en item-tags uit `ServerPacksSource.createVanillaPackSource()` (reserve: het MC-jarbestand), soorten craft/smelt/cut; `Recipes.all` = vanilla + receptenboek. `Crafting.choose` kiest op berekende kosten (tekort, stappen, oven/zaag duurder); `pick` kiest per keuzevakje een item dat er genoeg is of helemaal te maken is.
  - `Stations.Smelt` (oven, brandstof precies genoeg met rechtsklik, wachten, resultaat eruit, rest terug) en `Stations.Cut` (recept aanklikken op 52+16·kolom, 14+18·rij, scrollen na 3 rijen).
  - `Gather` herschreven: verkent onbekende containers ≤32 blokken (`Peek`), haalt eerst op (los en via `Skills.fromShulker`), craft pas als alles er is; `planWith` voegt werkbank/oven/steenzaag en brandstof toe (vooraan); doel = gelabelde kist/shulker (shulkers eerst als gevraagd) of eigen neergezette.
  - `Skills.fromShulker` legt precies de opgehaalde shulker terug (op inhoud herkend), niet jouw eigen shulkers. `Skills.Chest` probeert één keer direct als klikken niets verplaatsten.
  - `Memory.forgetAt`; AiSpeler vergeet elke 2 s kisten/labels binnen 48 blokken waar geen container meer staat. `Plan.shulkerLabel` kent ook kisten/vaten; label in Materialen is "doel-label".
  - Brain meldt rondjes draaien (>720° in 10 s zonder 3 blokken op te schieten).
- **Getest** `java Build.java`, 294 controles, waaronder alle ~1.100 maakbare items plannen (<1 s), barrel/activator rail met de inhoud van kist A/B uit de test, werkbank → oven → steen → steenbakstenen, labelreeksen en -lijsten.
- **Nog in het spel testen** Pakken uit en leggen in kisten (shift-klik), craften in de werkbank, oven en steenzaag, shulker uit een kist halen en terugleggen, kisten verkennen bij het begin, label verdwijnt na het weghakken van een shulker.

## 2026-12-22 · KLAAR · 0.8.8–0.8.9 schematic-materialen in shulkers: hele keten nagelopen

- **Door** Claude
- **Aanleiding** Timons test met 0.8.7 (19:30, console + video + screenshot): plan zei "in shulkerboxen" zonder label; stop "geen lege shulkerbox" (klopte: de 2 paarse in zijn inventaris zitten vol wither roses); taalmodel-herkansing legde "shulker_box in sh2" (kan niet), meldde "Weggelegd: 26 items" terwijl sh2 leeg bleef, en daarna "Klaar".
- **Oorzaken en wat veranderde**
  - `Plan.shulkerLabel` kende "in de shulkers <naam>" niet → extra patroon; test met Timons letterlijke zin → label "sh1 tot sh5" → 5 gelabelde posities gevonden.
  - `Skills.Chest` telde klikken → telt nu het verschil in de inventaris; slaat shulkers over in een ShulkerBoxMenu; MELDING in pauzes.log als klikken niets verplaatsten.
  - `Brain.helped` sloeg de mislukte stap over → doet hem na de nieuwe aanpak opnieuw (`recovering` voorkomt eindeloos herkansen). Gather-stops beginnen met "Ik stop:" en gaan niet naar het taalmodel.
  - Kist openen op een server: `Skills.Chest` en de kistscan wachten tot `menu.getStateId() != 0` (inhoud ontvangen). Vermoedelijke oorzaak van "pakt niets uit kisten" op Timons server (niet bewezen: pauzes.log nog niet gelezen, pc offline).
  - Gather meldt vooraf al-bij-je / in bekende kisten / nog te doen; doel-shulkers (type shulker_box + label in reeks) zijn geen bron.
  - Gather: inhoud van shulkers in de inventaris telt als al binnen; lege shulkers in kisten als `shulker:leeg` in het kistgeheugen.
- **Getest** `java Build.java`, 270 controles. Geen echte spelrun mogelijk in de cloud.
- **Nog in het spel testen** Zelfde zin met sh1..sh5 neergezet: loopt hij naar sh1, vult hij hem, gaat hij door naar sh2.

## 2026-12-22 · KLAAR · 0.8.7 shulkerreeksen en neergezette shulkers

- **Door** Claude
- **Aanleiding** Timons test met 0.8.6 (19:25): vijf neergezette shulkers gelabeld sh1 t/m sh5, opdracht "in de shulkers met tag sh 1 tot sh 5". De AI stopte meteen ("geen shulker met ruimte") en zei toch "Klaar".
- **Oorzaak** Het label werd als één naam "sh 1 tot sh 5" gelezen, en Gather keek alleen naar shulkers in de inventaris en in kisten, niet naar neergezette shulkers met een positielabel.
- **Wat veranderde** `Memory.labelRange/labelIn/labelledAny` (reeksen en lijsten); Gather vult eerst neergezette shulkers met een passend label (binnen 160 blokken, volle overslaan); geen enkele shulker → `fail` met "Ik stop:" (Brain pauzeert zonder taalmodel-herkansing); `Plan.shulkerLabel` kent "tag" en lijsten.
- **Getest** `java Build.java`, 267 controles.
- **Nog in het spel testen** Dezelfde opdracht met sh1 t/m sh5 neergezet; vullen tot vol en doorgaan naar de volgende.

## 2026-12-22 · KLAAR · 0.8.6 shulkerlabels in het menu, label gaat mee

- **Door** Claude
- **Aanleiding** Timon (19:19): shulkers labelen in het menu zoals kisten (niet via een aambeeld), label moet blijven bij oppakken (19:19: "als het niet kan is dat niet extreem erg"); tekst viel buiten het labelvak.
- **Wat veranderde** `Memory.shulkerLabels` (kleur + inhoud → label, `shulkerPrint`), bijgewerkt elke 10 tikken terwijl een neergezette shulker open is (oude afdruk vervalt); een shulker zonder positielabel krijgt bij openen zijn label terug. `Skills.shulkerLabel(stack, memory)` (aambeeldnaam of afdruk), gebruikt in Gather en het kistgeheugen (`shulker#`). Tooltip "AI-label" via Fabric `ItemTooltipCallback`. Labelvak 130x20, kortere hint.
- **Grens** Shulkers met dezelfde kleur en precies dezelfde inhoud (bv. twee lege rode) zijn niet te onderscheiden; de server stuurt geen eigen id mee en de mod mag het item niet aanpassen.
- **Getest** `java Build.java`, 263 controles.
- **Nog in het spel testen** Label op een shulker, oppakken, tooltip, ergens anders neerzetten en openen; labelvak ziet er netjes uit.

## 2026-12-22 · KLAAR · 0.8.5 shulkers met een label gebruiken

- **Door** Claude
- **Aanleiding** Timon (19:16): shulkers labelen en zeggen dat hij die moet gebruiken.
- **Keuze** Het label van een shulker = zijn eigen naam (aambeeld, `CUSTOM_NAME`). Een positielabel zou weg zijn zodra de shulker verhuist; de naam gaat mee.
- **Wat veranderde** `Plan.shulkerLabel` ("shulkers met label X", "genaamd X", "in de X shulkers"), `Materialen.shulkerLabel`, planner-veld `shulker_label`. `Gather.usable`: shulker met die naam en ruimte (zonder label: leeg). Kistgeheugen houdt `shulker#<naam>` bij. `Memory.sameLabel`.
- **Getest** `java Build.java`, 261 controles (nieuw: shulkerlabels).
- **Nog in het spel testen** Materialen in shulkers met een naam; ophalen uit een kist; volgende shulker als de eerste vol is.

## 2026-12-22 · KLAAR · 0.8.4 neerzetten op gras, geen lege shulker

- **Door** Claude
- **Aanleiding** Video van Timon (17:33, 0.8.3): materialen in shulkers; hij liep 15 blokken opzij en stond 25 s bij "shulkerbox voor de materialen" tot de waakhond afging.
- **Oorzaak** `placeAim` keurt alleen een klik op een buurblok goed; op savannegras raakt de OUTLINE-straal het gras op de plek zelf → nooit een doel → `PlaceAt` bleef BUSY.
- **Wat veranderde** `placeAim`/`PlaceAt` accepteren een klik op een vervangbaar niet-lucht-blok op de plek (`softAt`); na 60 tikken zonder doel mislukt het. Gather: `Later` die controleert of er een lege shulker is, anders duidelijke fout en hele taak stopt. `spot()` vanaf het midden.
- **Getest** `java Build.java`, 255 controles.
- **Nog in het spel testen** Shulker neerzetten op gras; materialen verzamelen tot de eerste items in de shulker liggen; of pakken uit kisten nu werkt (MELDING-regels in pauzes.log).

## 2026-12-22 · KLAAR · 0.8.3 F10 start/pauze, geen muis-overname, labelvak, kistklik

- **Door** Claude
- **Aanleiding** Timon (17:27): pakt nog steeds geen items uit kisten; pauzeert steeds op "Left Button" (console: 1-2 s na elke start/verder); wil met F10 starten en stoppen; labelvak: na typen kom je er niet meer uit.
- **Wat veranderde** `Hands.humanInput`: muis (bewegen en knoppen) telt niet meer, alleen toetsenbord. `AiSpeler.f10`: ja / pauze / verder, Shift+F10 = stopAll. `LabelBoxMixin` ook op `mouseClicked` (buiten het vak klikken = eruit) en Escape haalt focus weg. `Chest`/`Store`: als een shift-klik twee keer niets verplaatst → `Brain.note` met `Hands.clickInfo` en daarna `Hands.quickMove` (zelfde ContainerInput.QUICK_MOVE die de shift-klik zelf geeft). Oorzaak van de niet-aankomende klik nog onbekend; de melding in pauzes.log moet het laten zien.
- **Getest** `java Build.java`, 255 controles, 18 mixin-doelen.
- **Nog in het spel testen** F10-cyclus; geen valse pauzes meer; items pakken uit kisten (en de MELDING-regels in pauzes.log); uit het labelvak komen.

## 2026-12-22 · KLAAR · 0.8.2 labeltekstvak en kistlabels in de wereld

- **Door** Claude
- **Aanleiding** Timon (16:04-16:05): labels in het spel op de kist zelf zetten; ook zichtbaar in de wereld, maar netjes en aan/uit te zetten.
- **Wat veranderde** `LabelBox` (EditBox, Enter/focus kwijt bewaart) boven het kistmenu; `LabelBoxMixin` op `AbstractContainerScreen.keyPressed` zodat E en cijfers naar het vak gaan. `ChestLabels` als Fabric HUD-element: projectie met `GameRenderer.projectPointToScreen`, alleen achter-de-camera wegfilteren, 16 blokken, vervagen, max 24. `Config.kistlabelsTonen`, chat "kistlabels aan/uit", sneltoets `key.aispeler.labels` (standaard geen toets).
- **Getest** `java Build.java`, 255 controles, 17 mixin-doelen.
- **Nog in het spel testen** Typen in het vak (E, cijfers, Enter, Escape); positie en scherpte van de bordjes; of ze kloppen bij een andere FOV of tijdens vliegen.

## 2026-12-22 · KLAAR · 0.8.1 shulkers in kisten, eigen kistlabels

- **Door** Claude
- **Aanleiding** Timon (16:00): hij moet de inhoud van shulkers in kisten zien (en gebruiken); eigen labels als "iron storage" die de AI koppelt en snapt.
- **Wat veranderde** `Skills.fromShulker` (shulker uit kist → neerzetten → eruit halen → oppakken → terug), gebruikt in Pak, Maak en Gather (`item@shulker` uit het geheugen). `Memory.accepts/labelWords/labelled` (stopwoorden, NL-woordenlijst, of wat er al in ligt), `Store.labelOf` (eigen label eerst, niet in opslag als een eigen-labelkist het wil), `chestNear` en `Context.place` vinden kisten op label, label in de situatietekst. Knop ✎ opent de chat met "@ai label ", commando `label <naam>`.
- **Getest** `java Build.java`, 255 controles (nieuw: eigen labels).
- **Nog in het spel testen** Shulker uit een kist gebruiken (neerzetten, oppakken, terugleggen); labelen via ✎ en chat; opruimen naar "iron storage".

## 2026-12-22 · KLAAR · 0.8.0 kisten labelen in het kistmenu

- **Door** Claude
- **Aanleiding** Timon (15:57): kisten labelen via het menu van de kist, zodat de AI weet waarvoor een kist is; standaard opslag.
- **Wat veranderde** `Memory.labels` (per dimensie+positie; opslag wordt niet bewaard), `Memory.LABELS` opslag/invoer/uitvoer/niet aanraken, `mayTake`. Knop via Fabric `ScreenEvents.AFTER_INIT` + `Screens.getWidgets` boven het menu (positie van `lastUsed`). `Store.allowed` (alleen opslag, beide helften), Gather en `Brain.nearest` filteren.
- **Getest** `java Build.java`, 250 controles (nieuw: labels).
- **Nog in het spel testen** Of de knop goed staat bij kisten, vaten en shulkers van mods, en dat AI-klikken in het menu er niet door gestoord worden.

## 2026-12-22 · KLAAR · 0.7.9 schematic-materialen zonder wachten

- **Door** Claude
- **Aanleiding** Timon (15:53): materialen verzamelen bleef op "Litematica telt de materialen van Unnamed nog", ook na "verder".
- **Oorzaak** `SchematicPlacement.getMaterialList()` geeft een `MaterialListPlacement`; die telt via `TaskCountBlocksPlacement` op de achtergrond en alleen in geladen chunks.
- **Wat veranderde** Is die lijst leeg, dan `new MaterialListSchematic(placement.getSchematic(), true)` (synchroon, hele schematic). Litematica-API gecontroleerd in sakura-ryoko/litematica tak 26.1.
- **Ook** Timon vroeg om de schematic bij naam en de materialen in shulkerboxen: `Plan.materials` haalt naam en "shulker" uit de zin; `ClientMods.named` zoekt plaatsingen en `schematics/**.litematic` (Levenshtein, kleine tikfouten); `Gather` met `shulkers` vult lege shulkers in een rij, vol = volgende.
- **Getest** `java Build.java`, 245 controles.
- **Nog in het spel testen** Materialen verzamelen bij naam, met een plaatsing die niet geladen is, en in shulkerboxen.

## 2026-12-22 · KLAAR · 0.7.8 lagen van 2, rijen van 1, per rij nakijken

- **Door** Claude
- **Aanleiding** Timon (15:49): hij werkt niet echt laag voor laag; lagen max 2 hoog, rijen van 1 blok breed, per rij kijken of hij blokken achterliet.
- **Wat veranderde** `Skills.MAX_LAYER = 2` (ook als hij een dikkere laag leerde), `stripWidth` altijd 1. `Mine.rowCheck`: bij wisselen van rij de vorige rij (`rowCells`) opnieuw scannen; gevonden blokken terug in todo en die rij eerst.
- **Getest** `java Build.java`, 240 controles (nieuw: rij van 1 breed en 2 hoog).
- **Nog in het spel testen** Of het rij voor rij netjes gaat en niet te traag wordt door het vele lopen.

## 2026-12-22 · KLAAR · 0.7.7 kisten echt vullen

- **Door** Claude
- **Aanleiding** Timon (15:42): hij opent kisten wel maar stopt er geen items in; minen nog niet netjes (wat precies: nog onbekend). Zijn pc was niet bereikbaar, dus geen opname of pauzes.log gelezen.
- **Oorzaak (code)** `Store` fase 1 stond leggen alleen toe bij hetzelfde item of een lege kist; anders kist dicht, "bezocht", volgende kist, en pas fase 2 als alle kisten binnen 200 blokken bezocht waren.
- **Wat veranderde** In een geopende kist met ruimte mag het item erin, tenzij een andere bekende kist (geheugen) dat item al heeft (`elsewhere`, per kist gecachet).
- **Getest** `java Build.java`.
- **Nog in het spel testen** Wegleggen in een kist met gemengde spullen.

## 2026-12-22 · KLAAR · 0.7.6 geen pauzes meer bij oprapen

- **Door** Claude
- **Aanleiding** Opname van Timons test 11:11-11:16 (0.7.3), gelezen van zijn pc.
- **Gezien** Tijdens het minen zeven keer 4 à 6 s tussen twee blokken; telkens één stapje en daarna 3,5 s helemaal stil (geen toetsen, geen muis). Dat is `Mine.collect`: items lagen een blok lager, `Walk.arrived` keurt ±2 hoogte goed, dus "aangekomen" zonder oppakken, tot de 80-tik-grens. Op weg naar de kist: 5 minuten stil op 1,5 blok van de kist (het ga_naar-doel was de kist zelf, al opgelost in 0.7.5).
- **Wat veranderde** Een item waarbij hij "aankomt" maar dat blijft liggen gaat op een overslalijst.
- **Getest** `java Build.java`.
- **Nog in het spel testen** Minen zonder pauzes van 3-4 s; het pauzelogboek moet dat bevestigen.

## 2026-12-22 · KLAAR · 0.7.5 pauzelogboek, vastzitten melden, ga naar een kist

- **Door** Claude
- **Aanleiding** Timon (11:15): nog lange pauzes tussen het minen; in de console van 0.7.3 kwam na "Ga naar <kist> → Leg alles ... in een kist" ruim twee minuten geen enkele melding.
- **Oorzaak (console)** Het taalmodel gaf als ga_naar-doel de coördinaten van de kist zelf; Go ging naar een massief blok en kwam nooit aan, zonder time-out of melding.
- **Wat veranderde** `Skills.standNear` voor ga_naar. Brain meet voortgang (positie, inventaris, taaktitel met tellers, menu); stilstand ≥ 1 s → `Brain.pauses` (webinterface, `aispeler/pauzes.log`, logs); ≥ 25 s → stap mislukt met `Task.doing()`. `doing()` in Mine, Seq, Store, Go. STATUS bevat geen echte coördinaten meer (regel uit CLAUDE.md).
- **Getest** `java Build.java`, 239 controles.
- **Nog in het spel testen** Het logboek tijdens minen en wegleggen; dat de 25 s-melding niet onterecht komt.

## 2026-12-22 · KLAAR · 0.7.4 weg naar de kisten en kisten openen

- **Door** Claude
- **Aanleiding** Timon (11:14, met 0.7.3, geen video): bij wegleggen zoekt hij geen (bestaande) weg naar de kisten en opent hij ze niet.
- **Oorzaak** Store en Chest keken alleen naar afstand (`World.reachable`), niet naar zicht; ver weg ging hij met Go recht naar de kist (sinds 0.7.3 vliegend zonder jouw route onder 48 blokken). Klikken gebeurde alleen als het vizier precies op de kist stond, zonder time-out als er iets tussen zat.
- **Wat veranderde** `World.aimFrom`; `Skills.toSee` (Walk met doel: plek met zicht op het blok); `Skills.Open` (ver: `Go(..., byRoute=true)` met jouw route voorop, dan toSee, kijken, rechtsklikken, na 3 s mis een andere plek, max 4 plekken). Chest en Store gebruiken Open; Store gaat bij mislukken door naar de volgende kist.
- **Getest** `java Build.java`, 239 controles.
- **Nog in het spel testen** Wegleggen naar kisten in zijn basis (binnen, achter muren), een kist achter een ander blok.

## 2026-12-22 · KLAAR · 0.7.3 vliegen naar dichtbij, overnemen, vastlopen bij hakken

- **Door** Claude
- **Aanleiding** Timon (11:02, video 10:58): "hij snapt het vliegen weer voor geen meter"; (video 11:02) vastlopen bij het hakken.
- **Gezien in de video's** 10:58: doel 40 blokken verder en 40 hoger. Over 30 s zwalkte hij zo'n 20 blokken heen en weer en steeg hij maar 9 blokken: hij volgde zijn eigen opgenomen route (Go → Follow, toegestaan tot 4x de rechte afstand), en Follow wilde elk punt tot op 1,1 blok raken. Daarvoor drie keer "Je nam het over (je muis bewoog 60 pixels)". 11:02: 30 s op dezelfde plek, weinig blokken: een doel binnen bereik maar achter een ander blok (aim null, Walk meteen "aangekomen") gaf een lus tot de time-out van 40 s.
- **Wat veranderde** `Skills.useRoute` (vliegend: alleen > 48 blokken en ≤ 1,6x + 16), `Skills.pursue` in Follow (vooruit, nooit terug, 3,5 blok marge vliegend). `Hands.takeover`: ≥ 6 ticks en > 200 px. Mine: verborgen blok naar later, time-out 12 s.
- **Getest** `java Build.java`, 239 controles (route-keuze, pursue, overnemen).
- **Nog in het spel testen** Vliegen naar het startpunt van een gebied, hakken in ruw netherrack.

## 2026-12-22 · KLAAR · 0.7.2 wegleggen in kisten binnen 200 blokken

- **Door** Claude
- **Aanleiding** Timon (10:49, video 10:47): items in kisten leggen werkt niet; binnen ~200 blokken vrije kisten zoeken, erheen, openen, erin.
- **Gezien in de video** Eerste "opruimen": meteen "Klaar" (geen bekende kist). Tweede keer: naar een volle dubbele kist met nether_bricks, kist open, ~10 s klikken zonder effect (Chest-taak klikte steeds hetzelfde slot), dan "Klaar" met de netherrack nog in de inventaris.
- **Wat veranderde** Nieuw `Skills.Store`: kisten/vaten uit geladen chunks binnen 200 blokken, score (item zit erin < leeg < onbekend < andere spullen in ronde 2), volle en bezochte kisten overslaan (dubbele kist als één), klik zonder effect = vol, reserve `Brain.stashTask` (shulker of nieuwe kist). `sortAway`, `storage`, Leg-zonder-plek en Opruimen gebruiken `storeTask`.
- **Getest** `java Build.java`, 234 controles.
- **Nog in het spel testen** Opruimen naast zijn kisten in de nether, een volle kist, en een kist die hij nog niet kende.

## 2026-12-22 · KLAAR · 0.7.1 vloeiender minen, oprapen, nalopen, lava buiten bereik, zonder focus

- **Door** Claude
- **Aanleiding** Timon (10:37-10:39, video 10:35 met netherrack): minen moet vloeiender, spullen tegelijk oprapen, lava buiten bereik lukte niet, doorgaan zonder focus, en hij vergeet blokken in een laag.
- **Gemeten in de video** Geen lange stilstand in 33 s: camera beweegt steeds (beelddiff per 0,1 s), ongeveer 3 blokken per seconde netherrack, staand. Drops bleven liggen. Het "wachten" zit dus in draaien plus loslaten/opnieuw aanvallen per blok.
- **Wat veranderde** Mine: na breken direct volgende doel in dezelfde tick zonder release (`chain`); `collect()` elke ~20 blokken, max 4 s, items binnen 7 blokken; `recheck()` bij laagwissel en einde, max 2x per blok. `Plug` gaat met `reach()` (Walk) of Fly binnen bereik, max 20 s. Brain zet `pauseOnLostFocus` uit tijdens een taak en zet hem terug; sluit een PauseScreen als het venster niet actief is. `Hands.hold` drukt opnieuw in als Minecraft de toets losliet.
- **Getest** `java Build.java`, 232 controles.
- **Nog in het spel testen** Tempo en oprapen bij netherrack; lava dichtmaken op afstand; alt-tab tijdens een taak.

## 2026-12-22 · KLAAR · 0.7.0 praten en uitleggen

- **Door** Claude
- **Aanleiding** Timon (10:34): gewoon dingen tegen hem kunnen zeggen en uitleggen.
- **Wat veranderde** `Memory.uitleg` (max 60, per wereld) met note/notes/forgetNote/forgetNotes. Planner SYSTEM: antwoord `{"onthoud":..,"antwoord":..}` bij uitleg en `{"antwoord":..}` bij een vraag; `finishThinking` handelt die af zonder plan. Situatie bevat "Wat de speler je uitlegde". Commando's: "onthoud dat ...", "uitleg", "vergeet uitleg <n>", "vergeet alle uitleg".
- **Getest** `java Build.java`, 232 controles.
- **Nog in het spel testen** Of Qwen uitleg en vragen goed van opdrachten onderscheidt, en of hij zich aan een regel houdt bij een volgende opdracht.

## 2026-12-22 · KLAAR · 0.6.9 meekijken is alleen kijken

- **Door** Claude
- **Aanleiding** Timon (10:30): bij meekijken ging hij zelf eerst dingen doen en hakken; bij meekijken moet hij alleen kijken.
- **Wat veranderde** `Approach.watching/watchTopic` herkent meekijken in allerlei woorden; dan een meekijk-klus zonder soort (soort volgt uit wat hij ziet, vanaf 6 handelingen). `quietForWatch` stopt alles wat liep. `watchOnly()` blokkeert `start`, "ja" en agent-stappen. `plan()` beëindigt het meekijken (opslaan) bij een nieuwe opdracht.
- **Getest** `java Build.java`, 228 controles.
- **Nog in het spel testen** "kijk je mee" tijdens een lopende taak, en daarna "klaar".

## 2026-12-22 · KLAAR · 0.6.8 overnemen via fysieke muis, "kijk je mee hoe ik ..."

- **Door** Claude
- **Aanleiding** Timon (10:19-10:24, met 0.6.5): tijdens het hakken van een MiniHUD-box in de nether kwam twee keer "Je nam het over (je drukte Left Button in)". "kijk je mee hoe ik deze minihud box uit mijn" werd een graafopdracht.
- **Wat veranderde** `Hands.humanInput`: muisknoppen via `glfwGetMouseButton` (reflectie), pas na 5 ticks vasthouden; de onButton-route uit 0.6.5 is weg. `Approach.LEAD`: "kijk (je) mee / let op / leer / onthoud (hoe|terwijl|als) ik <klus>".
- **Getest** `java Build.java`, 225 controles.
- **Nog in het spel testen** Of "Je nam het over" nog onterecht komt tijdens minen; meekijken met de nieuwe zin.
- **Open vraag** Welke mod de nep-klik geeft is onbekend (vermoedelijk een mod die MouseHandler.onButton aanroept, of een echte klik).

## 2026-12-22 · KLAAR · 0.6.7 zelf schakelen tussen vliegen en staan bij minen

- **Door** Claude
- **Aanleiding** Timon (10:23): hij moet zelf schakelen tussen vliegen en op de grond staan.
- **Oorzaak** Mine zette vliegen alleen aan als lopen mislukte en nooit uit (alleen sneaken bij creative), dus met Meteor Flight hakte hij in de lucht (5x trager).
- **Wat veranderde** Nieuw `Skills.Land` (Meteor-toets of creative sneaken en dubbel springen) met `groundBelow`. Mine landt als het doel binnen bereik is en er grond onder hem is (max 3 mislukte pogingen). Vliegt weer bij > 14 blokken, als het blok > 3 hoger ligt, of als hij al vliegt vanaf 6 blokken. Vizier-blok alleen binnen de huidige laag en strook.
- **Getest** `java Build.java`, 222 controles.
- **Nog in het spel testen** Landen met Meteor Flight tijdens minen, en of hij niet heen en weer schakelt.

## 2026-12-22 · KLAAR · 0.6.6 minen in lagen

- **Door** Claude
- **Aanleiding** Timon (10:21): bij minen hakt hij "zomaar een beetje"; hij wil lagen, de AI mag zelf de hoogte en breedte kiezen.
- **Oorzaak** `Mine.choose` gaf een blok één laag lager maar 40 punten straf, tegen graden draaien; een makkelijk te raken lager blok won dus vaak. Ook pakte hij bereikbare blokken uit elke laag voordat hij naar de bovenste liep.
- **Wat veranderde** `Mine.slice`: alleen de bovenste `layerH` lagen, en bij brede gebieden alleen de huidige strook van `layerW`, slangsgewijs per laag. `Skills.area` zet layerH = geleerde laagdikte of 3 en layerW = 5 (0 als het gebied ≤ 9 breed is). `Approach.layer` leert de laagdikte uit zijn breken (mediaan van het hoogteverschil per 16 blokken), opgeslagen als `Aanpak.laag`.
- **Getest** `java Build.java`, 222 controles.
- **Nog in het spel testen** Of het tempo hoog blijft met lagen en stroken, en of de lagen er netjes uitzien.

## 2026-12-22 · KLAAR · 0.6.5 één stopknop, geen valse "Je nam het over", Xaero-waypoints

- **Door** Claude
- **Aanleiding** Timon (10:10, twee video's): de AI heeft nog moeite; hij wil met één knop de AI stoppen en ook via de webinterface. Daarna: Xaero-kaart en waypoints overnemen. In de video's: na "ga naar nether portal" in de overworld ging hij naar de netherkant-coördinaten (coördinaten van de netherkant), en craften van een iron pickaxe pauzeerde steeds met "Je nam het over (je drukte Left Button in)".
- **Wat veranderde** `AiSpeler.stopAll` (F10, `@ai stop`, web, /stop) wist ook agent, nadenken, wachtend plan en vraag. Web: rode knop "Stop AI" in de kop. `Hands.humanInput`: muisknoppen alleen via echte klik uit `InputMixin.Buttons` (`Hands.physicalClick`). `Memory.summary` toont van portalen geen bestemmings-coördinaten meer. `Plan.quickGo/coords/quickCraft` + snelle route in `plan()`. Brain Maak haalt ontbrekende grondstoffen uit bekende kisten (`Skills.missing`, `Skills.Later`). Nieuw `Xaero.java`: leest `xaero/minimap/<wereld>/dim%*/mw*.txt` (en oud `XaeroWaypoints`), kiest de map die bij het serveradres of de wereldnaam past, anders de laatst gewijzigde; elke minuut opnieuw.
- **Getest** `java Build.java`, 217 controles (snelle commando's, Xaero-parser met tijdelijke mappen).
- **Nog in het spel testen** F10 en de webknop tijdens een taak; of "Je nam het over" nog vanzelf komt; "ga naar de nether portal" in de overworld; "maak een iron pickaxe" met ijzer in een kist; of zijn Xaero-map gevonden wordt (`@ai ga naar <waypoint>`). Het precieze mapformaat van Xaero voor zijn versie is niet gecontroleerd.

## 2026-12-22 · KLAAR · 0.6.4 fout 500 van llama.cpp opgelost

- **Door** Claude
- **Aanleiding** Timon (09:56, schermafbeelding): elke vraag gaf fout 500 uit het Qwen4-chatsjabloon (regel 111, controle op 'off') met 0.6.3.
- **Wat veranderde** `Planner.noThinking` stuurt alleen `reasoning_effort: none` (geen chat_template_kwargs meer). `Planner.send/attempt`: bij 400 of 500 opnieuw met "low", daarna zonder. Foutmelding onderscheidt "server draait maar geeft fout" van "niet bereikbaar".
- **Getest** `java Build.java`. Niet tegen zijn server getest (niet bereikbaar vanuit de cloud).
- **Nog in het spel testen** Een opdracht met Qwen4 op 192.168.5.89:8080 en hoe snel het antwoord komt.

## 2026-12-22 · KLAAR · 0.6.3 weer de snelle manier, sneller antwoord, portalen

- **Door** Claude
- **Aanleiding** Timon testte 0.6.2 (video 09:45): stap voor stap "gaat voor geen meter" en is traag; hij wil de eerdere manier terug. In de video zocht de AI de nether portal door te gaan verkennen (portalen stonden niet in de situatie) en pauzeerde hij steeds met "Je nam het over".
- **Wat veranderde** Config `stapVoorStap` (standaard uit) vervangt `zelfSpelen`; `@ai zelf <doel>` start de stap-voor-stap-modus. `Planner.noThinking`: reasoning_effort low + chat_template_kwargs.enable_thinking=false voor Qwen; retry zonder bij 400. Memory.summary noemt portalen; Context.place vindt "portal/portaal" als dichtstbijzijnde portaal. Hands: overnemen pas bij 4 ticks en > 60 px; melding met de reden.
- **Getest** `java Build.java`.
- **Nog in het spel testen** "ga naar de nether portal", reactietijd met Qwen4, of "Je nam het over" nog vanzelf komt (de reden staat nu in de melding).

## 2026-12-22 · KLAAR · 0.6.2 handelingen gekoppeld aan wat ze opleveren

- **Door** Claude
- **Aanleiding** Timon (09:32): "kijk je mee" is vooral voor specifieke dingen zoals een farm gebruiken, zodat de AI weet welke handelingen wat opleveren en ze zelf inzet als hij het nodig heeft.
- **Wat veranderde** `saveEscort` maakt een `Memory.Skill` "<plek> gebruiken" (ga_naar + blokhandelingen ter plekke via een `escortJob`-Approach + gebruik_farm) met "levert op: ...". `finishJob` meet de inventaris- en xp-winst (`yields`) en zet die in de vaardigheid. `Agent.prompt` toont altijd de bronnen ("item ← vaardigheid").
- **Getest** `java Build.java`, 206 controles.
- **Nog in het spel testen** Meekijken naar een farm met een knop/hendel, daarna een doel geven dat die items nodig heeft.

## 2026-12-22 · KLAAR · 0.6.1 voordoen wordt een vaardigheid

- **Door** Claude
- **Aanleiding** Timon (09:30): "kijk je mee" is hoe hij de AI iets nieuws leert; wat er al kan blijft.
- **Wat veranderde** `Approach` bewaart de volgorde van breken/neerzetten/rechtsklikken en `demo()` maakt er stappen van (graaf_gebied over een reeks breken, plaats_blok, gebruik_blok, ga_naar bij afstand > 12; max 40). `finishJob` slaat dat op als `Memory.Skill` met de naam van de klus. Neerzetten registreert het item (niet het blok). Rechtsklik zonder neerzetten = `used`.
- **Getest** `java Build.java`, 204 controles.
- **Nog in het spel testen** Voordoen + klaar, daarna hetzelfde vragen.

## 2026-12-22 · KLAAR · 0.6.0 de AI speelt zelf (beurten met terugkoppeling, eigen vaardigheden)

- **Door** Claude
- **Aanleiding** Timon (09:25-09:29): niet steeds functies toevoegen; de AI moet zelf leren en de game echt zelf spelen.
- **Wat veranderde** `Agent` (doel, beurten met denk/stappen/uitkomst, vaardigheden kiezen en opslaan). `Planner.AGENT` + `Planner.agent` (zelfde bouwstenen + breek_blok, plaats_blok, craft, gebruik_blok, vaardigheid; antwoord met denk/stappen/klaar/zeg/vraag); `Planner.send` gedeeld. AiSpeler: vrije opdrachten → `startAgent`; na elk plan de uitkomst terug (berichten die de AI zei, gelukt/mislukt via `brain.helper`); "ja" geldt voor de rest van het doel; `completeAgent` slaat `Memory.vaardigheden` op. `Plan`: stappen Breek, Plaats, Maak, GebruikBlok; actie "vaardigheid" voegt eerder gelukte stappen in. `Skills.UseBlock`, `Skills.craft`. `AiSpeler.nearby` in de situatie. Config `zelfSpelen` (standaard aan).
- **Getest** `java Build.java`, 202 controles.
- **Nog in het spel testen** Alles, vooral: snelheid per beurt met Qwen4 (reasoning low), of het model geldige stappen kiest, mislukking → nieuwe beurt, vaardigheid opnieuw gebruiken.

## 2026-12-22 · KLAAR · 0.5.0 materialen van een schematic verzamelen en craften

- **Door** Claude
- **Aanleiding** Timon (09:15): "craft alle items van deze schematic", alles bij elkaar zoeken, craften en in aparte kisten stoppen.
- **Wat veranderde** `ClientMods.litematicaMaterials` (DataManager.getMaterialList, anders de geselecteerde plaatsing; getMaterialsAll/getStack/getCountTotal via reflectie). `Crafting` (puur: plan met tussenproducten, alternatieven, ontbrekend, vakken tellen). `Workbench.recipes` (receptenboek: Shaped/ShapelessCraftingRecipeDisplay, SlotDisplay.resolveForStacks) en `Workbench.Craft` (inventaris of werkbank openen, klikken met `Hands.click(slot, knop)`, resultaat shift-klikken). `Gather` (per item porties: ophalen uit kisten, craften, eigen kist om de twee blokken in een rij). Stap `verzamel_materialen`, snelle opdracht.
- **Getest** `java Build.java`, 195 controles (craftplanning).
- **Nog in het spel testen** Alles: materialenlijst lezen, receptenboek op de server, klikken in het raster, werkbank zoeken/neerzetten, kisten in een rij, porties bij grote lijsten. Smelten via machines en farms zijn nog niet meegenomen in deze klus.

## 2026-12-22 · KLAAR · 0.4.2 grote gebieden opdelen

- **Door** Claude
- **Aanleiding** Timon (09:16): hele grote gebieden kunnen minen en de AI deelt het zelf op.
- **Wat veranderde** `Skills.sections` (plakken van 16 hoog van boven naar beneden, stukken 32×32 in slangenpatroon), `Skills.BigMine` (per stuk Terrain.survey, Go, area-Mine; geeft OPSLAG_NODIG door). Plan staat tot 1024 breed en 400 hoog toe. Planner: retry zonder reasoning_effort bij 400, nette fout bij leeg antwoord.
- **Getest** `java Build.java`, 186 controles.
- **Nog in het spel testen** Een box groter dan 64, overgang tussen stukken, opslag halverwege.

## 2026-12-22 · KLAAR · 0.4.1 jouw paden ook gedeeltelijk volgen

- **Door** Claude
- **Aanleiding** Timon (08:42): belangrijkst is dat de AI met zijn omgeving omgaat zoals hij, zijn paden volgt waar het kan, en zelf plannen maakt en problemen oplost.
- **Wat veranderde** `Routes.find`: zonder routecel bij het doel volgt hij de weg naar de cel die het dichtst bij het doel komt, als die minstens 30% en 8 blokken wint. `Go` gaat daarna zelf verder.
- **Getest** `java Build.java`, controles voor de goede en de verkeerde richting.
- **Nog in het spel testen** Een route die halverwege ophoudt.

## 2026-12-22 · KLAAR · 0.4.0 meekijken bij plekken en klussen, water weghalen

- **Door** Claude
- **Aanleiding** Timon (06:35-06:37): "ik ga naar de xp farm voor mijn tools, kijk je mee" moet plek en doel leren; hetzelfde voor klussen (water weghalen in de MiniHUD-box, schematic bouwen, minen); en hij moet altijd meekijken, de aankondiging maakt het alleen preciezer.
- **Wat veranderde** Nieuw `Escort` (aankondiging naar een plek: weg per dimensie-stuk, aankomst na 8 s stilstaan of "hier", dan tot 2 min kijken wat je doet) en `Approach` (klus: aankondiging of altijd-aan; breken/plaatsen in het gebied, vliegen, richting, beginplek, gereedschap; zonder aankondiging ingedeeld na 3 min stilte). Live hooks `AiSpeler.observeBreak/observeUse` (ook zonder opname). `Memory`: `paden`, `doelen`, `aanpak`, `spotFor`; `forget` wist ook spot/pad/doel. Routes krijgen de meegekeken wegen (`Routes.addTrail`). `Skills.Drain` (laag voor laag dichtzetten en weghakken), Graaf met blok water/lava, `Plan.fluidIn`. Repair vindt ook een xp-plek die anders heet; Pak haalt uit een farm als geen kist het heeft.
- **Getest** `java Build.java`, 181 controles.
- **Nog in het spel testen** Meekijken naar de xp farm (aankomst, houding, weg), klus aankondigen en `klaar`, altijd-meekijken-melding, water weghalen in een MiniHUD-box (randen eerst, Go naar onbereikbare blokken).

## 2026-12-21 · KLAAR · 0.3.5 shulkers, dichtstbijzijnde kist, zelf kisten zetten

- **Door** Claude
- **Aanleiding** Timon (22:27): "mine dat gedeelte uit en zet het in de dichtstbijzijnde kist, zijn de kisten te ver dan zelf nieuwe kisten", en shulkers zien en gebruiken. Alles moet ook uit zijn gewone spel geleerd worden.
- **Wat veranderde** `Skills.shulker/shulkerRoom/freeSpot/PlaceAt`. `Brain.stashHere` (shulker neerzetten, vullen, weer ophakken; anders kist of barrel neerzetten). `storage()` en stap "alles wegzetten" zonder plek: kist binnen 48 blokken, anders zelf wegzetten. Kistfoto's slaan shulkerinhoud op als `id@shulker`, situatie noemt shulkerinhoud in de inventaris.
- **Getest** `java Build.java`, 159 controles.
- **Nog in het spel testen** Shulker neerzetten en weer oppakken, kist neerzetten op een vrije plek, sorteren in de dichtstbijzijnde kist na Graaf.

## 2026-12-21 · KLAAR · 0.3.4 farms vastleggen, ontdekken en gebruiken

- **Door** Claude
- **Aanleiding** Timon (22:25): zelf leren van scenario's zoals de xp-farm (op een plek met een kijkhoek slaan geeft veel xp), en farms vastleggen met precieze plek, houding (crouch, liggen, minecart) en kijkrichting.
- **Wat veranderde** `Memory.Spot` (plek als double, yaw/pitch, houding, actie, effect, gezien). `onthoud` slaat een spot op. Nieuw `Effects`: elke seconde een meting (zonder AI-taak); 30 s binnen 1,5 blok zonder scherm en ≥40 xp-punten of ≥24 van één item → farm met actie uit `Recorder.attacks/uses` (nieuwe tellers). `Skills.Assume` (precies sturen, sneaken, instappen, draaien), `Skills.UseSpot` (slaan bij volle aanval op een wezen in het vizier, rechtsklikken of wachten), stap `gebruik_farm` en snelle opdracht "gebruik <farm> [n min]". `Repair` gebruikt de spot.
- **Getest** `java Build.java`, 159 controles.
- **Nog in het spel testen** Ontdekken in de echte xp-farm (drempel 40 punten/30 s), instappen in een minecart, kijkrichting, item-farm afk.

## 2026-12-21 · KLAAR · 0.3.3 machines afleiden en gebruiken

- **Door** Claude
- **Aanleiding** Timon (22:23): zelf links leggen, bijvoorbeeld zijn auto smelter: items in de input, gesmolten items uit de output.
- **Wat veranderde** Nieuw `Machines` (`related`, `kind`, `match`, `merge`, `forItem`). `AiSpeler.closeContainer`: verschil container/inventaris tussen openen en sluiten → `Deposit` of uitname; uitname die past bij een storting (≤30 min, ≤16 blokken, verwant item of oven in de buurt) → `Memory.machine`. Stap `verwerk` (smelt): Chest in invoer, Wait (1,5 s per item, 10-120 s), Chest uit uitvoer. Machines in de samenvatting voor het taalmodel.
- **Getest** `java Build.java`, 156 controles.
- **Nog in het spel testen** Herkenning bij de echte auto smelter (hoppers, meerdere ovens), wachttijd, ophalen.

## 2026-12-21 · KLAAR · 0.3.2 jouw routes volgen

- **Door** Claude
- **Aanleiding** Timon (22:20): het belangrijkste is dat hij leert hoe Timon obstakels neemt, bijvoorbeeld hoe hij vanuit een omgeving vaker naar de nether portal kwam.
- **Wat veranderde** Nieuw `Routes`: uit `tik` (pos, vlaggen; niet-AI) en `status`/`dimensie` per server een graaf van cellen (blokken) met stappen en aantallen; terugstap alleen als het geen val >1 was (of vliegend); vlieg-cellen. `find` = Dijkstra (vaker gelopen goedkoper) tussen cellen binnen 8 blokken van start en doel; `thin` houdt hoogtewissels en lopen/vliegen-wissels. `Skills.Follow` volgt waypoints (springen, sprinten, vliegen aan), `Go` probeert eerst jouw route, daarna gewoon. Opslag `geheugen/<server>-routes.json.gz` (max 250.000 cellen), geladen bij join, geleerd samen met de stijl.
- **Getest** `java Build.java`, 151 controles (trap terugvinden, terug langs dezelfde weg, geen weg terug na een val, waypoints).
- **Nog in het spel testen** Echte opnames → route naar de portal, volgen over trappen/bruggen, prestatie van zoeken bij veel cellen (gebeurt op de spelthread).

## 2026-12-21 · KLAAR · 0.3.1 terrein verkennen, beginplek, zelf vliegen of lopen

- **Door** Claude
- **Aanleiding** Timon (22:17): bij een opdracht zelf een plan maken op basis van het terrein en zijn aanpak, beste beginplek, hoogteverschillen en gevaren, zelf bepalen wanneer vliegen of lopen.
- **Wat veranderde** Nieuw `Terrain.survey` (gebied + rand van 1, tot 200.000 blokken): soorten, lava, water, grind, lucht, `bestStand` (ringplek of bovenop, score afstand + 3x hoogteverschil met bovenste laag), `preferFly`, tekst. `Skills.Go` (vliegen/lopen kiezen, lopen faalt → vliegen) en `Skills.Seq`. `Brain`: Graaf = Go(beginplek) + Mine met verslag in de chat; ga_naar en beweeg (zonder "vliegen") via Go. `Mine`: lopend geen plek → vliegend naast het blok. Bevestigingsbericht en situatie (MiniHUD-box) bevatten het verslag.
- **Getest** `java Build.java`, 146 controles.
- **Nog in het spel testen** Verslag bij een echte box, of de beginplek logisch is, wissel lopen → vliegen, situatie-scan niet te traag bij grote boxen.

## 2026-12-21 · KLAAR · 0.3.0 gevaren bij minen, jouw oplossingen, meedenken

- **Door** Claude
- **Aanleiding** Timon (21:59): bij minen rekening houden met hoogtes, gravel, water, lava; dat oplossen zoals hij, geleerd uit zijn acties, en de AI laten nadenken "wat kan ik in deze situatie doen".
- **Wat veranderde** Nieuw `Solutions` (+ `Solutions.Learner`): leert uit `breek`/`plaats`/`kubus`/`tik` (alleen niet-AI): lava/water erbij binnen 15 ticks na breken → binnen 80 ticks `plaats` (dichtmaken + blok), >2,5 blokken weg (weglopen) of niets; grind/zand opnieuw breken op dezelfde x,z (doorhakken) of fakkel. Bewaard in `stijl.json` (`oplossingen`). `Skills.Plug` + `placeAim` (door de vloeistof heen op de zijkant van het blok erachter mikken), `filler` (jouw blok eerst). `Mine`: na elk gebroken blok lava (en water als jij dat dichtmaakt) eromheen dichtmaken; `underFalling` → eerst opzij. `Brain.helper`/`helped`/`unhelped`: bij een mislukte stap (max 2x per stap) async het taalmodel met `situation` + `hazards()` + oplossingen; nieuw plan = oplossing + rest; breekt het plan iets terwijl de taak dat niet deed, dan pauzeren met uitleg.
- **Getest** `java Build.java`, 144 controles (nieuw: oplossingen leren, vallende blokken).
- **Nog in het spel testen** Lava dichtmaken tijdens uitgraven (mikken door de lava heen), opzij stappen onder grind, of oplossingen uit echte opnames herkend worden (drempels 15/80 ticks), meedenken bij een echte mislukte stap.

## 2026-12-21 · KLAAR · 0.2.15 xp-farm, gesorteerd opruimen, minder vaak overnemen

- **Door** Claude
- **Aanleiding** Timon (21:34-21:36): xp-farm leren en zelf repareren (Mending), inventaris gesorteerd in kisten, goed reizen; gesprekslog 21:21-21:28: "Je nam het over" vijf keer op rij onderweg naar de portal.
- **Wat veranderde** `Brain.repair` (elke 5 s als er geen bijtaak is; plek met "xp"/"ervaring" in de naam, `Skills.worn` 15%/40, Mending via `EnchantmentEffectComponents.REPAIR_WITH_XP`), `Skills.Repair` (dichtstbijzijnde `Enemy` binnen 3,2, slaan bij volle aanval, klaar bij 95%, max 6 min, mislukt na 60 s zonder mobs), `Skills.travel`. `Brain.sortAway`/`sortPlan`: per item de dichtstbijzijnde bekende kist met dat item (256 blokken), anders "opslag". Nieuwe stappen `repareer`, `opruimen`. `Hands.humanInput`: alleen met muis vast en venster actief, `takeover()` = 3 ticks bewegen en samen >30 px. `Fly` klimt over muren. Mine telt lege blokken.
- **Getest** `java Build.java`, 139 controles.
- **Nog in het spel testen** Repareren in de echte farm (staat hij goed, raakt hij de mobs), gesorteerd opruimen met meerdere kisten, of overnemen met de echte muis nog werkt, reizen naar de portal.

## 2026-12-21 · KLAAR · 0.2.14 sneltoetsen per menu

- **Door** Claude
- **Aanleiding** Timon (21:29): toetsen die dubbel staan moet hij leren in de menu's waarvoor ze bedoeld zijn.
- **Wat veranderde** `ClientMods.inMenu`: in een menu van mod X alleen functies van mod X als die er zijn. Mod-acties tonen "(in <scherm>)". De opname had het scherm al bij elke toets.
- **Getest** `java Build.java`, 132 controles.
- **Nog in het spel testen** Toetsen in menu's van verschillende mods (inventoryessentials, Meteor, Litematica) in de webinterface.

## 2026-12-21 · KLAAR · 0.2.13 zelf vliegen en sneltoetsen

- **Door** Claude
- **Aanleiding** Timon (21:22, 21:24), video 21:20 (Nether, oude JAR): "vlieg 10 oost 3 omhoog" faalde met "Ik vlieg niet" omdat hij Flight niet zelf aanzette; met Flight aan bleef hij onder het plafond hangen (y 121, doel 122). Wil vliegen als standaard voor verplaatsen, zelf kiezen bij minen, rekening houden met doorschieten. Webinterface toonde A/S/D als debugfuncties en Shift als inventoryessentials.
- **Wat veranderde** `ClientMods.flightKey()`: Meteor `Modules.get().get("flight").keybind` (isSet/isKey/getValue) via reflectie, anders `learnedFlightKey` (toets binnen 0,7 s voor een vliegmodule aan/uit, `Recorder.flightChanged`). `Fly` zet vliegen aan (toets of dubbel springen in creative), remweg `brakeDistance` (creative x10, anders x2,5), plafond/grond = klaar, stopt na 100 ticks zonder vooruitgang. `Brain`: beweeg/ga_naar (>8 blokken) vliegend als `canFly`. `Mine` vliegt naar verre blokken. `ClientMods.reacting` filtert toetsfuncties (debug alleen met F3, modfunctie op speltoets alleen in menu). Situatie voor het taalmodel noemt de vliegtoets.
- **Getest** `java Build.java`, 130 controles.
- **Nog in het spel testen** Meteor-keybind uitlezen (namen nagekeken in Meteor master: Modules.get(String), Module.keybind, Keybind.isSet/isKey/getValue), zelf Flight aanzetten, stoppen onder plafond, remmen met Meteor Flight, vliegen naar verre blokken bij uitgraven.

## 2026-12-21 · KLAAR · 0.2.12 vlotter graven en vliegen

- **Door** Claude
- **Aanleiding** Timon (21:16), video 21:11: graven in de MiniHUD-box traag met lange pauzes, vliegen gaat nog moeizaam. In de video: 25 van 36 blokken in ~25 s, daarna staren naar de lucht en lopen, en aan het eind "1 overgeslagen (onbereikbaar)" terwijl het blok voor zijn neus lag.
- **Wat veranderde** `Mine.nextTarget` kiest via `Mine.choose` het bereikbare blok met het minste draaien (hoogste laag eerst), anders het dichtstbijzijnde van de hoogste laag. Ander gewild blok in het vizier wordt meteen genomen. Slaan zodra het blok in het vizier is (geen stilstaan om te mikken). `World.aim` probeert naast het dichtstbijzijnde punt ook de zijkanten en het midden. Vliegend net boven de grond: sneaken om te landen (in de lucht 5x trager hakken). `Fly`: dichtbij bewegen met vooruit/achteruit/opzij zonder omdraaien, remweg uit de snelheid, sprint bij rechtdoor. `Walk` sprint altijd bij rechtdoor (niet meer afhankelijk van de geleerde stijl).
- **Getest** `java Build.java`, 124 controles (nieuw: keuze volgend blok, mikpunten, draaikosten).
- **Nog in het spel testen** Tempo graven MiniHUD-box; landen met Meteor Flight tijdens graven; Fly-stop zonder heen en weer; "Je nam het over" tijdens graven kwam in de video nog een paar keer voor (oorzaak onduidelijk: mogelijk eigen muis of V-toets).

## 2026-12-21 · KLAAR · 0.2.11 eigen versienummer per JAR

- **Door** Claude
- **Aanleiding** Timon (21:07) wil een versiegeschiedenis op GitHub: elke JAR een eigen nummer, niet steeds v0.2.0 vervangen.
- **Wat veranderde** Workflow vervangt een bestaande testversie niet meer (waarschuwt en maakt niets) en faalt als het bovenste stuk in CHANGELOG.md niet de versie is. CHANGELOG opgesplitst in 0.2.0 t/m 0.2.11, één nummer per commit die als testversie is uitgedeeld. Oude commits zijn achteraf gebouwd met hun nummer (alleen de versie aangepast) en als pre-release v0.2.0 t/m v0.2.10 op hun eigen commit gezet. 0.2.11 is dezelfde code als de JAR van 21:06.
- **Getest** `java Build.java` groen; releases zichtbaar op GitHub.
- **Nog in het spel testen** Niets nieuws; zie het stuk hieronder.

## 2026-12-21 · KLAAR · 0.2.0 webinterface en alle mods in de opname

- **Door** Claude
- **Aanleiding** Timon wil processen kunnen volgen en met de AI praten via een webinterface, en de opname moet interactie met al zijn mods zien, niet alleen Meteor.
- **Wat veranderde** `Bridge` serveert `assets/aispeler/web` (index.html, app.js, style.css) en `/api/toestand` + `/api/actie` (Origin moet het eigen adres zijn, sleutel uit de link achter `#`, CSP). `AiSpeler.web()` vult gesprek, plan, opname, geheugen, opnames en instellingen; `webAction()` voert acties uit. F12 / `@ai web` opent de pagina. Opname: `toets.functies` (alle KeyMappings op die toets met mod), `muisknop.element` (widget onder de muis met tekst en mod), `scherm.mod`/`titel`, nieuw `modinstelling` (configmap elke 5 s gescand, alleen bestandsnamen). Laatste mod-acties in de webinterface. Ollama werkt zonder instellen (`Config.OLLAMA`, terugval `MS_S1`, dan zoeken in het /24-thuisnetwerk naar poorten 11434/8080/1234 met controle op `/v1/models` (Timons server blijkt llama.cpp op poort 8080), `Planner.pick` kiest uit `PREFERRED`, `@ai model installeren` via `/api/pull`). Fase 5 begin: `Style` leert uit opnames (alleen ticks van jou, muis gevangen, geen scherm) per bakje resterende hoek de draaiverhouding, spreiding, max stap, zijwaartse afwijking, sprint- en springgedrag; `Skills.turn` en lopen gebruiken het; automatisch bij nieuwe opnames, `@ai stijl (leren)`, knop op de webinterface. Gebied uit MiniHUD-box (`ShapeManager.INSTANCE`, geselecteerde of eerste aanstaande vorm met `getBox()`) of Litematica-selectie (`DataManager.getSelectionManager().getCurrentSelection().getSelectedSubRegionBox()`), via reflectie, namen nagekeken in de broncode (sakura-ryoko, branch 26.4); `Plan.quickArea` herkent de opdracht zonder taalmodel. Eerste speltest (Timon, server, Nether): "vlieg 20 noord 3 omhoog met V" faalde op plek "hier" en de server werd niet gevonden (adres bleef localhost, testen hing). Screenshot 21:00: Meteor-modules en mod-acties alleen met opname aan, stijl alleen bij opstarten geleerd, oude spelerwaarden zonder wereld; nu `Recorder.watch()` zonder opname, statische mod-acties, `meteor`-status in de toestand, `learnStyle` na opname en elk half uur. Video 20:55 (MiniHUD-box 3x3x4 goed omgerekend, 36 blokken): na 4 blokken liep hij noordwaarts weg en hing; `Walk.goal()` voor Mine is nu oog-afstand ≤ bereik-0,6, Walk faalt na 4 keer pad af zonder aankomst, Mine probeert onbereikbare blokken aan het eind opnieuw. Timon 20:52: opname alleen in de browser (HUD-aanduiding en chatberichten weg, `note()` schrijft alleen naar het weblog); "kijkt naar" via `pick(128)` en wezens; portaal: wisselen van dimensie riep leave/join aan (taak stopte, portaal nooit opgeslagen) – nu dezelfde verbinding = doorgaan; planner krijgt voorbeelden en één herkansing met de foutmelding. Webinterface toonde opname altijd uit: `snapshot()` overschreef `opname` (map van `web()`) met een boolean; regel weg. Video 20:44: na elke opdracht meteen "Je nam het over" (muissprong bij sluiten chat) en "Geen pad gevonden" tijdens vliegen boven lava; opgelost met `Hands.settle()` (20 ticks muis negeren na menu/start/verder) en `Skills.Fly.to` voor ga_naar tijdens vliegen. Opgelost met `Plan.Beweeg`/`Plan.Toets`, `Skills.Fly`/`Skills.Press`, `Hands.pressRaw` (via `KeyboardHandler.keyPress`, geen chat/commando/gooi/escape), situatie bevat vliegen en Meteor-modules; zoeken slaat virtuele adapters over, onthoudt het gevonden adres, timeout 90 s. Workflow maakt bij push naar `claude/**` een pre-release v<versie> (vervangen bij elke push) en bij main de echte release.
- **Controle** 15 mixin-doelen, 119 controles geslaagd (nieuw: vliegen/toets-plannen, MiniHUD/Litematica-opdracht herkennen, box naar blokken, llama.cpp-modelnamen, server vinden op de juiste poort, stijl leren uit een nagebootste opname, modelkeuze, Ollama in het netwerk vinden, Ollama-download met voortgang, `<think>` negeren, webpagina zonder sleutel met CSP, `/api` alleen met eigen Origin en sleutel, mod-toewijzing van toetsen en configbestanden, configscan zonder eigen bestanden). Pagina met nagebootste toestand in Chromium bekeken (breed en smal), geen scriptfouten. **In het spel nog te controleren**: door een portaal met een lopende taak, of Meteor de virtuele V-toets oppakt en vliegen naar een punt netjes stopt, uitgraven van een MiniHUD-box en Litematica-selectie (randen precies goed?), of draaien met geleerde stijl natuurlijk oogt, F12 opent de browser, acties vanaf de pagina, `element` bij klikken in menu's van Meteor/Litematica/MiniHUD (eigen GUI's tonen soms alleen de klassenaam), toetsfuncties van mods die geen gewone Minecraft-toetsen gebruiken (malilib, Meteor-modulebinds verschijnen dan alleen als ruwe toets).

## 2026-12-21 · KLAAR · 0.1.1 na eerste speeltest

- **Door** Claude
- **Aanleiding** Timon speelde met Meteor (Prism): het aanzetten van Meteor-vliegen stond niet in de opname, hakken tijdens vliegen kreeg het label vliegen, F6 zette de opname uit zonder dat goed te zien was, en hij wil opnames op een andere schijf kunnen zetten.
- **Wat veranderde** Ruwe toetsaanslagen en muisklikken (`InputMixin`), eigen commando's vóór Meteor ze onderschept (`ChatMixin`), Meteor-modulestatus met hoe hij aanging (`ClientMods`, via reflectie), vlag 4096 voor een vliegmodule, label "hakken" gaat voor "vliegen" met `vliegend` erbij, instelbare `opnameMap`, duidelijke HUD bij opname uit, opname start bij iedere nieuwe wereld weer volgens `opnameStandaardAan`.
- **Controle** 15 mixin-doelen gevonden, 76 controles geslaagd. Namen in Meteor (`Modules.get`, `getActive`, `Module.name`) nagekeken in de broncode van Meteor. Grootte: nagebootst uur ongeveer 12 MB. **In het spel nog te controleren**: modulegebeurtenissen met Meteor, en of Meteor de toets- of chatinvoer niet eerder afvangt.

## 2026-12-21 · KLAAR · Eerste versie 0.1.0

- **Door** Claude
- **Doel en stand** Losse mod naast (niet gekoppeld aan) AutoPilot, volgens het plan "AI-speler-mod voor Minecraft". Fase 0 tot en met 3: skelet, achtergrondopname met labels, geheugen per server, opdrachten via `@ai` en het taalmodel. Daarbovenop eigen vaardigheden (lopen met padzoeken, graven, hakken, kisten, eten) die het spel alleen via virtuele toetsen en muis bedienen, doorspelen terwijl Minecraft op de achtergrond staat, en een lokale koppeling voor een extern programma.
- **Controle** `java Build.java` met JDK 25: 12 mixin-doelen gevonden, 70 controles geslaagd. **Nog niet in het spel getest**: zie [docs/TESTEN.md](docs/TESTEN.md).
- **Bekende grenzen** Padzoeken breekt en plaatst geen blokken (geen tunnels of torens). Bomen hakken bereikt alleen stammen tot ongeveer zes blokken hoog. Bouwen met Litematica en MiniHUD (fase 4), stijl leren (fase 5) en spraak (fase 6) volgen.
- **Volgende stap** Testprotocol in het spel doorlopen, opnamegrootte per uur meten, daarna fase 4.
