package net.alex.guzhenren.item.gunext.form.restore;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.core.ModEvents;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.rewind.ChunkKind;
import net.alex.guzhenren.gameplay.rewind.ChunkRestoreQueue;
import net.alex.guzhenren.gameplay.rewind.ChunkRewindService;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import org.jetbrains.annotations.Nullable;

/**
 * 地形恢复形态（{@link GuType#TERRAIN}）：山如故[Mountain As Before Gu]与江如故[River As Before Gu]把周围同类区块按世界
 * 种子恢复为生成时的裸地形，从旧框架 {@code TerrainAsBeforeGuItem} 迁入。
 * <ul>
 *   <li>本蛊参数经构造传入：区块类别 {@link ChunkKind}（山如故 {@code LAND}、江如故 {@code WATER}）。范围固定为
 *       以玩家所在区块为中心、半径 {@code ChunkRewindService.RESTORE_RADIUS}（2，即 5×5）内已加载且同类别的区块，
 *       交 {@code ChunkRewindService.rewindAround} 自中心一圈圈向外恢复，至多
 *       {@code ChunkRestoreQueue.RESTORE_TICKS}（8 秒）。</li>
 *   <li>表无功倍标记：旧码五转功倍蛊把半径放到 4（9×9）的规则取消（规则落差）。</li>
 *   <li>{@link #check}（在扣费前）：{@code ModEvents.canGrief} 不许改地形（如关闭 {@code mobGriefing}）以
 *       {@link #FAILED_NO_GRIEF} 拒绝；中心区块未加载回 {@link Refusal#CANNOT_USE}；中心区块类别不符回
 *       {@link Refusal#WRONG_TARGET}。</li>
 *   <li>养蛊为 {@code raise/no_need/daily}，次数、透支与真元归引擎；冷却 1 秒在 {@link GuType} 上。</li>
 *   <li>{@link #getMismatch}：行须含 {@code use/active}，且无功倍标记。</li>
 * </ul>
 */

public final class TerrainRestore extends SubForm {

    public static final String FAILED_NO_GRIEF = "guzhenren.item.failed.as_before_no_grief";
    private final ChunkKind kind;

    public TerrainRestore(ChunkKind kind) {
        super(GuType.TERRAIN);
        this.kind = kind;
    }

    public ChunkKind getKind() { return kind; }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "restores the land on an active use but is not active";
        return tags.amplify() == GuAmplify.NONE ? null : "restores a fixed range but is amplified on " + tags.amplify();
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with("radius_chunks", ChunkRewindService.RESTORE_RADIUS)
                .with("restore_ticks", ChunkRestoreQueue.RESTORE_TICKS);
    }
    //endregion

    //region active use [主动催动]
    @Override
    public @Nullable Refusal check(CastContext context) {
        ServerPlayer player = context.player();
        ServerLevel level = player.serverLevel();
        if (!ModEvents.canGrief(level, player)) return new Refusal(FAILED_NO_GRIEF);

        LevelChunk center = getLoaded(level, player.chunkPosition());
        if (center == null) return new Refusal(Refusal.CANNOT_USE);
        return ChunkKind.of(level, center) == kind ? null : new Refusal(Refusal.WRONG_TARGET);
    }

    @Override
    public void apply(CastContext context) {
        ServerPlayer player = context.player();
        ServerLevel level = player.serverLevel();
        ChunkPos center = player.chunkPosition();
        int radius = ChunkRewindService.RESTORE_RADIUS;
        List<ChunkPos> targets = new ArrayList<>();
        for (int x = center.x - radius; x <= center.x + radius; x++) {
            for (int z = center.z - radius; z <= center.z + radius; z++) {
                LevelChunk chunk = getLoaded(level, new ChunkPos(x, z));
                if (chunk != null && ChunkKind.of(level, chunk) == kind) targets.add(chunk.getPos());
            }
        }
        ChunkRewindService.rewindAround(level, center, radius, targets);
    }
    //endregion

    private static @Nullable LevelChunk getLoaded(ServerLevel level, ChunkPos pos) {
        return level.getChunkSource().getChunkNow(pos.x, pos.z);
    }
}
