package com.daomu26.mixin.client;

import com.daomu26.client.XrayPack;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 矿透的真实矿脉渲染：
 *
 * <p>原版只隐藏石头模型还不够，因为方块面剔除会检查相邻方块是否遮挡，
 * 被石头包围的矿石面根本不会生成，看起来就变成“只有贴空气的矿才显示”。
 * 这里在矿透开启时强制所有矿物方块的面参与渲染，矿石纹理仍然是原版贴图。</p>
 */
@Mixin(Block.class)
public class XrayRenderMixin {
    @Inject(method = "shouldRenderFace", at = @At("HEAD"), cancellable = true)
    private static void daomu$xrayOreFace(BlockState state, BlockState neighbor, Direction direction,
                                          CallbackInfoReturnable<Boolean> cir) {
        if (XrayPack.isActiveFast() && XrayPack.isOre(state)) {
            cir.setReturnValue(true);
        }
    }
}
