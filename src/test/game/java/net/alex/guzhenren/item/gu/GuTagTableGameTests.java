package net.alex.guzhenren.item.gu;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gu.engine.cast.CastFlow;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuCategory;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.item.gu.tag.GuUse;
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
 * 蛊虫标签对照表：设计表《蛊虫一览》逐族抄成表，断言全部已注册凡蛊各自的流派、下属形态、用蛊（可多选）、养蛊、作用对象
 * （可无）、功倍标记与是否禁作本命蛊；表覆盖每只已注册凡蛊且不重复，不多出未注册的，不钉总数。
 * <ul>
 *   <li>永久道痕时长加成 {@code bonus/duration} 恰由冲撞、临时兽力增幅、限时力量点增幅、限时暴击率提升、自力更生、
 *       苦力六个下属形态的 14 只蛊带着，蓄力蛊、惯力蛊、力气蛊不带。</li>
 *   <li>行声明的派生与表一致：一次性蛊不炼化、免真元；只被动的行（自力更生、苦力、天元宝莲）宿主回「自动生效」，其中只有
 *       只启动最高一只的两种记冷却；灌注当且仅当按用计。</li>
 *   <li>每个标签取值都至少有一只蛊带着；数据生成写出的物品标签成员与 {@code GuTagSet#getTagKeys} 一致（在类物品栈上按
 *       标签判定，多一个或少一个都败），父标签（如 {@code type/attack}、{@code target/self}、{@code raise/no_need}）恰含
 *       自己与各子标签的成员；非凡蛊的物品不在任何蛊标签里。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuTagTableGameTests {

    private static final GuTarget NO_TARGET = null;

    private GuTagTableGameTests() {}

    /** 一只蛊在设计表上的整行。 */
    private record Row(DeferredItem<Item> item, GuPath path, GuType type, Set<GuUse> uses, GuRaise raise,
                       @Nullable GuTarget target, GuAmplify amplify, boolean deniesVital) {}

    /** 设计表的一族：同族的蛊共享整行标签。 */
    private static void family(List<Row> rows, GuPath path, GuType type, Set<GuUse> uses, GuRaise raise,
                               @Nullable GuTarget target, GuAmplify amplify, boolean deniesVital,
                               List<DeferredItem<Item>> items) {
        for (DeferredItem<Item> item : items) {
            rows.add(new Row(item, path, type, uses, raise, target, amplify, deniesVital));
        }
    }

    //region the table, family by family [逐族的表]
    private static List<Row> table() {
        List<Row> rows = new ArrayList<>();
        Set<GuUse> active = EnumSet.of(GuUse.ACTIVE);
        Set<GuUse> passive = EnumSet.of(GuUse.PASSIVE);
        Set<GuUse> infuse = EnumSet.of(GuUse.INFUSE);
        Set<GuUse> once = EnumSet.of(GuUse.ACTIVE, GuUse.CONSUMABLE);
        GuTarget body = GuTarget.SELF_BODY;

        // 攻伐类：月刃
        family(rows, GuPath.MOON, GuType.MOON_BLADE, active, GuRaise.DAILY_HIGH, GuTarget.SINGLE, GuAmplify.ATTACK,
                false, List.of(ModItems.MOONLIGHT_GU_1, ModItems.MOONGLOW_GU_2));
        family(rows, GuPath.BLOOD, GuType.MOON_BLADE, active, GuRaise.DAILY_HIGH, GuTarget.SINGLE, GuAmplify.ATTACK,
                false, List.of(ModItems.BLOOD_MOON_GU_3));
        // 防御类：临时换皮、护盾
        family(rows, GuPath.EARTH, GuType.SKIN_HARDENING, active, GuRaise.DAILY_MID, body, GuAmplify.DURATION, false,
                List.of(ModItems.JADE_SKIN_GU_1, ModItems.WHITE_JADE_GU_2));
        family(rows, GuPath.WATER, GuType.SHIELD, active, GuRaise.DAILY_MID, body, GuAmplify.SHIELD, false,
                List.of(ModItems.HEAVENLY_MUGWORT_GU_3));
        // 移动类：冲撞
        family(rows, GuPath.STRENGTH, GuType.CRASH, active, GuRaise.DAILY_MID, body, GuAmplify.DURATION, false,
                List.of(ModItems.HORIZONTAL_CRASH_GU_3, ModItems.VERTICAL_CRASH_GU_3, ModItems.CHARGING_CRASH_GU_4,
                        ModItems.CHARGING_CRASH_GU_5));
        // 恢复类：时间回溯、地形恢复、自力更生、回血
        family(rows, GuPath.TIME, GuType.TIME_REWIND, active, GuRaise.NO_NEED_DAILY, GuTarget.SELF, GuAmplify.NONE,
                false, List.of(ModItems.MAN_AS_BEFORE_GU_5));
        family(rows, GuPath.TIME, GuType.TERRAIN, active, GuRaise.NO_NEED_DAILY, GuTarget.TERRAIN, GuAmplify.NONE,
                false, List.of(ModItems.MOUNTAIN_AS_BEFORE_GU_5, ModItems.RIVER_AS_BEFORE_GU_5));
        family(rows, GuPath.STRENGTH, GuType.SELF_RELIANCE, passive, GuRaise.DAILY_MID, body, GuAmplify.NONE, false,
                List.of(ModItems.SELF_RELIANCE_GU_2, ModItems.SELF_RELIANCE_GU_3, ModItems.SELF_RELIANCE_GU_4));
        family(rows, GuPath.WOOD, GuType.HEAL, once, GuRaise.SINGLE_USE, body, GuAmplify.DURATION, true,
                List.of(ModItems.VITALITY_LEAF_GU_1));
        // 效果类
        family(rows, GuPath.STRENGTH, GuType.TEMPORARY_BEAST_STRENGTH, active, GuRaise.DAILY_MID, body,
                GuAmplify.DURATION, false,
                List.of(ModItems.FLOWER_BOAR_GU_1, ModItems.BRUTE_FORCE_LONGHORN_BEETLE_GU_1));
        family(rows, GuPath.STRENGTH, GuType.TEMPORARY_STRENGTH, active, GuRaise.DAILY_MID, body, GuAmplify.DURATION,
                false, List.of(ModItems.BIG_STRENGTH_GU_2));
        family(rows, GuPath.STRENGTH, GuType.CRIT_BOOST, active, GuRaise.DAILY_MID, body, GuAmplify.DURATION, false,
                List.of(ModItems.ALL_OUT_EFFORT_GU_3, ModItems.ALL_OUT_EFFORT_GU_4, ModItems.ALL_OUT_EFFORT_GU_5));
        family(rows, GuPath.STRENGTH, GuType.CHARGED_PUNCH, active, GuRaise.DAILY_MID, body, GuAmplify.DURATION,
                false, List.of(ModItems.STORE_STRENGTH_GU_3, ModItems.HABITUAL_STRENGTH_GU_4));
        family(rows, GuPath.QI, GuType.RANGED_PUNCH, active, GuRaise.DAILY_MID, body, GuAmplify.DURATION, false,
                List.of(ModItems.STRENGTH_QI_GU_3));
        family(rows, GuPath.LIGHT, GuType.LIGHT, active, GuRaise.DAILY_MID, body, GuAmplify.DURATION, false,
                List.of(ModItems.LITTLE_LIGHT_GU_1));
        family(rows, GuPath.TIME, GuType.TIME_ACCELERATION, once, GuRaise.SINGLE_USE, body, GuAmplify.DURATION, true,
                List.of(ModItems.SECOND_WATCH_GU_4, ModItems.THIRD_WATCH_GU_5));
        family(rows, GuPath.WISDOM, GuType.THOUGHT_GENERATION, once, GuRaise.SINGLE_USE, GuTarget.SELF_MIND,
                GuAmplify.DURATION, true, List.of(ModItems.CASUAL_GU_1, ModItems.CASUAL_GU_2,
                        ModItems.MALICIOUS_THOUGHT_GU_2, ModItems.MALICIOUS_THOUGHT_GU_3,
                        ModItems.MALICIOUS_THOUGHT_GU_4, ModItems.MALICIOUS_THOUGHT_GU_5));
        family(rows, GuPath.FOOD, GuType.ESSENCE_REFINE, active, GuRaise.DAILY_MID, GuTarget.SELF_APERTURE,
                GuAmplify.NONE, false, List.of(ModItems.LIQUOR_WORM_1, ModItems.FOUR_FLAVORS_LIQUOR_WORM_2,
                        ModItems.SEVEN_FRAGRANCES_LIQUOR_WORM_3, ModItems.NINE_EYES_LIQUOR_WORM_4));
        family(rows, GuPath.STRENGTH, GuType.HARDSHIP_STRENGTH, passive, GuRaise.DAILY_MID, body, GuAmplify.NONE,
                false, List.of(ModItems.HARDSHIP_STRENGTH_GU_4));
        family(rows, GuPath.TRANSFORMATION, GuType.TEMPORARY_ZOMBIE, active, GuRaise.DAILY_LOW, body, GuAmplify.NONE,
                false, List.of(ModItems.ROAMING_ZOMBIE_GU_2, ModItems.HAIRY_ZOMBIE_GU_3, ModItems.HOPPING_ZOMBIE_GU_4,
                        ModItems.HEAVENLY_DEMON_ZOMBIE_GU_5, ModItems.NIGHTMARE_ZOMBIE_GU_5,
                        ModItems.ASURA_ZOMBIE_GU_5, ModItems.EARTH_CHIEF_ZOMBIE_GU_5, ModItems.PLAGUE_ZOMBIE_GU_5,
                        ModItems.BLOOD_WIGHT_GU_5));
        // 增幅类
        family(rows, GuPath.RULE, GuType.AMPLIFY, active, GuRaise.DAILY_MID, GuTarget.GU, GuAmplify.NONE, false,
                List.of(ModItems.AMPLIFY_EFFECT_GU_2, ModItems.AMPLIFY_EFFECT_GU_3, ModItems.AMPLIFY_EFFECT_GU_4,
                        ModItems.AMPLIFY_EFFECT_GU_5));
        // 道痕蚀刻类：金道皮、筋、骨，力道兽力与人力
        family(rows, GuPath.METAL, GuType.SKIN_ENHANCEMENT, infuse, GuRaise.BY_USAGE, body, GuAmplify.NONE, true,
                List.of(ModItems.BRONZE_SKIN_GU_1, ModItems.BRONZE_SKIN_GU_2, ModItems.BRONZE_SKIN_GU_3,
                        ModItems.ANCIENT_BRONZE_SKIN_GU_4, ModItems.IRON_SKIN_GU_1, ModItems.IRON_SKIN_GU_2,
                        ModItems.IRON_SKIN_GU_3, ModItems.ESSENCE_IRON_SKIN_GU_4));
        family(rows, GuPath.METAL, GuType.TENDON_ENHANCEMENT, infuse, GuRaise.BY_USAGE, body, GuAmplify.NONE, true,
                List.of(ModItems.STEEL_TENDON_GU_3, ModItems.STEEL_TENDON_GU_4));
        family(rows, GuPath.METAL, GuType.BONE_ENHANCEMENT, infuse, GuRaise.BY_USAGE, body, GuAmplify.NONE, true,
                List.of(ModItems.IRON_BONE_GU_3, ModItems.IRON_BONE_GU_4));
        family(rows, GuPath.STRENGTH, GuType.BEAST_STRENGTH, infuse, GuRaise.BY_USAGE, body, GuAmplify.NONE, true,
                List.of(ModItems.WHITE_BOAR_GU_1, ModItems.BLACK_BOAR_GU_1, ModItems.BEAR_STRENGTH_GU_1,
                        ModItems.TIGER_STRENGTH_GU_2, ModItems.STONE_TURTLE_STRENGTH_GU_3,
                        ModItems.GALLOPING_HORSE_STRENGTH_GU_3, ModItems.GREEN_BULL_LABOR_GU_3,
                        ModItems.BROWN_BEAR_INNATE_STRENGTH_GU_3));
        family(rows, GuPath.STRENGTH, GuType.HUMAN_STRENGTH, infuse, GuRaise.BY_USAGE, body, GuAmplify.NONE, true,
                List.of(ModItems.JIN_STRENGTH_GU_1, ModItems.TENS_JIN_STRENGTH_GU_2, ModItems.JUN_STRENGTH_GU_3,
                        ModItems.TENS_JUN_STRENGTH_GU_4, ModItems.HUNDREDS_JUN_STRENGTH_GU_5));
        // 资源类：作用对象 N/A
        family(rows, GuPath.SPACE, GuType.STORAGE, active, GuRaise.NO_NEED, NO_TARGET, GuAmplify.NONE, true,
                List.of(ModItems.PRIMEVAL_ELDER_GU_1, ModItems.PRIMEVAL_ELDER_GU_2, ModItems.PRIMEVAL_ELDER_GU_3,
                        ModItems.PRIMEVAL_ELDER_GU_4, ModItems.PRIMEVAL_ELDER_GU_5));
        family(rows, GuPath.WOOD, GuType.PRODUCE, passive, GuRaise.NO_NEED, NO_TARGET, GuAmplify.NONE, false,
                List.of(ModItems.HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3,
                        ModItems.HEAVENLY_ESSENCE_TREASURE_MONARCH_LOTUS_GU_4,
                        ModItems.HEAVENLY_ESSENCE_TREASURE_KING_LOTUS_GU_5));
        family(rows, GuPath.WOOD, GuType.PRODUCE, EnumSet.of(GuUse.ACTIVE, GuUse.PASSIVE), GuRaise.NO_NEED, NO_TARGET,
                GuAmplify.NONE, false, List.of(ModItems.NINE_LEAF_VITALITY_GRASS_3));
        // 其他形态：一次性
        family(rows, GuPath.HUMAN, GuType.HOPE, once, GuRaise.SINGLE_USE, GuTarget.SELF_APERTURE, GuAmplify.NONE, true,
                List.of(ModItems.HOPE_GU));
        family(rows, GuPath.HUMAN, GuType.SECOND_APERTURE, once, GuRaise.SINGLE_USE, GuTarget.SELF_APERTURE,
                GuAmplify.NONE, true, List.of(ModItems.SECOND_APERTURE_GU_1, ModItems.SECOND_APERTURE_GU_2,
                        ModItems.SECOND_APERTURE_GU_3, ModItems.SECOND_APERTURE_GU_4, ModItems.SECOND_APERTURE_GU_5));
        family(rows, GuPath.HEAVEN, GuType.LIFESPAN, once, GuRaise.SINGLE_USE, body, GuAmplify.NONE, true,
                List.of(ModItems.LIFESPAN_GU, ModItems.TENS_LIFESPAN_GU, ModItems.HUNDREDS_LIFESPAN_GU,
                        ModItems.THOUSANDS_LIFESPAN_GU));
        family(rows, GuPath.HEAVEN, GuType.RELICS, once, GuRaise.SINGLE_USE, GuTarget.SELF_APERTURE, GuAmplify.NONE,
                true, List.of(ModItems.COPPER_RELICS_GU, ModItems.STEEL_RELICS_GU, ModItems.SILVER_RELICS_GU,
                        ModItems.GOLD_RELICS_GU, ModItems.CRYSTAL_RELICS_GU));
        family(rows, GuPath.SOUL, GuType.GUTS, once, GuRaise.SINGLE_USE, GuTarget.SELF_SOUL, GuAmplify.NONE, true,
                List.of(ModItems.GUTS_GU_1));
        family(rows, GuPath.EARTH, GuType.STONE_APERTURE, once, GuRaise.SINGLE_USE, GuTarget.SELF_APERTURE,
                GuAmplify.NONE, true, List.of(ModItems.STONE_APERTURE_GU_3, ModItems.STONE_APERTURE_GU_4,
                        ModItems.STONE_APERTURE_GU_5));
        return rows;
    }
    //endregion

    private static GuRow row(Item item) { return ((GuRow.Holder) item).getRow(); }

    @GameTest(template = "empty9x9x9")
    public static void theTableCoversEveryRegisteredGuOnce(GameTestHelper helper) {
        List<Row> rows = table();
        Set<Item> inTable = new HashSet<>();
        for (Row row : rows) {
            assertTrue(inTable.add(row.item().get()), () -> row.item().getId() + " is in the table twice");
        }

        Set<Item> registered = new HashSet<>();
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (entry.get() instanceof GuRow.Holder) registered.add(entry.get());
        }
        for (Item item : registered) assertTrue(inTable.contains(item), () -> item + " is missing from the table");
        for (Row row : rows) {
            assertTrue(row.item().get() instanceof MortalGuItem, () -> row.item().getId() + " is not a mortal Gu");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void everyGuCarriesItsDesignTableTags(GameTestHelper helper) {
        for (Row row : table()) {
            GuTagSet tags = row(row.item().get()).getTags();
            String id = row.item().getId().toString();
            assertEquals(row.path(), tags.path(), id + " path");
            assertEquals(row.type(), tags.type(), id + " sub-form");
            assertEquals(row.uses(), tags.uses(), id + " uses");
            assertEquals(row.raise(), tags.raise(), id + " raise");
            assertEquals(row.target(), tags.target(), id + " target");
            assertEquals(row.amplify(), tags.amplify(), id + " amplify mark");
            assertEquals(row.deniesVital(), tags.deniesVital(), id + " vital deny");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theDurationBonusSitsOnExactlyTheSixListedSubForms(GameTestHelper helper) {
        Set<GuType> listed = Set.of(GuType.CRASH, GuType.TEMPORARY_BEAST_STRENGTH, GuType.TEMPORARY_STRENGTH,
                GuType.CRIT_BOOST, GuType.SELF_RELIANCE, GuType.HARDSHIP_STRENGTH);
        int carriers = 0;
        for (Row row : table()) {
            GuTagSet tags = row(row.item().get()).getTags();
            boolean expected = listed.contains(row.type());
            assertEquals(expected, tags.bonusDuration(), row.item().getId() + " duration bonus");
            assertEquals(expected, tags.getTagPaths().contains(GuTagSet.BONUS_DURATION_PATH),
                    row.item().getId() + " bonus/duration tag");
            if (expected) carriers++;
        }
        assertEquals(14, carriers, "the duration bonus sits on other than 14 Gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theRowsDeriveWhatTheTableImplies(GameTestHelper helper) {
        for (Row row : table()) {
            MortalGuItem gu = (MortalGuItem) row.item().get();
            GuRow declared = gu.getRow();
            String id = row.item().getId().toString();
            assertEquals(row.path(), gu.getPath(), id + " path on the host");
            assertEquals(row.type().getCategory() == GuCategory.CARVING_MARKS, declared.has(GuUse.INFUSE),
                    id + " a carving Gu infuses and no other does");
            boolean passiveOnly = row.uses().equals(EnumSet.of(GuUse.PASSIVE));
            assertEquals(passiveOnly, declared.isPassiveOnly(), id + " passive only");
            assertEquals(!passiveOnly || row.type() != GuType.PRODUCE, declared.recordsCooldown(),
                    id + " only the stacking lotus records no cooldown");
            assertEquals(row.raise() != GuRaise.SINGLE_USE, CastFlow.needsRefining(declared.getRaise()),
                    id + " a one-shot Gu needs no refining");
            if (row.raise() == GuRaise.SINGLE_USE) {
                assertEquals(0L, declared.getRefineEssence(), id + " a one-shot Gu is not refined");
                assertEquals(0L, CastFlow.getUseEssence(declared), id + " a one-shot Gu costs no essence");
                assertTrue(CastFlow.isReady(new ItemStack(gu)), id + " a one-shot Gu is ready as it is");
            }
            assertEquals(row.raise().eats(), declared.getFood() != null, id + " eats exactly when its raise feeds");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void everyTagValueIsCarriedBySomeGu(GameTestHelper helper) {
        Set<GuPath> paths = EnumSet.noneOf(GuPath.class);
        Set<Object> values = new HashSet<>();
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof GuRow.Holder holder)) continue;

            GuTagSet tags = holder.getRow().getTags();
            paths.add(tags.path());
            values.add(tags.type());
            values.addAll(tags.uses());
            values.add(tags.raise());
            if (tags.target() != null) values.add(tags.target());
            values.add(tags.amplify());
        }
        List<Object> all = new ArrayList<>();
        all.addAll(List.of(GuType.values()));
        all.addAll(List.of(GuUse.values()));
        all.addAll(List.of(GuRaise.values()));
        all.addAll(List.of(GuTarget.values()));
        all.addAll(List.of(GuAmplify.values()));
        for (Object tag : all) assertTrue(values.contains(tag), () -> "no Gu carries " + tag);

        Set<GuPath> tablePaths = EnumSet.noneOf(GuPath.class);
        for (Row row : table()) tablePaths.add(row.path());
        assertEquals(tablePaths, paths, "the registered Gu span other paths than the table");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void generatedItemTagsHoldExactlyTheDerivedMembers(GameTestHelper helper) {
        Set<String> everyPath = everyGuTagPath();
        Map<String, Integer> members = new LinkedHashMap<>();
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof GuRow.Holder holder)) continue;

            ItemStack stack = new ItemStack(entry.get());
            List<String> derived = holder.getRow().getTags().getTagPaths();
            for (String path : everyPath) {
                boolean expected = derived.stream().anyMatch(leaf -> leaf.equals(path) || leaf.startsWith(path + "/"));
                boolean actual = stack.is(GuTagSet.createTagKey(path));
                assertEquals(expected, actual, entry.getId() + " in #" + path + " disagrees with its derived tags");
                if (actual) members.merge(path, 1, Integer::sum);
            }
        }
        for (String path : everyPath) {
            if (path.startsWith("path/")) continue;

            assertNotNull(members.get(path), () -> "#" + path + " has no member");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theParentTagsReferenceTheirChildren(GameTestHelper helper) {
        Map<String, List<String>> parents = GuTagSet.getParentTags();
        assertEquals(List.of(GuType.MOON_BLADE.getTagPath()), parents.get(GuCategory.ATTACK.getTagPath()),
                "type/attack holds the moon blade");
        assertEquals(List.of(GuRaise.NO_NEED_DAILY.getTagPath()), parents.get(GuRaise.NO_NEED.getTagPath()),
                "raise/no_need holds the daily-capped raise");
        assertEquals(List.of(GuTarget.SELF_BODY.getTagPath(), GuTarget.SELF_APERTURE.getTagPath(),
                        GuTarget.SELF_MIND.getTagPath(), GuTarget.SELF_SOUL.getTagPath()),
                parents.get(GuTarget.SELF.getTagPath()), "target/self holds the four self targets");
        ItemStack man = new ItemStack(ModItems.MAN_AS_BEFORE_GU_5.get());
        assertTrue(man.is(GuTagSet.createTagKey("raise/no_need")), "a daily-capped Gu is under raise/no_need");
        assertTrue(man.is(GuTagSet.createTagKey("target/self")), "the man rewind targets the self itself");
        ItemStack boar = new ItemStack(ModItems.FLOWER_BOAR_GU_1.get());
        assertTrue(boar.is(GuTagSet.createTagKey("type/effect")), "a sub-form Gu is under its category");
        assertTrue(boar.is(GuTagSet.createTagKey("raise/daily")), "a daily Gu is under raise/daily");
        assertTrue(boar.is(GuTagSet.createTagKey("target/self")), "a body target is under target/self");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aNonGuItemIsInNoGuTag(GameTestHelper helper) {
        Set<String> everyPath = everyGuTagPath();
        List<Item> others = new ArrayList<>(List.of(Items.STONE, Items.IRON_INGOT, Items.COPPER_INGOT));
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof GuRow.Holder)) others.add(entry.get());
        }
        assertTrue(others.size() > 3, "the registry holds no item that is not a mortal Gu");
        for (Item item : others) {
            ItemStack stack = new ItemStack(item);
            for (String path : everyPath) {
                TagKey<Item> key = GuTagSet.createTagKey(path);
                assertTrue(!stack.is(key), () -> item + " is in the Gu tag #" + key.location());
            }
        }
        helper.succeed();
    }

    /**
     * 蛊标签文件的全部路径：每个流派、每个下属形态与分类、用蛊、养蛊、作用对象、功倍标记各一个，加父标签、时长加成与禁
     * 作本命。
     */
    private static Set<String> everyGuTagPath() {
        Set<String> paths = new LinkedHashSet<>();
        for (GuPath path : GuPath.values()) paths.add(GuTagSet.getPathTagPath(path));
        for (GuType type : GuType.values()) paths.add(type.getTagPath());
        for (GuCategory category : GuCategory.values()) paths.add(category.getTagPath());
        for (GuUse use : GuUse.values()) paths.add(use.getTagPath());
        for (GuRaise raise : GuRaise.values()) paths.add(raise.getTagPath());
        for (GuTarget target : GuTarget.values()) paths.add(target.getTagPath());
        for (GuAmplify amplify : GuAmplify.values()) {
            if (amplify.isMarked()) paths.add(amplify.getTagPath());
        }
        paths.addAll(GuTagSet.getParentTags().keySet());
        paths.add(GuTagSet.BONUS_DURATION_PATH);
        paths.add(GuTagSet.VITAL_DENY_PATH);
        return paths;
    }
}
