package net.alex.guzhenren.gametest;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.strength.ComboRound;
import net.alex.guzhenren.gameplay.path.strength.StrengthService;
import net.alex.guzhenren.gameplay.path.strength.StrengthSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.phys.Vec3;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 力道 GameTest 的共用出拳与身体：站地、过出生无敌的出拳者，空手打一只猪开新一招，读当前过载点数。
 * <ul>
 *   <li>{@link #strike} 每次开新一招，所以每次都结算一次过载反噬；同一招多次命中用 {@link #punch}。</li>
 * </ul>
 */

final class GameTestStrength {

    private GameTestStrength() {}

    /** 站地、已过出生无敌的未开窍玩家（承受力 12）。 */
    static ServerPlayer fighter(GameTestHelper helper, String name) {
        return GameTestPlayers.survival(helper, name).pastSpawnInvulnerability().onGround();
    }

    /** 站地、已过出生无敌、开窍到 {@code rank} 并充满真元的玩家。 */
    static ServerPlayer fighter(GameTestHelper helper, String name, Rank rank) {
        return GameTestGu.awakened(fighter(helper, name), rank);
    }

    /** 开新一招，空手打 {@code at} 处新生的猪。 */
    static Pig strike(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        ComboRound.beginStrike(player, false);
        return punch(helper, player, at);
    }

    /** 不开新招，空手打 {@code at} 处新生的猪。 */
    static Pig punch(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, at);
        assertTrue(Punches.land(player, pig, 1.0F), "the punch did no damage");
        return pig;
    }

    /** 把 {@code guard} 的身体与头转向 {@code player}。 */
    static void face(Pig guard, ServerPlayer player) {
        Vec3 toward = player.position().subtract(guard.position());
        float yaw = (float) (Mth.atan2(toward.z, toward.x) * Mth.RAD_TO_DEG) - 90.0F;
        guard.setYRot(yaw);
        guard.setYHeadRot(yaw);
        guard.setYBodyRot(yaw);
    }

    /** 当前结算力量点超出承受力的点数。 */
    static int overload(ServerPlayer player) {
        StrengthSnapshot snapshot = StrengthService.snapshot(player);
        return snapshot.overloadPoints(StrengthService.getSettledPoints(player, snapshot));
    }
}
