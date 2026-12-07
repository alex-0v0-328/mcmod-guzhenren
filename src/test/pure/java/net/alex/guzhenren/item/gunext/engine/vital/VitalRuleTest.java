package net.alex.guzhenren.item.gunext.engine.vital;

import java.util.Set;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 本命规则对设计表「特殊标记」{@code #vital_gu/deny}：禁止作本命蛊含道痕蚀刻类、一次性消耗与元老蛊（存储型）；其余
 * 已炼化的凡蛊都可作本命，未炼化的一律不可。推导只看整行标签。
 */

class VitalRuleTest {

    private static GuTagSet row(GuPath path, GuType type, Set<GuUse> uses, GuRaise raise, GuTarget target,
                                GuAmplify amplify) {
        return new GuTagSet(path, type, uses, raise, target, amplify);
    }

    @Test
    @DisplayName("a refined moonlight, self-reliance, as-before or lotus Gu may be a Vital Gu")
    void ordinaryRowsMayBeVital() {
        assertTrue(VitalRule.canBeVital(row(GuPath.MOON, GuType.MOON_BLADE, Set.of(GuUse.ACTIVE), GuRaise.DAILY_HIGH,
                GuTarget.SINGLE, GuAmplify.ATTACK), true), "moonlight");
        assertTrue(VitalRule.canBeVital(row(GuPath.STRENGTH, GuType.SELF_RELIANCE, Set.of(GuUse.PASSIVE),
                GuRaise.DAILY_MID, GuTarget.SELF_BODY, GuAmplify.NONE), true), "self-reliance");
        assertTrue(VitalRule.canBeVital(row(GuPath.TIME, GuType.TIME_REWIND, Set.of(GuUse.ACTIVE),
                GuRaise.NO_NEED_DAILY, GuTarget.SELF, GuAmplify.NONE), true), "man as before");
        assertTrue(VitalRule.canBeVital(row(GuPath.WOOD, GuType.PRODUCE, Set.of(GuUse.PASSIVE), GuRaise.NO_NEED,
                null, GuAmplify.NONE), true), "treasure lotus");
    }

    @Test
    @DisplayName("an unrefined Gu is never a Vital Gu")
    void unrefinedIsDenied() {
        assertFalse(VitalRule.canBeVital(row(GuPath.MOON, GuType.MOON_BLADE, Set.of(GuUse.ACTIVE),
                GuRaise.DAILY_HIGH, GuTarget.SINGLE, GuAmplify.ATTACK), false));
    }

    @Test
    @DisplayName("every carving-marks sub-form is denied")
    void carvingMarksAreDenied() {
        for (GuType type : new GuType[] {GuType.BEAST_STRENGTH, GuType.HUMAN_STRENGTH, GuType.SKIN_ENHANCEMENT,
                GuType.TENDON_ENHANCEMENT, GuType.BONE_ENHANCEMENT}) {
            assertFalse(VitalRule.canBeVital(row(GuPath.METAL, type, Set.of(GuUse.INFUSE), GuRaise.BY_USAGE,
                    GuTarget.SELF_BODY, GuAmplify.NONE), true), type.name());
        }
    }

    @Test
    @DisplayName("a consumable Gu is denied")
    void consumablesAreDenied() {
        assertFalse(VitalRule.canBeVital(row(GuPath.WOOD, GuType.HEAL, Set.of(GuUse.ACTIVE, GuUse.CONSUMABLE),
                GuRaise.SINGLE_USE, GuTarget.SELF_BODY, GuAmplify.DURATION), true), "vitality leaf");
        assertFalse(VitalRule.canBeVital(row(GuPath.HUMAN, GuType.HOPE, Set.of(GuUse.ACTIVE, GuUse.CONSUMABLE),
                GuRaise.SINGLE_USE, null, GuAmplify.NONE), true), "hope");
    }

    @Test
    @DisplayName("the primeval elder Gu is denied as the storage sub-form")
    void storageIsDenied() {
        assertFalse(VitalRule.canBeVital(row(GuPath.SPACE, GuType.STORAGE, Set.of(GuUse.ACTIVE), GuRaise.NO_NEED,
                null, GuAmplify.NONE), true));
    }
}
