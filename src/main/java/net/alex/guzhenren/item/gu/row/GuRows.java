package net.alex.guzhenren.item.gu.row;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.alex.guzhenren.item.gu.form.SubForm;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jetbrains.annotations.Nullable;

/**
 * 按下属形态反查已注册的蛊：跨形态效果管线由形态键（{@link SubForm#getEffectKey}）找回带它的蛊，不按物品类或行为类找。
 * <ul>
 *   <li>按模组物品注册顺序遍历，只认交出行声明（{@link GuRow.Holder}）的物品。</li>
 *   <li>{@link #getItems} 为该形态的全部蛊；{@link #getCooldownItems} 只取实际记冷却的（{@link GuRow#recordsCooldown}），
 *       供冷却遮罩镜像；{@link #getConsumableItems} 为全部一次性蛊（{@code use/consumable}，不分形态），供共享的输入保
 *       护一起挂；{@link #findRow} 按整行（转数、标签与形态）找第一只，{@link #find} 只看形态。</li>
 *   <li>{@link #getCooldownItems} 与 {@link #getConsumableItems} 每次催动都要读，各缓存一张只读表；⚠ 只在本模组物品全部
 *       绑定之后（{@code DeferredHolder.isBound}）才固化，之前现查不缓存，免得把注册未完时的空表存下来。其余入口不缓
 *       存、每次现查。</li>
 *   <li>⚠ 只能在物品注册完成后调用（读 {@code DeferredHolder.get}）；纯单测里没有注册表，不得在形态构造或类初始化时调。
 *       </li>
 * </ul>
 */

public final class GuRows {

    private static volatile @Nullable Map<GuType, List<Item>> cooldownItems;
    private static volatile @Nullable List<Item> consumableItems;

    private GuRows() {}

    public static List<Item> getItems(GuType type) { return getItems(type, row -> true); }

    public static List<Item> getCooldownItems(GuType type) {
        Map<GuType, List<Item>> index = cooldownItems;
        if (index == null) {
            if (!isEveryItemBound()) return getItems(type, GuRow::recordsCooldown);
            index = indexCooldownItems();
            cooldownItems = index;
        }
        return index.getOrDefault(type, List.of());
    }

    public static List<Item> getConsumableItems() {
        List<Item> items = consumableItems;
        if (items == null) {
            items = Collections.unmodifiableList(findConsumableItems());
            if (isEveryItemBound()) consumableItems = items;
        }
        return items;
    }

    private static List<Item> findConsumableItems() {
        List<Item> found = new ArrayList<>();
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (entry.isBound() && entry.get() instanceof GuRow.Holder holder
                    && holder.getRow().has(GuUse.CONSUMABLE)) {
                found.add(entry.get());
            }
        }
        return found;
    }

    private static boolean isEveryItemBound() {
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (!entry.isBound()) return false;
        }
        return true;
    }

    private static Map<GuType, List<Item>> indexCooldownItems() {
        Map<GuType, List<Item>> index = new EnumMap<>(GuType.class);
        for (GuType type : GuType.values()) {
            List<Item> items = getItems(type, GuRow::recordsCooldown);
            if (!items.isEmpty()) index.put(type, Collections.unmodifiableList(items));
        }
        return Collections.unmodifiableMap(index);
    }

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
