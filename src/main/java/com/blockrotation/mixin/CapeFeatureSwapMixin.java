package com.blockrotation.mixin;

import com.blockrotation.ElytraDisguise;
import net.minecraft.client.render.command.OrderedRenderCommandQueue;
import net.minecraft.client.render.entity.feature.CapeFeatureRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Hide the cape behind the fake elytra, like a real one. */
@Mixin(CapeFeatureRenderer.class)
public abstract class CapeFeatureSwapMixin {
    @Inject(method = "render(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/command/OrderedRenderCommandQueue;ILnet/minecraft/client/render/entity/state/PlayerEntityRenderState;FF)V", at = @At("HEAD"))
    private void blockrotation$swapTunic(MatrixStack matrices, OrderedRenderCommandQueue queue, int light,
                                         PlayerEntityRenderState state, float limbAngle, float limbDistance,
                                         CallbackInfo ci) {
        ElytraDisguise.swap(state);
    }
}
