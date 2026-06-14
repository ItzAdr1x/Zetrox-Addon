package com.example.addon.modules.combat;

import com.example.addon.AddonTemplate;
import meteordevelopment.meteorclient.events.entity.player.AttackEntityEvent;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.*;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.boss.WitherEntity;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.entity.mob.*;
import net.minecraft.entity.passive.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.Random;

public class AimAssist extends Module {

    private final SettingGroup sgGeneral = settings.getDefaultGroup();

    public boolean sendToggleMsg() { return false; }

    // ── Settings ──────────────────────────────────────────────────────────────

    private final Setting<Integer> speed = sgGeneral.add(new IntSetting.Builder()
        .name("speed")
        .description("How fast to aim at target.")
        .defaultValue(50).min(1).max(100).sliderMax(100).build()
    );

    private final Setting<Integer> smoothing = sgGeneral.add(new IntSetting.Builder()
        .name("smoothing")
        .description("How smooth the aim movement is (higher = smoother).")
        .defaultValue(100).min(1).max(100).sliderMax(100).build()
    );

    private final Setting<Boolean> players = sgGeneral.add(new BoolSetting.Builder()
        .name("players").description("Target players.").defaultValue(true).build()
    );

    private final Setting<Boolean> hostileMobs = sgGeneral.add(new BoolSetting.Builder()
        .name("hostile-mobs").description("Target hostile mobs.").defaultValue(true).build()
    );

    private final Setting<Boolean> passiveMobs = sgGeneral.add(new BoolSetting.Builder()
        .name("passive-mobs").description("Target passive mobs.").defaultValue(false).build()
    );

    private final Setting<Boolean> villagers = sgGeneral.add(new BoolSetting.Builder()
        .name("villagers").description("Target villagers.").defaultValue(false).build()
    );

    private final Setting<Boolean> neutralMobs = sgGeneral.add(new BoolSetting.Builder()
        .name("neutral-mobs").description("Target neutral mobs.").defaultValue(true).build()
    );

    private final Setting<Integer> distance = sgGeneral.add(new IntSetting.Builder()
        .name("distance").description("Maximum distance to target entities.")
        .defaultValue(4).min(1).max(6).sliderMax(6).build()
    );

    private final Setting<Boolean> onlyOnAttack = sgGeneral.add(new BoolSetting.Builder()
        .name("only-on-attack").description("Only aim when attacking.").defaultValue(false).build()
    );

    private final Setting<Boolean> throughWalls = sgGeneral.add(new BoolSetting.Builder()
        .name("through-walls").description("Aim at entities through walls.").defaultValue(false).build()
    );

    private final Setting<TargetPart> targetPart = sgGeneral.add(new EnumSetting.Builder<TargetPart>()
        .name("target-part").description("Which part of the entity to aim at.")
        .defaultValue(TargetPart.Body).build()
    );

    // ── State ─────────────────────────────────────────────────────────────────

    private LivingEntity target       = null;
    private long lastAttackTime       = 0;
    private long lastTargetCheck      = 0;
    private float smoothTargetYaw     = Float.NaN;
    private float smoothTargetPitch   = Float.NaN;
    private final Random random       = new Random();

    // ── Constructor ───────────────────────────────────────────────────────────

    public AimAssist() {
        super(AddonTemplate.COMBAT, "aim-assist", "Smooth AimAssist that aims on Player.");
    }

    // ── Lifecycle ─────────────────────────────────────────────────────────────

    @Override
    public void onDeactivate() {
        target           = null;
        lastAttackTime   = 0;
        lastTargetCheck  = 0;
        smoothTargetYaw  = Float.NaN;
        smoothTargetPitch = Float.NaN;
    }

    // ── Events ────────────────────────────────────────────────────────────────

