# Ollama op de MS-S1 Max zetten

De AI-speler denkt met een taalmodel in Ollama. Dat draait het fijnst op de Minisforum MS-S1 Max, zodat je game-pc vrij blijft. De mod zoekt Ollama zelf: eerst op de game-pc, dan op `ms-s1`, en anders in je thuisnetwerk. Je hoeft in Minecraft dus niets in te vullen.

## 1. Videogeheugen

Zet in het BIOS van de MS-S1 Max het geheugen voor de GPU (UMA / iGPU memory) op 64 GB, als dat nog niet zo is.

## 2. Ollama installeren

Download Ollama via [ollama.com/download](https://ollama.com/download) en installeer het.

## 3. Ollama open zetten voor je netwerk

Standaard luistert Ollama alleen naar de MS-S1 zelf. Zet `OLLAMA_HOST` op `0.0.0.0`.

**Windows**
1. Sluit Ollama (rechtsklik op het lama-icoon rechtsonder en kies *Quit*).
2. Zoek in Start naar *Omgevingsvariabelen* en open *De systeemomgevingsvariabelen bewerken*. Klik op *Omgevingsvariabelen…*.
3. Klik bij *Gebruikersvariabelen* op *Nieuw*. Naam: `OLLAMA_HOST`, waarde: `0.0.0.0`. Klik op OK.
4. Start Ollama opnieuw.
5. Firewall: open PowerShell als administrator en voer dit uit:
   ```powershell
   New-NetFirewallRule -DisplayName "Ollama" -Direction Inbound -Protocol TCP -LocalPort 11434 -Action Allow -Profile Private
   ```
   Zorg dat je thuisnetwerk in Windows als *Privé* staat.

**Linux**
```bash
sudo systemctl edit ollama
# voeg toe:
# [Service]
# Environment="OLLAMA_HOST=0.0.0.0"
sudo systemctl restart ollama
sudo ufw allow from 192.168.0.0/16 to any port 11434 proto tcp   # alleen als ufw aanstaat
```

## 4. Controleren

Open op je game-pc in de browser `http://ms-s1:11434` (of `http://<ip-van-de-ms-s1>:11434`). Daar moet *Ollama is running* staan.

## 5. Model installeren

Dit kan op twee manieren:
- In Minecraft: typ `@ai model installeren`, of druk op F12 en klik op *Aanbevolen model installeren*. De MS-S1 downloadt dan `qwen4:35b-a3b` (37 GB). De voortgang zie je in de chat en op de webinterface.
- Op de MS-S1 zelf: `ollama pull qwen4:35b-a3b`.

Klaar. Typ in Minecraft bijvoorbeeld `@ai hak 3 stacks hout`.

## Lukt het niet?

- Op de webinterface (F12) staat bij *Instellingen* met welk adres de mod verbonden is. Klik op *Verbinding testen*.
- Vindt de mod de MS-S1 niet, vul dan bij *Adres taalmodel* het IP-adres in, bijvoorbeeld `192.168.1.20:11434`, en klik op *Opslaan*. Het IP-adres zie je op de MS-S1 met `ipconfig` (Windows) of `ip a` (Linux). Geef de MS-S1 in je router een vast IP-adres, dan blijft dat zo.
