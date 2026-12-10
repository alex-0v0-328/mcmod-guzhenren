package net.alex.guzhenren.particle;

/**
 * 音障环轨迹（{@link BarrierRingTrail}）的等距落点累加器，用于计算本刻位移线段上应生成各环的精确偏移。
 * <ul>
 *   <li>因服务端接收位移时常呈分块不均匀到达，按实测移动距离分段可保证环距依然均匀。</li>
 *   <li>{@link #getDrops} 依据间距 {@code spacing}、距上次落环的累计距离 {@code carry} 与剩余环数上限
 *       {@code ringsLeft}，返回包含本段升序偏移数组、结余距离与剩余环数的 {@link Drops} 记录（当 {@code carry} 恰等于
 *       间距时会在本段起点立即落环）。</li>
 * </ul>
 */

final class RingTrailSpacing {

    private RingTrailSpacing() {}

    static Drops getDrops(double spacing, double carry, double segLen, int ringsLeft) {
        double along = spacing - carry;
        int count = 0;
        while (count < ringsLeft && along + count * spacing <= segLen) count++;
        double[] offsets = new double[count];
        for (int i = 0; i < count; i++) offsets[i] = along + i * spacing;
        double newCarry = count == 0 ? carry + segLen : segLen - (along + (count - 1) * spacing);
        return new Drops(offsets, newCarry, ringsLeft - count);
    }

    record Drops(double[] offsets, double carry, int ringsLeft) {}
}
