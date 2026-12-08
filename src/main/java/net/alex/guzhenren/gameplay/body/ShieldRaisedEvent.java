package net.alex.guzhenren.gameplay.body;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import org.jetbrains.annotations.NotNull;

/**
 * 肉体护盾升起事件：{@link ShieldService#raise} 每加一层新护盾、落盘后同步发布一次，供上层挂载或延长对应蛊虫的流派效
 * 果与 Epic Fight 交叉双臂防御姿态（{@code EpicFightServerEvents}）；新层可经 {@link ShieldService#find}（该种最外层）
 * 查询，该种最晚到期的剩余刻数经 {@link ShieldService#getTicksLeft}。
 */

public class ShieldRaisedEvent extends Event {

    private final ServerPlayer player;
    private final ShieldType type;

    public ShieldRaisedEvent(@NotNull ServerPlayer player, @NotNull ShieldType type) {
        this.player = player;
        this.type = type;
    }

    public @NotNull ServerPlayer getPlayer() { return player; }

    public @NotNull ShieldType getType() { return type; }
}
