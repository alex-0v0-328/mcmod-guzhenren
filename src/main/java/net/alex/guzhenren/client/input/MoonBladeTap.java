package net.alex.guzhenren.client.input;

/**
 * 月刃蛊一次按住使用键的纯轻点判定：不依赖游戏状态，可直接由纯 JUnit 单元测试覆盖。
 * <ul>
 *   <li>按住期间每个客户端 tick 调一次 {@link #hold}；按住不满 {@code tapTicks} 个 tick 就松开即轻点（{@link #isTap}），
 *       按满后再松开作废。</li>
 * </ul>
 */

public final class MoonBladeTap {

    private final int tapTicks;
    private int heldTicks;

    public MoonBladeTap(int tapTicks) {
        this.tapTicks = tapTicks;
    }

    public void hold() {
        if (heldTicks < tapTicks) heldTicks++;
    }

    public boolean isTap() { return heldTicks < tapTicks; }
}
