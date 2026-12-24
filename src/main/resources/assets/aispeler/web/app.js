"use strict";
// Webinterface van de AI-speler. Praat alleen met de mod op deze pc. Alle tekst uit het spel gaat via textContent.

const sleutel = (() => {
  const uitLink = location.hash.slice(1);
  if (uitLink) { sessionStorage.setItem("aispeler", uitLink); history.replaceState(null, "", location.pathname); }
  return sessionStorage.getItem("aispeler") || "";
})();

const $ = (id) => document.getElementById(id);
const naam = (id) => String(id || "").replace("minecraft:", "").replaceAll("_", " ");
const mb = (b) => (b / 1048576).toLocaleString("nl-NL", { maximumFractionDigits: 1 }) + " MB";
const minuten = (ticks) => (ticks / 1200).toLocaleString("nl-NL", { maximumFractionDigits: 1 }) + " min";

function el(tag, tekst, klasse) {
  const e = document.createElement(tag);
  if (tekst !== undefined && tekst !== null) e.textContent = tekst;
  if (klasse) e.className = klasse;
  return e;
}
function vervang(ouder, kinderen) { ouder.replaceChildren(...kinderen); }

let foutTimer;
function fout(tekst) {
  const t = $("fout");
  t.textContent = tekst; t.hidden = false;
  clearTimeout(foutTimer); foutTimer = setTimeout(() => (t.hidden = true), 5000);
}

async function actie(data) {
  try {
    const r = await fetch("/api/actie", {
      method: "POST",
      headers: { "Authorization": "Bearer " + sleutel, "Content-Type": "application/json" },
      body: JSON.stringify(data),
    });
    const o = await r.json().catch(() => ({}));
    if (!r.ok) fout(o.fout || "Dat lukte niet (" + r.status + ").");
    else ververs();
    return r.ok;
  } catch { fout("Geen verbinding met Minecraft."); return false; }
}

// ---------------------------------------------------------------- tekenen
let laatsteLog = "", ingevuld = false;

function teken(s) {
  $("versie").textContent = s.versie ? "v" + s.versie : "";
  const pz = s.pauzes || [];
  $("pauze-aantal").textContent = pz.length ? pz.length + " pauzes" : "geen pauzes";
  const pt = pz.join("\n");
  if ($("pauzelog").value !== pt) $("pauzelog").value = pt;
  const v = $("pil-verbinding");
  v.textContent = s.online ? (s.soort === "singleplayer" ? "singleplayer" : "verbonden met server") : "geen wereld open";
  v.className = "pill " + (s.online ? "goed" : "let");

  const rec = s.opname || {};
  const po = $("pil-opname");
  po.textContent = rec.aan ? "opname loopt" : "opname uit";
  po.className = "pill " + (rec.aan ? "opname" : "let");

  const ai = s.ai || {};
  const pa = $("pil-ai");
  pa.textContent = s.plan ? (s.plan.gepauzeerd ? "AI gepauzeerd" : "AI bezig") : ai.extern ? "extern programma" : s.denkt ? "AI denkt na" : "AI wacht";
  pa.className = "pill " + (s.plan && !s.plan.gepauzeerd ? "goed" : s.plan ? "let" : "");

  gesprek(s);
  taak(s);
  wachtrij(s.wachtrij || []);
  if (window.lessen) window.lessen(s.lessen || [], s.leren || {}, s.online);
  speler(s);
  opname(rec);
  stijl(s.stijl || {});
  geheugen(s.geheugen || {});
  materialen(s.materialen);
  shulkers(s.shulkers || [], s.aantalKisten);
  opnames(s.opnames || []);
  instellingen(s.instellingen || {}, s.modeltest || {}, s.installeren || "");
}

