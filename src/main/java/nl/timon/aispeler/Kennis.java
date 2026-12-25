package nl.timon.aispeler;

import java.util.*;

/** Wat er tijdens maanden testen geleerd is, voor het taalmodel van de speler. Alleen algemene kennis: plekken, namen en
 * prijzen van een server staan in het geheugen op de pc. Per vraag gaan alleen de regels mee die erbij passen, zodat het
 * antwoord snel blijft. Wat altijd hetzelfde is hoort in code; hier staat wat een afweging vraagt. */
final class Kennis {
    private Kennis() {}
    record Regel(String woorden, String tekst) {}
    static final List<Regel> REGELS = List.of(
        new Regel("gat vast plek voortgang route pad", "Zit ik in een gat of vind ik geen route, ga dan eerst naar open ruimte en maak daar pas een nieuw plan. Steeds dezelfde route opnieuw proberen helpt niet."),
        new Regel("niets bij erbij mikken hakken ore quartz clay sand", "Komt er tijdens het minen niets bij, dan is dit block niet te raken of ligt de buit onbereikbaar. Een andere ader levert meer op dan blijven proberen."),
        new Regel("clay water nat lucht", "Clay ligt onder water. Met Respiration en genoeg eten mag ik het water in. Bij weinig lucht of levens kom ik eerst boven."),
        new Regel("sand gravel dirt water strand beach droge", "Sand en dirt haal ik op een droge plek, minstens 3 blocks van water. Loopt het gat vol water, dan ga ik naar een andere plek, liefst een desert."),
        new Regel("rondjes draait circling tree boom route", "Draai ik rondjes of vlieg ik steeds langs dezelfde bomen, dan kies ik bij het minen een andere plek en onderweg een nieuwe route."),
        new Regel("lava bucket buckets scheppen", "Lava buckets vul ik alleen als ik stilsta op vaste grond, minstens 2 blocks van de lava, nooit vliegend."),
        new Regel("cobweb cobwebs shears mineshaft spawner", "Cobweb haal ik met shears uit een mineshaft, nooit vlak bij een spawner. Met een sword krijg ik alleen string."),
        new Regel("pumpkin pumpkins seeds zoeken nergens gevonden biome", "Ligt iets niet om mij heen, dan kijk ik in alles wat geladen is en vlieg daarna steeds 256 blocks verder. Pumpkin seeds craft ik van wilde pumpkins."),
        new Regel("lava nether vuur brand vliegen", "In de nether vlieg ik minstens 5 blocks boven lava en om een lavafall heen. Doelen op of boven y 128 zijn van onder het bedrock niet bereikbaar."),
        new Regel("nether quartz netherrack brick soul glowstone reis", "Doe alles wat uit de nether komt in één reis. Neem eten en ongeveer 15 vrije vakken mee."),
        new Regel("kist chest geen ontbreekt mis shulker", "Ligt iets niet in de chests dichtbij, kijk dan eerst in chests ver weg, in shulkers en in de andere dimensie voordat je het gaat minen."),
        new Regel("smelter smelten furnace glass stone steen uitvoer invoer", "Zet grote hoeveelheden als eerste in de smelter en doe intussen iets anders. In de invoer mogen alleen smeltbare items, nooit brandstof. Zit de smelter vast, spoel hem dan door met cobblestone. Zit de uitvoer vol, haal die dan leeg."),
        new Regel("materialen schematic lijst volgorde verzamel", "Volgorde: smelten, dan reizen naar de nether, dan craften, en kleine dingen van ver weg als laatste. Eén item dat niet lukt mag de rest niet ophouden."),
        new Regel("item overslaan gather craften ontbreekt", "Lukt een item na twee verschillende manieren niet, laat het dan zitten, doe de rest en meld aan het eind wat ontbreekt en waarom."),
        new Regel("enchant enchanten boek book anvil mending grindstone gear armor", "Enchanten: maak extra diamond stukken, enchant ze op de table, haal slechte uitkomsten weg met de grindstone en voeg goede samen op het anvil. Mending pas als alle andere enchants erop zitten, netherite pas na Mending."),
        new Regel("enchant gear sword armor thorns", "Geen Knockback en geen Fire Aspect op het sword, geen Thorns op armor. Op de chestplate gewoon Protection 4."),
        new Regel("emerald emeralds villager ruilen librarian kopen boek book trade", "Boeken kopen bij een librarian is meestal sneller dan blijven enchanten. Emeralds krijg ik door iron te verkopen aan een toolsmith, armorer of weaponsmith. Een uitverkochte ruil komt pas later terug: ga naar een andere villager."),
        new Regel("debris netherite scrap ancient", "Ancient debris zit het meest rond y 15. Graaf gangen met een dak en laat waardevolle eigen gear in een chest achter voordat ik ga."),
        new Regel("vol inventaris ruimte opslag", "Is de inventaris vol, gooi dan steen- en netherrackpuin weg of leg weg wat niet bij de opdracht hoort. Gereedschap en eten blijven bij me."),
        new Regel("mobs zombie skeleton creeper vechten levens vluchten village dorp", "Bij 9 levens of minder, of bij een creeper die sist, vlieg ik omhoog buiten bereik, eet ik en ga ik pas verder met 16 levens. Anders vecht ik door tot er geen mobs meer dichtbij zijn."),
        new Regel("creeper smelter base kist wachten nacht ontploffen gebouw", "Een creeper binnen 12 blokken bij iets gebouwds lok ik weg naar open grond en daar val ik hem aan. Nooit stil blijven wachten met een creeper in de buurt."),
        new Regel("nacht slapen mobs phantom levens", "Slaap 's nachts eerst als er een bed bij de basis is. Bij weinig levens eerst eten en weg van de mobs."));

    /** De regels die het best passen, hooguit max. Zonder overeenkomst: niets. */
    static List<String> pick(String text, int max) {
        var words = new HashSet<>(Arrays.asList(text.toLowerCase(Locale.ROOT).split("[^a-z]+")));
        record Hit(int n, String t) {}
        var hits = new ArrayList<Hit>();
        for (var r : REGELS) {
            int n = 0; for (var w : r.woorden().split(" ")) if (words.contains(w)) n++;
            if (n > 0) hits.add(new Hit(n, r.tekst()));
        }
        hits.sort(Comparator.comparingInt((Hit h) -> -h.n()));
        return hits.stream().limit(max).map(Hit::t).toList();
    }
    static String block(String text, int max) {
        var l = pick(text, max);
        return l.isEmpty() ? "" : "Wat ik eerder leerde:\n- " + String.join("\n- ", l) + "\n";
    }
}
