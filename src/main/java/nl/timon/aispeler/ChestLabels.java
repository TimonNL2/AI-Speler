package nl.timon.aispeler;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Kistlabels in de wereld: een klein naambordje boven elke kist met een label (niet bij gewone opslag), tot 16 blokken
 * ver, vervagend naar de rand. Aan/uit met "@ai kistlabels aan/uit" of de sneltoets (instelbaar bij Besturing). */
final class ChestLabels {
    static final double RANGE = 16;
    private ChestLabels() {}

    static void draw(GuiGraphicsExtractor g, DeltaTracker dt, Memory memory, boolean on) {
        var c = Minecraft.getInstance();
        if (!on || memory == null || c.level == null || c.player == null || c.gui.screen() != null) return;
        var labels = memory.data().labels;
        if (labels == null || labels.isEmpty()) return;
        String dim = c.level.dimension().identifier().toString();
        var cam = c.gameRenderer.mainCamera();
        Vec3 eye = cam.position();
        double yaw = Math.toRadians(cam.yRot()), pitch = Math.toRadians(cam.xRot());
        Vec3 fwd = new Vec3(-Math.sin(yaw) * Math.cos(pitch), -Math.sin(pitch), Math.cos(yaw) * Math.cos(pitch));
        record L(double d, int sx, int sy, String text, int color) {}
        var list = new ArrayList<L>();
        int w = g.guiWidth(), h = g.guiHeight();
        for (var e : labels.entrySet()) {
            if (!e.getKey().startsWith(dim + "|")) continue;
            var xyz = e.getKey().substring(dim.length() + 1).split(",");
            Vec3 at = new Vec3(Integer.parseInt(xyz[0]) + .5, Integer.parseInt(xyz[1]) + 1.25, Integer.parseInt(xyz[2]) + .5);
            Vec3 rel = at.subtract(eye);
            double d = rel.length();
            if (d > RANGE || rel.dot(fwd) <= .2) continue;
            Vec3 ndc = c.gameRenderer.projectPointToScreen(at);
            if (Math.abs(ndc.x) > 1.1 || Math.abs(ndc.y) > 1.1) continue;
            int sx = (int) Math.round((ndc.x + 1) / 2 * w), sy = (int) Math.round((1 - ndc.y) / 2 * h);
            list.add(new L(d, sx, sy, e.getValue(), color(e.getValue())));
        }
        list.sort(Comparator.comparingDouble(L::d).reversed()); // verste eerst, dichtbij er bovenop
        var font = c.font;
        for (var l : list.subList(Math.max(0, list.size() - 24), list.size())) {
            float fade = (float) Math.min(1, (RANGE - l.d()) / 4);
            int a = (int) (fade * 255), bg = (int) (fade * 0x90);
            if (a < 16) continue;
            int tw = font.width(l.text());
            int x0 = l.sx() - tw / 2, y0 = l.sy() - 4;
            g.fill(x0 - 3, y0 - 2, x0 + tw + 3, y0 + 10, bg << 24);
            g.fill(x0 - 3, y0 + 10, x0 + tw + 3, y0 + 11, (a << 24) | (l.color() & 0xFFFFFF)); // dun lijntje in de labelkleur
            g.text(font, l.text(), x0, y0, (a << 24) | 0xFFFFFF, false);
        }
    }
    static int color(String label) {
        return switch (Memory.role(label)) {
            case "invoer" -> 0xFFAA33;
            case "uitvoer" -> 0x55DD55;
            case "niet aanraken" -> 0xFF5555;
            default -> 0x55CCFF;
        };
    }
}
