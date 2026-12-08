package net.alex.guzhenren.item.gu.form.attack.moonblade;

import net.alex.guzhenren.entity.projectile.MoonBladeEntity.Variant;
import net.alex.guzhenren.item.gu.form.CastContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 月刃的最长飞行距离与寻标距离（{@code 蛊虫-3 单蛊数据} 月刃节）：月光 24、月芒 36、血月 48 格，每 tick 1.5 格即直飞
 * 16 / 24 / 32 tick，锁定弧线上限再加 4 tick；客户端寻标取最长飞行距离，服务端复验放宽 2 格，无目标记为 -1。
 */

class MoonBladeDriveTest {

    @Test
    @DisplayName("moonlight, moonglow and blood moon blades fly 24, 36 and 48 blocks")
    void maxDistances() {
        assertEquals(24, Variant.MOONLIGHT.maxDistance());
        assertEquals(36, Variant.MOONGLOW.maxDistance());
        assertEquals(48, Variant.BLOOD.maxDistance());
        assertEquals(16, Variant.MOONLIGHT.lifetimeTicks());
        assertEquals(24, Variant.MOONGLOW.lifetimeTicks());
        assertEquals(32, Variant.BLOOD.lifetimeTicks());
        assertEquals(20, Variant.MOONLIGHT.maxArcFlightTicks());
        assertEquals(36, Variant.BLOOD.maxArcFlightTicks());
    }

    @Test
    @DisplayName("the client aims as far as the blade flies, the server checks 2 blocks more, and no target is -1")
    void aimRanges() {
        assertEquals(24.0, MoonBladeDrive.aimRange(Variant.MOONLIGHT), 1.0E-9);
        assertEquals(48.0, MoonBladeDrive.aimRange(Variant.BLOOD), 1.0E-9);
        assertEquals(26.0, MoonBladeDrive.aimCheckRange(Variant.MOONLIGHT), 1.0E-9);
        assertEquals(50.0, MoonBladeDrive.aimCheckRange(Variant.BLOOD), 1.0E-9);
        assertEquals(-1, MoonBladeDrive.NO_TARGET);
        assertEquals(CastContext.NO_ARGUMENT, MoonBladeDrive.NO_TARGET, "no target is the in-place no argument");
    }
}
