package net.alex.guzhenren.item.gunext.form.attack.moonblade;

import net.alex.guzhenren.item.gunext.form.CastContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** 月刃驱动的寻标距离：客户端寻标 24 格（直线月刃全程），服务端复验放宽到 26 格，无目标记为 -1（{@code effect-numbers} 锁定节）。 */

class MoonBladeDriveTest {

    @Test
    @DisplayName("the client aims 24 blocks out, the server checks within 26, and no target is -1")
    void aimRanges() {
        assertEquals(24.0, MoonBladeDrive.AIM_RANGE, 1.0E-9);
        assertEquals(26.0, MoonBladeDrive.AIM_CHECK_RANGE, 1.0E-9);
        assertEquals(-1, MoonBladeDrive.NO_TARGET);
        assertEquals(CastContext.NO_ARGUMENT, MoonBladeDrive.NO_TARGET, "no target is the in-place no argument");
    }
}
