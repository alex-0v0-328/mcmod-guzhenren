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
 * 精炼空窍真元形态（酒虫一族）的声明：表上的行（一至四转食道、主动、按天计中频吃酒、作用自身空窍、无增幅标记）过启动校验；
 * 按住催动；持续一个游戏日（24,000 刻）；图标档位 = 转数减一；肉体载体（现状）、默认道痕；增幅攻击或护盾的行被拒。
 */

class EssenceRefineTest {

    private static final TagKey<Item> LIQUOR = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("guzhenren", "liquor_feed"));

    private static GuRow row(Rank rank, GuAmplify amplify) {
        return GuRow.of(rank, GuPath.FOOD).type(new EssenceRefine(Ticks.DAY)).use(GuUse.ACTIVE)
                .raise(GuRaise.DAILY_MID).food(LIQUOR).target(GuTarget.SELF_APERTURE).amplify(amplify);
    }

    @Test
    @DisplayName("the four liquor worm rows as the table declares them pass the startup check")
    void tableRowsPass() {
        for (Rank rank : new Rank[] {Rank.ONE, Rank.TWO, Rank.THREE, Rank.FOUR}) {
            assertDoesNotThrow(() -> row(rank, GuAmplify.NONE).validate("liquor_worm"));
        }
    }

    @Test
    @DisplayName("a liquor worm is held, refines for one day and shows its rank minus one as the icon tier")
    void declaration() {
        EssenceRefine form = new EssenceRefine(Ticks.DAY);
        assertSame(GuType.ESSENCE_REFINE, form.getType());
        assertSame(InputProfile.HOLD, form.getInput());
        assertEquals(24_000.0, form.getNumbers(Rank.ONE).get("duration_ticks"));
        assertEquals(0.0, form.getNumbers(Rank.ONE).get("tier"));
        assertEquals(3.0, form.getNumbers(Rank.FOUR).get("tier"));
        assertSame(EffectCarrier.BODY, form.getCarrier());
        assertEquals(PathMarks.ofPoints(12L), form.getEffectMarks(Rank.ONE));
        assertEquals(PathMarks.ofPoints(768L), form.getEffectMarks(Rank.FOUR));
    }

    @Test
    @DisplayName("a liquor worm amplified on its shield is refused")
    void mismatches() {
        assertThrows(IllegalStateException.class, () -> row(Rank.ONE, GuAmplify.SHIELD).validate("liquor_worm_1"));
    }
}
