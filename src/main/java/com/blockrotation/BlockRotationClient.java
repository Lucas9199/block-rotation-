package com.blockrotation;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.BlockRenderLayerMap;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.resource.ResourcePackManager;
import net.minecraft.resource.ResourcePackProfile;
import net.minecraft.util.Formatting;
import net.minecraft.client.render.BlockRenderLayer;
import net.minecraft.entity.EntityType;
import net.minecraft.registry.Registries;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;

public class BlockRotationClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("blockrotation");

    /** Controls > BlockRotation > Toggle BlockRotation. Unbound until you pick a key. */
    private static KeyBinding toggleKey;

    /** ON/OFF notice: small text in the top-left, just under Lunar's "FPS Boost" label. */
    private static final int NOTICE_X = 4, NOTICE_Y = 46;   // GUI pixels; raise/lower NOTICE_Y to move it
    private static final float NOTICE_SCALE = 0.75f;
    private static final long NOTICE_MILLIS = 4000;         // long enough to still show after the reload
    private static long noticeUntil;
    private static boolean noticeOn;

    @Override
    public void onInitializeClient() {
        // The spawner texture has see-through gaps; draw the fake spawner in the cutout layer.
        BlockRenderLayerMap.putBlock(BlockRotation.FAKE_SPAWNER, BlockRenderLayer.CUTOUT);

        // All the look/name swaps live in a built-in resource pack, so turning the mod off
        // just switches that pack off (it also shows in Options > Resource Packs).
        ResourceManagerHelper.registerBuiltinResourcePack(Identifier.of("blockrotation", "visuals"),
                FabricLoader.getInstance().getModContainer("blockrotation").orElseThrow(),
                Text.literal("BlockRotation"), ResourcePackActivationType.DEFAULT_ENABLED);

        loadEnabled();
        toggleKey = KeyBindingHelper.registerKeyBinding(new KeyBinding("key.blockrotation.toggle",
                InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN,
                KeyBinding.Category.create(Identifier.of("blockrotation", "main"))));

        HudElementRegistry.addLast(Identifier.of("blockrotation", "toggle_notice"), (context, tickCounter) -> {
            if (System.currentTimeMillis() > noticeUntil) return;
            MinecraftClient c = MinecraftClient.getInstance();
            context.getMatrices().pushMatrix();
            context.getMatrices().scale(NOTICE_SCALE, NOTICE_SCALE);
            context.drawTextWithShadow(c.textRenderer, Text.literal("BlockRotation: " + (noticeOn ? "ON" : "OFF")),
                    Math.round(NOTICE_X / NOTICE_SCALE), Math.round(NOTICE_Y / NOTICE_SCALE),
                    noticeOn ? 0xFF55FF55 : 0xFFFF5555);
            context.getMatrices().popMatrix();
        });

        Worth.load();
        ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            if (TooltipDisguise.busy || !BlockRotation.enabled) return;
            TooltipDisguise.apply(stack, context, type, lines);
            Worth.appendTooltip(stack, lines);
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (!synced) {                     // first tick: make the pack match the saved on/off setting
                synced = true;
                applyPack(client);
            }
            while (toggleKey.wasPressed()) toggle(client);
            if (!BlockRotation.enabled && client.currentScreen instanceof FakeSpawnerScreen screen) screen.close();
            SpawnerManager.tick(client);
            if (client.currentScreen instanceof FakeSpawnerScreen screen) screen.refresh();
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> SpawnerManager.save());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> SpawnerManager.save());

        // Client-only commands (never sent to the server):
        //   /fakespawner <mob>        look at a spawner to change it, otherwise sets the default for new ones
        //   /fakespawner count <n>    set the stack size of the spawner you're looking at
        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
            dispatcher.register(ClientCommandManager.literal("fakespawner")
                .then(ClientCommandManager.literal("count")
                    .then(ClientCommandManager.argument("n", IntegerArgumentType.integer(1))
                        .executes(ctx -> {
                            BlockPos pos = lookedAtSpawner();
                            if (pos == null) {
                                ctx.getSource().sendError(Text.literal("Look at a fake spawner first"));
                                return 0;
                            }
                            int n = IntegerArgumentType.getInteger(ctx, "n");
                            SpawnerManager.setCount(pos, n);
                            ctx.getSource().sendFeedback(Text.literal("Spawner stack set to " + n));
                            return 1;
                        })))
                .then(ClientCommandManager.argument("mob", StringArgumentType.word())
                    .executes(BlockRotationClient::setMob))));
    }

    private static boolean synced;

    /** The built-in "visuals" pack (textures, item looks, names). */
    private static String packId(MinecraftClient client) {
        for (ResourcePackProfile p : client.getResourcePackManager().getProfiles()) {
            String id = p.getId();
            if (id.equals("blockrotation:visuals")) return id;
        }
        for (ResourcePackProfile p : client.getResourcePackManager().getProfiles()) {
            String id = p.getId();
            if (id.contains("blockrotation") && id.contains("visuals")) return id;
        }
        StringBuilder all = new StringBuilder();
        for (ResourcePackProfile p : client.getResourcePackManager().getProfiles()) all.append(p.getId()).append(", ");
        LOGGER.warn("BlockRotation visuals pack not found. Packs: {}", all);
        return null;
    }

    /** Turns the visuals pack on/off to match BlockRotation.enabled, reloading only if it changed. */
    private static void applyPack(MinecraftClient client) {
        String pack = packId(client);
        if (pack == null) return;
        ResourcePackManager manager = client.getResourcePackManager();
        boolean isOn = manager.getEnabledIds().contains(pack);
        if (isOn == BlockRotation.enabled) return;
        if (BlockRotation.enabled) manager.enable(pack);
        else manager.disable(pack);
        client.options.refreshResourcePacks(manager); // saves the pack list and reloads textures
    }

    /** Switches every BlockRotation feature (and its visuals pack) on or off. */
    private static void toggle(MinecraftClient client) {
        BlockRotation.enabled = !BlockRotation.enabled;
        saveEnabled();
        applyPack(client);
        if (client.worldRenderer != null) client.worldRenderer.reload(); // redraw blocks right away
        noticeOn = BlockRotation.enabled;
        noticeUntil = System.currentTimeMillis() + NOTICE_MILLIS;
    }

    private static java.nio.file.Path settingsFile() {
        return FabricLoader.getInstance().getConfigDir().resolve("blockrotation.txt");
    }

    private static void loadEnabled() {
        try {
            if (java.nio.file.Files.exists(settingsFile())) {
                BlockRotation.enabled = !java.nio.file.Files.readString(settingsFile()).trim().equals("enabled=false");
            }
        } catch (Exception ex) {
            LOGGER.warn("Could not read blockrotation.txt", ex);
        }
    }

    private static void saveEnabled() {
        try {
            java.nio.file.Files.writeString(settingsFile(), "enabled=" + BlockRotation.enabled);
        } catch (Exception ex) {
            LOGGER.warn("Could not save blockrotation.txt", ex);
        }
    }

    private static int setMob(CommandContext<FabricClientCommandSource> ctx) {
        String name = StringArgumentType.getString(ctx, "mob");
        Identifier id = Identifier.tryParse(name.contains(":") ? name : "minecraft:" + name);
        Optional<EntityType<?>> type = id == null ? Optional.empty() : Registries.ENTITY_TYPE.getOptionalValue(id);
        if (type.isEmpty()) {
            ctx.getSource().sendError(Text.literal("Unknown mob: " + name));
            return 0;
        }
        BlockPos pos = lookedAtSpawner();
        if (pos != null) {
            SpawnerManager.setType(pos, type.get());
            ctx.getSource().sendFeedback(Text.literal("This spawner is now: " + id.getPath()));
        } else {
            BlockRotation.spawnerMob = type.get();
            ctx.getSource().sendFeedback(Text.literal("New fake spawners will be: " + id.getPath()));
        }
        return 1;
    }

    private static BlockPos lookedAtSpawner() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world != null && client.crosshairTarget instanceof BlockHitResult hit
                && client.world.getBlockState(hit.getBlockPos()).isOf(BlockRotation.FAKE_SPAWNER)) {
            return hit.getBlockPos();
        }
        return null;
    }
}
