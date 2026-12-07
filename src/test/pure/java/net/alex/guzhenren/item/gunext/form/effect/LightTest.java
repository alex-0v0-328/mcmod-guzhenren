package net.alex.guzhenren.item.gunext.form.effect;

import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 发光形态（小光蛊）的声明：表上的行（一转光道、主动、按天计中频吃萤石粉、作用自身肉体、增幅时长）过启动校验；按住催动；
 * 持续 120 秒；肉体载体、默认 12 点道痕；增幅护盾的行被拒。
 */

class LightTest {

    private static final TagKey<Item> GLOWSTONE = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("guzhenren", "little_light_feed"));
    private static final int LIGHT_TICKS = 120 * Ticks.SECOND;

    private static GuRow row(GuAmplify amplify) {
        return GuRow.of(Rank.ONE, GuPath.LIGHT).type(new Light(LIGHT_TICKS)).use(GuUse.ACTIVE)
                .raise(GuRaise.DAILY_MID).food(GLOWSTONE).target(GuTarget.SELF_BODY).amplify(amplify);
    }

    @Test
    @DisplayName("the little light row as the table declares it passes the startup check")
    void tableRowPasses() {
        assertDoesNotThrow(() -> row(GuAmplify.DURATION).validate("little_light_gu_1"));
    }

    @Test
    @DisplayName("the little light is held, lasts 120 seconds and marks the body with 12 points")
    void declaration() {
        Light form = new Light(LIGHT_TICKS);
        assertSame(GuType.LIGHT, form.getType());
        assertSame(InputProfile.HOLD, form.getInput());
        assertEquals(2_400.0, form.getNumbers(Rank.ONE).get("duration_ticks"));
        assertSame(EffectCarrier.BODY, form.getCarrier());
        assertEquals(PathMarks.ofPoints(12L), form.getEffectMarks(Rank.ONE));
    }

    @Test
    @DisplayName("a little light amplified on its shield is refused")
    void mismatches() {
        assertThrows(IllegalStateException.class, () -> row(GuAmplify.SHIELD).validate("little_light_gu_1"));
    }
}
