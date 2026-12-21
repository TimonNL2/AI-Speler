# Testen

## Automatisch

`java Build.java` controleert dat alle mixin-doelen in Minecraft 26.3 bestaan en draait 70 controles zonder Minecraft: labels, kubuscodering, plancontrole (ook kwaadaardige of onzinnige plannen), geheugen opslaan en teruglezen, padzoeken (muur, trap, lava, diepe val, hoeken), instellingen, opnamebestanden en weggooien, de lokale koppeling (sleutel, browser geweigerd, invoer) en een nep-taalmodel met de OpenAI-API.

## In het spel (nog te doen)

Test in een aparte singleplayerwereld.

1. **Laden.** Minecraft start met AI-speler naast Fabric API. Linksboven staat een rood blokje met "opname • stil".
2. **Opname.** Speel 10 minuten: hak, graaf, vlieg met elytra, bouw, sorteer een kist. Sluit af en draai `python extern/opname_lezen.py <minecraft>/aispeler/opnames`. Verwacht: labels kloppen grofweg, breek- en plaatsgebeurtenissen zijn er, grootte per uur noteren.
3. **Shift + F6** gooit de laatste minuten weg; F6 zet de opname uit en weer aan.
4. **Geheugen.** `@ai onthoud basis`, open een kist, herstart Minecraft, `@ai plekken` en `@ai status`.
5. **Taalmodel.** Vul het adres in, `@ai hak 16 stammen`. Verwacht: plan in de chat, daarna loopt en hakt hij.
6. **Overnemen.** Beweeg tijdens een taak je muis of druk W: hij pauzeert. `@ai verder` gaat door. F10 stopt alles.
7. **Achtergrond.** Start `@ai hak 32 stammen` en klik naar een ander venster. Verwacht: Minecraft pauzeert niet, hij blijft hakken en draaien; typen in het andere venster stopt hem niet.
8. **Graven.** Wijs met `@ai hoek` twee hoeken aan (bijvoorbeeld 5×5×3), `@ai graaf de markering uit`, `@ai ja`. Verwacht: laag voor laag van boven naar beneden, drops opgepakt.
9. **Kisten.** `@ai onthoud opslag` bij een kist en open hem. Vul je inventaris tijdens graven: hij brengt spullen weg en komt terug.
10. **Gevaar.** Graaf naast lava: dat blok slaat hij over. Lage levens: noodstop.
11. **Koppeling.** `python extern/aispeler.py toestand` en `python extern/aispeler.py rondkijken`.
12. **Server.** Op een multiplayerserver: AI-opdrachten staan uit tot `@ai server toestaan`.
