package net.alex.guzhenren;

import net.alex.guzhenren.effect.timed.WatchGuEffect;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WatchGuEffectGameTests {

    private WatchGuEffectGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void theRegisteredWatchesCapAtTwoLayersForFourfoldAndNinefoldTime(GameTestHelper helper) {
        assertWatch(ModEffects.SECOND_WATCH_GU.get(), "the second watch", 2, 4);
        assertWatch(ModEffects.THIRD_WATCH_GU.get(), "the third watch", 3, 9);
        helper.succeed();
    }

    private static void assertWatch(WatchGuEffect effect, String name, long oneLayer, long twoLayers) {
        assertEquals(0, effect.getNextAmplifier(-1), name + " does not start at one layer");
        assertEquals(1, effect.getNextAmplifier(0), name + " does not stack a second layer");
        assertEquals(1, effect.getNextAmplifier(1), name + " stacks past two layers");
        assertEquals(oneLayer, effect.timeRate(0), name + " runs at the wrong rate on one layer");
        assertEquals(twoLayers, effect.timeRate(1), name + " runs at the wrong rate on two layers");
        assertEquals(twoLayers, effect.timeRate(99), name + " runs past its two-layer rate");
    }
}
