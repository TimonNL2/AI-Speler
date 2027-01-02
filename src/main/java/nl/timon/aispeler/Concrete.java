package nl.timon.aispeler;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Concrete in serie (timon 2-1: "hij doet het nu steeds 1 voor 1 en dan zoekt hij steeds een nieuw plekje"). Twee kuiltjes van
 * 1 diep naast elkaar: in het ene blijft het water staan, in het andere komt de powder, die tegen het water meteen concrete wordt.
 * Hij blijft ernaast staan en mikt steeds op hetzelfde punt: neerzetten, hakken, neerzetten. Daarna gaan de kuiltjes weer dicht.
 * Is er nergens zo'n plek, dan doet {@link Stations.Strip} het per blok. */
final class Concrete implements Skills.Task {
    /** Waar ik sta, het kuiltje voor de powder ernaast, en schuin voor mij het water (daar kan ik de drijvende items ook oprapen). */
    record Plek(BlockPos sta, BlockPos kuil, BlockPos water) {}
    final String in, out; final int want;
    private final Stations.Strip oud; private boolean perStuk;
    private Plek plek; private Skills.Task sub; private Skills.ToHotbar fetch; private String wat = "";
    private final Set<BlockPos> bad = new HashSet<>();
    private final Map<BlockPos, String> dicht = new LinkedHashMap<>();
    private int start = -1, powder0, fase, t, wacht, mis, zoek, lopen, rest, giet; private long begon;
    Concrete(Crafting.Step s) { in = s.chosen().getFirst(); out = s.recipe().result(); want = s.crafts() * s.recipe().count(); oud = new Stations.Strip(s); }
    private static Minecraft mc() { return Minecraft.getInstance(); }
    private int got() { return start < 0 || mc().player == null ? 0 : Math.max(0, Skills.count(mc(), Skills.item(out)) - start); }
    public String titel() { return perStuk ? oud.titel() : "Concrete maken: " + out.replace("minecraft:", "") + " (" + got() + "/" + want + ")"; }
    public String doing() { return perStuk ? oud.doing() : sub != null ? wat + ": " + sub.titel() : wat; }
    @Override public int gained(Minecraft c) { return got(); }
    public void reset() { if (perStuk) oud.reset(); sub = null; fetch = null; t = 0; }

