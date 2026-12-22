package nl.timon.aispeler.mixin;

import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import nl.timon.aispeler.Recorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Ruwe toetsaanslagen en muisklikken voor de opname, ook toetsen die geen Minecraft-functie hebben
 * (zoals een sneltoets van Meteor). Alleen lezen. Typen in de chat, een bord of een boek wordt niet opgenomen. */
abstract class InputMixin {
    @Mixin(value = KeyboardHandler.class, priority = 100)
    abstract static class Keys {
        @Inject(method = "keyPress", at = @At("HEAD"))
        private void aispeler$key(long window, int action, KeyEvent event, CallbackInfo ci) {
            Recorder.rawKey(event.key(), action, event.modifiers());
        }
    }
    @Mixin(value = MouseHandler.class, priority = 100)
    abstract static class Buttons {
        @Inject(method = "onButton", at = @At("HEAD"))
        private void aispeler$button(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
            Recorder.rawButton(info.button(), action, info.modifiers());
            if (action == 1) nl.timon.aispeler.Hands.physicalClick(info.button());
        }
    }
}
