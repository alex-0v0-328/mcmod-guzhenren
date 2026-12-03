package net.alex.guzhenren.gameplay.flight;

import it.unimi.dsi.fastutil.ints.Int2LongMap;
import it.unimi.dsi.fastutil.ints.Int2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.alex.guzhenren.core.ModEvents;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.gameplay.impact.ImpactCrater;
import net.alex.guzhenren.gameplay.path.strength.AreaDamage;
import net.alex.guzhenren.gameplay.path.strength.CrashBreach;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;

/**
 * 二段飞行[Second-Stage Flight]服务：管理疾跑飞行之上的高速视线巡航、冲撞生物、撞碎脆弱方块与撞毁炸坑。
 * <ul>
 *   <li>{@link #canEnter} 由客户端双击前与服务端 {@link #toggle} 双端校验；{@link #start} 每次都发布
 *       {@link SecondStageStartedEvent} 触发音爆特效。</li>
 *   <li>{@link #tick} 每个服务端 tick 经 {@link #stepThrottle} 推进油门（客户端在本地同步自推油门），{@code !canStay}
 *       时自动退出二段飞行。</li>
 *   <li>激活期间 {@link #travel} 经 {@code PlayerMixin} 接管原版飞行移动，由当前控制移动的一端执行；服务端在移动前、
 *       速度达到音障时先 {@code ram}（目标过 {@code AreaDamage.canHit}）再 {@code shatter}（逐格过
 *       {@code CrashBreach.mayBreak}）。</li>
 *   <li>脆弱与否读 NeoForge 位置版爆炸抗性 {@code IBlockStateExtension#getExplosionResistance}；它要一个非空
 *       {@code Explosion}，故每次判定以飞行者为源、在其位置建一个半径 0、不破块的探针（只供查询，从不引爆）。</li>
 *   <li>移动后若发生非纯脆弱方块碰撞（{@code !isFragileOnly}），由服务端结算撞墙伤害；撞毁时清零油门与速度、在当前端
 *       发布 {@link SecondStageCrashEvent}，服务端再退出二段飞行并调 {@link ImpactCrater#blast} 炸坑。</li>
 *   <li>⚠ 服务端的模拟移动步比客户端早一 tick 接触墙面，因此客户端最后一刻转弯避开时服务端仍可能判定擦墙受伤（与原版鞘
 *       翅一致）。</li>
 *   <li>⚠ 二段速度绝不写入会落盘的 {@code Abilities}，二段标记与油门也不落盘；{@link #SPEED_MULTIPLIER} 必须低于约
 *       {@code 18}，否则进入二段瞬间客户端单步位移超出服务端预期 10 格上限，会被原版「移动过快」检查强制拉回。</li>
 * </ul>
 */

public final class SecondStageService {

    private SecondStageService() {}

    public static final float SPEED_MULTIPLIER = 6.0F;
    private static final float WALL_BIG_SOUND_DAMAGE = 4.0F;
    private static final double CRASH_AHEAD = 0.8D;
    private static final float RAM_VOLUME = 1.0F;
    private static final Map<UUID, Int2LongMap> RAMMED = new HashMap<>();

    public static boolean isActive(@NotNull Player player) { return PlayerData.get(player).isInSecondStage(); }

    public static boolean canEnter(@NotNull Player player) {
        return FlightService.getGrant(player).canFlySecondStage() && player.getAbilities().flying
                && player.isSprinting();
    }

    private static boolean canStay(@NotNull Player player, double throttle) {
        return FlightService.getGrant(player).canFlySecondStage() && player.getAbilities().flying
                && (player.isSprinting() || throttle > 0.0D);
    }

    public static void toggle(@NotNull ServerPlayer player) {
        if (isActive(player)) {
            stop(player);
        } else {
            start(player);
        }
    }

    public static boolean start(@NotNull ServerPlayer player) {
        if (isActive(player) || !canEnter(player)) return false;
        PlayerData data = PlayerData.get(player);
        data.setSecondStage(true);
        data.setSecondStageThrottle(SecondStageCruise.ENTRY_THROTTLE);
        ModEvents.post(new SecondStageStartedEvent(player));
        return true;
    }

    public static void stop(@NotNull ServerPlayer player) {
        PlayerData data = PlayerData.get(player);
        data.setSecondStage(false);
        data.setSecondStageThrottle(0.0D);
        RAMMED.remove(player.getUUID());
    }

    public static void forget(@NotNull Player player) { RAMMED.remove(player.getUUID()); }

    public static void tick(@NotNull ServerPlayer player) {
        if (isActive(player) && !canStay(player, stepThrottle(player))) stop(player);
    }

    public static double stepThrottle(@NotNull Player player) {
        PlayerData data = PlayerData.get(player);
        double throttle = SecondStageCruise.nextThrottle(data.getSecondStageThrottle(), player.isSprinting());
        data.setSecondStageThrottle(throttle);
        return throttle;
    }

