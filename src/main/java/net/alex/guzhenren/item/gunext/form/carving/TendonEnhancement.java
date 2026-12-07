package net.alex.guzhenren.item.gunext.form.carving;

import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.Tendon;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * 筋脉强化[Tendon Enhancement]形态：钢筋蛊[Steel Tendon Gu]一轮灌满即把筋络永久淬炼为构造时给的钢筋档位
 * （{@link Tendon}），从旧框架 {@code TendonBehavior} 迁入；形态键为筋脉档位。
 * <ul>
 *   <li>高档覆低档（{@link Tendon#canReplace}）；具名数值为承受力加成 {@code capacity_bonus}（力量点）与默认道痕点。</li>
 * </ul>
 */

public final class TendonEnhancement extends Tempering<Tendon> {

    public TendonEnhancement(Tendon tendon) {
        super(GuType.TENDON_ENHANCEMENT, tendon);
    }

    @Override
    protected EffectNumbers getGradeNumbers() {
        return EffectNumbers.EMPTY.with(CAPACITY_BONUS, getGrade().getCapacityBonus());
    }

    @Override
    protected @NotNull Tendon getWorn(Player player) { return BodyService.getTendon(player); }

    @Override
    protected void temper(ServerPlayer player) { BodyService.temperTendon(player, getGrade()); }
}
