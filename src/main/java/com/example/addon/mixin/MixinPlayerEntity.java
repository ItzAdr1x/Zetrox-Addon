package com.example.addon.mixin;

import com.example.addon.modules.zetrox.FakeName;
import meteordevelopment.meteorclient.systems.modules.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlayerEntity.class)
public class MixinPlayerEntity {

    // 1. Für den Chat und Standard-Anzeigen
    @Inject(method = "getDisplayName", at = @At("HEAD"), cancellable = true)
    private void onGetDisplayName(CallbackInfoReturnable<Text> cir) {
        changeName(cir);
    }

    // 2. Für das Namensschild über dem Kopf in der 1.21.1
    @Inject(method = "getName", at = @At("HEAD"), cancellable = true)
    private void onGetName(CallbackInfoReturnable<Text> cir) {
        changeName(cir);
    }

    // Gemeinsame Logik für beide Methoden
    private void changeName(CallbackInfoReturnable<Text> cir) {
        FakeName module = Modules.get().get(FakeName.class);

        if (module != null && module.isActive()) {
            PlayerEntity player = (PlayerEntity) (Object) this;
            MinecraftClient mc = MinecraftClient.getInstance();

            // Nur unseren eigenen Namen clientseitig ersetzen
            if (mc.player != null && player.getUuid().equals(mc.player.getUuid())) {
                cir.setReturnValue(Text.literal(module.getFakeName()));
            }
        }
    }
}
