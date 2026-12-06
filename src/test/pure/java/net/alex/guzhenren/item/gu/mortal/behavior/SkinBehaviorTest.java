package net.alex.guzhenren.item.gu.mortal.behavior;

import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gu.GuProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 皮蛊的时长配置在注册期校验：限时皮（玉皮、白玉）必须声明正数时长，永久皮（铜皮、铁皮）必须声明 0，不符即点名该蛊抛异常。 */

class SkinBehaviorTest {

    private static GuProperties declaring(int durationTicks) {
        return GuProperties.of(Rank.ONE, GuPath.EARTH).duration(durationTicks);
    }

    @Test
    @DisplayName("a timed skin declares its duration and a permanent skin declares none")
    void aSkinMatchingItsDurationPasses() {
        assertDoesNotThrow(() -> new SkinBehavior(Skin.JADE_SKIN).validate(declaring(60 * Ticks.SECOND), "jade"));
        assertDoesNotThrow(
                () -> new SkinBehavior(Skin.WHITE_JADE_SKIN).validate(declaring(90 * Ticks.SECOND), "white"));
        for (Skin permanent : new Skin[] {Skin.BRONZE_SKIN_1, Skin.BRONZE_SKIN_4, Skin.IRON_SKIN_1, Skin.IRON_SKIN_4}) {
            assertDoesNotThrow(() -> new SkinBehavior(permanent).validate(declaring(0), permanent.name()));
        }
    }

    @Test
    @DisplayName("a timed skin without a duration is refused at registration and names the Gu")
    void aTimedSkinNeedsADuration() {
        IllegalStateException fault = assertThrows(IllegalStateException.class,
                () -> new SkinBehavior(Skin.JADE_SKIN).validate(declaring(0), "jade_skin_gu_1"));
        assertTrue(fault.getMessage().contains("jade_skin_gu_1") && fault.getMessage().contains("no duration"),
                fault.getMessage());
        assertThrows(IllegalStateException.class,
                () -> new SkinBehavior(Skin.WHITE_JADE_SKIN).validate(declaring(0), "white_jade_gu_2"));
    }

    @Test
    @DisplayName("a permanent skin that declares a duration is refused at registration and names the Gu")
    void aPermanentSkinTakesNoDuration() {
        IllegalStateException fault = assertThrows(IllegalStateException.class,
                () -> new SkinBehavior(Skin.IRON_SKIN_2).validate(declaring(60 * Ticks.SECOND), "iron_skin_gu_2"));
        assertTrue(fault.getMessage().contains("iron_skin_gu_2") && fault.getMessage().contains("a duration"),
                fault.getMessage());
        assertThrows(IllegalStateException.class,
                () -> new SkinBehavior(Skin.BRONZE_SKIN_4).validate(declaring(1), "ancient_bronze_skin_gu_4"));
    }
}
