package net.alex.guzhenren.item.gunext.form.resource;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 存储型（元老蛊）对表与现行数值：一至五转容量 1,000 / 10,000 / 100,000 / 10,000,000 / 100,000,000 块；原地轻点存入；
 * 表上那行（空道、只主动、无需喂养、无作用对象）过启动校验，喂养或带被动的行点名拒绝；按组取出向上取整、受库存与背包空位
 * 双重限制（旧 GameTest 的 500 块 = 8 组、152 格空位 = 3 组）。
 */

class StorageTest {

    private static final long[] CAPACITIES = {1_000L, 10_000L, 100_000L, 10_000_000L, 100_000_000L};
    private static final long[] REFINE_ESSENCE = {800L, 6_400L, 51_200L, 409_600L, 3_276_800L};
    private static final Rank[] RANKS = {Rank.ONE, Rank.TWO, Rank.THREE, Rank.FOUR, Rank.FIVE};

    private static GuRow elder(Rank rank, long capacity) {
        return GuRow.of(rank, GuPath.SPACE).type(new Storage(capacity)).use(GuUse.ACTIVE).raise(GuRaise.NO_NEED);
    }

    @Test
    @DisplayName("each rank's capacity is the table's, and the stone stack is 64")
    void capacities() {
        for (int i = 0; i < RANKS.length; i++) {
            Storage storage = new Storage(CAPACITIES[i]);
            assertEquals(CAPACITIES[i], storage.capacity());
            assertEquals((double) CAPACITIES[i], storage.getNumbers(RANKS[i]).get("capacity"));
            assertEquals(64.0, storage.getNumbers(RANKS[i]).get("stones_per_stack"));
        }
    }

    @Test
    @DisplayName("the Elder Gu deposits by a tap in place and is the storage form")
    void declaration() {
        Storage storage = new Storage(1_000L);
        assertEquals(GuType.STORAGE, storage.getType());
        assertEquals(InputProfile.TAP_IN_PLACE, storage.getInput());
    }

    @Test
    @DisplayName("the table's rows pass the startup check and deny the Vital slot")
    void tableRowsPass() {
        for (int i = 0; i < RANKS.length; i++) {
            GuRow row = elder(RANKS[i], CAPACITIES[i]);
            assertDoesNotThrow(() -> row.validate("primeval_elder_gu"));
            assertTrue(row.getTags().deniesVital(), "an Elder Gu may not be a Vital Gu");
            assertEquals(REFINE_ESSENCE[i], row.getRefineEssence(), "an Elder Gu is refined at 800 × 8^(R-1)");
            assertEquals(0L, row.getUseEssence(), "storing and taking stones are free");
        }
    }

    @Test
    @DisplayName("a passive use, an empty store and a starving raise are refused by name")
    void mismatchesAreNamed() {
        GuRow passive = elder(Rank.ONE, 1_000L).use(GuUse.PASSIVE);
        assertTrue(assertThrows(IllegalStateException.class, () -> passive.validate("elder")).getMessage()
                .contains("not only actively"));
        GuRow empty = elder(Rank.ONE, 0L);
        assertThrows(IllegalStateException.class, () -> empty.validate("elder"));
        GuRow daily = GuRow.of(Rank.ONE, GuPath.SPACE).type(new Storage(1_000L)).use(GuUse.ACTIVE)
                .raise(GuRaise.NO_NEED_DAILY);
        assertTrue(assertThrows(IllegalStateException.class, () -> daily.validate("elder")).getMessage()
                .contains("never starve"));
    }

    @Test
    @DisplayName("withdrawable stacks round up, and a pick stops at the store and at the bag room")
    void withdrawArithmetic() {
        assertEquals(8, Storage.countStacks(500L), "500 stones are 8 stacks");
        assertEquals(3, Storage.countStacks(152L), "152 stones round up to 3");
        assertEquals(0, Storage.countStacks(0L));
        assertEquals(192, Storage.getTaken(3, 500L, 36 * 64), "three stacks of 64 came out");
        assertEquals(152, Storage.getTaken(10, 500L, 152), "only what fits came out");
        assertEquals(64, Storage.getTaken(1, 500L, 2_000), "one stack");
        assertEquals(20, Storage.getTaken(5, 20L, 2_000), "never more than is stored");
        assertEquals(0, Storage.getTaken(1, 348L, 0), "a full bag takes nothing");
        assertEquals(0, Storage.getTaken(0, 500L, 2_000), "no stack, no stone");
    }
}
