package net.alex.guzhenren.item.gu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.item.gu.engine.cast.CastFlow;
import net.alex.guzhenren.item.gu.engine.cast.ChannelFlow;
import net.alex.guzhenren.item.gu.form.EffectNumbers;
import net.alex.guzhenren.item.gu.form.InputProfile;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.tag.GuCategory;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.alex.guzhenren.item.gu.tag.MortalRank;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 凡蛊数值对设计表《蛊虫一览》逐只核对已注册的凡蛊，表项一律从设计表抄，不从实现算。
 * <ul>
 *   <li>时长：形态具名数值 {@code duration_ticks}（无则为 0）；阶梯形态（冲撞、四种限时增益、两种拳）为
 *       15 ×（转数 + 1）秒，防御两形态为 30 ×（转数 + 1）秒，其余按字面值。</li>
 *   <li>冷却：下属形态共用的「玩家 × 形态」冷却（{@code GuRow.getCooldownTicks}，只被动且叠加或各自结算的天元宝莲不记）：
 *       月刃 0.5 秒；护盾与临时换皮 30 ×（R + 1）秒；冲撞与限时增益 15 ×（R + 1）秒；自力更生、苦力 60 秒；时间回溯、
 *       地形恢复、精炼、发光、临时僵尸、增幅、存储、九叶 1 秒；回血、时间加速、念头、道痕蚀刻类与其他形态无冷却；一次性
 *       蛊另有 0.5 秒输入防抖（不是冷却），按住炼化完成的 0.5 秒防抖只挂在原版冷却上。</li>
 *   <li>真元：单次催动（{@code CastFlow.getUseEssence}）按天计高 / 中 / 低频 10 / 40 / 80 × 8^(R−1)，每日限次
 *       100 × 8^(R−1)，九叶生机草催生一片按一转低频单次 80，其余 0；炼化 800 × 8^(R−1)，一次性蛊 0；按用计一轮
 *       1,600 × 10^(R−1)、4R + 4 份。</li>
 *   <li>饱食度按养蛊方式；元老蛊容量 1,000 / 1 万 / 10 万 / 1,000 万 / 1 亿。表覆盖每只已注册凡蛊，表项都是已注册凡蛊，
 *       不钉总数。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuNumbersGameTests {

    private static final String DURATION = "duration_ticks";
    private static final int SHORT_COOLDOWN = Ticks.SECOND;
    private static final int MOON_BLADE_COOLDOWN = Ticks.HALF_SECOND;
    private static final int SELF_TRIGGERED_COOLDOWN = 60 * Ticks.SECOND;
    private static final int[] DAYS = {2, 5, 9, 14, 20};

    private GuNumbersGameTests() {}

    private static int seconds(int seconds) { return seconds * Ticks.SECOND; }

    private static void put(Map<Item, Integer> map, int value, List<DeferredItem<Item>> items) {
        for (DeferredItem<Item> item : items) {
            assertTrue(map.put(item.get(), value) == null, () -> item.getId() + " is listed twice");
        }
    }

    private static List<Item> allGu() {
        List<Item> all = new ArrayList<>();
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (entry.get() instanceof GuRow.Holder) all.add(entry.get());
        }
        return all;
    }

    private static GuRow row(Item item) { return ((GuRow.Holder) item).getRow(); }

    private static GuRow row(DeferredItem<Item> item) { return row(item.get()); }

    private static int rankNumber(GuRow row) { return MortalRank.getNumber(row.getRank()); }

    /** 表里每一项都是已注册的凡蛊：表里多出一只没注册的或不是蛊的物品即败。 */
    private static void requireRegisteredGu(Map<Item, Integer> table, String name) {
        Set<Item> registered = new HashSet<>(allGu());
        for (Item item : table.keySet()) {
            assertTrue(registered.contains(item), () -> item + " in the " + name + " table is no registered mortal Gu");
        }
    }

    private static int durationTicks(GuRow row) {
        EffectNumbers numbers = row.getForm().getNumbers(row.getRank());
        return numbers.has(DURATION) ? (int) numbers.get(DURATION) : 0;
    }

    /** 实际记下的冷却：只被动且不只启动最高一只的行不读不记。 */
    private static int cooldownTicks(GuRow row) { return row.recordsCooldown() ? row.getCooldownTicks() : 0; }

    private static long grow(long rankOne, long factor, GuRow row) {
        long value = rankOne;
        for (int i = 1; i < rankNumber(row); i++) value *= factor;
        return value;
    }

    //region durations [时长]
    private static Map<Item, Integer> durations() {
        Map<Item, Integer> map = new HashMap<>();
        put(map, seconds(30), List.of(ModItems.FLOWER_BOAR_GU_1, ModItems.BRUTE_FORCE_LONGHORN_BEETLE_GU_1));
        put(map, seconds(45), List.of(ModItems.BIG_STRENGTH_GU_2));
        put(map, seconds(60), List.of(ModItems.HORIZONTAL_CRASH_GU_3, ModItems.VERTICAL_CRASH_GU_3,
                ModItems.STRENGTH_QI_GU_3, ModItems.STORE_STRENGTH_GU_3, ModItems.ALL_OUT_EFFORT_GU_3));
        put(map, seconds(75), List.of(ModItems.ALL_OUT_EFFORT_GU_4, ModItems.HABITUAL_STRENGTH_GU_4,
                ModItems.CHARGING_CRASH_GU_4));
        put(map, seconds(90), List.of(ModItems.ALL_OUT_EFFORT_GU_5, ModItems.CHARGING_CRASH_GU_5));
        put(map, seconds(120), List.of(ModItems.HEAVENLY_MUGWORT_GU_3, ModItems.LITTLE_LIGHT_GU_1));
        put(map, seconds(60), List.of(ModItems.JADE_SKIN_GU_1));
        put(map, seconds(90), List.of(ModItems.WHITE_JADE_GU_2));
        put(map, seconds(15), List.of(ModItems.SELF_RELIANCE_GU_2));
        put(map, seconds(20), List.of(ModItems.SELF_RELIANCE_GU_3));
        put(map, seconds(25), List.of(ModItems.SELF_RELIANCE_GU_4, ModItems.HARDSHIP_STRENGTH_GU_4));
        put(map, 2 * Ticks.MINUTE, List.of(ModItems.ROAMING_ZOMBIE_GU_2));
        put(map, 4 * Ticks.MINUTE, List.of(ModItems.HAIRY_ZOMBIE_GU_3));
        put(map, 6 * Ticks.MINUTE, List.of(ModItems.HOPPING_ZOMBIE_GU_4));
        put(map, 8 * Ticks.MINUTE, List.of(ModItems.HEAVENLY_DEMON_ZOMBIE_GU_5, ModItems.NIGHTMARE_ZOMBIE_GU_5,
                ModItems.ASURA_ZOMBIE_GU_5, ModItems.EARTH_CHIEF_ZOMBIE_GU_5, ModItems.PLAGUE_ZOMBIE_GU_5,
                ModItems.BLOOD_WIGHT_GU_5));
        put(map, Ticks.DAY, List.of(ModItems.LIQUOR_WORM_1, ModItems.FOUR_FLAVORS_LIQUOR_WORM_2,
                ModItems.SEVEN_FRAGRANCES_LIQUOR_WORM_3, ModItems.NINE_EYES_LIQUOR_WORM_4));
        put(map, 5 * Ticks.MINUTE, List.of(ModItems.SECOND_WATCH_GU_4, ModItems.THIRD_WATCH_GU_5));
        put(map, seconds(10), List.of(ModItems.CASUAL_GU_1, ModItems.CASUAL_GU_2, ModItems.MALICIOUS_THOUGHT_GU_2,
                ModItems.MALICIOUS_THOUGHT_GU_3, ModItems.MALICIOUS_THOUGHT_GU_4, ModItems.MALICIOUS_THOUGHT_GU_5));
        put(map, seconds(32), List.of(ModItems.VITALITY_LEAF_GU_1));
        return map;
    }

    @GameTest(template = "empty9x9x9")
    public static void everyGuHasTheDurationTheSpecGives(GameTestHelper helper) {
        Map<Item, Integer> expected = durations();
        requireRegisteredGu(expected, "duration");
        for (Item gu : allGu()) {
            int want = expected.getOrDefault(gu, 0);
            assertEquals(want, durationTicks(row(gu)), gu.toString());
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theLadderFormsLastTheirStepTimesTheRankPlusOne(GameTestHelper helper) {
        Map<GuType, Integer> steps = Map.of(GuType.CRASH, 15, GuType.TEMPORARY_BEAST_STRENGTH, 15,
                GuType.TEMPORARY_STRENGTH, 15, GuType.CRIT_BOOST, 15, GuType.CHARGED_PUNCH, 15,
                GuType.RANGED_PUNCH, 15, GuType.SHIELD, 30, GuType.SKIN_HARDENING, 30);
        int checked = 0;
        for (Item gu : allGu()) {
            GuRow row = row(gu);
            Integer step = steps.get(row.getType());
            if (step == null) continue;

            checked++;
            assertEquals((long) step * (rankNumber(row) + 1) * Ticks.SECOND, durationTicks(row),
                    gu + " lasts " + step + " × (R + 1) seconds");
        }
        assertEquals(16, checked, "the ladder forms span 16 registered Gu");
        helper.succeed();
    }
    //endregion

    //region cooldowns [冷却]
    private static Map<Item, Integer> cooldowns() {
        Map<Item, Integer> map = new HashMap<>();
        put(map, MOON_BLADE_COOLDOWN, List.of(ModItems.MOONLIGHT_GU_1, ModItems.MOONGLOW_GU_2,
                ModItems.BLOOD_MOON_GU_3));
        put(map, seconds(30), List.of(ModItems.FLOWER_BOAR_GU_1, ModItems.BRUTE_FORCE_LONGHORN_BEETLE_GU_1));
        put(map, seconds(45), List.of(ModItems.BIG_STRENGTH_GU_2));
        put(map, seconds(60), List.of(ModItems.ALL_OUT_EFFORT_GU_3, ModItems.STORE_STRENGTH_GU_3,
                ModItems.STRENGTH_QI_GU_3, ModItems.HORIZONTAL_CRASH_GU_3, ModItems.VERTICAL_CRASH_GU_3,
                ModItems.JADE_SKIN_GU_1));
        put(map, seconds(75), List.of(ModItems.ALL_OUT_EFFORT_GU_4, ModItems.HABITUAL_STRENGTH_GU_4,
                ModItems.CHARGING_CRASH_GU_4));
        put(map, seconds(90), List.of(ModItems.ALL_OUT_EFFORT_GU_5, ModItems.CHARGING_CRASH_GU_5,
                ModItems.WHITE_JADE_GU_2));
        put(map, seconds(120), List.of(ModItems.HEAVENLY_MUGWORT_GU_3));
        put(map, SELF_TRIGGERED_COOLDOWN, List.of(ModItems.SELF_RELIANCE_GU_2, ModItems.SELF_RELIANCE_GU_3,
                ModItems.SELF_RELIANCE_GU_4, ModItems.HARDSHIP_STRENGTH_GU_4));
        put(map, SHORT_COOLDOWN, List.of(ModItems.AMPLIFY_EFFECT_GU_2, ModItems.AMPLIFY_EFFECT_GU_3,
                ModItems.AMPLIFY_EFFECT_GU_4, ModItems.AMPLIFY_EFFECT_GU_5, ModItems.LITTLE_LIGHT_GU_1,
                ModItems.PRIMEVAL_ELDER_GU_1, ModItems.PRIMEVAL_ELDER_GU_2, ModItems.PRIMEVAL_ELDER_GU_3,
                ModItems.PRIMEVAL_ELDER_GU_4, ModItems.PRIMEVAL_ELDER_GU_5, ModItems.NINE_LEAF_VITALITY_GRASS_3,
                ModItems.LIQUOR_WORM_1, ModItems.FOUR_FLAVORS_LIQUOR_WORM_2, ModItems.SEVEN_FRAGRANCES_LIQUOR_WORM_3,
                ModItems.NINE_EYES_LIQUOR_WORM_4, ModItems.ROAMING_ZOMBIE_GU_2, ModItems.HAIRY_ZOMBIE_GU_3,
                ModItems.HOPPING_ZOMBIE_GU_4, ModItems.HEAVENLY_DEMON_ZOMBIE_GU_5, ModItems.NIGHTMARE_ZOMBIE_GU_5,
                ModItems.ASURA_ZOMBIE_GU_5, ModItems.EARTH_CHIEF_ZOMBIE_GU_5, ModItems.PLAGUE_ZOMBIE_GU_5,
                ModItems.BLOOD_WIGHT_GU_5, ModItems.MAN_AS_BEFORE_GU_5, ModItems.MOUNTAIN_AS_BEFORE_GU_5,
                ModItems.RIVER_AS_BEFORE_GU_5));
        put(map, 0, List.of(ModItems.LIFESPAN_GU, ModItems.TENS_LIFESPAN_GU,
                ModItems.HUNDREDS_LIFESPAN_GU, ModItems.THOUSANDS_LIFESPAN_GU, ModItems.COPPER_RELICS_GU,
                ModItems.STEEL_RELICS_GU, ModItems.SILVER_RELICS_GU, ModItems.GOLD_RELICS_GU,
                ModItems.CRYSTAL_RELICS_GU, ModItems.SECOND_WATCH_GU_4, ModItems.THIRD_WATCH_GU_5,
                ModItems.CASUAL_GU_1, ModItems.CASUAL_GU_2, ModItems.MALICIOUS_THOUGHT_GU_2,
                ModItems.MALICIOUS_THOUGHT_GU_3, ModItems.MALICIOUS_THOUGHT_GU_4, ModItems.MALICIOUS_THOUGHT_GU_5,
                ModItems.HOPE_GU, ModItems.SECOND_APERTURE_GU_1, ModItems.SECOND_APERTURE_GU_2,
                ModItems.SECOND_APERTURE_GU_3, ModItems.SECOND_APERTURE_GU_4, ModItems.SECOND_APERTURE_GU_5,
                ModItems.STONE_APERTURE_GU_3, ModItems.STONE_APERTURE_GU_4, ModItems.STONE_APERTURE_GU_5,
                ModItems.GUTS_GU_1, ModItems.VITALITY_LEAF_GU_1));
        put(map, 0, List.of(ModItems.BRONZE_SKIN_GU_1, ModItems.BRONZE_SKIN_GU_2, ModItems.BRONZE_SKIN_GU_3,
                ModItems.ANCIENT_BRONZE_SKIN_GU_4, ModItems.IRON_SKIN_GU_1, ModItems.IRON_SKIN_GU_2,
                ModItems.IRON_SKIN_GU_3, ModItems.ESSENCE_IRON_SKIN_GU_4, ModItems.STEEL_TENDON_GU_3,
                ModItems.STEEL_TENDON_GU_4, ModItems.IRON_BONE_GU_3, ModItems.IRON_BONE_GU_4,
                ModItems.WHITE_BOAR_GU_1, ModItems.BLACK_BOAR_GU_1, ModItems.BEAR_STRENGTH_GU_1,
                ModItems.TIGER_STRENGTH_GU_2, ModItems.STONE_TURTLE_STRENGTH_GU_3,
                ModItems.GALLOPING_HORSE_STRENGTH_GU_3, ModItems.GREEN_BULL_LABOR_GU_3,
                ModItems.BROWN_BEAR_INNATE_STRENGTH_GU_3, ModItems.JIN_STRENGTH_GU_1, ModItems.TENS_JIN_STRENGTH_GU_2,
                ModItems.JUN_STRENGTH_GU_3, ModItems.TENS_JUN_STRENGTH_GU_4, ModItems.HUNDREDS_JUN_STRENGTH_GU_5,
                ModItems.HEAVENLY_ESSENCE_TREASURE_LOTUS_GU_3, ModItems.HEAVENLY_ESSENCE_TREASURE_MONARCH_LOTUS_GU_4,
                ModItems.HEAVENLY_ESSENCE_TREASURE_KING_LOTUS_GU_5));
        return map;
    }

    @GameTest(template = "empty9x9x9")
    public static void everyGuHasTheCooldownTheSpecGives(GameTestHelper helper) {
        Map<Item, Integer> expected = cooldowns();
        requireRegisteredGu(expected, "cooldown");
        for (Item gu : allGu()) {
            assertTrue(expected.containsKey(gu), () -> gu + " is not in the cooldown table");
            int want = expected.get(gu);
            assertEquals(want, cooldownTicks(row(gu)), gu.toString());
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aOneShotGuDebouncesHalfASecondAndNothingElseDebounces(GameTestHelper helper) {
        for (Item gu : allGu()) {
            GuRow row = row(gu);
            boolean once = row.has(GuUse.CONSUMABLE);
            if (once) assertEquals(InputProfile.INSTANT, row.getForm().getInput(), gu + " input");
            assertEquals(once ? Ticks.HALF_SECOND : 0, row.getForm().getInput().getDebounceTicks(), gu + " debounce");
            if (once) assertEquals(0, row.getCooldownTicks(), gu + " a one-shot Gu has no cooldown");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theProtectionAfterRefiningByHandIsHalfASecond(GameTestHelper helper) {
        assertEquals(10, ChannelFlow.REFINE_DEBOUNCE_TICKS);
        assertEquals(10, InputProfile.INSTANT.getDebounceTicks());
        helper.succeed();
    }
    //endregion

    //region essence [真元]
    @GameTest(template = "empty9x9x9")
    public static void useAndRefineEssenceFollowTheRaise(GameTestHelper helper) {
        for (Item item : allGu()) {
            GuRow gu = row(item);
            String id = item.toString();
            GuRaise raise = gu.getRaise();
            long refine = raise == GuRaise.SINGLE_USE ? 0L : grow(800L, 8L, gu);
            assertEquals(refine, gu.getRefineEssence(), id + " refine");

            long use = switch (raise) {
                case DAILY_HIGH -> grow(10L, 8L, gu);
                case DAILY_MID -> grow(40L, 8L, gu);
                case DAILY_LOW -> grow(80L, 8L, gu);
                case NO_NEED_DAILY -> grow(100L, 8L, gu);
                case NO_NEED -> item == ModItems.NINE_LEAF_VITALITY_GRASS_3.get() ? 80L : 0L;
                case BY_USAGE, SINGLE_USE -> 0L;
            };
            assertEquals(use, CastFlow.getUseEssence(gu), id + " use");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theSpecsRankOneAndFiveEssenceAreExact(GameTestHelper helper) {
        assertEquals(10, CastFlow.getUseEssence(row(ModItems.MOONLIGHT_GU_1)));
        assertEquals(80, CastFlow.getUseEssence(row(ModItems.MOONGLOW_GU_2)));
        assertEquals(640, CastFlow.getUseEssence(row(ModItems.BLOOD_MOON_GU_3)));
        assertEquals(40, CastFlow.getUseEssence(row(ModItems.LITTLE_LIGHT_GU_1)));
        assertEquals(2_560, CastFlow.getUseEssence(row(ModItems.ALL_OUT_EFFORT_GU_3)));
        assertEquals(20_480, CastFlow.getUseEssence(row(ModItems.CHARGING_CRASH_GU_4)));
        assertEquals(163_840, CastFlow.getUseEssence(row(ModItems.ALL_OUT_EFFORT_GU_5)));
        assertEquals(640, CastFlow.getUseEssence(row(ModItems.ROAMING_ZOMBIE_GU_2)));
        assertEquals(327_680, CastFlow.getUseEssence(row(ModItems.HEAVENLY_DEMON_ZOMBIE_GU_5)));
        assertEquals(409_600, CastFlow.getUseEssence(row(ModItems.MAN_AS_BEFORE_GU_5)));
        assertEquals(80, CastFlow.getUseEssence(row(ModItems.NINE_LEAF_VITALITY_GRASS_3)));
        assertEquals(800, row(ModItems.FLOWER_BOAR_GU_1).getRefineEssence());
        assertEquals(6_400, row(ModItems.BIG_STRENGTH_GU_2).getRefineEssence());
        assertEquals(51_200, row(ModItems.ALL_OUT_EFFORT_GU_3).getRefineEssence());
        assertEquals(409_600, row(ModItems.CHARGING_CRASH_GU_4).getRefineEssence());
        assertEquals(3_276_800, row(ModItems.ALL_OUT_EFFORT_GU_5).getRefineEssence());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aCarvingRoundCostsSixteenHundredTimesTenPerRank(GameTestHelper helper) {
        int carvingGu = 0;
        for (Item item : allGu()) {
            GuRow gu = row(item);
            if (gu.getType().getCategory() != GuCategory.CARVING_MARKS) continue;

            carvingGu++;
            int rank = rankNumber(gu);
            String id = item.toString();
            assertEquals(GuRaise.BY_USAGE, gu.getRaise(), id + " raise");
            assertEquals(grow(1_600L, 10L, gu), gu.getRoundEssence(), id + " a round");
            assertEquals(4L * rank + 4, gu.getRaise().getRoundShares(gu.getRank()), id + " shares a round");
            assertEquals(0L, CastFlow.getUseEssence(gu), id + " pays by the round, not by the use");
        }
        assertEquals(25, carvingGu, "the carving Gu checked");
        assertEquals(1_600, row(ModItems.WHITE_BOAR_GU_1).getRoundEssence());
        assertEquals(16_000, row(ModItems.TIGER_STRENGTH_GU_2).getRoundEssence());
        assertEquals(160_000, row(ModItems.JUN_STRENGTH_GU_3).getRoundEssence());
        assertEquals(1_600_000, row(ModItems.TENS_JUN_STRENGTH_GU_4).getRoundEssence());
        assertEquals(16_000_000, row(ModItems.HUNDREDS_JUN_STRENGTH_GU_5).getRoundEssence());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void thePrimevalElderHoldsTheSpecsCapacity(GameTestHelper helper) {
        List<DeferredItem<Item>> elders = List.of(ModItems.PRIMEVAL_ELDER_GU_1, ModItems.PRIMEVAL_ELDER_GU_2,
                ModItems.PRIMEVAL_ELDER_GU_3, ModItems.PRIMEVAL_ELDER_GU_4, ModItems.PRIMEVAL_ELDER_GU_5);
        long[] capacities = {1_000L, 10_000L, 100_000L, 10_000_000L, 100_000_000L};
        for (int i = 0; i < elders.size(); i++) {
            GuRow row = row(elders.get(i));
            assertEquals(GuType.STORAGE, row.getType(), elders.get(i).getId() + " form");
            assertEquals(capacities[i], (long) row.getForm().getNumbers(row.getRank()).get("capacity"),
                    elders.get(i).getId() + " capacity");
        }
        helper.succeed();
    }
    //endregion

    //region satiety [饱食度]
    @GameTest(template = "empty9x9x9")
    public static void everyGuHasTheSatietyOfItsRaise(GameTestHelper helper) {
        for (Item item : allGu()) {
            GuRow gu = row(item);
            GuRaise raise = gu.getRaise();
            int rank = rankNumber(gu);
            String id = item.toString();
            switch (raise) {
                case DAILY_HIGH, DAILY_MID, DAILY_LOW -> {
                    assertEquals(DAYS[rank - 1], raise.getSatietyCap(gu.getRank()), id + " days");
                    int tier = raise.ordinal() - GuRaise.DAILY_HIGH.ordinal();
                    assertEquals(new int[] {40, 10, 5}[tier], raise.getUsesPerDay(), id + " uses a day");
                    assertEquals(new int[] {5, 3, 2}[tier], raise.getOverdraft(), id + " overdraft");
                    assertEquals(new int[] {1, 2, 3}[tier], raise.getHungryDaysPerOverdraft(), id + " hungry days");
                }
                case BY_USAGE -> {
                    assertEquals(2L * rank + 2, raise.getSatietyCap(gu.getRank()), id + " shares");
                    assertEquals(4L * rank + 4, raise.getRoundShares(gu.getRank()), id + " shares a round");
                    assertEquals(2, raise.getStopShares(), id + " stop line");
                    assertEquals(1, raise.getDailyDrain(), id + " daily drain");
                    assertEquals(0, raise.getOverdraft(), id + " overdraft");
                }
                case NO_NEED_DAILY -> {
                    assertEquals(5, raise.getUsesPerDay(), id + " uses a day");
                    assertEquals(2, raise.getOverdraft(), id + " overdraft");
                    assertEquals(2, raise.getPenaltyDays(), id + " penalty days");
                }
                case NO_NEED, SINGLE_USE -> {
                    assertTrue(!raise.isTracked(), id + " keeps no satiety");
                    assertEquals(0, raise.getSatietyCap(gu.getRank()), id + " cap");
                }
            }
        }
        helper.succeed();
    }
    //endregion
}
