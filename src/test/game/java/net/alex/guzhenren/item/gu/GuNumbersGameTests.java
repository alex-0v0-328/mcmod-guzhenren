package net.alex.guzhenren.item.gu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gu.mortal.path.space.PrimevalElderGuItem;
import net.alex.guzhenren.item.gu.stack.SatietySpec;
import net.alex.guzhenren.item.gu.tag.GuForm;
import net.alex.guzhenren.item.gu.tag.GuFrequency;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 凡蛊数值统一（规格第七节）对已注册的凡蛊逐只核对：限时增益时长（15 ×（转数+1）秒的阶梯，天蓬与玉皮、白玉 ×2，自动类
 * ÷3，不进阶梯者各按字面值）、物品冷却（月光月芒血月 2 刻，限时类与自动类等于时长，功倍、小光、元老、九叶、酒虫、僵尸
 * 类、如故 20 刻，一次性蛊 10 刻，道痕蚀刻类与天元宝莲无冷却，炼化完成的保护冷却 10 刻）；真元（单次催动经
 * {@code GuCast} 的真元出口读：高频 10×8^(r−1)，中低频与每日刷新类 40×8^(r−1)，一次性蛊 0；炼化 800×8^(r−1)，一次性蛊
 * 不炼化；道痕蚀刻类按轮付，每份 200×8^(r−1)、一轮 ×（4r+4）份）；饱食度三类参数；元老蛊容量 1,000 / 1 万 / 10 万 /
 * 1,000 万 / 1 亿。表覆盖每只已注册凡蛊，表项都是已注册凡蛊，不钉总数。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GuNumbersGameTests {

    private static final int SHORT_COOLDOWN = 20;
    private static final int ONE_SHOT_COOLDOWN = 10;
    private static final int[] DAYS = {2, 5, 9, 14, 20};

    private GuNumbersGameTests() {}

    private static int seconds(int seconds) { return seconds * Ticks.SECOND; }

    private static void put(Map<Item, Integer> map, int value, List<DeferredItem<Item>> items) {
        for (DeferredItem<Item> item : items) {
            assertTrue(map.put(item.get(), value) == null, () -> item.getId() + " is listed twice");
        }
    }

    private static List<MortalGuItem> allGu() {
        List<MortalGuItem> all = new ArrayList<>();
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (entry.get() instanceof MortalGuItem gu) all.add(gu);
        }
        return all;
    }

    /** 一至五转取 1 至 5，与代码里 {@code Rank.ordinal()} 同序。 */
    private static int rankNumber(MortalGuItem gu) { return gu.getGuProperties().getRank().ordinal(); }

    /** 表里每一项都是已注册的凡蛊：表里多出一只没注册的或不是蛊的物品即败。 */
    private static void requireRegisteredGu(Map<Item, Integer> table, String name) {
        Set<Item> registered = new HashSet<>(allGu());
        for (Item item : table.keySet()) {
            assertTrue(registered.contains(item), () -> item + " in the " + name + " table is no registered mortal Gu");
        }
    }

    /** 单次催动真元，读生产出口 {@code GuCast#getEssenceCost}；道痕蚀刻类按轮付，单次价为 0。 */
    private static long useEssence(Player player, DeferredItem<Item> gu) {
        return GuCast.getEssenceCost(player, (MortalGuItem) gu.get());
    }

    private static long grow(long rankOne, MortalGuItem gu) {
        long value = rankOne;
        for (int i = 1; i < rankNumber(gu); i++) value *= 8L;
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
        for (MortalGuItem gu : allGu()) {
            int want = expected.getOrDefault(gu, 0);
            assertEquals(want, gu.getGuProperties().getDurationTicks(), gu.toString());
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theLadderGuFollowFifteenSecondsPerStep(GameTestHelper helper) {
        for (Rank rank : Rank.getSettable()) {
            assertEquals(15 * (rank.ordinal() + 1) * Ticks.SECOND, GuProperties.getLadderTicks(rank), rank.name());
        }
        for (DeferredItem<Item> item : List.of(ModItems.ALL_OUT_EFFORT_GU_3, ModItems.ALL_OUT_EFFORT_GU_4,
                ModItems.ALL_OUT_EFFORT_GU_5, ModItems.BIG_STRENGTH_GU_2, ModItems.STRENGTH_QI_GU_3,
                ModItems.HABITUAL_STRENGTH_GU_4)) {
            GuProperties chain = ((MortalGuItem) item.get()).getGuProperties();
            assertEquals(GuProperties.getLadderTicks(chain.getRank()), chain.getDurationTicks(),
                    item.getId().toString());
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void doubledAndAutoLaddersFollowTheirFactors(GameTestHelper helper) {
        for (DeferredItem<Item> item : List.of(ModItems.HEAVENLY_MUGWORT_GU_3, ModItems.JADE_SKIN_GU_1,
                ModItems.WHITE_JADE_GU_2)) {
            GuProperties chain = ((MortalGuItem) item.get()).getGuProperties();
            assertEquals(2 * GuProperties.getLadderTicks(chain.getRank()), chain.getDurationTicks(),
                    item.getId() + " is the ladder doubled");
        }
        for (DeferredItem<Item> item : List.of(ModItems.SELF_RELIANCE_GU_2, ModItems.SELF_RELIANCE_GU_3,
                ModItems.SELF_RELIANCE_GU_4, ModItems.HARDSHIP_STRENGTH_GU_4)) {
            GuProperties chain = ((MortalGuItem) item.get()).getGuProperties();
            assertEquals(GuProperties.getLadderTicks(chain.getRank()) / 3, chain.getDurationTicks(),
                    item.getId() + " is the ladder divided by three");
        }
        helper.succeed();
    }
    //endregion

    //region cooldowns [冷却]
    private static Map<Item, Integer> cooldowns(Map<Item, Integer> durations) {
        Map<Item, Integer> map = new HashMap<>();
        put(map, 2, List.of(ModItems.MOONLIGHT_GU_1, ModItems.MOONGLOW_GU_2, ModItems.BLOOD_MOON_GU_3));
        for (DeferredItem<Item> item : List.of(ModItems.FLOWER_BOAR_GU_1, ModItems.BRUTE_FORCE_LONGHORN_BEETLE_GU_1,
                ModItems.ALL_OUT_EFFORT_GU_3, ModItems.ALL_OUT_EFFORT_GU_4, ModItems.ALL_OUT_EFFORT_GU_5,
                ModItems.BIG_STRENGTH_GU_2, ModItems.STORE_STRENGTH_GU_3, ModItems.HABITUAL_STRENGTH_GU_4,
                ModItems.STRENGTH_QI_GU_3, ModItems.HORIZONTAL_CRASH_GU_3, ModItems.VERTICAL_CRASH_GU_3,
                ModItems.CHARGING_CRASH_GU_4, ModItems.CHARGING_CRASH_GU_5, ModItems.SELF_RELIANCE_GU_2,
                ModItems.SELF_RELIANCE_GU_3, ModItems.SELF_RELIANCE_GU_4, ModItems.HARDSHIP_STRENGTH_GU_4,
                ModItems.HEAVENLY_MUGWORT_GU_3, ModItems.JADE_SKIN_GU_1, ModItems.WHITE_JADE_GU_2)) {
            put(map, durations.get(item.get()), List.of(item));
        }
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
        put(map, ONE_SHOT_COOLDOWN, List.of(ModItems.LIFESPAN_GU, ModItems.TENS_LIFESPAN_GU,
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
        Map<Item, Integer> expected = cooldowns(durations());
        requireRegisteredGu(expected, "cooldown");
        for (MortalGuItem gu : allGu()) {
            assertTrue(expected.containsKey(gu), () -> gu + " is not in the cooldown table");
            int want = expected.get(gu);
            assertEquals(want, GuHostHooks.getCooldownTicks(gu), gu.toString());
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theProtectionAfterRefiningIsTenTicks(GameTestHelper helper) {
        assertEquals(10, TendedGuItem.REFINE_COOLDOWN_TICKS);
        assertEquals(10, MortalGuItem.ONE_SHOT_COOLDOWN_TICKS);
        helper.succeed();
    }
    //endregion

    //region essence [真元]
    @GameTest(template = "empty9x9x9")
    public static void useAndRefineEssenceGrowEightfoldPerRank(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        Set<Item> dailyRefresh = new HashSet<>(List.of(ModItems.MAN_AS_BEFORE_GU_5.get(),
                ModItems.MOUNTAIN_AS_BEFORE_GU_5.get(), ModItems.RIVER_AS_BEFORE_GU_5.get()));
        for (MortalGuItem gu : allGu()) {
            String id = gu.toString();
            long refine = gu.getTags().getUse() == GuUse.ONCE ? 0L : grow(800L, gu);
            assertEquals(refine, gu.getRefineCost(), id + " refine");

            if (gu.getTags().getForm() == GuForm.MARKS) continue;

            long use;
            if (gu.getTags().getFrequency() == GuFrequency.HIGH) {
                use = grow(10L, gu);
            } else if (gu.getTags().getFrequency() != null || dailyRefresh.contains(gu)) {
                use = grow(40L, gu);
            } else {
                use = 0L;
            }
            assertEquals(use, GuCast.getEssenceCost(player, gu), id + " use");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theSpecsRankOneAndFiveEssenceAreExact(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        assertEquals(10, useEssence(player, ModItems.MOONLIGHT_GU_1));
        assertEquals(80, useEssence(player, ModItems.MOONGLOW_GU_2));
        assertEquals(640, useEssence(player, ModItems.BLOOD_MOON_GU_3));
        assertEquals(40, useEssence(player, ModItems.LITTLE_LIGHT_GU_1));
        assertEquals(2_560, useEssence(player, ModItems.ALL_OUT_EFFORT_GU_3));
        assertEquals(20_480, useEssence(player, ModItems.CHARGING_CRASH_GU_4));
        assertEquals(163_840, useEssence(player, ModItems.ALL_OUT_EFFORT_GU_5));
        assertEquals(163_840, useEssence(player, ModItems.HEAVENLY_DEMON_ZOMBIE_GU_5));
        assertEquals(163_840, useEssence(player, ModItems.MAN_AS_BEFORE_GU_5));
        assertEquals(800, ((MortalGuItem) ModItems.FLOWER_BOAR_GU_1.get()).getRefineCost());
        assertEquals(6_400, ((MortalGuItem) ModItems.BIG_STRENGTH_GU_2.get()).getRefineCost());
        assertEquals(51_200, ((MortalGuItem) ModItems.ALL_OUT_EFFORT_GU_3.get()).getRefineCost());
        assertEquals(409_600, ((MortalGuItem) ModItems.CHARGING_CRASH_GU_4.get()).getRefineCost());
        assertEquals(3_276_800, ((MortalGuItem) ModItems.ALL_OUT_EFFORT_GU_5.get()).getRefineCost());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void carvingSharesAreAQuarterOfTheRefineEssence(GameTestHelper helper) {
        int carvingGu = 0;
        for (MortalGuItem gu : allGu()) {
            if (gu.getTags().getForm() != GuForm.MARKS) continue;

            carvingGu++;
            GuProperties chain = gu.getGuProperties();
            int rank = rankNumber(gu);
            long share = grow(200L, gu);
            String id = gu.toString();
            assertEquals(share, chain.getSatiety().essencePerShare(), id + " share");
            assertEquals(gu.getRefineCost() / 4L, share, id + " a share is a quarter of the refine essence");
            assertEquals(4 * rank + 4, chain.getSatiety().sharesPerRound(), id + " round");
            assertEquals(share * (4L * rank + 4L), chain.getEssenceCost(), id + " a round");
        }
        assertTrue(carvingGu > 0, "no carving Gu was checked");
        assertEquals(1_600, ((MortalGuItem) ModItems.WHITE_BOAR_GU_1.get()).getGuProperties().getEssenceCost());
        assertEquals(19_660_800,
                ((MortalGuItem) ModItems.HUNDREDS_JUN_STRENGTH_GU_5.get()).getGuProperties().getEssenceCost());
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void thePrimevalElderHoldsTheSpecsCapacity(GameTestHelper helper) {
        assertEquals(1_000L, ((PrimevalElderGuItem) ModItems.PRIMEVAL_ELDER_GU_1.get()).capacity());
        assertEquals(10_000L, ((PrimevalElderGuItem) ModItems.PRIMEVAL_ELDER_GU_2.get()).capacity());
        assertEquals(100_000L, ((PrimevalElderGuItem) ModItems.PRIMEVAL_ELDER_GU_3.get()).capacity());
        assertEquals(10_000_000L, ((PrimevalElderGuItem) ModItems.PRIMEVAL_ELDER_GU_4.get()).capacity());
        assertEquals(100_000_000L, ((PrimevalElderGuItem) ModItems.PRIMEVAL_ELDER_GU_5.get()).capacity());
        helper.succeed();
    }
    //endregion

    //region satiety [饱食度]
    @GameTest(template = "empty9x9x9")
    public static void everyGuHasTheSatietyOfItsKind(GameTestHelper helper) {
        Set<Item> dailyRefresh = new HashSet<>(List.of(ModItems.MAN_AS_BEFORE_GU_5.get(),
                ModItems.MOUNTAIN_AS_BEFORE_GU_5.get(), ModItems.RIVER_AS_BEFORE_GU_5.get()));
        for (MortalGuItem gu : allGu()) {
            SatietySpec spec = gu.getGuProperties().getSatiety();
            int rank = rankNumber(gu);
            GuFrequency frequency = gu.getTags().getFrequency();
            SatietySpec expected;
            if (gu.getTags().getForm() == GuForm.MARKS) {
                expected = new SatietySpec(SatietySpec.Kind.CARVING, 2 * rank + 2, 0, 0, 0, 1, 4 * rank + 4,
                        (int) grow(200L, gu), 2);
            } else if (frequency != null) {
                expected = new SatietySpec(SatietySpec.Kind.DAYS, DAYS[rank - 1], uses(frequency),
                        overdraft(frequency), hungryDays(frequency), 0, 0, 0, 0);
            } else if (dailyRefresh.contains(gu)) {
                expected = new SatietySpec(SatietySpec.Kind.DAILY, 1, 5, 2, 0, 0, 0, 0, 0);
            } else {
                expected = SatietySpec.NONE;
            }
            assertEquals(expected, spec, gu.toString());
        }
        helper.succeed();
    }

    private static int uses(GuFrequency frequency) {
        return switch (frequency) {
            case HIGH -> 40;
            case MID -> 10;
            case LOW -> 5;
        };
    }

    private static int overdraft(GuFrequency frequency) {
        return switch (frequency) {
            case HIGH -> 5;
            case MID -> 3;
            case LOW -> 2;
        };
    }

    private static int hungryDays(GuFrequency frequency) {
        return switch (frequency) {
            case HIGH -> 1;
            case MID -> 2;
            case LOW -> 3;
        };
    }
    //endregion
}
