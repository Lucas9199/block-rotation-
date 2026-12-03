package com.blockrotation;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Prices, on your screen only.
 *
 * DonutSMP adds a price line under each item's name (icon + "$ 896"). This class:
 *  - LEARNS real Donut prices: whenever you hover a real (non-disguised) item that has
 *    Donut's price line, its price per item is remembered in config/blockrotation-prices.json.
 *  - REPLACES the number in Donut's price line on disguised items with the price of what
 *    they look like (learned Donut price if known, otherwise worth.json), times the count.
 *  - ADDS a line in Donut's exact style to items that have none (e.g. loot in the fake
 *    spawner menu), copied from the last Donut price line it saw.
 */
public final class Worth {
    private Worth() {}

    /** true if Donut's line shows the price of the whole stack, false if it's per item. */
    private static final boolean DONUT_SHOWS_STACK_TOTAL = true;

    private static final Map<Item, Double> PRICES = new HashMap<>();   // worth.json (fallback)
    private static final Map<Item, Double> LEARNED = new HashMap<>();  // scraped from Donut tooltips
    private static final Map<Item, Item> DISGUISE = new HashMap<>();
    /** GUI button items that shouldn't get a price line. */
    public static final Set<ItemStack> NO_WORTH = Collections.newSetFromMap(new IdentityHashMap<>());

    /** A lore line with no letters: up to 6 symbols/icons, then a number with optional K/M/B/T. */
    private static final Pattern PRICE_LINE =
            Pattern.compile("^[^A-Za-z0-9]{0,6}?([0-9][0-9,]*(?:\\.[0-9]+)?)\\s*([KMBTkmbt])?\\s*$");

    private static Text template;              // last Donut price line seen
    private static int templateStart, templateEnd;

    private static final Style LABEL = Style.EMPTY.withColor(0xFFFFFF).withItalic(false);
    private static final Style VALUE = Style.EMPTY.withColor(0x55FF55).withItalic(false);
    private static final Style ICON = Style.EMPTY.withColor(0x555555).withItalic(false);

    // ------------------------------------------------------------------ loading

