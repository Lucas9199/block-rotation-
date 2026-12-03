package com.blockrotation.mixin;

import com.blockrotation.BlockRotation;
import com.blockrotation.Worth;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Rarity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Name color comes from rarity. Give disguised items the real item's rarity, so the
 * fake Mace and Elytra names are purple everywhere (tooltip and the name that pops up
 * over the hotbar). Only on the client's own thread.
 */
@Mixin(ItemStack.class)
public abstract class DisguiseRarityMixin {
    @Inject(method = "getRarity", at = @At("HEAD"), cancellable = true)
    private void blockrotation$realRarity(CallbackInfoReturnable<Rarity> cir) {
        if (!BlockRotation.enabled) return;
        Item target = Worth.disguiseOf(((ItemStack) (Object) this).getItem());
        if (target == null || !MinecraftClient.getInstance().isOnThread()) return;
        // copper armor copies an enchanted netherite piece, so its name is cyan like real enchanted netherite
        cir.setReturnValue(com.blockrotation.DisguiseStacks.display(((ItemStack) (Object) this).getItem()).getRarity());
    }
}
