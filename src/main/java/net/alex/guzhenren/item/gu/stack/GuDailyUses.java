package net.alex.guzhenren.item.gu.stack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

/**
 * 每日次数条（{@code GuHunger.DailyBar}）的全部状态：挂在 {@code GU_DAILY_USES} 数据组件上，组件缺省即当天未开、无透
 * 支。
 * <ul>
 *   <li>{@code day} 为最近一次开天的主世界日序号，{@code cap} 为那天开天时的可用次数（扣掉透支罚数），{@code left} 为当
 *       天剩余；三者只在同一天有效。</li>
 *   <li>{@code debts} 按次记每次透支的日序号，透支次数即其长度；每笔各自过罚期即清
 *       （{@link #withoutDebtsBefore}）。</li>
 * </ul>
 */

public record GuDailyUses(long day, int cap, int left, List<Long> debts) {

    public static final long NO_DAY = -1L;
    public static final GuDailyUses NONE = new GuDailyUses(NO_DAY, 0, 0, List.of());
    public static final Codec<GuDailyUses> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("day", NO_DAY).forGetter(GuDailyUses::day),
            Codec.INT.optionalFieldOf("cap", 0).forGetter(GuDailyUses::cap),
            Codec.INT.optionalFieldOf("left", 0).forGetter(GuDailyUses::left),
            Codec.LONG.listOf().optionalFieldOf("debts", List.of()).forGetter(GuDailyUses::debts)
    ).apply(instance, GuDailyUses::new));

    public static @NotNull GuDailyUses decode(@NotNull FriendlyByteBuf buf) {
        long day = buf.readVarLong();
        int cap = buf.readVarInt();
        int left = buf.readVarInt();
        int count = buf.readVarInt();
        List<Long> debts = new ArrayList<>(count);
        for (int i = 0; i < count; i++) debts.add(buf.readVarLong());
        return new GuDailyUses(day, cap, left, debts);
    }

    public static void encode(@NotNull FriendlyByteBuf buf, @NotNull GuDailyUses value) {
        buf.writeVarLong(value.day());
        buf.writeVarInt(value.cap());
        buf.writeVarInt(value.left());
        buf.writeVarInt(value.debts().size());
        for (long debt : value.debts()) buf.writeVarLong(debt);
    }

    public GuDailyUses {
        cap = Math.max(0, cap);
        left = Math.clamp(left, 0, cap);
        debts = List.copyOf(debts);
    }

    public int overdraft() { return debts.size(); }

    /** 开天日之前的透支笔数，即这一天开天要扣掉的次数。 */
    public int debtsBefore(long today) { return (int) debts.stream().filter(debt -> debt < today).count(); }

    public GuDailyUses opened(long today, int uses) { return new GuDailyUses(today, uses, uses, debts); }

    public GuDailyUses withLeft(int value) { return new GuDailyUses(day, cap, value, debts); }

    public GuDailyUses overdrawn(long today) {
        List<Long> more = new ArrayList<>(debts);
        more.add(today);
        return new GuDailyUses(day, cap, left, more);
    }

    /** 只留 {@code firstKept} 当天及之后欠下的透支。 */
    public GuDailyUses withoutDebtsBefore(long firstKept) {
        return new GuDailyUses(day, cap, left, debts.stream().filter(debt -> debt >= firstKept).toList());
    }
}
