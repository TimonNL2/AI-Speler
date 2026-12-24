# Leren van video's en gewoon praten

## Een video laten zien

1. Open de webpagina van de bot en sleep je opname in het vak "Leren".
2. Zet er in gewone taal bij wat er te zien is, bijvoorbeeld "dit is mijn slime farm, hier moet je afk staan met de deuren dicht".
3. De bot zegt terug wat hij geleerd heeft en wat hij nog niet weet. Klopt iets niet, typ dan de verbetering erbij.

De les krijgt een naam. Daarna kun je hem noemen in een zin ("ga afk bij de slime farm").

- Zet MiniHUD aan tijdens het opnemen (coördinaten en kijkrichting linksboven). Daar leest de pagina de plek uit. Zonder MiniHUD moet het taalmodel het uit het beeld halen, en dat gaat minder goed.
- De video blijft in de browser. Alleen een paar beelden en de gelezen plekken gaan naar de mod en naar jouw eigen taalmodel.
- Staat de video op een andere pc dan de bot: vink onder instellingen "Deze pagina ook openen op mijn andere pc's thuis" aan. Dat staat standaard uit.
- Een `.litematic` kun je op dezelfde plek neerzetten; die komt in de map met schematics.

## Gewoon praten

Meerdere opdrachten in een bericht mag. Iets kan nu, erna (wachtrij) of in plaats van wat loopt. Wat opzij gaat, komt daarna vanzelf terug, ook na opnieuw opstarten. "Hoe ver ben je" geeft de stand. Alleen een los kort commando ("stop", "pauze", "ja") werkt direct; een langere zin met "stop" erin gaat altijd naar het taalmodel.

De bot legt zelf geen verbanden meer tussen kisten en farms. Aanzetten kan met `@ai zelf verbanden aan`.

"Blijf af van ..." wordt een verboden gebied met een straal. De bot pakt daar niets uit kisten.

## Hoe het werkt

| Onderdeel | Rol |
| --- | --- |
| `web/lezer.js` | Leest de MiniHUD-tekst uit de pixels. |
| `web/leren.js` | Kiest beelden, stuurt ze op, toont de lessen. |
| `VideoLes` | Vindt de plekken waar je stilstond, stelt de vragen aan het model en keurt het antwoord. Wat niet klopt wordt een vraag aan jou. |
| `Dichtbij` | Zoekt bij het uitvoeren het echte blok bij de geleerde plek. |
| `Gesprek`, `Wachtrij` | Bericht naar handelingen, en de volgorde daarvan. |

Een les in een andere dimensie dan waar de bot is, geeft "ken geen plek".

## Testen op het echte taalmodel

Na `java Build.java`, met `<adres>` het adres van je taalmodel:

```
java -Dadres=<adres>/v1 tools/proef/ProefStart.java gesprek
java -Dadres=<adres>/v1 tools/proef/ProefStart.java video "<bestand>" "<uitleg>"
```

`-Dalleen=1` test alleen het lezen van de video, `-Dbeter="..."` ook een verbetering. Zet uitvoer en video's niet in Git.
