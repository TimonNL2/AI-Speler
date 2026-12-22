package nl.timon.aispeler.mixin;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import nl.timon.aispeler.LabelBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Typen in het labelvak boven een kistmenu: anders sluit "E" het menu en wisselen cijfers je hotbar.
 * Escape, Enter of ergens anders klikken haalt je uit het vak (en bewaart het label). */
@Mixin(AbstractContainerScreen.class)
abstract class LabelBoxMixin {
    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void aispeler$labelTyping(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        var screen = (Screen) (Object) this;
        if (screen.getFocused() instanceof LabelBox box && box.isFocused()) {
            if (event.key() == 256) { box.setFocused(false); screen.setFocused(null); } // Escape: uit het vak, menu blijft open
            else box.keyPressed(event);
            if (!box.isFocused()) screen.setFocused(null);
            cir.setReturnValue(true);
        }
    }
    @Inject(method = "mouseClicked", at = @At("HEAD"))
    private void aispeler$labelLeave(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        var screen = (Screen) (Object) this;
        if (screen.getFocused() instanceof LabelBox box && !box.isMouseOver(event.x(), event.y())) { box.setFocused(false); screen.setFocused(null); }
    }
}
