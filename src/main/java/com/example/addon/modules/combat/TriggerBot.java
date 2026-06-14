package com.example.addon.modules.combat;

import com.example.addon.AddonTemplate;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.BoolSetting;
import meteordevelopment.meteorclient.settings.DoubleSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.SpawnGroup;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.Hand;

public class TriggerBot extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    public boolean sendToggleMsg() { return false; }

    private final Setting<Boolean> targetPlayers = sgGeneral.add(new BoolSetting.Builder()
        .name("players")
        .description("Greift echte Spieler an.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> targetMonsters = sgGeneral.add(new BoolSetting.Builder()
        .name("monsters")
        .description("Greift Monster (Zombies, Creeper etc.) an.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> targetAnimals = sgGeneral.add(new BoolSetting.Builder()
        .name("animals")
        .description("Greift friedliche Tiere an.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Double> range = sgGeneral.add(new DoubleSetting.Builder()
        .name("range")
        .description("Maximale Reichweite für den Schlag.")
        .defaultValue(3.0)
        .min(1.0)
        .max(6.0)
        .sliderMax(6.0)
        .build()
    );

    public TriggerBot() {
        super(AddonTemplate.COMBAT, "triggerbot", "Hits a Mob when u are with ur crosshair on a Mob.");
    }

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null || mc.currentScreen != null) return;

        Entity target = mc.targetedEntity;
        if (target == null) return;
        if (!target.isAlive() || mc.player.distanceTo(target) > range.get()) return;
        if (!isValidTarget(target)) return;

        if (mc.player.getAttackCooldownProgress(0.5f) >= 1.0f) {
            if (mc.interactionManager != null) {
                mc.interactionManager.attackEntity(mc.player, target);
                mc.player.swingHand(Hand.MAIN_HAND);
            }
        }
    }

    private boolean isValidTarget(Entity entity) {
        if (entity instanceof PlayerEntity) return targetPlayers.get();

        SpawnGroup group = entity.getType().getSpawnGroup();
        if (group == SpawnGroup.MONSTER) return targetMonsters.get();
        if (group == SpawnGroup.CREATURE || group == SpawnGroup.WATER_CREATURE) return targetAnimals.get();

        return false;
    }
}
