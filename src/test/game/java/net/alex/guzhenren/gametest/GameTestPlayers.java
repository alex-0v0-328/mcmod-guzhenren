package net.alex.guzhenren.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelOutboundHandlerAdapter;
import io.netty.channel.ChannelPromise;
import io.netty.channel.embedded.EmbeddedChannel;
import io.netty.util.ReferenceCountUtil;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * GameTest 套件共用的模拟生存玩家与场景地面。
 * <ul>
 *   <li>真实登录：连接先经 NeoForge {@code NetworkRegistry.configureMockConnection} 配成全频道兼容（原版
 *       {@code makeMockServerPlayerInLevel()} 不配，登录中途被 Epic Fight 数据包检查拒绝），再走
 *       {@code PlayerList.placeNewPlayer}，读档与登入事件同真实服务器；出站包全吞，无客户端（{@link Mock#outbox}
 *       可留底）。该方法所在类标为内部 API，但方法本身是 NeoForge 专为游戏测试留的入口
 *       （{@code @VisibleForTesting}），别无公开替代，故照用。</li>
 *   <li>测试通过或失败即经 {@code PlayerList.remove} 登出（登出事件、存档），重生后的替身同样登出，测试不必自己移除。
 *       {@link #relog}、{@link #rejoinAfterCrash}、{@link #respawn} 走真实的登出再登入、崩溃后重登与重生路径。</li>
 *   <li>档案 UUID 由测试名、档案名与本测试内序号定出，每轮覆写同一批存档；新建玩家登入前先删该 UUID 上一轮的存档、
 *       进度与统计，免得读回旧状态。</li>
 *   <li>{@link #ground} 以石铺满 9x9 场景 y=0 层；{@link #place} 把玩家钉在场景相对位置，静止无重力。</li>
 *   <li>{@link Mock#creative}、{@link Mock#spectator} 每次重读，可事后换模式；{@link Mock#inbox} 收系统消息，否则丢弃；
 *       {@link Mock#outbox} 记出站包，否则丢弃；{@link Mock#unconnected} 无连接、不入世界，首次读带同步的附件（如
 *       {@code BODY}，催动记账取已结算日时会读）即空指针，要催动就用有连接的。</li>
 *   <li>{@link Mock#pastSpawnInvulnerability} 跳过登录 60 tick 无敌，因无网络连接在等待攻击时驱动 tick。</li>
 *   <li>{@link #withPvp} 在一次同步调用内开关服务器 PvP（GameTest 服务器默认关，玩家互伤与友伤测试须先开）。</li>
 *   <li>⚠ 同批测试并排运行，模拟玩家在本测试期间仍会渗入相邻结构，6 格内野生蛊会逃；目标时序断言先疑此抖动。</li>
 *   <li>⚠ 登出要存档：堆叠超出上限的物品栈存不下，日志报 {@code Error saving}。</li>
 * </ul>
 */

final class GameTestPlayers {

    /** 场景中央、站在 {@link #ground} 地面上的位置。 */
    static final Vec3 CENTER = new Vec3(4.5D, 1.0D, 4.5D);
    /** {@link #CENTER} 上方 1 格悬空的位置，用于无地面的场景。 */
    static final Vec3 STAND = new Vec3(4.5D, 2.0D, 4.5D);
    /** {@link #CENTER} 处的方块，用于生成和方块检查。 */
    static final BlockPos CENTER_POS = new BlockPos(4, 1, 4);
    /** 新生存模式玩家的生命值。 */
    static final float PLAYER_MAX_HEALTH = 20.0F;
    private static final Map<GameTestInfo, Integer> BUILT = new WeakHashMap<>();

    private GameTestPlayers() {}

    /** 以玩家身份、带管理员权限运行 {@code command}。 */
    static void command(ServerPlayer player, String command) {
        player.getServer().getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4),
                command);
    }

    /** {@link Mock#inbox} 中翻译键为 {@code key} 的消息。 */
    static List<Component> messages(List<Component> inbox, String key) {
        return inbox.stream().filter(message -> message.getContents() instanceof TranslatableContents content
                && content.getKey().equals(key)).toList();
    }

    /** 收件箱是否收到蛊在线饿死的消息；离线结算的「离开期间」文案另经 {@link #messages} 查。 */
    static boolean starved(List<Component> inbox) {
        return !messages(inbox, "guzhenren.item.gu.satiety.starved").isEmpty();
    }

    /**
     * 仿 {@code ServerLevel.tickNonPassenger} 与连接为玩家重放 {@code ticks} 个真实服务端 tick：维度加 tick 计数并调
     * {@code tick()}（出生无敌在此倒数）；{@code doTick()} 跑 {@code Player.tick}，触发 {@code PlayerTickEvent}（心
     * 跳）。测试体在一 tick 内跑完，故在此重放。
     */
    static void serverTicks(ServerPlayer player, int ticks) {
        for (int tick = 0; tick < ticks; tick++) {
            player.tickCount++;
            player.tick();
            player.doTick();
        }
    }

    /** 在 PvP 为 {@code allowed} 的服务器上同步跑 {@code body}，事后还原；GameTest 服务器默认关 PvP，玩家互伤须先开。 */
    static void withPvp(GameTestHelper helper, boolean allowed, Runnable body) {
        MinecraftServer server = helper.getLevel().getServer();
        boolean before = server.isPvpAllowed();
        server.setPvpAllowed(allowed);
        try {
            body.run();
        } finally {
            server.setPvpAllowed(before);
        }
    }

    /** 在 {@code mobGriefing} 为 {@code allowed} 的服务器上同步跑 {@code body}，事后还原。 */
    static void withMobGriefing(GameTestHelper helper, boolean allowed, Runnable body) {
        MinecraftServer server = helper.getLevel().getServer();
        GameRules.BooleanValue griefing = server.getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        boolean before = griefing.get();
        griefing.set(allowed, server);
        try {
            body.run();
        } finally {
            griefing.set(before, server);
        }
    }

    /** {@code sent} 里有没有一条发到动作栏、翻译键为 {@code key} 的系统消息。 */
    static boolean saysOnTheActionBar(List<Object> sent, String key) {
        return sent.stream().anyMatch(packet -> packet instanceof ClientboundSystemChatPacket(Component text,
                boolean overlay) && overlay && text.getContents() instanceof TranslatableContents content
                && content.getKey().equals(key));
    }

    static Mock survival(GameTestHelper helper, String profileName) {
        int index = BUILT.merge(helper.testInfo, 1, Integer::sum);
        String key = helper.testInfo.getTestName() + "/" + profileName + "/" + index;
        return new Mock(helper, new GameProfile(UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8)),
                profileName), true);
    }

    /** 经 {@code PlayerList} 登出 {@code player}（登出事件、存档），再以同一档案登入新玩家（读档、登入事件）。 */
    static ServerPlayer relog(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
        return new Mock(helper, player.getGameProfile(), false).build();
    }

    /** 崩溃后重登：{@code player} 不登出，新档案玩家载入其此刻的存档后登入（内存里的状态不随档案走）。 */
    static ServerPlayer rejoinAfterCrash(GameTestHelper helper, ServerPlayer player) {
        CompoundTag save = player.saveWithoutId(new CompoundTag());
        save.remove("UUID");
        Mock mock = survival(helper, player.getGameProfile().getName());
        mock.save = save;
        return mock.build();
    }

    /**
     * 经 {@code PlayerList.respawn} 重生 {@code player}：{@code wasDeath} 为假即末地归来、全数保留；NeoForge 复制附件并发
     * Clone 与重生事件。死亡不掉落规则只在本次同步调用内设为 {@code keepInventory}。新身体是原版玩家，生在世界出生点。
     */
    static ServerPlayer respawn(GameTestHelper helper, ServerPlayer player, boolean wasDeath, boolean keepInventory) {
        MinecraftServer server = helper.getLevel().getServer();
        GameRules.BooleanValue rule = server.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
        boolean before = rule.get();
        rule.set(keepInventory, server);
        try {
            return server.getPlayerList().respawn(player, !wasDeath,
                    wasDeath ? Entity.RemovalReason.KILLED : Entity.RemovalReason.CHANGED_DIMENSION);
        } finally {
            rule.set(before, server);
        }
    }

    static void ground(GameTestHelper helper) {
        for (int x = 0; x < 9; x++) {
            for (int z = 0; z < 9; z++) helper.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        }
    }

    static void place(ServerPlayer player, GameTestHelper helper, Vec3 relative) {
        Vec3 absolute = helper.absoluteVec(relative);
        player.moveTo(absolute.x, absolute.y, absolute.z, 0.0F, 0.0F);
        player.setNoGravity(true);
        player.setDeltaMovement(Vec3.ZERO);
    }

    static final class Mock {

        private final GameTestHelper helper;
        private final GameProfile profile;
        private final boolean fresh;
        private BooleanSupplier creative = () -> false;
        private BooleanSupplier spectator = () -> false;
        private @Nullable List<Component> inbox;
        private @Nullable List<Object> outbox;
        private boolean connect = true;
        private boolean pastSpawnInvulnerability;
        private @Nullable CompoundTag save;

        private Mock(GameTestHelper helper, GameProfile profile, boolean fresh) {
            this.helper = helper;
            this.profile = profile;
            this.fresh = fresh;
        }

        Mock creative(BooleanSupplier creative) {
            this.creative = creative;
            return this;
        }

        Mock spectator(BooleanSupplier spectator) {
            this.spectator = spectator;
            return this;
        }

        /**
         * 把发往该玩家的出站包按发送顺序记进 {@code outbox}（记完照旧吞掉）。元素是未编码的 {@code Packet} 对象，成对
         * 发送的包以 {@code ClientboundBundlePacket} 包着；登录批次也在其内，因为连接在玩家入世界之前就已挂上记录。
         */
        Mock outbox(@Nullable List<Object> outbox) {
            this.outbox = outbox;
            return this;
        }

        Mock inbox(@Nullable List<Component> inbox) {
            this.inbox = inbox;
            return this;
        }

        Mock unconnected() {
            this.connect = false;
            return this;
        }

        Mock pastSpawnInvulnerability() {
            this.pastSpawnInvulnerability = true;
            return this;
        }

        /** 铺好 {@link #ground}，在 {@link #CENTER} 构建站在其上的玩家。 */
        ServerPlayer onGround() {
            ground(helper);
            return at(CENTER);
        }

        /** 构建玩家并用 {@link #place} 放到场景相对位置。 */
        ServerPlayer at(Vec3 relative) {
            ServerPlayer player = build();
            place(player, helper, relative);
            return player;
        }

        ServerPlayer build() {
            if (fresh) forgetSaves(helper.getLevel().getServer(), profile.getId());
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
            ServerPlayer player = player(cookie);
            if (save != null) player.load(save);
            if (connect) {
                MinecraftServer server = helper.getLevel().getServer();
                Connection connection = new Connection(PacketFlow.SERVERBOUND);
                new EmbeddedChannel(connection, new DropOutbound(outbox));
                //noinspection UnstableApiUsage
                NetworkRegistry.configureMockConnection(connection);
                server.getPlayerList().placeNewPlayer(connection, player, cookie);
                player.setGameMode(GameType.SURVIVAL);
                helper.testInfo.addListener(new LogOutAtEnd(server, player.getUUID()));
            }
            if (pastSpawnInvulnerability) {
                for (int tick = 0; tick < 61; tick++) player.tick();
            }
            return player;
        }

        private static void forgetSaves(MinecraftServer server, UUID uuid) {
            try {
                Files.deleteIfExists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(uuid + ".dat"));
                Files.deleteIfExists(server.getWorldPath(LevelResource.PLAYER_DATA_DIR).resolve(uuid + ".dat_old"));
                Files.deleteIfExists(server.getWorldPath(LevelResource.PLAYER_ADVANCEMENTS_DIR).resolve(uuid + ".json"));
                Files.deleteIfExists(server.getWorldPath(LevelResource.PLAYER_STATS_DIR).resolve(uuid + ".json"));
            } catch (IOException exception) {
                throw new UncheckedIOException(exception);
            }
        }

        private ServerPlayer player(CommonListenerCookie cookie) {
            BooleanSupplier creative = this.creative;
            BooleanSupplier spectator = this.spectator;
            List<Component> inbox = this.inbox;
            return new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(),
                    cookie.gameProfile(), cookie.clientInformation()) {
                @Override
                public boolean isSpectator() { return spectator.getAsBoolean(); }

                @Override
                public boolean isCreative() { return creative.getAsBoolean(); }

                @Override
                public void sendSystemMessage(@NotNull Component message) { if (inbox != null) inbox.add(message); }
            };
        }
    }

    /** 吞掉连接的全部出站包，模拟玩家没有客户端可收；给了 {@code outbox} 就先记一笔。 */
    private static final class DropOutbound extends ChannelOutboundHandlerAdapter {
        private final @Nullable List<Object> outbox;

        private DropOutbound(@Nullable List<Object> outbox) { this.outbox = outbox; }

        @Override
        public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) {
            if (outbox != null) outbox.add(message);
            ReferenceCountUtil.release(message);
            promise.setSuccess();
        }
    }

    /** 测试通过或失败时把模拟玩家（及其重生后的替身）登出服务器，免得渗入后续测试。 */
    private record LogOutAtEnd(MinecraftServer server, UUID uuid) implements GameTestListener {

        @Override
        public void testStructureLoaded(@NotNull GameTestInfo info) {}

        @Override
        public void testPassed(@NotNull GameTestInfo info, @NotNull GameTestRunner runner) { logOut(); }

        @Override
        public void testFailed(@NotNull GameTestInfo info, @NotNull GameTestRunner runner) { logOut(); }

        @Override
        public void testAddedForRerun(@NotNull GameTestInfo old, @NotNull GameTestInfo next,
                @NotNull GameTestRunner runner) {}

        private void logOut() {
            ServerPlayer player = server.getPlayerList().getPlayer(uuid);
            if (player != null) server.getPlayerList().remove(player);
        }
    }
}