    @EventHandler
    private void onTick(TickEvent.Pre event) {
        if (mc.player == null || mc.world == null) return;

        if (onlyOnAttack.get() && lastAttackTime == 0) { target = null; return; }

        if (lastAttackTime > 0 && System.currentTimeMillis() - lastAttackTime > 1700) {
            target = null; lastAttackTime = 0; return;
        }

        long now = System.currentTimeMillis();
        if (now - lastTargetCheck > 200) {
            lastTargetCheck = now;
            LivingEntity newTarget = findTarget();
            if (newTarget != null) {
                if (target == null || !target.isAlive()
                    || mc.player.squaredDistanceTo(newTarget) < mc.player.squaredDistanceTo(target) * 0.8) {
                    target = newTarget;
                }
            }
        }

        if (target != null && target.isAlive()) { aimAtTarget(); return; }

        if (!onlyOnAttack.get()) {
            target = findTarget();
            if (target != null && target.isAlive()) aimAtTarget();
        }
    }

    @EventHandler
    private void onAttack(AttackEntityEvent event) {
        if (mc.player == null || mc.world == null) return;
        lastAttackTime = System.currentTimeMillis();
        target = findTarget();
        if (target != null && target.isAlive()) aimAtTarget();
    }

    // ── Target finding ────────────────────────────────────────────────────────

    private LivingEntity findTarget() {
        LivingEntity closest = null;
        double closestDist   = Double.MAX_VALUE;
        Vec3d playerPos      = mc.player.getEyePos();
        double maxDistSq     = (double) distance.get() * distance.get();

        for (Entity entity : mc.world.getEntities()) {
            if (!(entity instanceof LivingEntity living)) continue;
            if (entity == mc.player) continue;
            if (!entity.isAlive()) continue;

            double distSq = playerPos.squaredDistanceTo(entity.getEyePos());
            if (distSq > maxDistSq) continue;
            if (!shouldTarget(living)) continue;
            if (!throughWalls.get() && !mc.player.canSee(living)) continue;

            if (distSq < closestDist) { closestDist = distSq; closest = living; }
        }
        return closest;
    }

    private boolean shouldTarget(LivingEntity entity) {
        if (entity instanceof PlayerEntity)      return players.get();
        if (isHostileMob(entity))                return hostileMobs.get();
        if (isPassiveMob(entity))                return passiveMobs.get();
        if (entity instanceof VillagerEntity
            || entity instanceof WanderingTraderEntity) return villagers.get();
        if (isNeutralMob(entity))                return neutralMobs.get();
        return false;
    }

    private boolean isHostileMob(LivingEntity e) {
        return e instanceof ZombieEntity || e instanceof SkeletonEntity
            || e instanceof SpiderEntity || e instanceof CreeperEntity
            || e instanceof EndermanEntity || e instanceof WitchEntity
            || e instanceof BlazeEntity || e instanceof GhastEntity
            || e instanceof SlimeEntity || e instanceof MagmaCubeEntity
            || e instanceof PiglinEntity || e instanceof HoglinEntity
            || e instanceof ZoglinEntity || e instanceof PhantomEntity
            || e instanceof GuardianEntity || e instanceof ElderGuardianEntity
            || e instanceof ShulkerEntity || e instanceof VexEntity
            || e instanceof EvokerEntity || e instanceof VindicatorEntity
            || e instanceof PillagerEntity || e instanceof RavagerEntity
            || e instanceof WitherEntity || e instanceof EnderDragonEntity;
    }

    private boolean isPassiveMob(LivingEntity e) {
        return e instanceof CowEntity || e instanceof PigEntity
            || e instanceof SheepEntity || e instanceof ChickenEntity
            || e instanceof RabbitEntity || e instanceof HorseEntity
            || e instanceof DonkeyEntity || e instanceof MuleEntity
            || e instanceof LlamaEntity || e instanceof CatEntity
            || e instanceof WolfEntity || e instanceof ParrotEntity
            || e instanceof BatEntity || e instanceof SquidEntity
            || e instanceof FishEntity || e instanceof FrogEntity
            || e instanceof TurtleEntity || e instanceof AxolotlEntity
            || e instanceof GlowSquidEntity || e instanceof GoatEntity
            || e instanceof OcelotEntity || e instanceof FoxEntity
            || e instanceof PandaEntity || e instanceof PolarBearEntity
            || e instanceof BeeEntity;
    }

