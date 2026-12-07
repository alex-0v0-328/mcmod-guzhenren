package net.alex.guzhenren.item.gunext.engine.amplify;

import java.util.Set;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gunext.stack.AmplifyCharge;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 功倍资格对设计表功倍蛊节与主会话裁定 Q7：目标转数不得高于功倍蛊；无标记不增幅；增幅挂在目标蛊上直到用完，未用完时
 * 不可再挂；目标须已炼化，一次性蛊免炼化。
 */

class AmplifyEngineTest {

    private static final GuTagSet MOONLIGHT = new GuTagSet(GuPath.MOON, GuType.MOON_BLADE, Set.of(GuUse.ACTIVE),
            GuRaise.DAILY_HIGH, GuTarget.SINGLE, GuAmplify.ATTACK);
    private static final GuTagSet VITALITY_LEAF = new GuTagSet(GuPath.WOOD, GuType.HEAL,
            Set.of(GuUse.ACTIVE, GuUse.CONSUMABLE), GuRaise.SINGLE_USE, GuTarget.SELF_BODY, GuAmplify.DURATION);
    private static final GuTagSet SELF_RELIANCE = new GuTagSet(GuPath.STRENGTH, GuType.SELF_RELIANCE,
            Set.of(GuUse.PASSIVE), GuRaise.DAILY_MID, GuTarget.SELF_BODY, GuAmplify.NONE);

    @Test
    @DisplayName("a refined marked target of the amplifier's rank or lower takes a charge")
    void rankCap() {
        assertTrue(AmplifyEngine.canAttach(Rank.TWO, Rank.ONE, MOONLIGHT, true, null));
        assertTrue(AmplifyEngine.canAttach(Rank.TWO, Rank.TWO, MOONLIGHT, true, null), "the same rank is allowed");
        assertFalse(AmplifyEngine.canAttach(Rank.TWO, Rank.THREE, MOONLIGHT, true, null), "a higher rank is not");
    }

    @Test
    @DisplayName("an unrefined target is refused unless it is a single-use Gu")
    void refinedOrSingleUse() {
        assertFalse(AmplifyEngine.canAttach(Rank.FIVE, Rank.ONE, MOONLIGHT, false, null));
        assertTrue(AmplifyEngine.canAttach(Rank.FIVE, Rank.ONE, VITALITY_LEAF, false, null));
    }

    @Test
    @DisplayName("a target without an amplify mark is never amplified")
    void unmarkedTarget() {
        assertFalse(AmplifyEngine.canAttach(Rank.FIVE, Rank.ONE, SELF_RELIANCE, true, null));
    }

    @Test
    @DisplayName("a charge that is not used up blocks a second one")
    void noSecondCharge() {
        ResourceLocation amplifier = ResourceLocation.fromNamespaceAndPath("guzhenren", "amplify_effect_gu_2");
        AmplifyCharge left = new AmplifyCharge(2, 3, amplifier);
        assertFalse(AmplifyEngine.canAttach(Rank.FIVE, Rank.ONE, MOONLIGHT, true, left));
    }
}
