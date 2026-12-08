package net.alex.guzhenren.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 范围伤害[Area Damage]、崩裂与终点破坏打击[Crash Strike] GameTest 的共用靶子与方块断言。
 * <ul>
 *   <li>{@link #idlePig} 无 AI、无重力、静止：被打退的速度留在身上，可直接读 {@code getDeltaMovement} 验推不推。</li>
 * </ul>
 */

final class GameTestArea {

    private GameTestArea() {}

    /** 原版猪的满生命。 */
    static final float PIG_HEALTH = 10.0F;

    /** 在 {@code at} 生成一只不动的满血猪。 */
    static Pig idlePig(GameTestHelper helper, Vec3 at) {
        Pig pig = helper.spawn(EntityType.PIG, at);
        pig.setNoAi(true);
        pig.setNoGravity(true);
        pig.setDeltaMovement(Vec3.ZERO);
        return pig;
    }

    /** 在 {@code at} 生成一只不动、生命为 {@code health} 的猪；超过 {@link #PIG_HEALTH} 时一并抬高上限。 */
    static Pig idlePig(GameTestHelper helper, Vec3 at, float health) {
        Pig pig = idlePig(helper, at);
        pig.getAttribute(Attributes.MAX_HEALTH).setBaseValue(Math.max(health, PIG_HEALTH));
        pig.setHealth(health);
        return pig;
    }

    static void assertBlock(GameTestHelper helper, BlockPos pos, Block block) {
        assertTrue(helper.getBlockState(pos).is(block), pos + " is " + helper.getBlockState(pos) + ", not " + block);
    }
}
