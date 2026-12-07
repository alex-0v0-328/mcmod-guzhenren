package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.HardshipStrength;
import net.alex.guzhenren.gameplay.path.strength.HumanStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.strength.SelfRelianceHeal;
import net.alex.guzhenren.gameplay.path.strength.StrengthService;
import net.alex.guzhenren.item.gu.engine.passive.GuHeartbeat;
import net.alex.guzhenren.item.gu.form.restore.SelfReliance;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import static net.alex.guzhenren.gametest.GameTestGu.clearCooldown;
import static net.alex.guzhenren.gametest.GameTestGu.cooldownLeft;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.GameTestGu.inSlot;
import static net.alex.guzhenren.gametest.GameTestGu.refined;
import static net.alex.guzhenren.gametest.GameTestGu.spent;
import static net.alex.guzhenren.gametest.GameTestPlayers.starved;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 在线玩家自力更生蛊[Self Reliance Gu]自动回复测试。
 * <ul>
 *   <li>生命低于上限 75% 经被动心跳（{@code GuHeartbeat.tickPassive}）自行启动，只付一次催动代价；背包与空窍
 *       [Aperture]各一只算一份，存储的那只照样扣费并写回；两种转数只高转计入并付费。</li>
 *   <li>回复脉冲向 75% 递减，末跳停在 75%，窗口继续（按转 15/20/25 秒，青牛兽力再加 10 秒）。</li>
 *   <li>每跳再乘力量倍率 clamp(0.5 + 总力量点 ÷ 200, 0.5, 1.5)：无力量 0.5（二转首跳 25% → 26.5%），100 点 1.0（→ 28%），
 *       200 点 1.5（→ 29.5%）。</li>
 *   <li>状态一开就与蛊脱钩：蛊被拿走或饿死后照常脉冲到窗口结束，放回也不重启、不再扣费；只有死亡即停；「玩家 × 自力更生」
 *       冷却 60 秒（与窗口时长无关，各转共用）隔开两次启动；回复被取消时暂停；手动催动被拒且不扣费、不设冷却。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SelfRelianceGameTests {
    private SelfRelianceGameTests() {}

    private static final int BAG_SLOT = 9;
    private static final double HEALTH_DELTA = 1.0E-3D;
    private static final long RANK_TWO_ESSENCE = 320L;
    private static final long RANK_FOUR_ESSENCE = 20_480L;

    @GameTest(template = "empty9x9x9")
    public static void itStartsOnlyUnderThreeQuartersAndPaysOnce(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack gu = inSlot(player, BAG_SLOT, ModItems.SELF_RELIANCE_GU_2.get(), 26);
        long essence = ApertureEssenceService.getSpendable(player);

        player.setHealth(player.getMaxHealth() * 0.8F);
        GuHeartbeat.tickPassive(player);
        assertTrue(heal(player) == null, "it started above 75%");

        player.setHealth(player.getMaxHealth() * 0.7F);
        GuHeartbeat.tickPassive(player);
        GuHeartbeat.tickPassive(player);
        assertTrue(heal(player) != null, "it did not start under 75%");
        assertTrue(player.hasEffect(ModEffects.SELF_RELIANCE_GU), "the heal shows no icon");
        assertEquals(essence - RANK_TWO_ESSENCE, ApertureEssenceService.getSpendable(player), "not billed once");
        assertEquals(1, used(gu), "not one use of hunger");
        assertEquals(60 * Ticks.SECOND, cooldownLeft(player, gu), "the cooldown is not 60 seconds");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCopyInTheBagAndOneInAnApertureAreOneShare(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack carried = inSlot(player, BAG_SLOT, ModItems.SELF_RELIANCE_GU_2.get(), 26);
        store(player, refined(ModItems.SELF_RELIANCE_GU_2.get(), 26));
        long essence = ApertureEssenceService.getSpendable(player);
        player.setHealth(player.getMaxHealth() * 0.5F);

        GuHeartbeat.tickPassive(player);

        assertTrue(heal(player) != null, "nothing started");
        assertEquals(essence - RANK_TWO_ESSENCE, ApertureEssenceService.getSpendable(player), "billed twice");
        assertEquals(1, used(carried), "the bag copy, first in scan order, did not pay");
        assertEquals(0, used(stored(player)), "the stored copy paid as well");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aStoredCopyStartsAndIsWrittenBack(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        store(player, refined(ModItems.SELF_RELIANCE_GU_2.get(), 26));
        long essence = ApertureEssenceService.getSpendable(player);
        player.setHealth(player.getMaxHealth() * 0.5F);

        GuHeartbeat.tickPassive(player);

        assertTrue(heal(player) != null, "a stored copy did not start");
        assertEquals(essence - RANK_TWO_ESSENCE, ApertureEssenceService.getSpendable(player));
        assertEquals(1, used(stored(player)), "the stored copy's bill was not written back");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void ofTwoRanksOnlyTheHigherStartsAndPays(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack second = inSlot(player, BAG_SLOT, ModItems.SELF_RELIANCE_GU_2.get(), 26);
        ItemStack fourth = inSlot(player, BAG_SLOT + 1, ModItems.SELF_RELIANCE_GU_4.get(), 98);
        long essence = ApertureEssenceService.getSpendable(player);
        player.setHealth(player.getMaxHealth() * 0.5F);

        GuHeartbeat.tickPassive(player);

        PathEffect<SelfRelianceHeal> heal = assertNotNull(heal(player), () -> "nothing started");
        assertEquals(source(ModItems.SELF_RELIANCE_GU_4.get()), heal.source(), "the lower rank started");
        assertEquals(3, heal.payload().grade());
        assertEquals(essence - RANK_FOUR_ESSENCE, ApertureEssenceService.getSpendable(player), "not billed at rank IV");
        assertEquals(0, used(second), "the lower rank paid");
        assertEquals(1, used(fourth));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void thePulseTapersAndTheLastOneStopsAtThreeQuarters(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        inSlot(player, BAG_SLOT, ModItems.SELF_RELIANCE_GU_2.get(), 26);
        float max = player.getMaxHealth();
        player.setHealth(max * 0.25F);
        GuHeartbeat.tickPassive(player);

        pulse(player, 1);
        assertEquals(max * 0.265F, player.getHealth(), HEALTH_DELTA);
        player.setHealth(max * 0.575F);
        pulse(player, 2);
        assertEquals(max * 0.584375F, player.getHealth(), HEALTH_DELTA);

        pulseUntilHealed(player);
        assertEquals(max * 0.75F, player.getHealth(), HEALTH_DELTA);
        pulse(player, 401);
        assertEquals(max * 0.75F, player.getHealth(), HEALTH_DELTA);
        assertTrue(heal(player) != null, "the window ended with the heal");
        assertTrue(player.hasEffect(ModEffects.SELF_RELIANCE_GU), "the icon left before the window ran out");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theWindowIsFifteenSecondsByRankAndTheGreenBullAddsTen(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        inSlot(player, BAG_SLOT, ModItems.SELF_RELIANCE_GU_2.get(), 26);
        float max = player.getMaxHealth();
        player.setHealth(max * 0.5F);
        long now = player.level().getGameTime();
        GuHeartbeat.tickPassive(player);
        PathEffect<SelfRelianceHeal> heal = assertNotNull(heal(player), () -> "nothing started");
        assertEquals(now + 15L * Ticks.SECOND, heal.endTick(), "the rank-two window is not fifteen seconds");

        player.setHealth(max * 0.9F);
        SelfReliance.tick(player);
        assertTrue(heal(player) != null, "healing past 75% ended the window");

        PathEffectService.removeType(player, ModPathEffectTypes.SELF_RELIANCE);
        player.getInventory().setItem(BAG_SLOT, ItemStack.EMPTY);
        ItemStack fourth = inSlot(player, BAG_SLOT, ModItems.SELF_RELIANCE_GU_4.get(), 98);
        clearCooldown(player, fourth);
        assertTrue(PathStrengthService.grant(player, BeastStrength.GREEN_BULL), "the bull was refused");
        player.setHealth(max * 0.5F);
        now = player.level().getGameTime();
        GuHeartbeat.tickPassive(player);
        heal = assertNotNull(heal(player), () -> "the rank-four copy did not start");
        assertEquals(now + 25L * Ticks.SECOND + 10L * Ticks.SECOND, heal.endTick(),
                "the rank-four window with the bull is not thirty-five seconds");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void takingTheGuAwayLeavesTheHealRunningToItsEndAndPutsNothingBackOnTheBill(
            GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack gu = inSlot(player, BAG_SLOT, ModItems.SELF_RELIANCE_GU_2.get(), 26);
        long essence = ApertureEssenceService.getSpendable(player);
        float max = player.getMaxHealth();
        player.setHealth(max * 0.5F);
        GuHeartbeat.tickPassive(player);
        long end = assertNotNull(heal(player), () -> "nothing started").endTick();

        player.getInventory().setItem(BAG_SLOT, ItemStack.EMPTY);
        pulse(player, 1);
        assertTrue(heal(player) != null, "the heal ended with its last copy");
        assertTrue(player.getHealth() > max * 0.5F, "a heal without its Gu stopped pulsing");

        player.getInventory().setItem(BAG_SLOT, gu);
        clearCooldown(player, gu);
        GuHeartbeat.tickPassive(player);
        assertEquals(end, heal(player).endTick(), "putting the Gu back restarted the window");
        assertEquals(essence - RANK_TWO_ESSENCE, ApertureEssenceService.getSpendable(player), "a running heal billed");
        assertEquals(1, used(gu));

        PathEffectService.update(player, ModPathEffectTypes.SELF_RELIANCE, source(gu.getItem()),
                effect -> effect.withEndTick(player.level().getGameTime()));
        PathEffectService.tick(player);
        assertTrue(heal(player) == null, "the window did not end the heal");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aGuThatStarvesOnItsLastOverdraftStillLeavesTheHealRunning(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = awakened(helper, inbox);
        ItemStack gu = spent(inSlot(player, BAG_SLOT, ModItems.SELF_RELIANCE_GU_2.get(), 26));
        float max = player.getMaxHealth();
        player.setHealth(max * 0.5F);

        GuHeartbeat.tickPassive(player);

        assertTrue(gu.isEmpty(), "the Gu outlived its last overdraft");
        assertTrue(starved(inbox), "no starved message");
        assertTrue(heal(player) != null, "the heal went with its starved Gu");
        pulse(player, 1);
        assertTrue(player.getHealth() > max * 0.5F, "a heal without its Gu stopped pulsing");
        assertTrue(player.hasEffect(ModEffects.SELF_RELIANCE_GU), "the icon left with the Gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theTypeCooldownSpacesTwoStarts(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack gu = inSlot(player, BAG_SLOT, ModItems.SELF_RELIANCE_GU_2.get(), 26);
        long essence = ApertureEssenceService.getSpendable(player);
        float max = player.getMaxHealth();
        player.setHealth(max * 0.7F);
        GuHeartbeat.tickPassive(player);

        PathEffectService.removeType(player, ModPathEffectTypes.SELF_RELIANCE);
        assertTrue(heal(player) == null, "the window did not end");

        player.setHealth(max * 0.5F);
        player.getCooldowns().removeCooldown(gu.getItem());
        GuHeartbeat.tickPassive(player);
        assertTrue(heal(player) == null, "it started again inside its cooldown");
        assertEquals(essence - RANK_TWO_ESSENCE, ApertureEssenceService.getSpendable(player));
        assertEquals(1, used(gu));

        ItemStack third = inSlot(player, BAG_SLOT + 1, ModItems.SELF_RELIANCE_GU_3.get(), 26);
        player.getCooldowns().removeCooldown(third.getItem());
        GuHeartbeat.tickPassive(player);
        assertTrue(heal(player) == null, "a rank III copy started inside the rank II copy's cooldown");
        assertEquals(essence - RANK_TWO_ESSENCE, ApertureEssenceService.getSpendable(player), "the rank III copy paid");
        assertEquals(0, used(third), "the rank III copy paid hunger");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCancelledHealPausesTheHealWithoutEndingIt(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        inSlot(player, BAG_SLOT, ModItems.SELF_RELIANCE_GU_2.get(), 26);
        float max = player.getMaxHealth();
        player.setHealth(max * 0.25F);
        GuHeartbeat.tickPassive(player);

        Consumer<LivingHealEvent> block = event -> {
            if (event.getEntity() == player) event.setCanceled(true);
        };
        NeoForge.EVENT_BUS.addListener(block);
        try {
            pulse(player, 1);
            pulse(player, 2);
        } finally {
            NeoForge.EVENT_BUS.unregister(block);
        }
        assertEquals(max * 0.25F, player.getHealth(), HEALTH_DELTA);
        assertTrue(heal(player) != null, "a cancelled heal ended the round");

        pulse(player, 3);
        assertEquals(max * 0.265F, player.getHealth(), HEALTH_DELTA);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void thePulseScalesWithTheTotalStrengthPoints(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.JUN, 3), "the jun was refused");
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.TEN_JIN, 1), "the ten jin was refused");
        assertEquals(100, StrengthService.getStrengthPoints(player));
        inSlot(player, BAG_SLOT, ModItems.SELF_RELIANCE_GU_2.get(), 26);
        float max = player.getMaxHealth();
        player.setHealth(max * 0.25F);
        GuHeartbeat.tickPassive(player);

        pulse(player, 1);
        assertEquals(max * 0.28F, player.getHealth(), HEALTH_DELTA);

        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.JUN, 6), "the jun was refused");
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.TEN_JIN, 2), "the ten jin was refused");
        assertEquals(200, StrengthService.getStrengthPoints(player));
        player.setHealth(max * 0.25F);
        pulse(player, 2);
        assertEquals(max * 0.295F, player.getHealth(), HEALTH_DELTA);

        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.TEN_JUN, 1), "the ten jun was refused");
        player.setHealth(max * 0.25F);
        pulse(player, 3);
        assertEquals(max * 0.295F, player.getHealth(), HEALTH_DELTA);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void dyingStopsItAtOnce(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        inSlot(player, BAG_SLOT, ModItems.SELF_RELIANCE_GU_2.get(), 26);
        player.setHealth(player.getMaxHealth() * 0.5F);
        GuHeartbeat.tickPassive(player);

        player.setHealth(0.0F);
        pulse(player, 1);

        boolean ended = heal(player) == null;
        float health = player.getHealth();
        player.setHealth(player.getMaxHealth());
        assertTrue(ended, "the heal outlived its holder");
        assertEquals(0.0F, health, HEALTH_DELTA);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aHandUseOfSelfRelianceIsRefusedAndPaysNothing(GameTestHelper helper) {
        ServerPlayer player = awakened(helper);
        ItemStack gu = hold(player, ModItems.SELF_RELIANCE_GU_2.get(), 26);
        long essence = ApertureEssenceService.getSpendable(player);
        player.setHealth(player.getMaxHealth() * 0.5F);

        GameTestGu.click(helper, player, gu);

        assertTrue(heal(player) == null, "a hand use started the heal");
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "a refused hand use paid essence");
        assertEquals(0, used(gu), "a refused hand use paid hunger");
        assertEquals(0, cooldownLeft(player, gu), "a refused hand use took a cooldown");
        for (Item rank : List.of(ModItems.SELF_RELIANCE_GU_2.get(), ModItems.SELF_RELIANCE_GU_3.get(),
                ModItems.SELF_RELIANCE_GU_4.get())) {
            assertEquals(GuAmplify.NONE, GameTestGu.row(rank).getAmplify(), rank + " can still be amplified");
        }
        helper.succeed();
    }

    private static void pulseUntilHealed(ServerPlayer player) {
        for (int pulse = 10; pulse <= 400; pulse++) {
            pulse(player, pulse);
            if (!HardshipStrength.isHurt(player.getHealth(), player.getMaxHealth())) return;
        }
        throw new AssertionError("the heal never reached 75%");
    }

    private static void pulse(ServerPlayer player, int pulse) {
        player.tickCount = pulse * SelfReliance.PULSE_TICKS;
        SelfReliance.tick(player);
    }

    private static PathEffect<SelfRelianceHeal> heal(ServerPlayer player) {
        return PathEffectService.find(player, ModPathEffectTypes.SELF_RELIANCE);
    }

    private static void store(ServerPlayer player, ItemStack stack) {
        ApertureStorageService.set(player, 0, new ArrayList<>(List.of(stack)));
        assertEquals(1, ApertureStorageService.count(player, 0), "the aperture refused the copy");
    }

    private static ItemStack stored(ServerPlayer player) {
        return ApertureStorageService.getView(player, 0).getFirst();
    }

    private static ResourceLocation source(Item item) {
        return BuiltInRegistries.ITEM.getKey(item);
    }

    private static ServerPlayer awakened(GameTestHelper helper) { return awakened(helper, null); }

    private static ServerPlayer awakened(GameTestHelper helper, @Nullable List<Component> inbox) {
        return GameTestGu.awakened(
                GameTestPlayers.survival(helper, "gzr-self-reliance-gametest").inbox(inbox).onGround(), Rank.FIVE);
    }
}
