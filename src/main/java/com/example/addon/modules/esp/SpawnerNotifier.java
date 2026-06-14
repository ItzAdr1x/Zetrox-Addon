package com.example.addon.modules.esp;

import com.example.addon.AddonTemplate;
import meteordevelopment.meteorclient.events.render.Render3DEvent;
import meteordevelopment.meteorclient.events.world.ChunkDataEvent;
import meteordevelopment.meteorclient.renderer.ShapeMode;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.render.color.Color;
import meteordevelopment.meteorclient.utils.render.color.SettingColor;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.network.packet.s2c.common.DisconnectS2CPacket;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

public class SpawnerNotifier extends Module {

    private final SettingGroup sgGeneral       = settings.getDefaultGroup();
    private final SettingGroup sgNotifications = settings.createGroup("Notifications");
    private final SettingGroup sgWebhook       = settings.createGroup("Webhook");
    private final SettingGroup sgRender        = settings.createGroup("Render");

    // ── General ───────────────────────────────────────────────────────────────

    private final Setting<Boolean> showCoordinates = sgGeneral.add(new BoolSetting.Builder()
        .name("show-coordinates")
        .description("Show spawner coordinates in notifications.")
        .defaultValue(true)
        .build()
    );

    private final Setting<Boolean> showDistance = sgGeneral.add(new BoolSetting.Builder()
        .name("show-distance")
        .description("Show distance to spawner in notifications.")
        .defaultValue(true)
        .build()
    );

    // ── Notifications ─────────────────────────────────────────────────────────

    private final Setting<Mode> notificationMode = sgNotifications.add(new EnumSetting.Builder<Mode>()
        .name("notification-mode")
        .description("Chat = only chat, Toast = only title-screen popup, Both = both.")
        .defaultValue(Mode.Both)
        .build()
    );

    private final Setting<Boolean> disconnectOnFind = sgNotifications.add(new BoolSetting.Builder()
        .name("disconnect-on-find")
        .description("Disconnect when a spawner is found.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Boolean> chatFeedback = sgNotifications.add(new BoolSetting.Builder()
        .name("notifications")
        .description("Show chat feedback.")
        .defaultValue(true)
        .build()
    );

    // ── Webhook ───────────────────────────────────────────────────────────────

    private final Setting<Boolean> webhookEnabled = sgWebhook.add(new BoolSetting.Builder()
        .name("webhook-enabled")
        .description("Enable Discord webhook notifications.")
        .defaultValue(false)
        .build()
    );

    private final Setting<String> webhookUrl = sgWebhook.add(new StringSetting.Builder()
        .name("webhook-url")
        .description("Discord webhook URL.")
        .defaultValue("")
        .visible(() -> webhookEnabled.get())
        .build()
    );

    private final Setting<Boolean> selfPing = sgWebhook.add(new BoolSetting.Builder()
        .name("self-ping")
        .description("Ping yourself in the webhook message.")
        .defaultValue(false)
        .visible(() -> webhookEnabled.get())
        .build()
    );

    private final Setting<String> discordId = sgWebhook.add(new StringSetting.Builder()
        .name("discord-id")
        .description("Your Discord user ID for pinging.")
        .defaultValue("")
        .visible(() -> webhookEnabled.get() && selfPing.get())
        .build()
    );

    // ── Render ────────────────────────────────────────────────────────────────

    private final Setting<Boolean> showEsp = sgRender.add(new BoolSetting.Builder()
        .name("show-esp")
        .description("Highlight spawners with ESP boxes.")
        .defaultValue(true)
        .build()
    );

    private final Setting<SettingColor> espColor = sgRender.add(new ColorSetting.Builder()
        .name("esp-color")
        .description("Color for the ESP boxes.")
        .defaultValue(new SettingColor(255, 0, 0, 100))
        .visible(() -> showEsp.get())
        .build()
    );

    private final Setting<ShapeMode> shapeMode = sgRender.add(new EnumSetting.Builder<ShapeMode>()
        .name("shape-mode")
        .description("Rendering mode for the ESP boxes.")
        .defaultValue(ShapeMode.Both)
        .visible(() -> showEsp.get())
        .build()
    );

    private final Setting<Boolean> showTracers = sgRender.add(new BoolSetting.Builder()
        .name("show-tracers")
        .description("Draw tracer lines to spawners.")
        .defaultValue(true)
        .build()
    );

    private final Setting<SettingColor> tracerColor = sgRender.add(new ColorSetting.Builder()
        .name("tracer-color")
        .description("Color for the tracer lines.")
        .defaultValue(new SettingColor(255, 0, 0, 200))
        .visible(() -> showTracers.get())
        .build()
    );

    private final Setting<Boolean> onlyRenderNew = sgRender.add(new BoolSetting.Builder()
        .name("only-render-new")
        .description("Only render ESP/tracers for newly discovered spawners.")
        .defaultValue(false)
        .build()
    );

    private final Setting<Double> renderDistance = sgRender.add(new DoubleSetting.Builder()
        .name("render-distance")
        .description("Maximum distance to render ESP/tracers (0 = unlimited).")
        .defaultValue(0.0)
        .min(0.0)
        .max(500.0)
        .sliderMax(200.0)
        .build()
    );

    // ── State ─────────────────────────────────────────────────────────────────

    private final Set<ChunkPos> processedChunks = new HashSet<>();
    private final Set<BlockPos> foundSpawners   = new HashSet<>();
    private final Set<BlockPos> newSpawners     = new HashSet<>();
    private final HttpClient httpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(10))
        .build();

