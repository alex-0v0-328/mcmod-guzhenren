package net.alex.guzhenren.item.gunext.form.movement;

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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 冲撞形态：再催时只有身上更高档的同种增益才拒绝（同档取较晚到期、高档顶替由 {@code TimedEffects.grantBuff} 判）；
 * 横冲直撞五转的具名数值（90 秒、等级 4）与默认道痕（三转 192 点）；表上的行过启动校验，非主动、按攻击或护盾增幅、无
 * 时长的行被拒。
 */

class CrashTest {

    private static GuTagSet tags(Set<GuUse> uses, GuAmplify amplify) {
        return new GuTagSet(GuPath.STRENGTH, GuType.CRASH, uses, GuRaise.DAILY_MID, GuTarget.SELF_BODY, amplify);
    }

    @Test
    @DisplayName("only a higher grade on the body refuses a recast; the same or a lower one lets it through")
    void aHigherGradeOutranksARecast() {
        assertTrue(Crash.isOutranked(4, 3));
        assertTrue(Crash.isOutranked(3, 0));
        assertFalse(Crash.isOutranked(3, 3));
        assertFalse(Crash.isOutranked(0, 0));
        assertFalse(Crash.isOutranked(3, 4));
    }

    @Test
    @DisplayName("the rank-five Charging Crash Gu runs 90 s at grade 4 and carries the default marks")
    void theNumbers() {
        Crash charging = new Crash(Crash.Axis.EVERY_WAY, 4, 1_800);
        EffectNumbers numbers = charging.getNumbers(Rank.FIVE);
        assertEquals(1_800.0, numbers.get(Crash.DURATION_TICKS));
        assertEquals(4.0, numbers.get(Crash.AMPLIFIER));
        assertEquals(PathMarks.ofPoints(192L), new Crash(Crash.Axis.LEFT_RIGHT, 0, 1_200).getEffectMarks(Rank.THREE));
        assertEquals(GuType.CRASH, charging.getType());
    }

    @Test
    @DisplayName("the table's rows pass; a passive row, an attack or shield mark and no time are refused")
    void theStartupCheck() {
        Crash crash = new Crash(Crash.Axis.FORWARD_BACK, 0, 1_200);
        assertNull(crash.getMismatch(Rank.THREE, tags(Set.of(GuUse.ACTIVE), GuAmplify.DURATION)));
        assertNull(crash.getMismatch(Rank.THREE, tags(Set.of(GuUse.ACTIVE), GuAmplify.NONE)));
        assertNotNull(crash.getMismatch(Rank.THREE, tags(Set.of(GuUse.PASSIVE), GuAmplify.DURATION)));
        assertNotNull(crash.getMismatch(Rank.THREE, tags(Set.of(GuUse.ACTIVE), GuAmplify.ATTACK)));
        assertNotNull(crash.getMismatch(Rank.THREE, tags(Set.of(GuUse.ACTIVE), GuAmplify.SHIELD)));
        assertNotNull(new Crash(Crash.Axis.FORWARD_BACK, 0, 0)
                .getMismatch(Rank.THREE, tags(Set.of(GuUse.ACTIVE), GuAmplify.DURATION)));
    }
}
