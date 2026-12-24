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

  /** Minecraft in een venster: linksboven weten we (daar staat MiniHUD), rechts en onder is waar het beeld ophoudt te bewegen. */
  function venster(kleintjes, x, y, W, H) {
    const w = 320, h = 180, x0 = Math.floor((x / W) * w), y0 = Math.floor((y / H) * h), beweegt = new Uint8Array(w * h);
    for (let n = 1; n < kleintjes.length; n++) for (let i = 0, j = 0; i < beweegt.length; i++, j += 4)
      if (Math.abs(kleintjes[n][j] - kleintjes[n - 1][j]) + Math.abs(kleintjes[n][j + 1] - kleintjes[n - 1][j + 1]) + Math.abs(kleintjes[n][j + 2] - kleintjes[n - 1][j + 2]) > 45) beweegt[i] = 1;
    const deel = (a, b, kolom, k) => { let s = 0; for (let i = a; i < b; i++) s += kolom ? beweegt[i * w + k] : beweegt[k * w + i]; return s / Math.max(1, b - a); };
    const einde = (van, tot, meet) => { let e = van, stil = 0; for (let k = van; k < tot; k++) { if (meet(k) > 0.25) { e = k + 1; stil = 0; } else if (++stil > 5 && k > van + tot / 8) break; } return e; };
    const breed = einde(x0, w, (k) => deel(y0, Math.min(h, y0 + 40), true, k)), hoog = einde(y0, h, (k) => deel(x0, breed, false, k));
    if (breed - x0 < w / 8 || hoog - y0 < h / 8) return { x, y, w: W - x, h: H - y };
    return { x, y, w: Math.min(W - x, Math.ceil(((breed - x0) / w) * W)), h: Math.min(H - y, Math.ceil(((hoog - y0) / h) * H)) };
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
      const klein = new OffscreenCanvas(64, 36).getContext("2d", { willReadFrequently: true });
      const naar = async (t) => { if (Math.abs(video.currentTime - t) < 0.001) return; const s = wacht(video, "seeked", 20000); video.currentTime = t; await s; };

      // Grijswaarden van een stuk van het beeld, op ware grootte: de letters zijn maar een paar pixels hoog.
      const stuk = (vak) => {
        vak.doek ||= new OffscreenCanvas(vak.w, vak.h).getContext("2d", { willReadFrequently: true });
        vak.doek.drawImage(video, vak.x, vak.y, vak.w, vak.h, 0, 0, vak.w, vak.h);
        const d = vak.doek.getImageData(0, 0, vak.w, vak.h).data, g = new Uint8Array(vak.w * vak.h);
        for (let k = 0, j = 0; k < g.length; k++, j += 4) g[k] = (d[j] * 77 + d[j + 1] * 150 + d[j + 2] * 29) >> 8;
        return { g, w: vak.w, h: vak.h };
      };
      const adem = () => new Promise((ok) => setTimeout(ok));

      // Eerst uitzoeken waar de MiniHUD-regels staan, op een paar beelden verspreid over de video. Staan ze niet in de hoek, dan
      // is het een schermopname met Minecraft in een venster: dan het hele beeld afzoeken en verder alleen dat venster gebruiken.
      let vak = { x: 0, y: 0, w: Math.round(W * 0.3), h: Math.round(H * 0.24) }, spel = { x: 0, y: 0, w: W, h: H }, p = null;
      const proef = [0, 0.2, 0.4, 0.6, 0.8, 0.95].map((q) => Math.floor(aantal * q) * stap), delen = [], plekken = [], kleintjes = [];
      const mini = new OffscreenCanvas(320, 180).getContext("2d", { willReadFrequently: true });
      for (const [i, t] of proef.entries()) {
        await naar(t); delen.push(stuk(vak));
        mini.drawImage(video, 0, 0, 320, 180); kleintjes.push(mini.getImageData(0, 0, 320, 180).data);
        if (plekken.length < 3) { const q = Lezer.zoek(delen[i]); if (q) plekken.push(q); }
        voortgang(((i + 1) / proef.length) * 0.15); await adem();
      }
      p = Lezer.kies(delen, plekken);
      if (!p) {
        const heel = { x: 0, y: 0, w: W, h: H };
        for (const t of proef.slice(0, 4)) {
          await naar(t); const b = stuk(heel), q = Lezer.zoek(b, Lezer.VENSTER); await adem();
          if (!q || !Lezer.lees(b, q)) continue;
          const x = Math.max(0, Math.floor(q.x - 4 * q.s)), y = Math.max(0, Math.floor(Math.min(q.yf, q.yx) - 26 * q.s));
          vak = { x, y, w: Math.min(W - x, Math.ceil(220 * q.s)), h: Math.min(H - y, Math.ceil(80 * q.s)) };
          p = { ...q, x: q.x - x, yf: q.yf - y, yx: q.yx - y }; spel = venster(kleintjes, x, y, W, H);
          break;
        }
      }

      const spoor = [], ver = [], tijden = []; let vorig = null;
      for (let i = 0; i < aantal; i++) {
        const t = i * stap; await naar(t); tijden.push(t);
        klein.drawImage(video, spel.x, spel.y, spel.w, spel.h, 0, 0, 64, 36); const nu = klein.getImageData(0, 0, 64, 36).data; ver.push(verschil(vorig, nu)); vorig = nu;
        if (p) { const r = Lezer.lees(stuk(vak), p); if (r) spoor.push({ t, x: r.x, y: r.y, z: r.z, kant: r.kant || "" }); }
        voortgang(0.15 + ((i + 1) / aantal) * 0.7);
        if (i % 4 === 3) await adem();
      }
      const schaal = Math.min(1, BREED / spel.w), gw = Math.round(spel.w * schaal), gh = Math.round(spel.h * schaal);
      const groot = new OffscreenCanvas(gw, gh);
      const beelden = [], kies = verdeel(ver, Math.min(MAX_BEELDEN, Math.max(4, Math.ceil(duur * 1.2))));
      for (const [n, i] of kies.entries()) {
        await naar(tijden[i]);
        groot.getContext("2d").drawImage(video, spel.x, spel.y, spel.w, spel.h, 0, 0, gw, gh);
        const blob = await groot.convertToBlob({ type: "image/jpeg", quality: 0.75 });
        const buf = new Uint8Array(await blob.arrayBuffer()); let s = "";
        for (let k = 0; k < buf.length; k += 32768) s += String.fromCharCode(...buf.subarray(k, k + 32768));
        beelden.push({ t: tijden[i], jpeg: btoa(s) });
        voortgang(0.85 + ((n + 1) / kies.length) * 0.15);
      }
      return { duur, spoor: Lezer.schoon(spoor), beelden, gemeten: aantal };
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
