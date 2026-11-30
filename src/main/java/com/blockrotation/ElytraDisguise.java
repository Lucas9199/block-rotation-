package com.blockrotation;

import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/** Swaps a worn leather tunic for an elytra in whatever is about to be drawn. */
public final class ElytraDisguise {
    private ElytraDisguise() {}

    private static final ItemStack ELYTRA = new ItemStack(Items.ELYTRA);

    public static void swap(BipedEntityRenderState state) {
        if (BlockRotation.enabled && state.equippedChestStack.isOf(Items.LEATHER_CHESTPLATE)) {
            state.equippedChestStack = ELYTRA;
        }
    }
}
