package nl.timon.aispeler;

import com.google.gson.*;
import java.util.*;

/** De AI speelt zelf: het taalmodel krijgt een doel, ziet de situatie en kiest steeds een paar kleine stappen. Daarna
 * ziet het wat er gebeurde (gelukt, mislukt, wat de AI zei) en kiest het de volgende stappen, tot het doel bereikt is.
 * Wat lukte, bewaart het als eigen vaardigheid; die kan het later in één keer opnieuw gebruiken. Snelle besturing,
 * veiligheid en de noodstop blijven in de mod zelf. */
final class Agent {
    static final int MAX_TURNS = 30;
    record Turn(String denk, String stappen, String uitkomst, boolean gelukt) {}

    final String goal;
    final List<Turn> turns = new ArrayList<>();
    final List<String> log = new ArrayList<>();
    String pendingDenk = "", pendingSteps = "";
    boolean finishAfter, riskOk, running, waiting;
    String answer; // antwoord van de speler op een vraag van de AI

    Agent(String goal) { this.goal = goal; }

    void note(String line) {
        if (!running) return;
        if (line.length() > 220) line = line.substring(0, 220) + "…";
        log.add(line);
        while (log.size() > 12) log.removeFirst();
    }
    /** De beurt is klaar: wat gebeurde er? */
    void outcome(boolean ok, String extra) {
        var sb = new StringBuilder(ok ? "gelukt" : "MISLUKT");
        if (extra != null && !extra.isBlank()) sb.append(": ").append(extra);
        if (!log.isEmpty()) sb.append(" | AI zei: ").append(String.join(" / ", log));
        turns.add(new Turn(pendingDenk, pendingSteps, sb.toString(), ok));
        log.clear(); running = false;
    }
    /** Alle stappen van de beurten die lukten, samen: dat is de vaardigheid voor dit doel. */
    String skillSteps() {
        var all = new JsonArray();
        for (var t : turns) if (t.gelukt()) for (var e : JsonParser.parseString(t.stappen()).getAsJsonArray()) all.add(e);
        return all.size() == 0 ? null : all.toString();
    }
    static String skillName(String goal) {
        String n = goal.toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}0-9 ]", " ").replaceAll("\\s+", " ").strip();
        return n.length() > 60 ? n.substring(0, 60).strip() : n;
    }
    /** Eigen vaardigheden die op het doel lijken (gedeelde woorden), beste eerst. */
    static List<Map.Entry<String, Memory.Skill>> relevant(String goal, Map<String, Memory.Skill> skills, int max) {
        var words = new HashSet<>(Arrays.asList(skillName(goal).split(" ")));
        words.removeIf(w -> w.length() < 3);
        var scored = new ArrayList<Map.Entry<String, Memory.Skill>>();
        for (var e : skills.entrySet()) {
            long shared = Arrays.stream(e.getKey().split(" ")).filter(words::contains).count();
            if (shared > 0 && e.getValue().gelukt() > e.getValue().mislukt()) scored.add(e);
        }
        scored.sort(Comparator.comparingLong((Map.Entry<String, Memory.Skill> e) -> -Arrays.stream(e.getKey().split(" ")).filter(words::contains).count())
            .thenComparingInt(e -> -e.getValue().gelukt()));
        return scored.size() > max ? scored.subList(0, max) : scored;
    }
    /** Het bericht aan het taalmodel voor de volgende beurt. */
    String prompt(String situation, Map<String, Memory.Skill> skills) {
        var sb = new StringBuilder("Situatie nu:\n").append(situation).append("\n\nDoel van de speler: ").append(goal).append('\n');
        var rel = relevant(goal, skills, 6);
        if (!rel.isEmpty()) {
            sb.append("\nJouw eigen vaardigheden die hierop lijken (eerder gelukt; gebruik met {\"actie\":\"vaardigheid\",\"naam\":\"<naam>\"} of pas ze aan):\n");
            for (var e : rel) {
                String st = e.getValue().stappen();
                sb.append("- ").append(e.getKey()).append(" (").append(e.getValue().gelukt()).append("x gelukt): ").append(st.length() > 500 ? st.substring(0, 500) + "…" : st).append('\n');
            }
        }
        // Bronnen: vaardigheden die iets opleveren (een farm gebruiken, iets halen). Altijd zichtbaar, zodat hij ze inzet als hij dat nodig heeft.
        var sources = new ArrayList<String>();
        for (var e : skills.entrySet()) {
            String d = e.getValue().doel(); int i = d.indexOf("levert op: ");
            if (i >= 0 && e.getValue().gelukt() > e.getValue().mislukt() && rel.stream().noneMatch(r -> r.getKey().equals(e.getKey())))
                sources.add("- " + d.substring(i + 11).replaceAll(" \\(.*$", "") + " ← vaardigheid \"" + e.getKey() + "\"");
        }
        if (!sources.isEmpty()) sb.append("\nWaar je dingen vandaan haalt (de speler deed het voor; gebruik de vaardigheid als je dat nodig hebt):\n").append(String.join("\n", sources.stream().limit(12).toList())).append('\n');
        if (!turns.isEmpty()) {
            sb.append("\nWat je al deed voor dit doel:\n");
            int from = Math.max(0, turns.size() - 8);
            for (int i = from; i < turns.size(); i++) {
                var t = turns.get(i);
                sb.append(i + 1).append(". ").append(t.denk().isBlank() ? "" : "(" + t.denk() + ") ").append(t.stappen()).append(" → ").append(t.uitkomst()).append('\n');
            }
        }
        if (answer != null) { sb.append("\nDe speler antwoordde op je vraag: ").append(answer).append('\n'); answer = null; }
        sb.append("\nBeurt ").append(turns.size() + 1).append(" van hooguit ").append(MAX_TURNS).append(". Wat doe je nu?");
        return sb.toString();
    }
}