function gesprek(s) {
  const log = s.log || [];
  const sleutelLog = log.length + ":" + (log.length ? log[log.length - 1].tijd : 0);
  if (sleutelLog !== laatsteLog) {
    laatsteLog = sleutelLog;
    const lijst = $("log");
    const onderaan = lijst.scrollHeight - lijst.scrollTop - lijst.clientHeight < 40;
    if (!log.length) vervang(lijst, [el("li", "Nog geen berichten. Geef de AI hieronder een opdracht.", "leeg")]);
    else vervang(lijst, log.map((r) => {
      const li = el("li", r.tekst, r.wie === "jij" ? "jij" : "ai");
      const t = el("time", new Date(r.tijd).toLocaleTimeString("nl-NL", { hour: "2-digit", minute: "2-digit" }));
      li.append(t);
      return li;
    }));
    if (onderaan) lijst.scrollTop = lijst.scrollHeight;
  }
  $("denkt").hidden = !s.denkt;
  const b = s.bevestigen;
  $("bevestigen").hidden = !b;
  if (b) {
    $("bevestigen-uitleg").textContent = b.uitleg || "";
    vervang($("bevestigen-stappen"), b.stappen.map((t) => el("li", t)));
  }
  $("vraag").hidden = !s.vraag;
  if (s.vraag) $("vraag-tekst").textContent = s.vraag;
}

function taak(s) {
  const p = s.plan;
  $("taak-status").textContent = p ? (p.gepauzeerd ? "gepauzeerd" : "bezig") : "geen taak";
  if (!p) { vervang($("stappen"), [el("li", "De AI doet nu niets. Geef links een opdracht.", "")]); return; }
  vervang($("stappen"), p.stappen.map((t, i) => {
    const li = el("li", i === p.stap && p.status ? p.status.replace(/^.*?stap \d+\/\d+ • ?/, "") || t : t);
    li.className = i < p.stap ? "klaar" : i === p.stap ? "nu" : "";
    return li;
  }));
}

function wachtrij(rij) {
  $("wachtrij-blok").hidden = !rij.length;
  vervang($("wachtrij"), rij.map((t, i) => {
    const li = el("li"); const knop = el("button", "weg", "mini");
    knop.title = "Uit de wachtrij halen"; knop.addEventListener("click", () => actie({ actie: "rij_weg", nr: i + 1 }));
    li.append(el("span", t + " "), knop);
    return li;
  }));
}

function speler(s) {
  if (!s.online) {
    $("speler-wereld").textContent = "";
    for (const id of ["positie", "activiteit", "hand", "doel"]) $(id).textContent = "–";
    $("leven").style.width = "0%"; $("honger").style.width = "0%";
    vervang($("modules"), [el("span", "–", "muted klein")]);
    return;
  }
  $("speler-wereld").textContent = naam(s.dimensie);
  $("leven").style.width = Math.max(0, Math.min(100, (s.leven / 20) * 100)) + "%";
  $("honger").style.width = Math.max(0, Math.min(100, (s.honger / 20) * 100)) + "%";
  $("positie").textContent = s.pos ? s.pos.map((n) => Math.floor(n)).join("  ") : "";
  $("activiteit").textContent = s.activiteit || (s.opname && s.opname.activiteit) || "–";
  const hand = (s.inventaris || []).find((r) => r[0] === s.slot);
  $("hand").textContent = hand ? hand[2] + "× " + naam(hand[1]) : "niets";
  const d = s.doel;
  $("doel").textContent = !d ? "lucht" : (naam(d.blok || d.wezen) + (d.afstand > 5 ? " (" + Math.round(d.afstand) + " blokken)" : ""));
  const mods = (s.opname && s.opname.modules) || [];
  const leeg = s.meteor === "geen" ? "Meteor niet geïnstalleerd" : s.meteor === "kapot" ? "Meteor gevonden, maar deze versie is niet te lezen" : "geen";
  vervang($("modules"), mods.length ? mods.map((m) => el("span", m, "chip")) : [el("span", leeg, "muted klein")]);
  $("server-toestaan").hidden = !(s.ai && s.ai.toegestaan === false);
}

function opname(rec) {
  const schakel = $("opname-schakel");
  if (document.activeElement !== schakel) schakel.checked = !!rec.aan;
  $("opname-weg").disabled = !rec.aan;
  const acties = rec.modacties || [];
  vervang($("modacties"), acties.length ? acties.map((a) => {
    const li = el("li");
    li.append(el("time", new Date(a.tijd).toLocaleTimeString("nl-NL", { hour: "2-digit", minute: "2-digit" })), el("span", a.mod, "mod"), el("span", a.tekst));
    return li;
  }) : [el("li", "Nog niets met andere mods gedaan sinds Minecraft start.", "muted")]);
  if (!rec.aan) { $("opname-info").textContent = "De opname staat uit. Zet hem aan met de schakelaar of F6 in het spel."; vervang($("labels"), []); return; }
  $("opname-info").textContent = minuten(rec.ticks || 0) + " opgenomen in deze sessie • " + mb(rec.bytes || 0) + " ongecomprimeerd • " + (rec.map || "");
  const labels = Object.entries(rec.labels || {}).sort((a, b) => b[1] - a[1]);
  const max = Math.max(1, ...labels.map((l) => l[1]));
  vervang($("labels"), labels.map(([naamLabel, ticks]) => {
    const rij = el("div", null, "labelrij");
    const balk = el("div", null, "balk"); const i = el("i"); i.style.width = (ticks / max) * 100 + "%"; balk.append(i);
    rij.append(el("span", naamLabel), balk, el("span", minuten(ticks)));
    return rij;
  }));
}

