# Wijzigingen

Het bovenste stuk is de nieuwste versie. Elke versie krijgt een eigen nummer en een eigen release met de JAR en deze tekst: een testversie bij een push naar een werkbranch, de echte release na merge naar main.

## 0.15.65.210

- Gravel, sand en dirt: hij raapt weer na elke 20 blokken op. In .209 was dat 40, en op een helling was hij daardoor ruim een derde trager.

## 0.15.65.209

- Hij neemt per keer zoveel mee als er echt in de tas past. Eerst rekende hij ruimte voor de grondstoffen en het resultaat tegelijk, en halveerde hij tot het paste.
- Grote ritten: eerst de tas leeg, lege shulkers mee, onderweg vullen als de tas vol is, en thuis wegleggen.
- Packed ice hakt hij meteen waar het ligt (ice spikes, frozen peaks), in plaats van 9 keer zoveel ice. Is het nergens te vinden, dan gewoon ice.
- Smelter: tijdens lang smelten craft hij ander werk van de lijst, binnen 64 blokken van de smelter. Doorspoelen doet hij met een kist waar genoeg cobblestone in zit.
- Komt er niets meer uit de smelter, dan stopt hij met bijvullen, haalt hij terug wat nog in de invoerkist ligt en meldt hij het. Later probeert hij eerst 64.
- Planks: hij kiest de houtsoort waarvan het minst ontbreekt, in plaats van te gaan hakken.
- Shovels: meer reserve voor grote ritten, en hij maakt onderweg een nieuwe van wat hij bij zich heeft.
- Gaat een kist met lege shulkers een keer niet open, dan probeert hij die opnieuw in plaats van de hele lijst te stoppen.
- Een menu van een andere mod sluit hij na 5 seconden. Toetsen die jij niet noemde drukt hij niet meer in. Noem je een kist met coördinaten, dan gaat het in die kist.

## 0.15.65.208

- Concrete: gaat hij halverwege van zijn vaste plek weg (slapen, vluchten of spullen wegleggen), dan raapt hij bij terugkomst eerst de blokken op die er nog liggen. Na het dichtmaken van de kuiltjes kijkt hij nog een keer. Kan hij zijn plek even niet bereiken, dan probeert hij het opnieuw in plaats van de plek op te geven.

## 0.15.65.206

- Nieuw: "@ai de kisten op x y z t/m x y z mogen ondanks lava". Dan pakt hij ook uit een opslag naast een farm met lava. "mogen niet meer ondanks lava" zet het weer uit.
- Verse shovels legt hij niet meer weg als dubbel gereedschap zolang er een materialenlijst loopt.

## 0.15.65.205

- Zonder passend gereedschap hakt hij nu echt met een lege hand. Eerder won een bucket of zijn netherite pickaxe, omdat die in de hotbar stond, en die pickaxe sleet daarvan.
- Lukt het maken van iron shovels niet, dan maakt hij stone shovels.

## 0.15.65.204

- Concrete maakt hij nu in serie vanaf één vaste plek: water in een kuiltje, powder ernaast, hakken en meteen de volgende. Dat kost ongeveer 0,6 s per blok in plaats van 7,6 s. Daarna maakt hij de kuiltjes weer dicht en neemt hij het water mee.

## 0.15.65.203

- Voor clay, sand, gravel, dirt en mud maakt hij eerst shovels als hij er geen heeft, ook als ze halverwege opraken. Eerder hakte hij door met wat hij toevallig vasthield, zoals een water bucket.
- Moet iets echt met de hand, dan pakt hij een lege plek in de hotbar in plaats van een bucket, food of een sword.

## 0.15.65.202

- Liggen er maar een paar copper ores of iron ores in de kisten, dan mijnt hij de rest als raw copper of raw iron. Eerder sloeg hij het hele item over.

## 0.15.65.201

- Copper mijnt hij nu zelf (raw copper), short grass haalt hij met shears, en poplar zoekt hij in de juiste biome. Eerder sloeg hij die over of vond hij ze niet.
- Concrete maakt hij op open grond in plaats van tussen de kisten. Hij regelt eerst een volle bucket, en maakt er zelf een als die nergens ligt. Hij wacht tot het water weg is, zodat er geen blokken meer wegspoelen.
- Bij wheat neemt hij genoeg bone meal mee en maakt hij bij als het op is, in plaats van stil te blijven staan.
- Hij zoekt een uur lang niet opnieuw op plekken waar hij iets net niet vond.

## 0.15.65.200

- Komt hij uit een grot, dan gaat hij eerst recht omhoog tot boven het land en vliegt dan pas verder. Eerder vloog hij vanuit de opening steeds dezelfde grot weer in, en legde hij bijna een uur niets weg.
- Een shulker box zet hij rechtop neer door op de vloer te klikken. Gaat er toch een niet open, dan staat in het log waarom.
- Een opdracht van buiten het spel mag nu ook met "@ai" ervoor. Eerder begreep hij een lijst dan verkeerd.

## 0.15.65.199

- Het maximum van 8 nieuwe chests per dag geldt nu voor alles wat hij uit zichzelf neerzet, dus ook voor chests voor een lijst. Zijn eigen opslag en een chest die jij hem laat plaatsen tellen niet mee.
- Gaat één chest niet open, dan gaat hij met dezelfde soort door via een andere chest in plaats van de hele soort naar later te schuiven.

## 0.15.65.198

- Na het vluchten eet en herstelt hij eerst voordat hij weer aan het werk gaat. Heeft hij geen eten, dan haalt hij dat thuis.
- Hij neemt altijd minstens 16 stuks eten mee als hij thuis vertrekt, en kiest een kist waar genoeg in ligt.
- Een skeleton die van een afstand schiet, gaat hij achterna in plaats van door te graven.

## 0.15.65.197

- Hij houdt hooguit één bow op zak. De rest legt hij thuis weg, net als ander dubbel gereedschap, tenzij de lijst bows nodig heeft.
- Dubbel gereedschap gaat nu elke keer weg als zijn tas bijna vol is, niet alleen voor de eerste reis.
- Bij een grote soort blijft hij wegleggen als zijn tas vol is. Na drie keer sloeg hij de soort over.

## 0.15.65.196

- Zit zijn sword of axe niet in de hotbar, dan pakt hij die eerst uit zijn tas als hij aangevallen wordt. Hij vocht met een bow en kwam op 1,9 levens.
- In een grot gaat hij eerder weg: onder 10 levens, en met drie of meer mobs al bij 12.
- Mobs die tegen hem aan staan slaat hij eerst, daarna pas een witch verderop.
- Kan hij niet vluchten, dan vecht hij ook met weinig levens door in plaats van stil te staan.

## 0.15.65.195

- Een chest die hij zelf in een mijn neerzette houdt het hakken eromheen niet meer tegen. Daardoor vond hij geen deepslate meer.
- Haalt hij anderhalve minuut geen steen op een plek, dan zoekt hij een nieuwe plek in plaats van een half uur te blijven proberen.
- Slaat hij tijdens het hakken een soort over, dan gaat de rest van de lijst gewoon door.
- Vindplaatsen tellen nooit mee voor de 64 plekken, ook niet bij "onthoud".

## 0.15.65.194

- Een grote hoeveelheid slaat hij niet meer over na 12 goede ritten; alleen ritten die bijna niets opleveren tellen nog mee.
- Eten is klaar zodra hij gegeten heeft en duurt nooit langer dan 12 seconden. Eerst kon hij er tien minuten in blijven hangen.

## 0.15.65.193

- Is een plek voor stone, deepslate, andesite of ander steen leeg gehakt, dan graaft hij zelf 44 blokken verder (in vier richtingen) en onthoudt de nieuwe plek, in plaats van de soort over te slaan.
- Vindplaatsen die hij zelf onthoudt staan los van jouw plekken. Een volle plekkenlijst breekt geen klus meer af.
- Ligt er lava bij een chest, dan slaat hij alleen die chest over en niet een andere uit dezelfde ronde.

## 0.15.65.192

- Zijn de lege shulker boxes op, dan gaat hij eerst uit de grot en naar huis en maakt er meteen 4, met een eigen crafting table als er geen staat. Eerst stopte de hele lijst.
- Een lijst mag nu meer dan 30 shulker boxes maken.
- Staat er nog een ander menu open (bijvoorbeeld na het slapen), dan sluit hij dat eerst in plaats van te stoppen.

## 0.15.65.191

- Een witch binnen 10 blokken slaat hij meteen dood, ook met weinig levens, in plaats van ernaast te gaan eten.
- Na doodgaan haalt hij zijn spullen op en gaat daarna vanzelf verder met zijn opdracht. Gaat hij drie keer dood in een half uur, dan stopt hij met de opdracht.
- Shulker shells en chests blijven in de tas zolang hij er een shulker box van maakt.
- Een lijst stopt pas na vier mislukte shulker boxes op rij, niet meer na vier over alle dagen samen.

## 0.15.65.190

- Hij slaat nooit meer op een iron golem die toevallig voor hem staat (hij werd er bij het opruimen door doodgeslagen).
- "ruim je kisten op": een grote chest telt niet meer als "niet leeg te krijgen" omdat hij er vaker voor moest lopen.

## 0.15.65.189

- Geen kistenexplosie meer: met een volle tas legt hij nu ook dubbel gereedschap en eten in de nieuwe chest. Eerst bleef die leeg, bleef de tas vol en zette hij er steeds weer een bij.
- Hij gebruikt eerst een chest die hij eerder bijzette, en zet er hooguit 8 per etmaal bij.
- Hij onthoudt welke chests hij zelf neerzette (aispeler/eigen-kisten.txt).
- Nieuw: "ruim je kisten op". Hij haalt alleen zijn eigen chests weg: inhoud eerst naar een andere kist, nog eens kijken, en pas breken als hij leeg is. Chests met een eigen label en die van jou blijven staan.

## 0.15.65.188

- Kan de silk touch pickaxe niet meer op het anvil, dan maakt hij zelf een nieuwe (silk touch, efficiency 5, unbreaking 3) en gaat daarna verder. Lukt dat niet, dan probeert hij het drie uur later opnieuw en smelt hij zolang cobblestone.
- Is die pickaxe op, dan stopt stone hakken meteen in plaats van rond te blijven vliegen.
- Een opdracht met "zonder mending" start nu echt de vaste opdracht.
- Geen plek voor een crafting table terwijl hij zweeft: hij landt eerst op vaste grond in de buurt.
- Zonder bruikbare pickaxe begint hij met een wooden pickaxe, in plaats van eindeloos om cobblestone te vragen.

## 0.15.65.187

- Is zijn eigen silk touch pickaxe van diamond bijna op, dan maakt hij hem zelf heel met hooguit 4 diamonds op het anvil en gaat daarna verder. Ook als opdracht: "repareer je silk touch pickaxe met diamonds".
- "maak een diamond pickaxe met silk touch, efficiency 5 en unbreaking 3 zonder mending": dan koopt hij geen mending, en een bijna versleten pickaxe telt niet als de nieuwe.

## 0.15.65.186

- Eten in de linkerhand telt nu echt mee: hij eet het op als er verder niets is.
- Lukt eten niet, dan gaat hij eerst verder met zijn werk in plaats van het eindeloos opnieuw te proberen.

## 0.15.65.185

- Stone hakt hij met een silk touch pickaxe meteen heel, zonder smelter. Is die pickaxe bijna op, dan smelt hij weer cobblestone.
- Met een volle tas en genoeg grondstoffen maakt hij eerst wat hij heeft, in plaats van nog 64 te gaan halen.
- Bij een kist die niet te bereiken is slaat hij alleen die kist over, niet een andere uit dezelfde ronde.
- Een duidelijke opdracht start meteen, ook als er nog iets ouds in de wachtrij ligt.

## 0.15.65.184

- Met een volle tas hakt hij zich nu wel een weg uit een grot, zodat hij thuis kan wegleggen.
- Afsluiten gaat vlugger: van de blokkenkaart gaat alleen het nieuwe mee in een klein bestand. Eerder duurde het zo lang dat het spel als vastgelopen werd afgebroken.

## 0.15.65.183

- Kwam er water in een gang, dan begint hij binnen 6 blokken daarvan geen nieuwe meer, en plekken met water vlakbij slaat hij vooraf over.
- Na het wegleggen gaat hij terug naar zijn eigen gang en verder. Eerder telde de tijd van het wegleggen mee als "te weinig erbij" en gaf hij de gang op.
- Hij kiest alleen een gang waar hij door open ruimte bij kan, en geeft het na 12 s zonder dichterbij te komen op (was 40 s).

## 0.15.65.182

- Een volle tas met het item zelf: hij pakt dat eerst in, in plaats van steeds ritten van 64 te maken.
- De teller bij het hakken loopt door als er tussendoor iets in een kist gaat (stond een uur op 0/64).
- Vanuit een grot niet meer "thuis wegleggen" ver van huis: eerst naar buiten, dan opnieuw naar huis.
- Clay, glowstone en snow niet met silk touch, zodat de stukjes tellen.
- "Draait rondjes" alleen nog als er ook niets bijkomt.

## 0.15.65.181

- Heeft hij alleen een silk touch pickaxe, dan hakt hij stone daarmee en niet meer met de shovel. Voor cobblestone maakt hij eerst een gewone pickaxe.
- "je gear zijn van jou" vult de lijst van zijn eigen gear aan in plaats van hem te vervangen.

## 0.15.65.180

- Veel stone, deepslate, andesite, diorite, granite, tuff, netherrack en ander steen haalt hij nu met een gang van 3 breed en 3 hoog, zoals een speler. De spullen gaan vanzelf mee en tijdens de vaste pauze na elk blok draait hij al naar het volgende.
- In de clienttest: stone van 5.770 naar 8.209 per uur, deepslate 7.781 per uur (efficiency 5, zonder Haste).
- Lava die pas laat zichtbaar wordt maakt hij dicht, en daarna neemt hij een andere gang.

## 0.15.65.179

- Zijn eigen gear met enchants legt hij niet meer weg als "dubbel gereedschap" of omdat een plan dat bedenkt.
- Nieuw: "@ai pak je eigen gear terug uit x y z". Hij pakt alleen wat precies gelijk is aan zijn eigen gear die hij mist; netherite tools van jou blijven liggen.

## 0.15.65.178

- De laatste netherite upgrade template thuis blijft altijd liggen; een template in een kist ver weg telt niet meer mee.
- "@ai craft 1 netherite upgrade smithing template" werkt: hij maakt er met 7 diamonds en netherrack een bij.
- Hij maakt geen twee netherite pickaxes meer met dezelfde fortune of silk touch.
- Wheat verbouwen gaat door na de eerste oogst. Is er bij de opslag geen vrij gras, dan zoekt hij dat tot 160 blokken verderop.

## 0.15.65.177

- Staat er in de nether nieuwe lava op zijn weg terug, dan zoekt hij over zijn hele kaart een andere weg naar het portaal en hakt daarvoor zo nodig een paar blokken weg.
- Hij kiest geen portaal meer op het dak van de nether als hij eronder zit, en andersom.
- Uit de lava gekomen in een lage gang gaat hij weer verder in plaats van te blijven zweven.
- De lijst "nodig" bij gear telt mee wat hij al heeft.

## 0.15.65.176

- Phantoms: bij 14 levens of minder gaat hij omlaag en onder een dak of boom, en blijft daar eten tot hij weer heel is. Is er geen dak, dan graaft hij een gat met een blok erop en klimt daar later weer uit.
- Tijdens het vluchten blijft hij eten, ook als er nog mobs in de buurt zijn.
- Eten lukt weer als hij naar een blok kijkt dat de klik opvangt: hij draait nu echt weg.
- Zonder eten en ver van huis haalt hij op tijd eten, liefst uit een kist waar genoeg in zit.
- Na doodgaan zoekt hij zijn spullen op de grond onder de plek waar hij doodging, en pakt zijn gear eerst.
- "@ai gear aantrekken" werkt nu direct.

## 0.15.65.175

- Komt hij bij het wegleggen niet bij één shulker, dan gaat hij door met de andere en probeert hij die later nog twee keer.
- Volle shulkers die nog buiten staan tellen mee bij het natellen. Hij haalt spullen niet meer opnieuw als hij niet alles kon natellen.
- Hij smelt nooit gereedschap om tot nuggets, en maakt alleen ingots uit nuggets als er genoeg zijn. Daardoor vindt hij weer iron voor buckets.

## 0.15.65.174

- Zit zijn tas vol met spullen die de lijst later nodig heeft, dan legt hij die thuis weg in plaats van met een volle tas verder te gaan.
- Buckets vullen: hij maakt eerst ruimte, en zonder lege bucket gaat hij niet meer zoeken naar water of lava.
- "ga naar" met coördinaten die jij typt geldt in de wereld waar hij dan is, ook in de nether.
- Een nieuwe "ga naar" vervangt de vorige; hij vliegt daarna niet meer terug naar het oude doel.

## 0.15.65.173

- Moet hij tijdens een stap eerst terug uit de nether, dan slaat hij daardoor geen kist of item meer over: hij plant die stap daarna opnieuw.

## 0.15.65.172

- Belandt hij tijdens een stap voor de overworld toch in de nether, dan stopt hij na 2 seconden met die stap en gaat hij eerst terug. Eerst zocht hij daar minutenlang verder en raakte hij ver van zijn portaal.
- Doet een portaal er te lang over, dan stapt hij er eerst uit voordat hij opgeeft. Komt hij er toch doorheen, dan mag dat portaal weer gebruikt worden en gaat hij terug.
- Terug uit de nether kiest hij het portaal waar hij uit kwam als hij zijn eigen spoor nog heeft, hoe ver het ook is. Lukt een portaal niet, dan probeert hij het volgende.

## 0.15.65.171

- Voor een reis naar de nether legt hij eerst rommel thuis weg (te veel cobblestone, oud armor, losse spullen), zodat zijn tas daar niet te snel vol is. Eén stapel bouwblokken en wat de lijst nodig heeft gaan mee.

## 0.15.65.170

- Lege shulkers in de kist van de lijst: ook van een kleur die op de lijst staat gebruikt hij wat er over is. Hij onthoudt nu per kleur hoeveel er leeg zijn.
- Een gekleurde shulker box op de lijst telt mee als hij al leeg in de doelkist ligt.

## 0.15.65.169

- Lege shulkers in de kist van de lijst zelf (zoals "stone farm") gebruikt hij nu ook, behalve de kleur die op de lijst staat. Eerst zag hij die niet en craftte hij steeds nieuwe.
- Zonder opdracht en zonder mobs in de buurt begint hij niet steeds opnieuw met vluchten.

## 0.15.65.168

- Plekken in de nether waar mobs hem net sloegen onthoudt hij 20 minuten, ook na een herstart; zijn vliegroutes gaan daar liever omheen.
- Bij weinig hp zonder mobs in de buurt gaat hij meteen naar huis en eten, in plaats van eerst een halve minuut te wachten.

## 0.15.65.167

- Nooit zonder eten de nether in: hij haalt eerst eten. Bij minder dan 14 hp, of zonder eten en met honger, gaat hij meteen terug naar het portaal.
- Bij weinig hp stopt hij niet meer met "Noodstop" om te blijven hangen, maar gaat hij terug uit de nether, haalt hij eten, komt hij bij en gaat hij daarna verder met de opdracht.

## 0.15.65.166

- Valt de verbinding met de server weg tijdens een opdracht, dan verbindt hij zelf opnieuw (na 20 s, 1, 2 en daarna steeds 5 minuten, hooguit 12 keer) en gaat hij verder waar hij was. Niet na een kick of ban, niet als je op een andere plek inlogt, en niet als je zelf de wereld verlaat of de opdracht had gepauzeerd.

## 0.15.65.165

- Water en lava buckets: is zijn tas vol met volle buckets, dan legt hij die eerst in een shulker en gaat daarna verder. Eerst bleef hij hangen op "geen plek voor een volle bucket".
- Lege buckets legt hij niet meer weg terwijl hij aan het scheppen is; hij legt dan de grootste stapel weg, zoals logs. Eerst pakte hij dezelfde buckets steeds opnieuw.
- Bij het halen van buckets rekent hij met één per vak in plaats van 64.
- Loopt hij onderweg vast, dan slaat hij niet meer een verkeerde kist drie dagen over.
- Volle tas en geen vrij vak: hij gebruikt eerst de kisten die er al staan, en gaat pas daarna zelf een kist maken.
- Oud armor dat minder is dan wat hij draagt, mag hij dan wegleggen.

## 0.15.65.164

- De grote smelter werd na een geslaagde lading twee uur overgeslagen, omdat de paar extra items die erin bleven telden als stilstand. Dat telt niet meer mee. Voor hij de smelter stil noemt, kijkt hij eerst in de uitvoerkist, en dat oordeel geldt nog 30 minuten.
- Heeft hij zelfgemaakt armor in zijn tas dat beter is dan wat hij draagt, dan wisselt hij het zelf. Eerst trok hij alleen iets aan in een leeg vak, dus zijn netherite bleef in de tas terwijl hij diamond droeg.

## 0.15.65.163

- Hij bleef eindeloos heen en weer vliegen met "Mijn tas is vol", ook als er plek was (29-12: 10 uur op de comparator). Die stap wordt nu na het legen van de tas opnieuw gepland, en "vol" met 3 of meer vrije vakken stuurt hem niet meer naar huis.
- Lege shulkers pakt hij uit een kist die hij mag gebruiken, in elke kleur, in plaats van ze te willen craften.
- Een kist bijzetten: de plek kiest hij pas nadat hij de kisten heeft gehaald of gemaakt, en hij loopt vaker dichterbij voor hij opgeeft.
- Squids: hoe dieper hij is, hoe eerder hij omhoog gaat voor lucht. Hij jaagt niet dieper dan 12 blokken en gaat niet onder randen.
- Een kist dubbel maken: de tweede helft kijkt altijd dezelfde kant op.
- "Zet X weer aan" werkt meteen, ook als er geen lijst loopt.
- Bij een volle tas staat in de log wat erin zit.

## 0.15.65.162

- Zijn eigen netherite tools telden als die van jou, dus hij gebruikte en repareerde ze niet en zocht een nieuwe pickaxe. Wat hij zelf maakte mag hij nu gebruiken; jouw netherite blijft verboden, en netherite tools uit kisten pakt hij nooit.
- Een nieuwe gear-opdracht telt ook de stukken mee die hij al naar netherite bracht.
- Past iets niet meer in een kist, dan klikt hij daar niet op en gaat hij naar de volgende.

## 0.15.65.161

- Smelten: hij probeerde crimson en warped hout als brandstof, maar dat brandt niet. Gebeurt er 30 seconden niets, dan opent hij de furnace opnieuw; na een minuut haalt hij alles eruit in plaats van het achter te laten.
- Het log noemt per furnace wat erin ging, hoeveel brandstof, en wat er bij stilstand in lag.

## 0.15.65.160

- Netherite gear: hij smelt en upgradet eerst wat kan met de ancient debris die hij heeft, en gaat dan pas weer naar de nether. Lukt het graven niet, dan begint hij niet meer in de nether met zijn tas legen, maar gaat hij eerst naar huis.
- Ancient debris: na twee mislukte gangen neemt hij een ander stuk. Hangt hij boven lava, dan vliegt hij naar een nieuwe beginplek.

## 0.15.65.159

- Repareren in de xp farm: hij zag de guardians daar als aanvallers, pakte zijn axe en vocht door, zodat zijn pickaxe geen xp kreeg. Hij slaat ze nu met het gereedschap dat gerepareerd moet worden. Alleen met weinig levens verdedigt hij zich nog.
- Wordt er drie minuten niets gerepareerd, dan gaat hij verder met zijn werk.
- Blijven er na anderhalve minuut vechten mobs komen, dan gaat hij eerst door met waar hij heen moest.

## 0.15.65.158

- Ancient debris: hij liep drie kwartier heen en weer door dezelfde gangen. Hij onthoudt nu waar hij al was en graaft alleen nog naar nieuwe stukken, als het moet met een omweg om lava heen.
- Mislukt een stap van een gang, dan probeert hij dezelfde debris opnieuw in plaats van die meteen over te slaan. Routes naar debris verder weg vindt hij nu ook.
- Stopt een reis in de nether, dan gaat hij eerst naar huis voordat hij verder gaat met zijn netherite.
- Zijn eigen set telt pas als klaar als alle stukken netherite zijn.
- Het log noemt waarom hij debris afkeurt.

## 0.15.65.157

- Ancient debris: kan er bij het portaal geen gang naar beneden beginnen, dan zoekt hij in de geladen chunks een plek waar dat wel kan, vliegt daarheen en graaft daar. Eerst ging hij na een paar seconden met lege handen terug.
- Hij gaat pas naar de nether als templates, gold, emeralds en diamonds thuis liggen. Lukt het bij de ene kist niet, dan neemt hij de volgende.

## 0.15.65.156

- Uit een smalle nis (zoals de uitgang van de xp farm): hij bleef 4,5 minuut hangen omdat hij een paar honderdsten te ver opzij hing. Moet het precies, dan stuurt hij nu echt naar het midden. Botst hij tegen een rand, dan gaat hij eerst naar het midden van zijn vak.
- Een stap van een ingang telt niet meer als klaar als hij niet van zijn plek kwam.
- De bewaking tegen vastlopen let nu ook op als hij onderweg is tijdens repareren, ruilen of een xp-farm-taak.

## 0.15.65.155

- Hij vloog achteruit en daardoor drie keer zo traag, en miste kisten achter zich. Iets in het spel zette zijn kijkrichting elke tik terug, dus omdraaien lukte niet. Hij merkt dat nu binnen een paar tikken en houdt zijn eigen blik vast.
- In het log staat dan een regel BLIK met welke code zijn blik terugzette.

## 0.15.65.154

- Eigen netherite gear: stukken met alle enchants gaan alvast naar netherite, ook als één ander stuk nog iets mist. Dat stuk komt daarna weer aan de beurt.
- Hij wacht alleen nog op de villagers als hij emeralds tekortkwam, niet op een book dat niemand verkoopt.
- Kan hij niet bij de grindstone, dan zoekt hij een andere of zet hij er zelf een neer.

## 0.15.65.153

- De bewaking tegen vastlopen greep te vaak in: stilstaan vóór een reis telde mee, dus hij dacht op de eerste stap al dat hij vastzat. De tijd telt nu vanaf het vertrek.
- Verkopen: staat er een blok tussen hem en de villager, dan gaat hij na een halve seconde dichterbij staan of naar de volgende, in plaats van 4 seconden te blijven richten.
- Geen looppad gevonden: sneller opnieuw proberen (0,4 in plaats van 1 seconde).

## 0.15.65.152

- Netherite gear: hij maakt niet meer steeds hetzelfde stuk opnieuw. Had hij meer precies gelijke stukken bij zich dan hij volgens zijn lijst maakte, dan telde er geen een mee; nu telt het aantal dat hij zelf maakte.

## 0.15.65.151

- Vastlopen tegen een muur: na ongeveer 3 seconden (heen en weer: 5 seconden) laat de AI los, gaat een stukje terug en neemt een andere route. De plek waar het misging mijdt hij 2 minuten. Lukt het 3 keer niet, dan kiest de taak een andere plek.
- Oorzaak van 28-12 (vier minuten in een mijngang): springen op dezelfde plek telde als vooruitgang, en een pad dat midden in een sprong begon had een stap van 2 blokken hoog. Beide opgelost; een gang wordt pas berekend als hij stevig staat.
- Kaart: boven fences en walls is een half blok dicht, dus daar vliegt hij niet meer tegenaan. Bij vastlopen vergelijkt hij alle blokken om zich heen met het spel. Het logboek zegt bij MUUR waartegen hij vastzat.
- Nieuw: van elke chunk die ooit geladen was onthoudt hij welke soorten blokken erin zitten, hoeveel, en waar de hoogste ligt, ook na een herstart. Bij het zoeken vliegt hij eerst naar een bekende plek.

## 0.15.65.150

- Diamonds of lapis minen met een volle tas: hij leegt nu eerst zijn tas. Bovengronds gooit hij puin weg, en helpt dat niet, dan legt hij spullen thuis weg.
- Raakt de tas onder de grond vol, dan gaat hij naar boven, maakt hij plek en gaat hij terug naar dezelfde plek, in plaats van zonder diamonds te stoppen.
- Lukt puin weggooien niet in een smalle gang, dan probeert hij het niet meteen drie keer opnieuw.

## 0.15.65.149

- Netherite gear: met een volle tas legt hij eerst iron en ander spul weg voordat hij gaat enchanten of minen. Hij gaat niet meer minen zonder plek.
- Emeralds verdienen: eerst het iron verkopen dat hij al bij zich heeft, en niet meer iron halen dan er in zijn tas past.

## 0.15.65.148

- Volle tas ver van huis: hij vloog naar huis maar legde daar niets weg. Nu legt hij thuis echt weg en gaat dan terug naar het werk.
- Alle kisten vol: hij zet er zelf een bij en gaat meteen verder. Hij zoekt daarvoor tot 16 blokken ver een plek en doet het met één kist als een tweede niet lukt. Alleen als het echt niet lukt, wacht hij even en probeert hij het opnieuw.
- Hij houdt twee chests als reserve bij zich, als die klaarliggen, zodat hij overal zijn tas kan legen.
- Tas vol met alleen gereedschap, eten en lege shulkers: wat dubbel is, gaat in een kist. Enchanted gereedschap niet.
- Is er geen enkel vak vrij, dan gooit hij vanaf de tweede poging één kleine stapel goedkoop spul weg (zoals dirt of cobblestone), nooit iets van de lijst.
- Mislukt een stap door een volle tas, dan leegt hij die eerst en doet hij de stap opnieuw, in plaats van overslaan. Ook midden in een lijst en bij gear maken.
- Ancient debris en netherite laat hij nooit achter in een kist in de nether.

## 0.15.65.147

- Volle tas: hij pauzeert niet meer. Hij maakt vakken vrij, zet zelf een kist bij en probeert het daarna steeds opnieuw. Vanaf 48 blokken van huis gaat hij eerst naar huis.
- Pakken uit een kist met een volle tas: eerst ruimte maken, en daarna de kist weer openen in plaats van opgeven.
- Emeralds verdienen: hij gebruikt ook iron blocks uit een shulker, ook in een oude testkist. Zijn de villagers uitverkocht, dan wacht hij tot ze weer inkopen.
- Diamonds minen: alleen met genoeg plek in de tas, puin gooit hij onderweg weg, en hij gaat niet terug naar lege plekken.
- Netherite gear: ontbreken er enchants, dan koopt hij eerst books voordat hij weer gaat minen.
- Nieuw script tools/bewaker/bewaker.ps1 bewaakt het logboek zonder AI.

## 0.15.65.146

- Netherite gear: hij maakt 1 netherite upgrade template meer dan hij nodig heeft, zodat er altijd 1 overblijft om de volgende keer weer bij te maken.

## 0.15.65.145

- Puin weggooien als er geen kist met plek is: hooguit 3 keer per 2 minuten. Daarna vliegt hij naar huis.
- Open water: een lily pad, kelp of iets anders dat geen heel blok is, telt niet als dak. Dan zwemt hij recht omhoog.
- Niet-stapelbare items (lava buckets): een kleine portie legt hij toch eerst weg, zodat zijn tas niet vol blijft.

## 0.15.65.144

- Squids: alleen gewone squids in open water (boven de squid alleen water tot de lucht), geen glow squids. Kan hij er niet heen, dan laat hij die squid.
- "Sla X over" stopt ook de stap die een grondstof voor X haalt.
- Wegleggen: spullen voor overgeslagen items legt hij weg in plaats van ze in de tas te houden.

## 0.15.65.143

- Water: in open water zwemt hij recht omhoog, zonder omweg of hakken. Na bovenkomen blijft hij met zijn hoofd boven water tot zijn lucht bijna vol is. Bij squids gaat hij al omhoog bij 150 lucht.
- "Zet X weer aan" werkt ook als er geen lijst loopt (de bewaarde overslaan-lijst), en verandert het aantal niet meer.

## 0.15.65.142

- Water: tijdens squids jagen zwemt hij pas omhoog bij weinig lucht (onder 100), in plaats van meteen weer naar boven te gaan.
- Een squid die hij 30 seconden niet raakt, laat hij gaan.
- Gaat hij 10 keer in een minuut onder water tijdens een taak, dan geeft hij die stap op en gaat hij verder met iets anders.

## 0.15.65.141

- Afgraven zonder goede pickaxe: hij maakt meteen genoeg stone pickaxes voor wat er nog moet (ongeveer 1 per 120 blokken, hooguit 6), zonder op een oven te wachten.

## 0.15.65.140

