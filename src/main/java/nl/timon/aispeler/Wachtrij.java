package nl.timon.aispeler;

import com.google.gson.*;
import java.util.*;

/** Opdrachten die nog komen: "als je klaar bent, doe dan ...", en werk dat even opzij ging voor iets wat eerst moest. */
final class Wachtrij {
    /** json: de stappen zoals het taalmodel ze gaf (leeg: tekst is een gewoon commando). rest: half werk, met de taak erbij; na opnieuw opstarten is dat weg en begint de opdracht opnieuw. */
    /** vorige: van vóór het opnieuw opstarten. Die begint pas als jij "verder" zegt, niet vanzelf na een andere opdracht. */
    record Taak(String naam, String tekst, String json, Brain.Rest rest, boolean vorige) { Taak(String naam, String tekst, String json, Brain.Rest rest) { this(naam, tekst, json, rest, false); } }
    private final ArrayDeque<Taak> rij = new ArrayDeque<>();
    synchronized void achteraan(Taak t) { if (rij.size() >= 20) throw new IllegalArgumentException("Er staan al 20 opdrachten in de wachtrij."); rij.addLast(t); }
    synchronized void vooraan(Taak t) { rij.addFirst(t); }
    synchronized void opPlek(int i, Taak t) { var l = new ArrayList<>(rij); l.add(Math.max(0, Math.min(i, l.size())), t); rij.clear(); rij.addAll(l); }
    /** De eerste die mag beginnen, of null als er alleen nog werk van vóór het opstarten ligt. */
    synchronized Taak volgende() { for (var i = rij.iterator(); i.hasNext(); ) { var t = i.next(); if (!t.vorige()) { i.remove(); return t; } } return null; }
    /** "Verder": ook het werk van vóór het opstarten mag weer. */
    synchronized void vrij() { var l = rij.stream().map(t -> new Taak(t.naam(), t.tekst(), t.json(), t.rest())).toList(); rij.clear(); rij.addAll(l); }
    synchronized boolean leeg() { return rij.isEmpty(); }
    synchronized void wis() { rij.clear(); }
    synchronized List<Taak> alles() { return List.copyOf(rij); }
    /** Op nummer (vanaf 1) of op (een deel van) de naam. Geeft de naam terug, of null. */
    synchronized String weg(String wat) {
        var l = new ArrayList<>(rij); int i = zoek(wat, l.stream().map(Taak::naam).toList());
        if (i < 0) return null;
        var t = l.remove(i); rij.clear(); rij.addAll(l); return t.naam();
    }
    /** Welke naam het best past bij wat hij zei: op nummer, dan zoveel mogelijk gelijke woorden. -1: geen. */
    static int zoek(String wat, List<String> namen) {
        String w = wat == null ? "" : wat.toLowerCase(Locale.ROOT).strip();
        if (w.matches("\\d{1,2}")) { int n = Integer.parseInt(w); return n >= 1 && n <= namen.size() ? n - 1 : -1; }
        int best = -1, hoogst = 0;
        for (int i = 0; i < namen.size(); i++) {
            String n = namen.get(i).toLowerCase(Locale.ROOT); int s = 0;
            for (var x : w.split("[^\\p{L}0-9]+")) if (x.length() > 3 && !GEWOON.contains(x) && (n.contains(x) || x.endsWith("s") && n.contains(x.substring(0, x.length() - 1)))) s++;
            if (s > hoogst) { hoogst = s; best = i; }
        }
        return best;
    }
    private static final Set<String> GEWOON = Set.of("materials", "materialen", "schematic", "schematics", "voor", "deze", "alle", "kist", "halen", "maken", "opdracht", "shulkers");
    synchronized String toJson() { return toJson(null); }
    synchronized String toJson(Taak lopend) {
        var a = new JsonArray(); var alles = new ArrayList<>(rij); if (lopend != null) alles.addFirst(lopend);
        for (var t : alles) { var o = new JsonObject(); o.addProperty("naam", t.naam()); o.addProperty("tekst", t.tekst()); o.addProperty("json", t.json()); a.add(o); }
        return a.toString();
    }
    static Wachtrij fromJson(String s) {
        var w = new Wachtrij();
        try {
            for (var e : JsonParser.parseString(s).getAsJsonArray()) {
                var o = e.getAsJsonObject(); w.rij.addLast(new Taak(o.get("naam").getAsString(), o.get("tekst").getAsString(), o.get("json").getAsString(), null, true));
            }
        } catch (RuntimeException e) { }
        return w;
    }
}
