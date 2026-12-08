package net.alex.guzhenren.item.gu;

import net.alex.guzhenren.client.input.DashInput;
import net.alex.guzhenren.network.ClientIntents;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DashInputTest {

    @Test
    void dashKeyPressStartsDashWhileDirectionIsHeld() {
        assertTrue(DashInput.shouldStartDash(true, false, false));
    }

    @Test
    void directionPressStartsDashWhileDashKeyIsHeld() {
        assertTrue(DashInput.shouldStartDash(true, true, true));
    }

    @Test
    void heldKeysDoNotRepeatDash() {
        assertFalse(DashInput.shouldStartDash(true, true, false));
        assertFalse(DashInput.shouldStartDash(false, false, true));
    }

    @Test
    void forwardDashesFollowTheFacingAndTheRestFollowTheCamera() {
        float facing = 30.0F;
        float camera = 170.0F;
        assertEquals(30.0F, DashInput.getDashYaw(facing, camera, 1, 0), "a forward dash left the facing");
        assertEquals(-15.0F, DashInput.getDashYaw(facing, camera, 1, 1), "forward-left is 45 degrees off the facing");
        assertEquals(75.0F, DashInput.getDashYaw(facing, camera, 1, -1));
        assertEquals(80.0F, DashInput.getDashYaw(facing, camera, 0, 1), "a left dash left the camera");
        assertEquals(260.0F, DashInput.getDashYaw(facing, camera, 0, -1));
        assertEquals(170.0F, DashInput.getDashYaw(facing, camera, -1, 0), "a backward dash left the camera");
        assertEquals(215.0F, DashInput.getDashYaw(facing, camera, -1, 1));
    }

    @Test
    void dashDirectionNeedsMatchingCrashEffect() {
        assertTrue(ClientIntents.canDash(0, 1, true, false, false));
        assertTrue(ClientIntents.canDash(1, 0, false, true, false));
        assertFalse(ClientIntents.canDash(1, 0, true, false, false));
        assertFalse(ClientIntents.canDash(1, 1, true, false, false));
        assertTrue(ClientIntents.canDash(1, 1, false, false, true));
        assertFalse(ClientIntents.canDash(0, 0, true, true, true));
    }
}
