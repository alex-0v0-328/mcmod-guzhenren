package net.alex.guzhenren.gametest;

import java.util.EnumSet;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.entity.beast.BeastPhantomEntity;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.BeastStrengthFamily;
import net.alex.guzhenren.gameplay.path.strength.ComboRound;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthData;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.strength.StrengthCrit;
import net.alex.guzhenren.gameplay.path.strength.StrengthService;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestApertures.mortal;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 活玩家连招轮[Combo Round]收尾招的兽力[Beast Strength]暴击（兽力虚影）与空手命中的过载反噬（轮的边界归
 * {@code ComboRoundGameTests}）。
 * <ul>
 *   <li>无永久兽力（仅花豕蛊[Flower Boar Gu]亦然）不抽；暴击现一虚影，其兽种永久点数再计一份（×2，不按承受力截断）；没
 *       暴击不抽，同一收尾不补掷。</li>
 *   <li>五转全力以赴每次收尾都暴击，不抬承受力，中途结束暴击照旧；棕熊本力掷中单熊掷不中的骰（10% 对 5%）。</li>
 *   <li>收尾招命中：暴击增量（点数 × 0.125）补进本击护甲前伤害，并记下溢出量；过载反噬（超出 ÷ 承受力 × 最大生命 ×
 *       50%）计入抽中那一击的暴击点数。每招只扣一次、停在 2 血、持剑不扣见
 *       {@code StrengthSettlementGameTests}，同招去重见 {@code ComboRoundGameTests}。</li>
 *   <li>虚影占槽：前两个在主人前方右、左，其余在身后扇形自最低排起，与朝向无关；同兽种再现原地续期，异兽种替换，寿命到
 *       或随主人消失。</li>
 *   <li>龟、牛同样成形，六兽种皆有槽；苦力连抽归 {@code ComboRoundGameTests}。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BeastPhantomGameTests {

    private BeastPhantomGameTests() {}

    private static final double DELTA = 0.001D;
    private static final float LAND = 0.0F;
    private static final float MISS = 0.99F;
    private static final int EFFECT_TICKS = 600;
    private static final int SETTLE_TICKS = 2;
    private static final int RANK_FIVE = 72;
    private static final int RANK_FIVE_TIER = 4;
    private static final float TURNED_YAW = 90.0F;
    private static final int BEAR_POINTS = 40;
    private static final int TURTLE_POINTS = 48;
    private static final int BROWN_BEAR_POINTS = 96;
    private static final float BLOW = 1.0F;
    private static final float TARGET_HEALTH = 1000.0F;

    @GameTest(template = "empty9x9x9")
    public static void noPermanentBeastShowsNoPhantom(GameTestHelper helper) {
        ServerPlayer plain = mortal(helper);
        ServerPlayer boar = mortal(helper);
        GameTestGu.grantBuff(boar, ModItems.FLOWER_BOAR_GU_1.get(), ModEffects.FLOWER_BOAR_GU, 0,
                EFFECT_TICKS);
        GameTestBuffs.allOut(plain, RANK_FIVE_TIER, EFFECT_TICKS);
        GameTestBuffs.allOut(boar, RANK_FIVE_TIER, EFFECT_TICKS);

        helper.runAfterDelay(SETTLE_TICKS, () -> {
            assertEquals(0.0D, finish(plain, LAND), DELTA);
            assertEquals(0.0D, finish(boar, LAND), DELTA);
            punch(helper, boar, new BlockPos(2, 1, 2));
            for (ServerPlayer player : List.of(plain, boar)) {
                assertTrue(ComboRound.getFamilies(player).isEmpty(), "a body without a permanent beast drew");
                assertTrue(BeastPhantomEntity.findOwned(player).isEmpty(), "a body without a permanent beast "
                        + "showed a phantom");
            }
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aCritShowsOnePhantomAndDoublesItsFamilyTheTurtleToo(GameTestHelper helper) {
        ServerPlayer player = rankFive(helper);
        PathStrengthService.grant(player, BeastStrength.BEAR);

        assertEquals(BEAR_POINTS * PathStrengthData.ATTACK_PER_POINT, finish(player, LAND), DELTA);
        assertEquals(BEAR_POINTS, ComboRound.getCritPoints(player));
        assertEquals(2 * BEAR_POINTS, StrengthService.getSettledPoints(player), "the crit bear did not double");
        assertTrue(StrengthService.getSettledPoints(player) > StrengthService.getCapacity(player),
                "the crit was cut at the capacity");
        assertEquals(RANK_FIVE, StrengthService.getCapacity(player), "the rank five capacity moved");
        List<BeastPhantomEntity> phantoms = BeastPhantomEntity.findOwned(player);
        assertEquals(1, phantoms.size(), "a landed roll did not show one phantom");
        assertEquals(BeastStrengthFamily.BEAR, phantoms.getFirst().getFamily(), "the phantom is not the bear");
        assertEquals(BeastPhantomEntity.Slot.RIGHT, phantoms.getFirst().getSlot(), "one phantom is not on the right");

        ServerPlayer missed = mortal(helper);
        PathStrengthService.grant(missed, BeastStrength.TIGER);
        assertEquals(0.0D, finish(missed, StrengthCrit.BASE_CHANCE), DELTA);
        assertTrue(ComboRound.isFinishing(missed), "a missed roll ended the finisher");
        assertTrue(ComboRound.getFamilies(missed).isEmpty(), "a missed roll drew a family");
        assertTrue(BeastPhantomEntity.findOwned(missed).isEmpty(), "a missed roll showed a phantom");
        assertEquals(0.0D, ComboRound.strike(missed, LAND), DELTA);
        assertTrue(ComboRound.getFamilies(missed).isEmpty(), "the same finisher rolled again");

        ServerPlayer turtle = rankFive(helper);
        PathStrengthService.grant(turtle, BeastStrength.STONE_TURTLE);
        assertEquals(TURTLE_POINTS * PathStrengthData.ATTACK_PER_POINT, finish(turtle, LAND), DELTA);
        assertEquals(List.of(BeastStrengthFamily.TURTLE), ComboRound.getFamilies(turtle), "the turtle was not drawn");
        assertEquals(2 * TURTLE_POINTS, StrengthService.getSettledPoints(turtle), "the turtle did not double");
        assertEquals(RANK_FIVE + 128, StrengthService.getCapacity(turtle), "the turtle's capacity is missing");
        BeastPhantomEntity shell = BeastPhantomEntity.findOwned(turtle, BeastStrengthFamily.TURTLE);
        assertTrue(shell != null, "the turtle took no shape");
        assertEquals(BeastPhantomEntity.Slot.RIGHT, shell.getSlot(), "the turtle missed the first slot");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theBrownBearLandsARollTheBearAloneMisses(GameTestHelper helper) {
        float roll = 0.07F;
        ServerPlayer bear = mortal(helper);
        PathStrengthService.grant(bear, BeastStrength.BEAR);
        finish(bear, roll);
        assertTrue(ComboRound.getFamilies(bear).isEmpty(), "the bear alone landed a 7% roll");

        ServerPlayer brownBear = mortal(helper);
        PathStrengthService.grant(brownBear, BeastStrength.BROWN_BEAR);
        finish(brownBear, roll);
        assertEquals(List.of(BeastStrengthFamily.BEAR), ComboRound.getFamilies(brownBear),
                "the brown bear missed a 7% roll");
        assertTrue(BeastPhantomEntity.findOwned(brownBear, BeastStrengthFamily.BEAR) != null,
                "the landed roll showed no bear phantom");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void allOutEffortLiftsNoCapacityAndItsEndKeepsTheCrit(GameTestHelper helper) {
        ServerPlayer player = rankFive(helper);
        PathStrengthService.grant(player, BeastStrength.BEAR);
        GameTestBuffs.allOut(player, RANK_FIVE_TIER, EFFECT_TICKS);

        helper.runAfterDelay(SETTLE_TICKS, () -> {
            assertEquals(BEAR_POINTS * PathStrengthData.ATTACK_PER_POINT, finish(player, MISS), DELTA);
            assertEquals(RANK_FIVE, StrengthService.getCapacity(player), "All-Out Effort lifted the capacity");
            assertEquals(2 * BEAR_POINTS - RANK_FIVE, StrengthService.getOverloadPoints(
                    StrengthService.getSettledPoints(player), StrengthService.getCapacity(player)),
                    "All-Out Effort carried the crit bear");

            GameTestBuffs.end(player, ModEffects.ALL_OUT_EFFORT_GU);
            assertEquals(BEAR_POINTS, ComboRound.getCritPoints(player), "the crit left with the effect");
            assertEquals(List.of(BeastStrengthFamily.BEAR), ComboRound.getFamilies(player));
            assertEquals(2 * BEAR_POINTS, StrengthService.getSettledPoints(player), "the points left with the effect");
            assertEquals(RANK_FIVE, StrengthService.getCapacity(player), "the capacity moved with the effect");
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void theFinishersCritJoinsTheBlowThatDrewItAndMarksItsSpillEvenWhenItKills(GameTestHelper helper) {
        ServerPlayer player = allOutBrownBear(helper);
        ServerPlayer killer = allOutBrownBear(helper);
        float gain = (float) (BROWN_BEAR_POINTS * PathStrengthData.ATTACK_PER_POINT);

        helper.runAfterDelay(SETTLE_TICKS, () -> {
            Villager opener = villager(helper, new BlockPos(2, 1, 2));
            ComboRound.beginStrike(player, false);
            hit(player, opener);
            assertEquals(BLOW, TARGET_HEALTH - opener.getHealth(), DELTA);
            assertEquals(BLOW, ComboRound.getSpill(player, BLOW), DELTA);

            Villager first = villager(helper, new BlockPos(2, 1, 4));
            Villager second = villager(helper, new BlockPos(6, 1, 6));
            ComboRound.beginStrike(player, true);
            hit(player, first);
            assertEquals(BLOW + gain, TARGET_HEALTH - first.getHealth(), DELTA);
            assertEquals(BLOW + gain - TARGET_HEALTH, ComboRound.getSpill(player, BLOW), DELTA);
            assertEquals(2 * BROWN_BEAR_POINTS, StrengthService.getSettledPoints(player));

            hit(player, second);
            assertEquals(BLOW, TARGET_HEALTH - second.getHealth(), DELTA);
            assertEquals(BLOW + gain - TARGET_HEALTH, ComboRound.getSpill(player, BLOW), DELTA);
            assertEquals(1, BeastPhantomEntity.findOwned(player).size(), "a second target drew again");

            Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(6, 1, 2));
            float health = pig.getHealth();
            assertTrue(health < BLOW + gain, "the pig outlives the crit blow");
            ComboRound.beginStrike(killer, true);
            hit(killer, pig);
            assertTrue(pig.isDeadOrDying(), "the crit blow did not kill the pig");
            assertEquals(BLOW + gain - health, ComboRound.getSpill(killer, BLOW), DELTA);
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void theOverloadCountsTheCritOfTheBlowThatDrewIt(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(vulnerable(helper), Rank.FOUR);
        PathStrengthService.grant(player, BeastStrength.BROWN_BEAR);
        PathStrengthService.grant(player, BeastStrength.STONE_TURTLE);
        GameTestBuffs.allOut(player, RANK_FIVE_TIER, EFFECT_TICKS);

        helper.runAfterDelay(SETTLE_TICKS, () -> {
            int capacity = 60 + 128;
            int total = BROWN_BEAR_POINTS + TURTLE_POINTS;
            assertEquals(capacity, StrengthService.getCapacity(player), "the capacity is not the turtle's 188");
            player.setHealth(player.getMaxHealth());
            float health = player.getHealth();

            ComboRound.beginStrike(player, false);
            hit(player, villager(helper, new BlockPos(2, 1, 2)));
            assertEquals(health, player.getHealth(), DELTA);
            assertTrue(player.getLastDamageSource() == null, "144 points under a capacity of 188 paid an overload");

            ComboRound.beginStrike(player, true);
            hit(player, villager(helper, new BlockPos(2, 1, 4)));
            assertEquals(1, ComboRound.getFamilies(player).size(), "the sure crit did not draw one family");
            int settled = total + ComboRound.getCritPoints(player);
            assertEquals(settled, StrengthService.getSettledPoints(player));
            float recoil = (settled - capacity) / (float) capacity * player.getMaxHealth() * 0.5F;
            assertEquals(health - recoil, player.getHealth(), DELTA);
            hit(player, villager(helper, new BlockPos(6, 1, 6)));
            assertEquals(health - recoil, player.getHealth(), DELTA);
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void threePhantomsStandRightLeftAndAtTheFanBaseBehind(GameTestHelper helper) {
        ServerPlayer player = mortal(helper);
        player.setYRot(TURNED_YAW);
        BeastPhantomEntity.show(player,
                List.of(BeastStrengthFamily.TIGER, BeastStrengthFamily.BEAR, BeastStrengthFamily.BOAR));

        assertSlot(player, BeastStrengthFamily.TIGER, BeastPhantomEntity.Slot.RIGHT);
        assertSlot(player, BeastStrengthFamily.BEAR, BeastPhantomEntity.Slot.LEFT);
        assertSlot(player, BeastStrengthFamily.BOAR, BeastPhantomEntity.Slot.FAN_RIGHT_4);
        assertEquals(new Vec3(BeastPhantomEntity.SIDE_OFFSET, 0.0D, BeastPhantomEntity.FORWARD_OFFSET),
                BeastPhantomEntity.getOffset(BeastPhantomEntity.Slot.RIGHT), "the right slot moved");
        assertEquals(new Vec3(BeastPhantomEntity.FAN_COLUMN * (BeastPhantomEntity.FAN_ROWS - 0.5D),
                        BeastPhantomEntity.FAN_BASE_HEIGHT, -BeastPhantomEntity.FAN_BACK_OFFSET),
                BeastPhantomEntity.getOffset(BeastPhantomEntity.Slot.FAN_RIGHT_4),
                "the fan base is not behind, low and outward");
        assertEquals(new Vec3(BeastPhantomEntity.FAN_COLUMN * 0.5D,
                        BeastPhantomEntity.FAN_BASE_HEIGHT + BeastPhantomEntity.FAN_ROW * (BeastPhantomEntity.FAN_ROWS - 1),
                        -BeastPhantomEntity.FAN_BACK_OFFSET),
                BeastPhantomEntity.getOffset(BeastPhantomEntity.Slot.FAN_RIGHT_1),
                "the fan apex is not behind, above and inward");
        Vec3 facing = Vec3.directionFromRotation(0.0F, player.getYRot());
        assertTrue(getAhead(player, BeastStrengthFamily.TIGER, facing) > 0.0D, "the ground slot is not ahead");
        assertTrue(getAhead(player, BeastStrengthFamily.BOAR, facing) < 0.0D, "the fan is not behind its owner");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void sixFamiliesFillTheGroundPairAndTheLowerFanRowsInSlotOrder(GameTestHelper helper) {
        ServerPlayer player = mortal(helper);
        BeastPhantomEntity.show(player, List.of(BeastStrengthFamily.OX, BeastStrengthFamily.TIGER,
                BeastStrengthFamily.BEAR, BeastStrengthFamily.BOAR, BeastStrengthFamily.HORSE,
                BeastStrengthFamily.TURTLE));

        assertEquals(6, BeastPhantomEntity.findOwned(player).size(), "six families did not all take shape");
        assertSlot(player, BeastStrengthFamily.OX, BeastPhantomEntity.Slot.RIGHT);
        assertSlot(player, BeastStrengthFamily.TIGER, BeastPhantomEntity.Slot.LEFT);
        assertSlot(player, BeastStrengthFamily.BEAR, BeastPhantomEntity.Slot.FAN_RIGHT_4);
        assertSlot(player, BeastStrengthFamily.BOAR, BeastPhantomEntity.Slot.FAN_LEFT_4);
        assertSlot(player, BeastStrengthFamily.HORSE, BeastPhantomEntity.Slot.FAN_RIGHT_3);
        assertSlot(player, BeastStrengthFamily.TURTLE, BeastPhantomEntity.Slot.FAN_LEFT_3);
        Vec3 outer = BeastPhantomEntity.getOffset(BeastPhantomEntity.Slot.FAN_LEFT_4);
        Vec3 inner = BeastPhantomEntity.getOffset(BeastPhantomEntity.Slot.FAN_LEFT_1);
        assertTrue(outer.x < inner.x && outer.y < inner.y, "the fan does not open outward and downward");
        assertEquals(BeastPhantomEntity.FAN_BASE_HEIGHT, outer.y, DELTA);
        for (BeastPhantomEntity.Slot slot : BeastPhantomEntity.Slot.values()) {
            if (slot.getRow() > 0) {
                assertTrue(Math.abs(BeastPhantomEntity.getOffset(slot).x) != BeastPhantomEntity.SIDE_OFFSET,
                        slot + " stands straight behind a ground slot");
            }
        }

        assertEquals(BeastPhantomEntity.Slot.FAN_RIGHT_4, BeastPhantomEntity.pickSlot(
                EnumSet.of(BeastPhantomEntity.Slot.RIGHT, BeastPhantomEntity.Slot.LEFT)), "the fan base was skipped");
        assertEquals(BeastPhantomEntity.Slot.FAN_RIGHT_1, BeastPhantomEntity.pickSlot(EnumSet.complementOf(
                EnumSet.of(BeastPhantomEntity.Slot.FAN_RIGHT_1, BeastPhantomEntity.Slot.FAN_LEFT_1))),
                "the fan apex did not come last");
        assertEquals(BeastPhantomEntity.Slot.LEFT, BeastPhantomEntity.pickSlot(
                EnumSet.of(BeastPhantomEntity.Slot.RIGHT, BeastPhantomEntity.Slot.FAN_RIGHT_4)), "a freed ground slot was skipped");
        assertEquals(null, BeastPhantomEntity.pickSlot(EnumSet.allOf(BeastPhantomEntity.Slot.class)),
                "a full fan still found a slot");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aPhantomGoesAfterItsLifetimeUnlessRenewedAndAnotherFamilyReplacesIt(GameTestHelper helper) {
        ServerPlayer player = mortal(helper);
        BeastPhantomEntity.show(player, List.of(BeastStrengthFamily.TIGER));
        BeastPhantomEntity tiger = BeastPhantomEntity.findOwned(player, BeastStrengthFamily.TIGER);
        assertTrue(tiger != null, "no tiger shown");

        ServerPlayer replaced = mortal(helper);
        BeastPhantomEntity.show(replaced, List.of(BeastStrengthFamily.TIGER));
        BeastPhantomEntity gone = BeastPhantomEntity.findOwned(replaced, BeastStrengthFamily.TIGER);
        assertTrue(gone != null, "no tiger shown to replace");
        BeastPhantomEntity.show(replaced, List.of(BeastStrengthFamily.BEAR));
        assertFalse(gone.isAlive(), "the tiger outlived a round without it");
        BeastPhantomEntity bear = BeastPhantomEntity.findOwned(replaced, BeastStrengthFamily.BEAR);
        assertTrue(bear != null && bear.getSlot() == BeastPhantomEntity.Slot.RIGHT, "the bear did not take the right");

        ServerPlayer lone = mortal(helper);
        PathStrengthService.grant(lone, BeastStrength.TIGER);
        finish(lone, LAND);

        int renewAt = BeastPhantomEntity.LIFETIME_TICKS - 5;
        helper.runAfterDelay(renewAt, () -> BeastPhantomEntity.show(player, List.of(BeastStrengthFamily.TIGER)));
        helper.runAfterDelay(BeastPhantomEntity.getShownTicks() - 2, () ->
                assertFalse(BeastPhantomEntity.findOwned(lone).isEmpty(), "the phantom left before its linger ran out"));
        helper.runAfterDelay(BeastPhantomEntity.getShownTicks() + 2, () -> {
            assertTrue(tiger.isAlive(), "the renewed tiger went at its first lifetime");
            assertEquals(1, BeastPhantomEntity.findOwned(player).size(), "the renewal spawned another phantom");
            assertTrue(BeastPhantomEntity.findOwned(lone).isEmpty(), "the phantom outlived its lifetime");
        });
        helper.runAfterDelay(renewAt + BeastPhantomEntity.getShownTicks() + 3, () -> {
            assertFalse(tiger.isAlive(), "the renewed tiger outlived its renewed lifetime");
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void allOutEffortCritsEveryFinisherAndRenewsThePhantomAcrossThem(GameTestHelper helper) {
        ServerPlayer player = mortal(helper);
        PathStrengthService.grant(player, BeastStrength.BEAR);
        GameTestBuffs.allOut(player, RANK_FIVE_TIER, EFFECT_TICKS);

        helper.runAfterDelay(SETTLE_TICKS, () -> {
            assertTrue(finish(player, MISS) > 0.0F, "the first finisher did not crit");
            ComboRound.complete(player);
            BeastPhantomEntity bear = BeastPhantomEntity.findOwned(player, BeastStrengthFamily.BEAR);
            assertTrue(bear != null, "no bear shown");
            helper.runAfterDelay(BeastPhantomEntity.getShownTicks() - 2, () -> {
                assertTrue(finish(player, MISS) > 0.0F, "the next finisher did not crit");
                assertTrue(bear.isAlive(), "the bear went between two finishers");
                assertEquals(1, BeastPhantomEntity.findOwned(player).size(), "the next finisher respawned the bear");
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void thePhantomAndTheRoundGoWithItsOwner(GameTestHelper helper) {
        ServerPlayer player = mortal(helper);
        PathStrengthService.grant(player, BeastStrength.BEAR);
        finish(player, LAND);
        BeastPhantomEntity phantom = BeastPhantomEntity.findOwned(player, BeastStrengthFamily.BEAR);
        assertTrue(phantom != null, "no phantom shown");

        player.kill();
        assertFalse(ComboRound.isFinishing(player), "the finisher outlived its owner");
        helper.runAfterDelay(2, () -> {
            assertFalse(phantom.isAlive(), "the phantom outlived its owner");
            helper.succeed();
        });
    }

    private static float finish(ServerPlayer player, float roll) {
        ComboRound.beginStrike(player, true);
        return ComboRound.strike(player, roll);
    }

    private static void punch(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        hit(player, helper.spawnWithNoFreeWill(EntityType.PIG, at));
    }

    private static void hit(ServerPlayer player, LivingEntity target) {
        target.invulnerableTime = 0;
        assertTrue(Punches.land(player, target, BLOW), "the punch did no damage");
    }

    private static Villager villager(GameTestHelper helper, BlockPos at) {
        Villager villager = helper.spawnWithNoFreeWill(EntityType.VILLAGER, at);
        villager.getAttribute(Attributes.MAX_HEALTH).setBaseValue(TARGET_HEALTH);
        villager.setHealth(TARGET_HEALTH);
        return villager;
    }

    private static ServerPlayer allOutBrownBear(GameTestHelper helper) {
        ServerPlayer player = mortal(helper);
        PathStrengthService.grant(player, BeastStrength.BROWN_BEAR);
        GameTestBuffs.allOut(player, RANK_FIVE_TIER, EFFECT_TICKS);
        return player;
    }

    private static ServerPlayer vulnerable(GameTestHelper helper) {
        return GameTestPlayers.survival(helper, "gzr-beast-phantom-gametest").pastSpawnInvulnerability().onGround();
    }

    private static void assertSlot(ServerPlayer player, BeastStrengthFamily family, BeastPhantomEntity.Slot slot) {
        BeastPhantomEntity phantom = BeastPhantomEntity.findOwned(player, family);
        assertTrue(phantom != null, "no " + family + " shown");
        assertEquals(slot, phantom.getSlot(), family + " is in the wrong slot");
        assertEquals(BeastPhantomEntity.getOffset(slot).lengthSqr(),
                phantom.position().distanceToSqr(player.position()), DELTA);
    }

    private static double getAhead(ServerPlayer player, BeastStrengthFamily family, Vec3 facing) {
        BeastPhantomEntity phantom = BeastPhantomEntity.findOwned(player, family);
        assertTrue(phantom != null, "no " + family + " shown");
        return phantom.position().subtract(player.position()).dot(facing);
    }

    private static ServerPlayer rankFive(GameTestHelper helper) {
        ServerPlayer player = GameTestApertures.awakenedMortal(helper);
        ApertureService.setRank(player, Rank.FIVE);
        return player;
    }
}
