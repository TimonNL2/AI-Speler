# Lokale koppeling voor een extern programma

Een programma op dezelfde pc kan de AI-speler aansturen. Het ziet wat de speler ziet en stuurt dezelfde virtuele toetsen en muis als de AI zelf. Handig om het brein buiten Minecraft te laten draaien, bijvoorbeeld in Python met het taalmodel of het stijlmodel.

Bij het starten schrijft de mod `config/timon-aispeler/koppeling.json` met `adres` (`http://127.0.0.1:8790` tot `8799`) en een nieuwe `sleutel`. Stuur die mee als `Authorization: Bearer <sleutel>`. De koppeling accepteert alleen verbindingen vanaf de eigen pc en weigert verzoeken uit een browser. Een voorbeeld staat in [extern/aispeler.py](../extern/aispeler.py).

| Verzoek | Doet |
| --- | --- |
| `GET /toestand` | Positie, snelheid, kijkhoek, op de grond, elytra, leven, honger, lucht, geselecteerd slot, inventaris, het blok in het vizier, open scherm en menu-inhoud, status van de AI, opname en activiteit. Tien keer per seconde bijgewerkt. |
| `POST /invoer` | `{"toetsen":{"VOORUIT":true,"SPRINT":true},"muis":[dx,dy],"tik":["GEBRUIK"],"hotbar":2,"duur":40}`. Ook `klik_slot` (index in het open menu) met `shift`, en `sluit_menu`. |
| `POST /opdracht` | `{"tekst":"hak 64 stammen"}`, een losse opdracht; loopt er al iets, dan blijft de snelle herkenning voorgaan. Met `"via":"gesprek"` erbij precies zoals `@ai` in de chat: meerdere dingen in één zin, bijsturen en de wachtrij. |
| `POST /plan` | Een plan met dezelfde bouwstenen als het taalmodel, bijvoorbeeld `{"uitleg":"hout","stappen":[{"actie":"hak_bomen","aantal":64}]}`. |
| `POST /pauze`, `/verder`, `/stop` | Spreekt voor zich. |

Toetsnamen: `VOORUIT ACHTERUIT LINKS RECHTS SPRING SNEAK SPRINT AANVAL GEBRUIK GOOI WISSEL_HAND INVENTARIS`. De muis werkt in pixels met jouw gevoeligheid; positief is naar rechts en naar beneden kijken.

## Webinterface

Dezelfde koppeling serveert de webinterface op `/` (F12 in het spel). De link zet de sleutel achter `#`, zodat die nooit naar een server of in de browsergeschiedenis van een website gaat. De pagina gebruikt `GET /api/toestand` (de toestand hierboven plus gesprek, plan, opname, geheugen, opnames en instellingen) en `POST /api/actie` met bijvoorbeeld `{"actie":"opdracht","tekst":"hak 20 eiken"}`. Andere acties: `ja`, `nee`, `pauze`, `verder`, `overslaan`, `stop`, `status`, `opname_aan`, `opname_uit`, `opname_weg`, `vergeet`, `server_toestaan`, `server_weigeren`, `hoeken_wissen`, `instellingen`, `test_model`. `/api/*` werkt alleen vanaf de eigen pagina (Origin moet het eigen adres zijn) en met de sleutel; andere websites kunnen de pagina niet aanroepen.

## Veiligheid

- Ingedrukte toetsen worden na `duur` ticks (standaard 40, dus 2 seconden) zonder nieuwe invoer losgelaten. Valt het programma weg, dan blijft de speler niet doorlopen.
- Jouw eigen invoer wint: zodra je zelf een toets of muisknop indrukt of je muis beweegt, stopt de externe besturing.
- Bij weinig levens of lava weigert de mod invoer.
- Alleen op singleplayer of servers die je met `@ai server toestaan` hebt vrijgegeven.
- Terwijl de AI zelf een plan uitvoert, weigert `/invoer`. Pauzeer of stop het plan eerst.
