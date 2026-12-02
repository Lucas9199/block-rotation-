package com.blockrotation.mixin;

import com.blockrotation.BlockRotation;
import com.blockrotation.VisualsPack;
import net.minecraft.client.MinecraftClient;
import net.minecraft.resource.ResourcePack;
import net.minecraft.resource.ResourcePackManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.ArrayList;
import java.util.List;

/** Adds the BlockRotation visuals on top of the client's resources (last = highest priority) while ON. */
@Mixin(ResourcePackManager.class)
public abstract class VisualsPackMixin {
    @Inject(method = "createResourcePacks", at = @At("RETURN"), cancellable = true)
    private void blockrotation$addVisuals(CallbackInfoReturnable<List<ResourcePack>> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null || (Object) this != client.getResourcePackManager()) return;
        VisualsPack.loaded = false;
        if (!BlockRotation.enabled) return;
        ResourcePack visuals = VisualsPack.create();
        if (visuals == null) return;
        List<ResourcePack> packs = new ArrayList<>(cir.getReturnValue());
        packs.add(visuals);
        cir.setReturnValue(packs);
        VisualsPack.loaded = true;
    }
}