- Doelkisten: bij het begin van een lijst maakt hij eerst elke enkele kist met het doellabel dubbel (niet alleen de eerste), en pas daarna zet hij een nieuwe kist neer. Heeft hij geen kist, dan craft hij er zelf een. Hooguit 8 nieuwe kisten per lijst (was 4).

## 0.15.65.139

- Doelkist kiezen: is de ene helft van een dubbele kist vol, dan slaat hij de andere helft ook over.

## 0.15.65.138

- Shulkers als materiaal (los in de doelkist): is die kist vol, dan kiest hij een andere kist met hetzelfde label.

## 0.15.65.137

- Inventaris vol ver van huis (meer dan 150 blokken): hij legt niets meer in vreemde kisten daar, maar vliegt meteen naar huis om weg te leggen. Gewoon wegleggen gebeurt alleen nog in kisten binnen 64 blokken van huis.

## 0.15.65.136

- Afgraven: heeft hij geen pickaxe die het blok oplevert (bijvoorbeeld alleen Silk Touch voor stone), dan maakt hij eerst een iron of stone pickaxe.
- "sla X over" stopt het item waar hij nu mee bezig is en blijft bewaard per lijst (aispeler/overslaan.txt), ook na een herstart.
- Geen vrije weg terwijl hij onder de grond zit: meteen eerst naar boven.
- Het eigen model kent de richtingen (noord is -z, oost is +x).

## 0.15.65.135

- Vluchten onder de grond: in een grot vlucht hij langs de weg naar boven naar buiten. Kan hij niet vliegen, dan loopt hij weg van de mobs, in plaats van stil te blijven hangen terwijl een skeleton op hem schiet.

## 0.15.65.134

- "zet shulker <n> in kist <naam>" mag nu ook in een doelkist die je zelf noemt, zoals "stone farm".

## 0.15.65.133

- Nieuw: "@ai trek je armor aan" trekt echt de armor aan die hij bij zich heeft (eerst maakte het taalmodel er "druk op 1, 2, 3, 4" van). Na het ophalen van zijn spullen doet hij dat ook vanzelf.

## 0.15.65.132

- Crash opgelost: inloggen onder water zonder opdracht liet het spel na 4 seconden vastlopen (0.15.65.131).
- Logt hij in met een lege tas en zonder armor vlak bij de plek waar hij doodging, dan gaat hij meteen zelf zijn spullen ophalen.

## 0.15.65.131

- Nieuw: "@ai haal je spullen op" gaat naar de plek waar hij het laatst doodging en raapt rondom op, ook op een paar hoogtes (in water drijven ze weg).
- Bij het ophalen van zijn spullen onder water zwemt hij pas omhoog onder 100 lucht (eerder ging hij al bij 245 van 300 omhoog en kwam hij er nooit bij).
- Bijna geen lucht meer: geen noodstop meer (dan verdronk hij stilstaand), maar omhoog zwemmen of naar boven hakken. Hij gaat ook eerder boven als hij weinig levens heeft.

## 0.15.65.130

- Na doodgaan klikt hij na 3 seconden zelf op Respawn (met de muis in het scherm) en gaat hij eerst zijn spullen ophalen waar hij stierf.

## 0.15.65.129

- Een gevulde shulker in zijn tas telt niet meer als grondstof (white shulker box faalde met "niet genoeg ingrediënten").
- Grote hoeveelheden cobbled deepslate (meer dan 2048) en cobblestone (meer dan 4096) komen achteraan de lijst, net als blue ice.

## 0.15.65.128

- Veiligheid: onder 10 levens stopt hij met vechten, en onder 8 levens vlucht en eet hij ook als hij niet omhoog kan vliegen, zoals in de xp farm. Daar zakte hij tussen de guardians naar 2,7 levens zonder te eten.

## 0.15.65.127

- Craften: maakte hij al een deel en zijn de ingrediënten dan op (omdat de vorige stap vroeg stopte met een volle tas), dan telt dat niet meer als mislukt. Zo schuift hij een soort als chest niet meer naar het einde.

## 0.15.65.126

- Volle tas tijdens een lijst: spullen van soorten die al helemaal klaar zijn (zoals cactus) mogen nu ook weg, zodat de porties niet steeds kleiner worden.
- Craften: komt het resultaat drie keer niet in zijn tas (tas vol), dan gaat hij verder met wat hij heeft in plaats van 25 seconden te blijven proberen.

## 0.15.65.125

- Deepslate farm: staat zijn schacht net buiten de chunk, dan stuurt hij zichzelf onderin niet meer omhoog. Op .124 ging hij daardoor 77 minuten op en neer zonder te hakken.

## 0.15.65.124

- Deepslate farm: de halfvolle shulker die hij meeneemt om aan te vullen, telt niet meer als "al klaar". In .123 bleef de lading daardoor in zijn tas liggen.

## 0.15.65.123

- Deepslate farm: hij pakt eerst een halfvolle deepslate-shulker uit de kist en vult die aan, in plaats van voor elke lading een nieuwe shulker te gebruiken die maar een derde vol raakt.

## 0.15.65.122

- Een lijst plant hij altijd vanaf je base, ook als je de opdracht ver weg geeft. Hij telt dan de kisten en de smelter daar mee.
- Blue ice (meer dan 32) en packed ice (meer dan 288) komen achteraan de lijst, zodat de andere soorten niet uren wachten.

## 0.15.65.121

- Kistgeheugen: een kist die leeg is als hij hem opent, onthoudt hij na een halve seconde als leeg (was 2 seconden). Daardoor bleven oude regels als "shulker#244" staan na het leeghalen, en brak "ruim de testkisten op" 15 lege kisten niet af.

## 0.15.65.120

- Testkisten opruimen: kisten waarvan het label begint met "test spullen" (zoals "test spullen 2") ruimt hij nooit op.

## 0.15.65.119

- Nieuw: "@ai ruim de testkisten op". De losse spullen uit zijn testkisten (test..., t<n>, ai test; niet test9) gaan in shulkers in kist "test spullen". Daarna opent hij elke testkist nog eens, haalt de restjes eruit en breekt de kist alleen af als hij echt leeg is.
- Wheat: hij maakt twee stone hoes in plaats van één wooden hoe, en legt seeds en bone meal niet meer weg aan het begin van een ronde.

## 0.15.65.118

- Wheat verbouwen: verandert er 12 seconden niets aan het veldje, dan begint hij meteen een nieuw veldje (was 30 s, toen gaf hij eerder op). Geen veldje meer met lava of vuur binnen 6 blokken.

## 0.15.65.117

- Deepslate farm: met een tas vol deepslate bleef hij in een kringetje "eerst wegleggen" doen. Heeft hij alleen spullen voor de opdracht bij zich, dan slaat hij die stap over.
- "leg ... in kist <naam>" mag nu ook in een doelkist die je zelf noemt, en "0 weggelegd" meldt hij als mislukt in plaats van klaar.

## 0.15.65.116

- Borden op kisten worden toch geen label: labels zet je met de tags in het kistmenu.

## 0.15.65.115

- Borden op kisten: hangt er een bord aan een kist (of staat het erop), dan wordt de tekst het label zodra de kist opengaat. Zo kun je zonder mod aangeven waarvoor een kist is. Een label dat je in het menu typte, blijft.
- De shulkerplek is nu een gebied tot 16 blokken rond de plek, voor veel shulkers.

## 0.15.65.114

- Shulkerplek: zeg "@ai onthoud shulkerplek" (of "... op x y z"). Binnen 64 blokken daarvan zet hij de shulkers die hij opent en gebruikt daar neer, naast elkaar op een vaste vloer met lucht erboven, en ruimt ze op als hij klaar is.
- Iets neerzetten op een plek verder dan 8 blokken: hij gaat er eerst heen.

## 0.15.65.113

- Uit een mijnschacht komen: hij denkt niet meer dat hij buiten is als hij nog diep zit, en zet zich eerst precies in het midden van een smalle schacht voordat hij omhoog vliegt.

## 0.15.65.112

- Wheat verbouwen: hij staat naast het veldje in plaats van erop, zodat hij het farmland niet meer kapot springt. Verandert er 30 seconden niets aan het veldje, dan begint hij een nieuw veldje.

## 0.15.65.111

- Een kist wordt niet meer dagen overgeslagen als het misging door een volle tas of een kist die dichtging. De oude lijst met overgeslagen kisten begint opnieuw.
- Veel tegelijk ophalen uit een verre kist laat nu minstens 10 vakken vrij.
- Tas vol met alleen spullen voor de lijst: hij legt de grootste stapel terug in een kist in plaats van te pauzeren.

## 0.15.65.110

- Wheat verbouwen: hij onthoudt zijn veldje precies en gaat er na slapen of een nieuwe poging weer midden op staan. Een vak dat hij niet kan raken slaat hij over, in plaats van te stoppen.

## 0.15.65.109

- Wheat verbouwen: zaaien en bone meal werkten niet (de klik wisselde de seeds weg). Hij zoekt nu een veldje tot 40 blokken ver, weg van kisten en gebouwen, staat ernaast in plaats van erop, en gebruikt zijn eigen farmland opnieuw.

## 0.15.65.108

- Wheat: heeft hij wheat nodig (bijvoorbeeld voor hay bales en targets) en ligt het nergens, dan verbouwt hij het zelf. Op een eigen stukje gras van 3x3 ploegt hij met een hoe, zaait hij seeds, laat hij het groeien met bone meal en oogst hij, net zo vaak als nodig.

## 0.15.65.107

- Vines en gras: alleen met shears. Zijn zijn shears (bijna) op, dan maakt hij eerst nieuwe, in plaats van met een axe te hakken waar niets uit valt.

## 0.15.65.106

- Hay bales: hij berekent waar villages liggen uit de seed en vliegt naar het dichtstbijzijnde village, in plaats van naar een willekeurige savanna.

## 0.15.65.105

- Borden: de tekst komt er nu echt op. Het bordscherm hield zijn taak stil, waardoor het bord leeg bleef; nu typt hij de naam zodra het scherm opengaat.

## 0.15.65.104

- Melons en vines zoekt hij in de dichtstbijzijnde jungle (vines ook in een swamp), hay bales in plains en andere village-biomes, berekend uit de seed.
- Iron voor emeralds haalt hij op de gewone manier, dus ook door iron blocks (ook uit shulkers) tot ingots te craften. Zonder iron gaat hij niet naar de villagers.

## 0.15.65.103

- Craften en smelten: een shulker met inhoud gebruikt hij nooit als grondstof (gezien 26-12: een shulker met 1719 iron blocks werd wit geverfd voor een white shulker box).

## 0.15.65.102

- Lijsten: wat niet lukte probeert hij tot drie rondes opnieuw met verse zoekpogingen, in plaats van na één ronde te stoppen.
- Dispensers: heeft hij te weinig emeralds voor de bows, dan verdient hij ze zelf door iron aan de villagers te verkopen.

## 0.15.65.101

- Uit de wereld: melon (heel, met silk touch), vine (met shears) en hay_block (zoals in villages) haalt hij nu zelf, in plaats van ze meteen over te slaan.

## 0.15.65.100

- Borden: de doelkist wordt nu in het geheugen gezocht op label (ook als hij vol is), met een logregel als hij er geen vindt.
- Nether: na inloggen in de nether gold de inlogplek als portaal terug. Nu telt dat alleen als er echt een portaal staat; anders kiest hij een bekend portaal.

## 0.15.65.99

- Borden: de controle op een bord bij de doelkist werd overgeslagen als hij bij de start eerst iets anders deed (wegleggen, dubbele kist maken). Nu gebeurt het zodra de kist er is.

## 0.15.65.98

- Kist: pakt hij niets omdat zijn tas vol is, dan legt hij eerst weg, in plaats van de kist dagen over te slaan en items van de lijst te laten vallen.

## 0.15.65.97

- Kisten: bij een nieuwe doelkist, en bij een bestaande doelkist zonder bord, zet hij een echt bord met de naam (zonder de mod zie je de labels niet). Hij typt de tekst in het bordscherm.

## 0.15.65.96

- Een lijst die begint met een volle tas ver van huis: lukt wegleggen in de buurt niet, dan vliegt hij naar huis om weg te leggen in plaats van items over te slaan.

## 0.15.65.95

- Volle tas: staat het grotere blok op de lijst, dan maakt hij eerst ter plekke compacter (9 ice tot packed ice tot blue ice, ingots tot blocks, enzovoort).
- Na een tocht naar huis neemt hij 2 lege shulkers mee terug, zodat hij de volgende keer ter plekke in een shulker kan wegleggen.

## 0.15.65.94

- Volle tas ver van huis zonder kist met plek: hij vliegt naar huis, legt daar weg en vliegt terug naar het werk, in plaats van de opdracht te stoppen.

## 0.15.65.93

- Meekijken: verandert er 3 minuten niets aan zijn tas, plek of opbrengst, dan kijkt jouw AI toch mee en grijpt in, ook bij ovens, wachten of een open scherm. Bij vechten, vluchten, eten en slapen niet.

## 0.15.65.92

- Oven: geeft een gewone furnace 3 minuten niets (ook als hij er niet bij komt), dan stopt hij ermee en gaat de opdracht verder.
- Meekijken: bij een oven die 2 minuten niets oplevert, kijkt de Coach (jouw AI) weer mee en grijpt in. Eerder stond meekijken bij ovens altijd uit.

## 0.15.65.91

- Smelter: een restje van 32 of minder van een eerdere portie telt niet meer als stilstand.

## 0.15.65.90

- Smelter: hij slaat de grote smelter alleen nog over als er helemaal niets uitkwam (gezien 26-12: 36 van 41 zette hem weer uit en hij ging naar een losse furnace).

## 0.15.65.89

- "haal ... en leg in kist X": kist X wordt geen eindopslag meer, dus hij mag er later zelf weer uit pakken (gezien 26-12: shulker shells die hij verplaatste kon hij daarna niet gebruiken).

## 0.15.65.88

- Smelter: kan hij niet bij de uitvoerkist terwijl er nog invoer van hem in zit, dan blijft hij in de buurt en probeert het opnieuw (tot 10 minuten), in plaats van weg te vliegen (dan breken de carpet dupers).

## 0.15.65.87

- Smelter: komt er 90% of meer uit, dan werkt de smelter en gaat hij door, in plaats van de smelter 2 uur over te slaan voor één item. Slaat hij de smelter over, dan staat de reden in het log.

## 0.15.65.86

- Mijnen: een shulker die hij voor een materiaallijst neerzette (met inhoud) raapt hij niet meer op als "lege shulker".

## 0.15.65.85

- Mijnen: zijn eigen lege shulkers bij de base raapt hij pas op nadat de deepslate weggelegd is (met een volle tas lukte dat niet), en hij vergeet ze pas als hij ze echt heeft of als ze weg zijn.

## 0.15.65.84

- Mijnen: een waterbron die aan zijn ruimte grenst (in de chunk of er net naast) maakt hij dicht met cobbled deepslate voor hij verder hakt. Bij lava blijft hij weg; die blijft achter een muur.
- Na een ondergelopen chunk zakt hij niet meer terug zijn oude schacht in.

## 0.15.65.83

- Mijnen: een chunk zonder droge plek voor een schacht (bijvoorbeeld een vijver erboven) slaat hij over, in plaats van elke 30 s te proberen te landen.

## 0.15.65.82

- Mijnen: elk blok dat aan water of lava grenst blijft staan als muur, ook binnen de chunk (diep in deepslate zitten aquifers; twee chunks liepen zo onder). Alleen stromend water telt nog als "ondergelopen".
- Een schacht telt alleen in de chunk waar hij nu mijnt; zit hij nog onder de grond in een oude chunk, dan eerst naar boven.

## 0.15.65.81

- Losse lege shulkers opruimen: alleen shulkers die de bot zelf neerzette. Hij houdt ze bij in aispeler/eigen-shulkers.txt ("x y z tijd waarvoor") en haalt ze eruit als hij ze oppakt. "Leeg en neergezet" in het geheugen telt niet, want dat kunnen ook shulkers van jou zijn.

## 0.15.65.80

- Mijnen: bij een opslagronde pakt hij lege shulkers op die hij eerder bij de base liet staan (tot 3 per ronde) en gebruikt ze voor de deepslate.

## 0.15.65.79

- Mijnen: deepslate mag weer in de shulker die hij net voor deze ronde neerzette (de bescherming weigerde die, en de lege shulker bleef staan).
- Een kist die hij vol zag, slaat hij een half uur over (elke ronde weer 10 s "64 klikken maar niets verplaatst").

## 0.15.65.78

- Mijnen: een opslagronde telt shulkers van eerdere rondes niet meer mee (die "dekten" de nieuwe lading, die daarna in gewone kisten ging); de bescherming van de deepslate werkt nu ook als de mijnopdracht in een omhulsel loopt.
- Nieuwe opdracht: "@ai haal 274 cobbled_deepslate uit kist op x y z en leg in kist deepslate" haalt precies dat aantal uit die ene kist en legt het in de kisten met dat label.

## 0.15.65.77

- Mijnen: cobbled deepslate gaat langs geen enkele route meer in een gewone kist, alleen in de doelkist (ruimte maken voor het leegmaken van een shulker legde ongeveer 1000 in gewone kisten).

## 0.15.65.76

- Mijnen: komt hij hoog aanvliegen een paar blokken naast zijn schacht, dan zakt hij eerst tot vlak boven het maaiveld; lucht boven het maaiveld telt niet meer als schacht.

## 0.15.65.75

- Shulker leegmaken: eerst ruimte maken als er minder dan 4 vakken vrij zijn; gaat er iets mis nadat de shulker stond, dan pakt hij hem weer op (er bleef er een op de grond staan).
- Mijnen: hoog boven de schacht zakt hij eerst tot vlak boven het maaiveld voor hij een landingsplek zoekt; alleen de echte schacht kan worden opgegeven.

## 0.15.65.74

- Mijnen: een blok aan de rand van de chunk met water of lava erachter (of erboven) blijft staan als muur.
- Een ondergelopen chunk (meer dan 20 blokken water of lava, of 3 keer vast in het water) laat hij liggen: door naar de volgende chunk in het vierkant.
- Tijdens het hakken loopt hij niet meer eerst helemaal naar boven voor een stukje lopen in de mijn.
- Bij vol in de mijn gooit hij ook farmbuit (prismarine, vis boven 2 stacks) weg.

## 0.15.65.73

- Mijnen: in zijn eigen ruimte zakt hij altijd door tot de vloer, hoe diep die ook is (bij 26 diep bleef hij op y -13 hangen); een opdracht terwijl hij in de ruimte hangt gaat meteen omlaag.
- Na twintig mislukte pogingen vliegt hij naar huis, wacht vijf minuten en probeert het opnieuw, in plaats van zonder plan te blijven hangen.

## 0.15.65.72

- Mijnen: in zijn eigen uitgehakte ruimte gaat hij niet meer eerst terug door de schacht; de meekijker haalt hem niet meer de mijn uit voor één vast blok.
- Ruimte maken voor de mijn: vis van de xp farm boven 2 stacks gaat weg als wegleggen niet genoeg ruimte gaf.

## 0.15.65.71

- Bijna lege shulkers leegmaken: ook shulkers die de bot zelf ooit vulde (restjes van testlijsten; die werden steeds overgeslagen, "geklikt 0"); een kist zonder geschikte shulker slaat hij daarna over en hij gaat naar de volgende.

## 0.15.65.70

- Mijnen: na het opslaan niet meer alles natellen (25 s per ronde).
- Voor hij terug de mijn in gaat met minder dan 20 vrije vakken: eerst wegleggen wat niet van de mijn is (bv. de buit van de xp farm); geen kist met plek, dan prismarine, rotten flesh en mijnpuin weggooien. Tools, armor, wat eten, bogen en shulkers houdt hij.
- Van ver weg mikt hij boven zijn schacht op hoogte (een ongeladen chunk gaf y -63).

## 0.15.65.69

- Bijna lege shulkers leegmaken: per kist op de echte inhoud (hoogstens 3 stacks, geen wither roses, iron blocks of shulkers erin), niet op het geheugen; de lege shulker houdt hij voor de deepslate.
- verplaatst.txt krijgt pas een regel als de inhoud echt is weggelegd, met de kist waar hij heen ging.

## 0.15.65.68

- Dubbele kist maken: hij hoeft niet eerst precies twee blokken voor de kist te staan (dat pad faalde elke keer, dus de kist bleef enkel).
- Mijnen: alleen eerst de inventaris leeg als er minder dan 10 vakken vrij zijn.

## 0.15.65.67

- Bijna lege shulkers leegmaken: ook in de eigen testkisten van de bot (test..., t8-t13, ai test); een shulker met iron blocks blijft altijd heel.

## 0.15.65.66

- Bijna lege shulkers leegmaken: alleen de inhoud telt (elke shulker werd afgewezen omdat "shulker_box" in zijn eigen kleur staat), en alleen shulkers in kisten zonder label; sets als "slime farm" en "materials" blijven heel.

## 0.15.65.65

- Mijnen: komt de schacht uit in zijn eigen uitgehakte ruimte, dan zakt hij vliegend door tot de vloer in plaats van te willen landen naast de schacht (na twee lagen lukte terugkomen anders nooit meer).

## 0.15.65.64

- Mijnen: het totaal blijft bewaard tussen opdrachten (mijn.txt); de snelheid per uur telt alleen deze keer.
- Een schacht die al eens werkte wordt nooit opgegeven (mobs bij het gat kostten hem zijn goede schacht); een nieuwe schacht die niet verder komt (grot eronder) wel, en de nieuwe plek heeft geen grot, water of lava tot de laag.
- Na repareren of opslaan tijdens het mijnen geen vlucht "terug naar het werk" meer: hij gaat zelf door zijn schacht terug.

## 0.15.65.63

- Opslaan: een kist met het doellabel die hij zelf neerzette maar nog nooit opende telt als kist met plek (hij zette na elke ronde een nieuwe kist "deepslate" neer).
- Mijnen: geen lege shulker te krijgen, dan meteen los in de kist (geen plan en geen extra kist per ronde).
- Bijna lege shulkers leegmaken logt per shulker waarom die niet mag (LEEGMAKEN).

## 0.15.65.62

- Mijnen: na een onderbreking (repareren, eten, mobs) gaat hij eerst door zijn eigen schacht terug naar de laag in plaats van een route door een grot te zoeken.

## 0.15.65.61

- Mijnen: boven een opgegeven schacht probeert hij niet meer omlaag te gaan (hij bleef het elke 50 ms opnieuw proberen); dan kiest hij een droge plek voor een nieuwe.

## 0.15.65.60

- Beschermde kisten: een doelkist van een andere opdracht, een kist met "blijf af" of bij een "niet aanraken"-plek krijgt nooit iets, welke stap het ook vraagt (een zelfbedacht plan legde cod in "materials").
- Een farmopdracht bedenkt na een fout nooit een eigen plan, maar probeert dezelfde opdracht na 30 s opnieuw (tot 20 keer).
- Mijnen: een schacht waar hij niet in komt (in water, geen droge grond ernaast) wordt opgegeven; een nieuwe schacht begint op droog land.

## 0.15.65.59

- Mijnen: terug de schacht in zoals een speler: naast het gat landen, erin lopen en vallen (de valbeveiliging zet vliegen aan), en in de schacht vliegend met sneak omlaag. Vliegend centreren boven een gat van 1 blok lukte niet (hij schoot heen en weer).

## 0.15.65.58

- Mijnen: door de schacht omlaag gaat hij eerst precies midden boven het gat hangen (binnen 0,12 blok, eerst afremmen); op .57 hing hij 0,3 ernaast op de rand.

## 0.15.65.57

- Mijnen: hij onthoudt waar zijn schacht staat (mijn.txt) en vindt een open schacht in de chunk terug; hangt of valt hij boven een open kolom, dan vliegt hij gewoon omlaag in plaats van te proberen te landen; hij graaft pas een nieuwe schacht als hij op de grond staat.

## 0.15.65.56

- Mijnen: eerst de inventaris leeg; bij vol eerst mijnpuin weggooien; thuis eerst bijna lege shulkers leegmaken, en lukt een shulker niet dan los in de dubbele kist.
- Terug naar de mijn: omlaag vliegen door zijn eigen schacht in plaats van boven de schacht te blijven hangen.
- Een laag gaat pas omlaag als hij helemaal af is; beginnen op y -4 (daar is het echt deepslate).

## 0.15.65.55

- Mijnen per chunk: elke chunk werd afgekeurd als "gebouwd" omdat redstone ore op "redstone" leek. Nu tellen alleen echte spelersblokken (kisten, glass, wool, ...). Per afgekeurde chunk staat de reden in het log (MIJN), en hij zoekt verderop, weg van de base.

## 0.15.65.54

- Mijnen per chunk in een groeiend vierkant (1x1, 2x2, 3x3, ...), voortgang en klare chunks in aispeler/mijn.txt.
- Onbereikbare kist: alleen de kist waar de fout echt over ging wordt onthouden (een gewone opslagkist kwam er per ongeluk bij).

## 0.15.65.53

- "@ai farm 200000 cobbled_deepslate in kist deepslate": per chunk uitmijnen, van y 0 omlaag in lagen van drie tot één laag boven de bedrock. Niet bij een deep dark, je bases of iets gebouwds. Alleen cobbled deepslate, diamonds en lapis houden; mijnpuin gooit hij weg. Bij een volle inventaris naar huis: in shulkers, die in dubbele kisten met het label, en terug. Voortgang in aispeler/mijn.txt.
- Geen lege shulker: hij maakt bijna lege shulkers (hooguit 3 stapels) in kisten bij de base leeg; de inhoud gaat naar de opslag. Wat waar heen ging staat in aispeler/verplaatst.txt.

## 0.15.65.52

- Nieuw: "@ai farm 200000 cobbled_deepslate in kist deepslate": hij mijnt in rondes van 1728, vers uit de wereld, en legt het los in kisten met dat label (nieuwe kisten zet hij zelf neer). Na elke ronde zegt hij hoeveel per uur.
- Van de gear-thread: "@ai dit is mijn nieuwe base" (ook "genaamd ...", of "op x y z"), "@ai mijn base is weer base1", "@ai waar is mijn base".

## 0.15.65.51

- Bookshelves koopt hij bij de librarians als er iets ontbreekt (sugar cane, leather), met emeralds uit een kist als hij er te weinig heeft (timon 26-12).

## 0.15.65.50

- Volle inventaris met steen: de tweede keer gooit hij cobblestone, deepslate en tuff weg, ook als een item op de lijst er wat van nodig heeft. Ook onder de grond (vol tijdens een gang).
- De onbereikbare kist wordt nu echt onthouden na een herstart (in .47 kwam het onthouden nooit aan de beurt).

## 0.15.65.49

- Wat de rest van de lijst nog nodig heeft (ook grondstoffen zoals cobwebs) legt hij niet weg en gooit hij niet weg.

## 0.15.65.48

- Begint een lijst met een bijna volle inventaris (minder dan 12 vrij), dan eerst wegleggen.
- Vol tijdens een gang: eerst wegleggen in plaats van de plek overslaan; meer grotpuin mag weg.
- "Ik kom niet door de gang" kost alleen dat item, de rest van de lijst gaat door.
- Ook als er niets geleverd is gaat hij bij stoppen eerst naar de base.
- Een nieuwe doelkist die een blok verderop kwam, krijgt toch het label.
- Van de gear-thread: in brand zonder lava start de lava-ontsnapping niet meer.

## 0.15.65.47

- String voor een loom e.d. haalt hij uit cobwebs; alleen voor bows (dispensers) blijft het traden.
- Een kist waar hij niet bij kan, onthoudt hij ook na een herstart (3 dagen, aispeler/onbereikbaar.txt).

## 0.15.65.46

- Lijst "los": is er nog geen kist met dat label, dan zet hij er zelf een neer (zoals bij shulkers).

## 0.15.65.45

- Nieuw: "@ai verzamel ... in kist X vers los" (of "zonder shulkers"): de lijst gaat los in de kist, zonder shulkerboxes.

## 0.15.65.44

- Stopt een lijst halverwege (bv. geen shulkerbox te maken), dan gaat hij eerst terug naar de base.

## 0.15.65.43

- Schapen: alleen naar grasland waar echt een schaap te zien is (eerst 28 van 31 keer voor niets), langer kijken bij aankomst.
- Leather en andere spullen uit je netherkisten: voor de hele lijst in één reis.
- Een kist waar hij twee keer niet bij kwam telt niet meer als voorraad (de paper-kist).

## 0.15.65.42

- Wool: wilde schapen scheren met de shears (nieuw: Sheep), white wool niet meer uit string als er geen string is.
- Werkbank: geen plek in de lucht (na een creeper weglokken), dan eerst naar de grond eronder.
- Een portaal waar ik niet in stond (weggelokt) telt niet meer als kapot; ik ga er opnieuw heen.
- Leather alleen uit rabbit hide als die er is.

## 0.15.65.41

- Leather niet meer via rabbit hide (ontbrak 56x); leather komt uit je kisten.
- Wool wordt niet geverfd als elke kleur goed is (paintings): de kleur die er het meest is, anders white.
- Na een lege xp farm gaat hij 5 minuten niet opnieuw (eerst pas na twee keer).
- Smelter: een paar stuks over (marge) is geen stilstand meer, dus geen onnodige eigen oven.
- Hout voor de hele lijst in één tocht (alle soorten logs samen geteld).

## 0.15.65.40

- Bamboo wordt nooit meer zelf gehaald voor sticks (alleen als bamboo zelf op de lijst staat); hout gaat voor.
- Een kleine portie omdat er hout ontbreekt: eerst het hout halen, dan de rest in één keer (geen netherreis per item frame meer).
- Het sword breekt geen blokken meer (behalve cobweb): het sleet hard op bamboo.
- Van de gear-thread: vliegen in plaats van ver lopen (ook onder bladeren), sneller uit een gat na drie keer "geen vrije weg", echt wegvluchten van mobs tot 19 hp.

## 0.15.65.39

- Een neergezette lijst-shulker wordt niet meer vergeten als een stap mislukt terwijl hij ver weg is (van ver weg leek de shulker weg; gezien: 4 shulkers voor één lijst en 16 min dubbel werk).
- Sticks niet van bamboo als er geen bamboo bij hem of dichtbij ligt (twee keer 2000 blokken naar een jungle).
- Lege xp farm: de melding zegt dat het waarschijnlijk tijdelijk is (iemand in de nether).

## 0.15.65.38

- Sticks, planks, torches, ladders en crafting tables in een verre kist tellen niet als voorraad: die craft hij uit wat dichtbij ligt (gezien: 700 blokken vliegen voor 3 sticks).

## 0.15.65.37

- Lijst klaar ver van de base: eerst terug, dan de doelkist (die werd van ver weg niet gezien en de shulker bleef los staan).
- Een verre kist waar hij niet bij kwam slaat hij de rest van de sessie over, ook als er elders wel iets bijkwam (twee keer dezelfde vlucht voor item frames).
- "@ai zet shulker 269 in kist test11" gaat direct; ligt de shulker in een andere kist, dan haalt hij hem daar eerst uit.
- Bows: zijn eigen betoverde bow telt niet mee; meldtekst zonder "boek(en)".

## 0.15.65.36

- Dispensers: bows altijd ruilen, ook als er al iets anders gehaald moet worden; geen emeralds bij zich, dan eerst uit een kist.
- Shulker uit jouw kist: lukt terugleggen niet (kist vol), dan geldt dat als mislukt en zet hij hem naast de kist en zegt het, in plaats van hem mee te nemen.
- Geen silk touch op stone als hij cobblestone nodig heeft (92 stone en 0 cobblestone).

## 0.15.65.35

- Concrete: geen NullPointerException meer na het verplaatsen of een bucket halen (een tussenstap telde als fase).
- Een fout in een stap kost alleen dat item, niet de hele lijst.
- xp farm zonder mobs: de tool gaat uit de offhand terug en hij meldt eerlijk dat er niets gerepareerd is.

## 0.15.65.34

- Bows maakt hij nooit zelf: altijd ruilen bij de fletcher, ook als string op de lijst staat (cobweb-string bleef voor de string zelf).
- Concrete: te krap bij de kisten, dan eerst naar open grond (tot 3 keer); geen bucket bij zich, dan een uit de kist halen.
- Inventaris vol terwijl wegleggen niets doet: de tweede keer ook puin en rommel weggooien in plaats van het item overslaan.

## 0.15.65.33

- Wegleggen nooit in een doelkist (zoals "materials") of een kist met "niet aanraken" (gezien: spullen uit test2 in "materials").
- "Een opslagkist in de buurt" is nooit een hopper, dropper, furnace of een kist bij lava.
- "@ai leg 6 cobweb in de kist bij x y z" gaat direct, zonder het taalmodel (dat raakte de coördinaten kwijt).
- "@ai breek x y z" vraagt geen "ja" meer: je noemt het blok zelf.