    private int totalFound = 0;

    // ── Constructor ───────────────────────────────────────────────────────────

    public SpawnerNotifier() {
        super(AddonTemplate.ESP, "spawner-notifier",
            "Notifies when spawners are detected with multiple notification options and visual ESP.");
    }

    public boolean sendToggleMsg() { return false; }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    public void onActivate() {
        processedChunks.clear();
        foundSpawners.clear();
        newSpawners.clear();
        totalFound = 0;
        if (chatFeedback.get()) info("SpawnerNotifier activated!");
    }

    @Override
    public void onDeactivate() {
        if (chatFeedback.get())
            info("SpawnerNotifier deactivated. Found %d spawner(s) this session.", totalFound);
        processedChunks.clear();
        foundSpawners.clear();
        newSpawners.clear();
    }

    // ── Events ────────────────────────────────────────────────────────────────

    @EventHandler
    private void onChunkData(ChunkDataEvent event) {
        if (mc.player == null || mc.world == null) return;

        ChunkPos chunkPos = event.chunk().getPos();
        if (processedChunks.contains(chunkPos)) return;

        List<BlockPos> chunkSpawners = new ArrayList<>();

        for (BlockEntity be : event.chunk().getBlockEntities().values()) {
            if (!(be instanceof MobSpawnerBlockEntity)) continue;

            BlockPos pos = be.getPos();
            chunkSpawners.add(pos);

            if (foundSpawners.add(pos)) {
                newSpawners.add(pos);
            }

            totalFound++;
        }

        if (!chunkSpawners.isEmpty()) {
            processedChunks.add(chunkPos);
            handleSpawnersFound(chunkPos, chunkSpawners);
        }
    }

