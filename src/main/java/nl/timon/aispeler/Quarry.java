package nl.timon.aispeler;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/** Cobbled deepslate per chunk uitmijnen (timon 26-12): eerst één chunk helemaal, dan de volgende ernaast. Van y 0 omlaag in lagen van
 * drie, tot één laag boven de eerste bedrock (die laag blijft, de bedrock zie je wel). Alleen cobbled deepslate, diamonds en lapis
 * houden; de rest gooit hij weg. Nooit bij een deep dark (sculk), nooit binnen 150 blokken van je bases of bij iets gebouwds. Lava en
 * water maakt Skills.Mine dicht of slaat hij over; spawners breekt hij mee. Is de inventaris vol, dan naar huis: in shulkers en die in
 * dubbele kisten met het label (via Gather), en terug naar dezelfde plek. Voortgang (chunk en laag) in aispeler/mijn.txt. */
final class Quarry implements Skills.Task {
    static final Set<String> KEEP = Set.of("minecraft:cobbled_deepslate", "minecraft:diamond", "minecraft:lapis_lazuli");
    private final Brain b; private final String item, kist; private final int total;
    private int cx = Integer.MIN_VALUE, cz, y, done, fails, phase, chunks, moves; private Skills.Task sub; private final long start = System.currentTimeMillis();
    private static final int TOP = -4; // onder y 0 is het echt deepslate (op y -2..0 nog half stone)

    Quarry(Brain b, String item, int total, String kist) { this.b = b; this.item = item; this.total = total; this.kist = kist; load(); }

    public String titel() { return "Deepslate mijnen per chunk (" + done + "/" + total + ", chunk " + (cx == Integer.MIN_VALUE ? "?" : cx + "," + cz) + ", laag " + y + ")"; }
    public String doing() { return sub != null ? sub.doing() : ""; }
    public void reset() { if (sub != null) sub.reset(); }
    @Override public boolean unstick(String why) { if (sub instanceof Skills.Mine) { sub = null; phase = 2; return true; } return sub != null && sub.unstick(why); }

