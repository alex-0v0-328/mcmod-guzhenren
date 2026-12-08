package net.alex.guzhenren.gameplay.body;

import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.Event;
import org.jetbrains.annotations.NotNull;

/**
 * 肉体护盾层结束事件：每有一层被伤害击碎或经心跳检测到期即同步发布一次，{@link ShieldService#dismiss} 一次撤掉该种全
 * 部层时只发布一次；均在新状态落盘后发布。
 * <ul>
 *   <li>⚠ 同种可能还有别的层仍在：监听方须经 {@link ShieldService#count} 或 {@link ShieldService#getTicksLeft} 读剩余
 *       层，只在该种已无仍在层时移除伴随护盾挂载的流派效果与动作状态，否则按剩余层同步。</li>
 * </ul>
 */

public class ShieldDownEvent extends Event {

    private final ServerPlayer player;
    private final ShieldType type;

    public ShieldDownEvent(@NotNull ServerPlayer player, @NotNull ShieldType type) {
        this.player = player;
        this.type = type;
    }

    public @NotNull ServerPlayer getPlayer() { return player; }

    public @NotNull ShieldType getType() { return type; }
}
