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
import net.alex.guzhenren.lifecycle.Heartbeat;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.cap;
import static net.alex.guzhenren.gametest.GameTestGu.clearCooldown;
import static net.alex.guzhenren.gametest.GameTestGu.click;
import static net.alex.guzhenren.gametest.GameTestGu.clickAgain;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.hunger;
import static net.alex.guzhenren.gametest.GameTestGu.owed;
import static net.alex.guzhenren.gametest.GameTestGu.satiety;
import static net.alex.guzhenren.gametest.GameTestGu.setSatiety;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.GameTestPlayers.STAND;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;

/**
 * 饱食度记账用哪一天的运行时覆盖：游戏里已到新的一天、心跳还没每日结算时的催动记在持有者日钟已结算到的那一天。
 * <ul>
 *   <li>按天计（催动记账 {@code UpkeepEngine.recordUse}）：昨天开份 → 主世界跨到次日 0 刻、心跳未到 → 再催动只记次数 → 心跳先结算日钟再
 *       每日结算 → 再催动才开今天的份：两天共扣 2 天，不动透支。按实时日记账会多扣 1 天。</li>
 *   <li>每日限次（催动门槛 {@code UpkeepEngine.checkSatiety} 与记账 {@code recordUse}）：昨天用了 2 次、透支已空 → 跨到次日 0 刻 →
 *       连点两次都不被拒、只在昨天的份上记第 3、4 次。按实时日记账会把昨天的份读成没赶上每日结算而回满，今天从第 1 次记
 *       起。</li>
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
        int days = cap(gu);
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
        PlayerData.get(player).setRewind(PlayerRewindData.DEFAULT.with(
                PlayerSnapshot.capture(player, helper.getLevel().getGameTime() - RewindClock.DAY_TICKS)));
        ServerLevel overworld = player.server.overworld();
        long before = overworld.getDayTime();
        try {
            BodyService.tickAging(player);
            setSatiety(gu, new GuSatiety(0, BodyService.getSettledDay(player), 2, 0, 0, GuSatiety.NO_DAY, 0));

            overworld.setDayTime(nextMidnight(before));
            click(helper, player, gu);
            assertEquals(3, used(gu), "the click before the heartbeat was refused or not booked on yesterday's share");

            clickAgain(helper, player, gu);
            assertEquals(4, used(gu), "the second click before the heartbeat left yesterday's share");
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
