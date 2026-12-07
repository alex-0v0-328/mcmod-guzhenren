package net.alex.guzhenren.item.gunext.form.special;

import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.secretrealm.SoulsunderMountain;
import net.alex.guzhenren.gameplay.soul.SoulService;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.item.ItemEntity;
import org.jetbrains.annotations.Nullable;

/**
 * 胆识蛊[Guts Gu]的形态（{@code type/guts}，魂魄量提升）：一按经 {@link SoulService#addMax} 永久加本蛊参数那么多魂魄
 * 上限（胆识蛊为 {@code SoulsunderMountain.GUTS_GU_SOUL_BONUS} = 10），不恢复当前魂魄；上限边界由服务层钳制。
 * <ul>
 *   <li>荡魂山[Soulsunder Mountain]约束：{@link #check} 只放行山内（范围外或未生成荡魂山时以「须在荡魂山中催动」
 *       拒绝）；{@link #tickDropped} 每秒一次，掉落物在山外即消解；{@link #fitsInContainerItems} 为 {@code false}，免得
 *       装进收纳袋、潜影盒带出山。山外背包里的胆识蛊另由 {@link SoulsunderMountain} 每秒清除。</li>
 *   <li>⚠ 催动与掉落两处先过 {@link SoulsunderMountain#isGutsGu}（与山的每秒清除同一判定）；装容器这一处没有物品栈
 *       可问，按形态一律拒绝——表里本形态只有胆识蛊一只。</li>
 * </ul>
 */

public final class Guts extends SubForm {

    public static final String FAILED_OUTSIDE = "guzhenren.item.failed.outside_soulsunder";
    private final int soulBonus;

    public Guts(int soulBonus) {
        super(GuType.GUTS);
        this.soulBonus = soulBonus;
    }

    @Override
    public InputProfile getInput() { return InputProfile.INSTANT; }

    @Override
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) {
        if (soulBonus <= 0) return "raises the soul cap by " + soulBonus;
        return SpecialRows.getMismatch(tags, GuTarget.SELF_SOUL);
    }

    @Override
    public EffectNumbers getNumbers(Rank rank) { return EffectNumbers.EMPTY.with("soul_bonus", soulBonus); }

    @Override
    public @Nullable Refusal check(CastContext context) {
        if (!SoulsunderMountain.isGutsGu(context.stack())) return null;
        return SoulsunderMountain.isInside(context.player()) ? null : new Refusal(FAILED_OUTSIDE);
    }

    @Override
    public void apply(CastContext context) { SoulService.addMax(context.player(), soulBonus); }

    @Override
    public void tickDropped(ItemEntity entity) {
        if (entity.tickCount % Ticks.SECOND != 0 || !(entity.level() instanceof ServerLevel level)) return;
        if (SoulsunderMountain.isGutsGu(entity.getItem()) && SoulsunderMountain.dissolvesAt(level, entity)) {
            entity.discard();
        }
    }

    @Override
    public boolean fitsInContainerItems() { return false; }
}
