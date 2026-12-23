package nl.timon.aispeler;

import java.util.*;

/** Elke shulker een eigen ID, en bijhouden waar hij is: in welke kist, neergezet, of in je inventaris. De server geeft
 * shulkers geen eigen nummer, dus de mod volgt ze via wat hij ziet: welke shulkers (kleur + inhoud) waar liggen als
 * een kist opengaat, wat er in je inventaris zit, en welke shulker neergezet staat. Zijn er twee gelijke kandidaten
 * (zelfde kleur, zelfde inhoud), dan kiest hij er een en zet hij "onzeker" erbij in plaats van te doen alsof hij het weet. */
final class Shulkers {
    private Shulkers() {}

    /** plek: "kist", "neergezet", "inventaris" of "onbekend". inhoud zonder "minecraft:". */
    record Rec(String id, String kleur, String print, String plek, String dim, int x, int y, int z, boolean zeker, long gezien) {
        Rec at(String plek, String dim, int x, int y, int z, boolean zeker, long now) { return new Rec(id, kleur, print, plek, dim, x, y, z, zeker, now); }
        Rec withPrint(String p) { return new Rec(id, kleur, p, plek, dim, x, y, z, zeker, gezien); }
        Rec named(String n) { return new Rec(n, kleur, print, plek, dim, x, y, z, zeker, gezien); }
        boolean here(String plek, String dim, int x, int y, int z) {
            return this.plek.equals(plek) && (plek.equals("inventaris") || this.dim.equals(dim) && this.x == x && this.y == y && this.z == z);
        }
        String waar() {
            return switch (plek) {
                case "inventaris" -> "in je inventaris";
                case "kist" -> "in kist " + x + " " + y + " " + z;
                case "neergezet" -> "neergezet op " + x + " " + y + " " + z;
                default -> "onbekend (laatst " + (dim.isEmpty() ? "?" : x + " " + y + " " + z) + ")";
            };
        }
    }
    /** Leeg = alleen de kleur, geen inhoud. Een lege shulker die nooit gebruikt is, krijgt geen ID. */
    static boolean empty(String print) { return print.indexOf('|') < 0; }
    static String color(String print) { int i = print.indexOf('|'); return (i < 0 ? print : print.substring(0, i)).replace("_shulker_box", "").replace("shulker_box", "paars"); }

    /** Wat je ziet op één plek: deze shulkers (prints) liggen hier. Werkt de lijst bij en geeft terug welke records hier
     * nu liggen. Bij "neergezet" is er precies één, en mag de inhoud veranderd zijn (je deed er iets in of uit). */
    static List<Rec> observe(Map<String, Rec> all, String plek, String dim, int x, int y, int z, List<String> prints, long now) {
        var seen = new ArrayList<>(prints);
        var result = new ArrayList<Rec>();
        var here = new ArrayList<Rec>();
        for (var r : all.values()) if (r.here(plek, dim, x, y, z)) here.add(r);
        // 1. Wat hier al lag met dezelfde inhoud.
        for (var it = seen.iterator(); it.hasNext(); ) {
            String p = it.next();
            Rec m = here.stream().filter(r -> r.print().equals(p)).findFirst().orElse(null);
            if (m == null) continue;
            here.remove(m); it.remove();
            var u = m.at(plek, dim, x, y, z, m.zeker(), now); all.put(u.id(), u); result.add(u);
        }
        // Neergezette shulker: zelfde plek = zelfde shulker, ook als de inhoud anders is.
        if (plek.equals("neergezet") && seen.size() == 1 && here.size() == 1) {
            var m = here.removeFirst();
            var u = m.withPrint(seen.removeFirst()).at(plek, dim, x, y, z, m.zeker(), now);
            all.put(u.id(), u); result.add(u);
        }
        // 2. Wat hier niet meer ligt: weg (later weer gevonden in je inventaris of ergens anders).
        for (var r : here) all.put(r.id(), r.at("onbekend", r.dim(), r.x(), r.y(), r.z(), false, now));
        // 3. Nieuw hier: eerst uit je inventaris (jij of de AI verplaatste hem), dan een die zoek is, dan van een andere plek.
        //    Een lege shulker ziet er hetzelfde uit als elke andere lege van die kleur: daarvoor geen ID overnemen (dan zou
        //    een nummer op uiterlijk alleen naar een andere shulker springen) en ook geen nieuw ID geven (nog nooit gebruikt).
        for (String p : seen) {
            if (empty(p)) continue;
            var cands = all.values().stream().filter(r -> r.print().equals(p) && !result.contains(r)).toList();
            Rec m = pick(cands, "inventaris");
            if (m == null) m = pick(cands, "onbekend");
            if (m == null && plek.equals("inventaris")) m = pick(cands, "neergezet");
            // Neerzetten kan alleen vanuit je inventaris: een shulker die zeker nog in een kist ligt is het dan niet (gezien:
            // een nieuwe shulker met toevallig dezelfde 3 zwart glas kreeg het nummer van die in de kist, twee keer 88).
            if (m == null) m = cands.stream().filter(r -> !r.plek().equals("inventaris") && !(plek.equals("neergezet") && r.zeker() && !r.plek().equals("onbekend"))).findFirst().orElse(null);
            Rec u;
            if (m == null) u = new Rec(nextId(all), color(p), p, plek, dim, x, y, z, true, now);
            else {
                final Rec mm = m;
                long same = cands.stream().filter(r -> r.plek().equals(mm.plek())).count();
                u = m.at(plek, dim, x, y, z, m.zeker() && same == 1, now);
            }
            all.put(u.id(), u); result.add(u);
        }
        return result;
    }
    private static Rec pick(List<Rec> cands, String plek) { return cands.stream().filter(r -> r.plek().equals(plek)).findFirst().orElse(null); }
    /** Volgend nummer: 1, 2, 3, ... Een nummer komt nooit terug, ook niet als een shulker weg is of een andere naam kreeg
     * (anders wijst "shulker 5" ineens naar een andere). */
    static int counter = 0;
    static String nextId(Map<String, Rec> all) {
        int n = counter + 1;
        for (var k : all.keySet()) if (k.matches("\\d{1,6}")) n = Math.max(n, Integer.parseInt(k) + 1);
        while (all.containsKey(String.valueOf(n))) n++;
        counter = n;
        return String.valueOf(n);
    }
    static boolean auto(String id) { return id.matches("\\d{1,6}"); }
    /** Deze naam, of met -2, -3 erachter als hij al bestaat. */
    static String unique(Map<String, Rec> all, String naam) {
        if (!all.containsKey(naam)) return naam;
        for (int i = 2; ; i++) if (!all.containsKey(naam + "-" + i)) return naam + "-" + i;
    }
    /** Een andere naam (ID) geven. Fout als de naam al bestaat. */
    static Rec rename(Map<String, Rec> all, String id, String naam) {
        naam = naam.strip();
        if (naam.isEmpty() || naam.length() > 40) throw new IllegalArgumentException("Een naam van 1 tot 40 tekens.");
        var r = all.get(id);
        if (r == null) throw new IllegalArgumentException("Die shulker ken ik niet.");
        if (!naam.equals(id) && all.containsKey(naam)) throw new IllegalArgumentException("Er is al een shulker met de naam " + naam + ".");
        all.remove(id);
        var u = r.named(naam); all.put(naam, u);
        return u;
    }
}
