package net.alex.guzhenren.item.gunext.stack;

import com.google.common.math.IntMath;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.MortalRank;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 功倍蛊[Amplify Effect Gu]挂在目标蛊上的增幅：挂在 {@code AMPLIFY_CHARGE} 数据组件上，存倍数、剩余次数与功倍蛊的物品
 * ID，用完即移除；增幅哪一项由目标行的功倍标记推出，不存。
 * <ul>
 *   <li>挂：倍数 = 功倍蛊转数（{@link #getFactor}）；次数见 {@link #getUses}：攻击按目标养蛊高 / 中 / 低频
 *       20 / 5 / 1 次，护盾与时长 1 次。能否挂见 {@link #canAttach}：目标有功倍标记、转数不高于功倍蛊、身上没有未用完
 *       的增幅（不可重挂）。</li>
 *   <li>读：{@link #scale(ItemStack, GuAmplify, GuAmplify, float)} 等只在目标行的标记等于所问的那一项时乘倍数，催动上下文
 *       经它们读；{@code amplifier} 供被增幅的效果写律道道痕。</li>
 *   <li>扣：{@link #consume} 扣 1 次，扣到 0 返回 {@code null}（调用方移除组件）；何时扣、写回物品栈归功倍引擎。</li>
 * </ul>
 */

public record AmplifyCharge(int factor, int usesLeft, ResourceLocation amplifier) {

    public static final Codec<AmplifyCharge> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("factor").forGetter(AmplifyCharge::factor),
            Codec.INT.fieldOf("uses_left").forGetter(AmplifyCharge::usesLeft),
            ResourceLocation.CODEC.fieldOf("amplifier").forGetter(AmplifyCharge::amplifier)
    ).apply(instance, AmplifyCharge::new));
    private static final int ATTACK_USES_HIGH = 20;
    private static final int ATTACK_USES_MID = 5;
    private static final int ATTACK_USES_LOW = 1;
    private static final int NEXT_EFFECT_USES = 1;

    public static @NotNull AmplifyCharge decode(@NotNull FriendlyByteBuf buf) {
        return new AmplifyCharge(buf.readVarInt(), buf.readVarInt(), buf.readResourceLocation());
    }

    public static void encode(@NotNull FriendlyByteBuf buf, @NotNull AmplifyCharge value) {
        buf.writeVarInt(value.factor());
        buf.writeVarInt(value.usesLeft());
        buf.writeResourceLocation(value.amplifier());
    }

    public AmplifyCharge {
        factor = Math.max(1, factor);
        usesLeft = Math.max(0, usesLeft);
    }

    //region attaching [挂]
    public static int getFactor(Rank amplifierRank) { return MortalRank.getNumber(amplifierRank); }

    public static int getUses(GuAmplify kind, GuRaise targetRaise) {
        return switch (kind) {
            case NONE -> 0;
            case ATTACK -> switch (targetRaise) {
                case DAILY_HIGH -> ATTACK_USES_HIGH;
                case DAILY_MID -> ATTACK_USES_MID;
                case DAILY_LOW -> ATTACK_USES_LOW;
                case BY_USAGE, NO_NEED_DAILY, NO_NEED, SINGLE_USE -> 0;
            };
            case SHIELD, DURATION -> NEXT_EFFECT_USES;
        };
    }

    public static boolean canAttach(Rank amplifierRank, Rank targetRank, GuAmplify targetKind,
                                    @Nullable AmplifyCharge current) {
        return targetKind.isMarked() && current == null
                && MortalRank.getNumber(targetRank) <= MortalRank.getNumber(amplifierRank);
    }

    public static AmplifyCharge create(Rank amplifierRank, GuAmplify targetKind, GuRaise targetRaise,
                                       ResourceLocation amplifier) {
        int uses = getUses(targetKind, targetRaise);
        if (uses <= 0) throw new IllegalArgumentException("a " + targetKind + " Gu raised " + targetRaise
                + " takes no amplify charge");
        return new AmplifyCharge(getFactor(amplifierRank), uses, amplifier);
    }
    //endregion

    //region reading [读]
    public static @Nullable AmplifyCharge get(ItemStack stack) { return stack.get(ModDataComponents.AMPLIFY_CHARGE); }

    public float scale(float base) { return base * factor; }

    public int scaleTicks(int ticks) { return IntMath.saturatedMultiply(ticks, factor); }

    public static float scale(ItemStack stack, GuAmplify rowKind, GuAmplify wanted, float base) {
        AmplifyCharge charge = rowKind == wanted ? get(stack) : null;
        return charge == null ? base : charge.scale(base);
    }

    public static int scaleTicks(ItemStack stack, GuAmplify rowKind, int ticks) {
        AmplifyCharge charge = rowKind == GuAmplify.DURATION ? get(stack) : null;
        return charge == null ? ticks : charge.scaleTicks(ticks);
    }

    public static @Nullable ResourceLocation getAmplifier(ItemStack stack, GuAmplify rowKind) {
        AmplifyCharge charge = rowKind.isMarked() ? get(stack) : null;
        return charge == null ? null : charge.amplifier();
    }
    //endregion

    //region spending [扣]
    public @Nullable AmplifyCharge consume() {
        return usesLeft <= 1 ? null : new AmplifyCharge(factor, usesLeft - 1, amplifier);
    }
    //endregion
}
