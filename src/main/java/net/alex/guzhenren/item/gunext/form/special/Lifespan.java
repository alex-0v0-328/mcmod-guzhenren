package net.alex.guzhenren.item.gunext.form.special;

import net.alex.guzhenren.core.ActionBar;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * 寿蛊[Lifespan Gu]一族的形态（{@code type/lifespan}，寿元）：一按在本蛊的 {@code [minYears, maxYears]} 闭区间里随机
 * 抽年数，经 {@link BodyService#addLifespan} 加寿元并在动作栏报「寿元 +N 年」。
 * <ul>
 *   <li>区间是本蛊参数（寿蛊 1–9、十年寿蛊 10–19、百年寿蛊 100–199、千年寿蛊 1000–1999 年），物品名对应基础寿元量，
 *       随机只定零头；区间须 {@code 1 ≤ minYears ≤ maxYears}，否则启动校验点名报错。</li>
 * </ul>
 */

public final class Lifespan extends SubForm {

    private static final String MSG_GAINED = "guzhenren.item.gu.lifespan_gained";
    private final int minYears;
    private final int maxYears;

    public Lifespan(int minYears, int maxYears) {
        super(GuType.LIFESPAN);
        this.minYears = minYears;
        this.maxYears = maxYears;
    }

    @Override
    public InputProfile getInput() { return InputProfile.INSTANT; }

    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (minYears < 1 || maxYears < minYears) {
            return "grants a lifespan range of %d to %d years".formatted(minYears, maxYears);
        }
        return SpecialRows.getMismatch(tags, GuTarget.SELF_BODY);
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return EffectNumbers.EMPTY.with("min_years", minYears).with("max_years", maxYears);
    }

    @Override
    public void apply(CastContext context) {
        ServerPlayer player = context.player();
        int years = minYears + player.getRandom().nextInt(maxYears - minYears + 1);
        BodyService.addLifespan(player, years);
        ActionBar.inform(player, MSG_GAINED, years);
    }
}