    public static void load() {
        DISGUISE.put(Items.CRYING_OBSIDIAN, Items.NETHERITE_BLOCK);
        DISGUISE.put(Items.OBSIDIAN, Items.ANCIENT_DEBRIS);
        DISGUISE.put(Items.ZOMBIE_HEAD, Items.DRAGON_HEAD);
        DISGUISE.put(Items.COBBLESTONE, Items.GILDED_BLACKSTONE);
        DISGUISE.put(Items.DEEPSLATE_TILES, Items.DIAMOND_BLOCK);
        DISGUISE.put(Items.DEEPSLATE_BRICKS, Items.SPAWNER);
        DISGUISE.put(Items.END_STONE, Items.EMERALD_BLOCK);
        DISGUISE.put(Items.LEATHER_CHESTPLATE, Items.ELYTRA);
        DISGUISE.put(Items.COPPER_INGOT, Items.NETHERITE_INGOT);
        DISGUISE.put(Items.WOODEN_SWORD, Items.MACE);
        DISGUISE.put(Items.COPPER_HELMET, Items.NETHERITE_HELMET);
        DISGUISE.put(Items.COPPER_CHESTPLATE, Items.NETHERITE_CHESTPLATE);
        DISGUISE.put(Items.COPPER_LEGGINGS, Items.NETHERITE_LEGGINGS);
        DISGUISE.put(Items.COPPER_BOOTS, Items.NETHERITE_BOOTS);

        try (InputStream in = Worth.class.getResourceAsStream("/blockrotation/worth.json")) {
            if (in != null) readInto(JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)), PRICES);
        } catch (Exception ex) {
            BlockRotationClient.LOGGER.warn("Could not read worth.json", ex);
        }
        try {
            if (Files.exists(learnedFile())) readInto(JsonParser.parseString(Files.readString(learnedFile())), LEARNED);
        } catch (Exception ex) {
            BlockRotationClient.LOGGER.warn("Could not read learned prices", ex);
        }
    }

    private static void readInto(JsonElement json, Map<Item, Double> into) {
        for (Map.Entry<String, JsonElement> e : json.getAsJsonObject().entrySet()) {
            Identifier id = Identifier.tryParse(e.getKey());
            if (id != null) Registries.ITEM.getOptionalValue(id).ifPresent(item -> into.put(item, e.getValue().getAsDouble()));
        }
    }

    private static Path learnedFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("blockrotation-prices.json");
    }

    private static void saveLearned() {
        JsonObject o = new JsonObject();
        LEARNED.forEach((item, p) -> o.addProperty(Registries.ITEM.getId(item).toString(), p));
        try {
            Files.writeString(learnedFile(), new GsonBuilder().setPrettyPrinting().create().toJson(o));
        } catch (Exception ex) {
            BlockRotationClient.LOGGER.warn("Could not save learned prices", ex);
        }
    }

    // ------------------------------------------------------------------ prices

    /** The item this one is disguised as, or null. */
    public static Item disguiseOf(Item item) {
        return DISGUISE.get(item);
    }

    /** Price of one item as it appears (disguises included), or -1 if unknown. */
    public static double unit(Item item) {
        Item shown = DISGUISE.getOrDefault(item, item);
        Double p = LEARNED.get(shown);
        if (p == null) p = PRICES.get(shown);
        return p == null ? -1 : p;
    }

    private static void learn(Item item, double unitPrice) {
        if (unitPrice <= 0) return;
        Double old = LEARNED.get(item);
        if (old != null && Math.abs(old - unitPrice) <= old * 0.001) return;
        LEARNED.put(item, unitPrice);
        saveLearned();
    }

    // ------------------------------------------------------------------ tooltip

    public static void appendTooltip(ItemStack stack, List<Text> lines) {
        if (stack.isEmpty() || NO_WORTH.contains(stack)) return;
        Item item = stack.getItem();
        boolean disguised = DISGUISE.containsKey(item);

        // find Donut's price line (skip line 0, the item name)
        int idx = -1;
        Matcher m = null;
        for (int i = 1; i < lines.size(); i++) {
            Matcher mm = PRICE_LINE.matcher(lines.get(i).getString());
            if (mm.matches()) {
                idx = i;
                m = mm;
                break;
            }
        }

        if (idx >= 0) {
            template = lines.get(idx);
            templateStart = m.start(1);
            templateEnd = m.end(2) >= 0 ? m.end(2) : m.end(1);
            if (!disguised) {  // real item: remember Donut's price, leave its line alone
                double shownPrice = parse(m.group(1), m.group(2));
                learn(item, DONUT_SHOWS_STACK_TOTAL ? shownPrice / stack.getCount() : shownPrice);
                return;
            }
        }

        double u = unit(item);
        if (u < 0) {
            // no price known for what it looks like: hide Donut's line so the real (copper) price never shows
            if (idx >= 0 && disguised) lines.remove(idx);
            return;
        }
        String value = format(u * stack.getCount());

        if (idx >= 0) {
            lines.set(idx, replaceRange(lines.get(idx), templateStart, templateEnd, value));
        } else if (template != null) {
            lines.add(Math.min(1, lines.size()), replaceRange(template, templateStart, templateEnd, value));
        } else {
            // Donut style, right under the name:  ~$ 23K
            lines.add(Math.min(1, lines.size()), Text.literal("~").setStyle(ICON)
                    .append(Text.literal("$").setStyle(VALUE))
                    .append(Text.literal(" " + value).setStyle(LABEL)));
        }
    }

    /** Copies a line keeping every color/font, swapping characters [start, end) for repl. */
    private static Text replaceRange(Text line, int start, int end, String repl) {
        MutableText out = Text.empty();
        int[] pos = {0};
        line.visit((style, str) -> {
            StringBuilder b = new StringBuilder();
            for (int i = 0; i < str.length(); i++) {
                int g = pos[0] + i;
                if (g == start) b.append(repl);
                if (g < start || g >= end) b.append(str.charAt(i));
            }
            if (b.length() > 0) out.append(Text.literal(b.toString()).setStyle(style));
            pos[0] += str.length();
            return Optional.empty();
        }, Style.EMPTY);
        return out;
    }

    private static double parse(String number, String suffix) {
        double v = Double.parseDouble(number.replace(",", ""));
        if (suffix != null) {
            switch (Character.toUpperCase(suffix.charAt(0))) {
                case 'K' -> v *= 1e3;
                case 'M' -> v *= 1e6;
                case 'B' -> v *= 1e9;
                case 'T' -> v *= 1e12;
                default -> { }
            }
        }
        return v;
    }

    /** 950 -> 950, 1234 -> 1.23K, 2500000 -> 2.5M */
    public static String format(double v) {
        String[] suffix = {"", "K", "M", "B", "T"};
        int i = 0;
        while (v >= 1000 && i < suffix.length - 1) {
            v /= 1000;
            i++;
        }
        String s = String.format(java.util.Locale.ROOT, "%.2f", v);
        if (s.contains(".")) s = s.replaceAll("0+$", "").replaceAll("\\.$", "");
        return s + suffix[i];
    }
}
