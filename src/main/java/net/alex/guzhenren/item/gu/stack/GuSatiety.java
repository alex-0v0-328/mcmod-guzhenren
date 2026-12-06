package net.alex.guzhenren.item.gu.stack;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 蛊虫饱食度的全部物品栈状态：挂在 {@code GU_SATIETY} 数据组件上，炼化完成时写入 {@link #full}，全部结算是按
 * {@link SatietySpec} 算的纯函数。
 * <ul>
 *   <li>{@code stock} 为存粮份数（天数类即天数）；{@code day} 为今天开份的主世界日序号（{@link #NO_DAY} 即今天没开），
 *       {@code usedToday} 只在这一份开着时有效；{@code overdraftLeft} 为剩余透支次数；{@code hungryDays} 为天数类存粮
 *       归零后已饿的天数。</li>
 *   <li>⚠ 开份的日序号不早于今天就算今天开着（{@link #isOpenOn}）：时间被往回调（{@code /time set}）后蛊上留着「未来」
 *       的日序号，只认相等会在第一次催动时再开一份、多扣 1 天。</li>
 *   <li>催动 {@link #spend}：今天已开份且没满次数就记 1 次；没开份且有存粮就扣 1 份开今天；否则扣 1 次透支。天数类透
 *       支归零、道痕蚀刻类存粮归零即饿死（{@link #isStarved}），调用方先让当次效果生效再处死；每日刷新类不饿死，
 *       {@link #canSpend} 为 false 时拒绝催动。</li>
 *   <li>日切 {@link #turnDay} 只做「先扣」：清掉开着的份（不看日序号），天数类存粮为 0 时每饿满
 *       {@code hungryDaysPerOverdraft} 天扣 1 次透支，道痕蚀刻类扣 {@code dailyDrain} 份；调用方随后喂食再判死。每日刷新
 *       类换日直接回满（当天次数与透支全部恢复），力竭只影响当天。</li>
 *   <li>每日刷新类惰性回满 {@link #refreshedOn}：开着的份早于今天即没赶上日切（箱子与福地库藏里的蛊不过日切），带日序号
 *       的结算（{@link #spend}、{@link #canSpend}、{@link #getUsesLeftOn}）一律先按满值读；宿主每秒心跳把随身的这种蛊写
 *       回满值，提示框与物品条在客户端按本机玩家已结算到的日序号先过一遍本方法，箱子里的也照满值显示。</li>
 *   <li>⚠ 日切由每秒心跳驱动；宿主传给 {@link #spend} 的「今天」必须是持有者日钟已结算到的日序号，换日后、心跳到来前
 *       的催动才仍记在昨天的份上。换成实时日序号，昨天已开份时这次催动会再开今天的份，随后被日切清掉，再催动又多扣
 *       1 天。</li>
 *   <li>⚠ 已知取舍：换日那 1 秒内，蛊经箱子在两名心跳相位不同的玩家间转手，后者的日切会清掉前者刚开的当天份，多扣
 *       1 天；道痕蚀刻类多扣 1 份，天数类存粮为 0 时多记 1 个饿天。丢地再拾有 40 tick 拾取延迟，碰不到。</li>
 *   <li>投喂 {@link #feed}：每份先把透支补满，透支已满才加 1 份存粮；{@link #getRoom} 为此刻还吃得下的份数。</li>
 *   <li>提示 {@link #getNotice} 按「扣之前、扣之后」判定，每扣 1 次透支必有 1 条；随后进食把透支补回的，「撑不过下一次」
 *       改报饥饿或疲惫。道痕蚀刻类按进食后的存粮判定（吃够了就不报）：从多于 1 份落到 1 份即报「撑不过明天」。</li>
 *   <li>日切另走 {@link #getDayTurnNotice}：道痕蚀刻类扣到 0 又只吃回 1 份的也报「撑不过明天」。⚠ 这一条只属于日切：创
 *       造模式灌注不饿死、进食不耗粮，存粮在 1 → 0 → 1 间循环，放进 {@link #getNotice} 会每跨一份报一次。</li>
 *   <li>⚠ {@link #getUsesLeft} 只认存值（开着份就按当天余次，没开份就看有无存粮），给提示框、物品条与客户端门槛用，每日
 *       刷新类由调用方先过 {@link #refreshedOn}；过期的开份由日切清掉，服务端结算一律走带日序号的
 *       {@link #getUsesLeftOn}。</li>
 * </ul>
 */

public record GuSatiety(int stock, long day, int usedToday, int overdraftLeft, int hungryDays) {

    public static final long NO_DAY = -1L;
    public static final Codec<GuSatiety> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("stock", 0).forGetter(GuSatiety::stock),
            Codec.LONG.optionalFieldOf("day", NO_DAY).forGetter(GuSatiety::day),
            Codec.INT.optionalFieldOf("used_today", 0).forGetter(GuSatiety::usedToday),
            Codec.INT.optionalFieldOf("overdraft_left", 0).forGetter(GuSatiety::overdraftLeft),
            Codec.INT.optionalFieldOf("hungry_days", 0).forGetter(GuSatiety::hungryDays)
    ).apply(instance, GuSatiety::new));

    /** 扣量或日切后要告诉玩家的事，文案由宿主按键发出。 */
    public enum Notice { HUNGRY, TIRED, LAST_OVERDRAFT, EXHAUSTED, ONE_SHARE_LEFT, TOO_WEAK }

    public static @NotNull GuSatiety decode(@NotNull FriendlyByteBuf buf) {
        return new GuSatiety(buf.readVarInt(), buf.readVarLong(), buf.readVarInt(), buf.readVarInt(),
                buf.readVarInt());
    }

    public static void encode(@NotNull FriendlyByteBuf buf, @NotNull GuSatiety value) {
        buf.writeVarInt(value.stock());
        buf.writeVarLong(value.day());
        buf.writeVarInt(value.usedToday());
        buf.writeVarInt(value.overdraftLeft());
        buf.writeVarInt(value.hungryDays());
    }

    public GuSatiety {
        stock = Math.max(0, stock);
        usedToday = Math.max(0, usedToday);
        overdraftLeft = Math.max(0, overdraftLeft);
        hungryDays = Math.max(0, hungryDays);
    }

    public static GuSatiety full(SatietySpec spec) {
        return new GuSatiety(spec.cap(), NO_DAY, 0, spec.overdraft(), 0);
    }

    //region uses [催动]
    public boolean isOpenOn(long today) { return day != NO_DAY && day >= today; }

    public int getUsesLeftOn(SatietySpec spec, long today) {
        if (!spec.countsUses()) return 0;

        GuSatiety now = refreshedOn(spec, today);
        if (now.isOpenOn(today)) return Math.max(0, spec.usesPerShare() - now.usedToday);
        return now.stock > 0 ? spec.usesPerShare() : 0;
    }

    public int getUsesLeft(SatietySpec spec) {
        if (!spec.countsUses()) return 0;
        if (day != NO_DAY) return Math.max(0, spec.usesPerShare() - usedToday);
        return stock > 0 ? spec.usesPerShare() : 0;
    }

    public boolean canSpend(SatietySpec spec, long today) {
        return !spec.countsUses() || getUsesLeftOn(spec, today) > 0 || refreshedOn(spec, today).overdraftLeft > 0;
    }

    public GuSatiety spend(SatietySpec spec, long today) {
        if (!spec.countsUses()) return this;

        GuSatiety now = refreshedOn(spec, today);
        boolean open = now.isOpenOn(today);
        if (open && now.usedToday < spec.usesPerShare()) {
            return new GuSatiety(now.stock, now.day, now.usedToday + 1, now.overdraftLeft, now.hungryDays);
        }
        if (!open && now.stock > 0) return new GuSatiety(now.stock - 1, today, 1, now.overdraftLeft, now.hungryDays);

        return new GuSatiety(now.stock, open ? now.day : NO_DAY, open ? now.usedToday : 0, now.overdraftLeft - 1,
                now.hungryDays);
    }

    /** 每日刷新类开着的份早于 {@code today}（没赶上日切）时为满值，否则为自身。 */
    public GuSatiety refreshedOn(SatietySpec spec, long today) {
        boolean stale = spec.kind() == SatietySpec.Kind.DAILY && day != NO_DAY && day < today;
        return stale ? full(spec) : this;
    }

    public boolean isStarved(SatietySpec spec) {
        if (!spec.starves()) return false;
        return spec.kind() == SatietySpec.Kind.DAYS ? overdraftLeft <= 0 : stock <= 0;
    }

    public boolean isOverdraftOnly(SatietySpec spec) { return spec.countsUses() && getUsesLeft(spec) <= 0; }
    //endregion

    //region carving [蚀刻]
    public int getPourableShares(SatietySpec spec) { return Math.max(0, stock - spec.stopAt()); }

    public GuSatiety drain(int shares) {
        return new GuSatiety(stock - shares, day, usedToday, overdraftLeft, hungryDays);
    }
    //endregion

    //region the day turn [日切]
    public GuSatiety turnDay(SatietySpec spec) {
        return switch (spec.kind()) {
            case NONE -> this;
            case DAYS -> turnHungryDay(spec);
            case CARVING -> new GuSatiety(stock - spec.dailyDrain(), NO_DAY, 0, overdraftLeft, 0);
            case DAILY -> full(spec);
        };
    }

    private GuSatiety turnHungryDay(SatietySpec spec) {
        if (stock > 0) return new GuSatiety(stock, NO_DAY, 0, overdraftLeft, 0);

        int hungry = hungryDays + 1;
        if (hungry < spec.hungryDaysPerOverdraft()) return new GuSatiety(0, NO_DAY, 0, overdraftLeft, hungry);
        return new GuSatiety(0, NO_DAY, 0, overdraftLeft - 1, 0);
    }
    //endregion

    //region feeding [投喂]
    public int getRoom(SatietySpec spec) {
        return (overdraftLeft < spec.overdraft() ? 1 : 0) + Math.max(0, spec.cap() - stock);
    }

    public GuSatiety feed(SatietySpec spec, int shares) {
        int nextStock = stock;
        int nextOverdraft = overdraftLeft;
        for (int i = 0; i < shares; i++) {
            if (nextOverdraft < spec.overdraft()) {
                nextOverdraft = spec.overdraft();
            } else if (nextStock < spec.cap()) {
                nextStock++;
            } else {
                break;
            }
        }
        return new GuSatiety(nextStock, day, usedToday, nextOverdraft, nextStock > 0 ? 0 : hungryDays);
    }

    /** 该从身上吃 1 份的时候：天数类透支剩 1 次，道痕蚀刻类存粮剩到停灌线。 */
    public boolean wantsMeal(SatietySpec spec) {
        if (!spec.eats()) return false;
        return spec.kind() == SatietySpec.Kind.DAYS ? overdraftLeft <= 1 : stock <= spec.stopAt();
    }
    //endregion

    //region notices [提示]
    /** {@code before} 为扣之前，{@code taken} 为扣之后、进食之前，{@code fed} 为进食之后（没进食即 {@code taken}）。 */
    public static @Nullable Notice getNotice(SatietySpec spec, GuSatiety before, GuSatiety taken, GuSatiety fed) {
        if (spec.kind() == SatietySpec.Kind.CARVING) {
            if (fed.stock == 1 && before.stock > 1) return Notice.ONE_SHARE_LEFT;
            return fed.stock <= spec.stopAt() && before.stock > spec.stopAt() ? Notice.TOO_WEAK : null;
        }
        if (!spec.countsUses() || taken.overdraftLeft >= before.overdraftLeft) return null;

        boolean refilled = fed.overdraftLeft > taken.overdraftLeft;
        if (spec.starves() && taken.overdraftLeft == 1 && !refilled) return Notice.LAST_OVERDRAFT;
        if (!spec.starves() && taken.overdraftLeft == 0) return Notice.EXHAUSTED;

        boolean usedUpToday = before.day != NO_DAY && before.day == taken.day
                && before.usedToday >= spec.usesPerShare();
        return usedUpToday || !spec.starves() ? Notice.TIRED : Notice.HUNGRY;
    }

    /** 日切的提示：道痕蚀刻类扣到 0 又只吃回 1 份的报「撑不过明天」，其余同 {@link #getNotice}。 */
    public static @Nullable Notice getDayTurnNotice(SatietySpec spec, GuSatiety before, GuSatiety turned,
                                                    GuSatiety fed) {
        boolean backToOne = spec.kind() == SatietySpec.Kind.CARVING && turned.stock < 1 && fed.stock == 1;
        return backToOne ? Notice.ONE_SHARE_LEFT : getNotice(spec, before, turned, fed);
    }
    //endregion
}
