package net.alex.guzhenren.item.gunext.stack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * 凡蛊的单物品栈炼化状态记录：保存是否炼化、炼化进度与按用计（道痕蚀刻类）本轮已投入的真元。
 * <ul>
 *   <li>本记录挂载于 {@code REFINED_GU_STATE_NEXT} 数据组件（过渡期临时 ID {@code refined_gu_state_next}，整合时回
 *       {@code refined_gu_state}），{@link #get} 与 {@link #isRefined} 是读它的入口，缺组件即野生；蛊虫饱食度另存
 *       {@link GuSatiety}（炼化完成时写入），功倍增幅另存 {@link AmplifyCharge}。</li>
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

    public static RefinedGuState get(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.REFINED_GU_STATE_NEXT, WILD);
    }

    public static boolean isRefined(ItemStack stack) { return get(stack).refined(); }

    //region the with* copies [with 副本]
    public RefinedGuState withRefine(int value) {
        return new RefinedGuState(refined, value, investedEssence);
    }

    public RefinedGuState withInvested(int value) {
        return new RefinedGuState(refined, refineProgress, value);
    }
    //endregion
}
