package nl.timon.aispeler.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Alleen voor de clienttest: Xvfb met llvmpipe heeft geen sRGB-framebuffer, dus vraag er geen om. */
@Mixin(targets = "com.mojang.renderpearl.backend.opengl.GlBackend", remap = false)
public class NoSrgbMixin {
    @Redirect(method = "createWindow", at = @At(value = "INVOKE", target = "Lorg/lwjgl/sdl/SDLVideo;SDL_GL_SetAttribute(II)Z"), remap = false)
    private static boolean aispelerTestNoSrgb(int attr, int value) {
        return org.lwjgl.sdl.SDLVideo.SDL_GL_SetAttribute(attr, attr == 22 ? 0 : value);
    }
}