function stijl(st) {
  const knop = $("stijl-leren");
  knop.disabled = !!st.bezig;
  knop.textContent = st.bezig ? "Bezig met leren…" : "Stijl opnieuw leren";
  $("stijl").textContent = !st.minuten
    ? "Nog niet geleerd. Dat gebeurt vanzelf zodra er opnames zijn; de AI gebruikt tot die tijd een menselijke standaard."
    : "Geleerd uit " + st.minuten + " min spelen en " + st.draaien + " draaien. Je draait " + st.snelheid + "% van de resterende hoek per tick (max " + st.maxDraai + "°), sprint " + st.sprint + "% van de tijd en springt " + st.springen + "× per minuut tijdens sprinten." + (st.oplossingen ? " Jouw oplossingen: " + st.oplossingen + "." : "");
}

function geheugen(g) {
  $("geheugen-telling").textContent = g.chunks !== undefined ? (g.aantalKisten || 0) + " kisten • " + g.chunks + " chunks • " + (g.portalen || 0) + " portalen" : "";
  const plekken = g.plekken || [];
  vervang($("plekken"), plekken.length ? plekken.map((p) => {
    const li = el("li");
    const links = el("span"); links.append(el("strong", p.naam), el("span", "  " + p.pos.join(" ") + (p.dimensie !== "overworld" ? " (" + p.dimensie + ")" : ""), "muted mono klein"));
    const knop = el("button", "vergeet"); knop.addEventListener("click", () => actie({ actie: "vergeet", tekst: p.naam }));
    li.append(links, knop);
    return li;
  }) : [el("li", "Nog geen plekken. Zeg bijvoorbeeld \"onthoud basis\".", "muted")]);
  const kisten = g.kisten || [];
  vervang($("kisten"), kisten.length ? kisten.map((k) => {
    const li = el("li");
    li.append(el("span", k.pos.join(" ") + "  " + naam(k.soort), "mono klein"), el("div", k.items.length ? k.items.join(", ") : "leeg", "muted klein"));
    return li;
  }) : [el("li", "Open een kist in het spel, dan onthoudt de AI wat erin zit.", "muted")]);
}

const STATUS_VOLGORDE = { bezig: 0, wacht: 1, mist: 2, klaar: 3, overslaan: 4 };
function bewerkt(id) { const a = document.activeElement; return a && $(id).contains(a) && a.tagName === "INPUT"; }

function materialen(m) {
  const kaart = $("materialen-kaart");
  if (!m) { kaart.hidden = true; return; }
  kaart.hidden = false;
  const items = m.items || [];
  const klaar = items.filter((i) => i.status === "klaar").length;
  $("mat-kop").textContent = m.naam + " • " + klaar + " van " + items.length + " klaar" + (m.bezig ? "" : " • gestopt") + " • naar " + m.waar;
  if (bewerkt("mat-rijen")) return; // niet overschrijven terwijl je typt
  const zoek = $("mat-zoek").value.trim().toLowerCase().replace(/ /g, "_");
  const lijst = items.filter((i) => !zoek || i.id.includes(zoek))
    .sort((a, b) => (STATUS_VOLGORDE[a.status.split(" ")[0]] ?? 9) - (STATUS_VOLGORDE[b.status.split(" ")[0]] ?? 9));
  vervang($("mat-rijen"), lijst.map((i) => {
    const tr = el("tr", null, "st-" + i.status.split(" ")[0]);
    const nodig = el("input"); nodig.type = "number"; nodig.min = "0"; nodig.value = i.nodig; nodig.className = "getal";
    const stuur = () => { const n = parseInt(nodig.value, 10); if (!isNaN(n) && n !== i.nodig) actie({ actie: "materiaal", item: i.id, aantal: n }); };
    nodig.addEventListener("change", stuur);
    nodig.addEventListener("keydown", (e) => { if (e.key === "Enter") nodig.blur(); });
    const td = (x) => { const c = el("td"); c.append(x); return c; };
    const vink = el("input"); vink.type = "checkbox"; vink.checked = i.overslaan;
    vink.addEventListener("change", () => actie({ actie: "materiaal", item: i.id, overslaan: vink.checked }));
    const genoeg = i.kisten + i.shulkers + i.inventaris + i.verzameld >= i.nodig;
    tr.append(el("td", naam(i.id)), td(nodig), el("td", String(i.verzameld), "mono"), el("td", String(i.kisten), "mono"),
      el("td", String(i.shulkers), "mono"), el("td", String(i.inventaris), "mono"), el("td", i.status, genoeg ? "" : "let"), td(vink));
    return tr;
  }));
}

