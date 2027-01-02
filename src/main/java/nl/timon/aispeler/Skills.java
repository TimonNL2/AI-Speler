package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import java.util.*;
import java.util.function.Predicate;

/** Vaardigheden van de AI. Iedere vaardigheid stuurt alleen {@link Hands}: toetsen en muisbeweging. */
final class Skills {
    private Skills() {}
    static final double REACH = 4.4;

    enum State { BEZIG, KLAAR, MISLUKT, OPSLAG_NODIG }
    record Status(State state, String info) {
        static final Status BUSY = new Status(State.BEZIG, "");
        static Status done(String s) { return new Status(State.KLAAR, s); }
        static Status fail(String s) { return new Status(State.MISLUKT, s); }
    }
    interface Task {
        String titel();
        /** Waar hij nu mee bezig is of op wacht (voor het pauzelogboek). */
        default String doing() { return ""; }
        Status tick(Minecraft c, Hands h);
        /** Na een pauze of onderbreking opnieuw beginnen vanaf de huidige toestand. */
        default void reset() {}
        /** Vastgelopen (25 s geen voortgang): kan de taak zelf verder (alleen het huidige onderdeel opgeven)? */
        default boolean unstick(String why) { return false; }
        /** Hoeveel ik nu heb van wat deze taak moet opleveren, of -1 als dat hier niet te tellen is. */
        default int gained(Minecraft c) { return -1; }
        /** Dit onderdeel laten zitten en verdergaan met de rest. Geeft false als dat hier niet kan. */
        default boolean defer(String why) { return false; }
    }

    // ------------------------------------------------------------------ kijken
    /** Draait de blik in de richting van een punt, met een menselijke versnelling en afremming. Geeft true als hij er is. */
    static boolean look(Minecraft c, Vec3 point, double tolerance) {
        var p = c.player;
        Vec3 d = point.subtract(p.getEyePosition());
        // Recht boven of onder het mikpunt: de richting springt dan bij elke kleine beweging rond ("draait rondjes",
        // 740 graden in 10 s bij een kist onder je). Dan alleen omhoog/omlaag kijken.
        double flat = Math.hypot(d.x, d.z);
        double yaw = flat < 0.35 ? p.getYRot() : Math.toDegrees(Math.atan2(-d.x, d.z));
        double pitch = Math.toDegrees(-Math.atan2(d.y, flat));
        return turn(c, yaw, pitch, tolerance);
    }
    /** Kijkrichting {yaw, pitch} voor een punt bijna recht boven of onder mijn ogen: sta ik binnen de kolom van het blok, dan recht
     * omhoog of omlaag (de draairichting maakt dan niet uit), anders precies naar het punt. */
    static double[] steep(double ex, double ey, double ez, double ax, double ay, double az, int bx, int bz, double yawNow) {
        if (ex > bx + .05 && ex < bx + .95 && ez > bz + .05 && ez < bz + .95) return new double[] { yawNow, ay > ey ? -90 : 90 };
        return new double[] { Math.toDegrees(Math.atan2(-(ax - ex), az - ez)), Math.toDegrees(-Math.atan2(ay - ey, Math.hypot(ax - ex, az - ez))) };
    }
    static boolean turn(Minecraft c, double yaw, double pitch, double tolerance) {
        var p = c.player;
        double dy = wrap(yaw - p.getYRot()), dp = Math.max(-90, Math.min(90, pitch)) - p.getXRot();
        double err = Math.hypot(dy, dp);
        if (err <= tolerance) return true;
        // Snel bij een grote draai, afremmen bij het doel, zoals jij: de verhouding komt uit je opnames (Style).
        double[] st = Style.current().step(err);
        double step = st[0], side = st[1];
        double ux = dy / err, uy = dp / err; // richting naar het doel; opzij is (uy, -ux)
        double mx = ux * step + uy * side, my = uy * step - ux * side;
        double sx = c.options.invertMouseX().get() ? -1 : 1, sy = c.options.invertMouseY().get() ? -1 : 1;
        Hands.move(Hands.pixels(c, mx) * sx, Hands.pixels(c, my) * sy);
        return false;
    }
    /** Naar een punt op dit blok kijken, ook als het bijna recht onder of boven mij is. look() houdt dan de oude draairichting aan en
     * kijkt ernaast (gezien: 4 keer "mikken lukt niet" bij een shulker op de grond waar ik schuin boven hing). */
    static boolean lookAt(Minecraft c, BlockPos at, Vec3 aim, double tolerance) {
        var eye = c.player.getEyePosition();
        if (Math.hypot(aim.x - eye.x, aim.z - eye.z) >= .35) return look(c, aim, tolerance);
        double[] g = steep(eye.x, eye.y, eye.z, aim.x, aim.y, aim.z, at.getX(), at.getZ(), c.player.getYRot());
        return turn(c, g[0], g[1], tolerance);
    }
    static double wrap(double a) { a %= 360; if (a > 180) a -= 360; if (a < -180) a += 360; return a; }

    // ------------------------------------------------------------------ inventaris
    static int count(Minecraft c, Predicate<ItemStack> match) {
        int n = 0;
        var inv = c.player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) { var s = inv.getItem(i); if (!s.isEmpty() && match.test(s)) n += s.getCount(); }
        return n;
    }
    static int free(Minecraft c) {
        int n = 0;
        var items = c.player.getInventory().getNonEquipmentItems();
        for (var s : items) if (s.isEmpty()) n++;
        return n;
    }
    static Predicate<ItemStack> item(String id) {
        String full = id.contains(":") ? id : "minecraft:" + id;
        return s -> BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals(full);
    }
    /** Eten dat je gewoon kunt eten (geen rotten flesh, spider eye, rauwe kip of andere vergiftiging). */
    static boolean food(ItemStack s) {
        if (!s.has(DataComponents.FOOD)) return false;
        String id = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
        return !(id.equals("rotten_flesh") || id.equals("spider_eye") || id.equals("poisonous_potato") || id.equals("pufferfish")
            || id.equals("chicken") || id.equals("suspicious_stew") || id.equals("chorus_fruit"));
    }
    static boolean foodId(String id) {
        try { return food(new ItemStack(BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(id)))); } catch (RuntimeException e) { return false; }
    }
    static boolean tool(ItemStack s) { return s.isDamageableItem() || s.has(DataComponents.TOOL); }

    /** Kiest het beste gereedschap. Staat het in de hotbar, dan drukt hij de cijfertoets. Zo niet, dan geeft hij de
     * inventarisplek terug zodat {@link ToHotbar} het eerst naar de hotbar haalt. Sloopt geen bijna kapot gereedschap. */
    static boolean stukjes(String id) { return id.matches("minecraft:(clay|glowstone|snow_block)"); }
    /** Hotbarplek om zonder gereedschap te hakken: de huidige als die al goed is, anders een lege, anders een met gewone blokken. -1 = geen. */
    static int handSlot(Minecraft c) {
        var inv = c.player.getInventory(); int cur = inv.getSelectedSlot(), blok = -1, leeg = -1;
        for (int i = 8; i >= 0; i--) { var s = inv.getItem(i); if (s.isEmpty()) leeg = i; else if (s.getItem() instanceof net.minecraft.world.item.BlockItem) blok = i; }
        var s = inv.getItem(cur);
        return s.isEmpty() || leeg < 0 && s.getItem() instanceof net.minecraft.world.item.BlockItem ? cur : leeg >= 0 ? leeg : blok;
    }
    static int bestTool(Minecraft c, BlockState state) { return bestTool(c, state, false); }
    /** Met nood (ik stik onder zand of gravel) mag alles, anders nooit zijn netherite. */
    static int bestTool(Minecraft c, BlockState state, boolean nood) {
        var inv = c.player.getInventory();
        int best = -1, nood2 = -1; double bestScore = 1.0001, snelst = 1.0001;
        for (int i = 0; i < 36; i++) {
            var s = inv.getItem(i);
            if (s.isEmpty() || !nood && (mine(s) || GearSet.reserved(c, s))) continue;
            if (s.isDamageableItem() && s.getMaxDamage() - s.getDamageValue() <= Resources.Kit.spare(s)) continue;
            // Een bijna versleten tool niet voor zachte blokken die ook met de hand gaan (gezien 25-12: bamboo met een sword, 84 schade in 40 s).
            if (s.isDamageableItem() && worn(s.getMaxDamage(), s.getDamageValue()) && !(Workbench.id(s).endsWith("_shovel") && !s.isEnchanted() /* gewone shovel: gewoon opmaken */) && !state.requiresCorrectToolForDrops() && state.getBlock().defaultDestroyTime() <= 1.0f) continue;
            // Het sword is om te vechten: geen blokken mee breken (2 schade per blok; gezien 25-12: sword 356 -> 841 van 1561 voor ~130
            // bamboo). Cobweb voor string is de uitzondering. Bamboo gaat met de axe.
            if (!nood && Workbench.id(s).endsWith("_sword") && !World.id(state).equals("minecraft:cobweb")) continue;
            // Clay, glowstone en snow vallen met silk touch als blok en niet als de stukken die ik tel (30-12: 49 clay in de tas, teller op 0): dan liever met de hand.
            if (stukjes(World.id(state)) && silk(s)) continue;
            double speed = s.getDestroySpeed(state);
            boolean right = !state.requiresCorrectToolForDrops() || s.isCorrectToolForDrops(state);
            // Alleen voor echt gereedschap: anders won een bucket of pickaxe in de hotbar met 1.01 van de lege hand (2-1, clay).
            double score = (right ? speed : 0) + (i < 9 && speed > 1 ? .01 : 0);
            // Silk touch: nodig voor ice (anders smelt het weg), en juist niet voor ertsen (quartz ore blijft dan ore).
            // Ores met Fortune: meer diamonds en lapis per blok.
            if (right && World.id(state).endsWith("_ore") && Stations.level(s, "minecraft:fortune") > 0) score += 50;
            if (right && World.id(state).endsWith("_ore") && Stations.level(s, "minecraft:silk_touch") > 0) score = Math.min(score, 1.1); // dan blijft het ore
            // Stone met silk touch blijft stone, geen cobblestone (gezien 25-12: 92 stone en 0/52 cobblestone). Liefst een andere pickaxe.
            if (right && World.id(state).matches("minecraft:(stone|deepslate|blackstone)") && Stations.level(s, "minecraft:silk_touch") > 0 && !Resources.wantRaw(World.id(state))) score = Math.min(score, 1.1);
            if (right && World.id(state).equals("minecraft:stone") && Resources.wantRaw("minecraft:stone") && Resources.goodSilk(s)) score += 100;
            // Gravel met Fortune geeft vooral flint (gezien 25-12: 14 minuten gravel graven, alleen flint).
            if (right && World.id(state).equals("minecraft:gravel") && Stations.level(s, "minecraft:fortune") > 0) score = Math.min(score, 1.2);
            if (World.id(state).equals("minecraft:cobweb")) score = System.currentTimeMillis() - Stations.Strip.webT < 3000
                ? (Workbench.id(s).endsWith("_sword") ? 200 : 0) // voor string juist het sword
                : Workbench.id(s).equals("minecraft:shears") ? 200 : 0; // een sword geeft string
            if (World.id(state).equals("minecraft:vine") && Workbench.id(s).equals("minecraft:shears")) score = 300; // vines alleen met shears
            if (World.id(state).endsWith("_leaves") && Workbench.id(s).equals("minecraft:shears")) score = System.currentTimeMillis() - Wide.leavesT < 3000 ? 200 : 0; // anders spaar ik ze
            if (right && silk(s)) score += silkNeeded(World.id(state)) ? 100 : -.5;
            // Ore met Silk Touch blijft ore: alleen als ik niets anders heb (gezien 25-12: 70 nether_quartz_ore in plaats van quartz).
            if (right && World.id(state).endsWith("_ore") && silk(s)) score = 1.5 + speed / 1000;
            if (World.id(state).endsWith("_ore") && System.currentTimeMillis() - Resources.oreT < 3000) score = right && silk(s) ? 100 + speed : 0; // het ore-blok zelf is gevraagd
            // Mijn laatste iron pickaxe bijna op: gewone steen met een stone pickaxe, de iron bewaren voor de ore.
            if (right && Resources.Kit.saveForOre(s) && !World.id(state).endsWith("_ore")) score -= 3;
            if (right && score > bestScore) { bestScore = score; best = i; }
            if (right && state.requiresCorrectToolForDrops() && speed > snelst) { snelst = speed; nood2 = i; }
        }
        // Alleen een pickaxe die ik liever niet gebruik (silk touch op stone): altijd nog beter dan een shovel of mijn hand (30-12: 4 minuten stone met de shovel).
        return best >= 0 ? best : nood2;
    }
    /** Silk Touch tool die ik mag lenen: nooit netherite (timon: zijn netherite tools blijven van hem). */
    static boolean lendSilk(ItemStack s) { return silk(s) && !mine(s); }
    /** Netherite tools en wapens zijn van timon zelf (24-12: "die wil ik zelf blijven gebruiken"): niet uit een kist pakken en niet
     * mee hakken of slaan, tot hij "netherite lenen aan" zegt. Ingots, scrap, templates en armor vallen hier niet onder. */
    static boolean mine(ItemStack s) { return netheriteTool(s) && !Owned.ownTool(s); }
    /** Netherite tool of wapen, van wie dan ook. Uit een kist pak ik die nooit: daar kan ik niet zien van wie hij is. */
    static boolean netheriteTool(ItemStack s) {
        if (s.isEmpty()) return false;
        var k = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem());
        return k != null && mineId(k.getPath()) && !AiSpeler.netheriteAllowed();
    }
    static boolean mineId(String path) { return path.replace("minecraft:", "").matches("netherite_(pickaxe|axe|shovel|hoe|sword|spear)"); }
    static boolean silk(ItemStack s) {
        for (var e : s.getEnchantments().keySet()) if (e.is(net.minecraft.world.item.enchantment.Enchantments.SILK_TOUCH)) return true;
        return false;
    }
    /** Blokken die je alleen heel krijgt met silk touch. */
    static boolean silkNeeded(String id) {
        return switch (id.replace("minecraft:", "")) { case "ice", "packed_ice", "blue_ice", "glass", "melon" -> true; default -> false; }; // grass_block niet: voor dirt juist de shovel (silk touch gaf grass_block)
    }
    static boolean needsTool(BlockState state) { return state.requiresCorrectToolForDrops(); }

    /** Haalt een item uit de inventaris naar de hotbar: E, shift-klik, E. */
    static final class ToHotbar {
        private final int from; private int wait, closes; private boolean wapen;
        ToHotbar(int from) { this.from = from; }
        /** Het wapen, op de plek van een bow als er niets leeg is (1-1: tien bows en geen sword in de hotbar). */
        static ToHotbar wapen(int from) { var t = new ToHotbar(from); t.wapen = true; return t; }
        Status tick(Minecraft c, Hands h) {
            if (c.gui.screen() == null) {
                if (wait++ == 0) h.tap(c, Hands.Key.INVENTARIS);
                return wait > 40 ? Status.fail("Inventaris ging niet open.") : Status.BUSY;
            }
            if (c.gui.screen() instanceof AbstractContainerScreen<?> s && s.getMenu() instanceof InventoryMenu menu) {
                // Inventarisplek 9..35 staat in het menu op dezelfde index.
                Slot slot = menu.slots.get(from);
                // Met een cijfertoets naar de hotbar wisselen: werkt ook als de hotbar vol is (shift-klik doet dan niets,
                // en dan bleef hij eindeloos proberen, gezien met 80 slime blocks in een volle inventaris).
                var inv = c.player.getInventory(); int to = -1;
                for (int i = 0; i < 9 && to < 0; i++) if (inv.getItem(i).isEmpty()) to = i;
                for (int i = 8; i >= 0 && to < 0 && wapen; i--) if (inv.getItem(i).is(net.minecraft.world.item.Items.BOW)) to = i;
                for (int i = 8; i >= 0 && to < 0; i--) if (!tool(inv.getItem(i)) && !food(inv.getItem(i)) && !shulker(inv.getItem(i))) to = i;
                if (to < 0) to = inv.getSelectedSlot();
                Hands.swap(c, slot, to);
                Hands.closeScreen(c);
                return Status.done("");
            }
            // Een ander menu nog open (gezien 25-12: het villagermenu 50 ms na het kopen): dichtdoen en opnieuw, niet meteen opgeven.
            if (closes++ < 3) { Hands.closeScreen(c); wait = 0; return Status.BUSY; }
            return Status.fail("Er staat een ander menu open.");
        }
    }

    // ------------------------------------------------------------------ lopen
    /** Kijkt elke tik of ik nog ben waar ik hoor te zijn: verplaatste ik verder dan mijn eigen vaart verklaart (teruggezet door
     * de server, een portaal, een ender pearl), dan klopt de lopende route niet meer. */
    static final class Whereabouts {
        private Vec3 at; private double speed; private int tick; private Object level;
        boolean moved(Minecraft c) {
            var p = c.player; var now = p.position(); double v = p.getDeltaMovement().length();
            boolean jump = level != null && (level != c.level || p.tickCount - tick <= 2 && jumped(now.distanceTo(at), Math.max(speed, v)));
            at = now; speed = v; tick = p.tickCount; level = c.level;
            return jump;
        }
        static boolean jumped(double dist, double speed) { return dist > 2 + 2.5 * speed; }
    }
    /** Afstand van een punt tot het lijnstuk a-b: hoe ver ben ik van mijn route af? */
    static double offLine(Vec3 p, Vec3 a, Vec3 b) {
        var d = b.subtract(a); double l = d.lengthSqr();
        double t = l < 1e-9 ? 0 : Math.max(0, Math.min(1, p.subtract(a).dot(d) / l));
        return p.distanceTo(a.add(d.scale(t)));
    }
    /** Te ver om te lopen: een lang pad naar iets dat ook echt verderop ligt (een omweg door een deur blijft lopen). */
    static boolean farWalk(int steps, double dist) { return steps > 40 && dist > 16; }
    static class Walk implements Task {
        private int beurt = Muur.beurt();
        private final Whereabouts where = new Whereabouts();
        final BlockPos target; final double within; final String naam;
        private List<Pathfinder.Node> path; private int index, stuck, replans, cooldown;
        private Vec3 last;
        /** Hoe vaak ik (ergens) vast kwam te zitten in het water; de mijn telt dit om een ondergelopen chunk te herkennen. */
        static volatile int wetStuck;
        Walk(BlockPos target, double within, String naam) { this.target = target; this.within = within; this.naam = naam; }
        public String titel() { return "Lopen naar " + (naam != null ? naam : target.toShortString()); }
        /** Is dit een goede plek om te staan? */
        boolean goal(Pathfinder.Node n) {
            return Math.hypot(n.x() - target.getX(), n.z() - target.getZ()) <= within && Math.abs(n.y() - target.getY()) <= Math.max(2, within);
        }
        public void reset() { path = null; stuck = 0; replans = 0; }
        boolean arrived(Minecraft c) {
            var p = c.player;
            double dx = p.getX() - (target.getX() + .5), dz = p.getZ() - (target.getZ() + .5);
            return Math.hypot(dx, dz) <= within + .3 && Math.abs(p.getY() - target.getY()) <= Math.max(2, within);
        }
        private Task hop; private int grounds, hops, wet, shores;
        /** Uit het water: vliegen naar de dichtstbijzijnde droge plek met open lucht erboven (hooguit 2 keer per wandeling). */
        private boolean toShore(Minecraft c, Hands h) {
            wet = 0;
            if (shores >= 2 || !Fly.canFly(c)) return false;
            var w = new World(c.level); var me = c.player.blockPosition(); BlockPos best = null; double bd = 1e9;
            for (int dx = -10; dx <= 10; dx++) for (int dz = -10; dz <= 10; dz++) for (int dy = -1; dy <= 6; dy++) {
                var q = me.offset(dx, dy, dz);
                if (w.water(q.getX(), q.getY(), q.getZ()) || !Pathfinder.walkable(w, q.getX(), q.getY(), q.getZ()) || World.hot(c.level, q) || Unstuck.headroom(c, q) < 3) continue;
                double d = q.distSqr(me) + q.distSqr(target) * .1; if (d < bd) { bd = d; best = q; }
            }
            if (best == null) return false;
            shores++; wetStuck++; stop(c, h); path = null; Log.d("LOPEN", "vast in het water: naar de kant bij " + best.toShortString());
            // Eerst recht omhoog het water uit, dan pas opzij: anders duwt hij tegen de oever.
            hop = new Seq(List.of(Fly.to(c, me.getX(), best.getY() + 1, me.getZ(), "Uit het water"), new Later("Naar de kant", toFly(best))));
            return true;
        }
        private static java.util.function.Supplier<Task> toFly(BlockPos q) { return () -> Fly.to(Minecraft.getInstance(), q.getX(), q.getY(), q.getZ(), "Naar de kant").precise(.3); }
        /** Een vrije plek (2 hoog) waar ik mag staan, zo dicht mogelijk bij mij. */
        private BlockPos hopCell(Minecraft c) {
            var l = c.level; var me = c.player.blockPosition(); int r = (int) Math.ceil(Math.max(1, within)); BlockPos best = null; double bd = 1e9;
            for (int dx = -r; dx <= r; dx++) for (int dy = -2; dy <= 2; dy++) for (int dz = -r; dz <= r; dz++) {
                var q = target.offset(dx, dy, dz);
                if (Math.hypot(dx, dz) > within || !l.getBlockState(q).getCollisionShape(l, q).isEmpty() || !l.getBlockState(q.above()).getCollisionShape(l, q.above()).isEmpty()
                    || !l.getFluidState(q).isEmpty() || World.hot(l, q)) continue;
                double d = q.distSqr(me); if (d < bd) { bd = d; best = q; }
            }
            return best;
        }
        /** Geen pad: meteen opgeven in plaats van 5 s opnieuw proberen of een sprongetje vliegen (Mine kiest zelf een plek). */
        boolean quick;
        private int flights; private Land land; private int landTries, doorWait, closeWait, airT; private boolean sinking; private BlockPos opened;
        public Status tick(Minecraft c, Hands h) {
            var p = c.player;
            if (where.moved(c) && path != null) { Log.d("LOPEN", "ineens verplaatst naar " + p.blockPosition().toShortString() + ": nieuw pad"); stop(c, h); path = null; cooldown = 0; }
            if (hop != null) {
                var hs = hop.tick(c, h);
                if (hs.state() == State.BEZIG && !arrived(c)) return hs;
                Fly.stop(c, h); // ook opzij en achteruit (gezien: die bleven ingedrukt en hij liep een minuut tegen de muur)
                hop = null; path = null; replans = 0; cooldown = 0;
                if (arrived(c)) { stop(c, h); return Status.done(""); }
                return Status.BUSY;
            }
            if (arrived(c)) { if (sinking) { h.hold(c, Hands.Key.SNEAK, false); sinking = false; } stop(c, h); return Status.done(""); }
            // Vlak bij het doel en nog vliegend in de lucht: zakken tot ik sta. Gezien: hing 2x 10 s zonder toetsen een block
            // boven de plek in de xp farm.
            if (Fly.flying(c) && !p.onGround() && Math.hypot(p.getX() - (target.getX() + .5), p.getZ() - (target.getZ() + .5)) < 2.5 && p.getY() >= target.getY() - .2) {
                h.hold(c, Hands.Key.SNEAK, true); sinking = true;
                if (++airT > 20 * 6) { h.hold(c, Hands.Key.SNEAK, false); sinking = false; airT = 0; return Status.fail("Ik kom niet omlaag."); }
                return Status.BUSY;
            }
            // Lopen terwijl vliegen aanstaat gaat mis: met vliegsnelheid schiet hij elk punt van het pad voorbij en pendelt
            // hij heen en weer (gezien in een test). Eerst landen, dan lopen.
            if (land != null) {
                var s = land.tick(c, h);
                if (s.state() == State.BEZIG) return s;
                land = null;
                return Status.BUSY;
            }
            // Geen grond onder mij (gezien: boven een lavameer): niet landen en niet hier beginnen met lopen, maar eerst naar vaste grond.
            if (Fly.flying(c) && !p.onGround() && !Land.floor(c, 3)) {
                stop(c, h); path = null;
                if (grounds++ >= 2 || (hop = toGround(c)) == null) return Status.fail("Ik hang in de lucht en vind geen vaste grond om vanaf te lopen.");
                return Status.BUSY;
            }
            if (Fly.flying(c) && landTries < 3) { stop(c, h); landTries++; land = new Land(); return Status.BUSY; }
            if (!p.onGround() && !p.isInWater() && path == null) { // eerst neerkomen
                // Nog aan het vliegen (landen lukte niet, bv. vlak boven de grond in de farm): zakken met sneak. Gezien: 10 s
                // stil zweven op 1 block boven het doel zonder dat er een toets werd ingedrukt.
                if (Fly.flying(c)) { h.hold(c, Hands.Key.SNEAK, true); sinking = true; }
                if (++airT > 20 * 6) { h.hold(c, Hands.Key.SNEAK, false); sinking = false; airT = 0; return Status.fail("Ik kom niet omlaag."); }
                return Status.BUSY;
            }
            airT = 0;
            if (sinking) { h.hold(c, Hands.Key.SNEAK, false); sinking = false; }
            // Nooit een lang eind lopen als ik kan vliegen: zodra er open lucht boven mij is, vliegend verder (25-12: 6 minuten te voet en zwemmend).
            if (path != null && !quick && flights < 2 && farWalk(path.size() - index, Math.sqrt(p.blockPosition().distSqr(target))) && p.tickCount % 5 == 0 && openUp(c)) {
                flights++; var q = hopCell(c); if (q == null) q = standNear(c, target);
                Log.d("LOPEN", "nog " + (path.size() - index) + " stappen te voet en open lucht boven mij: ik vlieg naar " + q.toShortString());
                stop(c, h); path = null; hop = FlyRoute.of(c, q, "Vlieg naar " + (naam != null ? naam : target.toShortString())); return Status.BUSY;
            }
            if (beurt != Muur.beurt()) { beurt = Muur.beurt(); path = null; cooldown = 0; }
            Muur.reis(target.getX() + .5, target.getY(), target.getZ() + .5, System.currentTimeMillis());
            if (path == null || index >= path.size()) {
                // Pad af maar nog niet aangekomen: niet eindeloos opnieuw hetzelfde pad lopen.
                if (path != null && ++replans > 4) { stop(c, h); return Status.fail("Kom niet bij " + titel().substring(11) + "."); }
                if (cooldown-- > 0) return Status.BUSY;
                var world = new World(c.level);
                var goal = World.node(target);
                var r = Pathfinder.find(world, World.feet(c), this::goal, goal, 30000);
                Log.d("LOPEN", "pad naar " + target.toShortString() + " vanaf " + p.blockPosition().toShortString() + ": " + (r.path().isEmpty() ? "geen pad" : r.path().size() + " stappen") + " (poging " + (replans + 1) + ")");
                // Al op een goede plek volgens het padzoeken (vanaf het midden van dit blok), maar vanaf waar ik precies sta
                // niet: naar het midden van het blok stappen. Anders stond hij hier eindeloos stil ("geen pad").
                if (r.path().isEmpty() && r.complete() && Math.hypot(p.getX() - (Math.floor(p.getX()) + .5), p.getZ() - (Math.floor(p.getZ()) + .5)) > .2) {
                    path = List.of(World.feet(c)); index = 0; last = p.position(); stuck = 0;
                    return Status.BUSY;
                }
                // Lopend kom ik er niet (een fence eromheen) en ik ben er al bijna: eroverheen vliegen in plaats van steeds opnieuw proberen.
                boolean fenced = !r.path().isEmpty() && !r.complete() && replans >= 1;
                if (r.path().isEmpty() || fenced) {
                    if (!fenced && p.isInWater() && toShore(c, h)) return Status.BUSY;
                    // Geen looppad maar dichtbij (gezien: van de plek in de xp farm naar de table en het anvil): kort vliegen.
                    if (!quick && hop == null && hops < 2 && p.position().distanceTo(Vec3.atCenterOf(target)) < 12 && Fly.canFly(c)) {
                        var q = hopCell(c);
                        if (q != null) { hops++; Log.d("LOPEN", "geen looppad, kort vliegen naar " + q.toShortString()); // Pas plannen als ik eraan begin (na Rise sta ik ergens anders), en om wat er in de weg staat heen.
                            final BlockPos hq = q; final String ht = "Kort vliegen naar " + titel().substring(11);
                            hop = new Later(ht, () -> { var t = FlyRoute.of(Minecraft.getInstance(), hq, ht); return t instanceof Fly f ? f.precise(.3) : ((FlyRoute) t).precise(.3); });
                            // Een plafond boven mijn hoofd (gezien: uit de nis in de xp farm naar de table botste hij tegen het dak): eerst
                            // naar een open kolom en daar recht omhoog.
                            var up = Rise.of(c, q.getY());
                            if (up != null) hop = new Seq(List.of(up, hop));
                            return Status.BUSY; }
                    }
                    if (!fenced) {
                        if (quick || ++replans > 4) { stop(c, h); return Status.fail("Geen pad gevonden naar " + titel().substring(11) + "."); }
                        cooldown = 8; return Status.BUSY;
                    }
                }
                path = r.path(); index = 0; last = p.position(); stuck = 0;
            }
            var n = path.get(index);
            // Een dichte deur of hek op het pad (bv. een huis in een dorp met een kist erin): opendoen, zoals jij.
            for (int k = index; k < Math.min(path.size(), index + 3); k++) {
                var q = path.get(k);
                for (int dy = 0; dy <= 1; dy++) {
                    var dp = new BlockPos(q.x(), q.y() + dy, q.z());
                    if (!World.closedDoor(c.level.getBlockState(dp))) continue;
                    Vec3 da = World.aimUse(c, dp, REACH);
                    if (da == null) break;
                    h.hold(c, Hands.Key.VOORUIT, false); h.hold(c, Hands.Key.SPRINT, false); h.hold(c, Hands.Key.SPRING, false);
                    look(c, da, 2); Muur.geenReis();
                    if (c.hitResult instanceof BlockHitResult b && b.getBlockPos().equals(dp) && !safeHand(c, h) && doorWait++ % 8 == 0) { h.tap(c, Hands.Key.GEBRUIK); opened = dp; }
                    if (doorWait > 80) { stop(c, h); return Status.fail("De deur bij " + dp.toShortString() + " ging niet open."); }
                    return Status.BUSY;
                }
            }
            doorWait = 0;
            // Door de deur heen: weer dichtdoen (anders lopen er mobs je basis in).
            if (opened != null) {
                var st = c.level.getBlockState(opened);
                boolean onPath = false;
                for (int k = Math.max(0, index - 1); k < Math.min(path.size(), index + 2); k++) onPath |= path.get(k).x() == opened.getX() && path.get(k).z() == opened.getZ();
                if (!World.door(st) || World.closedDoor(st)) opened = null;
                else if (!onPath && p.position().distanceTo(Vec3.atCenterOf(opened)) > 1.6) {
                    Vec3 da = World.aimUse(c, opened, REACH);
                    if (da == null) opened = null;
                    else {
                        h.hold(c, Hands.Key.VOORUIT, false); h.hold(c, Hands.Key.SPRINT, false);
                        look(c, da, 2);
                        if (safeHand(c, h)) return Status.BUSY;
                        if (c.hitResult instanceof BlockHitResult b && b.getBlockPos().equals(opened)) { h.tap(c, Hands.Key.GEBRUIK); opened = null; }
                        else if (++closeWait > 30) { opened = null; closeWait = 0; }
                        return Status.BUSY;
                    }
                }
            }
            Vec3 center = new Vec3(n.x() + .5, n.y(), n.z() + .5);
            Muur.kant(center.x - p.getX(), center.y - p.getY(), center.z - p.getZ());
            double dist = Math.hypot(center.x - p.getX(), center.z - p.getZ());
            // Van mijn pad af geduwd (water, een mob, een val): niet terug naar het oude punt, maar een nieuw pad vanaf hier.
            if (dist > 3 && p.onGround() && index > 0) { Log.d("LOPEN", "van het pad af bij " + p.blockPosition().toShortString() + ": nieuw pad"); stop(c, h); path = null; cooldown = 0; if (++replans > 8) return Status.fail("Kom niet bij " + titel().substring(11) + "."); return Status.BUSY; }
            if (dist < .45 && Math.abs(p.getY() - n.y()) < 1.2) { index++; return Status.BUSY; }
            // Er al voorbij (doorgeschoten, vallen, zwemmen): verder met het volgende punt en niet omdraaien. Gezien: de camera
            // draaide 230 graden heen en weer in 1,5 s.
            if (index + 1 < path.size() && dist < 1 && n.y() < p.getY() + .6 && n.y() > p.getY() - 1.2) {
                var nx = path.get(index + 1);
                if (Math.hypot(nx.x() + .5 - p.getX(), nx.z() + .5 - p.getZ()) < Math.hypot(nx.x() - n.x(), nx.z() - n.z())) { index++; return Status.BUSY; }
            }
            // In het water en het schiet niet op: naar de dichtstbijzijnde droge plek vliegen en vandaar opnieuw.
            if (p.isInWater()) wet++; else wet = 0;
            if (wet > 60 && toShore(c, h)) return Status.BUSY;
            double yaw = Math.toDegrees(Math.atan2(-(center.x - p.getX()), center.z - p.getZ()));
            double err = Math.abs(wrap(yaw - p.getYRot()));
            // In de lucht niet omdraaien: dat helpt niet en geeft gezwaai. Eerst neerkomen.
            boolean falling = !p.onGround() && !p.isInWater() && !Fly.flying(c) && err > 60;
            if (!falling) { turn(c, yaw, 8, 4); err = Math.abs(wrap(yaw - p.getYRot())); }
            h.hold(c, Hands.Key.VOORUIT, err < 40);
            int ahead = path.size() - index;
            h.hold(c, Hands.Key.SPRINT, err < 20 && ahead > 2 && !p.isInWater());
            boolean up = n.y() > Math.floor(p.getY() + .2) || p.horizontalCollision && p.onGround() || p.isInWater() && n.y() > p.getY() - 1.5; // hoofd boven water
            h.hold(c, Hands.Key.SPRING, up);
            // Springen op dezelfde plek telt niet als vooruitgang (28-12: 59 s tegen een muur gesprongen).
            if (Math.hypot(p.getX() - last.x, p.getZ() - last.z) > .3 || Math.abs(p.getY() - last.y) > .3 && (p.onGround() || p.isInWater() || p.onClimbable() || Fly.flying(c))) { last = p.position(); stuck = 0; }
            // Een stap van 2 hoog lukt nooit: het pad begon op de verkeerde hoogte.
            else if (p.onGround() && dist < 1.6 && n.y() > Math.floor(p.getY() + .2) + 1 && stuck > 2) { Log.d("LOPEN", "stap naar " + n.x() + " " + n.y() + " " + n.z() + " is te hoog vanaf " + p.blockPosition().toShortString() + ": nieuw pad"); path = null; stuck = 0; if (++replans > 4) { stop(c, h); return Status.fail("Kom niet bij " + titel().substring(11) + "."); } }
            else if (++stuck > 30) { Log.d("LOPEN", "vast bij " + p.blockPosition().toShortString() + " op weg naar " + n.x() + " " + n.y() + " " + n.z() + (p.horizontalCollision ? " (tegen een muur)" : "")); path = null; stuck = 0; if (++replans > (Fly.canFly(c) ? 2 : 6)) { stop(c, h); return Status.fail("Vast komen te zitten."); } } // kan ik vliegen, dan vliegt Go daarna
            return Status.BUSY;
        }
        static void stop(Minecraft c, Hands h) {
            for (var k : List.of(Hands.Key.VOORUIT, Hands.Key.ACHTERUIT, Hands.Key.LINKS, Hands.Key.RECHTS, Hands.Key.SPRINT, Hands.Key.SPRING)) h.hold(c, k, false);
        }
    }

    // ------------------------------------------------------------------ graven
    /** Breekt een reeks blokken. Het blok wordt eerst echt in het vizier genomen; daarna houdt hij de aanvaltoets vast. */
    static class Mine implements Task {
        private final List<BlockPos> todo;
        BlockPos current() { return current; }
        List<BlockPos> targets() { return todo.isEmpty() ? List.of(current != null ? current : BlockPos.ZERO) : todo; }
        private final Predicate<BlockState> wanted;
        private final String titel;
        private BlockPos current; private Walk walk; private Task fly; private ToHotbar fetch; private Plug plug;
        private final Deque<BlockPos> leaks = new ArrayDeque<>(); private int plugged; private BlockPos flownFor;
        private int ticks, skipped, broken, unreachable, empty, skipRun;
        private final List<String> notes = new ArrayList<>();
        private AABB area;
        private int pickup = -1;
        /** Laag voor laag: zo hoog is een laag, en zo breed een strook binnen de laag (0 = de hele breedte). */
        int layerH = 0, layerW = 0;
        Mine(List<BlockPos> targets, Predicate<BlockState> wanted, String titel, AABB area) {
            this.todo = new ArrayList<>(targets); this.wanted = wanted; this.titel = titel; this.area = area;
        }
        /** Blokken die ik ook moet breken om ergens bij te komen (een gangetje naar quartz in een muur), wat ze ook zijn. */
        final Set<BlockPos> tunnel = new HashSet<>();
        private boolean want(BlockPos p, BlockState st) { return wanted.test(st) || tunnel.contains(p) && !st.isAir() && st.getFluidState().isEmpty(); }
        public String titel() { return titel + " (" + broken + " gebroken" + (skipped > 0 ? ", " + skipped + " overgeslagen" : "") + ")"; }
        public String doing() {
            if (fetch != null) return "gereedschap pakken";
            if (plug != null) return "lava/water dichtmaken";
            if (land != null) return "landen (vliegen uit)";
            if (collectT > 0) return "spullen oprapen";
            if (fly != null) return "vliegen naar blok " + (current == null ? "" : current.toShortString());
            if (walk != null) return "lopen naar blok " + (current == null ? "" : current.toShortString());
            if (current != null) return "hakken/mikken op " + current.toShortString() + " " + World.id(Minecraft.getInstance().level.getBlockState(current)).replace("minecraft:", "");
            return "volgende blok kiezen (" + todo.size() + " te gaan, " + later.size() + " voor later)";
        }
        public void reset() { walk = null; fly = null; fetch = null; ticks = 0; }
        int broken() { return broken; }
        boolean empty() { return todo.isEmpty() && current == null; }

        private boolean safe(Minecraft c, BlockPos pos) {
            var lvl = c.level;
            boolean canPlug = filler(c) >= 0 && !Style.current().solutions().choice("lava", "dichtmaken").equals("weglopen");
            for (var d : Direction.values()) if (World.lava(lvl.getBlockState(pos.relative(d))) && !canPlug) { note("lava naast " + pos.toShortString() + (filler(c) < 0 ? " en geen blokken om dicht te maken" : "")); return false; }
            var s = lvl.getBlockState(pos);
            if (s.getDestroySpeed(lvl, pos) < 0) return false;
            // Het blok onder je voeten: niet als je daarna diep valt of in iets gevaarlijks landt.
            var feet = c.player.blockPosition();
            if (pos.getX() == feet.getX() && pos.getZ() == feet.getZ() && pos.getY() < feet.getY()) {
                int fall = 0; var q = pos.below();
                while (fall < 6 && lvl.getBlockState(q).getCollisionShape(lvl, q).isEmpty() && !World.lava(lvl.getBlockState(q))) { fall++; q = q.below(); }
                if (fall > 2 || World.danger(lvl.getBlockState(q))) { note("val onder " + pos.toShortString()); return false; }
            }
            return true;
        }
        private void note(String s) { if (notes.size() < 5) notes.add(s); }

        public Status tick(Minecraft c, Hands h) {
            if (!wetLooked) {
                wetLooked = true;
                wet = diver(c) && todo.stream().anyMatch(q -> underwater(World.id(c.level.getBlockState(q))) && wanted.test(c.level.getBlockState(q)));
                if (wet) Log.d("MINEN", "dit ligt onder water en ik heb een helm met Respiration: ik mag het water in");
            }
            if (fetch != null) {
                var s = fetch.tick(c, h);
                if (s.state() == State.BEZIG) return s;
                fetch = null;
                if (s.state() == State.MISLUKT) return s;
            }
            if (plug != null) {
                var s = plug.tick(c, h);
                if (s.state() == State.BEZIG) return s;
                plug = null;
                if (s.state() == State.KLAAR) plugged++; else note(s.info());
                return Status.BUSY;
            }
            if (!leaks.isEmpty()) {
                var f = leaks.poll();
                if (!c.level.getBlockState(f).getFluidState().isEmpty()) { release(c, h); plug = new Plug(f); }
                return Status.BUSY;
            }
            if (free(c) == 0 && !volMag) { release(c, h); return new Status(State.OPSLAG_NODIG, "Inventaris vol."); }
            // Tussendoor de spullen oprapen die bij het hakken vielen, zodat ze niet blijven liggen of verdwijnen.
            if (current == null && collect(c, h)) return Status.BUSY;
            if (current == null) {
                current = nextTarget(c);
                ticks = 0; walk = null; fly = null;
                if (current == null) return pickup(c, h);
            }
            var lvl = c.level;
            var state = lvl.getBlockState(current);
            if (state.isAir() || !want(current, state)) {
                // Kwam er lava of water vrij? Dan dichtmaken zoals jij dat doet, voor hij verder hakt.
                boolean water = !wet && !noWaterPlug && Style.current().solutions().choice("water", "dichtmaken").equals("dichtmaken");
                for (var q : List.of(current, current.above(), current.below(), current.north(), current.south(), current.east(), current.west())) {
                    var fs = c.level.getBlockState(q).getFluidState();
                    if (fs.isEmpty() || leaks.contains(q)) continue;
                    boolean isLava = World.lava(c.level.getBlockState(q));
                    if (isLava || water && fs.isSource()) { if (isLava) leaks.addFirst(q); else leaks.addLast(q); }
                }
                if (!tunnel.contains(current)) throughN = 0;
                spotFails = 0;
                current = null; broken++; skipRun = 0;
                // Meteen door naar het volgende blok, met de aanvalstoets nog ingedrukt: vloeiend, zonder tussenpauze.
                if (chain++ < 2) { var st2 = tick(c, h); chain = 0; return st2; }
                chain = 0; return Status.BUSY;
            }
            if (!safe(c, current)) { skipped++; current = null; release(c, h); return Status.BUSY; }
            // Slaan telt hier niet: hoe lang dat mag hangt af van het blok en mijn tool (hitT hieronder). Steen met de hand duurt 7,5 s, zwevend 37 s.
            if ((!h.holding(Hands.Key.AANVAL) || !current.equals(hitFor)) && ++ticks > 20 * 12) {
                skipped++; note("te lang bezig met " + current.toShortString());
                // Het blokje ernaast lukt dan meestal ook niet (plafond, geen pad): die ook laten (gezien: elk blok van een
                // quartz-ader 12 s tegen een plafond duwen). Drie keer achter elkaar niets: deze hele plek laten.
                final var cur = current; int before = todo.size();
                todo.removeIf(q -> q.distSqr(cur) <= 2 * 2);
                skipped += before - todo.size();
                current = null; release(c, h);
                if (++skipRun >= 3) return Status.fail("Hier kom ik niet bij de blokken (plafond of geen pad); ik zoek een andere plek.");
                return Status.BUSY;
            }

            // Meer dan 2 s op dezelfde plek zonder te slaan (geen pad, mikken lukt niet): niet blijven staan, eerst een ander
            // blok; dit komt aan het eind nog een keer (gezien: tot 11 s stil, en bij zand sloeg hij maar 15% van de tijd).
            var now = c.player.position();
            if (idleAt == null || idleAt.distanceToSqr(now) > .3 * .3 || h.holding(Hands.Key.AANVAL) || land != null || DigOut.busy()) { idleAt = now; idleT = 0; }
            else if (++idleT > 45 && !todo.isEmpty()) {
                idleT = 0; Log.d("MINEN", "2 s stil bij " + current.toShortString() + " (" + doing() + "): eerst een ander blok");
                noThrough.add(current);
                if (!retried) later.add(current); else { skipped++; note("niet gelukt " + current.toShortString()); }
                if (fly != null) Fly.stop(c, h);
                walk = null; fly = null; current = null; release(c, h); return Status.BUSY;
            }

            // Onderweg naar een betere plek voor een blok dat ik al kan zien: eerst daar aankomen (anders stopte de vlucht na 1 tik).
            if (relocating) {
                if (fly != null && ++flyT < 20 * 10) { ticks--; if (fly.tick(c, h).state() == State.BEZIG) return Status.BUSY; }
                relocating = false; if (fly != null) { Fly.stop(c, h); fly = null; }
                return Status.BUSY;
            }
            // Eén mikpunt aanhouden zolang het te zien is: elke tik een ander punt geeft een vizier dat nooit stil staat.
            Vec3 eye0 = c.player.getEyePosition();
            boolean keep = keepAim != null && current.equals(keepFor) && World.seesPoint(c, eye0, keepAim, current, REACH);
            // Een punt waar een klein beetje mis nog steeds raak is: op de rand bleef zijn vizier net naast het blok hangen (17 s).
            Vec3 aim = keep ? keepAim : World.aimUse(c, current, REACH);
            // Mijn vizier staat er al op: dat punt is dus goed (gezien: 10 keer heen en weer tussen de ore en het blok ervoor).
            if (aim == null && c.hitResult instanceof BlockHitResult hb && hb.getType() == HitResult.Type.BLOCK && hb.getBlockPos().equals(current)) aim = hb.getLocation();
            keepAim = aim; keepFor = current;
            // Vallend grind of zand boven het blok en jij staat eronder: eerst opzij, anders val je erin vast.
            boolean under = underFalling(c, current);
            if (aim == null || under) {
                release(c, h);
                if (fly != null) {
                    var s = fly.tick(c, h);
                    if (s.state() == State.BEZIG && (DigOut.busy() || ++flyT < 20 * 30)) { ticks--; return Status.BUSY; }
                    fly = null; Fly.stop(c, h);
                    // Kwam ik er niet: die plek niet nog eens, een andere proberen (hooguit 3).
                    if (spot != null && c.player.position().distanceTo(Vec3.atBottomCenterOf(spot)) > 1.2) { badSpots.add(spot); spot = null; if (++spotFails < 3) toSpot(c); }
                    return Status.BUSY;
                }
                // Zelf kiezen: vliegend erheen als je al vliegt en het verder is dan een paar blokken, als het ver is,
                // of als het blok hoger ligt dan je staand kunt raken. Anders lopen.
                double far = c.player.position().distanceTo(Vec3.atCenterOf(current));
                boolean high = current.getY() - c.player.getBlockY() > 3;
                // Dichtbij maar er zit een blok voor: dat eerst weghakken, niet omlopen.
                if (!under && through(c)) return Status.BUSY;
                if (walk == null && (!noFly || through != null) && Fly.canFly(c) && flownFor != current && (wet && c.player.isInWater() || Fly.flying(c) && far > 6 || far > 14 || high)) {
                    flownFor = current; if (toSpot(c)) return Status.BUSY;
                }
                // In de nether loop ik niet ver naar een blok: het looppad ging omlaag tot vlak bij de lava. Vliegen of een ander blok.
                if (walk == null && far > 6 && Fly.canFly(c) && c.level.dimension().equals(net.minecraft.world.level.Level.NETHER)) {
                    if (flownFor != current) { flownFor = current; if (toSpot(c)) return Status.BUSY; }
                    if (!retried) later.add(current); else { unreachable++; skipped++; note("onbereikbaar " + current.toShortString()); }
                    current = null; return Status.BUSY;
                }
                if (walk == null) {
                    final BlockPos t = current;
                    walk = new Walk(t, 3, null) {
                        { quick = true; }
                        @Override boolean arrived(Minecraft c2) { return World.reachable(c2, t, REACH) && !underFalling(c2, t); }
                        // Staan waar je met je ogen binnen bereik van het blok bent, niet alleen ergens in de buurt.
                        @Override boolean goal(Pathfinder.Node n) {
                            double ex = n.x() + .5, ey = n.y() + 1.62, ez = n.z() + .5;
                            double dx = Math.max(t.getX() - ex, Math.max(0, ex - (t.getX() + 1))), dy = Math.max(t.getY() - ey, Math.max(0, ey - (t.getY() + 1))),
                                dz = Math.max(t.getZ() - ez, Math.max(0, ez - (t.getZ() + 1)));
                            if (under && n.x() == t.getX() && n.z() == t.getZ()) return false;
                            return Math.sqrt(dx * dx + dy * dy + dz * dz) <= REACH - .6;
                        }
                    };
                }
                var s = walk.tick(c, h);
                // Wel dichtbij, maar het blok zit achter een ander blok (geen kant te zien): niet blijven staan, eerst iets anders.
                if (s.state() == State.KLAAR && aim == null && !under) {
                    walk = null; Walk.stop(c, h);
                    if ((!noFly || through != null) && Fly.canFly(c) && flownFor != current) { flownFor = current; if (toSpot(c)) return Status.BUSY; }
                    if (!retried) later.add(current); else { skipped++; note("niet te zien " + current.toShortString()); }
                    current = null; return Status.BUSY;
                }
                if (s.state() == State.MISLUKT) {
                    walk = null;
                    // Steeds geen pad en niets gehakt: dit hele stuk is niet te bereiken (gezien 25-12: 899 keer "geen pad" langs een oever).
                    if (broken != pathBroken) { pathBroken = broken; noPath = 0; }
                    if (++noPath >= 10 && layerH == 0 && tunnel.isEmpty()) { blocked = true; blockedAt = current; todo.clear(); later.clear(); retried = true; current = null; Walk.stop(c, h); return Status.BUSY; }
                    // Lopend geen plek gevonden: als vliegen kan, vliegend naast het blok gaan staan.
                    if ((!noFly || through != null) && Fly.canFly(c) && flownFor != current) { flownFor = current; if (toSpot(c)) return Status.BUSY; }
                    // Later nog een keer: vaak zit er eerst een ander blok uit het gebied in de weg.
                    if (!retried) later.add(current); else { unreachable++; skipped++; note("onbereikbaar " + current.toShortString()); }
                    current = null;
                }
                return Status.BUSY;
            }
            if (walk != null) { Walk.stop(c, h); walk = null; }
            if (fly != null) { Fly.stop(c, h); fly = null; }
            // Binnen bereik en er is grond onder je: vliegen uit en staan, want in de lucht hak je vijf keer zo traag.
            // Om verder te komen zet hij vliegen vanzelf weer aan (hierboven).
            if (land != null) {
                var s = land.tick(c, h);
                if (s.state() == State.BEZIG) return s;
                land = null;
                if (s.state() == State.MISLUKT) landFailed++;
                return Status.BUSY;
            }
            boolean hover = spot != null && c.player.position().distanceTo(Vec3.atBottomCenterOf(spot)) < 1.5 && c.level.getBlockState(spot.below()).getCollisionShape(c.level, spot.below()).isEmpty();
            if (Fly.flying(c) && !hover && !hoverOk && landFailed < 3 && Land.groundBelow(c) && !c.player.blockPosition().below().equals(current)) { release(c, h); land = new Land(); return Status.BUSY; }
            // Zwevend hakken gaat vijf keer zo traag. Is er een plek op de grond (of op de bodem van het water) binnen bereik, dan daarheen.
            if (!hoverOk && !c.player.onGround() && Fly.flying(c) && (!noFly || through != null) && !current.equals(groundFor)) {
                groundFor = current;
                if (state.getDestroyProgress(c.player, lvl, current) < 1 / 25f && toSpot(c, true)) { relocating = true; release(c, h); Log.d("MINEN", "zwevend gaat te traag: naar vaste grond bij " + spot.toShortString()); return Status.BUSY; }
            }
            // Veel langer aan het slaan dan dit blok hoort te kosten: ergens anders gaan staan, daarna dit blok laten.
            if (h.holding(Hands.Key.AANVAL)) hitT++;
            float per = state.getDestroyProgress(c.player, lvl, current);
            if (!current.equals(hitFor)) { hitFor = current; hitT = 0; moved = false; }
            else if (hitT > 40 + 3 / Math.max(.002f, per)) {
                hitT = 0; badSpots.add(c.player.blockPosition()); release(c, h);
                Log.d("MINEN", "ik sla te lang op " + current.toShortString() + " " + World.id(state) + (moved ? ": eerst een ander blok" : ": dichterbij gaan staan"));
                if (!moved && Fly.canFly(c) && (!noFly || through != null) && toSpot(c)) { moved = relocating = true; return Status.BUSY; }
                noThrough.add(current); if (!retried && !todo.isEmpty()) later.add(current); else { skipped++; note("lukt niet " + current.toShortString()); }
                current = null; return Status.BUSY;
            }
            int tool = bestTool(c, state);
            if (tool < 0 && needsTool(state) && !hand) { skipped++; note("geen gereedschap voor " + World.id(state)); current = null; release(c, h); return Status.BUSY; }
            if (tool >= 9) { release(c, h); fetch = new ToHotbar(tool); return Status.BUSY; }
            if (tool >= 0 && c.player.getInventory().getSelectedSlot() != tool) { h.hotbar(c, tool); return Status.BUSY; }
            // Met de hand: dan ook echt met een lege hand, niet met een bucket, food of een sword dat ervan slijt.
            if (tool < 0) { int leeg = handSlot(c); if (leeg >= 0 && c.player.getInventory().getSelectedSlot() != leeg) { h.hotbar(c, leeg); return Status.BUSY; } }
            // Draaien en meteen slaan zodra het blok in het vizier zit, zoals jij: niet eerst stilstaan tot je precies mikt.
            boolean onTarget = c.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK && b.getBlockPos().equals(current);
            if (!onTarget && c.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK) {
                // Zit er onderweg al een ander blok uit de lijst in je vizier, sla dat dan eerst.
                var other = b.getBlockPos();
                int i = todo.indexOf(other);
                if (i >= 0 && wanted.test(lvl.getBlockState(other)) && safe(c, other) && slice(todo).contains(other)) {
                    todo.set(i, current); current = other; ticks = 0; onTarget = true;
                    state = lvl.getBlockState(current);
                    int t2 = bestTool(c, state);
                    if (t2 >= 0 && t2 < 9 && c.player.getInventory().getSelectedSlot() != t2) { h.hotbar(c, t2); return Status.BUSY; }
                }
            }
            if (!onTarget) {
                // Mikpunt vlak naast mijn ogen (bv. een trap omlaag): look() houdt dan de oude richting aan en ik kijk de
                // verkeerde kant op. Dan naar het midden van het blok draaien.
                var eye = c.player.getEyePosition(); var mid = Vec3.atCenterOf(current);
                if (Math.hypot(aim.x - eye.x, aim.z - eye.z) < .35) {
                    // (Bijna) recht boven of onder mij. Sta ik eronder, dan recht omhoog; anders echt naar dat punt draaien. look()
                    // hield hier de oude richting aan en keek er dan naast (gezien: tot 17 s mikken op quartz 3 tot 5 blocks hoger).
                    double[] g = steep(eye.x, eye.y, eye.z, aim.x, aim.y, aim.z, current.getX(), current.getZ(), c.player.getYRot());
                    turn(c, g[0], g[1], .2);
                } else look(c, aim, .2);
                if (++aimStuck > 20) {
                    // Een seconde gemikt en nog niet raak: een ander punt, daarna een andere plek, daarna een ander blok.
                    aimStuck = 0; keepAim = null; aimMiss = current.equals(missFor) ? aimMiss + 1 : 1; missFor = current;
                    if (aimMiss == 1) look(c, mid, 1);
                    else {
                        Log.d("MINEN", "mikken op " + current.toShortString() + " lukt niet vanaf " + c.player.blockPosition().toShortString() + (aimMiss == 2 ? ": andere plek" : ": eerst een ander blok"));
                        release(c, h); badSpots.add(c.player.blockPosition());
                        if (aimMiss == 2 && Fly.canFly(c) && (!noFly || through != null) && toSpot(c)) { relocating = true; return Status.BUSY; }
                        noThrough.add(current); if (!retried && !todo.isEmpty()) later.add(current); else { skipped++; note("niet te raken " + current.toShortString()); }
                        current = null; return Status.BUSY;
                    }
                }
            } else aimStuck = 0;
            // Gras of een bloem voor het blok: dat slaat de aanval eerst weg (zoals bij jou), daarna het blok zelf.
            h.hold(c, Hands.Key.AANVAL, onTarget || World.softInWay(c, current));
            // In de lucht hak je vijf keer zo traag. Vlieg je vlak boven de grond, zak dan even (sneaken) zodat je staat.
            var pl = c.player;
            boolean low = !pl.onGround() && Fly.flying(c) && !lvl.getBlockState(pl.blockPosition().below()).getCollisionShape(lvl, pl.blockPosition().below()).isEmpty()
                && !pl.blockPosition().below().equals(current);
            h.hold(c, Hands.Key.SNEAK, low);
            return Status.BUSY;
        }
        private final List<BlockPos> later = new ArrayList<>();
        /** Blokken die weg mogen als ze voor de ore zitten (gezet door Dig); null: nooit iets anders weghakken. */
        java.util.function.Predicate<BlockPos> through; private final Set<BlockPos> noThrough = new HashSet<>(); private int throughN; private BlockPos throughFor;
        private BlockPos spot; private int spotFails, flyT; private final Set<BlockPos> badSpots = new HashSet<>();
        /** Is het blok dichtbij genoeg maar zit er een ander blok voor? Dan is dat nu eerst aan de beurt. */
        private boolean through(Minecraft c) {
            if (through != null && !tunnel.contains(current) && !current.equals(throughFor)) { throughFor = current; throughN = 0; }
            if (through == null || throughN >= 10) return false;
            Vec3 eye = c.player.getEyePosition(), mid = Vec3.atCenterOf(current);
            if (eye.distanceTo(mid) > REACH) return false;
            var hit = c.level.clip(new net.minecraft.world.level.ClipContext(eye, mid, net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, c.player));
            if (hit.getType() != HitResult.Type.BLOCK) return false;
            var b = hit.getBlockPos().immutable();
            if (b.equals(current) || noThrough.contains(b) || !through.test(b) || !safe(c, b) || underFalling(c, b)) return false;
            throughN++; tunnel.add(b); todo.add(0, current); current = b; ticks = 0; walk = null;
            Log.d("MINEN", "blok ervoor: eerst " + b.toShortString() + " weg");
            return true;
        }
        /** Vlieg naar een plek waar ik het blok kan zien en raken: liefst met grond eronder, anders zwevend, nooit boven lava.
         * Is er geen plek met zicht en mag ik blokken weghakken, dan een plek binnen bereik. */
        private boolean relocating; private Vec3 keepAim; private BlockPos keepFor, missFor; private int aimMiss;
        /** Blokken uit de lijst halen (vuur ernaast dat niet uitgaat); geeft terug hoeveel er overblijven. */
        int drop(Predicate<BlockPos> bad) { todo.removeIf(bad); if (current != null && bad.test(current)) current = null; return todo.size() + (current == null ? 0 : 1); }
        private BlockPos groundFor, hitFor; private int hitT; private boolean moved;
        private boolean toSpot(Minecraft c) { return toSpot(c, false); }
        private boolean toSpot(Minecraft c, boolean ground) {
            var q = spotFor(c, true, ground); if (q == null && ground) return false;
            if (q == null && through != null) q = spotFor(c, false, false);
            if (q == null) return false;
            spot = q; flyT = 0; walk = null;
            var t = FlyRoute.of(c, q, "Vlieg naar het blok");
            fly = t instanceof Fly f ? f.precise(.3) : ((FlyRoute) t).precise(.3);
            return true;
        }
        private BlockPos spotFor(Minecraft c, boolean sight, boolean onlyGround) {
            var l = c.level; var me = c.player.position(); var t = current;
            record Cand(BlockPos at, double cost) {}
            var cand = new ArrayList<Cand>();
            for (int dx = -4; dx <= 4; dx++) for (int dy = -5; dy <= 3; dy++) for (int dz = -4; dz <= 4; dz++) {
                var q = t.offset(dx, dy, dz);
                if (badSpots.contains(q) || new Vec3(q.getX() + .5, q.getY() + 1.62, q.getZ() + .5).distanceTo(Vec3.atCenterOf(t)) > REACH - .2) continue;
                if (!open(l, q, wet) || !open(l, q.above(), wet) || World.hot(l, q) || !floorNotLava(l, q)) continue;
                boolean ground = !l.getBlockState(q.below()).getCollisionShape(l, q.below()).isEmpty();
                if (!ground && onlyGround) continue;
                cand.add(new Cand(q, me.distanceTo(Vec3.atBottomCenterOf(q)) + (ground ? 0 : 3) + (dx == 0 && dz == 0 ? 6 : 0)));
            }
            cand.sort(Comparator.comparingDouble(Cand::cost));
            for (var k : cand) if (!sight || World.aimFrom(c, new Vec3(k.at.getX() + .5, k.at.getY() + 1.62, k.at.getZ() + .5), t, REACH - .1) != null) return k.at;
            return null;
        }
        /** Voor clay met Respiration op: onder water staan en vliegen mag (alleen water, nooit lava). */
        /** Vrijgekomen water laten lopen (op weg naar boven door een plafond met water eronder). */
        boolean noWaterPlug;
        private boolean wet, wetLooked;
        private static boolean open(net.minecraft.world.level.Level l, BlockPos q, boolean wet) {
            var f = l.getFluidState(q);
            return l.getBlockState(q).getCollisionShape(l, q).isEmpty() && (f.isEmpty() || wet && f.is(net.minecraft.tags.FluidTags.WATER));
        }
        /** Onder deze plek eerst een vloer, geen lava of een diepte die ik niet zie. */
        private static boolean floorNotLava(net.minecraft.world.level.Level l, BlockPos q) {
            for (int k = 1; k <= 64; k++) {
                var b = q.below(k);
                if (l.getFluidState(b).is(net.minecraft.tags.FluidTags.LAVA)) return false;
                if (!l.getBlockState(b).getCollisionShape(l, b).isEmpty()) return true;
            }
            return false;
        }
        private boolean retried;
        /** Te vaak geen pad: opgegeven bij dit blok. */
        boolean blocked; BlockPos blockedAt; private int noPath, pathBroken;
        private Land land; private int landFailed, aimStuck, idleT; private Vec3 idleAt;
        /** In een gang: niet vliegen, alleen lopen (gezien: vliegend in de trap omhoog gebotst). */
        boolean noFly;
        /** Zwevend blijven hakken (uit een gat komen): niet eerst landen. */
        boolean hoverOk;
        /** Niets oprapen (gangstap), of alleen dit (debris): gezien: tot 25 s wachten op netherrack die hij niet kon pakken. */
        /** Een gang om weg te komen: zonder bruikbaar gereedschap met de hand (traag, maar beter dan vastzitten). */
        boolean hand;
        /** Een volle tas geeft niet: het gaat om de weg, niet om de spullen. */
        boolean volMag;
        boolean noPickup; java.util.function.Predicate<net.minecraft.world.item.ItemStack> pickOnly;
        private int chain, collectedAt, collectT; private Walk collectWalk; private final Set<Integer> skipItems = new HashSet<>();
        /** Liggen er na een stuk of 20 blokken spullen vlak bij (binnen 7 blokken, ongeveer op mijn hoogte)? Dan even oprapen, hooguit 4 seconden. */
        private boolean collect(Minecraft c, Hands h) {
            if (area == null || free(c) == 0 || noPickup || pickOnly != null) return false;
            if (collectT == 0 && broken - collectedAt < 40) return false;
            var p = c.player;
            var items = c.level.getEntitiesOfClass(ItemEntity.class, area.inflate(2), e -> e.distanceToSqr(p) < 49 && Math.abs(e.getY() - p.getY()) < (wet ? 6 : 2.5) && (wet || e.onGround()) && !skipItems.contains(e.getId()));
            if (items.isEmpty() || ++collectT > 80) { collectT = 0; collectedAt = broken; collectWalk = null; Walk.stop(c, h); return false; }
            release(c, h);
            var near = items.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).get();
            if (wet) { if (!flyTo(c, h, near)) skipItems.add(near.getId()); return true; }
            if (collectWalk == null || collectWalk.target.distSqr(near.blockPosition()) > 2) { collectWalk = new Walk(near.blockPosition(), .6, null); collectWalk.quick = true; }
            var s = collectWalk.tick(c, h);
            // "Aangekomen" maar het ligt er nog (bv. een blok lager in een gat, buiten oppakbereik): niet blijven
            // staan wachten (dat gaf pauzes van 4 seconden), dit item overslaan en door met het volgende of met minen.
            if (s.state() != State.BEZIG) { collectWalk = null; if (near.isAlive()) skipItems.add(near.getId()); }
            return true;
        }
        private int bandTop = Integer.MIN_VALUE; private final Map<BlockPos, Integer> rechecked = new HashMap<>();
        /** Voor hij een laag verlaat (en aan het eind): de laag nog eens nalopen op blokken die er nog staan
         * (vergeten, overgeslagen, of grind dat erin viel) en die eerst doen. Elk blok hooguit twee keer opnieuw. */
        private void recheck(Minecraft c) {
            if (layerH <= 0 || area == null) return;
            int top = Integer.MIN_VALUE;
            for (var b : todo) top = Math.max(top, b.getY());
            if (bandTop == Integer.MIN_VALUE) { bandTop = top; return; }
            if (!todo.isEmpty() && top > bandTop - layerH) return; // nog in dezelfde laag
            int x0 = (int) area.minX, x1 = (int) area.maxX - 1, z0 = (int) area.minZ, z1 = (int) area.maxZ - 1, yTop = (int) area.maxY - 1;
            int from = Math.max((int) area.minY, bandTop - layerH + 1);
            int added = 0;
            var have = new HashSet<>(todo);
            for (int y = yTop; y >= from; y--) for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                var q = new BlockPos(x, y, z);
                if (have.contains(q) || !World.has(c.level, q)) continue;
                var st = c.level.getBlockState(q);
                if (st.isAir() || !wanted.test(st)) continue;
                if (rechecked.merge(q, 1, Integer::sum) > 2) continue;
                todo.add(q); added++;
            }
            if (added == 0) bandTop = todo.isEmpty() ? Integer.MIN_VALUE : top;
        }
        protected BlockPos nextTarget(Minecraft c) {
            if (todo.isEmpty() && !later.isEmpty() && !retried) { retried = true; todo.addAll(later); later.clear(); }
            todo.removeIf(p -> {
                if (!World.has(c.level, p)) { skipped++; return true; }
                var s = c.level.getBlockState(p);
                if (s.isAir()) { empty++; return true; }
                return !want(p, s);
            });
            recheck(c);
            if (todo.isEmpty()) return null;
            // Eerst het gangetje, van buiten naar binnen: anders staat hij voor een ore die hij niet kan zien.
            for (var t : todo) if (tunnel.contains(t)) { todo.remove(t); return t; }
            var p = c.player; Vec3 eye = p.getEyePosition();
            var slice = slice(todo);
            if (rowCheck(c, slice)) slice = slice(todo);
            int i = choose(slice, BlockPos::getY, b -> eye.distanceToSqr(Vec3.atCenterOf(b)),
                b -> eye.distanceToSqr(Vec3.atCenterOf(b)) <= (REACH + 1) * (REACH + 1) && World.reachable(c, b, REACH),
                b -> turnCost(eye.x, eye.y, eye.z, p.getYRot(), p.getXRot(), b.getX() + .5, b.getY() + .5, b.getZ() + .5));
            var b = slice.get(i);
            todo.remove(b);
            return b;
        }
        private long rowKey = Long.MIN_VALUE; private int rowTop, rowLine;
        /** Gaat hij naar een nieuwe rij? Dan eerst de vorige rij (laaghoogte x rijlengte) nalopen op blokken die er nog
         * staan; die komen terug in de lijst en gaan vóór (de vorige rij ligt aan de kant waar hij vandaan komt). */
        private boolean rowCheck(Minecraft c, List<BlockPos> slice) {
            if (layerH <= 0 || layerW <= 0 || area == null || slice.isEmpty()) return false;
            boolean alongX = area.getXsize() >= area.getZsize();
            var b0 = slice.get(0);
            int top = Integer.MIN_VALUE; for (var b : slice) top = Math.max(top, b.getY());
            int line = alongX ? b0.getZ() : b0.getX();
            long key = ((long) top << 32) ^ (line & 0xffffffffL);
            if (key == rowKey) return false;
            long old = rowKey; int oTop = rowTop, oLine = rowLine;
            rowKey = key; rowTop = top; rowLine = line;
            if (old == Long.MIN_VALUE) return false;
            var have = new HashSet<>(todo); int added = 0;
            for (var q : rowCells(area, alongX, oTop, layerH, oLine)) {
                if (have.contains(q) || !World.has(c.level, q)) continue;
                var st = c.level.getBlockState(q);
                if (st.isAir() || !wanted.test(st) || !safe(c, q)) continue;
                if (rechecked.merge(q, 1, Integer::sum) > 2) continue;
                todo.add(q); added++;
            }
            if (added > 0) { rowKey = old; rowTop = oTop; rowLine = oLine; }
            return added > 0;
        }
        /** Alle blokken van één rij: laaghoogte hoog, 1 breed, over de hele lengte van het gebied. */
        static List<BlockPos> rowCells(AABB area, boolean alongX, int top, int layerH, int line) {
            var out = new ArrayList<BlockPos>();
            int from = Math.max((int) Math.floor(area.minY), top - layerH + 1);
            int a0 = (int) Math.floor(alongX ? area.minX : area.minZ), a1 = (int) Math.ceil(alongX ? area.maxX : area.maxZ) - 1;
            for (int y = top; y >= from; y--) for (int a = a0; a <= a1; a++) out.add(alongX ? new BlockPos(a, y, line) : new BlockPos(line, y, a));
            return out;
        }
        /** Alleen de bovenste laag (layerH hoog), en daarin de strook waar hij nu is: netjes laag voor laag, strook voor strook. */
        List<BlockPos> slice(List<BlockPos> all) {
            if (layerH <= 0 || area == null) return all;
            return slice(all, BlockPos::getY, BlockPos::getX, BlockPos::getZ, layerH, layerW,
                (int) Math.floor(area.minX), (int) Math.floor(area.minZ), (int) area.getXsize(), (int) area.getZsize(), (int) area.maxY - 1);
        }
        static <T> List<T> slice(List<T> all, java.util.function.ToIntFunction<T> y, java.util.function.ToIntFunction<T> x, java.util.function.ToIntFunction<T> z,
                int layerH, int layerW, int minX, int minZ, int xSize, int zSize, int topY) {
            int top = Integer.MIN_VALUE;
            for (var b : all) top = Math.max(top, y.applyAsInt(b));
            int t = top;
            var band = all.stream().filter(b -> y.applyAsInt(b) > t - layerH).toList();
            if (layerW <= 0 || band.isEmpty()) return band;
            boolean alongX = xSize >= zSize; // stroken lopen langs de lange kant
            int min = alongX ? minZ : minX;
            int layerNo = (topY - top) / layerH;
            java.util.function.ToIntFunction<T> strip = b -> ((alongX ? z.applyAsInt(b) : x.applyAsInt(b)) - min) / layerW;
            int cur = layerNo % 2 == 0 ? band.stream().mapToInt(strip).min().getAsInt() : band.stream().mapToInt(strip).max().getAsInt();
            return band.stream().filter(b -> strip.applyAsInt(b) == cur).toList();
        }
        /** Kiest het volgende blok: eerst wat je van hier kunt raken (hoogste laag eerst, dan wat het minst draaien kost),
         * anders het dichtstbijzijnde blok van de hoogste laag, zodat hij niet heen en weer loopt. */
        static <T> int choose(List<T> todo, java.util.function.ToIntFunction<T> y, java.util.function.ToDoubleFunction<T> dist2,
                Predicate<T> reachable, java.util.function.ToDoubleFunction<T> turn) {
            int top = Integer.MIN_VALUE;
            for (var b : todo) top = Math.max(top, y.applyAsInt(b));
            int best = -1; double score = Double.MAX_VALUE;
            for (int i = 0; i < todo.size(); i++) {
                var b = todo.get(i);
                if (!reachable.test(b)) continue;
                double s = turn.applyAsDouble(b) + 40 * (top - y.applyAsInt(b));
                if (s < score) { score = s; best = i; }
            }
            if (best >= 0) return best;
            for (int i = 0; i < todo.size(); i++) {
                var b = todo.get(i);
                double s = dist2.applyAsDouble(b) + 100 * (top - y.applyAsInt(b));
                if (s < score) { score = s; best = i; }
            }
            return best;
        }
        /** Hoeveel graden je moet draaien om naar een punt te kijken. */
        static double turnCost(double ex, double ey, double ez, float yRot, float xRot, double px, double py, double pz) {
            double dx = px - ex, dy = py - ey, dz = pz - ez;
            double yaw = Math.toDegrees(Math.atan2(-dx, dz)), pitch = Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz)));
            return Math.hypot(wrap(yaw - yRot), pitch - xRot);
        }
        private int pickWait, dropT, dropId = -1, flyDrop = -1; private Task dropFly;
        /** Drops in het water (ze drijven): erheen vliegen. False: na 5 s nog niet, laat maar. */
        private boolean flyTo(Minecraft c, Hands h, ItemEntity e) {
            if (dropId != e.getId()) { dropId = e.getId(); dropT = 0; dropFly = null; }
            if (++dropT > 100) { Fly.stop(c, h); dropFly = null; return false; }
            if (dropFly == null) { var q = e.blockPosition(); dropFly = Fly.to(c, q.getX(), q.getY(), q.getZ(), "Drops ophalen uit het water").precise(.4); }
            if (dropFly.tick(c, h).state() != State.BEZIG) dropFly = null;
            return true;
        }
        private Status pickup(Minecraft c, Hands h) {
            release(c, h);
            if (area == null || noPickup) return Status.done(summary()); // gangstap: netherrack laten liggen
            if (pickup < 0) pickup = 0;
            if (++pickup > (pickOnly != null ? 20 * 6 : 20 * 25)) { Walk.stop(c, h); return Status.done(summary()); }
            var items = c.level.getEntitiesOfClass(ItemEntity.class, area.inflate(3), e -> !skipItems.contains(e.getId()) && (pickOnly == null || pickOnly.test(e.getItem())));
            if (items.isEmpty()) { Walk.stop(c, h); return Status.done(summary()); }
            var p = c.player;
            var near = items.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).get();
            if (wet || flyDrop == near.getId()) { if (!flyTo(c, h, near)) skipItems.add(near.getId()); return Status.BUSY; }
            if (walk == null || walk.target.distSqr(near.blockPosition()) > 2) { walk = new Walk(near.blockPosition(), .6, null); walk.quick = true; }
            var s = walk.tick(c, h);
            // Erbij en toch niet opgeraapt, of geen pad: laten liggen (gezien: 23 s wachten bij 0 blokken te gaan).
            if (s.state() != State.BEZIG) {
                walk = null;
                // Geen pad erheen (achter een hek of in een kuil): eroverheen vliegen, en pas dan laten liggen.
                if (s.state() == State.MISLUKT && Fly.canFly(c) && !noFly) { flyDrop = near.getId(); return Status.BUSY; }
                if (s.state() == State.MISLUKT || ++pickWait > 15) { pickWait = 0; skipItems.add(near.getId()); }
            }
            return Status.BUSY;
        }
        String summary() {
            return broken + " blokken gebroken" + (plugged > 0 ? ", " + plugged + "x lava of water dichtgemaakt" : "") + (empty > 0 ? " (" + empty + " waren al lucht)" : "") + (skipped > 0 ? ", " + skipped + " overgeslagen" + (notes.isEmpty() ? "" : " (" + String.join("; ", notes) + ")") : "") + ".";
        }
        static void release(Minecraft c, Hands h) { h.hold(c, Hands.Key.AANVAL, false); h.hold(c, Hands.Key.SNEAK, false); }
    }

    /** Sta je onder dit blok terwijl er grind of zand op ligt? Breken laat het op je hoofd vallen. */
    static boolean underFalling(Minecraft c, BlockPos b) {
        var feet = c.player.blockPosition();
        return b.getX() == feet.getX() && b.getZ() == feet.getZ() && b.getY() >= feet.getY() + 1
            && Solutions.gravity(World.id(c.level.getBlockState(b.above())));
    }
    /** Een blok om lava of water mee dicht te maken: jouw vaste blok eerst (uit je opnames), anders gewone steen of aarde. */
    static final List<String> FILLERS = List.of("minecraft:cobblestone", "minecraft:cobbled_deepslate", "minecraft:netherrack", "minecraft:dirt",
        "minecraft:stone", "minecraft:deepslate", "minecraft:andesite", "minecraft:diorite", "minecraft:granite", "minecraft:tuff", "minecraft:blackstone",
        "minecraft:basalt", "minecraft:end_stone", "minecraft:sandstone");
    static int filler(Minecraft c) { return filler(c, null); }
    /** Met een voorkeur (bijvoorbeeld het blok dat jij gebruikt bij water weghalen) vooraan. */
    static int filler(Minecraft c, String prefer) {
        var inv = c.player.getInventory();
        var order = new ArrayList<String>();
        if (prefer != null) order.add(prefer);
        order.addAll(Style.current().solutions().fillerOrder());
        for (var f : FILLERS) if (!order.contains(f)) order.add(f);
        for (String id : order)
            for (int i = 0; i < 36; i++) {
                var s = inv.getItem(i);
                if (!s.isEmpty() && s.getItem() instanceof net.minecraft.world.item.BlockItem && BuiltInRegistries.ITEM.getKey(s.getItem()).toString().equals(id)) return i;
            }
        return -1;
    }
    /** Waar je moet mikken om een blok in deze plek (lava, water, lucht) te zetten: op de zijkant van een blok ernaast. */
    static boolean softAt(Minecraft c, BlockPos at) { var st = c.level.getBlockState(at); return !st.isAir() && st.canBeReplaced() && st.getFluidState().isEmpty(); }
    static Vec3 placeAim(Minecraft c, BlockPos at) { return placeAim(c, c.player.getEyePosition(), at); }
    /** Een plek vlakbij waar ik kan staan en deze plek wel goed kan aanklikken, of null. Liefst op dezelfde hoogte (gezien 25-12: een blok
     * lager pal ernaast vond hij geen mikpunt, vanaf de andere kant wel). */
    static BlockPos placeFrom(Minecraft c, BlockPos at) {
        var w = new World(c.level); var me = c.player.blockPosition(); BlockPos best = null; double bd = 1e9;
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = -1; dy <= 1; dy++) {
            if (dx == 0 && dz == 0) continue;
            var q = at.offset(dx, dy, dz); if (q.equals(me) || !Pathfinder.walkable(w, q.getX(), q.getY(), q.getZ()) || w.water(q.getX(), q.getY(), q.getZ())) continue;
            double d = q.distSqr(me) + (dy == 0 ? 0 : 20) + (Math.abs(dx) + Math.abs(dz) == 1 ? 5 : 0);
            if (d < bd && placeAim(c, new Vec3(q.getX() + .5, q.getY() + c.player.getEyeHeight(), q.getZ() + .5), at) != null) { bd = d; best = q; }
        }
        return best;
    }
    static Vec3 placeAim(Minecraft c, Vec3 eye, BlockPos at) {
        var p = c.player;
        var points = new ArrayList<>(World.candidates(eye, at));
        // Ook rechtstreeks op de vloer eronder: van een blok lager gezien is dat een smalle strook.
        for (double x : new double[] { .5, .2, .8, .05, .95 }) for (double z : new double[] { .5, .2, .8, .05, .95 }) points.add(new Vec3(at.getX() + x, at.getY() + .001, at.getZ() + z));
        for (Vec3 v : points) {
            Vec3 end = v.add(v.subtract(eye).normalize().scale(1.2));
            var hit = c.level.clip(new net.minecraft.world.level.ClipContext(eye, end, net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            // Ook gras, bloemen of sneeuw op de plek zelf: daar klik je gewoon op, het blok vervangt het.
            // Niet op een werkbank, kist of hopper klikken: dan gaat dat menu open in plaats van dat het blok neergezet wordt
            // (gezien: shulker neerzetten naast een werkbank opende steeds de werkbank).
            if (hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(at) && (c.level.getBlockEntity(hit.getBlockPos()) != null || World.usable(c.level.getBlockState(hit.getBlockPos())))) continue;
            if (hit.getType() == HitResult.Type.BLOCK && (hit.getBlockPos().relative(hit.getDirection()).equals(at) || hit.getBlockPos().equals(at) && softAt(c, at))
                && eye.distanceTo(hit.getLocation()) <= REACH) return hit.getLocation();
        }
        return null;
    }
    /** Een zichtbaar punt op de bovenkant van de vloer onder deze plek, of null. */
    private static Vec3 floorAim(Minecraft c, BlockPos at) {
        Vec3 eye = c.player.getEyePosition(); if (c.level.getBlockEntity(at.below()) != null || World.usable(c.level.getBlockState(at.below()))) return null;
        for (double x : new double[] { .5, .25, .75 }) for (double z : new double[] { .5, .25, .75 }) {
            var v = new Vec3(at.getX() + x, at.getY() + .001, at.getZ() + z); var end = v.add(v.subtract(eye).normalize().scale(1.2));
            var hit = c.level.clip(new net.minecraft.world.level.ClipContext(eye, end, net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, c.player));
            if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(at.below()) && hit.getDirection() == net.minecraft.core.Direction.UP && eye.distanceTo(hit.getLocation()) <= REACH) return hit.getLocation();
        }
        return null;
    }
    /** Het eerste zachte blok (gras, bloemen, leaf_litter) tussen mijn oog en de vloer van deze plek, of null. own: ook wat op de plek zelf staat. */
    private static BlockHitResult softBefore(Minecraft c, BlockPos at, boolean own) {
        Vec3 eye = c.player.getEyePosition();
        for (double[] o : new double[][] { { .5, .5 }, { .2, .5 }, { .8, .5 }, { .5, .2 }, { .5, .8 } }) {
            var hit = c.level.clip(new net.minecraft.world.level.ClipContext(eye, new Vec3(at.getX() + o[0], at.getY() + .02, at.getZ() + o[1]), net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, c.player));
            if (hit.getType() == HitResult.Type.BLOCK && World.soft(c, hit.getBlockPos()) && (own || !hit.getBlockPos().equals(at)) && eye.distanceTo(hit.getLocation()) <= REACH) return hit;
        }
        return null;
    }
    /** Zet een blok in een plek met lava of water, zoals jij een lek dichtmaakt. */
    static final class Plug implements Task {
        final BlockPos at; private final String prefer; private int t, moving; private ToHotbar fetch; private Task move;
        Plug(BlockPos at) { this(at, null); }
        Plug(BlockPos at, String prefer) { this.at = at; this.prefer = prefer; }
        public String titel() { return "Dichtmaken bij " + at.toShortString(); }
        public void reset() { t = 0; fetch = null; move = null; moving = 0; }
        public Status tick(Minecraft c, Hands h) {
            if (c.level.getBlockState(at).getFluidState().isEmpty()) return Status.done("");
            if (fetch != null) { var s = fetch.tick(c, h); if (s.state() == State.BEZIG) return s; fetch = null; if (s.state() == State.MISLUKT) return s; }
            int slot = filler(c, prefer);
            if (slot < 0) return Status.fail("geen blokken om " + at.toShortString() + " dicht te maken");
            if (slot >= 9) { fetch = new ToHotbar(slot); return Status.BUSY; }
            if (c.player.getInventory().getSelectedSlot() != slot) { h.hotbar(c, slot); return Status.BUSY; }
            Vec3 aim = placeAim(c, at);
            if (aim == null) {
                // Buiten bereik: eerst dichterbij gaan (lopend, anders vliegend boven de plek), dan pas plaatsen.
                if (++moving > 20 * 20) return Status.fail(at.toShortString() + " is niet te bereiken om dicht te maken");
                if (move == null) move = reach(c, at);
                var s = move.tick(c, h);
                if (s.state() != State.BEZIG) { move = null; if (s.state() == State.MISLUKT) return Status.fail("van vaste grond kom ik niet bij " + at.toShortString() + " om het dicht te maken"); }
                return Status.BUSY;
            }
            if (move != null) { Walk.stop(c, h); Fly.stop(c, h); move = null; }
            if (++t > 60) return Status.fail("kon " + at.toShortString() + " niet dichtmaken");
            look(c, aim, 1.5);
            if (c.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK && b.getBlockPos().relative(b.getDirection()).equals(at) && t % 4 == 0)
                h.tap(c, Hands.Key.GEBRUIK);
            return Status.BUSY;
        }
    }

    /** Lopend naar een plek waar je ogen binnen bereik van dit blok zijn (niet erin of erop staan). */
    static Walk reach(Minecraft c, BlockPos t) {
        return new Walk(t, 3, null) {
            @Override boolean arrived(Minecraft c2) { return placeAim(c2, t) != null || World.reachable(c2, t, REACH - .3); }
            @Override boolean goal(Pathfinder.Node n) {
                if (n.x() == t.getX() && n.z() == t.getZ()) return false;
                double ex = n.x() + .5, ey = n.y() + 1.62, ez = n.z() + .5;
                double dx = Math.max(t.getX() - ex, Math.max(0, ex - (t.getX() + 1))), dy = Math.max(t.getY() - ey, Math.max(0, ey - (t.getY() + 1))),
                    dz = Math.max(t.getZ() - ez, Math.max(0, ez - (t.getZ() + 1)));
                return Math.sqrt(dx * dx + dy * dy + dz * dz) <= REACH - .8;
            }
        };
    }
    /** Water (of lava) uit een gebied halen zoals je dat met de hand doet: laag voor laag van boven naar beneden elk
     * waterblok dichtzetten met een blok (jouw blok als je dat vaak gebruikt), en die laag daarna weer weghakken. Wat
     * eronder ligt komt zo vrij, zonder dat het water terugstroomt. */
    static final class Drain implements Task {
        private final int x0, y0, z0, x1, y1, z1; private final boolean lava; private final String prefer;
        private int y; private Task sub; private BlockPos subAt; private final List<BlockPos> layer = new ArrayList<>();
        private final Set<BlockPos> skip = new HashSet<>(); private final Map<BlockPos, Integer> tries = new HashMap<>();
        private Mine clean; private int filled, cleared;
        Drain(BlockPos a, BlockPos b, boolean lava, String prefer) {
            x0 = Math.min(a.getX(), b.getX()); x1 = Math.max(a.getX(), b.getX()); y0 = Math.min(a.getY(), b.getY()); y1 = Math.max(a.getY(), b.getY());
            z0 = Math.min(a.getZ(), b.getZ()); z1 = Math.max(a.getZ(), b.getZ()); this.lava = lava; this.prefer = prefer; y = y1;
        }
        public String titel() { return (lava ? "Lava" : "Water") + " weghalen, laag " + y + " (" + filled + " dichtgezet, " + cleared + " weer weggehakt)"; }
        public void reset() { if (sub != null) sub.reset(); if (clean != null) clean.reset(); }
        private boolean fluid(BlockState st) { var f = st.getFluidState(); return !f.isEmpty() && (lava ? World.lava(st) : !World.lava(st)); }
        public Status tick(Minecraft c, Hands h) {
            if (clean != null) {
                var s = clean.tick(c, h);
                if (s.state() == State.BEZIG || s.state() == State.OPSLAG_NODIG) return s;
                cleared += clean.broken(); clean = null; layer.clear(); y--;
                return Status.BUSY;
            }
            if (y < y0) return Status.done((lava ? "Lava" : "Water") + " weggehaald: " + filled + " blokken dichtgezet en " + cleared + " weer weggehakt.");
            if (sub != null) {
                var s = sub.tick(c, h);
                if (s.state() == State.BEZIG) return s;
                var done = sub; sub = null;
                if (done instanceof Plug) {
                    if (!fluid(c.level.getBlockState(subAt))) { layer.add(subAt); filled++; skip.clear(); tries.clear(); } // nieuwe rand: overgeslagen blokken kunnen nu wel
                    else if (tries.merge(subAt, 1, Integer::sum) >= 3) skip.add(subAt);
                    if (s.state() == State.MISLUKT && s.info().startsWith("geen blokken")) return Status.fail("Ik heb geen blokken meer om het " + (lava ? "lava" : "water") + " dicht te zetten.");
                } else if (tries.merge(subAt, 1, Integer::sum) >= 3) skip.add(subAt); // er heen gegaan maar nog steeds niet te raken
                return Status.BUSY;
            }
            // Het dichtstbijzijnde waterblok in deze laag.
            var p = c.player; Vec3 eye = p.getEyePosition();
            BlockPos best = null; double bd = Double.MAX_VALUE;
            var m = new BlockPos.MutableBlockPos();
            for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
                if (!fluid(c.level.getBlockState(m.set(x, y, z))) || skip.contains(m)) continue;
                double d = eye.distanceToSqr(x + .5, y + .5, z + .5);
                if (d < bd) { bd = d; best = m.immutable(); }
            }
            if (best == null) {
                // Laag droog: de blokken die ik neerzette weer weghakken, dan de volgende laag.
                if (layer.isEmpty()) { y--; return Status.BUSY; }
                clean = new Mine(new ArrayList<>(layer), st -> !st.isAir() && st.getFluidState().isEmpty(), "Opvulblokken weghakken",
                    new AABB(x0, y0, z0, x1 + 1, y1 + 1, z1 + 1));
                return Status.BUSY;
            }
            subAt = best;
            if (Math.sqrt(bd) <= REACH && placeAim(c, best) != null) { sub = new Plug(best, prefer); return Status.BUSY; }
            sub = new Go(best.above(2), "het " + (lava ? "lava" : "water") + " bij " + best.toShortString());
            return Status.BUSY;
        }
    }

    /** Een groot gebied opdelen: plakken van hooguit {@code slab} hoog van boven naar beneden, en binnen een plak stukken
     * van {@code size} bij {@code size}, heen en terug (slangenpatroon), zodat hij nooit diepe putten naast hoge wanden
     * achterlaat en elk stuk dicht bij het vorige ligt. Elk stuk is [x1 y1 z1 x2 y2 z2]. */
    static List<int[]> sections(int x0, int y0, int z0, int x1, int y1, int z1, int size, int slab) {
        var out = new ArrayList<int[]>();
        int row = 0;
        for (int top = y1; top >= y0; top -= slab) {
            int bottom = Math.max(y0, top - slab + 1);
            for (int z = z0; z <= z1; z += size, row++) {
                var line = new ArrayList<int[]>();
                for (int x = x0; x <= x1; x += size) line.add(new int[] { x, bottom, z, Math.min(x1, x + size - 1), top, Math.min(z1, z + size - 1) });
                if (row % 2 == 1) Collections.reverse(line);
                out.addAll(line);
            }
        }
        return out;
    }
    static boolean big(BlockPos a, BlockPos b) {
        long w = 1L + Math.abs(a.getX() - b.getX()), h = 1L + Math.abs(a.getY() - b.getY()), d = 1L + Math.abs(a.getZ() - b.getZ());
        return Math.max(w, Math.max(h, d)) > 64 || w * h * d > 32768;
    }
    /** Een groot gebied stuk voor stuk: per stuk eerst het terrein bekijken en naar de beste beginplek, dan uitgraven.
     * Opslag, repareren en gevaren gaan per stuk zoals altijd. */
    static final class BigMine implements Task {
        private final List<int[]> parts; private final Predicate<BlockState> wanted; private final String titel;
        private final java.util.function.Consumer<String> say;
        private int i; private Task cur; private int broken;
        BigMine(BlockPos a, BlockPos b, Predicate<BlockState> wanted, String titel, java.util.function.Consumer<String> say) {
            parts = sections(Math.min(a.getX(), b.getX()), Math.min(a.getY(), b.getY()), Math.min(a.getZ(), b.getZ()),
                Math.max(a.getX(), b.getX()), Math.max(a.getY(), b.getY()), Math.max(a.getZ(), b.getZ()), 32, 16);
            this.wanted = wanted; this.titel = titel; this.say = say;
        }
        int count() { return parts.size(); }
        public String titel() { return titel + " — stuk " + Math.min(i + 1, parts.size()) + " van " + parts.size() + (cur != null ? ": " + cur.titel() : ""); }
        public void reset() { if (cur != null) cur.reset(); }
        public Status tick(Minecraft c, Hands h) {
            if (i >= parts.size()) return Status.done(titel + " klaar: " + parts.size() + " stukken" + (broken > 0 ? ", " + broken + " blokken gebroken" : "") + ".");
            if (cur == null) {
                int[] p = parts.get(i);
                var a = new BlockPos(p[0], p[1], p[2]); var b = new BlockPos(p[3], p[4], p[5]);
                var mine = area(a, b, wanted, "Stuk " + (i + 1));
                var r = Terrain.survey(c, a, b);
                if (i == 0) say.accept(r.text());
                cur = c.player.blockPosition().distSqr(r.stand()) > 9 ? new Seq(List.of(new Go(r.stand(), "stuk " + (i + 1)), mine)) : mine;
                minesOf = mine;
            }
            var s = cur.tick(c, h);
            if (s.state() == State.KLAAR) { broken += minesOf.broken(); cur = null; i++; return Status.BUSY; }
            return s;
        }
        private Mine minesOf;
    }

    /** Graaft een gebied laag voor laag van boven naar beneden, binnen een laag rij voor rij heen en terug. */
    static Mine area(BlockPos a, BlockPos b, Predicate<BlockState> wanted, String titel) {
        int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX());
        int y0 = Math.min(a.getY(), b.getY()), y1 = Math.max(a.getY(), b.getY());
        int z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ());
        var list = new ArrayList<BlockPos>();
        for (int y = y1; y >= y0; y--) {
            int row = 0;
            for (int z = z0; z <= z1; z++, row++) {
                if (row % 2 == 0) for (int x = x0; x <= x1; x++) list.add(new BlockPos(x, y, z));
                else for (int x = x1; x >= x0; x--) list.add(new BlockPos(x, y, z));
            }
        }
        var m = new Mine(list, wanted, titel, new AABB(x0, y0, z0, x1 + 1, y1 + 1, z1 + 1));
        // Lagen: jouw laagdikte uit wat hij je zag doen, anders 3 (wat je staand raakt zonder te bukken of te springen).
        // Timon (22-12): lagen hooguit 2 hoog, rijen van 1 blok breed, en per rij nakijken of er iets bleef staan.
        m.layerH = Math.min(MAX_LAYER, layer > 0 ? layer : MAX_LAYER);
        m.layerW = stripWidth(x0, x1, z0, z1);
        return m;
    }
    static final int MAX_LAYER = 2;
    static int stripWidth(int x0, int x1, int z0, int z1) { return 1; }
    /** Laagdikte die hij van jou leerde bij minen (0 = nog niet bekend). */
    static volatile int layer;

    // ------------------------------------------------------------------ bomen hakken
    static final class Chop implements Task {
        final int goal, radius; private int start = -1; private Mine tree; private int searches;
        /** Alleen deze soort (bv. "minecraft:birch_log"), of null voor elke boom. */
        final String logId;
        /** Afgekeurde stammen, voor alle hak-taken samen (gezien: elke nieuwe hak-taak koos dezelfde boom weer, 18 keer). */
        static final Set<BlockPos> rejected = Collections.synchronizedSet(new HashSet<>());
        Chop(int goal, int radius) { this(goal, radius, null); }
        Chop(int goal, int radius, String logId) { this.goal = goal; this.radius = radius; this.logId = logId; }
        /** Alleen bomen waarvan de stam in dit gebied staat (bijvoorbeeld je MiniHUD-box), of null. */
        ClientMods.Area area;
        Chop in(ClientMods.Area a) { area = a; return this; }
        int logs(Minecraft c) { return logId == null ? count(c, s -> s.is(ItemTags.LOGS)) : count(c, item(logId)); }
        String kind() { return logId == null ? "" : " " + logId.replace("minecraft:", "").replace("_log", "").replace("_stem", ""); }
        public String titel() { return "Bomen hakken" + kind() + " (" + Math.max(0, logs(Minecraft.getInstance()) - Math.max(start, 0)) + "/" + goal + " stammen)"; }
        public String doing() { return tree == null ? "boom zoeken" : tree.doing(); }
        public void reset() { if (tree != null) tree.reset(); }
        private boolean flown;
        /** Lopend lukte het niet: dezelfde boom vliegend, één keer (null als dat al gebeurd is of niet kan). */
        private Task flyThere(Minecraft c, Hands h, String why) {
            if (flown || !Fly.canFly(c) || treeBlocks.isEmpty()) return null;
            flown = true; if (h != null) Walk.stop(c, h);
            Log.d("HAKKEN", "ik kom niet lopend bij de boom (" + why + "): vliegen");
            return travel(c, standNear(c, treeBlocks.getFirst()), "de boom");
        }
        /** Vast: eerst vliegend naar dezelfde boom, daarna een andere boom (hooguit 6). */
        @Override public boolean unstick(String why) {
            if (pickMove != null) { pickMove = null; pickups = 20 * 15; return true; }
            if (tree == null || treeBlocks.isEmpty()) return false;
            var f = approach != null ? flyThere(Minecraft.getInstance(), null, "vast") : null;
            if (f != null) { approach = f; return true; }
            if (++stucks > 6) return false;
            Log.d("HAKKEN", "vast bij de boom bij " + treeBlocks.getFirst().toShortString() + ", ik zoek een andere");
            rejectTree(); tree = null; approach = null; return true;
        }
        private int stucks; private Task pickMove;
        @Override public int gained(Minecraft c) { return start < 0 ? -1 : logs(c); }
        public Status tick(Minecraft c, Hands h) {
            if (start < 0) start = logs(c);
            int have = logs(c) - start;
            if (have >= goal) { Mine.release(c, h); Walk.stop(c, h); return Status.done(have + " stammen gehakt."); }
            if (tree == null || tree.empty()) {
                var found = findTree(c);
                if (found.isEmpty()) {
                    // Eerst de losse stammen oprapen die nog liggen (gezien: "2 van 4 gehakt" terwijl er nog 2 op de grond lagen).
                    var drops = c.level.getEntitiesOfClass(ItemEntity.class, c.player.getBoundingBox().inflate(12), e -> logId == null ? e.getItem().is(ItemTags.LOGS) : Workbench.id(e.getItem()).equals(logId));
                    if (!drops.isEmpty() && pickups < 20 * 15) {
                        pickups++;
                        var d = drops.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(c.player))).get();
                        if (pickMove == null) pickMove = new PickUp(d.blockPosition());
                        if (pickMove.tick(c, h).state() != State.BEZIG) pickMove = null;
                        return Status.BUSY;
                    }
                    long nowMs = System.currentTimeMillis(); // één zoekbeurt per seconde, niet per tik
                    if (nowMs - lastSearch < 1000) return Status.BUSY;
                    lastSearch = nowMs;
                    if (++searches > 3) return Status.fail("Geen" + kind() + " boom binnen " + radius + " blokken. " + have + " van " + goal + " gehakt.");
                    return Status.BUSY;
                }
                searches = 0;
                // In een toegestaan gebied alleen de stammen die er zelf in liggen (gezien: een acacia steekt boven je box uit).
                if (area != null) {
                    found = new ArrayList<>(found);
                    found.removeIf(q -> q.getX() < area.x1() || q.getX() > area.x2() || q.getY() < area.y1() || q.getY() > area.y2() || q.getZ() < area.z1() || q.getZ() > area.z2());
                    if (found.isEmpty()) return Status.BUSY;
                }
                // Onderaan beginnen, vanaf de grond naast de stam (niet op de bladeren landen: daar vond hij "geen pad").
                var foot = found.getFirst();
                flown = Fly.canFly(c) && Math.sqrt(foot.distSqr(c.player.blockPosition())) > 8;
                // Verder weg: vliegen (gezien 24-12: hij liep in de nether tegen een wand en gaf de warped stem op).
                approach = flown ? travel(c, standNear(c, foot), "de boom") : new Walk(foot, 2.0, "de boom"); treeLogs = logs(c); treeT = 0; treeStart = logs(c); treeBlocks = found;
                int x0 = Integer.MAX_VALUE, y0 = x0, z0 = x0, x1 = Integer.MIN_VALUE, y1 = x1, z1 = x1;
                for (var q : found) { x0 = Math.min(x0, q.getX()); y0 = Math.min(y0, q.getY()); z0 = Math.min(z0, q.getZ()); x1 = Math.max(x1, q.getX()); y1 = Math.max(y1, q.getY()); z1 = Math.max(z1, q.getZ()); }
                Log.d("HAKKEN", "boom" + kind() + " bij " + found.getFirst().toShortString() + ": " + found.size() + " stammen");
                final String want = logId;
                // Alleen de leaves die voor een stam zitten gaan eerst weg (timon 23-12: "eerst de leaves hakken" mag). Alle leaves
                // eromheen kostte per berk ongeveer 10 s (24-12: 92 stammen in 463 s). Leaves die iemand zelf neerzette blijven staan.
                java.util.function.Predicate<BlockState> isLog = want == null ? World::log : st -> World.id(st).equals(want);
                tree = new Mine(found, isLog, "Boom" + kind(), new AABB(x0 - 2, y0 - 1, z0 - 2, x1 + 3, y1 + 2, z1 + 3));
                tree.through = q -> naturalLeaves(c.level.getBlockState(q));
                tree.pickOnly = s -> want == null ? s.is(ItemTags.LOGS) : Workbench.id(s).equals(want); // geen saplings en sticks achterna
            }
            if (approach != null) {
                var a = approach.tick(c, h); if (a.state() == State.BEZIG) return a;
                approach = a.state() == State.MISLUKT ? flyThere(c, h, a.info()) : null;
                if (approach != null) return Status.BUSY;
            }
            // 15 s geen stam erbij: deze boom laten en een andere zoeken.
            if (logs(c) > treeLogs) { treeLogs = logs(c); treeT = 0; }
            else if (++treeT > 20 * 30) { Log.d("HAKKEN", "boom bij " + treeBlocks.getFirst().toShortString() + " lukt niet, ik zoek een andere"); rejectTree(); Mine.release(c, h); Walk.stop(c, h); tree = null; return Status.BUSY; }
            var s = tree.tick(c, h);
            if (s.state() == State.OPSLAG_NODIG) return s;
            if (s.state() != State.BEZIG) {
                // Klaar of mislukt zonder dat er een stam bij kwam: deze boom niet meteen weer kiezen
                // (gezien op Stonehaven: elke 3 s dezelfde 2 stammen, zwevend ernaast).
                if (logs(c) <= treeStart && treeMisses.merge(treeBlocks.getFirst().immutable(), 1, Integer::sum) >= 2) { Log.d("HAKKEN", "boom bij " + treeBlocks.getFirst().toShortString() + " levert niets op, ik zoek een andere"); rejectTree(); }
                tree = null;
            }
            return Status.BUSY;
        }
        /** De hele boom afkeuren, ook de stammen erboven (anders koos hij de bovenste 2 stammen steeds als "nieuwe" boom). */
        private void rejectTree() {
            for (var q : treeBlocks) for (int dy = -6; dy <= 30; dy++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) rejected.add(q.offset(dx, dy, dz));
        }
        static boolean naturalLeaves(BlockState st) {
            return st.is(net.minecraft.tags.BlockTags.LEAVES) && !(st.hasProperty(net.minecraft.world.level.block.LeavesBlock.PERSISTENT) && st.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT));
        }
        private int treeStart; private static final Map<BlockPos, Integer> treeMisses = new java.util.concurrent.ConcurrentHashMap<>();
        private int pickups; private long lastSearch;
        private Task approach; private int treeLogs, treeT; private List<BlockPos> treeBlocks = List.of();
        private boolean match(BlockState s) { return logId == null ? World.log(s) : World.id(s).equals(logId); }
        /** Zo ver blijf ik met hakken van kisten, labels en de basis. */
        static final int BASE = 64; private boolean told;
        private List<BlockPos> findTree(Minecraft c) {
            int guarded = 0;
            var feet = c.player.blockPosition();
            var mp = new BlockPos.MutableBlockPos();
            var bottoms = new ArrayList<BlockPos>();
            for (int y = -12; y <= 24; y++) for (int z = -radius; z <= radius; z++) for (int x = -radius; x <= radius; x++) {
                if (area != null) { if (x + radius > area.x2() - area.x1() || z + radius > area.z2() - area.z1() || y + 12 > area.y2() - area.y1()) continue; mp.set(area.x1() + x + radius, area.y1() + y + 12, area.z1() + z + radius); }
                else mp.set(feet.getX() + x, feet.getY() + y, feet.getZ() + z);
                if (!World.has(c.level, mp)) continue;
                var s = c.level.getBlockState(mp);
                if (!match(s) || rejected.contains(mp)) continue;
                // De onderste stam van een boom staat op aarde of gras.
                if (match(c.level.getBlockState(mp.below()))) continue;
                // Nooit bij je basis (gezien 25-12: twee oaks naast base1 en je smelter gehakt). Alleen in je eigen MiniHUD-box wel.
                if (area == null && Resources.nearBases(mp, BASE)) { guarded++; continue; }
                bottoms.add(mp.immutable());
            }
            bottoms.sort(Comparator.comparingDouble(b -> b.distSqr(feet) + Math.pow(b.getY() - feet.getY(), 2)));
            if (guarded > 0 && !told) { told = true; Log.d("HAKKEN", guarded + " bomen binnen " + BASE + " blokken van je basis laat ik staan"); }
            for (var best : bottoms.subList(0, Math.min(40, bottoms.size()))) {
                // Alle stammen van deze boom, van onder naar boven.
                var out = new ArrayList<BlockPos>(); var seen = new HashSet<BlockPos>(); var q = new ArrayDeque<BlockPos>();
                q.add(best); seen.add(best);
                boolean leaves = false;
                while (!q.isEmpty() && out.size() < 48) {
                    var p = q.poll();
                    out.add(p);
                    for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                        var n = p.offset(dx, dy, dz);
                        var ns = c.level.getBlockState(n);
                        // Een echte boom heeft bladeren die vanzelf groeiden (niet door jou neergezet): zo hakt hij geen stammen uit je huis.
                        if (ns.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock && !ns.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)) leaves = true;
                        // Netherbomen (warped/crimson) hebben wratblokken in plaats van bladeren (gezien: "Geen warped boom" midden in een warped forest).
                        if (ns.is(net.minecraft.world.level.block.Blocks.WARPED_WART_BLOCK) || ns.is(net.minecraft.world.level.block.Blocks.NETHER_WART_BLOCK) || ns.is(net.minecraft.world.level.block.Blocks.SHROOMLIGHT)) leaves = true;
                        if (n.getY() < best.getY() || n.getY() - best.getY() > 30) continue;
                        if (seen.add(n) && match(ns)) q.add(n);
                    }
                }
                if (!leaves) { rejected.addAll(out); continue; }
                if (area == null && out.stream().anyMatch(b -> Resources.Dig.built(c.level, b))) continue; // naast iets gebouwds: geplant of van jou
                out.sort(Comparator.comparingInt(BlockPos::getY));
                return out;
            }
            return List.of();
        }
    }

    // ------------------------------------------------------------------ kisten
    /** Loopt naar een kist, opent hem met de gebruiktoets en verplaatst items met shift-klikken. */
    static final class Chest implements Task {
        private int menus;
        final BlockPos box; final boolean take; final Predicate<ItemStack> what; final int amount; final String titel;
        private Open open; private int opened = -1, moved, clicks, lastSlot = -1, lastCount, dead, base = -1; private boolean direct, strict, rescanned, redone; private int settle;
        Chest(BlockPos box, boolean take, Predicate<ItemStack> what, int amount, String titel) {
            this.box = box; this.take = take; this.amount = amount; this.titel = titel;
            var g = putGuard;
            // Uit een kist nooit timons netherite tools, welke taak het ook vraagt.
            // En niets met enchants, tenzij de taak daar zelf om vraagt (24-12: timons diamond shovel ging zo de grindstone in).
            if (take) this.what = what.and(st -> (!netheriteTool(st) || eigen && Owned.terug(st)) && Owned.fromChest(Owned.enchanted(st), enchantedToo)); else this.what = g == null ? what : what.and(st -> g.test(box, st));
        }
        /** Harde controle vlak voor het neerleggen (bijv. alleen smeltbare items in de invoer van een smelter). */
        static volatile java.util.function.BiPredicate<BlockPos, ItemStack> putGuard;
        /** De kist waar bij het laatste wegleggen geen leeg vak meer was. */
        static volatile BlockPos lastFull;
        /** De kist waar ik het laatst echt iets in legde. */
        static volatile BlockPos lastPut;
        /** Kisten die ik vol zag (met het moment); na 30 min mag het weer. */
        static final Map<BlockPos, Long> FULL = new java.util.concurrent.ConcurrentHashMap<>();
        static boolean seenFull(BlockPos p) { Long t = FULL.get(p); return t != null && System.currentTimeMillis() - t < 30 * 60_000; }
        /** Niets verplaatst telt als mislukt (bij een opdracht met een vast aantal; anders meldt hij "Klaar" zonder iets te doen). */
        Chest strict() { strict = true; return this; }
        /** Ook items met enchants pakken: alleen als jij erom vroeg of het om vaste, bekende stukken gaat. */
        Chest enchantedToo() { enchantedToo = true; return this; }
        private boolean enchantedToo, eigen;
        /** Mijn eigen weggelegde gear terugpakken: alleen wat precies gelijk is aan wat ik in mijn geheugen als eigen heb en nu mis. */
        Chest eigen() { eigen = true; return enchantedToo(); }
        public String titel() { return titel; }
        /** Past er nog iets van dit soort in mijn tas: een leeg vak, of een niet-volle stapel ervan. */
        private static boolean fits(Minecraft c, Predicate<ItemStack> what) {
            if (free(c) > 0) return true;
            for (int i = 0; i < 36; i++) { var s = c.player.getInventory().getItem(i); if (what.test(s) && s.getCount() < s.getMaxStackSize()) return true; }
            return false;
        }
        public void reset() { open = null; opened = -1; base = -1; moved = 0; }
        /** Is er in de kist een leeg vak hiervoor, of een stapel waar het bij kan? */
        private static boolean room(Minecraft c, net.minecraft.world.inventory.AbstractContainerMenu menu, ItemStack st) {
            for (Slot q : menu.slots) {
                if (q.container == c.player.getInventory() || !q.mayPlace(st)) continue;
                var in = q.getItem();
                if (in.isEmpty() || ItemStack.isSameItemSameComponents(in, st) && in.getCount() < Math.min(in.getMaxStackSize(), q.getMaxStackSize(in))) return true;
            }
            return false;
        }
        public Status tick(Minecraft c, Hands h) {
            var screen = c.gui.screen();
            // De kist staat er niet (meer): niet heen (gezien 25-12: voor oak_log eerst naar een lege plek).
            if (take && screen == null && opened < 0 && World.has(c.level, box) && !(c.level.getBlockEntity(box) instanceof net.minecraft.world.Container)) {
                if (Memory.current != null) Memory.current.chestGone(c.level.dimension().identifier().toString(), box.getX(), box.getY(), box.getZ());
                Log.d("OPENEN", "er staat geen kist meer op " + box.toShortString()); return Status.fail("Er staat geen kist meer op " + box.toShortString() + ".");
            }
            // Lava of vuur bij de kist, nu het stuk wereld geladen is: niet heen (gezien op Stonehaven: hij vloog voor iron
            // ingots de put van je iron farm in, met lava naast de kist). Deze kist slaat hij daarna over.
            if (take && screen == null && opened < 0 && c.player.blockPosition().distSqr(box) < 64 * 64 && LavaOk.hot(c.level, box)) {
                Open.UNREACHABLE.add(box.immutable());
                if (Memory.current != null) Memory.current.hotAt(c.level.dimension().identifier().toString(), box.getX(), box.getY(), box.getZ());
                Log.d("VEILIG", "lava of vuur bij de kist " + box.toShortString() + ", ik pak hier niets");
                return Status.fail("Bij de kist op " + box.toShortString() + " is lava of vuur; ik pak het ergens anders.");
            }
            // Pakken met een volle tas: niet eerst heen, openen en klikken (28-12: 8x 28 klikken op shulker shells, "echt 0"), maar meteen ruimte maken.
            if (take && opened < 0 && screen == null && !fits(c, what)) { open = null; return new Status(State.OPSLAG_NODIG, "Inventaris vol."); }
            // Een menu dat nog open stond van iets anders (gezien 25-12: "t8 leeghalen" haalde de nog open kist test1 leeg, 9 blokken
            // verderop): eerst dicht, dan pas zelf openen.
            if (screen instanceof AbstractContainerScreen<?> s0 && !(s0.getMenu() instanceof InventoryMenu) && opened < 0 && open == null) {
                Hands.closeScreen(c); return Status.BUSY;
            }
            if (screen instanceof AbstractContainerScreen<?> s && !(s.getMenu() instanceof InventoryMenu)) {
                if (opened < 0) opened = 0;
                if (++opened < 6 || opened % 3 != 0) return Status.BUSY; // menu laten vullen en menselijk tempo
                var menu = s.getMenu();
                // Op een server komt de inhoud los na het openen: tot die er is (stateId > 0) lijkt de kist leeg. Max 5 s wachten.
                if (menu.getStateId() == 0 && opened < 100) return Status.BUSY;
                if (base < 0) base = count(c, what); // echt verplaatst = verschil in je inventaris, niet het aantal klikken
                for (Slot slot : menu.slots) {
                    boolean mine = slot.container == c.player.getInventory();
                    if (mine == take || slot.getItem().isEmpty() || !what.test(slot.getItem())) continue;
                    if (!take && menu instanceof net.minecraft.world.inventory.ShulkerBoxMenu && shulker(slot.getItem())) continue; // shulker in shulker kan niet
                    if (!take && tool(slot.getItem()) && amount == Integer.MAX_VALUE) continue; // "alles" laat gereedschap zitten
                    if (!take && food(slot.getItem()) && amount == Integer.MAX_VALUE) continue;
                    if (moved >= amount) break;
                    // Past dit nergens meer in de kist: niet klikken (28-12: 3 volle kisten met elk 101 klikken, samen 45 s).
                    if (!take && !room(c, menu, slot.getItem())) continue;
                    // Lag hetzelfde vak er na de vorige klik nog precies zo? Dan kwam de muisklik niet aan: zelfde actie direct.
                    if (slot.index == lastSlot && slot.getItem().getCount() == lastCount) {
                        if (++dead == 2 && !direct) { Brain.note("Shift-klik in de kist deed niets: " + Hands.clickInfo(c, slot) + ". Ik verplaats nu direct."); direct = true; }
                        if (dead > 6) { dead = 0; lastSlot = -1; continue; }
                    } else dead = 0;
                    lastSlot = slot.index; lastCount = slot.getItem().getCount();
                    if (dead == 0 && Owned.enchanted(slot.getItem())) Log.d("KIST", (take ? "pakken" : "wegleggen") + " bij " + box.toShortString() + ": " + Owned.text(slot.getItem()));
                    // Pakken met een vast aantal: niet een hele stapel als je er maar een paar nodig hebt (zoals jij: stapel
                    // oppakken, met rechtsklik het aantal in een leeg vak leggen, de rest terug).
                    int rest = amount - moved;
                    // Ook bij wegleggen: niet 8 zwart glas als er 3 gevraagd zijn.
                    if (!direct && amount < Integer.MAX_VALUE - 1 && rest < slot.getItem().getCount() && menu.getCarried().isEmpty()) {
                        Slot empty = null;
                        for (Slot q : menu.slots) if ((q.container == c.player.getInventory()) == take && q.getItem().isEmpty() && (take || q.mayPlace(slot.getItem()))) { empty = q; break; }
                        int back = slot.getItem().getCount() - rest;
                        if (empty != null && back < rest) {
                            // Meer dan de helft nodig (46 van 64): hele stapel pakken, het overschot terug, de rest in een leeg vak.
                            Hands.click(c, slot, false);
                            for (int i = 0; i < back; i++) Hands.click(c, slot, 1, false);
                            Hands.click(c, empty, false);
                            moved += rest; clicks += 2; lastSlot = -1;
                            return Status.BUSY;
                        }
                        if (empty != null) {
                            Hands.click(c, slot, false);
                            for (int i = 0; i < rest; i++) Hands.click(c, empty, 1, false);
                            Hands.click(c, slot, false);
                            moved += rest; clicks += 2; lastSlot = -1;
                            return Status.BUSY;
                        }
                    }
                    if (dead == 0 || !direct) moved += slot.getItem().getCount();
                    if (direct) Hands.quickMove(c, slot); else Hands.click(c, slot, true);
                    if (++clicks > 96) break;
                    return Status.BUSY;
                }
                // Even wachten tot de server het bevestigt: hij draait een klik soms terug (gezien 24-12: "echt 1", maar de pickaxe zat
                // 8 s later nog in mijn inventaris). Komt er iets terug, dan ziet hij dat hierna en telt hij het goed.
                if (clicks > 0 && settle < 4) { settle++; return Status.BUSY; }
                int real = Math.abs(count(c, what) - base);
                if (real < moved && real < amount && !direct && !redone && clicks < 90) { redone = direct = true; moved = real; settle = 0; lastSlot = -1; return Status.BUSY; }
                if (!take) lastFull = menu.slots.stream().noneMatch(q -> q.container != c.player.getInventory() && q.getItem().isEmpty()) ? box : null;
                // Vol gezien: een poos niet meer proberen (26-12: elke ronde weer "64 klikken maar niets verplaatst" bij dezelfde volle kist).
                if (!take && lastFull != null) FULL.put(box.immutable(), System.currentTimeMillis()); else if (!take) FULL.remove(box);
                // Niets gevonden om te pakken: de inhoud kan nog onderweg zijn van de server (gezien: "geklikt 0", en daarna
                // lag het er gewoon). Eén keer een seconde wachten en opnieuw kijken.
                if (take && real == 0 && moved == 0 && clicks == 0 && !rescanned) { rescanned = true; opened = Math.max(6, opened - 20); return Status.BUSY; }
                // Geteld als verplaatst maar er kwam niets aan: nog één keer, nu direct (zoals een shift-klik zelf doet).
                if (real == 0 && moved > 0 && !direct && clicks < 90) { direct = true; moved = 0; Brain.note("Kist " + box.toShortString() + ": klik deed niets, ik probeer het direct (" + titel + ")."); return Status.BUSY; }
                Hands.closeScreen(c);
                if (!take && real > 0) lastPut = box.immutable();
                Log.d("KIST", (take ? "pakken" : "wegleggen") + " bij " + box.toShortString() + ": gevraagd " + (amount >= Integer.MAX_VALUE - 1 ? "alles" : amount) + ", geklikt " + moved + ", echt " + real + " [" + titel + "] (in inventaris " + base + " → " + count(c, what) + ", " + clicks + " klikken" + (direct ? ", direct" : "") + ") — " + titel);
                if (real == 0 && moved > 0) Brain.note("Kist " + box.toShortString() + ": " + clicks + " klikken maar niets verplaatst (" + titel + ").");
                // Niets om te pakken terwijl ik dacht dat het er lag: vergeten (gezien: vier keer "4x spruce planks ophalen" uit
                // een kist waar ze niet meer lagen, en dan stoppen).
                if (take && real == 0 && moved == 0 && Memory.current != null) {
                    Memory.current.forget(c.level.dimension().identifier().toString(), box.getX(), box.getY(), box.getZ(), k -> {
                        // Ook "shulker:leeg" en "shulker#3" (gezien 24-12: 7x "Lege shulkerbox ophalen" uit een lege kist, het geheugen bleef staan).
                        if (k.startsWith("shulker:") || k.startsWith("shulker#")) return what.test(new ItemStack(net.minecraft.world.item.Items.SHULKER_BOX));
                        try { return what.test(new ItemStack(BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse(k)))); } catch (RuntimeException e) { return false; } });
                }
                // Niets gepakt met een volle tas: dat ligt aan mijn tas, niet aan de kist (26-12: 4 goede kisten 3 dagen overgeslagen).
                if (real == 0 && take && free(c) == 0) { Hands.closeScreen(c); reset(); clicks = 0; settle = 0; direct = redone = false; return new Status(State.OPSLAG_NODIG, "Inventaris vol."); }
                if (real == 0 && strict) return Status.fail(take ? "Er lag niets om te pakken in de kist (" + titel + ")." : "Ik had niets om weg te leggen (" + titel + ").");
                return Status.done(real == 0 ? (take ? "Niets gepakt." : "Niets weggelegd.") : (take ? "Gepakt: " : "Weggelegd: ") + real + " items.");
            }
            // Bijvoorbeeld nog het bed of een kist (1-1: na het slapen; daardoor stopte de hele lijst): eerst dichtdoen.
            if (screen != null && menus++ < 3) { Hands.closeScreen(c); return Status.BUSY; }
            if (screen != null) return Status.fail("Er staat een ander menu open.");
            if (opened >= 0) return Status.fail("Kist ging dicht voordat ik klaar was.");
            if (open == null) open = new Open(box);
            return open.tick(c, h);
        }
    }

    /** Een plek om te staan bij dit blok: het blok zelf als het vrij is, anders de dichtstbijzijnde vrije plek (2 hoog)
     * ernaast of erboven. "Ga naar" een kist of muur liep anders eindeloos tegen het blok aan. */
    static BlockPos standNear(Minecraft c, BlockPos t) {
        var lvl = c.level;
        java.util.function.Predicate<BlockPos> free = q -> lvl.getBlockState(q).getCollisionShape(lvl, q).isEmpty() && lvl.getBlockState(q).getFluidState().isEmpty();
        if (!World.has(lvl, t) || free.test(t) && free.test(t.above())) return t;
        BlockPos best = null; double bd = Double.MAX_VALUE;
        for (int dy = -1; dy <= 3; dy++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            var q = t.offset(dx, dy, dz);
            if (!free.test(q) || !free.test(q.above())) continue;
            double d = q.distSqr(t) * 4 + q.distSqr(c.player.blockPosition()) * .01;
            if (d < bd) { bd = d; best = q; }
        }
        return best != null ? best : t.above();
    }
    /** Lopen (via een bestaande weg: het padzoeken gaat om muren heen) naar een plek vanwaar je het blok echt ziet en kunt raken. */
    static Walk toSee(BlockPos box) {
        return new Walk(box, 5, null) {
            @Override boolean arrived(Minecraft c2) { return World.aim(c2, box, REACH) != null; }
            @Override boolean goal(Pathfinder.Node n) {
                var eye = new Vec3(n.x() + .5, n.y() + 1.62, n.z() + .5);
                if (eye.distanceTo(Vec3.atCenterOf(box)) > REACH + .5) return false;
                return World.aimFrom(Minecraft.getInstance(), eye, box, REACH - .2) != null;
            }
        };
    }
    /** Dichterbij gaan (binnen 3 blokken) tot een plek waar de kist recht te zien is: als mikken van verder weg niet lukt
     * (iets ervoor, zoals hoppers naast de uitvoerkist van een smelter). */
    static Walk closer(BlockPos box) {
        return new Walk(box, 3, null) {
            @Override boolean arrived(Minecraft c2) { return c2.player.getEyePosition().distanceTo(Vec3.atCenterOf(box)) <= 3.2 && World.aim(c2, box, 3.5) != null; }
            @Override boolean goal(Pathfinder.Node n) {
                var eye = new Vec3(n.x() + .5, n.y() + 1.62, n.z() + .5);
                if (eye.distanceTo(Vec3.atCenterOf(box)) > 3.2) return false;
                return World.aimFrom(Minecraft.getInstance(), eye, box, 3.5) != null;
            }
        };
    }
    /** Hetzelfde blok, of de andere helft van dezelfde dubbele kist. */
    /** Gevaarlijk om mee rechts te klikken: iets plaatsbaars of een bucket/fles/vuursteen. */
    static boolean risky(ItemStack st) {
        if (st.isEmpty()) return false;
        var it = st.getItem();
        return it instanceof net.minecraft.world.item.BlockItem || it instanceof net.minecraft.world.item.BucketItem || it instanceof net.minecraft.world.item.SolidBucketItem
            || it instanceof net.minecraft.world.item.FlintAndSteelItem || it instanceof net.minecraft.world.item.SpawnEggItem || it instanceof net.minecraft.world.item.FireChargeItem;
    }
    /** -1 als wat ik vasthoud veilig is, anders een hotbarvak dat leeg is of een gereedschap/wapen bevat (of -1 als dat er niet is). */
    static int safeSlot(Minecraft c) {
        var inv = c.player.getInventory();
        if (!risky(inv.getItem(inv.getSelectedSlot()))) return -1;
        for (int i = 0; i < 9; i++) if (inv.getItem(i).isEmpty()) return i;
        for (int i = 0; i < 9; i++) if (!risky(inv.getItem(i))) return i;
        return -1;
    }
    /** Vóór een rechtsklik op een blok: heb ik iets gevaarlijks vast, dan eerst een veilig vak kiezen. Waar = nog aan het wisselen. */
    static boolean safeHand(Minecraft c, Hands h) {
        int safe = safeSlot(c);
        if (safe < 0) return false;
        h.hotbar(c, safe); return true;
    }
    static boolean sameBox(Minecraft c, BlockPos hit, BlockPos box) {
        if (hit.equals(box)) return true;
        var st = c.level.getBlockState(box);
        if (st.getBlock() instanceof net.minecraft.world.level.block.ChestBlock && st.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE)
            return hit.equals(box.relative(net.minecraft.world.level.block.ChestBlock.getConnectedDirection(st)));
        return false;
    }
    /** Een kist (of ander blok met een menu) openen zoals jij: erheen (ver weg: vliegend of jouw route), dan lopend naar
     * een plek waar je hem ziet, ernaar kijken en rechtsklikken. Ziet hij hem niet of zit er iets tussen: andere plek. */
    static final class Open {
        /** Kisten waar hij deze klus niet bij kon komen: niet steeds opnieuw proberen (Gather slaat ze over). */
        static final Set<BlockPos> UNREACHABLE = Collections.synchronizedSet(new HashSet<>());
        /** Hoe vaak een kist deze sessie niet open ging: na 2 keer ook bij een volgende opdracht overslaan. */
        static final Map<BlockPos, Integer> FAILS = new java.util.concurrent.ConcurrentHashMap<>();
        static void forget() { UNREACHABLE.removeIf(p -> FAILS.getOrDefault(p, 0) < 2); }
        final BlockPos box; private Task move, forced; private int wait, miss, moves, total;
        Open(BlockPos box) { this.box = box; }
        void reset() { move = null; forced = null; wait = 0; miss = 0; }
        Status tick(Minecraft c, Hands h) {
            var st = tick0(c, h);
            // Niet kunnen mikken is vaak een kwestie van opnieuw proberen: pas na 3 keer telt de kist als onbereikbaar (gezien: blue_ice
            // overgeslagen omdat de kist met packed_ice één keer niet in het vizier kwam).
            if (st.state() == State.MISLUKT) { int n = FAILS.merge(box.immutable(), 1, Integer::sum); if (n >= 3 || !st.info().matches("(?s).*(vizier|Vliegen ging niet aan).*")) UNREACHABLE.add(box.immutable()); Walk.stop(c, h); Fly.stop(c, h); Log.d("OPENEN", "mislukt, kist " + box.toShortString() + " overgeslagen: " + st.info() + deksel(c)); }
            return st;
        }
        /** Een shulker die niet opengaat: welke kant het deksel op wijst en wat ervoor staat. */
        private String deksel(Minecraft c) {
            var bs = c.level.getBlockState(box); var f = net.minecraft.world.level.block.ShulkerBoxBlock.FACING;
            if (!bs.hasProperty(f) || !World.id(bs).endsWith("shulker_box")) return " (" + World.id(bs) + ")";
            var d = bs.getValue(f); return " (deksel naar " + d + ", daar staat " + World.id(c.level.getBlockState(box.relative(d))) + ", in mijn hand " + Workbench.id(c.player.getMainHandItem()) + ")";
        }
        /** Vliegend een plek met zicht op de kist: erboven als daar ruimte is, anders schuin ernaast (gezien: de uitvoerkist
         * van je smelter ligt recht onder de invoerkist; erboven hangen gaf 12 keer "niet zien of bereiken"). */
        static Task overBox(Minecraft c, BlockPos box) {
            var lvl = c.level;
            java.util.function.Predicate<BlockPos> open = q -> lvl.getBlockState(q).getCollisionShape(lvl, q).isEmpty() && lvl.getBlockState(q.above()).getCollisionShape(lvl, q.above()).isEmpty();
            if (open.test(box.above()) && open.test(box.above(2))) return Fly.to(c, box.getX(), box.getY() + 2, box.getZ(), "Boven de kist");
            BlockPos best = null; double bd = Double.MAX_VALUE;
            for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) for (int dist = 1; dist <= 2; dist++) for (int dy = 0; dy <= 1; dy++) {
                var q = box.relative(d, dist).above(dy);
                if (!open.test(q) || !open.test(box.relative(d))) continue;
                double s = q.distSqr(c.player.blockPosition()) + dist * 2;
                if (s < bd) { bd = s; best = q; }
            }
            if (best != null) { Log.d("OPENEN", "boven " + box.toShortString() + " is geen ruimte, ik ga ernaast hangen op " + best.toShortString()); return Fly.to(c, best.getX(), best.getY(), best.getZ(), "Naast de kist"); }
            return toSee(box);
        }
        private Status tick0(Minecraft c, Hands h) {
            // Dichtbij (binnen 24 blokken) en na 30 s nog niet open: niet blijven duwen, deze kist overslaan.
            // Alleen de tijd dichtbij telt (eerst 200 blokken lopen duurt zelf al langer dan 30 s).
            if (box.distSqr(c.player.blockPosition()) < 24 * 24) total++;
            // Een losse kist (dorp, mineshaft) waar ik niets anders ken: na 10 s laten en deze sessie niet meer (gezien 25-12: 45 s voor 2 planks).
            if (total == 20 * 10 && c.gui.screen() == null && Memory.current != null && !Store.nearKnown(c, box)) { FAILS.put(box.immutable(), 2); return Status.fail("Ik kom niet snel bij de losse kist bij " + box.toShortString() + "; die sla ik over."); }
            if (total > 20 * 30 && box.distSqr(c.player.blockPosition()) < 24 * 24 && c.gui.screen() == null)
                return Status.fail("Ik kom na 30 s nog niet bij de kist bij " + box.toShortString() + ".");
            // Mikken lukte niet: eerst dichterbij lopen, ook al "ziet" hij hem van hier.
            if (forced != null) {
                var s = forced.tick(c, h);
                if (s.state() == State.BEZIG) return s;
                if (s.state() == State.MISLUKT && !(forced instanceof Fly) && Fly.canFly(c)) { Walk.stop(c, h); moves++; forced = overBox(c, box); return Status.BUSY; }
                forced = null;
            }
            Vec3 aim = World.aimUse(c, box, REACH);
            if (aim == null) {
                if (move == null) {
                    if (++moves > 4) return Status.fail("Ik kan de kist bij " + box.toShortString() + " niet zien of bereiken.");
                    double d = Math.sqrt(box.distSqr(c.player.blockPosition()));
                    // Vliegt hij al (Meteor): eerst landen en lopen zakte hij onder de verhoging van je smelter en sprong hij
                    // 30 s rondjes. Dan direct boven de kist gaan hangen.
                    move = d > 24 ? new Go(box.above(), "de kist", true) : Fly.flying(c) ? overBox(c, box) : toSee(box);
                }
                var s = move.tick(c, h);
                if (s.state() == State.MISLUKT) {
                    if (move instanceof Go) { move = toSee(box); moves++; }
                    else return Status.fail("Geen weg naar de kist bij " + box.toShortString() + ": " + s.info());
                } else if (s.state() == State.KLAAR) move = null;
                return Status.BUSY;
            }
            if (move != null) { Walk.stop(c, h); Fly.stop(c, h); move = null; }
            lookAt(c, box, aim, 2);
            if (World.softInWay(c, box)) { if (wait++ % 4 == 0) h.tap(c, Hands.Key.AANVAL); return Status.BUSY; } // gras ervoor: wegslaan
            if (c.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK && sameBox(c, b.getBlockPos(), box)) {
                miss = 0;
                // Veilige hand voor rechtsklikken: nooit een bucket of iets plaatsbaars (gezien: powder snow tegen je huisje
                // gezet toen hij met een volle bucket een kist wilde openen). Shift zou hetzelfde doen, dus eerst wisselen.
                if (safeHand(c, h)) return Status.BUSY;
                if (wait++ % 20 == 0) h.tap(c, Hands.Key.GEBRUIK);
                if (wait > 100) return Status.fail("Kist ging niet open.");
            } else if (++miss > 40) {
                // Iets in de weg: dichterbij of een andere plek.
                miss = 0; moves++;
                Log.d("OPENEN", "mikken op " + box.toShortString() + " lukt niet (" + why(c, box) + "), ik ga dichterbij");
                if (moves > 6) return Status.fail("Ik krijg de kist bij " + box.toShortString() + " niet in het vizier.");
                Walk.stop(c, h);
                // Kan hij vliegen (Meteor) en lukte lopen al een keer niet: boven de kist gaan hangen en van bovenaf openen
                // (gezien: invoerkist van de smelter op een verhoging, lopend sprong hij eronder rondjes).
                // Staat hij bovenop de kist zelf: recht omlaag mikken lukt niet (gezien bij de kist naast de smelter), dus
                // eerst ernaast gaan staan en van opzij openen.
                var under = c.player.blockPosition().below();
                boolean onTop = sameBox(c, under, box) || sameBox(c, c.player.blockPosition(), box);
                forced = onTop ? toSee(box) : Fly.canFly(c) && moves >= 2 ? overBox(c, box) : closer(box);
            }
            return Status.BUSY;
        }
    }

    // ------------------------------------------------------------------ wegleggen
    /** Je inventaris wegleggen in kisten binnen een straal (standaard 200 blokken), zoals jij dat doet: eerst kisten
     * waar het item al in zit, dan lege of nog onbekende kisten (openen en kijken), pas daarna een kist met ruimte maar
     * andere spullen. Een volle kist slaat hij over. Is er nergens ruimte: de reserve (shulker of nieuwe kist neerzetten). */
    static final class Store implements Task {
        private int menus;
        final Predicate<ItemStack> what; final int radius; final java.util.function.Function<BlockPos, Map<String, Integer>> known;
        final java.util.function.Supplier<Task> fallback;
        /** Het label van een kist (knop in het kistmenu): opslag, invoer, uitvoer, niet aanraken, of een eigen label. */
        java.util.function.Function<BlockPos, String> labelOf = p -> "opslag";
        /** Hier nooit iets in leggen (chests die ik juist opruim). */
        Predicate<BlockPos> skip = p -> false;
        private final Set<BlockPos> full = new HashSet<>(), visited = new HashSet<>(); private final Map<String, Boolean> elseCache = new HashMap<>();
        private BlockPos box; private Open open; private Task reserve; private int phase = 1, opened = -1, stored, sameClicks, lastSlot = -1, lastCount = -1, trips; private boolean direct;
        Store(Predicate<ItemStack> what, int radius, java.util.function.Function<BlockPos, Map<String, Integer>> known, java.util.function.Supplier<Task> fallback) {
            this.what = what; this.radius = radius; this.known = known; this.fallback = fallback;
        }
        public String titel() { return reserve != null ? reserve.titel() : box == null ? "Wegleggen: kist zoeken" : "Wegleggen in de kist bij " + box.toShortString(); }
        public String doing() { return box == null ? "kist zoeken" : opened >= 0 ? "items in de kist leggen" : "naar de kist en openen (" + full.size() + " vol/onbereikbaar)"; }
        public void reset() { open = null; opened = -1; }
        private Set<String> mine(Minecraft c) {
            var ids = new LinkedHashSet<String>();
            var inv = c.player.getInventory();
            for (int i = 0; i < 36; i++) { var st = inv.getItem(i); if (!st.isEmpty() && what.test(st)) ids.add(BuiltInRegistries.ITEM.getKey(st.getItem()).toString()); }
            return ids;
        }
        /** Hoe goed een kist is (lager is beter), of NaN als hij in deze ronde niet meedoet. */
        static double score(double dist, Map<String, Integer> content, Set<String> ours, int phase) {
            if (content == null) return dist + 64;                          // nog nooit open gehad: gaan kijken
            boolean has = false; for (var id : ours) if (content.getOrDefault(id, 0) > 0) { has = true; break; }
            if (has) return dist - 10000;                                   // het item zit er al in
            if (content.values().stream().mapToInt(Integer::intValue).sum() == 0) return dist - 5000; // leeg
            return phase >= 2 ? dist + 5000 : Double.NaN;                   // andere spullen: alleen als het niet anders kan
        }
        private BlockPos choose(Minecraft c, Set<String> ours) {
            var p = c.player; int r2 = radius * radius;
            BlockPos best = null; double bs = Double.MAX_VALUE;
            int pcx = p.getBlockX() >> 4, pcz = p.getBlockZ() >> 4, rc = radius / 16 + 1;
            for (int cx = pcx - rc; cx <= pcx + rc; cx++) for (int cz = pcz - rc; cz <= pcz + rc; cz++) {
                var ch = c.level.getChunkSource().getChunk(cx, cz, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false);
                if (ch == null) continue;
                for (var be : ch.getBlockEntities().values()) {
                    if (!(be instanceof net.minecraft.world.level.block.entity.ChestBlockEntity || be instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity)) continue;
                    if (be instanceof net.minecraft.world.level.block.entity.EnderChestBlockEntity) continue;
                    var pos = be.getBlockPos();
                    if (full.contains(pos) || phase == 1 && visited.contains(pos) || skip.test(pos)) continue;
                    // Nooit een kist met lava of vuur ernaast (gezien op Stonehaven: wegleggen in de kist van je iron farm,
                    // en hij belandde in de lava).
                    if (Open.UNREACHABLE.contains(pos) || World.hot(c.level, pos)) { full.add(pos.immutable()); continue; }
                    double d2 = pos.distToCenterSqr(p.position());
                    if (d2 > r2) continue;
                    // Diep onder de grond (mineshaft, dungeon): niet. Gezien 24-12: met een volle inventory langs vijf kisten op
                    // y -8 tot 28, drie keer vast, niets weggelegd. Alleen als ik zelf ook zo diep zit.
                    int top = c.level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ());
                    if (top - pos.getY() > 10 && Math.abs(p.getBlockY() - pos.getY()) > 6) continue;
                    if (Memory.current != null && Memory.current.forbidden(c.level.dimension().identifier().toString(), pos.getX(), pos.getY(), pos.getZ())) continue;
                    // Een onbekende kist ver van alles wat ik van jou ken (een dorp): niet. Gezien 25-12: 's nachts volle lava buckets in
                    // dorpskisten gelegd, en daar aangevallen.
                    if (known.apply(pos) == null && Memory.current != null && !nearKnown(c, pos)) continue;
                    String lb = labelOf.apply(pos);
                    double sc;
                    if (lb.equals("opslag")) sc = score(Math.sqrt(d2), known.apply(pos), ours, phase);
                    else if (Memory.preset(lb)) continue;
                    else {
                        var k = known.apply(pos); boolean fits = false;
                        for (var id : ours) if (Memory.accepts(lb, id, k)) { fits = true; break; }
                        if (!fits || visited.contains(pos)) continue;
                        sc = Math.sqrt(d2) - 20000; // jouw eigen label waar dit bij hoort: eerst daar
                    }
                    if (!Double.isNaN(sc) && sc < bs) { bs = sc; best = pos; }
                }
            }
            return best;
        }
        private static boolean nearKnown(Minecraft c, BlockPos pos) {
            String dim = c.level.dimension().identifier().toString();
            for (var ch : Memory.current.chests()) if (ch.dim().equals(dim) && Math.abs(ch.x() - pos.getX()) <= 32 && Math.abs(ch.z() - pos.getZ()) <= 32 && Math.abs(ch.y() - pos.getY()) <= 16 && !(ch.x() == pos.getX() && ch.y() == pos.getY() && ch.z() == pos.getZ())) return true;
            return false;
        }
        /** Ken ik binnen de straal een andere (niet volle) kist waar dit item al in zit? */
        private boolean elsewhere(Minecraft c, String id) {
            var p = c.player; int r2 = radius * radius;
            int pcx = p.getBlockX() >> 4, pcz = p.getBlockZ() >> 4, rc = radius / 16 + 1;
            for (int cx = pcx - rc; cx <= pcx + rc; cx++) for (int cz = pcz - rc; cz <= pcz + rc; cz++) {
                var ch = c.level.getChunkSource().getChunk(cx, cz, net.minecraft.world.level.chunk.status.ChunkStatus.FULL, false);
                if (ch == null) continue;
                for (var be : ch.getBlockEntities().values()) {
                    if (!(be instanceof net.minecraft.world.level.block.entity.ChestBlockEntity || be instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity)) continue;
                    var pos = be.getBlockPos();
                    if (pos.equals(box) || full.contains(pos) || pos.distToCenterSqr(p.position()) > r2) continue;
                    String lb = labelOf.apply(pos);
                    if (!lb.equals("opslag") && !Memory.preset(lb) && Memory.accepts(lb, id, known.apply(pos))) return true; // hoort in een kist met eigen label
                    if (!lb.equals("opslag")) continue;
                    var st = c.level.getBlockState(box);
                    if (st.getBlock() instanceof net.minecraft.world.level.block.ChestBlock && st.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE
                        && net.minecraft.world.level.block.ChestBlock.getConnectedBlockPos(box, st).equals(pos)) continue;
                    var k = known.apply(pos);
                    if (k != null && k.getOrDefault(id, 0) > 0) return true;
                }
            }
            return false;
        }
        /** Beide helften van een dubbele kist tellen als één kist. */
        private void mark(Minecraft c, Set<BlockPos> set, BlockPos pos) {
            set.add(pos);
            var st = c.level.getBlockState(pos);
            if (st.getBlock() instanceof net.minecraft.world.level.block.ChestBlock && st.getValue(net.minecraft.world.level.block.ChestBlock.TYPE) != net.minecraft.world.level.block.state.properties.ChestType.SINGLE)
                set.add(net.minecraft.world.level.block.ChestBlock.getConnectedBlockPos(pos, st));
        }
        public Status tick(Minecraft c, Hands h) {
            if (reserve != null) return reserve.tick(c, h);
            var ours = mine(c);
            var screen = c.gui.screen();
            if (screen instanceof AbstractContainerScreen<?> s && !(s.getMenu() instanceof InventoryMenu) && box != null) {
                if (opened < 0) opened = 0;
                if (++opened < 6 || opened % 3 != 0) return Status.BUSY;
                var menu = s.getMenu();
                var inChest = new HashMap<String, Integer>(); int empty = 0, chestSlots = 0;
                for (Slot slot : menu.slots) {
                    if (slot.container == c.player.getInventory()) continue;
                    chestSlots++;
                    if (slot.getItem().isEmpty()) empty++; else inChest.merge(BuiltInRegistries.ITEM.getKey(slot.getItem().getItem()).toString(), slot.getItem().getCount(), Integer::sum);
                }
                boolean emptyChest = empty == chestSlots;
                for (Slot slot : menu.slots) {
                    if (slot.container != c.player.getInventory()) continue;
                    var st = slot.getItem();
                    if (st.isEmpty() || !what.test(st)) continue;
                    String id = BuiltInRegistries.ITEM.getKey(st.getItem()).toString();
                    // Vroeger alleen bij gelijke spullen of een lege kist, en anders eerst álle kisten binnen 200 blokken
                    // aflopen: dan zag je hem kist na kist openen en weer dichtdoen zonder iets erin te leggen.
                    // Nu: ruimte is goed genoeg, behalve als ik een andere kist ken waar dit item al in zit.
                    String lb = labelOf.apply(box);
                    boolean allowed = lb.equals("opslag")
                        ? (inChest.containsKey(id) || emptyChest || phase >= 2 || !elseCache.computeIfAbsent(id, k -> elsewhere(c, k)))
                        : Memory.accepts(lb, id, inChest);
                    if (!allowed) continue;
                    boolean room = empty > 0;
                    if (!room) for (Slot cs : menu.slots) if (cs.container != c.player.getInventory() && ItemStack.isSameItemSameComponents(cs.getItem(), st) && cs.getItem().getCount() < cs.getItem().getMaxStackSize()) { room = true; break; }
                    if (!room) continue;
                    // Bewoog er na een klik niets? Eerst de klik direct proberen (misschien kwam de muisklik niet aan);
                    // gebeurt er dan nog niets, dan is de kist vol voor dit item.
                    if (slot.index == lastSlot && st.getCount() == lastCount) {
                        if (++sameClicks == 2 && !direct) { Brain.note("Shift-klik bij wegleggen deed niets: " + Hands.clickInfo(c, slot) + ". Ik verplaats nu direct."); direct = true; sameClicks = 0; }
                        else if (sameClicks >= 2) continue;
                    } else sameClicks = 0;
                    lastSlot = slot.index; lastCount = st.getCount();
                    stored += st.getCount();
                    if (direct) Hands.quickMove(c, slot); else Hands.click(c, slot, true);
                    return Status.BUSY;
                }
                // Niets meer dat hier past: kist dicht. Nog spullen over en geen lege plek meer: deze kist is vol.
                Hands.closeScreen(c);
                mark(c, visited, box);
                if (empty == 0) mark(c, full, box);
                box = null; open = null; opened = -1; lastSlot = -1; sameClicks = 0; elseCache.clear();
                return Status.BUSY;
            }
            // Bijvoorbeeld nog het bed of een kist (1-1: na het slapen; daardoor stopte de hele lijst): eerst dichtdoen.
            if (screen != null && menus++ < 3) { Hands.closeScreen(c); return Status.BUSY; }
            if (screen != null) return Status.fail("Er staat een ander menu open.");
            if (ours.isEmpty()) return Status.done(stored > 0 ? "Weggelegd in kisten." : "Niets om weg te leggen.");
            if (box == null) {
                box = choose(c, ours);
                if (box == null && phase == 1) { phase = 2; box = choose(c, ours); }
                if (box == null || ++trips > 40) {
                    reserve = fallback == null ? null : fallback.get();
                    if (reserve == null) return Status.fail("Geen kist met ruimte binnen " + radius + " blokken, en ik heb geen shulker of kist bij me om neer te zetten.");
                    return Status.BUSY;
                }
                open = null;
            }
            if (open == null) open = new Open(box);
            var st = open.tick(c, h);
            if (st.state() == State.MISLUKT) { mark(c, full, box); box = null; open = null; } // niet te bereiken of te openen: volgende kist
            return Status.BUSY;
        }
    }

    // ------------------------------------------------------------------ eten
    static final class Eat implements Task {
        private int ticks, startFood = -1, dodge, aimT, alle; private ToHotbar fetch; private Vec3 aim;
        /** Wanneer eten het laatst mislukte: dan even niet opnieuw (behalve bij echte honger). */
        static volatile long failT;
        public String titel() { return "Eten"; }
        static boolean opens(Minecraft c, BlockPos pos) {
            var st = c.level.getBlockState(pos);
            if (c.level.getBlockEntity(pos) != null || World.usable(st)) return true;
            String id = World.id(st);
            return id.matches(".*(door|trapdoor|gate|_bed|button|lever|anvil|crafting|table|loom|stonecutter|grindstone|bell|note_block|repeater|comparator|daylight|cake|composter|respawn_anchor|lectern|cauldron|redstone_ore|sweet_berry|cave_vines|flower_pot|jukebox|campfire|candle|beehive|bee_nest|bookshelf|decorated_pot|sign|jigsaw|command|structure).*");
        }
        public void reset() { ticks = 0; fetch = null; aim = null; }
        /** Lukt het niet, om welke reden ook: even wachten met een nieuwe poging (30-12: 9001 keer "Geen eten bij me" en verder niets meer). */
        public Status tick(Minecraft c, Hands h) {
            var s = eet(c, h); if (s.state() == State.MISLUKT) { h.hold(c, Hands.Key.GEBRUIK, false); failT = System.currentTimeMillis(); } return s;
        }
        /** Eten in de linkerhand gaat vanzelf mee als er rechts iets zit dat niets doet met rechtsklikken. */
        static boolean stil(ItemStack st) { return st.isEmpty() || BuiltInRegistries.ITEM.getKey(st.getItem()).getPath().matches(".*_(pickaxe|sword)"); }
        private Status eet(Minecraft c, Hands h) {
            var p = c.player;
            int nu = p.getFoodData().getFoodLevel(); if (startFood < 0) startFood = nu;
            // Gegeten is klaar, ook als ik intussen naar een crafting table kijk; en nooit langer dan 12 s (1-1: tien minuten wegkijken met een volle maag).
            if (nu > startFood || nu >= 20 || ++alle > 240) { h.hold(c, Hands.Key.GEBRUIK, false); return nu > startFood || nu >= 20 ? Status.done("Gegeten.") : Status.fail("Eten lukte niet."); }
            if (fetch != null) { var s = fetch.tick(c, h); if (s.state() == State.BEZIG) return s; fetch = null; if (s.state() == State.MISLUKT) return s; }
            boolean links = food(p.getOffhandItem()) && stil(p.getMainHandItem()) && java.util.stream.IntStream.range(0, 36).noneMatch(i -> food(p.getInventory().getItem(i)));
            if (!links && !food(p.getMainHandItem())) {
                h.hold(c, Hands.Key.GEBRUIK, false);
                var inv = p.getInventory();
                // Het beste eten eerst (gezien: potatoes terwijl er cooked porkchop was).
                int bi = -1, bn = -1;
                for (int i = 0; i < 36; i++) if (food(inv.getItem(i))) { var fp = inv.getItem(i).get(DataComponents.FOOD); int n = fp == null ? 0 : fp.nutrition(); if (n > bn) { bn = n; bi = i; } }
                if (bi >= 0) { if (bi < 9) h.hotbar(c, bi); else fetch = new ToHotbar(bi); return Status.BUSY; }
                if (food(p.getOffhandItem())) {
                    for (int i = 0; i < 9; i++) if (stil(inv.getItem(i))) { h.hotbar(c, i); return Status.BUSY; }
                    for (int i = 9; i < 36; i++) if (!inv.getItem(i).isEmpty() && stil(inv.getItem(i))) { fetch = new ToHotbar(i); return Status.BUSY; }
                }
                return Status.fail("Geen eten bij me.");
            }
            // Niet naar een kist, deur of ander blok kijken dat opengaat: dan opent rechtsklikken dat in plaats van eten
            // (gezien: 3 keer mislukt met een kist in het richtkruis).
            if (c.hitResult instanceof net.minecraft.world.phys.BlockHitResult bh && bh.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && opens(c, bh.getBlockPos())) {
                h.hold(c, Hands.Key.GEBRUIK, false);
                var e = p.getEyePosition(); var v = p.getLookAngle(); look(c, e.add(-v.x * 3, ++dodge % 80 < 40 ? 4 : -4, -v.z * 3), 4);
                return Status.BUSY;
            }
            // Het wegkijken afmaken: eerder was dat één klein stukje per 15 tikken, dus keek hij nog steeds naar hetzelfde blok (30-12: eten in de
            // hand, 6 seconden gebruiktoets, niets gegeten, dood).
            if (aim != null) {
                if (p.isUsingItem() || look(c, p.getEyePosition().add(aim), 6) || ++aimT > 15) aim = null;
                else { h.hold(c, Hands.Key.GEBRUIK, false); ticks++; return Status.BUSY; }
            }
            h.hold(c, Hands.Key.GEBRUIK, true);
            // Rechtsklik ingedrukt maar hij eet niet (het blok in het richtkruis vangt de klik, gezien 25-12: redstone ore in een gang,
            // 40 keer "Eten lukte niet"): eerst recht naar de vloer kijken, dan naar het plafond, dan de lucht in de gang.
            if (ticks > 10 && !p.isUsingItem() && ticks % 15 == 0) {
                h.hold(c, Hands.Key.GEBRUIK, false);
                var v = p.getLookAngle(); int k = ticks / 15 % 3;
                aim = k == 1 ? new Vec3(v.x * .1, 3, v.z * .1) : k == 2 ? new Vec3(-v.x * 3, 1, -v.z * 3) : new Vec3(v.x * .1, -3, v.z * .1); aimT = 0;
            }
            if (p.getFoodData().getFoodLevel() > startFood || ++ticks > 160) {
                h.hold(c, Hands.Key.GEBRUIK, false);
                if (p.getFoodData().getFoodLevel() <= startFood) failT = System.currentTimeMillis();
                return p.getFoodData().getFoodLevel() > startFood ? Status.done("Gegeten.") : Status.fail("Eten lukte niet.");
            }
            return Status.BUSY;
        }
    }

    /** Drukt een sneltoets in (bijvoorbeeld V voor Meteor Flight): een tick in, een tick later los, en dan even wachten op de mod. */
    static final class Press implements Task {
        private final String key; private int t;
        Press(String key) { this.key = key; }
        public String titel() { return "Druk op " + key.toUpperCase(Locale.ROOT); }
        public void reset() { t = 0; }
        public Status tick(Minecraft c, Hands h) {
            if (c.gui.screen() != null) { Hands.closeScreen(c); return Status.BUSY; }
            t++;
            if (t == 1) { String err = Hands.pressRaw(c, key, true); if (!err.isEmpty()) return Status.fail(err); }
            if (t == 3) Hands.pressRaw(c, key, false);
            return t >= 12 ? Status.done("") : Status.BUSY;
        }
    }

    /** Vliegt (met creative-vliegen, Meteor Flight of iets dergelijks) naar een punt ten opzichte van het begin:
     * zet zelf vliegen aan met jouw toets, kijkt waar hij heen wil, vooruit met sprint, springen om te stijgen en
     * sneaken om te dalen, en remt op tijd af zodat hij uitkomt waar hij moet zijn. */
    static final class Fly implements Task {
        private final int dx, dy, dz; private final String title;
        private Vec3 target; private int toggle, blockedUp, blockedDown, noProgress;
        private double best = Double.MAX_VALUE;
        Fly(int dx, int dy, int dz, String title) { this.dx = dx; this.dy = dy; this.dz = dz; this.title = title; }
        /** Uit de lava vluchten: dan niet remmen voor lava (die is overal om me heen). */
        boolean escaping;
        /** Hoe precies (horizontaal) ik er moet zijn: standaard 0,6; in een schacht van één blok 0,15. */
        double precision = .6;
        Fly precise(double p) { precision = p; return this; }
        /** Een stuk van een geplande route: de lijn is al nagekeken. Anders zoek ik zelf een weg als de rechte lijn niet vrij is. */
        boolean raw;
        /** Eén stuk van een FlyRoute: die houdt zelf bij waar de reis heen gaat. */
        boolean deel; private int beurt = Muur.beurt();
        private Task detour; private int detours, lineCheck, wallT; private Vec3 lineFrom;
        /** Waar op de lijn a-b ik ben en waar ik heen stuur: {punt op de lijn x, y, z, stuurpunt x, y, z}. Het stuurpunt ligt lead
         * blokken verder. Op de horizontale voortgang gemeten: stijgen en dalen moet gelijk op gaan met vooruitgaan. */
        static double[] onLine(double[] a, double[] b, double[] p, double lead) {
            double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2], flat = Math.hypot(dx, dz), len = Math.sqrt(flat * flat + dy * dy);
            double t = len < 1e-6 ? 1 : flat > 1 ? ((p[0] - a[0]) * dx + (p[2] - a[2]) * dz) / (flat * flat) : ((p[0] - a[0]) * dx + (p[1] - a[1]) * dy + (p[2] - a[2]) * dz) / (len * len);
            t = Math.max(0, Math.min(1, t));
            double u = len < 1e-6 ? 1 : Math.min(1, t + lead / len);
            return new double[] { a[0] + dx * t, a[1] + dy * t, a[2] + dz * t, a[0] + dx * u, a[1] + dy * u, a[2] + dz * u };
        }
        /** Kan ik hier al vooruit terwijl ik nog niet op de hoogte van de lijn zit? Mijn hele hitbox, de komende blokken, en alles
         * tussen mijn hoogte en de lijn (anders kom ik onder een dakrand uit en stijg ik ertegenaan). */
        private boolean roomToLine(Minecraft c, Vec3 dir, double far) {
            var p = c.player; var box = p.getBoundingBox().deflate(.02);
            double fx = target.x - lineFrom.x, fz = target.z - lineFrom.z, flat = Math.hypot(fx, fz); if (flat < 1e-6) return true;
            for (double k = .5; k <= far; k += .5) {
                double x = p.getX() + dir.x * k, z = p.getZ() + dir.z * k;
                double t = Math.max(0, Math.min(1, ((x - lineFrom.x) * fx + (z - lineFrom.z) * fz) / (flat * flat)));
                double y = lineFrom.y + (target.y - lineFrom.y) * t;
                if (!c.level.noCollision(p, box.move(dir.x * k, 0, dir.z * k).expandTowards(0, y - p.getY(), 0))) return false;
            }
            return true;
        }
        private int flips, haak, mid, mids; private double lastEx, lastEz;
        /** Bots ik opzij van het midden van mijn vak, dan past het in het midden misschien wel: daar dwars heen sturen. True zolang dat bezig is. */
        private boolean midden(Minecraft c, Hands h, double ex, double ez) {
            var p = c.player; boolean langsX = Math.abs(ex) > Math.abs(ez);
            double off = langsX ? Math.floor(p.getZ()) + .5 - p.getZ() : Math.floor(p.getX()) + .5 - p.getX();
            if (mid == 0) {
                haak = p.horizontalCollision && Math.hypot(ex, ez) > .2 ? haak + 1 : 0;
                if (haak < 4 || mids >= 6 || Math.abs(off) < .08 || !c.level.noCollision(p, p.getBoundingBox().deflate(.02).move(langsX ? 0 : off, 0, langsX ? off : 0))) return false;
                mids++; mid = 1; haak = 0; dwarsZ = langsX; noProgress = 0; lineFrom = null; Log.d("VLIEGROUTE", "tegen een rand bij " + p.blockPosition().toShortString() + ": eerst naar het midden van dit vak"); stop(c, h);
            }
            off = dwarsZ ? Math.floor(p.getZ()) + .5 - p.getZ() : Math.floor(p.getX()) + .5 - p.getX();
            double v = Math.abs(dwarsZ ? p.getDeltaMovement().z : p.getDeltaMovement().x);
            if (++mid > 30 || Math.abs(off) < .08 && v < .05) { mid = 0; stop(c, h); return false; }
            double yr = Math.toRadians(p.getYRot()), fwd = dwarsZ ? Math.cos(yr) * off : -Math.sin(yr) * off, right = dwarsZ ? -Math.sin(yr) * off : -Math.cos(yr) * off;
            boolean go = Math.abs(off) > .05 + Math.min(.3, brakeDistance(v, glide)); double m = Math.max(Math.abs(fwd), Math.abs(right)) * .5;
            h.hold(c, Hands.Key.VOORUIT, go && fwd > m); h.hold(c, Hands.Key.ACHTERUIT, go && fwd < -m);
            h.hold(c, Hands.Key.RECHTS, go && right > m); h.hold(c, Hands.Key.LINKS, go && right < -m);
            return true;
        }
        private boolean dwarsZ;
        /** Naar een vast punt. */
        static Fly to(Minecraft c, int x, int y, int z, String title) {
            var p = c.player;
            return new Fly(x - (int) Math.floor(p.getX()), y - (int) Math.floor(p.getY()), z - (int) Math.floor(p.getZ()), title);
        }
        public String titel() { return title; }
        public void reset() { toggle = 0; noProgress = 0; best = Double.MAX_VALUE; }
        static boolean flying(Minecraft c) {
            var p = c.player;
            return p.getAbilities().flying || ClientMods.flying(ClientMods.active());
        }
        /** Kan hij zelf vliegen aanzetten? (creative, of er is een vliegtoets bekend) */
        /** De vliegtoets deed 3 keer niets: een minuut lopen in plaats van blijven drukken (gezien 25-12: 46 keer, 2,5 minuut stil). */
        private static volatile long noFlightUntil; private static volatile int flightFails;
        static boolean canFly(Minecraft c) {
            return flying(c) || c.player.getAbilities().mayfly || ClientMods.flightKey() != null && System.currentTimeMillis() > noFlightUntil;
        }
        /** Remweg bij deze snelheid: creative-vliegen glijdt lang door, Meteor Flight stopt bijna meteen. */
        static double brakeDistance(double speed, boolean creative) { return brakeDistance(speed, glide); }
        /** Hoeveel snelheid er per tik overblijft als je loslaat (gemeten tijdens het vliegen). In een test met Meteor Flight
         * gleed hij 5-7 blokken door (ongeveer 0,91 per tik); de oude schatting (2,5 tikken) liet hem steeds voorbij het
         * doel schieten en heen en weer pendelen. */
        static double glide = 0.91;
        static double brakeDistance(double speed, double keep) { return speed * keep / Math.max(.05, 1 - keep); }
        private Vec3 prevV; private boolean coasting; private int screens, unseen, drift, settled;
        /** Zo ver kijk ik vooruit naar lava en vuur: mijn remweg plus vijf tikken reactie, minstens 8 blokken. */
        static double lookAhead(double speed) { return Math.max(8, brakeDistance(speed, glide) + 5 * speed + 2.5); }
        public Status tick(Minecraft c, Hands h) {
            var p = c.player;
            if (target == null) target = new Vec3(Math.floor(p.getX()) + .5 + dx, Math.floor(p.getY()) + dy, Math.floor(p.getZ()) + .5 + dz);
            if (!deel) Muur.reis(target.x, target.y, target.z, System.currentTimeMillis());
            Muur.kant(target.x - p.getX(), target.y - p.getY(), target.z - p.getZ());
            if (beurt != Muur.beurt()) { beurt = Muur.beurt(); detours = 0; lineCheck = 0; lineFrom = null; noProgress = 0; best = Double.MAX_VALUE; if (!deel) raw = false; }
            if (!flying(c)) {
                // Zelf vliegen aanzetten, zoals jij: je vliegtoets (Meteor) of twee keer springen (creative).
                stop(c, h);
                // Met een menu open doet de toets niets.
                if (c.gui.screen() != null && toggle == 0 && screens++ < 20) { Hands.closeScreen(c); return Status.BUSY; }
                toggle++;
                String key = ClientMods.flightKey();
                if (key != null) {
                    if (toggle == 1) { String err = Hands.pressRaw(c, key, true); if (!err.isEmpty()) return Status.fail(err); }
                    if (toggle == 3) Hands.pressRaw(c, key, false);
                } else if (p.getAbilities().mayfly) {
                    h.hold(c, Hands.Key.SPRING, toggle % 14 == 1 || toggle % 14 == 5); // lukt het net na het landen niet, dan nog een keer
                } else return Status.fail("Ik kan vliegen niet aanzetten: ik ken je vliegtoets niet. Zet Flight één keer zelf aan met je toets, dan onthoud ik hem.");
                if (toggle > 40 && ++flightFails >= 3) { flightFails = 0; noFlightUntil = System.currentTimeMillis() + 60_000; Log.d("VLIEGROUTE", "de vliegtoets doet niets (" + (c.gui.screen() == null ? "geen menu open" : c.gui.screen().getClass().getSimpleName()) + "): een minuut lopen"); }
                if (toggle > 40) return Status.fail("Vliegen ging niet aan" + (key != null ? " met toets " + key.toUpperCase(Locale.ROOT) : "") + ".");
                return Status.BUSY;
            }
            flightFails = 0; noFlightUntil = 0; screens = 0;
            if (toggle > 0) { toggle = 0; h.hold(c, Hands.Key.SPRING, false); }
            double ex = target.x - p.getX(), ez = target.z - p.getZ(), ey = target.y - p.getY(), hd = Math.hypot(ex, ez);
            // Vooruitkijken: lava of vuur op de weg (ook een lavafall)? Remmen en niet verder (gezien 23-12: dwars door een
            // lavafall gevlogen, in het lavameer eronder gevallen en dood). Niet als ik er al in zit: dan moet ik er juist uit.
            if (!p.isInLava() && !escaping) {
                var mv = p.getDeltaMovement(); double fast = mv.length();
                // Ruim vooruit: op volle vaart is 3 blokken te laat (gezien 24-12: door een lavafall die nog niet op de kaart stond).
                double far = lookAhead(fast);
                // Niet sneller dan de kaart: een stuk dat nog niet geladen of gescand is, daar wacht ik op.
                var ahead = p.position().add(fast > .3 ? mv.scale((far + 8) / fast) : Vec3.ZERO);
                boolean known = fast <= .3 || WorldMap.current(c, (int) Math.floor(ahead.x), (int) Math.floor(ahead.z));
                if (known) unseen = 0;
                else if (Math.hypot(ex, ez) > far && ++unseen < 60) { stop(c, h); Muur.geenReis(); return Status.BUSY; } // hooguit 3 s achter elkaar
                // Ook waar mijn vaart mij heen brengt (in een bocht is dat niet waar ik heen stuur): eerst uitremmen.
                if (fast > .4 && ++drift < 40 && hotAhead(c, mv.scale(far / fast), brakeDistance(fast, glide) + 2 * fast + 1) != null && hotAhead(c, new Vec3(ex, ey, ez), far) == null) { stop(c, h); return Status.BUSY; }
                if (fast <= .4) drift = 0;
                var hot = hotAhead(c, new Vec3(ex, ey, ez), far);
                if (hot != null) {
                    stop(c, h);
                    WorldMap.markDanger(c.level.dimension().identifier().toString(), hot.getX(), hot.getY(), hot.getZ());
                    Log.d("VEILIG", "lava of vuur voor me bij " + hot.toShortString() + ": ik vlieg er niet door");
                    return Status.fail("Lava of vuur op mijn vliegroute; ik zoek een andere weg.");
                }
            }
            // Eerst uitproberen met mijn hele hitbox: is de rechte lijn niet vrij (muur, plafond, dakrand), dan een route eromheen.
            if (detour != null) {
                var ds = detour.tick(c, h);
                if (ds.state() != State.BEZIG) detour = null;
                return ds;
            }
            if (!raw && !escaping && detours < 3 && lineCheck++ % 5 == 0 && p.position().distanceTo(target) > 1.5 && (!FlyRoute.bodyFree(c, target, 48) || FlyRoute.kruist(c, target))) {
                detours++; stop(c, h);
                detour = FlyRoute.of(c, BlockPos.containing(target), title);
                if (detour instanceof Fly f) f.precise(precision); else ((FlyRoute) detour).precise(precision);
                Log.d("VLIEGROUTE", "rechte lijn niet vrij naar " + BlockPos.containing(target).toShortString() + ": eromheen");
                return Status.BUSY;
            }
            if (lineFrom == null || p.position().distanceTo(lineFrom) > 4 && offLine(p.position(), lineFrom, target) > 3) lineFrom = p.position();
            // Hoger of lager kan niet (plafond of grond): dan is de juiste plek horizontaal goed genoeg.
            if (ey > .3 && p.verticalCollision && p.getDeltaMovement().y >= -0.01) blockedUp++; else if (ey <= .3) blockedUp = 0;
            if (ey < -.3 && p.onGround()) blockedDown++; else if (ey >= -.3) blockedDown = 0;
            boolean yOk = Math.abs(ey) < .4 || blockedUp > 10 || blockedDown > 10;
            if (hd < precision && yOk) { stop(c, h); return Status.done(blockedUp > 10 ? "Hoger kon niet; ik ben er zo dichtbij als het gaat." : ""); }
            // Bijna op het punt en stil: de toetsen reageren niet meer op zo'n klein verschil. Dan is het goed genoeg (gezien 24-12:
            // 16 s stil hangen tijdens "blok voor blok", 5 s per punt).
            // Moet het precies, dan pas zo ruim als hij er al een paar keer overheen schoot (28-12: .3 naast het midden ging het niet omhoog).
            if (hd < (precision < .6 && flips < 2 ? precision + .05 : .45) && yOk && p.getDeltaMovement().length() < .08) { if (++settled > 6) { stop(c, h); return Status.done(""); } } else settled = 0;
            double dist = Math.hypot(hd, yOk ? 0 : ey);
            if (dist < best - .3) { best = dist; noProgress = 0; }
            else if (++noProgress > 100) { stop(c, h); return dist < (precision < .6 ? .5 : 2) ? Status.done("") : Status.fail("Ik kom niet verder; er zit iets in de weg."); }
            Vec3 v = p.getDeltaMovement();
            boolean creative = p.getAbilities().flying;
            // Uitglijden meten: geen beweegtoets ingedrukt en nog vaart → hoeveel blijft er per tik over.
            double sp = Math.hypot(v.x, v.z);
            if (coasting && prevV != null) {
                double before = Math.hypot(prevV.x, prevV.z);
                if (before > .08 && sp < before && !p.horizontalCollision) glide = Math.max(.3, Math.min(.98, glide * .8 + sp / before * .2));
            }
            prevV = v;
            if (hd < 1 && lastEx * ex + lastEz * ez < 0) flips++; // over het punt heen geschoten
            lastEx = ex; lastEz = ez;
            // Tegen de rand van een smalle opening: eerst naar het midden van mijn eigen vak, dan pas verder.
            if (midden(c, h, ex, ez)) return Status.BUSY;
            double brake = through && Math.abs(ey) < 1.5 ? 0 : brakeDistance(sp, glide) + (flips < 2 ? Math.min(.3, precision * .8) : .3);
            // De lijn zelf volgen, niet alleen het eindpunt: vooruit en omhoog gaan elk op hun eigen snelheid, dus anders vliegt hij
            // een boog naast de nagekeken lijn (gezien 24-12: tegen muren en dakranden in de nether).
            double sx = ex, sy = ey, sz = ez, gapY = 0;
            if (!escaping) {
                double[] pos = { p.getX(), p.getY(), p.getZ() }, a = { lineFrom.x, lineFrom.y, lineFrom.z }, b = { target.x, target.y, target.z };
                var g = onLine(a, b, pos, Math.max(2, sp * 3));
                if (!FlyRoute.bodyFree(c, new Vec3(g[3], g[4], g[5]), 6)) { var n = onLine(a, b, pos, .4); g[3] = n[3]; g[4] = n[4]; g[5] = n[5]; }
                sx = g[3] - pos[0]; sy = g[4] - pos[1]; sz = g[5] - pos[2]; gapY = g[1] - pos[1];
            }
            double sd = Math.hypot(sx, sz);
            if (hd > 4 && sd > .2) turn(c, Math.toDegrees(Math.atan2(-sx, sz)), 0, 3);
            // Bewegen ten opzichte van waar je kijkt (vooruit, achteruit, opzij), dus dichtbij niet omdraaien.
            double yr = Math.toRadians(p.getYRot());
            double fwd = -Math.sin(yr) * sx + Math.cos(yr) * sz, right = -Math.cos(yr) * sx - Math.sin(yr) * sz;
            boolean go = hd > Math.max(Math.min(.35, precision), brake);
            // Nog niet op de hoogte van de lijn en daar is geen ruimte: eerst stijgen of dalen, dan pas vooruit.
            if (go && !escaping && Math.abs(gapY) > .4 && sd > .1 && !roomToLine(c, new Vec3(sx / sd, 0, sz / sd), Math.min(hd, 3 + brakeDistance(sp, glide)))) go = false;
            double dead = Math.min(.25, sd * .5);
            h.hold(c, Hands.Key.VOORUIT, go && fwd > .3 * sd && fwd > dead);
            h.hold(c, Hands.Key.ACHTERUIT, go && fwd < -.3 * sd && fwd < -dead);
            h.hold(c, Hands.Key.RECHTS, go && right > .3 * sd && right > dead);
            h.hold(c, Hands.Key.LINKS, go && right < -.3 * sd && right < -dead);
            h.hold(c, Hands.Key.SPRINT, go && hd > 3 && fwd > .9 * sd);
            coasting = !go;
            double vb = Math.abs(v.y) * (creative ? 2.5 : 1.5);
            // Tegen een muur of heuvel: omhoog terwijl je doorvliegt, zoals jij eroverheen vliegt.
            // Alleen als dat al even duurt en er boven mij ruimte is, anders duwt hij zichzelf onder een rand vast.
            if (go && p.horizontalCollision) wallT++; else wallT = 0;
            boolean wall = wallT > 10 && c.level.noCollision(p, p.getBoundingBox().deflate(.02).expandTowards(0, 1.2, 0));
            boolean climb = Math.abs(sy) > .3 && !(yOk && hd < 1);
            h.hold(c, Hands.Key.SPRING, wall || climb && sy > Math.max(.3, v.y > 0 ? Math.min(vb, 1.5) : 0));
            h.hold(c, Hands.Key.SNEAK, !wall && climb && sy < -Math.max(.3, v.y < 0 ? Math.min(vb, 1.5) : 0));
            return Status.BUSY;
        }
        static void stop(Minecraft c, Hands h) {
            for (var k : List.of(Hands.Key.VOORUIT, Hands.Key.ACHTERUIT, Hands.Key.LINKS, Hands.Key.RECHTS, Hands.Key.SPRINT, Hands.Key.SPRING, Hands.Key.SNEAK)) h.hold(c, k, false);
        }
        private static int lavaGap(net.minecraft.world.level.Level lvl, int x, int y, int z, BlockPos.MutableBlockPos mp) {
            for (int dy = 1; dy <= WorldMap.ABOVE_LAVA; dy++) {
                mp.set(x, y - dy, z);
                if (lvl.getFluidState(mp).is(net.minecraft.tags.FluidTags.LAVA)) return dy - 1;
                if (!lvl.getBlockState(mp).getCollisionShape(lvl, mp).isEmpty()) break;
            }
            return WorldMap.ABOVE_LAVA;
        }
        /** Tussenpunt van een route: niet afremmen, maar erlangs doorvliegen. */
        boolean through;
        /** Eerste lava of vuur op de lijn naar het doel (tot dist blokken ver), met een blok marge rond mijn lichaam. */
        static BlockPos hotAhead(Minecraft c, Vec3 toTarget, double dist) {
            double len = toTarget.length(); if (len < .5) return null;
            var dir = toTarget.scale(1 / len); var p = c.player.position(); var lvl = c.level;
            var mp = new BlockPos.MutableBlockPos();
            for (double t = .5; t <= Math.min(dist, len + 1); t += .5) {
                var q = p.add(dir.scale(t));
                int bx = (int) Math.floor(q.x), by = (int) Math.floor(q.y), bz = (int) Math.floor(q.z);
                for (int ox = -1; ox <= 1; ox++) for (int oy = -1; oy <= 2; oy++) for (int oz = -1; oz <= 1; oz++) {
                    mp.set(bx + ox, by + oy, bz + oz);
                    // Wat al naast me is, telt niet (anders kom ik nooit weg van een plek vlak boven lava): alleen wat vóór me ligt.
                    if (Vec3.atCenterOf(mp).distanceToSqr(p.add(0, .9, 0)) < 2.2 * 2.2) continue;
                    if (lvl.getFluidState(mp).is(net.minecraft.tags.FluidTags.LAVA)) return mp.immutable();
                    String id = World.id(lvl.getBlockState(mp));
                    if (id.endsWith(":fire") || id.endsWith("soul_fire")) return mp.immutable();
                }
                // Minder dan 5 blocks boven lava: niet. Een half block speling, want hij zweeft nooit precies op hoogte. Zat ik al
                // lager, dan mag het zolang het niet nog lager wordt (anders kom ik er nooit weg).
                if (t >= 2.2) {
                    int gap = lavaGap(lvl, bx, (int) Math.floor(q.y + .5), bz, mp);
                    if (gap < WorldMap.ABOVE_LAVA && gap < lavaGap(lvl, (int) Math.floor(p.x), (int) Math.floor(p.y + .5), (int) Math.floor(p.z), mp)) return new BlockPos(bx, by - gap - 1, bz);
                }
            }
            return null;
        }
    }

    /** Draag ik een helm met Respiration? Dan mag ik onder water werken. */
    static boolean underwater(String id) { return Set.of("minecraft:clay", "minecraft:kelp", "minecraft:sea_pickle").contains(id); }
    static boolean diver(Minecraft c) { return c.player != null && Stations.level(c.player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD), "minecraft:respiration") > 0; }
    /** Vliegen uitzetten om te staan, zoals jij: je vliegtoets (Meteor) of twee keer springen (creative). */
    static final class Land implements Task {
        private int t;
        public String titel() { return "Landen"; }
        /** Vaste grond vlak onder je (hooguit 1,5 blok vallen) en geen lava of vuur. */
        static boolean groundBelow(Minecraft c) {
            var p = c.player; var lvl = c.level;
            for (int d = 1; d <= 2; d++) {
                var q = BlockPos.containing(p.getX(), p.getY() - d + .4, p.getZ());
                var st = lvl.getBlockState(q);
                if (World.danger(st)) return false;
                if (!st.getCollisionShape(lvl, q).isEmpty()) return p.getY() - (q.getY() + 1) < 1.5;
            }
            return false;
        }
        /** Vaste, veilige vloer binnen zoveel blokken onder mij, voor de hele breedte van mijn lichaam en niet vlak naast lava. */
        static boolean floor(Minecraft c, int within) {
            var p = c.player; var l = c.level; boolean any = false;
            if (p.onGround()) return true;
            for (double[] o : new double[][] { { 0, 0 }, { -.3, -.3 }, { -.3, .3 }, { .3, -.3 }, { .3, .3 } }) {
                var q = BlockPos.containing(p.getX() + o[0], p.getY(), p.getZ() + o[1]);
                for (int d = 1; d <= 24; d++) {
                    var b = q.below(d); var st = l.getBlockState(b);
                    if (World.danger(st)) return false;
                    if (st.getCollisionShape(l, b).isEmpty()) continue;
                    if (o[0] == 0) { if (d > within + 1) return false; any = true;
                        for (var n : BlockPos.betweenClosed(b.offset(-1, 0, -1), b.offset(1, 2, 1))) if (World.lava(l.getBlockState(n))) return false; }
                    break;
                }
            }
            return any;
        }
        public Status tick(Minecraft c, Hands h) {
            if (!Fly.flying(c)) { h.hold(c, Hands.Key.SPRING, false); return Status.done(""); }
            // Vliegen gaat nooit uit zonder veilige grond vlak onder mij, welke taak het ook vraagt (gezien 24-12: uitgezet boven een
            // lavameer om naar een quartz-ader te lopen).
            if (t == 0 && !floor(c, 3)) return Status.fail("Hier land ik niet: geen veilige grond onder mij.");
            t++;
            String key = ClientMods.flightKey();
            if (key != null && ClientMods.flying(ClientMods.active())) {
                if (t == 1) Hands.pressRaw(c, key, true);
                if (t == 3) Hands.pressRaw(c, key, false);
            } else if (c.player.getAbilities().flying) {
                // Creative: sneaken tot je de grond raakt zet vliegen uit; anders twee keer springen.
                h.hold(c, Hands.Key.SNEAK, t < 15);
                if (t >= 15) h.hold(c, Hands.Key.SPRING, t == 16 || t == 20);
            }
            if (t > 40) { h.hold(c, Hands.Key.SNEAK, false); h.hold(c, Hands.Key.SPRING, false); return Status.fail("Vliegen ging niet uit."); }
            return Status.BUSY;
        }
    }

    /** De kortste vrije weg (door de lucht, desnoods door lava) naar land om op te staan. strict: alleen land met niets van lava of
     * vuur binnen 3 blokken; anders is dat de voorkeur en land vlak bij lava de noodoplossing. Leeg als er niets is. */
    static List<BlockPos> shore(Minecraft c, int radius, boolean strict) {
        var l = c.level; var me = c.player.blockPosition();
        java.util.function.Predicate<BlockPos> open = q -> l.getBlockState(q).getCollisionShape(l, q).isEmpty();
        var path = WorldMap.shore(new int[] { me.getX(), me.getY(), me.getZ() },
            a -> { var q = new BlockPos(a[0], a[1], a[2]); return World.has(l, q) && open.test(q) && open.test(q.above()) && (!strict || c.player.isInLava() || !World.lava(l.getBlockState(q))); },
            a -> { int g = landGrade(c, new BlockPos(a[0], a[1], a[2])); return strict && g == 1 ? 0 : g; }, radius, 40_000);
        if (path == null) return List.of();
        var out = new ArrayList<BlockPos>(); for (var a : path) out.add(new BlockPos(a[0], a[1], a[2]));
        return out;
    }
    /** 0 = hier kan ik niet staan, 1 = wel, maar met lava of vuur binnen 3 blokken, 2 = veilig. */
    static int landGrade(Minecraft c, BlockPos q) {
        var l = c.level; var under = l.getBlockState(q.below());
        if (under.getCollisionShape(l, q.below()).isEmpty() || World.danger(under) || World.danger(l.getBlockState(q)) || World.danger(l.getBlockState(q.above())) || !l.getFluidState(q.above()).isEmpty()) return 0; // ook niet op de bodem van water
        for (var n : BlockPos.betweenClosed(q.offset(-3, -2, -3), q.offset(3, 4, 3))) if (World.danger(l.getBlockState(n))) return 1;
        return 2;
    }
    /** Hang ik in de lucht zonder grond vlak onder mij, dan eerst vliegend naar het dichtstbijzijnde veilige land. Null als ik goed sta of er niets is. */
    static Task toGround(Minecraft c) {
        if (!Fly.flying(c) || c.player.onGround() || Land.floor(c, 3)) return null;
        var path = shore(c, 40, true); if (path.isEmpty()) return null;
        var at = path.getLast(); Log.d("VLIEGROUTE", "geen grond onder mij: eerst naar vaste grond bij " + at.toShortString());
        return FlyRoute.of(c, at, "Naar vaste grond");
    }
    /** Gaat naar een punt en kiest zelf: vliegen of lopen. */
    static Task travel(Minecraft c, BlockPos to, String title) { return new Go(to, title); }
    /** Naar een punt, zoals jij: vliegen als je al vliegt, als het ver is of veel hoger of lager ligt (en vliegen kan),
     * anders lopen. Vindt hij lopend geen pad, dan vliegt hij alsnog. */
    /** Ingangen uit het geheugen: plekken met "ingang" of "entrance" in de naam, per naam zonder volgnummer, op volgorde. */
    static Map<String, List<BlockPos>> chains(Minecraft c) {
        var m = Memory.current; var out = new TreeMap<String, List<BlockPos>>();
        if (m == null || c.level == null) return out;
        String dim = c.level.dimension().identifier().toString();
        var sorted = new TreeMap<String, Memory.Place>();
        for (var e : m.places().entrySet()) { String n = e.getKey().toLowerCase(Locale.ROOT); if ((n.contains("ingang") || n.contains("entrance")) && e.getValue().dim().equals(dim)) sorted.put(n, e.getValue()); }
        for (var e : sorted.entrySet()) {
            String key = e.getKey().replaceAll("\\s*\\d+$", "");
            out.computeIfAbsent(key, k -> new ArrayList<>()).add(new BlockPos(e.getValue().x(), e.getValue().y(), e.getValue().z()));
        }
        return out;
    }
    /** Eén stuk van een ingang: lukt het niet (gezien: op de trap van de hal tegen de muur), dan terug naar het vorige punt
     * en nog eens, preciezer (tot 3 keer). */
    static Task leg(BlockPos q, BlockPos prev, String title, double prec) {
        return new Task() {
            Task cur; int tries;
            public String titel() { return title; }
            public String doing() { return cur != null ? cur.doing() : title; }
            public void reset() { cur = null; }
            public Status tick(Minecraft c, Hands h) {
                if (cur == null) cur = Fly.to(c, q.getX(), q.getY(), q.getZ(), title).precise(tries == 0 ? prec : .08);
                var st = cur.tick(c, h);
                if (st.state() != State.MISLUKT) return st;
                if (++tries > 3) return st;
                Log.d("ROUTE", title + ": vast, terug en opnieuw (" + tries + ")");
                var back = prev != null ? Fly.to(c, prev.getX(), prev.getY(), prev.getZ(), title + " (terug)").precise(.1) : null;
                var again = (Task) new Later(title, () -> Fly.to(Minecraft.getInstance(), q.getX(), q.getY(), q.getZ(), title).precise(.08));
                // Het eerste punt recht aanvliegen kan tegen een muur eindigen (24-12, na het inloggen in de xp farm): dan een berekende route.
                var round = prev == null ? FlyRoute.of(c, q, title + " (eromheen)") : null;
                cur = back != null ? new Seq(new ArrayList<>(List.of(back, again))) : round != null ? new Seq(new ArrayList<>(List.of(new Optional(round, title), again))) : again;
                return Status.BUSY;
            }
        };
    }
    /** Naar binnen of naar buiten via een ingang, of null als er geen past. Eerst naar buiten (uit de hal), dan pas
     * ergens anders naar binnen (gezien: van de villager hall naar de farm vloog hij recht tegen de muur van de hal). */
    static Task chainFor(Minecraft c, BlockPos from, BlockPos to) { return chainFor(c, from, to, null); }
    /** Binnen bij deze ingang? Dichtbij, en is het een ruimte met een dak: dan alleen als ik daar ook onder zit (gezien 25-12:
     * korte vluchten bij de basis gingen steeds door de handelshal eronder). */
    static boolean inside(double dist, int dy, boolean roofed, boolean openSky) { return dist < 40 && (!roofed || dy <= 12 && !openSky); }
    private static boolean inside(Minecraft c, BlockPos q, BlockPos last) {
        boolean roofed = World.has(c.level, last) && !c.level.canSeeSky(last.above());
        return inside(Math.sqrt(q.distSqr(last)), Math.abs(q.getY() - last.getY()), roofed, World.has(c.level, q) && c.level.canSeeSky(q.above()));
    }
    static Task chainFor(Minecraft c, BlockPos from, BlockPos to, String skip) {
        var all = chains(c);
        for (var e : all.entrySet()) {
            var pts = e.getValue(); if (pts.isEmpty() || e.getKey().equals(skip)) continue;
            var last = pts.getLast();
            boolean fromIn = inside(c, from, last), toIn = inside(c, to, last);
            if (fromIn && !toIn) { // naar buiten: dezelfde punten andersom, vanaf het dichtstbijzijnde punt
                int k = 0; double bd = Double.MAX_VALUE;
                for (int i = 0; i < pts.size(); i++) { double d = pts.get(i).distSqr(from); if (d < bd) { bd = d; k = i; } }
                var tasks = new ArrayList<Task>();
                var rev = new ArrayList<>(pts.subList(0, k + 1)); java.util.Collections.reverse(rev);
                for (int qi = 0; qi < rev.size(); qi++) { var q = rev.get(qi); var prev = qi > 0 ? rev.get(qi - 1) : null; tasks.add(leg(q, prev, "Naar buiten: " + e.getKey(), .2)); }
                String key = e.getKey();
                tasks.add(new Later("Verder", () -> { var mc = Minecraft.getInstance(); var nx = chainFor(mc, mc.player.blockPosition(), to, key); if (nx != null) return nx; var g = new Go(to, null); g.noChain = true; return g; }));
                Log.d("ROUTE", "naar buiten via " + e.getKey() + " vanaf punt " + (k + 1));
                return new Seq(tasks);
            }
        }
        for (var e : all.entrySet()) {
            var pts = e.getValue(); if (pts.isEmpty() || e.getKey().equals(skip)) continue;
            var last = pts.getLast();
            boolean fromIn = inside(c, from, last), toIn = inside(c, to, last);
            if (fromIn && toIn && to.distSqr(last) < 4 * 4 && from.distSqr(to) > 2 * 2) {
                // Al binnen, maar nog niet op het eindpunt (bv. bij de tafel in de farm): vanaf het dichtstbijzijnde punt verder.
                int k = 0; double bd = Double.MAX_VALUE;
                for (int i = 0; i < pts.size(); i++) { double d = pts.get(i).distSqr(from); if (d < bd) { bd = d; k = i; } }
                var tasks = new ArrayList<Task>();
                for (int qi = k; qi < pts.size(); qi++) { var q = pts.get(qi); var prev = qi > k ? pts.get(qi - 1) : null; tasks.add(leg(q, prev, "Verder: " + e.getKey(), .15)); }
                var g2 = new Go(to, null); g2.noChain = true; tasks.add(g2);
                Log.d("ROUTE", "verder via " + e.getKey() + " vanaf punt " + (k + 1));
                return new Seq(tasks);
            }
            if (toIn && !fromIn) { // naar binnen
                var tasks = new ArrayList<Task>();
                var g = new Go(pts.getFirst(), e.getKey()); g.noChain = true; tasks.add(g);
                for (int qi = 0; qi < pts.size(); qi++) { var q = pts.get(qi); var prev = qi > 0 ? pts.get(qi - 1) : null; tasks.add(leg(q, prev, "Naar binnen: " + e.getKey(), .15)); }
                var g2 = new Go(to, null); g2.noChain = true; tasks.add(g2);
                Log.d("ROUTE", "naar binnen via " + e.getKey() + " (" + pts.size() + " punten)");
                return new Seq(tasks);
            }
        }
        return null;
    }
    static final class Go implements Task {
        final BlockPos to; final String title; private Task inner; private boolean flew, triedRoute; boolean byRoute;
        Go(BlockPos to, String title) { this.to = to; this.title = title; }
        /** Naar een plek waar je zelf altijd via een vaste weg komt (kisten in je basis): jouw route heeft voorrang, ook als hij kan vliegen. */
        Go(BlockPos to, String title, boolean byRoute) { this(to, title); this.byRoute = byRoute; }
        public String titel() { return inner != null ? inner.titel() : (title != null ? "Naar " + title : "Naar " + to.toShortString()); }
        public String doing() { return inner == null ? "route kiezen" : goingOut ? inner.titel() + " · " + inner.doing() : (inner instanceof Fly ? "vliegen" : inner instanceof Follow ? "jouw route volgen" : "lopen") + " naar " + to.toShortString(); }
        public void reset() { if (inner != null) inner.reset(); }
        /** Vastgelopen onderweg: twee keer een heel nieuwe route vanaf hier, en niet weer dezelfde opgenomen weg. */
        @Override public boolean unstick(String why) {
            if (inner == null || reroutes >= 2) return false;
            reroutes++; inner = null; goingOut = false; triedOut = false; triedRoute = true; Log.d("LOPEN", "vast onderweg naar " + to.toShortString() + ": nieuwe route (" + reroutes + ")"); return true;
        }
        private int reroutes;
        boolean noChain; private boolean triedOut, goingOut;
        /** De dichtstbijzijnde plek met open lucht waar ik heen kan lopen, als ik in de overworld onder een laag dak sta. */
        static BlockPos outside(Minecraft c, BlockPos to) {
            var l = c.level; var me = c.player.blockPosition();
            if (!l.dimension().identifier().toString().equals("minecraft:overworld") || me.getY() < 55 || l.canSeeSky(me.above()) || me.distSqr(to) < 12 * 12) return null;
            boolean roof = false;
            for (int k = 2; k <= 8 && !roof; k++) roof = !l.getBlockState(me.above(k)).getCollisionShape(l, me.above(k)).isEmpty();
            if (!roof) return null;
            return toSky(c, World.feet(c), World.feet(c)); // de dichtstbijzijnde, niet die richting het doel (25-12: 193 stappen onder de bomen door)
        }
        /** Sta ik onder een natuurlijk bladerdak? Daar mag ik recht doorheen (timon 23-12: bladeren weghalen mag, alleen natuurlijke). */
        static boolean canopy(Minecraft c, BlockPos to) {
            var l = c.level; var me = c.player.blockPosition();
            if (!l.dimension().equals(net.minecraft.world.level.Level.OVERWORLD) || l.canSeeSky(me.above()) || me.distSqr(to) < 12 * 12) return false;
            for (int k = 2; k <= 32; k++) {
                var st = l.getBlockState(me.above(k)); if (st.getCollisionShape(l, me.above(k)).isEmpty()) continue;
                return st.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock && !st.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT);
            }
            return false;
        }
        /** Vanaf hier lopend naar de eerste plek met open lucht (null: niet gevonden). */
        static BlockPos toSky(Minecraft c, Pathfinder.Node from, Pathfinder.Node to) {
            var l = c.level;
            var r = Pathfinder.find(new World(l), from, n -> l.canSeeSky(new BlockPos(n.x(), n.y() + 1, n.z())), to, 6000);
            if (!r.complete() || r.path().isEmpty()) return null;
            var n = r.path().getLast(); return new BlockPos(n.x(), n.y(), n.z());
        }
        public Status tick(Minecraft c, Hands h) {
            if (inner == null) {
                var feet = c.player.blockPosition();
                // Een ingang die je onthield ("farm ingang", "farm ingang 2", "hal ingang 1" ...): precies langs die punten
                // naar binnen, en andersom weer naar buiten (gezien: de villager hall en de xp farm zijn alleen zo te bereiken).
                // Diep onder de grond (in mijn eigen gang): eerst naar boven, vóór elke andere route (24-12: "ga naar" lukte niet vanaf y 28).
                if (!triedOut && System.currentTimeMillis() > stayDownUntil && DigOut.first(feet, to) && DigOut.deep(c) && !DigOut.hopeless(feet)) {
                    triedOut = true; Log.d("UITGANG", "diep onder de grond: eerst naar boven"); inner = new Optional(DigOut.toSurface(), "Naar boven"); goingOut = true; return Status.BUSY;
                }
                if (!noChain) { noChain = true; var ch = chainFor(c, feet, to); if (ch != null) { inner = ch; return Status.BUSY; } }
                // Eerst: heb jij hier ooit een weg gelopen of gevlogen? Dan die volgen.
                if (!triedRoute) {
                    triedRoute = true;
                    String dim = c.level.dimension().identifier().toString();
                    var path = Routes.current().find(dim, new int[] { feet.getX(), feet.getY(), feet.getZ() }, new int[] { to.getX(), to.getY(), to.getZ() });
                    double straight = Math.sqrt(to.distSqr(feet));
                    if (path != null && useRoute(straight, path.size(), Fly.canFly(c) && !byRoute)) { inner = new Follow(Routes.thin(path), title); return Status.BUSY; }
                }
                flew = Terrain.preferFly(Math.sqrt(to.distSqr(feet)), to.getY() - feet.getY(), Fly.canFly(c), Fly.flying(c));
                // Onder een dak (gezien: in het huisje na het slapen, hij vloog tegen het plafond): eerst door de deur naar buiten.
                if (flew && !triedOut) {
                    triedOut = true;
                    var out = outside(c, to);
                    if ((out == null || out.distSqr(feet) > 10 * 10) && canopy(c, to) && !DigOut.hopeless(feet)) {
                        Log.d("LOPEN", "bladerdak boven mij: recht omhoog erdoorheen, dan vliegen"); inner = new Optional(DigOut.toSurface(), "Door de bladeren omhoog"); goingOut = true; return Status.BUSY;
                    }
                    // Diep onder de grond en het doel ligt boven: door de grot terugvliegen liep dood (24-12), dus zelf recht naar boven.
                    if (out == null && DigOut.first(feet, to) && DigOut.deep(c) && !DigOut.hopeless(feet)) {
                        Log.d("UITGANG", "diep onder de grond: eerst naar boven"); inner = new Optional(DigOut.toSurface(), "Naar boven"); goingOut = true; return Status.BUSY;
                    }
                    if (out != null) { Log.d("LOPEN", "dak boven mij: eerst naar buiten bij " + out.toShortString()); inner = new Optional(new Walk(out, .8, "buiten"), "Naar buiten"); goingOut = true; return Status.BUSY; }
                }
                inner = flew ? FlyRoute.of(c, to, "Vlieg naar " + (title != null ? title : to.toShortString()))
                    : new Walk(to, 1.2, title);
            }
            var s = inner.tick(c, h);
            if (goingOut && s.state() != State.BEZIG) { goingOut = false; inner = null; return Status.BUSY; }
            // Jouw route gevolgd: het laatste stukje naar het precieze doel, of bij vastlopen op de gewone manier.
            if (inner instanceof Follow && s.state() != State.BEZIG) { inner = null; return Status.BUSY; }
            if (s.state() == State.MISLUKT && !flew && Fly.canFly(c)) {
                Walk.stop(c, h); flew = true;
                inner = FlyRoute.of(c, to, "Vlieg naar " + (title != null ? title : to.toShortString()));
                return Status.BUSY;
            }
            return s;
        }
    }
    /** Vliegen met een route die vooraf op de kaart (WorldMap) is gepland: om plafonds, bomen en lava heen in plaats van
     * rechtdoor ertegenaan. Is de rechte lijn vrij, dan gewoon rechtdoor. Mislukt een stuk, dan opnieuw plannen (3 keer). */
    static final class FlyRoute implements Task {
        final BlockPos to; final String title; private java.util.concurrent.CompletableFuture<List<BlockPos>> planning;
        private List<BlockPos> legs; private int leg, replans; private Fly fly; private long planT;
        private FlyRoute(BlockPos to, String title) { this.to = to; this.title = title; }
        static Task of(Minecraft c, BlockPos to, String title) {
            String dim = c.level.dimension().identifier().toString();
            var from = c.player.blockPosition();
            if (WorldMap.clear(dim, from, to) && bodyFree(c, Vec3.atBottomCenterOf(to), 24) && !kruist(c, Vec3.atBottomCenterOf(to))) { var d = new FlyRoute(to, title); d.legs = List.of(to); return d; }
            var near = near(c, to);
            if (near == null && from.distSqr(to) < 12 * 12 && bodyFree(c, Vec3.atBottomCenterOf(to), 12)) { var f = Fly.to(c, to.getX(), to.getY(), to.getZ(), title); f.raw = true; return f; }
            var r = new FlyRoute(to, title);
            if (near != null) { r.legs = near; r.exact = true; Log.d("VLIEGROUTE", "blok voor blok: " + near.size() + " stukken naar " + to.toShortString()); }
            return r;
        }
        /** Gaat de rechte lijn van hier naar to langs een plek waar ik net vastliep? */
        static boolean kruist(Minecraft c, Vec3 to) {
            var p = c.player.position();
            return Muur.kruist(c.level.dimension().identifier().toString(), new double[] { p.x - .5, p.y, p.z - .5 }, new double[] { to.x - .5, to.y, to.z - .5 });
        }
        private int beurt = Muur.beurt();
        private static int clearUp(Minecraft c, BlockPos me) {
            int n = 0; var l = c.level;
            while (n < 14 && l.getBlockState(me.above(n + 2)).getCollisionShape(l, me.above(n + 2)).isEmpty() && l.getFluidState(me.above(n + 2)).isEmpty()) n++;
            return n;
        }
        private boolean exact; double precision = .6;
        FlyRoute precise(double p) { precision = p; return this; }
        /** Binnen 24 blocks: een route over de echte blokken (de wereld is hier geladen), om bomen, muren en water heen. */
        static List<BlockPos> near(Minecraft c, BlockPos to) {
            var r = nearTo(c, to); if (r != null) return r;
            // Het doel zelf is half dicht (slab, trapdoor, rand van een blok): naar het vrije vakje ernaast, en het laatste stukje recht.
            var l = c.level; if (!World.has(l, to) || Unstuck.free(c, to)) return null;
            BlockPos best = null; double bd = 1e9;
            for (var q : BlockPos.betweenClosed(to.offset(-2, -1, -2), to.offset(2, 2, 2))) { double d = q.distSqr(to); if (d < bd && Unstuck.free(c, q)) { bd = d; best = q.immutable(); } }
            if (best == null || (r = nearTo(c, best)) == null) return null;
            var p = c.player;
            if (l.noCollision(p, p.getBoundingBox().deflate(.03).move(Vec3.atBottomCenterOf(to).subtract(p.position())))) r.add(to);
            return r;
        }
        private static List<BlockPos> nearTo(Minecraft c, BlockPos to) {
            var l = c.level; var me = c.player.blockPosition();
            if (me.distSqr(to) > 24 * 24 || me.equals(to) || !World.has(l, to)) return null;
            String dim = l.dimension().identifier().toString(); var w = new World(l);
            var r = WorldMap.near(new int[] { me.getX(), me.getY(), me.getZ() }, new int[] { to.getX(), to.getY(), to.getZ() }, p -> {
                var q = new BlockPos(p[0], p[1], p[2]);
                return w.loaded(p[0], p[1], p[2]) && l.getBlockState(q).getCollisionShape(l, q).isEmpty() && l.getBlockState(q.above()).getCollisionShape(l, q.above()).isEmpty() && !WorldMap.hot(dim, p[0], p[1], p[2])
                    && !tallBelow(l, q); // boven een fence of wall steekt nog een half blok uit
            }, p -> (w.water(p[0], p[1], p[2]) || w.water(p[0], p[1] + 1, p[2]) ? 4 : 0) + Muur.extra(dim, p[0], p[1], p[2]), 15_000, true);
            if (r == null || r.isEmpty()) return null;
            var out = new ArrayList<BlockPos>();
            if (Math.hypot(c.player.getX() - me.getX() - .5, c.player.getZ() - me.getZ() - .5) > .15 && l.getBlockState(me).getCollisionShape(l, me).isEmpty()) out.add(me); // eerst midden in mijn eigen blok
            for (var p : r) out.add(new BlockPos(p[0], p[1], p[2]));
            return out;
        }
        private static boolean tallBelow(net.minecraft.world.level.Level l, BlockPos q) {
            var s = l.getBlockState(q.below()).getCollisionShape(l, q.below()); return !s.isEmpty() && World.tall(s.max(net.minecraft.core.Direction.Axis.Y));
        }
        /** Proefvlucht: past mijn echte hitbox op elke halve stap tussen hier en daar (tot max blocks ver), op de echte vormen van de blokken? */
        static boolean bodyFree(Minecraft c, Vec3 to, double max) {
            var p = c.player; var d = to.subtract(p.position()); double len = d.length(); if (len < 1) return true;
            var u = d.scale(1 / len); var box = p.getBoundingBox().deflate(.03);
            for (double t = .25; t <= Math.min(max, len - .8); t += .25) {
                var q = p.position().add(u.scale(t));
                if (!World.has(c.level, BlockPos.containing(q))) return true;
                if (!c.level.noCollision(p, box.move(u.scale(t)))) return false;
            }
            return true;
        }
        private final Whereabouts where = new Whereabouts(); private Vec3 legFrom; private BlockPos legOf;
        private int check, bumps; private Vec3 replanAt;
        /** De rest van de route, al uitgerekend terwijl ik nog vlieg; nextFrom = null: vanaf waar ik was (hele route nieuw). */
        private java.util.concurrent.CompletableFuture<List<BlockPos>> next; private BlockPos nextFrom; private long nextT;
        private java.util.concurrent.CompletableFuture<List<BlockPos>> planFrom(Minecraft c, BlockPos from) {
            String dim = c.level.dimension().identifier().toString();
            int minY = c.level.getMinY() + 1, maxY = dim.endsWith("the_nether") && from.getY() < 128 ? 125 : c.level.getMaxY() - 1;
            return java.util.concurrent.CompletableFuture.supplyAsync(() -> WorldMap.plan(dim, from, to, 150_000, minY, maxY));
        }
        /** Eén vloeiende vlucht: tijdens het vliegen vooruit plannen en tussenpunten overslaan zodra het volgende punt vrij in zicht is. */
        private void smooth(Minecraft c) {
            if (exact || !Fly.flying(c)) return;
            String dim = c.level.dimension().identifier().toString(); var me = c.player.blockPosition();
            if (next != null && next.isDone()) {
                List<BlockPos> n = null; try { n = next.get(); } catch (Exception ignored) {}
                next = null;
                if (n != null && !n.isEmpty()) {
                    if (nextFrom == null) { if (WorldMap.clear(dim, me, n.getFirst(), false)) { legs = new ArrayList<>(n); leg = 0; fly = null; Log.d("VLIEGROUTE", "verderop zit iets in de weg: tijdens het vliegen omgelegd (" + n.size() + " stukken)"); } }
                    else if (legs.getLast().equals(nextFrom)) { var all = new ArrayList<>(legs); all.addAll(n); legs = all; fly = null; }
                }
            }
            if (++check % 4 != 0) return;
            while (leg < legs.size() - 1 && WorldMap.clear(dim, me, legs.get(leg + 1), true) && bodyFree(c, Vec3.atBottomCenterOf(legs.get(leg + 1)), 24) && !kruist(c, Vec3.atBottomCenterOf(legs.get(leg + 1)))) { leg++; fly = null; }
            if (next != null || System.currentTimeMillis() - nextT < 400) return;
            nextT = System.currentTimeMillis();
            if (!legs.getLast().equals(to) && leg >= legs.size() - 2) { nextFrom = legs.getLast(); next = planFrom(c, nextFrom); return; }
            // De hele rest van de route opnieuw nakijken op de kaart, die onderweg steeds meer weet. Zit er ergens iets in de weg,
            // dan alvast een andere route, op een eigen thread.
            nextFrom = null; final var rest = List.copyOf(legs.subList(leg, legs.size()));
            int minY = c.level.getMinY() + 1, maxY = dim.endsWith("the_nether") && me.getY() < 128 ? 125 : c.level.getMaxY() - 1;
            next = java.util.concurrent.CompletableFuture.supplyAsync(() -> WorldMap.allClear(dim, me, rest) ? null : WorldMap.plan(dim, me, to, 150_000, minY, maxY));
        }
        public String titel() { return title; }
        public String doing() { return planning != null ? "route plannen" : fly != null ? "vliegen (stuk " + (leg + 1) + "/" + (legs == null ? 1 : legs.size()) + ")" : ""; }
        public void reset() { fly = null; }
        private static Vec3 blockedAt; private static long blockedT; private static int blocked;
        /** Een plek dichtbij waar ik in één rechte lijn veilig heen kan, minstens zo ver van hier; liefst hoger en met meer ruimte. */
        static BlockPos clearOf(Minecraft c, int least) { var q = clearOf(c, least, 10, 2); return q != null || least > 4 ? q : clearOf(c, least, 4, 1); }
        private static BlockPos clearOf(Minecraft c, int least, int far, int step) {
            var l = c.level; var p = c.player.position(); var me = c.player.blockPosition(); BlockPos best = null; double bs = -1e9;
            for (int dy = 12; dy >= -3; dy--) for (int dx = -far; dx <= far; dx += step) for (int dz = -far; dz <= far; dz += step) {
                double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (dist < least || dist > 14) continue;
                double sc = dy * 1.5 - Math.hypot(dx, dz) * .4; if (sc <= bs) continue;
                var q = me.offset(dx, dy, dz);
                if (!World.has(l, q) || !Unstuck.free(c, q) || Resources.Dig.hotNear(l, q, 3)) continue;
                var to = Vec3.atBottomCenterOf(q);
                if (!bodyFree(c, to, 16) || Fly.hotAhead(c, to.subtract(p), 16) != null) continue;
                bs = sc; best = q;
            }
            return best;
        }
        private void plan(Minecraft c) {
            planT = System.currentTimeMillis(); next = null;
            planning = planFrom(c, c.player.blockPosition());
        }
        /** Boven of onder het bedrock-dak van de nether: daar is geen weg tussen, alleen via een ander portaal. */
        static boolean acrossRoof(String dim, int y0, int y1) { return dim.endsWith("the_nether") && y0 < 127 != y1 < 127; }
        private int noRoute;
        /** Zit ik in een gat of holte: eerst naar buiten (zo nodig hakkend), dan opnieuw plannen. Hooguit 2 keer per vlucht. */
        private DigOut out; private int outs;
        /** Waar het zoeken naar een vrije weg het laatst mislukte, ook in een eerdere vlucht. */
        private static BlockPos lostAt; private static long lostT; private static int lost;
        static int lostCount(int n, double dist, long ago) { return dist > 6 || ago > 120_000 ? 1 : n + 1; }
        /** Geen weg. Drie keer op dezelfde plek: niet nog eens hetzelfde proberen, maar helemaal naar boven hakken (25-12: 100 s vast in zijn
         * eigen steengroeve, want na een mislukte uitgang mocht hij het een minuut niet opnieuw proberen). */
        private Status noWay(Minecraft c, Hands h) {
            Fly.stop(c, h); var me = c.player.blockPosition(); long now = System.currentTimeMillis();
            lost = lostCount(lost, lostAt == null ? 1e9 : Math.sqrt(lostAt.distSqr(me)), now - lostT); lostAt = me; lostT = now;
            // Onder de grond meteen naar boven (27-12: twee keer "geen vrije weg naar base1" uit de mijn; zelf 50 omhoog werkte wel).
            boolean under = c.level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD) && !c.level.canSeeSky(me.above()) && DigOut.deep(c);
            if (lost == 3 || lost == 6 || under && lost == 1) {
                Log.d("UITGANG", lost + " keer geen vrije weg vanaf " + me.toShortString() + ": nu eerst uit het gat");
                DigOut.retry(); out = c.level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD) && !c.level.canSeeSky(me.above()) ? DigOut.toSurface() : new DigOut();
                legs = null; fly = null; next = null; planning = null; bumps = 0; replans = 0; noRoute = 0; return Status.BUSY;
            }
            return Status.fail("Ik vind geen vrije weg naar " + to.toShortString() + ".");
        }
        private boolean digOut(Minecraft c, Hands h) {
            if (outs >= 2 || DigOut.hopeless(c.player.blockPosition())) return false;
            outs++; out = DigOut.first(c.player.blockPosition(), to) ? DigOut.best(c) : new DigOut(); Fly.stop(c, h); legs = null; fly = null; next = null; planning = null; bumps = 0; replans = 0; noRoute = 0;
            Log.d("UITGANG", "geen vrije weg naar " + to.toShortString() + ": eerst uit het gat"); return true;
        }
        public Status tick(Minecraft c, Hands h) {
            if (out != null) {
                var s = out.tick(c, h);
                if (s.state() == State.BEZIG) return Status.BUSY;
                out = null; Fly.stop(c, h); legs = null; legOf = null; replanAt = null; return Status.BUSY;
            }
            if (beurt != Muur.beurt()) { beurt = Muur.beurt(); Fly.stop(c, h); legs = null; planning = null; next = null; fly = null; legOf = null; replanAt = null; bumps = 0; replans = 0; noRoute = 0; }
            Muur.reis(to.getX() + .5, to.getY(), to.getZ() + .5, System.currentTimeMillis());
            if (acrossRoof(c.level.dimension().identifier().toString(), c.player.getBlockY(), to.getY())) {
                Fly.stop(c, h);
                return Status.fail("Ik kan niet naar " + to.toShortString() + ": dat ligt aan de andere kant van het bedrock-dak van de nether. Daar kom je alleen door een ander portaal.");
            }
            if (legs == null && planning == null) {
                var near = replans < 2 ? near(c, to) : null; exact = near != null;
                if (near != null) { legs = near; leg = 0; fly = null; } else plan(c);
            }
            if (planning != null) {
                if (!planning.isDone()) {
                    Walk.stop(c, h);
                    if (System.currentTimeMillis() - planT > (Muur.lastig() ? WorldMap.PLAN_LANG_MS + 300 : 1000)) { planning.cancel(true); planning = java.util.concurrent.CompletableFuture.completedFuture(null); Log.d("VLIEGROUTE", "plannen duurde te lang"); }
                    return Status.BUSY;
                }
                List<BlockPos> r = null; try { r = planning.get(); } catch (Exception ignored) {}
                planning = null;
                leg = 0; fly = null;
                Log.d("VLIEGROUTE", (r == null ? "geen route op de kaart" : r.size() + " stukken") + " naar " + to.toShortString() + " in " + (System.currentTimeMillis() - planT) + " ms");
                if (r != null) legs = r;
                else {
                    // Geen route: nooit blind rechtdoor (gezien 24-12: 23 s tegen het plafond van de nether). Alleen recht als dat vrij is.
                    var me = c.player.blockPosition(); String dim = c.level.dimension().identifier().toString(); var l = c.level;
                    if (WorldMap.clear(dim, me, to, false) && bodyFree(c, Vec3.atBottomCenterOf(to), 64)) legs = List.of(to);
                    // Open lucht boven mij: eerst hoger, daar is de route kort (25-12: vanaf de grond duurde het plannen steeds te lang).
                    else if (openUp(c) && clearUp(c, me) > 4 && noRoute < 3) { noRoute++; legs = List.of(me.above(clearUp(c, me))); }
                    else if (digOut(c, h)) return Status.BUSY;
                    else if (++noRoute > 2) return noWay(c, h);
                    else {
                        // Eerst een andere hoogte en vandaar opnieuw zoeken.
                        int up = Math.min(12, clearUp(c, me)), down = 0;
                        while (down < 6 && l.getBlockState(me.below(down + 1)).getCollisionShape(l, me.below(down + 1)).isEmpty() && l.getFluidState(me.below(down + 1)).isEmpty()) down++;
                        if (up > 2) legs = List.of(me.above(up));
                        else if (down > 1 && down < 6 && !World.hot(l, me.below(down))) legs = List.of(me.below(down));
                        else return noWay(c, h);
                    }
                }
            }
            if (leg >= legs.size()) return Status.done("");
            // Klopt mijn echte plek nog met de route? Teruggezet of ver van de lijn: meteen opnieuw vanaf hier.
            var here = c.player.position(); boolean jump = where.moved(c);
            if (legFrom == null || legOf != legs.get(leg)) { legFrom = here; legOf = legs.get(leg); }
            double off = offLine(here, legFrom, Vec3.atBottomCenterOf(legOf));
            if (Fly.flying(c) && (jump || off > 3 && !WorldMap.clear(c.level.dimension().identifier().toString(), c.player.blockPosition(), legOf, false))) {
                Log.d("VLIEGROUTE", (jump ? "ineens verplaatst naar " : "van de lijn af (" + Math.round(off) + " blokken) bij ") + c.player.blockPosition().toShortString() + ": nieuwe route");
                Fly.stop(c, h); legs = null; fly = null; next = null; legOf = null; return Status.BUSY;
            }
            smooth(c);
            var wp = legs.get(leg);
            // Elke paar tikken eerst uitproberen wat eraan komt, met mijn hitbox op de echte blokken. Past het niet of bots ik,
            // dan meteen een andere route in plaats van ertegenaan te blijven vliegen (gezien 24-12: een boom in de nether).
            if (Fly.flying(c) && c.player.position().distanceTo(Vec3.atBottomCenterOf(wp)) > 1.5) {
                if (c.player.horizontalCollision) bumps++; else if (bumps > 0) bumps--;
                boolean hit = bumps > 4 || !exact && check % 4 == 0 && !bodyFree(c, Vec3.atBottomCenterOf(wp), 8);
                if (hit && (replanAt == null || c.player.position().distanceTo(replanAt) > 3 || bumps > 4)) {
                    if (replanAt != null && c.player.position().distanceTo(replanAt) < 3) replans++; else replans = 0;
                    if (replans > 2 && digOut(c, h)) return Status.BUSY;
                    if (replans > 5) { Fly.stop(c, h); return Status.fail("Ik kom er niet door; er zit iets in de weg bij " + c.player.blockPosition().toShortString() + "."); }
                    Log.d("VLIEGROUTE", (bumps > 4 ? "gebotst" : "blok in de weg") + " bij " + c.player.blockPosition().toShortString() + ": nieuwe route");
                    Fly.stop(c, h); replanAt = c.player.position(); bumps = 0; legs = null; fly = null; return Status.BUSY;
                }
            }
            if (fly == null) { fly = Fly.to(c, wp.getX(), wp.getY(), wp.getZ(), title).precise(leg == legs.size() - 1 ? precision : exact ? .2 : .6); fly.raw = true; fly.deel = true; }
            boolean last = leg == legs.size() - 1;
            var me = c.player.position();
            // Alleen voor een scherpe bocht afremmen; anders op volle vaart langs het punt.
            if (!last && !exact) {
                var in = Vec3.atBottomCenterOf(wp).subtract(me); var out = Vec3.atLowerCornerOf(legs.get(leg + 1).subtract(wp));
                fly.through = in.x * out.x + in.z * out.z > .8 * Math.hypot(in.x, in.z) * Math.hypot(out.x, out.z);
            }
            // Tussenpunten hoeven niet precies: binnen 1,5 blok is goed genoeg, dan meteen door.
            double pass = fly.through ? Math.max(1.5, c.player.getDeltaMovement().length() * 1.5) : 1.5;
            // Een bocht alleen afsnijden als het volgende stuk van hier af echt vrij is voor mijn hele hitbox.
            if (!last && !exact && me.distanceToSqr(Vec3.atBottomCenterOf(wp)) < pass * pass && bodyFree(c, Vec3.atBottomCenterOf(legs.get(leg + 1)), 24)) { leg++; fly = null; return Status.BUSY; }
            var s = fly.tick(c, h);
            if (s.state() == State.BEZIG) return s;
            fly = null;
            if (s.state() == State.MISLUKT) {
                if (replanAt != null && me.distanceTo(replanAt) > 8) replans = 0; // ondertussen vooruitgekomen
                replanAt = me;
                // Twee keer op dezelfde plek tegengehouden door lava of vuur: niet steeds dezelfde route proberen (gezien 24-12: 2 minuten
                // stil naast een lavaplek in de nether), maar eerst naar een vrije plek hoger of verder ervandaan en daar opnieuw plannen.
                if (s.info().startsWith("Lava of vuur")) {
                    long now = System.currentTimeMillis();
                    if (blockedAt == null || me.distanceTo(blockedAt) > 6 || now - blockedT > 60_000) blocked = 0;
                    blockedAt = me; blockedT = now;
                    if (++blocked >= 2 && blocked <= 8) {
                        var away = clearOf(c, 1 + blocked);
                        if (away != null) { Log.d("VLIEGROUTE", "tegengehouden door lava of vuur bij " + c.player.blockPosition().toShortString() + ": eerst naar " + away.toShortString()); legs = List.of(away); leg = 0; exact = false; return Status.BUSY; }
                    }
                }
                if (++replans > 3) { if (digOut(c, h)) return Status.BUSY; return s; }
                Log.d("VLIEGROUTE", "stuk " + (leg + 1) + " lukte niet (" + s.info() + "), opnieuw plannen");
                legs = null; return Status.BUSY;
            }
            leg++;
            // De route kwam maar een deel van de weg (tijd op): vanaf hier verder plannen.
            if (last && !wp.equals(to)) { legs = null; return Status.BUSY; }
            return last ? s : Status.BUSY;
        }
    }
    /** Volgt jouw route langs waypoints, zoals jij liep of vloog: sturen, sprinten, springen bij een trede of muur,
     * vliegen waar jij vloog (vliegen gaat zelf aan als dat moet). */
    /** Jouw route volgen of rechtstreeks? Kan hij vliegen, dan alleen voor verre doelen en als je route niet veel omweg is
     * (anders vliegt hij al jouw heen-en-weer-bewegingen na). Lopend mag de route langer zijn: die gaat om obstakels heen. */
    static boolean useRoute(double straight, int pathLen, boolean canFly) {
        if (straight <= 6) return false;
        if (canFly) return straight > 48 && pathLen <= straight * 1.6 + 16;
        return pathLen < straight * 4 + 20;
    }
    /** Welk punt van de route nu het doel is: vanaf i het dichtstbijzijnde van de volgende 10 (nooit terug), en daarna
     * door naar het volgende punt zolang je al dichtbij bent. Zo vliegt hij niet heen en weer om elk punt precies te raken. */
    static int pursue(List<int[]> pts, int i, double x, double y, double z, double near) {
        int best = i; double bd = Double.MAX_VALUE;
        for (int j = i; j < Math.min(pts.size(), i + 10); j++) {
            var w = pts.get(j); double d = Math.hypot(Math.hypot(w[0] + .5 - x, w[2] + .5 - z), w[1] - y);
            if (d <= bd) { bd = d; best = j; }
        }
        while (best < pts.size() - 1) {
            var w = pts.get(best);
            if (Math.hypot(Math.hypot(w[0] + .5 - x, w[2] + .5 - z), w[1] - y) >= near) break;
            best++;
        }
        return best;
    }
    static final class Follow implements Task {
        private final int beurt = Muur.beurt(); private final List<int[]> points; private final String title; private int i, stuck, bumps, bestAt = -1; private double best; private Fly enable;
        Follow(List<int[]> points, String title) { this.points = points; this.title = title; }
        public String titel() { return "Jouw route naar " + (title != null ? title : "het doel") + " (" + Math.min(i + 1, points.size()) + "/" + points.size() + ")"; }
        public void reset() { stuck = 0; bestAt = -1; }
        public Status tick(Minecraft c, Hands h) {
            var p = c.player;
            if (i >= points.size()) { Fly.stop(c, h); return Status.done(""); }
            i = pursue(points, i, p.getX(), p.getY(), p.getZ(), Fly.flying(c) ? 3.5 : 1.2);
            int[] w = points.get(i);
            if (beurt != Muur.beurt()) { Fly.stop(c, h); return Status.fail("Vast op jouw route."); }
            var eind = points.getLast(); Muur.reis(eind[0] + .5, eind[1], eind[2] + .5, System.currentTimeMillis());
            Muur.kant(w[0] + .5 - p.getX(), w[1] - p.getY(), w[2] + .5 - p.getZ());
            boolean flyHere = w.length > 3 && w[3] == 1; // eigen spoor zonder vlieg-vlag (nether): lopen zoals hij kwam
            if (flyHere && !Fly.flying(c) && Fly.canFly(c)) {
                if (enable == null) enable = new Fly(0, 0, 0, "Vliegen aan");
                var s = enable.tick(c, h);
                if (s.state() == State.MISLUKT) { Fly.stop(c, h); return s; }
                if (!Fly.flying(c)) return Status.BUSY;
                enable = null;
            }
            double ex = w[0] + .5 - p.getX(), ez = w[2] + .5 - p.getZ(), ey = w[1] - p.getY(), hd = Math.hypot(ex, ez);
            boolean flying = Fly.flying(c);
            boolean end = i == points.size() - 1;
            if (hd < (end ? flying ? 1 : .6 : 1.1) && Math.abs(ey) < (flying ? .8 : 1.3)) { i++; stuck = 0; return Status.BUSY; }
            // Ook op jouw route vooruitkijken: er kan sindsdien lava zijn gaan stromen. Dan plant Go er zelf omheen.
            if (flying && !p.isInLava()) {
                var hot = Fly.hotAhead(c, new Vec3(ex, ey, ez), Fly.lookAhead(p.getDeltaMovement().length()));
                if (hot != null) {
                    Fly.stop(c, h);
                    WorldMap.markDanger(c.level.dimension().identifier().toString(), hot.getX(), hot.getY(), hot.getZ());
                    Log.d("VEILIG", "lava of vuur op je route bij " + hot.toShortString() + ": ik plan eromheen");
                    return Status.fail("Lava of vuur op jouw route; ik zoek een andere weg.");
                }
            }
            double yaw = Math.toDegrees(Math.atan2(-ex, ez));
            turn(c, yaw, flying ? 0 : 8, 4);
            double err = Math.abs(wrap(yaw - p.getYRot()));
            // Vliegend bij het laatste punt: eerst goed draaien, dan pas vooruit, en vlakbij in tikjes (gezien: hij cirkelde er een minuut omheen).
            boolean slow = flying && end && hd < 5;
            h.hold(c, Hands.Key.VOORUIT, err < (slow ? 10 : 45) && hd > .3 && (!slow || hd > 2.5 || p.tickCount % 4 == 0));
            h.hold(c, Hands.Key.SPRINT, err < 20 && (i < points.size() - 2) && !p.isInWater());
            if (flying) {
                h.hold(c, Hands.Key.SPRING, ey > .4 || p.horizontalCollision);
                h.hold(c, Hands.Key.SNEAK, ey < -.4 && !p.horizontalCollision);
            } else h.hold(c, Hands.Key.SPRING, ey > .5 && hd < 2.5 || p.horizontalCollision && p.onGround() || p.isInWater() && ey >= 0);
            // Vliegend tegen iets aan (jouw route sneed een hoek af of er staat nu iets): meteen loslaten, dan plant Go eromheen.
            if (flying && p.horizontalCollision) { if (++bumps > 15) { Fly.stop(c, h); return Status.fail("Er zit iets in de weg op jouw route."); } } else bumps = 0;
            // Vooruitgang is dichter bij het punt komen, niet alleen bewegen.
            double dist = Math.hypot(hd, ey);
            if (bestAt != i || dist < best - .3) { bestAt = i; best = dist; stuck = 0; }
            else if (++stuck > 80) {
                Fly.stop(c, h);
                if (end && dist < 4) return Status.done(""); // dichtbij genoeg, de volgende stap loopt het laatste stukje
                return Status.fail("Vast op jouw route.");
            }
            return Status.BUSY;
        }
    }
    /** Uit een nis met een dak erboven: in kleine stapjes naar de dichtstbijzijnde open kolom en daar recht omhoog vliegen. */
    static final class Rise implements Task {
        final List<double[]> path; final double y; private int i, t; private Fly on;
        private Rise(List<double[]> path, double y) { this.path = path; this.y = y; }
        public String titel() { return "Omhoog door de opening"; }
        /** Null als ik recht omhoog kan, niet omhoog hoef, of er geen open kolom binnen 3 blocks is. */
        static Rise of(Minecraft c, double y) {
            // Ook boven en onder een hondertste kleiner. Hij stond op 161,1875 met zijn hoofd op 162,9875 onder een dak op 163: een
            // hitbox die .02 omhoog schoof raakte het dak overal, dus vond hij nooit een open kolom (gezien in de xp farm).
            var p = c.player; var box = p.getBoundingBox().deflate(.01, .01, .01); double up = y + .1 - p.getY();
            if (up < .6 || c.level.noCollision(p, box.expandTowards(0, up, 0))) return null;
            final double st = .1; final int R = 30, W = 2 * R + 1; int[] prev = new int[W * W]; java.util.Arrays.fill(prev, -2);
            var q = new java.util.ArrayDeque<Integer>(); int start = R * W + R, goal = -1; prev[start] = -1; q.add(start);
            while (!q.isEmpty()) {
                int cur = q.poll(), cx = cur / W - R, cz = cur % W - R;
                if (cur != start && c.level.noCollision(p, box.move(cx * st, 0, cz * st).expandTowards(0, up, 0))) { goal = cur; break; }
                for (int[] d : new int[][] {{1,0},{-1,0},{0,1},{0,-1}}) {
                    int nx = cx + d[0], nz = cz + d[1]; if (Math.abs(nx) > R || Math.abs(nz) > R) continue;
                    int ni = (nx + R) * W + nz + R; if (prev[ni] != -2) continue;
                    prev[ni] = c.level.noCollision(p, box.move(nx * st, 0, nz * st)) ? cur : -3;
                    if (prev[ni] == cur) q.add(ni);
                }
            }
            if (goal < 0) { Log.d("LOPEN", "dak boven mij en geen open kolom binnen 3 blocks"); return null; }
            var pts = new ArrayList<double[]>();
            for (int k = goal; k != start; k = prev[k]) pts.add(0, new double[] { p.getX() + (k / W - R) * st, p.getZ() + (k % W - R) * st });
            Log.d("LOPEN", "dak boven mij: via een open kolom op " + Math.round(pts.size() * 10 * st) / 10.0 + " blocks");
            return new Rise(pts, y);
        }
        public Status tick(Minecraft c, Hands h) {
            var p = c.player;
            if (++t > 20 * 20) { end(h); return Status.fail("Ik kom niet omhoog uit de nis."); }
            if (p.getY() >= y + .02) { end(h); return Status.done(""); }
            // Vliegen aan (dat kan hier: springen mag tegen het dak), dan op de hoogte blijven tot ik onder de opening sta.
            if (!Fly.flying(c) && i >= path.size() - 1 && Math.hypot(path.getLast()[0] - p.getX(), path.getLast()[1] - p.getZ()) < .12) {
                Walk.stop(c, h); h.hold(c, Hands.Key.SNEAK, false);
                if (on == null) on = Fly.to(c, p.getBlockX(), p.getBlockY(), p.getBlockZ(), "Vliegen aanzetten");
                var s = on.tick(c, h);
                if (s.state() == State.MISLUKT) { end(h); return Status.fail("Ik kan hier niet vliegen: " + s.info()); }
                return Status.BUSY;
            }
            while (i < path.size() - 1 && Math.hypot(path.get(i)[0] - p.getX(), path.get(i)[1] - p.getZ()) < .15) i++;
            var w = path.get(i); double d = Math.hypot(path.getLast()[0] - p.getX(), path.getLast()[1] - p.getZ());
            boolean fly = Fly.flying(c);
            if (d < .1) { Assume.stopAll(c, h); h.hold(c, Hands.Key.SPRINT, false); } else if (fly) Assume.steer(c, h, w[0], w[1]); else Assume.face(c, h, w[0], w[1]);
            h.hold(c, Hands.Key.SPRING, fly && d < .15);
            h.hold(c, Hands.Key.SNEAK, !fly);
            return Status.BUSY;
        }
        private static void end(Hands h) { var c = Minecraft.getInstance(); Assume.stopAll(c, h); h.hold(c, Hands.Key.SPRING, false); h.hold(c, Hands.Key.SNEAK, false); }
    }
    /** Gaat precies op een vastgelegde plek staan zoals jij: zelfde blokdeel, houding (sneaken, in een minecart of boot)
     * en kijkrichting. */
    static final class Assume implements Task {
        final Memory.Spot spot; private int t, noGain; private double bestD = 1e9; private boolean axis, zFirst;
        Assume(Memory.Spot spot) { this.spot = spot; }
        public String titel() { return "Op de plek gaan staan (" + spot.houding() + ")"; }
        public void reset() { t = 0; noGain = 0; bestD = 1e9; axis = false; gap = null; fine = null; land = null; sinkT = 0; }
        public Status tick(Minecraft c, Hands h) {
            var p = c.player;
            if (++t > 20 * 30) { stopAll(c, h); return Status.fail("Kon niet precies op de plek gaan staan."); }
            String pose = spot.houding();
            if (pose.startsWith("in ")) {
                if (!p.isPassenger()) {
                    // Instappen: naar het voertuig kijken en rechtsklikken.
                    var cart = c.level.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(spot.x() - 2, spot.y() - 1, spot.z() - 2, spot.x() + 2, spot.y() + 2, spot.z() + 2),
                        e -> BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath().equals(pose.substring(3))).stream().findFirst().orElse(null);
                    if (cart == null) return Status.fail("Ik zie hier geen " + pose.substring(3) + ".");
                    if (p.distanceTo(cart) > 3) { steer(c, h, cart.getX(), cart.getZ()); return Status.BUSY; }
                    stopAll(c, h);
                    look(c, cart.getBoundingBox().getCenter(), 3);
                    if (c.hitResult instanceof EntityHitResult eh && eh.getEntity() == cart && t % 10 == 0) h.tap(c, Hands.Key.GEBRUIK);
                    return Status.BUSY;
                }
            } else {
                // Te hoog (gezien: op een dichte trapdoor boven de plek in de xp farm): naar een opening ernaast en zakken.
                if (p.getY() > spot.y() + .6 && Math.hypot(spot.x() - p.getX(), spot.z() - p.getZ()) < 4) {
                    if (gap == null) gap = gap(c);
                    if (gap == null) { stopAll(c, h); return Status.fail("Ik sta te hoog en zie geen opening naar de plek."); }
                    // Alleen vliegend omlaag: eerst vliegen aan, dan boven de opening en met sneak zakken. Nooit van een rand lopen.
                    if (!Fly.flying(c)) {
                        stopAll(c, h);
                        if (flyOn == null) flyOn = Fly.to(c, p.getBlockX(), p.getBlockY(), p.getBlockZ(), "Vliegen aanzetten");
                        var fs = flyOn.tick(c, h);
                        if (fs.state() == State.MISLUKT) return Status.fail("Ik sta te hoog en kan niet vliegend zakken: " + fs.info());
                        return Status.BUSY;
                    }
                    flyOn = null;
                    double gd = Math.hypot(gap.getX() + .5 - p.getX(), gap.getZ() + .5 - p.getZ());
                    if (gd > .2) steer(c, h, gap.getX() + .5, gap.getZ() + .5); else stopAll(c, h);
                    h.hold(c, Hands.Key.SNEAK, gd < .3);
                    return Status.BUSY;
                }
                gap = null;
                // Op hoogte maar nog vliegend: zwevend zit mijn hoofd net te hoog (gezien: 163,009 tegen een plafond op 163, elke
                // stap naar de plek stopte). Eerst zakken en vliegen uit, pas dan sturen.
                if (Fly.flying(c) && landTries < 3) {
                    stopAll(c, h);
                    if (!p.onGround()) { h.hold(c, Hands.Key.SNEAK, true); if (++sinkT < 40) return Status.BUSY; }
                    h.hold(c, Hands.Key.SNEAK, false); sinkT = 0;
                    if (land == null) land = new Land();
                    var ls = land.tick(c, h);
                    if (ls.state() == State.BEZIG) return Status.BUSY;
                    land = null; landTries++;
                    return Status.BUSY;
                }
                double d = Math.hypot(spot.x() - p.getX(), spot.z() - p.getZ());
                if (d > .2) {
                    // Schuin op de plek af liep hij in de xp farm 30 s vast in een hek-hoek. Geen voortgang: één as tegelijk.
                    if (d < bestD - .05) { bestD = d; noGain = 0; } else if (++noGain == 10) {
                        // Vast tegen iets (hekpaal): een fijn pad zoeken met mijn echte breedte. Lukt dat niet, één as tegelijk.
                        fine = finePath(c); fi = 0;
                        if (fine == null) { axis = true; zFirst = !zFirst; } else Log.d("PLEK", "fijn pad: " + fine.size() + " punten");
                    }
                    double dx = spot.x() - p.getX(), dz = spot.z() - p.getZ();
                    if (fine != null) {
                        while (fi < fine.size() - 1 && Math.hypot(fine.get(fi)[0] - p.getX(), fine.get(fi)[1] - p.getZ()) < .15) fi++;
                        var w = fine.get(fi); face(c, h, w[0], w[1]); h.hold(c, Hands.Key.SNEAK, true);
                        if (noGain > 100) { fine = null; noGain = 0; bestD = d; axis = true; }
                        return Status.BUSY;
                    }
                    if (axis) {
                        boolean doZ = zFirst ? Math.abs(dz) > .15 : Math.abs(dx) <= .15;
                        if (doZ) steer(c, h, p.getX(), spot.z()); else steer(c, h, spot.x(), p.getZ());
                        if (noGain > 40) { noGain = 0; bestD = d; zFirst = !zFirst; }
                    } else steer(c, h, spot.x(), spot.z());
                    h.hold(c, Hands.Key.SNEAK, d < 1.2 || pose.equals("sneaken")); return Status.BUSY;
                }
                stopAll(c, h);
                h.hold(c, Hands.Key.SNEAK, pose.equals("sneaken"));
            }
            if (!pose.startsWith("in ") && Math.abs(p.getY() - spot.y()) > .6) {
                if (p.getY() < spot.y() - .6) { stopAll(c, h); return Status.fail("Ik sta lager dan de plek (" + Math.round(spot.y() - p.getY()) + " blocks)."); }
                return Status.BUSY; // nog aan het zakken
            }
            return turn(c, spot.yaw(), spot.pitch(), .6) ? Status.done("") : Status.BUSY;
        }
        private BlockPos gap; private Fly flyOn; private List<double[]> fine; private int fi, sinkT, landTries; private Land land;
        /** Kleinste stapjes (0,1 block) met mijn echte hitbox rond de plek: om een hekpaal heen in plaats van ertegen. */
        private List<double[]> finePath(Minecraft c) {
            // Liefst met speling langs de palen: sturen gaat op ongeveer .1 block, dus krap langs een hoek bleef hij haken.
            for (double m : new double[] {.1, .05, 0}) { var r = finePath(c, m); if (r != null) return r; }
            return null;
        }
        private List<double[]> finePath(Minecraft c, double margin) {
            // Op de vloerhoogte van de plek, niet waar ik nu zweef.
            var p = c.player; var box0 = p.getBoundingBox().deflate(.01 - margin, .01, .01 - margin); var box = box0.move(0, spot.y() - box0.minY + .01, 0);
            final double st = .1; final int R = 30; // ±3 blocks rond de plek
            double ox = spot.x(), oz = spot.z();
            int sx = (int) Math.round((p.getX() - ox) / st), sz = (int) Math.round((p.getZ() - oz) / st);
            if (Math.abs(sx) > R || Math.abs(sz) > R) return null;
            int W = 2 * R + 1; int[] prev = new int[W * W]; java.util.Arrays.fill(prev, -2);
            var q = new java.util.ArrayDeque<Integer>(); int start = (sx + R) * W + (sz + R), goal = R * W + R;
            prev[start] = -1; q.add(start);
            int[][] dirs = {{1,0},{-1,0},{0,1},{0,-1},{1,1},{1,-1},{-1,1},{-1,-1}};
            while (!q.isEmpty() && prev[goal] == -2) {
                int cur = q.poll(); int cx = cur / W - R, cz = cur % W - R;
                for (var d : dirs) {
                    int nx = cx + d[0], nz = cz + d[1]; if (Math.abs(nx) > R || Math.abs(nz) > R) continue;
                    int ni = (nx + R) * W + (nz + R); if (prev[ni] != -2) continue;
                    double wx = ox + nx * st, wz = oz + nz * st;
                    if (!c.level.noCollision(p, box.move(wx - p.getX(), 0, wz - p.getZ()))) { prev[ni] = -3; continue; }
                    prev[ni] = cur; q.add(ni);
                }
            }
            if (prev[goal] < -1) return null;
            var pts = new ArrayList<double[]>();
            for (int k = goal; k != -1 && k != start; k = prev[k]) pts.add(0, new double[]{ox + (k / W - R) * st, oz + (k % W - R) * st});
            // Alleen de knikken houden.
            var out = new ArrayList<double[]>();
            for (int k = 0; k < pts.size(); k++) {
                if (k == 0 || k == pts.size() - 1) { out.add(pts.get(k)); continue; }
                var a = pts.get(k - 1); var b = pts.get(k); var n = pts.get(k + 1);
                if (Math.abs((b[0] - a[0]) - (n[0] - b[0])) > 1e-6 || Math.abs((b[1] - a[1]) - (n[1] - b[1])) > 1e-6) out.add(b);
            }
            return out.isEmpty() ? null : out;
        }
        /** Een open kolom vlak bij de plek, van mijn hoogte tot op de hoogte van de plek. */
        private BlockPos gap(Minecraft c) {
            var p = c.player; var l = c.level; int y0 = (int) Math.floor(spot.y() + .01), y1 = (int) Math.floor(p.getY() + .01);
            BlockPos best = null; double bd = 1e9;
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                int x = (int) Math.floor(spot.x()) + dx, z = (int) Math.floor(spot.z()) + dz;
                // Van boven naar beneden: waar land ik? Dat moet op de hoogte van de plek zijn (gezien: een kolom zonder
                // bodem, 115 blocks naar beneden de zee in).
                double land = Double.NaN; boolean wet = false;
                for (int y = y1 + 1; y >= y0 - 2; y--) {
                    var q = new BlockPos(x, y, z);
                    if (!l.getFluidState(q).isEmpty()) { wet = true; break; }
                    var sh = l.getBlockState(q).getCollisionShape(l, q);
                    if (!sh.isEmpty()) { land = y + sh.max(net.minecraft.core.Direction.Axis.Y); break; }
                }
                if (wet || Double.isNaN(land) || Math.abs(land - spot.y()) > .6 || land > p.getY() - .5) continue;
                double d = Math.hypot(x + .5 - p.getX(), z + .5 - p.getZ());
                if (d < bd) { bd = d; best = new BlockPos(x, y0, z); }
            }
            Log.d("PLEK", best == null ? "te hoog, geen opening" : "te hoog: via opening " + best.toShortString());
            return best;
        }
        /** Precies: eerst naar het punt draaien, dan alleen vooruit. Met vaste kijkrichting stuurt hij in stappen van 45 graden
         * en schoof hij langs een hekpaal steeds de verkeerde kant op (gezien in de xp farm). */
        static void face(Minecraft c, Hands h, double x, double z) {
            var p = c.player; double yaw = Math.toDegrees(Math.atan2(-(x - p.getX()), z - p.getZ()));
            boolean ok = turn(c, yaw, p.getXRot(), 3);
            stopAll(c, h); h.hold(c, Hands.Key.VOORUIT, ok);
        }
        private static void steer(Minecraft c, Hands h, double x, double z) {
            var p = c.player;
            double ex = x - p.getX(), ez = z - p.getZ();
            double yr = Math.toRadians(p.getYRot());
            double fwd = -Math.sin(yr) * ex + Math.cos(yr) * ez, right = -Math.cos(yr) * ex - Math.sin(yr) * ez;
            h.hold(c, Hands.Key.VOORUIT, fwd > .1); h.hold(c, Hands.Key.ACHTERUIT, fwd < -.1);
            h.hold(c, Hands.Key.RECHTS, right > .1); h.hold(c, Hands.Key.LINKS, right < -.1);
        }
        static void stopAll(Minecraft c, Hands h) {
            for (var k : List.of(Hands.Key.VOORUIT, Hands.Key.ACHTERUIT, Hands.Key.LINKS, Hands.Key.RECHTS)) h.hold(c, k, false);
        }
    }
    /** Een farm gebruiken zoals jij: op de plek, met jouw houding en kijkrichting, en dan doen wat jij daar deed
     * (slaan als de aanval vol is en er een wezen in het vizier is, rechtsklikken, of wachten). */
    static final class UseSpot implements Task {
        final Memory.Spot spot; final String name; final int seconds; private int t;
        UseSpot(Memory.Spot spot, String name, int seconds) { this.spot = spot; this.name = name; this.seconds = seconds; }
        public String titel() { return name + " gebruiken (" + Math.max(0, seconds - t / 20) + " s)"; }
        private Repair xp;
        public Status tick(Minecraft c, Hands h) {
            var p = c.player;
            if (++t > seconds * 20) { h.hold(c, Hands.Key.SNEAK, false); return Status.done(name + " gebruikt."); }
            // De xp farm: slaan zoals bij levels halen (sword in de hand, ook zonder zicht). Gezien: hier stond hij 90 s
            // met de pickaxe stil.
            if (xpFarm(name)) { if (xp == null) xp = Repair.levels(1000, spot); var st = xp.tick(c, h); return st.state() == State.BEZIG ? Status.BUSY : st; }
            h.hold(c, Hands.Key.SNEAK, spot.houding().equals("sneaken"));
            turn(c, spot.yaw(), spot.pitch(), 1.5);
            switch (spot.actie()) {
                case "aanvallen" -> {
                    if (c.hitResult instanceof EntityHitResult eh && eh.getEntity() instanceof LivingEntity le && !(le instanceof net.minecraft.world.entity.player.Player)
                        && p.getAttackStrengthScale(0) >= .95f) h.tap(c, Hands.Key.AANVAL);
                }
                case "gebruiken" -> { if (t % 10 == 0) h.tap(c, Hands.Key.GEBRUIK); }
                default -> {}
            }
            return Status.BUSY;
        }
    }
    // ------------------------------------------------------------------ kisten en shulkers neerzetten
    /** Tot wanneer ik onder de grond moet blijven (de mijn zet dit tijdens het hakken: niet voor elk stukje lopen naar boven). */
    static volatile long stayDownUntil;
    static boolean shulker(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath().endsWith("shulker_box"); }
    /** Hoeveel plekken er nog vrij zijn in een shulker in je inventaris (27 per shulker). */
    /** De naam die je een item in een aambeeld gaf (leeg als het geen eigen naam heeft). */
    static String customName(ItemStack s) { var n = s.get(DataComponents.CUSTOM_NAME); return n == null ? "" : n.getString(); }
    /** Herkenning van een shulker-item: kleur + inhoud (zie Memory.shulkerPrint). */
    static String shulkerPrint(ItemStack s) {
        var m = new TreeMap<String, Integer>();
        var cont = s.get(DataComponents.CONTAINER);
        if (cont != null) cont.nonEmptyItemCopyStream().forEach(x -> m.merge(BuiltInRegistries.ITEM.getKey(x.getItem()).toString(), x.getCount(), Integer::sum));
        return Memory.shulkerPrint(BuiltInRegistries.ITEM.getKey(s.getItem()).toString(), m);
    }
    /** Het label van een shulker-item: de naam uit het aambeeld, of het label dat je in het shulkermenu gaf. */
    static String shulkerLabel(ItemStack s, Memory memory) {
        if (!shulker(s)) return "";
        String n = customName(s);
        if (!n.isBlank()) return n.strip();
        String l = memory == null ? null : memory.shulkerLabel(shulkerPrint(s));
        return l == null ? "" : l;
    }
    static int shulkerRoom(ItemStack s) {
        var cont = s.get(DataComponents.CONTAINER);
        return cont == null ? 27 : 27 - (int) cont.nonEmptyItemCopyStream().count();
    }
    /** Een vrije plek op de plek "shulkerplek" (gebied tot 16 blokken om het midden; binnen 64 blokken, deze dimensie): vaste vloer, lucht erboven, naast elkaar mag. */
    static BlockPos shulkerArea(Minecraft c, Set<BlockPos> skip) {
        var m = Memory.current; if (m == null) return null;
        var pl = m.place("shulkerplek"); if (pl == null || !pl.dim().equals(c.level.dimension().identifier().toString())) return null;
        var mid = new BlockPos(pl.x(), pl.y(), pl.z());
        if (c.player.blockPosition().distSqr(mid) > 64 * 64 || !World.has(c.level, mid)) return null;
        var lvl = c.level; BlockPos best = null; double bd = 1e9;
        for (var q : BlockPos.betweenClosed(mid.offset(-16, -1, -16), mid.offset(16, 1, 16))) {
            var p = q.immutable(); if (skip.contains(p)) continue;
            var st = lvl.getBlockState(p);
            if (!st.canBeReplaced() || !st.getFluidState().isEmpty() || !lvl.getBlockState(p.above()).isAir()) continue;
            if (lvl.getBlockState(p.below()).getCollisionShape(lvl, p.below()).isEmpty() || lvl.getBlockEntity(p.below()) != null || World.usable(lvl.getBlockState(p.below()))) continue;
            if (!lvl.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(p)).isEmpty()) continue;
            double d = p.distSqr(mid); if (d < bd) { bd = d; best = p; }
        }
        if (best != null) Log.d("PLAATS", "shulkerplek: " + best.toShortString());
        return best;
    }
    /** Een vrije plek naast je om iets neer te zetten: lucht met lucht erboven (om open te kunnen) en een vaste vloer. */
    static BlockPos freeSpot(Minecraft c) { return freeSpot(c, Set.of()); }
    static BlockPos freeSpot(Minecraft c, Set<BlockPos> skip) { return freeSpot(c, skip, 6); }
    static BlockPos freeSpot(Minecraft c, Set<BlockPos> skip, int far) {
        var lvl = c.level; var f = c.player.blockPosition();
        // Jouw shulkerplek (timon 26-12: "een plek in de storage waar hij alle shulkers neerzet", naast elkaar, open naar boven).
        var sp = shulkerArea(c, skip); if (sp != null) return sp;
        // Vliegend of zwevend: zoeken vanaf de grond onder je (anders "geen vrije plek" boven je kisten).
        if (!c.player.onGround()) for (int d = 1; d <= 6; d++) { var q = f.below(d); if (!lvl.getBlockState(q).getCollisionShape(lvl, q).isEmpty()) { f = q.above(); break; } }
        int[][] near = { {2,0},{0,2},{-2,0},{0,-2},{2,1},{1,2},{-2,1},{-1,2},{2,-1},{1,-2},{-2,-1},{-1,-2},{3,0},{0,3},{-3,0},{0,-3} };
        // Daarna verder weg, ring voor ring tot 6 blokken (gezien: "geen vrije plek" tussen de kisten van je basis).
        var list = new ArrayList<int[]>(java.util.Arrays.asList(near));
        for (int r = 3; r <= far; r++) for (int a = -r; a <= r; a++) for (int b = -r; b <= r; b++)
            { final int fa = a, fb = b; if (Math.max(Math.abs(a), Math.abs(b)) == r && (r > 3 || list.stream().noneMatch(o -> o[0] == fa && o[1] == fb))) list.add(new int[] { a, b }); }
        int[][] offs = list.toArray(new int[0][]);
        // Niet bij een portaal (gezien: shulker naast het netherportaal, hij liep erdoor en de taak ging in de nether door).
        var portals = new ArrayList<BlockPos>();
        for (var q : BlockPos.betweenClosed(f.offset(-14, -4, -14), f.offset(14, 4, 14)))
            if (lvl.getBlockState(q).is(net.minecraft.world.level.block.Blocks.NETHER_PORTAL)) portals.add(q.immutable());
        for (int dy : new int[] { 0, 1, -1 })
            for (int[] o : offs) {
                var p = f.offset(o[0], dy, o[1]);
                if (skip.contains(p)) continue;
                final var pp = p;
                if (portals.stream().anyMatch(q -> q.distSqr(pp) < 8 * 8)) continue;
                var s = lvl.getBlockState(p);
                if (!s.canBeReplaced() || !s.getFluidState().isEmpty() || !lvl.getBlockState(p.above()).isAir()) continue;
                if (lvl.getBlockState(p.below()).getCollisionShape(lvl, p.below()).isEmpty()) continue;
                // Niet bovenop iets wat opengaat bij rechtsklikken (hopper, kist, oven, werkbank): dan opent het menu in plaats van neerzetten.
                if (lvl.getBlockEntity(p.below()) != null || World.usable(lvl.getBlockState(p.below()))) continue;
                // Niet pal naast een kist, hopper of oven: dan staat hij voor jouw kist (zag ik bij de uitvoerkist van een smelter).
                boolean nextTo = false;
                for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) nextTo |= lvl.getBlockEntity(p.relative(d)) != null;
                if (nextTo) continue;
                if (!lvl.getEntitiesOfClass(net.minecraft.world.entity.Entity.class, new AABB(p)).isEmpty()) continue;
                return p;
            }
        return null;
    }
    /** Waar ik hier een werkbank neerzet, of null. Onder de grond alleen waar ik vanaf mijn plek bij kan. */
    static BlockPos tableSpot(Minecraft c, Set<BlockPos> skip) {
        if (!Resources.Kit.below(c)) { var s = freeSpot(c, skip); return s != null ? s : tightSpot(c, skip); }
        var t = tightSpot(c, skip); if (t != null) return t;
        var s = freeSpot(c, skip); return s != null && placeAim(c, s) != null ? s : null;
    }
    /** In een smalle gang zonder plek: op ooghoogte één blok uit de wand hakken, daar past de werkbank in. Null = kan hier niet. */
    static Task niche(Minecraft c) {
        var f = c.player.blockPosition();
        for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var p = f.relative(d).above(); var under = p.below();
            if (c.level.getBlockState(p).isAir() || !Resources.Dig.diggable(c, p) || c.level.getBlockState(under).getCollisionShape(c.level, under).isEmpty()) continue;
            var m = new Mine(List.of(p), st -> false, "Plek maken voor de werkbank", new AABB(p).inflate(2)); m.tunnel.add(p); m.noFly = true; m.noPickup = true; m.hand = true;
            return new Optional(m, "Plek voor de werkbank");
        }
        return null;
    }
    /** Een plek voor een werkbank in een smalle gang of trap: direct naast mij, ook een trede hoger of lager. */
    static BlockPos tightSpot(Minecraft c, Set<BlockPos> skip) {
        var lvl = c.level; var f = c.player.blockPosition(); var body = c.player.getBoundingBox();
        for (int dy : new int[] { 0, 1, -1 }) for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            var p = f.relative(d).above(dy); var s = lvl.getBlockState(p); var under = lvl.getBlockState(p.below()); if (skip.contains(p)) continue;
            if (!s.canBeReplaced() || !s.getFluidState().isEmpty() || under.getCollisionShape(lvl, p.below()).isEmpty()) continue;
            if (lvl.getBlockEntity(p.below()) != null || World.usable(under) || body.intersects(new AABB(p))) continue;
            // Alleen een plek die ik hiervandaan echt kan aanklikken (gezien 24-12: een plek achter deepslate).
            if (placeAim(c, p) == null) continue;
            return p.immutable();
        }
        return null;
    }
    /** Wat de mikstralen naar de plek raken (voor het logboek). */
    static String clipInfo(Minecraft c, BlockPos at) {
        var p = c.player; Vec3 eye = p.getEyePosition(); var sb = new StringBuilder();
        int n = 0;
        for (Vec3 v : World.candidates(eye, at)) {
            if (n++ >= 3) break;
            Vec3 end = v.add(v.subtract(eye).normalize().scale(1.2));
            var hit = c.level.clip(new net.minecraft.world.level.ClipContext(eye, end, net.minecraft.world.level.ClipContext.Block.OUTLINE, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            sb.append(hit.getType()).append(' ').append(World.id(c.level.getBlockState(hit.getBlockPos()))).append(' ').append(hit.getBlockPos().toShortString()).append(' ').append(hit.getDirection())
              .append(String.format(java.util.Locale.ROOT, " %.1f; ", eye.distanceTo(hit.getLocation())));
        }
        return sb.toString();
    }
    /** Waarom neerzetten niet lukt: voor het logboek. */
    /** Waar ik heen kijk en waar ik heen zou moeten kijken (gezien: het vizier stond precies de andere kant op dan de kist). */
    private static String gaze(Minecraft c, BlockPos at) {
        var p = c.player; var aim = World.aimUse(c, at, REACH); if (aim == null) return ", geen mikpunt";
        var d = aim.subtract(p.getEyePosition());
        return String.format(java.util.Locale.ROOT, ", kijk %.0f/%.0f, moet %.0f/%.0f (punt %.2f %.2f %.2f)", wrap(p.getYRot()), p.getXRot(), Math.toDegrees(Math.atan2(-d.x, d.z)), Math.toDegrees(-Math.atan2(d.y, Math.hypot(d.x, d.z))), aim.x, aim.y, aim.z);
    }
    static String why(Minecraft c, BlockPos at) {
        var p = c.player; String hit = c.hitResult instanceof BlockHitResult b ? World.id(c.level.getBlockState(b.getBlockPos())) + " " + b.getBlockPos().toShortString() + " " + b.getDirection() : String.valueOf(c.hitResult == null ? null : c.hitResult.getType());
        return "lukt niet bij " + at.toShortString() + ": daar " + World.id(c.level.getBlockState(at)) + ", eronder " + World.id(c.level.getBlockState(at.below())) + gaze(c, at)
            + ", ik sta op " + p.blockPosition().toShortString() + " (oog " + String.format(java.util.Locale.ROOT, "%.1f %.1f %.1f", p.getEyePosition().x, p.getEyePosition().y, p.getEyePosition().z) + "), vast " + Workbench.id(p.getMainHandItem())
            + ", mik " + hit + ", entiteiten op de plek " + c.level.getEntities(p, new AABB(at)).stream().map(e -> e.getType().toShortString()).toList() + ", menu " + (c.gui.screen() == null ? "-" : c.gui.screen().getClass().getSimpleName());
    }
    /** Zet een blok uit je inventaris (kist, shulker) op een plek, zoals jij: selecteren, op de vloer mikken, rechtsklikken. */
    /** Shulkers die ik zelf neerzette en nog niet oppakte (aispeler/eigen-shulkers.txt: "x y z waarvoor"). Alleen die ruim ik zelf op;
     * "leeg en neergezet" in het geheugen is geen bewijs (26-12: dat waren ook shulkers van timon). */
    static final class OwnShulkers {
        private static java.nio.file.Path file() { try { return net.fabricmc.loader.api.FabricLoader.getInstance().getGameDir().resolve("aispeler").resolve("eigen-shulkers.txt"); } catch (Throwable t) { return null; } }
        static synchronized Map<BlockPos, String> all() {
            var out = new LinkedHashMap<BlockPos, String>(); var f = file();
            try { if (f != null && java.nio.file.Files.exists(f)) for (var line : java.nio.file.Files.readAllLines(f)) { var p = line.trim().split(" ", 4); if (p.length >= 3) out.put(new BlockPos(Integer.parseInt(p[0]), Integer.parseInt(p[1]), Integer.parseInt(p[2])), p.length > 3 ? p[3] : ""); } } catch (Exception ignored) {}
            return out;
        }
        private static synchronized void write(Map<BlockPos, String> m) {
            var f = file(); if (f == null) return; var sb = new StringBuilder();
            m.forEach((k, v) -> sb.append(k.getX()).append(' ').append(k.getY()).append(' ').append(k.getZ()).append(' ').append(v).append('\n'));
            try { java.nio.file.Files.createDirectories(f.getParent()); java.nio.file.Files.writeString(f, sb.toString()); } catch (Exception ignored) {}
        }
        static void add(BlockPos p, String why) { var m = all(); m.put(p.immutable(), java.time.LocalDateTime.now().withNano(0) + " " + why); write(m); }
        static void remove(BlockPos p) { var m = all(); if (m.remove(p) != null) write(m); }
    }
    /** Een bord met tekst bij een kist (timon 26-12: "laat hem er een sign op zetten", hij heeft de mod niet op zijn main).
     * Neerzetten via PlaceAt, dan typen in het bordscherm (toetsen, zoals jij) en sluiten. */
    static final class Sign implements Task {
        final BlockPos at; final String text; private Task sub; private int t, phase; private boolean asked;
        static volatile String pending; static volatile long pendingT; static volatile boolean typed;
        Sign(BlockPos at, String text) { this.at = at.immutable(); this.text = text.length() > 15 ? text.substring(0, 15) : text; }
        static boolean signItem(ItemStack s) { String p = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath(); return p.endsWith("_sign") && !p.contains("hanging"); }
        public String titel() { return "Bord \"" + text + "\" neerzetten"; }
        public void reset() { sub = null; }
        public Status tick(Minecraft c, Hands h) {
            if (c.gui.screen() instanceof net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen sc) {
                for (int i = 0; i < text.length(); i++) sc.charTyped(new net.minecraft.client.input.CharacterEvent(text.charAt(i)));
                sc.onClose(); Log.d("BORD", "bord \"" + text + "\" op " + at.toShortString()); return Status.done("");
            }
            if (sub != null) { var s = sub.tick(c, h); if (s.state() == State.BEZIG) return s; sub = null; if (s.state() == State.MISLUKT && phase == 1) return s; t = 0; return Status.BUSY; }
            if (phase == 0) {
                phase = 1;
                if (count(c, Sign::signItem) == 0 && !asked && Resources.supply != null) { asked = true; phase = 0; sub = new Optional(Resources.supply.apply("oak_sign", 1), "Bord maken"); return Status.BUSY; }
                if (count(c, Sign::signItem) == 0) return Status.fail("Ik heb geen bord.");
                if (!c.level.getBlockState(at).canBeReplaced()) return Status.fail("Geen plek voor een bord op " + at.toShortString() + ".");
                pending = text; pendingT = System.currentTimeMillis(); typed = false;
                sub = new PlaceAt(at, Sign::signItem, "bord"); return Status.BUSY;
            }
            if (typed) { typed = false; return Status.done(""); }
            // Bord staat er; wachten op het scherm (een paar ticks).
            if (++t > 60) { if (c.gui.screen() != null) Hands.closeScreen(c); return Status.fail("Het bordscherm ging niet open."); }
            return Status.BUSY;
        }
    }
    static final class PlaceAt implements Task {
        private int farSteps, offSteps, cuts; private Set<BlockPos> before; BlockPos elsewhere;
        /** Bedoelde plek → waar het echt kwam (voor de opdracht die er daarna iets in wil leggen). */
        static final Map<BlockPos, BlockPos> MOVED = new java.util.concurrent.ConcurrentHashMap<>();
        final BlockPos at; final Predicate<ItemStack> what; final String name; private int t, noAim, steps; private ToHotbar fetch; private Task move; private net.minecraft.world.item.Item held;
        PlaceAt(BlockPos at, Predicate<ItemStack> what, String name) { this.at = at; this.what = what; this.name = name; }
        /** Welke kant het blok op moet kijken, of null als dat niet uitmaakt. Een blok kijkt naar jou toe, dus ik sta aan die kant. */
        private net.minecraft.core.Direction face; private int faceSteps;
        PlaceAt facing(net.minecraft.core.Direction d) { face = d; return this; }
        public String titel() { return name + " neerzetten"; }
        public void reset() { t = 0; fetch = null; move = null; }
        public Status tick(Minecraft c, Hands h) {
            var s0 = tick0(c, h);
            if (s0.state() == State.KLAAR) { var q = elsewhere != null ? elsewhere : at; if (BuiltInRegistries.BLOCK.getKey(c.level.getBlockState(q).getBlock()).getPath().endsWith("shulker_box")) OwnShulkers.add(q, name);
                // Alleen wat ik echt zelf neerzette, niet een chest die er al stond.
                else if (held == net.minecraft.world.item.Items.CHEST && OwnChests.chest(c, q)) OwnChests.add(q, c.level.dimension().identifier().toString(), name); }
            return s0;
        }
        private Status tick0(Minecraft c, Hands h) {
            var st = c.level.getBlockState(at);
            // Staat er nu het blok van het item dat ik vasthield (een shulker met inhoud past niet meer op "what", die kijkt ook naar de inhoud): gelukt.
            if (!st.canBeReplaced()) return what.test(new ItemStack(st.getBlock().asItem())) || held != null && st.getBlock().asItem() == held ? Status.done("") : Status.fail("De plek voor de " + name + " is bezet.");
            if (fetch != null) { var s = fetch.tick(c, h); if (s.state() == State.BEZIG) return s; fetch = null; if (s.state() == State.MISLUKT) return s; }
            if (move != null) { var s = move.tick(c, h); if (s.state() == State.BEZIG) return s; move = null; Walk.stop(c, h); }
            if (c.gui.screen() != null) { Log.d("PLAATS", "menu " + c.gui.screen().getClass().getSimpleName() + " ging open bij neerzetten, ik sluit het"); Hands.closeScreen(c); return Status.BUSY; }
            var inv = c.player.getInventory();
            int slot = -1;
            for (int i = 0; i < 36; i++) if (!inv.getItem(i).isEmpty() && what.test(inv.getItem(i))) { slot = i; if (i < 9) break; }
            if (slot < 0) {
                // Net nog vastgehouden en nu weg: dan staat hij vast ergens anders. Zoeken (alleen een blok dat er bij de start
                // niet stond) en dat als gelukt melden, dan weet de opdracht waar hij staat.
                if (held != null) {
                    var near = c.player.blockPosition();
                    for (var q : BlockPos.betweenClosed(near.offset(-6, -4, -6), near.offset(6, 4, 6))) {
                        if (c.level.getBlockState(q).getBlock().asItem() != held || before.contains(q) || q.equals(at)) continue;
                        elsewhere = q.immutable(); MOVED.put(at.immutable(), elsewhere);
                        Log.d("PLAATS", name + " kwam op " + elsewhere.toShortString() + " terecht in plaats van " + at.toShortString());
                        return Status.done("elders " + elsewhere.getX() + " " + elsewhere.getY() + " " + elsewhere.getZ());
                    }
                }
                return Status.fail("Geen " + name + " bij me.");
            }
            if (before == null) {
                before = new HashSet<>(); var it = inv.getItem(slot).getItem(); var near = c.player.blockPosition();
                for (var q : BlockPos.betweenClosed(near.offset(-12, -6, -12), near.offset(12, 6, 12))) if (c.level.getBlockState(q).getBlock().asItem() == it) before.add(q.immutable());
            }
            if (slot >= 9) { fetch = new ToHotbar(slot); return Status.BUSY; }
            if (inv.getSelectedSlot() != slot) { h.hotbar(c, slot); return Status.BUSY; }
            held = inv.getItem(slot).getItem();
            // Vangnet voor de daggrens: wie het ook vraagt, hier komt er geen chest te veel bij.
            if (t == 0 && held == net.minecraft.world.item.Items.CHEST && OwnChests.counts(name) && !OwnChests.mayAdd(1)) return Status.fail("Ik zette vandaag al " + OwnChests.DAG + " chests bij, meer doe ik niet.");
            if (++t > 80) { Log.d("PLAATS", why(c, at)); return Status.fail("Kon de " + name + " niet neerzetten."); }
            // Een shulker het liefst op de vloer klikken: op een zijkant geklikt ligt hij op zijn kant, en met een blok voor het deksel gaat hij niet open.
            Vec3 aim = shulker(inv.getItem(slot)) ? floorAim(c, at) : null; if (aim == null) aim = placeAim(c, at);
            // Gras of leaf_litter voor of op de plek: eerst wegslaan, zoals een speler doet (24-12: de tweede chest miste 5 keer).
            if (aim == null || t > 40) {
                var soft = softBefore(c, at, t > 40);
                if (soft != null && cuts < 80) {
                    cuts++; t--; look(c, soft.getLocation(), 1.5);
                    if (c.hitResult instanceof BlockHitResult b && World.soft(c, b.getBlockPos()) && cuts % 4 == 0) h.tap(c, Hands.Key.AANVAL);
                    return Status.BUSY;
                }
            }
            if (aim == null) {
                if (!World.reachable(c, at.below(), REACH)) {
                    // Niet meteen opgeven: eerst één keer dichterbij (gezien: na "lopen" stond hij nog net te ver).
                    if (farSteps < 3 && c.player.blockPosition().distSqr(at) > 8 * 8) { farSteps++; move = new Go(at.offset(1, 0, 0), "de plek voor de " + name); return Status.BUSY; }
                    if (farSteps++ < 4) { Log.d("PLAATS", "plek " + at.toShortString() + " niet te raken vanaf " + c.player.blockPosition().toShortString() + String.format(java.util.Locale.ROOT, " (%.1f blok), dichterbij: ", c.player.getEyePosition().distanceTo(Vec3.atCenterOf(at))) + clipInfo(c, at)); move = new Walk(at, 1.8, null); return Status.BUSY; }
                    Log.d("PLAATS", "te ver: " + why(c, at) + " | " + clipInfo(c, at));
                    return Status.fail("De plek voor de " + name + " is te ver.");
                }
                if (++noAim > 60) { Log.d("PLAATS", why(c, at) + " | " + clipInfo(c, at)); return Status.fail("Ik kan de plek voor de " + name + " niet goed aanklikken."); }
                // Na een seconde nog geen goede mikplek: een stukje dichterbij lopen (naast de plek, niet erop).
                if (noAim % 20 == 0 && steps < 2) {
                    var q = placeFrom(c, at);
                    if (q != null) { steps++; Log.d("PLAATS", "geen mikpunt naar " + at.toShortString() + " vanaf " + c.player.blockPosition().toShortString() + ", ik ga op " + q.toShortString() + " staan"); move = new Walk(q, .3, null); t = Math.max(0, t - 30); return Status.BUSY; }
                }
                if (noAim % 20 == 0 && steps++ < 2) { Log.d("PLAATS", "geen mikpunt naar " + at.toShortString() + ", dichterbij: " + clipInfo(c, at)); move = new Walk(at, 2.0, null); t = Math.max(0, t - 30); }
                return Status.BUSY;
            }
            noAim = 0;
            // Ik sta zelf op de plek (gezien: "lukt niet ... ik sta op" de plek zelf): eerst opzij stappen.
            if (c.player.getBoundingBox().intersects(new net.minecraft.world.phys.AABB(at)) && offSteps < 3) {
                for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    var q = at.relative(d, 2);
                    if (c.level.getBlockState(q).getCollisionShape(c.level, q).isEmpty() && c.level.getBlockState(q.above()).getCollisionShape(c.level, q.above()).isEmpty()
                        && !c.level.getBlockState(q.below()).getCollisionShape(c.level, q.below()).isEmpty()) {
                        offSteps++; Log.d("PLAATS", "ik sta op de plek " + at.toShortString() + ", ik stap opzij naar " + q.toShortString());
                        move = new Walk(q, 0.5, null); return Status.BUSY;
                    }
                }
                offSteps = 3;
            }
            boolean settled = look(c, aim, 1.5);
            // Twee chests naast elkaar worden alleen een dubbele als ze dezelfde kant op kijken (24-12: 3 van de 4 paren bleven los).
            if (settled && face != null && c.player.getDirection() != face.getOpposite()) {
                if (faceSteps++ >= 3) return Status.fail("Ik kom niet goed voor de plek van de " + name + " te staan.");
                Log.d("PLAATS", "ik kijk " + c.player.getDirection() + ", maar de " + name + " moet " + face + " kijken: ervoor gaan staan");
                move = new Walk(at.relative(face, 2), .4, null); t = 0; return Status.BUSY;
            }
            // Alleen klikken als ik stilsta op het mikpunt: tijdens het draaien kwam de klik soms een tik later op een
            // ander blok terecht, en stond de shulker ergens anders (gezien: 3 shulkers "kwijt", "Geen shulkerbox bij me").
            if (settled && c.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK && (b.getBlockPos().relative(b.getDirection()).equals(at) || b.getBlockPos().equals(at) && softAt(c, at)) && t % 4 == 0)
                h.tap(c, Hands.Key.GEBRUIK);
            return Status.BUSY;
        }
    }

    /** Eén blok rechtsklikken (deur, knop, hendel, oven, bed...): erheen, ernaar kijken, gebruiktoets. */
    static final class UseBlock implements Task {
        final BlockPos at; private Walk walk; private int t; private boolean used;
        UseBlock(BlockPos at) { this.at = at; }
        public String titel() { return "Rechtsklik op " + World.id(Minecraft.getInstance().level.getBlockState(at)).replace("minecraft:", "") + " bij " + at.toShortString(); }
        public void reset() { walk = null; t = 0; used = false; }
        public Status tick(Minecraft c, Hands h) {
            if (walk != null) { var s = walk.tick(c, h); if (s.state() == State.BEZIG) return s; walk = null; if (s.state() == State.MISLUKT) return s; }
            Vec3 aim = World.aimUse(c, at, REACH);
            if (aim == null) { if (t++ > 0 && t > 3) return Status.fail("Ik kan " + at.toShortString() + " niet bereiken."); walk = new Walk(at, 3.0, null); return Status.BUSY; }
            lookAt(c, at, aim, 2);
            if (++t > 100) return Status.fail("Kon niet op " + at.toShortString() + " klikken.");
            if (!used && World.softInWay(c, at) && t % 4 == 0) h.tap(c, Hands.Key.AANVAL);
            if (!used && c.hitResult instanceof BlockHitResult b && b.getBlockPos().equals(at) && !safeHand(c, h)) { h.tap(c, Hands.Key.GEBRUIK); used = true; t = 90; }
            return used && t >= 98 ? Status.done("") : Status.BUSY;
        }
    }
    /** Een taak die meteen mislukt met deze reden. */
    static Task failing(String why) {
        return new Task() { public String titel() { return why; } public Status tick(Minecraft c, Hands h) { return Status.fail(why); } };
    }
    /** Craft een item uit wat ik bij me heb (met tussenproducten). Mist er iets, dan zegt hij wat. */
    static Task craft(Minecraft c, String item, int n) {
        var have = new HashMap<String, Integer>();
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty()) have.merge(Workbench.id(s), s.getCount(), Integer::sum);
        have.remove(item); // n erbij maken: wat je al hebt telt niet mee ("craft 4 chests" met 4 op zak deed niets)
        var plan = Crafting.plan(Map.of(item, n), have, Recipes.all(c));
        if (!plan.missing().isEmpty()) {
            String m = String.join(", ", plan.missing().entrySet().stream().map(e -> e.getValue() + "x " + e.getKey().replace("minecraft:", "")).toList());
            return new Task() {
                public String titel() { return "Craften: " + item; }
                public Status tick(Minecraft c2, Hands h) { return Status.fail("Om " + n + "x " + item.replace("minecraft:", "") + " te craften mis ik " + m + " (in mijn inventaris)."); }
            };
        }
        var tasks = new ArrayList<Task>();
        for (var st : plan.steps()) tasks.add(Stations.step(st));
        if (tasks.isEmpty()) tasks.add(new Wait(0));
        return new Seq(tasks);
    }

    /** Wat er voor n x item nog aan grondstoffen ontbreekt in de inventaris (leeg als alles er is). */
    static Map<String, Integer> missing(Minecraft c, String item, int n) {
        var have = new HashMap<String, Integer>();
        for (var s : c.player.getInventory().getNonEquipmentItems()) if (!s.isEmpty()) have.merge(Workbench.id(s), s.getCount(), Integer::sum);
        have.remove(item);
        return Crafting.plan(Map.of(item, n), have, Recipes.all(c)).missing();
    }

    /** Maakt de taak pas als hij aan de beurt is (bijvoorbeeld craften nadat de grondstoffen uit kisten zijn gehaald). */
    /** Zit dit item in een shulker? */
    static boolean shulkerWith(ItemStack s, String id) {
        if (!shulker(s)) return false;
        var cont = s.get(DataComponents.CONTAINER);
        if (cont == null) return false;
        return cont.nonEmptyItemCopyStream().anyMatch(x -> BuiltInRegistries.ITEM.getKey(x.getItem()).toString().equals(id));
    }
    /** Een item uit een shulker die in een kist zit: shulker uit de kist pakken, hier neerzetten, eruit halen wat nodig is,
     * shulker weer oppakken (kapotmaken en oprapen) en terug in dezelfde kist leggen. */
    static Task fromShulker(BlockPos chest, String id, int amount) { return fromShulker(chest, id, amount, false); }
    static Task fromShulker(BlockPos chest, String id, int amount, boolean enchantedToo) {
        String nice = id.replace("minecraft:", "").replace('_', ' ');
        BlockPos[] spot = new BlockPos[1];
        // Welke shulkers had ik al (bv. jouw shulkers met wither roses)? Die blijven waar ze zijn; alleen de opgehaalde gaat terug.
        Set<String> before = new HashSet<>(); String[] mine = new String[1];
        // Mislukt er onderweg iets (neerzetten lukt niet), dan gaat de shulker toch terug in zijn kist: niet met jouw
        // shulker (118 ijzerblokken) in de inventaris blijven zitten.
        java.util.function.Supplier<Task> putBack = () -> {
            // Staat de opgehaalde shulker nog neergezet (en heb ik hem niet bij me): eerst oppakken, dan terug.
            var mc = Minecraft.getInstance();
            boolean holding = false;
            for (var st : mc.player.getInventory().getNonEquipmentItems()) holding |= shulker(st) && mine[0] != null && shulkerPrint(st).equals(mine[0]);
            if (!holding && spot[0] != null && BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(spot[0]).getBlock()).getPath().endsWith("shulker_box")) {
                Log.d("SHULKER", "opruimen: shulker staat nog op " + spot[0].toShortString() + ", eerst oppakken");
                final BlockPos at = spot[0];
                return new Seq(List.of(pickUpShulker(at, "Shulker weer oppakken"), new Later("Shulker terug in de kist", () -> {
                    var back = new HashSet<String>();
                    for (var st : Minecraft.getInstance().player.getInventory().getNonEquipmentItems()) if (shulker(st) && !before.contains(shulkerPrint(st))) back.add(shulkerPrint(st));
                    return back.isEmpty() ? new Wait(0) : new Chest(chest, false, st -> shulker(st) && back.contains(shulkerPrint(st)), back.size(), "Shulker terug in de kist");
                })));
            }
            var back = new HashSet<String>();
            for (var st : Minecraft.getInstance().player.getInventory().getNonEquipmentItems()) if (shulker(st) && !before.contains(shulkerPrint(st))) back.add(shulkerPrint(st));
            if (back.isEmpty()) return new Wait(0);
            return new Chest(chest, false, st -> shulker(st) && back.contains(shulkerPrint(st)), back.size(), "Shulker terug in de kist");
        };
        return new OnFail(new Seq(List.of(
            new Later("Shulker met " + nice + " uit de kist pakken", () -> {
                before.clear();
                for (var st : Minecraft.getInstance().player.getInventory().getNonEquipmentItems()) if (shulker(st)) before.add(shulkerPrint(st));
                return new Chest(chest, true, st -> shulkerWith(st, id) && !Memory.packetItem(st), 1, "Shulker met " + nice + " uit de kist pakken").strict();
            }),
            new Later("Shulker neerzetten", () -> {
                for (var st : Minecraft.getInstance().player.getInventory().getNonEquipmentItems()) if (shulker(st) && shulkerWith(st, id) && !before.contains(shulkerPrint(st))) mine[0] = shulkerPrint(st);
                if (mine[0] == null) return new Fail("Ik kreeg geen shulker met " + nice + " uit de kist.");
                // Tot drie plekken proberen: lukt de ene niet, dan de volgende (niet meteen de shulker terugleggen).
                return new Task() {
                    final Set<BlockPos> tried = new HashSet<>(); Task cur;
                    public String titel() { return cur != null ? cur.titel() : "shulker neerzetten"; }
                    public void reset() { if (cur != null) cur.reset(); }
                    public Status tick(Minecraft c2, Hands h2) {
                        if (cur == null) {
                            spot[0] = freeSpot(c2, tried);
                            if (spot[0] == null) return Status.fail("Geen vrije plek om de shulker neer te zetten.");
                            tried.add(spot[0].immutable());
                            Log.d("SHULKER", "plek " + spot[0].toShortString() + " (poging " + tried.size() + ")");
                            cur = new PlaceAt(spot[0], st -> shulker(st) && shulkerPrint(st).equals(mine[0]), "shulker");
                        }
                        var s2 = cur.tick(c2, h2);
                        if (s2.state() == State.MISLUKT && tried.size() < 3) { Walk.stop(c2, h2); cur = null; return Status.BUSY; }
                        // Kwam hij een blok verderop terecht: vanaf nu die plek (openen, oppakken). Gezien: shulker 20 bleef staan.
                        if (s2.state() == State.KLAAR && cur instanceof PlaceAt pa && pa.elsewhere != null) { PlaceAt.MOVED.remove(spot[0]); Log.d("SHULKER", "staat op " + pa.elsewhere.toShortString() + " in plaats van " + spot[0].toShortString()); spot[0] = pa.elsewhere; }
                        return s2;
                    }
                };
            }),
            new Later("Uit de shulker halen", () -> { var ch = new Chest(spot[0], true, item(id), amount, amount + "x " + nice + " uit de shulker halen"); return enchantedToo ? ch.enchantedToo() : ch; }),
            new Later("Shulker weer oppakken", () -> pickUpShulker(spot[0], "Shulker weer oppakken")),
            new Later("Shulker terug in de kist", () -> {
                var back = new HashSet<String>();
                for (var st : Minecraft.getInstance().player.getInventory().getNonEquipmentItems()) if (shulker(st) && !before.contains(shulkerPrint(st))) back.add(shulkerPrint(st));
                if (back.isEmpty()) return new Wait(0);
                // Strikt: ging er niets in (kist vol, gezien 25-12 met 1727 iron blocks), dan is dit mislukt en zet ik hem hier neer.
                return new Chest(chest, false, st -> shulker(st) && back.contains(shulkerPrint(st)), back.size(), "Shulker terug in de kist").strict();
            }))), () -> new OnFail(putBack.get(), () -> {
                // Terugleggen lukte niet (kist vol of onbereikbaar): de shulker hier neerzetten en het zeggen, niet meenemen.
                // Na het eruit halen is de inhoud (en dus de vingerafdruk) anders: elke shulker die ik eerst niet had telt.
                var mc = Minecraft.getInstance(); boolean holding = false;
                for (var st : mc.player.getInventory().getNonEquipmentItems()) holding |= shulker(st) && !before.contains(shulkerPrint(st));
                if (!holding) return new Wait(0);
                var at = freeSpot(mc, new HashSet<>());
                if (at == null) return new Fail("Jouw shulker kon niet terug in de kist en ik vind geen plek om hem neer te zetten: hij zit in mijn inventaris.");
                Log.d("SHULKER", "terugleggen mislukt: neergezet op " + at.toShortString());
                return new Seq(List.of(new PlaceAt(at, st -> shulker(st) && !before.contains(shulkerPrint(st)), "shulker"),
                    new Fail("Jouw shulker kon niet terug in de kist; ik heb hem bij de kist neergezet (" + at.toShortString() + ").")));
            }));
    }
    /** Doet main; lukt dat niet (of hangt hij twee keer vast), dan de andere manier. */
    static final class Else implements Task {
        private Task cur; private java.util.function.Supplier<Task> other; private int stucks;
        Else(Task main, java.util.function.Supplier<Task> other) { cur = main; this.other = other; }
        public String titel() { return cur.titel(); }
        public String doing() { return cur.doing(); }
        public void reset() { cur.reset(); }
        private boolean swap(String why) {
            if (other == null) return false;
            Log.d("STAP", "lukt niet (" + why + "): " + cur.titel() + ", nu op een andere manier");
            cur = other.get(); other = null; return true;
        }
        @Override public boolean unstick(String why) { return ++stucks <= 2 && cur.unstick(why) || swap(why) || cur.unstick(why); }
        @Override public int gained(Minecraft c) { return cur.gained(c); }
        public Status tick(Minecraft c, Hands h) {
            var s = cur.tick(c, h);
            if (s.state() == State.MISLUKT && swap(s.info())) { Walk.stop(c, h); Fly.stop(c, h); return Status.BUSY; }
            return s;
        }
    }
    /** Doet main; mislukt die, dan eerst opruimen (cleanup) en daarna toch de fout van main teruggeven. */
    static final class OnFail implements Task {
        final Task main; final java.util.function.Supplier<Task> cleanup; private Task clean; private Status failed; private boolean cleaned;
        OnFail(Task main, java.util.function.Supplier<Task> cleanup) { this.main = main; this.cleanup = cleanup; }
        public String titel() { return clean != null ? clean.titel() : main.titel(); }
        public void reset() { if (clean != null) clean.reset(); else main.reset(); }
        @Override public boolean unstick(String why) { return clean == null && main.unstick(why); }
        @Override public int gained(Minecraft c) { return clean == null ? main.gained(c) : -1; }
        public Status tick(Minecraft c, Hands h) {
            // Na een volle tas is de tas nu geleegd en de shulker terug in zijn kist: deze reeks kan niet verder, dus mislukt en opnieuw plannen
            // (29-12: hij bleef voor altijd "Inventaris vol" melden, ook met plek in de tas, en vloog 10 uur heen en weer).
            if (cleaned) return failed.state() == State.OPSLAG_NODIG ? Status.fail(failed.info()) : failed;
            if (clean == null) {
                var s = main.tick(c, h);
                // Ook "inventaris vol" (OPSLAG_NODIG) en andere afbrekers: gezien dat hij met jouw shulker naar de farm vloog.
                if (s.state() == State.BEZIG || s.state() == State.KLAAR) return s;
                var back = cleanup.get();
                // Vol voordat er iets gepakt was: niets op te ruimen, na het legen gaat deze stap gewoon verder.
                if (s.state() == State.OPSLAG_NODIG && back instanceof Wait) return s;
                failed = s; Walk.stop(c, h); Hands.closeScreen(c); clean = back;
                Log.d("SHULKER", "mislukt (" + s.info() + "), shulker terug in de kist");
                return Status.BUSY;
            }
            var s = clean.tick(c, h);
            if (s.state() == State.BEZIG) return s;
            cleaned = true; return failed;
        }
    }
    /** Een neergezette shulker oppakken: breken, en dan echt wachten (en erheen lopen) tot hij in mijn inventaris zit.
     * Het item verschijnt pas een paar tikken na het breken; zonder wachten bleef hij op de grond liggen. */
    static Task pickUpShulker(BlockPos at, String titel) {
        int[] before = { -1 };
        // Pas van de lijst als hij echt opgeraapt is of weg is (26-12: de lijst werd leeg terwijl de shulkers bleven staan).
        return new Seq(List.of(
            new Later(titel, () -> { before[0] = count(Minecraft.getInstance(), Skills::shulker); return area(at, at, st -> BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath().endsWith("shulker_box"), titel); }),
            new Task() {
                int t, moveT, mode; Task move; BlockPos goal;
                public String titel() { return titel + " (oprapen)"; }
                public void reset() { move = null; }
                /** Lopen lukt niet (gezien 24-12: de shulker lag achter een hek en hij liet hem liggen): eroverheen vliegen. */
                @Override public boolean unstick(String why) { other("vast"); return true; }
                private void other(String why) { mode = mode == 0 && Fly.canFly(Minecraft.getInstance()) ? 1 : mode == 1 ? 2 : 0; move = null; moveT = 0; Log.d("SHULKER", "nog niet opgeraapt bij " + at.toShortString() + " (" + why + "), nu " + (mode == 0 ? "lopend" : mode == 1 ? "vliegend" : "van bovenaf")); }
                public Status tick(Minecraft c, Hands h) {
                    if (count(c, Skills::shulker) > before[0]) { OwnShulkers.remove(at); Walk.stop(c, h); Fly.stop(c, h); return Status.done(""); }
                    boolean there = !c.level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(10), e -> shulker(e.getItem())).isEmpty();
                    // Zolang hij er ligt geef ik niet op (een item verdwijnt pas na 5 minuten); ligt er niets, dan na 20 s wel.
                    if (++t > 20 * (there ? 240 : 20)) { Walk.stop(c, h); Log.d("SHULKER", "na breken niet opgeraapt bij " + at.toShortString()); return Status.fail("De shulker bij " + at.toShortString() + " kwam niet in mijn inventaris."); }
                    var p = c.player;
                    var items = c.level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(10), e -> shulker(e.getItem()));
                    if (items.isEmpty()) return Status.BUSY;
                    var near = items.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).get();
                    // Dichtbij en op dezelfde hoogte: even wachten tot hij opgeraapt is. Ligt hij lager (gezien: één blok lager
                    // dan waar ik stond, nooit opgeraapt), dan erheen tot op het blok zelf.
                    if (near.distanceToSqr(p) < 1.2 && Math.abs(near.getY() - p.getY()) < .6 && ++moveT < 60) return Status.BUSY;
                    if (++moveT > 20 * 8) { Walk.stop(c, h); Fly.stop(c, h); other("8 s niet gelukt"); return Status.BUSY; }
                    var q = near.blockPosition();
                    if (move == null || goal.distSqr(q) > 1) {
                        goal = q;
                        move = mode == 0 ? new Walk(q, .2, null) : mode == 1 ? FlyRoute.of(c, q, titel)
                            : new Seq(List.of(FlyRoute.of(c, q.above(3), titel), new Later(titel, () -> { var f = Fly.to(Minecraft.getInstance(), q.getX(), q.getY(), q.getZ(), titel).precise(.2); f.raw = true; return f; })));
                    }
                    var s = move.tick(c, h);
                    if (s.state() == State.MISLUKT) { Walk.stop(c, h); Fly.stop(c, h); other(s.info()); } else if (s.state() == State.KLAAR) move = null;
                    return Status.BUSY;
                }
            }));
    }
    static final class Fail implements Task {
        final String why; Fail(String why) { this.why = why; }
        public String titel() { return why; }
        public void reset() {}
        public Status tick(Minecraft c, Hands h) { return Status.fail(why); }
    }
    static final class Later implements Task {
        private final java.util.function.Supplier<Task> make; private final String titel; private Task t;
        Later(String titel, java.util.function.Supplier<Task> make) { this.titel = titel; this.make = make; }
        public String titel() { return t == null ? titel : t.titel(); }
        public String doing() { return t == null ? titel : t.doing(); }
        @Override public boolean unstick(String why) { return t != null && t.unstick(why); }
        @Override public int gained(Minecraft c) { return t == null ? -1 : t.gained(c); }
        public void reset() { if (t != null) t.reset(); }
        public Status tick(Minecraft c, Hands h) { if (t == null) t = make.get(); return t.tick(c, h); }
    }

    /** Taken na elkaar. */
    static final class Seq implements Task {
        private final List<Task> tasks; private int i;
        @Override public boolean unstick(String why) { return i < tasks.size() && tasks.get(i).unstick(why); }
        @Override public int gained(Minecraft c) { return i < tasks.size() ? tasks.get(i).gained(c) : -1; }
        Seq(List<Task> tasks) { this.tasks = new ArrayList<>(tasks); }
        public String titel() { return tasks.isEmpty() ? "" : tasks.get(Math.min(i, tasks.size() - 1)).titel(); }
        public String doing() { return tasks.isEmpty() ? "" : tasks.get(Math.min(i, tasks.size() - 1)).doing(); }
        public void reset() { if (i < tasks.size()) tasks.get(i).reset(); }
        private int logged = -1;
        public Status tick(Minecraft c, Hands h) {
            if (tasks.isEmpty() || i >= tasks.size()) return Status.done("");
            if (logged != i) { logged = i; Log.d("STAP", (i + 1) + "/" + tasks.size() + " begint: " + tasks.get(i).titel()); }
            var s = tasks.get(i).tick(c, h);
            if (s.state() != State.BEZIG) Log.d("STAP", (i + 1) + "/" + tasks.get(i).getClass().getSimpleName() + " " + s.state() + (s.info() == null || s.info().isEmpty() ? "" : ": " + s.info()) + " (" + tasks.get(i).titel() + ")");
            if (s.state() == State.KLAAR && i < tasks.size() - 1) { i++; return Status.BUSY; }
            return s;
        }
    }

    // ------------------------------------------------------------------ repareren in de xp-farm
    /** Is dit gereedschap bijna op? (15% of minder over, of hooguit 40 keer gebruiken) */
    static boolean worn(int max, int damage) { return max > 0 && (max - damage <= Math.max(40, max * .15)); }
    /** Weer goed genoeg om verder te werken. */
    static boolean repaired(int max, int damage) { return max > 0 && max - damage >= max * .95; }
    static boolean mending(ItemStack s) {
        return net.minecraft.world.item.enchantment.EnchantmentHelper.has(s, net.minecraft.world.item.enchantment.EnchantmentEffectComponents.REPAIR_WITH_XP);
    }
    /** Is deze plek een xp-farm? ("xp farm", "xpfarm", "ervaring", "mob farm") */
    static boolean xpFarm(String name) {
        String n = name.toLowerCase(Locale.ROOT);
        return n.contains("xp") || n.contains("ervaring") || n.contains("exp") || n.contains("mob farm") || n.contains("mobfarm");
    }
    /** Staat in de xp-farm met het versleten gereedschap in de hand en slaat de mobs, zoals jij: richten, wachten tot de
     * aanval weer vol is, dan slaan. Mending herstelt het met de xp. Klaar als het weer (bijna) heel is. */
    static final class Repair implements Task {
        /** De xp-farm gaf twee keer niets: tot dan niet opnieuw heen. */
        static volatile long dryUntil; static int dryTries;
        static boolean dry() { return System.currentTimeMillis() < dryUntil; }
        private final Item item; private final Memory.Spot spot; private int ticks, idle, blind; private ToHotbar fetch;
        private final net.minecraft.world.entity.EquipmentSlot armor;
        Repair(Item item, Memory.Spot spot) { this.item = item; this.spot = spot; this.armor = null; }
        /** Armor repareren: hij draagt het al, en slaat met zijn wapen. */
        Repair(net.minecraft.world.entity.EquipmentSlot armor, Memory.Spot spot) { this.item = null; this.spot = spot; this.armor = armor; }
        /** Levels halen in de xp-farm (voor enchanten): slaan tot ik dit level heb. */
        private int levels = -1;
        static Repair levels(int lv, Memory.Spot spot) { var r = new Repair((Item) null, spot); r.levels = lv; return r; }
        public String titel() { return levels > 0 ? "Levels halen in de xp-farm (" + Minecraft.getInstance().player.experienceLevel + "/" + levels + ")" : "Repareren in de xp-farm (" + (armor == net.minecraft.world.entity.EquipmentSlot.OFFHAND ? "tool in de offhand" : armor != null ? "armor" : BuiltInRegistries.ITEM.getKey(item).getPath()) + ")"; }
        public void reset() { fetch = null; idle = 0; }
        /** Zo lang mag de slijtage gelijk blijven. */
        static final long NO_GAIN = 3 * 60_000;
        private int least = Integer.MAX_VALUE; private long leastT;
        /** Al 3 minuten niets minder versleten? Dan gaat de xp ergens anders heen of komt er geen: verder met het werk (28-12: negen
         * minuten vechten, level 8 naar 44, en de pickaxe bleef even versleten). */
        private Status noGain(Minecraft c, Hands h, int damage) {
            long now = System.currentTimeMillis();
            if (damage < least) { least = damage; leastT = now; return null; }
            if (!stale(now, leastT)) return null;
            h.hold(c, Hands.Key.AANVAL, false); dryUntil = now + 10 * 60_000; dryTries = 0;
            return Status.fail("Drie minuten in de xp-farm en er is niets gerepareerd; ik ga verder en probeer het later weer.");
        }
        static boolean stale(long now, long since) { return now - since > NO_GAIN; }
        /** Tijdens het repareren zijn de mobs in de farm het werk: Repair slaat ze zelf, met het gereedschap dat de xp moet krijgen. Pas bij
         * te weinig levens gaat verdedigen voor. */
        static boolean work(boolean repairing, float hp) { return repairing && hp >= 12; }
        public Status tick(Minecraft c, Hands h) {
            var p = c.player;
            if (fetch != null) { var s = fetch.tick(c, h); if (s.state() == State.BEZIG) return s; fetch = null; if (s.state() == State.MISLUKT) return s; }
            // Niet op de plek (gezien: na een val 115 blocks lager in zee bleef hij "levels halen"): meteen stoppen.
            if (spot != null && (p.isInWater() || p.position().distanceTo(new Vec3(spot.x(), spot.y(), spot.z())) > 1.5)) {
                h.hold(c, Hands.Key.AANVAL, false);
                return Status.fail("Ik sta niet op de plek in de xp farm" + (p.isInWater() ? " (in het water)" : "") + ".");
            }
            var inv = p.getInventory();
            int slot = -1;
            if (levels > 0) {
                if (p.experienceLevel >= levels) { h.hold(c, Hands.Key.AANVAL, false); return Status.done("Level " + p.experienceLevel + " gehaald in de xp-farm."); }
                // Het zwaard uit de inventaris naar de hotbar (timon slaat de guardians met zijn diamond sword).
                // Liefst het zwaard (gezien: hij sloeg met de axe terwijl het zwaard in de inventaris lag).
                boolean swordInBar = false; for (int k = 0; k < 9; k++) if (BuiltInRegistries.ITEM.getKey(inv.getItem(k).getItem()).getPath().endsWith("_sword") && !mine(inv.getItem(k))) swordInBar = true;
                if (!swordInBar) for (int k = 9; k < 36; k++) if (BuiltInRegistries.ITEM.getKey(inv.getItem(k).getItem()).getPath().endsWith("_sword") && !mine(inv.getItem(k))) { fetch = new ToHotbar(k); return Status.BUSY; }
                // Weinig levens: niet blijven staan (gezien 23-12: van 20 naar 5).
                if (p.getHealth() <= 8) { h.hold(c, Hands.Key.AANVAL, false); return Status.fail("Te weinig levens in de xp-farm (" + (int) p.getHealth() + ")."); }
                if (weapon(c) < 0) for (int k = 9; k < 36; k++) { var st = inv.getItem(k); String sid = BuiltInRegistries.ITEM.getKey(st.getItem()).getPath(); if (!mine(st) && (sid.endsWith("_sword") || sid.endsWith("_axe"))) { fetch = new ToHotbar(k); return Status.BUSY; } }
                int w = weapon(c);
                if (w >= 0 && inv.getSelectedSlot() != w) { h.hotbar(c, w); return Status.BUSY; }
                return hit(c, h);
            }
            if (armor != null) {
                var a = p.getItemBySlot(armor);
                if (a.isEmpty()) return Status.fail("De armor is weg.");
                if (p.getHealth() <= 8) { h.hold(c, Hands.Key.AANVAL, false); return Status.fail("Te weinig levens in de xp-farm (" + (int) p.getHealth() + ")."); }
                if (repaired(a.getMaxDamage(), a.getDamageValue())) { h.hold(c, Hands.Key.AANVAL, false); return Status.done("Armor gerepareerd in de xp-farm."); }
                var stuck = noGain(c, h, a.getDamageValue()); if (stuck != null) return stuck;
                int w = weapon(c);
                if (w < 0 || !BuiltInRegistries.ITEM.getKey(inv.getItem(w).getItem()).getPath().endsWith("_sword")) for (int k = 9; k < 36; k++) if (!mine(inv.getItem(k)) && BuiltInRegistries.ITEM.getKey(inv.getItem(k).getItem()).getPath().endsWith("_sword")) { fetch = new ToHotbar(k); return Status.BUSY; }
                if (w >= 0 && inv.getSelectedSlot() != w) { h.hotbar(c, w); return Status.BUSY; }
                return hit(c, h);
            }
            for (int i = 0; i < 36; i++) { var s = inv.getItem(i); if (s.is(item) && s.isDamageableItem() && mending(s) && (slot < 0 || s.getDamageValue() > inv.getItem(slot).getDamageValue())) slot = i; }
            if (slot < 0) return Status.fail("Het gereedschap is weg.");
            var stack = inv.getItem(slot);
            if (repaired(stack.getMaxDamage(), stack.getDamageValue())) { h.hold(c, Hands.Key.AANVAL, false); return Status.done("Gereedschap gerepareerd in de xp-farm."); }
            if (p.getHealth() <= 8) { h.hold(c, Hands.Key.AANVAL, false); return Status.fail("Te weinig levens in de xp-farm (" + (int) p.getHealth() + ")."); }
            var stuck = noGain(c, h, stack.getDamageValue()); if (stuck != null) return stuck;
            if (slot >= 9) { fetch = new ToHotbar(slot); return Status.BUSY; }
            if (inv.getSelectedSlot() != slot) { h.hotbar(c, slot); return Status.BUSY; }
            return hit(c, h);
        }
        /** De dichtstbijzijnde mob in slagbereik slaan als de slag vol is. */
        private Status hit(Minecraft c, Hands h) {
            var p = c.player;
            if (++ticks > 20 * 60 * (levels > 0 ? 20 : 6)) return levels > 0 ? Status.fail("20 minuten in de xp-farm en nog geen level " + levels + ".") : Status.done("Zes minuten in de xp-farm gestaan; ik ga verder.");
            // Dichtstbijzijnde vijandige mob binnen slagbereik.
            LivingEntity best = null; double bd = 3.2 * 3.2;
            // Ook zonder vrije zichtlijn meenemen (gezien: de guardians zitten achter een randje; door de kier raak je ze wel).
            // Of de klap raakt, beslist het richtkruis hieronder. Met zichtlijn gaat voor.
            for (var e : c.level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(4), e -> e instanceof net.minecraft.world.entity.monster.Enemy && e.isAlive())) {
                double d = e.distanceToSqr(p.getEyePosition()) + (p.hasLineOfSight(e) ? 0 : 4);
                if (d < bd + 4) { if (d < bd) { bd = d; best = e; } }
            }
            if (best == null && spot != null && c.hitResult instanceof EntityHitResult eh && eh.getEntity() instanceof net.minecraft.world.entity.monster.Enemy && eh.getEntity() instanceof LivingEntity le) best = le;
            if (best == null) {
                h.hold(c, Hands.Key.AANVAL, false);
                if (spot != null) turn(c, spot.yaw(), spot.pitch(), 1.5); // jouw kijkrichting in de farm
                if (++idle > 20 * 60) {
                    // Twee keer op rij niets: de farm geeft nu niets (uit, mob switch). 10 minuten niet opnieuw, en het jou zeggen.
                    // Ook na één keer even niet opnieuw (gezien 25-12: terug naar het werk en 2,5 min later weer naar de lege farm).
                    if (++dryTries >= 2) { dryUntil = System.currentTimeMillis() + 10 * 60_000; dryTries = 0; } else dryUntil = System.currentTimeMillis() + 5 * 60_000;
                    return Status.fail("Geen mobs in de xp-farm gezien. Staat de farm aan en sta ik op de goede plek?");
                }
                return Status.BUSY;
            }
            idle = 0;
            // Elke mob in het richtkruis telt. Lukt richten op de dichtstbijzijnde 2 s niet (glas of een randje ertussen):
            // dan een tijdje jouw kijkrichting uit de farm, door de kier waar jij slaat.
            boolean onAny = c.hitResult instanceof EntityHitResult eh && eh.getEntity() instanceof net.minecraft.world.entity.monster.Enemy;
            if (onAny) blind = 0; else blind++;
            if (spot != null && blind % 120 > 40) turn(c, spot.yaw(), spot.pitch(), 1.5);
            else look(c, best.getBoundingBox().getCenter(), 4);
            if (onAny && p.getAttackStrengthScale(0) >= .95f) h.tap(c, Hands.Key.AANVAL);
            return Status.BUSY;
        }
    }

    // ------------------------------------------------------------------ verdedigen
    /** Een vijandige mob die mij aanvalt of op mij afkomt: geen villagers, dieren, tamme dieren of mobs met een naam,
     * en neutrale mobs (zombified piglins, endermen) alleen als ze mij al als doel hebben. */
    static boolean attacker(net.minecraft.world.entity.player.Player p, net.minecraft.world.entity.Entity e) {
        if (!(e instanceof LivingEntity le) || !le.isAlive() || !(e instanceof net.minecraft.world.entity.monster.Enemy)) return false;
        if (e.hasCustomName()) return false;
        if (e instanceof net.minecraft.world.entity.OwnableEntity o && o.getOwnerReference() != null) return false;
        boolean targets = e instanceof net.minecraft.world.entity.Mob m && m.getTarget() == p;
        // De server stuurt niet door op wie een mob het gemunt heeft. Wel of hij aanvalt (armen of boog omhoog, creeper die
        // sist) en wie mij net raakte. Daardoor verdedigde hij zich nooit (gezien 25-12 bij het lava scheppen).
        if (targets || p.getLastHurtByMob() == le) return true;
        var hurt = p.getLastDamageSource(); if (hurt != null && hurt.getEntity() == le) return true;
        if (e instanceof net.minecraft.world.entity.monster.Creeper cr && cr.getSwellDir() > 0) return true;
        return e instanceof net.minecraft.world.entity.Mob m2 && m2.isAggressive() && p.hasLineOfSight(le);
    }
    static List<LivingEntity> attackers(Minecraft c, double r) {
        var p = c.player;
        return c.level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> attacker(p, e));
    }
    /** Mobs die mij vanzelf aanvallen zodra ze mij zien. Een zombie heft zijn armen maar af en toe, dus alleen daarop letten was te
     * weinig (gezien 25-12: klaar met vechten terwijl de zombies er nog stonden, van 19 naar 7 levens). */
    static boolean hostile(net.minecraft.world.entity.player.Player p, net.minecraft.world.entity.Entity e) {
        // Een phantom is geen Monster (30-12: die telde pas mee als hij al geraakt had).
        if (e instanceof net.minecraft.world.entity.monster.Phantom ph) return ph.isAlive() && !ph.hasCustomName() && p.hasLineOfSight(ph);
        return e instanceof net.minecraft.world.entity.monster.Monster m && m.isAlive() && !m.hasCustomName() && !(e instanceof net.minecraft.world.entity.NeutralMob) && p.hasLineOfSight(m);
    }
    static List<LivingEntity> threats(Minecraft c, double r) {
        var p = c.player;
        return c.level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r), e -> e.distanceTo(p) <= r && (attacker(p, e) || hostile(p, e)));
    }
    /** Moet ik weg in plaats van vechten? Weinig levens, of een creeper die gaat ontploffen. */
    static boolean mustFlee(float hp, int near, boolean creeper) { return creeper || near > 0 && hp <= 12 || near >= 4 && hp <= 16 || hp <= 6; }
    /** Een witch gooit tot 10 blokken ver en maakt mij ook op de vlucht dood (1-1: van 19 naar 0 terwijl hij ernaast at). Met een paar klappen is ze dood,
     * dus altijd erop af zolang ik een wapen heb en haar zie. De dichtstbijzijnde, of null. */
    static LivingEntity witch(Minecraft c, double r) {
        if (weapon(c, 36) < 0) return null; var p = c.player; LivingEntity best = null;
        // Gewond met ook nog andere mobs om mij heen: dan is weggaan beter.
        if (p.getHealth() < 10 && threats(c, 6).stream().filter(e -> !(e instanceof net.minecraft.world.entity.monster.Witch)).count() >= 2) return null;
        // Hoog in de lucht onderweg: gewoon doorvliegen, niet naar beneden vallen.
        boolean grond = p.onGround(); for (int i = 1; i <= 3 && !grond; i++) { var q = p.blockPosition().below(i); grond = !c.level.getBlockState(q).getCollisionShape(c.level, q).isEmpty(); }
        if (!grond) return null;
        for (var w : c.level.getEntitiesOfClass(net.minecraft.world.entity.monster.Witch.class, p.getBoundingBox().inflate(r), e -> e.isAlive() && !e.hasCustomName() && e.distanceTo(p) <= r && p.hasLineOfSight(e) && System.currentTimeMillis() > Defend.heksWeg))
            if (best == null || w.distanceToSqr(p) < best.distanceToSqr(p)) best = w;
        return best;
    }
    /** Onder een dak: eerder weg dan bij 8 levens. Onder de 10 vecht ik niet meer, en met drie of meer mobs of zonder wapen is 12 al laag genoeg (1-1). */
    static boolean binnenWeg(float hp, int near, boolean wapen) { return hp < 10 || hp <= 12 && (near >= 3 || near > 0 && !wapen); }
    static boolean openUp(Minecraft c) { return Fly.canFly(c) && c.level.canSeeSky(c.player.blockPosition().above()) && Unstuck.headroom(c, c.player.blockPosition()) >= 6; }
    /** Weg van de mobs: recht omhoog buiten bereik, daar eten en wachten tot ik weer genoeg levens heb. Kan dat niet (onder de
     * grond), dan blijf ik staan en eet ik, en vecht ik zodra er iets dichtbij komt. */
    static final class Flee implements Task {
        private Task up; private Eat eat; private int t, upT, moves; private double fromY; private boolean high;
        static volatile long ended; private static volatile long stuckT;
        /** Mag ik (weer) vluchten? Na een vlucht 5 s niet, na een mislukte 25 s niet: dan is vechten beter dan heen en weer. Een sissende creeper gaat altijd voor. */
        static boolean again(boolean creeper) { long now = System.currentTimeMillis(); return now - ended > 5000 && (creeper || now > stuckT); }
        public String titel() { return "Weg van de mobs, eerst weer levens"; }
        public String doing() { return schuil != null ? schuil.doing() : high ? "wacht op levens" : "omhoog"; }
        public void reset() { up = null; eat = null; }
        /** Genoeg hersteld? Pas als ik bijna heel ben: bij 16 levens stond hij meteen weer tussen dezelfde mobs (25-12: 2,5 min heen en weer).
         * Kan ik niet genezen (geen eten), dan na een halve minuut. */
        static boolean healed(float hp, boolean canHeal, int ticks) { return hp >= 19 || !canHeal && ticks > 20 * 30; }
        private Status end(Minecraft c, Hands h, boolean safe) {
            h.hold(c, Hands.Key.GEBRUIK, false); Walk.stop(c, h); Fly.stop(c, h); ended = System.currentTimeMillis(); if (!safe) stuckT = ended + 25_000;
            Log.d("VEILIG", "klaar met vluchten na " + t / 20 + " s: " + (int) c.player.getHealth() + " levens" + (safe ? "" : ", ik kwam er niet weg en vecht verder")); return Status.done("");
        }
        /** Opzij weg van het midden van de mobs, en hoger. */
        private static BlockPos away(Minecraft c, List<LivingEntity> mobs) {
            var p = c.player; double x = 0, z = 0; for (var m : mobs) { x += p.getX() - m.getX(); z += p.getZ() - m.getZ(); }
            double d = Math.hypot(x, z); if (d < .1) { x = 1; z = 0; d = 1; }
            return BlockPos.containing(p.getX() + x / d * 24, p.getY() + 12, p.getZ() + z / d * 24);
        }
        private Schuil schuil;
        @Override public boolean unstick(String why) { return schuil != null && schuil.unstick(why); }
        public Status tick(Minecraft c, Hands h) {
            var p = c.player;
            if (schuil == null && (t == 0 || t % 10 == 0) && Schuil.moet(c)) { up = null; eat = null; Fly.stop(c, h); schuil = new Schuil(); }
            if (schuil != null) { t++; if (schuil.tick(c, h).state() == State.BEZIG) return Status.BUSY; schuil = null; return end(c, h, true); }
            if (++t > 20 * 120) return end(c, h, true);
            if (t == 1) { h.releaseAll(c); fromY = p.getY(); if (openUp(c)) up = Fly.to(c, p.getBlockX(), p.getBlockY() + 24, p.getBlockZ(), "Weg van de mobs");
                // In een grot (27-12: creeper, daarna stil hangen terwijl een skeleton schoot): langs de weg naar boven naar buiten.
                else if (DigOut.deep(c)) { up = DigOut.toSurface(); Log.d("VEILIG", "vluchten uit de grot: naar boven"); } }
            if (up != null) {
                if (up.tick(c, h).state() == State.BEZIG && ++upT < 20 * 15) return Status.BUSY;
                up = null; upT = 0; Fly.stop(c, h); high = high || p.getY() - fromY > 8;
            }
            // Nog mobs vlakbij: niet opgeven maar verder weg, hooguit drie keer.
            var near = threats(c, high ? 6 : 10);
            if (!near.isEmpty()) {
                if (Fly.canFly(c) && moves++ < 3 && Unstuck.headroom(c, p.blockPosition()) >= 3) { h.hold(c, Hands.Key.GEBRUIK, false); eat = null; var q = away(c, near); up = FlyRoute.of(c, q, "Weg van de mobs"); Log.d("VEILIG", "nog " + near.size() + " mobs dichtbij, verder weg naar " + q.toShortString()); return Status.BUSY; }
                // Geen ruimte om te vliegen: lopend weg van de mobs, hooguit drie keer.
                if (moves++ < 3) { h.hold(c, Hands.Key.GEBRUIK, false); eat = null; var q = away(c, near); var w = new Walk(new BlockPos(q.getX(), p.getBlockY(), q.getZ()), 2.0, null); w.quick = true; up = w; Log.d("VEILIG", "geen ruimte om te vliegen: lopend weg naar " + q.toShortString()); return Status.BUSY; }
                // Te weinig levens om te vechten: dan blijven eten, ook als ze me raken (30-12: niet eten en niet vechten, eten bleef op 11).
                boolean etend = p.getHealth() < 10 && p.getFoodData().getFoodLevel() < 20 && count(c, Skills::food) > 0;
                if (!etend && !threats(c, high ? 3 : 6).isEmpty()) return end(c, h, false);
            }
            if (eat != null) { if (eat.tick(c, h).state() == State.BEZIG) return Status.BUSY; eat = null; }
            int food = p.getFoodData().getFoodLevel(); boolean has = count(c, Skills::food) > 0;
            if (healed(p.getHealth(), has || food >= 18, t)) return end(c, h, true);
            if (food < 20 && has) eat = new Eat();
            return Status.BUSY;
        }
    }
    /** Beste wapen in de hotbar: zwaard, anders bijl, anders wat ik vasthoud. */
    static int weapon(Minecraft c) { return weapon(c, 9); }
    /** Ook in de rest van de tas (36): zit het sword daar, dan pak ik het eerst. Met de bow slaan doet bijna niets (1-1: 1,9 levens over). */
    static int weapon(Minecraft c, int slots) {
        var inv = c.player.getInventory(); int best = -1; double bs = 0;
        for (int i = 0; i < slots; i++) {
            var s = inv.getItem(i); if (s.isEmpty() || mine(s)) continue;
            String id = BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
            double sc = id.endsWith("_sword") ? 10 : id.endsWith("_axe") ? 8 : id.equals("trident") || id.equals("mace") ? 9 : 0;
            if (sc == 0) continue;
            sc += id.startsWith("netherite") ? .5 : id.startsWith("diamond") ? .4 : id.startsWith("iron") ? .3 : 0;
            if (sc > bs) { bs = sc; best = i; }
        }
        return best;
    }
    /** Slaat mobs die mij aanvallen dood, zoals een speler: wapen pakken, richten, wachten tot de slag vol is, slaan.
     * Klaar als er twee seconden niemand meer aanvalt, of na 40 seconden. */
    static final class Defend implements Task {
        private int ticks, calm, far, switched = -1, heksT, pakT, schutT; private ToHotbar pak; private Walk naar; private BlockPos naarPlek;
        /** Tot dan geen witch meer achterna: ik kwam er 15 s niet bij, dus dan is vluchten beter. */
        static volatile long heksWeg;
        /** Wanneer het laatste gevecht klaar was. */
        static volatile long ended;
        /** Net gestopt omdat ik er niet bij kon (een skeleton op afstand): even gewoon doorwerken. */
        static volatile long quiet;
        /** Anderhalve minuut gevochten en er komen er steeds meer (een farm): een halve minuut gewoon doorgaan met waar ik mee bezig was,
         * bijvoorbeeld weggaan (28-12: hij bleef vechten terwijl hij naar de base moest). */
        static volatile long tired;
        public String titel() { return "Mobs verjagen die mij aanvallen"; }
        public void reset() { ticks = 0; calm = 0; }
        public Status tick(Minecraft c, Hands h) {
            var p = c.player;
            if (++ticks > 20 * 90) { h.hold(c, Hands.Key.AANVAL, false); tired = System.currentTimeMillis() + 30_000; Log.d("VEILIG", "na 90 s vechten komen er nog steeds mobs: ik ga door met mijn werk"); return Status.done(""); }
            // Weinig levens: niet doorvechten, dan kan vluchten en eten weer (27-12: van 16 naar 2,7 tussen vier guardians).
            var heks = witch(c, 14);
            if (heks == null && p.getHealth() < 10 && Flee.again(false)) { pak = null; if (naar != null) { naar = null; Walk.stop(c, h); } h.hold(c, Hands.Key.AANVAL, false); h.hold(c, Hands.Key.VOORUIT, false); Log.d("VEILIG", "nog " + (int) p.getHealth() + " levens: stoppen met vechten"); return Status.fail("Te weinig levens om door te vechten."); }
            // Het wapen zit niet in de hotbar: eerst pakken, daarna pas slaan. Hooguit drie keer.
            if (pak != null) { if (pak.tick(c, h).state() == State.BEZIG) return Status.BUSY; pak = null; }
            if (weapon(c) < 0 && pakT < 3) { int ver = weapon(c, 36); if (ver >= 9) { pakT++; h.hold(c, Hands.Key.GEBRUIK, false); h.hold(c, Hands.Key.VOORUIT, false); if (naar != null) { naar = null; Walk.stop(c, h); } Log.d("VEILIG", "mijn wapen zit in de tas: eerst pakken"); pak = ToHotbar.wapen(ver); return Status.BUSY; } }
            LivingEntity best = null; double bd = 1e9;
            for (var e : threats(c, schutT > 0 ? 14 : 8)) { double d = e.distanceToSqr(p.getEyePosition()); if (d < bd && p.hasLineOfSight(e)) { bd = d; best = e; } }
            // Een mob die tegen mij aan staat eerst; anders de witch.
            if (heks != null && (best == null || bd > 3 * 3)) { best = heks; bd = heks.distanceToSqr(p.getEyePosition()); }
            if (best == null) { if (naar != null) { naar = null; Walk.stop(c, h); } h.hold(c, Hands.Key.VOORUIT, false); if (++calm > 40) { ended = System.currentTimeMillis(); return Status.done(""); } return Status.BUSY; }
            calm = 0;
            int w = weapon(c);
            if (w >= 0 && p.getInventory().getSelectedSlot() != w && (w != switched || ticks % 10 == 0)) { h.hold(c, Hands.Key.GEBRUIK, false); h.hotbar(c, w); switched = w; return Status.BUSY; } // opnieuw als het wapen niet in de hand kwam (gezien: hij vocht met een porkchop)
            // Naar de witch toe lopen, ook om een hoek of een trapje op.
            if (heks != null && best == heks && bd > 3.2 * 3.2) {
                if (++heksT > 20 * 15) { heksWeg = System.currentTimeMillis() + 20_000; naar = null; Walk.stop(c, h); Log.d("VEILIG", "ik kom niet bij de witch"); return Status.done(""); }
                if (Fly.flying(c)) Fly.stop(c, h);
                var q = heks.blockPosition();
                if (naar == null || naarPlek.distSqr(q) > 4) { if (naar == null) Log.d("VEILIG", "op de witch af (" + (int) Math.sqrt(bd) + " blokken, " + (int) p.getHealth() + " levens)"); naar = new Walk(q, 1.5, "de witch"); naar.quick = true; naarPlek = q; }
                if (naar.tick(c, h).state() != State.BEZIG) naar = null;
                return Status.BUSY;
            }
            // Een skeleton schiet van afstand: er ook om een hoek heen, hooguit 8 s. Niet in de nether, daar is lava.
            if (best instanceof net.minecraft.world.entity.monster.skeleton.AbstractSkeleton && bd > 3.2 * 3.2 && c.level.dimension().equals(net.minecraft.world.level.Level.OVERWORLD) && p.onGround() && !World.hot(c.level, p.blockPosition()) && !World.hot(c.level, best.blockPosition())) {
                if (++schutT > 20 * 8) { schutT = 0; naar = null; Walk.stop(c, h); quiet = System.currentTimeMillis() + 15_000; Log.d("VEILIG", "ik kom niet bij de skeleton"); return Status.done(""); }
                var q = best.blockPosition();
                if (naar == null || naarPlek.distSqr(q) > 4) { naar = new Walk(q, 1.5, "de skeleton"); naar.quick = true; naarPlek = q; }
                if (naar.tick(c, h).state() != State.BEZIG) naar = null;
                return Status.BUSY;
            }
            if (naar != null) { naar = null; Walk.stop(c, h); }
            look(c, best.getBoundingBox().getCenter(), 4);
            // Heb ik hem in het vizier, dan is hij binnen bereik: meteen slaan. Een creeper gaat binnen 3 blokken sissen, dus niet wachten tot hij
            // tegen mij aan staat; elke klap duwt hem weer weg.
            boolean onMob = c.hitResult instanceof EntityHitResult eh && eh.getEntity() == best;
            if (bd > 3.0 * 3.0 && !onMob) {
                // Komt hij niet naar mij toe (een schutter, of een zombie die iets anders zoekt): erheen als dat veilig kan. Lukt het na 6 s niet, dan door met het werk.
                boolean go = !(best instanceof net.minecraft.world.entity.monster.Creeper) && (best instanceof net.minecraft.world.entity.monster.RangedAttackMob || far > 30) && p.onGround() && Math.abs(best.getY() - p.getY()) < 1.5 && !World.hot(c.level, p.blockPosition()) && !World.hot(c.level, best.blockPosition());
                h.hold(c, Hands.Key.VOORUIT, go);
                if (++far > 120) { h.hold(c, Hands.Key.VOORUIT, false); quiet = System.currentTimeMillis() + 15_000; return Status.done(""); }
                return Status.BUSY;
            }
            h.hold(c, Hands.Key.VOORUIT, false); far = 0; // wacht tot hij dichtbij is, niet achter hem aan rennen
            if (onMob && p.getAttackStrengthScale(0) >= .9f) h.tap(c, Hands.Key.AANVAL);
            return Status.BUSY;
        }
    }

    // ------------------------------------------------------------------ slapen
    /** Is het nacht (of onweer), zodat je in een bed kunt? */
    static boolean night(Minecraft c) {
        return c.level != null && c.level.dimension().identifier().toString().equals("minecraft:overworld") && (c.level.isDarkOutside() || c.level.isThundering());
    }
    /** Een vrij bed binnen r blokken waar ook een van je kisten vlakbij staat (je eigen bed bij de basis, geen villagerbed). */
    static BlockPos bed(Minecraft c, int r, Predicate<BlockPos> ok) {
        var me = c.player.blockPosition(); BlockPos best = null; double bd = 1e18;
        for (var q : BlockPos.betweenClosed(me.offset(-r, -8, -r), me.offset(r, 8, r))) {
            var st = c.level.getBlockState(q);
            if (!st.is(net.minecraft.tags.BlockTags.BEDS)) continue;
            if (st.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.OCCUPIED) && st.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.OCCUPIED)) continue;
            // Liefst een bed onder de open lucht: uit een hutje vliegt hij na het slapen tegen het dak (gezien bij base1).
            double d = q.distSqr(me) + (c.level.canSeeSky(q.above()) ? 0 : 10_000);
            if (d < bd && ok.test(q)) { bd = d; best = q.immutable(); }
        }
        return best;
    }
    /** Slapen tot het ochtend is (timon 23-12: 's nachts eerst slapen, dan hoeft hij niet zo veel mobs te killen).
     * Lukt het niet (mobs in de buurt, andere spelers wakker), dan gewoon door; nooit blijven hangen. */
    static final class Sleep implements Task {
        final BlockPos bed; private Task fly; private boolean flown; private Walk walk; private int ticks, inBed, clicks, bedStill, flyT; private double bedBest;
        /** Bedden waar ik niet bij kwam: een half uur niet opnieuw proberen (24-12: 42 s kwijt aan het begin van een opdracht). */
        private static final Map<BlockPos, Long> AWAY = new java.util.concurrent.ConcurrentHashMap<>();
        static boolean skip(BlockPos bed) { return AWAY.entrySet().stream().anyMatch(e -> e.getKey().closerThan(bed, 1.5) && System.currentTimeMillis() - e.getValue() < 30 * 60_000); }
        private Status giveUp() { AWAY.put(bed.immutable(), System.currentTimeMillis()); return Status.done(""); }
        Sleep(BlockPos bed) { this.bed = bed; }
        public String titel() { return "Slapen tot het ochtend is"; }
        public void reset() { walk = null; }
        public Status tick(Minecraft c, Hands h) {
            var p = c.player;
            if (++ticks > 20 * 90) { wake(c); return Status.done(""); }
            if (p.isSleeping()) {
                // Op een server met meer spelers gaat de nacht alleen voorbij als genoeg anderen ook slapen.
                if (++inBed > 20 * 20 && night(c)) { wake(c); Log.d("SLAPEN", "de nacht ging niet voorbij, ik ga door"); return Status.done(""); }
                return Status.BUSY;
            }
            if (inBed > 0) { Log.d("SLAPEN", "wakker, het is ochtend"); return Status.done(""); }
            if (!night(c)) return Status.done("");
            // Verder weg: vliegen tot voor de deur (gezien: 22 s lopen naar het bed en terug, midden in een vlucht).
            if (fly != null) {
                var s = fly.tick(c, h);
                if (s.state() == State.BEZIG) { ticks--; if (++flyT < 20 * 30) return s; }
                fly = null; Fly.stop(c, h); return Status.BUSY;
            }
            if (!flown) {
                flown = true;
                if (Fly.canFly(c) && c.player.blockPosition().distSqr(bed) > 12 * 12) {
                    var door = c.level.canSeeSky(bed.above()) ? bed : null;
                    for (var d : Direction.Plane.HORIZONTAL) for (int k = 1; k <= 2 && door == null; k++) {
                        var q = bed.relative(d, k);
                        if (c.level.getBlockState(q).getCollisionShape(c.level, q).isEmpty()) door = Go.toSky(c, World.node(q), World.node(c.player.blockPosition()));
                    }
                    if (door != null) { fly = new Go(door, "het bed"); return Status.BUSY; }
                }
            }
            if (c.player.blockPosition().distSqr(bed) > 2 * 2) {
                if (walk == null) { walk = new Walk(bed, 1.8, "het bed"); bedBest = Double.MAX_VALUE; bedStill = 0; }
                // Vast tegen een muur (gezien bij de uitgang van de hal): na 10 s zonder vooruitgang gewoon doorgaan.
                double bd0 = c.player.blockPosition().distSqr(bed);
                if (bd0 < bedBest - 1) { bedBest = bd0; bedStill = 0; } else if (++bedStill > 20 * 10) { Walk.stop(c, h); walk = null; Log.d("SLAPEN", "ik kom niet bij het bed, ik ga door"); return giveUp(); }
                var s = walk.tick(c, h);
                if (s.state() == State.BEZIG) return s;
                walk = null;
                if (s.state() == State.MISLUKT) return giveUp();
            }
            look(c, Vec3.atCenterOf(bed), 3);
            if (c.hitResult instanceof net.minecraft.world.phys.BlockHitResult bh && (bh.getBlockPos().equals(bed) || c.level.getBlockState(bh.getBlockPos()).is(net.minecraft.tags.BlockTags.BEDS))) {
                if (!safeHand(c, h) && ticks % 20 == 0) {
                    if (++clicks > 3) { Log.d("SLAPEN", "slapen lukt niet (mobs in de buurt?), ik ga door"); return Status.done(""); }
                    h.tap(c, Hands.Key.GEBRUIK);
                }
            } else if (ticks > 20 * 20) return Status.done("");
            return Status.BUSY;
        }
        static void wake(Minecraft c) { if (c.gui.screen() instanceof net.minecraft.client.gui.screens.InBedChatScreen) Hands.closeScreen(c); }
    }

    /** Vuur uitslaan: erheen, laag op het vuur richten en slaan, zoals jij (timon 23-12: vuur in de nether gewoon weghakken). */
    static final class Douse implements Task {
        final List<BlockPos> fires; private int i, ticks, taps; private Walk walk;
        Douse(List<BlockPos> fires) { this.fires = fires; }
        public String titel() { return "Vuur uitslaan (" + (fires.size() - i) + " over)"; }
        public void reset() { walk = null; }
        public Status tick(Minecraft c, Hands h) {
            while (i < fires.size()) {
                var f = fires.get(i); String id = World.id(c.level.getBlockState(f));
                if (!(id.endsWith(":fire") || id.endsWith("soul_fire")) || taps > 6) { i++; taps = 0; ticks = 0; walk = null; continue; }
                break;
            }
            if (i >= fires.size()) { h.hold(c, Hands.Key.AANVAL, false); return Status.done(""); }
            var f = fires.get(i);
            if (++ticks > 20 * 20) { i++; ticks = 0; taps = 0; walk = null; return Status.BUSY; }
            if (c.player.getEyePosition().distanceToSqr(Vec3.atCenterOf(f)) > 3.5 * 3.5) {
                if (walk == null) walk = new Walk(f, 3.0, "naar het vuur");
                var s = walk.tick(c, h);
                if (s.state() == State.BEZIG) return s;
                walk = null;
                if (s.state() == State.MISLUKT) { i++; ticks = 0; return Status.BUSY; }
            }
            Walk.stop(c, h);
            // Laag richten: het vuur zelf is een dun laagje onderin het blok.
            look(c, new Vec3(f.getX() + .5, f.getY() + .05, f.getZ() + .5), 3);
            if (ticks % 5 == 0 && c.hitResult instanceof net.minecraft.world.phys.BlockHitResult bh && (bh.getBlockPos().equals(f) || bh.getBlockPos().equals(f.below()))) { h.tap(c, Hands.Key.AANVAL); taps++; }
            return Status.BUSY;
        }
    }

    /** Oprapen wat er bij deze plek op de grond ligt (na één blok breken: gezien dat de drop bleef liggen). */
    static final class PickUp implements Task {
        final BlockPos at; private int t, idle; private Task move; private int going = -1; private final Set<Integer> skip = new HashSet<>();
        private boolean air; // lopen lukte niet: vliegen
        PickUp(BlockPos at) { this.at = at; }
        public String titel() { return "Oprapen"; }
        public void reset() { move = null; }
        public Status tick(Minecraft c, Hands h) {
            if (++t > 20 * 15 || free(c) == 0) { Walk.stop(c, h); return Status.done(""); }
            var items = c.level.getEntitiesOfClass(ItemEntity.class, new AABB(at).inflate(5, 6, 5), e -> e.isAlive() && !skip.contains(e.getId()) && !World.hot(c.level, e.blockPosition()));
            // Even wachten: de drop verschijnt pas als de server het blok weghaalt.
            if (items.isEmpty()) { if (move != null) { move = null; Walk.stop(c, h); } return ++idle > 15 ? Status.done("") : Status.BUSY; }
            idle = 0;
            var near = items.stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(c.player))).get();
            if (move == null || going != near.getId()) {
                going = near.getId();
                move = Fly.flying(c) || air ? Fly.to(c, near.getBlockX(), near.getBlockY(), near.getBlockZ(), "Oprapen") : new Walk(near.blockPosition(), .6, null);
            }
            var s = move.tick(c, h);
            if (s.state() == State.MISLUKT && !air && Fly.canFly(c)) { air = true; move = null; Walk.stop(c, h); return Status.BUSY; }
            if (s.state() != State.BEZIG) { move = null; Walk.stop(c, h); if (near.isAlive() && near.distanceToSqr(c.player) > 1.5 * 1.5 || s.state() == State.MISLUKT || ++stay > 20) { skip.add(near.getId()); stay = 0; } }
            return Status.BUSY;
        }
        private int stay;
    }

    /** Een bijzaak: lukt het niet, dan gewoon door (niet de hele stap laten mislukken). */
    /** Maakt de taak opnieuw als een kist onderweg niet lukte (lava ernaast, niet bereikbaar): het nieuwe plan slaat die kist over. */
    static final class Replan implements Task {
        private final java.util.function.Supplier<Task> make; private final int max; private Task cur; private int tries;
        Replan(java.util.function.Supplier<Task> make, int max) { this.make = make; this.max = max; cur = make.get(); }
        static boolean chest(String why) { return why != null && why.matches("(?is).*(lava of vuur|geen weg naar de kist|\\bkist\\b.*(bereik|open|niet bij)|(bereik|open|niet bij).*\\bkist\\b).*"); }
        public String titel() { return cur.titel(); }
        public String doing() { return cur.doing(); }
        public void reset() { cur.reset(); }
        @Override public boolean unstick(String why) { return cur.unstick(why); }
        @Override public int gained(Minecraft c) { return cur.gained(c); }
        @Override public boolean defer(String why) { return cur.defer(why); }
        public Status tick(Minecraft c, Hands h) {
            var s = cur.tick(c, h);
            if (s.state() != State.MISLUKT || tries >= max || !chest(s.info())) return s;
            tries++; h.releaseAll(c); Hands.closeScreen(c); Log.d("STAP", cur.titel() + " lukte niet (" + s.info() + "): opnieuw plannen zonder die kist (" + tries + ")");
            cur = make.get(); return Status.BUSY;
        }
    }
    static final class Optional implements Task {
        final Task inner; final String title;
        @Override public boolean unstick(String why) { return inner.unstick(why); }
        @Override public int gained(Minecraft c) { return inner.gained(c); }
        Optional(Task inner, String title) { this.inner = inner; this.title = title; }
        public String titel() { return title + ": " + inner.titel(); }
        public void reset() { inner.reset(); }
        public Status tick(Minecraft c, Hands h) {
            var s = inner.tick(c, h);
            if (s.state() == State.MISLUKT) { Log.d("STAP", title + " lukte niet (" + s.info() + "), ik ga door"); return Status.done(""); }
            return s;
        }
    }

    /** Los komen als ik al een tijd op dezelfde plek hang (tegen een plafond duwen, heen en weer schuiven, tegen een wandje
     * springen). Zit er iets boven me: opzij naar een plek met ruimte erboven. Anders: omhoog. Hooguit 5 seconden. */
    /** Vastgelopen: eerst een stukje weg van de muur, naar een plek waar ik in één vrije lijn heen kan. Daarna plant de taak een
     * nieuwe route, om de plek heen waar het misging (zie Muur). */
    static final class Terug implements Task {
        private final Fly fly; private int ticks;
        private Terug(Fly fly) { this.fly = fly; }
        /** Hoe vaker ik hier vastliep, hoe verder weg. Zit ik ingesloten, dan graven; kan ik niet vliegen, dan lopend loskomen. */
        static Task of(Minecraft c, int keer) {
            // Lopend: eerst loslaten en stevig gaan staan, dan een nieuw pad vanaf hier.
            if (keer == 1 && !Fly.flying(c)) return new Terug(null);
            if (Fly.canFly(c)) {
                var me = c.player.blockPosition(); boolean vloog = Fly.flying(c);
                var q = keer < 3 ? FlyRoute.clearOf(c, keer == 1 ? 2 : 5) : null; if (q == null && keer == 2) q = FlyRoute.clearOf(c, 2);
                if (q != null) { var f = Fly.to(c, q.getX(), q.getY(), q.getZ(), "Weg van de muur"); f.raw = true; f.deel = true; Log.d("MUUR", "eerst naar " + q.toShortString()); return vloog ? new Terug(f) : new Seq(List.of(new Terug(f), new Optional(new Land(), "Landen"))); }
                if (!Wide.Webs.below(c) && !DigOut.hopeless(me) && Unstuck.headroom(c, me) < 6) return DigOut.best(c);
            }
            return new Unstuck();
        }
        public String titel() { return "Weg van de muur"; }
        public Status tick(Minecraft c, Hands h) {
            if (fly == null) { Walk.stop(c, h); return ++ticks > 4 && c.player.onGround() || ticks > 20 ? Status.done("") : Status.BUSY; }
            if (++ticks > 40 || fly.tick(c, h).state() != State.BEZIG) { Fly.stop(c, h); return Status.done(""); }
            return Status.BUSY;
        }
    }
    static final class Unstuck implements Task {
        private Task lift;
        private BlockPos to; private boolean up; private int ticks, back; private Vec3 from; private float yaw0, pitch0; private boolean restoring;
        public String titel() { return "Los komen (ik hing vast)"; }
        public void reset() { ticks = 0; to = null; }
        /** Klaar met loskomen: eerst weer kijken zoals ervoor (de taak die doorgaat rekent daar soms op). */
        private Status finish(Minecraft c, Hands h) { h.releaseAll(c); restoring = true; return Status.BUSY; }
        static boolean free(Minecraft c, BlockPos q) {
            var l = c.level;
            return l.getBlockState(q).getCollisionShape(l, q).isEmpty() && l.getBlockState(q.above()).getCollisionShape(l, q.above()).isEmpty()
                && l.getFluidState(q).isEmpty() && l.getFluidState(q.above()).isEmpty() && !World.hot(l, q);
        }
        static int headroom(Minecraft c, BlockPos q) { int n = 0; while (n < 6 && free(c, q.above(n))) n++; return n; }
        public Status tick(Minecraft c, Hands h) {
            var p = c.player; var me = p.blockPosition();
            if (restoring) {
                if (turn(c, yaw0, pitch0, 2) || ++back > 40) return Status.done("");
                return Status.BUSY;
            }
            if (from == null) {
                from = p.position(); yaw0 = p.getYRot(); pitch0 = p.getXRot();
                up = headroom(c, me) >= 4;
                if (!up) {
                    double bd = -1e9;
                    for (int dx = -6; dx <= 6; dx++) for (int dz = -6; dz <= 6; dz++) for (int dy = -5; dy <= 2; dy++) {
                        if (dx * dx + dz * dz < 4) continue;
                        var q = me.offset(dx, dy, dz);
                        if (!free(c, q)) continue;
                        double sc = headroom(c, q) * 3 - Math.sqrt(dx * dx + dz * dz) * .5 - Math.abs(dy);
                        if (sc > bd) { bd = sc; to = q; }
                    }
                }
                Log.d("LOSKOMEN", up ? "ruimte boven me: omhoog" : to == null ? "geen plek gevonden" : "opzij naar " + to.toShortString());
            }
            if (++ticks > 100 || !up && to == null) return finish(c, h);
            if (up) {
                // Staand kom ik met springen niet omhoog (gezien 24-12: alleen huppelen tegen een wand): dan opstijgen.
                if (lift == null && !Fly.flying(c) && Fly.canFly(c)) lift = Fly.to(c, me.getX(), me.getY() + 4, me.getZ(), "Omhoog");
                if (lift != null) { if (p.getY() - from.y > 3 || lift.tick(c, h).state() != State.BEZIG) { Fly.stop(c, h); return finish(c, h); } return Status.BUSY; }
                h.hold(c, Hands.Key.SPRING, true);
                if (p.getY() - from.y > 3) return finish(c, h);
                return Status.BUSY;
            }
            var target = Vec3.atBottomCenterOf(to);
            // Horizontaal er: klaar. Eerst goed kijken en dan pas vooruit (gezien: vliegend bleef hij er rondjes omheen draaien).
            double flat = Math.hypot(target.x - p.getX(), target.z - p.getZ());
            if (flat < .6) return finish(c, h);
            double yaw = Math.toDegrees(Math.atan2(-(target.x - p.getX()), target.z - p.getZ()));
            turn(c, yaw, 0, 10);
            h.hold(c, Hands.Key.VOORUIT, Math.abs(wrap(yaw - p.getYRot())) < 25);
            h.hold(c, Hands.Key.SPRING, to.getY() > me.getY() || p.horizontalCollision);
            h.hold(c, Hands.Key.SNEAK, to.getY() < me.getY() && Fly.flying(c));
            return Status.BUSY;
        }
    }

    static final class Wait implements Task {
        private final int ticks; private int left;
        Wait(int seconds) { ticks = left = seconds * 20; }
        public String titel() { return "Wachten (" + (left + 19) / 20 + " s)"; }
        /** Wanneer een Wait het laatst tikte (ook diep in een reeks): dan is stilstaan de bedoeling. */
        static volatile long lastT;
        static boolean active() { return System.currentTimeMillis() - lastT < 1000; }
        public String doing() { return "wacht"; }
        public Status tick(Minecraft c, Hands h) { lastT = System.currentTimeMillis(); return --left <= 0 ? Status.done("") : Status.BUSY; }
    }
}
