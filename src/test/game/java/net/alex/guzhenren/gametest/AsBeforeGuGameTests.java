package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.gameplay.rewind.ChunkRewindService;
import net.alex.guzhenren.gameplay.rewind.PlayerRewindData;
import net.alex.guzhenren.gameplay.rewind.PlayerSnapshot;
import net.alex.guzhenren.gameplay.rewind.RewindClock;
import net.alex.guzhenren.item.gu.GuCast;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.tending.GuUpkeep;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jetbrains.annotations.Nullable;
import static net.alex.guzhenren.gametest.GameTestGu.click;
import static net.alex.guzhenren.gametest.GameTestGu.clickAgain;
import static net.alex.guzhenren.gametest.GameTestGu.cooldownLeft;
import static net.alex.guzhenren.gametest.GameTestGu.owed;
import static net.alex.guzhenren.gametest.GameTestGu.satiety;
import static net.alex.guzhenren.gametest.GameTestGu.setSatiety;
import static net.alex.guzhenren.gametest.GameTestGu.spec;
import static net.alex.guzhenren.gametest.GameTestGu.spent;
import static net.alex.guzhenren.gametest.GameTestGu.turnDay;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.GameTestPlayers.STAND;
import static net.alex.guzhenren.gametest.GameTestPlayers.messages;
import static net.alex.guzhenren.gametest.GameTestPlayers.starved;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 三种如故蛊[As Before Gu]：每日刷新类，只用不养、不吃食、不会饿死。
 * <ul>
 *   <li>人如故[Man As Before Gu]无记忆或记忆不足一天则拒绝、零消耗，满一天则复原身体、记 1 次；每天 5 次，用完可透
 *       支 2 次（第一次提示「今日已经疲惫」，第二次提示「力竭今日需要恢复」），次数与透支都用尽即拒绝催动（不扣费、
 *       不记次、不饿死）。</li>
 *   <li>换日回满：每日刷新类过一个日切就是满 5 次加 2 次透支，不管前一天用了几次、透支了几次；没赶上日切的（放在箱子里
 *       过夜），取出后第一次催动、或随身时的下一拍心跳，都按满值读、写回；提示框与物品条拿到本机玩家已结算到的日序号
 *       后照满值显示，不改存值。</li>
 *   <li>三种如故蛊的物品冷却都是 20 刻（1 秒）。</li>
 *   <li>江如故[River As Before Gu]陆上拒绝；山如故[Mountain As Before Gu]在 {@code mobGriefing} 关闭时拒绝，否则把远处
 *       区块复原为生成原貌；半径平时 {@link ChunkRewindService#RESTORE_RADIUS}（2），带 {@code amplify_radius} 的目标只
 *       有五转功倍蛊[Amplify Effect Gu]可覆盖，覆盖后取 4。</li>
 *   <li>点击为真实 {@code use} + {@code finishUsingItem}；测试体在一 tick 内跑完，故记忆用过去时间戳预置；GameTest 群系
 *       非海非河，区块算陆地。</li>
 *   <li>⚠ 过夜用例改主世界 {@code dayTime}，单开 batch 并在同一次同步调用内还原；远区块槽位 3、10、11 与
 *       {@link ChunkRewindGameTests} 的槽位不重复（并行跑的测试不得共用）。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AsBeforeGuGameTests {
    private static final long MAN_COST = 163_840L;
    private static final int PER_DAY = 5;
    private static final int OVERDRAFT = 2;
    private static final int COOLDOWN_TICKS = 20;
    private static final int AMPLIFIED_RADIUS = 4;
    private static final int PLAIN_SLOT = 3;
    private static final int AMPLIFIED_SLOT = 10;
    private static final int UNBOOSTED_SLOT = 11;
    private static final String CLOCK_BATCH = "as_before_clock";
    private static final String TIRED = "guzhenren.item.gu.satiety.tired";
    private static final String EXHAUSTED = "guzhenren.item.gu.satiety.exhausted";
    private static final String DAILY_LINE = "guzhenren.item.gu.satiety.daily";

    private AsBeforeGuGameTests() {}

    //region the man Gu [人如故]
    @GameTest(template = "empty9x9x9")
    public static void manGuRefusesWithoutAMemoryAndSpendsNothing(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = refined(player, ModItems.MAN_AS_BEFORE_GU_5);
        long essence = ApertureEssenceService.getSpendable(player);

        gu.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

        assertFalse(player.isUsingItem(), "no memory refuses before the charge starts");
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "a refusal spends no essence");
        assertEquals(PER_DAY, left(gu), "a refusal spends no use");
        assertEquals(0, cooldownLeft(player, gu), "a refusal starts no cooldown");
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
        remember(helper, player);
        player.setHealth(4.0F);
        long essence = ApertureEssenceService.getSpendable(player);

        click(helper, player, gu);

        assertEquals(player.getMaxHealth(), player.getHealth(), 0.001);
        assertEquals(PER_DAY - 1, left(gu), "a use counts one");
        assertEquals(essence - MAN_COST, ApertureEssenceService.getSpendable(player), "a use pays its essence");
        assertEquals(COOLDOWN_TICKS, cooldownLeft(player, gu), "the cooldown is not one second");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aSecondClickInsideTheCooldownIsRefused(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = refined(player, ModItems.MAN_AS_BEFORE_GU_5);
        remember(helper, player);
        click(helper, player, gu);
        player.setHealth(4.0F);
        long essence = ApertureEssenceService.getSpendable(player);

        click(helper, player, gu);

        assertTrue(player.getHealth() == 4.0F, "a recast inside the cooldown restored the body");
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "the refused recast paid essence");
        assertEquals(PER_DAY - 1, left(gu), "the refused recast spent a use");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theCooldownOfEveryAsBeforeGuIsOneSecond(GameTestHelper helper) {
        for (DeferredItem<Item> item : List.of(ModItems.MAN_AS_BEFORE_GU_5, ModItems.MOUNTAIN_AS_BEFORE_GU_5,
                ModItems.RIVER_AS_BEFORE_GU_5)) {
            MortalGuItem gu = (MortalGuItem) item.get();
            assertEquals(COOLDOWN_TICKS, gu.getGuProperties().getCooldownTicks(), item.getId() + " cools another time");
        }
        helper.succeed();
    }
    //endregion

    //region the daily uses [每日次数]
    @GameTest(template = "empty9x9x9")
    public static void fiveUsesADayThenTwoOverdraftsThenTheDayIsSpent(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = holder(helper, inbox);
        ItemStack gu = refined(player, ModItems.MAN_AS_BEFORE_GU_5);
        remember(helper, player);
        assertEquals(PER_DAY, spec(gu).usesPerShare(), "the day is not five uses");
        assertEquals(OVERDRAFT, spec(gu).overdraft(), "the overdraft is not two uses");

        for (int i = 0; i < PER_DAY; i++) clickAgain(helper, player, gu);
        assertEquals(0, left(gu), "five uses empty the day");
        assertEquals(PER_DAY, used(gu), "the day did not count five uses");
        assertEquals(0, owed(gu), "a paid use ate an overdraft");
        assertTrue(messages(inbox, TIRED).isEmpty(), "the tired notice came before the overdraft");

        clickAgain(helper, player, gu);
        assertEquals(1, owed(gu), "the first overdraft was not counted");
        assertEquals(1, messages(inbox, TIRED).size(), "the first overdraft did not tire the Gu");
        assertTrue(messages(inbox, EXHAUSTED).isEmpty(), "the Gu was exhausted with an overdraft left");
        clickAgain(helper, player, gu);
        assertEquals(OVERDRAFT, owed(gu), "the second overdraft was not counted");
        assertEquals(1, messages(inbox, TIRED).size(), "only the first overdraft tires the Gu");
        assertEquals(1, messages(inbox, EXHAUSTED).size(), "the last overdraft did not exhaust the Gu");

        clickAgain(helper, player, gu);
        assertEquals(PER_DAY, used(gu), "a third overdraft was counted as a use");
        assertEquals(OVERDRAFT, owed(gu), "a refused use ate an overdraft");
        assertFalse(gu.isEmpty(), "an exhausted daily Gu starved");
        assertFalse(starved(inbox), "an exhausted daily Gu sent a starved message");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anExhaustedGuRefusesTheClickAndPaysNothing(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = spent(refined(player, ModItems.MAN_AS_BEFORE_GU_5));
        remember(helper, player);
        player.setHealth(4.0F);
        long essence = ApertureEssenceService.getSpendable(player);
        GuSatiety before = satiety(gu);

        click(helper, player, gu);

        assertTrue(player.getHealth() == 4.0F, "an exhausted Gu still restored the body");
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "an exhausted Gu still paid essence");
        assertEquals(before, satiety(gu), "an exhausted Gu still changed its satiety");
        assertEquals(0, cooldownLeft(player, gu), "an exhausted Gu still started its cooldown");
        assertFalse(gu.isEmpty(), "an exhausted Gu starved");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anUnusedOrPartlyUsedDayIsFullAgainTheNextDay(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = refined(player, ModItems.MAN_AS_BEFORE_GU_5);
        remember(helper, player);

        turnDay(player);
        assertEquals(PER_DAY, left(gu), "an unused day shrank");
        assertEquals(0, owed(gu), "an unused day owed an overdraft");

        for (int i = 0; i < 3; i++) clickAgain(helper, player, gu);
        assertEquals(PER_DAY - 3, left(gu), "three uses did not take three");
        turnDay(player);

        assertEquals(PER_DAY, left(gu), "a partly used day did not refresh");
        assertEquals(0, owed(gu), "a partly used day owed an overdraft");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aDayThatTookOverdraftsIsFullAgainTheNextDay(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = holder(helper, inbox);
        ItemStack gu = setSatiety(refined(player, ModItems.MAN_AS_BEFORE_GU_5), 0, PER_DAY, 1);
        remember(helper, player);
        assertEquals(1, owed(gu), "the setup owed no overdraft");

        turnDay(player);

        assertEquals(0, owed(gu), "the day turn did not refill the overdraft");
        assertEquals(PER_DAY, left(gu), "an overdrawn day did not bring the five uses back");
        for (int i = 0; i < PER_DAY; i++) clickAgain(helper, player, gu);
        assertEquals(PER_DAY, used(gu), "a refreshed use was refused");
        for (int i = 0; i < OVERDRAFT; i++) clickAgain(helper, player, gu);
        assertEquals(OVERDRAFT, owed(gu), "a refreshed overdraft was refused");
        clickAgain(helper, player, gu);
        assertEquals(PER_DAY, used(gu), "a use past the refreshed day was counted");
        assertEquals(OVERDRAFT, owed(gu), "a use past the refreshed day ate an overdraft");
        assertFalse(gu.isEmpty(), "an overdrawn daily Gu starved");
        assertFalse(starved(inbox), "an overdrawn daily Gu sent a starved message");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9", batch = CLOCK_BATCH)
    public static void aGuLeftInAChestOvernightOpensAFreshShareOnTheNextUse(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ServerLevel overworld = player.server.overworld();
        long before = overworld.getDayTime();
        try {
            ItemStack gu = missTheDayTurn(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, gu);
            remember(helper, player);
            player.setHealth(4.0F);

            click(helper, player, gu);

            assertEquals(player.getMaxHealth(), player.getHealth(), 0.001);
            GuSatiety booked = satiety(gu);
            assertEquals(0, booked.stock(), "the fresh share was not taken from the stock");
            assertEquals(BodyService.getSettledDay(player), booked.day(), "the share did not open on the settled day");
            assertEquals(1, booked.usedToday(), "the use was not the first of the new day");
            assertEquals(OVERDRAFT, booked.overdraftLeft(), "the stale day's overdraft was kept");
            assertEquals(PER_DAY - 1, left(gu), "the new day did not have four uses left");
        } finally {
            overworld.setDayTime(before);
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9", batch = CLOCK_BATCH)
    public static void aChestNightGuShowsFullOnceTheClientKnowsTheNewDay(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ServerLevel overworld = player.server.overworld();
        long before = overworld.getDayTime();
        LongSupplier hooked = TendedGuItem.showOnClient(() -> GuSatiety.NO_DAY);
        try {
            ItemStack gu = missTheDayTurn(player);
            GuSatiety stored = satiety(gu);
            Item item = gu.getItem();
            assertEquals(List.of(0, 0), shownDaily(gu), "without a client day the line did not read the stored value");
            assertTrue(item.isBarVisible(gu), "without a client day the spent Gu hid its bar");

            long today = BodyService.getSettledDay(player);
            TendedGuItem.showOnClient(() -> today);

            assertEquals(List.of(PER_DAY, OVERDRAFT), shownDaily(gu), "the line still read yesterday's spent share");
            assertFalse(item.isBarVisible(gu), "a Gu that reads full still showed its bar");
            assertEquals(stored, satiety(gu), "showing the Gu wrote its satiety");

            TendedGuItem.showOnClient(() -> today - 1L);

            assertEquals(List.of(0, 0), shownDaily(gu), "the share read full on the day it was spent");
        } finally {
            TendedGuItem.showOnClient(hooked);
            overworld.setDayTime(before);
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9", batch = CLOCK_BATCH)
    public static void aBeatWithoutADayTurnWritesAChestNightGuBackFull(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ServerLevel overworld = player.server.overworld();
        long before = overworld.getDayTime();
        try {
            ItemStack gu = missTheDayTurn(player);
            player.setItemInHand(InteractionHand.MAIN_HAND, gu);

            GuUpkeep.tickCarried(player, 0L, false);

            assertEquals(GuSatiety.full(spec(gu)), satiety(gu), "the beat did not write the stale day back full");
            assertEquals(PER_DAY, left(gu), "the beat left the five uses spent");
            assertFalse(gu.isEmpty(), "a daily Gu starved on the beat");
        } finally {
            overworld.setDayTime(before);
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aDailyGuNeverStarvesHoweverLongItIsSpent(GameTestHelper helper) {
        List<Component> inbox = new ArrayList<>();
        ServerPlayer player = holder(helper, inbox);
        ItemStack gu = spent(refined(player, ModItems.MAN_AS_BEFORE_GU_5));

        for (int day = 0; day < 6; day++) turnDay(player);

        assertFalse(gu.isEmpty(), "a daily Gu starved over the days");
        assertFalse(starved(inbox), "a daily Gu sent a starved message");
        assertEquals(PER_DAY, left(gu), "the days did not bring the uses back");
        assertEquals(0, owed(gu), "the days did not bring the overdraft back");
        helper.succeed();
    }
    //endregion

    //region the terrain Gu [山如故与江如故]
    @GameTest(template = "empty9x9x9")
    public static void riverGuRefusesOnLand(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = refined(player, ModItems.RIVER_AS_BEFORE_GU_5);
        long essence = ApertureEssenceService.getSpendable(player);

        gu.use(helper.getLevel(), player, InteractionHand.MAIN_HAND);

        assertFalse(player.isUsingItem(), "a land chunk is no river");
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "a refusal spends no essence");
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
            assertEquals(PER_DAY, left(gu), "a refusal spends nothing");
        } finally {
            griefing.set(was, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9", timeoutTicks = ChunkRewindGameTests.REWIND_TIMEOUT_TICKS)
    public static void mountainGuPutsTheLandBackAsGenerated(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = refined(player, ModItems.MOUNTAIN_AS_BEFORE_GU_5);
        LevelChunk chunk = ChunkRewindGameTests.farChunk(helper, PLAIN_SLOT);
        BlockPos stand = ChunkRewindGameTests.surface(chunk, 8, 8);
        BlockPos placed = ChunkRewindGameTests.surface(chunk, 10, 8);
        player.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        helper.getLevel().setBlock(placed, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);

        click(helper, player, gu);

        assertEquals(PER_DAY - 1, left(gu), "a use counts one");
        helper.succeedWhen(() -> {
            helper.assertTrue(ChunkRewindService.getGenerating() == 0 && ChunkRewindService.getQueued() == 0,
                    "the rewind is still running");
            helper.assertTrue(helper.getLevel().getBlockState(placed).isAir(), "the placed stone is gone");
        });
    }

    @GameTest(template = "empty9x9x9", timeoutTicks = ChunkRewindGameTests.REWIND_TIMEOUT_TICKS)
    public static void anAmplifiedMountainGuRestoresTheCornerFourChunksOut(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = GameTestBuffs.amplified(player, ModItems.AMPLIFY_EFFECT_GU_5.get(),
                ModItems.MOUNTAIN_AS_BEFORE_GU_5.get());
        ServerLevel level = helper.getLevel();
        LevelChunk center = ChunkRewindGameTests.farChunk(helper, AMPLIFIED_SLOT);
        ChunkRewindGameTests.holdChunks(helper, center.getPos(), AMPLIFIED_RADIUS);
        LevelChunk corner = level.getChunk(center.getPos().x + AMPLIFIED_RADIUS, center.getPos().z + AMPLIFIED_RADIUS);
        BlockPos stand = ChunkRewindGameTests.surface(center, 8, 8);
        BlockPos placed = ChunkRewindGameTests.surface(corner, 8, 8);
        player.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        level.setBlock(placed, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);

        click(helper, player, gu);

        helper.succeedWhen(() -> {
            helper.assertTrue(ChunkRewindService.getGenerating() == 0 && ChunkRewindService.getQueued() == 0,
                    "the rewind is still running");
            helper.assertTrue(level.getBlockState(placed).isAir(), "the corner four chunks out was left as it was");
        });
    }

    @GameTest(template = "empty9x9x9", timeoutTicks = ChunkRewindGameTests.REWIND_TIMEOUT_TICKS)
    public static void anUnboostedMountainGuLeavesTheChunksPastTwoOut(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = refined(player, ModItems.MOUNTAIN_AS_BEFORE_GU_5);
        ServerLevel level = helper.getLevel();
        LevelChunk center = ChunkRewindGameTests.farChunk(helper, UNBOOSTED_SLOT);
        ChunkRewindGameTests.holdChunks(helper, center.getPos(), AMPLIFIED_RADIUS);
        int past = ChunkRewindService.RESTORE_RADIUS + 1;
        LevelChunk beyond = level.getChunk(center.getPos().x + past, center.getPos().z + past);
        BlockPos stand = ChunkRewindGameTests.surface(center, 8, 8);
        BlockPos near = ChunkRewindGameTests.surface(center, 10, 8);
        BlockPos far = ChunkRewindGameTests.surface(beyond, 8, 8);
        player.moveTo(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5);
        level.setBlock(near, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(far, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);

        click(helper, player, gu);

        helper.succeedWhen(() -> {
            helper.assertTrue(ChunkRewindService.getGenerating() == 0 && ChunkRewindService.getQueued() == 0,
                    "the rewind is still running");
            helper.assertTrue(level.getBlockState(near).isAir(), "the chunk the player stands in was left as it was");
            helper.assertTrue(level.getBlockState(far).is(Blocks.STONE), "the chunk three out was restored too");
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void onlyARankFiveAmplifierWidensTheTerrainRadiusToFour(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        MortalGuItem mountain = (MortalGuItem) ModItems.MOUNTAIN_AS_BEFORE_GU_5.get();
        assertEquals(ChunkRewindService.RESTORE_RADIUS, GuCast.getRadius(player, mountain,
                ChunkRewindService.RESTORE_RADIUS, AMPLIFIED_RADIUS), "an unboosted Gu left the normal radius");

        assertTrue(GameTestBuffs.amplify(player, GameTestGu.refined(ModItems.AMPLIFY_EFFECT_GU_4.get()),
                GameTestGu.refined(mountain)) == null, "a rank four amplifier took a radius target");
        assertEquals(ChunkRewindService.RESTORE_RADIUS, GuCast.getRadius(player, mountain,
                ChunkRewindService.RESTORE_RADIUS, AMPLIFIED_RADIUS), "a refused amplifier widened the radius");

        assertNotNull(GameTestBuffs.amplify(player, GameTestGu.refined(ModItems.AMPLIFY_EFFECT_GU_5.get()),
                GameTestGu.refined(mountain)), () -> "a rank five amplifier was refused");
        assertEquals(AMPLIFIED_RADIUS, GuCast.getRadius(player, mountain, ChunkRewindService.RESTORE_RADIUS,
                AMPLIFIED_RADIUS), "a rank five amplifier did not widen the radius to nine by nine");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theManGuTakesNoAmplifier(GameTestHelper helper) {
        ServerPlayer player = holder(helper);

        assertTrue(GameTestBuffs.amplify(player, GameTestGu.refined(ModItems.AMPLIFY_EFFECT_GU_5.get()),
                GameTestGu.refined(ModItems.MAN_AS_BEFORE_GU_5.get())) == null, "an amplifier took the man Gu");
        helper.succeed();
    }
    //endregion

    private static ServerPlayer holder(GameTestHelper helper) { return holder(helper, null); }

    private static ServerPlayer holder(GameTestHelper helper, @Nullable List<Component> inbox) {
        return GameTestGu.awakened(GameTestPlayers.survival(helper, "gzr-as-before-mock").inbox(inbox).at(STAND),
                Rank.FIVE);
    }

    private static ItemStack refined(ServerPlayer player, DeferredItem<Item> item) {
        ItemStack stack = GameTestGu.refined(item.get(), PER_DAY);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack;
    }

    /**
     * 把今天已力竭的人如故蛊放在任何格子之外（如箱子里），让持有者的日钟走到次日并结算一次日切：那一拍碰不到它，返回
     * 的蛊仍留着昨天的开份记录。调用方负责还原主世界 {@code dayTime}。
     */
    private static ItemStack missTheDayTurn(ServerPlayer player) {
        ServerLevel overworld = player.server.overworld();
        BodyService.tickAging(player);
        ItemStack gu = spent(GameTestGu.refined(ModItems.MAN_AS_BEFORE_GU_5.get(), PER_DAY));
        overworld.setDayTime((overworld.getDayTime() / Ticks.DAY + 1L) * Ticks.DAY);
        assertEquals(1L, BodyService.tickAging(player), "the holder's day clock did not move on a day");

        turnDay(player);

        assertTrue(satiety(gu).day() < BodyService.getSettledDay(player), "the Gu is not a day behind the holder");
        assertEquals(0, satiety(gu).overdraftLeft(), "the day turn reached a Gu that sits in no slot");
        return gu;
    }

    /** 提示框里每日刷新类饱食度行的两个数：今日余次、透支余次。 */
    private static List<Object> shownDaily(ItemStack gu) {
        List<Component> tooltip = new ArrayList<>();
        gu.getItem().appendHoverText(gu, Item.TooltipContext.EMPTY, tooltip, TooltipFlag.NORMAL);
        return tooltip.stream()
                .filter(line -> line.getContents() instanceof TranslatableContents contents
                        && contents.getKey().equals(DAILY_LINE))
                .map(line -> List.of(((TranslatableContents) line.getContents()).getArgs()))
                .findFirst().orElseThrow(() -> new AssertionError("no daily satiety line"));
    }

    /** 一天前的完好身体入记忆，让人如故有得可复原。 */
    private static void remember(GameTestHelper helper, ServerPlayer player) {
        long now = helper.getLevel().getGameTime();
        player.setHealth(player.getMaxHealth());
        PlayerData.get(player).setRewind(PlayerRewindData.DEFAULT
                .with(PlayerSnapshot.capture(player, now - RewindClock.DAY_TICKS)));
    }

    /** 今天还能付的次数（不含透支）：开着份看当天余次，没开份看有无存粮。 */
    private static int left(ItemStack stack) {
        return satiety(stack).getUsesLeftOn(spec(stack), GameTestGu.today());
    }
}
