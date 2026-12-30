package nl.timon.aispeler.mixin;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Leest hoe lang de vaste pauze na een gebroken blok nog duurt. Alleen lezen: de pauze zelf blijft zoals hij is. */
@Mixin(MultiPlayerGameMode.class)
public interface BreekAccess {
    @Accessor("destroyDelay") int aispeler$pauze();
}
