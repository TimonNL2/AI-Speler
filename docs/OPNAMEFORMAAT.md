# Opnameformaat (versie 1)

Opnames staan in `aispeler/opnames/<server>/<sessie>/deel-NNNN.ndjson.gz`: gzip met één JSON-object per regel, een nieuw deel per minuut. Ieder deel begint met de `kop`. `ns` is de tijd in nanoseconden sinds het begin van de sessie, `n` het ticknummer. Getallen worden niet afgerond. `ai: true` (of bit 2048 in `f`) betekent dat de AI op dat moment speelde; die stukken horen niet bij jouw speelstijl.

| `t` | Wanneer | Velden |
| --- | --- | --- |
| `kop` | Begin van ieder deel | `versie`, `server` (anonieme sleutel), `soort` (singleplayer, multiplayer, realms), `mod`, `start` |
| `instellingen` | Begin sessie | `mods` (geladen mods), `modulesActief`, `gevoeligheid`, `fov`, `fovEffect`, `muisXOmgekeerd`, `muisYOmgekeerd`, `sneakWissel`, `sprintWissel`, `autoSprong`, `vloeiendeCamera`, `toetsen` (naam → binding), `venster`, `mods` |
| `tik` | Elke tick | `k` toetsbits (0 vooruit, 1 achteruit, 2 links, 3 rechts, 4 springen, 5 sneak, 6 sprint, 7 aanval, 8 gebruik, 9 blok kiezen, 10 gooien, 11 wissel hand, 12 inventaris), `mx`/`my` cursorbeweging in pixels, `ms` muismonsters per frame `[ns, dx, dy]`, `yaw`, `pitch`, `pos`, `v`, `slot`, `f` vlaggen (1 grond, 2 elytra, 4 vliegen, 8 sprint, 16 sneak, 32 water, 64 lava, 128 item gebruiken, 256 zwemmen, 512 scherm open, 1024 muis gevangen, 2048 AI, 4096 vliegmodule zoals Meteor Flight), `doel` als het blok of wezen in je vizier verandert (`"b x y z kant blok"` of `"e soort"`) |
| `toets` | Iedere toetsaanslag, ook toetsen zonder Minecraft-functie (sneltoetsen van Meteor). Niet tijdens typen in chat, bord of boek | `toets` (bijvoorbeeld `key.keyboard.f`), `code` (GLFW), `actie` (`in`/`uit`), `mods`, `scherm`, `functies` bij indrukken: elke toetsfunctie op die toets (`naam`, `label`, `mod`), van Minecraft en van alle mods |
| `muisknop` | Iedere muisklik | `knop` (0 links, 1 rechts, 2 midden), `actie`, `mods`, `scherm`, `cursor`, `element` bij indrukken in een scherm: de knop of lijst onder de muis (`soort`, `tekst`, `mod`) |
| `commando` | Je eigen commando | `tekst`: client-commando's (`.`, `#`) volledig, `/`-commando's alleen het eerste woord |
| `module` | Een module van Meteor gaat aan of uit | `naam` (bijvoorbeeld `flight`), `aan`, `hoe`: `sneltoets key.keyboard.f`, `klik in <scherm>`, `toets ... in <scherm>`, `commando .toggle flight` of `onbekend` als er de laatste seconde geen invoer was |
| `kubus` | Elke 5 ticks | `o` voeten, `r` straal (4), `p` palet, `d` base64 met één byte per blok in x-, z-, y-volgorde, `lava`, `water` |
| `status` | Elke seconde | `leven`, `honger`, `verzadiging`, `lucht`, `xp`, `pantser`, `elytra` (resterende duurzaamheid), `vliegt`, `vijanden` binnen 16 blokken, `valhoogte`, `dimensie`, `label`, `modules` (actieve Meteor-modules) |
| `slaan` | Begin van een blok breken | `pos`, `kant`, `blok`, `item` |
| `breek` | Blok gebroken | `pos`, `blok`, `item` |
| `gebruik` | Rechtsklik op een blok | `pos`, `kant`, `hand`, `item`, `blok`, `gelukt` |
| `plaats` | Blok geplaatst (gemeten 3 ticks na `gebruik`) | `pos`, `blok`, `item` |
| `gebruik_item` | Rechtsklik in de lucht (eten, raket) | `hand`, `item`, `gelukt` |
| `aanval` | Wezen geslagen | `doel` (alleen het soort), `pos` |
| `klik` | Klik in een menu | `menu`, `slot`, `knop`, `soort` (PICKUP, QUICK_MOVE, SWAP, ...), `item` |
| `inventaris` | Bij verandering | `slots`: `[slot, item, aantal, schade]` |
| `scherm` | Ander scherm | `naam`, `mod` (van welke mod het scherm is), `titel` |
| `modinstelling` | Een mod slaat zijn instellingen op (bestand in de configmap verandert, elke 5 seconden gekeken) | `bestand` (pad in `config/`), `mod`, `nieuw`, `hoe` (laatste invoer in de 10 seconden ervoor of `onbekend`), `ai`. Alleen de bestandsnaam, nooit de inhoud |
| `menu` | Inhoud van een open kist of ander menu verandert | `menu`, `soort`, `inhoud`: `[slot, item, aantal]` |
| `label` | Einde van een stuk met dezelfde activiteit | `van`, `tot` (ticks), `activiteit`, `bron` (`regels`), `vliegend` (de speler vloog in dat stuk) |
| `opdracht` | Je eigen `@ai`-opdracht | `tekst`, `via` (chat of extern) |
| `dimensie`, `portaal` | Wissel van dimensie | `naar`, `van` |
| `einde` | Einde sessie | `reden` |

Een uur opname is ongeveer 10 tot 15 MB gecomprimeerd (nagebootst met realistische hoeveelheden; echte opnames comprimeren meestal iets beter). Met `opnameMap` in de instellingen zet je ze op een andere schijf. De grens per server staat in `maxOpnameMbPerServer`; bij overschrijding verdwijnen de oudste sessies.
