package net.alex.guzhenren;

import com.mojang.serialization.MapCodec;
import java.util.Map;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectCategory;
import net.alex.guzhenren.gameplay.path.PathEffectType;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.tending.GuHunger;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Unit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuPropertiesTest {

    private static final PathEffectType<Unit> TEST_TYPE = new PathEffectType<>(
            ResourceLocation.fromNamespaceAndPath("guzhenren", "test_spec"), MapCodec.unit(Unit.INSTANCE),
            StreamCodec.unit(Unit.INSTANCE), PathEffectCategory.BENEFICIAL, false, null, effect -> Component.empty());

    private static GuProperties channelling() {
        return GuProperties.of(Rank.ONE, GuPath.STRENGTH)
                .refine(1_000)
                .channel(4_000, 12, 10);
    }

    @Test
    @DisplayName("a real 灌注 registration passes its own check")
    void aRealChannelPasses() {
        assertDoesNotThrow(() -> channelling().validate("white_boar_gu_1"));
    }

    @Test
    @DisplayName("a channel pays by the round: a per-use price on it is refused at once")
    void aChannelTakesNoPerUsePrice() {
        assertThrows(IllegalStateException.class, () -> channelling().costPerUse(200));
    }

    @Test
    @DisplayName("a round that does not divide by its hunger points is refused")
    void roundMustDivideByHungerPoints() {
        GuProperties bad = GuProperties.of(Rank.ONE, GuPath.STRENGTH).refine(1_000).channel(4_000, 12, 7);
        assertThrows(IllegalStateException.class, () -> bad.validate("white_boar_gu_1"));
    }

    @Test
    @DisplayName("a channel that costs no hunger or has an empty bar is refused")
    void aChannelMustPaySomething() {
        assertThrows(IllegalStateException.class, () -> GuProperties.of(Rank.ONE, GuPath.STRENGTH)
                .channel(3_600, 12, 0).validate("no_hunger"));
        assertThrows(IllegalStateException.class, () -> GuProperties.of(Rank.ONE, GuPath.STRENGTH)
                .channel(3_600, 0, 12).validate("no_bar"));
    }

    @Test
    @DisplayName("negative prices are refused on either shape")
    void negativePricesAreRefused() {
        assertThrows(IllegalStateException.class,
                () -> GuProperties.of(Rank.ONE, GuPath.STRENGTH).refine(-1).validate("negative_refine"));
        assertThrows(IllegalStateException.class,
                () -> GuProperties.of(Rank.ONE, GuPath.STRENGTH).costPerUse(-1).validate("negative_use"));
    }

    @Test
    @DisplayName("a daily bar refreshes uses each day and refuses to channel, feed or store days")
    void dailyBarBuildsItsOwnClock() {
        GuProperties guProperties = GuProperties.of(Rank.FIVE, GuPath.TIME).refine(1_000_000).costPerUse(320_000)
                .dailyBar(5, 2, 2);
        assertDoesNotThrow(() -> guProperties.validate("man_as_before_gu_5"));
        assertTrue(guProperties.getHunger() instanceof GuHunger.DailyBar(int perDay, int overdraft, int penalty)
                && perDay == 5 && overdraft == 2 && penalty == 2);
        assertThrows(IllegalStateException.class, () -> GuProperties.of(Rank.FIVE, GuPath.TIME)
                .channel(4_000, 12, 10).dailyBar(5, 2, 2).validate("channels_daily"));
        assertThrows(IllegalStateException.class, () -> GuProperties.of(Rank.FIVE, GuPath.TIME)
                .dailyBar(0, 2, 2).validate("no_uses_a_day"));
        assertThrows(IllegalStateException.class, () -> GuProperties.of(Rank.FIVE, GuPath.TIME)
                .dayBar(20, 10, 3).dailyBar(5, 2, 2).validate("stores_days"));
    }

    @Test
    @DisplayName("effect and item cooldowns can be configured independently")
    void cooldownsAreIndependent() {
        GuProperties guProperties = GuProperties.of(Rank.THREE, GuPath.STRENGTH).cooldown(600, 20);
        assertEquals(600, guProperties.getEffectCooldownTicks());
        assertEquals(20, guProperties.getItemCooldownTicks());
    }

    @Test
    @DisplayName("an effect takes its rank's default points on the Gu's own path unless the chain names them")
    void effectPointsDefaultByRank() {
        long[] defaults = new long[Rank.getSettable().length];
        for (int i = 0; i < defaults.length; i++) defaults[i] = GuProperties.getDefaultPoints(Rank.getSettable()[i]);
        assertArrayEquals(new long[]{12L, 48L, 192L, 768L, 3_072L}, defaults);

        GuProperties guProperties = GuProperties.of(Rank.THREE, GuPath.METAL).effect(EffectCarrier.BODY);
        assertEquals(EffectCarrier.BODY, guProperties.getEffectCarrier());
        assertEquals(PathMarks.ofPoints(192L), guProperties.getEffectMarks());
        assertEquals(Map.of(GuPath.METAL, PathMarks.ofPoints(192L)), guProperties.getEffectPaths());
        assertDoesNotThrow(() -> guProperties.validate("bronze_skin_gu_3"));

        GuProperties named = GuProperties.of(Rank.ONE, GuPath.WATER).effect(EffectCarrier.BODY, 20L);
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
        GuProperties guProperties = GuProperties.of(Rank.TWO, GuPath.STRENGTH);
        assertNull(guProperties.getEffectCarrier());
        assertTrue(guProperties.getEffectPaths().isEmpty());
        assertThrows(IllegalStateException.class, () -> guProperties.createEffect(TEST_TYPE,
                ResourceLocation.fromNamespaceAndPath("guzhenren", "instant_gu"), PathEffect.PERMANENT, Unit.INSTANCE));
    }

    @Test
    @DisplayName("a mortal Gu's effect carries points only, any number of them, and never whole marks")
    void mortalEffectCarriesPointsOnly() {
        assertDoesNotThrow(() -> GuProperties.of(Rank.FIVE, GuPath.TIME).effect(EffectCarrier.APERTURE, 1_000_000L)
                .validate("many_points"));
        assertThrows(IllegalStateException.class, () -> GuProperties.of(Rank.FIVE, GuPath.TIME)
                .effect(EffectCarrier.APERTURE, new PathMarks(1L, 5L)).validate("a_whole_mark"));
        assertThrows(IllegalStateException.class, () -> GuProperties.of(Rank.ONE, GuPath.TIME)
                .effect(EffectCarrier.MIND, 0L).validate("no_marks"));
    }

    @Test
    @DisplayName("a Gu with a bar builds the hunger clock from its chain, and one without builds no clock")
    void aBarBuildsTheHungerClock() {
        GuProperties bar = GuProperties.of(Rank.THREE, GuPath.STRENGTH).channel(900, 8, 3);
        assertTrue(bar.getHunger() instanceof GuHunger.HungerBar(int max, int essence, int round)
                && max == 8 && essence == 900 && round == 3);
        assertTrue(bar.isChanneled());
        assertEquals(900, bar.getEssenceCost());
        GuProperties days = GuProperties.of(Rank.THREE, GuPath.STRENGTH).costPerUse(40).dayBar(9, 10, 3);
        assertTrue(days.getHunger() instanceof GuHunger.DayBar(int max, int perDay, int overdraft)
                && max == 9 && perDay == 10 && overdraft == 3);
        assertEquals(40, days.getEssenceCost());
        assertInstanceOf(GuHunger.NoClock.class, GuProperties.of(Rank.THREE, GuPath.STRENGTH).getHunger());
    }

    @Test
    @DisplayName("zero prices are fine")
    void zeroPricesPass() {
        assertDoesNotThrow(() -> GuProperties.of(Rank.ONE, GuPath.STRENGTH).refine(0).costPerUse(0).validate("free"));
    }

    @Test
    @DisplayName("a channel that pours nothing is refused even though zero divides by any hunger")
    void aChannelMustPourSomething() {
        assertThrows(IllegalStateException.class,
                () -> GuProperties.of(Rank.ONE, GuPath.STRENGTH).channel(0, 12, 10).validate("pours_nothing"));
    }
}
