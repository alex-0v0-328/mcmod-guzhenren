package net.alex.guzhenren;

import com.mojang.serialization.MapCodec;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectCategory;
import net.alex.guzhenren.gameplay.path.PathEffectType;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.stack.SatietySpec;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuFrequency;
import net.alex.guzhenren.item.gu.tag.GuFunction;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Unit;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 单只凡蛊静态规格的构建链与注册期启动校验：功能、对象、功倍三列标签的缺漏与搭配（功倍时长须有时长、功倍主数值须有主
 * 数值的功能、功倍半径只给改地形）；饱食度三类（天数类须吃食、道痕蚀刻类须吃食且每份有真元、每日刷新类不吃食、不记饱食
 * 度的蛊不吃食）、同一只蛊再声明第二种饱食度或给道痕蚀刻类声明单次价当场抛异常；天数类按转数的可撑天数与限时增益阶梯
 * 时长；效果载体与道痕；冷却未声明时取基础时长。
 */

class GuPropertiesTest {

    private static final PathEffectType<Unit> TEST_TYPE = new PathEffectType<>(
            ResourceLocation.fromNamespaceAndPath("guzhenren", "test_spec"), MapCodec.unit(Unit.INSTANCE),
            StreamCodec.unit(Unit.INSTANCE), PathEffectCategory.BENEFICIAL, false, null, effect -> Component.empty());
    private static final TagKey<Item> FOOD = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("guzhenren", "test_feed"));
    private static final int[] DAYS_BY_RANK = {2, 5, 9, 14, 20};
    private static final int[] LADDER_TICKS_BY_RANK = {600, 900, 1_200, 1_500, 1_800};
    private static final int[] CARVING_CAP_BY_RANK = {4, 6, 8, 10, 12};
    private static final int[] CARVING_ROUND_BY_RANK = {8, 12, 16, 20, 24};
    private static final int[] CARVING_SHARE_ESSENCE_BY_RANK = {200, 1_600, 12_800, 102_400, 819_200};
    private static final int[] CARVING_ROUND_ESSENCE_BY_RANK = {1_600, 19_200, 204_800, 2_048_000, 19_660_800};

    /** 已手写对象与功倍两列的最小规格，让各用例只测自己要测的那一条校验。 */
    private static GuProperties base(Rank rank, GuPath path) {
        return GuProperties.of(rank, path).target(GuTarget.SELF).amplify(GuAmplify.REFUSE);
    }

    private static String refusalOf(GuProperties guProperties, String id) {
        return assertThrows(IllegalStateException.class, () -> guProperties.validate(id)).getMessage();
    }

    //region the tag columns [标签列]
    @Test
    @DisplayName("a Gu that declares neither its target nor its amplify tag is refused by id")
    void targetAndAmplifyAreRequired() {
        String noTarget = refusalOf(GuProperties.of(Rank.ONE, GuPath.MOON).amplify(GuAmplify.REFUSE), "no_target");
        assertTrue(noTarget.contains("no_target") && noTarget.contains("declares no target tag"), noTarget);
        String noAmplify = refusalOf(GuProperties.of(Rank.ONE, GuPath.MOON).target(GuTarget.SELF), "no_amplify");
        assertTrue(noAmplify.contains("no_amplify") && noAmplify.contains("declares no amplify tag"), noAmplify);

        GuProperties bare = GuProperties.of(Rank.ONE, GuPath.MOON);
        assertThrows(IllegalStateException.class, bare::getTarget);
        assertThrows(IllegalStateException.class, bare::getAmplify);
        assertNull(bare.getFunction());
    }

    @Test
    @DisplayName("amplifying a duration needs a declared duration, and nothing else needs one")
    void durationAmplifyNeedsADuration() {
        GuProperties noDuration = base(Rank.ONE, GuPath.STRENGTH).amplify(GuAmplify.DURATION);
        assertTrue(refusalOf(noDuration, "no_time").contains("amplifies a duration"));
        assertThrows(IllegalStateException.class,
                () -> base(Rank.ONE, GuPath.STRENGTH).amplify(GuAmplify.DURATION).duration(0).validate("zero"));
        assertDoesNotThrow(() -> base(Rank.ONE, GuPath.STRENGTH).amplify(GuAmplify.DURATION).duration(600)
                .validate("flower_boar_gu_1"));
        assertDoesNotThrow(() -> base(Rank.ONE, GuPath.STRENGTH).validate("refuses"));
    }

    @Test
    @DisplayName("amplifying a main value needs a function that has one: attack, defense, heal or movement")
    void valueAmplifyNeedsAMainValue() {
        Set<GuFunction> withValue = EnumSet.noneOf(GuFunction.class);
        for (GuFunction function : GuFunction.values()) {
            GuProperties guProperties = base(Rank.ONE, GuPath.MOON).function(function).amplify(GuAmplify.VALUE);
            if (function.hasMainValue()) {
                withValue.add(function);
                assertDoesNotThrow(() -> guProperties.validate(function.name()));
            } else {
                assertTrue(refusalOf(guProperties, function.name()).contains("amplifies a main value"),
                        function.name());
            }
        }
        assertEquals(EnumSet.of(GuFunction.ATTACK, GuFunction.DEFENSE, GuFunction.HEAL, GuFunction.MOVEMENT),
                withValue);
        assertTrue(refusalOf(base(Rank.ONE, GuPath.MOON).amplify(GuAmplify.VALUE), "a_pure_buff")
                .contains("amplifies a main value"));
    }

    @Test
    @DisplayName("amplifying a radius is for the terrain-changing Gu alone")
    void radiusAmplifyIsForWorldChangeOnly() {
        for (GuFunction function : GuFunction.values()) {
            GuProperties guProperties = base(Rank.FIVE, GuPath.TIME).function(function).amplify(GuAmplify.RADIUS);
            if (function == GuFunction.WORLD_CHANGE) {
                assertDoesNotThrow(() -> guProperties.validate(function.name()));
            } else {
                assertTrue(refusalOf(guProperties, function.name()).contains("amplifies a radius"), function.name());
            }
        }
        assertTrue(refusalOf(base(Rank.FIVE, GuPath.TIME).amplify(GuAmplify.RADIUS), "no_function")
                .contains("amplifies a radius"));
    }
    //endregion

    //region satiety [饱食度]
    @Test
    @DisplayName("a day Gu eats: no feed tag is refused, and a Gu that tracks no satiety may not feed")
    void daysEatAndNothingElseDoes() {
        assertTrue(refusalOf(base(Rank.THREE, GuPath.STRENGTH).satiety(GuFrequency.MID), "hungry_days")
                .contains("counts days but eats nothing"));
        assertDoesNotThrow(() -> base(Rank.THREE, GuPath.STRENGTH).satiety(GuFrequency.MID).feed(FOOD)
                .validate("flower_boar_gu_1"));
        assertTrue(refusalOf(base(Rank.THREE, GuPath.WOOD).feed(FOOD), "untracked").contains("tracks no satiety"));
        assertDoesNotThrow(() -> base(Rank.THREE, GuPath.WOOD).costPerUse(0).validate("treasure_lotus_gu_3"));
    }

    @Test
    @DisplayName("a carving Gu eats and pours a share of essence, a daily-refresh Gu does not eat")
    void carvingEatsAndDailyDoesNot() {
        assertTrue(refusalOf(base(Rank.ONE, GuPath.STRENGTH).carving(200), "no_food")
                .contains("carves but eats nothing"));
        assertTrue(refusalOf(base(Rank.ONE, GuPath.STRENGTH).carving(0).feed(FOOD), "no_share")
                .contains("pours nothing"));
        assertDoesNotThrow(() -> base(Rank.ONE, GuPath.STRENGTH).carving(200).feed(FOOD).validate("white_boar_gu_1"));

        assertTrue(refusalOf(base(Rank.FIVE, GuPath.TIME).dailyRefresh().feed(FOOD), "eats_daily")
                .contains("refreshes daily but feeds"));
        assertDoesNotThrow(() -> base(Rank.FIVE, GuPath.TIME).dailyRefresh().validate("man_as_before_gu_5"));
    }

    @Test
    @DisplayName("a second satiety on one Gu is refused on the spot, in every order")
    void aSecondSatietyIsRefused() {
        for (Supplier<GuProperties> chain : List.<Supplier<GuProperties>>of(
                () -> base(Rank.ONE, GuPath.MOON).satiety(GuFrequency.MID).satiety(GuFrequency.HIGH),
                () -> base(Rank.ONE, GuPath.MOON).satiety(GuFrequency.MID).carving(200),
                () -> base(Rank.ONE, GuPath.MOON).satiety(GuFrequency.MID).dailyRefresh(),
                () -> base(Rank.ONE, GuPath.MOON).carving(200).satiety(GuFrequency.MID),
                () -> base(Rank.ONE, GuPath.MOON).carving(200).dailyRefresh(),
                () -> base(Rank.ONE, GuPath.MOON).dailyRefresh().satiety(GuFrequency.MID),
                () -> base(Rank.ONE, GuPath.MOON).dailyRefresh().carving(200))) {
            IllegalStateException refused = assertThrows(IllegalStateException.class, chain::get);
            assertTrue(refused.getMessage().contains("second satiety"), refused.getMessage());
        }
    }

    @Test
    @DisplayName("a carving Gu pays by the round: a per-use price is refused in either order, a free one is not")
    void aCarvingTakesNoPerUsePrice() {
        assertThrows(IllegalStateException.class, () -> base(Rank.ONE, GuPath.STRENGTH).carving(200).costPerUse(10));
        assertThrows(IllegalStateException.class, () -> base(Rank.ONE, GuPath.STRENGTH).costPerUse(10).carving(200));
        assertDoesNotThrow(() -> base(Rank.ONE, GuPath.STRENGTH).costPerUse(0).carving(200).feed(FOOD)
                .validate("free_then_carving"));
    }

    @Test
    @DisplayName("a frequency fixes the day Gu's cap, daily uses, overdraft and hungry-day penalty by rank")
    void aFrequencyFixesTheDayParameters() {
        Map<GuFrequency, int[]> perFrequency = Map.of(GuFrequency.HIGH, new int[]{40, 5, 1},
                GuFrequency.MID, new int[]{10, 3, 2}, GuFrequency.LOW, new int[]{5, 2, 3});
        for (Map.Entry<GuFrequency, int[]> entry : perFrequency.entrySet()) {
            GuFrequency frequency = entry.getKey();
            assertEquals(entry.getValue()[0], frequency.getUsesPerDay(), frequency.name());
            assertEquals(entry.getValue()[1], frequency.getOverdraft(), frequency.name());
            assertEquals(entry.getValue()[2], frequency.getHungryDaysPerOverdraft(), frequency.name());
            Rank[] ranks = Rank.getSettable();
            for (int i = 0; i < ranks.length; i++) {
                GuProperties guProperties = base(ranks[i], GuPath.STRENGTH).satiety(frequency);
                SatietySpec expected = new SatietySpec(SatietySpec.Kind.DAYS, DAYS_BY_RANK[i], entry.getValue()[0],
                        entry.getValue()[1], entry.getValue()[2], 0, 0, 0, 0);
                assertEquals(expected, guProperties.getSatiety(), frequency + " at " + ranks[i]);
                assertEquals(frequency, guProperties.getFrequency());
                assertFalse(guProperties.isChanneled());
            }
        }
    }

    @Test
    @DisplayName("a carving Gu holds 2r+2 shares, pours 4r+4 a round, stops at 2, and a round costs shares x share")
    void carvingGeometryFollowsTheRank() {
        Rank[] ranks = Rank.getSettable();
        for (int i = 0; i < ranks.length; i++) {
            GuProperties guProperties = base(ranks[i], GuPath.METAL).carving(CARVING_SHARE_ESSENCE_BY_RANK[i]);
            SatietySpec expected = new SatietySpec(SatietySpec.Kind.CARVING, CARVING_CAP_BY_RANK[i], 0, 0, 0, 1,
                    CARVING_ROUND_BY_RANK[i],CARVING_SHARE_ESSENCE_BY_RANK[i], 2);
            assertEquals(expected, guProperties.getSatiety(), ranks[i].name());
            assertEquals(GuProperties.CARVING_STOP_SHARES, guProperties.getSatiety().stopAt());
            assertTrue(guProperties.isChanneled());
            assertNull(guProperties.getFrequency());
            assertEquals(CARVING_ROUND_ESSENCE_BY_RANK[i], guProperties.getEssenceCost(), ranks[i].name());
        }
    }

    @Test
    @DisplayName("a daily-refresh Gu holds 1 share and 2 overdrafts for 5 uses a day and eats nothing")
    void dailyRefreshIsOneShareAndTwoOverdrafts() {
        GuProperties guProperties = base(Rank.FIVE, GuPath.TIME).dailyRefresh().costPerUse(163_840);
        assertEquals(new SatietySpec(SatietySpec.Kind.DAILY, 1, 5, 2, 0, 0, 0, 0, 0), guProperties.getSatiety());
        assertNull(guProperties.getFrequency());
        assertFalse(guProperties.isChanneled());
        assertEquals(163_840, guProperties.getEssenceCost());
    }

    @Test
    @DisplayName("a Gu that declares no satiety tracks none")
    void noSatietyByDefault() {
        GuProperties guProperties = base(Rank.THREE, GuPath.WOOD);
        assertEquals(SatietySpec.NONE, guProperties.getSatiety());
        assertFalse(guProperties.getSatiety().isTracked());
        assertFalse(guProperties.isChanneled());
        assertNull(guProperties.getFrequency());
    }
    //endregion

    //region rank ladders [转数阶梯]
    @Test
    @DisplayName("a day Gu lasts r(r+3)/2 days: 2, 5, 9, 14, 20 over rank one to five")
    void daysFollowTheRank() {
        Rank[] ranks = Rank.getSettable();
        int[] days = new int[ranks.length];
        for (int i = 0; i < ranks.length; i++) days[i] = GuProperties.getDays(ranks[i]);
        assertArrayEquals(DAYS_BY_RANK, days);
    }

    @Test
    @DisplayName("the timed-buff ladder is 15 x (r+1) seconds: 30, 45, 60, 75, 90 over rank one to five")
    void ladderTicksFollowTheRank() {
        Rank[] ranks = Rank.getSettable();
        int[] ticks = new int[ranks.length];
        for (int i = 0; i < ranks.length; i++) ticks[i] = GuProperties.getLadderTicks(ranks[i]);
        assertArrayEquals(LADDER_TICKS_BY_RANK, ticks);
    }
    //endregion

    //region duration and cooldown [时长与冷却]
    @Test
    @DisplayName("the one item cooldown is the declared one, else the base duration, else none")
    void cooldownDefaultsToTheDuration() {
        assertEquals(0, base(Rank.ONE, GuPath.METAL).getCooldownTicks());
        assertEquals(1_200, base(Rank.THREE, GuPath.STRENGTH).duration(1_200).getCooldownTicks());
        assertEquals(20, base(Rank.THREE, GuPath.STRENGTH).duration(1_200).cooldown(20).getCooldownTicks());
        assertEquals(2, base(Rank.ONE, GuPath.MOON).cooldown(2).getCooldownTicks());
        assertEquals(0, base(Rank.THREE, GuPath.STRENGTH).duration(1_200).cooldown(0).getCooldownTicks());
        assertEquals(1_200, base(Rank.THREE, GuPath.STRENGTH).duration(1_200).cooldown(20).getDurationTicks());
    }

    @Test
    @DisplayName("negative prices and durations are refused on every shape")
    void negativeValuesAreRefused() {
        assertThrows(IllegalStateException.class,
                () -> base(Rank.ONE, GuPath.STRENGTH).refine(-1).validate("negative_refine"));
        assertThrows(IllegalStateException.class,
                () -> base(Rank.ONE, GuPath.STRENGTH).costPerUse(-1).validate("negative_use"));
        assertThrows(IllegalStateException.class,
                () -> base(Rank.ONE, GuPath.STRENGTH).duration(-1).validate("negative_duration"));
    }

    @Test
    @DisplayName("zero prices are fine, and a plain use price is the essence cost")
    void zeroPricesPass() {
        assertDoesNotThrow(() -> base(Rank.ONE, GuPath.STRENGTH).refine(0).costPerUse(0).validate("free"));
        assertEquals(640, base(Rank.THREE, GuPath.BLOOD).costPerUse(640).getEssenceCost());
        assertEquals(800, base(Rank.ONE, GuPath.BLOOD).refine(800).getRefineCost());
    }
    //endregion

    //region the effect [效果]
    @Test
    @DisplayName("an effect takes its rank's default points on the Gu's own path unless the chain names them")
    void effectPointsDefaultByRank() {
        long[] defaults = new long[Rank.getSettable().length];
        for (int i = 0; i < defaults.length; i++) defaults[i] = GuProperties.getDefaultPoints(Rank.getSettable()[i]);
        assertArrayEquals(new long[]{12L, 48L, 192L, 768L, 3_072L}, defaults);

        GuProperties guProperties = base(Rank.THREE, GuPath.METAL).effect(EffectCarrier.BODY);
        assertEquals(EffectCarrier.BODY, guProperties.getEffectCarrier());
        assertEquals(PathMarks.ofPoints(192L), guProperties.getEffectMarks());
        assertEquals(Map.of(GuPath.METAL, PathMarks.ofPoints(192L)), guProperties.getEffectPaths());
        assertDoesNotThrow(() -> guProperties.validate("bronze_skin_gu_3"));

        GuProperties named = base(Rank.ONE, GuPath.WATER).effect(EffectCarrier.BODY, 20L);
        assertEquals(PathMarks.ofPoints(20L), named.getEffectMarks());
        PathEffect<Unit> effect = named.createEffect(TEST_TYPE,
                ResourceLocation.fromNamespaceAndPath("guzhenren", "heavenly_mugwort_gu_3"), 600L, Unit.INSTANCE);
        assertEquals(EffectCarrier.BODY, effect.carrier());
        assertEquals(Map.of(GuPath.WATER, PathMarks.ofPoints(20L)), effect.paths());
        assertEquals(600L, effect.endTick());
    }

    @Test
    @DisplayName("a Gu without an effect carries no marks and cannot build one")
    void noEffectNoMarks() {
        GuProperties guProperties = base(Rank.TWO, GuPath.STRENGTH);
        assertNull(guProperties.getEffectCarrier());
        assertTrue(guProperties.getEffectPaths().isEmpty());
        assertThrows(IllegalStateException.class, () -> guProperties.createEffect(TEST_TYPE,
                ResourceLocation.fromNamespaceAndPath("guzhenren", "instant_gu"), PathEffect.PERMANENT, Unit.INSTANCE));
    }

    @Test
    @DisplayName("a mortal Gu's effect carries points only, any number of them, and never whole marks")
    void mortalEffectCarriesPointsOnly() {
        assertDoesNotThrow(() -> base(Rank.FIVE, GuPath.TIME).effect(EffectCarrier.APERTURE, 1_000_000L)
                .validate("many_points"));
        assertTrue(refusalOf(base(Rank.FIVE, GuPath.TIME).effect(EffectCarrier.APERTURE, new PathMarks(1L, 5L)),
                "a_whole_mark").contains("whole marks"));
        assertTrue(refusalOf(base(Rank.ONE, GuPath.TIME).effect(EffectCarrier.MIND, 0L), "no_marks")
                .contains("no marks"));
    }
    //endregion
}
