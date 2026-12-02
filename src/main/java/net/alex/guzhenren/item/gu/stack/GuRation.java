package net.alex.guzhenren.item.gu.stack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

/**
 * 天数饱食条（{@code GuHunger.DayBar}）的当天次数与透支记录：挂在 {@code GU_RATION} 数据组件上，组件缺省即当天未用、
 * 无透支。
 * <ul>
 *   <li>{@code day} 为最近一次开天的主世界日序号，{@code usesLeft} 只在同一天有效（{@link #usesLeftOn}）；跨日心跳会清
 *       掉过期的当天次数，所以提示行直接读存值即可。</li>
 *   <li>{@code overdraft} 为天数归零后的透支次数，喂食先还清透支再加天数。</li>
 * </ul>
 */

public record GuRation(long day, int usesLeft, int overdraft) {

    public static final long NO_DAY = -1L;
    public static final GuRation NONE = new GuRation(NO_DAY, 0, 0);
    public static final Codec<GuRation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("day", NO_DAY).forGetter(GuRation::day),
            Codec.INT.optionalFieldOf("uses_left", 0).forGetter(GuRation::usesLeft),
            Codec.INT.optionalFieldOf("overdraft", 0).forGetter(GuRation::overdraft)
    ).apply(instance, GuRation::new));

    public static @NotNull GuRation decode(@NotNull FriendlyByteBuf buf) {
        return new GuRation(buf.readVarLong(), buf.readVarInt(), buf.readVarInt());
    }

    public static void encode(@NotNull FriendlyByteBuf buf, @NotNull GuRation value) {
        buf.writeVarLong(value.day());
        buf.writeVarInt(value.usesLeft());
        buf.writeVarInt(value.overdraft());
    }

    public GuRation {
        usesLeft = Math.max(0, usesLeft);
        overdraft = Math.max(0, overdraft);
    }

    public int usesLeftOn(long today) { return day == today ? usesLeft : 0; }

    public GuRation withToday(long today, int left) { return new GuRation(today, left, overdraft); }

    public GuRation withOverdraft(int value) { return new GuRation(day, usesLeft, value); }

    public GuRation withoutToday() { return new GuRation(NO_DAY, 0, overdraft); }
}
