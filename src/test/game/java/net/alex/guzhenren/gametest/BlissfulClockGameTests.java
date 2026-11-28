package net.alex.guzhenren.gametest;

import java.util.UUID;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.clock.LevelClocks;
import net.alex.guzhenren.gameplay.immortalaperture.BlissfulLands;
import net.alex.guzhenren.gameplay.immortalaperture.spring.SpringRules;
import net.alex.guzhenren.gameplay.immortalaperture.spring.SpringState;
import net.alex.guzhenren.gameplay.immortalaperture.state.BlissfulLand;
import net.alex.guzhenren.gameplay.immortalaperture.state.BlissfulLandData;
import net.alex.guzhenren.gameplay.immortalaperture.state.LandClock;
import net.alex.guzhenren.gameplay.immortalaperture.state.LandHostingJob;
import net.alex.guzhenren.gameplay.immortalaperture.state.Territory;
import net.alex.guzhenren.gameplay.immortalaperture.storage.BlissfulStorage;
import net.alex.guzhenren.registry.block.ModBlocks;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestPlayers.CENTER_POS;

/**
 * 福地时钟：非主世界维度没挂钟时昼夜写入被丢（「福地睡一觉仍是黑夜」的根因）、挂钟后睡醒那一写落到自己的钟上且主世界不动；
 * 多跑的那遍跳过玩家与载着玩家的坐骑；托管轮按福地刻计、狐仙福地一轮折 12 现实秒。
 * <ul>
 *   <li>GameTestServer 不实例化 Gu World 维度，昼夜钟挂在下界上验（同为 {@code DerivedLevelData}），验完摘掉；睡醒那一写照
 *       {@code ServerLevel#tick} 的算式直接调 {@code setDayTime}，不摆真床。</li>
 *   <li>多跑只立旗单喂实体（{@code LevelClocks#asExtraPass}），不整遍重跑测试世界，免得别的用例被多推一刻。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BlissfulClockGameTests {

    private static final long MIDNIGHT = 18_000L;

    private BlissfulClockGameTests() {}

    private static long stones(BlissfulLandData data) {
        return BlissfulStorage.of(data).count(stack -> stack.is(ModItems.PRIMEVAL_STONE.get()));
    }

    @GameTest(template = "empty9x9x9")
    public static void sleepingReachesMorningOnlyWhereAClockIsAttached(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel nether = server.getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "the test server has a nether to stand in for a land dimension");
        long overworld = server.overworld().getDayTime();
        LandClock clock = LandClock.of(BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL));

        nether.setDayTime(overworld + MIDNIGHT);
        helper.assertValueEqual(nether.getDayTime(), overworld, "without a clock the write is dropped");

        helper.assertTrue(LevelClocks.attach(nether, clock, BlissfulLand.FOX_IMMORTAL.timeSpeed()), "it attaches");
        try {
            nether.setDayTime(MIDNIGHT);
            helper.assertValueEqual(nether.getDayTime(), MIDNIGHT, "the dimension keeps the midnight it was given");
            helper.assertValueEqual(nether.getDayTimePerTick(), 5.0F, "clients advance its day five ticks a tick");

            long next = nether.getDayTime() + Ticks.DAY;
            nether.setDayTime(next - next % Ticks.DAY);
            helper.assertValueEqual(nether.getDayTime(), (long) Ticks.DAY, "waking up lands on the next morning");
            helper.assertValueEqual(clock.getDayTime(), (long) Ticks.DAY, "and the land clock holds it");
            helper.assertValueEqual(server.overworld().getDayTime(), overworld, "the overworld clock is untouched");
        } finally {
            LevelClocks.detach(nether);
        }
        helper.assertValueEqual(nether.getDayTime(), overworld, "detached, it reads the overworld again");
        helper.assertFalse(LevelClocks.attach(server.overworld(), clock, 1.0F), "the overworld takes no clock");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anExtraPassSkipsPlayersAndTheirMounts(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        GameTestPlayers.ground(helper);
        Pig free = helper.spawn(EntityType.PIG, CENTER_POS.offset(2, 0, 2));
        Pig mount = helper.spawn(EntityType.PIG, CENTER_POS.offset(-2, 0, -2));
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-clock-rider-mock").onGround();
        ServerPlayer rider = GameTestPlayers.survival(helper, "gzr-clock-mounted-mock").at(GameTestPlayers.CENTER);
        helper.assertTrue(rider.startRiding(mount, true), "the rider mounts the pig");
        int freeTicks = free.tickCount;
        int mountTicks = mount.tickCount;
        int playerTicks = player.tickCount;
        int riderTicks = rider.tickCount;

        LevelClocks.asExtraPass(() -> {
            level.tickNonPassenger(free);
            level.tickNonPassenger(mount);
            level.tickNonPassenger(player);
        });

        helper.assertValueEqual(free.tickCount, freeTicks + 1, "a loose animal runs the extra pass");
        helper.assertValueEqual(mount.tickCount, mountTicks, "a mount carrying a player does not");
        helper.assertValueEqual(rider.tickCount, riderTicks, "nor does its rider");
        helper.assertValueEqual(player.tickCount, playerTicks, "nor a player on foot");

        level.tickNonPassenger(mount);
        helper.assertValueEqual(mount.tickCount, mountTicks + 1, "outside an extra pass the mount ticks as usual");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aHostingRoundFiresEverySixtyLandSeconds(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        helper.setBlock(CENTER_POS.below(), Blocks.STONE);
        helper.setBlock(CENTER_POS, ModBlocks.SPIRIT_SPRING.get());
        BlissfulLandData data = BlissfulLandData.create(BlissfulLand.FOX_IMMORTAL);
        data.setTerritory(Territory.whole(2_000_000, 32));
        data.setOwner(UUID.randomUUID(), "gzr-clock-owner");
        SpringState.of(data).add(helper.absolutePos(CENTER_POS));
        helper.assertValueEqual(BlissfulLand.FOX_IMMORTAL.timeSpeed(), 5, "the Fox land runs five passes a tick");
        helper.assertValueEqual(LandHostingJob.roundSeconds(BlissfulLand.FOX_IMMORTAL), 12, "a round is 12 real s");
        helper.assertValueEqual(LandHostingJob.secondsUntilNext(data), 12, "a fresh land waits a whole round");

        for (int tick = 1; tick < LandHostingJob.INTERVAL_TICKS; tick++) {
            BlissfulLands.advanceClock(level.getServer(), level, data);
        }
        helper.assertValueEqual(stones(data), 0L, "no round before the 1200th land tick");
        helper.assertValueEqual(LandHostingJob.secondsUntilNext(data), 1, "one land tick is left");

        BlissfulLands.advanceClock(level.getServer(), level, data);
        helper.assertValueEqual(stones(data), (long) SpringRules.STONES_PER_SPRING_PER_ROUND,
                "the 1200th land tick runs the round");
        helper.assertValueEqual(LandClock.of(data).ticks(), (long) LandHostingJob.INTERVAL_TICKS,
                "the clock counts land ticks");
        helper.succeed();
    }
}
