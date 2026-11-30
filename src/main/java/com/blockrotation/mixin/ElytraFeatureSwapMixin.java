package com.blockrotation.mixin;

import com.blockrotation.ElytraDisguise;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.ElytraFeatureRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Players and mobs: draw a worn leather tunic as an elytra (no tunic, real wings). */
@Mixin(ElytraFeatureRenderer.class)
public abstract class ElytraFeatureSwapMixin {
    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/BipedEntityRenderState;FF)V", at = @At("HEAD"))
    private void blockrotation$swapTunic(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                          BipedEntityRenderState state, float limbAngle, float limbDistance,
                                          CallbackInfo ci) {
        ElytraDisguise.swap(state);
    }
}
