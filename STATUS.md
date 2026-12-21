# AI-speler · actuele overdracht

Het bovenste bericht is het meest recente.

## 2026-12-21 · KLAAR · 0.2.0 webinterface en alle mods in de opname

- **Door** Claude
- **Aanleiding** Timon wil processen kunnen volgen en met de AI praten via een webinterface, en de opname moet interactie met al zijn mods zien, niet alleen Meteor.
- **Wat veranderde** `Bridge` serveert `assets/aispeler/web` (index.html, app.js, style.css) en `/api/toestand` + `/api/actie` (Origin moet het eigen adres zijn, sleutel uit de link achter `#`, CSP). `AiSpeler.web()` vult gesprek, plan, opname, geheugen, opnames en instellingen; `webAction()` voert acties uit. F12 / `@ai web` opent de pagina. Opname: `toets.functies` (alle KeyMappings op die toets met mod), `muisknop.element` (widget onder de muis met tekst en mod), `scherm.mod`/`titel`, nieuw `modinstelling` (configmap elke 5 s gescand, alleen bestandsnamen). Laatste mod-acties in de webinterface. Ollama werkt zonder instellen (`Config.OLLAMA`, terugval `MS_S1`, dan zoeken in het /24-thuisnetwerk naar poorten 11434/8080/1234 met controle op `/v1/models` (Timons server blijkt llama.cpp op poort 8080), `Planner.pick` kiest uit `PREFERRED`, `@ai model installeren` via `/api/pull`). Fase 5 begin: `Style` leert uit opnames (alleen ticks van jou, muis gevangen, geen scherm) per bakje resterende hoek de draaiverhouding, spreiding, max stap, zijwaartse afwijking, sprint- en springgedrag; `Skills.turn` en lopen gebruiken het; automatisch bij nieuwe opnames, `@ai stijl (leren)`, knop op de webinterface. Workflow maakt bij push naar `claude/**` een pre-release v<versie> (vervangen bij elke push) en bij main de echte release.
- **Controle** 15 mixin-doelen, 105 controles geslaagd (nieuw: llama.cpp-modelnamen, server vinden op de juiste poort, stijl leren uit een nagebootste opname, modelkeuze, Ollama in het netwerk vinden, Ollama-download met voortgang, `<think>` negeren, webpagina zonder sleutel met CSP, `/api` alleen met eigen Origin en sleutel, mod-toewijzing van toetsen en configbestanden, configscan zonder eigen bestanden). Pagina met nagebootste toestand in Chromium bekeken (breed en smal), geen scriptfouten. **In het spel nog te controleren**: of draaien met geleerde stijl natuurlijk oogt, F12 opent de browser, acties vanaf de pagina, `element` bij klikken in menu's van Meteor/Litematica/MiniHUD (eigen GUI's tonen soms alleen de klassenaam), toetsfuncties van mods die geen gewone Minecraft-toetsen gebruiken (malilib, Meteor-modulebinds verschijnen dan alleen als ruwe toets).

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
