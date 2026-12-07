package net.alex.guzhenren.item.gunext.form.carving;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.body.SkinService;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 皮肤强化[Skin Enhancement]形态：铜皮蛊[Bronze Skin Gu]、古铜皮蛊、铁皮蛊[Iron Skin Gu]、精铁皮蛊一轮灌满即永久换上
 * 构造时给的铜皮或铁皮（{@link Skin}），从旧框架 {@code SkinBehavior} 的永久部分迁入；形态键为皮肤档位。
 * <ul>
 *   <li>覆盖规则全在 {@link Skin#canReplace}：同系高转覆低转，铁皮另覆同转或更低转的铜皮，反之不行；玉皮在身或永久皮已
 *       在身而不能覆盖时拒绝。写皮后立即 {@link SkinService#tickSkin} 投影，与旧框架一致。</li>
 *   <li>⚠ 限时玉皮归防御类临时换皮（{@code GuType.SKIN_HARDENING}），本形态拿到限时皮即由 {@link #getMismatch} 点名
 *       抛异常；永久皮不吃功倍增幅。</li>
 *   <li>具名数值：每次受伤固定减伤 {@link #DAMAGE_REDUCTION}、承受力加成 {@code capacity_bonus}（力量点）与默认道痕点。</li>
 * </ul>
 */

public final class SkinEnhancement extends Tempering<Skin> {

    public static final String DAMAGE_REDUCTION = "damage_reduction";

    public SkinEnhancement(Skin skin) {
        super(GuType.SKIN_ENHANCEMENT, skin);
    }

    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (getGrade().isTimed()) return "wears the timed " + getGrade() + ", which belongs to skin hardening";
        return super.getMismatch(rank, tags);
    }

    @Override
    protected EffectNumbers getGradeNumbers() {
        return EffectNumbers.EMPTY.with(DAMAGE_REDUCTION, getGrade().getDamageReduction())
                .with(CAPACITY_BONUS, getGrade().getCapacityBonus());
    }

    @Override
    protected @NotNull Skin getWorn(Player player) { return BodyService.getSkin(player); }

    @Override
    protected void temper(ServerPlayer player) {
        BodyService.wearSkin(player, getGrade(), 0);
        SkinService.tickSkin(player);
    }
}
