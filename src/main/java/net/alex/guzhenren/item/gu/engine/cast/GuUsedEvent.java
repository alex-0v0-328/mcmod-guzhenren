package net.alex.guzhenren.item.gu.engine.cast;

import net.alex.guzhenren.item.gu.tag.GuType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.Event;
import org.jetbrains.annotations.NotNull;

/**
 * 凡蛊催动生效并结算完资源后，由 {@link CastFlow} 在 NeoForge 游戏事件总线同步发布的服务端事件，是监听凡蛊催动的唯一
 * 公共接缝（Epic Fight 催动动作、将来的杀招都按 {@link #getType} 匹配，不按物品类）。
 * <ul>
 *   <li>覆盖一切生效的催动：按住、一按、轻点、原地催动（月刃、功倍轮盘、元老蛊存入）、元老蛊取出（不记饱食，事件照发，
 *       Epic Fight 靠它播伸手动作）与「只启动最高转」的被动启动（{@link #isPassive} 为真）；末次透支饿死的那次效果已生效，照常发布。被门槛拒绝、炼化、灌注轮次、每秒结算的叠加
 *       与各算各的被动都不发布。</li>
 *   <li>{@link #getStack} 是生效之后、饿死与一次性扣除之前的副本，只读：原物品栈此时可能已空。</li>
 * </ul>
 */

public class GuUsedEvent extends Event {

    private final ServerPlayer player;
    private final ItemStack stack;
    private final GuType type;
    private final boolean passive;

    public GuUsedEvent(@NotNull ServerPlayer player, @NotNull ItemStack stack, @NotNull GuType type, boolean passive) {
        this.player = player;
        this.stack = stack;
        this.type = type;
        this.passive = passive;
    }

    public @NotNull ServerPlayer getPlayer() { return player; }

    public @NotNull ItemStack getStack() { return stack; }

    public @NotNull GuType getType() { return type; }

    public boolean isPassive() { return passive; }
}
