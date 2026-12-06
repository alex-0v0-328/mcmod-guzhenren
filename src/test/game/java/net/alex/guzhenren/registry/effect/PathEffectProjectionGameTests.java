package net.alex.guzhenren.registry.effect;

import java.util.Map;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.path.PathEffectCategory;
import net.alex.guzhenren.gameplay.path.PathEffectType;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 流派效果与其投影的原版药水效果的类别一致：原版 HUD 按药水类别分增益与减益两排，类别不一致会让状态栏排位与 B 面板分组相
 * 反。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PathEffectProjectionGameTests {

    private PathEffectProjectionGameTests() {}

    // The vanilla effect each dynamically projecting type shows; a timed buff carries its own effect and is left out.
    private static final Map<PathEffectType<?>, Holder<MobEffect>> PROJECTED = Map.of(
            ModPathEffectTypes.CASUAL_THOUGHT, ModEffects.CASUAL_GU,
            ModPathEffectTypes.MALICIOUS_THOUGHT, ModEffects.MALICIOUS_THOUGHT_GU,
            ModPathEffectTypes.SELF_RELIANCE, ModEffects.SELF_RELIANCE_GU,
            ModPathEffectTypes.HARDSHIP_STRENGTH, ModEffects.HARDSHIP_STRENGTH_GU,
            ModPathEffectTypes.BIG_STRENGTH, ModEffects.BIG_STRENGTH_GU,
            ModPathEffectTypes.WATCH_RATE, ModEffects.SECOND_WATCH_GU,
            ModPathEffectTypes.LIQUOR_DISTILLING, ModEffects.LIQUOR_WORM);

    @GameTest(template = "empty9x9x9")
    public static void aProjectedPathEffectSharesItsVanillaEffectsCategory(GameTestHelper helper) {
        for (PathEffectType<?> type : ModPathEffectTypes.getAll()) {
            if (!type.projects() || type == ModPathEffectTypes.BUFF) continue;

            Holder<MobEffect> shown = type.getIcon() != null ? type.getIcon() : assertNotNull(PROJECTED.get(type),
                    () -> type.getId() + " projects an effect no test names");
            assertEquals(getExpected(type.getCategory()), shown.value().getCategory(),
                    type.getId() + " shows a vanilla effect of another category");
        }
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void littleLightShowsItsOwnIconAndTheAmplifyBoostShowsNone(GameTestHelper helper) {
        assertTrue(ModPathEffectTypes.LITTLE_LIGHT.projects(), "the little light shows no icon");
        assertEquals(ModEffects.LITTLE_LIGHT_GU, ModPathEffectTypes.LITTLE_LIGHT.getIcon());
        assertFalse(ModPathEffectTypes.AMPLIFY_BOOST.projects(), "the amplify boost shows an icon");
        assertEquals(ModEffects.VITALITY_LEAF_GU, ModPathEffectTypes.VITALITY_LEAF.getIcon());
        helper.succeed();
    }

    private static MobEffectCategory getExpected(PathEffectCategory category) {
        return category == PathEffectCategory.HARMFUL ? MobEffectCategory.HARMFUL : MobEffectCategory.BENEFICIAL;
    }
}
