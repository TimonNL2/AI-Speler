package nl.timon.aispeler.mixin;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import nl.timon.aispeler.LabelBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Typen in het labelvak boven een kistmenu: anders sluit "E" het menu en wisselen cijfers je hotbar. */
@Mixin(AbstractContainerScreen.class)
abstract class LabelBoxMixin {
    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void aispeler$labelTyping(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (((Screen) (Object) this).getFocused() instanceof LabelBox box && box.isFocused() && event.key() != 256 /* Escape */) {
            box.keyPressed(event);
            cir.setReturnValue(true);
        }
    }
}