function shulkers(lijst, aantalKisten) {
  $("sh-kop").textContent = lijst.length + " shulkers • " + (aantalKisten || 0) + " kisten bekend";
  if (bewerkt("shulkers")) return;
  const zoek = $("sh-zoek").value.trim().toLowerCase();
  const rijen = lijst.filter((r) => !zoek || (r.id + " " + r.kleur + " " + r.inhoud + " " + r.waar).toLowerCase().includes(zoek)).slice(0, 300);
  vervang($("shulkers"), rijen.length ? rijen.map((r) => {
    const li = el("li");
    const id = el("input"); id.value = r.id; id.className = "shid mono"; id.maxLength = 40; id.title = "Nummer of naam (uniek). Enter = opslaan.";
    id.addEventListener("keydown", (e) => { if (e.key === "Enter") id.blur(); if (e.key === "Escape") { id.value = r.id; id.blur(); } });
    id.addEventListener("change", () => { const n = id.value.trim(); if (n && n !== r.id) actie({ actie: "shulker_naam", id: r.id, naam: n }); else id.value = r.id; });
    const info = el("div");
    info.append(el("span", r.kleur + " • " + r.waar + (r.afstand ? " (" + r.afstand + " blokken)" : ""), "muted"),
      el("div", r.inhoud, "klein"));
    if (!r.zeker) info.append(el("span", "onzeker", "pill let"));
    const uit = el("button", r.uit ? "niet aanraken" : "gebruiken"); uit.title = "Mag de AI deze shulker gebruiken? Klik om te wisselen.";
    if (r.uit) uit.className = "gevaar";
    uit.addEventListener("click", () => actie({ actie: "shulker_uit", id: r.id, uit: !r.uit }));
    li.append(id, info, uit);
    return li;
  }) : [el("li", "Nog geen shulkers gezien. Open een kist met shulkers, of een neergezette shulker; shulkers in je inventaris telt hij vanzelf.", "muted")]);
}

function opnames(lijst) {
  let totaal = 0;
  vervang($("opnames"), lijst.length ? lijst.map((o) => {
    totaal += o.bytes;
    const tr = el("tr");
    const datum = String(o.sessie).replace(/^(\d{4})(\d{2})(\d{2})-(\d{2})(\d{2}).*/, "$3-$2 $4:$5");
    tr.append(el("td", datum, "mono"), el("td", String(o.server).replace(/^(server|wereld)-/, "$1 ").slice(0, 14), "muted"), el("td", String(o.minuten)), el("td", mb(o.bytes)));
    return tr;
  }) : [(() => { const tr = el("tr"); const td = el("td", "Nog geen opnames gevonden.", "muted"); td.colSpan = 4; tr.append(td); return tr; })()]);
  $("opnames-totaal").textContent = lijst.length ? mb(totaal) + " totaal" : "";
}

