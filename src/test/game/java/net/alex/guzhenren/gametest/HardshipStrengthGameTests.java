package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.BodyOverload;
import net.alex.guzhenren.gameplay.path.strength.ComboRound;
import net.alex.guzhenren.gameplay.path.strength.HardshipStrength;
import net.alex.guzhenren.gameplay.path.strength.HumanStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.strength.StrengthAmplifier;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
import net.alex.guzhenren.gameplay.path.strength.StrengthService;
import net.alex.guzhenren.gameplay.path.strength.StrengthSnapshot;
import net.alex.guzhenren.item.gu.engine.passive.GuHeartbeat;
import net.alex.guzhenren.item.gu.form.effect.HardshipStrengthForm;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.GameTestGu.inSlot;
import static net.alex.guzhenren.gametest.GameTestGu.spent;
import static net.alex.guzhenren.gametest.GameTestPlayers.starved;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertSame;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 活玩家苦力蛊[Hardship Strength Gu]的自动状态。
 * <ul>
 *   <li>身体已入力道分支（永久人力、永久兽力或生效中的限时兽力）时生命低于 75% 自启并付一次费，无则不启，承受力高低
 *       不拦；自启经被动心跳 {@code GuHeartbeat.tickPassive}，记 60 秒类型冷却；逐刻清理经
 *       {@code HardshipStrengthForm.tick}；窗口 25 秒（青牛劳力加 10 秒），回血不止；{@code isActive} 随之开关；手动
 *       催动被拒、不计费也不设冷却。</li>
 *   <li>状态一开就与蛊脱钩：蛊被拿走或饿死后状态照常生效到窗口结束，放回也不再扣费。</li>
 *   <li>自启后记「玩家 × 苦力」冷却 60 秒（与 25 秒窗口无关），冷却中不再自启也不再计费；玩家死亡或濒死时状态与加成当即清除。</li>
 *   <li>各档位边界结算读其伤害倍率（+10% 到 +50%），人力与兽力[Beast Strength]虚影身体相同；不给力量点
 *       [Strength Points]、不加承受力，失去分支即无倍率；放大后超出承受力的部分按过载反噬扣血。</li>
 *   <li>{@code getTier(Player)}：状态未开、未入分支或生命 ≥ 75% 为 0，否则为伤势档位 1–5。</li>
 *   <li>运行中受伤或回血跨档，攻击属性不等每秒心跳即按新档位的伤害倍率更新：受伤当即，回血至 tick 末（检查等
 *       2 tick，模拟玩家不 tick、没有心跳）；回到 75% 以上倍率归 1。</li>
 *   <li>人力身体持两层钧（60 点），兽力身体持熊（40 点），均五转（承受力 72）。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class HardshipStrengthGameTests {
    private HardshipStrengthGameTests() {}

    private static final int BAG_SLOT = 9;
    private static final int HUNGER = 98;
    private static final long ESSENCE = 20_480L;
    private static final float[] BOUNDS = { 0.749F, 0.60F, 0.45F, 0.30F, 0.15F, 0.149F };
    private static final int[] DAMAGE_PERCENT = { 10, 20, 30, 40, 50, 50 };
    private static final int[] TIERS = { 1, 2, 3, 4, 5, 5 };
    private static final int EFFECT_TICKS = 600;
    private static final int SETTLE_TICKS = 2;
    private static final double DELTA = 0.001D;

    @GameTest(template = "empty9x9x9")
    public static void itStartsUnderThreeQuartersPaysOnceAndOutlivesTheHeal(GameTestHelper helper) {
        ServerPlayer player = human(helper);
        ItemStack gu = inSlot(player, BAG_SLOT, ModItems.HARDSHIP_STRENGTH_GU_4.get(), HUNGER);
        long essence = ApertureEssenceService.getSpendable(player);
        float max = player.getMaxHealth();

        player.setHealth(max * 0.8F);
        GuHeartbeat.tickPassive(player);
        assertFalse(HardshipStrength.isActive(player), "it started above 75%");

        player.setHealth(max * 0.7F);
        long now = player.level().getGameTime();
        GuHeartbeat.tickPassive(player);
        GuHeartbeat.tickPassive(player);
        assertTrue(HardshipStrength.isActive(player), "it did not start under 75%");
        assertTrue(player.hasEffect(ModEffects.HARDSHIP_STRENGTH_GU), "the state shows no icon");
        assertEquals(essence - ESSENCE, ApertureEssenceService.getSpendable(player), "not billed once");
        assertEquals(1, used(gu), "not one use of hunger");
        PathEffect<?> state = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.HARDSHIP_STRENGTH),
                () -> "no state");
        assertEquals(now + 25L * Ticks.SECOND, state.endTick(), "the window is not twenty-five seconds");

        player.setHealth(max * 0.75F);
        HardshipStrengthForm.tick(player);
        assertTrue(HardshipStrength.isActive(player), "healing ended the window");
        assertTrue(player.hasEffect(ModEffects.HARDSHIP_STRENGTH_GU), "the icon left before the window ran out");
        assertTrue(amplifier(player) == null, "a healed body still hit harder");
        assertEquals(essence - ESSENCE, ApertureEssenceService.getSpendable(player), "the healed window billed again");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theGreenBullAddsTenSecondsToTheWindow(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        assertTrue(PathStrengthService.grant(player, BeastStrength.GREEN_BULL), "the bull was refused");
        inSlot(player, BAG_SLOT, ModItems.HARDSHIP_STRENGTH_GU_4.get(), HUNGER);
        player.setHealth(player.getMaxHealth() * 0.5F);
        long now = player.level().getGameTime();
        GuHeartbeat.tickPassive(player);
        PathEffect<?> state = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.HARDSHIP_STRENGTH),
                () -> "the bull's body did not start");
        assertEquals(now + 35L * Ticks.SECOND, state.endTick(), "the window with the bull is not thirty-five seconds");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void takingTheGuAwayLeavesTheStateToItsEnd(GameTestHelper helper) {
        ServerPlayer player = human(helper);
        ItemStack gu = inSlot(player, BAG_SLOT, ModItems.HARDSHIP_STRENGTH_GU_4.get(), HUNGER);
        long essence = ApertureEssenceService.getSpendable(player);
        player.setHealth(player.getMaxHealth() * 0.5F);
        GuHeartbeat.tickPassive(player);
        assertTrue(HardshipStrength.isActive(player), "it did not start");

        player.getInventory().setItem(BAG_SLOT, ItemStack.EMPTY);
        HardshipStrengthForm.tick(player);

        assertTrue(HardshipStrength.isActive(player), "the state ended with its last copy");
        assertNotNull(amplifier(player), () -> "the amplifier went with its last copy");

        player.getInventory().setItem(BAG_SLOT, gu);
        GameTestGu.clearCooldown(player, gu);
        GuHeartbeat.tickPassive(player);
        assertEquals(essence - ESSENCE, ApertureEssenceService.getSpendable(player), "a running state billed again");
        assertEquals(1, used(gu), "a running state billed hunger again");

        PathEffectService.update(player, ModPathEffectTypes.HARDSHIP_STRENGTH,
                BuiltInRegistries.ITEM.getKey(gu.getItem()),
                effect -> effect.withEndTick(player.level().getGameTime()));
        PathEffectService.tick(player);
        assertFalse(HardshipStrength.isActive(player), "the window did not end the state");
        assertTrue(amplifier(player) == null, "the amplifier outlived the state");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aGuThatStarvesOnItsLastOverdraftStillLeavesTheStateRunning(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = GameTestGu.awakened(
                GameTestPlayers.survival(helper, "gzr-hardship-strength-gametest").inbox(inbox).onGround(), Rank.FIVE);
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.JUN, 2), "the jun was refused");
        ItemStack gu = spent(inSlot(player, BAG_SLOT, ModItems.HARDSHIP_STRENGTH_GU_4.get(), HUNGER));
        player.setHealth(player.getMaxHealth() * 0.5F);

        GuHeartbeat.tickPassive(player);
        HardshipStrengthForm.tick(player);

        assertTrue(gu.isEmpty(), "the Gu outlived its last overdraft");
        assertTrue(starved(inbox), "no starved message");
        assertTrue(HardshipStrength.isActive(player), "the state went with its starved Gu");
        assertNotNull(amplifier(player), () -> "the amplifier went with its starved Gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void oneJinIsABranchEnoughToStart(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        inSlot(player, BAG_SLOT, ModItems.HARDSHIP_STRENGTH_GU_4.get(), HUNGER);
        PathStrengthService.setHumanStrength(player, HumanStrength.JIN, 1);
        player.setHealth(player.getMaxHealth() * 0.2F);

        GuHeartbeat.tickPassive(player);
        assertTrue(HardshipStrength.isActive(player), "one jin holds the human branch, yet it did not start");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aTimedBeastIsABranchEnoughToStartAndHitHarder(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        inSlot(player, BAG_SLOT, ModItems.HARDSHIP_STRENGTH_GU_4.get(), HUNGER);
        GameTestGu.grantBuff(player, ModItems.FLOWER_BOAR_GU_1.get(), ModEffects.FLOWER_BOAR_GU, 0,
                EFFECT_TICKS);
        assertEquals(0, StrengthService.getPermanentPoints(player), "the timed boar counted as permanent");
        assertSame(StrengthPathBranch.BEAST_STRENGTH_PHANTOM, PathStrengthService.getHeldBranch(player));
        player.setHealth(player.getMaxHealth() * 0.5F);
        assertTrue(canStart(player), "a timed boar is no branch to Hardship");

        GuHeartbeat.tickPassive(player);
        assertTrue(HardshipStrength.isActive(player), "a timed boar holds the beast branch, yet it did not start");
        StrengthAmplifier amplifier = assertNotNull(amplifier(player), () -> "no amplifier on a timed beast body");
        assertEquals(20, amplifier.damagePercent(), "50% health is not tier two");
        assertEquals(24, StrengthService.getStrengthPoints(player));
        assertEquals(28, StrengthService.getSettledPoints(player), "24 x 1.2 = 28.8");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSmallCapacityDoesNotKeepItFromStarting(GameTestHelper helper) {
        ServerPlayer mortal = GameTestPlayers.survival(helper, "gzr-hardship-mortal-gametest").onGround();
        assertEquals(12, StrengthService.getCapacity(mortal));
        mortal.setHealth(mortal.getMaxHealth() * 0.5F);
        assertFalse(canStart(mortal), "a body with no branch may start");
        assertTrue(PathStrengthService.setHumanStrength(mortal, HumanStrength.JIN, 1), "the jin was refused");
        assertTrue(canStart(mortal), "a 12 capacity kept a branch from starting");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aRunningStateIsRecheckedWithoutBillingAgain(GameTestHelper helper) {
        ServerPlayer player = human(helper);
        ItemStack gu = inSlot(player, BAG_SLOT, ModItems.HARDSHIP_STRENGTH_GU_4.get(), HUNGER);
        player.setHealth(player.getMaxHealth() * 0.5F);
        GuHeartbeat.tickPassive(player);
        assertTrue(HardshipStrength.isActive(player), "it did not start");
        long essence = ApertureEssenceService.getSpendable(player);
        int used = used(gu);

        player.removeEffect(ModEffects.HARDSHIP_STRENGTH_GU);
        GuHeartbeat.tickPassive(player);
        HardshipStrengthForm.tick(player);

        assertTrue(HardshipStrength.isActive(player), "the recheck stopped a state whose conditions still hold");
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "the recheck billed essence again");
        assertEquals(used, used(gu), "the recheck billed hunger again");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void withoutABranchItNeverStartsOrPays(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack gu = inSlot(player, BAG_SLOT, ModItems.HARDSHIP_STRENGTH_GU_4.get(), HUNGER);
        long essence = ApertureEssenceService.getSpendable(player);
        player.setHealth(player.getMaxHealth() * 0.2F);

        GuHeartbeat.tickPassive(player);

        assertFalse(HardshipStrength.isActive(player), "it started with no branch");
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "it paid essence");
        assertEquals(0, used(gu), "it paid hunger");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aHumanBodyHitsHarderByTierAndGainsNoCapacity(GameTestHelper helper) {
        ServerPlayer player = human(helper);
        start(player);
        int capacity = StrengthService.getCapacity(player);
        int permanent = StrengthService.getPermanentPoints(player);
        assertEquals(72, capacity, "a bare rank five body does not carry 72");
        assertEquals(60, permanent, "the body does not hold 60 points of jun");

        for (int bound = 0; bound < BOUNDS.length; bound++) {
            player.setHealth(player.getMaxHealth() * BOUNDS[bound]);
            String at = "at " + BOUNDS[bound];
            StrengthAmplifier amplifier = assertNotNull(amplifier(player), () -> "no amplifier " + at);
            int settled = permanent * (100 + DAMAGE_PERCENT[bound]) / 100;
            assertTrue(amplifier.family() == null, "the amplifier has a family " + at);
            assertEquals(0, amplifier.points(), "it lent points " + at);
            assertEquals(DAMAGE_PERCENT[bound], amplifier.damagePercent(), at);
            assertEquals(TIERS[bound], HardshipStrength.getTier(player), "the tier " + at);
            assertEquals(permanent, StrengthService.getStrengthPoints(player), at);
            assertEquals(capacity, StrengthService.getCapacity(player), at);
            assertEquals(settled, StrengthService.getSettledPoints(player), at);
            StrengthSnapshot snapshot = StrengthService.snapshot(player);
            assertEquals(Math.max(0, settled - capacity), snapshot.overloadPoints(snapshot.settledPoints()), at);
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aBeastPhantomBodyHitsHarderByTheSameTiers(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        assertTrue(PathStrengthService.grant(player, BeastStrength.BEAR), "the bear was refused");
        start(player);
        int capacity = StrengthService.getCapacity(player);
        int[] settled = { 44, 48, 52, 56, 60, 60 };

        for (int bound = 0; bound < BOUNDS.length; bound++) {
            player.setHealth(player.getMaxHealth() * BOUNDS[bound]);
            String at = "at " + BOUNDS[bound];
            StrengthAmplifier amplifier = assertNotNull(amplifier(player), () -> "no amplifier " + at);
            assertEquals(0, amplifier.points(), "it lent points " + at);
            assertEquals(DAMAGE_PERCENT[bound], amplifier.damagePercent(), at);
            assertEquals(TIERS[bound], HardshipStrength.getTier(player), "the tier " + at);
            assertEquals(40, StrengthService.getStrengthPoints(player), at);
            assertEquals(capacity, StrengthService.getCapacity(player), at);
            assertEquals(settled[bound], StrengthService.getSettledPoints(player), at);
            StrengthSnapshot snapshot = StrengthService.snapshot(player);
            assertEquals(Math.max(0, settled[bound] - capacity), snapshot.overloadPoints(snapshot.settledPoints()), at);
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theTierJoinsTheCritAndTheChargeInOneSettlement(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        for (BeastStrength beast : List.of(BeastStrength.BEAR, BeastStrength.TIGER, BeastStrength.WHITE_BOAR,
                BeastStrength.BLACK_BOAR)) {
            assertTrue(PathStrengthService.grant(player, beast), beast + " was refused");
        }
        start(player);
        player.setHealth(player.getMaxHealth() * 0.45F);

        StrengthSnapshot snapshot = StrengthService.snapshot(player);
        assertEquals(152, snapshot.totalPoints());
        assertEquals(1.3D, snapshot.damageFactor(), DELTA);
        assertEquals(197, StrengthService.getSettledPoints(player), "152 x 1.3 = 197.6");
        assertEquals(842, snapshot.settle(BeastStrength.TIGER.getPoints(), 3.0D), "(40 + 64 x 2 + 48) x 1.3 x 3");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aBodyThatLostItsBranchHitsNoHarder(GameTestHelper helper) {
        ServerPlayer player = human(helper);
        start(player);
        player.setHealth(player.getMaxHealth() * 0.2F);
        assertEquals(40, assertNotNull(amplifier(player), () -> "no amplifier at tier four").damagePercent());

        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.JUN, 0), "the jun stayed");
        assertSame(StrengthPathBranch.NORMAL, PathStrengthService.getHeldBranch(player));
        assertTrue(HardshipStrength.isActive(player), "the window closed before its recheck");
        assertTrue(amplifier(player) == null, "a body with no branch still hit harder");
        assertEquals(0, HardshipStrength.getTier(player), "a body with no branch kept its tier");
        assertEquals(1.0D, StrengthService.snapshot(player).damageFactor(), DELTA);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theTierIsZeroOffTheStateOrAtThreeQuarters(GameTestHelper helper) {
        ServerPlayer player = human(helper);
        float max = player.getMaxHealth();
        player.setHealth(max * 0.2F);
        assertEquals(0, HardshipStrength.getTier(player), "a body with the state off had a tier");

        start(player);
        player.setHealth(max * 0.2F);
        assertEquals(4, HardshipStrength.getTier(player), "20% health under the state is not tier four");
        player.setHealth(max * 0.75F);
        assertEquals(0, HardshipStrength.getTier(player), "75% health had a tier");
        player.setHealth(max);
        assertEquals(0, HardshipStrength.getTier(player), "full health had a tier");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theHarderPunchPastTheCapacityRecoils(GameTestHelper helper) {
        ServerPlayer player = fighter(helper, "gzr-hardship-recoil-gametest");
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.TEN_JIN, 6), "the ten jin was refused");
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.JIN, 3), "the jin were refused");
        float max = player.getMaxHealth();
        player.setHealth(max);
        strike(helper, player, new BlockPos(2, 1, 2));
        assertEquals(max, player.getHealth(), DELTA);

        start(player);
        assertEquals(69, StrengthService.getSettledPoints(player), "63 x 1.1");
        strike(helper, player, new BlockPos(6, 1, 2));
        assertEquals(max * 0.7F, player.getHealth(), DELTA);

        player.setHealth(max * 0.5F);
        assertEquals(75, StrengthService.getSettledPoints(player), "63 x 1.2");
        strike(helper, player, new BlockPos(2, 1, 6));
        assertEquals(max * 0.5F - 3.0F / 72.0F * max * BodyOverload.RECOIL_RATIO, player.getHealth(), DELTA);
        ComboRound.clear(player);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aHandUseOfHardshipIsRefusedAndPaysNothing(GameTestHelper helper) {
        ServerPlayer player = human(helper);
        ItemStack gu = hold(player, ModItems.HARDSHIP_STRENGTH_GU_4.get(), HUNGER);
        long essence = ApertureEssenceService.getSpendable(player);
        player.setHealth(player.getMaxHealth() * 0.5F);

        GameTestGu.click(helper, player, gu);

        assertFalse(HardshipStrength.isActive(player), "a hand use started the state");
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "a refused hand use paid essence");
        assertEquals(0, used(gu), "a refused hand use paid hunger");
        assertEquals(0, GameTestGu.cooldownLeft(player, gu), "a refused hand use took a cooldown");
        assertEquals(GuAmplify.NONE, GameTestGu.row(gu).getAmplify(), "it can still be amplified");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theAutoStartTakesSixtySecondsOfCooldown(GameTestHelper helper) {
        ServerPlayer player = human(helper);
        ItemStack gu = inSlot(player, BAG_SLOT, ModItems.HARDSHIP_STRENGTH_GU_4.get(), HUNGER);
        long essence = ApertureEssenceService.getSpendable(player);
        player.setHealth(player.getMaxHealth() * 0.5F);

        GuHeartbeat.tickPassive(player);

        assertTrue(HardshipStrength.isActive(player), "it did not start");
        assertEquals(60 * Ticks.SECOND, GameTestGu.cooldownLeft(player, gu), "the cooldown is not 60 seconds");
        assertTrue(player.getCooldowns().isOnCooldown(gu.getItem()), "the start left no vanilla cooldown");

        PathEffectService.removeType(player, ModPathEffectTypes.HARDSHIP_STRENGTH);
        GuHeartbeat.tickPassive(player);

        assertFalse(HardshipStrength.isActive(player), "a cooling Gu started again");
        assertEquals(essence - ESSENCE, ApertureEssenceService.getSpendable(player), "a cooling Gu billed again");
        assertEquals(1, used(gu), "a cooling Gu billed hunger again");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void dyingEndsTheStateAndItsAmplifierAtOnce(GameTestHelper helper) {
        ServerPlayer player = human(helper);
        start(player);
        player.setHealth(player.getMaxHealth() * 0.5F);
        assertNotNull(amplifier(player), () -> "the running state lent no amplifier");

        player.setHealth(0.0F);
        HardshipStrengthForm.tick(player);

        boolean ended = !HardshipStrength.isActive(player);
        boolean lent = amplifier(player) != null;
        player.setHealth(player.getMaxHealth());
        assertTrue(ended, "the state outlived its holder");
        assertFalse(lent, "the amplifier outlived its holder");
        assertFalse(player.hasEffect(ModEffects.HARDSHIP_STRENGTH_GU), "the icon outlived its holder");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWoundAcrossTiersMovesTheAttackAtOnce(GameTestHelper helper) {
        ServerPlayer player = fighter(helper, "gzr-hardship-wound-gametest");
        double base = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.JUN, 2), "the jun was refused");
        assertEquals(base + 7.5D, player.getAttributeValue(Attributes.ATTACK_DAMAGE), DELTA);
        start(player);
        float max = player.getMaxHealth();

        assertTrue(player.hurt(player.damageSources().magic(), max * 0.15F), "the wound did not land");
        assertEquals(max * 0.55F, player.getHealth(), DELTA);
        assertEquals(72, StrengthService.getSettledPoints(player), "60 x 1.2");
        assertEquals(base + 9.0D, player.getAttributeValue(Attributes.ATTACK_DAMAGE), DELTA);

        player.invulnerableTime = 0;
        assertTrue(player.hurt(player.damageSources().magic(), max * 0.3F), "the second wound did not land");
        assertEquals(max * 0.25F, player.getHealth(), DELTA);
        assertEquals(84, StrengthService.getSettledPoints(player), "60 x 1.4");
        assertEquals(base + 10.5D, player.getAttributeValue(Attributes.ATTACK_DAMAGE), DELTA);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aHealAcrossTiersMovesTheAttackByTheEndOfTheTick(GameTestHelper helper) {
        ServerPlayer player = fighter(helper, "gzr-hardship-heal-gametest");
        double base = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.JUN, 2), "the jun was refused");
        start(player);
        float max = player.getMaxHealth();
        assertTrue(player.hurt(player.damageSources().magic(), max * 0.45F), "the wound did not land");
        assertEquals(max * 0.25F, player.getHealth(), DELTA);
        assertEquals(base + 10.5D, player.getAttributeValue(Attributes.ATTACK_DAMAGE), DELTA);

        player.heal(max * 0.25F);
        assertEquals(max * 0.5F, player.getHealth(), DELTA);
        helper.runAfterDelay(SETTLE_TICKS, () -> {
            assertEquals(base + 9.0D, player.getAttributeValue(Attributes.ATTACK_DAMAGE), DELTA);

            player.heal(max * 0.3F);
            assertEquals(max * 0.8F, player.getHealth(), DELTA);
            helper.runAfterDelay(SETTLE_TICKS, () -> {
                assertTrue(HardshipStrength.isActive(player), "the heal closed the window");
                assertTrue(amplifier(player) == null, "a healed body still hit harder");
                assertEquals(base + 7.5D, player.getAttributeValue(Attributes.ATTACK_DAMAGE), DELTA);
                helper.succeed();
            });
        });
    }

    private static ServerPlayer fighter(GameTestHelper helper, String name) {
        return GameTestGu.awakened(GameTestPlayers.survival(helper, name).pastSpawnInvulnerability().onGround(),
                Rank.FIVE);
    }

    private static void strike(GameTestHelper helper, ServerPlayer player, BlockPos at) {
        ComboRound.beginStrike(player, false);
        Pig pig = helper.spawnWithNoFreeWill(EntityType.PIG, at);
        assertTrue(Punches.land(player, pig, 1.0F), "the punch did no damage");
    }

    private static void start(ServerPlayer player) {
        inSlot(player, BAG_SLOT, ModItems.HARDSHIP_STRENGTH_GU_4.get(), HUNGER);
        player.setHealth(player.getMaxHealth() * 0.7F);
        GuHeartbeat.tickPassive(player);
        assertTrue(HardshipStrength.isActive(player), "it did not start");
    }

    /** 问苦力形态的被动启动条件，蛊随身（不看真元、冷却与养蛊）。 */
    private static boolean canStart(ServerPlayer player) {
        ItemStack gu = GameTestGu.refined(ModItems.HARDSHIP_STRENGTH_GU_4.get());
        return GameTestGu.formOf(gu.getItem(), HardshipStrengthForm.class)
                .canStartPassive(GameTestGu.passiveContext(player, gu));
    }

    private static StrengthAmplifier amplifier(ServerPlayer player) {
        List<StrengthAmplifier> amplifiers = StrengthService.getAmplifiers(player);
        for (StrengthAmplifier amplifier : amplifiers) {
            if (amplifier.source().equals(ModPathEffectTypes.HARDSHIP_STRENGTH.getId())) return amplifier;
        }
        return null;
    }

    private static ServerPlayer human(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.JUN, 2), "the jun was refused");
        return player;
    }

    private static ServerPlayer awakened(GameTestHelper helper) {
        return GameTestGu.awakened(
                GameTestPlayers.survival(helper, "gzr-hardship-strength-gametest").onGround(), Rank.FIVE);
    }
}
