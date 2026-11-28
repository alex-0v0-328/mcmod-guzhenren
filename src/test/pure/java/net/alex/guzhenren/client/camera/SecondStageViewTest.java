package net.alex.guzhenren.client.camera;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SecondStageViewTest {

    private static final float EPS = 1.0E-4F;

    @Test
    @DisplayName("the reach target runs from 4 blocks at no throttle to 8 at full throttle")
    void reachTargetFollowsThrottle() {
        assertEquals(4.0F, SecondStageView.getReachTarget(0.0F), EPS);
        assertEquals(6.0F, SecondStageView.getReachTarget(0.5F), EPS);
        assertEquals(8.0F, SecondStageView.getReachTarget(1.0F), EPS);
        assertEquals(8.0F, SecondStageView.getReachTarget(2.0F), EPS);
        assertEquals(4.0F, SecondStageView.getReachTarget(-1.0F), EPS);
    }

    @Test
    @DisplayName("in flight the camera covers half the gap to the target every 0.2 seconds, starting at the eye")
    void activePullsTowardTheTarget() {
        assertEquals(4.0F, SecondStageView.step(0.0F, true, true, 1.0F, 4.0F, 0.2F), EPS);
        assertEquals(6.0F, SecondStageView.step(4.0F, true, false, 1.0F, 4.0F, 0.2F), EPS);
        assertEquals(8.0F, SecondStageView.step(8.0F, true, false, 1.0F, 3.0F, 0.1F), EPS);
    }

    @Test
    @DisplayName("a forced view retracts past the eye and stops at zero within half a second")
    void forcedReturnReachesTheEye() {
        assertEquals(3.75F, SecondStageView.step(8.0F, false, true, 0.0F, 4.0F, 0.1F), EPS);
        float reach = 8.0F;
        for (int frame = 0; frame < 30; frame++) {
            reach = SecondStageView.step(reach, false, true, 0.0F, 4.0F, 1.0F / 60.0F);
        }
        assertEquals(0.0F, reach, EPS);
        assertEquals(0.0F, SecondStageView.step(0.0F, false, true, 0.0F, 4.0F, 0.1F), EPS);
    }

    @Test
    @DisplayName("a view that was already third person returns to its own distance, never to the eye")
    void unforcedReturnSettlesOnTheBaseDistance() {
        assertEquals(6.0F, SecondStageView.step(8.0F, false, false, 0.0F, 4.0F, 0.1F), EPS);
        float reach = 8.0F;
        for (int frame = 0; frame < 120; frame++) {
            reach = SecondStageView.step(reach, false, false, 0.0F, 3.0F, 1.0F / 60.0F);
        }
        assertEquals(3.0F, reach, 1.0E-3F);
        assertTrue(reach >= 3.0F);
    }
}
