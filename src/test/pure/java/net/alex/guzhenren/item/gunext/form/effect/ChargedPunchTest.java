package net.alex.guzhenren.item.gunext.form.effect;

import java.util.Set;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 蓄力一拳形态：蓄力蛊三转 60 秒、惯力蛊四转 75 秒且可移动蓄力，默认道痕（三转 192 点）；表上的行过启动校验，非主动与按
 * 护盾增幅的行被拒。
 */

class ChargedPunchTest {

    private static GuTagSet tags(Set<GuUse> uses, GuAmplify amplify) {
        return new GuTagSet(GuPath.STRENGTH, GuType.CHARGED_PUNCH, uses, GuRaise.DAILY_MID, GuTarget.SELF_BODY,
                amplify);
    }

    @Test
    @DisplayName("the Store Strength Gu charges standing for 60 s, the Habitual Strength Gu on the move for 75 s")
    void theNumbers() {
        ChargedPunch store = new ChargedPunch(false, 1_200);
        ChargedPunch habitual = new ChargedPunch(true, 1_500);
        assertFalse(store.isMobile());
        assertTrue(habitual.isMobile());
        assertEquals(1_200.0, store.getNumbers(Rank.THREE).get(ChargedPunch.DURATION_TICKS));
        assertEquals(1_500.0, habitual.getNumbers(Rank.FOUR).get(ChargedPunch.DURATION_TICKS));
        assertEquals(PathMarks.ofPoints(192L), store.getEffectMarks(Rank.THREE));
    }

    @Test
    @DisplayName("the table's rows pass; a passive row or a shield mark is refused")
    void theStartupCheck() {
        ChargedPunch store = new ChargedPunch(false, 1_200);
        assertNull(store.getMismatch(Rank.THREE, tags(Set.of(GuUse.ACTIVE), GuAmplify.DURATION)));
        assertNotNull(store.getMismatch(Rank.THREE, tags(Set.of(GuUse.PASSIVE), GuAmplify.DURATION)));
        assertNotNull(store.getMismatch(Rank.THREE, tags(Set.of(GuUse.ACTIVE), GuAmplify.SHIELD)));
    }
}