## 0.15.65.32

- "@ai ruim de base op" vliegt eerst naar base1 als hij ver weg is.

## 0.15.65.31

- "Haal uit kist" met coördinaten of een naam pakt nooit uit een doelkist (zoals "materials") of een kist met "niet aanraken", ook niet als het taalmodel die kist kiest.

## 0.15.65.30

- Meekijken grijpt niet meer in tijdens wachten, ook niet als het wachten diep in een stap zit (gezien: bij de smelter na 2 minuten "opnieuw", 111 iron bleef in de smelter liggen).

## 0.15.65.29

- xp farm geeft twee keer een minuut geen mobs: 10 minuten niet opnieuw heen, en hij zegt het (geen eindeloos heen en weer).
- Betoverd gereedschap: stopt al bij 50 durability in plaats van 8, zodat Mending het nog kan redden.

## 0.15.65.28

- "@ai zet mending op je tools": met emeralds of books bij zich en de kisten op, eerst Mending kopen (pickaxes eerst); iron ore bij zich eerst smelten en verkopen, dan pas minen.
- Naar de hotbar halen: staat er nog een ander menu open (villager), dan dichtdoen en opnieuw in plaats van opgeven.
- Geen bijna versleten tool voor zachte blokken die met de hand gaan (bamboo met een sword). Silk touch alleen nog als laatste keus voor ores.

## 0.15.65.27

- "@ai zet mending op je tools": zijn de kisten op, dan eerst verkopen wat hij heeft en Mending kopen voor zoveel tools als dat oplevert (pickaxes eerst), die in de xp farm repareren en pas dan minen voor de rest. Zo mined hij niet met een pickaxe die het niet haalt. De "materials"-kist (doelkist) blijft dicht.

## 0.15.65.26

- "@ai zet mending op je tools": emeralds, iron ingots en iron blocks uit meerdere kisten na elkaar, tot er niets meer bij komt (stopte na een kist).

## 0.15.65.25

- "@ai zet mending op je tools": te weinig iron ingots, dan pakt hij iron blocks uit de kisten en craft ze tot ingots (timon 25-12). Lapis mag hij voor deze opdracht ook pakken.

## 0.15.65.24

- Eten: werkt de rechtsklik niet (redstone ore of een ander klikbaar blok in het richtkruis), dan kijkt hij naar de vloer, het plafond of de gang en probeert opnieuw. Mislukt eten blokkeert de opdracht niet meer: 60 s pauze (10 s bij echte honger).

## 0.15.65.23

- Uit een gat: voortgang telt in stappen en hoogte, niet in bewegen. 15 s niets beter = stap mislukt, twee keer = landen en een trap hakken. Een eigen weg die veel langer is dan de diepte (164 stappen voor 30 omhoog) wordt overgeslagen; dan hakt hij.

## 0.15.65.22

- "@ai zet mending op je tools": mag emeralds, iron ingots, raw iron en books echt uit de kisten pakken (de regel "alleen eigen spullen" blokkeerde dat nog). Iron ore en emeralds gaan bij "ruimte maken" niet meer in de eigen opslag.

## 0.15.65.21

- "@ai zet mending op je tools": vliegt eerst naar de base en telt daar de onbekende kisten (van ver weg zag hij er 0).

## 0.15.65.20

- Uit een gat: lukt een vrije stap twee keer niet, dan landen en een trap naar boven hakken, in plaats van steeds dezelfde route (gezien: 10 minuten tegen dezelfde rand).
- "@ai zet mending op je tools": kent hij geen kist met emeralds of iron, dan opent hij eerst de onbekende kisten bij base1 en pakt daarna nog eens. Iron ore (van silk touch) telt mee en gaat door de smelter. Met de grote smelter geen coal minen.

## 0.15.65.19

- "@ai zet mending op je tools": pakt eerst emeralds en daarna iron voor het ruilen uit de bekende kisten (timon 25-12 gaf toestemming), en mined alleen wat dan nog ontbreekt. Doelkisten en kisten met "niet aanraken" blijven dicht.

## 0.15.65.18

- Zonder opdracht, gepauzeerd en terwijl hij van buiten bestuurd wordt: zelf vluchten, terugslaan, creepers weglokken en eten (gear). Vluchten al bij 12 levens.
- Kistenrij: zoekt verder (64 blokken) en neemt ook een kleiner vlak stuk als 17 x 8 niet past; logt als er niets is.
- Opgeruimde shulkers nooit in een kist bij de smelter of ver van base1.
- Uit de eigen doelkist geen gemaakte shulker boxes meer pakken om te vullen.
- "@ai breek x y z" en "@ai breek cobweb x y z" werken nu ook zonder "op".

## 0.15.65.17

- "@ai zet mending op je tools": hij zet Mending op zijn eigen tools, met alleen spullen die hij zelf mijnt, smelt en koopt, en repareert ze daarna bij de xp farm. Dit komt van de gear-branch.
- String uit cobwebs maakt hij alleen als losse string op de lijst staat. Voor bows (dispensers) koopt hij bows bij de fletcher (timon 25-12).
- Bij strippen en string maken laat hij niets achter als een stap mislukt (gezien: losse cobwebs rond base1).

## 0.15.65.16

- Kistenrij: hij zoekt zelf een vlak, leeg stuk gewone grond bij base1 (17 bij 8) en onthoudt dat als "kistenrij". Gezien: de strook naast base1 had hekken, logs en kisten.
- Kist verplaatsen:
  - hij heeft maar zoveel vakken nodig als er in de kist zit;
  - lukt neerzetten in de rij niet, dan zet hij de kist terug op de oude plek, met alles erin;
  - een menu dat nog open stond doet hij eerst dicht (gezien: hij haalde de verkeerde kist leeg).
- "ruim de base op 189 257" werkt ook met de nummers na "op".
- String en strippen:
  - op een open plek;
  - verder waar het blok echt terechtkwam;
  - eerst ruimte maken als de inventaris vol is.
- Van de gear-branch:
  - lopen gaat om hekken en muren heen (niet erop springen);
  - neerzetten lukt ook van een blok lager.

## 0.15.65.15

- Met "smelter uit" haalt hij ook niets uit de invoer- en uitvoerkisten van de smelter. Hij blijft er dus weg terwijl je hem repareert of laat vollopen.

## 0.15.65.14

- "@ai ruim de base op 189 257 259 260": alleen de shulkers met die nummers gaan in een kist.
- Zijn eigen losse testkisten (test3, t12 ...) zet hij in de kistenrij. Hij haalt ze leeg, controleert dat ze echt leeg zijn, zet ze opnieuw neer en legt alles precies terug, met het label erbij. Dubbele kisten en kisten van timon blijven staan.
- Shulkers met wither roses of "niet aanraken" ruimt hij nooit op.
- Gravel graaft hij niet meer met een Fortune shovel (dat gaf alleen flint).
- Dye niet via zeldzame bloemen die hij niet heeft (gray dye via black + white dye in plaats van closed eyeblossom).

## 0.15.65.13

- Kisten en shulkers die hij voor een lijst neerzet, staan nu op één vaste plek bij base1, netjes op rijen. Dat is de plek "kistenrij" als je die noemt.
- Shulkers waar hij klaar mee is, gaan altijd in een kist, ook de lege.
- "@ai ruim de base op": hij pakt zijn eigen neergezette shulkers bij base1 op en legt ze in kisten. Shulkers die niet van hem zijn, laat hij staan en noemt hij.
- Ink sacs: als ze niet in een kist liggen, slaat hij wilde squids in diep water, minstens 150 blokken van je bases.
- Van de gear-branch:
  - creepers bij je bouwwerken lokt hij weg, of hij vecht ze verderop;
  - cobweb-plekken die hij overslaat, slaat hij echt over;
  - in de nether komt hij eerst uit een gat;
  - na een stop komt hij sneller uit een gang.

## 0.15.65.12

- Concrete: hij zet de powder neer, giet er water op met een bucket, schept het water terug en hakt het blok (gezien 25-12: 94 gray concrete overgeslagen).
- Hout en andere grondstoffen voor de rest van de lijst haalt hij in één keer (gezien: 7 vluchten voor samen 29 oak logs).
- Strippen en string: hij zet het blok niet meer op een kist of shulker, en een plek die mislukte probeert hij niet opnieuw.
- Van de gear-branch:
  - vuurplekken in de nether blijven bewaard;
  - Memory las een paar velden niet terug na een herstart: eigen opslag, gear, hete kisten en het spoor.

## 0.15.65.11

- Lukt het neerzetten van de doelkist niet, dan probeert hij het aan het eind tot 3 keer op een andere plek. Lukt het dan nog niet, dan zegt hij dat.
- Een kist waar hij bij het ophalen niet bij kwam, slaat hij de rest van de sessie over. Daarna rekent hij opnieuw, en craft hij bijvoorbeeld sticks uit hout dichtbij (gezien 25-12: steeds weer naar dezelfde verre kist voor de dispensers).

## 0.15.65.10

- "@ai smelter uit" / "@ai smelter aan": de grote smelter blijvend niet gebruiken, ook na een herstart. "Smelter aan" vergeet ook wat hij over stilstand wist.
- Smelten in een gewone furnace gaat alleen nog in een furnace die hij zelf neerzette (timon: "maak wel even een nieuwe eigen furnace"). Die van jou gebruikt hij niet.
- Shulkers die al in de doelkist van een andere opdracht liggen, tellen niet mee voor een nieuwe opdracht. Hij haalt die kist ook niet meer leeg.
- Een shulker_box op de lijst gaat los in de doelkist, ook als die kist net is neergezet. Is er nog geen kist, dan komt het item achteraan. Hij probeert hem nooit meer in een shulker.
- Lege shulkers die hij zelf neerzette, raapt hij op zonder een valse melding.
- String: hij zet een cobweb neer en slaat die kapot met een sword (dus dispensers kunnen nu).
- Strippen vindt makkelijker een plek, ook tussen bomen.
- Hout voor een kist of shulker eerst uit kisten dichtbij, pas daarna van ver.
- Van de gear-branch:
  - vuur bij ore;
  - de grootte van een nether-trip;
  - nether_quartz_ore als item;
  - een vastzitter bij een dorpskist;
  - de terugweg uit de nether.

## 0.15.65.9

- Grote smelter: na het vullen blijft hij in de buurt tot het klaar is (timon: anders breken de carpet dupers). Hij gaat niet meer intussen iets anders doen.
- Een stilstaande smelter onthoudt hij nu ook na een herstart van het spel (aispeler/smelter-stil.txt).
- Lege shulkers uit de doelkist van een andere lijst (zoals "slime farm") pakt hij niet meer.
- Black dye: wither roses tellen niet als voorraad, dus hij kiest het recept met ink sac.
- Stripped logs en wood: hij zet de log neer, stript hem met een axe (nooit netherite), hakt hem en raapt hem op.

## 0.15.65.8

- Op de terugweg uit de nether langs zijn eigen spoor stopte de opdracht met een fout (Index 3 out of bounds in Routes.thin). Dat is opgelost: zo'n spoor loopt hij nu gewoon terug.
- Een stilstaande smelter geldt voor alles wat hij erin wil doen, niet alleen voor het ene item.

## 0.15.65.7

Fixes uit testronde 4:
- Inventory vol en nergens een kist met plek: hij gooit puin weg dat niet op de lijst staat, in plaats van eindeloos te zoeken.
- Wat de lopende lijst nodig heeft (bv. water buckets), legt hij bij een volle inventory niet meer weg.
- Een lijst die in de nether begint, gaat eerst door het portaal terug en begint dan thuis.
- Oven: ruim genoeg brandstof in één keer, en tot drie keer opnieuw halen.
- Een stilstaande smelter: zijn eigen invoer haalt hij er weer uit.
- Shears: bijna kapot betekent nieuwe halen of maken.
- Terug uit de nether: eerst vliegen, dan zijn eigen spoor, dan een gang.
- Quartz ore telt mee voor quartz. Silk Touch gebruikt hij als laatste keus.
- Uit een gang loopt hij zijn eigen trap op.

## 0.15.65.6

- Coach grijpt niet in terwijl hij op de smelter wacht.
- Vast onder een dak, op de grond: hij loopt eerst de deur uit.
- Leaves haalt hij zelf, met shears (halen of maken), nooit bij je base.
- Quartz: in de nether zoekt hij alles wat geladen is af, ver van lava, voordat hij opgeeft.
- Vliegen dat niet aangaat: eerst een open menu dicht.

## 0.15.65.5

Fixes uit testronde 3:
- Geen oven met een hopper erboven, eronder of ernaast: die hoort bij een machine en het resultaat zakt weg.
- Een stilstaande smelter onthoudt hij twee uur. Zijn invoer haalt hij er eerst weer uit.
- Wegleggen gaat niet meer in onbekende kisten ver van je spullen (bv. in een dorp).
- Lava en water buckets: na een gelukte rit slaat hij ze niet meer over.
- Gevechten: hij telt elke vijandige mob binnen 8 blokken mee. Bij lage hp vliegt hij omhoog, eet, en gaat verder.
- Cobweb: vastzitten onder de grond rekent de gang opnieuw uit, in plaats van naar boven te gaan.

## 0.15.65.4

- "van welke kisten moet je afblijven?" noemt alleen wat jij zelf zei: kisten op naam, plekken die "niet aanraken ..." heten en shulkers die uitstaan. Zijn eigen doelkisten noemt hij niet meer.
- Bevat ook 0.15.65.3: bomen hakken ver van je base.

## 0.15.65.3

- Bomen hakken nooit binnen 64 blokken van je kisten, labels of een plek die base of smelter heet, en nooit naast iets gebouwds. Alleen je MiniHUD-box mag. Gezien op 0.15.65.2: twee kleine oaks bij je base gehakt.
- Hout voor een kist of shulker haalt hij eerst uit een kist (je tree farm). Pas als er nergens logs liggen, hakt hij zelf.

## 0.15.65.2

Fixes uit testronde 2:
- Een smelter waar 2,5 minuut niets uitkomt, staat stil. Hij smelt de rest dan in een gewone oven. "met een gewone furnace" of "niet met mijn smelter" in je opdracht werkt ook.
- Geen hout voor een kist of shulker: hij hakt eerst logs, in plaats van te stoppen.
- Hij gaat niet slapen met een kist open. "stop" sluit ook een open kist of inventory.
- Cobweb: gangen beginnen in het midden van het blok, en hij graaft stap voor stap. Ligt het volgende web dichtbij en op dezelfde diepte, dan graaft hij er recht naartoe.
- Hij onthoudt waar hij lava, water en cobweb vond, en gaat daar eerst heen.
- Korte vluchten bij de base gaan niet meer door de handelshal.
- Een kist die weg is, vergeet hij zodra dat stuk geladen is.
- Na een gevecht werkt hij 5 seconden door, tenzij hij weer geraakt wordt.
- "hoe ver ben je" telt de tijd goed. Oud werk van voor het opstarten begint pas na "@ai verder".

## 0.15.65.1

Alles van vannacht in één versie: fixes uit testronde 1, praten met de bot en leren uit video's.

**Lijsten en schematics**
- "haal de materials van de schematic X en stop alles in shulkerboxen en stop de shulker boxen in de kist materials" begint meteen, zonder "ja". Schematicnamen mogen spaties en een apostrof hebben.
- "5x de schematic X" haalt de materialen vijf keer.
- "gebruik B in plaats van A" (of "vervang A door B") werkt ook tijdens een lopende lijst.
- Een lijst met één soort mag nu ook, als je er een kist bij noemt.
- Bij het smelten legt hij zijn eigen grondstof niet meer weg.
- Shulkers en kisten om spullen in te doen haalt hij ook bij "vers" uit je voorraad.
- Begint een opdracht ver van je base (binnen 1000 blokken), dan gaat hij eerst naar je base.
- Logs uit een kist op afstand haalt hij in één rit voor de hele lijst.
- "ga naar de nether" gaat naar het portaal, niet naar een waypoint dat er maar half zo heet.

**Bewegen en verzamelen**
- Cobweb, obsidian (water op lava, vanaf vaste grond), lava buckets en water buckets kan hij nu zelf halen.
- Geen eindeloos zoeken meer aan een oever.
- Hij verdedigt zich tegen mobs, en bij lava loopt hij eerst weg.
- Reizen voor biomes gaan nooit verder dan 3000 blokken.

**Praten en leren**
- Meerdere opdrachten in één bericht, en bijsturen tijdens een lijst.
- "hoe ver ben je" geeft meteen de aantallen.
- Leren uit een video via de webpagina. Zie docs/VIDEOLEREN.md.

## 0.15.65

- 0.15.64 en 0.15.63.1 samen in één versie. Zie de twee stukken hieronder.

## 0.15.64

- Zoeken: hij kijkt nu in alles wat geladen is (de hele render distance) in plaats van 48 blokken om zich heen, en vliegt daarna steeds 256 blokken verder. Geldt voor onder andere pumpkins, sand, gravel, dirt en logs.
- Nieuw: lava buckets vult hij zelf, alleen stilstaand op vaste grond en minstens 2 blokken van de lava.
- Nieuw: cobweb haalt hij met shears uit een mineshaft, niet in de buurt van spawners. Heeft hij geen shears, dan craft hij die.
- Sand, gravel en dirt haalt hij op een droge plek. Loopt het gat vol water, dan gaat hij ergens anders heen.
- Vastlopen: draait hij rondjes of komt er niets bij, dan kiest hij zelf een andere plek of route. Bij het halen van materialen kon dat eerst niet.
- Vastlopen in een lijst: hij laat hooguit dat ene item zitten en begint de lijst niet opnieuw.

## 0.15.63.1

Fixes uit de lijsten van 24-12 (pumpkin, slime farm, Pumpkin 2x2):
- Een lege kist waar hij een lege shulker verwachtte, vergeet hij meteen. Daarna maakt hij er zelf een (eerder: zeven keer dezelfde lege kist).
- Een geleende shulker terugleggen telt alleen als hij er echt in ging. Kent hij het label niet meer, dan legt hij de shulker met spullen terug.
- Voor het zelf halen maakt hij eerst ruimte in zijn inventory. Dat kan nu drie keer per item, niet drie keer per opdracht.
- Terracotta en packed ice maakt hij altijd zelf uit clay en ice, in plaats van ze in de wereld te zoeken.
- Wither roses uit jouw shulkers gebruikt hij niet als grondstof, alleen als ze zelf op de lijst staan.
- Wegleggen gaat niet meer naar kisten diep onder de grond (mineshafts, dungeons).
- Een onthouden plek die "niet aanraken ..." heet: kisten en shulkers binnen 48 blokken pakt hij niet en vult hij niet.
- Schematicnamen met spaties en apostrof: "haal de materials van de schematic Pumpkin 2x2-from-abfielder en stop alles in shulkerboxen en stop de shulker boxen in de kist materials".

## 0.15.63

- Dirt: hij gaat nu ook naar bekend grasland, liefst open en zonder water, en probeert tot drie plekken voordat hij opgeeft.
- Dirt, sand en andere grond haalt hij in stukken van 128 blokken in plaats van 64, met minder zoeken tussendoor.
- Bomen: hij hakt alleen nog de leaves weg die voor een stam zitten, en raapt alleen de stammen op.

## 0.15.62

- Schacht: landt hij een blok of twee naast de gekozen plek, dan hakt hij daar omlaag in plaats van over te stappen op een trap.

## 0.15.61

- Nieuw: `@ai maak een fortune 3 pickaxe en een silk touch pickaxe voor jezelf`. Hij zet books op de diamond pickaxes die hij al heeft, zonder reservestukken en zonder eerst te enchanten op de table. Lukt een book niet, dan probeert hij het met een losse pickaxe op de table.

## 0.15.60

- Hij ziet nu echt of een stuk wereld geladen is. Daardoor vergeet hij van ver geen labels van kisten meer, en onthoudt hij welke kisten naast lava staan.
- Zijn de labels van zijn eigen opslag weg maar staan de rijen er nog, dan zet hij die labels zelf terug.

## 0.15.59

- Hij onthoudt zijn weg omlaag onder de grond en gaat langs dezelfde weg terug, ook na een herstart.
- Onderweg naar buiten breekt de controle op vastzitten hem niet meer af, zodat hij niet halverwege een nieuwe gang gaat hakken.
- Een gear-opdracht gaat na het minen eerst naar boven voordat hij craft of enchant.
- Het logboek laat per ader zien hoeveel ores er weg zijn, blijven staan of geen echte ore waren.

## 0.15.58

- Schacht: hij zet vliegen eerst uit, schuift naar het midden van het blok en hakt pas als hij echt staat.
- Eigen opslag: hij herkent zijn bestaande rijen, ook als een lege kist nog geen label had, en vergeet labels van kisten die weg zijn.
- Diamond gear die hij eerder voor zichzelf maakte telt mee in een volgende opdracht. Met `@ai deze tools zijn van jou` onthoudt hij dat ook voor gear die hij nu bij zich heeft.

## 0.15.57

- Diamonds en lapis: hij zoekt een lage, dichte plek en hakt recht omlaag in plaats van een trap. Bij een grot, water, gravel of lava in de buurt gaat hij met een trap verder.
- Hij kiest de ores met de minste stappen per diamond: hele aders en plekken met meer ores bij elkaar eerst.
- Terug omhoog vliegt hij door zijn eigen schacht.
- Emeralds: hij telt zijn iron voordat hij naar de villager gaat en haalt eerst iron blocks als het te weinig is.

## 0.15.56

- Blokken om lege vakken te vullen vóór de xp farm haalt hij alleen nog uit zijn eigen opslag, nooit uit jouw kisten.

## 0.15.55

- Een gear-opdracht hakt niet meer met het stuk dat jij krijgt, en ook niet met jouw shovel, axe of hoe van dezelfde soort.
- Bedenkt hij na een fout een nieuwe aanpak, dan kan die de opdracht niet meer groter maken (een shovel werd een hele gear set).
- Losse gear die niet bij de opdracht hoort gaat in zijn eigen opslag, niet meer in jouw kisten.
- Crafting table: lukt een plek niet, dan kiest hij een andere. Hij meldt hem pas als hij er echt staat.
- Elke reis die diep onder de grond begint, start met naar boven gaan. Vindt hij recht omhoog niets veiligs, dan hakt hij een trap.

## 0.15.54

- Eigen opslag: hij zet beide helften neer met dezelfde kijkrichting, zodat het echte dubbele kisten worden.
- `@ai bouw eigen opslag` herstelt twee losse chests naast elkaar: hij kijkt erin, haalt een lege helft weg en zet hem goed terug.
- Uitgang van de xp farm: komt hij niet recht bij het eerste punt, dan vliegt hij via een berekende route om de muur heen.

## 0.15.53

- Vóór het minen gaat alles wat de gear-opdracht niet gebruikt in zijn eigen opslag. Hij neemt nog één stapel eten mee.
- Raakt zijn inventaris vol in een mijngang, dan gooit hij daar puin weg en graaft hij verder, in plaats van zonder diamonds naar boven te gaan.
- Craften: zodra hij de crafting table kan aanklikken, stopt hij met vliegen en opent hij hem.

## 0.15.52

- Eigen opslag: hij zoekt verder rond je base naar een plek (tot 110 blokken) en gras telt niet meer als obstakel. Zijn er geen 12 plekken, dan zijn 10 dubbele kisten ook goed.
- Een halve kist maakt hij eerst af tot een dubbele. Een chest die naast de rij terechtkwam, pakt hij weer op. Helften zonder label krijgen het label alsnog.
- Blokken neerzetten: gras, bloemen en leaf_litter die in de weg staan slaat hij eerst weg.
- Craften: kan alles uit één kist komen, dan haalt hij het daar in één keer. De planks voor een crafting table tellen mee.
- Kan hij niet bij een bed komen, dan probeert hij dat bed een half uur niet meer.
- Voor controle van buitenaf staan de enchants van wat hij bij zich heeft en van het open menu nu in /toestand ("enchants" en "menuEnchants").

## 0.15.51

- Nieuw: één stuk diamond gear met de enchants die jij kiest, eventueel voor een vaste kist of shulker. Bijvoorbeeld "@ai maak een diamond shovel met silk touch, efficiency 5, unbreaking 3 en mending voor in de shulker op x y z". Typefouten in de enchants mogen.
- Nieuw: de bot krijgt een eigen opslag bij je base: 12 dubbele kisten in nette rijen, met het label "ai boeken". "@ai bouw eigen opslag" zet ze neer, "@ai waar komt je eigen opslag" laat eerst alleen de plek zien, en met "@ai bouw eigen opslag op x y z" kies je zelf de hoek.
- Zijn books en reservestukken gaan in die opslag, niet meer in jouw kisten. Heeft hij een book nodig, dan kijkt hij daar eerst.
- Overbodige enchanted books gaan door de grindstone; de gewone books gebruikt hij opnieuw. Books met alleen een curse legt hij apart.
- Sneller: maakt een opdracht ook een diamond pickaxe, dan craft hij die in de mijn zodra hij 3 diamonds heeft en mint hij daarmee verder.
- Hij craft daarvoor eigen stukken en reservestukken, en koopt de books die nog missen bij de librarians. Pas als dat niet lukt pakt hij hooguit 3 passende enchanted books uit jouw kisten, en dat zegt hij erbij.
- Kan een enchant niet op dat stuk, of gaan twee enchants niet samen, dan zegt hij dat meteen.
- In het log staat bij elke kist nu ook waarvoor hij iets pakte of weglegde.

## 0.15.50

Belangrijke fix: in 0.15.42 tot en met 0.15.49 kon een gear-opdracht jouw eigen enchanted tools uit een kist pakken en in de grindstone leggen.

- De bot enchant, grindt en combineert alleen nog gear die hij in dezelfde opdracht zelf maakte. Hij houdt dat per stuk bij, ook na opnieuw opstarten. Lijkt een stuk van jou precies op dat van hem, dan blijft hij van allebei af.
- Tools, armor en books met enchants blijven in je kisten en shulkers. Uitzonderingen: je vraagt zelf om het item, hij leent een Silk Touch pickaxe, of hij haalt gear terug die hij er zelf in legde.
- Items met enchants of een eigen naam gaan nooit op in een recept, een smelter of als brandstof.
- Haalt de grindstone niets van een stuk af (alleen een curse), dan stopt hij daar meteen mee en meldt hij het.
- "Maak nieuwe uitrusting" maakt een nieuwe diamond set. Je eigen gear verandert er niet door.
- Books zetten op je eigen gear kan nog steeds als je erom vraagt, maar alleen met books die hij zelf maakte of kocht.
- Het log toont de enchants voor en na elke beurt op de grindstone en het anvil, en bij elk enchanted item uit een kist. Per kist onthoudt hij welke enchanted items erin liggen.

## 0.15.49

- Nieuw: iron en coal minen. Ligt er geen iron in de kisten, dan mint hij iron ore (y 8 tot 56, ver van je base) en smelt hij de raw iron. Hiervoor gebruikt hij stone pickaxes.
- "@ai mine 32 iron", "@ai mine 32 coal" en "@ai haal 10 iron ingots" werken direct.
- Smelten: heeft hij geen furnace of brandstof, dan maakt hij eerst een furnace en haalt of mint hij coal.

## 0.15.48

- Crafting table onder de grond: alleen op een plek die hij vanaf zijn plek kan aanklikken. Is die er niet, dan hakt hij eerst een blok uit de wand.
- Ligt er lava of vuur bij een kist, of kan hij er niet bij, dan maakt hij bij het craften een nieuw plan met de volgende kist. Kisten bij lava onthoudt hij meteen.
- Kan hij geen goede pickaxe krijgen, dan begint hij niet aan een mijnreis.

## 0.15.47

- Diep onder de grond zoekt hij eerst een open weg naar boven (zijn eigen trap of een grot). Pas als die er niet is hakt hij.
- Zonder pickaxe hakt hij een trap vanaf de grond in plaats van zwevend recht omhoog. Hij wisselt niet meer na 12 seconden van blok: hoe lang hij mag slaan hangt af van het blok en zijn tool.
- In de mijn stopt hij als zijn pickaxes samen nog 25 blokken aankunnen en hij geen nieuwe kan maken.
- Voorbereiding op een mijnreis: eerst een crafting table en sticks, dan pas de iron pickaxes. Gaat hij na een onderbreking verder terwijl hij nog in de mijn zit, dan gaat hij hiervoor eerst naar boven.
- Craften zonder werkbank en zonder hout: hij haalt of maakt eerst een crafting table.

## 0.15.46

