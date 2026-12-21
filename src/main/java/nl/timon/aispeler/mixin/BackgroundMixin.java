package nl.timon.aispeler.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import nl.timon.aispeler.Brain;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Laat de AI doorspelen terwijl Minecraft op de achtergrond staat en jij je pc gewoon gebruikt.
 * Alleen actief zolang de AI een taak uitvoert; daarna gedraagt Minecraft zich weer precies zoals normaal. */
@Mixin(Minecraft.class)
abstract class BackgroundMixin {
    /** Niet pauzeren bij focusverlies terwijl de AI speelt. */
    @Inject(method = "pauseIfInactive", at = @At("HEAD"), cancellable = true)
    private void aispeler$noPause(CallbackInfo ci) {
        if (Brain.playing()) ci.cancel();
    }
    /** Vasthouden van de aanvaltoets breekt normaal alleen door als de muis in het venster gevangen is. */
    @Redirect(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/MouseHandler;isMouseGrabbed()Z"))
    private boolean aispeler$grabbed(MouseHandler mouse) {
        return mouse.isMouseGrabbed() || Brain.playing();
    }
}
