package com.blockrotation;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resource.DirectoryResourcePack;
import net.minecraft.resource.ResourcePack;
import net.minecraft.resource.ResourcePackInfo;
import net.minecraft.resource.ResourcePackSource;
import net.minecraft.text.Text;

import java.nio.file.Path;
import java.util.Optional;

/**
 * The look/name swaps (resourcepacks/visuals inside the mod jar). They are added straight
 * into the game's resources while BlockRotation is ON, so nothing shows up in
 * Options > Resource Packs. Turning the mod on/off just reloads resources.
 */
public final class VisualsPack {
    private VisualsPack() {}

    /** Whether the last resource load included the visuals. */
    public static boolean loaded;

    public static ResourcePack create() {
        Optional<Path> root = FabricLoader.getInstance().getModContainer("blockrotation")
                .flatMap(mod -> mod.findPath("resourcepacks/visuals"));
        if (root.isEmpty()) {
            BlockRotationClient.LOGGER.warn("BlockRotation visuals folder missing from the mod jar");
            return null;
        }
        return new DirectoryResourcePack(new ResourcePackInfo("blockrotation_visuals",
                Text.literal("BlockRotation"), ResourcePackSource.BUILTIN, Optional.empty()), root.get());
    }
}
