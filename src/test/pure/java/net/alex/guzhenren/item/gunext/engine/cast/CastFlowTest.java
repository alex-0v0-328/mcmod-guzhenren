package net.alex.guzhenren.item.gunext.engine.cast;

import java.util.List;
import net.alex.guzhenren.item.gunext.engine.cast.CastFlow.Gate;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 催动流程的纯部分对主会话对接要求：门槛顺序为真元、冷却、饱食、形态；蓄力按玩家与蛊的转数差（高于蛊 0.25 秒、同转
 * 0.5 秒、低于蛊 1 秒）；一次性蛊免炼化即可用，其余须炼化。
 */

class CastFlowTest {

    @Test
    @DisplayName("the gates run essence, cooldown, satiety, then the form")
    void gateOrder() {
        assertEquals(List.of(Gate.ESSENCE, Gate.COOLDOWN, Gate.SATIETY, Gate.FORM), CastFlow.GATES);
    }

    @Test
    @DisplayName("the charge base follows the rank gap")
    void chargeBase() {
        assertEquals(5, CastFlow.getChargeBase(2));
        assertEquals(5, CastFlow.getChargeBase(1));
        assertEquals(10, CastFlow.getChargeBase(0));
        assertEquals(20, CastFlow.getChargeBase(-1));
    }

    @Test
    @DisplayName("a single-use Gu is ready unrefined; every other raise needs refining")
    void readiness() {
        assertTrue(CastFlow.isReady(GuRaise.SINGLE_USE, false));
        assertFalse(CastFlow.isReady(GuRaise.DAILY_HIGH, false));
        assertFalse(CastFlow.isReady(GuRaise.NO_NEED, false));
        assertTrue(CastFlow.isReady(GuRaise.BY_USAGE, true));
    }
}
