package nl.timon.aispeler;

import com.google.gson.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/** Instellingen in config/timon-aispeler/instellingen.json. Velden die ontbreken krijgen de standaardwaarde. */
final class Config {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    /** OpenAI-compatibel adres van Ollama, LM Studio of iets dergelijks. Standaard Ollama op deze pc; werkt dat niet,
     * dan Ollama op de MS-S1 Max (http://ms-s1:11434), en anders zoekt hij een taalmodel-server in het thuisnetwerk (Planner.findOnNetwork). */
    static final String OLLAMA = "http://localhost:11434/v1", MS_S1 = "http://ms-s1:11434/v1";
    String adres = OLLAMA;
    /** Leeg betekent: kies zelf het beste geïnstalleerde model (zie Planner.pick). */
    String model = "";
    /** Alleen nodig als de server een sleutel vraagt. Blijft lokaal. */
    String sleutel = "";
    String voorvoegsel = "@ai";
    int wachttijdSeconden = 120;
    boolean opnameStandaardAan = true;
    /** Aan: elke opdracht stap voor stap door het taalmodel (trager). Uit (standaard): opdrachten gaan direct naar de
     * ingebouwde vaardigheden; stap voor stap alleen met "@ai zelf ...". */
    boolean stapVoorStap = false;
    /** Naambordjes boven kisten met een label tonen in de wereld. */
    boolean kistlabelsTonen = true;
    /** Grote smelter tijdelijk niet gebruiken (timon 25-12: "de grote smelter doet het even niet"). */
    boolean smelterUit = false;
    /** Ontbreekt er iets voor een schematic of craftopdracht: mag hij het zelf uit de wereld halen (graven, hakken)?
     * Standaard aan (timon 22-12: "birch gaan hakken bij de dichtstbijzijnde boom", ook steensoorten), maar nooit binnen 48
     * blokken van je basis, kisten of labels en nooit naast iets gebouwds. */
    boolean zelfGraven = true;
    /** Mag de bot timons netherite tools en wapens gebruiken? Voorlopig niet (24-12: "nu even niet, straks natuurlijk wel"). */
    boolean netheriteLenen = false;
    /** Legt de bot zelf verbanden (farms en machines) uit wat hij jou ziet doen? Standaard niet (timon 24-12: "hij hoeft niet steeds
     * zelf de links te leggen, ik kan het hem beter vertellen"): dat gaat met een video, "kijk je mee" of gewoon zeggen. */
    boolean zelfVerbanden = false;
    /** Webinterface ook openen op een andere pc in je eigen thuisnetwerk (met de sleutel in de link). Standaard alleen deze pc. */
    boolean webThuisnetwerk = false;
    /** Vaste sleutel voor de webinterface zodra die in het thuisnetwerk open staat, zodat je link blijft werken. Blijft lokaal. */
    String webSleutel = "";
    /** Map voor opnames, bijvoorbeeld "D:/minecraft-opnames". Leeg betekent &lt;minecraft&gt;/aispeler/opnames. */
    String opnameMap = "";
    int maxOpnameMbPerServer = 4096;
    /** Servers (als anonieme sleutel) waar je bevestigd hebt dat een bot mag. Singleplayer mag altijd. */
    Set<String> toegestaneServers = new TreeSet<>();

    static Config read(Path file) {
        Config c = new Config();
        try {
            if (Files.isRegularFile(file)) {
                Config r = JSON.fromJson(Files.readString(file, StandardCharsets.UTF_8), Config.class);
                if (r != null) c = r;
            }
        } catch (Exception e) { AiSpeler.LOG.warn("Instellingen niet ingelezen, standaard gebruikt", e); }
        c.fix();
        write(file, c);
        return c;
    }
    void fix() {
        if (adres == null || adres.isBlank()) adres = OLLAMA;
        adres = adres.strip();
        while (adres.endsWith("/")) adres = adres.substring(0, adres.length() - 1);
        if (!adres.matches("https?://.+")) adres = "http://" + adres;
        if (!adres.endsWith("/v1")) adres = adres + "/v1";
        if (model == null) model = "";
        if (sleutel == null) sleutel = "";
        if (webSleutel == null) webSleutel = "";
        if (voorvoegsel == null || voorvoegsel.isBlank()) voorvoegsel = "@ai";
        if (wachttijdSeconden < 10 || wachttijdSeconden > 600) wachttijdSeconden = 120;
        if (maxOpnameMbPerServer < 64) maxOpnameMbPerServer = 64;
        if (toegestaneServers == null) toegestaneServers = new TreeSet<>();
        if (opnameMap == null) opnameMap = "";
        opnameMap = opnameMap.strip();
    }
    /** De map voor opnames: de ingestelde map (~ mag voor je thuismap), anders de standaard. */
    Path recordings(Path fallback) {
        if (opnameMap.isEmpty()) return fallback;
        String p = opnameMap.startsWith("~") ? System.getProperty("user.home") + opnameMap.substring(1) : opnameMap;
        return Path.of(p).toAbsolutePath().normalize();
    }
    static void write(Path file, Config c) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, JSON.toJson(c), StandardCharsets.UTF_8);
        } catch (Exception e) { AiSpeler.LOG.warn("Instellingen niet opgeslagen", e); }
    }
}