    /** Laagste laag die ik hak: één boven de hoogste bedrock in deze chunk (normaal y -59). */
    static int floor(Minecraft c, int cx, int cz) {
        var l = c.level; int lowest = l.getMinY(); int top = lowest;
        var q = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) for (int yy = lowest; yy < lowest + 8; yy++)
            if (l.getBlockState(q.set(cx * 16 + x, yy, cz * 16 + z)).is(Blocks.BEDROCK)) top = Math.max(top, yy);
        return top + 1 + 1; // de laag direct boven de hoogste bedrock blijft staan
    }
    /** Mag ik in deze chunk mijnen: geen deep dark of sculk, niet bij je bases, niets gebouwds. */
    static boolean okChunk(Minecraft c, int cx, int cz) { return why(c, cx, cz) == null; }
    /** Echt door spelers gebouwd (geen ores: "redstone" in redstone_ore maakte eerst elke chunk "gebouwd"; mineshafts mogen). */
    static boolean playerBlock(String id) {
        return id.matches("minecraft:(.*_wool|.*concrete.*|.*_bed|.*glass.*|chest|trapped_chest|barrel|furnace|blast_furnace|smoker|.*shulker_box|hopper|piston|sticky_piston|observer|dispenser|dropper|redstone_lamp|crafting_table|.*_sign|.*_hanging_sign|lantern|soul_lantern|torch|wall_torch|beacon|enchanting_table|anvil|.*_carpet|.*terracotta|repeater|comparator|redstone_wire|lever|.*_door|.*_trapdoor)");
    }
    /** Waarom deze chunk niet mag, of null. */
    static String why(Minecraft c, int cx, int cz) {
        var center = new BlockPos(cx * 16 + 8, -30, cz * 16 + 8);
        if (Resources.nearBases(center.atY(64), 150)) return "te dicht bij een base of kist";
        var biome = c.level.getBiome(center).unwrapKey().map(k -> k.identifier().getPath()).orElse("");
        if (biome.contains("deep_dark")) return "deep dark (biome)";
        var q = new BlockPos.MutableBlockPos();
        for (int x = 0; x < 16; x += 2) for (int z = 0; z < 16; z += 2) for (int yy = -58; yy <= TOP + 2; yy += 2) {
            String id = World.id(c.level.getBlockState(q.set(cx * 16 + x, yy, cz * 16 + z)));
            if (id.contains("sculk") || id.contains("reinforced_deepslate")) return "deep dark (" + id + " op " + q.toShortString() + ")";
            if (playerBlock(id)) return "gebouwd (" + id + " op " + q.toShortString() + ")";
        }
        return null;
    }

    /** Loopt er nu een mijnopdracht (ook als hij in een omhulsel zit, zoals withStore)? */
    static volatile long activeUntil;
    static boolean active() { return System.currentTimeMillis() < activeUntil; }
    public Skills.Status tick(Minecraft c, Hands h) {
        activeUntil = System.currentTimeMillis() + 5000;
        if (done >= total) return Skills.Status.done("Klaar: " + done + " " + item.replace("minecraft:", "") + " gemijnd.");
        if (!c.level.dimension().identifier().toString().equals("minecraft:overworld")) return Skills.Status.fail("Mijnen per chunk kan alleen in de overworld.");
        // Na een onderbreking (repareren, eten, slapen, mobs) sta ik boven de laag: eerst weer door mijn schacht omlaag,
        // niet een route door een grot zoeken (26-12: "geen vrije weg naar …, eerst uit het gat", op en neer tussen y 64 en 26).
        // In mijn eigen uitgehakte ruimte (onder de schachtmond, in de chunk) is dat niet nodig: daar hakt hij gewoon verder.
        boolean inRoom = cx != Integer.MIN_VALUE && c.player.getY() <= TOP + 2 && c.player.getX() >= cx * 16 - 2 && c.player.getX() < cx * 16 + 18 && c.player.getZ() >= cz * 16 - 2 && c.player.getZ() < cz * 16 + 18;
        if ((phase == 2 || sub instanceof Skills.Mine) && c.player.getY() > y + 4 && !inRoom) {
            if (sub != null) { Skills.Mine.release(c, h); Skills.Walk.stop(c, h); sub = null; }
            Log.d("MIJN", "boven de laag (y " + (int) c.player.getY() + "): eerst terug door de schacht"); phase = 1; return Skills.Status.BUSY;
        }
        if (phase == 2 || sub instanceof Skills.Mine) Skills.stayDownUntil = System.currentTimeMillis() + 3000;
        if (sub != null) {
            var s = sub.tick(c, h);
            if (s.state() == Skills.State.BEZIG) return s;
            var was = sub; sub = null;
            if (s.state() == Skills.State.OPSLAG_NODIG) { phase = 3; return Skills.Status.BUSY; }
            if (s.state() == Skills.State.KLAAR && was instanceof Descend d0) good.add(((long) d0.x << 32) | (d0.z & 0xffffffffL));
            if (s.state() == Skills.State.MISLUKT && was instanceof Descend d && good.contains(((long) d.x << 32) | (d.z & 0xffffffffL))) {
                // Deze schacht werkte al (26-12: mobs bij het gat, hij vluchtte omhoog, en de goede schacht werd opgegeven): gewoon opnieuw.
                Log.d("MIJN", "schacht bij " + d.x + "," + d.z + " werkte eerder: opnieuw proberen (" + s.info() + ")");
            } else if (s.state() == Skills.State.MISLUKT && was instanceof Descend d && d.x == sx && d.z == sz) {
                // Mijn schacht is niet in te komen (26-12: in ondiep water, geen droge grond ernaast): opgeven en een nieuwe op droog land.
                bad.add(((long) d.x << 32) | (d.z & 0xffffffffL)); Log.d("MIJN", "schacht bij " + d.x + "," + d.z + " opgegeven: " + s.info());
                sx = sz = Integer.MIN_VALUE; save();
            }
            if (s.state() == Skills.State.MISLUKT) {
                Log.d("MIJN", "stap mislukt (" + was.titel() + "): " + s.info());
                if (++fails >= 6) { save(); return Skills.Status.fail("Ik stop met mijnen: " + s.info()); }
            } else if (phase != 2) fails = 0;
            if (was instanceof Gather g) { done += g.total(); stored += g.total(); save(); report(); }
            if (was instanceof Resources.Shaft && shafting) {
                shafting = false; var mp = c.player.blockPosition();
                if (mp.getY() <= y + 1 && mp.getX() >> 4 == cx && mp.getZ() >> 4 == cz) { sx = mp.getX(); sz = mp.getZ(); good.add(((long) sx << 32) | (sz & 0xffffffffL)); save(); Log.d("MIJN", "schacht staat bij " + sx + "," + sz); }
                else if (mp.getY() >= shaftFrom - 1) {
                    // Geen blok verder (26-12: "grot, water of gravel eronder" elke 150 ms op y 36): deze kolom opgeven, een andere droge plek.
                    bad.add(((long) mp.getX() << 32) | (mp.getZ() & 0xffffffffL)); sx = sz = Integer.MIN_VALUE; save();
                    Log.d("MIJN", "schacht bij " + mp.getX() + "," + mp.getZ() + " komt niet verder dan y " + mp.getY() + ": andere plek");
                    sub = DigOut.toSurface(); return Skills.Status.BUSY;
                }
            }
            // Een laag helemaal af (niets meer te hakken): pas dan de volgende laag.
            if (was instanceof Skills.Mine m0 && s.state() == Skills.State.KLAAR && bandLow != Integer.MIN_VALUE) { y = bandLow - 1; bandLow = Integer.MIN_VALUE; wetBase = -1; save(); }
        }
        switch (phase) {
            case 0 -> { // een chunk kiezen
                if (!cleaned && Skills.free(c) < 10) { cleaned = true; sub = b.storeTask(c, st -> !KEEP.contains(Workbench.id(st))); Log.d("MIJN", "eerst mijn inventaris leeg (vrij " + Skills.free(c) + ")"); return Skills.Status.BUSY; }
                cleaned = true;
                if (cx == Integer.MIN_VALUE || !okChunk(c, cx, cz)) {
                    var me = c.player.blockPosition(); int sx = (cx == Integer.MIN_VALUE ? me.getX() : cx * 16) >> 4, sz = (cx == Integer.MIN_VALUE ? me.getZ() : cz * 16) >> 4;
                    boolean found = false;
                    // Spiraal naar buiten vanaf hier (of vanaf de vorige chunk): de eerste chunk die mag.
                    outer:
                    for (int r = 0; r < 24; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                        if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
                        if (!World.has(c.level, new BlockPos((sx + dx) * 16 + 8, 0, (sz + dz) * 16 + 8))) continue;
                        String w = why(c, sx + dx, sz + dz);
                        if (w == null) { cx = sx + dx; cz = sz + dz; found = true; break outer; }
                        if (++logged <= 12) Log.d("MIJN", "chunk " + (sx + dx) + "," + (sz + dz) + " niet: " + w);
                    }
                    if (!found) {
                        if (++moves > 8) return Skills.Status.fail("Ik vind geen chunk om te mijnen (te dicht bij je bases, deep dark of gebouwd).");
                        // Weg van de base, 160 blokken per keer, en daar even wachten tot de chunks geladen zijn.
                        var home = b.homeSpot(); var here = c.player.blockPosition();
                        double ang = home == null ? 0 : Math.atan2(here.getZ() - home.getZ(), here.getX() - home.getX());
                        if (home != null && here.distSqr(home) < 16 * 16) ang = 0;
                        var to = here.offset((int) (Math.cos(ang) * 160), 0, (int) (Math.sin(ang) * 160)).atY(120);
                        Log.d("MIJN", "geen chunk die mag in de buurt, ik kijk verderop bij " + to.toShortString());
                        sub = new Skills.Seq(List.of(Skills.travel(c, to, "verder kijken"), new Skills.Wait(3))); cx = Integer.MIN_VALUE; return Skills.Status.BUSY;
                    }
                    y = TOP; save();
                    Log.d("MIJN", "chunk " + cx + "," + cz + " gekozen");
                    b.say("Ik mijn nu chunk " + cx + ", " + cz + " uit (van y " + TOP + " omlaag tot net boven de bedrock).");
                }
                phase = 1;
            }
            case 1 -> { // erheen en omlaag door mijn eigen schacht (of een nieuwe)
                var me = c.player.blockPosition();
                if (me.getY() <= y + 1 && Math.abs(me.getX() - (cx * 16 + 8)) <= 12 && Math.abs(me.getZ() - (cz * 16 + 8)) <= 12) { phase = 2; return Skills.Status.BUSY; }
                // Al in mijn eigen ruimte (opdracht gegeven terwijl hij daar hing): recht omlaag naar de vloer.
                boolean inChunk = me.getX() >= cx * 16 - 1 && me.getX() < cx * 16 + 17 && me.getZ() >= cz * 16 - 1 && me.getZ() < cz * 16 + 17;
                if (inChunk && me.getY() <= TOP + 1 && !c.player.onGround()) { int b1 = airBottom(c, me.getX(), me.getZ(), me.getY()); if (b1 < me.getY()) { sub = new Descend(me.getX(), me.getZ(), b1); return Skills.Status.BUSY; } }
                if (inChunk && me.getY() <= TOP + 1 && c.player.onGround()) { phase = 2; return Skills.Status.BUSY; }
                // Nog onder de grond in een andere (oude) chunk: eerst naar boven (26-12: na een ondergelopen chunk dacht hij dat de
                // oude schacht de nieuwe was, 898 keer "schacht staat bij").
                // Maar niet in mijn eigen schacht (27-12: schacht net buiten de chunk, 214 keer omhoog en weer omlaag in 77 minuten).
                boolean atShaft = sx != Integer.MIN_VALUE && Math.abs(me.getX() - sx) <= 2 && Math.abs(me.getZ() - sz) <= 2;
                if (!inChunk && !atShaft && me.getY() < 40 && DigOut.deep(c)) { Log.d("MIJN", "nog onder de grond buiten de chunk: eerst naar boven"); sub = DigOut.toSurface(); return Skills.Status.BUSY; }
                // Hang of val ik al boven een open kolom (gezien 26-12: in de eigen schacht gevallen, dan "Hier land ik niet" 2x per seconde)? Dan gewoon omlaag.
                if (!c.player.onGround() && me.getX() >> 4 == cx && me.getZ() >> 4 == cz && !bad.contains(((long) me.getX() << 32) | (me.getZ() & 0xffffffffL)) && (sx == Integer.MIN_VALUE || Math.abs(me.getX() - sx) <= 1 && Math.abs(me.getZ() - sz) <= 1 || !Skills.Fly.flying(c))) {
                    int b0 = airBottom(c, me.getX(), me.getZ(), me.getY());
                    // Alleen een echte schacht (open tot in de mijn), niet gewoon lucht boven het maaiveld (26-12: op y 101 naast de schacht).
                    if (b0 < me.getY() - 4 && b0 <= TOP) { sx = me.getX(); sz = me.getZ(); sub = new Descend(me.getX(), me.getZ(), b0); return Skills.Status.BUSY; }
                }
                if (sx == Integer.MIN_VALUE || !inReach(sx, sz)) { var f = findShaft(c); if (f != null) { sx = f[0]; sz = f[1]; save(); Log.d("MIJN", "open schacht gevonden bij " + sx + "," + sz); } }
                int[] dry = sx != Integer.MIN_VALUE ? null : dryStart(c);
                // Geen droge plek voor een schacht (26-12: een vijver boven de chunk, "Hier land ik niet" elke 30 s): deze chunk overslaan.
                if (sx == Integer.MIN_VALUE && dry == null && World.has(c.level, new BlockPos(cx * 16 + 8, 0, cz * 16 + 8))) {
                    Log.d("MIJN", "chunk " + cx + "," + cz + ": geen droge plek voor een schacht, de volgende");
                    var nx = nextChunk(c); if (nx == null) { save(); return Skills.Status.fail("Ik vind geen volgende chunk om te mijnen."); }
                    cx = nx[0]; cz = nx[1]; y = TOP; save(); return Skills.Status.BUSY;
                }
                int tx = sx != Integer.MIN_VALUE ? sx : dry != null ? dry[0] : cx * 16 + 1, tz = sx != Integer.MIN_VALUE ? sz : dry != null ? dry[1] : cz * 16 + 1;
                if (Math.abs(me.getX() - tx) > 1 || Math.abs(me.getZ() - tz) > 1) {
                    // Eerst ruimte maken (26-12: na de xp farm zat de tas vol cod en prismarine, dan bracht een ronde maar 400 mee):
                    // wegleggen wat niet van de mijn is; geen kist met plek, dan de buit van de farm en mijnpuin weggooien.
                    if (!roomMade && Skills.free(c) < 20 && me.getY() > 40) {
                        roomMade = true;
                        java.util.function.Predicate<net.minecraft.world.item.ItemStack> extra = st -> !st.isEmpty() && !KEEP.contains(Workbench.id(st)) && !Skills.tool(st) && !Skills.shulker(st) && !(Skills.food(st) && Skills.count(c, x -> Workbench.id(x).equals(Workbench.id(st))) <= 64) && !Workbench.id(st).matches("minecraft:(bow|crossbow|arrow|flint_and_steel|shears|.*_helmet|.*_chestplate|.*_leggings|.*_boots|elytra|totem_of_undying|ender_pearl|chest)");
                        java.util.function.Predicate<net.minecraft.world.item.ItemStack> loot = st -> !st.isEmpty() && (Workbench.id(st).matches("minecraft:(prismarine_shard|prismarine_crystals|rotten_flesh|string|spider_eye|bone|arrow|gunpowder|tuff|cobblestone|andesite|diorite|granite|gravel|dirt|tropical_fish|pufferfish|raw_gold|raw_iron|raw_copper|coal|redstone|ink_sac|kelp|nautilus_shell)")
                            || Workbench.id(st).matches("minecraft:(cod|salmon)") && Skills.count(c, x -> Workbench.id(x).equals(Workbench.id(st))) > 128); // vis van de xp farm: 2 stacks houden
                        var st0 = b.storeTask(c, extra);
                        if (st0 != null) { Log.d("MIJN", "eerst ruimte maken (vrij " + Skills.free(c) + "): wegleggen"); sub = new Skills.Seq(List.of(new Skills.OnFail(st0, () -> new Resources.Toss(30, loot)), new Skills.Later("rest weggooien", () -> Skills.free(Minecraft.getInstance()) < 20 && Resources.Toss.stacks(Minecraft.getInstance(), loot) > 0 ? new Resources.Toss(30, loot) : new Skills.Wait(0)))); return Skills.Status.BUSY; }
                        if (Resources.Toss.stacks(c, loot) > 0) { Log.d("MIJN", "eerst ruimte maken (vrij " + Skills.free(c) + "): geen kist met plek, farmbuit weggooien"); sub = new Resources.Toss(30, loot); return Skills.Status.BUSY; }
                    }
                    int surf = c.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx, tz);
                    // Boven een open schacht geeft de heightmap de bodem: dan boven het maaiveld van de buren mikken.
                    for (var d : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) surf = Math.max(surf, c.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, tx + d[0], tz + d[1]));
                    // Van ver weg is de chunk niet geladen en geeft de heightmap de bodem van de wereld (26-12: "geen vrije weg naar …, -63, …").
                    if (!World.has(c.level, new BlockPos(tx, 0, tz)) || surf < 40) surf = Math.max(surf, 100);
                    sub = Skills.travel(c, new BlockPos(tx, surf + 1, tz), "de mijn"); return Skills.Status.BUSY;
                }
                int bottom = airBottom(c, tx, tz, me.getY());
                if (bottom < me.getY() - 2) { sub = new Descend(tx, tz, bottom); return Skills.Status.BUSY; }
                if (Skills.Fly.flying(c)) { sub = new Skills.Land(); return Skills.Status.BUSY; }
                shafting = true; shaftFrom = me.getY(); sub = new Resources.Shaft(y - 1); return Skills.Status.BUSY;
            }
            case 2 -> { // één laag van drie hoog hakken
                roomMade = false;
                if (wetBase < 0) wetBase = Skills.Walk.wetStuck;
                pushed = Skills.Walk.wetStuck - wetBase;
                int low = floor(c, cx, cz);
                if (y < low) { // chunk klaar: de volgende
                    Log.d("MIJN", "chunk " + cx + "," + cz + " klaar"); chunks++;
                    b.say("Chunk " + cx + ", " + cz + " is uitgemijnd. Ik ga naar de volgende.");
                    // In een groeiend vierkant (timon 26-12: "eerst 1x1 dan 2x2 dan 4x4"): de volgende chunk met de kleinste max(dx, dz).
                    var nx = nextChunk(c); if (nx == null) { save(); return Skills.Status.fail("Ik vind geen volgende chunk om te mijnen."); }
                    cx = nx[0]; cz = nx[1]; y = TOP; sx = sz = Integer.MIN_VALUE; save(); phase = 1; return Skills.Status.BUSY;
                }
                int y0 = Math.max(low, y - 2);
                // Ondergelopen (26-12: water van buiten de chunk liep de ruimte in, hij werd steeds weggeduwd): deze chunk laten
                // en de volgende in het vierkant nemen.
                int wet = 0;
                for (int yy = y + 6; yy >= y0; yy--) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) { var fs = c.level.getFluidState(new BlockPos(cx * 16 + x, yy, cz * 16 + z)); if (!fs.isEmpty() && !fs.isSource()) wet++; } // alleen stromend: water dat de ruimte in loopt
                // Eerst dichtmaken: een bron (water of lava) die aan lucht in of naast mijn ruimte grenst, krijgt cobbled deepslate
                // (26-12: drie van drie chunks liepen onder). Tot 12 per keer, alleen als ik deepslate bij me heb.
                if (plugs < 40 && Skills.count(c, Skills.item("cobbled_deepslate")) > 0) {
                    var plug = new ArrayList<Skills.Task>();
                    outer2:
                    for (int yy = y + 8; yy >= y0; yy--) for (int x = -1; x <= 16; x++) for (int z = -1; z <= 16; z++) {
                        var q = new BlockPos(cx * 16 + x, yy, cz * 16 + z); var fs = c.level.getFluidState(q);
                        if (fs.isEmpty() || !fs.isSource() || !fs.is(net.minecraft.tags.FluidTags.WATER)) continue; // alleen water: bij lava blijf ik weg (die blijft achter een muur)
                        boolean open = false; for (var d : Direction.values()) if (c.level.getBlockState(q.relative(d)).isAir()) open = true;
                        if (!open) continue;
                        plug.add(new Skills.Optional(new Skills.PlaceAt(q, Skills.item("cobbled_deepslate"), "water dichtmaken"), "water dichtmaken"));
                        plugs++; if (plug.size() >= 12) break outer2;
                    }
                    if (!plug.isEmpty()) { Log.d("MIJN", "chunk " + cx + "," + cz + ": " + plug.size() + " bronnen dichtmaken"); sub = new Skills.Seq(plug); return Skills.Status.BUSY; }
                }
                if (wet > 20 || pushed >= 3) {
                    Log.d("MIJN", "chunk " + cx + "," + cz + " is ondergelopen (" + wet + " blokken water/lava, " + pushed + "x weggeduwd): de volgende");
                    b.say("Chunk " + cx + ", " + cz + " loopt onder water. Ik ga naar de volgende chunk.");
                    pushed = 0; wetBase = -1; plugs = 0; var nx = nextChunk(c); if (nx == null) { save(); return Skills.Status.fail("Ik vind geen volgende chunk om te mijnen."); }
                    cx = nx[0]; cz = nx[1]; y = TOP; sx = sz = Integer.MIN_VALUE; save(); phase = 1; return Skills.Status.BUSY;
                }
                var targets = new ArrayList<BlockPos>();
                for (int yy = y; yy >= y0; yy--) for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) {
                    var q = new BlockPos(cx * 16 + (yy % 2 == 0 ? x : 15 - x), yy, cz * 16 + z);
                    var st = c.level.getBlockState(q);
                    if (st.isAir() || !st.getFluidState().isEmpty() || st.is(Blocks.BEDROCK)) continue;
                    // Een randblok met water of lava erachter (buiten de chunk, of erboven) blijft staan als muur.
                    // Ook water of lava in de chunk zelf (26-12: op y -24..-29 zitten aquifers; twee chunks liepen zo onder): elk blok
                    // dat aan water of lava grenst blijft staan als muur, ook eronder.
                    boolean wall = false;
                    for (var d : Direction.values()) if (!c.level.getFluidState(q.relative(d)).isEmpty()) wall = true;
                    if (!wall) targets.add(q);
                }
                if (Skills.free(c) < 4) { phase = 3; return Skills.Status.BUSY; }
                Log.d("MIJN", "laag y " + y0 + ".." + y + " in chunk " + cx + "," + cz + ": " + targets.size() + " blokken");
                if (targets.isEmpty()) { y = y0 - 1; save(); return Skills.Status.BUSY; }
                bandLow = y0;
                var area = new AABB(cx * 16, y0, cz * 16, cx * 16 + 16, y0 + 3, cz * 16 + 16);
                var m = new Skills.Mine(targets, st -> !st.isAir() && st.getFluidState().isEmpty() && !st.is(Blocks.BEDROCK), "Laag hakken", area);
                m.layerH = 3; sub = m; return Skills.Status.BUSY;
            }
            case 3 -> { // weggooien wat niet hoeft; is het nog vol, dan naar huis
                // Alleen wat het mijnen oplevert en niet hoeft (timon: "de resources hoeven niet"); de rest van mijn spullen blijft.
                java.util.function.Predicate<net.minecraft.world.item.ItemStack> junk = st -> !st.isEmpty() && !KEEP.contains(Workbench.id(st)) && (Resources.Dig.stone(st) || Workbench.id(st).matches("minecraft:(tuff|deepslate|cobblestone|gravel|flint|dirt|calcite|smooth_basalt|dripstone_block|pointed_dripstone|raw_iron|raw_copper|raw_gold|coal|redstone|gold_nugget|iron_nugget|amethyst_shard|glow_lichen|moss_block|clay_ball|granite|diorite|andesite|emerald_ore|bone|rotten_flesh|string|spider_eye|arrow|gunpowder|prismarine_shard|prismarine_crystals|tropical_fish|pufferfish)")
                    || Workbench.id(st).matches("minecraft:(cod|salmon)") && Skills.count(c, x -> Workbench.id(x).equals(Workbench.id(st))) > 128);
                if (Resources.Toss.stacks(c, junk) > 0 && tossed++ < 3) { sub = new Resources.Toss(36, junk); return Skills.Status.BUSY; }
                tossed = 0;
                phase = Skills.free(c) < 4 ? 5 : 2; return Skills.Status.BUSY;
            }
            case 4 -> { phase = 0; return Skills.Status.BUSY; } // naar de volgende chunk (via kiezen: mag die wel?)
            case 5 -> { // naar huis: in shulkers, die in dubbele kisten
                var home = b.homeSpot(); if (home == null) return Skills.Status.fail("Ik ken geen base om de deepslate weg te leggen.");
                if (c.player.blockPosition().distSqr(home) > 48 * 48) { var t = new ArrayList<Skills.Task>(); if (DigOut.deep(c)) t.add(new Skills.Optional(DigOut.toSurface(), "Naar boven")); t.add(Skills.travel(c, home, "naar huis")); sub = new Skills.Seq(t); return Skills.Status.BUSY; }
                int n = Skills.count(c, Skills.item("cobbled_deepslate"));
                int shulkersNeeded = (n + 1727) / 1728;
                if (!emptied && n > 0) { emptied = true; var e = b.emptyShulkers(c, shulkersNeeded + 1, 3); if (e != null) { sub = e; return Skills.Status.BUSY; } if (!b.hasEmptyShulker(c)) loose = true; } // geen shulker te krijgen: meteen los (scheelt een plan en een kist per ronde)
                if (n <= 0) {
                // Lege shulkers die ik eerder liet staan (26-12: drie bij base1) weer oppakken; die gebruik ik zo voor de deepslate.
                    if (!collected && Skills.free(c) >= 4) { // pas na het wegleggen: met een volle tas lukt oprapen niet (26-12)
                        collected = true; var pick = new ArrayList<Skills.Task>();
                        // Alleen shulkers die ik zelf neerzette (eigen-shulkers.txt), nooit op "leeg en neergezet" in het geheugen.
                        for (var en : Skills.OwnShulkers.all().entrySet()) {
                            var at = en.getKey();
                            // Een shulker die ik voor een lijst neerzette, heeft inhoud (de client ziet die niet): laten staan (26-12, shulker 287).
                            if (en.getValue().contains("materialen")) continue;
                            if (at.distSqr(home) > 32 * 32 || b.memory().forbidden("minecraft:overworld", at.getX(), at.getY(), at.getZ())) continue;
                            if (World.has(c.level, at) && !World.id(c.level.getBlockState(at)).endsWith("shulker_box")) { Skills.OwnShulkers.remove(at); continue; } // echt weg
                            if (c.level.getBlockEntity(at) instanceof net.minecraft.world.Container ct && !ct.isEmpty()) continue;
                            Log.d("MIJN", "mijn lege shulker staat nog op " + at.toShortString() + ": oppakken");
                            pick.add(new Skills.Optional(Skills.pickUpShulker(at, "Lege shulker oppakken"), "Lege shulker oppakken"));
                            if (pick.size() >= 3) break;
                        }
                        if (!pick.isEmpty()) { sub = new Skills.Seq(pick); return Skills.Status.BUSY; }
                    }
                    emptied = false; loose = false; collected = false; phase = 6; return Skills.Status.BUSY;
                }
                // In shulkers; lukte dat niet (geen lege shulker), dan los in de dubbele kist (nooit met "totaal 0" terug de mijn in).
                var want = new LinkedHashMap<String, Integer>(); want.put("minecraft:cobbled_deepslate", n);
                var g = loose ? b.withStore(c, new Gather("mijn " + kist, want, b.memory(), "minecraft:overworld", b::say, false, kist, kist))
                              : b.withStore(c, new Gather("mijn " + kist, want, b.memory(), "minecraft:overworld", b::say, true, "", kist));
                g.fresh = true; g.noRecount = true;
                if (loose) Log.d("MIJN", "geen lege shulker: los in de kist " + kist);
                boolean wasLoose = loose;
                loose = true; // lukte het in shulkers niet (of al los), dan de volgende poging los
                // Eerst een halfvolle deepslate-shulker uit de kist halen om aan te vullen.
                var dsl = java.util.Set.of("minecraft:cobbled_deepslate");
                if (!wasLoose && Skills.count(c, st -> Gather.partial(st, dsl)) == 0) {
                    var box = b.memory().labelled("minecraft:overworld", kist).stream()
                        .filter(ch -> ch.items().getOrDefault("minecraft:cobbled_deepslate@shulker", 0) > 0 || b.memory().shulkers().values().stream().anyMatch(r -> r.dim().equals(ch.dim()) && r.x() == ch.x() && r.y() == ch.y() && r.z() == ch.z()
                            && Memory.contents(r.print()).keySet().equals(dsl) && Memory.contents(r.print()).values().stream().mapToInt(Integer::intValue).sum() <= 1728 - 4 * 64))
                        .min(java.util.Comparator.comparingDouble(ch -> c.player.blockPosition().distSqr(new BlockPos(ch.x(), ch.y(), ch.z())))).orElse(null);
                    if (box != null) {
                        var at = new BlockPos(box.x(), box.y(), box.z());
                        Log.d("MIJN", "halfvolle shulker uit kist " + at.toShortString() + " aanvullen");
                        sub = new Skills.Seq(java.util.List.of(new Skills.Optional(new Skills.Chest(at, true, st -> Gather.partial(st, dsl), 1, "Halfvolle shulker pakken"), "Halfvolle shulker"), g));
                        return Skills.Status.BUSY;
                    }
                }
                sub = g; return Skills.Status.BUSY;
            }
            case 6 -> { // diamonds en lapis ook wegleggen, dan terug naar de mijn
                phase = 1;
                if (Skills.count(c, st -> Workbench.id(st).equals("minecraft:diamond") || Workbench.id(st).equals("minecraft:lapis_lazuli")) > 0) {
                    sub = b.storeTask(c, st -> Workbench.id(st).equals("minecraft:diamond") || Workbench.id(st).equals("minecraft:lapis_lazuli")); return Skills.Status.BUSY;
                }
            }
            default -> phase = 0;
        }
        return Skills.Status.BUSY;
    }
    private int tossed, logged, stored, bandLow = Integer.MIN_VALUE; private boolean emptied, cleaned, loose, shafting, roomMade, collected; private int sx = Integer.MIN_VALUE, sz = Integer.MIN_VALUE; private final Set<Long> bad = new HashSet<>(), good = new HashSet<>(); private int shaftFrom, pushed, wetBase = -1, plugs;
    /** De startchunk (hoek van het vierkant) staat als eerste in mijn.txt; klaar = chunks die al uitgemijnd zijn. */
    private int ox = Integer.MIN_VALUE, oz; private final Set<Long> finished = new HashSet<>();
    private int[] nextChunk(Minecraft c) {
        if (ox == Integer.MIN_VALUE) { ox = cx; oz = cz; }
        finished.add(((long) cx << 32) ^ (cz & 0xffffffffL));
        for (int size = 1; size < 64; size++) for (int i = 0; i < size; i++) for (int j = 0; j < size; j++) {
            if (Math.max(i, j) != size - 1) continue;
            int x = ox + i, z = oz + j;
            if (finished.contains(((long) x << 32) ^ (z & 0xffffffffL))) continue;
            if (World.has(c.level, new BlockPos(x * 16 + 8, 0, z * 16 + 8)) && !okChunk(c, x, z)) { finished.add(((long) x << 32) ^ (z & 0xffffffffL)); continue; }
            return new int[] { x, z };
        }
        return null;
    }

    /** Een droge plek voor een nieuwe schacht in de chunk: vaste grond, geen water erop of ernaast (dichtst bij de hoek). */
    int[] dryStart(Minecraft c) {
        int[] best = null; int bd = Integer.MAX_VALUE;
        for (int x = cx * 16 + 1; x < cx * 16 + 15; x++) for (int z = cz * 16 + 1; z < cz * 16 + 15; z++) {
            int surf = c.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            boolean ok = true;
            for (int ddx = -1; ddx <= 1 && ok; ddx++) for (int ddz = -1; ddz <= 1 && ok; ddz++) {
                var g = new BlockPos(x + ddx, surf - 1, z + ddz);
                var gs = c.level.getBlockState(g);
                if (!gs.getFluidState().isEmpty() || !c.level.getFluidState(g.above()).isEmpty() || gs.getCollisionShape(c.level, g).isEmpty() || Resources.Dig.falling(gs)) ok = false;
            }
            for (int ddx = -1; ddx <= 1 && ok; ddx++) for (int ddz = -1; ddz <= 1 && ok; ddz++) if (bad.contains(((long) (x + ddx) << 32) | ((z + ddz) & 0xffffffffL))) ok = false;
            // Dicht tot de laag: geen grot, water of lava in de kolom (anders komt de schacht daar niet verder).
            for (int yy = surf - 2; yy > y && ok; yy--) { var q = new BlockPos(x, yy, z); var st = c.level.getBlockState(q); if (st.isAir() || !st.getFluidState().isEmpty() || Resources.Dig.falling(st)) ok = false; }
            int d = (x - cx * 16) + (z - cz * 16);
            if (ok && d < bd) { bd = d; best = new int[]{x, z}; }
        }
        return best;
    }
    /** Hoe ver deze kolom vanaf y open (lucht) is: de y waar ik zou staan. */
    static int airBottom(Minecraft c, int x, int z, int from) {
        int b = from; var q = new BlockPos.MutableBlockPos();
        while (b > c.level.getMinY() + 1 && c.level.getBlockState(q.set(x, b - 1, z)).isAir()) b--;
        return b;
    }
    private boolean inReach(int x, int z) { return x >= cx * 16 - 6 && x < cx * 16 + 22 && z >= cz * 16 - 6 && z < cz * 16 + 22; }
    /** Een open kolom van het maaiveld tot de huidige laag in (of vlak naast) de chunk: mijn schacht van de vorige keer. */
    int[] findShaft(Minecraft c) {
        int[] best = null; int bestY = Integer.MAX_VALUE;
        for (int x = cx * 16 - 4; x < cx * 16 + 20; x++) for (int z = cz * 16 - 4; z < cz * 16 + 20; z++) {
            if (!World.has(c.level, new BlockPos(x, 0, z)) || bad.contains(((long) x << 32) | (z & 0xffffffffL))) continue;
            int surf = c.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (surf > y + 8) continue; // de heightmap ligt diep: hier staat een gat
            int top = 0; for (var d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) top = Math.max(top, c.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + d[0], z + d[1]));
            if (top < 40) continue; // geen schacht van boven (bv. in een grot)
            if (!c.level.getBlockState(new BlockPos(x, top - 1, z)).isAir() && !c.level.getBlockState(new BlockPos(x, top, z)).isAir()) continue;
            int b = airBottom(c, x, z, top + 1);
            if (b <= y + 6 && b < bestY) { bestY = b; best = new int[]{x, z}; }
        }
        return best;
    }
    /** Recht omlaag vliegen door mijn eigen open schacht (sneak houdt de vlucht omlaag), dan landen. */
    static final class Descend implements Skills.Task {
        final int x, z, bottom; int t, still, steer; double lastY = 1e9; Skills.Task sub;
        Descend(int x, int z, int bottom) { this.x = x; this.z = z; this.bottom = bottom; }
        public String titel() { return "Door de schacht omlaag naar y " + bottom; }
        public String doing() { return "door mijn schacht omlaag"; }
        private static boolean solid(Minecraft c, BlockPos q) { return !c.level.getBlockState(q).getCollisionShape(c.level, q).isEmpty(); }
        /** In de schacht zelf (vaste wanden om me heen): dan maakt midden of niet niets uit. */
        private boolean enclosed(Minecraft c) {
            int fy = (int) Math.floor(c.player.getY() + .1), n = 0;
            for (var d : Direction.Plane.HORIZONTAL) if (solid(c, new BlockPos(x + d.getStepX(), fy, z + d.getStepZ()))) n++;
            return n >= 3 && c.player.getY() < fy + 1;
        }
        /** Onder de schacht (26-12: hij had de lagen eronder al uitgehakt, dus de schacht komt uit in zijn eigen ruimte): boven me zit de schacht. */
        private boolean belowShaft(Minecraft c) {
            int fy = (int) Math.floor(c.player.getY() + .1);
            for (int up = 2; up <= 90; up++) {
                int n = 0; for (var d : Direction.Plane.HORIZONTAL) if (solid(c, new BlockPos(x + d.getStepX(), fy + up, z + d.getStepZ()))) n++;
                if (n >= 3 && !solid(c, new BlockPos(x, fy + up, z))) return true;
            }
            return false;
        }
        public Skills.Status tick(Minecraft c, Hands h) {
            var p = c.player; t++;
            if (sub != null) { var s = sub.tick(c, h); if (s.state() == Skills.State.BEZIG) return Skills.Status.BUSY; sub = null; Skills.Walk.stop(c, h); }
            if (t > 20 * 120) { release(c, h); return Skills.Status.fail("Kom niet omlaag in mijn schacht."); }
            if (p.getY() <= bottom + .2 || p.onGround() && p.getY() < bottom + 2) { release(c, h); return Skills.Status.done(""); }
            double dx = x + .5 - p.getX(), dz = z + .5 - p.getZ();
            boolean over = Math.abs(dx) < .8 && Math.abs(dz) < .8;
            // Onder TOP in de kolom van mijn schacht ben ik altijd in mijn eigen ruimte (26-12: de ruimte werd 26 diep, toen zag hij de wanden niet meer).
            if (over && (enclosed(c) || !p.onGround() && !Skills.Fly.flying(c) || Skills.Fly.flying(c) && (p.getY() < TOP + 1 || belowShaft(c)))) {
                // In de schacht of aan het vallen: vliegend met sneak omlaag; vallend vangt de valbeveiliging me op.
                Skills.Walk.stop(c, h);
                h.hold(c, Hands.Key.SNEAK, Skills.Fly.flying(c));
                if (Math.abs(p.getY() - lastY) < .01) { if (++still > 60) { release(c, h); return Skills.Status.fail("Kom niet verder omlaag in de schacht."); } } else still = 0;
                lastY = p.getY(); return Skills.Status.BUSY;
            }
            // Hoog boven de schacht (26-12: op y 101 "Geen vaste grond naast mijn schacht"): eerst recht omlaag tot vlak boven het maaiveld.
            if (Skills.Fly.flying(c) && Math.abs(dx) < 4 && Math.abs(dz) < 4) {
                int top = 0; for (var d : Direction.Plane.HORIZONTAL) top = Math.max(top, c.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + d.getStepX(), z + d.getStepZ()));
                if (p.getY() > top + 2.5) { Skills.Walk.stop(c, h); h.hold(c, Hands.Key.SNEAK, true); return Skills.Status.BUSY; }
            }
            h.hold(c, Hands.Key.SNEAK, false);
            if (Skills.Fly.flying(c)) {
                // Vliegend is midden boven een gat van 1 blok niet te halen (hij schiet heen en weer, gezien 26-12): naast het gat landen.
                int fy = (int) Math.floor(p.getY() + .1);
                BlockPos side = null;
                for (int up = 0; up <= 3 && side == null; up++) for (var d : Direction.Plane.HORIZONTAL) {
                    var q = new BlockPos(x + d.getStepX(), fy - 1 - up, z + d.getStepZ());
                    if (solid(c, q) && !solid(c, q.above()) && !solid(c, q.above(2)) && c.level.getFluidState(q.above()).isEmpty()) { side = q.above(); break; }
                }
                if (side == null) { release(c, h); return Skills.Status.fail("Geen vaste grond naast mijn schacht om te landen."); }
                if (++steer > 6) { release(c, h); return Skills.Status.fail("Kwam niet naast mijn schacht te staan."); }
                sub = new Skills.Seq(List.of(new Skills.Optional(new Skills.Walk(side, .3, "naast de schacht"), "naast de schacht"), new Skills.Optional(new Skills.Land(), "Landen")));
                return Skills.Status.BUSY;
            }
            if (!p.onGround()) return Skills.Status.BUSY;
            // Op de grond naast het gat: gewoon het gat in lopen (lopend remt hij meteen af); vallend vangt de valbeveiliging me op.
            boolean ready = Skills.turn(c, Math.toDegrees(Math.atan2(-dx, dz)), 20, 10);
            Skills.Walk.stop(c, h); h.hold(c, Hands.Key.VOORUIT, ready);
            if (++still > 200) { release(c, h); return Skills.Status.fail("Kwam het gat niet in."); }
            return Skills.Status.BUSY;
        }
        private static void release(Minecraft c, Hands h) { h.hold(c, Hands.Key.SNEAK, false); Skills.Walk.stop(c, h); }
    }
    private void report() {
        double hours = Math.max(1e-3, (System.currentTimeMillis() - start) / 3_600_000.0);
        Log.d("MIJN", "weggelegd, totaal " + done + ", deze keer " + stored + " (" + (int) (stored / hours) + " per uur), " + chunks + " chunks klaar");
        b.say("Mijn: " + done + " van " + total + " cobbled deepslate weggelegd (" + (int) (stored / hours) + " per uur).");
    }
    private static java.nio.file.Path file() { try { return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("aispeler").resolve("mijn.txt"); } catch (Throwable t) { return null; } }
    private void save() {
        var f = file(); if (f == null || cx == Integer.MIN_VALUE) return;
        if (ox == Integer.MIN_VALUE) { ox = cx; oz = cz; }
        var sb = new StringBuilder(cx + " " + cz + " " + y + " " + ox + " " + oz);
        for (long k : finished) sb.append(' ').append(k);
        if (sx != Integer.MIN_VALUE) sb.append(" s").append(sx).append(',').append(sz);
        sb.append(" t").append(done);
        for (long k : good) sb.append(" g").append((int) (k >> 32)).append(',').append((int) k);
        for (long k : bad) sb.append(" b").append((int) (k >> 32)).append(',').append((int) k);
        try { java.nio.file.Files.createDirectories(f.getParent()); java.nio.file.Files.writeString(f, sb.toString()); } catch (Exception ignored) {}
    }
    private void load() {
        var f = file();
        try { if (f != null && java.nio.file.Files.exists(f)) { var p = java.nio.file.Files.readString(f).trim().split(" "); cx = Integer.parseInt(p[0]); cz = Integer.parseInt(p[1]); y = Integer.parseInt(p[2]);
            if (p.length >= 5) { ox = Integer.parseInt(p[3]); oz = Integer.parseInt(p[4]); for (int i = 5; i < p.length; i++) { if (p[i].startsWith("g")) { var q = p[i].substring(1).split(","); good.add(((long) Integer.parseInt(q[0]) << 32) | (Integer.parseInt(q[1]) & 0xffffffffL)); } else if (p[i].startsWith("t")) done = Integer.parseInt(p[i].substring(1)); else if (p[i].startsWith("b")) { var q = p[i].substring(1).split(","); bad.add(((long) Integer.parseInt(q[0]) << 32) | (Integer.parseInt(q[1]) & 0xffffffffL)); } else if (p[i].startsWith("s")) { var q = p[i].substring(1).split(","); sx = Integer.parseInt(q[0]); sz = Integer.parseInt(q[1]); } else finished.add(Long.parseLong(p[i])); } } } } catch (Exception ignored) { cx = Integer.MIN_VALUE; }
    }
}
