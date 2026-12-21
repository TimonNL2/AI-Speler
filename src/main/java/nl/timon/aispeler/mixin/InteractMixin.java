package nl.timon.aispeler.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.phys.BlockHitResult;
import nl.timon.aispeler.Recorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Meldt de handelingen van de speler aan de opname. Alleen lezen: de mixin annuleert of wijzigt niets. */
@Mixin(MultiPlayerGameMode.class)
abstract class InteractMixin {
    @Inject(method = "startDestroyBlock", at = @At("HEAD"))
    private void aispeler$dig(BlockPos pos, Direction face, CallbackInfoReturnable<Boolean> ci) {
        Recorder.digStart(pos, face);
    }
    @Inject(method = "useItemOn", at = @At("RETURN"))
    private void aispeler$useOn(LocalPlayer player, InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<InteractionResult> ci) {
        Recorder.usedOn(hand, hit, ci.getReturnValue().consumesAction());
    }
    @Inject(method = "useItem", at = @At("RETURN"))
    private void aispeler$use(Player player, InteractionHand hand, CallbackInfoReturnable<InteractionResult> ci) {
        Recorder.used(hand, ci.getReturnValue().consumesAction());
    }
    @Inject(method = "attack", at = @At("HEAD"))
    private void aispeler$attack(Player player, Entity target, CallbackInfo ci) {
        Recorder.attacked(target);
    }
    @Inject(method = "handleContainerInput", at = @At("HEAD"))
    private void aispeler$click(int container, int slot, int button, ContainerInput input, Player player, CallbackInfo ci) {
        Recorder.clicked(container, slot, button, input.name());
    }
}
