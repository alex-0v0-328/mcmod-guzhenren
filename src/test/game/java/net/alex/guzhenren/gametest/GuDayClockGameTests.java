package net.alex.guzhenren.gametest;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.data.PlayerData;
import net.alex.guzhenren.gameplay.rewind.PlayerRewindData;
import net.alex.guzhenren.gameplay.rewind.PlayerSnapshot;
import net.alex.guzhenren.gameplay.rewind.RewindClock;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.lifecycle.Heartbeat;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.clearCooldown;
import static net.alex.guzhenren.gametest.GameTestGu.click;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.hunger;
import static net.alex.guzhenren.gametest.GameTestGu.owed;
import static net.alex.guzhenren.gametest.GameTestGu.satiety;
import static net.alex.guzhenren.gametest.GameTestGu.setSatiety;
import static net.alex.guzhenren.gametest.GameTestGu.spec;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.GameTestPlayers.STAND;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 饱食度记账用哪一天的运行时覆盖：换日后、心跳日切到来前的催动记在持有者日钟已结算到的那一天。
 * <ul>
 *   <li>天数类（催动扣量 {@code drive}）：昨天开份 → 主世界跨到次日 0 刻、心跳未到 → 再催动只记次数 → 心跳先结算日钟再
 *       日切 → 再催动才开今天的份：两天共扣 2 天，不动透支。按实时日记账会多扣 1 天。</li>
 *   <li>每日刷新类（催动门槛 {@code checkSatiety} 与不耗真元的 {@code takeUse}）：昨天用了 2 次、透支已空 → 跨到次日 0
 *       刻 → 点击与 {@code takeUse} 都不被拒、只在昨天的份上记第 3、4 次。按实时日记账会把昨天的份读成没赶上日切而
 *       回满，今天从第 1 次记起。</li>
 *   <li>⚠ 用例改主世界 {@code dayTime}，单开 batch 并在同一次同步调用内还原；心跳经真实的 {@link Heartbeat#beat} 触发：
 *       {@code tickCount} 拨到第 2 秒，不超过 1 秒会被当成上线首拍、按离线结算。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuDayClockGameTests {
    private static final String CLOCK_BATCH = "gu_day_clock";

    private GuDayClockGameTests() {}

    @GameTest(template = "empty9x9x9", batch = CLOCK_BATCH)
    public static void aUseBetweenMidnightAndTheHeartbeatIsBookedOnYesterday(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = hold(player, ModItems.LITTLE_LIGHT_GU_1.get());
        int days = spec(gu).cap();
        ServerLevel overworld = player.server.overworld();
        long before = overworld.getDayTime();
        try {
            BodyService.tickAging(player);
            click(helper, player, gu);
            assertEquals(days - 1, hunger(gu), "the first use did not open a day");

            overworld.setDayTime(nextMidnight(before));
            click(helper, player, clearCooldown(player, gu));
            assertEquals(days - 1, hunger(gu), "a use before the heartbeat opened the new day early");
            assertEquals(2, used(gu), "the use before the heartbeat was not counted on yesterday");

            player.tickCount = 2 * Heartbeat.HEARTBEAT_TICKS;
            Heartbeat.beat(player);
            assertEquals(0, used(gu), "the heartbeat did not turn the day");

            click(helper, player, clearCooldown(player, gu));
            assertEquals(days - 2, hunger(gu), "two days did not cost two days");
            assertEquals(0, owed(gu), "the second day ate into the overdraft");
        } finally {
            overworld.setDayTime(before);
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9", batch = CLOCK_BATCH)
    public static void aDailyRefreshGuKeepsYesterdaysUsesUntilTheHeartbeat(GameTestHelper helper) {
        ServerPlayer player = holder(helper);
        ItemStack gu = hold(player, ModItems.MAN_AS_BEFORE_GU_5.get());
        TendedGuItem item = (TendedGuItem) gu.getItem();
        PlayerData.get(player).setRewind(PlayerRewindData.DEFAULT.with(
                PlayerSnapshot.capture(player, helper.getLevel().getGameTime() - RewindClock.DAY_TICKS)));
        ServerLevel overworld = player.server.overworld();
        long before = overworld.getDayTime();
        try {
            BodyService.tickAging(player);
            setSatiety(gu, new GuSatiety(0, BodyService.getSettledDay(player), 2, 0, 0));

            overworld.setDayTime(nextMidnight(before));
            click(helper, player, gu);
            assertEquals(3, used(gu), "the click before the heartbeat was refused or not booked on yesterday's share");

            assertTrue(item.takeUse(player, gu), "a free use before the heartbeat was refused");
            assertEquals(4, used(gu), "the free use before the heartbeat left yesterday's share");
            assertEquals(0, satiety(gu).overdraftLeft(), "the overdraft changed");
        } finally {
            overworld.setDayTime(before);
        }
        helper.succeed();
    }

    private static ServerPlayer holder(GameTestHelper helper) {
        return GameTestGu.awakened(GameTestPlayers.survival(helper, "gzr-day-clock-mock").at(STAND), Rank.FIVE);
    }

    private static long nextMidnight(long dayTime) { return (dayTime / Ticks.DAY + 1L) * Ticks.DAY; }
}
