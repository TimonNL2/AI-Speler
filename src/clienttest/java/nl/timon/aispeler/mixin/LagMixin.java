package nl.timon.aispeler.mixin;

import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import java.util.concurrent.TimeUnit;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Alleen voor de clienttest: vertraging op de verbinding van de client met een (test)server, zoals op een echte server.
 * -Daispeler.lag=ms (heen en terug elk de helft). */
@Mixin(Connection.class)
public abstract class LagMixin {
    @Inject(method = "channelActive", at = @At("TAIL"))
    private void aispelerTestLag(ChannelHandlerContext ctx, CallbackInfo ci) {
        int ms = Integer.getInteger("aispeler.lag", 0);
        if (ms <= 0 || ((Connection) (Object) this).getReceiving() != PacketFlow.CLIENTBOUND) return;
        if (ctx.pipeline().get("aispeler_lag") != null) return;
        long half = ms / 2;
        ctx.pipeline().addFirst("aispeler_lag", new ChannelDuplexHandler() {
            @Override public void channelRead(ChannelHandlerContext c, Object msg) {
                c.executor().schedule(() -> c.fireChannelRead(msg), half, TimeUnit.MILLISECONDS);
            }
            @Override public void write(ChannelHandlerContext c, Object msg, ChannelPromise p) {
                c.executor().schedule(() -> { c.write(msg, p); c.flush(); }, half, TimeUnit.MILLISECONDS);
            }
        });
        System.out.println("CLIENTTEST info vertraging " + ms + " ms op de verbinding");
    }
}
