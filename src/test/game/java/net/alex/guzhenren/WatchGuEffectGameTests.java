package net.alex.guzhenren;

import net.alex.guzhenren.effect.timed.WatchGuEffect;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WatchGuEffectGameTests {

    private WatchGuEffectGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void secondWatchCapsAtFourfoldTime(GameTestHelper helper) {
        WatchGuEffect effect = effect(2, 2);

        assertEquals(0, effect.getNextAmplifier(-1));
        assertEquals(1, effect.getNextAmplifier(0));
        assertEquals(1, effect.getNextAmplifier(1));
        assertEquals(2, effect.timeRate(0));
        assertEquals(4, effect.timeRate(1));
        assertEquals(4, effect.timeRate(99));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void thirdWatchCompoundsToNinefoldTimeAtTwoLayers(GameTestHelper helper) {
        WatchGuEffect effect = effect(3, 2);

        assertEquals(0, effect.getNextAmplifier(-1));
        assertEquals(1, effect.getNextAmplifier(0));
        assertEquals(1, effect.getNextAmplifier(1));
        assertEquals(3, effect.timeRate(0));
        assertEquals(9, effect.timeRate(1));
        assertEquals(9, effect.timeRate(99));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theRegisteredWatchesCapAtTwoLayersForFourfoldAndNinefoldTime(GameTestHelper helper) {
        WatchGuEffect second = ModEffects.SECOND_WATCH_GU.get();
        WatchGuEffect third = ModEffects.THIRD_WATCH_GU.get();

        assertEquals(2, second.timeRate(0));
        assertEquals(4, second.timeRate(1));
        assertEquals(1, second.getNextAmplifier(1));
        assertEquals(3, third.timeRate(0));
        assertEquals(9, third.timeRate(1));
        assertEquals(1, third.getNextAmplifier(1));
        helper.succeed();
    }

    private static WatchGuEffect effect(int ratePerLayer, int maxLayers) {
        return new WatchGuEffect(MobEffectCategory.BENEFICIAL, 0xFFFFFF, ratePerLayer, maxLayers);
    }
}
