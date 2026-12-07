package net.alex.guzhenren.item.gunext.form.defense;

import java.util.Set;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.ShieldType;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 护盾形态：天蓬蛊[Heavenly Mugwort Gu]护盾 180 点、持续 120 秒，与三转冷却 {@code 30 × (R + 1)} = 120 秒相同（表与
 * {@code effect-numbers} 护盾节）；形态键为护盾种类，载体肉体、道痕默认 192 点；表上一行（水道、主动、中频、自身肉体、护盾
 * 增幅）过启动校验，非主动、攻击增幅、零点数与零时长被点名拒绝。
 */

class ShieldTest {

    private static final TagKey<Item> FOOD = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("guzhenren", "test_feed"));
    private static final int MUGWORT_TICKS = 120 * Ticks.SECOND;

    private static Shield mugwort() { return new Shield(ShieldType.HEAVENLY_MUGWORT, 180.0F, MUGWORT_TICKS); }

    private static GuTagSet tags(GuAmplify amplify, GuUse... uses) {
        return new GuTagSet(GuPath.WATER, GuType.SHIELD, Set.of(uses), GuRaise.DAILY_MID, GuTarget.SELF_BODY, amplify);
    }

    private static GuRow row(Shield form) {
        return GuRow.of(Rank.THREE, GuPath.WATER).type(form).use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID).food(FOOD)
                .target(GuTarget.SELF_BODY).amplify(GuAmplify.SHIELD);
    }

    @Test
    @DisplayName("the Heavenly Mugwort shield holds 180 points for 120 seconds, as long as its rank-three cooldown")
    void numbers() {
        EffectNumbers numbers = mugwort().getNumbers(Rank.THREE);

        assertEquals(180.0, numbers.get(Shield.POINTS));
        assertEquals(2_400.0, numbers.get(Shield.DURATION));
        assertEquals(2_400, GuType.SHIELD.getCooldown().getTicks(Rank.THREE));
    }

    @Test
    @DisplayName("a shield is keyed by its kind and carried by the body with the default 192 marks at rank three")
    void declaration() {
        Shield form = mugwort();

        assertEquals(GuType.SHIELD, form.getType());
        assertEquals(InputProfile.HOLD, form.getInput());
        assertEquals(ShieldType.HEAVENLY_MUGWORT, form.getEffectKey());
        assertEquals(EffectCarrier.BODY, form.getCarrier());
        assertEquals(PathMarks.ofPoints(192L), form.getEffectMarks(Rank.THREE));
    }

    @Test
    @DisplayName("the table's Heavenly Mugwort row passes the startup check")
    void tableRowPasses() {
        assertDoesNotThrow(() -> row(mugwort()).validate("heavenly_mugwort_gu_3"));
    }

    @Test
    @DisplayName("a shield not active, amplified on anything but shields, or holding nothing for no time is refused")
    void mismatches() {
        Shield form = mugwort();

        assertNotNull(form.getMismatch(Rank.THREE, tags(GuAmplify.SHIELD, GuUse.PASSIVE)));
        assertNotNull(form.getMismatch(Rank.THREE, tags(GuAmplify.ATTACK, GuUse.ACTIVE)));
        assertNotNull(form.getMismatch(Rank.THREE, tags(GuAmplify.DURATION, GuUse.ACTIVE)));
        assertNull(form.getMismatch(Rank.THREE, tags(GuAmplify.NONE, GuUse.ACTIVE)));
        assertNull(form.getMismatch(Rank.THREE, tags(GuAmplify.SHIELD, GuUse.ACTIVE)));
        assertNotNull(new Shield(ShieldType.HEAVENLY_MUGWORT, 0.0F, MUGWORT_TICKS)
                .getMismatch(Rank.THREE, tags(GuAmplify.SHIELD, GuUse.ACTIVE)));

        String message = assertThrows(IllegalStateException.class,
                () -> row(new Shield(ShieldType.HEAVENLY_MUGWORT, 180.0F, 0)).validate("heavenly_mugwort_gu_3"))
                .getMessage();
        assertTrue(message.contains("'heavenly_mugwort_gu_3'") && message.contains("no time"), message);
    }
}
