package net.alex.guzhenren.client.input;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MoonBladeTapTest {

    private static final int TAP_TICKS = 5;

    @Test
    @DisplayName("a release on the press tick is a tap")
    void releaseAtOnceIsATap() {
        assertTrue(new MoonBladeTap(TAP_TICKS).isTap());
    }

    @Test
    @DisplayName("a release after four held ticks is still a tap")
    void releaseJustInsideIsATap() {
        MoonBladeTap tap = new MoonBladeTap(TAP_TICKS);
        for (int tick = 1; tick < TAP_TICKS; tick++) tap.hold();
        assertTrue(tap.isTap());
    }

    @Test
    @DisplayName("a hold of five ticks or longer sends nothing on release")
    void longHoldIsNoTap() {
        MoonBladeTap held = new MoonBladeTap(TAP_TICKS);
        for (int tick = 0; tick < TAP_TICKS; tick++) held.hold();
        assertFalse(held.isTap());

        MoonBladeTap longer = new MoonBladeTap(TAP_TICKS);
        for (int tick = 0; tick < 10 * TAP_TICKS; tick++) longer.hold();
        assertFalse(longer.isTap());
    }
}
