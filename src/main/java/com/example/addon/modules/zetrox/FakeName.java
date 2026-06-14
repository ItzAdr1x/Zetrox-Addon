package com.example.addon.modules.zetrox;

import com.example.addon.AddonTemplate;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.settings.StringSetting;
import meteordevelopment.meteorclient.systems.modules.Module;

public class FakeName extends Module {
    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    // Das Textfeld für deinen Fake-Namen im Menü
    private final Setting<String> fakeName = sgGeneral.add(new StringSetting.Builder()
        .name("fake-name")
        .description("The custom name shown instead of your real name.")
        .defaultValue("ZetroxPlayer")
        .build()
    );

    public FakeName() {
        // Es soll in die normale "Zetrox" Hauptkategorie
        super(AddonTemplate.ZETROX, "fake-name", "Hides your real name and replaces it client-side.");
    }

    public String getFakeName() {
        return fakeName.get();
    }
}
