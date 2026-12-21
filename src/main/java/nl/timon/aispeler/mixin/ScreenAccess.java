package nl.timon.aispeler.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Leest waar een menu op het scherm staat, zodat de AI op dezelfde plek klikt als jij zou doen. */
@Mixin(AbstractContainerScreen.class)
public interface ScreenAccess {
    @Accessor("leftPos") int aispeler$left();
    @Accessor("topPos") int aispeler$top();
}
