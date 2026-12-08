package com.daomu26.mixin.client;

import com.daomu26.client.LocalSkinManager;
import com.daomu26.client.RemoteSkinManager;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 更衣室：只覆盖本机玩家自己的皮肤，不影响其他玩家。 */
@Mixin(AbstractClientPlayer.class)
public class LocalSkinMixin {
    @Inject(method = "getSkin", at = @At("HEAD"), cancellable = true)
    private void daomu$localSkin(CallbackInfoReturnable<PlayerSkin> cir) {
        AbstractClientPlayer self = (AbstractClientPlayer) (Object) this;
        PlayerSkin custom = RemoteSkinManager.skinFor(self);
        if (custom == null) custom = LocalSkinManager.skinFor(self);
        if (custom != null) {
            cir.setReturnValue(custom);
        }
    }
}