    // ------------------------------------------------------------------ de plek
    private static boolean grond(String id) { return id.matches("minecraft:(grass_block|dirt|coarse_dirt|podzol|sand)"); }
    private static boolean vast(Minecraft c, BlockPos q) { return c.level.getBlockState(q).isCollisionShapeFullBlock(c.level, q) && !World.usable(c.level.getBlockState(q)); }
    private static boolean leeg(Minecraft c, BlockPos q) { return c.level.getBlockState(q).isAir(); }
    private static Plek past(Minecraft c, BlockPos sta, Direction voor, Direction opzij) {
        var kuil = sta.relative(voor).below(); var water = kuil.relative(opzij);
        if (!leeg(c, sta) || !leeg(c, sta.above()) || !vast(c, sta.below())) return null;
        for (var q : List.of(kuil, water)) {
            if (!grond(World.id(c.level.getBlockState(q))) || !leeg(c, q.above()) || !leeg(c, q.above(2)) || !vast(c, q.below())) return null;
            for (var d : Direction.Plane.HORIZONTAL) { var n = q.relative(d); if (!n.equals(kuil) && !n.equals(water) && !vast(c, n)) return null; }
        }
        // De grond tussen mij en het water: daar kijk ik overheen.
        return leeg(c, sta.relative(opzij)) ? new Plek(sta, kuil, water) : null;
    }
    private Plek zoekPlek(Minecraft c) {
        var me = c.player.blockPosition();
        for (int r = 0; r <= 24; r++) for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
            if (Math.max(Math.abs(dx), Math.abs(dz)) != r) continue;
            for (int dy : new int[] { 0, -1, 1, -2, 2, -3 }) {
                var sta = me.offset(dx, dy, dz);
                if (bad.contains(sta) || !leeg(c, sta) || !grond(World.id(c.level.getBlockState(sta.below())))) continue;
                Plek p = null;
                for (var v : Direction.Plane.HORIZONTAL) { if (p == null) p = past(c, sta, v, v.getClockWise()); if (p == null) p = past(c, sta, v, v.getCounterClockWise()); }
                if (p == null || World.hot(c.level, sta) || Resources.Dig.built(c.level, p.kuil()) || Resources.Dig.built(c.level, p.water())) continue;
                // Niet tussen kisten en machines: daar hoort geen water.
                boolean vrij = true;
                for (var q : BlockPos.betweenClosed(sta.offset(-4, -3, -4), sta.offset(4, 3, 4))) if (c.level.getBlockEntity(q) != null || World.usable(c.level.getBlockState(q))) { vrij = false; break; }
                if (vrij) return p;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ mikken
    /** Een punt op de bodem van dit kuiltje waarbij ik ook de bovenkant van een blok erin raak: dan hoef ik nooit opnieuw te mikken. */
    static double[] mikpunt(double ex, double ey, double ez, int kx, int ky, int kz) {
        double[] best = null; double bm = .05, hoog = ey - ky, f = (hoog - 1) / hoog; // f: waar de lijn door de bovenkant gaat
        if (hoog <= 1) return null;
        for (double ax = .1; ax < .95; ax += .1) for (double az = .1; az < .95; az += .1) {
            double tx = ex + (kx + ax - ex) * f - kx, tz = ez + (kz + az - ez) * f - kz;
            double m = Math.min(Math.min(Math.min(ax, 1 - ax), Math.min(az, 1 - az)), Math.min(Math.min(tx, 1 - tx), Math.min(tz, 1 - tz)));
            if (m > bm) { bm = m; best = new double[] { kx + ax, ky, kz + az }; }
        }
        return best;
    }
    private static Vec3 mik(Minecraft c, BlockPos k) {
        var e = c.player.getEyePosition(); var m = mikpunt(e.x, e.y, e.z, k.getX(), k.getY(), k.getZ());
        return m == null ? null : new Vec3(m[0], m[1], m[2]);
    }
    private static boolean opBlok(Minecraft c, BlockPos q) { return c.hitResult instanceof BlockHitResult b && b.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK && b.getBlockPos().equals(q) && b.getDirection() == Direction.UP; }
    private static int slot(Minecraft c, String id) {
        var inv = c.player.getInventory(); int s = -1;
        for (int i = 0; i < 36; i++) if (Workbench.id(inv.getItem(i)).equals(id)) { if (i < 9) return i; if (s < 0) s = i; }
        return s;
    }
    /** In de hand nemen; true zodra dat deze tik al geldt (de cijfertoets gaat voor de muisknoppen). */
    private boolean pak(Minecraft c, Hands h, int slot) {
        if (slot >= 9) { los(c, h); fetch = new Skills.ToHotbar(slot); return false; }
        if (c.player.getInventory().getSelectedSlot() != slot) h.hotbar(c, slot);
        return true;
    }
    private static void los(Minecraft c, Hands h) { h.hold(c, Hands.Key.AANVAL, false); }
    private Skills.Status doe(Skills.Task task, String waarom) { sub = task; wat = waarom; return Skills.Status.BUSY; }
    private Skills.Status opnieuw(String waarom) {
        Log.d("CONCRETE", waarom + " (" + got() + "/" + want + ")");
        if (++mis > 3) { Log.d("CONCRETE", "in serie lukt hier niet: per blok verder"); return naarOud(); }
        if (plek != null) bad.add(plek.sta()); fase = 4; t = 0; return Skills.Status.BUSY;
    }
    private Skills.Status naarOud() {
        if (fase != 0 && plek != null) { perStukStraks = true; fase = 4; t = 0; return Skills.Status.BUSY; }
        perStuk = true; return Skills.Status.BUSY;
    }
    private boolean perStukStraks;

    public Skills.Status tick(Minecraft c, Hands h) {
        if (start < 0) { start = Skills.count(c, Skills.item(out)); powder0 = Skills.count(c, Skills.item(in)); begon = System.currentTimeMillis(); }
        if (perStuk) return oud.tick(c, h);
        if (fetch != null) { var s = fetch.tick(c, h); if (s.state() == Skills.State.BEZIG) return s; fetch = null; return Skills.Status.BUSY; }
        if (sub != null) {
            var s = sub.tick(c, h); if (s.state() == Skills.State.BEZIG || s.state() == Skills.State.OPSLAG_NODIG) return s;
            sub = null; if (s.state() == Skills.State.MISLUKT) { Log.d("CONCRETE", wat + " lukte niet: " + s.info()); } // de tellers (lopen, t) bepalen wanneer deze plek afvalt
            return Skills.Status.BUSY;
        }
        return switch (fase) { case 0 -> kies(c); case 1 -> graaf(c, h); case 2 -> water(c, h); case 3 -> serie(c, h); default -> ruimOp(c, h); };
    }

    /** Eerst een volle bucket, dan een plek: hier, of op het gras verderop. */
    private Skills.Status kies(Minecraft c) {
        if (got() >= want) return Skills.Status.done("");
        if (Skills.free(c) < 2) return new Skills.Status(Skills.State.OPSLAG_NODIG, "Inventaris vol (" + titel() + ")");
        if (Skills.count(c, Skills.item(in)) <= 0) return Skills.Status.fail("Ik heb geen " + in.replace("minecraft:", "") + " meer (" + got() + "/" + want + ").");
        if (!AiSpeler.digAllowed()) return naarOud();
        if (slot(c, "minecraft:water_bucket") < 0) { var s = oud.vullen(c); var t = oud.neem(); return s.state() == Skills.State.MISLUKT ? s : doe(t, "volle bucket halen"); }
        plek = zoekPlek(c);
        if (plek == null) {
            var gras = zoek++ < 2 ? WheatPlot.verderop(c) : null;
            if (gras == null) { Log.d("CONCRETE", "geen plek voor twee kuiltjes: per blok"); return naarOud(); }
            Log.d("CONCRETE", "hier geen plek, naar het gras bij " + gras.toShortString()); return doe(new Skills.Go(gras, "open grond"), "naar open grond");
        }
        dicht.clear(); for (var q : List.of(plek.kuil(), plek.water())) dicht.put(q, World.id(c.level.getBlockState(q)).endsWith("sand") ? "minecraft:sand" : "minecraft:dirt");
        Log.d("CONCRETE", "vaste plek " + plek.sta().toShortString() + ", powder in " + plek.kuil().toShortString() + ", water in " + plek.water().toShortString());
        fase = 1; lopen = 0; giet = 0; grond = 0; return Skills.Status.BUSY;
    }
    /** Sta ik op mijn vaste plek, met de voeten op de grond? Zo niet, dan erheen. */
    private boolean opPlek(Minecraft c, Hands h) {
        var p = c.player; var s = plek.sta();
        if (p.blockPosition().equals(s) && p.onGround() && !Skills.Fly.flying(c) && mik(c, plek.kuil()) != null && mik(c, plek.water()) != null) { lopen = 0; return true; }
        los(c, h); lopen++;
        if (p.blockPosition().distSqr(s) > 6) weggeweest = true;
        if (p.blockPosition().equals(s) && !p.onGround() && !Skills.Fly.flying(c) && lopen % 20 != 0) return false; // nog aan het vallen
        if (Skills.Fly.flying(c) && p.blockPosition().distSqr(s) <= 9 && Skills.Land.groundBelow(c)) { doe(new Skills.Land(), "landen"); return false; }
        doe(p.blockPosition().distSqr(s) > 100 || lopen % 3 == 0 ? new Skills.Go(s, "de vaste plek") : new Skills.Walk(s, lopen % 2 == 1 ? 0 : .2, "de vaste plek"), "naar mijn vaste plek"); return false;
    }
    private Skills.Status graaf(Minecraft c, Hands h) {
        // De grond niet apart oprapen: onderin het kuiltje kom ik er niet bij, en straks drijft hij met het water omhoog (clienttest 2-1).
        if (vast(c, plek.kuil()) || vast(c, plek.water()))
            return ++t > 6 ? opnieuw("kuiltjes graven lukt niet") : doe(new Skills.Mine(List.of(plek.kuil(), plek.water()), bs -> !bs.isAir() && bs.getFluidState().isEmpty(), "Kuiltjes graven", null), "kuiltjes graven");
        fase = 2; t = 0; Log.d("CONCRETE", "kuiltjes open, grond in de tas: " + grondIn(c)); return Skills.Status.BUSY;
    }
    private int grond, veeg, kwijt; private boolean weggeweest;
    /** Neergezet, maar nog niet als concrete in de tas. */
    private int mist(Minecraft c) { return powder0 - Skills.count(c, Skills.item(in)) - got(); }
    private boolean tekort(Minecraft c) { for (String id : Set.copyOf(dicht.values())) if (Skills.count(c, Skills.item(id)) < Collections.frequency(dicht.values(), id)) return true; return false; }
    private static String grondIn(Minecraft c) { return Skills.count(c, Skills.item("dirt")) + " dirt, " + Skills.count(c, Skills.item("sand")) + " sand"; }
    private boolean bron(Minecraft c) { var s = c.level.getBlockState(plek.water()); return World.id(s).equals("minecraft:water") && s.getFluidState().isSource(); }
    private Skills.Status water(Minecraft c, Hands h) {
        if (bron(c)) { fase = 3; t = 0; wacht = 0; rest = 0; return Skills.Status.BUSY; }
        if (lopen > 8 || t > 200) return opnieuw("water neerzetten lukt niet");
        if (!opPlek(c, h)) return Skills.Status.BUSY;
        wat = "water neerzetten"; t++;
        int b = slot(c, "minecraft:water_bucket"); if (b < 0) return opnieuw("geen volle bucket meer");
        if (!pak(c, h, b)) return Skills.Status.BUSY;
        boolean on = Skills.lookAt(c, plek.water(), mik(c, plek.water()), 1);
        if (giet > 0) giet--; else if (on && opBlok(c, plek.water().below())) { h.tap(c, Hands.Key.GEBRUIK); giet = 20; }
        return Skills.Status.BUSY;
    }
    /** Neerzetten en hakken, steeds op dezelfde plek. De client weet meteen dat het concrete is, dus de vertraging naar de server telt niet mee. */
    private Skills.Status serie(Minecraft c, Hands h) {
        if (got() >= want && !World.id(c.level.getBlockState(plek.kuil())).equals(in)) { los(c, h); fase = 4; t = 0; return Skills.Status.BUSY; }
        if (!bron(c)) { los(c, h); if (++wacht < 10) return Skills.Status.BUSY; wacht = 0; if (slot(c, "minecraft:water_bucket") < 0) return opnieuw("het water is weg"); fase = 2; t = 0; return Skills.Status.BUSY; }
        if (lopen > 8) return opnieuw("ik kom niet goed op mijn plek");
        if (!opPlek(c, h)) return Skills.Status.BUSY;
        // Weg geweest (slapen, vluchten, tas legen; 2-1: 2 en 8 blokken kwijt): eerst oprapen wat hier nog ligt.
        if (weggeweest) { weggeweest = false; if (mist(c) > 0) return doe(new Skills.Optional(new Skills.PickUp(plek.kuil()), "Oprapen"), "achtergebleven blokken oprapen"); }
        wat = "neerzetten en hakken";
        boolean on = Skills.lookAt(c, plek.kuil(), mik(c, plek.kuil()), 1);
        var st = c.level.getBlockState(plek.kuil()); String id = World.id(st);
        int powder = Skills.count(c, Skills.item(in));
        if (id.equals(out) || id.equals(in)) {
            if (id.equals(in) && ++wacht < 20) { los(c, h); return Skills.Status.BUSY; } // droog gebleven: even wachten, dan weghakken
            int pick = Skills.bestTool(c, st);
            if (pick < 0 && id.equals(out)) { los(c, h); return Skills.Status.fail("Ik heb geen pickaxe om " + out.replace("minecraft:", "") + " te hakken."); }
            if (pick >= 0 && !pak(c, h, pick)) return Skills.Status.BUSY;
            h.hold(c, Hands.Key.AANVAL, on && opBlok(c, plek.kuil()) && (pick < 0 || c.player.getInventory().getSelectedSlot() == pick));
            if (++t > 400) return opnieuw("het blok gaat niet stuk");
            return Skills.Status.BUSY;
        }
        los(c, h);
        if (vast(c, plek.kuil())) return opnieuw("er ligt iets anders in het kuiltje: " + id);
        t = Math.max(0, t - 40); wacht = 0;
        // Genoeg neergezet: nog even wachten op wat in het water drijft. Komt dat niet, dan oprapen en het tekort bijmaken.
        int weg = powder0 - powder - got();
        if (powder <= 0 || weg > 0 && got() + weg >= want || weg > 128) {
            if (++rest < 40) return Skills.Status.BUSY;
            if (rest == 40) return doe(new Skills.Optional(new Skills.PickUp(plek.kuil()), "Oprapen"), "drijvende items oprapen");
            Log.d("CONCRETE", weg + " stuks niet teruggezien"); powder0 -= weg; kwijt += weg; rest = 0;
            if (powder <= 0) { fase = 4; t = 0; }
            return Skills.Status.BUSY;
        }
        rest = 0;
        // Ruimte nodig voor wat ik hak: de powder zelf maakt pas plek als de stapel op is.
        if (Skills.free(c) < 1 && !plaats(c)) { fase = 4; t = 0; return Skills.Status.BUSY; }
        if (!pak(c, h, slot(c, in))) return Skills.Status.BUSY;
        if (on && opBlok(c, plek.kuil().below())) { if (giet > 0) { giet--; return Skills.Status.BUSY; } h.tap(c, Hands.Key.GEBRUIK); giet = 3; } else giet = 0;
        return Skills.Status.BUSY;
    }
    private boolean plaats(Minecraft c) { for (ItemStack s : c.player.getInventory().getNonEquipmentItems()) if (Workbench.id(s).equals(out) && s.getCount() < s.getMaxStackSize() - 4) return true; return false; }

    /** Het water terug in de bucket en de kuiltjes dicht, zodat er niets van te zien blijft. */
    private Skills.Status ruimOp(Minecraft c, Hands h) {
        los(c, h); wat = "opruimen";
        if (plek != null && t < 300) {
            t++;
            if (bron(c)) {
                // Ligt er nog grond uit de kuiltjes in het water: eerst die, anders kan ik ze niet dichtmaken.
                if (!World.id(c.level.getBlockState(plek.kuil())).equals(out) && tekort(c) && grond++ < 40) { if (grond == 40) return doe(new Skills.Optional(new Skills.PickUp(plek.kuil()), "Oprapen"), "grond oprapen"); return Skills.Status.BUSY; }
                int b = slot(c, "minecraft:bucket");
                if (b >= 0 && lopen <= 8) {
                    if (!opPlek(c, h) || !pak(c, h, b)) return Skills.Status.BUSY;
                    var midden = Vec3.atCenterOf(plek.water());
                    boolean on = Skills.lookAt(c, plek.water(), midden, 1);
                    if (giet > 0) giet--; else if (on && c.player.getInventory().getSelectedSlot() == b) { h.tap(c, Hands.Key.GEBRUIK); giet = 20; }
                    return Skills.Status.BUSY;
                }
            }
            var it = dicht.entrySet().iterator();
            if (it.hasNext()) {
                var e = it.next(); var q = e.getKey(); it.remove();
                String id = World.id(c.level.getBlockState(q));
                if (id.equals(in) || id.equals(out)) { dicht.put(q, e.getValue()); return doe(new Skills.Optional(new Skills.Seq(List.of(Skills.area(q, q, bs -> World.id(bs).equals(in) || World.id(bs).equals(out), "Laatste blok hakken"), new Skills.PickUp(q))), "Laatste blok hakken"), "opruimen"); }
                if (!vast(c, q) && slot(c, e.getValue()) < 0) Log.d("CONCRETE", "kuiltje " + q.toShortString() + " blijft open, in de tas: " + grondIn(c));
                if (!vast(c, q) && slot(c, e.getValue()) >= 0) return doe(new Skills.Optional(new Skills.PlaceAt(q, Skills.item(e.getValue()), e.getValue().replace("minecraft:", "")), "Kuiltje dicht"), "opruimen");
                return Skills.Status.BUSY;
            }
        }
        // Kuiltjes dicht: wat onderin lag is nu omhoog geduwd. Nog een keer vegen voor ik hier wegga.
        if (plek != null && mist(c) + kwijt > 0 && veeg++ < 2) return doe(new Skills.Optional(new Skills.PickUp(plek.sta()), "Oprapen"), "laatste blokken oprapen");
        if (got() < want && mist(c) + kwijt > 0) Log.d("CONCRETE", "nog " + (mist(c) + kwijt) + " stuks kwijt na het opruimen");
        powder0 = Skills.count(c, Skills.item(in)) + got(); kwijt = 0; veeg = 0; weggeweest = false;
        plek = null; fase = 0; t = 0; lopen = 0; giet = 0;
        Log.d("CONCRETE", got() + "/" + want + " " + out + " in " + (System.currentTimeMillis() - begon) / 1000 + " s");
        if (perStukStraks && got() < want) { perStuk = true; }
        return Skills.Status.BUSY;
    }
}
