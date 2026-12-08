package net.alex.guzhenren.gametest;

import java.util.List;
import java.util.function.Supplier;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.effect.timed.BruteForceLonghornBeetleGuEffect;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.ShieldData;
import net.alex.guzhenren.gameplay.body.ShieldLayer;
import net.alex.guzhenren.gameplay.body.ShieldService;
import net.alex.guzhenren.gameplay.body.ShieldType;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.clock.TimeFlow;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.PathService;
import net.alex.guzhenren.gameplay.path.strength.AttackDamageService;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthData;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.strength.StoreStrength;
import net.alex.guzhenren.gameplay.path.strength.StrengthService;
import net.alex.guzhenren.gameplay.path.timed.TimedBuff;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gu.form.CastContext;
import net.alex.guzhenren.item.gu.form.shared.EffectStamp;
import net.alex.guzhenren.item.gu.form.shared.TimedEffects;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.stack.AmplifyCharge;
import net.alex.guzhenren.lifecycle.Heartbeat;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.click;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 在线玩家限时蛊肉体效果测试。增益、玉皮、天蓬护盾、生机叶、更蛊形态：催动铺点，结束收回；效果是状态真相，喝奶不清；
 * 效果仍在时再催取较晚到期、不累加也不加点；层数叠加，高档替换低档，移除效果即结束状态。
 * <ul>
 *   <li>时长与冷却按蛊虫行声明逐行核对：限时类时长为阶梯 {@code 15 × (r+1)} 秒（天蓬、玉皮、白玉 ×2，自动类 ÷3），
 *       小光、僵尸类、酒虫、更蛊、念头蛊、生机叶不进阶梯；限时类冷却等于时长，自力更生蛊与苦力蛊冷却 60 秒，小光、酒虫
 *       与僵尸类 1 秒，一次性蛊输入保护 5 刻。</li>
 *   <li>功倍蛊[Amplify Effect Gu]修饰按目标的功倍标记分流：限时类与生机叶乘时长而不乘点数或每跳治疗量，天蓬乘护盾点
 *       而不乘时长；其律道点只并入效果一次。</li>
 *   <li>天蓬护盾每层独立，流派效果只一条：任一层在即留、到期跟最晚一层、末层没了才移除，水道道痕每层各一份。更蛊同种
 *       至多 2 层（两更 ×2 / ×4，三更 ×3 / ×9），满层再催只取较晚到期；另一种在身时拒绝且不扣蛊，到期后放行；倍率从不
 *       相加。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TimedEffectGameTests {
    private TimedEffectGameTests() {}

    private static final int ALL_OUT_TIER = 4;

    @GameTest(template = "empty9x9x9")
    public static void aBuffGuLaysItsPointsAndProjectsItsIcon(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack boar = hold(player, InteractionHand.MAIN_HAND, ModItems.FLOWER_BOAR_GU_1.get(), 12);

        click(helper, player, boar);

        PathEffect<TimedBuff> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.BUFF,
                Guzhenren.id("flower_boar_gu_1")), () -> "no buff effect");
        assertEquals(PathMarks.ofPoints(48L), effect.getMarks(GuPath.STRENGTH));
        assertEquals(30L * Ticks.SECOND, effect.getTicksLeft(player.level().getGameTime()));
        assertEquals(PathMarks.ofPoints(48L), PathService.getMarks(player, GuPath.STRENGTH));
        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "the icon was not projected");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theBeetleGivesOneOxsStrengthForThirtySeconds(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack beetle = hold(player, InteractionHand.MAIN_HAND, ModItems.BRUTE_FORCE_LONGHORN_BEETLE_GU_1.get(), 12);

        click(helper, player, beetle);

        MobEffectInstance ox = assertNotNull(player.getEffect(ModEffects.BRUTE_FORCE_LONGHORN_BEETLE_GU),
                () -> "the icon was not projected");
        assertEquals(30L * Ticks.SECOND, ox.getDuration());
        assertEquals(BruteForceLonghornBeetleGuEffect.POINTS, StrengthService.getStrengthPoints(player));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        assertEquals(BruteForceLonghornBeetleGuEffect.POINTS, StrengthService.getSettledPoints(player),
                "the timed ox was not settled in full");
        assertEquals(BruteForceLonghornBeetleGuEffect.POINTS * PathStrengthData.ATTACK_PER_POINT,
                AttackDamageService.getBonus(player));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void noBeastBuffLeavesWeaknessWhenItRunsOut(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        for (Holder<MobEffect> buff : List.<Holder<MobEffect>>of(ModEffects.FLOWER_BOAR_GU,
                ModEffects.BRUTE_FORCE_LONGHORN_BEETLE_GU)) {
            player.removeAllEffects();
            MobEffectInstance instance = new MobEffectInstance(buff, 2);
            while (instance.tick(player, () -> {})) {
                assertFalse(player.hasEffect(MobEffects.WEAKNESS), buff.getRegisteredName() + " left weakness");
            }
            assertFalse(player.hasEffect(MobEffects.WEAKNESS), buff.getRegisteredName() + " left weakness");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void milkCuresNoneOfTheModsEffectsAndStillCuresVanillaOnes(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        GameTestGu.grantBuff(player, ModItems.FLOWER_BOAR_GU_1.get(), ModEffects.FLOWER_BOAR_GU, 0, 600L);
        player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 600));

        player.removeEffectsCuredBy(EffectCures.MILK);

        assertTrue(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "milk cured a projected buff");
        assertFalse(player.hasEffect(MobEffects.MOVEMENT_SPEED), "milk spared a vanilla effect");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void whenABuffRunsOutItsEffectAndPointsGoTogether(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        GameTestGu.grantBuff(player, ModItems.FLOWER_BOAR_GU_1.get(), ModEffects.FLOWER_BOAR_GU, 0, 20L);
        PathEffectService.update(player, ModPathEffectTypes.BUFF, Guzhenren.id("flower_boar_gu_1"),
                effect -> effect.withEndTick(player.level().getGameTime()));

        PathEffectService.tick(player);

        assertNull(PathEffectService.find(player, ModPathEffectTypes.BUFF));
        assertEquals(PathMarks.NONE, PathService.getMarks(player, GuPath.STRENGTH));
        assertFalse(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "the icon outlived the effect");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void milkCannotClearABuffTheHeartbeatPutsItBack(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        GameTestGu.grantBuff(player, ModItems.CHARGING_CRASH_GU_4.get(),
                ModEffects.CHARGING_CRASH_GU, 3, 600L);

        player.removeAllEffects();
        assertFalse(player.hasEffect(ModEffects.CHARGING_CRASH_GU));
        player.tickCount = Heartbeat.HEARTBEAT_TICKS;
        Heartbeat.beat(player);

        MobEffectInstance icon = assertNotNull(player.getEffect(ModEffects.CHARGING_CRASH_GU), () -> "not put back");
        assertEquals(3L, icon.getAmplifier());
        assertNotNull(PathEffectService.find(player, ModPathEffectTypes.BUFF), () -> "the effect went with the milk");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void usingABuffAgainLengthensItAndAddsNoPoints(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        Item boar = ModItems.FLOWER_BOAR_GU_1.get();
        GameTestGu.grantBuff(player, boar, ModEffects.FLOWER_BOAR_GU, 0, 200L);
        GameTestGu.grantBuff(player, boar, ModEffects.FLOWER_BOAR_GU, 0, 900L);

        PathEffect<TimedBuff> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.BUFF,
                Guzhenren.id("flower_boar_gu_1")), () -> "no buff effect");
        assertEquals(900L, effect.getTicksLeft(player.level().getGameTime()));
        assertEquals(PathMarks.ofPoints(48L), effect.getMarks(GuPath.STRENGTH));
        assertEquals(1L, PathEffectService.getEffects(player).size());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aHigherCrashGuTakesTheLowerOnesEffectAndPoints(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        GameTestGu.grantBuff(player, ModItems.CHARGING_CRASH_GU_4.get(),
                ModEffects.CHARGING_CRASH_GU, 3, 600L);
        GameTestGu.grantBuff(player, ModItems.CHARGING_CRASH_GU_5.get(),
                ModEffects.CHARGING_CRASH_GU, 4, 600L);

        assertEquals(1L, PathEffectService.getEffects(player).size());
        PathEffect<TimedBuff> effect = PathEffectService.getEffects(player).stream().map(e -> {
            @SuppressWarnings("unchecked") PathEffect<TimedBuff> buff = (PathEffect<TimedBuff>) e;
            return buff;
        }).findFirst().orElseThrow();
        assertEquals(Guzhenren.id("charging_crash_gu_5"), effect.source());
        assertEquals(PathMarks.ofPoints(3_072L), PathService.getMarks(player, GuPath.STRENGTH));
        assertEquals(4L, player.getEffect(ModEffects.CHARGING_CRASH_GU).getAmplifier());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWatchFormStacksOneLayerOfPointsPerUseUpToItsLimit(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack watch = new ItemStack(ModItems.SECOND_WATCH_GU_4.get());

        for (int use = 1; use <= 3; use++) {
            TimedEffects.grantWatch(GameTestGu.context(player, watch), ModEffects.SECOND_WATCH_GU, 600L);
            long layers = Math.min(use, 2);
            PathEffect<?> effect = PathEffectService.getEffects(player).getFirst();
            assertEquals(layers, effect.layers());
            assertEquals(PathMarks.ofPoints(768L * layers), PathService.getMarks(player, GuPath.TIME));
            assertEquals(layers - 1L, player.getEffect(ModEffects.SECOND_WATCH_GU).getAmplifier());
            assertEquals(layers == 1L ? 2L : 4L, TimeFlow.getSelfRate(player),
                    "use " + use + " runs at the wrong rate");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWatchFormRecastNeverShortensAnAmplifiedRun(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack watch = new ItemStack(ModItems.SECOND_WATCH_GU_4.get());
        TimedEffects.grantWatch(GameTestGu.context(player, watch), ModEffects.SECOND_WATCH_GU, 3_000L);
        TimedEffects.grantWatch(GameTestGu.context(player, watch), ModEffects.SECOND_WATCH_GU, 600L);

        PathEffect<?> effect = PathEffectService.getEffects(player).getFirst();
        assertEquals(2L, effect.layers());
        assertEquals(3_000L, effect.getTicksLeft(player.level().getGameTime()));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aTotemClearsOnlyTheIconsAndTheRulesStillRead(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        PathStrengthService.grant(player, BeastStrength.WHITE_BOAR);
        TimedEffects.grantWatch(cast(player, ModItems.SECOND_WATCH_GU_4.get()), ModEffects.SECOND_WATCH_GU, 600L);
        GameTestBuffs.allOut(player, ALL_OUT_TIER, 600);
        GameTestGu.grantBuff(player, ModItems.STORE_STRENGTH_GU_3.get(), ModEffects.STORE_STRENGTH_GU, 0, 600L);
        assertEquals(2, TimeFlow.getSelfRate(player));

        player.removeEffectsCuredBy(EffectCures.PROTECTED_BY_TOTEM);

        assertFalse(player.hasEffect(ModEffects.SECOND_WATCH_GU), "the totem spared the icon");
        assertEquals(2, TimeFlow.getSelfRate(player), "the totem slowed the time flow");
        assertEquals(ALL_OUT_TIER, StrengthService.getAllOutTier(player), "the totem dropped the All-Out tier");
        assertTrue(StoreStrength.hasBuff(player), "the totem dropped the charge buff");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anIconAloneGrantsNoRule(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(
                GameTestPlayers.survival(helper, "gzr-timed-icon-gametest").onGround(), Rank.FIVE);
        PathStrengthService.grant(player, BeastStrength.WHITE_BOAR);
        player.addEffect(ModEffects.instance(ModEffects.SECOND_WATCH_GU, 600, 1));
        player.addEffect(ModEffects.instance(ModEffects.ALL_OUT_EFFORT_GU, 600, ALL_OUT_TIER));
        player.addEffect(ModEffects.instance(ModEffects.STORE_STRENGTH_GU, 600));

        assertEquals(TimeFlow.NORMAL_RATE, TimeFlow.getSelfRate(player), "an icon sped the time flow");
        assertEquals(StrengthService.NO_ALL_OUT, StrengthService.getAllOutTier(player), "an icon read as All-Out");
        assertFalse(StoreStrength.hasBuff(player), "an icon read as a charge buff");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aRunOutEffectStopsRulingBeforeTheHeartbeatSweepsIt(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(
                GameTestPlayers.survival(helper, "gzr-timed-run-out-gametest").onGround(), Rank.FIVE);
        PathStrengthService.grant(player, BeastStrength.WHITE_BOAR);
        GameTestBuffs.allOut(player, ALL_OUT_TIER, 0);
        TimedEffects.grantWatch(cast(player, ModItems.SECOND_WATCH_GU_4.get()), ModEffects.SECOND_WATCH_GU, 0L);

        assertNotNull(PathEffectService.find(player, ModPathEffectTypes.BUFF), () -> "the buff was swept already");
        assertNotNull(PathEffectService.find(player, ModPathEffectTypes.WATCH_RATE),
                () -> "the watch was swept already");
        assertEquals(StrengthService.NO_ALL_OUT, StrengthService.getAllOutTier(player),
                "a run-out All-Out kept its tier");
        assertEquals(TimeFlow.NORMAL_RATE, TimeFlow.getSelfRate(player), "a run-out watch kept its rate");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aJadeSkinCarriesEarthPointsAndWhiteJadeReplacesThem(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack jade = hold(player, InteractionHand.MAIN_HAND, ModItems.JADE_SKIN_GU_1.get(), 12);

        click(helper, player, jade);

        PathEffect<?> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.TIMED_SKIN),
                () -> "no skin effect");
        assertEquals(Guzhenren.id("jade_skin_gu_1"), effect.source());
        assertEquals(PathMarks.ofPoints(12L), PathService.getMarks(player, GuPath.EARTH));

        BodyService.wearSkin(player, Skin.WHITE_JADE_SKIN, 90 * Ticks.SECOND);

        assertEquals(1L, PathEffectService.getEffects(player).size());
        assertEquals(Guzhenren.id("white_jade_gu_2"),
                PathEffectService.find(player, ModPathEffectTypes.TIMED_SKIN).source());
        assertEquals(PathMarks.ofPoints(48L), PathService.getMarks(player, GuPath.EARTH));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSkinThatIsShedTakesItsEffectAndTheOtherWayAround(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        BodyService.wearSkin(player, Skin.JADE_SKIN, 600);
        assertNotNull(PathEffectService.find(player, ModPathEffectTypes.TIMED_SKIN), () -> "no skin effect");

        BodyService.shedSkin(player);
        assertNull(PathEffectService.find(player, ModPathEffectTypes.TIMED_SKIN));
        assertEquals(PathMarks.NONE, PathService.getMarks(player, GuPath.EARTH));

        BodyService.wearSkin(player, Skin.JADE_SKIN, 600);
        PathEffectService.removeType(player, ModPathEffectTypes.TIMED_SKIN);
        assertEquals(Skin.NATIVE, BodyService.getSkin(player));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theMugwortShieldCarriesWaterPointsUntilItIsSpentOrRunsOut(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack mugwort = hold(player, InteractionHand.MAIN_HAND, ModItems.HEAVENLY_MUGWORT_GU_3.get(), 12);

        click(helper, player, mugwort);

        PathEffect<?> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.MUGWORT_SHIELD),
                () -> "no shield effect");
        assertEquals(PathMarks.ofPoints(192L), effect.getMarks(GuPath.WATER));
        assertEquals(120L * Ticks.SECOND, effect.getTicksLeft(player.level().getGameTime()));

        ShieldService.guard(player, new DamageContainer(player.damageSources().generic(), 1_000.0F));
        assertNull(PathEffectService.find(player, ModPathEffectTypes.MUGWORT_SHIELD));
        assertEquals(PathMarks.NONE, PathService.getMarks(player, GuPath.WATER));

        ShieldService.raise(player, ShieldType.HEAVENLY_MUGWORT, 16.0F, 600);
        PathEffectService.removeType(player, ModPathEffectTypes.MUGWORT_SHIELD);
        assertFalse(ShieldService.isUp(player), "the shield outlived its effect");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theMugwortEffectStaysWhileAnyLayerIsUpAndEndsWithTheLatest(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        long now = player.level().getGameTime();
        ShieldService.raise(player, ShieldType.HEAVENLY_MUGWORT, 30.0F, 30 * Ticks.SECOND);
        ShieldService.raise(player, ShieldType.HEAVENLY_MUGWORT, 20.0F, 60 * Ticks.SECOND);
        ShieldService.raise(player, ShieldType.HEAVENLY_MUGWORT, 10.0F, 120 * Ticks.SECOND);

        PathEffect<?> three = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.MUGWORT_SHIELD),
                () -> "no shield effect");
        assertEquals(now + 120L * Ticks.SECOND, three.endTick(), "the effect does not end with the latest layer");
        assertEquals(3, three.layers(), "the effect does not count the shield layers");
        assertEquals(PathMarks.ofPoints(576L), PathService.getMarks(player, GuPath.WATER),
                "each layer does not carry its own water marks");
        assertEquals(1L, PathEffectService.getEffects(player).size(), "each layer laid its own effect");

        player.invulnerableTime = 0;
        ShieldService.guard(player, new DamageContainer(player.damageSources().generic(), 10.0F));
        PathEffect<?> two = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.MUGWORT_SHIELD),
                () -> "the effect went with the newest layer");
        assertEquals(now + 60L * Ticks.SECOND, two.endTick(), "the effect kept the broken layer's end");
        assertEquals(PathMarks.ofPoints(384L), PathService.getMarks(player, GuPath.WATER),
                "the broken layer kept its water marks");

        List<ShieldLayer> layers = ShieldService.get(player).layers();
        ShieldLayer oldest = layers.getLast();
        PlayerData.get(player).setShield(new ShieldData(List.of(layers.getFirst(),
                new ShieldLayer(oldest.type(), oldest.points(), oldest.max(), now))));
        ShieldService.tickShield(player);
        PathEffect<?> one = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.MUGWORT_SHIELD),
                () -> "the effect went with the oldest layer");
        assertEquals(now + 60L * Ticks.SECOND, one.endTick(), "the oldest layer's end moved the effect");
        assertEquals(1, one.layers(), "the run-out layer still counts");
        assertEquals(PathMarks.ofPoints(192L), PathService.getMarks(player, GuPath.WATER),
                "the run-out layer kept its water marks");

        player.invulnerableTime = 0;
        ShieldService.guard(player, new DamageContainer(player.damageSources().generic(), 1_000.0F));
        assertNull(PathEffectService.find(player, ModPathEffectTypes.MUGWORT_SHIELD),
                "the effect outlived the last layer");
        assertEquals(PathMarks.NONE, PathService.getMarks(player, GuPath.WATER));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aVitalityLeafCarriesWoodPointsForItsDuration(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack leaf = new ItemStack(ModItems.VITALITY_LEAF_GU_1.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, leaf);

        click(helper, player, leaf);

        PathEffect<?> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.VITALITY_LEAF),
                () -> "no leaf effect");
        assertEquals(PathMarks.ofPoints(12L), effect.getMarks(GuPath.WOOD));
        assertEquals(32L * Ticks.SECOND, effect.getTicksLeft(player.level().getGameTime()));
        assertEquals(1.0D, getHeal(effect));
        assertTrue(player.hasEffect(ModEffects.VITALITY_LEAF_GU), "the icon was not projected");
        assertTrue(TimedEffects.hasLeaf(player), "the leaf effect is not read as worn");
        Refusal second = assertNotNull(GameTestGu.checkForm(player, new ItemStack(ModItems.VITALITY_LEAF_GU_1.get())),
                () -> "the gate would let a second leaf in");
        assertEquals(Refusal.EFFECT_ACTIVE, second.key());
        helper.succeed();
    }

    //region the clicks [催动]
    @GameTest(template = "empty9x9x9")
    public static void aTimedGuTakesItsDurationAsItsItemCooldown(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack boar = hold(player, InteractionHand.MAIN_HAND, ModItems.FLOWER_BOAR_GU_1.get());

        click(helper, player, boar);

        assertEquals(30 * Ticks.SECOND, GameTestGu.cooldownLeft(player, boar), "the cooldown is not the duration");
        assertTrue(player.getCooldowns().isOnCooldown(boar.getItem()), "no item cooldown after the use");
        assertEquals(1, GameTestGu.used(boar));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aRecastTakesTheLaterEndAndNeverStacks(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        Item gu = ModItems.FLOWER_BOAR_GU_1.get();
        ItemStack boar = hold(player, InteractionHand.MAIN_HAND, gu);
        GameTestGu.grantBuff(player, gu, ModEffects.FLOWER_BOAR_GU, 0, 900L);

        click(helper, player, boar);

        assertEquals(900L, buffTicksLeft(player, gu), "a longer run was cut short or stacked");
        assertEquals(PathMarks.ofPoints(48L), PathService.getMarks(player, GuPath.STRENGTH), "a recast added points");

        GameTestGu.clearCooldown(player, boar);
        GameTestBuffs.end(player, ModEffects.FLOWER_BOAR_GU);
        GameTestGu.grantBuff(player, gu, ModEffects.FLOWER_BOAR_GU, 0, 200L);
        click(helper, player, boar);

        assertEquals(30L * Ticks.SECOND, buffTicksLeft(player, gu), "a shorter run was not renewed to the full time");
        assertEquals(1L, PathEffectService.getEffects(player).size());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWatchGuLastsFiveMinutesAndTakesOnlyTheShortCooldown(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack watch = new ItemStack(ModItems.SECOND_WATCH_GU_4.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, watch);

        click(helper, player, watch);

        PathEffect<?> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.WATCH_RATE),
                () -> "no watch effect");
        assertEquals(5L * Ticks.MINUTE, effect.getTicksLeft(player.level().getGameTime()));
        assertTrue(watch.isEmpty(), "a one-shot Gu outlived its use");
        Item item = ModItems.SECOND_WATCH_GU_4.get();
        assertTrue(player.getCooldowns().isOnCooldown(item), "no one-shot cooldown");
        // 冷却在生效之后写入，刚挂上的两更（×2）已把一次性蛊的 10 刻缩成 5 刻
        int cooldown = 5;
        for (int tick = 1; tick < cooldown; tick++) {
            player.getCooldowns().tick();
            assertTrue(player.getCooldowns().isOnCooldown(item), "the one-shot cooldown ended before its last tick");
        }
        player.getCooldowns().tick();
        assertFalse(player.getCooldowns().isOnCooldown(item), "the one-shot cooldown outlived its last tick");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWatchGuStacksLayersUpToItsCapThenOnlyLengthens(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack second = new ItemStack(ModItems.SECOND_WATCH_GU_4.get());
        PathMarks layer = assertNotNull(EffectStamp.of(second.getItem()).paths().get(GuPath.TIME),
                () -> "the second watch carries no time marks");
        long now = player.level().getGameTime();

        TimedEffects.grantWatch(GameTestGu.context(player, second), ModEffects.SECOND_WATCH_GU, 5L * Ticks.MINUTE);
        PathEffect<?> one = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.WATCH_RATE),
                () -> "no watch effect");
        assertEquals(1, one.layers());
        assertEquals(layer, one.getMarks(GuPath.TIME));

        TimedEffects.grantWatch(GameTestGu.context(player, second), ModEffects.SECOND_WATCH_GU, 10L * Ticks.MINUTE);
        PathEffect<?> two = PathEffectService.find(player, ModPathEffectTypes.WATCH_RATE);
        assertEquals(2, two.layers(), "the second use did not add a layer");
        assertEquals(layer.add(layer), two.getMarks(GuPath.TIME));
        assertEquals(now + 10L * Ticks.MINUTE, two.endTick(), "a stacked use kept the earlier end");

        TimedEffects.grantWatch(GameTestGu.context(player, second), ModEffects.SECOND_WATCH_GU, Ticks.MINUTE);
        PathEffect<?> capped = PathEffectService.find(player, ModPathEffectTypes.WATCH_RATE);
        assertEquals(2, capped.layers(), "the second watch stacked past its two layers");
        assertEquals(layer.add(layer), capped.getMarks(GuPath.TIME), "a capped use added marks");
        assertEquals(now + 10L * Ticks.MINUTE, capped.endTick(), "a shorter use cut the running watch short");
        assertEquals(1L, PathEffectService.getEffects(player).size(), "a stacked watch laid a second effect");

        TimedEffects.grantWatch(GameTestGu.context(player, second), ModEffects.SECOND_WATCH_GU, 15L * Ticks.MINUTE);
        PathEffect<?> renewed = PathEffectService.find(player, ModPathEffectTypes.WATCH_RATE);
        assertEquals(2, renewed.layers(), "a capped use stacked a third layer");
        assertEquals(now + 15L * Ticks.MINUTE, renewed.endTick(), "a longer capped use kept the earlier end");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theThirdWatchStacksTwoLayersForNinefoldTime(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack third = new ItemStack(ModItems.THIRD_WATCH_GU_5.get());

        TimedEffects.grantWatch(GameTestGu.context(player, third), ModEffects.THIRD_WATCH_GU, 5L * Ticks.MINUTE);
        assertEquals(3L, TimeFlow.getSelfRate(player), "one third-watch layer is not ×3");
        TimedEffects.grantWatch(GameTestGu.context(player, third), ModEffects.THIRD_WATCH_GU, 5L * Ticks.MINUTE);
        assertEquals(9L, TimeFlow.getSelfRate(player), "two third-watch layers are not ×9");
        for (int use = 0; use < 2; use++) {
            TimedEffects.grantWatch(GameTestGu.context(player, third), ModEffects.THIRD_WATCH_GU, 5L * Ticks.MINUTE);
        }

        PathEffect<?> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.WATCH_RATE),
                () -> "no watch effect");
        assertEquals(2, effect.layers(), "the third watch is capped at two layers");
        assertEquals(9L, TimeFlow.getSelfRate(player), "a capped third watch left ×9");
        assertEquals(1L, player.getEffect(ModEffects.THIRD_WATCH_GU).getAmplifier());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWatchIsRefusedWhileTheOtherKindIsOnAndKeepsItsGu(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        TimedEffects.grantWatch(cast(player, ModItems.SECOND_WATCH_GU_4.get()), ModEffects.SECOND_WATCH_GU,
                5L * Ticks.MINUTE);
        ItemStack third = hold(player, InteractionHand.MAIN_HAND, ModItems.THIRD_WATCH_GU_5.get());

        Refusal refused = assertNotNull(GameTestGu.checkForm(player, third),
                () -> "the third watch was let in beside the second");
        assertEquals(Refusal.CONFLICTING_EFFECT, refused.key());
        click(helper, player, third);
        assertEquals(1L, third.getCount(), "a refused third watch was used up");
        assertNull(PathEffectService.find(player, ModPathEffectTypes.WATCH_RATE, Guzhenren.id("third_watch_gu_5")));
        assertEquals(2L, TimeFlow.getSelfRate(player), "the refused third watch changed the rate");

        long now = player.level().getGameTime();
        PathEffectService.update(player, ModPathEffectTypes.WATCH_RATE, Guzhenren.id("second_watch_gu_4"),
                effect -> effect.withEndTick(now));
        assertNull(GameTestGu.checkForm(player, third), "the third watch was refused after the second ran out");
        click(helper, player, third);
        assertTrue(third.isEmpty(), "the third watch let in was not used up");
        assertEquals(3L, TimeFlow.getSelfRate(player), "the third watch let in does not run at ×3");

        ItemStack second = GameTestGu.clearCooldown(player,
                hold(player, InteractionHand.MAIN_HAND, ModItems.SECOND_WATCH_GU_4.get()));
        Refusal back = assertNotNull(GameTestGu.checkForm(player, second),
                () -> "the second watch was let in beside the third");
        assertEquals(Refusal.CONFLICTING_EFFECT, back.key());
        click(helper, player, second);
        assertEquals(1L, second.getCount(), "a refused second watch was used up");
        assertEquals(3L, TimeFlow.getSelfRate(player), "the refused second watch changed the rate");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theSelfRateNeverAddsTheTwoKinds(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        for (int use = 0; use < 2; use++) {
            TimedEffects.grantWatch(cast(player, ModItems.SECOND_WATCH_GU_4.get()), ModEffects.SECOND_WATCH_GU, 600L);
        }
        TimedEffects.grantWatch(cast(player, ModItems.THIRD_WATCH_GU_5.get()), ModEffects.THIRD_WATCH_GU, 600L);
        assertEquals(4L, TimeFlow.getSelfRate(player), "×4 and ×3 were added");

        TimedEffects.grantWatch(cast(player, ModItems.THIRD_WATCH_GU_5.get()), ModEffects.THIRD_WATCH_GU, 600L);
        assertEquals(9L, TimeFlow.getSelfRate(player), "×4 and ×9 were added");
        helper.succeed();
    }
    //endregion

    //region the amplifier [功倍]
    @GameTest(template = "empty9x9x9")
    public static void anAmplifiedTimedGuMultipliesItsDurationAndNeverItsPoints(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack boar = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(),
                ModItems.FLOWER_BOAR_GU_1.get());

        click(helper, player, boar);

        PathEffect<TimedBuff> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.BUFF,
                Guzhenren.id("flower_boar_gu_1")), () -> "no buff effect");
        assertEquals(3L * 30L * Ticks.SECOND, effect.getTicksLeft(player.level().getGameTime()));
        assertEquals(PathMarks.ofPoints(48L), effect.getMarks(GuPath.STRENGTH));
        assertNull(AmplifyCharge.get(boar), "the one use was not spent");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anAmplifiedMugwortMultipliesItsShieldPointsAndNeverItsDuration(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack mugwort = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(),
                ModItems.HEAVENLY_MUGWORT_GU_3.get());

        click(helper, player, mugwort);

        ShieldLayer shield = assertNotNull(ShieldService.find(player, ShieldType.HEAVENLY_MUGWORT),
                () -> "no shield");
        assertEquals(3 * 180.0D, shield.points());
        assertEquals(120L * Ticks.SECOND, ShieldService.getTicksLeft(player, ShieldType.HEAVENLY_MUGWORT));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anAmplifiedVitalityLeafMultipliesItsDurationAndNeverEachPulse(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack leaf = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(),
                ModItems.VITALITY_LEAF_GU_1.get());

        click(helper, player, leaf);

        PathEffect<?> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.VITALITY_LEAF),
                () -> "no leaf effect");
        assertEquals(1.0D, getHeal(effect));
        assertEquals(3L * 32L * Ticks.SECOND, effect.getTicksLeft(player.level().getGameTime()));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anAmplifierAddsItsRulePointsToTheEffectOnce(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack boar = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(),
                ModItems.FLOWER_BOAR_GU_1.get());

        click(helper, player, boar);

        PathEffect<?> effect = PathEffectService.find(player, ModPathEffectTypes.BUFF);
        assertEquals(PathMarks.ofPoints(48L), effect.getMarks(GuPath.STRENGTH));
        assertEquals(PathMarks.ofPoints(192L), effect.getMarks(GuPath.RULE));

        assertNotNull(GameTestBuffs.attach(GameTestGu.refined(ModItems.AMPLIFY_EFFECT_GU_3.get()), boar),
                () -> "the second boost was refused");
        TimedEffects.markAmplified(GameTestGu.context(player, boar), ModPathEffectTypes.BUFF);
        assertEquals(PathMarks.ofPoints(192L),
                PathEffectService.find(player, ModPathEffectTypes.BUFF).getMarks(GuPath.RULE));
        helper.succeed();
    }
    //endregion

    //region the spec table [规格表]
    @GameTest(template = "empty9x9x9")
    public static void theDurationsFollowTheSpecTable(GameTestHelper helper) {
        // 15 x (r + 1) seconds: 30, 45, 60, 75, 90.
        assertDuration(30 * Ticks.SECOND, ModItems.FLOWER_BOAR_GU_1);
        assertDuration(30 * Ticks.SECOND, ModItems.BRUTE_FORCE_LONGHORN_BEETLE_GU_1);
        assertDuration(45 * Ticks.SECOND, ModItems.BIG_STRENGTH_GU_2);
        assertDuration(60 * Ticks.SECOND, ModItems.HORIZONTAL_CRASH_GU_3);
        assertDuration(60 * Ticks.SECOND, ModItems.VERTICAL_CRASH_GU_3);
        assertDuration(60 * Ticks.SECOND, ModItems.STRENGTH_QI_GU_3);
        assertDuration(60 * Ticks.SECOND, ModItems.STORE_STRENGTH_GU_3);
        assertDuration(75 * Ticks.SECOND, ModItems.HABITUAL_STRENGTH_GU_4);
        assertDuration(60 * Ticks.SECOND, ModItems.ALL_OUT_EFFORT_GU_3);
        assertDuration(75 * Ticks.SECOND, ModItems.ALL_OUT_EFFORT_GU_4);
        assertDuration(90 * Ticks.SECOND, ModItems.ALL_OUT_EFFORT_GU_5);
        assertDuration(75 * Ticks.SECOND, ModItems.CHARGING_CRASH_GU_4);
        assertDuration(90 * Ticks.SECOND, ModItems.CHARGING_CRASH_GU_5);
        // Doubled: the mugwort, the jade skins.
        assertDuration(120 * Ticks.SECOND, ModItems.HEAVENLY_MUGWORT_GU_3);
        assertDuration(60 * Ticks.SECOND, ModItems.JADE_SKIN_GU_1);
        assertDuration(90 * Ticks.SECOND, ModItems.WHITE_JADE_GU_2);
        // Automatic: a third of the ladder.
        assertDuration(15 * Ticks.SECOND, ModItems.SELF_RELIANCE_GU_2);
        assertDuration(20 * Ticks.SECOND, ModItems.SELF_RELIANCE_GU_3);
        assertDuration(25 * Ticks.SECOND, ModItems.SELF_RELIANCE_GU_4);
        assertDuration(25 * Ticks.SECOND, ModItems.HARDSHIP_STRENGTH_GU_4);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theDurationsOffTheLadderAreTheirOwn(GameTestHelper helper) {
        assertDuration(120 * Ticks.SECOND, ModItems.LITTLE_LIGHT_GU_1);
        assertDuration(2 * Ticks.MINUTE, ModItems.ROAMING_ZOMBIE_GU_2);
        assertDuration(4 * Ticks.MINUTE, ModItems.HAIRY_ZOMBIE_GU_3);
        assertDuration(6 * Ticks.MINUTE, ModItems.HOPPING_ZOMBIE_GU_4);
        for (var zombie : List.of(ModItems.HEAVENLY_DEMON_ZOMBIE_GU_5, ModItems.NIGHTMARE_ZOMBIE_GU_5,
                ModItems.ASURA_ZOMBIE_GU_5, ModItems.EARTH_CHIEF_ZOMBIE_GU_5, ModItems.PLAGUE_ZOMBIE_GU_5,
                ModItems.BLOOD_WIGHT_GU_5)) {
            assertDuration(8 * Ticks.MINUTE, zombie);
        }
        for (var worm : List.of(ModItems.LIQUOR_WORM_1, ModItems.FOUR_FLAVORS_LIQUOR_WORM_2,
                ModItems.SEVEN_FRAGRANCES_LIQUOR_WORM_3, ModItems.NINE_EYES_LIQUOR_WORM_4)) {
            assertDuration(Ticks.DAY, worm);
        }
        assertDuration(5 * Ticks.MINUTE, ModItems.SECOND_WATCH_GU_4);
        assertDuration(5 * Ticks.MINUTE, ModItems.THIRD_WATCH_GU_5);
        for (var thought : List.of(ModItems.CASUAL_GU_1, ModItems.CASUAL_GU_2, ModItems.MALICIOUS_THOUGHT_GU_2,
                ModItems.MALICIOUS_THOUGHT_GU_3, ModItems.MALICIOUS_THOUGHT_GU_4, ModItems.MALICIOUS_THOUGHT_GU_5)) {
            assertDuration(10 * Ticks.SECOND, thought);
        }
        assertDuration(32 * Ticks.SECOND, ModItems.VITALITY_LEAF_GU_1);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void timedCooldownsEqualTheirDurations(GameTestHelper helper) {
        for (var gu : List.of(ModItems.FLOWER_BOAR_GU_1, ModItems.BRUTE_FORCE_LONGHORN_BEETLE_GU_1,
                ModItems.BIG_STRENGTH_GU_2, ModItems.HORIZONTAL_CRASH_GU_3, ModItems.VERTICAL_CRASH_GU_3,
                ModItems.CHARGING_CRASH_GU_4, ModItems.CHARGING_CRASH_GU_5, ModItems.STRENGTH_QI_GU_3,
                ModItems.STORE_STRENGTH_GU_3, ModItems.HABITUAL_STRENGTH_GU_4, ModItems.ALL_OUT_EFFORT_GU_3,
                ModItems.ALL_OUT_EFFORT_GU_4, ModItems.ALL_OUT_EFFORT_GU_5, ModItems.HEAVENLY_MUGWORT_GU_3,
                ModItems.JADE_SKIN_GU_1, ModItems.WHITE_JADE_GU_2)) {
            assertEquals(getDuration(gu.get()), GameTestGu.row(gu.get()).getCooldownTicks(),
                    gu.getId() + " cools down");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theAutomaticGuCoolSixtySecondsWhateverTheirWindow(GameTestHelper helper) {
        for (var gu : List.of(ModItems.SELF_RELIANCE_GU_2, ModItems.SELF_RELIANCE_GU_3, ModItems.SELF_RELIANCE_GU_4,
                ModItems.HARDSHIP_STRENGTH_GU_4)) {
            assertEquals(60 * Ticks.SECOND, GameTestGu.row(gu.get()).getCooldownTicks(), gu.getId() + " cools down");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theShortCooldownIsTwentyTicks(GameTestHelper helper) {
        for (var gu : List.of(ModItems.LITTLE_LIGHT_GU_1, ModItems.LIQUOR_WORM_1, ModItems.FOUR_FLAVORS_LIQUOR_WORM_2,
                ModItems.SEVEN_FRAGRANCES_LIQUOR_WORM_3, ModItems.NINE_EYES_LIQUOR_WORM_4,
                ModItems.ROAMING_ZOMBIE_GU_2, ModItems.HAIRY_ZOMBIE_GU_3, ModItems.HOPPING_ZOMBIE_GU_4,
                ModItems.HEAVENLY_DEMON_ZOMBIE_GU_5, ModItems.NIGHTMARE_ZOMBIE_GU_5, ModItems.ASURA_ZOMBIE_GU_5,
                ModItems.EARTH_CHIEF_ZOMBIE_GU_5, ModItems.PLAGUE_ZOMBIE_GU_5, ModItems.BLOOD_WIGHT_GU_5)) {
            assertEquals(20, GameTestGu.row(gu.get()).getCooldownTicks(), gu.getId() + " cools");
        }
        helper.succeed();
    }
    //endregion

    @GameTest(template = "empty9x9x9")
    public static void removingABuffEndsItWithItsMarksAndIcon(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        Item boar = ModItems.FLOWER_BOAR_GU_1.get();
        GameTestGu.grantBuff(player, boar, ModEffects.FLOWER_BOAR_GU, 0, 600L);

        assertEquals(PathMarks.ofPoints(48L), PathService.getMarks(player, GuPath.STRENGTH));

        PathEffectService.removeType(player, ModPathEffectTypes.BUFF);
        assertNull(PathEffectService.find(player, ModPathEffectTypes.BUFF));
        assertTrue(PathService.getMarks(player, GuPath.STRENGTH).isEmpty(), "the marks outlived the effect");
        assertFalse(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "the icon outlived the effect");
        helper.succeed();
    }

    private static ServerPlayer awakened(GameTestHelper helper) {
        return GameTestGu.awakened(GameTestPlayers.survival(helper, "gzr-timed-effect-gametest").onGround(), Rank.FIVE);
    }

    private static void assertDuration(long ticks, Supplier<? extends Item> gu) {
        Item item = gu.get();
        assertEquals(ticks, getDuration(item), () -> item + " lasts the wrong time");
    }

    private static long getDuration(Item item) {
        GuRow row = GameTestGu.row(item);
        return (int) row.getForm().getNumbers(row.getRank()).get("duration_ticks");
    }

    private static CastContext cast(ServerPlayer player, Item gu) {
        return GameTestGu.context(player, new ItemStack(gu));
    }

    private static long buffTicksLeft(ServerPlayer player, Item gu) {
        PathEffect<TimedBuff> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.BUFF,
                BuiltInRegistries.ITEM.getKey(gu)), () -> "no buff effect");
        return effect.getTicksLeft(player.level().getGameTime());
    }

    private static double getHeal(PathEffect<?> effect) { return (Float) effect.payload(); }
}
