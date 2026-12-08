package net.alex.guzhenren.lifecycle;

import java.util.UUID;
import net.alex.guzhenren.Guzhenren;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class PendingVitalPenaltiesGameTests {

    private PendingVitalPenaltiesGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void firstInFirstOutPerOwnerSkipsEmptiesAndRecordsACopy(GameTestHelper helper) {
        PendingVitalPenalties ledger = new PendingVitalPenalties();
        UUID owner = UUID.randomUUID();
        UUID other = UUID.randomUUID();
        ledger.recordPenalty(owner, new ItemStack(Items.STICK));
        ledger.recordPenalty(owner, new ItemStack(Items.BONE));
        ledger.recordPenalty(other, new ItemStack(Items.APPLE));

        assertEquals(2, ledger.count(owner), "first in first out: owner count");
        assertTrue(ledger.poll(owner).is(Items.STICK), "first in first out: first poll");
        assertTrue(ledger.poll(owner).is(Items.BONE), "first in first out: second poll");
        assertNull(ledger.poll(owner), "first in first out: drained poll");
        assertEquals(0, ledger.count(owner), "first in first out: drained count");
        assertEquals(1, ledger.count(other), "first in first out: other owner count");

        UUID empty = UUID.randomUUID();
        ledger.recordPenalty(empty, ItemStack.EMPTY);
        assertEquals(0, ledger.count(empty), "an empty stack was recorded");
        assertNull(ledger.poll(empty), "an empty stack was polled");

        UUID copied = UUID.randomUUID();
        ItemStack stack = new ItemStack(Items.STICK);
        ledger.recordPenalty(copied, stack);
        stack.setCount(0);
        assertTrue(ledger.poll(copied).is(Items.STICK), "the ledger kept the caller's stack instead of a copy");
        helper.succeed();
    }
}
