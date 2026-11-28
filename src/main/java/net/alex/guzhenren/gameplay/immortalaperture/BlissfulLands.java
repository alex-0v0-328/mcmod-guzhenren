package net.alex.guzhenren.gameplay.immortalaperture;

import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.clock.LevelClocks;
import net.alex.guzhenren.gameplay.dimension.DimensionTravelService;
import net.alex.guzhenren.gameplay.immortalaperture.farm.FarmWork;
import net.alex.guzhenren.gameplay.immortalaperture.farm.FieldPlans;
import net.alex.guzhenren.gameplay.immortalaperture.gu.GuWork;
import net.alex.guzhenren.gameplay.immortalaperture.herd.HerdWork;
import net.alex.guzhenren.gameplay.immortalaperture.herd.PastureWork;
import net.alex.guzhenren.gameplay.immortalaperture.herd.ProduceWork;
import net.alex.guzhenren.gameplay.immortalaperture.managementpanel.EarthSpiritMenu;
import net.alex.guzhenren.gameplay.immortalaperture.managementpanel.EarthSpiritPanel;
import net.alex.guzhenren.gameplay.immortalaperture.managementpanel.MapPart;
import net.alex.guzhenren.gameplay.immortalaperture.mappipeline.LandMaps;
import net.alex.guzhenren.gameplay.immortalaperture.mappipeline.MapMarkSource;
import net.alex.guzhenren.gameplay.immortalaperture.mappipeline.MapView;
import net.alex.guzhenren.gameplay.immortalaperture.mappipeline.MapViewerGate;
import net.alex.guzhenren.gameplay.immortalaperture.spring.SpringWork;
import net.alex.guzhenren.gameplay.immortalaperture.state.BlissfulLand;
import net.alex.guzhenren.gameplay.immortalaperture.state.BlissfulLandData;
import net.alex.guzhenren.gameplay.immortalaperture.state.BlissfulLandLookup;
import net.alex.guzhenren.gameplay.immortalaperture.state.EarthSpiritEntity;
import net.alex.guzhenren.gameplay.immortalaperture.state.LandCensus;
import net.alex.guzhenren.gameplay.immortalaperture.state.LandClock;
import net.alex.guzhenren.gameplay.immortalaperture.state.LandHostingJob;
import net.alex.guzhenren.gameplay.immortalaperture.state.LandMembership;
import net.alex.guzhenren.gameplay.immortalaperture.state.LandOwnerChangeEvent;
import net.alex.guzhenren.gameplay.immortalaperture.state.LandSite;
import net.alex.guzhenren.gameplay.immortalaperture.storage.BlissfulStorage;
import net.alex.guzhenren.gameplay.immortalaperture.territory.TerritoryWork;
import net.alex.guzhenren.gameplay.secretrealm.RealmSite;
import net.alex.guzhenren.gameplay.secretrealm.SecretRealms;
import net.alex.guzhenren.registry.world.ModDimensions;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 福地[Blissful Land]的调度入口：认主与失主时机、地灵补生成、福地时钟与托管轮、割弃区块清空、虚空拉回、免震荡判定。
 * <ul>
 *   <li>⚠ 福地维度不存在（没装 Gu World）时 {@link BlissfulLandLookup#level} 为空，以下全部不做；秘境未解出时
 *       {@link BlissfulLandLookup#siteOf} 为空，认主与地灵补生都不做。{@link #checkBorders} 在开服时核对每块福地维度的
 *       世界边界是否正好 {@code half × 32} 格（两仓各写一份边长），不一致只记错误日志。</li>
 *   <li>认主：{@link #tickPlayer} 挂在 {@code Heartbeat}（每秒），玩家在福地维度、福地无主且秘境山心已解出时判定。</li>
 *   <li>失主：{@link #onDeath} 在任何维度死亡时（「死亡不掉落」开着就不算），{@link #onReset} 在角色重置时（非保留死亡
 *       的克隆也会走重置，重复失主无副作用）。易主后 {@link #onOwnerChanged} 替各功能收尾：认主重挂田与牧场的强加载，
 *       失主撤强加载（托管只在有主时跑，没有开关可关）。</li>
 *   <li>{@link #tickServer} 每刻：清 1 个割弃区块；每 {@value #SPIRIT_CHECK_TICKS} 刻：行宫区块与其实体都已加载时，地灵
 *       不在就先认领附近现有的、没有才补生成（多余的移除）；推进福地时钟（见下条）；每秒推进一步标准田规划队列
 *       （{@link FieldPlans}），给开着面板的主人补满一块田的空格（{@link FarmWork#topUp}，只取库藏）并刷新快照（只算他正在
 *       看的页）；每刻最后驱动地图管线（{@link LandMaps#tick}，
 *       订阅门与标记来源由本类传入，地图视口载荷也经 {@link #mapView} 转进去）。</li>
 *   <li>福地时钟（Alex 定）：{@link #attachClocks} 开服时给每块福地维度挂上自己的昼夜钟（{@link LandClock}）。
 *       {@link #getSpeed}（传在线的主人，离线传空）：有主且主人不在这块福地里（在别的维度或离线）时每个服务端刻共跑
 *       {@link BlissfulLand#timeSpeed} 遍，主人在内或无主只跑 1 遍；原版已跑的那遍之外由本类经
 *       {@link LevelClocks#runExtraPass} 补跑，本刻超时就少跑（{@link LevelClocks#hasBudget}），{@code /tick freeze} 时不
 *       走。每跑一遍时钟进一刻，刻数逢 {@value LandHostingJob#INTERVAL_TICKS} 的整倍且有主时按 {@link #HOSTING_JOBS}
 *       的顺序（种植、养殖、牧场产物、元泉）跑各功能的托管任务，各用各的预算，都没有开关（Alex 定）。</li>
 *   <li>元泉收集（{@link SpringWork}）排在最后；蛊虫不自动捕获（Alex 定）；区块加载时（{@link #onChunkLoad}）顺带登记
 *       区块里的元泉泉位。</li>
 *   <li>{@link #storageHere}：人在自己当主人的福地里时给出那块福地的库藏，蛊粮直供（{@code GuHunger}）用它；别处、
 *       非主人都是空。</li>
 *   <li>{@link #tickPlayerFast} 每刻：福地里跌出最低建造高度就拉回入口（割弃侧没有边界墙）。</li>
 * </ul>
 */

public final class BlissfulLands {

    private BlissfulLands() {}

    public static final int SPIRIT_CHECK_TICKS = 10 * Ticks.SECOND;
    public static final int SPIRIT_SEARCH = 16;
    public static final List<LandHostingJob> HOSTING_JOBS = List.of(FarmWork::host, HerdWork::host, ProduceWork::host,
            SpringWork::host);
    public static final MapViewerGate MAP_VIEWER_GATE = EarthSpiritPanel::mapViewerLand;
    public static final List<MapMarkSource> MAP_MARK_SOURCES = List.of(HerdWork::mapMarks, GuWork::mapMarks);

    //region Ownership [认主与失主]
    public static void tickPlayer(@NotNull ServerPlayer player) {
        BlissfulLand land = BlissfulLandLookup.landOf(player.level());
        if (land == null) return;

        BlissfulLandData data = BlissfulLandData.get(player.server, land);
        RealmSite realm = SecretRealms.siteOf(player.server, land.realm());
        if (realm != null) {
            LandMembership.tryClaim(player.serverLevel(), data, realm, BlissfulLandLookup.siteOf(realm, land).summitY(),
                    player);
        }
    }

    public static void onDeath(@NotNull ServerPlayer player) {
        if (player.serverLevel().getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) return;
        loseAll(player);
    }

    public static void onReset(@NotNull ServerPlayer player) { loseAll(player); }

    public static void onOwnerChanged(@NotNull LandOwnerChangeEvent event) {
        ServerLevel level = event.getLevel();
        BlissfulLandData data = event.getData();
        if (event.isClaimed()) {
            if (level == null) return;
            FarmWork.retain(level, data);
            PastureWork.retain(level, data);
            return;
        }
        if (level == null) return;
        FarmWork.release(level, data);
        PastureWork.release(level, data);
    }

    private static void loseAll(ServerPlayer player) {
        for (BlissfulLand land : BlissfulLand.ALL) {
            BlissfulLandData data = BlissfulLandData.get(player.server, land);
            if (!data.isOwner(player.getUUID())) continue;
            LandMembership.lose(player.server, BlissfulLandLookup.level(player.server, land), data);
        }
    }

    public static @Nullable BlissfulStorage storageHere(@NotNull ServerPlayer player) {
        BlissfulLand land = BlissfulLandLookup.landOf(player.level());
        if (land == null) return null;

        BlissfulLandData data = BlissfulLandData.get(player.server, land);
        return data.isOwner(player.getUUID()) ? BlissfulStorage.of(data) : null;
    }

    public static boolean isExempt(@NotNull ServerPlayer player) {
        BlissfulLand land = BlissfulLandLookup.landOf(player.level());
        return land != null && LandMembership.isExempt(BlissfulLandData.get(player.server, land), player);
    }
    //endregion

    //region Ticks [调度]
    public static void attachClocks(@NotNull MinecraftServer server) {
        for (BlissfulLand land : BlissfulLand.ALL) {
            ServerLevel level = BlissfulLandLookup.level(server, land);
            if (level == null) continue;
            LevelClocks.attach(level, LandClock.of(BlissfulLandData.get(server, land)));
        }
    }

    public static void tickServer(@NotNull MinecraftServer server, @NotNull BooleanSupplier hasTime) {
        int tick = server.getTickCount();
        for (BlissfulLand land : BlissfulLand.ALL) {
            ServerLevel level = BlissfulLandLookup.level(server, land);
            if (level == null) continue;

            TerritoryWork.tick(level);
            BlissfulLandData data = BlissfulLandData.get(server, land);
            if (tick % SPIRIT_CHECK_TICKS == 0) keepSpirit(level, land, data);
            tickClock(server, level, data, hasTime);
            if (tick % Ticks.SECOND == 0) FieldPlans.tick(level, data, () -> MapPart.plot(level, data));
        }
        if (tick % Ticks.SECOND == 0) {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!(player.containerMenu instanceof EarthSpiritMenu)) continue;
                topUpFields(player);
                EarthSpiritPanel.refresh(player, Component.empty());
            }
        }
        LandMaps.tick(server, MAP_VIEWER_GATE, MAP_MARK_SOURCES);
    }

    private static void tickClock(MinecraftServer server, ServerLevel level, BlissfulLandData data,
                                  BooleanSupplier hasTime) {
        if (!server.tickRateManager().runsNormally()) return;

        UUID owner = data.owner();
        int speed = getSpeed(level, data, owner == null ? null : server.getPlayerList().getPlayer(owner));
        LandClock.of(data).setSpeed(speed);
        advanceClock(server, level, data);
        for (int pass = 1; pass < speed && LevelClocks.hasBudget(); pass++) {
            LevelClocks.runExtraPass(level, hasTime);
            LandCensus.invalidate(level);
            advanceClock(server, level, data);
        }
    }

    public static int getSpeed(@NotNull ServerLevel level, @NotNull BlissfulLandData data,
                               @Nullable ServerPlayer owner) {
        if (!data.hasOwner()) return 1;
        return owner != null && owner.level() == level ? 1 : data.land().timeSpeed();
    }

    public static void advanceClock(@NotNull MinecraftServer server, @NotNull ServerLevel level,
                                    @NotNull BlissfulLandData data) {
        LandClock clock = LandClock.of(data);
        clock.advance(level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT));
        if (clock.ticks() % LandHostingJob.INTERVAL_TICKS == 0 && data.hasOwner()) host(server, level, data);
    }

    private static void topUpFields(ServerPlayer player) {
        BlissfulLand land = EarthSpiritPanel.mapViewerLand(player);
        if (land == null) return;
        ServerLevel level = BlissfulLandLookup.level(player.server, land);
        if (level != null) FarmWork.topUp(level, BlissfulLandData.get(player.server, land));
    }

    public static void checkBorders(@NotNull MinecraftServer server) {
        for (BlissfulLand land : BlissfulLand.ALL) {
            ServerLevel level = BlissfulLandLookup.level(server, land);
            if (level == null) continue;
            double expected = land.half() * 2.0D * 16.0D;
            double size = level.getWorldBorder().getSize();
            if (Math.abs(size - expected) < 0.5D) continue;
            Guzhenren.LOGGER.error("Blissful land {} has a {}-block world border but this mod expects {} blocks"
                    + " ({} chunks a side); the land size in Gu World and in BlissfulLand disagree", land.id(), size,
                    expected, land.half() * 2);
        }
    }

    public static void mapView(@NotNull ServerPlayer player, @NotNull MapView view) {
        LandMaps.view(player, view, MAP_VIEWER_GATE);
    }

    public static int host(@NotNull MinecraftServer server, @NotNull ServerLevel level,
                           @NotNull BlissfulLandData data) {
        UUID owner = data.owner();
        ServerPlayer online = owner == null ? null : server.getPlayerList().getPlayer(owner);
        int handled = 0;
        for (LandHostingJob job : HOSTING_JOBS) handled += job.host(level, data, online);
        LandCensus.invalidate(level);
        return handled;
    }

    public static void keepSpirit(@NotNull ServerLevel level, @NotNull BlissfulLand land,
                                  @NotNull BlissfulLandData data) {
        LandSite site = BlissfulLandLookup.siteOf(level.getServer(), land);
        if (site == null) return;
        BlockPos palace = site.palace();
        if (!level.isLoaded(palace) || !level.areEntitiesLoaded(ChunkPos.asLong(palace))) return;
        UUID known = data.spirit();
        if (known != null && level.getEntity(known) instanceof EarthSpiritEntity spirit && spirit.isAlive()) return;

        List<EarthSpiritEntity> found = level.getEntitiesOfClass(EarthSpiritEntity.class,
                new AABB(palace).inflate(SPIRIT_SEARCH), EarthSpiritEntity::isAlive);
        if (!found.isEmpty()) {
            data.setSpirit(found.getFirst().getUUID());
            for (int i = 1; i < found.size(); i++) found.get(i).discard();
            return;
        }
        EarthSpiritEntity spirit = land.spirit().get().create(level);
        if (spirit == null) return;
        spirit.moveTo(palace.getX() + 0.5D, palace.getY(), palace.getZ() + 0.5D, 0.0F, 0.0F);
        level.addFreshEntity(spirit);
        data.setSpirit(spirit.getUUID());
    }

    public static void onChunkLoad(@NotNull ServerLevel level, @NotNull LevelChunk chunk) {
        BlissfulLand land = BlissfulLandLookup.landOf(level);
        if (land == null) return;
        BlissfulLandData data = BlissfulLandData.get(level.getServer(), land);
        TerritoryWork.onChunkLoad(level, data.territory(), chunk);
        SpringWork.onChunkLoad(data, chunk);
    }

    public static void tickPlayerFast(@NotNull ServerPlayer player) {
        if (BlissfulLandLookup.landOf(player.level()) == null
                || player.getY() >= player.level().getMinBuildHeight()) {
            return;
        }

        ModDimensions.AnchoredDimension anchor = ModDimensions.ANCHORED_DIMENSIONS.get(player.level().dimension());
        if (anchor == null) return;
        DimensionTravelService.rescueIfBelowVoid(player,
                DimensionTravelService.getArrival(player.serverLevel(), anchor));
    }
    //endregion
}
