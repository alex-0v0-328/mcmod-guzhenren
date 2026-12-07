package net.alex.guzhenren.item.gunext.form.attack;

import java.util.Set;
import net.alex.guzhenren.entity.projectile.MoonBladeEntity;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.shared.PathEffectForm;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 月刃形态：三只月刃蛊的伤害 6 / 18 / 54 与血月刃流血 5 秒（{@code effect-numbers} 月刃节）；形态为月刃、走自带输入链、
 * 不挂流派效果；表上三行（主动、高频、单体、攻击增幅）过启动校验，非主动、非攻击增幅与零伤害被点名拒绝。
 */

class MoonBladeTest {

    private static final TagKey<Item> FOOD = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("guzhenren", "test_feed"));

    private static GuTagSet tags(GuAmplify amplify, GuUse... uses) {
        return new GuTagSet(GuPath.MOON, GuType.MOON_BLADE, Set.of(uses), GuRaise.DAILY_HIGH, GuTarget.SINGLE,
                amplify);
    }

    private static GuRow row(Rank rank, GuPath path, MoonBlade form) {
        return GuRow.of(rank, path).type(form).use(GuUse.ACTIVE).raise(GuRaise.DAILY_HIGH).food(FOOD)
                .target(GuTarget.SINGLE).amplify(GuAmplify.ATTACK);
    }

    @Test
    @DisplayName("the three moon blades hit for 6, 18 and 54, and only the blood moon bleeds, for 5 seconds")
    void numbers() {
        EffectNumbers moonlight = new MoonBlade(MoonBladeEntity.Variant.MOONLIGHT, 6.0F).getNumbers(Rank.ONE);
        EffectNumbers moonglow = new MoonBlade(MoonBladeEntity.Variant.MOONGLOW, 18.0F).getNumbers(Rank.TWO);
        EffectNumbers blood = new MoonBlade(MoonBladeEntity.Variant.BLOOD, 54.0F).getNumbers(Rank.THREE);

        assertEquals(6.0, moonlight.get(MoonBlade.DAMAGE));
        assertEquals(18.0, moonglow.get(MoonBlade.DAMAGE));
        assertEquals(54.0, blood.get(MoonBlade.DAMAGE));
        assertEquals(100.0, blood.get(MoonBlade.BLEEDING_TICKS));
        assertFalse(moonlight.has(MoonBlade.BLEEDING_TICKS));
        assertFalse(moonglow.has(MoonBlade.BLEEDING_TICKS));
    }

    @Test
    @DisplayName("a moon blade is its own sub-form, cast through its own input chain, and writes no path effect")
    void declaration() {
        MoonBlade form = new MoonBlade(MoonBladeEntity.Variant.MOONLIGHT, 6.0F);

        assertEquals(GuType.MOON_BLADE, form.getType());
        assertEquals(InputProfile.OWN_CHAIN, form.getInput());
        assertNull(form.getEffectKey());
        assertFalse(PathEffectForm.class.isAssignableFrom(form.getClass()));
        assertEquals(MoonBladeEntity.Variant.MOONLIGHT, form.getVariant());
    }

    @Test
    @DisplayName("the table's three moon blade rows pass the startup check")
    void tableRowsPass() {
        assertDoesNotThrow(() -> row(Rank.ONE, GuPath.MOON,
                new MoonBlade(MoonBladeEntity.Variant.MOONLIGHT, 6.0F)).validate("moonlight_gu_1"));
        assertDoesNotThrow(() -> row(Rank.TWO, GuPath.MOON,
                new MoonBlade(MoonBladeEntity.Variant.MOONGLOW, 18.0F)).validate("moonglow_gu_2"));
        assertDoesNotThrow(() -> row(Rank.THREE, GuPath.BLOOD,
                new MoonBlade(MoonBladeEntity.Variant.BLOOD, 54.0F)).validate("blood_moon_gu_3"));
        assertNull(new MoonBlade(MoonBladeEntity.Variant.MOONLIGHT, 6.0F)
                .getMismatch(Rank.ONE, tags(GuAmplify.NONE, GuUse.ACTIVE)));
    }

    @Test
    @DisplayName("a moon blade that is not active, is amplified on shields or durations, or deals nothing is refused")
    void mismatches() {
        MoonBlade form = new MoonBlade(MoonBladeEntity.Variant.MOONLIGHT, 6.0F);

        assertNotNull(form.getMismatch(Rank.ONE, tags(GuAmplify.ATTACK, GuUse.PASSIVE)));
        assertNotNull(form.getMismatch(Rank.ONE, tags(GuAmplify.SHIELD, GuUse.ACTIVE)));
        assertNotNull(form.getMismatch(Rank.ONE, tags(GuAmplify.DURATION, GuUse.ACTIVE)));
        assertNotNull(new MoonBlade(MoonBladeEntity.Variant.MOONLIGHT, 0.0F)
                .getMismatch(Rank.ONE, tags(GuAmplify.ATTACK, GuUse.ACTIVE)));

        String message = assertThrows(IllegalStateException.class, () -> row(Rank.ONE, GuPath.MOON,
                new MoonBlade(MoonBladeEntity.Variant.MOONLIGHT, 0.0F)).validate("moonlight_gu_1")).getMessage();
        assertTrue(message.contains("'moonlight_gu_1'") && message.contains("no damage"), message);
    }
}