    @EventHandler
    private void onRender3D(Render3DEvent event) {
        if (mc.player == null) return;
        if (!showEsp.get() && !showTracers.get()) return;

        Vec3d playerPos = mc.player.getLerpedPos(event.tickDelta);
        Color side      = new Color(espColor.get());
        Color line      = new Color(espColor.get());
        Color tracerCol = new Color(tracerColor.get());
        double maxDist  = renderDistance.get();

        for (BlockPos pos : foundSpawners) {
            if (onlyRenderNew.get() && !newSpawners.contains(pos)) continue;
            if (maxDist > 0 && playerPos.distanceTo(Vec3d.ofCenter(pos)) > maxDist) continue;

            if (showEsp.get()) {
                event.renderer.box(pos, side, line, shapeMode.get(), 0);
            }

            if (showTracers.get()) {
                Vec3d center = Vec3d.ofCenter(pos);
                Vec3d start;

                if (mc.options.getPerspective().isFirstPerson()) {
                    Vec3d look = mc.player.getRotationVector();
                    start = new Vec3d(
                        playerPos.x + look.x * 0.5,
                        playerPos.y + mc.player.getEyeHeight(mc.player.getPose()) + look.y * 0.5,
                        playerPos.z + look.z * 0.5
                    );
                } else {
                    start = new Vec3d(
                        playerPos.x,
                        playerPos.y + mc.player.getEyeHeight(mc.player.getPose()),
                        playerPos.z
                    );
                }

                event.renderer.line(start.x, start.y, start.z,
                    center.x, center.y, center.z, tracerCol);
            }
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private void handleSpawnersFound(ChunkPos chunkPos, List<BlockPos> positions) {
        String msg = buildMessage(chunkPos, positions.size());

        switch (notificationMode.get()) {
            case Chat  -> { if (chatFeedback.get()) info(msg); }
            case Toast -> showOverlayMessage(msg);
            case Both  -> {
                if (chatFeedback.get()) info(msg);
                showOverlayMessage(msg);
            }
        }

        if (webhookEnabled.get() && !webhookUrl.get().trim().isEmpty())
            sendWebhook(chunkPos, positions);

        if (disconnectOnFind.get())
            doDisconnect(chunkPos, positions);
    }

    private String buildMessage(ChunkPos chunkPos, int count) {
        StringBuilder sb = new StringBuilder();
        sb.append(count == 1 ? "Spawner found" : "Spawners found: x" + count);

        if (showCoordinates.get()) {
            int cx = chunkPos.x * 16 + 8;
            int cz = chunkPos.z * 16 + 8;
            sb.append(" at chunk ").append(cx).append(", ").append(cz);
        }

        if (showDistance.get() && mc.player != null) {
            int cx = chunkPos.x * 16 + 8;
            int cz = chunkPos.z * 16 + 8;
            double dist = Math.sqrt(mc.player.squaredDistanceTo(cx, mc.player.getY(), cz));
            sb.append(String.format(" (%.1fm away)", dist));
        }

        return sb.toString();
    }

    // Zeigt eine Title-Screen Nachricht statt MeteorToast (kein privater Konstruktor)
    private void showOverlayMessage(String message) {
        if (mc.inGameHud != null) {
            mc.inGameHud.setOverlayMessage(Text.literal("\u00a7c\u26a0 " + message), false);
        }
    }

    private void sendWebhook(ChunkPos chunkPos, List<BlockPos> positions) {
        String url = webhookUrl.get().trim();
        if (url.isEmpty()) {
            if (chatFeedback.get()) warning("Webhook URL not set!");
            return;
        }

        CompletableFuture.runAsync(() -> {
            try {
                String server = mc.getCurrentServerEntry() != null
                    ? mc.getCurrentServerEntry().address : "Unknown";
                String ping = (selfPing.get() && !discordId.get().trim().isEmpty())
                    ? "<@" + discordId.get().trim() + ">" : "";
                int cx = chunkPos.x * 16 + 8;
                int cz = chunkPos.z * 16 + 8;

                StringBuilder breakdown = new StringBuilder();
                for (int i = 0; i < positions.size(); i++) {
                    BlockPos p = positions.get(i);
                    breakdown.append(String.format("Spawner %d: %d, %d, %d\\n",
                        i + 1, p.getX(), p.getY(), p.getZ()));
                }

                String desc   = String.format("Spawner%s detected in chunk at %d, %d!",
                    positions.size() > 1 ? "s" : "", cx, cz);
                String reason = positions.size() == 1
                    ? "Single spawner detected"
                    : positions.size() + " spawners found in same chunk";

                String json = String.format(
                    "{\"content\":\"%s\",\"username\":\"Zetrox\"," +
                        "\"avatar_url\":\"https://i.imgur.com/OL2y1cr.png\"," +
                        "\"embeds\":[{\"title\":\"Spawner Alert\"," +
                        "\"description\":\"%s\",\"color\":15158332," +
                        "\"fields\":[" +
                        "{\"name\":\"Reason\",\"value\":\"%s\",\"inline\":false}," +
                        "{\"name\":\"Total Found\",\"value\":\"%d\",\"inline\":false}," +
                        "{\"name\":\"Positions\",\"value\":\"%s\",\"inline\":false}," +
                        "{\"name\":\"Chunk\",\"value\":\"%d, %d\",\"inline\":true}," +
                        "{\"name\":\"Server\",\"value\":\"%s\",\"inline\":true}," +
                        "{\"name\":\"Time\",\"value\":\"<t:%d:R>\",\"inline\":true}" +
                        "],\"footer\":{\"text\":\"Zetrox - Spawner Notifier\"}}]}",
                    ping.replace("\"", "\\\""),
                    desc.replace("\"", "\\\""),
                    reason.replace("\"", "\\\""),
                    positions.size(),
                    breakdown.toString().replace("\"", "\\\""),
                    cx, cz,
                    server.replace("\"", "\\\""),
                    System.currentTimeMillis() / 1000
                );

                HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .timeout(Duration.ofSeconds(30))
                    .build();

                HttpResponse<String> res = httpClient.send(req, HttpResponse.BodyHandlers.ofString());

                if (chatFeedback.get()) {
                    if (res.statusCode() == 204) info("Webhook sent.");
                    else error("Webhook failed: " + res.statusCode());
                }

            } catch (IOException | InterruptedException e) {
                if (chatFeedback.get()) error("Webhook error: " + e.getMessage());
            }
        });
    }

    private void doDisconnect(ChunkPos chunkPos, List<BlockPos> positions) {
        int cx = chunkPos.x * 16 + 8;
        int cz = chunkPos.z * 16 + 8;

        if (chatFeedback.get())
            info("SPAWNER%s FOUND! Disconnecting...", positions.size() > 1 ? "S" : "");
        toggle();
        if (mc.player == null) return;

        String msg = positions.size() == 1
            ? String.format("SPAWNER FOUND AT %d, %d, %d!",
            positions.get(0).getX(), positions.get(0).getY(), positions.get(0).getZ())
            : String.format("SPAWNERS FOUND IN CHUNK %d, %d!", cx, cz);

        mc.player.networkHandler.onDisconnect(new DisconnectS2CPacket(Text.literal(msg)));
    }

    // ── Info string ───────────────────────────────────────────────────────────

    @Override
    public String getInfoString() { return String.valueOf(totalFound); }

    // ── Enum ──────────────────────────────────────────────────────────────────

    public enum Mode { Chat, Toast, Both }
}
