package com.daomu26.mixin.client;

import com.daomu26.client.ClientModules;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 防截图：打开后取消 F2 的截图保存；不影响游戏画面。 */
@Mixin(Screenshot.class)
public class ScreenshotMixin {
    @Inject(method = "grab(Lnet/minecraft/client/Minecraft;Z)V", at = @At("HEAD"), cancellable = true)
    private static void daomu$blockScreenshot(Minecraft mc, boolean bl, CallbackInfo ci) {
        if (ClientModules.antiScreenshot) {
            ci.cancel();
        }
    }
}
