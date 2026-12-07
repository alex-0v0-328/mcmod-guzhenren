package net.alex.guzhenren.item.gunext.form.restore;

import java.util.Set;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 回血形态（生机叶蛊[Vitality Leaf Gu]）的声明：一转持续 32 秒、每跳回 1.0 点；一按即用；肉体载体、默认道痕；表上的行
 * （主动 + 一次性、增幅时长）相配，攻击或护盾增幅与缺主动点名不搭。效果本身见 L2。
 */

class HealTest {

    private static final Heal LEAF = new Heal(32 * 20, 1.0F);

    private static GuTagSet tags(Set<GuUse> uses, GuAmplify amplify) {
        return new GuTagSet(GuPath.WOOD, GuType.HEAL, uses, GuRaise.SINGLE_USE, GuTarget.SELF_BODY, amplify);
    }

    @Test
    @DisplayName("the leaf heals 1.0 a pulse for 32 seconds and is pressed once")
    void numbersAndInput() {
        EffectNumbers numbers = LEAF.getNumbers(Rank.ONE);
        assertEquals(640.0, numbers.get("duration_ticks"));
        assertEquals(1.0, numbers.get("heal_per_pulse"));
        assertEquals(GuType.HEAL, LEAF.getType());
        assertEquals(InputProfile.INSTANT, LEAF.getInput());
    }

    @Test
    @DisplayName("the leaf marks the body with the default 12 points at rank one")
    void bodyMarks() {
        assertEquals(EffectCarrier.BODY, LEAF.getCarrier());
        assertEquals(PathMarks.ofPoints(12L), LEAF.getEffectMarks(Rank.ONE));
    }

    @Test
    @DisplayName("the table's row fits; an attack or shield mark and a missing active use do not")
    void mismatch() {
        assertNull(LEAF.getMismatch(Rank.ONE, tags(Set.of(GuUse.ACTIVE, GuUse.CONSUMABLE), GuAmplify.DURATION)));
        assertNull(LEAF.getMismatch(Rank.ONE, tags(Set.of(GuUse.ACTIVE, GuUse.CONSUMABLE), GuAmplify.NONE)));
        assertNotNull(LEAF.getMismatch(Rank.ONE, tags(Set.of(GuUse.ACTIVE, GuUse.CONSUMABLE), GuAmplify.ATTACK)));
        assertNotNull(LEAF.getMismatch(Rank.ONE, tags(Set.of(GuUse.ACTIVE, GuUse.CONSUMABLE), GuAmplify.SHIELD)));
        assertNotNull(LEAF.getMismatch(Rank.ONE, tags(Set.of(GuUse.CONSUMABLE), GuAmplify.DURATION)));
    }
}
