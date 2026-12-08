package net.alex.guzhenren.gametest;

import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.ShieldData;
import net.alex.guzhenren.gameplay.body.ShieldLayer;
import net.alex.guzhenren.gameplay.body.ShieldService;
import net.alex.guzhenren.gameplay.body.ShieldType;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestPlayers.CENTER;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 在线玩家护盾测试。
 * <ul>
 *   <li>每次升起加独立一层（同种也不替换），各层各自的点数与到期刻，层数不设上限；最老一层到期不动其余层。</li>
 *   <li>各层从最新升起的先耗；标记效果等级 = 仍在层数 − 1，倒计时取最晚到期一层，层少了或倒计时缩短即重挂，末层没了
 *       即摘。</li>
 *   <li>整击被护盾吃下按格挡处理：不掉血、开始受击无敌帧、击退近战攻击者、霸体原地不动。</li>
 *   <li>破盾一击不破坏无敌帧伤害记账，帧内后续一击只付超出破盾一击的部分。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class ShieldGameTests {
    private ShieldGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void theLayersSpendNewestFirst(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        long endTick = player.level().getGameTime() + 30L * Ticks.SECOND;
        PlayerData.get(player).setShield(new ShieldData(List.of(
                new ShieldLayer(ShieldType.HEAVENLY_MUGWORT, 5.0F, 5.0F, endTick),
                new ShieldLayer(ShieldType.HEAVENLY_MUGWORT, 20.0F, 20.0F, endTick))));
        float health = player.getHealth();

        player.hurt(player.damageSources().generic(), 8.0F);
        assertEquals(health, player.getHealth());
        List<ShieldLayer> layers = ShieldService.get(player).layers();
        assertEquals(1L, layers.size());
        assertEquals(17.0D, layers.getFirst().points());
        assertEquals(20.0D, layers.getFirst().max());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void eachRaiseAddsALayerThatDrainsNewestFirstAndTheMarkerFollows(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        long now = player.level().getGameTime();
        ShieldService.raise(player, ShieldType.HEAVENLY_MUGWORT, 30.0F, 30 * Ticks.SECOND);
        ShieldService.raise(player, ShieldType.HEAVENLY_MUGWORT, 20.0F, 60 * Ticks.SECOND);
        ShieldService.raise(player, ShieldType.HEAVENLY_MUGWORT, 10.0F, 120 * Ticks.SECOND);
        assertEquals(List.of(layer(10.0F, 10.0F, now + 120L * Ticks.SECOND),
                layer(20.0F, 20.0F, now + 60L * Ticks.SECOND), layer(30.0F, 30.0F, now + 30L * Ticks.SECOND)),
                ShieldService.get(player).layers());
        assertEquals(3L, ShieldService.count(player, ShieldType.HEAVENLY_MUGWORT));
        assertMarker(player, 2, 120 * Ticks.SECOND);
        float health = player.getHealth();

        player.hurt(player.damageSources().generic(), 15.0F);
        assertEquals(health, player.getHealth());
        assertEquals(List.of(layer(15.0F, 20.0F, now + 60L * Ticks.SECOND),
                layer(30.0F, 30.0F, now + 30L * Ticks.SECOND)), ShieldService.get(player).layers());
        assertMarker(player, 1, 60 * Ticks.SECOND);

        player.invulnerableTime = 0;
        player.hurt(player.damageSources().generic(), 20.0F);
        assertEquals(health, player.getHealth());
        assertEquals(List.of(layer(25.0F, 30.0F, now + 30L * Ticks.SECOND)), ShieldService.get(player).layers());
        assertMarker(player, 0, 30 * Ticks.SECOND);

        player.invulnerableTime = 0;
        player.hurt(player.damageSources().generic(), 25.0F);
        assertEquals(health, player.getHealth());
        assertFalse(ShieldService.isUp(player), "the last layer outlived the hit that spent it");
        assertFalse(player.hasEffect(ModEffects.HEAVENLY_MUGWORT_GU), "the marker outlived the last layer");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theOldestLayerRunningOutLeavesTheNewerOnes(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        long now = player.level().getGameTime();
        ShieldService.raise(player, ShieldType.HEAVENLY_MUGWORT, 180.0F, 30 * Ticks.SECOND);
        ShieldService.raise(player, ShieldType.HEAVENLY_MUGWORT, 180.0F, 60 * Ticks.SECOND);
        ShieldService.raise(player, ShieldType.HEAVENLY_MUGWORT, 180.0F, 120 * Ticks.SECOND);
        List<ShieldLayer> layers = ShieldService.get(player).layers();
        ShieldLayer oldest = layers.getLast();

        PlayerData.get(player).setShield(new ShieldData(List.of(layers.get(0), layers.get(1),
                new ShieldLayer(oldest.type(), oldest.points(), oldest.max(), now))));
        ShieldService.tickShield(player);

        assertEquals(layers.subList(0, 2), ShieldService.get(player).layers());
        assertEquals(2L, ShieldService.count(player, ShieldType.HEAVENLY_MUGWORT));
        assertEquals(120L * Ticks.SECOND, ShieldService.getTicksLeft(player, ShieldType.HEAVENLY_MUGWORT));
        assertMarker(player, 1, 120 * Ticks.SECOND);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theLayersHaveNoCap(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        for (int raise = 0; raise < 10; raise++) {
            ShieldService.raise(player, ShieldType.HEAVENLY_MUGWORT, 180.0F, 120 * Ticks.SECOND);
        }

        assertEquals(10L, ShieldService.count(player, ShieldType.HEAVENLY_MUGWORT));
        assertEquals(1_800.0D, ShieldService.get(player).getPoints(player.level().getGameTime()));
        assertMarker(player, 9, 120 * Ticks.SECOND);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aHitTheShieldTakesWholePlaysAsABlock(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, CENTER.add(2.0D, 0.0D, 0.0D));
        ShieldService.raise(player, ShieldType.HEAVENLY_MUGWORT, 180.0F, 30 * Ticks.SECOND);
        float health = player.getHealth();
        Vec3 motion = player.getDeltaMovement();
        DamageSource source = player.damageSources().mobAttack(zombie);
        float scaled = source.type().scaling().getScalingFunction()
                .scaleDamage(source, player, 6.0F, player.level().getDifficulty());

        assertFalse(player.hurt(source, 6.0F), "the blocked hit landed");
        assertEquals(health, player.getHealth());
        ShieldLayer shield = assertNotNull(ShieldService.find(player, ShieldType.HEAVENLY_MUGWORT),
                () -> "the shield broke");
        assertEquals(180.0D - scaled, shield.points(), 0.001D);
        assertEquals(20L, player.invulnerableTime);
        assertEquals(motion, player.getDeltaMovement());
        Vec3 away = zombie.position().subtract(player.position());
        assertTrue(zombie.getDeltaMovement().x * away.x + zombie.getDeltaMovement().z * away.z > 0.0D,
                "the attacker was not knocked away");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void insideTheFramesAHitAfterTheBreakPaysOnlyItsExcess(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ShieldService.raise(player, ShieldType.HEAVENLY_MUGWORT, 4.0F, 30 * Ticks.SECOND);
        float health = player.getHealth();

        player.hurt(player.damageSources().generic(), 10.0F);
        assertFalse(ShieldService.isUp(player), "the shield outlived the breaking hit");
        assertEquals(health - 6.0F, player.getHealth(), 0.001D);

        player.hurt(player.damageSources().generic(), 10.0F);
        assertEquals(health - 6.0F, player.getHealth(), 0.001D);

        player.hurt(player.damageSources().generic(), 12.0F);
        assertEquals(health - 8.0F, player.getHealth(), 0.001D);
        helper.succeed();
    }

    private static ShieldLayer layer(float points, float max, long endTick) {
        return new ShieldLayer(ShieldType.HEAVENLY_MUGWORT, points, max, endTick);
    }

    /** 天蓬蛊标记效果：等级 = 仍在层数 − 1，倒计时 = 最晚到期一层的剩余刻数。 */
    private static void assertMarker(ServerPlayer player, int amplifier, int ticks) {
        MobEffectInstance marker = assertNotNull(player.getEffect(ModEffects.HEAVENLY_MUGWORT_GU),
                () -> "no shield marker");
        assertEquals(amplifier, marker.getAmplifier());
        assertEquals(ticks, marker.getDuration());
    }

    private static ServerPlayer awakened(GameTestHelper helper) {
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-shield-gametest").pastSpawnInvulnerability()
                .onGround();
        ApertureService.awaken(player, 80);
        ApertureService.setRank(player, Rank.THREE);
        player.setHealth(player.getMaxHealth());
        return player;
    }
}
