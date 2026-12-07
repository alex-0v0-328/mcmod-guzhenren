package net.alex.guzhenren.item.gunext.form.restore;

import java.util.Set;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.PassiveStacking;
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
 * 自力更生形态（自力更生蛊[Self Reliance Gu]）的声明与回血算术：二至四转档位 1 / 2 / 3、每跳 0.03 / 0.04 / 0.05、窗口
 * 15 / 20 / 25 秒、每 5 刻一跳；只启动最高转；冷却 60 秒；表上的行（只被动、无增幅）相配，带主动、灌注或增幅标记点名不搭；
 * 曲线 40% 以下为 1、到 75% 降到 0.25；力量系数 clamp(0.5 + 点数 ÷ 200, 0.5, 1.5)。启动与脉冲见 L2。
 */

class SelfRelianceTest {

    private static final float MAX = 20.0F;
    private static final SelfReliance SECOND = new SelfReliance(1, 0.03F, 15 * 20);
    private static final SelfReliance THIRD = new SelfReliance(2, 0.04F, 20 * 20);
    private static final SelfReliance FOURTH = new SelfReliance(3, 0.05F, 25 * 20);

    private static GuTagSet tags(Set<GuUse> uses, GuAmplify amplify) {
        return new GuTagSet(GuPath.STRENGTH, GuType.SELF_RELIANCE, uses, GuRaise.DAILY_MID, GuTarget.SELF_BODY,
                amplify);
    }

    @Test
    @DisplayName("grades, pulse shares and windows run 1 / 2 / 3, 0.03 / 0.04 / 0.05 and 15 / 20 / 25 seconds")
    void numbersByRank() {
        assertRank(SECOND.getNumbers(Rank.TWO), 1, 0.03, 300);
        assertRank(THIRD.getNumbers(Rank.THREE), 2, 0.04, 400);
        assertRank(FOURTH.getNumbers(Rank.FOUR), 3, 0.05, 500);
    }

    private static void assertRank(EffectNumbers numbers, int grade, double pulse, int ticks) {
        assertEquals(grade, numbers.get("grade"));
        assertEquals(pulse, numbers.get("pulse_heal"), 1.0E-6);
        assertEquals(ticks, numbers.get("duration_ticks"));
        assertEquals(5.0, numbers.get("pulse_ticks"));
    }

    @Test
    @DisplayName("only the highest rank starts, the cooldown is 60 seconds and the marks sit on the body")
    void stackingAndCooldown() {
        assertEquals(PassiveStacking.HIGHEST_ONLY, SECOND.getStacking());
        assertEquals(GuType.SELF_RELIANCE, SECOND.getType());
        assertEquals(60 * 20, GuType.SELF_RELIANCE.getCooldown().getTicks(Rank.TWO));
        assertEquals(60 * 20, GuType.SELF_RELIANCE.getCooldown().getTicks(Rank.FOUR));
        assertEquals(EffectCarrier.BODY, SECOND.getCarrier());
    }

    @Test
    @DisplayName("the passive-only row fits; an active or infused use and any amplify mark do not")
    void mismatch() {
        assertNull(SECOND.getMismatch(Rank.TWO, tags(Set.of(GuUse.PASSIVE), GuAmplify.NONE)));
        assertNotNull(SECOND.getMismatch(Rank.TWO, tags(Set.of(GuUse.PASSIVE, GuUse.ACTIVE), GuAmplify.NONE)));
        assertNotNull(SECOND.getMismatch(Rank.TWO, tags(Set.of(GuUse.ACTIVE), GuAmplify.NONE)));
        assertNotNull(SECOND.getMismatch(Rank.TWO, tags(Set.of(GuUse.PASSIVE), GuAmplify.DURATION)));
    }

    @Test
    @DisplayName("the curve is full to 40 percent and falls to a quarter at 75 percent")
    void curve() {
        assertEquals(1.0F, SelfReliance.getCurve(MAX * 0.10F, MAX));
        assertEquals(1.0F, SelfReliance.getCurve(MAX * 0.40F, MAX));
        assertEquals(0.625F, SelfReliance.getCurve(MAX * 0.575F, MAX), 1.0E-4F);
        assertEquals(0.25F, SelfReliance.getCurve(MAX * 0.75F, MAX), 1.0E-4F);
    }

    @Test
    @DisplayName("the strength factor is 0.5 + points / 200, held between 0.5 and 1.5")
    void strengthFactor() {
        assertEquals(0.5F, SelfReliance.getStrengthFactor(0), 1.0E-6F);
        assertEquals(0.5F, SelfReliance.getStrengthFactor(-40), 1.0E-6F);
        assertEquals(0.75F, SelfReliance.getStrengthFactor(50), 1.0E-6F);
        assertEquals(1.0F, SelfReliance.getStrengthFactor(100), 1.0E-6F);
        assertEquals(1.5F, SelfReliance.getStrengthFactor(200), 1.0E-6F);
        assertEquals(1.5F, SelfReliance.getStrengthFactor(3000), 1.0E-6F);
    }
}
