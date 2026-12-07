package net.alex.guzhenren.item.gunext.form.resource;

import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.PassiveContext;
import net.alex.guzhenren.item.gunext.form.PassiveStacking;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 产出型两种实现对表与现行数值：天元宝莲一族只被动、各只叠加、每秒 1 / 10 / 100 块元石加 5% 最大真元；九叶生机草主动加
 * 被动、各株独立、3 分钟一片至多 9 片、催生一片 80 真元（一转低频单次，不随转数）蓄力 2 秒、被动不启动（叶片惰性生长，
 * 免得每秒被扣 80）；两者都无需喂养，表上的行过启动校验，用蛊组合不对的点名拒绝。
 */

class ProduceTest {

    private static final int REGROW_TICKS = 3 * Ticks.MINUTE;

    private static GuRow lotus(Rank rank, int stones) {
        return GuRow.of(rank, GuPath.WOOD).type(new LotusYield(stones)).use(GuUse.PASSIVE).raise(GuRaise.NO_NEED);
    }

    private static LeafYield grassForm() { return new LeafYield(REGROW_TICKS, () -> null, () -> null); }

    private static GuRow grass() {
        return GuRow.of(Rank.THREE, GuPath.WOOD).type(grassForm()).use(GuUse.ACTIVE, GuUse.PASSIVE)
                .raise(GuRaise.NO_NEED);
    }

    @Test
    @DisplayName("the lotus family yields 1, 10 and 100 stones a second and 5% of the pool, stacking")
    void lotusNumbers() {
        assertEquals(1.0, new LotusYield(1).getNumbers(Rank.THREE).get("stones_per_second"));
        assertEquals(10.0, new LotusYield(10).getNumbers(Rank.FOUR).get("stones_per_second"));
        assertEquals(100.0, new LotusYield(100).getNumbers(Rank.FIVE).get("stones_per_second"));
        assertEquals(5.0, new LotusYield(1).getNumbers(Rank.THREE).get("essence_regen_percent"));
        assertEquals(PassiveStacking.STACKS, new LotusYield(1).getStacking());
        assertEquals(GuType.PRODUCE, new LotusYield(1).getType());
    }

    @Test
    @DisplayName("5% of the pool rounds down and saturates")
    void lotusEssence() {
        assertEquals(50L, LotusYield.getEssenceRegen(1_000L));
        assertEquals(0L, LotusYield.getEssenceRegen(19L));
        assertEquals(0L, LotusYield.getEssenceRegen(0L));
        assertEquals(Long.MAX_VALUE / 100L, LotusYield.getEssenceRegen(Long.MAX_VALUE));
    }

    @Test
    @DisplayName("the lotus rows pass; an active use or a fed raise is refused by name")
    void lotusRows() {
        assertDoesNotThrow(() -> lotus(Rank.THREE, 1).validate("lotus_3"));
        assertDoesNotThrow(() -> lotus(Rank.FOUR, 10).validate("lotus_4"));
        assertDoesNotThrow(() -> lotus(Rank.FIVE, 100).validate("lotus_5"));
        assertFalse(lotus(Rank.THREE, 1).getTags().deniesVital(), "a lotus may be a Vital Gu");
        GuRow active = lotus(Rank.THREE, 1).use(GuUse.ACTIVE);
        assertTrue(assertThrows(IllegalStateException.class, () -> active.validate("lotus")).getMessage()
                .contains("not only passively"));
        GuRow daily = GuRow.of(Rank.THREE, GuPath.WOOD).type(new LotusYield(1)).use(GuUse.PASSIVE)
                .raise(GuRaise.NO_NEED_DAILY);
        assertTrue(assertThrows(IllegalStateException.class, () -> daily.validate("lotus")).getMessage()
                .contains("not without feeding"));
    }

    @Test
    @DisplayName("the grass grows a leaf every three minutes up to nine, a grown one costs 80 essence after 2 seconds")
    void grassNumbers() {
        LeafYield form = grassForm();
        assertEquals(9.0, form.getNumbers(Rank.THREE).get("max_leaves"));
        assertEquals(3_600.0, form.getNumbers(Rank.THREE).get("regrow_ticks"));
        assertEquals(80.0, form.getNumbers(Rank.THREE).get("grow_essence"));
        assertEquals(40.0, form.getNumbers(Rank.THREE).get("grow_charge_ticks"));
        assertEquals(80L, form.getUseEssence(Rank.THREE, GuRaise.NO_NEED), "a rank I low-frequency use, not 0");
        assertEquals(80L, form.getUseEssence(Rank.FIVE, GuRaise.DAILY_HIGH), "whatever the rank and raise");
        assertEquals(40, form.getChargeTicks(10), "two seconds, whatever the rank gap");
        assertEquals(40, form.getChargeTicks(20));
    }

    @Test
    @DisplayName("the grass taps and holds, each plant on its own, and its passive never starts")
    void grassDeclaration() {
        LeafYield form = grassForm();
        assertEquals(GuType.PRODUCE, form.getType());
        assertEquals(InputProfile.TAP_AND_HOLD, form.getInput());
        assertEquals(PassiveStacking.EACH, form.getStacking());
        GuRow row = grass();
        assertFalse(form.canStartPassive(new PassiveContext(null, null, Rank.THREE, row.getTags(),
                PassiveContext.Where.CARRIED)), "growth settles on the world clock, not on a passive start");
        assertEquals(0L, form.getPassiveEssence(Rank.THREE, GuRaise.NO_NEED), "the raise's passive price, not 80");
    }

    @Test
    @DisplayName("the grass row passes; a passive-only one is refused by name")
    void grassRows() {
        assertDoesNotThrow(() -> grass().validate("nine_leaf_vitality_grass_3"));
        assertFalse(grass().getTags().deniesVital());
        GuRow passive = GuRow.of(Rank.THREE, GuPath.WOOD).type(grassForm()).use(GuUse.PASSIVE)
                .raise(GuRaise.NO_NEED);
        assertTrue(assertThrows(IllegalStateException.class, () -> passive.validate("grass")).getMessage()
                .contains("not actively and passively"));
    }
}
