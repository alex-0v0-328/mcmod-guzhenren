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
import net.minecraft.core.Holder;
import net.minecraft.world.effect.MobEffect;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 临时兽力增幅形态：花豕蛊 24 点、蛮力天牛蛊 40 点，按 1 点 = 2 道痕点写进效果（48 / 80 点），一转 30 秒；表上的行过启动
 * 校验，非力道流派、非主动、按攻击增幅、无点数或无时长的行被拒。
 * <ul>
 *   <li>L1 不载注册表：限时增益以空的直接持有者代替（形态构造与声明都不读它）。</li>
 * </ul>
 */

class TemporaryBeastStrengthTest {

    private static final Holder<MobEffect> NO_EFFECT = Holder.direct(null);

    private static GuTagSet tags(GuPath path, Set<GuUse> uses, GuAmplify amplify) {
        return new GuTagSet(path, GuType.TEMPORARY_BEAST_STRENGTH, uses, GuRaise.DAILY_MID, GuTarget.SELF_BODY,
                amplify);
    }

    @Test
    @DisplayName("the Flower Boar lends 24 points as 48 mark points and the Longhorn Beetle 40 as 80, for 30 s")
    void theNumbers() {
        TemporaryBeastStrength boar = new TemporaryBeastStrength(NO_EFFECT, 24, 600);
        EffectNumbers numbers = boar.getNumbers(Rank.ONE);
        assertEquals(24.0, numbers.get(TemporaryBeastStrength.POINTS));
        assertEquals(600.0, numbers.get(TemporaryBeastStrength.DURATION_TICKS));
        assertEquals(PathMarks.ofPoints(48L), boar.getEffectMarks(Rank.ONE));
        assertEquals(PathMarks.ofPoints(80L), new TemporaryBeastStrength(NO_EFFECT, 40, 600).getEffectMarks(Rank.ONE));
    }

    @Test
    @DisplayName("the table's rows pass; another path, a passive row, an attack mark, no points or no time are refused")
    void theStartupCheck() {
        TemporaryBeastStrength boar = new TemporaryBeastStrength(NO_EFFECT, 24, 600);
        Set<GuUse> active = Set.of(GuUse.ACTIVE);
        assertNull(boar.getMismatch(Rank.ONE, tags(GuPath.STRENGTH, active, GuAmplify.DURATION)));
        assertNotNull(boar.getMismatch(Rank.ONE, tags(GuPath.QI, active, GuAmplify.DURATION)));
        assertNotNull(boar.getMismatch(Rank.ONE, tags(GuPath.STRENGTH, Set.of(GuUse.PASSIVE), GuAmplify.DURATION)));
        assertNotNull(boar.getMismatch(Rank.ONE, tags(GuPath.STRENGTH, active, GuAmplify.ATTACK)));
        assertNotNull(new TemporaryBeastStrength(NO_EFFECT, 0, 600)
                .getMismatch(Rank.ONE, tags(GuPath.STRENGTH, active, GuAmplify.DURATION)));
        assertNotNull(new TemporaryBeastStrength(NO_EFFECT, 24, 0)
                .getMismatch(Rank.ONE, tags(GuPath.STRENGTH, active, GuAmplify.DURATION)));
    }
}
