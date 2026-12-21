package nl.timon.aispeler;

import java.util.*;

/** Oorzaak en gevolg zelf ontdekken: sta je een tijd op dezelfde plek, met dezelfde kijkrichting, en krijg je ineens
 * veel xp (of veel van één item) zonder kist, dan is dat een farm. De AI onthoudt de precieze plek, je houding
 * (staan, sneaken, in een minecart), je kijkrichting en wat je deed (slaan, rechtsklikken, niets), zodat hij de farm
 * daarna precies zo kan gebruiken. */
final class Effects {
    record Sample(String dim, double x, double y, double z, float yaw, float pitch, String pose, int xp, Map<String, Integer> items,
                  int attacks, int uses, boolean screen) {}
    record Found(String name, String dim, double x, double y, double z, float yaw, float pitch, String pose, String actie, String effect) {}

    static final int WINDOW = 30; // seconden
    private final Deque<Sample> window = new ArrayDeque<>();
    private long quietUntil;

    void clear() { window.clear(); }
    /** Eén meting per seconde. Geeft een ontdekte farm, of null. */
    Found add(Sample s, long now) {
        window.addLast(s);
        while (window.size() > WINDOW) window.removeFirst();
        if (window.size() < WINDOW || now < quietUntil) return null;
        var first = window.peekFirst();
        for (var w : window) {
            if (w.screen() || !w.dim().equals(first.dim())) return null;
            if (Math.hypot(Math.hypot(w.x() - first.x(), w.y() - first.y()), w.z() - first.z()) > 1.5) return null;
        }
        String effect = null;
        if (s.xp() - first.xp() >= 40) effect = "xp";
        else for (var e : s.items().entrySet())
            if (e.getValue() - first.items().getOrDefault(e.getKey(), 0) >= 24) { effect = "item:" + e.getKey(); break; }
        if (effect == null) return null;
        int attacks = s.attacks() - first.attacks(), uses = s.uses() - first.uses();
        String actie = attacks >= 5 ? "aanvallen" : uses >= 5 ? "gebruiken" : "staan";
        var poses = new HashMap<String, Integer>();
        double sx = 0, sy = 0, sz = 0, cs = 0, sn = 0, pitch = 0;
        for (var w : window) {
            poses.merge(w.pose(), 1, Integer::sum);
            sx += w.x(); sy += w.y(); sz += w.z(); pitch += w.pitch();
            cs += Math.cos(Math.toRadians(w.yaw())); sn += Math.sin(Math.toRadians(w.yaw()));
        }
        int n = window.size();
        String pose = poses.entrySet().stream().max(Map.Entry.comparingByValue()).get().getKey();
        float yaw = (float) Math.toDegrees(Math.atan2(sn, cs));
        quietUntil = now + 5 * 60_000L;
        window.clear();
        String name = effect.equals("xp") ? "xp farm" : effect.substring(5).replace("minecraft:", "").replace('_', ' ') + " farm";
        return new Found(name, first.dim(), sx / n, sy / n, sz / n, yaw, (float) (pitch / n), pose, actie, effect);
    }
}
