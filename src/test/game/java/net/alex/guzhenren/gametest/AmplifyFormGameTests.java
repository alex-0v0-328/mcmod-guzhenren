package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.HumanStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.timed.TimedBuff;
import net.alex.guzhenren.item.gu.engine.cast.CastFlow;
import net.alex.guzhenren.item.gu.form.CastContext;
import net.alex.guzhenren.item.gu.form.InputProfile;
import net.alex.guzhenren.item.gu.form.shared.EffectStamp;
import net.alex.guzhenren.item.gu.form.shared.TimedEffects;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.stack.AmplifyCharge;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.item.gu.tag.GuUse;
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
import static net.alex.guzhenren.gametest.GameTestGu.clearCooldown;
import static net.alex.guzhenren.gametest.GameTestGu.click;
import static net.alex.guzhenren.gametest.GameTestGu.cooldownLeft;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.hunger;
import static net.alex.guzhenren.gametest.GameTestGu.inSlot;
import static net.alex.guzhenren.gametest.GameTestGu.refined;
import static net.alex.guzhenren.gametest.GameTestGu.row;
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
 * 活玩家的功倍蛊[Amplify Effect Gu]（下属形态 {@code type/amplify}）：催动它是「付费一次、在目标蛊上挂增幅」
 * （{@link AmplifyCharge}，组件 {@code amplify_charge}），增幅之后目标蛊自己的催动才吃到倍数，用完即移除。
 * <ul>
 *   <li>催动只经轮盘入口（{@code CastFlow.castInPlace(玩家, 主手, GuType.AMPLIFY, 格号)}，由
 *       {@code ClientIntents.amplifyPick} 与 {@code GameTestBuffs.amplify} 进入）：主手功倍蛊在快捷栏选一只目标蛊，付一次
 *       真元与 1 次饱食度[Satiety]、记功倍形态 1 秒冷却，不催动目标蛊；倍数 N 为功倍蛊转数，被增幅的效果带上功倍蛊的律道
 *       道痕。</li>
 *   <li>次数（设计表）：攻击增幅按目标养蛊高 / 中 / 低频 20 / 5 / 1 次（月光、月芒、血月一律 20），护盾与时长增幅 1 次；
 *       目标每次催动扣 1 次，落空也扣、被拒不扣；增幅只挂在被选中的那个物品栈上，同种蛊的别的物品栈不吃；没有留存秒数，
 *       跨日与重登都留着。</li>
 *   <li>拒绝且不扣费：目标转数高于功倍蛊、未炼化、没有功倍标记（功倍蛊自身、元老蛊、道痕蚀刻类、僵尸蛊），以及身上已有
 *       未用完的增幅（不可重挂，轮盘把它藏起，服务端同样拒绝）；选当前格、非快捷栏格、手无功倍蛊皆不落地；直接右键被拒，
 *       副手点击放行。</li>
 *   <li>真元：池不足用随身元石，创造模式不受门槛限制，同样的零真元生存玩家不落地；饱食度见底时当次增幅照常挂上，随后
 *       功倍蛊饿死。</li>
 *   <li>催动上下文的出口（{@link CastContext#scaleAttack}、{@link CastContext#scaleShield}、
 *       {@link CastContext#scaleDuration}）只在目标行的功倍标记等于所问那一项时乘倍数；倍增后的时长经真实催动落到限时
 *       增益、玉皮、全力以赴、生机叶与恶念几处。</li>
 *   <li>每日结算不扣没用过的天数，背包平滑石每块补 1 天；功倍蛊提示框写明倍数，目标蛊提示框另起一行写「功倍 ×N 余 K
 *       次」；功倍蛊自身的标签、真元与冷却照设计表声明。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AmplifyFormGameTests {
    private AmplifyFormGameTests() {}

    private static final int NO_CHARGE = -1;
    private static final int HIGH_ATTACK_USES = 20;
    private static final long MID_ESSENCE_RANK_THREE = 2_560L;
    private static final String DURATION_TICKS = "duration_ticks";
    private static final String TOOLTIP_CHARGE = "guzhenren.item.gu.amplify_charge";

    private record Lend(Item amplifier, Item target) {}

    //region the numbers [数值]
    @GameTest(template = "empty9x9x9")
    public static void everyHighFrequencyAttackTargetGetsTwentyUsesUpToTheAmplifiersRank(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        Item[] amplifiers = {ModItems.AMPLIFY_EFFECT_GU_2.get(), ModItems.AMPLIFY_EFFECT_GU_3.get(),
                ModItems.AMPLIFY_EFFECT_GU_4.get(), ModItems.AMPLIFY_EFFECT_GU_5.get()};
        Item[] targets = {ModItems.MOONLIGHT_GU_1.get(), ModItems.MOONGLOW_GU_2.get(), ModItems.BLOOD_MOON_GU_3.get()};
        int[][] table = {
                {HIGH_ATTACK_USES, HIGH_ATTACK_USES, HIGH_ATTACK_USES, HIGH_ATTACK_USES},
                {HIGH_ATTACK_USES, HIGH_ATTACK_USES, HIGH_ATTACK_USES, HIGH_ATTACK_USES},
                {NO_CHARGE, HIGH_ATTACK_USES, HIGH_ATTACK_USES, HIGH_ATTACK_USES}};

        for (int at = 0; at < targets.length; at++) {
            for (int column = 0; column < amplifiers.length; column++) {
                Item amplifier = amplifiers[column];
                Item target = targets[at];
                int expected = table[at][column];
                String label = amplifier + " on " + target;
                assertSame(GuAmplify.ATTACK, row(target).getAmplify());
                assertSame(GuRaise.DAILY_HIGH, row(target).getRaise());

                long essence = refillTo(player);
                AmplifyCharge charge = lend(player, amplifier, target);

                if (expected == NO_CHARGE) {
                    assertNull(charge);
                    assertEquals(essence, ApertureEssenceService.getSpendable(player), label + " took essence");
                    continue;
                }
                AmplifyCharge put = assertNotNull(charge, () -> label + " put no charge");
                assertEquals(expected, put.usesLeft(), label + " uses");
                assertEquals(column + 2, put.factor(), label + " factor");
                assertEquals(expected, AmplifyCharge.getUses(GuAmplify.ATTACK, row(target).getRaise()), label);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void everyDurationOrShieldTargetGetsOneUse(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        List<Lend> lends = List.of(
                new Lend(ModItems.AMPLIFY_EFFECT_GU_2.get(), ModItems.FLOWER_BOAR_GU_1.get()),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_5.get(), ModItems.FLOWER_BOAR_GU_1.get()),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_3.get(), ModItems.ALL_OUT_EFFORT_GU_3.get()),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_4.get(), ModItems.JADE_SKIN_GU_1.get()),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_5.get(), ModItems.LITTLE_LIGHT_GU_1.get()),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_4.get(), ModItems.VITALITY_LEAF_GU_1.get()),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_2.get(), ModItems.MALICIOUS_THOUGHT_GU_2.get()),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_3.get(), ModItems.HEAVENLY_MUGWORT_GU_3.get()));

        for (Lend lend : lends) {
            String label = lend.amplifier() + " on " + lend.target();
            assertTrue(row(lend.target()).getAmplify() == GuAmplify.DURATION
                    || row(lend.target()).getAmplify() == GuAmplify.SHIELD, label + " is no duration or shield target");

            AmplifyCharge charge = assertNotNull(lend(player, lend.amplifier(), lend.target()),
                    () -> label + " put no charge");

            assertEquals(1, charge.usesLeft(), label + " uses");
            assertEquals(row(lend.amplifier()).getRank().ordinal(), charge.factor(), label + " factor");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aZombieGuTakesNoCharge(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        List<Lend> lends = List.of(
                new Lend(ModItems.AMPLIFY_EFFECT_GU_4.get(), ModItems.ROAMING_ZOMBIE_GU_2.get()),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_3.get(), ModItems.HAIRY_ZOMBIE_GU_3.get()),
                new Lend(ModItems.AMPLIFY_EFFECT_GU_5.get(), ModItems.HOPPING_ZOMBIE_GU_4.get()));

        for (Lend lend : lends) {
            String label = lend.amplifier() + " on " + lend.target();
            assertSame(GuAmplify.NONE, row(lend.target()).getAmplify());
            long essence = refillTo(player);

            assertNull(lend(player, lend.amplifier(), lend.target()), label + " put a charge");
            assertEquals(essence, ApertureEssenceService.getSpendable(player), label + " took essence");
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
            Item gu = amplifiers[at];
            GuRow row = row(gu);
            GuTagSet tags = row.getTags();
            assertEquals(GuPath.RULE, tags.path());
            assertEquals(GuType.AMPLIFY, tags.type());
            assertEquals(Set.of(GuUse.ACTIVE), tags.uses());
            assertEquals(GuRaise.DAILY_MID, tags.raise());
            assertEquals(GuTarget.GU, tags.target());
            assertEquals(GuAmplify.NONE, tags.amplify());
            assertEquals(InputProfile.WHEEL, row.getForm().getInput());
            assertEquals(essence[at], CastFlow.getUseEssence(row), gu + " essence");
            assertEquals(Ticks.SECOND, row.getCooldownTicks(), gu + " cooldown");
            assertEquals(days[at], row.getRaise().getSatietyCap(row.getRank()), gu + " days");
            assertEquals(10, row.getRaise().getUsesPerDay(), gu + " uses a day");
            assertEquals(3, row.getRaise().getOverdraft(), gu + " overdraft");
            assertEquals(at + 2, AmplifyCharge.getFactor(row.getRank()), gu + " factor");
            assertEquals(at + 2.0D, row.getForm().getNumbers(row.getRank()).get("factor"), 0.0D);
        }
        helper.succeed();
    }
    //endregion

    //region casting it [催动]
    @GameTest(template = "empty9x9x9")
    public static void castingPaysEssenceAndOneMealOnceAndOnlyChargesTheTarget(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack amplifier = refined(ModItems.AMPLIFY_EFFECT_GU_3.get());
        ItemStack boar = refined(ModItems.FLOWER_BOAR_GU_1.get());
        long essence = ApertureEssenceService.getSpendable(player);
        int meals = hunger(amplifier);

        AmplifyCharge charge = assertNotNull(GameTestBuffs.amplify(player, amplifier, boar),
                () -> "the pick was refused");

        assertEquals(essence - MID_ESSENCE_RANK_THREE, ApertureEssenceService.getSpendable(player));
        assertEquals(1, used(amplifier));
        assertEquals(meals - 1, hunger(amplifier), "one meal, not more");
        assertEquals(charge, AmplifyCharge.get(boar), "the charge is not on the target stack");
        assertEquals(3, charge.factor());
        assertEquals(1, charge.usesLeft());
        assertEquals(Guzhenren.id("amplify_effect_gu_3"), charge.amplifier());
        assertNull(AmplifyCharge.get(amplifier), "the amplifier charged itself");
        assertEquals(0, used(boar), "the pick cast the target itself");
        assertFalse(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "the pick cast the target itself");
        assertEquals(Ticks.SECOND, cooldownLeft(player, GuType.AMPLIFY), "the amplifier took no one-second cooldown");
        assertTrue(player.getCooldowns().isOnCooldown(amplifier.getItem()), "the amplifier took no vanilla mirror");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aBoostedBuffRunsRankTimesAsLongAndCarriesTheAmplifiersRulePoints(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        Item amplifier = ModItems.AMPLIFY_EFFECT_GU_3.get();
        ItemStack boar = GameTestBuffs.amplified(player, amplifier, ModItems.FLOWER_BOAR_GU_1.get());
        int base = durationOf(boar.getItem());

        click(helper, player, boar);

        assertEquals(3L * base, TimedEffects.getBuffTicksLeft(player, ModEffects.FLOWER_BOAR_GU));
        PathEffect<TimedBuff> buff = assertNotNull(
                PathEffectService.find(player, ModPathEffectTypes.BUFF, stamp(boar.getItem()).source()),
                () -> "no buff effect");
        assertEquals(stamp(amplifier).paths().get(GuPath.RULE), buff.getMarks(GuPath.RULE));
        assertNull(AmplifyCharge.get(boar), "the one use was not spent");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anUnboostedBuffCarriesNoRulePoints(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack boar = hold(player, ModItems.FLOWER_BOAR_GU_1.get());

        click(helper, player, boar);

        assertEquals(durationOf(boar.getItem()), TimedEffects.getBuffTicksLeft(player, ModEffects.FLOWER_BOAR_GU));
        PathEffect<TimedBuff> buff = assertNotNull(
                PathEffectService.find(player, ModPathEffectTypes.BUFF, stamp(boar.getItem()).source()),
                () -> "no buff effect");
        assertEquals(PathMarks.NONE, buff.getMarks(GuPath.RULE), "a plain cast took rule points");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aTimedSkinRunsRankTimesAsLong(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack skin = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_2.get(),
                ModItems.JADE_SKIN_GU_1.get());
        int base = durationOf(skin.getItem());

        click(helper, player, skin);

        assertEquals(Skin.JADE_SKIN, BodyService.getSkin(player));
        assertEquals(2L * base, BodyService.getSkinTicksLeft(player));
        assertEquals(60L * Ticks.SECOND, base, "the jade skin base is 60 seconds");
        assertNull(AmplifyCharge.get(skin), "the one use was not spent");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aBoostedAllOutEffortRunsRankTimesAsLong(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.JIN, 1), "the jin was refused");
        assertEquals(0, PathStrengthService.getDurationBonus(player), "a human body lent a duration bonus");
        Item allOut = ModItems.ALL_OUT_EFFORT_GU_3.get();
        ItemStack gu = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(), allOut);
        int base = durationOf(allOut);

        click(helper, player, gu);

        assertEquals(3L * base, TimedEffects.getBuffTicksLeft(player, ModEffects.ALL_OUT_EFFORT_GU),
                "the buff does not last rank times its base");
        assertNull(AmplifyCharge.get(gu), "the one use was not spent");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theGreenBullAddsItsTenSecondsAfterTheMultiplier(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        assertTrue(PathStrengthService.grant(player, BeastStrength.GREEN_BULL), "the bull was refused");
        Item allOut = ModItems.ALL_OUT_EFFORT_GU_3.get();
        ItemStack gu = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(), allOut);
        int base = durationOf(allOut);

        click(helper, player, gu);

        assertEquals(3L * base + 10L * Ticks.SECOND,
                TimedEffects.getBuffTicksLeft(player, ModEffects.ALL_OUT_EFFORT_GU),
                "the bull's 10 seconds were multiplied or left out");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aVitalityLeafMultipliesItsDurationAndNotItsHealPerPulse(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        Item leafGu = ModItems.VITALITY_LEAF_GU_1.get();
        double perPulse = row(leafGu).getForm().getNumbers(row(leafGu).getRank()).get("heal_per_pulse");
        List<Item> amplifiers = List.of(ModItems.AMPLIFY_EFFECT_GU_2.get(), ModItems.AMPLIFY_EFFECT_GU_4.get(),
                ModItems.AMPLIFY_EFFECT_GU_5.get());
        long[] seconds = {64L, 128L, 160L};

        for (int at = 0; at < amplifiers.size(); at++) {
            Item amplifier = amplifiers.get(at);
            PathEffectService.removeType(player, ModPathEffectTypes.VITALITY_LEAF);
            ItemStack leaf = GameTestBuffs.amplified(player, amplifier, leafGu);

            click(helper, player, leaf);

            PathEffect<Float> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.VITALITY_LEAF),
                    () -> "no leaf effect under " + amplifier);
            assertEquals(perPulse, (double) effect.payload(), 0.0);
            assertEquals(seconds[at] * Ticks.SECOND, effect.getTicksLeft(player.level().getGameTime()),
                    () -> amplifier + " did not multiply the 32 s");
            assertTrue(leaf.isEmpty(), "the one-shot Gu stayed in the hand");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aMaliciousThoughtRunsRankTimesAsLong(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        Item malicious = ModItems.MALICIOUS_THOUGHT_GU_2.get();
        int base = durationOf(malicious);
        ItemStack gu = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(), malicious);

        click(helper, player, gu);

        PathEffect<TimedBuff> thought = assertNotNull(
                PathEffectService.find(player, ModPathEffectTypes.MALICIOUS_THOUGHT), () -> "no malicious thought");
        assertEquals(3L * base, thought.getTicksLeft(player.level().getGameTime()),
                "the malicious thought does not last rank times its base");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void everyCastOfTheTargetSpendsOneUseEvenAMissAndARefusedOneSpendsNone(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack moonlight = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_2.get(),
                ModItems.MOONLIGHT_GU_1.get());
        assertEquals(HIGH_ATTACK_USES, chargeOn(moonlight).usesLeft());

        click(helper, player, moonlight);
        assertEquals(HIGH_ATTACK_USES - 1, chargeOn(moonlight).usesLeft(), "a blade at nothing did not spend a use");
        assertEquals(1, used(moonlight));

        clearCooldown(player, moonlight);
        click(helper, player, moonlight);
        assertEquals(HIGH_ATTACK_USES - 2, chargeOn(moonlight).usesLeft());

        clearCooldown(player, moonlight);
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player));
        click(helper, player, moonlight);

        assertEquals(HIGH_ATTACK_USES - 2, chargeOn(moonlight).usesLeft(), "a refused cast spent a use");
        assertEquals(2, used(moonlight), "a refused cast took a meal");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theLastUseEndsTheChargeAndTheNextCastLandsPlain(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack boar = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_2.get(),
                ModItems.FLOWER_BOAR_GU_1.get());
        int base = durationOf(boar.getItem());

        click(helper, player, boar);

        assertNull(AmplifyCharge.get(boar), "the single use was not spent");
        assertEquals(base, GameTestGu.context(player, boar).scaleDuration(base), "a spent charge still scales");

        PathEffectService.removeType(player, ModPathEffectTypes.BUFF);
        clearCooldown(player, boar);
        ApertureEssenceService.refill(player);
        click(helper, player, boar);

        assertEquals(base, TimedEffects.getBuffTicksLeft(player, ModEffects.FLOWER_BOAR_GU),
                "the spent charge still doubled");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aChargeOnlyTouchesTheGuItWasPickedFor(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack moonlight = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(),
                ModItems.MOONLIGHT_GU_1.get());
        ItemStack moonglow = inSlot(player, 4, ModItems.MOONGLOW_GU_2.get());

        assertEquals(18.0D, GameTestGu.context(player, moonlight).scaleAttack(6.0F), 0.0);
        assertEquals(10.0D, GameTestGu.context(player, moonglow).scaleAttack(10.0F), 0.0);
        assertNull(AmplifyCharge.get(moonglow));
        player.getInventory().selected = 4;

        click(helper, player, moonglow);

        assertEquals(1, used(moonglow));
        assertEquals(HIGH_ATTACK_USES, chargeOn(moonlight).usesLeft(), "another Gu's cast spent the charge");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSecondStackOfTheSameGuDrawsNothingFromTheCharge(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack first = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_2.get(),
                ModItems.MOONLIGHT_GU_1.get());
        ItemStack second = inSlot(player, 5, ModItems.MOONLIGHT_GU_1.get());
        assertNull(AmplifyCharge.get(second), "the charge spread to a second stack");

        player.getInventory().selected = 5;
        click(helper, player, second);

        assertEquals(1, used(second));
        assertEquals(HIGH_ATTACK_USES, chargeOn(first).usesLeft(), "the second stack drew on the first's charge");
        assertEquals(6.0D, GameTestGu.context(player, second).scaleAttack(6.0F), 0.0);
        assertEquals(12.0D, GameTestGu.context(player, first).scaleAttack(6.0F), 0.0);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aChargedTargetRefusesASecondChargeAndBillsNothing(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack moonlight = refined(ModItems.MOONLIGHT_GU_1.get());
        AmplifyCharge first = assertNotNull(GameTestBuffs.amplify(player,
                refined(ModItems.AMPLIFY_EFFECT_GU_3.get()), moonlight), () -> "no first charge");
        clearCooldown(player, GuType.AMPLIFY);
        ItemStack second = refined(ModItems.AMPLIFY_EFFECT_GU_4.get());
        long essence = refillTo(player);

        assertNull(GameTestBuffs.amplify(player, second, moonlight), "a second charge went over an unspent one");

        assertEquals(first, AmplifyCharge.get(moonlight), "the unspent charge was changed");
        assertEquals(3, first.factor());
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "the refused amplifier paid essence");
        assertEquals(0, used(second), "the refused amplifier took a meal");
        assertEquals(0, cooldownLeft(player, GuType.AMPLIFY), "the refused amplifier started its cooldown");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aChargeOnTheTargetSurvivesADayTurnAndARelog(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack moonlight = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_4.get(),
                ModItems.MOONLIGHT_GU_1.get());
        AmplifyCharge charge = chargeOn(moonlight);

        GameTestGu.turnDay(player);
        assertEquals(charge, AmplifyCharge.get(moonlight), "the day turn touched the charge");

        ServerPlayer back = GameTestPlayers.relog(helper, player);
        ItemStack held = back.getMainHandItem();
        assertTrue(held.is(ModItems.MOONLIGHT_GU_1.get()), "the Moonlight Gu left the hand over the relog");
        assertEquals(charge, AmplifyCharge.get(held), "the charge did not come back with the stack");
        helper.succeed();
    }
    //endregion

    //region the exits [催动出口]
    @GameTest(template = "empty9x9x9")
    public static void theAttackExitMultipliesOnlyAnAttackMarkedChargedGu(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack moonlight = refined(ModItems.MOONLIGHT_GU_1.get());
        assertEquals(6.0D, GameTestGu.context(player, moonlight).scaleAttack(6.0F), 0.0);

        assertNotNull(GameTestBuffs.attach(refined(ModItems.AMPLIFY_EFFECT_GU_5.get()), moonlight),
                () -> "no charge");

        CastContext context = GameTestGu.context(player, moonlight);
        assertEquals(30.0D, context.scaleAttack(6.0F), 0.0);
        assertEquals(7.0D, context.scaleShield(7.0F), 0.0);
        assertEquals(600, context.scaleDuration(600), "an attack Gu read the duration exit");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theShieldExitMultipliesOnlyAShieldMarkedChargedGu(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack mugwort = refined(ModItems.HEAVENLY_MUGWORT_GU_3.get());
        assertSame(GuAmplify.SHIELD, row(mugwort).getAmplify());

        assertNotNull(GameTestBuffs.attach(refined(ModItems.AMPLIFY_EFFECT_GU_3.get()), mugwort), () -> "no charge");

        CastContext context = GameTestGu.context(player, mugwort);
        assertEquals(540.0D, context.scaleShield(180.0F), 0.0);
        assertEquals(7.0D, context.scaleAttack(7.0F), 0.0);
        assertEquals(600, context.scaleDuration(600), "a shield Gu read the duration exit");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theDurationExitMultipliesOnlyADurationMarkedChargedGu(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack boar = refined(ModItems.FLOWER_BOAR_GU_1.get());
        ItemStack light = refined(ModItems.LITTLE_LIGHT_GU_1.get());
        assertSame(GuAmplify.DURATION, row(boar).getAmplify());
        assertEquals(600, GameTestGu.context(player, boar).scaleDuration(600));

        assertNotNull(GameTestBuffs.attach(refined(ModItems.AMPLIFY_EFFECT_GU_4.get()), boar), () -> "no charge");

        CastContext context = GameTestGu.context(player, boar);
        assertEquals(2_400, context.scaleDuration(600));
        assertEquals(7.0D, context.scaleAttack(7.0F), 0.0);
        assertEquals(Integer.MAX_VALUE, context.scaleDuration(Integer.MAX_VALUE / 2));
        assertEquals(600, GameTestGu.context(player, light).scaleDuration(600), "an uncharged Gu was multiplied");
        assertEquals(Guzhenren.id("amplify_effect_gu_4"), context.getAmplifier());
        assertNull(GameTestGu.context(player, light).getAmplifier());
        helper.succeed();
    }
    //endregion

    //region the refusals [拒绝]
    @GameTest(template = "empty9x9x9")
    public static void aHigherRankUnrefinedUnmarkedOrChargedTargetIsRefusedAndNothingIsBilled(
            GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack charged = refined(ModItems.FLOWER_BOAR_GU_1.get());
        assertNotNull(GameTestBuffs.attach(refined(ModItems.AMPLIFY_EFFECT_GU_2.get()), charged),
                () -> "the charged target was not set up");
        long essence = ApertureEssenceService.getSpendable(player);
        ItemStack low = refined(ModItems.AMPLIFY_EFFECT_GU_2.get());
        ItemStack high = refined(ModItems.AMPLIFY_EFFECT_GU_5.get());

        assertNull(GameTestBuffs.amplify(player, low, refined(ModItems.ALL_OUT_EFFORT_GU_3.get())));
        assertNull(GameTestBuffs.amplify(player, high, new ItemStack(ModItems.FLOWER_BOAR_GU_1.get())));
        assertNull(GameTestBuffs.amplify(player, high, refined(ModItems.AMPLIFY_EFFECT_GU_2.get())));
        assertNull(GameTestBuffs.amplify(player, high, refined(ModItems.PRIMEVAL_ELDER_GU_1.get())));
        assertNull(GameTestBuffs.amplify(player, high, refined(ModItems.BRONZE_SKIN_GU_1.get())));
        assertNull(GameTestBuffs.amplify(player, high, charged), "a target with an unspent charge was charged again");

        assertEquals(essence, ApertureEssenceService.getSpendable(player), "a refused pick paid essence");
        assertEquals(0, used(low));
        assertEquals(0, used(high));
        assertEquals(2, chargeOn(charged).factor(), "the unspent charge was replaced");
        assertEquals(0, cooldownLeft(player, GuType.AMPLIFY), "a refused pick took a cooldown");
        assertFalse(player.getCooldowns().isOnCooldown(low.getItem()), "a refused pick took a vanilla cooldown");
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
        assertEquals(0, cooldownLeft(player, GuType.AMPLIFY), "a refused use took a cooldown");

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
    public static void aWheelPickChargesTheChosenHotbarGuAndLandsNothingYet(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack amplifier = hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_3.get());
        ItemStack boar = inSlot(player, 2, ModItems.FLOWER_BOAR_GU_1.get());
        long essence = ApertureEssenceService.getSpendable(player);

        ClientIntents.amplifyPick(player, 2);

        assertNotNull(AmplifyCharge.get(boar), () -> "the pick put no charge");
        assertEquals(essence - MID_ESSENCE_RANK_THREE, ApertureEssenceService.getSpendable(player));
        assertEquals(1, used(amplifier));
        assertEquals(0, used(boar));
        assertFalse(player.hasEffect(ModEffects.FLOWER_BOAR_GU), "the pick cast the target");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWheelPickChargesAOneShotGuWithoutSpendingIt(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_2.get());
        ItemStack leaf = new ItemStack(ModItems.VITALITY_LEAF_GU_1.get());
        player.getInventory().setItem(4, leaf);

        ClientIntents.amplifyPick(player, 4);

        assertNotNull(AmplifyCharge.get(leaf), () -> "no charge on a one-shot Gu");
        assertFalse(leaf.isEmpty(), "the pick spent the one-shot Gu");
        assertFalse(player.hasEffect(ModEffects.VITALITY_LEAF_GU), "the pick cast the one-shot Gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWheelPickOfNoGoodSlotOrWithoutAnAmplifierInHandLandsNothing(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack low = hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_2.get());
        ItemStack higher = inSlot(player, 1, ModItems.ALL_OUT_EFFORT_GU_3.get());
        ItemStack hotbar = inSlot(player, 3, ModItems.FLOWER_BOAR_GU_1.get());
        ItemStack bag = inSlot(player, 9, ModItems.FLOWER_BOAR_GU_1.get());
        ItemStack offhand = refined(ModItems.FLOWER_BOAR_GU_1.get());
        player.setItemInHand(InteractionHand.OFF_HAND, offhand);
        long essence = ApertureEssenceService.getSpendable(player);

        for (int slot : new int[] {1, player.getInventory().selected, 5, 9, 40, -1}) {
            ClientIntents.amplifyPick(player, slot);
        }

        for (ItemStack stack : List.of(low, higher, hotbar, bag, offhand)) {
            assertNull(AmplifyCharge.get(stack), "a bad pick landed on " + stack);
        }
        assertEquals(essence, ApertureEssenceService.getSpendable(player));
        assertEquals(0, used(low));

        hold(player, InteractionHand.MAIN_HAND, ModItems.FLOWER_BOAR_GU_1.get());
        ClientIntents.amplifyPick(player, 3);
        assertNull(AmplifyCharge.get(hotbar), "picked with no amplifier");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSurvivalPickOnAnEmptyPoolLandsNothing(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        ItemStack amplifier = hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_3.get());
        ItemStack boar = inSlot(player, 2, ModItems.FLOWER_BOAR_GU_1.get());
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player));

        ClientIntents.amplifyPick(player, 2);

        assertNull(AmplifyCharge.get(boar), "charged without any essence");
        assertEquals(0, used(amplifier));
        assertEquals(0L, ApertureEssenceService.getSpendable(player));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCreativePickOnAnEmptyPoolStillChargesAndTakesNone(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        player.getAbilities().instabuild = true;
        hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_3.get());
        ItemStack boar = inSlot(player, 2, ModItems.FLOWER_BOAR_GU_1.get());
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player));

        ClientIntents.amplifyPick(player, 2);

        assertNotNull(AmplifyCharge.get(boar), () -> "creative was refused");
        assertEquals(0L, ApertureEssenceService.getSpendable(player), "a creative pick took essence");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCreativePickChargesAOneShotGuWithNoEssence(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        player.getAbilities().instabuild = true;
        hold(player, InteractionHand.MAIN_HAND, ModItems.AMPLIFY_EFFECT_GU_2.get());
        ItemStack leaf = new ItemStack(ModItems.VITALITY_LEAF_GU_1.get());
        player.getInventory().setItem(4, leaf);
        ApertureEssenceService.consume(player, ApertureEssenceService.getSpendable(player));

        ClientIntents.amplifyPick(player, 4);

        assertNotNull(AmplifyCharge.get(leaf), () -> "creative was refused");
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

        assertNotNull(AmplifyCharge.get(boar), () -> "the stones were not enough");
        assertTrue(stones.isEmpty(), "the top-up did not pour every stone into the pool");
        assertEquals(200L * 100L - MID_ESSENCE_RANK_THREE, ApertureEssenceService.getSpendable(player));
        helper.succeed();
    }
    //endregion

    //region the satiety [饱食度]
    @GameTest(template = "empty9x9x9")
    public static void anAmplifierOnItsLastOverdraftLandsTheChargeThenStarves(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = awakened(helper, inbox);
        ItemStack amplifier = spent(refined(ModItems.AMPLIFY_EFFECT_GU_2.get()));
        ItemStack leaf = new ItemStack(ModItems.VITALITY_LEAF_GU_1.get());
        int base = durationOf(leaf.getItem());

        AmplifyCharge charge = assertNotNull(GameTestBuffs.amplify(player, amplifier, leaf),
                () -> "the last overdraft refused the pick");

        assertEquals(2, charge.factor());
        assertTrue(amplifier.isEmpty(), "the starved amplifier stayed in the hand");
        assertTrue(starved(inbox), "no starved message");
        player.getInventory().selected = 1;
        click(helper, player, leaf);
        PathEffect<Float> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.VITALITY_LEAF),
                () -> "the charge died with its amplifier");
        assertEquals(2L * base, effect.getTicksLeft(player.level().getGameTime()),
                "the charge died with its amplifier");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aConsumableTargetLosesItsChargeWithTheStack(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, null);
        Item leafGu = ModItems.VITALITY_LEAF_GU_1.get();
        int base = durationOf(leafGu);
        ItemStack leaf = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_3.get(), leafGu);

        click(helper, player, leaf);

        assertTrue(leaf.isEmpty(), "the one-shot Gu stayed in the hand");
        PathEffectService.removeType(player, ModPathEffectTypes.VITALITY_LEAF);
        ItemStack next = new ItemStack(leafGu);
        player.setItemInHand(InteractionHand.MAIN_HAND, next);
        click(helper, player, next);

        PathEffect<Float> effect = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.VITALITY_LEAF),
                () -> "the next leaf did not land");
        assertEquals(base, effect.getTicksLeft(player.level().getGameTime()),
                "the next leaf inherited the spent stack's charge");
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
        Item item = ModItems.AMPLIFY_EFFECT_GU_4.get();
        List<Component> tooltip = new ArrayList<>();

        item.appendHoverText(refined(item), Item.TooltipContext.EMPTY, tooltip, GameTestTooltips.SHIFT);

        TranslatableContents last = (TranslatableContents) tooltip.getLast().getContents();
        assertEquals("guzhenren.item.gu.amplify_factor", last.getKey());
        assertEquals(4, last.getArgs()[0]);
        assertFalse(tooltip.stream().anyMatch(line -> line.getContents() instanceof TranslatableContents contents
                && contents.getKey().equals("guzhenren.item.gu.amplifies")), "the offhand line is gone");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aChargedTargetsTooltipNamesTheFactorAndTheUsesLeft(GameTestHelper helper) {
        ItemStack moonlight = refined(ModItems.MOONLIGHT_GU_1.get());
        assertFalse(chargeLine(moonlight) != null, "an uncharged Gu showed a charge line");
        assertNotNull(GameTestBuffs.attach(refined(ModItems.AMPLIFY_EFFECT_GU_4.get()), moonlight),
                () -> "no charge");

        TranslatableContents line = assertNotNull(chargeLine(moonlight), () -> "the charged Gu shows no charge line");

        assertEquals(List.of(4, HIGH_ATTACK_USES), List.of(line.getArgs()), "the line does not read ×4 with 20 left");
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

    /** 以全新的功倍蛊与目标走一次轮盘入口；功倍形态的冷却先清掉（四只功倍蛊共用），免得同一刻连续催动被挡。 */
    private static @Nullable AmplifyCharge lend(ServerPlayer player, Item amplifier, Item target) {
        ApertureEssenceService.refill(player);
        clearCooldown(player, GuType.AMPLIFY);
        return GameTestBuffs.amplify(player, refined(amplifier), refined(target));
    }

    private static AmplifyCharge chargeOn(ItemStack stack) {
        return assertNotNull(AmplifyCharge.get(stack), () -> "no charge on " + stack);
    }

    private static int durationOf(Item gu) {
        GuRow row = row(gu);
        return (int) row.getForm().getNumbers(row.getRank()).get(DURATION_TICKS);
    }

    private static EffectStamp stamp(Item gu) {
        return assertNotNull(EffectStamp.of(gu), () -> gu + " declares no path effect");
    }

    private static @Nullable TranslatableContents chargeLine(ItemStack stack) {
        List<Component> tooltip = new ArrayList<>();
        stack.getItem().appendHoverText(stack, Item.TooltipContext.EMPTY, tooltip, TooltipFlag.NORMAL);
        return tooltip.stream()
                .map(Component::getContents)
                .filter(contents -> contents instanceof TranslatableContents translatable
                        && translatable.getKey().equals(TOOLTIP_CHARGE))
                .map(TranslatableContents.class::cast)
                .findFirst().orElse(null);
    }
}
