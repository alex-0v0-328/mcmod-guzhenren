package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.effect.timed.VitalityLeafGuEffect;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.strength.HumanStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.timed.TimedBuff;
import net.alex.guzhenren.item.gu.GuCast;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.mortal.behavior.TimedEffects;
import net.alex.guzhenren.item.gu.mortal.path.rule.AmplifyBoost;
import net.alex.guzhenren.item.gu.mortal.path.rule.AmplifyBoosts;
import net.alex.guzhenren.item.gu.mortal.path.rule.AmplifyEffectGuItem;
import net.alex.guzhenren.item.gu.stack.SatietySpec;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuForm;
import net.alex.guzhenren.item.gu.tag.GuFrequency;
import net.alex.guzhenren.item.gu.tag.GuFunction;
import net.alex.guzhenren.item.gu.tag.GuTags;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.network.ClientIntents;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import static net.alex.guzhenren.gametest.GameTestGu.click;
import static net.alex.guzhenren.gametest.GameTestGu.clearCooldown;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.hunger;
import static net.alex.guzhenren.gametest.GameTestGu.inSlot;
import static net.alex.guzhenren.gametest.GameTestGu.refined;
import static net.alex.guzhenren.gametest.GameTestGu.spent;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.GameTestPlayers.starved;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertSame;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 活玩家的功倍蛊[Amplify Effect Gu]：催动它是「付费一次、挂修饰」，修饰之后目标蛊自己的催动才吃到倍数。
 * <ul>
 *   <li>催动（{@code AmplifyEffectGuItem.castOn}，经 {@code ClientIntents.amplifyPick} 与测试夹具进入）：主手功倍蛊在快
 *       捷栏选一只目标蛊，付一次真元与 1 次饱食度[Satiety]，不催动目标蛊；修饰只对选定的那只蛊生效，再次催动顶替旧修
 *       饰，到期清除；倍数 N 为功倍蛊转数，被修饰的催动带上功倍蛊的律道道痕。</li>
 *   <li>次数与留存：留存秒数对所有目标都是 {@code 10 + 5 ×（功倍转数 − 目标转数）}；次数只有高频目标（月光、月芒、
 *       血月）按同式，其余（含低频的僵尸系）为 1；每次成功催动目标蛊扣 1 次，被拒不扣；同一种蛊的两个物品栈共用一份
 *       修饰与次数。</li>
 *   <li>拒绝且不扣费：目标转数高于功倍蛊、未炼化、功倍标签为 {@code refuse}，以及带 {@code amplify_radius} 而功倍蛊不是
 *       五转；选当前格、非快捷栏格、手无功倍蛊皆不落地；直接右键被拒，副手点击放行。</li>
 *   <li>真元：池不足用随身元石，创造模式不受门槛限制，同样的零真元生存玩家不落地；饱食度见底时当次修饰照常挂上，随后
 *       功倍蛊饿死。</li>
 *   <li>催动出口 {@code GuCast}：主数值、时长、半径、单次真元各读各自的功倍标签，修饰指向别的蛊或已到期则原样返回；
 *       倍增后的时长经真实催动落到全力以赴与僵尸两处。</li>
 *   <li>日切不扣没用过的天数，背包平滑石每块补 1 天；提示框写明倍数；功倍蛊自身的标签、真元与冷却照规格声明。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AmplifyEffectGuGameTests {
    private AmplifyEffectGuGameTests() {}

    private static final int NO_BOOST = -1;
    private static final long MID_ESSENCE_RANK_THREE = 2_560L;

    private record Lend(Item amplifier, Item target, int seconds) {}

    //region the numbers [数值]
    @GameTest(template = "empty9x9x9")
    public static void theHighFrequencyTableGivesUsesAndRetentionByTheRankGap(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        Item[] amplifiers = {ModItems.AMPLIFY_EFFECT_GU_2.get(), ModItems.AMPLIFY_EFFECT_GU_3.get(),
                ModItems.AMPLIFY_EFFECT_GU_4.get(), ModItems.AMPLIFY_EFFECT_GU_5.get()};
        Item[] targets = {ModItems.MOONLIGHT_GU_1.get(), ModItems.MOONGLOW_GU_2.get(), ModItems.BLOOD_MOON_GU_3.get()};
        int[][] table = {
                {15, 20, 25, 30},
                {10, 15, 20, 25},
                {NO_BOOST, 10, 15, 20}};

        for (int row = 0; row < targets.length; row++) {
            for (int column = 0; column < amplifiers.length; column++) {
                Item amplifier = amplifiers[column];
                Item target = targets[row];
                int expected = table[row][column];
                String label = amplifier + " on " + target;
                long essence = refillTo(player);

                AmplifyBoost boost = lend(player, amplifier, target);

                if (expected == NO_BOOST) {
                    assertNull(boost);
                    assertEquals(essence, ApertureEssenceService.getSpendable(player), label + " took essence");
                    continue;
                }
                AmplifyBoost put = assertNotNull(boost, () -> label + " put no boost");
                assertEquals(expected, put.usesLeft(), label + " uses");
                assertEquals(column + 2, put.factor(), label + " factor");
                assertEquals((long) expected * Ticks.SECOND, put.getRetentionTicks(), label + " retention");
                assertEquals(expected, ((AmplifyEffectGuItem) amplifier).getUses((MortalGuItem) target), label);
                assertEquals(expected, ((AmplifyEffectGuItem) amplifier).getRetentionSeconds((MortalGuItem) target),
                        label);
                assertEquals((long) expected * Ticks.SECOND, ticksLeft(player), label + " live retention");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void everyOtherTargetGetsOneUseAndTheSameRetentionByTheRankGap(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        List<Lend> lends = List.of(
                new Lend(ModItems.AMPLIFY_EFFECT_GU_2.get(), ModItems.FLOWER_BOAR_GU_1.get(), 15),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_5.get(), ModItems.FLOWER_BOAR_GU_1.get(), 30),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_3.get(), ModItems.ALL_OUT_EFFORT_GU_3.get(), 10),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_4.get(), ModItems.JADE_SKIN_GU_1.get(), 25),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_5.get(), ModItems.LITTLE_LIGHT_GU_1.get(), 30),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_4.get(), ModItems.VITALITY_LEAF_GU_1.get(), 25),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_5.get(), ModItems.MOUNTAIN_AS_BEFORE_GU_5.get(), 10));

        for (Lend lend : lends) {
            String label = lend.amplifier() + " on " + lend.target();
            refillTo(player);

            AmplifyBoost boost = assertNotNull(lend(player, lend.amplifier(), lend.target()),
                    () -> label + " put no boost");

            assertEquals(1, boost.usesLeft(), label + " uses");
            assertEquals((long) lend.seconds() * Ticks.SECOND, boost.getRetentionTicks(), label + " retention");
            assertEquals((long) lend.seconds() * Ticks.SECOND, ticksLeft(player), label + " live retention");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aLowFrequencyTargetGetsOneUseAndTheRetentionByTheRankGap(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        List<Lend> lends = List.of(
                new Lend(ModItems.AMPLIFY_EFFECT_GU_4.get(), ModItems.ROAMING_ZOMBIE_GU_2.get(), 20),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_3.get(), ModItems.HAIRY_ZOMBIE_GU_3.get(), 10),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_5.get(), ModItems.HOPPING_ZOMBIE_GU_4.get(), 15));

        for (Lend lend : lends) {
            String label = lend.amplifier() + " on " + lend.target();
            assertTrue(((MortalGuItem) lend.target()).getTags().getFrequency() == GuFrequency.LOW,
                    label + " is not a low frequency target");

            AmplifyBoost boost = assertNotNull(lend(player, lend.amplifier(), lend.target()),
                    () -> label + " put no boost");

            assertEquals(1, boost.usesLeft(), label + " uses");
            assertEquals((long) lend.seconds() * Ticks.SECOND, boost.getRetentionTicks(), label + " retention");
            assertEquals((long) lend.seconds() * Ticks.SECOND, ticksLeft(player), label + " live retention");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theAmplifiersDeclareTheSpecTagsCostsAndSatiety(GameTestHelper helper) {
        Item[] amplifiers = {ModItems.AMPLIFY_EFFECT_GU_2.get(), ModItems.AMPLIFY_EFFECT_GU_3.get(),
                ModItems.AMPLIFY_EFFECT_GU_4.get(), ModItems.AMPLIFY_EFFECT_GU_5.get()};
        long[] essence = {320L, 2_560L, 20_480L, 163_840L};
        int[] days = {5, 9, 14, 20};

        for (int at = 0; at < amplifiers.length; at++) {
            MortalGuItem gu = (MortalGuItem) amplifiers[at];
            GuTags tags = gu.getTags();
            assertEquals(GuPath.RULE, tags.getPath());
            assertEquals(GuFunction.AMPLIFY, tags.getFunction());
            assertEquals(GuTarget.GU, tags.getTarget());
            assertEquals(GuAmplify.REFUSE, tags.getAmplify());
            assertEquals(GuForm.INSTANT, tags.getForm());
            assertEquals(GuFrequency.MID, tags.getFrequency());
            GuProperties properties = gu.getGuProperties();
            assertEquals(essence[at], properties.getEssenceCost(), gu + " essence");
            assertEquals(Ticks.SECOND, properties.getCooldownTicks(), gu + " cooldown");
            SatietySpec spec = properties.getSatiety();
            assertEquals(days[at], spec.cap(), gu + " days");
            assertEquals(10, spec.usesPerShare(), gu + " uses a day");
            assertEquals(3, spec.overdraft(), gu + " overdraft");
            assertEquals(at + 2, ((AmplifyEffectGuItem) gu).getFactor(), gu + " factor");
        }
        helper.succeed();
    }
    //endregion

    //region casting it [催动]
    @GameTest(template = "empty9x9x9")
    public static void castingPaysEssenceAndOneMealOnceAndOnlyMarksTheTarget(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack amplifier = refined(ModItems.AMPLIFY_EFFECT_GU_3.get());
        ItemStack boar = refined(ModItems.FLOWER_BOAR_GU_1.get());
        long essence = ApertureEssenceService.getSpendable(player);
        int meals = hunger(amplifier);

        AmplifyBoost boost = assertNotNull(GameTestBuffs.amplify(player, amplifier, boar),
                () -> "the pick was refused");

        assertEquals(essence - MID_ESSENCE_RANK_THREE, ApertureEssenceService.getSpendable(player));
        assertEquals(1, used(amplifier));
        assertEquals(meals - 1, hunger(amplifier), "one meal, not more");
        assertEquals(3, boost.factor());
        assertEquals(1, boost.usesLeft());
        assertEquals(Guzhenren.id("flower_boar_gu_1"), boost.target());
        assertEquals(Guzhenren.id("amplify_effect_gu_3"), boost.amplifier());
        assertEquals(0, used(boar), "the pick cast the target itself");
        assertFalse(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "the pick cast the target itself");
        assertTrue(player.getCooldowns().isOnCooldown(amplifier.getItem()), "the amplifier took no cooldown");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aBoostedBuffRunsRankTimesAsLongAndCarriesTheAmplifiersRulePoints(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        MortalGuItem amplifier = (MortalGuItem) ModItems.AMPLIFY_EFFECT_GU_3.get();
        ItemStack boar = GameTestBuffs.amplified(player, amplifier, ModItems.FLOWER_BOAR_GU_1.get());
        MortalGuItem boarGu = (MortalGuItem) boar.getItem();
        int base = boarGu.getGuProperties().getDurationTicks();

        click(helper, player, boar);

        assertEquals(base * 3, TimedEffects.getBuffTicksLeft(player, ModEffects.FLOWER_BOAR_GU));
        PathEffect<TimedBuff> buff = assertNotNull(
                PathEffectService.find(player, ModPathEffectTypes.BUFF, boarGu.getEffectSource()),
                () -> "no buff effect");
        assertEquals(amplifier.getGuProperties().getEffectMarks(), buff.getMarks(GuPath.RULE));
        assertNull(AmplifyBoosts.find(player, boarGu));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anUnboostedBuffCarriesNoRulePoints(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack boar = hold(player, ModItems.FLOWER_BOAR_GU_1.get());
        MortalGuItem boarGu = (MortalGuItem) boar.getItem();

        click(helper, player, boar);

        assertEquals(boarGu.getGuProperties().getDurationTicks(),
                TimedEffects.getBuffTicksLeft(player, ModEffects.FLOWER_BOAR_GU));
        PathEffect<TimedBuff> buff = assertNotNull(
                PathEffectService.find(player, ModPathEffectTypes.BUFF, boarGu.getEffectSource()),
                () -> "no buff effect");
        assertEquals(PathMarks.NONE, buff.getMarks(GuPath.RULE), "a plain cast took rule points");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aTimedSkinRunsRankTimesAsLong(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack skin = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_2.get(),
                ModItems.JADE_SKIN_GU_1.get());
        int base = ((MortalGuItem) skin.getItem()).getGuProperties().getDurationTicks();

        click(helper, player, skin);

        assertEquals(Skin.JADE_SKIN, BodyService.getSkin(player));
        assertEquals(2L * base, BodyService.getSkinTicksLeft(player));
        assertEquals(60L * Ticks.SECOND, (long) base, "the jade skin base is 60 seconds");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aBoostedAllOutEffortRunsRankTimesAsLong(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.JIN, 1), "the jin was refused");
        assertEquals(0, PathStrengthService.getDurationBonus(player), "a human body lent a duration bonus");
        MortalGuItem allOut = (MortalGuItem) ModItems.ALL_OUT_EFFORT_GU_3.get();
        ItemStack gu = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(), allOut);
        int base = allOut.getGuProperties().getDurationTicks();

        click(helper, player, gu);

        assertEquals(3L * base, TimedEffects.getBuffTicksLeft(player, ModEffects.ALL_OUT_EFFORT_GU),
                "the buff does not last rank times its base");
        assertNull(AmplifyBoosts.find(player, allOut), "the one use was not spent");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aBoostedZombieGuRunsRankTimesAsLong(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        MortalGuItem zombie = (MortalGuItem) ModItems.ROAMING_ZOMBIE_GU_2.get();
        ItemStack gu = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(), zombie);
        int base = zombie.getGuProperties().getDurationTicks();

        click(helper, player, gu);

        assertTrue(BodyService.isTemporaryZombie(player), "the zombie Gu did not turn the body");
        assertEquals(3L * base, BodyService.getTemporaryZombieTicksLeft(player),
                "the zombie form does not last rank times its base");
        assertNull(AmplifyBoosts.find(player, zombie), "the one use was not spent");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aVitalityLeafMultipliesItsHealPerPulseAndNotItsDuration(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack leaf = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_2.get(),
                ModItems.VITALITY_LEAF_GU_1.get());

        click(helper, player, leaf);

        PathEffect<Float> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.VITALITY_LEAF),
                () -> "no leaf effect");
        assertEquals(2.0D * VitalityLeafGuEffect.HEAL_PER_PULSE, (double) effect.payload(), 0.0);
        assertEquals(32L * Ticks.SECOND, effect.getTicksLeft(player.level().getGameTime()));
        assertTrue(leaf.isEmpty(), "the one-shot Gu stayed in the hand");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void everyLandedCastOfTheTargetSpendsOneUseAndARefusedOneSpendsNone(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack moonlight = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_2.get(),
                ModItems.MOONLIGHT_GU_1.get());
        MortalGuItem gu = (MortalGuItem) moonlight.getItem();
        assertEquals(15, boostOn(player, gu).usesLeft());

        click(helper, player, moonlight);
        assertEquals(14, boostOn(player, gu).usesLeft(), "a landed cast did not spend one use");
        assertEquals(1, used(moonlight));

        clearCooldown(player, moonlight);
        click(helper, player, moonlight);
        assertEquals(13, boostOn(player, gu).usesLeft());

        clearCooldown(player, moonlight);
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player));
        click(helper, player, moonlight);

        assertEquals(13, boostOn(player, gu).usesLeft(), "a refused cast spent a use");
        assertEquals(2, used(moonlight), "a refused cast took a meal");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theLastUseEndsTheBoostAndTheNextCastLandsPlain(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack boar = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_2.get(),
                ModItems.FLOWER_BOAR_GU_1.get());
        MortalGuItem gu = (MortalGuItem) boar.getItem();

        click(helper, player, boar);

        assertNull(AmplifyBoosts.find(player, gu), "the single use was not spent");
        assertNull(PathEffectService.find(player, ModPathEffectTypes.AMPLIFY_BOOST));
        assertEquals(2.0D, GuCast.scaleValue(player, (MortalGuItem) ModItems.MOONLIGHT_GU_1.get(), 2.0F), 0.0);
        assertEquals(gu.getGuProperties().getDurationTicks(), GuCast.scaleDuration(player, gu,
                gu.getGuProperties().getDurationTicks()));

        PathEffectService.removeType(player, ModPathEffectTypes.BUFF);
        clearCooldown(player, boar);
        ApertureEssenceService.refill(player);
        click(helper, player, boar);

        assertEquals(gu.getGuProperties().getDurationTicks(),
                TimedEffects.getBuffTicksLeft(player, ModEffects.FLOWER_BOAR_GU), "the spent boost still doubled");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aBoostOnlyTouchesTheGuItWasPickedFor(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack moonlight = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(),
                ModItems.MOONLIGHT_GU_1.get());
        MortalGuItem moonlightGu = (MortalGuItem) moonlight.getItem();
        MortalGuItem moonglowGu = (MortalGuItem) ModItems.MOONGLOW_GU_2.get();
        ItemStack moonglow = inSlot(player, 4, moonglowGu);

        assertEquals(18.0D, GuCast.scaleValue(player, moonlightGu, 6.0F), 0.0);
        assertEquals(10.0D, GuCast.scaleValue(player, moonglowGu, 10.0F), 0.0);
        assertNull(AmplifyBoosts.find(player, moonglowGu));
        player.getInventory().selected = 4;

        click(helper, player, moonglow);

        assertEquals(1, used(moonglow));
        assertEquals(20, boostOn(player, moonlightGu).usesLeft(), "another Gu's cast spent the boost");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void twoStacksOfTheSameGuShareOneBoostAndItsUses(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack first = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_2.get(),
                ModItems.MOONLIGHT_GU_1.get());
        MortalGuItem gu = (MortalGuItem) first.getItem();
        ItemStack second = inSlot(player, 5, ModItems.MOONLIGHT_GU_1.get());
        assertEquals(15, boostOn(player, gu).usesLeft());

        click(helper, player, first);
        assertEquals(14, boostOn(player, gu).usesLeft(), "the first stack spent no use");

        player.getInventory().selected = 5;
        clearCooldown(player, second);
        click(helper, player, second);

        assertEquals(13, boostOn(player, gu).usesLeft(), "the second stack did not draw on the same boost");
        assertEquals(1, used(first));
        assertEquals(1, used(second));
        assertEquals(12.0D, GuCast.scaleValue(player, gu, 6.0F), 0.0);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSecondCastReplacesTheOldBoost(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        MortalGuItem moonlight = (MortalGuItem) ModItems.MOONLIGHT_GU_1.get();
        MortalGuItem moonglow = (MortalGuItem) ModItems.MOONGLOW_GU_2.get();

        assertNotNull(lend(player, ModItems.AMPLIFY_EFFECT_GU_3.get(), moonlight), () -> "no first boost");
        assertNotNull(AmplifyBoosts.find(player, moonlight), () -> "the first boost reads nothing");
        AmplifyBoost second = assertNotNull(lend(player, ModItems.AMPLIFY_EFFECT_GU_4.get(), moonglow),
                () -> "no second boost");

        assertNull(AmplifyBoosts.find(player, moonlight), "the old boost outlived its replacement");
        assertEquals(second, AmplifyBoosts.find(player, moonglow));
        assertEquals(4, second.factor());
        assertEquals(1, PathEffectService.getEffects(player).stream()
                .filter(effect -> effect.type() == ModPathEffectTypes.AMPLIFY_BOOST).count());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aBoostRunsOutAfterItsRetentionAndThenReadsNothing(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        MortalGuItem moonlight = (MortalGuItem) ModItems.MOONLIGHT_GU_1.get();
        assertNotNull(lend(player, ModItems.AMPLIFY_EFFECT_GU_2.get(), moonlight), () -> "no boost");
        long now = player.level().getGameTime();
        PathEffect<AmplifyBoost> worn = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.AMPLIFY_BOOST),
                () -> "no boost effect");
        assertEquals(now + 15L * Ticks.SECOND, worn.endTick());
        assertEquals(12.0D, GuCast.scaleValue(player, moonlight, 6.0F), 0.0);

        PathEffectService.update(player, ModPathEffectTypes.AMPLIFY_BOOST, worn.source(),
                effect -> effect.withEndTick(now));

        assertNull(AmplifyBoosts.find(player, moonlight), "an expired boost still reads");
        assertEquals(6.0D, GuCast.scaleValue(player, moonlight, 6.0F), 0.0);
        PathEffectService.tick(player);
        assertNull(PathEffectService.find(player, ModPathEffectTypes.AMPLIFY_BOOST), "the heartbeat kept it");
        helper.succeed();
    }
    //endregion

    //region the exits [催动出口]
    @GameTest(template = "empty9x9x9")
    public static void theValueExitMultipliesOnlyAValueTaggedGuTheBoostPointsAt(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        MortalGuItem moonlight = (MortalGuItem) ModItems.MOONLIGHT_GU_1.get();
        MortalGuItem boar = (MortalGuItem) ModItems.FLOWER_BOAR_GU_1.get();
        assertEquals(6.0D, GuCast.scaleValue(player, moonlight, 6.0F), 0.0);

        assertNotNull(lend(player, ModItems.AMPLIFY_EFFECT_GU_5.get(), moonlight), () -> "no boost");

        assertEquals(30.0D, GuCast.scaleValue(player, moonlight, 6.0F), 0.0);
        assertEquals(7.0D, GuCast.scaleValue(player, boar, 7.0F), 0.0);
        assertEquals(600, GuCast.scaleDuration(player, moonlight, 600), "a value Gu read the duration exit");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aBoostOnADurationGuLeavesTheValueExitAlone(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        MortalGuItem boar = (MortalGuItem) ModItems.FLOWER_BOAR_GU_1.get();
        assertSame(GuAmplify.DURATION, boar.getTags().getAmplify());

        assertNotNull(lend(player, ModItems.AMPLIFY_EFFECT_GU_4.get(), boar), () -> "no boost");

        assertEquals(2_400, GuCast.scaleDuration(player, boar, 600), "the boost does not point at the Gu");
        assertEquals(7.0D, GuCast.scaleValue(player, boar, 7.0F), 0.0);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theDurationExitMultipliesOnlyADurationTaggedGuTheBoostPointsAt(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        MortalGuItem boar = (MortalGuItem) ModItems.FLOWER_BOAR_GU_1.get();
        MortalGuItem light = (MortalGuItem) ModItems.LITTLE_LIGHT_GU_1.get();
        assertEquals(600, GuCast.scaleDuration(player, boar, 600));

        assertNotNull(lend(player, ModItems.AMPLIFY_EFFECT_GU_4.get(), boar), () -> "no boost");

        assertEquals(2_400, GuCast.scaleDuration(player, boar, 600));
        assertEquals(600, GuCast.scaleDuration(player, light, 600), "another Gu's duration was multiplied");
        assertEquals(Integer.MAX_VALUE, GuCast.scaleDuration(player, boar, Integer.MAX_VALUE / 2));
        assertSame(ModItems.AMPLIFY_EFFECT_GU_4.get(), GuCast.getAmplifier(player, boar));
        assertNull(GuCast.getAmplifier(player, light));
        assertNull(GuCast.getAmplifier(player, (MortalGuItem) ModItems.MOONLIGHT_GU_1.get()));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theRadiusExitWidensOnlyTheTerrainGuTheBoostPointsAt(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        MortalGuItem mountain = (MortalGuItem) ModItems.MOUNTAIN_AS_BEFORE_GU_5.get();
        MortalGuItem river = (MortalGuItem) ModItems.RIVER_AS_BEFORE_GU_5.get();
        assertEquals(2, GuCast.getRadius(player, mountain, 2, 4));

        assertNotNull(lend(player, ModItems.AMPLIFY_EFFECT_GU_5.get(), mountain), () -> "no boost");

        assertEquals(4, GuCast.getRadius(player, mountain, 2, 4));
        assertEquals(2, GuCast.getRadius(player, river, 2, 4), "the other terrain Gu was widened too");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theEssenceExitReadsTheSingleUsePriceAndNothingForACarvingGu(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);

        assertEquals(10L, GuCast.getEssenceCost(player, (MortalGuItem) ModItems.MOONLIGHT_GU_1.get()));
        assertEquals(80L, GuCast.getEssenceCost(player, (MortalGuItem) ModItems.MOONGLOW_GU_2.get()));
        assertEquals(640L, GuCast.getEssenceCost(player, (MortalGuItem) ModItems.BLOOD_MOON_GU_3.get()));
        assertEquals(40L, GuCast.getEssenceCost(player, (MortalGuItem) ModItems.LITTLE_LIGHT_GU_1.get()));
        assertEquals(0L, GuCast.getEssenceCost(player, (MortalGuItem) ModItems.BRONZE_SKIN_GU_1.get()),
                "a carving Gu pays by the round");
        assertNotNull(lend(player, ModItems.AMPLIFY_EFFECT_GU_5.get(), ModItems.MOONLIGHT_GU_1.get()),
                () -> "no boost");
        assertEquals(10L, GuCast.getEssenceCost(player, (MortalGuItem) ModItems.MOONLIGHT_GU_1.get()),
                "a boost changed the price");
        helper.succeed();
    }
    //endregion

    //region the refusals [拒绝]
    @GameTest(template = "empty9x9x9")
    public static void aTargetOfAHigherRankAnUnrefinedOneOrARefusingOneIsRefusedAndNothingIsBilled(
            GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        long essence = ApertureEssenceService.getSpendable(player);
        ItemStack low = refined(ModItems.AMPLIFY_EFFECT_GU_2.get());
        ItemStack high = refined(ModItems.AMPLIFY_EFFECT_GU_5.get());

        assertNull(GameTestBuffs.amplify(player, low, refined(ModItems.ALL_OUT_EFFORT_GU_3.get())));
        assertNull(GameTestBuffs.amplify(player, high, new ItemStack(ModItems.FLOWER_BOAR_GU_1.get())));
        assertNull(GameTestBuffs.amplify(player, high, refined(ModItems.AMPLIFY_EFFECT_GU_2.get())));
        assertNull(GameTestBuffs.amplify(player, high, refined(ModItems.PRIMEVAL_ELDER_GU_1.get())));
        assertNull(GameTestBuffs.amplify(player, high, refined(ModItems.BRONZE_SKIN_GU_1.get())));

        assertEquals(essence, ApertureEssenceService.getSpendable(player), "a refused pick paid essence");
        assertEquals(0, used(low));
        assertEquals(0, used(high));
        assertNull(PathEffectService.find(player, ModPathEffectTypes.AMPLIFY_BOOST));
        assertFalse(player.getCooldowns().isOnCooldown(low.getItem()), "a refused pick took a cooldown");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aRadiusTargetCanOnlyBeBoostedByAFiveRankAmplifier(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack mountain = refined(ModItems.MOUNTAIN_AS_BEFORE_GU_5.get());
        AmplifyEffectGuItem four = (AmplifyEffectGuItem) ModItems.AMPLIFY_EFFECT_GU_4.get();
        AmplifyEffectGuItem five = (AmplifyEffectGuItem) ModItems.AMPLIFY_EFFECT_GU_5.get();
        long essence = ApertureEssenceService.getSpendable(player);

        assertFalse(four.canAmplify(mountain), "a four-rank amplifier reached a radius Gu");
        assertTrue(five.canAmplify(mountain), "a five-rank amplifier cannot reach a radius Gu");
        assertNull(GameTestBuffs.amplify(player, refined(four), mountain));
        assertEquals(essence, ApertureEssenceService.getSpendable(player));

        AmplifyBoost boost = assertNotNull(GameTestBuffs.amplify(player, refined(five), mountain),
                () -> "no boost on a radius Gu");
        assertEquals(5, boost.factor());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void itsOwnUseIsRefusedAndItsOffhandClickPasses(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack amplifier = hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_3.get());
        long essence = ApertureEssenceService.getSpendable(player);

        click(helper, player, amplifier);

        assertEquals(essence, ApertureEssenceService.getSpendable(player), "a refused use paid essence");
        assertEquals(0, used(amplifier));
        assertNull(PathEffectService.find(player, ModPathEffectTypes.AMPLIFY_BOOST));

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, amplifier);
        InteractionResult offhand = amplifier.getItem()
                .use(helper.getLevel(), player, InteractionHand.OFF_HAND).getResult();
        assertEquals(InteractionResult.PASS, offhand);
        helper.succeed();
    }
    //endregion

    //region the pick [选目标]
    @GameTest(template = "empty9x9x9")
    public static void aWheelPickBoostsTheChosenHotbarGuAndLandsNothingYet(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack amplifier = hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_3.get());
        ItemStack boar = inSlot(player, 2, ModItems.FLOWER_BOAR_GU_1.get());
        long essence = ApertureEssenceService.getSpendable(player);

        ClientIntents.amplifyPick(player, 2);

        assertNotNull(AmplifyBoosts.find(player, (MortalGuItem) boar.getItem()), () -> "the pick put no boost");
        assertEquals(essence - MID_ESSENCE_RANK_THREE, ApertureEssenceService.getSpendable(player));
        assertEquals(1, used(amplifier));
        assertEquals(0, used(boar));
        assertFalse(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "the pick cast the target");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWheelPickBoostsAOneShotGuWithoutSpendingIt(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_2.get());
        ItemStack leaf = new ItemStack(ModItems.VITALITY_LEAF_GU_1.get());
        player.getInventory().setItem(4, leaf);

        ClientIntents.amplifyPick(player, 4);

        assertNotNull(AmplifyBoosts.find(player, (MortalGuItem) leaf.getItem()), () -> "no boost on a one-shot Gu");
        assertFalse(leaf.isEmpty(), "the pick spent the one-shot Gu");
        assertFalse(player.hasEffect(ModEffects.VITALITY_LEAF_GU), "the pick cast the one-shot Gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWheelPickOfNoGoodSlotOrWithoutAnAmplifierInHandLandsNothing(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack low = hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_2.get());
        inSlot(player, 1, ModItems.ALL_OUT_EFFORT_GU_3.get());
        inSlot(player, 3, ModItems.FLOWER_BOAR_GU_1.get());
        inSlot(player, 9, ModItems.FLOWER_BOAR_GU_1.get());
        player.setItemInHand(InteractionHand.OFF_HAND, refined(ModItems.FLOWER_BOAR_GU_1.get()));
        long essence = ApertureEssenceService.getSpendable(player);

        for (int slot : new int[] {1, player.getInventory().selected, 5, 9, 40, -1}) {
            ClientIntents.amplifyPick(player, slot);
        }

        assertNull(PathEffectService.find(player, ModPathEffectTypes.AMPLIFY_BOOST), "a bad pick landed");
        assertEquals(essence, ApertureEssenceService.getSpendable(player));
        assertEquals(0, used(low));

        hold(player, InteractionHand.MAIN_HAND, ModItems.FLOWER_BOAR_GU_1.get());
        ClientIntents.amplifyPick(player, 3);
        assertNull(PathEffectService.find(player, ModPathEffectTypes.AMPLIFY_BOOST), "picked with no amplifier");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSurvivalPickOnAnEmptyPoolLandsNothing(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack amplifier = hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_3.get());
        inSlot(player, 2, ModItems.FLOWER_BOAR_GU_1.get());
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player));

        ClientIntents.amplifyPick(player, 2);

        assertNull(PathEffectService.find(player, ModPathEffectTypes.AMPLIFY_BOOST), "boosted without any essence");
        assertEquals(0, used(amplifier));
        assertEquals(0L, ApertureEssenceService.getSpendable(player));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCreativePickOnAnEmptyPoolStillBoostsAndTakesNone(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        player.getAbilities().instabuild = true;
        hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_3.get());
        ItemStack boar = inSlot(player, 2, ModItems.FLOWER_BOAR_GU_1.get());
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player));

        ClientIntents.amplifyPick(player, 2);

        assertNotNull(AmplifyBoosts.find(player, (MortalGuItem) boar.getItem()), () -> "creative was refused");
        assertEquals(0L, ApertureEssenceService.getSpendable(player), "a creative pick took essence");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCreativePickBoostsAOneShotGuWithNoEssence(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        player.getAbilities().instabuild = true;
        hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_2.get());
        ItemStack leaf = new ItemStack(ModItems.VITALITY_LEAF_GU_1.get());
        player.getInventory().setItem(4, leaf);
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player));

        ClientIntents.amplifyPick(player, 4);

        assertNotNull(AmplifyBoosts.find(player, (MortalGuItem) leaf.getItem()), () -> "creative was refused");
        assertEquals(0L, ApertureEssenceService.getSpendable(player), "a creative pick took essence");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aPickOnAnEmptyPoolPaysFromCarriedStones(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_3.get());
        ItemStack boar = inSlot(player, 2, ModItems.FLOWER_BOAR_GU_1.get());
        ItemStack stones = new ItemStack(ModItems.PRIMEVAL_STONE.get(), 200);
        player.getInventory().setItem(9, stones);
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player));

        ClientIntents.amplifyPick(player, 2);

        assertNotNull(AmplifyBoosts.find(player, (MortalGuItem) boar.getItem()), () -> "the stones were not enough");
        assertTrue(stones.isEmpty(), "the top-up did not pour every stone into the pool");
        assertEquals(200L * 100L - MID_ESSENCE_RANK_THREE, ApertureEssenceService.getSpendable(player));
        helper.succeed();
    }
    //endregion

    //region the satiety [饱食度]
    @GameTest(template = "empty9x9x9")
    public static void anAmplifierOnItsLastOverdraftLandsTheBoostThenStarves(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = awakened(helper, inbox);
        ItemStack amplifier = spent(refined(ModItems.AMPLIFY_EFFECT_GU_2.get()));
        ItemStack leaf = new ItemStack(ModItems.VITALITY_LEAF_GU_1.get());

        AmplifyBoost boost = assertNotNull(GameTestBuffs.amplify(player, amplifier, leaf),
                () -> "the last overdraft refused the pick");

        assertEquals(2, boost.factor());
        assertTrue(amplifier.isEmpty(), "the starved amplifier stayed in the hand");
        assertTrue(starved(inbox), "no starved message");
        player.getInventory().selected = 1;
        click(helper, player, leaf);
        PathEffect<Float> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.VITALITY_LEAF),
                () -> "the boost died with its amplifier");
        assertEquals(2.0D * VitalityLeafGuEffect.HEAL_PER_PULSE, (double) effect.payload(), 0.0);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void smoothStoneInTheBagFeedsAnAmplifierAtTheDayTurnOneDayAPiece(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack amplifier = hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_3.get(), 6);
        ItemStack stone = new ItemStack(Items.SMOOTH_STONE, 3);
        player.getInventory().setItem(9, stone);

        GameTestGu.turnDay(player);

        assertEquals(6 + 3, hunger(amplifier), "an unused day cost a day or a stone was not a day");
        assertTrue(stone.isEmpty(), "smooth stone left uneaten");
        helper.succeed();
    }
    //endregion

    //region the tooltip [提示框]
    @GameTest(template = "empty9x9x9")
    public static void theTooltipNamesTheFactor(GameTestHelper helper) {
        AmplifyEffectGuItem item = (AmplifyEffectGuItem) ModItems.AMPLIFY_EFFECT_GU_4.get();
        List<Component> tooltip = new ArrayList<>();

        item.appendHoverText(refined(item), Item.TooltipContext.EMPTY, tooltip, TooltipFlag.NORMAL);

        TranslatableContents last = (TranslatableContents) tooltip.getLast().getContents();
        assertEquals("guzhenren.item.gu.amplify_factor", last.getKey());
        assertEquals(Integer.valueOf(4), last.getArgs()[0]);
        assertFalse(tooltip.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents contents
                && contents.getKey().equals("guzhenren.item.gu.amplifies")), "the offhand line is gone");
        helper.succeed();
    }
    //endregion

    private static ServerPlayer awakened(GameTestHelper helper, @Nullable List<Component> inbox) {
        return GameTestGu.awakened(
                GameTestPlayers.survival(helper, "gzr-amplify-effect-gametest").inbox(inbox).onGround(), Rank.FIVE);
    }

    /** refill 后的真元，免得连续催动几只高转功倍蛊时池不够。 */
    private static long refillTo(ServerPlayer player) {
        ApertureEssenceService.refill(player);
        return ApertureEssenceService.getSpendable(player);
    }

    /** 以全新的功倍蛊与目标走一次轮盘入口；功倍蛊的冷却先清掉，免得同一刻连续催动被挡。 */
    private static @Nullable AmplifyBoost lend(ServerPlayer player, Item amplifier, Item target) {
        ApertureEssenceService.refill(player);
        player.getCooldowns().removeCooldown(amplifier);
        ItemStack driven = target instanceof TendedGuItem ? refined(target) : new ItemStack(target);
        return GameTestBuffs.amplify(player, refined(amplifier), driven);
    }

    private static AmplifyBoost boostOn(ServerPlayer player, MortalGuItem gu) {
        return assertNotNull(AmplifyBoosts.find(player, gu), () -> "no boost on " + gu);
    }

    private static long ticksLeft(ServerPlayer player) {
        PathEffect<AmplifyBoost> worn = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.AMPLIFY_BOOST),
                () -> "no boost effect");
        return worn.getTicksLeft(player.level().getGameTime());
    }
}
