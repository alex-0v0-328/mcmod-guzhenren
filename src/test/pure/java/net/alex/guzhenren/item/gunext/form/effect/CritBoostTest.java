package net.alex.guzhenren.item.gunext.form.effect;

import java.util.Set;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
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
 * 限时暴击率提升形态：全力以赴蛊三 / 四 / 五转暴击率 80% / 90% / 100%、增益等级 2 / 3 / 4；三至五转的行过启动校验，二转
 * 与按攻击增幅的行被拒。
 */

class CritBoostTest {

    private static GuTagSet tags(GuAmplify amplify) {
        return new GuTagSet(GuPath.STRENGTH, GuType.CRIT_BOOST, Set.of(GuUse.ACTIVE), GuRaise.DAILY_MID,
                GuTarget.SELF_BODY, amplify);
    }

    @Test
    @DisplayName("ranks three to five raise the crit chance to 80, 90 and 100 percent at grades 2 to 4")
    void theGrades() {
        CritBoost boost = new CritBoost(1_200);
        assertEquals(0.80, boost.getNumbers(Rank.THREE).get(CritBoost.CRIT_CHANCE), 1.0E-6);
        assertEquals(0.90, boost.getNumbers(Rank.FOUR).get(CritBoost.CRIT_CHANCE), 1.0E-6);
        assertEquals(1.00, boost.getNumbers(Rank.FIVE).get(CritBoost.CRIT_CHANCE), 1.0E-6);
        assertEquals(1_200.0, boost.getNumbers(Rank.THREE).get(CritBoost.DURATION_TICKS));
        assertEquals(2, CritBoost.getTier(Rank.THREE));
        assertEquals(3, CritBoost.getTier(Rank.FOUR));
        assertEquals(4, CritBoost.getTier(Rank.FIVE));
    }

    @Test
    @DisplayName("rows of ranks three to five pass; rank two and an attack mark are refused")
    void theStartupCheck() {
        CritBoost boost = new CritBoost(1_200);
        assertNull(boost.getMismatch(Rank.THREE, tags(GuAmplify.DURATION)));
        assertNull(boost.getMismatch(Rank.FIVE, tags(GuAmplify.DURATION)));
        assertNotNull(boost.getMismatch(Rank.TWO, tags(GuAmplify.DURATION)));
        assertNotNull(boost.getMismatch(Rank.THREE, tags(GuAmplify.ATTACK)));
        assertNotNull(new CritBoost(0).getMismatch(Rank.THREE, tags(GuAmplify.DURATION)));
    }
}
