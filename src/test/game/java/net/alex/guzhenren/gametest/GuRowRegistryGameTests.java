package net.alex.guzhenren.gametest;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.form.shared.EffectStamp;
import net.alex.guzhenren.item.gu.row.GuRows;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuCategory;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertSame;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 注册表级的行声明防线：读已注册的凡蛊，不手造行。
 * <ul>
 *   <li>形态键：每个 {@link GuType} 下声明了形态键的蛊，键两两不同，{@link GuRows#find} 与 {@link EffectStamp#find} 按
 *       「下属形态 + 键」都恰好找回这一只（跨形态效果管线靠它从玩家身上的状态找回写它的蛊）；带键的下属形态恰是设计表
 *       的九种。同一检查照设计表手造行的版本见纯测试 {@code EffectKeyTest}。</li>
 *   <li>物品标签：每只凡蛊在 {@link GuTagSet} 能产生的全部 {@code guzhenren} 标签（各轴全部取值、{@code bonus/duration}、
 *       {@code vital_gu/deny} 与推出的父标签）里，所在的恰是行声明的叶标签及其各级父标签，即数据生成写出的标签与行声明一致。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuRowRegistryGameTests {

    private static final Set<GuType> KEYED_TYPES = EnumSet.of(GuType.SHIELD, GuType.SKIN_HARDENING,
            GuType.TEMPORARY_ZOMBIE, GuType.BEAST_STRENGTH, GuType.HUMAN_STRENGTH, GuType.SKIN_ENHANCEMENT,
            GuType.TENDON_ENHANCEMENT, GuType.BONE_ENHANCEMENT, GuType.STONE_APERTURE);

    private GuRowRegistryGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void effectKeysFindTheirOwnGuBackWithinEachForm(GameTestHelper helper) {
        Set<GuType> keyed = EnumSet.noneOf(GuType.class);
        for (GuType type : GuType.values()) {
            Map<Object, Item> seen = new HashMap<>();
            for (Item item : GuRows.getItems(type)) {
                Object key = GameTestGu.row(item).getForm().getEffectKey();
                if (key == null) continue;

                keyed.add(type);
                Item clash = seen.put(key, item);
                assertTrue(clash == null, () -> type + " gives the effect key " + key + " to both " + clash
                        + " and " + item);
                assertSame(item, GuRows.find(type, form -> key.equals(form.getEffectKey())));
                EffectStamp stamp = assertNotNull(EffectStamp.find(type, key),
                        () -> type + " key " + key + " finds no effect stamp");
                assertEquals(BuiltInRegistries.ITEM.getKey(item), stamp.source(), type + " key " + key);
            }
        }
        assertEquals(KEYED_TYPES, keyed, "the keyed forms differ from the table's nine");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void everyMortalGuSitsInExactlyItsDeclaredTagsAndTheirParents(GameTestHelper helper) {
        Map<String, String> parentOf = new HashMap<>();
        GuTagSet.getParentTags().forEach((parent, children) -> children.forEach(child -> parentOf.put(child, parent)));
        Set<String> universe = getTagUniverse();
        List<MortalGuItem> gus = getMortalGu();
        assertFalse(gus.isEmpty(), "no mortal Gu is registered");

        for (MortalGuItem gu : gus) {
            Set<String> expected = new TreeSet<>();
            for (String path : gu.getTags().getTagPaths()) {
                for (String tag = path; tag != null; tag = parentOf.get(tag)) expected.add(tag);
            }
            ItemStack stack = new ItemStack(gu);
            Set<String> actual = new TreeSet<>();
            for (String path : universe) {
                if (stack.is(GuTagSet.createTagKey(path))) actual.add(path);
            }
            assertEquals(expected, actual, BuiltInRegistries.ITEM.getKey(gu).toString());
        }
        helper.succeed();
    }

    /** {@link GuTagSet} 能产生的全部标签路径：各轴全部取值、下属形态的分类、时长加成、禁本命与父标签。 */
    private static Set<String> getTagUniverse() {
        Set<String> paths = new TreeSet<>();
        for (GuPath path : GuPath.values()) paths.add(GuTagSet.getPathTagPath(path));
        for (GuCategory category : GuCategory.values()) paths.add(category.getTagPath());
        for (GuType type : GuType.values()) paths.add(type.getTagPath());
        for (GuUse use : GuUse.values()) paths.add(use.getTagPath());
        for (GuRaise raise : GuRaise.values()) paths.add(raise.getTagPath());
        for (GuTarget target : GuTarget.values()) paths.add(target.getTagPath());
        for (GuAmplify amplify : GuAmplify.values()) {
            String path = amplify.getTagPath();
            if (path != null) paths.add(path);
        }
        paths.add(GuTagSet.BONUS_DURATION_PATH);
        paths.add(GuTagSet.VITAL_DENY_PATH);
        Map<String, List<String>> parents = new LinkedHashMap<>(GuTagSet.getParentTags());
        paths.addAll(parents.keySet());
        parents.values().forEach(paths::addAll);
        return paths;
    }

    private static List<MortalGuItem> getMortalGu() {
        List<MortalGuItem> found = new ArrayList<>();
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (entry.get() instanceof MortalGuItem gu) found.add(gu);
        }
        return found;
    }
}
