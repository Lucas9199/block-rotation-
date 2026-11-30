package com.blockrotation.mixin;

import net.minecraft.client.item.ItemModelManager;
import net.minecraft.client.render.entity.BipedEntityRenderer;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Anyone wearing a leather tunic is drawn wearing an elytra instead: no leather
 * armor, real elytra wings on the back (and the cape hides, like a real elytra).
 * The wings use the normal elytra animation, so they spread out when crouching.
 */
@Mixin(BipedEntityRenderer.class)
public abstract class ElytraDisguiseMixin {
    @Unique
    private static final ItemStack blockrotation$ELYTRA = new ItemStack(Items.ELYTRA);

    @Inject(method = "updateBipedRenderState", at = @At("TAIL"))
    private static void blockrotation$tunicToElytra(LivingEntity entity, BipedEntityRenderState state,
                                                    float tickProgress, ItemModelManager itemModelResolver,
                                                    CallbackInfo ci) {
        if (com.blockrotation.BlockRotation.enabled && state.equippedChestStack.isOf(Items.LEATHER_CHESTPLATE)) {
            state.equippedChestStack = blockrotation$ELYTRA;
        }
    }
}
