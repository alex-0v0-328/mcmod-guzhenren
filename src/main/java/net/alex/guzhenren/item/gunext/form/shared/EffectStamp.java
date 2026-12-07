package net.alex.guzhenren.item.gunext.form.shared;

import com.google.common.math.LongMath;
import java.util.Map;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectType;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.PassiveContext;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.row.GuRows;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.MortalRank;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/**
 * 一只蛊写流派效果时盖的戳：来源（蛊的物品注册 ID）、载体与按流派的道痕，取代旧框架挂在行上的 {@code createEffect}。
 * <ul>
 *   <li>{@link #of(CastContext)} 取被催动的蛊，{@link #of(PassiveContext)} 取被动生效的蛊；{@link #of(Item)} 取任一
 *       已注册蛊；{@link #find} 按下属形态与形态键反查（{@code GuRows.find(type, form -> key.equals(form.getEffectKey()))}，
 *       草案 R6），供管线从玩家身上的状态找回写它的蛊。道痕只记在蛊自己的流派上。</li>
 *   <li>⚠ 形态须实现 {@link PathEffectForm}；按上下文取的两个遇到没实现的形态当场抛异常（等同旧框架「未声明效果」），
 *       按物品取与反查的返回 {@code null}。反查读注册表，只能在物品注册完成后调。</li>
 *   <li>默认道痕 {@link #getDefaultPoints} = {@code 12 × 4^(R-1)} 点（一至五转 12 / 48 / 192 / 768 / 3,072）。</li>
 * </ul>
 */

public record EffectStamp(ResourceLocation source, EffectCarrier carrier, Map<GuPath, PathMarks> paths) {

    private static final long DEFAULT_POINTS = 12L;
    private static final long POINTS_PER_RANK = 4L;

    public EffectStamp {
        paths = Map.copyOf(paths);
    }

    public static long getDefaultPoints(Rank rank) {
        return LongMath.saturatedMultiply(DEFAULT_POINTS,
                LongMath.saturatedPow(POINTS_PER_RANK, MortalRank.getNumber(rank) - 1));
    }

    public static PathMarks getDefaultMarks(Rank rank) { return PathMarks.ofPoints(getDefaultPoints(rank)); }

    public static EffectStamp of(CastContext context) { return ofDeclared(context.stack().getItem()); }

    public static EffectStamp of(PassiveContext context) { return ofDeclared(context.stack().getItem()); }

    private static EffectStamp ofDeclared(Item item) {
        EffectStamp stamp = of(item);
        if (stamp == null) throw new IllegalStateException("the Gu " + item + " declares no path effect");
        return stamp;
    }

    public static @Nullable EffectStamp of(Item item) {
        if (!(item instanceof GuRow.Holder holder)) return null;

        GuRow row = holder.getRow();
        SubForm form = row.getForm();
        if (!(form instanceof PathEffectForm effects)) return null;
        return new EffectStamp(BuiltInRegistries.ITEM.getKey(item), effects.getCarrier(),
                Map.of(row.getPath(), effects.getEffectMarks(row.getRank())));
    }

    public static @Nullable EffectStamp find(GuType type, Object key) {
        Item item = GuRows.find(type, form -> key.equals(form.getEffectKey()));
        return item == null ? null : of(item);
    }

    public <P> PathEffect<P> create(PathEffectType<P> type, long endTick, P payload) {
        return PathEffect.of(type, carrier, source, paths, endTick, payload);
    }
}
