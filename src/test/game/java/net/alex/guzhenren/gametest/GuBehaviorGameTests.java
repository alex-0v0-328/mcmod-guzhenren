package net.alex.guzhenren.gametest;

import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.mortal.behavior.TimedBuffBehavior;
import net.alex.guzhenren.item.gu.mortal.behavior.TimedEffects;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;
import static net.alex.guzhenren.gametest.GameTestGu.awakened;
import static net.alex.guzhenren.gametest.GameTestGu.click;
import static net.alex.guzhenren.gametest.GameTestGu.cooldownLeft;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 规格第七节的唯一物品冷却：限时增益蛊的冷却等于时长（注册链未声明冷却即取时长，漏一行时其余测试仍全绿，故在此逐只钉
 * 住）；冷却内再点被拒、不付真元、不记饱食度；到期刻写在物品栈上，重登后原版冷却清空也照样挡住；一次性蛊冷却 10 tick。
 * 自动蛊归 {@link SelfRelianceGameTests}、{@link HardshipStrengthGameTests}。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuBehaviorGameTests {
    private static final int FLOWER_BOAR_TICKS = 600;
    private static final int ONE_SHOT_TICKS = 10;

    private GuBehaviorGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void everyTimedBuffGuCoolsForItsDuration(GameTestHelper helper) {
        List<MortalGuItem> buffs = ModItems.ITEMS.getEntries().stream()
                .map(DeferredHolder::get)
                .filter(item -> item instanceof MortalGuItem gu && gu.getBehavior(TimedBuffBehavior.class) != null)
                .map(MortalGuItem.class::cast)
                .toList();

        assertFalse(buffs.isEmpty(), "no buff Gu is registered");
        for (MortalGuItem gu : buffs) {
            int duration = gu.getGuProperties().getDurationTicks();
            assertTrue(duration > 0, () -> gu + " has no duration");
            assertEquals(duration, gu.getGuProperties().getCooldownTicks(), () -> gu + " cools other than its duration");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aUseCoolsForItsDurationAndAClickInsideIsRefused(GameTestHelper helper) {
        ServerPlayer player = awakened(GameTestPlayers.survival(helper, "gzr-gu-behavior-gametest").onGround(), Rank.ONE);
        ItemStack stack = hold(player, ModItems.FLOWER_BOAR_GU_1.get());

        click(helper, player, stack);
        assertTrue(TimedEffects.hasBuff(player, ModEffects.FLOWER_BOAR_GU), "the use did not land");
        assertEquals(FLOWER_BOAR_TICKS, cooldownLeft(player, stack), "the cooldown is not the 30 s duration");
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
    public static void theCooldownStampOutlivesARelog(GameTestHelper helper) {
        ServerPlayer player = awakened(GameTestPlayers.survival(helper, "gzr-gu-cooldown-relog").onGround(), Rank.ONE);
        click(helper, player, hold(player, ModItems.FLOWER_BOAR_GU_1.get()));

        ServerPlayer back = GameTestPlayers.relog(helper, player);
        ItemStack stack = back.getMainHandItem();
        assertTrue(stack.is(ModItems.FLOWER_BOAR_GU_1.get()), "the Flower Boar Gu left the hand over the relog");
        assertFalse(back.getCooldowns().isOnCooldown(stack.getItem()), "vanilla cooldowns came back from the save");
        assertTrue(cooldownLeft(back, stack) > 0, "the stamp did not come back with the stack");
        long essence = ApertureEssenceService.getSpendable(back);

        click(helper, back, stack);

        assertEquals(essence, ApertureEssenceService.getSpendable(back), "the relog let a use through the cooldown");
        assertEquals(1, used(stack), "the relog let a use through the cooldown");
        assertTrue(back.getCooldowns().isOnCooldown(stack.getItem()), "the stamp was not mirrored back");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aOneShotGuCoolsForTenTicks(GameTestHelper helper) {
        ServerPlayer player = awakened(GameTestPlayers.survival(helper, "gzr-gu-one-shot").onGround(), Rank.ONE);
        Item casual = ModItems.CASUAL_GU_1.get();
        ItemStack stack = new ItemStack(casual);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);

        click(helper, player, stack);

        assertTrue(stack.isEmpty(), "the one-shot Gu outlived its use");
        ItemCooldowns cooldowns = player.getCooldowns();
        for (int tick = 1; tick < ONE_SHOT_TICKS; tick++) {
            cooldowns.tick();
            assertTrue(cooldowns.isOnCooldown(casual), "the one-shot cooldown ended at tick " + tick);
        }
        cooldowns.tick();
        assertFalse(cooldowns.isOnCooldown(casual), "the one-shot cooldown ran past 10 ticks");
        helper.succeed();
    }
}
