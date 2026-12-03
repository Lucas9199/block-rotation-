package com.blockrotation;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;

import java.util.HashMap;
import java.util.Map;

/**
 * The "real" item each disguised item copies its tooltip and name color from.
 * Copper armor copies a fully enchanted netherite piece (so it gets the cyan name,
 * the enchantment lines and netherite's armor stats).
 */
public final class DisguiseStacks {
    private DisguiseStacks() {}

    private static final Map<Item, ItemStack> CACHE = new HashMap<>();
    private static ClientWorld cachedFor;

    public static boolean isCopperArmor(Item item) {
        return item == Items.COPPER_HELMET || item == Items.COPPER_CHESTPLATE
                || item == Items.COPPER_LEGGINGS || item == Items.COPPER_BOOTS;
    }

    /** The stack to copy from, or null if this item isn't disguised. */
    public static ItemStack display(Item item) {
        Item target = Worth.disguiseOf(item);
        if (target == null) return null;
        ClientWorld world = MinecraftClient.getInstance().world;
        if (world != cachedFor) {          // enchantments come from the world, so rebuild per world
            CACHE.clear();
            cachedFor = world;
        }
        ItemStack cached = CACHE.get(item);
        if (cached != null) return cached;

        ItemStack stack = new ItemStack(target);
        if (isCopperArmor(item) && world != null) {
            Registry<Enchantment> reg = world.getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
            if (item == Items.COPPER_HELMET) {
                add(stack, reg, Enchantments.PROTECTION, 4);
                add(stack, reg, Enchantments.RESPIRATION, 3);
                add(stack, reg, Enchantments.AQUA_AFFINITY, 1);
            } else if (item == Items.COPPER_CHESTPLATE) {
                add(stack, reg, Enchantments.PROTECTION, 4);
                add(stack, reg, Enchantments.THORNS, 3);
            } else if (item == Items.COPPER_LEGGINGS) {
                add(stack, reg, Enchantments.BLAST_PROTECTION, 4);
                add(stack, reg, Enchantments.SWIFT_SNEAK, 3);
            } else {
                add(stack, reg, Enchantments.BLAST_PROTECTION, 4);
                add(stack, reg, Enchantments.FEATHER_FALLING, 4);
                add(stack, reg, Enchantments.DEPTH_STRIDER, 3);
            }
            add(stack, reg, Enchantments.UNBREAKING, 3);
            add(stack, reg, Enchantments.MENDING, 1);
        }
        if (world != null || !isCopperArmor(item)) CACHE.put(item, stack);
        return stack;
    }

    private static void add(ItemStack stack, Registry<Enchantment> reg, RegistryKey<Enchantment> key, int level) {
        reg.getOptional(key).ifPresent(entry -> stack.addEnchantment(entry, level));
    }
}
