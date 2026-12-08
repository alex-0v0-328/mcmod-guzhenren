package net.alex.guzhenren.item.gu.form;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 一次被动结算交给下属形态的上下文：持有者、被动蛊、它的转数与整行标签，以及这只蛊放在哪里；只在服务端构造。
 * <ul>
 *   <li>{@link Where} 区分随身（背包与副手）、本命槽与空窍存储格，三处的被动蛊都生效。</li>
 *   <li>{@link #getWindowTicks} 是被动触发窗口时长的唯一出口：行带 {@code bonus/duration} 时加持有者肉体上永久道痕的固
 *       定加时（{@code PathStrengthService.getDurationBonus}，现只有青牛劳力 +10 秒）；形态不得自己再读。</li>
 *   <li>⚠ 空窍存储格里的蛊是视图副本：改它要经被动扫描写回（{@code ApertureStorageService.editSlot}），形态不得自行原地
 *       改值。</li>
 * </ul>
 */

public record PassiveContext(ServerPlayer player, ItemStack stack, Rank rank, GuTagSet tags, Where where) {

    /** 被动蛊放在哪里。 */
    public enum Where { CARRIED, VITAL, STORED }

    public int getWindowTicks(int ticks) {
        return tags.bonusDuration() ? ticks + PathStrengthService.getDurationBonus(player) : ticks;
    }
}
