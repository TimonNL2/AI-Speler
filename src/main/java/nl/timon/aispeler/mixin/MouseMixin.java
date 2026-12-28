package nl.timon.aispeler.mixin;

import net.minecraft.client.MouseHandler;
import nl.timon.aispeler.Hands;
import nl.timon.aispeler.Recorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Per frame: meet eerst jouw echte muisbeweging voor de opname, en voeg daarna de muisbeweging van de AI toe.
 * Minecraft verwerkt beide daarna op precies dezelfde manier (gevoeligheid, omkering, vloeiende camera). */
@Mixin(MouseHandler.class)
abstract class MouseMixin {
    @Shadow private double accumulatedDX;
    @Shadow private double accumulatedDY;

    @Inject(method = "handleAccumulatedMovement", at = @At("HEAD"))
    private void aispeler$frame(CallbackInfo ci) {
        if (accumulatedDX != 0 || accumulatedDY != 0) Recorder.mouse(accumulatedDX, accumulatedDY);
        var mc = net.minecraft.client.Minecraft.getInstance();
        boolean live = ((MouseHandler) (Object) this).isMouseGrabbed() && mc.isWindowActive() && mc.gui.screen() == null;
        double[] ai = Hands.drain(accumulatedDX, accumulatedDY, live);
        accumulatedDX += ai[0];
        accumulatedDY += ai[1];
    }
    @Inject(method = "handleAccumulatedMovement", at = @At("RETURN"))
    private void aispeler$na(CallbackInfo ci) { nl.timon.aispeler.Blik.frame(net.minecraft.client.Minecraft.getInstance().player); }
}
