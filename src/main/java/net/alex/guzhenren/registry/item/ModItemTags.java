package net.alex.guzhenren.registry.item;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.alex.guzhenren.Guzhenren;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;

/**
 * 本模组物品标签键容器，主要对应按蛊族命名的喂食料标签（数据包可覆盖成员，键名即对外契约，区段排序与 {@code GuPath} 和
 * {@code ModItems} 保持一致）；其中 {@link #INGOTS_STEEL} 与 {@link #STORAGE_BLOCKS_STEEL} 复用 {@code c:} 通用约定标
 * 签，使其他模组的钢同样可用于喂养钢筋蛊[Steel Tendon Gu]。
 * <ul>
 *   <li>本模组物品在 {@code ModItems} 注册链的 {@code tag} 上声明标签归属；原版或外部食物在键旁用 {@link #feed}（单个
 *       物品）或 {@link #feedTag}（另一个标签）声明，按声明顺序登记为 {@link Feed} 供 provider 遍历。</li>
 *   <li>⚠ 成员一律包成 {@code Supplier}：类初始化不得触碰 {@code Items}，L1 测试也要能在不启动注册表的情况下加载本
 *       类。</li>
 * </ul>
 */

public final class ModItemTags {

    private ModItemTags() {}

    private static final List<Feed> FEEDS = new ArrayList<>();

    //region Rule Path [律道]
    //  TODO(placeholder): smooth stone is a placeholder food for the Amplify Effect Gu, pending Alex's real food.
    public static final TagKey<Item> AMPLIFY_EFFECT_FEED = feed("amplify_effect_feed", () -> Items.SMOOTH_STONE);
    //endregion

    //region Metal Path [金道]
    public static final TagKey<Item> BRONZE_SKIN_FEED = feed("bronze_skin_feed", () -> Items.COPPER_INGOT);
    public static final TagKey<Item> IRON_SKIN_FEED = feed("iron_skin_feed", () -> Items.IRON_INGOT);
    public static final TagKey<Item> STEEL_TENDON_FEED = feedTag("steel_tendon_feed", () -> ModItemTags.INGOTS_STEEL);
    public static final TagKey<Item> IRON_BONE_FEED = feed("iron_bone_feed", () -> Items.IRON_INGOT);
    //endregion

    //region Water Path [水道]
    public static final TagKey<Item> SMOOTH_STONE_FEED = feed("smooth_stone_feed", () -> Items.SMOOTH_STONE);
    //endregion

    //region Earth Path [土道]
    public static final TagKey<Item> JADE_SKIN_FEED = key("jade_skin_feed");
    public static final TagKey<Item> WHITE_JADE_FEED = key("white_jade_feed");
    //endregion

    //region Light Path [光道]
    public static final TagKey<Item> LITTLE_LIGHT_FEED = feed("little_light_feed", () -> Items.GLOWSTONE_DUST);
    //endregion

    //region Moon Path [月道]
    public static final TagKey<Item> MOONLIGHT_FEED = key("moonlight_feed");
    //endregion

    //region Strength Path [力道]
    public static final TagKey<Item> BOAR_FEED = feed("boar_feed", () -> Items.PORKCHOP);
    public static final TagKey<Item> BEAR_FEED = feed("bear_feed", () -> Items.HONEY_BOTTLE);
    public static final TagKey<Item> TIGER_FEED = feedTag("tiger_feed", () -> Tags.Items.FOODS_RAW_MEAT);
    public static final TagKey<Item> TURTLE_FEED = feed("turtle_feed", () -> Items.SEAGRASS);
    public static final TagKey<Item> HORSE_FEED = feed("horse_feed", () -> Items.HAY_BLOCK);
    public static final TagKey<Item> OX_FEED = feed("ox_feed", () -> Items.WHEAT);
    public static final TagKey<Item> BEEF_FEED = feed("beef_feed", () -> Items.BEEF);
    public static final TagKey<Item> IRON_FEED = feed("iron_feed", () -> Items.RAW_IRON);
    public static final TagKey<Item> IRON_FEED_SMELTED = feed("iron_feed_smelted", () -> Items.IRON_INGOT);
    public static final TagKey<Item> ANVIL_FEED = feed("anvil_feed", () -> Items.ANVIL);
    public static final TagKey<Item> COBBLESTONE_FEED = feed("cobblestone_feed", () -> Items.COBBLESTONE);
    public static final TagKey<Item> POTATO_FEED = feed("potato_feed", () -> Items.POTATO);
    public static final TagKey<Item> ALL_OUT_FEED = feed("all_out_feed", () -> Items.STONE);
    //endregion

    //region Wisdom Path [智道]
    public static final TagKey<Item> CASUAL_FEED = feed("casual_feed", () -> Items.WHEAT_SEEDS);
    //  TODO(placeholder): dirt is a placeholder food for the Malicious Thought Gu, pending Alex's real food.
    public static final TagKey<Item> MALICIOUS_THOUGHT_FEED = feed("malicious_thought_feed", () -> Items.DIRT);
    //endregion

    //region Blood Path [血道]
    public static final TagKey<Item> BLOOD_MOON_FEED = key("blood_moon_feed");
    //endregion

    //region Food Path [食道]
    public static final TagKey<Item> LIQUOR_FEED = key("liquor_feed");
    //endregion

    //region Transformation Path [变化道]
    public static final TagKey<Item> ZOMBIE_FEED = feed("zombie_feed", () -> Items.ROTTEN_FLESH);
    //endregion

    //region Common tags [通用标签]
    public static final TagKey<Item> INGOTS_STEEL = common("ingots/steel");
    public static final TagKey<Item> STORAGE_BLOCKS_STEEL = common("storage_blocks/steel");
    //endregion

    public static List<Feed> getFeeds() { return List.copyOf(FEEDS); }

    private static TagKey<Item> feed(String name, Supplier<? extends Item> food) {
        return declare(name, List.of(food), List.of());
    }

    private static TagKey<Item> feedTag(String name, Supplier<TagKey<Item>> foods) {
        return declare(name, List.of(), List.of(foods));
    }

    private static TagKey<Item> declare(String name, List<Supplier<? extends Item>> items,
                                        List<Supplier<TagKey<Item>>> tags) {
        TagKey<Item> key = key(name);
        FEEDS.add(new Feed(key, items, tags));
        return key;
    }

    private static TagKey<Item> key(String name) {
        return TagKey.create(Registries.ITEM, Guzhenren.id(name));
    }

    private static TagKey<Item> common(String path) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", path));
    }

    public record Feed(TagKey<Item> tag, List<Supplier<? extends Item>> items, List<Supplier<TagKey<Item>>> tags) {}
}
