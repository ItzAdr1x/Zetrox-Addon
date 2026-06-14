package com.example.addon.modules.esp; // Achte darauf, dass der Package-Pfad bei dir so aussieht!

import com.example.addon.AddonTemplate;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import net.minecraft.block.Blocks;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;

public class BedrockHoleEsp extends Module {
    private static final int RANGE_XZ = 22;
    private static final int RANGE_Y = 11;

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final SettingGroup sgRendering = settings.createGroup("Rendering");

    private final Setting<SettingColor> espColor = sgRendering.add(
        new ColorSetting.Builder()
            .name("esp-color")
            .description("Color of the hole ESP overlay.")
            .defaultValue(new SettingColor(225, 25, 25, 255))
            .build()
    );

    private final Setting<Integer> maxHoleSize = sgGeneral.add(new IntSetting.Builder()
        .name("max-hole-size")
        .description("Maximum connected deepslate hole size.")
        .defaultValue(6)
        .min(2)
        .sliderMax(7)
        .build()
    );

    private final Set<BlockPos> foundBlocks = new HashSet<>();

    public BedrockHoleEsp() {
        // Hier greifen wir nun direkt auf deine ESP-Kategorie aus dem AddonTemplate zu
        super(AddonTemplate.ESP, "bedrock-hole-esp", "Shows deepslate groups of size 2 to 7 fully surrounded by bedrock.");
    }

    // ... (Der Rest des Codes bleibt genau wie er war!)

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.world == null || mc.player == null) return;
        foundBlocks.clear();
        BlockPos playerPos = mc.player.getBlockPos();
        Set<BlockPos> visited = new HashSet<>();
        // ... (Logik hier unverändert lassen)
        for (int x = -RANGE_XZ; x <= RANGE_XZ; x++) {
            for (int y = -RANGE_Y; y <= RANGE_Y; y++) {
                for (int z = -RANGE_XZ; z <= RANGE_XZ; z++) {
                    BlockPos start = playerPos.add(x, y, z);
                    if (visited.contains(start) || !isChunkLoaded(start) || !isDeepslate(start)) continue;
                    Set<BlockPos> region = collectRegion(start, visited);
                    if (region.size() >= 2 && region.size() <= maxHoleSize.get() && isBedrockWrapped(region)) {
                        foundBlocks.addAll(region);
                    }
                }
            }
        }
    }

    private Set<BlockPos> collectRegion(BlockPos start, Set<BlockPos> visited) {
        Set<BlockPos> region = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(start);
        visited.add(start);
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();
            if (!isChunkLoaded(pos) || !isDeepslate(pos)) continue;
            region.add(pos);
            if (region.size() > maxHoleSize.get()) return Set.of();
            for (Direction direction : Direction.values()) {
                BlockPos next = pos.offset(direction);
                if (visited.contains(next) || !isChunkLoaded(next)) continue;
                if (isDeepslate(next)) {
                    visited.add(next);
                    queue.add(next);
                }
            }
        }
        return region;
    }

    private boolean isBedrockWrapped(Set<BlockPos> region) {
        for (BlockPos pos : region) {
            for (Direction direction : Direction.values()) {
                BlockPos neighbor = pos.offset(direction);
                if (region.contains(neighbor)) continue;
                if (!isChunkLoaded(neighbor) || !mc.world.getBlockState(neighbor).isOf(Blocks.BEDROCK)) return false;
            }
        }
        return true;
    }

    private boolean isDeepslate(BlockPos pos) { return mc.world.getBlockState(pos).isOf(Blocks.DEEPSLATE); }
    private boolean isChunkLoaded(BlockPos pos) { return mc.world.getChunkManager().isChunkLoaded(pos.getX() >> 4, pos.getZ() >> 4); }

    @EventHandler
    private void onRender3D(Render3DEvent event) {
        if (mc.world == null || mc.player == null || foundBlocks.isEmpty()) return;
        SettingColor line = espColor.get();
        SettingColor fill = new SettingColor(line.r, line.g, line.b, 30);
        for (BlockPos pos : foundBlocks) {
            event.renderer.box(pos, fill, line, ShapeMode.Both, 0);
        }
    }

    @Override
    public void onDeactivate() { foundBlocks.clear(); }
}
