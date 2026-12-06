package net.alex.guzhenren.item.gu.stack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

/**
 * 需照顾蛊[Tended Gu]的单物品栈炼化状态记录：保存是否炼化、炼化进度与道痕蚀刻类本轮已投入的真元。
 * <ul>
 *   <li>本记录挂载于 {@code REFINED_GU_STATE} 数据组件；蛊虫饱食度另存 {@link GuSatiety}（炼化完成时写入），物品冷却到
 *       期刻另存 {@code COOLDOWN_UNTIL}。</li>
 *   <li>{@code with*} 副本方法拆写成代码块，以便将单行长度控制在 120 列以内。</li>
 * </ul>
 */

public record RefinedGuState(boolean refined, int refineProgress, int investedEssence) {

    public static final RefinedGuState WILD = new RefinedGuState(false, 0, 0);
    public static final Codec<RefinedGuState> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("refined", false).forGetter(RefinedGuState::refined),
            Codec.INT.optionalFieldOf("refine_progress", 0).forGetter(RefinedGuState::refineProgress),
            Codec.INT.optionalFieldOf("invested_essence", 0).forGetter(RefinedGuState::investedEssence)
    ).apply(instance, RefinedGuState::new));

    public static @NotNull RefinedGuState decode(@NotNull FriendlyByteBuf buf) {
        return new RefinedGuState(buf.readBoolean(), buf.readVarInt(), buf.readVarInt());
    }

    public static void encode(@NotNull FriendlyByteBuf buf, @NotNull RefinedGuState value) {
        buf.writeBoolean(value.refined());
        buf.writeVarInt(value.refineProgress());
        buf.writeVarInt(value.investedEssence());
    }

    public RefinedGuState {
        refineProgress = Math.max(0, refineProgress);
        investedEssence = Math.max(0, investedEssence);
    }

    //region the with* copies [with 副本]
    public RefinedGuState withRefine(int value) {
        return new RefinedGuState(refined, value, investedEssence);
    }

    public RefinedGuState withInvested(int value) {
        return new RefinedGuState(refined, refineProgress, value);
    }
    //endregion
}
