package net.alex.guzhenren.gametest;

import net.alex.guzhenren.gameplay.immortalaperture.herd.PastureWork;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * 福地牧场 GameTest 的共用牧场框：把测试区里相对坐标 {@code min} 到 {@code max} 的方格换成绝对坐标的牧场；测试区可能
 * 旋转，两角各取最小、最大值。
 */

final class GameTestPastures {

    private GameTestPastures() {}

    static PastureWork.Pasture pasture(GameTestHelper helper, int min, int max) {
        BlockPos low = helper.absolutePos(new BlockPos(min, 0, min));
        BlockPos high = helper.absolutePos(new BlockPos(max, 0, max));
        return new PastureWork.Pasture(Math.min(low.getX(), high.getX()), Math.min(low.getZ(), high.getZ()),
                Math.max(low.getX(), high.getX()), Math.max(low.getZ(), high.getZ()));
    }
}
