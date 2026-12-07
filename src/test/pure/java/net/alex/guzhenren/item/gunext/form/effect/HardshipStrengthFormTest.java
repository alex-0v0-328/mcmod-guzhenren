package net.alex.guzhenren.item.gunext.form.effect;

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
 * 苦力形态（苦力蛊[Hardship Strength Gu]）的声明：四转窗口 25 秒、生命低于 75% 才启动；只启动最高转；冷却 60 秒（旧码 25
 * 秒，规则落差）；表上的行（只被动、无增幅）相配，带主动或增幅标记点名不搭。伤势档位算术见玩法层同名测试，启动见 L2。
 */

class HardshipStrengthFormTest {

    private static final HardshipStrengthForm HARDSHIP = new HardshipStrengthForm(25 * 20);

    private static GuTagSet tags(Set<GuUse> uses, GuAmplify amplify) {
        return new GuTagSet(GuPath.STRENGTH, GuType.HARDSHIP_STRENGTH, uses, GuRaise.DAILY_MID, GuTarget.SELF_BODY,
                amplify);
    }

    @Test
    @DisplayName("the window is 25 seconds and opens under three quarters of the health")
    void numbers() {
        EffectNumbers numbers = HARDSHIP.getNumbers(Rank.FOUR);
        assertEquals(500.0, numbers.get("duration_ticks"));
        assertEquals(0.75, numbers.get("start_below"), 1.0E-6);
    }

    @Test
    @DisplayName("only the highest rank starts, the cooldown is 60 seconds and the marks sit on the body")
    void stackingAndCooldown() {
        assertEquals(GuType.HARDSHIP_STRENGTH, HARDSHIP.getType());
        assertEquals(PassiveStacking.HIGHEST_ONLY, HARDSHIP.getStacking());
        assertEquals(60 * 20, GuType.HARDSHIP_STRENGTH.getCooldown().getTicks(Rank.FOUR));
        assertEquals(EffectCarrier.BODY, HARDSHIP.getCarrier());
    }

    @Test
    @DisplayName("the passive-only row fits; an active use and any amplify mark do not")
    void mismatch() {
        assertNull(HARDSHIP.getMismatch(Rank.FOUR, tags(Set.of(GuUse.PASSIVE), GuAmplify.NONE)));
        assertNotNull(HARDSHIP.getMismatch(Rank.FOUR, tags(Set.of(GuUse.PASSIVE, GuUse.ACTIVE), GuAmplify.NONE)));
        assertNotNull(HARDSHIP.getMismatch(Rank.FOUR, tags(Set.of(GuUse.PASSIVE), GuAmplify.ATTACK)));
    }
}
