package com.daomu26.mixin.client;

import com.daomu26.client.XrayPack;
import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 矿透开启时强制满亮度：
 * 26.3 的亮度由 LightmapRenderState 决定，单纯把 gamma 拉到 1.0 仍会把地下压成深蓝黑。
 * 这里把亮度、夜视强度、天空光都顶满，并清掉黑暗效果，保证矿石原贴图看得清。
 */
@Mixin(LightmapRenderStateExtractor.class)
public class XrayLightmapMixin {
    @Inject(method = "extract", at = @At("TAIL"))
    private void daomu$xrayBright(LightmapRenderState state, float partialTick, CallbackInfo ci) {
        if (!XrayPack.active()) {
            return;
        }
        state.brightness = 1.0f;
        state.nightVisionEffectIntensity = 1.0f;
        state.darknessEffectScale = 0.0f;
        state.skyFactor = Math.max(state.skyFactor, 1.0f);
        state.blockFactor = Math.max(state.blockFactor, 1.4f);
        // 让 Lightmap 重新上传，否则光影贴图还停留在旧的黑暗版本。
        state.needsUpdate = true;
    }
}
