"use strict";
// Leest de regels van MiniHUD ("x: … y: … z: …" en "Facing: …") uit een videobeeld, pixel voor pixel met het lettertype
// van Minecraft. Zo komen de coördinaten precies uit de video en hoeft het taalmodel ze niet te raden.
// Werkt op grijswaarden (Uint8Array, breedte × hoogte), dus ook te testen zonder browser.

const Lezer = (() => {
  // Per teken de kolommen van het lettertype (bit 0 = bovenste rij); elk teken wordt gevolgd door één lege kolom.
  const FONT = Object.fromEntries(Object.entries({"0":"3e5149453e","1":"40427f4040","2":"6251494966","3":"2241494936","4":"181412117f","5":"2745454539","6":"3c4a494930","7":"0301710907","8":"3649494936","9":"064949291e","-":"0808080808",".":"40",":":"44"," ":"000000","x":"4428102844","y":"9ca0a0a07c","z":"4464544c44","(":"1c2241",")":"41221c","F":"7f05050101","a":"2054545478","c":"3844444428","i":"7d","n":"7c04040478","g":"98a4a4a47c","N":"7f0204087f","O":"3e4141413e","R":"7f0505057a","T":"01017f0101","H":"7f0404047f","S":"2245454539","U":"3f4040403f","E":"7f45454141","W":"7f2010207f","A":"7e0505057e","P":"7f05050502","o":"3844444438","s":"4854545424","t":"043f44","v":"1c2040201c","e":"3854545458","X":"710a040a71","Z":"6151494543"})
    .map(([k, v]) => [k, v.match(/../g).map((h) => parseInt(h, 16))]));
  const breedte = (ch) => FONT[ch].length + 1;
  const RICHTINGEN = { NORTH: "Negative Z", SOUTH: "Positive Z", WEST: "Negative X", EAST: "Positive X" };

  /** Hoeveel inkt van het teken er onder een vakje van 1/s bij 1/s letterpixels ligt (0..1). */
  function dekking(kol, x, y, s) {
    const r = 1 / s; let som = 0;
    for (let cx = Math.max(0, Math.floor(x)); cx < x + r && cx < kol.length; cx++) {
      const bx = Math.min(x + r, cx + 1) - Math.max(x, cx); if (bx <= 0) continue;
      for (let cy = Math.max(0, Math.floor(y)); cy < y + r && cy < 8; cy++) {
        if (!(kol[cx] >> cy & 1)) continue;
        const by = Math.min(y + r, cy + 1) - Math.max(y, cy); if (by > 0) som += bx * by;
      }
    }
    return Math.min(1, som * s * s);
  }

  /** Past dit teken op letterpositie cx (in letterpixels vanaf het begin van de regel)? Optelbaar per letterpixel breedte. */
  function past(b, p, ch, cx, y0) {
    const kol = FONT[ch], w = breedte(ch), s = p.s;
    const x1 = Math.ceil(p.x + cx * s - 0.5), x2 = Math.ceil(p.x + (cx + w) * s - 0.5);
    const yy1 = Math.floor(y0), yy2 = Math.ceil(y0 + 8 * s);
    if (x1 < 0 || yy1 < 0 || x2 >= b.w || yy2 >= b.h) return -1e9;
    let som = 0;
    for (let y = yy1; y < yy2; y++) for (let x = x1; x < x2; x++) {
      const t = dekking(kol, (x - p.x) / s - cx, (y - y0) / s, s);
      const mid = p.kolom ? p.kolom[x] : p.mid;
      const v = Math.max(-1, Math.min(1, (b.g[y * b.w + x] - mid) / (p.wit - mid)));
      som += (2 * t - 1) * v;
    }
    return som / (s * s);
  }
  /** Is het stuk van n letterpixels breed vanaf cx leeg? Zelfde maat als past. */
  function leeg(b, p, cx, n, y0) {
    let som = 0;
    for (let y = Math.max(0, Math.floor(y0)); y < y0 + 8 * p.s && y < b.h; y++) for (let x = Math.ceil(p.x + cx * p.s - 0.5); x < p.x + (cx + n) * p.s - 0.5 && x < b.w; x++) {
      const mid = p.kolom ? p.kolom[x] || p.mid : p.mid;
      som -= Math.max(-1, Math.min(1, (b.g[y * b.w + x] - mid) / (p.wit - mid)));
    }
    return som / (p.s * p.s);
  }
  function tekst(b, p, t, cx, y0) { let som = 0; for (const ch of t) { som += past(b, p, ch, cx, y0); cx += breedte(ch); } return som; }
  /** Hoe licht de inkt is ten opzichte van de rest (-1..1, de slechtste van de twee telt). Een leeg donker vlak past voor meer dan
   * de helft bij elke tekst, want letters zijn vooral leegte; hier valt dat door de mand. */
  function klopt(b, p, t, cx, y0) {
    let i = 0, ni = 0, l = 0, nl = 0;
    for (const ch of t) {
      for (let y = Math.max(0, Math.floor(y0)); y < y0 + 8 * p.s && y < b.h; y++) for (let x = Math.max(0, Math.ceil(p.x + cx * p.s - 0.5)); x < p.x + (cx + breedte(ch)) * p.s - 0.5 && x < b.w; x++) {
        const d = dekking(FONT[ch], (x - p.x) / p.s - cx, (y - y0) / p.s, p.s), mid = p.kolom ? p.kolom[x] : p.mid;
        const v = Math.max(-1, Math.min(1, (b.g[y * b.w + x] - mid) / (p.wit - mid)));
        if (d > 0.6) { i += v; ni++; } else if (d < 0.15) { l -= v; nl++; }
      }
      cx += breedte(ch);
    }
    return ni && nl ? Math.min(i / ni, l / nl) : -1;
  }
  const lengte = (t) => { let n = 0; for (const ch of t) n += breedte(ch); return n; };

  const SCHALEN = []; for (let s = 1; s <= 4.5; s *= 1.035) SCHALEN.push(s);
  /** Voor een heel beeld (Minecraft in een venster): alleen de letterhoogtes die dan voorkomen, anders duurt het te lang. */
  const VENSTER = [0.75, 1, 1.125, 1.5, 2, 2.25, 3];

  /** Zoekt waar "Facing: " staat en hoe groot de letters zijn. */
  function zoek(b, schalen = SCHALEN) {
    const ANKER = "Facing: ", punten = [];
    let cx = 0;
    for (const ch of ANKER) {
      const k = FONT[ch];
      for (let x = 0; x < breedte(ch); x++) for (let y = 0; y < 8; y++) punten.push([cx + x + 0.5, y + 0.5, (k[x] || 0) >> y & 1]);
      cx += breedte(ch);
    }
    const inkt = punten.filter((q) => q[2]), leeg = punten.filter((q) => !q[2]).filter((_, i) => i % 3 === 0);
    let top = [];
    for (const s of schalen) {
      const oi = inkt.map((q) => [Math.floor(q[0] * s), Math.floor(q[1] * s)]), ol = leeg.map((q) => [Math.floor(q[0] * s), Math.floor(q[1] * s)]);
      const di = oi.map((q) => q[1] * b.w + q[0]), dl = ol.map((q) => q[1] * b.w + q[0]);
      const proef1 = di.length / 8, proef2 = dl.length / 8;
      const mx = b.w - Math.ceil(cx * s) - 1, my = b.h - Math.ceil(8 * s) - 1;
      for (let y = 0; y < my; y++) for (let x = 0; x < mx; x++) {
        const o = y * b.w + x;
        // Snel afvallen: de eerste letterpixels moeten licht zijn.
        const i0 = b.g[o + di[0]], i3 = b.g[o + di[3]], i9 = b.g[o + di[9]];
        if (i0 < 130 || i3 < 130 || i9 < 130) continue;
        // En het moet afsteken: een lichte lucht of muur valt hier al af.
        let v = 0, w = 0; for (let k = 0; k < 8; k++) { v += b.g[o + di[(k * proef1) | 0]]; w += b.g[o + dl[(k * proef2) | 0]]; }
        if (v - w < 160) continue;
        let a = 0, a2 = 0; for (const d of di) a += b.g[o + d];
        a /= di.length; if (a < 135) continue;
        let l = 0; for (const d of dl) l += b.g[o + d];
        l /= dl.length;
        const sc = a - l; if (sc < 30) continue;
        for (const d of di) a2 += Math.abs(b.g[o + d] - a);
        const score = sc - a2 / di.length;
        if (top.length < 12 || score > top[top.length - 1].score) { top.push({ x, y, s, score, wit: a, zwart: l }); top.sort((m, n) => n.score - m.score); top.length = Math.min(12, top.length); }
      }
    }
    let beste = null;
    for (const t of top) {
      const p = verfijn(b, { x: t.x, yf: t.y, s: t.s, wit: Math.min(235, t.wit + 15), mid: (t.wit + 15 + t.zwart) / 2 }, (q) => tekst(b, q, ANKER, 0, q.yf) / (lengte(ANKER) * 8));
      if (!beste || p.score > beste.score) beste = p;
    }
    if (!beste || beste.score < 0.45) return null;
    // De regel met de coördinaten staat een paar regels erboven of eronder.
    let regel = null;
    for (let d = -45; d <= 45; d += 0.25) {
      if (Math.abs(d) < 8) continue;
      const y = beste.yf + d * beste.s;
      if (y < 0 || y + 8 * beste.s >= b.h) continue;
      const sc = klopt(b, beste, "x: ", 0, y);
      if (!regel || sc > regel.sc) regel = { sc, y };
    }
    if (!regel || regel.sc < 0.2) return null;
    beste.yx = regel.y;
    // "Facing: " is kort: een lettergrootte die 2% te groot is past daar nog prima, maar leest achteraan de lange regel
    // verkeerde cijfers. Gezien 24-12: 1.906 in plaats van 1.875 maakte van z -3071.5 steeds -11165.7. Daarom een rij groottes
    // proberen en die nemen waarbij de hele regel het best past.
    const kan = [];
    for (let f = 0.955; f < 1.046; f += 0.005) { const q = { ...beste, s: beste.s * f }; delete q.kolom; const r = ontcijfer(b, q); if (r) kan.push({ q, r }); }
    kan.sort((m, n) => n.r.zeker - m.r.zeker);
    let top1 = null;
    for (const { q, r } of kan.slice(0, 4)) {
      const f = verfijn(b, ijk(b, q, r.t, q.yx), (u) => tekst(b, u, r.t, 0, u.yx) / (lengte(r.t) * 8)); delete f.kolom;
      const e = ontcijfer(b, f); if (e && (!top1 || e.zeker > top1.zeker)) { top1 = f; top1.zeker = e.zeker; }
      if (r && (!top1 || r.zeker > top1.zeker)) { top1 = { ...q, zeker: r.zeker }; }
    }
    if (top1) beste = top1;
    return beste;
  }
  /** De helderheid verschilt per beeld en langs de regel (de kaart schijnt erdoorheen). Bepaalt opnieuw hoe licht de letters
   * zijn en per kolom wat de achtergrond is. */
  function ijk(b, p, anker, y0) {
    const s = p.s, licht = [];
    let cx = 0;
    for (const ch of anker) {
      for (let x = Math.ceil(p.x + cx * s - 0.5); x < p.x + (cx + breedte(ch)) * s; x++) for (let y = Math.floor(y0); y < y0 + 8 * s; y++)
        if (x >= 0 && y >= 0 && x < b.w && y < b.h && dekking(FONT[ch], (x - p.x) / s - cx, (y - y0) / s, s) > 0.8) licht.push(b.g[y * b.w + x]);
      cx += breedte(ch);
    }
    if (licht.length < 4) return p;
    licht.sort((a, c) => a - c);
    const wit = Math.max(110, licht[licht.length >> 1]), kolom = new Float32Array(b.w);
    const y1 = Math.max(0, Math.round(y0)), y2 = Math.min(b.h, Math.round(y0 + 8 * s)), r = Math.round(3 * s), van = Math.max(0, Math.floor(p.x) - 4), tot = Math.min(b.w, Math.ceil(p.x + 175 * s));
    for (let x = van; x < tot; x += 2) {
      const v = [];
      for (let xx = Math.max(0, x - r); xx <= Math.min(b.w - 1, x + r); xx++) for (let y = y1; y < y2; y++) v.push(b.g[y * b.w + xx]);
      v.sort((a, c) => a - c);
      const bg = Math.min(v[Math.floor(v.length * 0.3)], wit - 24);
      kolom[x] = (bg + wit) / 2; if (x + 1 < b.w) kolom[x + 1] = kolom[x];
    }
    return { ...p, wit, kolom };
  }
  function verfijn(b, p, meet) {
    p.score = meet(p);
    let ds = p.s * 0.02, dx = 0.5;
    for (let ronde = 0; ronde < 7; ronde++) {
      let beter = true, n = 0;
      while (beter && n++ < 8) {
        beter = false;
        for (const [k, d] of [["s", ds], ["s", -ds], ["x", dx], ["x", -dx], ["y", dx], ["y", -dx]]) {
          const q = { ...p }; if (k === "y") { q.yf += d; if (q.yx !== undefined) q.yx += d; } else q[k] += d;
          q.score = meet(q); if (q.score > p.score + 1e-4) { p = q; beter = true; }
        }
      }
      ds /= 2; dx /= 2;
    }
    return p;
  }

  /** De regel "x: a y: b z: c" als meest passende tekst (beam search met de vaste vorm van de regel). */
  function ontcijfer(b, p0) {
    const p = ijk(b, p0, "x: ", p0.yx);
    const DEEL = ["x: ", " y: ", " z: "];
    let bundel = [{ t: DEEL[0], cx: lengte(DEEL[0]), sc: tekst(b, p, DEEL[0], 0, p.yx), deel: 0, fase: 0, n: 0 }], klaar = [];
    const cache = new Map();
    const m = (ch, cx) => { const k = ch + cx; let v = cache.get(k); if (v === undefined) { v = past(b, p, ch, cx, p.yx); cache.set(k, v); } return v; };
    for (let stap = 0; stap < 40 && bundel.length; stap++) {
      const nieuw = [];
      for (const q of bundel) {
        const mag = q.fase === 0 ? "-0123456789" : q.fase === 1 ? (q.n >= 8 ? "." : "0123456789.") : q.fase === 2 ? "0123456789" : "";
        for (const ch of mag) {
          if (q.fase === 1 && ch === "." && q.n === 0) continue;
          const sc = q.sc + m(ch, q.cx);
          const r = { t: q.t + ch, cx: q.cx + breedte(ch), sc, deel: q.deel, fase: ch === "." ? 2 : ch === "-" ? 1 : q.fase === 2 ? 3 : 1, n: ch === "-" || ch === "." ? q.n : q.n + 1 };
          if (r.fase === 3) {
            // Achter de regel staat niets: anders wint "-3.1" van "-3071.5", want de rest van het getal telde nergens mee.
            if (q.deel === 2) { r.tekst = r.sc; r.sc += leeg(b, p, r.cx, 14, p.yx); r.vol = r.cx + 14; klaar.push(r); continue; }
            const v = DEEL[q.deel + 1]; r.sc += tekst(b, p, v, r.cx, p.yx); r.t += v; r.cx += lengte(v); r.deel++; r.fase = 0; r.n = 0;
          }
          nieuw.push(r);
        }
      }
      // Vergelijk per letterpixel, want de kandidaten zijn niet even lang.
      const zien = new Map(); bundel = [];
      nieuw.sort((a, c) => c.sc / c.cx - a.sc / a.cx);
      for (const r of nieuw) { const k = r.cx + "|" + r.deel + "|" + r.fase; const c = zien.get(k) || 0; if (c < 3) { zien.set(k, c + 1); bundel.push(r); } if (bundel.length >= 60) break; }
    }
    if (!klaar.length) return null;
    // Allemaal tot hetzelfde punt vergelijken, anders heeft een kort getal minder te bewijzen dan een lang getal.
    const eind = Math.max(...klaar.map((q) => q.vol));
    for (const q of klaar) q.eerlijk = q.tekst + leeg(b, p, q.cx, eind - q.cx, p.yx);
    klaar.sort((a, c) => c.eerlijk - a.eerlijk);
    const g = klaar[0];
    const d = g.t.match(/-?\d+\.\d/g).map(Number);
    return { x: d[0], y: d[1], z: d[2], t: g.t, zeker: g.sc / (g.vol * 8), inkt: klopt(b, p, g.t, 0, p.yx) };
  }
  function richting(b, p0) {
    const p = ijk(b, p0, "Facing: ", p0.yf);
    const cx = lengte("Facing: "); let beste = null;
    for (const [r, as] of Object.entries(RICHTINGEN)) {
      const t = r + " (" + as + ")", sc = tekst(b, p, t, cx, p.yf) / (lengte(t) * 8);
      if (!beste || sc > beste.sc) beste = { r, sc };
    }
    return beste && beste.sc > 0.3 ? beste.r.toLowerCase() : "";
  }
  /** Eén beeld lezen met een eerder gevonden plek. null als de regel er niet (goed) staat. */
  function lees(b, p) {
    const r = ontcijfer(b, p);
    if (!r || r.zeker < 0.72 || r.inkt < 0.4 || r.y < -80 || r.y > 2000) return null;
    return { x: r.x, y: r.y, z: r.z, kant: richting(b, p), zeker: Math.round(r.zeker * 100) / 100, inkt: Math.round(r.inkt * 100) / 100 };
  }

  /** Losse metingen [{t,x,y,z,…}] opschonen: een meting die nergens bij past is verkeerd gelezen. Een sprong (portaal,
   * teleport) blijft staan als de metingen erna daar ook zijn. */
  function schoon(rij, max = 60) {
    const kan = (a, c) => Math.hypot(a.x - c.x, a.y - c.y, a.z - c.z) <= max * Math.max(0.3, Math.abs(c.t - a.t)) + 3;
    return rij.filter((q, i) => {
      const buur = [rij[i - 2], rij[i - 1], rij[i + 1], rij[i + 2]].filter(Boolean);
      return !buur.length || buur.some((n) => kan(n, q));
    });
  }
  /** De beste plek uit een paar beelden van dezelfde video: die waarmee de meeste beelden goed te lezen zijn. */
  function kies(beelden, plekken) {
    let beste = null;
    for (const p of plekken) { let som = 0; for (const b of beelden) { const r = lees(b, p); if (r) som += r.zeker; } if (som > 0 && (!beste || som > beste.som)) beste = { p, som }; }
    return beste && beste.p;
  }
  return { zoek, lees, schoon, kies, VENSTER };
})();
if (typeof module !== "undefined") module.exports = Lezer;
