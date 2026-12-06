package net.alex.guzhenren.item.gu.killingmove;

import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuFunction;
import net.alex.guzhenren.item.gu.tag.GuTagQuery;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 杀招[Killing Move]封闭注册表枚举：每一个枚举项定义一式杀招及其配套参数；杀招不是蛊，标签随本次催动的核心蛊虫。
 * <ul>
 *   <li>每式杀招包含唯一 ID、核心蛊虫的标签条件（{@link #getCore}）、唯一辅助蛊虫、核心蛊虫主数值倍率
 *       （{@link #getValueFactor}）与每次催动的真元倍率（{@link #getEssenceFactor}）；开启时辅助蛊虫须先记一次自身
 *       催动的饱食度（{@code TendedGuItem.takeUse}），此后辅助蛊虫不耗真元；新增杀招只需在此添加枚举项并注册同 ID 的
 *       杀招书（{@link KillingMoveBookItem}）。例如 {@link #LITTLE_LIGHT_AMPLIFY} 的核心蛊虫是主手的月道攻伐类蛊虫
 *       （月光蛊[Moonlight Gu]、月芒蛊[Moonglow Gu]），辅助蛊虫是小光蛊[Little Light Gu]。</li>
 *   <li>{@link #isCore} 把核心条件当作常量，对蛊虫的标签位掩码单次位与，不分配对象，客户端轮盘与服务端共用；
 *       辅助蛊虫须为已炼化的需照顾蛊[Tended Gu]（{@link #isSupport}）；玩家是否已习得杀招
 *       （{@link KillingMoveService#knows}）以及辅助蛊虫在背包或空窍存储中的检索均归 {@link KillingMoveService}
 *       负责。</li>
 *   <li>⚠ {@link #getId()} 同时作为玩家已学列表存档键（{@code KillingMoveData}）、网络包标识、杀招书物品 ID 与翻译键后
 *       缀，改名会导致已有存档丢失该杀招记录。</li>
 * </ul>
 */

public enum KillingMove {

    LITTLE_LIGHT_AMPLIFY("mortal_killing_move_little_light_amplify",
            GuTagQuery.ANY.path(GuPath.MOON).with(GuFunction.ATTACK).without(GuAmplify.REFUSE),
            ModItems.LITTLE_LIGHT_GU_1, 2, 2);

    private final String id;
    private final GuTagQuery core;
    private final ItemLike support;
    private final int valueFactor;
    private final int essenceFactor;

    KillingMove(String id, GuTagQuery core, ItemLike support, int valueFactor, int essenceFactor) {
        this.id = id;
        this.core = core;
        this.support = support;
        this.valueFactor = valueFactor;
        this.essenceFactor = essenceFactor;
    }

    public String getId() { return id; }

    public String getTranslationKey() { return "guzhenren.killing_move." + id; }

    public GuTagQuery getCore() { return core; }

    public ItemLike getSupport() { return support; }

    public int getValueFactor() { return valueFactor; }

    public int getEssenceFactor() { return essenceFactor; }

    public boolean isCore(@NotNull MortalGuItem gu) { return core.matches(gu.getTags()); }

    public boolean isSupport(@NotNull ItemStack stack) {
        return stack.getItem() == support.asItem() && stack.getItem() instanceof TendedGuItem backer
                && backer.isRefined(stack);
    }

    public static @Nullable KillingMove byId(@NotNull String id) {
        for (KillingMove move : values()) {
            if (move.id.equals(id)) return move;
        }
        return null;
    }
}