- Voor een mijnreis naar diamonds of lapis zorgt hij voor genoeg pickaxes (samen goed voor zo'n 500 blokken) en neemt hij sticks en een crafting table mee.
- Raakt de pickaxe onder de grond op, dan craft hij daar een nieuwe (iron als het kan, anders stone voor de gewone steen) en neemt hij de crafting table weer mee.
- Tools zonder enchants gebruikt hij helemaal op. Enchanted en netherite tools spaart hij nog wel.
- Heeft hij niets meer om mee te hakken, dan gaat hij door de gang terug naar boven, zo nodig met de hand.

## 0.15.45

- Meekijken breekt een gang naar diamonds of ancient debris niet meer af omdat er onderweg nog niets bijkomt. Staat hij in de gang een minuut op dezelfde plek, dan grijpt het nog steeds in.
- Een blok breken telt niet meer als stilstaan, ook niet in de tijd per opdracht. Langer dan 10 seconden op hetzelfde blok telt wel.
- Een lange gang graven telt nu als verplaatsing bij de controle "aan het hakken en er komt niets bij".

## 0.15.44

- Gear maken: een stuk gear dat ver weg in een kist ligt haalt hij niet meer op als hij het met diamonds van dichtbij kan craften.
- Lapis: ligt er dichtbij minstens een kwart van wat hij wil, dan vliegt hij niet ver weg voor de rest.

## 0.15.43.1

- Craften kijkt eerst alleen naar kisten dichtbij (300 blocks). Is dat genoeg, dan geen verre reis meer voor een paar planks (gezien: 1100 blocks voor 2 oak planks).

## 0.15.43

- glowstone en snow_block: hij mint er dust en snowballs voor en craft het blok daarvan. Eerder bleef hij wachten op een blok dat bij het minen nooit valt.
- glowstone zoekt hij ook hoog aan het plafond.
- kelp en sea_pickle haalt hij onder water, met een helm met Respiration (net als clay).

## 0.15.42.2

- Nieuwe items die hij zelf uit de wereld haalt: glowstone dust (nether), sugar cane, cactus, pumpkin, kelp, sea pickle en snowballs. Hij weet in welke biomes die groeien.

## 0.15.42.1

- Overgenomen geheugen: routes leert hij uit de opnames van allebei de accounts, zodat de oude routes niet verdwijnen. Was het routebestand al gekrompen, dan leert hij het opnieuw.

## 0.15.42

- Nieuw: diamond gear zonder netherite. "@ai maak diamond tools en een extra diamond armor set" maakt eerst tools voor hemzelf (sword, Fortune pickaxe, Silk Touch pickaxe, axe, shovel) en daarna een extra set voor in een kist, allebei met alle enchants en Mending.
- Netherite tools en wapens blijven voorlopig van jou: hij pakt ze niet uit een kist en hakt of vecht er niet mee. Uitzondering: als hij stikt onder zand of gravel. Mag het later wel: "@ai netherite lenen aan" (en "uit").
- Heeft hij geen pickaxe die hij mag gebruiken, dan maakt hij eerst zelf een iron pickaxe. Voor gear maakt hij ook een iron sword als hij geen zwaard heeft.

## 0.15.41.2

- "@ai netherite lenen aan/uit": standaard uit. Zet je het aan, dan mag hij ook netherite tools uit kisten lenen.

## 0.15.41.1

- Netherite tools en wapens leent hij nooit uit een kist: die zijn van jou. Voor Silk Touch zoekt hij een pickaxe van een ander materiaal.

## 0.15.41

- De wereldkaart wordt bij het afsluiten van het spel helemaal opgeslagen. Eerst gingen de laatste minuten verloren.
- Halve kaartbestanden van vroeger ruimt hij zelf op.

## 0.15.40.1

- Geheugen overnemen voor een ander account slaat half geschreven `.tmp`-bestanden over.

## 0.15.40

- Terug uit de nether vliegt hij eerst; pas als dat niet lukt graaft hij een gang. Na ancient debris begint hij wel met de gang.
- Na het pakken of wegleggen wacht hij ruim een halve seconde tot de server het bevestigt en telt dan pas. Ging het niet goed, dan probeert hij het nog één keer.

## 0.15.39.1

- Geheugen hoort nu bij de server, niet bij het account. Een alt op dezelfde server kent meteen dezelfde kisten, plekken, routes en kaart. Het oude geheugen per account wordt bij de eerste keer automatisch overgenomen (kopie).
- Silk Touch pickaxe lenen alleen nog uit kisten bij de basis (binnen het bereik), niet uit verre farm-kisten. Na de opdracht legt hij hem terug in dezelfde kist.

## 0.15.39

- Houdt lava of vuur hem twee keer op dezelfde plek tegen, dan vliegt hij eerst naar een vrije plek hoger of verder weg en plant daar opnieuw. Gezien: 2 minuten stil naast lava in de nether.
- "Leg in kist" luistert nu naar het gevraagde aantal.

## 0.15.38

- Naar een boom die verder dan 8 blocks weg staat vliegt hij, in plaats van te lopen. Komt hij er lopend niet, dan vliegt hij alsnog.
- Hangt hij vast bij een boom, dan neemt hij een andere boom (tot 6 keer) in plaats van op te geven.
- Loskomen: staat hij op de grond, dan stijgt hij op in plaats van alleen te springen.

## 0.15.37.1

- Heeft hij Silk Touch nodig (ice, grass) en niet bij zich, dan haalt hij de Silk Touch pickaxe zelf uit een bekende kist. Kan dat niet, dan zegt hij dat hij een Silk Touch pickaxe mist (niet "ik mis ice").

## 0.15.37

- Een afgebroken shulker laat hij niet meer liggen: lukt lopen niet (een hek ertussen), dan vliegt hij eroverheen. Hij blijft het proberen zolang de shulker er ligt, hooguit 4 minuten.
- Ook andere spullen achter een hek haalt hij vliegend op.
- Is de kist vol bij "leg weg", dan legt hij de rest in een andere opslagkist en zegt hij dat.

## 0.15.36.1

- Nieuwe opdracht: "@ai verzamel 4 warped_stem, 8 moss_block, 16 clay in kist test vers". Een eigen lijst in één keer, in shulkers in de kist met dat label (zelf neergezet als die er niet is). Met "vers" komt niets van de lijst uit je voorraad: alles zelf uit de wereld.

## 0.15.36

- Diep onder de grond en het doel ligt boven: hij zoekt zelf een weg naar boven tot in de open lucht en hakt zich erdoor. Nooit langs lava en niet bij gebouwen. Eerst vloog hij door de grot terug en liep daar vast.
- Onder water met een plafond boven zich: na 4 seconden hakt hij naar boven, in plaats van ertegenaan te blijven duwen.
- Een kist die één keer niet in het vizier kwam, slaat hij niet meer over voor de rest van de opdracht. Pas na 3 keer.
- In het logboek staat nu ook waar hij heen kijkt en waar hij heen zou moeten kijken als mikken niet lukt.

## 0.15.35

- Minen: loopt hij even vast, dan slaat hij alleen dat ene block over en niet de hele plek. Liggen er nog blocks, dan doet hij nog een ronde voor hij wegvliegt. Gezien: weg met 3 van de 25 moss terwijl er 22 lagen.
- In een grot graaft hij eerst een gang naar een ander stuk moss of clay in de buurt.
- Moss carpet telt niet meer als iets wat iemand bouwde (daardoor liet hij moss ernaast liggen).
- Kist of shulker vlak onder hem: hij kijkt nu echt naar het block in plaats van ernaast.
- Ook bij deuren, bedden, knoppen en de crafting table klikt hij eerst met een veilige hand.

## 0.15.34.1

- Voor het openen van een kist neemt hij eerst een veilige hand (leeg vak of gereedschap), nooit een bucket of iets plaatsbaars. Gezien: powder snow tegen een huisje gezet.

## 0.15.34

- Moet hij door een portal, dan stopt hij niet meer vlak ervoor (gezien: 6 seconden stil).
- Na het breken van één block raapt hij op wat eruit valt.

## 0.15.33.1

- Shulkers met een ID in de doelkist tellen nu met hun volle inhoud mee (een shulker met 1728 nether bricks telde als 13).
- Warped en crimson bomen worden herkend (wratblokken in plaats van bladeren), en "geen boom" pas na vier zoekbeurten van een seconde.

## 0.15.33

- Samengevoegd: 0.15.32 (portals) en 0.15.31.1 (doelkist, verre voorraad).

## 0.15.32

- Gaat hij per ongeluk door een portal, dan stopt elke stap meteen en gaat hij door datzelfde portal terug. Eerder vloog hij in de nether door naar de plek van een chest in de overworld.
- Een portal is voor elke vliegroute nu een muur, en vlak ervoor laat hij de toetsen los. Alleen als hij er echt door moet, gaat hij erin.
- Terug uit de nether neemt hij eerst het portal waar hij door kwam, niet een ouder portal dat hij nog kende.
- Ligt een materiaal niet in de buurt, dan verspilt de bewaking geen tijd meer aan loskomen op dezelfde plek.

## 0.15.31.1

- Wat al in shulkers in de doelkist ligt (ook met de hand erin gelegd) telt als binnen; hij haalt het niet opnieuw.
- Van ver weg haalt hij alleen wat hier echt ontbreekt (eerst: 1100 blokken vliegen voor 1 stick met planks bij zich).
- Een shulker of kist zet hij niet meer binnen 8 blokken van een netherportaal neer.

## 0.15.31

- Hij vindt materialen nu zelf, ook als ze niet in de buurt liggen. Zeg één keer `@ai seed <seed van je wereld>`. Daarna weet hij waar elke biome ligt: ice, packed ice, moss, powder snow, clay, warped en crimson stem, alle houtsoorten, terracotta, mud en meer.
- Ligt iets hier niet, dan vliegt hij naar het dichtstbijzijnde stuk van de juiste biome, en als dat niets is naar het volgende (hooguit vier). Voor moss graaft hij zelf een gang naar de lush cave.
- Powder snow schept hij zelf met lege buckets. Heeft hij die niet, dan maakt hij ze.

## 0.15.30

- Aan het eind van een materialenlijst opent hij de chests en shulkers en telt hij alles na, ook wat in shulkers zit. Ligt er minder dan hij dacht, dan haalt hij dat alsnog. In het verslag staat hoeveel soorten echt compleet zijn.
- Voor een reis legt hij dubbele tools in een chest bij de base. Van elke soort houdt hij de beste bij zich, en bij pickaxes ook de beste met Silk Touch.

## 0.15.29

- Armor set hervatten met `@ai verder`: liggen de stukken in een chest bij de base, dan pakt hij die eerst zelf. Eerst begon hij dan aan nieuwe stukken.
- Hij onthoudt wat een librarian voor een book vraagt. Heeft hij te weinig emeralds, dan verdient hij eerst genoeg bij en gaat hij daarna terug.

## 0.15.28

- Je AI-model krijgt bij elke keuze en opdracht de kennis mee die erbij past: volgorde van een grote lijst, smelter, nether, enchants, ruilen, wat te doen als iets niet lukt.
- Je kunt hem in de chat zelf iets leren terwijl hij bezig is: `@ai andere plek`, `@ai kom eruit`, `@ai kom los`, `@ai sla dit item over`, `@ai terug naar waar het lukte`. Helpt het, dan doet hij dat de volgende keer bij dit probleem zelf.
- `@ai hulplijst` laat zien wat hij nog niet zelf kreeg opgelost.
- Een plek waar hij 32 of meer van iets haalde (clay, moss, sand) onthoudt hij als vindplaats.
- Na een lange verzamelklus gaat hij terug naar waar de opdracht begon, ook vanuit de nether.

## 0.15.27

- De bot kijkt nu zelf mee. Komt er 90 seconden niets bij van wat je vroeg, of blijft hij 60 seconden op dezelfde plek zonder dat er iets verandert, dan grijpt hij zelf in.
- Hij neemt eerst wat bij dit probleem eerder hielp, dan de vaste oplossingen (andere plek, naar open ruimte). Intussen kiest je eigen AI-model op de achtergrond wat hij daarna probeert. De bot wacht daar niet op.
- Het model kiest alleen uit zes vaste acties. Lava, vuur, lucht en vallen blijven vaste code.
- Wat hielp en wat niet, onthoudt hij in `aispeler/meekijken.json`. Regels in het logboek: MEEKIJKEN.
- Mislukt een stap in de nether, dan probeert hij nu ook daar een andere aanpak voordat hij de stap overslaat.

## 0.15.26

- Zit hij in een gat zonder vrije weg, dan zoekt hij meteen de kortste veilige weg naar buiten en hakt hij die zelf open. Vóór elk block kijkt hij of er geen lava of water bij zit. Naast gebouwen en binnen 16 blocks van een chest hakt hij nooit.
- Hangt hij 6 seconden op dezelfde plek (eerst 10), dan maakt hij zich los.
- moss_block en nether_wart_block telden als gebouwd. Daardoor vond hij nooit moss en mocht hij in een crimson forest niets weghakken.
- In de nether loopt hij niet meer ver naar een ore (het pad ging omlaag tot vlak bij de lava): hij vliegt, of hij kiest een andere ore.

## 0.15.25.1

- Afgraven gaf te snel op: drie zoekbeurten in 0,17 s direct na aankomst (moss_block). Nu één zoekbeurt per seconde, vier keer.

## 0.15.25

- Minen: hij mikt niet meer op de uiterste rand van een block. Daar bleef zijn vizier er net naast hangen (gezien: 17 seconden zonder te slaan). Lukt mikken niet, dan probeert hij na een seconde een ander punt, daarna een andere plek en daarna een ander block.
- Hij blijft niet meer wisselen tussen de ore en het block ervoor, en maakt een vlucht naar een betere plek nu af.
- Aders gaan voor losse ores. Gaat vuur niet uit, dan laat hij alleen de ores vlak ernaast zitten.
- Komt er in een minuut bijna niets bij van wat hij zoekt, dan gaat hij naar een ander stuk.

## 0.15.24.1

- Het totaal voor zelf halen telt nu alle items van de lijst mee (moss_block en blue_ice gaven nog "totaal 0").

## 0.15.24

- "verzamel 20 clay_ball", "haal 64 sand" en "hak 32 oak logs" werken nu direct, zonder taalmodel: eerst uit de kisten, de rest haalt hij zelf. Eerder vloog hij alleen naar de clay en zei hij "Klaar".

## 0.15.23

- Hij let nu zelf op of zijn werk iets oplevert. Is hij 40 seconden bezig op dezelfde plek zonder voortgang, of hakt hij 90 seconden zonder dat er iets bijkomt, dan kiest hij zelf een andere aanpak. Dat staat als VOORTGANG in het logboek en in het pauzelogboek.
- Minen: hakt hij zwevend en kan hij ook ergens staan, dan gaat hij daarheen (zwevend is vijf keer zo traag). Slaat hij veel langer dan een block hoort te kosten, dan gaat hij ergens anders staan en neemt hij daarna een ander block.
- Loopt één stap van een reeks vast, dan kiest die stap een andere plek in plaats van dat het hele item mislukt.

## 0.15.22

- Clay minen: met een helm met Respiration gaat hij het water in en hakt hij onder water, staand op de bodem als dat kan. Bij minder dan 40% lucht of 5 hartjes gaat hij omhoog tot zijn lucht weer vol is. Drops haalt hij vliegend uit het water.
- Dit geldt alleen voor water. Lava blijft verboden.

## 0.15.21

- Minen: zit er een ander blok voor de ore en is hij dichtbij genoeg, dan hakt hij dat eerst weg. Anders vliegt hij in één keer naar een plek waar hij de ore kan zien en raken, nooit boven lava. Is er geen looppad, dan blijft hij niet meer wachten (gezien: 154 seconden bij quartz zonder één ore).
- Spullen die hij niet kan oprapen, laat hij na een seconde liggen in plaats van 25 seconden te wachten.
- Een kist die twee keer niet open ging, slaat hij de rest van de sessie over.
- Hij vliegt naar het bed en terug in plaats van te lopen. "vlieg 6 omlaag" stopt boven water of lava.
- Bij het ruilen noemt hij het goede beroep van de villager.

## 0.15.20.1

- Zelf halen voor de hele lijst in één keer werkt nu ook voor quartz en ice: het totaal was 0 door een andere naam (nether_quartz_ore, packed_ice), dus hij ging voor 9 quartz de nether in en daarna niet meer voor de 368 observers.

## 0.15.20

- Niet meer wachten bij de smelter zolang er andere items te doen zijn: hij vult hem, gaat verder en haalt het later op. Items die gesmolten moeten worden komen vooraan.
- Bij een materialenlijst zegt hij meteen zijn plan: wat hij direct kan maken, wat door de smelter gaat en wat hij zelf gaat halen. Zand, dirt en dergelijke haalt hij in één keer voor de hele lijst.
- Bows koopt hij alleen bij een fletcher, en hij onthoudt welke villager wat verkoopt.
- Staat hij bij het minen 2 seconden stil zonder te slaan, dan neemt hij eerst een ander blok en komt hij later terug.
- Mislukt een stap, dan probeert hij het meteen opnieuw; pas daarna denkt hij na over een andere aanpak.
- Het logboek krijgt per opdracht een TIJD-regel met de duur en hoe lang hij stilstond.

## 0.15.19

- Een fout uit 0.15.18 hersteld: de controle op lava kon zelf vastlopen als er geen opdracht liep.

## 0.15.18

- Eén laatste controle voor elke beweging van elke taak: eindigt een stap binnen de remweg in lava, of stapt hij van een rand met lava eronder, dan laat hij de looptoetsen los. Dat geldt voor vliegen, lopen, jouw routes volgen, minen, oprapen en loskomen.
- De vliegtoets zet vliegen nooit meer uit zonder veilige grond onder hem, ook niet via een los commando of het externe programma.
- Lava dichtmaken doet hij alleen nog vanaf vaste grond, niet meer zwevend vlak erboven.

## 0.15.17

- Vliegen gaat nooit meer uit zonder veilige vaste grond binnen 3 blokken onder hem, bij geen enkele taak. Eerst zette hij het uit boven een lavameer om naar een quartz-ader te lopen.
- Moet hij lopen terwijl hij in de lucht hangt, dan vliegt hij eerst naar vaste grond.
- Uit de lava kiest hij liefst land zonder lava of vuur binnen 3 blokken. Staat hij toch op een randje, dan vliegt hij door naar veilig land.
- Ore boven open lava slaat hij over, tenzij er veilige vaste grond is van waar hij erbij kan. Na een mislukte ader gaat hij eerst terug naar vaste grond.

## 0.15.16.1

- "Verzamel/mine 900 quartz" werd "Minen: 640x diamond". Nu verzamelt hij quartz (met de netherreis als het moet); alleen diamond en lapis gebruiken de mijnopdracht.

## 0.15.16

- Is er geen vrije weg, dan vliegt hij niet meer blind rechtdoor. Hij probeert het vanaf een andere hoogte en stopt anders met een duidelijke melding.
- Ligt een plek aan de andere kant van het bedrock-dak van de nether, dan zegt hij dat meteen. Eerst duwde hij daar tegen het plafond.

## 0.15.15

- Vliegend volgt hij nu de lijn van zijn route zelf. Vooruit en omhoog gingen elk op hun eigen snelheid, zodat hij een boog vloog naast de nagekeken lijn en tegen muren en dakranden kwam.
- Heeft hij de hoogte van de route nog niet en is daar geen ruimte, dan stijgt of daalt hij eerst en gaat dan pas vooruit. Hij kijkt daarbij met zijn hele hitbox en naar alles tussen zijn hoogte en de route.
- Elke vlucht wordt eerst uitgeprobeerd, ook tijdens het minen. Is de rechte lijn niet vrij, dan zoekt hij een weg eromheen.
- Routes houden liever een blok ruimte tot muren, plafonds en randen, en bochten snijdt hij alleen af als dat echt vrij is.

## 0.15.14

- Voor een gear-opdracht mag hij ancient debris halen, ook als "zelf graven" uit staat. Sinds 0.15.12.1 werd die reis overgeslagen.

## 0.15.13.1

- Lege shulkers in de doelkist (zoals "materials") tellen nu mee en worden gebruikt bij het inpakken.
- Met "zelf graven uit" plant hij geen reis meer naar de nether om te graven.

## 0.15.13

- Dichtbij vliegen (blok voor blok) blijft niet meer seconden stilhangen vlak naast een punt van de route.

## 0.15.12

- Elke geladen chunk binnen je render distance komt meteen op de kaart, nieuwe stukken eerst en te beginnen waar hij heen vliegt. Eerst was dat één chunk per tik, en liep de kaart op volle vaart achter.
- Tijdens het vliegen kijkt hij steeds de hele rest van de route na op de kaart en legt hem zo nodig om zonder te stoppen.
- Hij vliegt niet sneller dan de kaart: voor een stuk dat er nog niet op staat houdt hij in.
- In het log staat elke 10 seconden hoeveel chunks nog ontbreken en hoe lang de traagste erover deed.

## 0.15.11

- Brandt hij in de lucht, dan vliegt hij meteen naar het dichtstbijzijnde land. Eerst bleef hij stil hangen en deed hij een noodstop, en zo zakte hij brandend in de lava.
- De bewaarde kaart van de nether wordt na een herstart weer geladen. Door een fout in de bestandsnaam begon hij daar elke keer opnieuw.

## 0.15.10

- Vliegend kijkt hij verder vooruit naar lava en vuur: minstens 8 blokken en op volle vaart zijn hele remweg plus reactietijd. Eerst kon dat maar 3 blokken zijn, en vloog hij door een lavafall die nog niet op de kaart stond.
- Hij kijkt ook waar zijn vaart hem heen brengt (in een bocht), en houdt in voor een stuk wereld dat nog niet geladen is.

## 0.15.9

- In lava breekt hij meteen alles af en vliegt hij langs de kortste vrije weg naar het dichtstbijzijnde land waar hij echt kan komen. Hij gaat pas verder met zijn opdracht als hij op land staat.
- Valt het vliegen uit boven lava, dan zet hij het meteen weer aan.
- Geen enkele taak kan hem nog laten zakken naar lava zonder vloer ertussen. Zit hij te laag, dan gaat hij omhoog.

## 0.15.8

- Hij controleert elke tik of zijn echte plek nog bij de route past. Zet de server hem terug, gaat hij door een portaal of raakt hij van zijn lijn, dan maakt hij meteen een nieuwe route vanaf waar hij echt is.

## 0.15.7

- Vliegen boven lava: minstens 5 blokken erboven is genoeg en hoger mag altijd. Hij stopt niet meer voor lava die ver onder hem ligt. Lava voor hem of een lavafall blijft een reden om eromheen te gaan.
- Eén vloeiende vlucht: hij plant het vervolg al tijdens het vliegen, slaat tussenpunten over zodra het volgende punt vrij in zicht is en remt alleen nog voor scherpe bochten.

## 0.15.6

- Stromende lava en stromend water komen nu direct op de kaart: elk blok dat de server doorgeeft wordt meteen bijgewerkt, ook als de stroming weer weggaat. Eerst kon dat 10 tot 60 seconden duren.
- Een stuk wereld dat opnieuw geladen wordt, scant hij meteen opnieuw. Nieuwe stukken staan sneller op de kaart.
- Vliegt hij jouw eigen route na, dan kijkt hij nu ook daar vooruit naar lava en vuur en plant hij eromheen.
- Lopend houdt hij een blok afstand van lava en vuur als dat kan.
- Gangen: tot 3 stappen (op een trap 2) tegelijk hakken en dan doorlopen, in plaats van per blok draaien en stoppen.

## 0.15.5.3

- "Haal uit kist" met een plek (coördinaten of naam) pakt nu uit precies die kist, niet uit de dichtstbijzijnde.
- Staat hij bovenop de kist die hij wil openen, dan gaat hij er eerst naast staan.

## 0.15.5.2

- Is de uitvoerkist van een smelter bijna vol met iets anders (zoals stone), dan haalt hij die eerst leeg en legt het weg.
- Geen kist met ruimte bij je basis: hij zet zelf een dubbelkist neer (en maakt de kisten als hij er geen twee heeft).

## 0.15.5.1

- In de invoerkist van een smelter komen alleen nog items die echt in een oven smelten (vanilla smeltrecept), met een harde controle vlak voor het neerleggen, ook bij doorspoelen. Gezien: quartz blocks, coal ore en een powered rail in de smelter.
- Kisten van een bekende machine (invoer en uitvoer) tellen nooit meer als gewone opslag bij het wegleggen.

## 0.15.5

Voor Minecraft 26.3 met Fabric API.

- **Kaart tot je render distance** (hooguit 24 chunks) en over de hele hoogte, dus ook onder de grond en achter andere blocks. Eerder was dat 8 chunks en 64 blocks omhoog en omlaag.
- **Vast onder een boom:** hij probeert nu ook omlaag, niet alleen opzij en omhoog.
- **Kaart bewaren** gebeurt op de achtergrond, zodat het spel niet hapert.

## 0.15.4.1

- "Haal uit kist" vindt nu ook een bekende kist of shulker tot 4000 blokken ver in dezelfde dimensie, en gaat er eerst heen. Staat de kist in een andere dimensie, dan zegt hij welke.

## 0.15.4

Voor Minecraft 26.3 met Fabric API.

- **Route binnen 1 seconde:** het plannen van een lange vliegroute is veel sneller en stopt na 0,7 seconde. Is hij dan nog niet bij het doel, dan vliegt hij het stuk dat al klaar is en plant hij onderweg verder. Eerder kon dit 4 seconden duren en vloog hij daarna rechtdoor.

## 0.15.3

Voor Minecraft 26.3 met Fabric API.

- **Proefvlucht vooraf:** tijdens het vliegen probeert hij steeds de volgende 8 blocks uit met zijn eigen hitbox en de echte vorm van elk blok. Past het niet, dan plant hij meteen een andere route.
- **Botst hij toch**, dan blijft hij er niet tegenaan vliegen maar kiest hij na een halve seconde een andere weg.
- **Lange routes** houden nu rekening met de breedte van het character, zodat hij geen bomen meer schampt.

## 0.15.2

Voor Minecraft 26.3 met Fabric API.

- **Korte stukken vliegen op de echte blokken:** binnen 24 blocks plant hij nu blok voor blok om bomen, muren en water heen. Eerder vloog hij binnen 12 blocks altijd rechtdoor.
- **Water op de kaart:** de wereldkaart onthoudt nu ook water, en lange vliegroutes gaan er niet meer doorheen als dat niet hoeft.
- **Kaart sneller bij:** de chunks om hem heen kijkt hij elke seconde opnieuw na in plaats van elke 5 seconden.
- **Kort vliegen na een laag dak** ging soms naar een verkeerd punt; dat klopt nu.

## 0.15.1

Voor Minecraft 26.3 met Fabric API.

- **Liever droog:** hij loopt om water heen als dat kan, in plaats van erin te springen.
- **Vast in het water?** Dan houdt hij zijn hoofd boven water en vliegt hij na 3 seconden naar de kant.
- **Rustige camera:** schiet hij een punt van zijn pad voorbij, dan gaat hij door naar het volgende in plaats van om te draaien. Ook bij vallen en bij "los komen" draait hij niet meer rond.

## 0.15.0

Voor Minecraft 26.3 met Fabric API.

- **Altijd alle enchants:** een set wordt pas netherite als elk stuk alles heeft wat je vroeg. Hij gaat door met rerollen, combineren en books kopen, ook als dat langer duurt, en maakt of mint daar extra diamond stukken voor.
- **Lukt het na vier rondes zonder vooruitgang echt niet**, dan stopt hij, zegt hij precies wat mist en gaat hij niet naar de nether. Met `verder` gaat hij door.
- **Mending** komt pas op een stuk als al het andere erop zit.
- **Protection 4 op de chestplate**, geen Fire Protection en ook geen Thorns meer.
- **Te vaak op het anvil geweest** en nog niet af? Dan maakt hij een nieuw stuk.

## 0.14.2

Voor Minecraft 26.3 met Fabric API.

- **Eerst de overworld:** bij een schematic doet hij eerst de items die uit de overworld komen. Items met quartz, nether bricks en warped doet hij daarna, zodat één netherreis genoeg is.
- **Verder van je base graven:** zelf graven doet hij pas op meer dan 80 blocks van je kisten. Dat was 48.

## 0.14.1

Voor Minecraft 26.3 met Fabric API.

- **"ga naar" in de nether naar een plek in de overworld** weigert hij nu: eerst moet hij terug door het portaal. Eerder vloog hij 1300 blocks de nether in, naar de coördinaten van base1.
- **Quartz in één reis:** gaat hij voor een schematic naar de nether, dan haalt hij in één keer de quartz voor alle items die nog quartz nodig hebben, niet per item.
- **Kopen:** emeralds die al in het betaalvak liggen tellen nu mee, dus hij stopt niet te vroeg.

## 0.14.0

Voor Minecraft 26.3 met Fabric API.

- **De goede schematic:** "verzamel de materialen van de schematic Pumpkin_Dispensing_Variant" pakt nu die schematic. Eerder las hij "de" als naam en nam hij de geselecteerde schematic.
- **Spawn eggs ook niet in het overzicht** dat hij vooraf geeft.
- **Kopen stopt als de emeralds op zijn,** met "Te weinig emeralds". Eerder liep hij de andere villagers nog langs.

## 0.13.6

Voor Minecraft 26.3 met Fabric API.

- **Verkoopt ook de laatste stapel iron:** wat al in het ruilvak lag telde niet mee, waardoor hij te vroeg stopte.
- **Prijs van een book** staat nu in het logboek, ook als hij het niet kan betalen.
- **Mist er nog een enchant**, dan probeert hij het één keer opnieuw en zegt hij het, voordat hij naar de nether gaat.

## 0.13.5

Voor Minecraft 26.3 met Fabric API.

- **Chests naast lava** onthoudt hij nu, zodat hij er ook van ver weg en na een herstart niet meer heen vliegt.
- **Niet meer vast in de trading hall:** na een kort stukje vliegen laat hij alle looptoetsen los.
- **Bookshelves** zoekt hij alleen bij librarians.
- **Geen gear op de grond:** bij de enchanting table, grindstone, anvil en smithing table houdt hij vakken vrij in de inventory.
- **Enchanted books** haalt hij alleen uit chests bij je base, niet voor één book uit de xp farm.

## 0.13.4

Voor Minecraft 26.3 met Fabric API.

- **Eerst ruimte, dan inkopen:** met een volle inventory kreeg hij geen emeralds of iron uit de chests. Nu legt hij eerst weg wat hij niet nodig heeft.
- **Gewone books:** liggen die nergens, dan koopt hij bookshelves bij een librarian, zet ze neer en breekt ze (3 books per stuk).
- **Enchanted books uit je chests** gebruikt hij eerst, voordat hij nieuwe koopt.
- **Mending voor netherite:** Mending koopt hij als eerste, en zolang een stuk geen Mending heeft gaat hij niet naar de nether en maakt hij er geen netherite van.

## 0.13.3

Voor Minecraft 26.3 met Fabric API.

- **Terug op de farmplek:** langs palen en hoeken draait hij eerst naar het volgende punt en loopt dan recht vooruit.
- **Uit een huisje:** staat hij onder een dak, dan loopt hij eerst naar buiten voordat hij gaat vliegen.
- **Verder met een set** begint niet opnieuw met diamonds minen voor reservestukken.
- **Volle inventory:** voor het minen maakt hij ruimte, en is hij onderweg toch vol, dan gaat hij naar huis.

## 0.13.2

Voor Minecraft 26.3 met Fabric API.

- **Uit de nis in de xp farm:** onder een laag dak zag hij nooit een uitweg naar de chest, enchantment table en grindstone. Dat kwam door een marge van een hondertste block; die is weg.
- **Terug naar de farmplek:** hij houdt nu wat afstand van palen en hoeken, zodat hij daar niet blijft haken.
- **Voorraad klopt:** alleen chests in de overworld waar hij bij mag tellen mee.
- **Prismarine gaat als laatste weg** als de inventory vol is en er geen chest te bereiken is.

## 0.13.1

Voor Minecraft 26.3 met Fabric API.

- **Niet meer rondjes vliegen aan het eind van een route:** bij het laatste punt draait hij eerst goed en vliegt hij er dan in kleine tikjes naartoe. Komt hij 4 seconden niet dichterbij, dan gaat hij door met de volgende stap.

## 0.13.0

Voor Minecraft 26.3 met Fabric API.

- **Diamonds minen loopt niet meer vast in de trap:** puin weggooien lukte niet in een smalle trap en dat bleef hij elke tik proberen. Nu gooit hij het schuin omhoog de trap op, en lukt dat niet, dan graaft hij eerst door. Vóór de trap gooit hij boven al het puin weg.
- **Hij loopt mee naar beneden:** elke tree hakken en er meteen op gaan staan, in één lange trap.
- **Verder van je spullen:** ook tijdens het graven blijft hij 110 blocks van alle kisten en labels die hij kent.
- **Vechten met het wapen:** hij wisselt opnieuw als hij bij een aanval nog eten in de hand heeft.

## 0.12.0

Voor Minecraft 26.3 met Fabric API.

- **Schematic zonder nep-materialen:** spawn eggs (de mobs die in de schematic zijn opgeslagen) en vuur staan niet meer op de lijst met materialen.
- **Bows kopen voor dispensers:** mist hij string voor de bows van een dispenser, dan koopt hij de bows bij de villagers, bijvoorbeeld de fletcher, als hij emeralds bij zich heeft.

## 0.11.4

Voor Minecraft 26.3 met Fabric API.

- **Nooit Knockback op het sword:** geeft de enchantment table Knockback of Fire Aspect, dan gaat het sword door de grindstone en enchant hij het opnieuw. Een reservestuk met Knockback of Fire Aspect combineert hij niet.
- Een stuk dat al netherite is of Mending heeft, gaat nooit door de grindstone.

## 0.11.3

Voor Minecraft 26.3 met Fabric API.

- **Alle enchants op je gear:** van elk stuk maakt hij ook een reservestuk van diamond. Dat enchant hij op de enchantment table, en als het iets oplevert combineert hij het met het echte stuk op het anvil. Anders gaat het door de grindstone en probeert hij het opnieuw.
- **Volgorde:** eerst alle andere enchants, dan Mending, en pas daarna netherite.
- **Wat hij erop zet:** armor krijgt Protection 4 en Unbreaking 3, de helmet ook Respiration 3 en Aqua Affinity, de boots ook Feather Falling 4 en Depth Strider 3. Het sword krijgt Sharpness 5, Looting 3, Sweeping Edge 3 en Unbreaking 3, nooit Fire Aspect. Tools krijgen Efficiency 5 en Unbreaking 3, en van de twee pickaxes krijgt er één Fortune 3 en één Silk Touch.
- **Books alleen voor wat dan nog mist:** die koopt hij in één keer. Is het hoogste level niet te koop, dan koopt hij één level lager en voegt hij samen.
- **Niet te duur worden:** hij stopt op tijd met het anvil, zodat Mending er altijd nog op past.

## 0.11.2

Voor Minecraft 26.3 met Fabric API.

- 0.11.1 en 0.10.12 samengevoegd: gear sets en zelf minen, plus gewone items kopen ("@ai koop 10 bow") en zelf halen bij een plek die hij eerder zag.

## 0.11.1

Voor Minecraft 26.3 met Fabric API.

- **Zelf diamonds en lapis minen:** "@ai mine 20 diamonds" of "@ai mine 64 lapis". Hij zoekt natuurlijke grond op minstens 110 blocks van al je kisten en labels, graaft een trap omlaag, haalt de ores (met je Fortune pickaxe) en loopt door de gang weer omhoog. Hij blijft 2 blocks van lava en graaft niet naast water. Voor een gear set doet hij dit vanzelf als er diamonds te weinig zijn.
- **Je eigen gear gaat niet mee naar de nether:** bij een extra set legt hij jouw gear eerst in een kist bij de base en zegt hij welke kist dat is. Hij gaat in de nieuwe diamond set met een losse diamond pickaxe. Terug bij de base trekt hij jouw gear weer aan.
- Voor emeralds haalt hij ook iron blocks uit elkaar als er te weinig ingots zijn.
- **Opgelost:** een titelscherm dat over de wereld heen bleef staan, houdt hem niet meer tegen.

## 0.11.0

Voor Minecraft 26.3 met Fabric API.

- **Hele gear sets met één opdracht:** "@ai maak 2 extra armor sets" of "@ai ik ben dood, maak mijn gear opnieuw". Hij doet alle stappen zelf: ancient debris halen, templates bijmaken, stukken craften, enchanten, books kopen, naar netherite upgraden. Een extra set legt hij in een kist, je eigen set trekt hij aan. Ook het taalmodel kan deze opdracht geven.
- **Je eigen gear blijft van jou:** voor een extra set gebruikt hij nooit de stukken die je draagt of al bij je had.
- **Vooraf zien wat er mist:** hij zegt meteen hoeveel diamonds, gold, templates en ancient debris er nog nodig zijn. Diamonds zoekt hij nog niet zelf.
- **Sneller:** eerst alle stukken enchanten, dan alle books in één keer kopen, dan alles op het anvil. Alle netherite ingots maakt hij in één keer.
- **Emeralds tekort?** Dan verkoopt hij zelf iron ingots bij de villagers.
- **Verder na afsluiten:** een gear-opdracht staat op schijf. "@ai verder" gaat door bij de set waar hij was, ook nadat je het spel opnieuw hebt opgestart.
- **Tijd meten:** per stap staat de tijd in het logboek en aan het eind zegt hij hoe lang het duurde. Na 2 uur per set koopt hij geen books meer en maakt hij af wat er is.
- **Armor zonder Protection** enchant hij hooguit 3 keer opnieuw, zolang er nog geen Mending op zit.
- **Opgelost:** ancient debris bleef in de furnace liggen als er geen brandstof was, hij kwam niet uit de nis in de xp farm naar de enchantment table, hij bleef books proberen te kopen die er niet waren, en in de gang terug liep zijn inventaris vol.

## 0.10.12

Voor Minecraft 26.3 met Fabric API.

- **Zelf halen bij een bekende plek:** vindt hij geen vrijliggend sand, dirt of een erts in de buurt, dan vliegt hij naar de dichtstbijzijnde chunk die hij eerder zag met dat als bodem of erts. Die chunk ligt niet bij je basis. Dat werkt alleen als zelf graven aanstaat ("@ai zelf graven aan"); met alleen de MiniHUD-box blijft hij in de box.
- **Gewone items kopen:** "@ai koop 10 bow" koopt bij elke villager met een beroep, bijvoorbeeld de fletcher. In de log staat de prijs.

## 0.10.11

Voor Minecraft 26.3 met Fabric API.

- **Nieuwe opdracht "@ai verkoop 30 iron_ingot":** hij verkoopt het item bij de villagers die het kopen, behalve librarians, tot hij 30 emeralds heeft verdiend of alle villagers heeft bekeken. Ruilen waarbij hij meer dan 10 per emerald moet geven, slaat hij over.
- **Nieuwe opdracht "@ai koop 2 sweeping_edge 2":** hij koopt enchanted books met minstens dat level bij de librarians.
- **Slimmer samenvoegen:** twee books voegt hij ook samen als het stuk die enchant nog niet heeft, bijvoorbeeld twee keer Sweeping Edge 2 tot Sweeping Edge 3. Elke beurt aan het anvil maakt de volgende duurder, dus zo is één beurt genoeg.
- **Genoeg levels voor het anvil:** hij rekent de straf voor eerdere anvil-beurten mee voordat hij begint.

## 0.10.10

Voor Minecraft 26.3 met Fabric API.

- **Books samenvoegen voor het laatste level:** twee books met hetzelfde level Sharpness, Efficiency, Feather Falling of Sweeping Edge voegt hij samen, als het stuk daarmee een level hoger komt. Voorbeeld: twee keer Sharpness 3 wordt Sharpness 4, en met een Sharpness 4 sword geeft dat Sharpness 5. Andere enchants op die books mogen, als ze niet op het stuk passen of ermee botsen.
- Na het levels halen probeert hij weggooien weer opnieuw.

## 0.10.9

Voor Minecraft 26.3 met Fabric API.

- **Eerst landen, dan op de plek gaan staan:** is hij op de goede hoogte maar vliegt hij nog, dan zakt hij met sneak tot op de grond en zet hij vliegen uit. Pas daarna stuurt hij. Zwevend raakte zijn hoofd in de xp farm net het plafond, en daar bleef hij steeds steken.
- Het fijne pad rekent nu met de hoogte van de vloer van de plek.

## 0.10.8

Voor Minecraft 26.3 met Fabric API.

- **Om een hekpaal heen naar de plek:** komt hij bij het precies gaan staan niet dichterbij, dan zoekt hij in stapjes van 0,1 block een weg met zijn echte breedte en loopt die met sneak. Eerder bleef zijn lichaam in de xp farm achter een hekpaal hangen.

## 0.10.7

Voor Minecraft 26.3 met Fabric API.

- **Eerst ruimte, dan ophalen:** met een volle inventory gooit hij eerst puin en guardian-drops weg voordat hij lapis of books haalt. Pakt hij niets, dan telt dat als mislukt. Eerder bleef hij eindeloos "lapis halen".
- **Niet gooien als het terugkaatst:** hij gooit alleen weg in een richting met ruimte. Staat hij ingesloten, dan gooit hij niets.

## 0.10.6

Voor Minecraft 26.3 met Fabric API.

- **Kort vliegen als er geen looppad is:** ligt het doel binnen 12 blocks en is er geen looppad, dan vliegt hij naar een vrije plek ernaast. Eerder vond hij vanaf de plek in de xp farm geen pad naar de enchanting table en het anvil.
- Kwam hij niet bij het anvil, dan probeert hij die combinatie later opnieuw, hooguit 4 keer.

## 0.10.5

Voor Minecraft 26.3 met Fabric API.

- **Na het slapen te voet naar buiten:** hij loopt eerst terug naar waar hij stond voordat hij ging slapen, en gaat pas daarna verder. Eerder zette hij in een huisje vliegen aan en bleef hij tegen het plafond duwen.

## 0.10.4

Voor Minecraft 26.3 met Fabric API.

- **Veiliger omlaag naar een plek:** staat hij te hoog, dan kiest hij alleen een opening met een bodem op de hoogte van de plek. Hij zakt er vliegend met sneak doorheen en loopt nooit van een rand. Eerder viel hij in de xp farm door een opening zonder bodem tot in zee.
- **Op de plek staan telt pas als ook de hoogte klopt.** Staat hij lager, dan meldt hij dat.
- **Levels halen en repareren stoppen meteen** als hij niet op de plek in de xp farm staat (verder dan 1,5 block) of in het water ligt.
- **Vangen bij een val:** valt hij snel met meer dan 6 blocks lucht onder zich, dan zet hij meteen vliegen aan.
- **Onder water tijdens een taak** die niets met water te maken heeft, zwemt hij meteen omhoog, niet pas als de lucht bijna op is.
- Met 0.10.3 (geleende shulker altijd terug).

## 0.10.3

Voor Minecraft 26.3 met Fabric API.

- **Geleende shulker gaat altijd terug:** ook als zijn inventory vol raakt terwijl hij iets uit een shulker haalt. Lukt terugleggen niet, dan zet hij de shulker bij de kist neer en zegt hij waar. Eerder vloog hij met jouw shulker (scaffolding, ladders) naar de xp farm.

## 0.10.2

Voor Minecraft 26.3 met Fabric API.

- **Te hoog op de plek:** staat hij boven de plek (bijvoorbeeld op een dichte trapdoor), dan loopt hij naar een opening ernaast en zakt hij erdoor. Daarna gaat hij op de plek staan.
- **Meer books zijn bruikbaar:** een enchant die niet op het stuk past of botst met wat erop zit, zet het anvil niet op. Zo'n book weigert hij dus niet meer. Hij weigert alleen een book met iets ongewensts dat er wel op zou komen, zoals Fire Aspect of Knockback. Sharpness op de axe is goed.
- **Grootste winst eerst:** hij zet eerst het book op de gear dat de meeste levels oplevert.
- **Lapis mee:** als hij nieuwe plain books haalt, neemt hij ook lapis mee tot 64.
- Mislukte "levels halen"-pogingen tellen niet meer mee na een gelukte.

## 0.10.1

Voor Minecraft 26.3 met Fabric API.

- **Books die nergens op passen** legt hij bij de base weg, waar hij toch de volgende plain books haalt, en niet meer in de volle chest bij de xp farm. Lukt wegleggen niet, dan telt dat als mislukt en blijft hij niet herhalen.
- **Inventory vol bij de xp farm:** hij gooit puin en guardian-drops (prismarine, vis) pas weg vlak voor het enchanten, en dan net genoeg voor de books van die ronde.
- **Anvil alleen als het iets oplevert:** hij trekt geen armor uit als er geen nuttig book is. Na een ronde enchanten zet hij nuttige books meteen op de gear, met de levels die over zijn.

## 0.10.0

Voor Minecraft 26.3 met Fabric API.

- **Zakken bij het doel:** vliegt hij vlak bij de plek waar hij heen loopt nog in de lucht, dan zakt hij met sneak tot hij staat. Eerder hing hij twee keer 10 s een block boven de plek in de xp farm.
- **Precies op een plek gaan staan:** komt hij schuin niet dichterbij (een hek-hoek), dan stuurt hij één as tegelijk.
- **Meer levels per keer:** bij het enchanten van books haalt hij tot level 48 in plaats van 36, dus meer books per keer naar de xp farm.

## 0.9.99

Voor Minecraft 26.3 met Fabric API.

- **Geen "Los komen" meer als hij stilstaat:** hij denkt alleen dat hij vastzit als hij ook echt probeert te bewegen. Eerder draaide hij zich op de krappe plek in de xp farm om, terwijl hij alleen een toets indrukte.
- **Na "Los komen" kijkt hij weer zoals ervoor.**

## 0.9.98

Voor Minecraft 26.3 met Fabric API.

- **Lopen terwijl hij nog vliegt:** lukt landen niet, dan zakt hij met sneak tot hij op de grond staat, en loopt hij daarna verder. Lukt ook dat na 6 s niet, dan meldt hij het. Eerder zweefde hij in de xp farm 10 s stil, een block boven de plek, zonder een toets in te drukken.

## 0.9.97

Voor Minecraft 26.3 met Fabric API.

- **Books in porties:** hij enchant hooguit 20 books per keer, of minder als zijn inventory bijna vol zit. Die zet hij eerst op de gear. Books die nergens op passen en die hij niet bewaart om samen te voegen, legt hij in een chest vlakbij; hij gooit ze nooit weg. Daarna enchant hij verder.
- **Nieuwe opdracht "@ai books op de gear":** hij zet de books die hij bij zich heeft meteen met het anvil op de gear, zonder eerst te enchanten.

## 0.9.96

Voor Minecraft 26.3 met Fabric API. Je gear is netherite. Dit is voor de laatste enchants.

- **Nieuwe opdracht "@ai books enchanten":** hij enchant gewone books op de enchantment table, alleen met de optie van 30 levels. Levels haalt hij in de xp farm, met armor aan. Daarna zet hij met het anvil op je netherite gear wat nuttig is:
  - Sharpness en Sweeping Edge op het sword.
  - Efficiency op de tools, ook 4 + 4 = 5.
  - Aqua Affinity op de helmet.
  - Feather Falling op de boots.
  - Unbreaking en Protection waar dat past.
  - Twee gelijke Sharpness-books voegt hij samen.
  - Nooit Fire Aspect of Knockback, en nooit een book met iets ongewensts erop.
- **Anvil:** hij weigert als het resultaat een enchant kwijtraakt of niets toevoegt, en bij 39 levels of meer.
- **Ruimte maken** gooit de stapel direct uit het vak weg (zoals Ctrl+Q), ook als het receptenboek openstaat.

## 0.9.95

Voor Minecraft 26.3 met Fabric API.

- **Debris zonder route:** die streept hij alleen voorgoed af als hij echt veel heeft gezocht. Eerder kon hij naast gravel nergens heen, en streepte hij in één keer alle 31 debris af.
- **Gang terug naar het portaal** mag langer zijn: hij zoekt verder en accepteert een langere gang.
- **Netherrack weggooien:** hij gooit de stapels direct uit het vak weg (zoals Ctrl+Q), en de cursor komt er niet meer aan te pas. Eerder stond het receptenboek open en bleef de stapel aan de cursor hangen. Hij kijkt eerst achterom de gang in, zodat hij de stapels niet meteen weer opraapt, en maakt nu 10 vakken vrij.

## 0.9.94

Voor Minecraft 26.3 met Fabric API. Belangrijke veiligheidsfix.

- **Stikken:** zit zijn hoofd of zitten zijn voeten in een block (bijvoorbeeld gravel dat naar beneden viel), dan hakt hij zich meteen vrij, met de shovel als dat het beste gereedschap is. Dit gaat voor alles, ook als hij geen opdracht heeft. Eerder viel gravel in een debris-gang op zijn hoofd en zakte hij van 19 naar 6 levens zonder te reageren.
- **Gangen** gaan nooit onder gravel of zand door. Ook een stuk bestaande gang met gravel erboven slaat hij over.

## 0.9.93

Voor Minecraft 26.3 met Fabric API.

- **Nieuwe opdracht:** "@ai door een gang naar x y z" (ook "ga door de gang naar ..."). Hij graaft een te lopen trap naar dat punt, nooit binnen 2 blocks van lava, en vliegt niet.
- **Geen gang gevonden of vast in de gang:** hij blijft staan en meldt het. Eerder vloog hij dan alsnog weg, en zo kwam hij eerder in het lavameer.

## 0.9.92

Voor Minecraft 26.3 met Fabric API.

- **Netherrack weggooien:** heeft hij bij het debris graven minder dan 4 vakken vrij, dan gooit hij stapels netherrack, blackstone en basalt weg. Eén stapel houdt hij, en hij gaat er niet voor naar huis.
- **Terug door een gang:** zit hij diep in de nether, dan graaft hij eerst een te lopen trap terug naar het portaal. Die trap komt nooit binnen 2 blocks van lava. Pas daarna vliegt hij het laatste stuk. Vindt hij geen veilige gang, dan vliegt hij zoals eerst.

## 0.9.91

Voor Minecraft 26.3 met Fabric API. Debris komt binnen: de eerste 6 zijn er.

- **Gang hakken:** hij raapt geen netherrack meer op. Eerder wachtte hij na elke stap tot 25 s op blocks die hij niet kon pakken.
- **Debris oprapen:** hij raapt alleen ancient debris op, en wacht daar hooguit 6 s op.
- **Debris zonder veilige route** rekent hij niet steeds opnieuw uit, ook niet bij een nieuwe opdracht.

## 0.9.90

Voor Minecraft 26.3 met Fabric API.

- **Gang naar debris:** eerst de hele gang stap voor stap, dan pas de debris. Eerder begon de debris al in dezelfde tick door steen heen te lopen, en bleef hij staan.
- Wat hij aan het doen is (in het logboek en voor de controle of hij vastzit) komt nu van de stap waar hij echt mee bezig is.

## 0.9.89

Voor Minecraft 26.3 met Fabric API.

- **Gang naar debris stap voor stap:** eerst hakt hij de blocks van één stap, dan gaat hij precies op die stap staan, en dan de volgende. Eerder sprong hij door naar diepere blocks die hij nog niet kon zien.
- Lukt een stap niet, dan rekent hij opnieuw vanaf waar hij staat, tot 3 keer per debris, en pas dan kiest hij een andere. Staat hij in brand, dan stopt hij met de gang.

## 0.9.88

Voor Minecraft 26.3 met Fabric API.

- **Route naar debris:** hij rekent vanaf zijn voeten een gang uit naar de dichtstbijzijnde veilige debris. Het is een trap die je kunt lopen: met vaste grond, ruimte voor je hoofd, en elk block minstens 2 blocks van lava. Bestaande gang telt als goedkoop. Hij rekent hooguit 5000 stappen per tick, zodat het spel niet vastloopt. Lukt het niet, dan probeert hij de volgende debris.
- **Zelf een gang graven** (als er geen route is): kan hij geen trede omlaag, dan gaat hij rechtdoor. Twee stappen zijn genoeg.

## 0.9.87

Voor Minecraft 26.3 met Fabric API. Veiliger graven naar debris.

- **Gang naar debris:** de gang begint alleen vlak bij hem: hooguit 6 stappen, door lucht die nergens binnen 3 blocks van lava of vuur ligt. Anders graaft hij vanaf zijn voeten zelf een gang. Eerder liep hij naar een begin 20 blocks verderop aan de lavakant.
- **Lopen in de nether:** hij loopt niet naast lava of vuur, ook niet een block ernaast.
- **Weg van het vuur:** hij kiest een plek op vaste grond, zonder lava binnen 3 blocks, zo ver mogelijk van het vuur. Is die er niet, dan blijft hij staan.
- **Debris zoeken** is begrensd, zodat het spel niet meer 17 s vastloopt.

## 0.9.86

Voor Minecraft 26.3 met Fabric API. De gang naar debris kan hij nu ook echt lopen.

- **Gang graven:** per stap hakt hij van boven naar beneden; eerder wilde hij het onderste blok eerst, en dat kon hij niet zien. De gang naar debris is een trap, met elke stap één block opzij en hooguit één omhoog of omlaag, en ruimte voor je hoofd. Een rechte schacht graaft hij niet meer.
- **Mikken:** ligt het mikpunt vlak naast zijn ogen (trap omlaag), dan draait hij naar het midden van het block. Eerder keek hij de verkeerde kant op en hakte hij niet.
- **In de gang** vliegt hij niet, hij loopt alleen.
- Hij begint geen gang in iets dat jij gebouwd hebt, zoals de polished blackstone bij de portal.

## 0.9.85

Voor Minecraft 26.3 met Fabric API.

- **Debris:** een gang begint alleen bij lucht waar hij echt kan komen. Eerder koos hij een dichte holte op y 17 onder 33 blocks steen, en hing hij daar.
- **Zelf een gang graven:** dat doet hij in de richting van de dichtstbijzijnde debris, vanaf de grond onder hem (ook als hij vliegt).
- **Vast bij graven:** hij slaat die plek over en kiest een andere, in plaats van steeds hetzelfde te proberen.

## 0.9.84

Voor Minecraft 26.3 met Fabric API. Ancient debris zoeken zoals je dat zelf doet.

- **Debris vinden:** hij zoekt ancient debris op y 8-24 binnen 64 blocks. Ligt het in de muur, dan graaft hij er een gang van 2 hoog heen, tot 32 blocks lang. Elk block van de gang ligt minstens 2 blocks van lava, en debris zelf minstens 3. In het logboek staat hoeveel debris hij zag en hoeveel daarvan veilig was.
- **Zelf een gang graven:** ziet hij geen debris, dan graaft hij een trap omlaag naar y 15, en daar 24 blocks rechtdoor. Daarna kijkt hij opnieuw, tot 40 gangen lang. Hij gaat nooit boven een gat of lava uitkomen, en graaft niet door gravel of magma.
- **Netherite:** eerst graaft hij alle debris die nodig is. Templates, gold en scrap laat hij in een chest vlakbij achter voor hij de nether in gaat.
- **In de nether** vraagt hij het taalmodel niet meer om een nieuw plan als iets mislukt. Eerder stuurde dat hem naar een fortress en naar het lavameer.

## 0.9.83

Voor Minecraft 26.3 met Fabric API.

- **Kistgeheugen:** volle chests worden niet meer als leeg onthouden. Hij onthoudt de inhoud alleen als het open menu echt bij die chest hoort; eerder telde het menu van een anvil of een villager mee. Na een volle stand gelooft hij "leeg" pas als de chest na 2 s nog steeds leeg is.
- **xp farm gebruiken** (bijvoorbeeld "haal 42 levels"): hij slaat nu, met het sword, net als bij levels halen. Eerder stond hij stil met de pickaxe.
- **Slapen:** komt hij 10 s niet dichter bij het bed, dan gaat hij gewoon door.
- **Books:** kent hij geen chest met books, dan maakt hij ze zelf van paper en leather. Heeft hij geen book bij zich, dan zegt hij dat, en niet "ik kan het niet betalen".

## 0.9.82

Voor Minecraft 26.3 met Fabric API.

- **Librarians onthouden:** hij weet per librarian wat die verkoopt, zodra hij er één keer heeft gekeken. Daarna gaat hij meteen naar de goede, in plaats van 85 s te zoeken.
- **Route mislukt is niet "niet te koop":** staat hij niet bij de hal (bijvoorbeeld vast op de trap), dan gaat hij opnieuw naar de hal, tot 3 keer.
- **Ingangen:** vast op een stuk (gezien op de trap van de hal)? Dan gaat hij terug naar het vorige punt en probeert hij het preciezer opnieuw, tot 3 keer.
- **Weinig emeralds:** eerst Sharpness, Fortune en Efficiency, dan Unbreaking, Silk Touch als laatste.

## 0.9.81

Voor Minecraft 26.3 met Fabric API. Extra enchants zuiniger en sneller.

- **Ruilen:** hij koopt één book per klik en legt het in een vrij vak. Eerder kocht hij met een shift-klik zoveel als zijn emeralds toelieten (1 gevraagd, 3 gekocht).
- **Extra enchants in één keer:** eerst koopt hij alle ontbrekende books, daarna zet hij ze allemaal op het anvil. Staat er een anvil vlakbij, zoals in de villager hall, dan gebruikt hij dat. Ook Efficiency 4 op de tweede pickaxe.
- **Geen vulsel** meer als alles al Mending heeft (eerder gooide hij 320 cobblestone op de vloer van de hal).
- **Eten:** hij kijkt weg van een chest, deur of ander blok dat opengaat, want rechtsklikken opent dat in plaats van te eten. Hij eet het voedzaamste eten eerst (cooked porkchop voor potatoes).
- **Anvil:** lukt openen niet, dan vliegt hij naar de plek waar het de vorige keer lukte, en anders loopt hij tot vlak bij het anvil.
- **Rommel wegleggen:** alleen in echte chests en barrels, nooit in een hopper.

## 0.9.80

Voor Minecraft 26.3 met Fabric API. Gear maakt nu alles "fully enchanted" voordat hij aan netherite begint.

- **Extra enchants:** als alle stukken Mending hebben, koopt hij de ontbrekende books bij de librarians en zet hij ze erop met het anvil.
  - Unbreaking 3 op alles.
  - Sharpness 5 op het sword.
  - Efficiency 4 op de shovel.
  - Fortune 3 op de ene pickaxe en Silk Touch op de andere.
  - Lukt een enchant 2 keer niet (bijvoorbeeld als niemand het book verkoopt, of het te duur is op het anvil), dan slaat hij die over en meldt hij het.
- **Ruilen:** hij kan nu een minimaal level eisen (bijvoorbeeld Efficiency 4, niet Efficiency 1).

## 0.9.79

Voor Minecraft 26.3 met Fabric API. Het anvil werkt: Mending staat nu op 8 van de 9 stukken.

- **Anvil:** als hij het anvil niet kan zien of bereiken, loopt hij eerst tot vlak bij het anvil en probeert hij het nog eens.
- **Voorbereiden:** Mending-books die hij al bij zich heeft tellen mee. Hij haalt dan geen emeralds en books meer om nieuwe te kopen.

## 0.9.78

Voor Minecraft 26.3 met Fabric API. Mending kopen werkt nu (6 books in één keer).

- **Ruilen:** hij klikt pas als de goede villager twee tikken achter elkaar in het richtkruis staat. Hij onthoudt de villager die hij echt opende. Eerder opende hij de buurman en sloeg hij daardoor de Mending-librarian over.
- **Ingangen:** eerst gaat hij via de ene ingang naar buiten (uit de villager hall), en pas daarna via de andere naar binnen (de xp farm). Naar buiten begint hij bij het dichtstbijzijnde punt.
- **Vulsel:** dirt of cobblestone pakt hij alleen uit een chest binnen 64 blocks; hij vliegt er niet meer voor naar huis. Rommel legt hij alleen in de chest bij de xp farm, niet in een chest in je villager hall.

## 0.9.77

Voor Minecraft 26.3 met Fabric API.

- **Binnen in de farm verder:** staat hij al binnen, bijvoorbeeld bij de enchantment table, dan vliegt hij vanaf het dichtstbijzijnde ingangpunt verder naar de plek waar hij slaat. Eerder bleef hij 30 s heen en weer schuiven. Voor de levels gaat hij eerst via de ingang naar die plek en gaat daarna pas precies staan.

## 0.9.76

Voor Minecraft 26.3 met Fabric API.

- **Ruimte maken:** is de inventaris vol, dan legt hij eerst rommel in een chest die hij kent binnen 10 blocks, zoals de chest naast de enchantment table. Alleen als dat niet lukt, gooit hij iets weg, en dan eerst de grootste stapel vulsel. Weggegooide prismarine pakte hij namelijk meteen weer op.

## 0.9.75

Voor Minecraft 26.3 met Fabric API.

- **Ingangen voor elke plek:** plekken met "ingang" in de naam ("hal ingang 1", "hal ingang 2", ... of "farm ingang", "farm ingang 2", ...) vormen samen een route. Gaat hij naar een plek binnen 40 blocks van het laatste punt, dan vliegt hij die punten precies af. Gaat hij weer weg, dan vliegt hij ze in omgekeerde volgorde. Zo komt hij in en uit de villager hall en de xp farm zoals jij.
- **Ruilen:** hij wacht na het openen minstens 1,5 s tot de ruilen binnen zijn. Eerder wees hij de Mending-librarian na 0,5 s af. Wat de villager aanbiedt, komt in het logboek. Lukt het aanklikken 4 s niet, dan loopt hij dichter naar de villager toe; na 3 keer probeert hij de volgende.

## 0.9.74

Voor Minecraft 26.3 met Fabric API.

- **Volle inventaris:** voordat iets naar de enchantment table, het anvil of de grindstone gaat, zorgt hij voor minstens één vrij vak. Is de inventaris vol, dan gooit hij een stapel weg die er niet toe doet: dirt, cobblestone, cod of prismarine van de guardians. In de vorige test mislukte het uittrekken van de helmet drie keer omdat de guardian drops alle vakken hadden gevuld.

## 0.9.73

Voor Minecraft 26.3 met Fabric API.

- **Xp farm:** de punten van de ingang vliegt hij precies, tot op 0,15 block, want de schacht is één block breed. Kent hij geen houding voor de farm, dan gaat hij precies op de plek van de farm staan.
- **Slaan:** elke mob in het richtkruis telt. Lukt richten 2 seconden niet, bijvoorbeeld door glas of een randje, dan kijkt hij een tijdje in jouw richting uit de farm en slaat hij door de kier.

## 0.9.72

Voor Minecraft 26.3 met Fabric API.

- **Naar binnen in de xp farm:** heb je bij de farm plekken onthouden met "ingang" in de naam ("farm ingang", "farm ingang 2", ...), dan vliegt hij daar precies langs, op volgorde van naam. Zo komt hij binnen zoals jij, en niet recht van boven waar het glazen dak hem tegenhield.

## 0.9.71

Voor Minecraft 26.3 met Fabric API.

- **Gear:** hij trekt een stuk pas uit vlak voordat het naar de enchantment table, het anvil of de grindstone gaat. Eerst haalt hij de levels. In 0.9.70 trok hij de helmet om de halve seconde uit en weer aan, en ging hij nooit naar de farm.

## 0.9.70

Voor Minecraft 26.3 met Fabric API.

- **Veilig in de xp farm:** voordat hij levels gaat halen, trekt hij zijn armor aan. Hij slaat met het zwaard, niet met de axe. Bij 4 hartjes of minder gaat hij weg en wacht hij tot hij weer bijgekomen is. In de vorige test ging hij zonder armor van 20 naar 5 levens.
- **Ingang van de farm:** ken hij een plek met "ingang" in de naam vlak bij de farm, dan vliegt hij eerst daarboven en daalt hij daar in. Eerder kwam hij onder de vloer of achter het trapdoor uit.
- **Enchanten met armor aan:** een stuk dat hij draagt, trekt hij eerst uit voordat het naar de enchantment table, het anvil of de grindstone gaat.
- **Meer soorten eten** om mee te nemen, zoals apples, carrots en potatoes. Bij het vullen met dirt houdt hij 3 vakken vrij.
- **Craften:** hij kijkt nu tot 2000 blocks ver in chests die hij kent, dus ook bij je tree farm. Voor sticks kiest hij hout boven bamboo.

## 0.9.69

Voor Minecraft 26.3 met Fabric API.

- **Xp farm:** "loskomen" gaat niet meer af terwijl hij expres stilstaat. Dat geldt voor de xp farm, het enchanten, het anvil, het ruilen, de smithing table en de grindstone. Eerder tilde het hem elke 10 s 4 blocks omhoog, weg van de guardians.
- **Zwaard:** ligt het zwaard niet in de hotbar, dan zet hij het daar eerst neer voordat hij levels gaat halen.

## 0.9.68

Voor Minecraft 26.3 met Fabric API.

- **Gear voorbereiden:** "@ai gear" pakt eerst alles in één keer: de stukken, lapis, emeralds, books en eten. Wat er niet is, craft hij, met diamonds uit je chests. Daarna vult hij de lege vakken met dirt, zodat hij in de xp farm geen guardian drops oppakt (timon).
- **"@ai netherite":** zet de gear stuk voor stuk om naar netherite op de smithing table, de belangrijkste stukken eerst. Hij pakt templates en gold uit de chests en maakt de ingots. Mist hij scrap, dan haalt hij ancient debris in de nether; daarvoor moet "zelf graven" aan staan. Gedragen armor trekt hij eerst uit en daarna weer aan.
- **Ancient debris:** hij zoekt tussen y 8 en 24, tot 64 blocks om zich heen. Hij hakt een gangetje van hoogstens 8 blocks, nooit binnen 2 blocks van lava.
- **Craften:** hij haalt een block alleen uit elkaar als hij dat block echt heeft. Een netherite ingot craft hij dus niet meer uit een netherite block dat hij niet heeft.
- **Omgeving in het logboek:** om de 10 s een regel met levens, eten, level, hoogte, wat er onder hem ligt (ook lava), de dichtstbijzijnde lava of fire en vijanden. Bij gevaar komt die regel elke seconde.

## 0.9.67

Voor Minecraft 26.3 met Fabric API. Op timons verzoek: nieuwe gear na de dood in de lava.

- **"@ai gear":** maakt een complete diamond set: helmet, chestplate, leggings, boots, sword, 2 pickaxes, axe en shovel. Per stuk pakt hij het uit een chest of craft hij het. Daarna enchant hij het op de enchantment table bij de xp farm, waar hij eerst levels haalt. Mending koopt hij bij een librarian, met emeralds en een book, en zet hij erop met het anvil. Fire Aspect en curses haalt hij eraf met de grindstone. Tot slot trekt hij alles aan.
- **Nieuw te bedienen:** enchantment table, anvil, grindstone en ruilen met villagers.
- **Vliegen boven lava:** hij blijft minstens 12 blocks boven lava. Meteor Flight zet je soms ineens omlaag (timon). Valt hij er toch in, dan vliegt hij opzij naar de kant en niet omhoog, want brandend zak je in de nether elke tik.

## 0.9.66

Voor Minecraft 26.3 met Fabric API. Na ronde 45, waarin hij door een lavafall vloog en in het lavameer van de nether doodging.

- **Vooruitkijken tijdens het vliegen:** bij elke vlucht kijkt hij op de echte wereld een paar blocks vooruit, verder naarmate hij harder gaat. Ligt er lava of fire op zijn weg of een block ernaast, ook een lavafall, dan remt hij. Hij zet die plek op de kaart en plant een andere route.
- **Afstand van lava op de kaart:** de vliegroute houdt minstens een block afstand van lava en fire. Een stuk dat nog niet op de kaart staat, telt niet meer als vrij om blind rechtdoor te vliegen. Daar plant hij nu eerst.
- **Uit de lava vliegen:** het vliegen uit de lava (0.9.65) remt niet voor de lava om hem heen.

## 0.9.65

Voor Minecraft 26.3 met Fabric API.

- **Uit een lavameer vliegen:** ligt hij in lava zonder droge plek binnen 6 blocks, bijvoorbeeld midden in het lavameer van de nether, dan zet hij vliegen aan. Hij vliegt dan naar de laatste plek waar hij veilig op de grond stond, of anders 8 blocks recht omhoog. Eerder hield hij alleen de springtoets ingedrukt en bleef hij in de lava drijven.

## 0.9.64

Voor Minecraft 26.3 met Fabric API.

- **Ore in een muur:** zit quartz (of een andere ore) in een muur, dan hakt hij er een kort gangetje naartoe van hoogstens drie blocks. Eerder pakte hij alleen ore die aan de lucht grensde. Hij graaft niet van bovenaf naar beneden, niet door gravel of sand, en niet naast lava of water. Een ore met een kortere weg erheen gaat voor.

## 0.9.63

Voor Minecraft 26.3 met Fabric API. Op timons verzoek: een kaart op de achtergrond.

- **Kaart:** terwijl hij speelt, onthoudt de mod van alles wat geladen is welke blocks dicht zijn en waar lava, fire of magma ligt. Dat gebeurt per stuk van 16 bij 16 bij 16 blocks. De kaart wordt per server en per dimensie naast het geheugen bewaard, dus na een herstart weet hij het nog. Van het gebied rond je nether-portaal maakt hij de hele hoogte van de nether in kaart.
- **Vliegroute plannen:** moet hij vliegen en zit er volgens de kaart iets in de weg, dan plant hij eerst een route eromheen. Dat werkt ook voor stukken die nu niet geladen zijn. Daarna vliegt hij die route stuk voor stuk. Lukt een stuk niet, dan plant hij opnieuw, tot drie keer. Is de lijn vrij, dan vliegt hij gewoon rechtdoor.

## 0.9.62

Voor Minecraft 26.3 met Fabric API. Een algemene aanpak van vastlopen en traagheid, voor elke schematic.

- **Vastzitten sneller zien:** hangt hij 10 seconden binnen 2 blocks van dezelfde plek zonder dat er iets bij komt, dan zit hij vast. Dat geldt ook als hij heen en weer schuift, tegen een plafond duwt of tegen een wandje springt. Eerst stopte hij pas na 25 seconden echt stilstaan.
  - Hij komt dan zelf los: zit er iets boven hem, dan gaat hij opzij naar een plek met ruimte erboven, en anders omhoog. Daarna probeert hij het opnieuw.
  - Hangt hij binnen 90 seconden weer op dezelfde plek, dan slaat hij die stap over.
- **Eerst wat al kan:** bij een schematic doet hij eerst alles wat hij met de voorraad in de buurt kan craften. Pas daarna gaat hij op reis (nether, verre chests, zelf graven of hakken). Wat kort geleden mislukte, komt als laatste.

## 0.9.61

Voor Minecraft 26.3 met Fabric API. Op timons verzoek.

- **Eten:** hij eet al bij 7 drumsticks of minder, en blijft eten tot hij weer vol genoeg is. Heeft hij schade, dan eet hij ook bij een bijna volle balk, zodat hij sneller herstelt. Heeft hij geen eten bij zich, dan haalt hij het uit de dichtstbijzijnde chest die hij kent.
- Rotten flesh, spider eye, rauwe kip, pufferfish en ander eten waar je ziek van wordt, eet hij niet.

## 0.9.60

Voor Minecraft 26.3 met Fabric API. Na ronde 43 op Stonehaven: 968 dirt erbij en geen enkele keer in brand.

- **Plafonds bij het minen:** lukt een blok niet, dan slaat hij ook de blokken direct ernaast over. Na drie mislukte blokken achter elkaar kiest hij een andere plek. Tot nu toe duwde hij bij elk blok van een quartz-ader 12 seconden tegen een plafond.
- **Slapen:** hij kiest liefst een bed in de open lucht. Na het slapen in het hutje kwam hij er niet uit.

## 0.9.59

Voor Minecraft 26.3 met Fabric API. Na ronde 42 op Stonehaven (19 van de 34 comparators).

- **Fire dat niet uitgaat:** brandt er na het uitslaan nog fire vlak bij de ore, dan slaat hij die plek over. Plekken waar hij in brand vloog, onthoudt hij nu ook voor een volgende graaftaak. In ronde 42 liep hij 5 keer in hetzelfde fire.
- **Lege shulker boxes in de doelkist** telt hij nu mee, zodat hij er bij een nieuwe start niet steeds meer maakt.

## 0.9.58

Voor Minecraft 26.3 met Fabric API.

- **Flint and steel mee:** gaat hij door een portaal naar je chests in de nether en heeft hij geen flint and steel bij zich, dan pakt hij er eerst een uit een chest. Ligt er geen, dan craft hij er een van iron ingot en flint. Lukt dat niet, dan gaat hij toch.
- Om een portaal aan te steken, haalt hij de flint and steel ook uit zijn inventaris naar de hotbar.

## 0.9.57

Voor Minecraft 26.3 met Fabric API. Op timons verzoek.

- **Fire uitslaan:** ligt er fire bij de ore die hij wil minen, bijvoorbeeld quartz in de nether, dan slaat hij dat eerst uit en mijnt hij daarna. Eerst liep hij er steeds omheen. Bij lava en magma blijft hij nog steeds weg.
- **Portaal aansteken:** staat een portaal dat hij kent uit, bijvoorbeeld door een creeper, dan steekt hij het weer aan met flint and steel. Hij klikt daarbij alleen op de obsidian onderin het frame. Mist er obsidian, of heeft hij geen flint and steel in zijn hotbar, dan zegt hij dat en gaat hij verder met iets anders.
- **Portaal zoeken:** hij zoekt het echte portaalblok bij de plek die hij onthouden heeft, want die plek kan een blok ernaast liggen.

## 0.9.56

Voor Minecraft 26.3 met Fabric API. Na ronde 41 op Stonehaven.

- **Portaal dat niet werkt:** brengt een portaal hem niet naar de nether, dan kiest hij het die sessie niet meer. Chests die alleen via dat portaal te bereiken zijn, tellen dan niet meer als voorraad. Hij haalt het dan ergens anders, bijvoorbeeld dirt uit je box in plaats van van je nether roof. Het portaal in je box stond uit.
- **Dirt:** voor grass blocks gebruikt hij een shovel en geen silk touch, dus hij krijgt dirt en het gaat sneller.
- **Nether:** lange stukken vliegt hij op y 88. Op y 118 kwam hij niet door het plafond boven je portaal heen, en op y 95 bleef hij onder de kruin van een fungus-boom hangen.

## 0.9.55

Voor Minecraft 26.3 met Fabric API. Na ronde 40 op Stonehaven: 33 van de 51 soorten klaar.

- **Portaal:** staat hij 6 seconden in een portaal zonder dat er iets gebeurt, dan stapt hij er even uit en daarna weer in. In ronde 40 stond hij ruim 3 minuten stil in het portaal.
- **Nether:** voor lange stukken vliegt hij op y 118 in plaats van y 95. Zo komt hij boven de grote fungus-bomen uit, waar hij steeds onder vast bleef zitten.

## 0.9.54

Voor Minecraft 26.3 met Fabric API. Na ronde 39 op Stonehaven (4 soorten erbij: 30 van de 51).

- **Terug uit de nether:** hij kiest een portaal aan zijn eigen kant van het bedrock. In ronde 39 koos hij onder het dak je dakportaal, waarna hij viel en twee keer lava raakte. De nieuwe lava-ontsnapping haalde hem eruit.

## 0.9.53

Voor Minecraft 26.3 met Fabric API. Op timons verzoek.

- **Slapen:** is het nacht (of onweer) en staat er een vrij bed bij je chests in de buurt, dan gaat hij eerst slapen en werkt hij daarna verder. Dat scheelt veel mobs. Lukt slapen niet, bijvoorbeeld door mobs in de buurt of andere spelers die wakker blijven, dan gaat hij gewoon door. Hij probeert het hooguit eens per 3 minuten.
- **Bomen:** eerst hakt hij de leaves rond de stammen weg, daarna de stammen. Leaves die iemand zelf heeft neergezet, laat hij staan.

## 0.9.52

Voor Minecraft 26.3 met Fabric API. Naar aanleiding van timons video over de xp farm.

- **Armor repareren:** is je armor (met Mending) bijna kapot, dan gaat hij naar je xp farm. Daar slaat hij de mobs met zijn sword tot de armor weer heel is, en daarna gaat hij terug aan het werk. Tot nu toe deed hij dat alleen voor tools.

## 0.9.51

Voor Minecraft 26.3 met Fabric API. Na ronde 38: hij kwam in de lava bij je iron farm terecht.

- **Uit de lava:** staat hij in lava, dan zoekt hij de dichtstbijzijnde droge plek en springt en loopt erheen. Dat doet hij ook zonder opdracht. Pas na 20 seconden volgt de noodstop. Eerst stopte hij meteen en bleef hij in de lava staan.
  - Druk je zelf een looptoets in, dan laat hij jou.
  - Toetsen via de koppeling worden in lava niet meer geweigerd.
- **Wegleggen:** chests met lava of fire ernaast gebruikt hij nooit, ook niet om iets weg te leggen.
- **Shulkers:** lukt het maken van een shulker box één keer niet, dan stopt niet de hele opdracht. Dat item komt dan later nog eens aan de beurt.
- **Bomen:** een afgekeurde boom blijft afgekeurd, ook voor een nieuwe hak-taak. Eerst koos hij 18 keer dezelfde boom.

## 0.9.50

Voor Minecraft 26.3 met Fabric API. Na ronde 37 op Stonehaven.

- **Lava bij een chest:** ziet hij bij aankomst lava of fire bij de chest, dan gaat hij er niet heen en haalt hij het ergens anders. Dit kwam doordat hij voor iron ingots de put van je iron farm in vloog. Hij kijkt nu ook iets verder om de chest heen.
- **Bomen:** keurt hij een boom af, dan keurt hij de hele boom af, ook de stammen erboven. Eerst koos hij 24 keer de bovenste 2 stammen van dezelfde boom.
- **Mislukte items achteraan:** wat kort geleden mislukte, komt bij een nieuwe start achteraan. Zo loopt hij niet elke keer eerst 4 minuten vast op hetzelfde.

## 0.9.49

Voor Minecraft 26.3 met Fabric API.

- **Chests op afstand:** ligt iets niet in de chests binnen 300 blocks, dan haalt hij het uit je chests tot 2000 blocks ver, bijvoorbeeld de oak logs bij je tree farm. Hij vliegt er hoog heen en gaat dan weer verder. Chests dichtbij gaan altijd voor.

## 0.9.48

Voor Minecraft 26.3 met Fabric API. Na ronde 36 op Stonehaven: hij werd in het birch forest aangevallen.

- **Terugvechten:** valt een vijandige mob hem aan, dan pakt hij zijn sword (of axe) en slaat terug tot het rustig is. Daarna gaat hij verder met zijn taak.
  - Villagers, dieren, tamme dieren en mobs met een naam laat hij met rust.
  - Neutrale mobs (zombified piglins, endermen) slaat hij alleen als ze hem al aanvallen.
  - Bij weinig levens stopt hij niet meer als hij nog wordt aangevallen; dan verdedigt hij zich eerst.
- **Bomen hakken:** een boom die twee keer niets oplevert, slaat hij over (hij koos steeds dezelfde twee logs).
- **Silk touch:** voor ice, packed ice en blue ice pakt hij de pickaxe met silk touch, en voor ores juist niet. Ice haalt hij alleen als hij een silk touch pickaxe heeft.

## 0.9.47

Voor Minecraft 26.3 met Fabric API. Na je seed en je verzoek om een dubbele chest "materials".

- **Plekken voor materialen:** met "@ai onthoud birch op x y z" onthoudt hij een plek op afstand, bijvoorbeeld een biome die je op Chunkbase vond. Vindt hij een materiaal niet bij je basis of in je box, dan gaat hij naar zo'n plek en hakt of graaft het daar. Dat geldt voor birch, bamboo, clay en meer.
  - Die plek telt als jouw toestemming.
  - Nooit binnen 48 blocks van je chests, en nooit naast iets dat gebouwd is.
- **Warped en crimson stems** hakt hij zelf in de nether.
- **Bamboo** haalt hij zelf.
- **Double chest:** is de chest met het doellabel enkel, dan zet hij er een chest naast, zodat het een double chest wordt.

## 0.9.46

Voor Minecraft 26.3 met Fabric API. Met je portaal naar het netherdak.

- **Netherdak:** chests op het dak, boven het bedrock, haalt hij via een portaal dat op het dak uitkomt. Chests eronder haalt hij via een gewoon portaal. Door het bedrock kan hij niet.
- Op het dak vliegt hij ook op dakhoogte.
- Erts graven doet hij nooit via het dakportaal.

## 0.9.45

Voor Minecraft 26.3 met Fabric API. Na ronde 35 op Stonehaven.

- **Quartz echt weg van vuur:** erts binnen 5 blokken van fire, soul fire, magma of lava slaat hij over. Vliegt hij toch in brand, dan graaft hij 10 blokken rond die plek niet meer. Eerst koos hij steeds hetzelfde erts op 3 tot 4 blokken van fire, en stond hij 11 keer in brand.

## 0.9.44

Voor Minecraft 26.3 met Fabric API. Na ronde 34 op Stonehaven: 26 van de 51 soorten voor de pumpkin-schematic liggen in de chest "materials".

- **Nether-reis hoger:** naar je kisten vliegt hij eerst omhoog naar y 95, en op die hoogte gaat hij erheen. Laag in een rechte lijn liep hij steeds vast tegen netherrack.
- **Quartz niet bij vuur:** erts naast vuur of lava slaat hij over. Hij liep 10 keer door hetzelfde vuur.
- **Dirt in je box:** hij zoekt nu door de hele MiniHUD-box. Eerst keek hij alleen 48 blokken om zich heen, en vanaf base1 viel de box daar net buiten.
- **Chest "materials" houdt zijn label:** het label komt er pas op als de chest echt staat. Eerst raakte het label kwijt, zodat hij er een volgende keer een nieuwe neer zou zetten.
- **Alles in één chest:** shulkers van een eerdere poging die in een andere chest liggen, bijvoorbeeld 106 en 107 in "ai test", legt hij aan het eind ook in "materials".
- **Eigen crafting table opruimen:** een crafting table die hij zelf neerzette, breekt hij na de opdracht weer af en neemt hij mee.

## 0.9.43

Voor Minecraft 26.3 met Fabric API. Na ronde 33 op Stonehaven.

- **Geen spoken in het geheugen:** opent hij een kist en ligt wat hij zocht er niet (meer), dan vergeet hij het voor die kist. Eerst probeerde hij vier keer 4 spruce planks te halen uit een kist waar ze niet lagen, en daarna stopte hij. Nu neemt hij een andere bron, bijvoorbeeld stammen om planken van te maken.
- **Kist "materials":** is er geen kist om neer te zetten, dan maakt hij er zelf een. In het logboek staat waarom het niet lukt, als het niet lukt.
- Zet hij zelf een werkbank neer, dan meldt hij waar.

## 0.9.42

Voor Minecraft 26.3 met Fabric API. Na ronde 32 op Stonehaven, met de pumpkin-schematic.

- **Geen blokken meer op je werkbank of kisten:**
  - Rechtsklikken terwijl hij sluipt of omlaag vliegt, zet het blok uit zijn hand neer in plaats van het menu te openen. Zo kwam er een kei op je werkbank. Nu laat hij eerst de sluiptoets los.
  - Is een werkbank niet te bereiken, dan neemt hij een andere.
  - Is er geen andere, dan maakt hij er zelf een van planken.
- **Portaal:** hij landt naast het portaal en stapt er van opzij in. Eerst landde hij er bovenop.
- **Dirt uit gras:** onder het gras ligt dirt. Hij graaft nu ook grasblokken af, want die geven dirt.
- **Kist "materials" meteen neerzetten:** de kist met het label komt er nu aan het begin, niet pas aan het eind.

## 0.9.41

Voor Minecraft 26.3 met Fabric API. Op jouw uitleg over de smelter.

- **Smelter doorspoelen:** komt een deel er niet uit, dan doet hij na 30 seconden ongeveer 5 stacks cobblestone in de invoerkist. Dat spoelt de rest erdoorheen. De cobblestone haalt hij uit je dichtstbijzijnde kist met keien.
- **Brandstof:** daar zorgen je tapijt-dupers voor, dus hij doet zelf nooit brandstof in de smelter.
- Pas als het daarna nog een minuut stil blijft, smelt hij de rest in een gewone oven.

## 0.9.40

Voor Minecraft 26.3 met Fabric API. Na ronde 31 op Stonehaven, de eerste netherreis.

- **Eerst wat hier ligt:** kan hij iets maken met wat in de overworld ligt, dan gaat hij niet naar de nether. Eerst wilde hij 46 cobblestone slabs uit je netherkisten halen, terwijl er duizenden keien bij je basis lagen.
- **Door het portaal:**
  - hij stapt echt in het portaal en blijft dat proberen tot de wereld wisselt;
  - in de nether stapt hij eerst uit het portaal. Hij bleef daar 25 seconden in staan;
  - na terugkomst stapt hij er ook weer uit.
- **Nooit in de verkeerde wereld verder:** staat hij in de nether terwijl de opdracht in de overworld is, dan gaat hij eerst terug door het dichtstbijzijnde portaal. Hij vloog in de nether naar de plek van een kist uit de overworld.
- In het logboek staat nu hoeveel hij uit de nether gaat halen.

## 0.9.39

Voor Minecraft 26.3 met Fabric API. Op jouw verzoek, na de pumpkin-ronde.

- **Smelter niet meer leegklikken:** hij wacht steeds iets langer tussen het kijken in de uitvoerkist, van 4 tot 20 seconden. Eerst keek hij elke 6 seconden, 43 keer achter elkaar.
- **Smelter te traag:** komt er een minuut niets meer uit, dan stopt hij met wat er is. De rest smelt hij 20 minuten lang in een gewone oven. Eerst bleef hij ruim 4 minuten wachten op 5 coal die niet kwamen.
- **Zelf een kist neerzetten:** ken hij geen kist met het label dat je noemt, of zitten ze allemaal vol, dan zet hij er zelf een neer en geeft hem dat label. Bijvoorbeeld "doe ze in de kist met tag materials".

## 0.9.38

Voor Minecraft 26.3 met Fabric API. Op jouw verzoek gebruikt hij nu ook je kisten in de nether.

- **Kisten in de nether tellen mee als voorraad** voor schematics, net als je kisten in de overworld. Voorwaarden:
  - hij kent een portaal;
  - de kist staat binnen 2000 blokken van waar dat portaal in de nether uitkomt.
- **Ophalen:** ligt iets niet in de overworld maar wel in de nether, dan:
  - gaat hij door het portaal;
  - vliegt naar die kisten;
  - pakt wat in zijn inventaris past;
  - komt terug.
  Past het niet in één keer, dan gaat hij nog een keer.
- **Geen onnodig graven:** netherrack en dergelijke graaft hij niet af zolang het in je kisten ligt.
- **Veiligheid:** zakt zijn leven in de nether onder 6 hartjes, dan gaat hij meteen terug naar het portaal.

## 0.9.37

Voor Minecraft 26.3 met Fabric API. Op jouw verzoek: hij haalt nu zelf spullen uit de nether.

- **Quartz uit de nether:** mist hij quartz voor een schematic (voor comparators en observers), dan gaat hij door het dichtstbijzijnde bekende netherportaal. Daar graaft hij vrijliggend quartz-erts af en komt door hetzelfde portaal terug. Daarna gaat hij verder met de opdracht.
- Ook netherrack, blackstone, basalt, soul sand en soul soil haalt hij daar.
- In de nether graaft hij niet binnen 48 blokken van je kisten, en niet naast iets dat gebouwd is.
- De MiniHUD-box geldt alleen in de overworld.
- Een portaal kent hij als jij of hij er eens doorheen ging terwijl de mod draaide.

## 0.9.36

Voor Minecraft 26.3 met Fabric API. Na de 28e ronde op Stonehaven: boven een kist van je iron farm ligt open lava. Daar kwam in ronde 27 de noodstop vandaan.

- **Geen kisten bij lava of vuur:** een kist met lava, vuur of magma vlakbij (2 blokken opzij, tot 3 erboven) gebruikt hij niet als voorraad. Hij gaat er dus ook niet boven hangen. Hij neemt dan een andere kist, of meldt dat het ontbreekt.
- De eerste melding zegt nu "Al klaar … van een eerdere poging" in plaats van "in je inventaris".

## 0.9.35

Voor Minecraft 26.3 met Fabric API. Na de 27e ronde op Stonehaven: verdergaan na een onderbreking werkt. Van "tree farm shulker loaders" haalde hij 586 van de 709 items.

- **In brand:** als hij in brand staat, loopt hij weg van het vuur en gaat daarna gewoon verder. Eerst stopte de hele opdracht. Brandt hij na 10 seconden nog, of verliest hij meer dan 2 hartjes, dan volgt alsnog de noodstop. Bij lava stopt hij nog steeds meteen.
- In de melding en in het logboek staat nu welk blok het was en waar.
- **Verder na een onderbreking:** een shulker die van een eerdere poging nog op de grond staat en ruimte heeft, vult hij eerst verder aan. Eerst maakte hij een nieuwe.
- De eindmelding noemt spullen uit een eerdere poging niet meer "in je inventaris".

## 0.9.34

Voor Minecraft 26.3 met Fabric API. Na de 26e ronde op Stonehaven: "stone farm storage" kwam met 587 van 668 items in de kist "ai test".

- **Verder na een stop:** een shulker die hij voor een schematic vult, onthoudt hij meteen als pakket van die schematic, niet pas aan het eind. Wordt de opdracht onderbroken, dan gaat hij de volgende keer verder met wat er al ligt en maakt hij het niet opnieuw.
- **Plek voor een shulker:** vindt hij vlakbij geen vrije plek, dan zoekt hij verder weg, tot 6 blokken.
- **Shulkers maken:** hij probeert het vaker voordat hij opgeeft, 4 keer in plaats van 2.

## 0.9.33

Voor Minecraft 26.3 met Fabric API. Na de 25e ronde op Stonehaven: de auto sorter is gelukt, 321 van 325 items, zonder pauze. Ook na het slapen kon hij weer rondkijken.

- Iets dat hij zelf moet halen en nergens vindt, zoekt hij één keer, niet drie keer. Bij bomen deed hij dat al.
- Staat zelf graven uit, dan zegt hij bij "niets gevonden" dat hij alleen in je MiniHUD-box zocht.

## 0.9.32

Voor Minecraft 26.3 met Fabric API. Na de 24e ronde op Stonehaven: na het slapen draaide hij zijn hoofd niet meer, en daardoor kreeg hij geen kist meer open.

- **Kijken werkt altijd:** draait Minecraft even niet mee met de muis (muis los, venster op de achtergrond, net uit bed), dan draait hij de speler zelf, met dezelfde formule. Eerst ging die beweging verloren.
- Ontbreekt er hout dat nergens groeit, dan zoekt hij één keer naar een boom, niet drie keer.

## 0.9.31

Voor Minecraft 26.3 met Fabric API. Na de 23e ronde op Stonehaven: chests, zand smelten, acacia planks en de auto crafter liepen achter elkaar door, zonder pauze of mislukte stap.

- **Je doelkist blijft heel:** uit een kist waar hij resultaten in legt (zoals "ai test"), haalt hij voor een volgende opdracht niets meer. Eerder gebruikte hij de klaargelegde acacia planks daaruit om chests te maken.

## 0.9.30

Voor Minecraft 26.3 met Fabric API. Na de 22e ronde op Stonehaven: hij hakte zelf acacia in je MiniHUD-box (alleen binnen de box) en legde 32 acacia planks in de kist "ai test".

- **Eerst oprapen, dan tellen:** na de laatste stam raapt hij de stammen die nog op de grond liggen op, voordat hij zegt dat er te weinig zijn.
- **Geen vragen midden in een opdracht:** bedenkt hij na een fout een andere aanpak met een vraag erin, dan laat hij die vraag weg en gaat hij door.

## 0.9.29

Voor Minecraft 26.3 met Fabric API. Na de 21e ronde op Stonehaven: hij ziet je MiniHUD-box en vloog naar een acacia daarin, maar bleef bovenop de boom hangen.

- **Alleen stammen in de box:** van een boom die boven je box uitsteekt, hakt hij alleen de stammen die in de box liggen.
- **Van onderen beginnen:** hij loopt eerst naar de voet van de boom, in plaats van op de bladeren te landen.
- **Andere boom na 15 seconden:** komt er bij een boom 15 seconden lang geen stam bij, dan kiest hij een andere boom (eerder: 17 keer "geen pad").

## 0.9.28

Voor Minecraft 26.3 met Fabric API. Na de twintigste ronde op Stonehaven.

- **Ook bij een gewone opdracht geen pauze meer:** mist er bij "craft …", "pak …", "smelt …", "leg …" of een schematic iets, dan meldt hij dat als mislukte stap. Hij probeert het nog een keer en gaat dan door. Hij stond eerst 9 minuten stil.
- **Hout hakken bij een craftopdracht:** mist er hout (bijvoorbeeld acacia), dan hakt hij het zelf. Staat zelf halen uit, dan doet hij dat alleen in je MiniHUD-box.
- "@ai zelf graven uit" zegt nu of hij je MiniHUD-box ziet, met de hoeken.

## 0.9.27

Voor Minecraft 26.3 met Fabric API.

- **Hij pauzeert niet meer bij een fout:** lukt een stap niet, dan probeert hij die nog een keer. Lukt het dan nog niet, dan slaat hij de stap over en gaat hij door met de rest. Een menu dat een minuut openstaat, sluit hij en hij gaat verder. Alleen voor je veiligheid stopt hij nog: weinig levens, lava of vuur, geen lucht, of als jij zelf toetsen indrukt.
- **Hakken in je MiniHUD-box:** staat zelf halen uit, dan hakt en graaft hij toch binnen je MiniHUD-box in de overworld, maar alleen daar.
- De eindmelding na een deels gelukte opdracht is nu "Klaar, maar niet alles lukte".

## 0.9.26

Voor Minecraft 26.3 met Fabric API. Na de achttiende ronde op Stonehaven: de Hoglin farm ging verder waar hij gebleven was, en 2220 van de 2255 items liggen in de kist "ai test".

- **Een gebroken shulker altijd oprapen:** ligt hij lager dan waar ik sta, dan loop ik naar het blok zelf, en ik zoek tot 20 seconden (was 8). Shulker 94 met 1416 items bleef eerst als item op de grond liggen.
- **Eerlijke melding bij wegleggen:** "in de kist gelegd" zeg ik alleen als het echt lukte. Lukt het niet, dan zeg ik waar de shulker nu is, en ga ik door met de volgende.
- **Een shulker die een blok verderop terechtkomt, wordt niet vergeten:** ik open hem daar, pak hem daar op en leg hem terug. Jouw shulker 20 bleef eerst op de grond staan. Gaat er onderweg iets mis, dan pak ik hem eerst op en leg ik hem dan terug.
- **"@ai breek het blok op x y z"** doet nu precies dat.

## 0.9.25

Voor Minecraft 26.3 met Fabric API.

- **Zelf halen staat weer standaard aan:** mist er hout of steen dat hij niet kan craften, dan hakt of graaft hij het zelf, zoals je eerder vroeg. Hij graaft nooit binnen 48 blokken van je basis, kisten of gelabelde plekken (eerst was dat 20), en nooit naast iets gebouwds zoals planken, glas, rails of redstone. Bomen hakt hij alleen als ze echte, gegroeide bladeren hebben. Met "@ai zelf graven uit" zet je het uit.

## 0.9.24

Voor Minecraft 26.3 met Fabric API. Na de zeventiende ronde op Stonehaven (de drie zoekgeraakte shulkers teruggevonden en opgepakt).

- **Niet zelf graven:** mist er iets voor een schematic, dan meldt hij dat en gaat hij door. Hij graaft of hakt niet meer zelf. Wil je dat wel, zeg dan "@ai zelf graven aan" ("uit" zet het weer uit). Hij wilde 17 dirt afgraven bij je basis.
- **"leg shulker 94 terug in de kist bij …"** pakt een neergezette shulker eerst op.
- **Hervatten:** shulkers die hij eerder voor dezelfde schematic vulde, tellen als al gedaan. Een neergezette shulker gaat mee naar je kist. Voor oudere shulkers zeg je "@ai pakket 94 en 95 voor hoglin farm".

## 0.9.23

Voor Minecraft 26.3 met Fabric API. Na de zestiende ronde op Stonehaven (Hoglin farm, 2255 items: smelten met wachten werkte, maar 3 nieuwe shulkers raakten zoek).

- **Shulker op een andere plek terechtgekomen:** hij klikt pas als hij stilstaat op het mikpunt. Komt een shulker toch ergens anders, dan vindt hij hem en gebruikt hij die (eerder: "Geen shulkerbox bij me" en een shulker kwijt).
- **Na "Ik stop" toch wegleggen:** wat al in shulkers zit, legt hij nog in je kist met label (eerder bleef shulker 94 met 1416 items op de grond staan).
- **Geen "Klaar." meer na een opdracht die deels lukte.**
- **"@ai lege shulkers in de buurt"** toont lege, onbekende shulkers binnen 24 blokken; **"@ai ruim lege shulkers op"** pakt ze op.
- De eindmelding noemt de echte plek van de shulker.

## 0.9.22

Voor Minecraft 26.3 met Fabric API. Na de veertiende ronde op Stonehaven: 2 hopper minecarts in de kist "ai test" gelukt, smelten niet.

- **Bij de uitvoerkist van je smelter:** ligt er iets boven een kist (je uitvoerkist ligt recht onder de invoerkist), dan gaat hij er vliegend schuin naast hangen in plaats van erboven.
- **Niet blijven bijvullen:** wat hij in de smelter deed, onthoudt hij. Een nieuwe poging vult niet opnieuw (eerder: 128 zand voor een opdracht van 32), en als hij niet bij de uitvoer kan, vult hij niet bij en zegt hij dat.
- **"smelt 32 zand"** werkt nu ook in het Nederlands (zand, keien, ijzer, goud, koper, klei en meer).

## 0.9.21

Voor Minecraft 26.3 met Fabric API. Na de twaalfde en dertiende ronde op Stonehaven: de auto crafter en de pumpkin farm liepen helemaal door, in gewone woorden.

- **Niet op de eigen plek bouwen:** staat hij zelf op de plek waar de shulker moet komen, dan stapt hij eerst opzij.
- **Kist net geopend:** vindt hij niets om te pakken, dan wacht hij een seconde op de inhoud van de server en kijkt hij opnieuw (eerder: "Niets gepakt" en een extra rondje).

## 0.9.20

Voor Minecraft 26.3 met Fabric API. Reparaties na de elfde ronde op Stonehaven, samen met de haperingen uit ronde 8 tot 10.

- **Werkbank gaat niet open:** na 2 seconden gaat hij dichterbij staan (tot 3 keer) en zegt hij waarop hij richtte, in plaats van 10 seconden klikken vanaf de rand van zijn bereik.
- **Echte reden bij een mislukte shulker:** lukt het maken van een shulker niet, dan zegt hij waarom ("de werkbank ging niet open") en probeert hij het niet vier keer hetzelfde.
- **Vast bij lopen:** kan hij vliegen, dan vliegt hij al na 2 keer vastzitten verder (was 7 keer, 19 seconden voor 6 blokken).
- **Geen rondjes meer draaien** als hij recht boven of onder het mikpunt staat.

## 0.9.19

Voor Minecraft 26.3 met Fabric API. Na de tiende ronde op Stonehaven (shulker in de kist met label "ai test" gelegd).

- **Labels van meer woorden:** "doe ze in de kist met tag ai test" (ook met aanhalingstekens) leest hij nu als kist "ai test", niet als kist "ai" en shulkers "test".
- **Neergezette pakketten blijven heel:** hij haalde spullen uit de shulker van de vorige opdracht die nog op de grond stond.

## 0.9.18

Voor Minecraft 26.3 met Fabric API. Na de negende ronde op Stonehaven (auto crafter gelukt: alles behalve waxed copper bulb in één shulker).

- **Redder in nood:** onder water met weinig lucht zwemt hij zelf omhoog, ook zonder opdracht (behalve als jij zelf beweegt).
- **Eigen nummer voor elke shulker:** een nieuwe shulker met toevallig dezelfde inhoud als een shulker in een kist kreeg diens nummer.

## 0.9.17

Voor Minecraft 26.3 met Fabric API. Reparaties na de achtste ronde op Stonehaven.

- **Geen crash meer** bij "geen lege shulker meer: ik craft er een" (een lege stappenlijst liet het spel vastlopen).
- **Een volle shulker is geen grondstof:** hij pakte jouw volle shulker als "1x shulker_box". Shulkers in kisten tellen niet meer als voorraad; voor een nieuwe shulker craft hij er een uit shells.
- **Pakketten ook uit het plan:** wat in een pakket-shulker zit, telt niet meer mee bij het plannen (hij wilde zwart glas uit een pakket halen).
- **Dezelfde shulker voor alle items:** een paar items over in de inventaris (8 gecraft, 3 gevraagd) betekent niet meer dat de shulker vol is.

## 0.9.16

Voor Minecraft 26.3 met Fabric API. Reparaties na de zevende ronde op Stonehaven.

- **Klaargezette sets blijven heel:** shulkers die hij voor een schematic vulde, zijn een "pakket" en geen voorraad voor een volgende opdracht. Oudere sets markeer je met "@ai pakket 84 tot 87" ("@ai geen pakket 85" maakt het ongedaan).
- **Shulker neerzetten terwijl hij vliegt:** hij zoekt nu een plek op de grond onder zich, in plaats van "geen vrije plek".
- **Precies wegleggen:** ook bij wegleggen splitst hij een stapel (3 zwart glas in de shulker, niet 8).

## 0.9.15

Voor Minecraft 26.3 met Fabric API. Reparatie na de zesde ronde op Stonehaven.

- **Shulker neerzetten om er iets uit te halen:** gaf hij op met "te ver", dan legde hij de shulker meteen terug. Nu gaat hij eerst dichterbij staan en probeert hij tot drie plekken. In het logboek staan de plek en de afstand.

## 0.9.14

Voor Minecraft 26.3 met Fabric API. Reparaties na de vijfde ronde op Stonehaven.

- **"leg shulker 19 terug in de kist (bij x y z)"** werkt nu direct: hij legt precies die shulker in de kist op die plek, of in de kist waar hij het laatst lag. Ook coördinaten als plek in andere opdrachten.
- **Shulker uit een kist halen:** lag de vrije plek net buiten bereik, dan gaf hij meteen op ("te ver"). Nu loopt hij er eerst heen.
- **Eerlijke samenvatting:** ontbreken er nog soorten, dan begint het bericht met "Deels gelukt".

## 0.9.13

Voor Minecraft 26.3 met Fabric API. Reparaties na de vierde ronde op Stonehaven.

- **Dichtbij eerst, ook in shulkers:** voor 1 wither rose vloog hij 300 blokken weg naar een losse stapel, terwijl er een shulker vol lag op 10 blokken. Nu telt een shulker in een kist mee op afstand (een beetje extra werk).
- **Shulker gaat altijd terug:** lukte het neerzetten van een opgehaalde shulker niet, dan bleef jouw shulker (met 118 ijzerblokken) in je inventaris. Nu legt hij hem terug in zijn kist.
- **Niet op een steenzaag, aambeeld of slijpsteen neerzetten** (daar ging het neerzetten mis).
- **Vliegend naar een kist op een verhoging:** hij landt niet meer eerst (dan zakte hij eronder en sprong hij rondjes), maar gaat boven de kist hangen.
- **"ga naar …" landt echt:** bleef hij hoog hangen, dan vliegt hij eerst omlaag en landt hij vlak boven de grond.

## 0.9.12

Voor Minecraft 26.3 met Fabric API. Reparaties na de derde ronde op Stonehaven.

- **Smelten telt pas als het zand echt in de smelter zit.** Kwam hij niet bij de invoerkist, dan pakte hij oud glas uit de uitvoer en meldde hij "Klaar". Nu probeert hij het opnieuw, en lukt het twee keer niet, dan zegt hij dat.
- **Kist op een verhoging:** lukt lopen niet, dan vliegt hij (met Meteor) boven de kist en opent hem van bovenaf, in plaats van eronder rondjes te springen.
- **Schematic: de materialenlijst staat er vóór je "ja" zegt**, met het aantal soorten, het totaal en de grootste posten.

## 0.9.11

Voor Minecraft 26.3 met Fabric API. Reparaties na de tweede ronde op Stonehaven.

- **"smelt 64 sand en doe het glas in shulker 6" smelt nu echt.** Eerder pakte hij glas dat al in je kisten lag.
- **Niet meer wegleggen dan gevraagd:** hij legt precies het gevraagde aantal in de shulker, en pakt uit een stapel alleen wat nodig is (ook als dat meer dan de helft is).
- **Dubbele kist telt één keer**, en hij pakt liever alles uit één kist of shulker in de buurt dan 1 plank uit vier kisten.

## 0.9.10

Voor Minecraft 26.3 met Fabric API. Reparaties na de eerste test op Stonehaven.

- **"craft 4 chests" maakt er 4 bij.** Eerder telde hij de 4 die je al bij je had mee en deed hij niets.
- **"smelt 16 sand" haalt eerst het zand** uit je kisten, stopt het in je smelter en haalt het glas eruit. Eerder liep hij zonder zand naar de smelter en zei hij "Klaar".
- **Niets gepakt of niets weggelegd telt als mislukt** bij een opdracht met een vast aantal, in plaats van "Klaar".
- **Geen onnodige rondgang:** heeft hij alles al bij zich, dan kijkt hij niet eerst in onbekende kisten in de buurt.

## 0.9.9

Voor Minecraft 26.3 met Fabric API. Reparaties na jouw test van 23 december op je server.

- **Craften met spullen uit meer kisten:** lag er in één kist te weinig (65 van de 80 cobblestone), dan ging hij toch craften en liep het mis. Nu haalt hij de rest uit de volgende kist.
- **Kist naast een andere kist openen:** hij mikte op de rand en opende dan de kist ernaast. Nu kiest hij een mikpunt waar een klein beetje mis nog op de goede kist valt.
- **Smelten met jouw smelter:** hij had van een kist naast een oven (shulker erin, shells eruit) een "smelter" geleerd en stopte je zand daarin. Zo'n verband leert hij niet meer, en smelten gaat eerst naar je kisten met label "smelter invoer" en "smelter uitvoer".
- **"smelt 192 sand en doe het in shulker 6"** begrijpt hij nu zelf, zonder taalmodel: zand halen, smelten in jouw smelter, glas in shulker 6.

## 0.9.8

Voor Minecraft 26.3 met Fabric API. Deze versie is getest in een echte Minecraft-client, ook op een losse server met 150 ms vertraging (zie docs/CLIENTTEST.md).

- **Craften klopt nu op een server.** Klikken in een menu gaan als één klik naar de server, en na het vullen van het raster wacht hij tot de server bijgewerkt is. Eerder kwamen er soms dubbel zoveel items in een vak, of in het verkeerde vak. Hij telt een craft pas als het aantal in zijn inventaris een paar tikken gelijk blijft.
- **Werkbank:** hij mikt op het midden van de werkbank, zodat hij hem echt opent. Een nieuwe werkbank zet hij niet meer op een hopper of kist, en niet pal voor een kist of oven.
- **Item bleef aan de muis hangen** bij craften: hij probeerde het terug te leggen in een harnasvak. Nu alleen in gewone vakken.
- **Hout:** voordat hij gaat hakken kijkt hij of er hout in je kisten of in shulkers in kisten zit, en haalt hij dat eerst.
- **Shulkers:** een kapotgeslagen shulker raapt hij altijd op (hij loopt erheen). Een neergezette shulker met inhoud telt als gelukt. Een shulker neerzetten met een volle hotbar lukt nu (cijfertoets in plaats van shift-klik). Lukt een plek niet, dan kiest hij een andere.
- **Smelten met jouw smelter:** invoer in de invoerkist, resultaat uit de uitvoerkist. Hij wacht langer als de smelter nog bezig is. Bij de uitvoerkist tussen hoppers loopt hij dichterbij als mikken van verder weg niet lukt.
- **Volle inventaris:** past een item niet meer, dan legt hij eerst weg wat hij voor deze opdracht niet nodig heeft (in een opslagkist).
- **Vastlopen:** loopt één item 25 seconden vast, dan slaat hij dat item over en gaat hij door met de rest. Items die mislukten krijgen aan het eind nog één poging.
- **Schematicnamen met spaties, punten en plus** worden helemaal gelezen: "met de naam 2025.11.23 cobblestone farm 128.2k", "Encryptd Dirt Farm 1.20.5+", of tussen aanhalingstekens.
- **Shulkerbox als materiaal:** een shulker past niet in een shulker, dus die legt hij los in de kist met jouw label.
- **Verbinding weg:** valt de verbinding weg midden in een opdracht, dan zegt hij na opnieuw verbinden waar hij was. Met "@ai verder" of F10 gaat hij door.
- **Alleen voorraad in de buurt:** hij haalt spullen uit kisten binnen 300 blokken van waar je de opdracht geeft, niet meer uit een kist 1400 blokken verderop.
- **Dubbele kist:** hij onthoudt de inhoud bij één helft. Eerder kon een oude momentopname van de andere helft blijven staan, waardoor hij dubbel telde of iets ging halen wat er niet meer lag.
- **Shulker neerzetten naast een werkbank of kist:** hij klikt niet meer op die werkbank (dan ging het menu open), en kiest geen plek pal ernaast.
- De samenvatting telt ontbrekende items niet meer dubbel en noemt het echte aantal gebruikte shulkers.

## 0.9.7

Voor Minecraft 26.3 met Fabric API.

- **De hele keten in één opdracht:** "haal en craft alle items van de schematic met de naam X, stop alles in shulkerboxes en stop alle shulkerboxes in de kist met tag Y". Hij vult lege shulkers (die krijgen dan hun nummer) en legt aan het eind alleen de shulkers van deze opdracht in de kist met label Y. Shulkers die je al bij je had (zoals die met wither roses) blijven waar ze zijn. Is de kist vol, dan neemt hij de volgende kist met hetzelfde label. Is er nergens plek, dan zegt hij welke shulker waar blijft staan.
- **Te weinig lege shulkers:** vooraf zegt hij hoeveel hij er ongeveer nodig heeft en hoeveel lege hij kent. Raken ze op, dan maakt hij er een als hij shulker shells en een kist kan krijgen. Lukt dat niet, dan zegt hij hoeveel er nog missen.
- **Elk shulkernummer werkt als bestemming:** "in shulker 7", "in shulker 3, 8 en 12", "in shulker 5 tot 11".
- "met de naam X" na schematic wordt herkend, ook als je "schemetic" typt. "shulker boxes" wordt niet meer als label "boxes" gelezen.
- Na een craft- of haal-opdracht kan het ook: "craft 64 chests, doe ze in een shulker en leg die in de kist met tag opslag".

## 0.9.6

Voor Minecraft 26.3 met Fabric API.

- **"craft 64 chests en doe ze in shulker sh1" doet nu ook het tweede deel.** Een bestemming in je opdracht ("in shulker sh1", "in shulker 5 tot 11", "in een shulker", "in kist ijzer") wordt een eigen stap achter het craften of halen. Hij zoekt die shulker op (ook in een kist), zet hem neer, legt de items erin en zet hem terug. Dit geldt voor de snelle craft-opdracht en voor plannen van het taalmodel.
- **Werkbank openen:** hij klikt pas als hij echt op de werkbank richt. Gaat er toch een ander menu open (zoals een kist ernaast), dan sluit hij het en probeert opnieuw.
- **Craften wordt nagekeken:** hij telt een craft pas mee als de items echt in zijn inventaris zitten, en na het craften kijkt hij of het aantal klopt. Zo niet, dan craft hij de rest nog een keer en zegt hij hoeveel hij heeft.

## 0.9.5

Voor Minecraft 26.3 met Fabric API.

- **Lege shulkers krijgen geen ID meer.** Een nieuwe, lege shulker kreeg het ID van een andere lege van dezelfde kleur (bijvoorbeeld sh1), omdat ze er hetzelfde uitzien. Nu krijgt een lege shulker die nooit gebruikt is geen ID. Zodra er iets in gaat, krijgt hij een nieuw, eigen nummer. Een shulker die al een nummer heeft, houdt dat ook als hij weer leeg is, zolang hij op dezelfde plek blijft. Een nummer springt nooit op uiterlijk alleen naar een andere shulker.
- **Zelf een naam geven aan een lege shulker** kan nog steeds in het shulkermenu. Die naam geldt dan alleen voor die ene.
- **Opgeruimd:** de verkeerde ID's van lege shulkers (zoals sh1 op elke lege rode) worden bij het laden één keer weggehaald.
- **Na het vullen** zegt hij welke shulkernummers hij gebruikte.

## 0.9.4

Voor Minecraft 26.3 met Fabric API.

- **Doelshulker terug in de kist.** Haalt hij een doelshulker (bijvoorbeeld shulker 5) uit een kist om te vullen, dan pakt hij hem na het vullen weer op en legt hij hem terug in die kist. Dat doet hij als de shulker vol is, en anders aan het eind. Is er in die kist geen plek meer, dan laat hij de shulker staan en zegt hij waar die staat.

## 0.9.3

Voor Minecraft 26.3 met Fabric API.

- **Materialenlijst in de webinterface.** Zodra hij materialen voor een schematic verzamelt, zie je de hele lijst: per item hoeveel er nodig is, hoeveel er al verzameld is, en hoeveel er in de wereld ligt (los in kisten, in shulkers, bij jou). Je kunt het aantal aanpassen en items op "overslaan" zetten. Dat geldt meteen, ook terwijl hij bezig is.
- **Elke shulker een eigen nummer.** Shulkers krijgen vanzelf een nummer (1, 2, 3, …), ook shulkers die in een kist zitten zodra je die kist opent. Een nummer komt nooit terug, ook niet als een shulker verdwijnt. De mod houdt bij waar elke shulker is: in welke kist, neergezet of in je inventaris. Zijn er twee precies gelijke (zelfde kleur, zelfde inhoud), dan staat er "onzeker" bij in plaats van een gok.
- **Het nummer zelf aanpassen**, in het shulkermenu (het vak links) en in de webinterface (lijst Shulkers). Elk nummer of elke naam is uniek. Het nummer vervangt het shulkerlabel: oude labels zoals sh1 worden het ID. "Niet aanraken" blijft een knop per shulker. In de tooltip zie je het ID.
- **"Doe het in shulker 5 tot 11"** werkt (met 11 erbij).
- **Kistendatabase:** hij onthoudt nu tot 20.000 kisten per server (was 2048), met inhoud, shulkers erin en wanneer hij ze zag.
- **Stilstaan voor een kist opgelost.** Volgens het padzoeken stond hij al goed (gemeten vanaf het midden van zijn blok), maar vanaf waar hij echt stond zag hij de kist niet. Dan stond hij tot 20 seconden stil. Nu stapt hij naar het midden van het blok.

## 0.9.2

Voor Minecraft 26.3 met Fabric API.

- **Vastlopen bij een kist in een huis.** De kist stond in een dorpshuis met een dichte deur, en hij kon geen deuren open doen. Hij duwde daarom tegen de muur. Nu doet hij deuren en hekken open (en achter zich weer dicht). Lukt het bij een kist dichtbij na 30 seconden nog niet, dan slaat hij die kist de rest van de klus over.
- **Jouw smelter.** Kisten met een eigen label waarin "invoer" en "uitvoer" staat ("smelter invoer", "smelter uitvoer") zijn de in- en uitvoer van een machine. Daar ruimt hij nooit spullen in op, en uit de invoer pakt hij niets. Moet er iets gesmolten worden, dan doet hij het in de invoerkist met wat extra (jouw smelter houdt soms items vast). Daarna haalt hij het resultaat uit de uitvoerkist en telt hij echt wat eruit kwam. Komt er te weinig uit, dan vult hij bij. Brandstof neemt hij daarvoor niet mee.
- **Zelf hout hakken en steen afgraven.** Mist er hout van een soort (bijvoorbeeld berken), dan hakt hij het bij de dichtstbijzijnde echte boom van die soort. Een echte boom herkent hij aan bladeren die vanzelf groeiden, dus hij hakt geen stammen uit je gebouwen. Steensoorten zoals andesiet, dioriet, graniet en tuf, en zand en grind, graaft hij af waar ze vrij liggen, nooit binnen 20 blokken van je kisten. Kan hij een steensoort niet craften, dan graaft hij hem af.
- **Per item doorgaan tot het aantal klopt.** Lukt een item niet helemaal, dan zegt hij hoeveel hij heeft weggelegd en wat er mist. Gaat maken of wegleggen een keer mis, dan probeert hij het nog een keer.
- **De juiste aantallen pakken.** Heeft hij er maar een paar nodig, dan pakt hij niet meer een hele stapel uit de kist, maar precies wat nodig is.
- **Sneller craften in bulk.** Hij legt het juiste aantal in één keer in elk vakje, in plaats van één item per tik.
- **Logboek.** In `aispeler/logboek.log` schrijft hij per stap wat hij wilde en deed, de aantallen voor en na bij elke kist, zijn plan per item, waarom iets mislukte, en twee keer per seconde zijn beweging en toetsen. Samen is het hooguit 32 MB.

## 0.9.1

Voor Minecraft 26.3 met Fabric API.

- **Heen en weer pendelen bij het vliegen.** Op korte afstanden (tussen de kisten) liep hij een looppad af terwijl vliegen nog aanstond. Met vliegsnelheid schoot hij elk punt voorbij, draaide om en schoot weer voorbij, een halve minuut lang. Nu landt hij eerst als hij gaat lopen.
- **Remmen bij het vliegen.** Hij rekende met bijna meteen stilstaan, maar met Meteor Flight glijdt hij 5 tot 7 blokken door. Nu meet hij tijdens het vliegen hoe ver hij uitglijdt en laat hij op tijd los.
- **Kisten in hoog gras.** Hij mikte op een vol blok, maar een kist is lager, en gras ervoor telde als muur. Daardoor vond hij geen plek om te staan en bleef hij 25 seconden stilstaan voor de kist. Nu mikt hij op de echte vorm van het blok en slaat hij gras of varens die ervoor staan eerst weg. Dat geldt ook bij het hakken en bij rechtsklikken op een blok.

## 0.9.0

Voor Minecraft 26.3 met Fabric API.

- **Klikken in menu's werkte niet.** Minecraft 26.3 nummert de muisknoppen anders (links = 1, rechts = 3 in plaats van 0 en 1). Daardoor deed elke klik van de AI in een kist, werkbank of shulker niets: hij opende kisten maar pakte er niets uit en legde er niets in, en craften lukte niet. Nu vertaalt de mod de knoppen goed. Ook Enter en Escape in het labelvak gebruiken nu de nieuwe toetscodes.
- **Alle recepten.** De AI kent nu alle recepten van Minecraft zelf (ongeveer 1.700: werkbank, oven en steenzaag), niet alleen wat in je receptenboek staat, en rekent tussenstappen uit (stam → planken → kist, ijzerblok → staven, keien → steen → steenbakstenen). Per keuzevakje kiest hij wat er is of helemaal te maken is.
- **Smelten en zagen.** Hij bedient een oven (met kolen, houtskool of hout als brandstof) en een steenzaag. Is er geen werkbank, oven of steenzaag in de buurt, dan maakt hij er een en zet hem neer.
- **Kisten leren kennen.** Bij het begin van "verzamel de materialen" opent hij kisten, vaten en shulkers binnen 32 blokken die hij nog niet kent, om te zien wat erin zit. Items in shulkers in kisten haalt hij eruit: shulker pakken, neerzetten, eruit halen, oppakken en dezelfde shulker terug in de kist (jouw eigen shulkers blijven waar ze zijn).
- **Eerst ophalen, dan maken.** Hij haalt eerst alles op wat nodig is en craft pas als het echt in zijn inventaris zit. Lukt ophalen twee keer niet, dan gaat hij door met het volgende item en zegt waarom.
- **Labels algemeen.** Ook "doe ze in de kisten met label bouw", "in de vaten met label farm", "in de shulkers genaamd redstone spul", reeksen ("bouw 1 tot bouw 3", "a1 t/m a5") en lijsten ("iron, gold en redstone"). Gelabelde kisten en shulkers zijn het doel, nooit een bron.
- **Labels verdwijnen** als de kist of shulker op die plek weg is (kapot of opgepakt). Het label van een opgepakte shulker gaat mee.
- Draait hij rondjes zonder op te schieten, dan komt dat met de taak erbij in het pauzelogboek.

## 0.8.9

Voor Minecraft 26.3 met Fabric API.

- Op een server wacht hij na het openen van een kist tot de inhoud binnen is (tot 5 s). Eerder kon een kist die nog leeg leek dicht gaan zonder dat hij iets pakte, en kon een volle kist als leeg onthouden worden.
- Bij het begin zegt hij hoeveel er al bij je is (ook in de shulkers in je inventaris), hoeveel in kisten die hij kent en hoeveel nog gecraft of gevonden moet worden. Ontbreekt er iets, dan zegt hij hoeveel kisten hij kent.
- Een gelabelde shulker en een gelabelde kist zijn verschillend: alleen neergezette shulkers met het label zijn het doel, en uit die doel-shulkers haalt hij niets.

## 0.8.8

Voor Minecraft 26.3 met Fabric API.

- "doe ze in de shulkers sh1 tot sh5" (zonder "met label") wordt nu begrepen. Eerder viel het label weg en zocht hij naar lege shulkers.
- Shulkers in je inventaris waar al materiaal in zit (bijvoorbeeld wither roses) tellen als al verzameld. Hij laat ze met rust en noemt ze in het eindbericht.
- Kistgeheugen onthoudt lege shulkers apart. Volle shulkers in een kist ziet hij niet meer als "lege shulker om op te halen".
- "Weggelegd/Gepakt: N items" telt nu wat er echt in je inventaris veranderde, niet het aantal klikken. Een shulker in een shulker leggen probeert hij niet meer.
- Na een nieuwe aanpak van het taalmodel probeert hij de mislukte stap opnieuw, in plaats van hem over te slaan en "Klaar" te zeggen. Stopt het verzamelen omdat er geen shulker is, dan pauzeert hij met de reden, zonder taalmodel-herkansing.

## 0.8.7

Voor Minecraft 26.3 met Fabric API.

- Reeksen van shulkerlabels: "in de shulkers sh 1 tot sh 5" (ook "sh1 t/m sh5", "sh1-sh5" of "sh1, sh2 en sh3") vult sh1, sh2, sh3, sh4 en sh5. Spaties en hoofdletters maken niet uit, dus "sh 1" is hetzelfde als "sh1".
- Neergezette shulkers met jouw label worden nu gebruikt: hij loopt erheen en vult ze, de dichtstbijzijnde eerst; is er een vol, dan neemt hij de volgende. Eerder zocht hij alleen in je inventaris en in kisten.
- Lukt het helemaal niet (geen enkele shulker gevonden), dan zegt hij niet meer "Klaar" maar pauzeert hij met de reden.
- Bij het labelen van een shulker staat er "Shulker gelabeld als …".

## 0.8.6

Voor Minecraft 26.3 met Fabric API.

- Shulkers labelen zoals kisten: open een neergezette shulker en typ het label in het vakje boven het menu. Een aambeeld is niet meer nodig, al werkt een naam uit een aambeeld ook nog.
- Het label gaat mee als je de shulker oppakt. De AI herkent hem aan zijn kleur en wat erin zit. In de tooltip van de shulker in je inventaris staat dan "AI-label: …". Zet je hem ergens anders neer en open je hem, dan staat het label er weer.
- Grens: twee shulkers met dezelfde kleur en precies dezelfde inhoud (bijvoorbeeld twee lege rode) kan hij niet uit elkaar houden. Die krijgen hetzelfde label. Geef ze een andere kleur of een aambeeldnaam als dat uitmaakt.
- Labelvak: de voorbeeldtekst viel buiten het vakje. Het vak is nu even hoog als de knop en de voorbeeldtekst is korter.

## 0.8.5

Voor Minecraft 26.3 met Fabric API.

- Shulkers labelen: geef een shulker een naam in een aambeeld, bijvoorbeeld "pumpkin". Die naam blijft bij de shulker, ook als je hem oppakt en ergens anders neerzet. Zeg dan bijvoorbeeld "verzamel de materialen voor de pumpkin schematic in de shulkers met label pumpkin" (of "in de pumpkin shulkers"). Hij gebruikt dan alleen shulkers met die naam die nog ruimte hebben, uit je inventaris of uit een kist. Ze hoeven niet leeg te zijn. Is er een vol, dan pakt hij de volgende met die naam.
- Hij onthoudt welke shulkers met een naam in welke kist liggen, zodra je die kist een keer opent.

## 0.8.4

Voor Minecraft 26.3 met Fabric API.

- Fix: in de video bleef hij 25 seconden staan bij "shulkerbox voor de materialen neerzetten". Op die plek stond gras, en daar kon hij niet "door" klikken. Nu klikt hij op het gras zelf, zoals jij doet, en dan komt het blok in de plaats van het gras. Hetzelfde geldt voor bloemen en sneeuwlaagjes. Lukt het richten toch niet, dan zegt hij dat na 3 seconden.
- Materialen in shulkerboxen: heeft hij geen lege shulkerbox (ook niet in een kist), dan zegt hij dat meteen en stopt hij. Eerder probeerde hij dat bij elk van de 51 items opnieuw.
- De rij kisten of shulkers voor schematic-materialen begint nu recht voor je, in plaats van 15 blokken opzij.

## 0.8.3

Voor Minecraft 26.3 met Fabric API.

- F10 start en pauzeert de AI. Wacht een plan op "ja", dan begint hij. Is hij bezig, dan pauzeert hij. Is hij gepauzeerd, dan gaat hij verder. Shift+F10 (of de rode knop in de webinterface) stopt alles helemaal.
- De muis pauzeert hem niet meer. "Je nam het over (Left Button)" kwam steeds ten onrechte, vlak na de start. Alleen bewegingstoetsen op je toetsenbord nemen hem nog over.
- Labelvak: met Escape, Enter of ergens anders in het menu klikken kom je weer uit het vak. Het label wordt dan bewaard. Escape sluit het menu pas als je niet in het vak zit.
- Kisten: doet een shift-klik in een kist niets, dan verplaatst hij het item direct. Dat zet hij ook als melding in het pauzelogboek, zodat we kunnen zien waarom de klik niet aankwam. Eerder dacht hij in dat geval bij wegleggen dat de kist vol was.

## 0.8.2

Voor Minecraft 26.3 met Fabric API.

- Je eigen label typ je nu in een tekstvak boven het kistmenu, naast de labelknop. Klik erin, typ bijvoorbeeld "iron storage" en druk op Enter. Een leeg vak betekent opslag. Tijdens het typen sluit "E" het menu niet en wisselen cijfers je hotbar niet.
- Kistlabels in de wereld: boven elke kist met een label staat een klein naambordje, tot 16 blokken ver, met een gekleurd lijntje (blauw = eigen label, oranje = invoer, groen = uitvoer, rood = niet aanraken). Gewone opslagkisten krijgen geen bordje. Ver weg vervaagt het, en als een menu open is verdwijnt het.
- Aan/uit: "@ai kistlabels aan" / "@ai kistlabels uit", of een sneltoets die je bij Besturing instelt ("Kistlabels tonen aan/uit"). De keuze blijft bewaard.

## 0.8.1

Voor Minecraft 26.3 met Fabric API.

- Shulkers in kisten: wat in een shulkerbox in een kist zit, telt nu mee bij "pak", "maak/craft" en schematic-materialen. Heeft hij het nodig, dan pakt hij de shulker uit de kist, zet hem neer, haalt eruit wat hij nodig heeft, pakt de shulker weer op en legt hem terug in dezelfde kist.
- Eigen labels voor kisten, bijvoorbeeld "iron storage". Klik op ✎ naast de labelknop in het kistmenu (de chat gaat open met "@ai label "), of zeg "@ai label iron storage" nadat je de kist open had.
  - Hij snapt wat erbij hoort: bij "iron storage" alles met iron in de naam (ijzerstaven, ruw ijzer, ijzerblokken). Nederlandse woorden als ijzer, goud, hout en steen kent hij ook. Bij een label dat hij niet kan koppelen, legt hij er alleen in wat er al in ligt.
  - Bij opruimen gaan die spullen eerst naar de kist met dat label, en niet in gewone opslagkisten.
  - Je kunt het label in opdrachten noemen: "leg al het ijzer in iron storage" of "ga naar iron storage".
  - Het taalmodel ziet de labels bij de kisten in de buurt.

## 0.8.0

Voor Minecraft 26.3 met Fabric API.

- Kisten labelen: boven elk kistmenu (kist, vat, shulker, enzovoort) staat nu een knop "AI: opslag". Met klikken wissel je tussen **opslag**, **invoer**, **uitvoer** en **niet aanraken**. Zonder keuze is een kist opslag.
  - opslag: hij mag er spullen in opruimen en uit halen.
  - invoer (van een machine): hij ruimt er niets in op en haalt er niets uit.
  - uitvoer (van een machine): hij mag eruit halen, maar ruimt er niets in op.
  - niet aanraken: hij komt niet aan die kist.
- Opruimen, materialen verzamelen en ontbrekende spullen halen houden zich aan die labels. Bij een dubbele kist telt het label van beide helften.

## 0.7.9

Voor Minecraft 26.3 met Fabric API.

- Fix: "verzamel de materialen van de schematic" bleef hangen op "Litematica telt de materialen nog". Litematica telt een plaatsing alleen in geladen chunks, dus bij een plaatsing verderop wordt die telling nooit klaar. De AI telt nu zelf uit het schematic-bestand. Dat is meteen klaar, dus "@ai verder" is niet meer nodig.
- Een schematic bij naam noemen: "verzamel alle materials voor de pumpkin-dispensing_variant schematic". Hij zoekt eerst bij je Litematica-plaatsingen en anders in de map `schematics` (geplaatst hoeft niet). Een kleine tikfout in de naam mag.
- "... en doe ze in shulkerboxen": dan legt hij de materialen niet elk in een eigen kist, maar in lege shulkerboxen die hij naast elkaar neerzet. Is een box vol, dan pakt hij de volgende (uit je inventaris of uit een bekende kist).

## 0.7.8

Voor Minecraft 26.3 met Fabric API.

- Minen echt laag voor laag, zoals Timon het wil: lagen van hooguit 2 hoog, en binnen een laag rijen van 1 blok breed langs de lange kant van het gebied.
- Na elke rij kijkt hij of er in die rij nog blokken staan. Zo ja, dan doet hij die eerst voor hij aan de volgende rij begint (elk blok hooguit twee keer opnieuw).

## 0.7.7

Voor Minecraft 26.3 met Fabric API.

- Fix: hij opende kisten maar legde er niets in. In een kist met andere spullen mocht hij pas iets leggen als hij eerst álle kisten binnen 200 blokken had bekeken, dus zag je hem kist na kist openen en weer sluiten. Nu legt hij zijn spullen in de eerste kist met ruimte, tenzij hij een andere kist kent waar dat item al in zit.

## 0.7.6

Voor Minecraft 26.3 met Fabric API.

- Fix: de pauzes van 3 à 4 seconden tijdens het minen. Na een rij blokken wilde hij de gevallen spullen oprapen, maar die lagen een blok lager in het gat, net buiten oppakbereik. Hij dacht dat hij er al stond en bleef 4 seconden wachten. Nu slaat hij zo'n item meteen over en mijnt hij door.

## 0.7.5

Voor Minecraft 26.3 met Fabric API.

- Pauzelogboek: elke keer dat de AI tijdens een taak een seconde of langer stilstaat (niet beweegt, niets oppakt, niets breekt), schrijft hij op wanneer, hoe lang, waar, welke taak en waar hij mee bezig was. Je vindt het in de webinterface (kaart "Pauzelogboek", met kopieerknop) en in het bestand `aispeler/pauzes.log` in je Minecraft-map.
- Vastzitten melden: komt hij 25 seconden niet verder, dan zegt hij dat (met waar hij mee bezig was) en probeert hij iets anders, in plaats van eindeloos te blijven staan.
- Fix: "ga naar" de coördinaten van een kist of muur liep eindeloos tegen dat blok aan zonder iets te zeggen. Nu gaat hij op de dichtstbijzijnde vrije plek ernaast of erboven staan.

## 0.7.4

Voor Minecraft 26.3 met Fabric API.

- Kisten openen opnieuw gebouwd (voor wegleggen, iets uit een kist halen en een nieuwe kist vullen). Ver weg neemt hij jouw vaste weg naar de kisten, als hij die kent, ook als hij kan vliegen. Daarna loopt hij via het padzoeken (om muren heen) naar een plek waar hij de kist echt ziet. Dan kijkt hij ernaar en opent hem. Zit er iets tussen, dan kiest hij een andere plek. Lukt het na een paar plekken niet, dan gaat hij door naar de volgende kist.
- Fix: in 0.7.3 keek hij alleen of de kist binnen 4,4 blokken was, niet of hij hem kon zien. Stond er een muur of ander blok tussen, dan bleef hij er eindeloos naar kijken zonder te klikken.

## 0.7.3

Voor Minecraft 26.3 met Fabric API.

- Fix vliegen: voor een doel dichterbij dan 48 blokken vloog hij jouw opgenomen route na, met al je heen-en-weer-bewegingen, en zigzagde hij tientallen seconden rond in plaats van erheen te vliegen. Kan hij vliegen, dan volgt hij jouw route nu alleen bij verre doelen en als die niet veel omweg is. Op een route mikt hij op het volgende punt dat voor hem ligt, en hij gaat nooit terug om een punt precies te raken.
- Fix "Je nam het over (je muis bewoog 60 pixels)": een hand op de muis telde al als overnemen. Nu moet je de muis echt een tijdje bewegen (meer dan 200 pixels in een halve seconde).
- Fix vastlopen bij het hakken: stond hij dichtbij een blok dat achter een ander blok zat, dan bleef hij tot 40 seconden staan. Nu doet hij eerst de andere blokken en komt hij later terug. Na 12 seconden zonder resultaat gaat hij door naar het volgende blok.

## 0.7.2

Voor Minecraft 26.3 met Fabric API.

- Wegleggen in kisten opnieuw gebouwd. Hij zoekt nu zelf kisten en vaten binnen 200 blokken (alles wat je client geladen heeft), ook kisten die hij nog nooit open had. Hij gaat erheen (vliegend als het ver is), opent ze en legt de spullen erin. De volgorde: eerst kisten waar het item al in zit, dan lege kisten, dan kisten die hij nog niet kent (openen en kijken). Pas als het niet anders kan legt hij ze in een kist met andere spullen. Een volle kist slaat hij over en hij gaat door naar de volgende. Is er nergens ruimte, dan zet hij een shulker of nieuwe kist neer.
- Fix: in een volle kist bleef hij tot 10 seconden klikken zonder dat er iets bewoog, en daarna zei hij "Klaar" terwijl alles nog in zijn inventaris zat. "Opruimen" deed niets als hij nog geen kisten kende.

## 0.7.1

Voor Minecraft 26.3 met Fabric API.

- Vloeiender minen: na een gebroken blok gaat hij in dezelfde tick door naar het volgende, met de aanvalstoets nog ingedrukt.
- Spullen oprapen tijdens het minen: na ongeveer elke 20 blokken raapt hij de spullen op die vlakbij liggen (hooguit 4 seconden), in plaats van alles pas aan het eind.
- Geen vergeten blokken meer: voor hij een laag verlaat en aan het eind loopt hij de laag nog eens na en hakt hij weg wat er nog staat (ook grind dat erin viel). Elk blok hooguit twee keer opnieuw, zodat hij niet blijft hangen.
- Lava of water dichtmaken buiten bereik: hij gaat eerst dichterbij staan (lopend, anders vliegend erboven) en plaatst dan pas het blok.
- Doorspelen als je naar een ander programma gaat: zolang hij bezig is opent Minecraft geen pauzemenu meer bij verlies van focus (je instelling komt terug als hij klaar is), en een toets die Minecraft intussen losliet drukt hij opnieuw in.

## 0.7.0

Voor Minecraft 26.3 met Fabric API.

- Je kunt nu gewoon tegen hem praten en dingen uitleggen. Is wat je zegt geen opdracht maar uitleg, een regel of een voorkeur ("in de kist bij de deur zitten mijn bouwblokken", "gebruik nooit silk touch op netherrack"), dan doet hij niets, onthoudt hij het en houdt hij er bij elke volgende opdracht rekening mee. Stel je een vraag, dan geeft hij gewoon antwoord.
- Direct, zonder taalmodel: "@ai onthoud dat ...". "@ai uitleg" laat zien wat hij weet, "@ai vergeet uitleg 3" en "@ai vergeet alle uitleg" wissen. Uitleg geldt per wereld of server.

## 0.6.9

Voor Minecraft 26.3 met Fabric API.

- Meekijken is nu echt alleen kijken. Vraag je in welke woorden dan ook om mee te kijken ("kijk je mee", "kan je even meekijken", "let op hoe ik ...", "volg me"), dan stopt hij wat hij deed, maakt hij geen plan, vraagt hij geen "ja" en drukt hij niets in. Dat blijft zo tot je "@ai klaar" zegt of hem zelf een nieuwe opdracht geeft. Bij een nieuwe opdracht slaat hij eerst op wat hij zag.
- Zeg je alleen "kijk je mee" zonder te zeggen wat je gaat doen, dan bepaalt hij zelf uit wat hij ziet wat voor klus het was.

## 0.6.8

Voor Minecraft 26.3 met Fabric API.

- Fix: "Je nam het over (je drukte Left Button in)" kwam in 0.6.5 nog steeds tijdens het hakken. Hij leest de muisknoppen nu rechtstreeks van je fysieke muis (GLFW), en pas als je een knop een kwart seconde vasthoudt telt het als overnemen. Een losse klik, of een klik die een andere mod doorgeeft, pauzeert hem niet meer.
- "kijk je mee hoe ik deze minihud box uitmijn" en "let op hoe ik ..." worden nu herkend als meekijken. Eerder ging hij dan zelf graven.

## 0.6.7

Voor Minecraft 26.3 met Fabric API.

- Bij minen schakelt hij zelf tussen vliegen en staan. Is het blok binnen bereik en staat er grond onder hem, dan zet hij vliegen uit (je Meteor-vliegtoets, of in creative landen) en hakt hij staand, want in de lucht gaat hakken vijf keer zo traag. Moet hij verder dan 14 blokken, of ligt het blok hoger dan hij staand raakt, dan zet hij vliegen weer aan. Als hij al vliegt, vliegt hij vanaf 6 blokken.
- Een blok dat toevallig in zijn vizier komt pakt hij alleen nog mee als het in de laag en strook zit waar hij mee bezig is.

## 0.6.6

Voor Minecraft 26.3 met Fabric API.

- Minen gaat nu echt laag voor laag. Hij werkt de bovenste laag helemaal af voordat hij lager gaat, en in brede gebieden doet hij elke laag in stroken van 5 breed, heen en terug. Eerder pakte hij ook blokken uit lagere lagen als die makkelijker te raken waren, waardoor het willekeurig leek.
- De laagdikte kiest hij zelf: standaard 3 hoog (wat je staand raakt). Heeft hij jou zien minen (bijvoorbeeld na "@ai ik ga dat minen, kijk je mee"), dan neemt hij jouw laagdikte over.

## 0.6.5

Voor Minecraft 26.3 met Fabric API.

- Eén knop stopt alles: F10 (in te stellen onder Opties → Besturing → AI-speler) stopt nu ook het nadenken, een plan dat op "ja" wacht en de AI die zelf speelt. In de webinterface staat bovenaan altijd een rode knop "Stop AI" die hetzelfde doet.
- Fix: de AI pauzeerde steeds met "Je nam het over (je drukte Left Button in)" terwijl je niets deed. Muisknoppen tellen nu alleen bij een echte klik in het spel, niet meer als de knop als "ingedrukt" bleef hangen.
- Fix: "ga naar de nether portal" in de overworld ging naar de coördinaten aan de netherkant. Het geheugen geeft de taalmodel-situatie nu alleen de portalen aan jouw kant.
- "ga naar <plek>", "vlieg naar <waypoint>" en "ga naar 100 64 -20" gaan direct, zonder taalmodel.
- "maak een iron pickaxe" of "craft 16 torches" gaat direct, zonder taalmodel. Wat ontbreekt haalt hij eerst uit de kisten die hij kent, daarna craft hij.
- Xaero's Minimap: de AI leest jouw waypoints (per server en dimensie) en kent ze bij naam. Ze staan ook in de situatie voor het taalmodel. De verkende wereldkaart zelf leest hij niet.

## 0.6.4

Voor Minecraft 26.3 met Fabric API.

- Fix: in 0.6.3 gaf llama.cpp met Qwen4 bij elke vraag een fout 500 uit het chat-sjabloon, door de manier waarop het nadenken werd uitgezet. Nu vraagt de mod `reasoning_effort: none` (zet het nadenken uit op llama.cpp met Qwen4). Weigert de server of het sjabloon dat (fout 400 of 500), dan probeert hij het meteen opnieuw met `low` en daarna zonder instelling.
- Geeft de server een fout terwijl hij wel draait, dan zegt de melding dat, in plaats van "Draait Ollama?".

## 0.6.3

Voor Minecraft 26.3 met Fabric API.

- Terug naar de snelle manier: een opdracht gaat weer in één keer naar een plan met de ingebouwde vaardigheden (minen, vliegen, kisten, farms, craften, enzovoort). Stap voor stap zelf uitzoeken gebeurt alleen als je `@ai zelf <doel>` zegt (of `stapVoorStap` aanzet in de instellingen). Meekijken, voordoen en wat hij van je leert blijven gewoon werken.
- Sneller antwoord: bij Qwen op llama.cpp zet de mod het nadenken vooraf uit (`enable_thinking: false`), naast `reasoning_effort: low`. Weigert de server dat, dan probeert hij het zonder.
- Nether-portalen die hij zag, staan nu in wat het taalmodel weet, en "ga naar de nether portal" gaat naar het dichtstbijzijnde portaal.
- "Je nam het over" zegt nu waarom (muis bewogen, welke toets), en een kleine muisbeweging telt minder snel als overnemen.

## 0.6.2

Voor Minecraft 26.3 met Fabric API.

- Handelingen gekoppeld aan wat ze opleveren. Kijkt de AI mee naar een farm (`@ai ik ga naar de iron farm, kijk je mee`), dan wordt dat een vaardigheid: erheen, de knoppen, hendels en rechtsklikken die jij daar deed, en de farm gebruiken zoals jij, met wat het opleverde (xp of welke items). Bij een voorgedane klus onthoudt hij ook wat er in je inventaris bij kwam.
- Het taalmodel ziet bij elk doel een lijst "waar je dingen vandaan haalt": welk item of xp uit welke voorgedane vaardigheid komt. Heeft hij later iets nodig, dan zet hij die vaardigheid zelf in, ook als je de farm niet noemt.

## 0.6.1

Voor Minecraft 26.3 met Fabric API.

- Voordoen wordt een vaardigheid: zeg `@ai ik ga ..., kijk je mee`, doe het voor en zeg `@ai klaar`. Wat je deed (breken, neerzetten, rechtsklikken, waar je heen ging) wordt een vaardigheid onder die naam, ook voor klussen waar geen functie voor bestaat. Een reeks breken wordt graven over dat gebied, de rest blijven losse stappen. Vraag je later iets vergelijkbaars, dan ziet het taalmodel die vaardigheid en doet hij het zoals jij, of past hij hem aan een andere plek aan.
- Rechtsklikken op blokken (deur, knop, oven) telt nu ook mee bij het meekijken.

## 0.6.0

Voor Minecraft 26.3 met Fabric API.

- De AI speelt zelf. Een opdracht in gewone taal is nu een doel: het taalmodel bekijkt de situatie, kiest een paar kleine stappen, ziet wat er gebeurde (gelukt, mislukt, wat er veranderde) en kiest daarna de volgende stappen, tot het doel bereikt is (hooguit 30 beurten). Mislukt iets, dan bedenkt hij zelf iets anders. In de chat zie je kort wat hij denkt.
- Eigen vaardigheden: wat lukte, onthoudt hij per doel. Bij een vergelijkbaar doel ziet het taalmodel die vaardigheid en kan hij hem in één keer opnieuw gebruiken; wat vaak mislukt, laat hij liggen.
- Kleine bouwstenen zodat hij zelf dingen kan uitvogelen in plaats van dat elke functie ingebouwd moet worden: één blok breken, een blok neerzetten, craften (met tussenproducten, uit je receptenboek), een blok rechtsklikken. De grote klussen (gebied uitgraven, bomen hakken, materialen van een schematic) blijven als hulpmiddel beschikbaar.
- De situatie die het taalmodel ziet, noemt nu ook wat er vlak in de buurt staat (bomen, ertsen, werkbank, ovens, kisten, deuren, water, lava) met coördinaten.
- Veiligheid blijft in de mod: breken vraagt één keer "ja" per doel, de noodstop en jouw invoer gaan altijd voor. `zelfSpelen` in de instellingen zet het terug naar één plan per opdracht.

## 0.5.0

Voor Minecraft 26.3 met Fabric API.

- Materialen voor een schematic: `@ai craft alle items van deze schematic` (of in eigen woorden). De AI leest de materialenlijst van de geselecteerde Litematica-plaatsing (of de open materialenlijst), haalt per item wat er in je kisten ligt, craft wat ontbreekt (eerst tussenproducten, zoals stammen naar planken naar trappen) en zet elk item in een eigen nieuwe kist in een rij bij waar hij begon. Grote aantallen gaan in porties die in zijn inventaris passen; heeft hij geen kist bij zich, dan craft hij er een. Aan het eind zegt hij wat niet lukte en waarom.
- Craften zoals jij: recepten uit je eigen receptenboek, met de muis in het raster leggen en het resultaat eruit shift-klikken. Kleine recepten in je inventaris, grotere op de dichtstbijzijnde werkbank (of hij zet er een neer).

## 0.4.2

Voor Minecraft 26.3 met Fabric API.

- Grote gebieden minen: tot 1024 blokken breed en 400 hoog (ook een grote MiniHUD-box of Litematica-selectie). De AI deelt het zelf op in stukken van hooguit 32 bij 32 en 16 hoog, werkt van boven naar beneden in een slangenpatroon zodat elk stuk naast het vorige ligt, en bekijkt per stuk het terrein en de beste beginplek. Opslag, repareren en gevaren regelt hij per stuk zoals altijd.
- Taalmodel: geeft de server een fout op `reasoning_effort`, dan vraagt hij het één keer opnieuw zonder. Een model dat alleen nadenkt en geen antwoord geeft, krijgt een duidelijke melding.

## 0.4.1

Voor Minecraft 26.3 met Fabric API.

- Jouw paden volgen waar het kan: komt geen van jouw wegen helemaal bij het doel, dan volgt de AI je weg zo ver die de goede kant op gaat (minstens 30% en 8 blokken dichterbij) en gaat hij pas daarna zelf verder. Een weg die de verkeerde kant op gaat, laat hij liggen.

## 0.4.0

Voor Minecraft 26.3 met Fabric API.

- Meekijken naar een plek: `@ai ik ga nu naar de xp farm voor mijn tools, kijk je mee`. De AI onthoudt de weg die je neemt (ook door een portal heen), ziet vanzelf dat je er bent als je even blijft staan (of zeg `@ai hier`), en kijkt wat je daar doet en wat het oplevert. Daarna kent hij de plek onder die naam, met je houding, kijkrichting, weg en waarvoor je er kwam. Raakt je gereedschap op, dan gaat hij daar repareren; heeft hij iets nodig dat een farm oplevert en staat het in geen kist, dan haalt hij het daar.
- Meekijken bij een klus: `@ai ik ga al het water in die minihud box weghalen`, `@ai ik ga die schematic bouwen`, `@ai ik ga dat minen`. Hij let op waar je begint, of je van boven naar beneden werkt, of je vliegt, welk gereedschap en welke blokken je gebruikt en hoe snel het gaat, en bewaart dat per soort klus. `@ai klaar` rondt af (of een paar minuten niets doen).
- Altijd meekijken: ook zonder aankondiging herkent hij klussen aan wat je doet (veel blokken in water zetten is water weghalen, veel breken is minen, veel neerzetten is bouwen) en leert hij jouw aanpak. Een aankondiging maakt het alleen preciezer.
- Nieuw: water (of lava) weghalen. `@ai haal het water weg in de minihud box`: laag voor laag van boven naar beneden elk waterblok dichtzetten (met het blok dat jij daarvoor gebruikt) en die laag weer weghakken.
- Het taalmodel kent je aanpak per klus en waarvoor je plekken gebruikt.


Voor Minecraft 26.3 met Fabric API.

- Shulkers zien: de AI kijkt in shulkerboxen in je inventaris en in kisten. Hij weet dus ook wat er in een shulker in een kist zit, en het taalmodel kent die inhoud.
- Uitmijnen en wegzetten in één opdracht: "mine dat gedeelte uit en zet het in de dichtstbijzijnde kist". Hij brengt alles naar de dichtstbijzijnde kist (binnen 48 blokken), zo veel mogelijk gesorteerd bij wat er al in zit.
- Geen kist in de buurt: heeft hij een shulker met ruimte bij zich, dan zet hij die neer, stopt alles erin en hakt hem weer op. Anders zet hij zelf een nieuwe kist (of barrel) neer en stopt het daarin.

## 0.3.4

Voor Minecraft 26.3 met Fabric API.

- Farms precies vastleggen: `@ai onthoud <naam>` bewaart nu ook je precieze plek (tot op een deel van een blok), je houding (staan, sneaken, kruipen, liggen, in een minecart of boot) en je kijkrichting.
- Zelf farms ontdekken: sta je een halve minuut op dezelfde plek en krijg je ineens veel xp (of veel van één item, zonder kist), dan snapt de AI dat dat een farm is. Hij onthoudt de plek, houding, kijkrichting en wat je deed (slaan, rechtsklikken of wachten), meldt het één keer, en een bekende plek wordt zekerder elke keer dat hij het weer ziet.
- Farms gebruiken: `@ai gebruik xp farm` (of `@ai gebruik xp farm 10 min`). Hij gaat erheen, gaat precies zo staan (stapt in de minecart als jij daar zat), kijkt dezelfde kant op en doet wat jij deed. Repareren in de xp-farm gebruikt die plek en kijkrichting ook. Het taalmodel kent je farms (stap `gebruik_farm`).

## 0.3.3

Voor Minecraft 26.3 met Fabric API.

- Zelf verbanden leggen tussen kisten: stop je iets in kist A en haal je binnen een half uur de bewerkte versie uit kist B in de buurt (bijvoorbeeld ruw ijzer erin en ijzeren staven eruit, zand en glas, rauw en gebakken vlees), dan snapt de AI dat A de invoer en B de uitvoer van een machine is. Hij kijkt welke ovens ernaast staan (smelter, hoogoven, roker), onthoudt het per server, en meldt een nieuw verband één keer in de chat. Hoe vaker hij het ziet, hoe zekerder.
- De machine zelf gebruiken: `@ai smelt 64 raw iron` (of in eigen woorden). Hij stopt het in de invoerkist, wacht even en haalt het resultaat uit de uitvoerkist. Het taalmodel kent de machines ook.

## 0.3.2

Voor Minecraft 26.3 met Fabric API.

- Jouw routes volgen: de mod leert uit je opnames op deze server elk blok waar je langskwam, waar je vandaan kwam en of je daar vloog. Moet de AI ergens heen (naar de nether portal, je opslag, de xp-farm), dan zoekt hij eerst de weg die jij vanuit die omgeving nam, waarbij een weg die jij vaker nam voorgaat. Die route volgt hij zoals jij: dezelfde trap, dezelfde brug, hetzelfde gat in de muur. Hij springt waar jij omhoog ging, vliegt waar jij vloog (vliegen gaat zelf aan), en loopt niet terug omhoog waar jij naar beneden viel. Kent hij geen route, of loopt hij vast, dan kiest hij zelf tussen lopen en vliegen.
- Routes worden geleerd met je stijl: bij het opstarten, na een opname en elk half uur, alleen als er nieuwe opnames zijn. Ze blijven op je pc, per server.

## 0.3.1

Voor Minecraft 26.3 met Fabric API.

- Eerst het terrein bekijken: voor het uitgraven verkent de AI het gebied en de rand eromheen. Hij kijkt wat erin zit (soorten blokken, lava, water, grind of zand, wat al lucht is) en hoeveel blokken hij bij zich heeft om lava dicht te maken. Ook zoekt hij de beste plek om te beginnen: naast het gebied op de hoogte van de bovenste laag, het dichtst bij jou. Is er geen plek om te staan, dan begint hij vliegend boven het gebied. Dat terreinverslag zie je bij het plan voordat je "ja" zegt, en het taalmodel krijgt het ook mee.
- Zelf kiezen tussen vliegen en lopen bij elke verplaatsing: hij vliegt als hij al vliegt, als het ver is (meer dan 8 blokken) of veel hoger of lager ligt (meer dan 3), en loopt dichtbij. Vindt hij lopend geen pad, dan vliegt hij alsnog. Bij het uitgraven vliegt hij naast een blok dat hij lopend niet kan bereiken.

## 0.3.0

Voor Minecraft 26.3 met Fabric API. De AI lost lastige situaties op zoals jij.

- Leren van jouw oplossingen: uit je opnames leert de mod wat jij doet als er lava of water vrijkomt bij het hakken (dichtmaken met een blok, weglopen of niets doen), met welk blok je dichtmaakt, en of je vallend grind of zand doorhakt of er een fakkel onder zet. Je ziet het op de webinterface bij je stijl.
- Minen met gevaren: komt er lava (of water, als jij dat ook dichtmaakt) vrij, dan zet hij er meteen een blok in, met jouw vaste blok (cobblestone, netherrack, ...). Een blok naast lava hakt hij alleen als hij blokken heeft om het dicht te maken. Ligt er grind of zand boven een blok en staat hij eronder, dan stapt hij eerst opzij. Hij hakt nog steeds niet het blok onder zich als hij dan diep valt.
- Meedenken: mislukt een stap, dan pauzeert hij niet meteen, maar vraagt hij het taalmodel wat jij in deze situatie zou doen. Het taalmodel krijgt de gevaren in de buurt (lava, water, grind, diepe val) en jouw geleerde oplossingen erbij. Met een goed idee gaat hij verder met de nieuwe aanpak en daarna de rest van de taak; anders pauzeert hij zoals vroeger. Gewoon werk wacht nooit op het taalmodel, alleen een vastgelopen stap.
- Het taalmodel kent bij elke opdracht de gevaren in de buurt en jouw oplossingen.

## 0.2.15

Voor Minecraft 26.3 met Fabric API.

- Repareren in de xp-farm: zeg één keer in je farm `@ai onthoud xp farm`. Raakt gereedschap met Mending bijna op (15% of minder), dan onderbreekt de AI zijn taak, gaat (vliegend) naar de farm, slaat de mobs met dat gereedschap in de hand tot het weer heel is, en gaat terug om verder te werken. Kan ook als opdracht: `@ai repareer`. Gereedschap zonder Mending meldt hij één keer.
- Volle inventaris: alles gaat gesorteerd naar de kisten. Elk item naar een kist waar het al in zit (de mod onthoudt wat er in je kisten zit als je ze opent), de rest naar de kist bij "opslag". Gereedschap en eten houdt hij bij zich. Daarna gaat hij terug. Kan ook als opdracht: `@ai ruim je inventaris op`.
- "Je nam het over" kwam veel te vaak, ook meteen na "verder" en onderweg. Nu telt alleen echte muisbeweging terwijl Minecraft de muis vastheeft en het venster actief is (minstens drie ticks bewegen, samen meer dan 30 pixels). Werk je in je browser of een ander venster, dan gaat hij gewoon door.
- Vliegen: tegen een muur of heuvel vliegt hij eroverheen in plaats van te blijven hangen.
- Uitgraven zegt erbij hoeveel blokken in het gebied al lucht waren, zodat "11 blokken gebroken" bij een box van 128 duidelijk is.

## 0.2.14

Voor Minecraft 26.3 met Fabric API.

- Dubbele sneltoetsen worden per menu geleerd: in het menu van een mod hoort een gedeelde toets bij die mod, en in een gewoon menu (inventaris, kist) bij de mods die daar werken. De webinterface zegt erbij in welk menu je de toets gebruikte, en de opname bewaart per toets het menu, zodat de AI leert welke functie een toets in welk menu heeft.

## 0.2.13

Voor Minecraft 26.3 met Fabric API.

- De AI zet vliegen zelf aan, zoals jij: met de sneltoets van Meteor Flight (die leest hij uit Meteor), of met de toets waarmee hij jou Flight zag aanzetten, of in creative door twee keer te springen. Je hoeft niet meer eerst zelf V in te drukken.
- Verplaatsen gaat standaard vliegend: "beweeg" en "ga naar" (verder dan een paar blokken) vliegen als vliegen kan, anders lopen. Bij uitgraven kiest hij zelf: naar een ver blok vliegt hij, bij het hakken zakt hij naar de grond als die vlak onder hem is (in de lucht hak je vijf keer zo traag).
- Vliegen houdt rekening met doorglijden: hij remt op tijd af, met creative-vliegen eerder dan met Meteor Flight, ook bij stijgen en dalen.
- Kan hij niet hoger (Nether-plafond) of niet lager (grond), dan stopt hij op de goede plek in plaats van te blijven hangen. Komt hij een tijd niet dichterbij, dan stopt hij ook.
- Sneltoetsen: veel mods delen toetsen. De mod laat nu alleen de functie zien die echt reageert: debugfuncties (zoals Reload Chunks op A) alleen als F3 ingedrukt is, en een modfunctie op een gewone speltoets (zoals Shift voor "Transfer on Hover") alleen in een menu. Dat geldt voor de webinterface en de opname.

## 0.2.12

Voor Minecraft 26.3 met Fabric API.

- Uitgraven gaat veel vlotter. De AI kiest steeds het blok dat hij van waar hij staat kan raken en waarvoor hij het minst hoeft te draaien (hoogste laag eerst), in plaats van een vaste volgorde waarvoor hij steeds moest lopen. Zit er onderweg een ander blok uit het gebied in zijn vizier, dan slaat hij dat meteen. Hij begint te slaan zodra het blok in beeld is, zonder eerst stil te staan om precies te mikken.
- Een blok dat hij wel kon zien maar via het dichtstbijzijnde punt niet raakte, telde als onbereikbaar ("1 overgeslagen"). Nu probeert hij ook de andere kanten van het blok.
- Vliegend vlak boven de grond zakt hij even om te staan, want in de lucht hak je vijf keer zo traag.
- Vliegen: dichtbij het doel draait hij niet meer om maar beweegt hij opzij of achteruit, en hij remt op tijd, zodat hij met de snelheid van Meteor Flight niet voorbij het doel schiet en heen en weer gaat.
- Lopen en vliegen gebeurt met sprint zodra hij rechtdoor gaat, zoals jij.

## 0.2.11

Voor Minecraft 26.3 met Fabric API.

Zelfde code als de JAR van 21:06 (die nog 0.2.0 heette), nu met een eigen nummer.

- De webinterface laat Meteor-modules en de laatste acties met mods (sneltoetsen, knoppen in mod-menu's, mod-schermen, modules aan en uit) nu altijd zien, ook als de opname uitstaat. Is Meteor er wel maar niet te lezen, dan staat dat er.
- Je stijl wordt nu ook geleerd na het stoppen van een opname, bij het verlaten van een wereld en elk half uur, niet alleen bij het opstarten.
- Zonder geopende wereld toont "Speler" geen oude waarden meer.
- Elke versie krijgt voortaan een eigen nummer en een eigen release. Oudere versies blijven staan, zodat er een versiegeschiedenis is.

## 0.2.10

Voor Minecraft 26.3 met Fabric API.

- Uitgraven bleef hangen ("4 gebroken") en liep weg van het gebied: hij zocht een plek "in de buurt" van een blok in plaats van een plek waar hij het echt kan raken, en bleef dan eindeloos hetzelfde pad lopen. Nu kiest hij een plek binnen bereik, stopt hij na een paar mislukte pogingen, en probeert hij overgeslagen blokken aan het eind nog één keer.

## 0.2.9

Voor Minecraft 26.3 met Fabric API.

- De opname zie en bedien je alleen nog in de webinterface; in het spel staat er geen aanduiding of chatbericht meer over.
- "Kijkt naar" werkt ook op afstand (tot 128 blokken) en tijdens vliegen, en toont ook wezens.
- Door een portaal gaan stopt de AI niet meer: een lopende taak gaat door, de opname loopt door, en het portaal komt vanzelf in het geheugen.
- De AI snapt vrije opdrachten beter: het taalmodel krijgt voorbeelden van gewone spreektaal, en als een plan niet klopt vraagt de mod het één keer opnieuw met de reden erbij.

## 0.2.8

Voor Minecraft 26.3 met Fabric API.

- De webinterface liet de opname altijd als "uit" zien (en geen Meteor-modules), ook als hij in het spel aanstond. Opgelost.

## 0.2.7

Voor Minecraft 26.3 met Fabric API.

- De AI pauzeerde direct na elke opdracht met "Je nam het over": de muis springt naar het midden als de chat sluit en dat telde als jouw beweging. Na het sluiten van een menu en bij het (her)starten telt muisbeweging nu een seconde niet.
- "Ga naar" terwijl je vliegt, vliegt rechtstreeks in plaats van een pad over de grond te zoeken (dat mislukte boven lava in de Nether).

## 0.2.6

Voor Minecraft 26.3 met Fabric API.

- Vliegen en verplaatsen: "zet met V flight aan en vlieg 20 blokken naar het noorden en 3 omhoog" werkt. De AI drukt een sneltoets van een mod in zoals jij (via het toetsenbord van Minecraft, dus Meteor ziet hem), vliegt met vooruit, springen en sneaken, en loopt als hij niet vliegt. Het taalmodel weet of je vliegt en welke Meteor-modules aanstaan.
- Taalmodel-server vinden werkt beter: virtuele netwerkkaarten (WSL, Hyper-V, VPN) worden overgeslagen, 192.168-netwerken eerst, ook een zelf ingevuld adres valt terug op zoeken, en een gevonden server wordt onthouden. "Verbinding testen" blijft niet meer hangen.

## 0.2.5

Voor Minecraft 26.3 met Fabric API.

- Gebied uitgraven uit een MiniHUD-box of een Litematica-selectie: `@ai mine het gebied in de minihud box uit` of `@ai graaf de litematica selectie uit`. Zo'n opdracht werkt direct, ook zonder taalmodel, en vraagt eerst om bevestiging (`@ai ja`). Het taalmodel kent de box en de selectie ook.

## 0.2.4

Voor Minecraft 26.3 met Fabric API.

- Vindt naast Ollama ook llama.cpp (poort 8080) en LM Studio (poort 1234) in je thuisnetwerk. Modelnamen van llama.cpp (`.gguf`) worden herkend. Uitleg in docs/TAALMODEL.md.

## 0.2.3

Voor Minecraft 26.3 met Fabric API.

- Eerste stap van fase 5: de mod leert jouw stijl uit je opnames (hoe snel en precies je draait, hoe vaak je sprint) en de AI draait en loopt daarna zoals jij. Gebeurt vanzelf als er nieuwe opnames zijn, in een paar seconden, zonder GPU. `@ai stijl` laat zien wat hij geleerd heeft, `@ai stijl leren` doet het meteen; ook op de webinterface.

## 0.2.2

Voor Minecraft 26.3 met Fabric API.

- Zoekt Ollama in je thuisnetwerk als hij niet op `localhost` of `ms-s1` draait, en een gids voor het opzetten op de MS-S1 Max.

## 0.2.1

Voor Minecraft 26.3 met Fabric API.

- Werkt zonder instellen met Ollama: standaard `localhost:11434`, en als daar niets draait `ms-s1:11434`. Zonder ingevuld model kiest de mod zelf het beste geïnstalleerde model (Qwen 4 eerst).
- `@ai model installeren` of de knop op de webinterface laat Ollama het aanbevolen model `qwen4:35b-a3b` downloaden, met voortgang.
- Denkende modellen krijgen `reasoning_effort: low`, zodat een plan snel komt; `<think>`-tekst wordt genegeerd.
- Elke wijziging die nog niet in main staat, verschijnt meteen als testversie (pre-release) bij Releases.

## 0.2.0

Voor Minecraft 26.3 met Fabric API.

- Webinterface: druk F12 in het spel (of typ `@ai web`) en je browser opent een pagina op je eigen pc. Daar zie je wat de AI doet, zijn plan en stappen, je levens, positie en activiteit, de opname, het geheugen (plekken en kisten) en je opnames. Je kunt er opdrachten geven, met de AI praten, plannen bevestigen, pauzeren, stoppen, de opname aan of uit zetten en de instellingen van het taalmodel en de opnamemap aanpassen. Shift + F12 kopieert de link.
- De opname ziet nu interactie met elke mod, niet alleen Meteor: bij een toets staat welke toetsfunctie van welke mod erop zit, bij een klik in een menu welke knop (met tekst en mod) onder de muis zat, bij een scherm van welke mod het is, en als een mod zijn instellingen opslaat staat welk bestand en hoe je dat waarschijnlijk deed.
- De webinterface toont de laatste acties met mods.

## 0.1.1

Voor Minecraft 26.3 met Fabric API. Nog niet uitgebreid in het spel getest.

- Meteor-modules worden opgenomen: welke module aan of uit ging en hoe (sneltoets, klik in het Meteor-menu of een commando zoals `.toggle flight`).
- Alle ruwe toetsaanslagen en muisklikken worden opgenomen, ook toetsen zonder Minecraft-functie. Niet tijdens typen in chat, bord of boek.
- Eigen commando's worden opgenomen (client-commando's volledig, `/`-commando's alleen het eerste woord). Gewone chat nooit.
- Hakken tijdens vliegen krijgt het label "hakken" met "vliegend" erbij.
- Nieuwe instelling `opnameMap` om opnames op een andere schijf te zetten.
- Duidelijk in beeld of de opname loopt; bij elke nieuwe wereld start hij weer vanzelf.

## 0.1.0

Eerste versie: achtergrondopname met labels, geheugen per server, opdrachten via `@ai` en een lokaal taalmodel, virtuele toetsen en muis (lopen, graven, bomen hakken, kisten, eten), doorspelen op de achtergrond en een lokale koppeling voor een extern programma.
