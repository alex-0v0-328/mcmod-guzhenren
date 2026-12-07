package net.alex.guzhenren.item.gunext.form.effect;

import java.util.Set;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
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
 * 限时力量点增幅形态：大力蛊二转 32 点（64 道痕点）、45 秒；表上的行过启动校验，非力道流派、按护盾增幅、无点数的行被拒。
 */

class TemporaryStrengthTest {

    private static GuTagSet tags(GuPath path, GuAmplify amplify) {
        return new GuTagSet(path, GuType.TEMPORARY_STRENGTH, Set.of(GuUse.ACTIVE), GuRaise.DAILY_MID,
                GuTarget.SELF_BODY, amplify);
    }

    @Test
    @DisplayName("the Big Strength Gu lends 32 points as 64 mark points for 45 s")
    void theNumbers() {
        TemporaryStrength big = new TemporaryStrength(32, 900);
        EffectNumbers numbers = big.getNumbers(Rank.TWO);
        assertEquals(32.0, numbers.get(TemporaryStrength.POINTS));
        assertEquals(900.0, numbers.get(TemporaryStrength.DURATION_TICKS));
        assertEquals(PathMarks.ofPoints(64L), big.getEffectMarks(Rank.TWO));
    }

    @Test
    @DisplayName("the table's row passes; another path, a shield mark or no points are refused")
    void theStartupCheck() {
        TemporaryStrength big = new TemporaryStrength(32, 900);
        assertNull(big.getMismatch(Rank.TWO, tags(GuPath.STRENGTH, GuAmplify.DURATION)));
        assertNotNull(big.getMismatch(Rank.TWO, tags(GuPath.METAL, GuAmplify.DURATION)));
        assertNotNull(big.getMismatch(Rank.TWO, tags(GuPath.STRENGTH, GuAmplify.SHIELD)));
        assertNotNull(new TemporaryStrength(0, 900).getMismatch(Rank.TWO, tags(GuPath.STRENGTH, GuAmplify.DURATION)));
    }
}
