package net.alex.guzhenren.item.gunext.form.carving;

import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.Bone;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * 骨骼强化[Bone Enhancement]形态：铁骨蛊[Iron Bone Gu]一轮灌满即把骨骼永久淬炼为构造时给的铁骨档位（{@link Bone}），
 * 从旧框架 {@code BoneBehavior} 迁入；形态键为骨骼档位。
 * <ul>
 *   <li>高档覆低档（{@link Bone#canReplace}）；具名数值为最大生命加成 {@link #MAX_HEALTH_BONUS}、击退抗性
 *       {@link #KNOCKBACK_RESISTANCE}、承受力加成 {@code capacity_bonus}（力量点）与默认道痕点。</li>
 * </ul>
 */

public final class BoneEnhancement extends Tempering<Bone> {

    public static final String MAX_HEALTH_BONUS = "max_health_bonus";
    public static final String KNOCKBACK_RESISTANCE = "knockback_resistance";

    public BoneEnhancement(Bone bone) {
        super(GuType.BONE_ENHANCEMENT, bone);
    }

    @Override
    protected EffectNumbers getGradeNumbers() {
        return EffectNumbers.EMPTY.with(MAX_HEALTH_BONUS, getGrade().getMaxHealthBonus())
                .with(KNOCKBACK_RESISTANCE, getGrade().getKnockbackResistance())
                .with(CAPACITY_BONUS, getGrade().getCapacityBonus());
    }

    @Override
    protected @NotNull Bone getWorn(Player player) { return BodyService.getBone(player); }

    @Override
    protected void temper(ServerPlayer player) { BodyService.temperBone(player, getGrade()); }
}
