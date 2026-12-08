package com.daomu26.mixin.client;

import io.netty.channel.ChannelHandlerContext;
import net.minecraft.network.Connection;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 26.3 的 ClientConnection = net.minecraft.network.Connection。
 * 只记录异常并取消这一次默认断线处理；不发送/修改任何包。
 */
@Mixin(Connection.class)
public class NetworkResilienceMixin {

    @Inject(method = "exceptionCaught", at = @At("HEAD"), cancellable = true)
    private void onExceptionCaught(ChannelHandlerContext context, Throwable cause, CallbackInfo ci) {
        System.out.println("[Debug] Network exception caught: " + cause);
        cause.printStackTrace(System.out);
        ci.cancel();
    }
}