    private boolean isNeutralMob(LivingEntity e) {
        return e instanceof IronGolemEntity || e instanceof SnowGolemEntity
            || e instanceof EndermiteEntity || e instanceof ZombifiedPiglinEntity
            || e instanceof TraderLlamaEntity || e instanceof DolphinEntity
            || e instanceof PufferfishEntity || e instanceof TropicalFishEntity;
    }

    // ── Aiming ────────────────────────────────────────────────────────────────

    private void aimAtTarget() {
        if (target == null || !target.isAlive()) return;

        double entityHeight = target.getHeight();
        Vec3d targetPos;

        switch (targetPart.get()) {
            case Head -> targetPos = target.getEyePos();
            case Legs -> targetPos = new Vec3d(target.getX(), target.getY() + entityHeight * 0.25, target.getZ());
            default   -> targetPos = new Vec3d(target.getX(), target.getY() + entityHeight * 0.6,  target.getZ());
        }

        Vec3d playerPos = mc.player.getEyePos();
        double dx = targetPos.x - playerPos.x;
        double dy = targetPos.y - playerPos.y;
        double dz = targetPos.z - playerPos.z;
        double horizontal = Math.sqrt(dx * dx + dz * dz);

        if (horizontal > distance.get()) return;

        // Velocity prediction
        Vec3d tv = target.getVelocity();
        Vec3d pv = mc.player.getVelocity();
        double pt = 0.5;
        dx += (tv.x - pv.x) * pt;
        dy += (tv.y - pv.y) * pt;
        dz += (tv.z - pv.z) * pt;
        double predH = Math.sqrt(dx * dx + dz * dz);

        float targetYaw   = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0f;
        float targetPitch = (float) -Math.toDegrees(Math.atan2(dy, predH));

        if (Float.isNaN(smoothTargetYaw)) {
            smoothTargetYaw   = targetYaw;
            smoothTargetPitch = targetPitch;
        } else {
            float lerp = 0.6f;
            smoothTargetYaw   += MathHelper.wrapDegrees(targetYaw   - smoothTargetYaw)   * lerp;
            smoothTargetPitch += MathHelper.wrapDegrees(targetPitch - smoothTargetPitch) * lerp;
        }

        float currentYaw   = mc.player.getYaw();
        float currentPitch = mc.player.getPitch();

        float yawDiff   = MathHelper.wrapDegrees(smoothTargetYaw   - currentYaw);
        float pitchDiff = MathHelper.wrapDegrees(smoothTargetPitch - currentPitch);

        float smoothFactor = smoothing.get() / 100.0f;
        float baseLerp     = 0.15f + smoothFactor * 0.40f;

        float yawStep   = yawDiff   * baseLerp;
        float pitchStep = pitchDiff * baseLerp;

        float minStep = 0.3f;
        if (Math.abs(yawDiff)   > 0.5f && Math.abs(yawStep)   < minStep) yawStep   = Math.signum(yawDiff)   * minStep;
        if (Math.abs(pitchDiff) > 0.5f && Math.abs(pitchStep) < minStep) pitchStep = Math.signum(pitchDiff) * minStep;

        yawStep   += (random.nextFloat() - 0.5f) * 0.15f;
        pitchStep += (random.nextFloat() - 0.5f) * 0.10f;

        float maxStep = 15.0f;
        yawStep   = MathHelper.clamp(yawStep,   -maxStep, maxStep);
        pitchStep = MathHelper.clamp(pitchStep, -maxStep, maxStep);

        mc.player.setYaw(currentYaw   + yawStep);
        mc.player.setPitch(MathHelper.clamp(currentPitch + pitchStep, -90f, 90f));
    }

    @Override
    public String getInfoString() {
        return target != null && target.isAlive() ? target.getName().getString() : null;
    }

    // ── Enum ──────────────────────────────────────────────────────────────────

    public enum TargetPart { Head, Body, Legs }
}
