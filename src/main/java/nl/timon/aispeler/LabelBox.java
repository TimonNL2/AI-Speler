package nl.timon.aispeler;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

/** Tekstvak boven een kistmenu waarin je zelf een label typt ("iron storage"). Enter of klikken buiten het vak bewaart. */
public final class LabelBox extends EditBox {
    private final Runnable save;
    LabelBox(Font font, int x, int y, int w, int h, Runnable save) { super(font, x, y, w, h, Component.literal("Label")); this.save = save; }
    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == 257 || event.key() == 335) { save.run(); setFocused(false); return true; }
        return super.keyPressed(event);
    }
    @Override public void setFocused(boolean focused) {
        boolean was = isFocused();
        super.setFocused(focused);
        if (was && !focused) save.run();
    }
}
