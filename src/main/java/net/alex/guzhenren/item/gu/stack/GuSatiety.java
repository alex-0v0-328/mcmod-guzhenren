package net.alex.guzhenren.item.gu.stack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

/**
 * 蛊虫饱食度的全部物品栈状态：挂在饱食度数据组件上，炼化完成时由养蛊引擎写入满值；扣量、每日结算、喂食与罚期的结算全在
 * 养蛊引擎，本记录只存值。
 * <ul>
 *   <li>{@code stock} 为存粮格数（按天计即天数，按用计即份数）；{@code day} 为今天开份的主世界日序号（{@link #NO_DAY}
 *       即今天没开），{@code usedToday} 只在这一份开着时有效；{@code overdraftLeft} 为剩余透支次数；{@code hungryDays}
 *       为按天计存粮归零后已饿的天数。</li>
 *   <li>{@code penaltyDay} 与 {@code penaltyCut} 只属每日限次：罚期起算的主世界日序号（{@link #NO_DAY} 即不在罚期）与罚期
 *       内每日少的次数；罚期天数取 {@code GuRaise.getPenaltyDays}。</li>
 *   <li>⚠ 开份的日序号不早于今天就算今天开着（{@link #isOpenOn}）：时间被往回调（{@code /time set}）后蛊上留着「未来」
 *       的日序号，只认相等会在第一次催动时再开一份、多扣 1 天。</li>
 *   <li>⚠ 每日结算由每秒心跳驱动；结算时传入的「今天」必须是持有者日钟已结算到的日序号，换成实时日序号，昨天已开份时催
 *       动会再开今天的份，随后被每日结算清掉，再催动又多扣 1 天。</li>
 * </ul>
 */

public record GuSatiety(int stock, long day, int usedToday, int overdraftLeft, int hungryDays, long penaltyDay,
                        int penaltyCut) {

    public static final long NO_DAY = -1L;
    public static final GuSatiety EMPTY = new GuSatiety(0, NO_DAY, 0, 0, 0, NO_DAY, 0);
    public static final Codec<GuSatiety> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("stock", 0).forGetter(GuSatiety::stock),
            Codec.LONG.optionalFieldOf("day", NO_DAY).forGetter(GuSatiety::day),
            Codec.INT.optionalFieldOf("used_today", 0).forGetter(GuSatiety::usedToday),
            Codec.INT.optionalFieldOf("overdraft_left", 0).forGetter(GuSatiety::overdraftLeft),
            Codec.INT.optionalFieldOf("hungry_days", 0).forGetter(GuSatiety::hungryDays),
            Codec.LONG.optionalFieldOf("penalty_day", NO_DAY).forGetter(GuSatiety::penaltyDay),
            Codec.INT.optionalFieldOf("penalty_cut", 0).forGetter(GuSatiety::penaltyCut)
    ).apply(instance, GuSatiety::new));

    /** 扣量或每日结算后要告诉玩家的事，文案由宿主按键发出。 */
    public enum Notice { HUNGRY, TIRED, LAST_OVERDRAFT, EXHAUSTED, ONE_SHARE_LEFT, TOO_WEAK }

    public static @NotNull GuSatiety decode(@NotNull FriendlyByteBuf buf) {
        return new GuSatiety(buf.readVarInt(), buf.readVarLong(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt(), buf.readVarLong(), buf.readVarInt());
    }

    public static void encode(@NotNull FriendlyByteBuf buf, @NotNull GuSatiety value) {
        buf.writeVarInt(value.stock());
        buf.writeVarLong(value.day());
        buf.writeVarInt(value.usedToday());
        buf.writeVarInt(value.overdraftLeft());
        buf.writeVarInt(value.hungryDays());
        buf.writeVarLong(value.penaltyDay());
        buf.writeVarInt(value.penaltyCut());
    }

    public GuSatiety {
        stock = Math.max(0, stock);
        usedToday = Math.max(0, usedToday);
        overdraftLeft = Math.max(0, overdraftLeft);
        hungryDays = Math.max(0, hungryDays);
        penaltyCut = Math.max(0, penaltyCut);
    }

    public boolean isOpenOn(long today) { return day != NO_DAY && day >= today; }
}
