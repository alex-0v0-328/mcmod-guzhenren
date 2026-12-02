package net.alex.guzhenren.gametest;

import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.gameplay.rewind.ChunkRewindService;
import net.alex.guzhenren.gameplay.rewind.PlayerRewindData;
import net.alex.guzhenren.gameplay.rewind.PlayerSnapshot;
import net.alex.guzhenren.gameplay.rewind.RewindClock;
import net.alex.guzhenren.item.gu.mortal.path.time.AsBeforeGuItem;
import net.alex.guzhenren.item.gu.stack.GuDailyUses;
import net.alex.guzhenren.item.gu.tending.GuHunger;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredItem;
import static net.alex.guzhenren.gametest.GameTestGu.charge;
import static net.alex.guzhenren.gametest.GameTestPlayers.STAND;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 三种如故蛊[As Before Gu]。
 * <ul>
 *   <li>人如故[Man As Before Gu]无记忆或记忆不足一天则拒绝、零消耗，满一天则复原身体、记 1 次；每天 5 次，用完可透支 2
 *       次、第 3 次即力竭，每次透支让之后两天各少 1 次，罚期过后透支清零。</li>
 *   <li>江如故[River As Before Gu]陆上拒绝；山如故[Mountain As Before Gu]在 {@code mobGriefing} 关闭时拒绝，否则把远处
 *       区块复原为生成原貌。</li>
 *   <li>点击为真实 {@code use} + {@code finishUsingItem}；测试体在一 tick 内跑完，故记忆用过去时间戳预置；GameTest 群系
 *       非海非河，区块算陆地。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AsBeforeGuGameTests {
    private static final long MAN_COST = 163_840L;
    private static final int PER_DAY = 5;

    private AsBeforeGuGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void manGuRefusesWithoutAMemoryAndSpendsNothing(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = refined(player, ModItems.MAN_AS_BEFORE_GU_5);
        long essence = ApertureEssenceService.getSpendable(player);

        gu.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

        assertFalse(player.isUsingItem(), "no memory refuses before the charge starts");
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "a refusal spends no essence");
        assertEquals(PER_DAY, bar(gu).getLeft(gu), "a refusal spends no use");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void manGuRefusesAMemoryYoungerThanADay(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = refined(player, ModItems.MAN_AS_BEFORE_GU_5);
        long now = helper.getLevel().getGameTime();
        PlayerData.get(player).setRewind(PlayerRewindData.DEFAULT.with(PlayerSnapshot.capture(player, now - 1_000L)));

        gu.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

        assertFalse(player.isUsingItem(), "a memory younger than a day refuses");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void manGuRestoresTheBodyAndSpendsAPoint(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = refined(player, ModItems.MAN_AS_BEFORE_GU_5);
        long now = helper.getLevel().getGameTime();
        player.setHealth(player.getMaxHealth());
        PlayerData.get(player).setRewind(PlayerRewindData.DEFAULT
                .with(PlayerSnapshot.capture(player, now - RewindClock.DAY_TICKS)));
        player.setHealth(4.0F);
        long essence = ApertureEssenceService.getSpendable(player);

        charge(helper, player, gu);

        assertEquals(player.getMaxHealth(), player.getHealth(), 0.001);
        assertEquals(PER_DAY - 1, bar(gu).getLeft(gu), "a use counts one");
        assertEquals(essence - MAN_COST, ApertureEssenceService.getSpendable(player), "a use pays its essence");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void fiveUsesADayThenTwoOverdraftsThenTheThirdExhausts(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = refined(player, ModItems.MAN_AS_BEFORE_GU_5);
        GuHunger.DailyBar bar = bar(gu);

        for (int i = 0; i < PER_DAY; i++) assertFalse(bar.spendUse(player, gu, 1), "a paid use was forced");
        assertEquals(0, bar.getLeft(gu), "five uses empty the day");
        assertFalse(bar.isShortOfUse(player, gu, 2), "a doubled use could not take both overdrafts");
        assertTrue(bar.isShortOfUse(player, gu, 3), "a tripled use fit two overdrafts");
        assertFalse(bar.spendUse(player, gu, 1), "the first overdraft was forced");
        assertFalse(bar.spendUse(player, gu, 1), "the second overdraft was forced");
        assertEquals(2, bar.getOverdraft(gu), "two overdrafts were not counted");
        assertTrue(bar.isShortOfUse(player, gu, 1), "a full overdraft could still pay");
        assertTrue(bar.spendUse(player, gu, 1), "the third overdraft was not forced");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void eachOverdraftCutsOneUseFromEachOfTheNextTwoDays(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = refined(player, ModItems.MAN_AS_BEFORE_GU_5);
        long today = GameTestGu.today();

        assertEquals(PER_DAY - 2, openedWith(player, gu, today, List.of(today - 1, today - 1)),
                "the day after two overdrafts lost two uses");
        assertEquals(PER_DAY - 1, openedWith(player, gu, today, List.of(today - 2)),
                "the second day after an overdraft lost a use");
        assertEquals(1, bar(gu).getOverdraft(gu), "an overdraft cleared inside its two days");
        assertEquals(PER_DAY - 1, openedWith(player, gu, today, List.of(today - 3, today - 1)),
                "a later overdraft kept an earlier one past its two days");
        assertEquals(1, bar(gu).getOverdraft(gu), "the expired overdraft still counts");
        assertEquals(PER_DAY, openedWith(player, gu, today, List.of(today - 3, today - 3)),
                "the third day after an overdraft still lost uses");
        assertEquals(0, bar(gu).getOverdraft(gu), "the overdrafts outlived their two days");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void riverGuRefusesOnLand(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = refined(player, ModItems.RIVER_AS_BEFORE_GU_5);

        gu.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

        assertFalse(player.isUsingItem(), "a land chunk is no river");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void mountainGuRefusesWithMobGriefingOff(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = refined(player, ModItems.MOUNTAIN_AS_BEFORE_GU_5);
        GameRules.BooleanValue griefing = helper.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        boolean was = griefing.get();
        try {
            griefing.set(false, helper.getLevel().getServer());
            gu.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

            assertFalse(player.isUsingItem(), "mobGriefing off refuses");
            assertEquals(PER_DAY, bar(gu).getLeft(gu), "a refusal spends nothing");
        } finally {
            griefing.set(was, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9", timeoutTicks = 600)
    public static void mountainGuPutsTheLandBackAsGenerated(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = refined(player, ModItems.MOUNTAIN_AS_BEFORE_GU_5);
        LevelChunk chunk = ChunkRewindGameTests.farChunk(helper, 3);
        BlockPos stand = ChunkRewindGameTests.surface(chunk, 8, 8);
        BlockPos placed = ChunkRewindGameTests.surface(chunk, 10, 8);
        player.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        helper.getLevel().setBlock(placed, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);

        charge(helper, player, gu);

        assertEquals(PER_DAY - 1, bar(gu).getLeft(gu), "a use counts one");
        helper.succeedWhen(() -> {
            helper.assertTrue(ChunkRewindService.getGenerating() == 0 && ChunkRewindService.getQueued() == 0,
                    "the rewind is still running");
            helper.assertTrue(helper.getLevel().getBlockState(placed).isAir(), "the placed stone is gone");
            ChunkRewindGameTests.release(helper, chunk.getPos());
        });
    }

    private static ServerPlayer holder(GameTestHelper helper) {
        return GameTestGu.awakened(GameTestPlayers.survival(helper, "gzr-as-before-mock").at(STAND), Rank.FIVE);
    }

    private static ItemStack refined(ServerPlayer player, DeferredItem<Item> item) {
        ItemStack stack = GameTestGu.refined(item.get(), PER_DAY);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack;
    }

    // Yesterday spent in full with these overdrafts, then today opens.
    private static int openedWith(ServerPlayer player, ItemStack gu, long today, List<Long> debts) {
        gu.set(ModDataComponents.GU_DAILY_USES, new GuDailyUses(today - 1, PER_DAY, 0, debts));
        bar(gu).feed((TendedGuItem) gu.getItem(), player, gu);
        return bar(gu).getLeft(gu);
    }

    private static GuHunger.DailyBar bar(ItemStack stack) {
        return (GuHunger.DailyBar) ((AsBeforeGuItem) stack.getItem()).getHunger();
    }
}
