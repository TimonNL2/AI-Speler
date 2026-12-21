# AI-speler · actuele overdracht

Het bovenste bericht is het meest recente.

## 2026-12-21 · KLAAR · Eerste versie 0.1.0

- **Door** Claude
- **Doel en stand** Losse mod naast (niet gekoppeld aan) AutoPilot, volgens het plan "AI-speler-mod voor Minecraft". Fase 0 tot en met 3: skelet, achtergrondopname met labels, geheugen per server, opdrachten via `@ai` en het taalmodel. Daarbovenop eigen vaardigheden (lopen met padzoeken, graven, hakken, kisten, eten) die het spel alleen via virtuele toetsen en muis bedienen, doorspelen terwijl Minecraft op de achtergrond staat, en een lokale koppeling voor een extern programma.
- **Controle** `java Build.java` met JDK 25: 12 mixin-doelen gevonden, 70 controles geslaagd. **Nog niet in het spel getest**: zie [docs/TESTEN.md](docs/TESTEN.md).
- **Bekende grenzen** Padzoeken breekt en plaatst geen blokken (geen tunnels of torens). Bomen hakken bereikt alleen stammen tot ongeveer zes blokken hoog. Bouwen met Litematica en MiniHUD (fase 4), stijl leren (fase 5) en spraak (fase 6) volgen.
- **Volgende stap** Testprotocol in het spel doorlopen, opnamegrootte per uur meten, daarna fase 4.
