package net.alex.guzhenren.item.gunext.form.resource;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;

/**
 * 九叶生机草[Nine Leaf Vitality Grass]（{@link LeafYield}）的叶片生长状态：上次写入时的叶片数与结算时刻（游戏时间，各维度
 * 共用同一时钟）。
 * <ul>
 *   <li>挂在叶片生长数据组件上（ID {@code leaf_growth}，由 {@link LeafYield} 构造时注入），不逐刻写回；{@link #settle}
 *       按当前时刻与再生刻数惰性推算已长出的叶片（上限 {@link #MAX_LEAVES}），放在箱子、地面或他人背包里照常生长，两端读
 *       同一时间戳算出同一叶数。</li>
 *   <li>⚠ 满叶时 {@link #settle} 把时间戳推到当前时刻，摘下首片后从摘的那一刻重新计时；未满时摘叶（{@link #pick}）或
 *       催生（{@link #grow}）都保留下一片已攒的进度；时间戳超前于当前时刻（换存档）时重设起点重新等，不会永久卡住。</li>
 *   <li>{@link #getPickedStage} 给物品模型三档外观：7～9 片满叶（{@code 0.0F}），1～6 片半叶（{@link #PICKED_HALF}），
 *       0 片光杆（{@link #PICKED_BARE}）。</li>
 * </ul>
 */

public record LeafGrowth(int leaves, long settledAt) {

    public static final int MAX_LEAVES = 9;
    public static final LeafGrowth FULL = new LeafGrowth(MAX_LEAVES, 0L);
    public static final float PICKED_HALF = 0.5F;
    public static final float PICKED_BARE = 1.0F;
    private static final int FULL_LOOK_FROM = 7;
    public static final Codec<LeafGrowth> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("leaves", MAX_LEAVES).forGetter(LeafGrowth::leaves),
            Codec.LONG.optionalFieldOf("settled_at", 0L).forGetter(LeafGrowth::settledAt)
    ).apply(instance, LeafGrowth::new));

    public static @NotNull LeafGrowth decode(@NotNull FriendlyByteBuf buf) {
        return new LeafGrowth(buf.readVarInt(), buf.readVarLong());
    }

    public static void encode(@NotNull FriendlyByteBuf buf, @NotNull LeafGrowth value) {
        buf.writeVarInt(value.leaves());
        buf.writeVarLong(value.settledAt());
    }

    public LeafGrowth {
        leaves = Mth.clamp(leaves, 0, MAX_LEAVES);
    }

    public LeafGrowth settle(long now, int regrowTicks) {
        if (leaves >= MAX_LEAVES || now < settledAt) return new LeafGrowth(leaves, now);

        long grown = (now - settledAt) / regrowTicks;
        if (leaves + grown >= MAX_LEAVES) return new LeafGrowth(MAX_LEAVES, now);
        return new LeafGrowth(leaves + (int) grown, settledAt + grown * regrowTicks);
    }

    public int getTicksToNextLeaf(long now, int regrowTicks) {
        LeafGrowth settled = settle(now, regrowTicks);
        return settled.leaves >= MAX_LEAVES ? 0 : (int) (regrowTicks - (now - settled.settledAt));
    }

    public LeafGrowth pick(long now, int regrowTicks) {
        LeafGrowth settled = settle(now, regrowTicks);
        return settled.leaves <= 0 ? settled : new LeafGrowth(settled.leaves - 1, settled.settledAt);
    }

    public LeafGrowth grow(long now, int regrowTicks) {
        LeafGrowth settled = settle(now, regrowTicks);
        return settled.leaves + 1 >= MAX_LEAVES
                ? new LeafGrowth(MAX_LEAVES, now)
                : new LeafGrowth(settled.leaves + 1, settled.settledAt);
    }

    public static float getPickedStage(int leaves) {
        if (leaves >= FULL_LOOK_FROM) return 0.0F;
        return leaves > 0 ? PICKED_HALF : PICKED_BARE;
    }
}