function instellingen(i, test, installeren) {
  if (!ingevuld && i.adres !== undefined) {
    $("i-adres").value = i.adres; $("i-model").value = i.model || ""; $("i-map").value = i.opnameMap || "";
    $("i-max").value = i.maxOpnameMbPerServer; $("i-auto").checked = !!i.opnameStandaardAan;
    $("i-verbanden").checked = !!i.zelfVerbanden; $("i-thuis").checked = !!i.webThuisnetwerk;
    ingevuld = true;
  }
  const links = i.webLinks || [];
  $("i-links").hidden = !links.length;
  $("i-links").textContent = links.length ? "Open op je andere pc: " + links.join("  of  ") + "  (deel deze link niet)" : "";
  $("i-map-echt").textContent = i.opnameMapEcht ? "Opnames komen nu in: " + i.opnameMapEcht : "";
  const t = $("modeltest");
  if (test.bezig) t.textContent = "testen…";
  else if (test.ok === true) {
    t.textContent = "verbonden met " + String(test.adres).replace(/^https?:\/\//, "").replace(/\/v1$/, "") + (test.gekozen && test.gekozen !== "null" ? ", de AI gebruikt " + test.gekozen : ", nog geen model");
    vervang($("modellen"), test.modellen.map((m) => { const o = el("option"); o.value = m; return o; }));
  } else if (test.ok === false) t.textContent = "niet bereikbaar: " + test.fout;
  else t.textContent = "";
  const knop = $("installeer-model");
  knop.hidden = !(test.ok === true && test.goed === false) && !installeren;
  knop.disabled = !!installeren;
  knop.textContent = installeren ? "Model installeren: " + installeren : "Aanbevolen model installeren (qwen4, 37 GB)";
}

// ---------------------------------------------------------------- gebeurtenissen
document.querySelectorAll("[data-actie]").forEach((k) => k.addEventListener("click", () => actie({ actie: k.dataset.actie })));
$("opdracht").addEventListener("submit", async (e) => {
  e.preventDefault();
  const veld = $("opdracht-tekst");
  const tekst = veld.value.trim();
  if (!tekst) return;
  veld.disabled = true;
  if (await actie({ actie: "opdracht", tekst })) veld.value = "";
  veld.disabled = false; veld.focus();
});
$("opdracht-tekst").addEventListener("keydown", (e) => {
  if (e.key === "Enter" && !e.shiftKey && !e.isComposing) { e.preventDefault(); $("opdracht").requestSubmit(); }
});
$("opname-schakel").addEventListener("change", (e) => actie({ actie: e.target.checked ? "opname_aan" : "opname_uit" }));
$("pauze-kopie").addEventListener("click", async () => {
  const t = $("pauzelog").value || "(geen pauzes)";
  try { await navigator.clipboard.writeText(t); $("pauze-kopie").textContent = "Gekopieerd"; }
  catch { $("pauzelog").select(); document.execCommand("copy"); $("pauze-kopie").textContent = "Gekopieerd"; }
  setTimeout(() => ($("pauze-kopie").textContent = "Kopiëren"), 1500);
});
$("opname-weg").addEventListener("click", () => {
  if (confirm("De laatste 5 minuten opname weggooien?")) actie({ actie: "opname_weg", minuten: 5 });
});
$("test-model").addEventListener("click", () => actie({ actie: "test_model" }));
$("stijl-leren").addEventListener("click", () => actie({ actie: "stijl_leren" }));
$("installeer-model").addEventListener("click", () => actie({ actie: "model_installeren" }));
$("instellingen").addEventListener("submit", (e) => {
  e.preventDefault();
  actie({
    actie: "instellingen", adres: $("i-adres").value, model: $("i-model").value, zelfVerbanden: $("i-verbanden").checked, webThuisnetwerk: $("i-thuis").checked, opnameMap: $("i-map").value,
    maxOpnameMbPerServer: Number($("i-max").value) || 4096, opnameStandaardAan: $("i-auto").checked,
  });
});

// ---------------------------------------------------------------- bijwerken
let bezig = false;
async function ververs() {
  if (bezig) return;
  bezig = true;
  try {
    const r = await fetch("/api/toestand", { headers: { "Authorization": "Bearer " + sleutel }, cache: "no-store" });
    if (r.status === 401) { $("pil-verbinding").textContent = "open opnieuw met F12 in Minecraft"; $("pil-verbinding").className = "pill slecht"; return; }
    teken(await r.json());
  } catch {
    $("pil-verbinding").textContent = "Minecraft niet bereikbaar"; $("pil-verbinding").className = "pill slecht";
  } finally { bezig = false; }
}
if (!sleutel) { $("pil-verbinding").textContent = "open deze pagina met F12 in Minecraft"; $("pil-verbinding").className = "pill slecht"; }
else { ververs(); setInterval(ververs, 600); }
