package nl.timon.aispeler.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import nl.timon.aispeler.WorldMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Elke blokverandering die binnenkomt meteen op de kaart zetten, ook stromende lava en stromend water. */
@Mixin(ClientLevel.class)
abstract class BlockChangeMixin {
    @Inject(method = "sendBlockUpdated", at = @At("HEAD"))
    private void aispeler$changed(BlockPos pos, BlockState old, BlockState now, int flags, CallbackInfo ci) {
        WorldMap.changed(((ClientLevel) (Object) this).dimension().identifier().toString(), pos.getX(), pos.getY(), pos.getZ(), now);
    }
}
