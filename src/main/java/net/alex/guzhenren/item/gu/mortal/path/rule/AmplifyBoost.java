package net.alex.guzhenren.item.gu.mortal.path.rule;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 功倍修饰[Amplify Boost]流派效果的 {@code payload}：倍数 {@code factor}（功倍蛊转数序号）、剩余次数 {@code usesLeft}、
 * 目标蛊与功倍蛊的物品注册 ID；效果的 {@code endTick} 即留存到期。
 * <ul>
 *   <li>修饰只对 {@link #targets} 认得的那只蛊生效；每次成功催动目标蛊由 {@link AmplifyBoosts} 经 {@link #spendOne}
 *       扣 1 次，扣到 0 即移除。</li>
 *   <li>{@link #getRetentionTicks} 由两只蛊的物品 ID 重算留存总长（{@code 10 + 5 × 转数差} 秒），HUD 据此画剩余比例，载荷
 *       不另存初值。</li>
 * </ul>
 */

public record AmplifyBoost(int factor, int usesLeft, @NotNull ResourceLocation target,
                           @NotNull ResourceLocation amplifier) {

    public static final MapCodec<AmplifyBoost> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.INT.fieldOf("factor").forGetter(AmplifyBoost::factor),
            Codec.INT.fieldOf("uses_left").forGetter(AmplifyBoost::usesLeft),
            ResourceLocation.CODEC.fieldOf("target").forGetter(AmplifyBoost::target),
            ResourceLocation.CODEC.fieldOf("amplifier").forGetter(AmplifyBoost::amplifier)
    ).apply(instance, AmplifyBoost::new));
    public static final StreamCodec<FriendlyByteBuf, AmplifyBoost> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, AmplifyBoost::factor, ByteBufCodecs.VAR_INT, AmplifyBoost::usesLeft,
            ResourceLocation.STREAM_CODEC, AmplifyBoost::target, ResourceLocation.STREAM_CODEC, AmplifyBoost::amplifier,
            AmplifyBoost::new);

    public boolean targets(@NotNull MortalGuItem gu) { return target.equals(gu.getEffectSource()); }

    public @NotNull AmplifyBoost spendOne() { return new AmplifyBoost(factor, usesLeft - 1, target, amplifier); }

    public @Nullable MortalGuItem getAmplifierGu() {
        return BuiltInRegistries.ITEM.get(amplifier) instanceof MortalGuItem gu ? gu : null;
    }

    public @NotNull Component getTargetName() { return BuiltInRegistries.ITEM.get(target).getDescription(); }

    public int getRetentionTicks() {
        if (BuiltInRegistries.ITEM.get(amplifier) instanceof AmplifyEffectGuItem gu
                && BuiltInRegistries.ITEM.get(target) instanceof MortalGuItem driven) {
            return gu.getRetentionSeconds(driven) * Ticks.SECOND;
        }
        return usesLeft * Ticks.SECOND;
    }
}
