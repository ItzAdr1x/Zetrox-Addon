package com.example.addon.mixin;

import com.example.addon.modules.zetrox.FakeName;
import com.mojang.authlib.GameProfile;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerListEntry.class)
public class MixinPlayerListEntry {

    @Shadow
    private GameProfile profile;

    @Inject(method = "getDisplayName", at = @At("HEAD"), cancellable = true)
    private void onGetDisplayName(CallbackInfoReturnable<Text> cir) {
        FakeName module = Modules.get().get(FakeName.class);

        if (module != null && module.isActive()) {
            MinecraftClient mc = MinecraftClient.getInstance();

            // Nutzt direkt das gefundene Profil und greift auf die ID zu
            if (mc.player != null && this.profile != null && this.profile.id().equals(mc.player.getUuid())) {
                cir.setReturnValue(Text.literal(module.getFakeName()));
            }
        }
    }
}
