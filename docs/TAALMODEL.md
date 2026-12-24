# Het taalmodel

De AI-speler denkt met een taalmodel op een server in je thuisnetwerk. Hij werkt met elke server met een OpenAI-API: **llama.cpp** (`llama-server`, poort 8080), **Ollama** (poort 11434) en **LM Studio** (poort 1234).

**Je hoeft niets in te stellen.** De mod zoekt de server zelf: eerst op je game-pc, dan op `ms-s1`, en anders in je hele thuisnetwerk op die drie poorten. Daarna kiest hij zelf het beste model dat de server heeft (Qwen eerst). Op de webinterface (F12) zie je bij *Instellingen* met welke server en welk model hij verbonden is.

## Draai je al llama.cpp?

Dan ben je klaar. Start `llama-server` met `--host 0.0.0.0`, zodat andere pc's erbij kunnen (bijvoorbeeld `llama-server -m model.gguf --host 0.0.0.0 --port 8080 --jinja`). Een Qwen3-model werkt goed; Qwen3-Coder is ook prima, al is een gewoon instructiemodel van dezelfde grootte iets beter in plannen. `@ai model installeren` werkt alleen met Ollama; bij llama.cpp kies je het model door de server met een ander `.gguf`-bestand te starten.

## Liever Ollama?

Hieronder staat hoe je Ollama op de Minisforum MS-S1 Max zet.

### 1. Videogeheugen

Zet in het BIOS van de MS-S1 Max het geheugen voor de GPU (UMA / iGPU memory) op 64 GB, als dat nog niet zo is.

### 2. Ollama installeren

Download Ollama via [ollama.com/download](https://ollama.com/download) en installeer het.

### 3. Ollama open zetten voor je netwerk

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

### 4. Controleren

Open op je game-pc in de browser `http://ms-s1:11434` (of `http://<ip-van-de-ms-s1>:11434`). Daar moet *Ollama is running* staan.

### 5. Model installeren

Dit kan op twee manieren:
- In Minecraft: typ `@ai model installeren`, of druk op F12 en klik op *Aanbevolen model installeren*. De MS-S1 downloadt dan `qwen4:35b-a3b` (37 GB). De voortgang zie je in de chat en op de webinterface.
- Op de MS-S1 zelf: `ollama pull qwen4:35b-a3b`.

Klaar.

## Lukt het niet?

- Op de webinterface (F12) staat bij *Instellingen* met welk adres de mod verbonden is. Klik op *Verbinding testen*.
- Vindt de mod je server niet, vul dan bij *Adres taalmodel* het IP-adres in, bijvoorbeeld `192.168.1.20:8080` (llama.cpp) of `192.168.1.20:11434` (Ollama), en klik op *Opslaan*. Het IP-adres zie je op de server met `ipconfig` (Windows) of `ip a` (Linux). Geef de server in je router een vast IP-adres, dan blijft dat zo.

Typ daarna in Minecraft bijvoorbeeld `@ai hak 3 stacks hout`.
