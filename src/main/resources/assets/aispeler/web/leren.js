"use strict";
// Leren van een video. De browser speelt de video af (de mod kan dat niet), leest per beeld de MiniHUD-regels met lezer.js en
// kiest de beelden waarop iets verandert. Alleen die gaan naar de mod; de video zelf blijft op jouw pc.
(() => {
  const MAX_BEELDEN = 24, PER_SECONDE = 2, MAX_STAPPEN = 260, BREED = 1024;
  let bestand = null, bezig = false, stand = "";

  const isVideo = (f) => f.type.startsWith("video/") || /\.(mp4|mkv|webm|mov|m4v)$/i.test(f.name);
  const isSchematic = (f) => /\.litematic$/i.test(f.name);

  function kies(f) {
    bestand = f;
    $("video-naam").textContent = f ? f.name : "Sleep een video hierheen";
    $("video-vak").classList.toggle("gekozen", !!f);
    knop();
  }
  function knop() { $("les-knop").disabled = !bestand || bezig; }
  function meld(tekst, deel) {
    stand = tekst; $("les-stand").textContent = tekst;
    $("les-balk").hidden = deel === undefined;
    if (deel !== undefined) $("les-balk").firstElementChild.style.width = Math.round(deel * 100) + "%";
  }

  const wacht = (doel, goed, ms) => new Promise((ok, nee) => {
    const klaar = (f, x) => { clearTimeout(t); doel.removeEventListener(goed, a); doel.removeEventListener("error", b); f(x); };
    const a = () => klaar(ok), b = () => klaar(nee, new Error("Je browser kan deze video niet afspelen. Probeer Chrome of Edge, of zet hem om naar mp4 (H.264)."));
    const t = setTimeout(() => klaar(nee, new Error("De video reageert niet.")), ms);
    doel.addEventListener(goed, a); doel.addEventListener("error", b);
  });

  // Hoeveel er in beeld verandert ten opzichte van het vorige beeld (0 tot 1), op een klein plaatje.
  function verschil(a, b) {
    if (!a) return 1;
    let s = 0; for (let i = 0; i < a.length; i += 4) s += Math.abs(a[i] - b[i]) + Math.abs(a[i + 1] - b[i + 1]) + Math.abs(a[i + 2] - b[i + 2]);
    return s / (a.length / 4) / 765;
  }
  // Beelden zo verdeeld dat waar veel gebeurt er meer staan, en een stilstaand stuk er toch ook een paar krijgt.
  function verdeel(ver, max) {
    const n = ver.length; if (n <= max) return ver.map((_, i) => i);
    const gemiddeld = ver.reduce((a, b) => a + b, 0) / n || 1, som = []; let t = 0;
    for (const v of ver) som.push(t += v / gemiddeld + 0.6);
    const uit = new Set([0, n - 1]);
    for (let k = 1; k < max - 1; k++) { const doel = (t * k) / (max - 1); uit.add(Math.min(n - 1, som.findIndex((x) => x >= doel))); }
    return [...uit].sort((a, b) => a - b);
  }

  async function bekijk(f, voortgang) {
    const video = document.createElement("video"), url = URL.createObjectURL(f);
    video.muted = true; video.preload = "auto"; video.playsInline = true;
    try {
      const geladen = wacht(video, "loadeddata", 30000); video.src = url; await geladen;
      let duur = video.duration;
      if (!isFinite(duur)) { const e = wacht(video, "seeked", 20000); video.currentTime = 1e6; await e; duur = video.currentTime; }
      const W = video.videoWidth, H = video.videoHeight;
      if (!W || !H) throw new Error("In dit bestand zit geen beeld.");
      const aantal = Math.max(1, Math.min(MAX_STAPPEN, Math.floor(duur * PER_SECONDE) + 1)), stap = aantal > 1 ? (duur - 0.05) / (aantal - 1) : 0;
      const hoekW = Math.round(W * 0.3), hoekH = Math.round(H * 0.24);
      const hoek = new OffscreenCanvas(hoekW, hoekH).getContext("2d", { willReadFrequently: true });
      const klein = new OffscreenCanvas(64, 36).getContext("2d", { willReadFrequently: true });
      const schaal = Math.min(1, BREED / W), gw = Math.round(W * schaal), gh = Math.round(H * schaal);
      const groot = new OffscreenCanvas(gw, gh);
      const naar = async (t) => { if (Math.abs(video.currentTime - t) < 0.001) return; const s = wacht(video, "seeked", 20000); video.currentTime = t; await s; };

      const spoor = [], ver = [], tijden = []; const eerder = []; let vorig = null, p = null, gezocht = 0;
      for (let i = 0; i < aantal; i++) {
        const t = i * stap; await naar(t); tijden.push(t);
        klein.drawImage(video, 0, 0, 64, 36); const nu = klein.getImageData(0, 0, 64, 36).data; ver.push(verschil(vorig, nu)); vorig = nu;
        hoek.drawImage(video, 0, 0, hoekW, hoekH, 0, 0, hoekW, hoekH);
        const d = hoek.getImageData(0, 0, hoekW, hoekH).data, g = new Uint8Array(hoekW * hoekH);
        for (let k = 0, j = 0; k < g.length; k++, j += 4) g[k] = (d[j] * 77 + d[j + 1] * 150 + d[j + 2] * 29) >> 8;
        const b = { g, w: hoekW, h: hoekH };
        // De plek van de regels zoeken kost tijd: hooguit zes keer, verspreid over de video. Gevonden, dan ook de beelden ervoor lezen.
        eerder.push([t, b]);
        if (!p && gezocht < 6 && i >= Math.floor((aantal * gezocht) / 6)) { gezocht++; p = Lezer.zoek(b); }
        if (p) for (const [u, c] of eerder.splice(0)) { const r = Lezer.lees(c, p); if (r) spoor.push({ t: u, x: r.x, y: r.y, z: r.z, kant: r.kant || "" }); }
        voortgang(((i + 1) / aantal) * 0.85);
        if (i % 4 === 3) await new Promise((ok) => setTimeout(ok));
      }
      const beelden = [], kies = verdeel(ver, Math.min(MAX_BEELDEN, Math.max(4, Math.ceil(duur * 1.2))));
      for (const [n, i] of kies.entries()) {
        await naar(tijden[i]);
        groot.getContext("2d").drawImage(video, 0, 0, gw, gh);
        const blob = await groot.convertToBlob({ type: "image/jpeg", quality: 0.75 });
        const buf = new Uint8Array(await blob.arrayBuffer()); let s = "";
        for (let k = 0; k < buf.length; k += 32768) s += String.fromCharCode(...buf.subarray(k, k + 32768));
        beelden.push({ t: tijden[i], jpeg: btoa(s) });
        voortgang(0.85 + ((n + 1) / kies.length) * 0.15);
      }
      return { duur, spoor: Lezer.schoon(spoor), beelden };
    } finally { video.removeAttribute("src"); video.load(); URL.revokeObjectURL(url); }
  }
  window.bekijkVideo = bekijk; // ook voor de test

  $("leren").addEventListener("submit", async (e) => {
    e.preventDefault();
    if (!bestand || bezig) return;
    bezig = true; knop();
    try {
      const v = await bekijk(bestand, (d) => meld("Video bekijken…", d));
      meld(v.spoor.length ? "Naar de AI sturen…" : "Naar de AI sturen (ik zag geen MiniHUD-coördinaten)…");
      const r = await fetch("/api/video", {
        method: "POST", headers: { "Authorization": "Bearer " + sleutel, "Content-Type": "application/json" },
        body: JSON.stringify({ bestand: bestand.name, naam: $("les-naam").value.trim(), info: $("les-info").value.trim(), ...v }),
      });
      const o = await r.json().catch(() => ({}));
      if (!r.ok) throw new Error(o.fout || "Dat lukte niet (" + r.status + ").");
      meld(""); kies(null); $("les-info").value = ""; $("les-naam").value = ""; $("video-bestand").value = "";
    } catch (f) { meld(""); fout(f instanceof TypeError ? "Geen verbinding met Minecraft." : f.message); }
    bezig = false; knop();
  });

  async function schematic(f) {
    try {
      const r = await fetch("/api/schematic", { method: "POST", headers: { "Authorization": "Bearer " + sleutel, "Content-Type": "application/octet-stream", "X-Bestandsnaam": encodeURIComponent(f.name) }, body: f });
      const o = await r.json().catch(() => ({}));
      if (!r.ok) fout(o.fout || "Dat lukte niet (" + r.status + ")."); else { ververs(); $("opdracht-tekst").focus(); }
    } catch { fout("Geen verbinding met Minecraft."); }
  }
  async function neem(lijst) {
    for (const f of lijst) {
      if (isSchematic(f)) await schematic(f);
      else if (isVideo(f)) { if (bezig) fout("Ik ben nog met de vorige video bezig."); else { kies(f); $("leren-kaart").scrollIntoView({ block: "nearest" }); $("les-info").focus(); } }
      else fout("Met " + f.name + " kan ik niets. Sleep een video of een .litematic-bestand hierheen.");
    }
  }
  $("video-bestand").addEventListener("change", (e) => neem(e.target.files));
  let diep = 0;
  const sleept = (e) => e.dataTransfer && [...e.dataTransfer.types].includes("Files");
  addEventListener("dragenter", (e) => { if (sleept(e)) { e.preventDefault(); diep++; $("sleep").hidden = false; } });
  addEventListener("dragover", (e) => { if (sleept(e)) e.preventDefault(); });
  addEventListener("dragleave", (e) => { if (sleept(e) && --diep <= 0) { diep = 0; $("sleep").hidden = true; } });
  addEventListener("drop", (e) => { if (!sleept(e)) return; e.preventDefault(); diep = 0; $("sleep").hidden = true; neem([...e.dataTransfer.files]); });

  let getekend = "";
  window.lessen = (lijst, leren, online) => {
    if (!bezig) {
      const t = leren.tekst || "";
      $("les-stand").textContent = online === false ? "Open eerst een wereld in Minecraft." : t;
      $("les-stand").className = leren.fout ? "let" : "muted";
      $("les-balk").hidden = true;
    }
    $("lessen-kop").textContent = lijst.length ? lijst.length + (lijst.length === 1 ? " les" : " lessen") : "";
    const s = JSON.stringify(lijst);
    if (s === getekend || $("lessen").contains(document.activeElement) && document.activeElement.tagName === "INPUT") return;
    getekend = s;
    vervang($("lessen"), lijst.map((l) => {
      const li = el("li"), kop = el("div", null, "leskop");
      kop.append(el("strong", l.naam), el("span", l.soort, "chip"), el("span", l.plek, "muted mono klein"));
      li.append(kop, el("div", l.tekst));
      const rij = (naamRij, tekst, klasse) => { if (tekst && tekst.length) { const d = el("div", null, "klein " + (klasse || "muted")); d.append(el("b", naamRij + ": "), el("span", Array.isArray(tekst) ? tekst.join("; ") : tekst)); li.append(d); } };
      rij("Wanneer", l.wanneer); rij("Levert op", l.levert.map(naam)); rij("Wat ik dan doe", l.stappen.join(" → ")); rij("Let op", l.regels); rij("Weet ik nog niet", l.vragen, "let");
      const form = el("form", null, "verbeter"), veld = el("input"); veld.maxLength = 1000; veld.placeholder = "Klopt er iets niet? Zeg het hier"; veld.setAttribute("aria-label", "Verbeter " + l.naam);
      const stuur = el("button", "Verbeter"); stuur.type = "submit"; form.append(veld, stuur);
      form.addEventListener("submit", async (e) => { e.preventDefault(); if (veld.value.trim() && await actie({ actie: "les_verbeteren", naam: l.naam, tekst: veld.value.trim() })) { veld.value = ""; veld.blur(); } });
      const knoppen = el("div", null, "knoppen");
      if (l.doen) { const k = el("button", "Doe dit nu"); k.addEventListener("click", () => actie({ actie: "les_doen", naam: l.naam })); knoppen.append(k); }
      const weg = el("button", "Vergeet", "gevaar"); weg.addEventListener("click", () => { if (confirm("De les \"" + l.naam + "\" vergeten?")) actie({ actie: "les_vergeten", naam: l.naam }); }); knoppen.append(weg);
      li.append(form, knoppen);
      return li;
    }));
  };
})();
