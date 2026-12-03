package com.blockrotation;

import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.tooltip.TooltipType;
import net.minecraft.text.Text;
import net.minecraft.text.TranslatableTextContent;

import java.util.ArrayList;
import java.util.List;

/**
 * Makes a disguised item's tooltip match the real thing:
 *  - the name line gets the real item's color (Elytra and Mace names are purple)
 *  - the attribute section ("When on Body: +3 Armor", sword damage...) is swapped for
 *    the real item's (an elytra has none, a mace shows mace damage/speed)
 */
public final class TooltipDisguise {
    private TooltipDisguise() {}

    /** True while we build the real item's tooltip, so our own hooks don't run on it. */
    public static boolean busy;

    public static void apply(ItemStack stack, Item.TooltipContext context, TooltipType type, List<Text> lines) {
        Item target = Worth.disguiseOf(stack.getItem());
        if (target == null || lines.isEmpty()) return;

        List<Text> real;
        busy = true;
        try {
            real = DisguiseStacks.display(stack.getItem()).getTooltip(context, MinecraftClient.getInstance().player, type);
        } finally {
            busy = false;
        }
        if (real.isEmpty()) return;

        if (!stack.contains(DataComponentTypes.CUSTOM_NAME)) lines.set(0, real.get(0));

        // enchantments: show the real item's (e.g. Protection IV ... Mending) right under the name
        List<Text> realEnchants = new ArrayList<>();
        for (int i = 1; i < real.size(); i++) if (isEnchantment(real.get(i))) realEnchants.add(real.get(i));
        if (!realEnchants.isEmpty()) {
            for (int i = lines.size() - 1; i >= 1; i--) if (isEnchantment(lines.get(i))) lines.remove(i);
            lines.addAll(Math.min(1, lines.size()), realEnchants);
        }

        // remove the fake item's attribute section, remember where it was
        int insertAt = -1;
        boolean blankBefore = false;
        for (int i = 0; i < lines.size(); i++) {
            if (isAttribute(lines.get(i))) {
                if (insertAt < 0) {
                    blankBefore = i > 0 && lines.get(i - 1).getString().isEmpty();
                    insertAt = blankBefore ? i - 1 : i;
                }
                lines.remove(i--);
            }
        }
        if (blankBefore) lines.remove(insertAt); // the blank line that came before the section

        // copy the real item's attribute section (with its blank line before it)
        List<Text> section = new ArrayList<>();
        for (int i = 1; i < real.size(); i++) {
            if (isAttribute(real.get(i))) {
                if (section.isEmpty() && real.get(i - 1).getString().isEmpty()) section.add(real.get(i - 1));
                section.add(real.get(i));
            }
        }
        if (section.isEmpty()) return;
        int at = insertAt >= 0 ? Math.min(insertAt, lines.size()) : lines.size();
        lines.addAll(at, section);
    }

    private static boolean isEnchantment(Text line) {
        return line.getContent() instanceof TranslatableTextContent tr && tr.getKey().startsWith("enchantment.");
    }

    private static boolean isAttribute(Text line) {
        if (isAttributeKey(line)) return true;
        for (Text sibling : line.getSiblings()) if (isAttributeKey(sibling)) return true;
        return false;
    }

    private static boolean isAttributeKey(Text t) {
        if (t.getContent() instanceof TranslatableTextContent tr) {
            String key = tr.getKey();
            return key.startsWith("item.modifiers.") || key.startsWith("attribute.modifier.");
        }
        return false;
    }
}
