package net.alex.guzhenren.item.gunext.form.effect;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathMarks;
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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 临时僵尸化形态（九只僵尸蛊）的声明：表上的行（二至五转变化道、主动、按天计低频吃腐肉、作用自身肉体、无增幅标记）过启动
 * 校验；按住催动；持续二至五转 2 / 4 / 6 / 8 分钟，僵尸档位 = 转数减二；九只的形态键各不相同（六只五转尸蛊同档也不撞）；
 * 肉体载体、默认道痕；一转或增幅护盾的行被拒。
 */

class TemporaryZombieTest {

    private static final TagKey<Item> ROTTEN_FLESH = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("guzhenren", "zombie_feed"));
    private static final List<TemporaryZombie> ZOMBIES = List.of(
            new TemporaryZombie("roaming", 2 * Ticks.MINUTE),
            new TemporaryZombie("hairy", 4 * Ticks.MINUTE),
            new TemporaryZombie("hopping", 6 * Ticks.MINUTE),
            new TemporaryZombie("heavenly_demon", 8 * Ticks.MINUTE),
            new TemporaryZombie("nightmare", 8 * Ticks.MINUTE),
            new TemporaryZombie("asura", 8 * Ticks.MINUTE),
            new TemporaryZombie("earth_chief", 8 * Ticks.MINUTE),
            new TemporaryZombie("plague", 8 * Ticks.MINUTE),
            new TemporaryZombie("blood_wight", 8 * Ticks.MINUTE));
    private static final List<Rank> RANKS = List.of(Rank.TWO, Rank.THREE, Rank.FOUR, Rank.FIVE, Rank.FIVE, Rank.FIVE,
            Rank.FIVE, Rank.FIVE, Rank.FIVE);

    private static GuRow row(Rank rank, TemporaryZombie form, GuAmplify amplify) {
        return GuRow.of(rank, GuPath.TRANSFORMATION).type(form).use(GuUse.ACTIVE).raise(GuRaise.DAILY_LOW)
                .food(ROTTEN_FLESH).target(GuTarget.SELF_BODY).amplify(amplify);
    }

    @Test
    @DisplayName("the nine zombie rows as the table declares them pass the startup check")
    void tableRowsPass() {
        for (int i = 0; i < ZOMBIES.size(); i++) {
            TemporaryZombie form = ZOMBIES.get(i);
            Rank rank = RANKS.get(i);
            assertDoesNotThrow(() -> row(rank, form, GuAmplify.NONE).validate(form.getEffectKey() + "_zombie_gu"));
        }
    }

    @Test
    @DisplayName("a zombie Gu is held, lasts two to eight minutes and runs at tier rank minus two")
    void declaration() {
        int[] minutes = {2, 4, 6, 8, 8, 8, 8, 8, 8};
        int[] tiers = {0, 1, 2, 3, 3, 3, 3, 3, 3};
        for (int i = 0; i < ZOMBIES.size(); i++) {
            TemporaryZombie form = ZOMBIES.get(i);
            EffectNumbers numbers = form.getNumbers(RANKS.get(i));
            assertSame(GuType.TEMPORARY_ZOMBIE, form.getType());
            assertSame(InputProfile.HOLD, form.getInput());
            assertEquals(minutes[i] * Ticks.MINUTE, numbers.get("duration_ticks"), form.getEffectKey());
            assertEquals(tiers[i], numbers.get("zombie_tier"), form.getEffectKey());
            assertSame(EffectCarrier.BODY, form.getCarrier());
        }
        assertEquals(PathMarks.ofPoints(192L), ZOMBIES.get(1).getEffectMarks(Rank.THREE));
        assertEquals(PathMarks.ofPoints(3_072L), ZOMBIES.get(3).getEffectMarks(Rank.FIVE));
    }

    @Test
    @DisplayName("every zombie Gu has its own effect key, the six fifth-rank corpses included")
    void keysAreUnique() {
        Set<Object> keys = new HashSet<>();
        for (TemporaryZombie form : ZOMBIES) assertTrue(keys.add(form.getEffectKey()), form.getEffectKey());
        assertEquals(9, keys.size());
    }

    @Test
    @DisplayName("a first-rank zombie row or one amplified on its shield is refused")
    void mismatches() {
        String low = assertThrows(IllegalStateException.class,
                () -> row(Rank.ONE, ZOMBIES.getFirst(), GuAmplify.NONE).validate("roaming_zombie_gu_1")).getMessage();
        assertTrue(low.contains("roaming_zombie_gu_1") && low.contains("TWO"), low);
        assertThrows(IllegalStateException.class,
                () -> row(Rank.TWO, ZOMBIES.getFirst(), GuAmplify.SHIELD).validate("roaming_zombie_gu_2"));
    }
}
