package net.alex.guzhenren.item.gu;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gu.mortal.path.wood.TreasureLotusGuItem;
import net.alex.guzhenren.item.gu.stack.SatietySpec;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuForm;
import net.alex.guzhenren.item.gu.tag.GuFrequency;
import net.alex.guzhenren.item.gu.tag.GuFunction;
import net.alex.guzhenren.item.gu.tag.GuTag;
import net.alex.guzhenren.item.gu.tag.GuTags;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import org.jetbrains.annotations.Nullable;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 蛊虫标签对照表：规格第二节蛊表逐族写成表，断言全部已注册凡蛊各自的流派、功能、形态、对象、功倍、频率、用法七列；表
 * 覆盖每只已注册凡蛊且不重复，不多出未注册的，不钉总数；形态里自动、蚀刻、常驻由宿主推导，限时与瞬发由时长推导（自动
 * 形态对应带自动催动行为，常驻形态对应常驻宿主，一次性用法对应不进需照顾蛊的宿主）；每个标签取值都至少有一只蛊带着；
 * 数据生成写出的物品标签成员与 {@code GuTags#getTagKeys} 一致（在类物品栈上按标签判定，多一个或少一个都败），非凡蛊的
 * 物品不在任何蛊标签里。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuTagTableGameTests {

    private static final GuFunction NO_FUNCTION = null;
    private static final GuFrequency NO_FREQUENCY = null;

    private GuTagTableGameTests() {}

    /** 一只蛊应有的七列标签。 */
    private record Row(DeferredItem<Item> item, GuPath path, @Nullable GuFunction function, GuForm form,
                       GuTarget target, GuAmplify amplify, @Nullable GuFrequency frequency, GuUse use) {}

    /** 蛊表的一族：同族的蛊共享七列标签。 */
    private static void family(List<Row> rows, GuPath path, @Nullable GuFunction function, GuForm form,
                               GuTarget target, GuAmplify amplify, @Nullable GuFrequency frequency, GuUse use,
                               List<DeferredItem<Item>> items) {
        for (DeferredItem<Item> item : items) {
            rows.add(new Row(item, path, function, form, target, amplify, frequency, use));
        }
    }

    //region the table, family by family [逐族的表]
    private static List<Row> table() {
        List<Row> rows = new ArrayList<>();
        GuUse once = GuUse.ONCE;
        GuUse cont = GuUse.CONTINUOUS;

        // 月道、血道：攻伐、单体、乘伤害、高频
        family(rows, GuPath.MOON, GuFunction.ATTACK, GuForm.INSTANT, GuTarget.SINGLE, GuAmplify.VALUE,
                GuFrequency.HIGH, cont, List.of(ModItems.MOONLIGHT_GU_1, ModItems.MOONGLOW_GU_2));
        family(rows, GuPath.BLOOD, GuFunction.ATTACK, GuForm.INSTANT, GuTarget.SINGLE, GuAmplify.VALUE,
                GuFrequency.HIGH, cont, List.of(ModItems.BLOOD_MOON_GU_3));
        // 水道、土道：天蓬乘护盾，玉皮白玉乘时长
        family(rows, GuPath.WATER, GuFunction.DEFENSE, GuForm.BUFF, GuTarget.SELF, GuAmplify.VALUE,
                GuFrequency.MID, cont, List.of(ModItems.HEAVENLY_MUGWORT_GU_3));
        family(rows, GuPath.EARTH, GuFunction.DEFENSE, GuForm.BUFF, GuTarget.SELF, GuAmplify.DURATION,
                GuFrequency.MID, cont, List.of(ModItems.JADE_SKIN_GU_1, ModItems.WHITE_JADE_GU_2));
        // 力道、气道：纯增益限时蛊
        family(rows, GuPath.STRENGTH, NO_FUNCTION, GuForm.BUFF, GuTarget.SELF, GuAmplify.DURATION, GuFrequency.MID,
                cont, List.of(ModItems.FLOWER_BOAR_GU_1, ModItems.BRUTE_FORCE_LONGHORN_BEETLE_GU_1,
                        ModItems.ALL_OUT_EFFORT_GU_3, ModItems.ALL_OUT_EFFORT_GU_4, ModItems.ALL_OUT_EFFORT_GU_5,
                        ModItems.BIG_STRENGTH_GU_2));
        family(rows, GuPath.STRENGTH, NO_FUNCTION, GuForm.BUFF, GuTarget.AREA, GuAmplify.DURATION, GuFrequency.MID,
                cont, List.of(ModItems.STORE_STRENGTH_GU_3, ModItems.HABITUAL_STRENGTH_GU_4));
        family(rows, GuPath.QI, NO_FUNCTION, GuForm.BUFF, GuTarget.AREA, GuAmplify.DURATION, GuFrequency.MID, cont,
                List.of(ModItems.STRENGTH_QI_GU_3));
        family(rows, GuPath.STRENGTH, GuFunction.MOVEMENT, GuForm.BUFF, GuTarget.SELF, GuAmplify.DURATION,
                GuFrequency.MID, cont, List.of(ModItems.HORIZONTAL_CRASH_GU_3, ModItems.VERTICAL_CRASH_GU_3,
                        ModItems.CHARGING_CRASH_GU_4, ModItems.CHARGING_CRASH_GU_5));
        // 光道、食道
        family(rows, GuPath.LIGHT, GuFunction.LIGHT, GuForm.BUFF, GuTarget.SELF, GuAmplify.DURATION,
                GuFrequency.MID, cont, List.of(ModItems.LITTLE_LIGHT_GU_1));
        family(rows, GuPath.FOOD, NO_FUNCTION, GuForm.BUFF, GuTarget.SELF, GuAmplify.REFUSE, GuFrequency.MID, cont,
                List.of(ModItems.LIQUOR_WORM_1, ModItems.FOUR_FLAVORS_LIQUOR_WORM_2,
                        ModItems.SEVEN_FRAGRANCES_LIQUOR_WORM_3, ModItems.NINE_EYES_LIQUOR_WORM_4));
        // 力道自动类
        family(rows, GuPath.STRENGTH, GuFunction.HEAL, GuForm.AUTO, GuTarget.SELF, GuAmplify.REFUSE,
                GuFrequency.MID, cont, List.of(ModItems.SELF_RELIANCE_GU_2, ModItems.SELF_RELIANCE_GU_3,
                        ModItems.SELF_RELIANCE_GU_4));
        family(rows, GuPath.STRENGTH, NO_FUNCTION, GuForm.AUTO, GuTarget.SELF, GuAmplify.REFUSE, GuFrequency.MID,
                cont, List.of(ModItems.HARDSHIP_STRENGTH_GU_4));
        // 律道功倍蛊、变化道僵尸类
        family(rows, GuPath.RULE, GuFunction.AMPLIFY, GuForm.INSTANT, GuTarget.GU, GuAmplify.REFUSE,
                GuFrequency.MID, cont, List.of(ModItems.AMPLIFY_EFFECT_GU_2, ModItems.AMPLIFY_EFFECT_GU_3,
                        ModItems.AMPLIFY_EFFECT_GU_4, ModItems.AMPLIFY_EFFECT_GU_5));
        family(rows, GuPath.TRANSFORMATION, GuFunction.TRANSFORM, GuForm.BUFF, GuTarget.SELF, GuAmplify.DURATION,
                GuFrequency.LOW, cont, List.of(ModItems.ROAMING_ZOMBIE_GU_2, ModItems.HAIRY_ZOMBIE_GU_3,
                        ModItems.HOPPING_ZOMBIE_GU_4, ModItems.HEAVENLY_DEMON_ZOMBIE_GU_5,
                        ModItems.NIGHTMARE_ZOMBIE_GU_5, ModItems.ASURA_ZOMBIE_GU_5, ModItems.EARTH_CHIEF_ZOMBIE_GU_5,
                        ModItems.PLAGUE_ZOMBIE_GU_5, ModItems.BLOOD_WIGHT_GU_5));
        // 宙道如故三只：每日刷新类，没有频率
        family(rows, GuPath.TIME, GuFunction.WORLD_CHANGE, GuForm.INSTANT, GuTarget.TERRAIN, GuAmplify.RADIUS,
                NO_FREQUENCY, cont, List.of(ModItems.MOUNTAIN_AS_BEFORE_GU_5, ModItems.RIVER_AS_BEFORE_GU_5));
        family(rows, GuPath.TIME, GuFunction.HEAL, GuForm.INSTANT, GuTarget.SELF, GuAmplify.REFUSE, NO_FREQUENCY,
                cont, List.of(ModItems.MAN_AS_BEFORE_GU_5));
        // 只用不养：元老蛊、九叶生机草、天元宝莲
        family(rows, GuPath.SPACE, GuFunction.STORAGE, GuForm.INSTANT, GuTarget.SELF, GuAmplify.REFUSE,
                NO_FREQUENCY, cont, List.of(ModItems.PRIMEVAL_ELDER_GU_1, ModItems.PRIMEVAL_ELDER_GU_2,
                        ModItems.PRIMEVAL_ELDER_GU_3, ModItems.PRIMEVAL_ELDER_GU_4, ModItems.PRIMEVAL_ELDER_GU_5));
        family(rows, GuPath.WOOD, GuFunction.RESOURCE, GuForm.INSTANT, GuTarget.SELF, GuAmplify.REFUSE,
                NO_FREQUENCY, cont, List.of(ModItems.NINE_LEAF_VITALITY_GRASS_3));
        family(rows, GuPath.WOOD, GuFunction.RESOURCE, GuForm.PASSIVE, GuTarget.SELF, GuAmplify.REFUSE,
                NO_FREQUENCY, cont, List.of(ModItems.HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3,
                        ModItems.HEAVENLY_ESSENCE_TREASURE_MONARCH_LOTUS_GU_4,
                        ModItems.HEAVENLY_ESSENCE_TREASURE_KING_LOTUS_GU_5));
        // 道痕蚀刻类：金道皮、骨、筋，力道兽力与斤力
        family(rows, GuPath.METAL, GuFunction.DEFENSE, GuForm.MARKS, GuTarget.SELF, GuAmplify.REFUSE,
                NO_FREQUENCY, cont, List.of(ModItems.BRONZE_SKIN_GU_1, ModItems.BRONZE_SKIN_GU_2,
                        ModItems.BRONZE_SKIN_GU_3, ModItems.ANCIENT_BRONZE_SKIN_GU_4, ModItems.IRON_SKIN_GU_1,
                        ModItems.IRON_SKIN_GU_2, ModItems.IRON_SKIN_GU_3, ModItems.ESSENCE_IRON_SKIN_GU_4,
                        ModItems.STEEL_TENDON_GU_3, ModItems.STEEL_TENDON_GU_4, ModItems.IRON_BONE_GU_3,
                        ModItems.IRON_BONE_GU_4));
        family(rows, GuPath.STRENGTH, GuFunction.ATTACK, GuForm.MARKS, GuTarget.SELF, GuAmplify.REFUSE,
                NO_FREQUENCY, cont, List.of(ModItems.WHITE_BOAR_GU_1, ModItems.BLACK_BOAR_GU_1,
                        ModItems.BEAR_STRENGTH_GU_1, ModItems.TIGER_STRENGTH_GU_2,
                        ModItems.STONE_TURTLE_STRENGTH_GU_3, ModItems.GALLOPING_HORSE_STRENGTH_GU_3,
                        ModItems.GREEN_BULL_LABOR_GU_3, ModItems.BROWN_BEAR_INNATE_STRENGTH_GU_3,
                        ModItems.JIN_STRENGTH_GU_1, ModItems.TENS_JIN_STRENGTH_GU_2, ModItems.JUN_STRENGTH_GU_3,
                        ModItems.TENS_JUN_STRENGTH_GU_4, ModItems.HUNDREDS_JUN_STRENGTH_GU_5));
        // 一次性蛊：不进食，用后即毁
        family(rows, GuPath.WOOD, GuFunction.HEAL, GuForm.BUFF, GuTarget.SELF, GuAmplify.VALUE, NO_FREQUENCY, once,
                List.of(ModItems.VITALITY_LEAF_GU_1));
        family(rows, GuPath.TIME, NO_FUNCTION, GuForm.BUFF, GuTarget.SELF, GuAmplify.DURATION, NO_FREQUENCY, once,
                List.of(ModItems.SECOND_WATCH_GU_4, ModItems.THIRD_WATCH_GU_5));
        family(rows, GuPath.WISDOM, GuFunction.MIND, GuForm.BUFF, GuTarget.SELF, GuAmplify.DURATION, NO_FREQUENCY,
                once, List.of(ModItems.CASUAL_GU_1, ModItems.CASUAL_GU_2));
        family(rows, GuPath.WISDOM, GuFunction.MIND, GuForm.BUFF, GuTarget.SELF, GuAmplify.REFUSE, NO_FREQUENCY, once,
                List.of(ModItems.MALICIOUS_THOUGHT_GU_2, ModItems.MALICIOUS_THOUGHT_GU_3,
                        ModItems.MALICIOUS_THOUGHT_GU_4, ModItems.MALICIOUS_THOUGHT_GU_5));
        family(rows, GuPath.HEAVEN, GuFunction.LIFESPAN, GuForm.INSTANT, GuTarget.SELF, GuAmplify.REFUSE,
                NO_FREQUENCY, once, List.of(ModItems.LIFESPAN_GU, ModItems.TENS_LIFESPAN_GU,
                        ModItems.HUNDREDS_LIFESPAN_GU, ModItems.THOUSANDS_LIFESPAN_GU));
        family(rows, GuPath.HEAVEN, GuFunction.RELICS, GuForm.INSTANT, GuTarget.SELF, GuAmplify.REFUSE,
                NO_FREQUENCY, once, List.of(ModItems.COPPER_RELICS_GU, ModItems.STEEL_RELICS_GU,
                        ModItems.SILVER_RELICS_GU, ModItems.GOLD_RELICS_GU, ModItems.CRYSTAL_RELICS_GU));
        family(rows, GuPath.HUMAN, GuFunction.HOPE, GuForm.INSTANT, GuTarget.SELF, GuAmplify.REFUSE, NO_FREQUENCY,
                once, List.of(ModItems.HOPE_GU));
        family(rows, GuPath.HUMAN, GuFunction.SECOND_APERTURE, GuForm.INSTANT, GuTarget.SELF, GuAmplify.REFUSE,
                NO_FREQUENCY, once, List.of(ModItems.SECOND_APERTURE_GU_1, ModItems.SECOND_APERTURE_GU_2,
                        ModItems.SECOND_APERTURE_GU_3, ModItems.SECOND_APERTURE_GU_4, ModItems.SECOND_APERTURE_GU_5));
        family(rows, GuPath.EARTH, GuFunction.APERTURE, GuForm.INSTANT, GuTarget.SELF, GuAmplify.REFUSE,
                NO_FREQUENCY, once, List.of(ModItems.STONE_APERTURE_GU_3, ModItems.STONE_APERTURE_GU_4,
                        ModItems.STONE_APERTURE_GU_5));
        family(rows, GuPath.SOUL, GuFunction.GUTS, GuForm.INSTANT, GuTarget.SELF, GuAmplify.REFUSE, NO_FREQUENCY,
                once, List.of(ModItems.GUTS_GU_1));
        return rows;
    }
    //endregion

    @GameTest(template = "empty9x9x9")
    public static void theTableCoversEveryRegisteredGuOnce(GameTestHelper helper) {
        List<Row> rows = table();
        Set<Item> inTable = new HashSet<>();
        for (Row row : rows) {
            assertTrue(inTable.add(row.item().get()), () -> row.item().getId() + " is in the table twice");
        }

        Set<Item> registered = new HashSet<>();
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (entry.get() instanceof MortalGuItem) registered.add(entry.get());
        }
        for (Item item : registered) assertTrue(inTable.contains(item), () -> item + " is missing from the table");
        for (Row row : rows) {
            assertTrue(row.item().get() instanceof MortalGuItem, () -> row.item().getId() + " is not a mortal Gu");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void everyGuCarriesItsSpecTags(GameTestHelper helper) {
        for (Row row : table()) {
            GuTags tags = ((MortalGuItem) row.item().get()).getTags();
            String id = row.item().getId().toString();
            assertEquals(row.path(), tags.getPath(), id + " path");
            assertEquals(row.function(), tags.getFunction(), id + " function");
            assertEquals(row.form(), tags.getForm(), id + " form");
            assertEquals(row.target(), tags.getTarget(), id + " target");
            assertEquals(row.amplify(), tags.getAmplify(), id + " amplify");
            assertEquals(row.frequency(), tags.getFrequency(), id + " frequency");
            assertEquals(row.use(), tags.getUse(), id + " use");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theHostsAndChainsAgreeWithTheTags(GameTestHelper helper) {
        for (Row row : table()) {
            MortalGuItem gu = (MortalGuItem) row.item().get();
            GuProperties chain = gu.getGuProperties();
            String id = row.item().getId().toString();
            assertEquals(row.path(), gu.getPath(), id + " path");
            assertEquals(row.amplify() != GuAmplify.REFUSE, gu.canBeAmplified(), id + " canBeAmplified");
            assertEquals(row.form() == GuForm.BUFF || row.form() == GuForm.AUTO, chain.getDurationTicks() > 0,
                    id + " a timed Gu has a duration and no other has one");
            assertEquals(row.form() == GuForm.MARKS, chain.isChanneled(), id + " carving");
            assertEquals(row.frequency(), chain.getFrequency(), id + " frequency on the chain");
            boolean automatic = gu.getModules().stream().anyMatch(GuBehavior::isAutomatic);
            assertEquals(row.form() == GuForm.AUTO, automatic, id + " an automatic form is an automatic behavior");
            assertEquals(row.form() == GuForm.PASSIVE, gu instanceof TreasureLotusGuItem,
                    id + " a passive form is the passive host");
            assertEquals(row.use() == GuUse.ONCE, !(gu instanceof TendedGuItem),
                    id + " a one-shot use is a host that is not tended");
            if (row.use() == GuUse.ONCE) {
                assertEquals(SatietySpec.NONE, chain.getSatiety(), id + " a one-shot Gu eats nothing");
                assertEquals(0, chain.getRefineCost(), id + " a one-shot Gu is not refined");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void everyTagValueIsCarriedBySomeGu(GameTestHelper helper) {
        Set<GuPath> paths = EnumSet.noneOf(GuPath.class);
        Set<GuTag> values = new HashSet<>();
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof MortalGuItem gu)) continue;

            GuTags tags = gu.getTags();
            paths.add(tags.getPath());
            if (tags.getFunction() != null) values.add(tags.getFunction());
            values.add(tags.getTarget());
            values.add(tags.getAmplify());
            values.add(tags.getForm());
            values.add(tags.getUse());
            if (tags.getFrequency() != null) values.add(tags.getFrequency());
        }
        List<GuTag> all = new ArrayList<>();
        all.addAll(List.of(GuFunction.values()));
        all.addAll(List.of(GuTarget.values()));
        all.addAll(List.of(GuAmplify.values()));
        all.addAll(List.of(GuForm.values()));
        all.addAll(List.of(GuUse.values()));
        all.addAll(List.of(GuFrequency.values()));
        for (GuTag tag : all) assertTrue(values.contains(tag), () -> "no Gu carries " + tag.getTagName());

        Set<GuPath> tablePaths = EnumSet.noneOf(GuPath.class);
        for (Row row : table()) tablePaths.add(row.path());
        assertEquals(tablePaths, paths, "the registered Gu span other paths than the table");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void generatedItemTagsHoldExactlyTheDerivedMembers(GameTestHelper helper) {
        List<TagKey<Item>> everyKey = everyGuTagKey();
        Map<TagKey<Item>, Integer> members = new LinkedHashMap<>();
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof MortalGuItem gu)) continue;

            ItemStack stack = new ItemStack(gu);
            List<TagKey<Item>> derived = gu.getTags().getTagKeys();
            for (TagKey<Item> key : everyKey) {
                assertEquals(derived.contains(key), stack.is(key),
                        entry.getId() + " in #" + key.location() + " disagrees with its derived tags");
                if (stack.is(key)) members.merge(key, 1, Integer::sum);
            }
        }
        for (TagKey<Item> key : everyKey) {
            if (key.location().getPath().startsWith("path_")) continue;

            assertNotNull(members.get(key), () -> "#" + key.location() + " has no member");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aNonGuItemIsInNoGuTag(GameTestHelper helper) {
        List<TagKey<Item>> everyKey = everyGuTagKey();
        List<Item> others = new ArrayList<>(List.of(Items.STONE, Items.IRON_INGOT, Items.COPPER_INGOT));
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof MortalGuItem)) others.add(entry.get());
        }
        assertTrue(others.size() > 3, "the registry holds no item that is not a mortal Gu");
        for (Item item : others) {
            ItemStack stack = new ItemStack(item);
            for (TagKey<Item> key : everyKey) {
                assertTrue(!stack.is(key), () -> item + " is in the Gu tag #" + key.location());
            }
        }
        helper.succeed();
    }

    /** 七列标签文件的全部物品标签：每个流派一个，其余六列每个取值一个。 */
    private static List<TagKey<Item>> everyGuTagKey() {
        List<TagKey<Item>> keys = new ArrayList<>();
        for (GuPath path : GuPath.values()) keys.add(GuTags.createTagKey(GuTags.getPathTagName(path)));
        List<List<? extends GuTag>> columns = List.of(List.of(GuFunction.values()), List.of(GuTarget.values()),
                List.of(GuAmplify.values()), List.of(GuForm.values()), List.of(GuUse.values()),
                List.of(GuFrequency.values()));
        for (List<? extends GuTag> column : columns) {
            for (GuTag tag : column) keys.add(GuTags.createTagKey(tag.getTagName()));
        }
        return keys;
    }
}
