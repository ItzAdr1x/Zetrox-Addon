package com.example.addon.mixin;

import com.example.addon.modules.zetrox.Swing;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.render.RenderTickCounter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class MixinGameRenderer {

    @Inject(method = "render", at = @At("HEAD"))
    private void onRender(RenderTickCounter tickCounter, boolean tick, CallbackInfo ci) {
        // Holt das Modul aus deinem Zetrox-Package
        Swing swing = Modules.get().get(Swing.class);
        if (swing == null || !swing.isActive()) return;
        if (!swing.isMotionBlurEnabled()) return;

        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;

        // Die originale Tracking-Logik
        swing.trackSwingProgress(mc.player.getHandSwingProgress(0.5f));
    }
}
