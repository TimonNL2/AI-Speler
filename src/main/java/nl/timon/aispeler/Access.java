package nl.timon.aispeler;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import nl.timon.aispeler.mixin.ScreenAccess;

final class Access {
    private Access() {}
    static int left(AbstractContainerScreen<?> s) { return ((ScreenAccess) s).aispeler$left(); }
    static int top(AbstractContainerScreen<?> s) { return ((ScreenAccess) s).aispeler$top(); }
}