    public static boolean travel(@NotNull Player player) {
        if (!player.getAbilities().flying || player.isPassenger() || !player.isControlledByLocalInstance()
                || !isActive(player)) {
            return false;
        }
        Vec3 velocity = SecondStageCruise.nextVelocity(player.getDeltaMovement(), player.getLookAngle(),
                PlayerData.get(player).getSecondStageThrottle(),
                SecondStageCruise.getTopSpeed(player.getAbilities().getFlyingSpeed()));
        if (player instanceof ServerPlayer server) {
            ram(server, velocity);
            shatter(server, velocity);
        }
        if (player.isFallFlying()) player.stopFallFlying();
        player.setDeltaMovement(velocity);
        AABB swept = player.getBoundingBox().expandTowards(velocity);
        player.move(MoverType.SELF, velocity);
        if ((player.horizontalCollision || player.verticalCollision) && !isFragileOnly(player, swept)) {
            hitWall(player, velocity);
        }
        player.resetFallDistance();
        player.calculateEntityAnimation(false);
        return true;
    }

    private static void shatter(ServerPlayer player, Vec3 velocity) {
        if (velocity.length() < SecondStageCruise.BARRIER_SPEED || !ModEvents.canGrief(player.level(), player)) return;
        ServerLevel level = player.serverLevel();
        AABB swept = player.getBoundingBox().expandTowards(velocity.scale(SecondStageCruise.BREAK_LOOKAHEAD_TICKS));
        Explosion probe = createProbe(player);
        for (BlockPos pos : blocksIn(swept)) {
            BlockState state = level.getBlockState(pos);
            if (isFragile(level, pos, state, probe) && CrashBreach.mayBreak(player, level, pos, state)) {
                level.destroyBlock(pos, true, player);
            }
        }
    }

    private static boolean isFragileOnly(Player player, AABB swept) {
        Level level = player.level();
        Explosion probe = createProbe(player);
        boolean found = false;
        for (BlockPos pos : blocksIn(swept)) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.getCollisionShape(level, pos).isEmpty()) continue;
            if (!isFragile(level, pos, state, probe)) return false;
            found = true;
        }
        return found;
    }

    private static Iterable<BlockPos> blocksIn(AABB box) {
        return BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ),
                Mth.ceil(box.maxX) - 1, Mth.ceil(box.maxY) - 1, Mth.ceil(box.maxZ) - 1);
    }

    private static Explosion createProbe(Player player) {
        return new Explosion(player.level(), player, player.getX(), player.getY(), player.getZ(), 0.0F, false,
                Explosion.BlockInteraction.KEEP);
    }

    private static boolean isFragile(Level level, BlockPos pos, BlockState state, Explosion probe) {
        return !state.isAir() && SecondStageCruise.isFragile(state.getExplosionResistance(level, pos, probe))
                && !state.getCollisionShape(level, pos).isEmpty();
    }

    private static void hitWall(Player player, Vec3 velocity) {
        double lost = velocity.length() - player.getDeltaMovement().length();
        if (!player.level().isClientSide()) {
            float damage = SecondStageCruise.getWallDamage(lost);
            if (damage > 0.0F) {
                LivingEntity.Fallsounds sounds = player.getFallSounds();
                player.playSound((int) damage > WALL_BIG_SOUND_DAMAGE ? sounds.big() : sounds.small(), 1.0F, 1.0F);
                player.hurt(player.damageSources().flyIntoWall(), damage);
            }
        }
        if (!SecondStageCruise.isCrash(lost)) return;

        PlayerData.get(player).setSecondStageThrottle(0.0D);
        player.setDeltaMovement(Vec3.ZERO);
        Vec3 heading = velocity.normalize();
        ModEvents.post(new SecondStageCrashEvent(player, heading));
        if (!(player instanceof ServerPlayer server)) return;
        stop(server);
        Vec3 impact = player.position().add(0.0D, player.getBbHeight() / 2.0D, 0.0D).add(heading.scale(CRASH_AHEAD));
        ImpactCrater.blast(server, impact, SecondStageCruise.getCrashPower(lost));
    }

    private static void ram(ServerPlayer player, Vec3 velocity) {
        double speed = velocity.length();
        if (speed < SecondStageCruise.BARRIER_SPEED) return;
        long now = player.level().getGameTime();
        Int2LongMap rammed = RAMMED.computeIfAbsent(player.getUUID(), id -> new Int2LongOpenHashMap());
        for (LongIterator at = rammed.values().iterator(); at.hasNext(); ) {
            if (now - at.nextLong() >= SecondStageCruise.RAM_COOLDOWN_TICKS) at.remove();
        }

        AABB swept = player.getBoundingBox().expandTowards(velocity);
        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class, swept,
                target -> AreaDamage.canHit(player, target))) {
            if (rammed.containsKey(target.getId())) continue;
            rammed.put(target.getId(), now);
            if (!target.hurt(player.damageSources().playerAttack(player), SecondStageCruise.getRamDamage(speed))) {
                rammed.remove(target.getId());
                continue;
            }
            double resistance = Math.clamp(target.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0D, 1.0D);
            target.setDeltaMovement(SecondStageCruise.getRamPush(velocity).scale(1.0D - resistance));
            target.hasImpulse = true;
            target.hurtMarked = true;
            player.level().playSound(null, target.getX(), target.getY(), target.getZ(),
                    SoundEvents.PLAYER_ATTACK_KNOCKBACK, SoundSource.PLAYERS, RAM_VOLUME, 1.0F);
        }
    }
}
