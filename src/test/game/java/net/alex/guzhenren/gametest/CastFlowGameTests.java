package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Refusals;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.clock.TimeFlow;
import net.alex.guzhenren.item.gu.engine.cast.CastFlow;
import net.alex.guzhenren.item.gu.form.EffectNumbers;
import net.alex.guzhenren.item.gu.form.InputProfile;
import net.alex.guzhenren.item.gu.form.shared.TimedEffects;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.row.GuRows;
import net.alex.guzhenren.item.gu.stack.AmplifyCharge;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.awakened;
import static net.alex.guzhenren.gametest.GameTestGu.click;
import static net.alex.guzhenren.gametest.GameTestGu.cooldownLeft;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.row;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 催动流程（{@code CastFlow}）的冷却：限时增益类下属形态的冷却等于效果时长（形态构造的时长与 {@code GuType} 的冷却阶梯
 * 各自声明，漏一行时其余测试仍全绿，故在此逐只钉住）；冷却按「玩家 × {@link GuType}」记在玩家附件上，冷却内再点被拒、
 * 不付真元、不记饱食度，并补回原版冷却镜像；重登时 {@code PlayerDataService.onJoin} 按附件把镜像补回；一次性蛊没有冷
 * 却，只有 5 刻系统级输入保护（{@link CastFlow#INPUT_GUARD_TICKS}）：用掉一只，全部一次性蛊的原版冷却一起挂上，其余蛊
 * 不挂，两更蛊在身也不缩短。挂着功倍增幅的目标蛊照付它自己的单次真元
 * （{@link CastFlow#getUseEssence}），功倍蛊的价钱在挂增幅那次已付清。只被动的蛊手持右键被拒时，只启动最高一只的
 * （自力更生蛊、苦力蛊）吞下点击、不交副手，叠加的天元宝莲族放行；真元不足先报真元不足，补满后才报「该蛊自动生效」。
 * 被动蛊其余归 {@link SelfRelianceGameTests}、{@link HardshipStrengthGameTests}。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CastFlowGameTests {
    private static final List<GuType> TIMED_BUFFS = List.of(GuType.CRASH, GuType.TEMPORARY_BEAST_STRENGTH,
            GuType.TEMPORARY_STRENGTH, GuType.CRIT_BOOST, GuType.CHARGED_PUNCH, GuType.RANGED_PUNCH);
    private static final String DURATION_TICKS = "duration_ticks";
    private static final int FLOWER_BOAR_TICKS = 600;
    private static final long FLOWER_BOAR_ESSENCE = 40L;

    private CastFlowGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void everyTimedBuffGuCoolsForItsDuration(GameTestHelper helper) {
        for (GuType type : TIMED_BUFFS) {
            List<Item> items = GuRows.getItems(type);
            assertTrue(!items.isEmpty(), () -> "no " + type + " Gu is registered");
            for (Item item : items) {
                GuRow row = row(item);
                EffectNumbers numbers = row.getForm().getNumbers(row.getRank());
                assertTrue(numbers.has(DURATION_TICKS), () -> item + " declares no duration");
                int duration = (int) numbers.get(DURATION_TICKS);
                assertTrue(duration > 0, () -> item + " has no duration");
                assertEquals(duration, row.getCooldownTicks(), () -> item + " cools other than its duration");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aUseCoolsForItsDurationAndAClickInsideIsRefused(GameTestHelper helper) {
        ServerPlayer player = awakened(GameTestPlayers.survival(helper, "gzr-cast-flow-gametest").onGround(),
                Rank.ONE);
        ItemStack stack = hold(player, ModItems.FLOWER_BOAR_GU_1.get());

        click(helper, player, stack);
        assertTrue(TimedEffects.hasBuff(player, ModEffects.FLOWER_BOAR_GU), "the use did not land");
        assertEquals(FLOWER_BOAR_TICKS, cooldownLeft(player, GuType.TEMPORARY_BEAST_STRENGTH),
                "the cooldown is not the 30 s duration");
        assertTrue(player.getCooldowns().isOnCooldown(stack.getItem()), "the use left no vanilla mirror");
        long essence = ApertureEssenceService.getSpendable(player);

        player.getCooldowns().removeCooldown(stack.getItem());
        click(helper, player, stack);

        assertEquals(essence, ApertureEssenceService.getSpendable(player), "a click inside the cooldown paid");
        assertEquals(1, used(stack), "a click inside the cooldown took a use");
        assertTrue(player.getCooldowns().isOnCooldown(stack.getItem()), "the refusal did not restore the mirror");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theCooldownOutlivesARelogAndIsMirroredOnJoin(GameTestHelper helper) {
        ServerPlayer player = awakened(GameTestPlayers.survival(helper, "gzr-gu-cooldown-relog").onGround(), Rank.ONE);
        click(helper, player, hold(player, ModItems.FLOWER_BOAR_GU_1.get()));

        ServerPlayer back = GameTestPlayers.relog(helper, player);
        ItemStack stack = back.getMainHandItem();
        assertTrue(stack.is(ModItems.FLOWER_BOAR_GU_1.get()), "the Flower Boar Gu left the hand over the relog");
        assertTrue(cooldownLeft(back, GuType.TEMPORARY_BEAST_STRENGTH) > 0,
                "the cooldown did not come back with the player");
        assertTrue(back.getCooldowns().isOnCooldown(stack.getItem()), "the join did not mirror the cooldown");
        long essence = ApertureEssenceService.getSpendable(back);

        click(helper, back, stack);

        assertEquals(essence, ApertureEssenceService.getSpendable(back), "the relog let a use through the cooldown");
        assertEquals(1, used(stack), "the relog let a use through the cooldown");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aRefusedClickOnAPassiveOnlyGuIsKeptButTheLotusLetsItGo(GameTestHelper helper) {
        ServerPlayer player = awakened(GameTestPlayers.survival(helper, "gzr-passive-click-kept").onGround(),
                Rank.FOUR);
        for (Item kept : List.of(ModItems.SELF_RELIANCE_GU_2.get(), ModItems.HARDSHIP_STRENGTH_GU_4.get())) {
            ItemStack stack = hold(player, kept);
            InteractionResult result = stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult();
            assertEquals(InteractionResult.CONSUME, result, kept + " let its refused click reach the offhand");
        }
        for (Item lotus : List.of(ModItems.HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3.get(),
                ModItems.HEAVENLY_ESSENCE_TREASURE_MONARCH_LOTUS_GU_4.get())) {
            ItemStack stack = hold(player, lotus);
            InteractionResult result = stack.use(helper.getLevel(), player, InteractionHand.MAIN_HAND).getResult();
            assertEquals(InteractionResult.FAIL, result, lotus + " kept its refused click from the offhand");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aPassiveOnlyClickNamesTheEssenceShortfallBeforeTheAutoEffect(GameTestHelper helper) {
        List<Object> sent = new ArrayList<>();
        ServerPlayer player = awakened(GameTestPlayers.survival(helper, "gzr-passive-click-order").outbox(sent)
                .onGround(), Rank.TWO);
        ItemStack stack = hold(player, ModItems.SELF_RELIANCE_GU_2.get());
        ApertureEssenceService.set(player, ApertureData.PRIMARY, 0L);

        sent.clear();
        click(helper, player, stack);
        assertTrue(says(sent, Refusals.ESSENCE), "a poor click did not name the essence shortfall");
        assertFalse(says(sent, Refusals.AUTO_EFFECT), "a poor click named the auto effect first");

        ApertureEssenceService.refill(player);
        sent.clear();
        click(helper, player, stack);
        assertTrue(says(sent, Refusals.AUTO_EFFECT), "a paid-up click did not name the auto effect");
        assertEquals(0, used(stack), "a refused hand use took a use");
        helper.succeed();
    }

    private static boolean says(List<Object> sent, String key) {
        return sent.stream().anyMatch(packet -> packet instanceof ClientboundSystemChatPacket(Component text,
                boolean overlay) && overlay && text.getContents() instanceof TranslatableContents content
                && content.getKey().equals(key));
    }

    @GameTest(template = "empty9x9x9")
    public static void aOneShotGuGuardsEveryOneShotGuForFiveTicks(GameTestHelper helper) {
        ServerPlayer player = awakened(GameTestPlayers.survival(helper, "gzr-gu-one-shot").onGround(), Rank.ONE);
        assertEquals(5, CastFlow.INPUT_GUARD_TICKS, "the input guard is not a quarter second");

        assertGuardRuns(helper, player, CastFlow.INPUT_GUARD_TICKS);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSecondWatchLayerLeavesTheInputGuardAtFiveTicks(GameTestHelper helper) {
        ServerPlayer player = awakened(GameTestPlayers.survival(helper, "gzr-gu-one-shot-watch").onGround(),
                Rank.FOUR);
        ItemStack watch = new ItemStack(ModItems.SECOND_WATCH_GU_4.get());
        TimedEffects.grantWatch(GameTestGu.context(player, watch), ModEffects.SECOND_WATCH_GU, 600L);
        assertTrue(TimeFlow.getSelfRate(player) > TimeFlow.NORMAL_RATE, "the Second Watch layer sped nothing");

        assertGuardRuns(helper, player, CastFlow.INPUT_GUARD_TICKS);
        helper.succeed();
    }

    // Uses one Casual Gu and counts the vanilla cooldown down: every one-shot Gu waits, a Gu that is not one-shot does
    // not.
    private static void assertGuardRuns(GameTestHelper helper, ServerPlayer player, int ticks) {
        Item casual = ModItems.CASUAL_GU_1.get();
        Item hope = ModItems.HOPE_GU.get();
        Item boar = ModItems.FLOWER_BOAR_GU_1.get();
        assertEquals(InputProfile.INSTANT, row(casual).getForm().getInput(), "the Casual Gu is no one-press Gu");
        ItemStack stack = new ItemStack(casual);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);

        click(helper, player, stack);

        assertTrue(stack.isEmpty(), "the one-shot Gu outlived its use");
        assertEquals(0, cooldownLeft(player, GuType.THOUGHT_GENERATION), "the one-shot Gu started a type cooldown");
        ItemCooldowns cooldowns = player.getCooldowns();
        assertFalse(cooldowns.isOnCooldown(boar), "the input guard reached a Gu that is not one-shot");
        for (int tick = 1; tick < ticks; tick++) {
            cooldowns.tick();
            assertTrue(cooldowns.isOnCooldown(casual), "the input guard ended at tick " + tick);
            assertTrue(cooldowns.isOnCooldown(hope), "the shared input guard ended at tick " + tick);
        }
        cooldowns.tick();
        assertFalse(cooldowns.isOnCooldown(casual), "the input guard ran past " + ticks + " ticks");
        assertFalse(cooldowns.isOnCooldown(hope), "the shared input guard ran past " + ticks + " ticks");
    }

    @GameTest(template = "empty9x9x9")
    public static void aChargedTargetPaysItsOwnPrice(GameTestHelper helper) {
        ServerPlayer player = awakened(GameTestPlayers.survival(helper, "gzr-gu-charged-price").onGround(), Rank.FIVE);
        ItemStack boar = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_5.get(),
                ModItems.FLOWER_BOAR_GU_1.get());
        assertEquals(FLOWER_BOAR_ESSENCE, CastFlow.getUseEssence(row(boar)), "the Flower Boar Gu costs other than 40");
        long essence = ApertureEssenceService.getSpendable(player);

        click(helper, player, boar);

        assertTrue(AmplifyCharge.get(boar) == null, "the cast did not spend the charge");
        assertEquals(essence - FLOWER_BOAR_ESSENCE, ApertureEssenceService.getSpendable(player),
                "a charged cast paid other than the target's own price");
        helper.succeed();
    }
}
