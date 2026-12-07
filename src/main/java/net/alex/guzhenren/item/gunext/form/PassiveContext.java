package net.alex.guzhenren.item.gunext.form;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 一次被动结算交给下属形态的上下文：持有者、被动蛊、它的转数与整行标签，以及这只蛊放在哪里；只在服务端构造。
 * <ul>
 *   <li>{@link Where} 区分随身（背包与副手）、本命槽与空窍存储格，三处的被动蛊都生效。</li>
 *   <li>⚠ 空窍存储格里的蛊是视图副本：改它要经被动扫描写回（{@code ApertureStorageService.editSlot}），形态不得自行原地
 *       改值。</li>
 * </ul>
 */

public record PassiveContext(ServerPlayer player, ItemStack stack, Rank rank, GuTagSet tags, Where where) {

    /** 被动蛊放在哪里。 */
    public enum Where { CARRIED, VITAL, STORED }
}
