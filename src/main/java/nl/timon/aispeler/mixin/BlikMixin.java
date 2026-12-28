package nl.timon.aispeler.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import nl.timon.aispeler.Blik;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Zet iets de blik van de AI elke tik terug, dan herstelt {@link Blik} hem vóór het vizier en vóór het bewegen. */
abstract class BlikMixin {
    @Mixin(Minecraft.class)
    abstract static class Vizier {
        @Inject(method = "pick(F)V", at = @At("HEAD"))
        private void aispeler$blik(CallbackInfo ci) { Blik.herstel(((Minecraft) (Object) this).player); }
    }
    @Mixin(LocalPlayer.class)
    abstract static class Lopen {
        @Inject(method = "aiStep", at = @At("HEAD"))
        private void aispeler$blik(CallbackInfo ci) { Blik.herstel((LocalPlayer) (Object) this); }
    }
    @Mixin(Entity.class)
    abstract static class Wie {
        @Inject(method = "setYRot", at = @At("HEAD"))
        private void aispeler$wie(float yaw, CallbackInfo ci) { Blik.gezet(this, yaw); }
    }
}
