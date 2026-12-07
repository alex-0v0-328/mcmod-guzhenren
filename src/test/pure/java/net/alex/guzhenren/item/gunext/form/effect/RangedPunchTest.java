package net.alex.guzhenren.item.gunext.form.effect;

import java.util.Set;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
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

/** 空手远程气拳形态：力气蛊三转 60 秒，气拳为空手伤害的一半；表上的行过启动校验，按攻击增幅与无时长的行被拒。 */

class RangedPunchTest {

    private static GuTagSet tags(GuAmplify amplify) {
        return new GuTagSet(GuPath.QI, GuType.RANGED_PUNCH, Set.of(GuUse.ACTIVE), GuRaise.DAILY_MID,
                GuTarget.SELF_BODY, amplify);
    }

    @Test
    @DisplayName("the Strength Qi Gu opens half-fist ranged punches for 60 s")
    void theNumbers() {
        EffectNumbers numbers = new RangedPunch(1_200).getNumbers(Rank.THREE);
        assertEquals(1_200.0, numbers.get(RangedPunch.DURATION_TICKS));
        assertEquals(0.5, numbers.get(RangedPunch.RANGED_FACTOR), 1.0E-9);
    }

    @Test
    @DisplayName("the table's row passes; an attack mark or no time is refused")
    void theStartupCheck() {
        assertNull(new RangedPunch(1_200).getMismatch(Rank.THREE, tags(GuAmplify.DURATION)));
        assertNotNull(new RangedPunch(1_200).getMismatch(Rank.THREE, tags(GuAmplify.ATTACK)));
        assertNotNull(new RangedPunch(0).getMismatch(Rank.THREE, tags(GuAmplify.DURATION)));
    }
}
