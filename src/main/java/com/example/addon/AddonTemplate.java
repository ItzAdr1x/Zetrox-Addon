package com.example.addon;

import com.example.addon.modules.combat.AimAssist;
import com.example.addon.modules.combat.AutoInvTotem;
import com.example.addon.modules.combat.TotemOverlay;
import com.example.addon.modules.combat.TriggerBot;
import com.example.addon.modules.esp.BedrockHoleEsp;
import com.example.addon.modules.esp.ClusterFinder;
import com.example.addon.modules.esp.PlayerDetector;
import com.example.addon.modules.esp.PlayerESP;
import com.example.addon.modules.esp.KelpESP;
import com.example.addon.modules.esp.RotatedDeepslateESP;
import com.example.addon.modules.esp.SpawnerNotifier;
import com.example.addon.modules.zetrox.FakeName;
import com.example.addon.modules.zetrox.SpawnerProtect;
import com.example.addon.modules.zetrox.Swing;
import meteordevelopment.meteorclient.addons.MeteorAddon;
import meteordevelopment.meteorclient.systems.modules.Category;
import meteordevelopment.meteorclient.systems.modules.Modules;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class AddonTemplate extends MeteorAddon {
    public static final Logger LOG = LoggerFactory.getLogger("Zetrox");

    public static final Category ESP    = new Category("Zetrox ESP");
    public static final Category COMBAT = new Category("Zetrox Combat");
    public static final Category ZETROX = new Category("Zetrox");

    @Override
    public void onInitialize() {
        LOG.info("Zetrox Addon wird geladen...");

        // ESP Module
        Modules.get().add(new PlayerDetector());
        Modules.get().add(new PlayerESP());
        Modules.get().add(new BedrockHoleEsp());
        Modules.get().add(new ClusterFinder());
        Modules.get().add(new RotatedDeepslateESP());
        Modules.get().add(new SpawnerNotifier());
        Modules.get().add(new KelpESP());

        // Combat Module
        Modules.get().add(new TotemOverlay());
        Modules.get().add(new TriggerBot());
        Modules.get().add(new AimAssist());
        Modules.get().add(new AutoInvTotem());

        // Zetrox Module
        Modules.get().add(new SpawnerProtect());
        Modules.get().add(new Swing());
        Modules.get().add(new FakeName());
    }

    @Override
    public void onRegisterCategories() {
        Modules.registerCategory(ESP);
        Modules.registerCategory(COMBAT);
        Modules.registerCategory(ZETROX);
    }

    @Override
    public String getPackage() {
        return "com.example.addon";
    }
}
