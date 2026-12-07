package net.alex.guzhenren.datagen.item;

import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.alex.guzhenren.registry.builder.ItemRegistrar;
import net.alex.guzhenren.registry.item.ModItemTags;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.PackOutput;
import net.minecraft.data.tags.ItemTagsProvider;
import net.minecraft.data.tags.TagsProvider;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.ExistingFileHelper;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 本模组物品标签数据生成器。
 * <ul>
 *   <li>首先按注册顺序遍历 {@link ItemRegistrar} 注册链，写出本模组物品自声明的标签（酒类、玉石、钢锭与钢块、以及对配方
 *       查看器隐藏的进度图标标签 {@code c:hidden_from_recipe_viewers}）；遇到凡蛊 {@link MortalGuItem} 时，再按其行声明
 *       的 {@link GuTagSet#getTagKeys} 把它写进流派、下属形态、用蛊、养蛊、作用对象、功倍标记各叶标签与
 *       {@code vital_gu/deny}，成员完全由行声明推导，不手写。</li>
 *   <li>父标签按 {@link GuTagSet#getParentTags} 写成引用各子标签的标签（如 {@code type/attack} ←
 *       {@code #type/attack/moon_blade}）；子标签是必需引用，某个取值没有任何蛊时数据生成即报缺引用。</li>
 *   <li>随后遍历 {@link ModItemTags#getFeeds} 写出各蛊喂食标签的默认成员，再把钢筋蛊[Steel Tendon Gu]食用的通用钢锭标签
 *       {@code c:ingots/steel} 及钢块标签 {@code c:storage_blocks/steel} 汇入加载器顶层 {@code c:ingots} 与
 *       {@code c:storage_blocks}。</li>
 * </ul>
 */

public class ModItemTagsProvider extends ItemTagsProvider {

    public ModItemTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider,
                               @Nullable ExistingFileHelper existingFileHelper) {
        super(output, lookupProvider, CompletableFuture.completedFuture(TagsProvider.TagLookup.empty()),
                Guzhenren.MOD_ID, existingFileHelper);
    }

    @Override
    protected void addTags(HolderLookup.@NotNull Provider provider) {
        for (ItemRegistrar.Entry entry : ItemRegistrar.of(ModItems.ITEMS).getEntries()) {
            Item item = entry.item().get();
            for (TagKey<Item> tag : entry.tags()) tag(tag).add(item);
            if (item instanceof MortalGuItem gu) {
                for (TagKey<Item> tag : gu.getTags().getTagKeys()) tag(tag).add(gu);
            }
        }
        for (Map.Entry<String, List<String>> parent : GuTagSet.getParentTags().entrySet()) {
            IntrinsicTagAppender<Item> children = tag(GuTagSet.createTagKey(parent.getKey()));
            for (String child : parent.getValue()) children.addTag(GuTagSet.createTagKey(child));
        }

        for (ModItemTags.Feed feed : ModItemTags.getFeeds()) {
            IntrinsicTagAppender<Item> foods = tag(feed.tag());
            for (Supplier<? extends Item> item : feed.items()) foods.add(item.get());
            for (Supplier<TagKey<Item>> tag : feed.tags()) foods.addTag(tag.get());
        }

        tag(Tags.Items.INGOTS).addTag(ModItemTags.INGOTS_STEEL);
        tag(Tags.Items.STORAGE_BLOCKS).addTag(ModItemTags.STORAGE_BLOCKS_STEEL);
    }
}
