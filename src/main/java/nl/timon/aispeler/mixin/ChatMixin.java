package nl.timon.aispeler.mixin;

import net.minecraft.client.gui.screens.ChatScreen;
import nl.timon.aispeler.Recorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Legt je eigen commando's vast voordat een client-mod zoals Meteor ze onderschept (bijvoorbeeld ".toggle flight").
 * Gewone chatberichten worden niet opgenomen. Draait vóór andere mods dankzij de lage prioriteit. */
@Mixin(value = ChatScreen.class, priority = 100)
abstract class ChatMixin {
    @Inject(method = "handleChatInput", at = @At("HEAD"))
    private void aispeler$command(String text, boolean history, CallbackInfo ci) {
        Recorder.chatInput(text);
    }
}
