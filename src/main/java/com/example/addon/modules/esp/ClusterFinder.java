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
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.WorldChunk;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ClusterFinder extends Module {
    private final SettingGroup sgGeneral = settings.createGroup("General");

    private final Setting<SettingColor> clusterColor = sgGeneral.add(new ColorSetting.Builder()
        .name("esp-color").description("Amethyst cluster box color")
        .defaultValue(new SettingColor(147, 0, 211, 100)).build());

    private final Setting<ShapeMode> clusterShapeMode = sgGeneral.add(new EnumSetting.Builder<ShapeMode>()
        .name("shape-mode").description("Amethyst cluster box render mode")
        .defaultValue(ShapeMode.Both).build());

    private final Setting<Boolean> tracers = sgGeneral.add(new BoolSetting.Builder()
        .name("tracers").description("Draw tracers to amethyst clusters")
        .defaultValue(false).build());

    private final Setting<SettingColor> tracerColor = sgGeneral.add(new ColorSetting.Builder()
        .name("tracer-color").description("Amethyst cluster tracer color")
        .defaultValue(new SettingColor(147, 0, 211, 200))
        .visible(tracers::get).build());

    private final Setting<Boolean> clusterChat = sgGeneral.add(new BoolSetting.Builder()
        .name("chat-feedback").description("Announce amethyst clusters in chat")
        .defaultValue(true).build());

    private final SettingGroup sgFiltering = settings.createGroup("Cluster Types");

    private final Setting<Boolean> includeSmallBuds = sgFiltering.add(new BoolSetting.Builder()
        .name("small-buds").description("Include small amethyst buds").defaultValue(true).build());

    private final Setting<Boolean> includeMediumBuds = sgFiltering.add(new BoolSetting.Builder()
        .name("medium-buds").description("Include medium amethyst buds").defaultValue(true).build());

    private final Setting<Boolean> includeLargeBuds = sgFiltering.add(new BoolSetting.Builder()
        .name("large-buds").description("Include large amethyst buds").defaultValue(true).build());

    private final Setting<Boolean> includeClusters = sgFiltering.add(new BoolSetting.Builder()
        .name("clusters").description("Include amethyst clusters").defaultValue(true).build());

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

    private final Set<BlockPos> clusterPositions = ConcurrentHashMap.newKeySet();
    private ExecutorService threadPool;

    public ClusterFinder() {
        super(AddonTemplate.ESP, "cluster-finder", "ESP for amethyst clusters and buds.");
    }

    @Override
    public void onActivate() {
        if (mc.world == null) return;
        if (useThreading.get()) threadPool = Executors.newFixedThreadPool(threadPoolSize.get());
        clusterPositions.clear();
        for (Chunk chunk : Utils.chunks()) {
            if (chunk instanceof WorldChunk worldChunk) {
                if (useThreading.get()) threadPool.submit(() -> scanChunkForClusters(worldChunk));
                else scanChunkForClusters(worldChunk);
            }
        }
    }

    @Override
    public void onDeactivate() {
        if (threadPool != null && !threadPool.isShutdown()) { threadPool.shutdown(); threadPool = null; }
        clusterPositions.clear();
    }

    @EventHandler
    private void onChunkLoad(ChunkDataEvent event) {
        if (useThreading.get() && threadPool != null && !threadPool.isShutdown())
            threadPool.submit(() -> scanChunkForClusters(event.chunk()));
        else scanChunkForClusters(event.chunk());
    }

    @EventHandler
    private void onBlockUpdate(BlockUpdateEvent event) {
        Runnable task = () -> {
            boolean isCluster = isAmethystCluster(event.newState, event.pos.getY());
            if (isCluster) clusterPositions.add(event.pos);
            else clusterPositions.remove(event.pos);
        };
        if (useThreading.get() && threadPool != null && !threadPool.isShutdown()) threadPool.submit(task);
        else task.run();
    }

    private void scanChunkForClusters(WorldChunk chunk) {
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
                    if (isAmethystCluster(chunk.getBlockState(pos), y)) found.add(pos);
                }
        clusterPositions.removeIf(pos -> new ChunkPos(pos).equals(cpos) && !found.contains(pos));
        int newBlocks = 0;
        for (BlockPos pos : found) if (clusterPositions.add(pos)) newBlocks++;
        if (clusterChat.get() && newBlocks > 0 && useThreading.get() && limitChatSpam.get())
            info("Chunk " + cpos.x + "," + cpos.z + ": " + newBlocks + " new amethyst clusters found");
    }

    private boolean isAmethystCluster(BlockState state, int y) {
        if (y < minY.get() || y > maxY.get()) return false;
        if (includeSmallBuds.get() && state.isOf(Blocks.SMALL_AMETHYST_BUD)) return true;
        if (includeMediumBuds.get() && state.isOf(Blocks.MEDIUM_AMETHYST_BUD)) return true;
        if (includeLargeBuds.get() && state.isOf(Blocks.LARGE_AMETHYST_BUD)) return true;
        if (includeClusters.get() && state.isOf(Blocks.AMETHYST_CLUSTER)) return true;
        return false;
    }

    @EventHandler
    private void onRender(Render3DEvent event) {
        if (mc.player == null) return;
        Color side = new Color(clusterColor.get());
        Color outline = new Color(clusterColor.get());
        for (BlockPos pos : clusterPositions) {
            event.renderer.box(pos, side, outline, clusterShapeMode.get(), 0);
            if (tracers.get()) {
                Vec3d blockCenter = Vec3d.ofCenter(pos);
                Vec3d playerPos = mc.player.getLerpedPos(event.tickDelta);
                Vec3d startPos = new Vec3d(playerPos.x, playerPos.y + mc.player.getEyeHeight(mc.player.getPose()), playerPos.z);
                event.renderer.line(startPos.x, startPos.y, startPos.z, blockCenter.x, blockCenter.y, blockCenter.z, new Color(tracerColor.get()));
            }
        }
    }
}
