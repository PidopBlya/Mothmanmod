package com.mothman.fabric.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mothman.client.ClientMothman;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.util.Mth;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(FogRenderer.class)
public abstract class FogMixin {
    @Inject(method = "setupFog", at = @At("TAIL"))
    private static void mothman$fog(Camera camera, FogRenderer.FogMode mode, float distance, boolean thick, float partial, CallbackInfo info) {
        float dread = ClientMothman.dread;
        if (dread < 0.03F) return;
        RenderSystem.setShaderFogStart(Mth.lerp(dread, RenderSystem.getShaderFogStart(), 3F));
        RenderSystem.setShaderFogEnd(Mth.lerp(dread, RenderSystem.getShaderFogEnd(), 34F));
    }
}
