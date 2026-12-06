package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket;
import net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.EffectCures;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.click;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestPlayers.STAND;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 小光蛊[Little Light Gu]多人可见的运行时覆盖：别的玩家的连接收到原版药水效果包。
 * <ul>
 *   <li>点亮时追踪者收到 1 个 {@code ClientboundUpdateMobEffectPacket}，流派效果结束或药水效果到期时收到 1 个
 *       {@code ClientboundRemoveMobEffectPacket}；后来才开始追踪的玩家在配对包之后补收 1 个更新包。</li>
 *   <li>牛奶解不掉小光蛊效果（移除被取消），追踪者不收移除包；别的药水效果不外发。</li>
 *   <li>⚠ {@link #track} 手动走完追踪配对并断言配对包已发出：测试体在一个 tick 内跑完，等不到服务端 tick 末的区块批次；
 *       模拟客户端从不确认批次，每人只能发出首批区块。故 {@link #track} 必须在观察者创建的同一 tick 内调用。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TrackedEffectGameTests {
    private static final Vec3 BESIDE = new Vec3(6.5D, 2.0D, 4.5D);

    private TrackedEffectGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void aTrackerGetsTheLightWhenItIsLitAndWhenItEnds(GameTestHelper helper) {
        ServerPlayer lit = caster(helper);
        List<Object> sent = watch(helper, lit);

        click(helper, lit, hold(lit, ModItems.LITTLE_LIGHT_GU_1.get()));

        List<ClientboundUpdateMobEffectPacket> updates = updates(sent, lit);
        assertEquals(1, updates.size(), "the tracker did not get exactly one light packet");
        assertTrue(updates.getFirst().getEffect().is(ModEffects.LITTLE_LIGHT_GU.getKey()), "the packet is no light");

        sent.clear();
        PathEffectService.removeType(lit, ModPathEffectTypes.LITTLE_LIGHT);

        assertFalse(lit.hasEffect(ModEffects.LITTLE_LIGHT_GU), "the light icon outlived the light");
        assertEquals(1, removals(sent, lit).size(), "the tracker was not told the light ended");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aLateTrackerGetsTheLightAfterThePairing(GameTestHelper helper) {
        ServerPlayer lit = caster(helper);
        click(helper, lit, hold(lit, ModItems.LITTLE_LIGHT_GU_1.get()));

        List<Object> sent = watch(helper, lit);

        List<ClientboundUpdateMobEffectPacket> updates = updates(sent, lit);
        assertEquals(1, updates.size(), "a late tracker did not get the light once");
        assertTrue(sent.indexOf(updates.getFirst()) > sent.indexOf(pairing(sent, lit)),
                "the light came before the entity it belongs to");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void anExpiredLightIsTakenFromTheTracker(GameTestHelper helper) {
        ServerPlayer lit = caster(helper);
        List<Object> sent = watch(helper, lit);
        lit.addEffect(new MobEffectInstance(ModEffects.LITTLE_LIGHT_GU, 1));
        sent.clear();

        GameTestPlayers.serverTicks(lit, 1);

        assertFalse(lit.hasEffect(ModEffects.LITTLE_LIGHT_GU), "a one-tick light did not expire");
        assertEquals(1, removals(sent, lit).size(), "the tracker was not told the light expired");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void milkLeavesTheLightOnAndTellsNoOne(GameTestHelper helper) {
        ServerPlayer lit = caster(helper);
        List<Object> sent = watch(helper, lit);
        click(helper, lit, hold(lit, ModItems.LITTLE_LIGHT_GU_1.get()));
        sent.clear();

        lit.removeEffectsCuredBy(EffectCures.MILK);

        assertTrue(lit.hasEffect(ModEffects.LITTLE_LIGHT_GU), "milk cured the light");
        assertTrue(removals(sent, lit).isEmpty(), "the tracker lost a light that is still on");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void otherEffectsStayPrivate(GameTestHelper helper) {
        ServerPlayer lit = caster(helper);
        List<Object> sent = watch(helper, lit);

        lit.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200));
        lit.removeEffect(MobEffects.MOVEMENT_SPEED);

        assertTrue(updates(sent, lit).isEmpty(), "a vanilla effect leaked to the tracker");
        assertTrue(removals(sent, lit).isEmpty(), "a vanilla effect removal leaked to the tracker");
        helper.succeed();
    }

    private static ServerPlayer caster(GameTestHelper helper) {
        return GameTestGu.awakened(GameTestPlayers.survival(helper, "gzr-light-caster").at(STAND), Rank.FIVE);
    }

    /** 在 {@code seen} 旁放一名观察者并配对，返回此后发往观察者的全部出站包（含登录与配对包）。 */
    private static List<Object> watch(GameTestHelper helper, ServerPlayer seen) {
        List<Object> sent = new ArrayList<>();
        ServerPlayer watcher = GameTestPlayers.survival(helper, "gzr-light-watcher").outbox(sent).at(BESIDE);
        track(seen, watcher, sent);
        return sent;
    }

    private static void track(ServerPlayer seen, ServerPlayer watcher, List<Object> sent) {
        ChunkMap chunks = seen.serverLevel().getChunkSource().chunkMap;
        chunks.move(watcher);
        watcher.connection.chunkSender.sendNextChunks(watcher);
        chunks.move(watcher);
        pairing(sent, seen);
    }

    /** 观察者收到的、带 {@code seen} 生成包的配对包；没有即配对没成，测试失败。 */
    private static ClientboundBundlePacket pairing(List<Object> sent, ServerPlayer seen) {
        for (Object message : sent) {
            if (!(message instanceof ClientboundBundlePacket bundle)) continue;
            for (Packet<?> packet : bundle.subPackets()) {
                if (packet instanceof ClientboundAddEntityPacket add && add.getId() == seen.getId()) return bundle;
            }
        }
        throw new GameTestAssertException("the watcher never paired with the lit player");
    }

    private static List<ClientboundUpdateMobEffectPacket> updates(List<Object> sent, ServerPlayer of) {
        List<ClientboundUpdateMobEffectPacket> updates = new ArrayList<>();
        for (Object message : sent) {
            if (message instanceof ClientboundUpdateMobEffectPacket update && update.getEntityId() == of.getId()) {
                updates.add(update);
            }
        }
        return updates;
    }

    private static List<ClientboundRemoveMobEffectPacket> removals(List<Object> sent, ServerPlayer of) {
        List<ClientboundRemoveMobEffectPacket> removals = new ArrayList<>();
        for (Object message : sent) {
            if (message instanceof ClientboundRemoveMobEffectPacket removal && removal.entityId() == of.getId()) {
                removals.add(removal);
            }
        }
        return removals;
    }
}
