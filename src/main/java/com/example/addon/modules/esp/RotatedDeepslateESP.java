package com.example.addon.modules.esp;

import com.example.addon.AddonTemplate;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.BlockUpdateEvent;
import meteordevelopment.meteorclient.events.world.ChunkDataEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.Utils;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.WorldChunk;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class RotatedDeepslateESP extends Module {
    private final SettingGroup sgGeneral = settings.createGroup("General");

    private final Setting<SettingColor> deepslateColor = sgGeneral.add(new ColorSetting.Builder()
        .name("esp-color").description("Rotated deepslate box color")
        .defaultValue(new SettingColor(255, 0, 255, 100)).build());

    private final Setting<ShapeMode> deepslateShapeMode = sgGeneral.add(new EnumSetting.Builder<ShapeMode>()
        .name("shape-mode").description("Rotated deepslate box render mode")
        .defaultValue(ShapeMode.Both).build());

    private final Setting<Boolean> tracers = sgGeneral.add(new BoolSetting.Builder()
        .name("tracers").description("Draw tracers to rotated deepslate blocks")
        .defaultValue(false).build());

    private final Setting<SettingColor> tracerColor = sgGeneral.add(new ColorSetting.Builder()
        .name("tracer-color").description("Rotated deepslate tracer color")
        .defaultValue(new SettingColor(255, 0, 255, 200))
        .visible(tracers::get).build());

    private final Setting<Boolean> deepslateChat = sgGeneral.add(new BoolSetting.Builder()
        .name("chat-feedback").description("Announce rotated deepslate in chat")
        .defaultValue(true).build());

    private final SettingGroup sgFiltering = settings.createGroup("Block Types");

    private final Setting<Boolean> includeRegularDeepslate = sgFiltering.add(new BoolSetting.Builder()
        .name("regular-deepslate").description("Include rotated regular deepslate blocks").defaultValue(true).build());

    private final Setting<Boolean> includePolishedDeepslate = sgFiltering.add(new BoolSetting.Builder()
        .name("polished-deepslate").description("Include rotated polished deepslate blocks").defaultValue(true).build());

    private final Setting<Boolean> includeDeepslateBricks = sgFiltering.add(new BoolSetting.Builder()
        .name("deepslate-bricks").description("Include rotated deepslate bricks").defaultValue(true).build());

    private final Setting<Boolean> includeDeepslateTiles = sgFiltering.add(new BoolSetting.Builder()
        .name("deepslate-tiles").description("Include rotated deepslate tiles").defaultValue(true).build());

    private final Setting<Boolean> includeChiseledDeepslate = sgFiltering.add(new BoolSetting.Builder()
        .name("chiseled-deepslate").description("Include rotated chiseled deepslate").defaultValue(true).build());

    private final SettingGroup sgRange = settings.createGroup("Range");

    private final Setting<Integer> minY = sgRange.add(new IntSetting.Builder()
        .name("min-y").description("Minimum Y level").defaultValue(-64).min(-64).max(128).sliderRange(-64, 128).build());

    private final Setting<Integer> maxY = sgRange.add(new IntSetting.Builder()
        .name("max-y").description("Maximum Y level").defaultValue(128).min(-64).max(320).sliderRange(-64, 320).build());

    private final SettingGroup sgThreading = settings.createGroup("Threading");

    private final Setting<Boolean> useThreading = sgThreading.add(new BoolSetting.Builder()
        .name("enable-threading").description("Use multi-threading for chunk scanning")
        .defaultValue(true).build());

    private final Setting<Integer> threadPoolSize = sgThreading.add(new IntSetting.Builder()
        .name("thread-pool-size").description("Number of threads").defaultValue(2).min(1).max(8).sliderRange(1, 8)
        .visible(useThreading::get).build());

    private final Setting<Boolean> limitChatSpam = sgThreading.add(new BoolSetting.Builder()
        .name("limit-chat-spam").description("Reduce chat spam").defaultValue(true)
        .visible(useThreading::get).build());

    private final Set<BlockPos> rotatedDeepslatePositions = ConcurrentHashMap.newKeySet();
    private ExecutorService threadPool;

    public RotatedDeepslateESP() {
        super(AddonTemplate.ESP, "rotated-deepslate-esp", "ESP for rotated deepslate blocks.");
    }

    @Override
    public void onActivate() {
        if (mc.world == null) return;
        if (useThreading.get()) threadPool = Executors.newFixedThreadPool(threadPoolSize.get());
        rotatedDeepslatePositions.clear();
        for (Chunk chunk : Utils.chunks()) {
            if (chunk instanceof WorldChunk worldChunk) {
                if (useThreading.get()) threadPool.submit(() -> scanChunkForRotatedDeepslate(worldChunk));
                else scanChunkForRotatedDeepslate(worldChunk);
            }
        }
    }

    @Override
    public void onDeactivate() {
        if (threadPool != null && !threadPool.isShutdown()) { threadPool.shutdown(); threadPool = null; }
        rotatedDeepslatePositions.clear();
    }

    @EventHandler
    private void onChunkLoad(ChunkDataEvent event) {
        if (useThreading.get() && threadPool != null && !threadPool.isShutdown())
            threadPool.submit(() -> scanChunkForRotatedDeepslate(event.chunk()));
        else scanChunkForRotatedDeepslate(event.chunk());
    }

    @EventHandler
    private void onBlockUpdate(BlockUpdateEvent event) {
        Runnable task = () -> {
            boolean isRotated = isRotatedDeepslate(event.newState, event.pos.getY());
            if (isRotated) rotatedDeepslatePositions.add(event.pos);
            else rotatedDeepslatePositions.remove(event.pos);
        };
        if (useThreading.get() && threadPool != null && !threadPool.isShutdown()) threadPool.submit(task);
        else task.run();
    }

    private void scanChunkForRotatedDeepslate(WorldChunk chunk) {
        ChunkPos cpos = chunk.getPos();
        int xStart = cpos.getStartX();
        int zStart = cpos.getStartZ();
        int yMin = Math.max(chunk.getBottomY(), minY.get());
        int yMax = Math.min(chunk.getBottomY() + chunk.getHeight(), maxY.get());
        Set<BlockPos> found = new HashSet<>();
        for (int x = xStart; x < xStart + 16; x++)
            for (int z = zStart; z < zStart + 16; z++)
                for (int y = yMin; y < yMax; y++) {
                    BlockPos pos = new BlockPos(x, y, z);
                    if (isRotatedDeepslate(chunk.getBlockState(pos), y)) found.add(pos);
                }
        rotatedDeepslatePositions.removeIf(pos -> new ChunkPos(pos).equals(cpos) && !found.contains(pos));
        int newBlocks = 0;
        for (BlockPos pos : found) if (rotatedDeepslatePositions.add(pos)) newBlocks++;
        if (deepslateChat.get() && newBlocks > 0 && useThreading.get() && limitChatSpam.get())
            info("Chunk " + cpos.x + "," + cpos.z + ": " + newBlocks + " new rotated deepslate blocks found");
    }

    private boolean isRotatedDeepslate(BlockState state, int y) {
        if (y < minY.get() || y > maxY.get()) return false;
        if (!state.contains(Properties.AXIS)) return false;
        Direction.Axis axis = state.get(Properties.AXIS);
        if (axis == Direction.Axis.Y) return false;
        if (includeRegularDeepslate.get() && state.isOf(Blocks.DEEPSLATE)) return true;
        if (includePolishedDeepslate.get() && state.isOf(Blocks.POLISHED_DEEPSLATE)) return true;
        if (includeDeepslateBricks.get() && state.isOf(Blocks.DEEPSLATE_BRICKS)) return true;
        if (includeDeepslateTiles.get() && state.isOf(Blocks.DEEPSLATE_TILES)) return true;
        if (includeChiseledDeepslate.get() && state.isOf(Blocks.CHISELED_DEEPSLATE)) return true;
        return false;
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (mc.player == null) return;
        Color side = new Color(deepslateColor.get());
        Color outline = new Color(deepslateColor.get());
        for (BlockPos pos : rotatedDeepslatePositions) {
            event.renderer.box(pos, side, outline, deepslateShapeMode.get(), 0);
            if (tracers.get()) {
                Vec3d blockCenter = Vec3d.ofCenter(pos);
                Vec3d playerPos = mc.player.getLerpedPos(event.tickDelta);
                Vec3d startPos = new Vec3d(playerPos.x, playerPos.y + mc.player.getEyeHeight(mc.player.getPose()), playerPos.z);
                event.renderer.line(startPos.x, startPos.y, startPos.z, blockCenter.x, blockCenter.y, blockCenter.z, new Color(tracerColor.get()));
            }
        }
    }
}
