package net.alex.guzhenren.item.gunext.form.carving;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.BodyGrade;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.form.shared.EffectStamp;
import net.alex.guzhenren.item.gunext.form.shared.GradeGate;
import net.alex.guzhenren.item.gunext.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.MortalRank;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 炼体类道痕蚀刻形态（{@link SkinEnhancement}、{@link TendonEnhancement}、{@link BoneEnhancement}）的共用基类，从旧框架
 * {@code TemperingBehavior} 迁入：灌注[Channel]投满一轮，把一个身体部位（皮、筋、骨）永久淬炼到构造时给的档位。
 * <ul>
 *   <li>按用计的饱食度、一轮真元、停用线与日切都归 {@code engine.upkeep.UsageUpkeep} 与 {@code engine.cast.ChannelFlow}；
 *       本类只在 {@link #check} 里经 {@link GradeGate} 问档位能否覆盖当前部位（{@link BodyGrade#canReplace}），在
 *       {@link #apply} 里由子类经 {@code BodyService} 写档。</li>
 *   <li>流派效果不由本类写：{@code form.shared.CarvingEffects} 监听写档事件，按形态键 {@link #getEffectKey}（即档位）反查
 *       本蛊盖戳；载体为肉体，道痕取默认 {@code 12 × 4^(R-1)} 点（{@link #MARK_POINTS} 一并列进具名数值）。</li>
 *   <li>灌注前与每轮投满后流程都会调 {@link #check}：炼成后同一档位再灌即被拒，灌注就此停手；炼成的蛊可转交他人。</li>
 *   <li>⚠ 档位不得为原生、转数须等于行的转数，蚀刻类行声明还须合 {@link CarvingRows}；不搭由 {@link #getMismatch}
 *       交行声明点名抛异常。</li>
 * </ul>
 */

public abstract sealed class Tempering<G extends Enum<G> & BodyGrade<G>> extends SubForm implements PathEffectForm
        permits SkinEnhancement, TendonEnhancement, BoneEnhancement {

    public static final String MARK_POINTS = "mark_points";
    public static final String CAPACITY_BONUS = "capacity_bonus";
    private final G grade;

    protected Tempering(GuType type, G grade) {
        super(type);
        this.grade = grade;
    }

    public @NotNull G getGrade() { return grade; }

    protected abstract @NotNull G getWorn(Player player);

    protected abstract void temper(ServerPlayer player);

    protected abstract EffectNumbers getGradeNumbers();

    //region declaration [声明]
    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (grade.isNative()) return "tempers to the native grade " + grade;
        if (grade.getRank() != MortalRank.getNumber(rank)) {
            return "tempers to the rank-" + grade.getRank() + " grade " + grade + " but is " + rank;
        }
        return CarvingRows.getMismatch(tags);
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) {
        return getGradeNumbers().with(MARK_POINTS, EffectStamp.getDefaultPoints(rank));
    }

    @Override
    public Object getEffectKey() { return grade; }

    @Override
    public EffectCarrier getCarrier() { return EffectCarrier.BODY; }

    @Override
    public PathMarks getEffectMarks(Rank rank) { return EffectStamp.getDefaultMarks(rank); }
    //endregion

    //region channeled round [灌注一轮]
    @Override
    public @Nullable Refusal check(CastContext context) {
        return GradeGate.check(grade, getWorn(context.player()));
    }

    @Override
    public final void apply(CastContext context) { temper(context.player()); }
    //endregion
}
