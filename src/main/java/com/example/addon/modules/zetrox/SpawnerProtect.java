package com.example.addon.modules.zetrox;

import com.example.addon.AddonTemplate; // WICHTIG: Damit AddonTemplate.ZETROX gefunden wird
import meteordevelopment.meteorclient.events.render.Render2DEvent;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.ChatUtils;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.Blocks;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.math.*;
import net.minecraft.client.gui.screen.ingame.HandledScreen;

import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class SpawnerProtect extends Module {

    // --- HIER IST DER KONSTRUKTOR ---
    public SpawnerProtect() {
        super(AddonTemplate.ZETROX, "spawner-protect", "Breaks spawners, stores in ender chest, then leaves.");
    }

    // ... der restliche Code deines Moduls bleibt exakt so, wie du ihn hattest ...
    // Achte nur darauf, dass die Imports oben vollständig sind.
}
