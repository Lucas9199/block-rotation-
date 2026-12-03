package com.blockrotation.mixin;

import com.blockrotation.BlockRotation;
import com.blockrotation.DisguiseStacks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Fake netherite armor is "enchanted", so it gets the enchantment shine (in hand, inventory and worn). */
@Mixin(ItemStack.class)
public abstract class CopperArmorGlintMixin {
    @Inject(method = "hasGlint", at = @At("HEAD"), cancellable = true)
    private void blockrotation$shine(CallbackInfoReturnable<Boolean> cir) {
        if (BlockRotation.enabled && DisguiseStacks.isCopperArmor(((ItemStack) (Object) this).getItem())
                && MinecraftClient.getInstance().isOnThread()) {
            cir.setReturnValue(true);
        }
    }
}
