package net.alex.guzhenren.item.gunext.form.restore;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.rewind.PlayerRewindService;
import net.alex.guzhenren.gameplay.rewind.PlayerSnapshot;
import net.alex.guzhenren.gameplay.rewind.RewindClock;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.form.restore.rewind.RewindSnapshots;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * 时间回溯形态（{@link GuType#TIME_REWIND}）：人如故[Man As Before Gu]把自身状态回溯到约一天前的快照，从旧框架
 * {@code ManAsBeforeGuItem} 迁入；快照的采样在子包 {@link RewindSnapshots}。
 * <ul>
 *   <li>回溯与不回溯的项目由 {@link PlayerSnapshot} 与 {@code PlayerRewindService.restore} 定（生命、饥饿、药水与
 *       流派效果、魂魄、念头、临时僵尸剩余时间；不含真元、寿元、物品、位置）。选取距今至少
 *       {@code RewindClock.MIN_AGE_TICKS}（1 个游戏日）中最新的一份，还原点落在 1–1.5 天前。</li>
 *   <li>没有合格快照时 {@link #check} 以 {@link #FAILED_NO_RECORD} 拒绝（在扣费前）；快照不同步客户端，形态检查本就只在
 *       服务端跑。</li>
 *   <li>养蛊为 {@code raise/no_need/daily}：每日 5 次、透支与罚期、单次真元 {@code 100 × 8^(R-1)} 全由引擎按行算；冷却
 *       1 秒在 {@link GuType} 上。表无功倍标记，不读增幅。</li>
 *   <li>{@link #getMismatch}：行须含 {@code use/active}，且无功倍标记。</li>
 * </ul>
 */

public final class TimeRewind extends SubForm {

    public static final String FAILED_NO_RECORD = "guzhenren.item.failed.as_before_no_record";

    public TimeRewind() { super(GuType.TIME_REWIND); }

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (!tags.has(GuUse.ACTIVE)) return "rewinds on an active use but is not active";
        return tags.amplify() == GuAmplify.NONE ? null : "rewinds but is amplified on " + tags.amplify();
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with("snapshot_interval_ticks", RewindClock.INTERVAL_TICKS)
                .with("min_age_ticks", RewindClock.MIN_AGE_TICKS).with("snapshots_kept", RewindClock.RING_SIZE);
    }
    //endregion

    //region active use [主动催动]
    @Override
    public @Nullable Refusal check(CastContext context) {
        ServerPlayer player = context.player();
        return PlayerRewindService.pick(player, player.level().getGameTime()) == null
                ? new Refusal(FAILED_NO_RECORD) : null;
    }

    @Override
    public void apply(CastContext context) {
        ServerPlayer player = context.player();
        PlayerSnapshot snapshot = PlayerRewindService.pick(player, player.level().getGameTime());
        if (snapshot != null) PlayerRewindService.restore(player, snapshot);
    }
    //endregion
}
