package net.alex.guzhenren.item.gunext.row;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jetbrains.annotations.Nullable;

/**
 * 按下属形态反查已注册的蛊：跨形态效果管线由形态键（{@link SubForm#getEffectKey}）找回带它的蛊，不按物品类或行为类找。
 * <ul>
 *   <li>按模组物品注册顺序遍历，只认交出行声明（{@link GuRow.Holder}）的物品；不缓存，注册表冻结后每次现查。</li>
 *   <li>{@link #getItems} 为该形态的全部蛊；{@link #getCooldownItems} 只取实际记冷却的（{@link GuRow#recordsCooldown}），
 *       供冷却遮罩镜像；{@link #findRow} 按整行（转数、标签与形态）找第一只，{@link #find} 只看形态。</li>
 *   <li>⚠ 只能在物品注册完成后调用（读 {@code DeferredHolder.get}）；纯单测里没有注册表，不得在形态构造或类初始化时调。
 *       </li>
 * </ul>
 */

public final class GuRows {

    private GuRows() {}

    public static List<Item> getItems(GuType type) { return getItems(type, row -> true); }

    public static List<Item> getCooldownItems(GuType type) { return getItems(type, GuRow::recordsCooldown); }

    private static List<Item> getItems(GuType type, Predicate<GuRow> test) {
        List<Item> found = new ArrayList<>();
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (entry.get() instanceof GuRow.Holder holder && holder.getRow().getType() == type
                    && test.test(holder.getRow())) {
                found.add(entry.get());
            }
        }
        return found;
    }

    public static @Nullable Item find(GuType type, Predicate<SubForm> test) {
        return findRow(type, row -> test.test(row.getForm()));
    }

    public static @Nullable Item findRow(GuType type, Predicate<GuRow> test) {
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (entry.get() instanceof GuRow.Holder holder && holder.getRow().getType() == type
                    && test.test(holder.getRow())) {
                return entry.get();
            }
        }
        return null;
    }
}
