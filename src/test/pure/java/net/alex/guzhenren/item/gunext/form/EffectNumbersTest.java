package net.alex.guzhenren.item.gunext.form;

import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 形态具名数值与输入防抖：按写入先后保序、同名覆盖、副本不可变、读缺项抛异常；一次性蛊的防连点为 0.5 秒，其余操作方式
 * 不防抖。
 */

class EffectNumbersTest {

    @Test
    @DisplayName("numbers keep their order, a later write wins, and a copy leaves the original alone")
    void namedNumbers() {
        EffectNumbers base = EffectNumbers.EMPTY.with("damage", 6.0).with("duration", 600);
        EffectNumbers changed = base.with("damage", 18.0);
        assertEquals(List.of("damage", "duration"), changed.getNames());
        assertEquals(18.0, changed.get("damage"));
        assertEquals(6.0, base.get("damage"));
        assertTrue(base.has("duration"));
        assertFalse(EffectNumbers.EMPTY.has("damage"));
        assertThrows(UnsupportedOperationException.class, () -> base.values().put("radius", 3.0));
    }

    @Test
    @DisplayName("reading a number the sub-form never named throws instead of reading zero")
    void missingNumberThrows() {
        assertThrows(IllegalArgumentException.class, () -> EffectNumbers.EMPTY.get("damage"));
    }

    @Test
    @DisplayName("only the instant input debounces, for half a second")
    void debounce() {
        for (InputProfile input : InputProfile.values()) {
            assertEquals(input == InputProfile.INSTANT ? 10 : 0, input.getDebounceTicks(), input.name());
        }
    }
}
