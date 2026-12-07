package net.alex.guzhenren.item.gunext.form.amplify;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gunext.form.CastContext;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 功倍蛊形态对设计表「二至五转 功倍蛊」一行与功倍蛊一节：律道、主动、按天计中频、作用蛊虫、无功倍标记的二至五转行通过
 * 启动校验，一转、别的对象、自身带标记或带被动的行点名拒绝；倍数 = 转数（2 / 3 / 4 / 5），攻击增幅次数高 20 / 中 5 /
 * 低 1，护盾与时长 1 次；轮盘操作；律道道痕载体为肉体、默认道痕 12 × 4^(R-1) 点。
 */

class AmplifyFormTest {

    private static final TagKey<Item> FOOD = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("guzhenren", "amplify_effect_feed"));
    private static final Rank[] RANKS = {Rank.TWO, Rank.THREE, Rank.FOUR, Rank.FIVE};

    private static GuRow amplifier(Rank rank) {
        return GuRow.of(rank, GuPath.RULE).type(new AmplifyForm()).use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID)
                .food(FOOD).target(GuTarget.GU);
    }

    private static void assertRefused(GuRow row, String id) {
        String message = assertThrows(IllegalStateException.class, () -> row.validate(id)).getMessage();
        assertTrue(message.contains("'" + id + "'"), message);
    }

    @Test
    @DisplayName("the table's rank two to five rows pass the startup check")
    void tableRowsPass() {
        for (Rank rank : RANKS) assertDoesNotThrow(() -> amplifier(rank).validate("amplify_effect_gu_" + rank));
    }

    @Test
    @DisplayName("rank one, another target, an amplify mark of its own or a passive use is refused")
    void mismatchedRowsAreRefused() {
        assertRefused(amplifier(Rank.ONE), "amplify_effect_gu_1");
        assertRefused(GuRow.of(Rank.THREE, GuPath.RULE).type(new AmplifyForm()).use(GuUse.ACTIVE)
                .raise(GuRaise.DAILY_MID).food(FOOD).target(GuTarget.SELF_BODY), "self_target");
        assertRefused(amplifier(Rank.THREE).amplify(GuAmplify.DURATION), "marked");
        assertRefused(amplifier(Rank.THREE).use(GuUse.PASSIVE), "passive");
        assertRefused(GuRow.of(Rank.THREE, GuPath.RULE).type(new AmplifyForm()).use(GuUse.ACTIVE)
                .raise(GuRaise.DAILY_MID).food(FOOD), "no_target");
    }

    @Test
    @DisplayName("the factor is the rank and the uses are 20 / 5 / 1 for attacks, 1 for a shield or a duration")
    void numbersFollowTheTable() {
        int[] factors = {2, 3, 4, 5};
        for (int i = 0; i < RANKS.length; i++) {
            EffectNumbers numbers = new AmplifyForm().getNumbers(RANKS[i]);
            assertEquals(factors[i], numbers.get("factor"), RANKS[i] + " factor");
            assertEquals(20, numbers.get("attack_uses_daily_high"));
            assertEquals(5, numbers.get("attack_uses_daily_mid"));
            assertEquals(1, numbers.get("attack_uses_daily_low"));
            assertEquals(1, numbers.get("shield_uses"));
            assertEquals(1, numbers.get("duration_uses"));
        }
    }

    @Test
    @DisplayName("it is picked on a wheel, carries no effect key and lays rule marks on the body")
    void declarations() {
        AmplifyForm form = new AmplifyForm();
        assertSame(GuType.AMPLIFY, form.getType());
        assertSame(InputProfile.WHEEL, form.getInput());
        assertEquals(0, form.getInput().getDebounceTicks());
        assertNull(form.getEffectKey());
        assertSame(EffectCarrier.BODY, form.getCarrier());
        long[] points = {48L, 192L, 768L, 3_072L};
        for (int i = 0; i < RANKS.length; i++) {
            assertEquals(points[i], form.getEffectMarks(RANKS[i]).points(), RANKS[i] + " points");
            assertEquals(0L, form.getEffectMarks(RANKS[i]).marks());
        }
    }

    @Test
    @DisplayName("the wheel argument picks another hotbar slot; the held one, the bag or no argument picks nothing")
    void pickableSlots() {
        assertTrue(AmplifyForm.isPickable(0, 4));
        assertTrue(AmplifyForm.isPickable(8, 4));
        assertFalse(AmplifyForm.isPickable(4, 4));
        assertFalse(AmplifyForm.isPickable(9, 4));
        assertFalse(AmplifyForm.isPickable(CastContext.NO_ARGUMENT, 4));
    }
}
