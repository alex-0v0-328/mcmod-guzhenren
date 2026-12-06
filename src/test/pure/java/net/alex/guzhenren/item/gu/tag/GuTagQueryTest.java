package net.alex.guzhenren.item.gu.tag;

import net.alex.guzhenren.gameplay.path.GuPath;
import org.jetbrains.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 按标签选蛊的条件：一次位与判定 {@code (掩码 & select) == expect}；{@code path} 圈住整个流派字段并要求完全相同（序号加一
 * 的数不会被另一流派的位误中），{@code with} 要求带某标签，{@code without} 要求不带，同一标签后调者为准；条件是不可变记录，
 * 链式追加不改动 {@link GuTagQuery#ANY}；杀招[Killing Move]核心蛊虫 {@code ANY.path(MOON).with(ATTACK).without(REFUSE)}。
 */

class GuTagQueryTest {

    private static final GuTagQuery KILLING_MOVE_CORE = GuTagQuery.ANY.path(GuPath.MOON).with(GuFunction.ATTACK)
            .without(GuAmplify.REFUSE);

    private static GuTags tags(GuPath path, @Nullable GuFunction function, GuAmplify amplify) {
        return GuTags.of(path, function, GuTarget.SINGLE, amplify, GuForm.INSTANT, GuUse.CONTINUOUS,
                GuFrequency.HIGH);
    }

    @Test
    @DisplayName("the empty query matches every Gu")
    void anyMatchesEverything() {
        assertEquals(0L, GuTagQuery.ANY.select());
        assertEquals(0L, GuTagQuery.ANY.expect());
        for (GuPath path : GuPath.values()) assertTrue(GuTagQuery.ANY.matches(tags(path, null, GuAmplify.REFUSE)));
        assertTrue(GuTagQuery.ANY.matches(tags(GuPath.MOON, GuFunction.ATTACK, GuAmplify.VALUE)));
    }

    @Test
    @DisplayName("the Killing Move core is a Moon Path attack Gu that does not refuse amplifying")
    void killingMoveCoreMatchesMoonAttackThatMayBeAmplified() {
        assertTrue(KILLING_MOVE_CORE.matches(tags(GuPath.MOON, GuFunction.ATTACK, GuAmplify.VALUE)));
        assertTrue(KILLING_MOVE_CORE.matches(tags(GuPath.MOON, GuFunction.ATTACK, GuAmplify.DURATION)));
        assertFalse(KILLING_MOVE_CORE.matches(tags(GuPath.MOON, GuFunction.ATTACK, GuAmplify.REFUSE)));
        assertFalse(KILLING_MOVE_CORE.matches(tags(GuPath.BLOOD, GuFunction.ATTACK, GuAmplify.VALUE)));
        assertFalse(KILLING_MOVE_CORE.matches(tags(GuPath.MOON, GuFunction.DEFENSE, GuAmplify.VALUE)));
        assertFalse(KILLING_MOVE_CORE.matches(tags(GuPath.MOON, null, GuAmplify.VALUE)));
    }

    @Test
    @DisplayName("a path query matches that path and no other, however the ordinals overlap in binary")
    void aPathMatchesOnlyItself() {
        for (GuPath wanted : GuPath.values()) {
            GuTagQuery query = GuTagQuery.ANY.path(wanted);
            for (GuPath actual : GuPath.values()) {
                assertEquals(wanted == actual, query.matches(tags(actual, null, GuAmplify.REFUSE)),
                        wanted + " against " + actual);
            }
        }
    }

    @Test
    @DisplayName("the latest path wins and the base query is left as it was")
    void thePathIsReplacedAndTheQueryIsImmutable() {
        GuTagQuery moon = GuTagQuery.ANY.path(GuPath.MOON);
        GuTagQuery blood = moon.path(GuPath.BLOOD);
        assertTrue(blood.matches(tags(GuPath.BLOOD, null, GuAmplify.REFUSE)));
        assertFalse(blood.matches(tags(GuPath.MOON, null, GuAmplify.REFUSE)));
        assertTrue(moon.matches(tags(GuPath.MOON, null, GuAmplify.REFUSE)));
        assertEquals(GuTags.PATH_MASK, moon.select());
        assertEquals(GuTags.getPathBits(GuPath.MOON), moon.expect());
        assertEquals(0L, GuTagQuery.ANY.select());
    }

    @Test
    @DisplayName("with wants the tag and without wants it absent, and a tag never named is left alone")
    void withAndWithout() {
        GuTagQuery attack = GuTagQuery.ANY.with(GuFunction.ATTACK);
        GuTagQuery notAttack = GuTagQuery.ANY.without(GuFunction.ATTACK);
        GuTags attacking = tags(GuPath.STRENGTH, GuFunction.ATTACK, GuAmplify.REFUSE);
        GuTags defending = tags(GuPath.STRENGTH, GuFunction.DEFENSE, GuAmplify.REFUSE);
        GuTags pureBuff = tags(GuPath.STRENGTH, null, GuAmplify.REFUSE);
        assertTrue(attack.matches(attacking));
        assertFalse(attack.matches(defending));
        assertFalse(attack.matches(pureBuff));
        assertFalse(notAttack.matches(attacking));
        assertTrue(notAttack.matches(defending));
        assertTrue(notAttack.matches(pureBuff));
    }

    @Test
    @DisplayName("when a tag is both wanted and unwanted the last call decides")
    void theLastCallDecidesForOneTag() {
        GuTags attacking = tags(GuPath.MOON, GuFunction.ATTACK, GuAmplify.VALUE);
        GuTags defending = tags(GuPath.MOON, GuFunction.DEFENSE, GuAmplify.VALUE);
        GuTagQuery wantedThenUnwanted = GuTagQuery.ANY.with(GuFunction.ATTACK).without(GuFunction.ATTACK);
        GuTagQuery unwantedThenWanted = GuTagQuery.ANY.without(GuFunction.ATTACK).with(GuFunction.ATTACK);
        assertFalse(wantedThenUnwanted.matches(attacking));
        assertTrue(wantedThenUnwanted.matches(defending));
        assertTrue(unwantedThenWanted.matches(attacking));
        assertFalse(unwantedThenWanted.matches(defending));
    }

    @Test
    @DisplayName("tags from different columns are tested together in the one and")
    void columnsCombine() {
        GuTagQuery query = GuTagQuery.ANY.with(GuTarget.SINGLE).with(GuFrequency.HIGH).without(GuUse.ONCE)
                .with(GuForm.INSTANT);
        assertTrue(query.matches(tags(GuPath.MOON, GuFunction.ATTACK, GuAmplify.VALUE)));
        assertFalse(query.matches(GuTags.of(GuPath.MOON, GuFunction.ATTACK, GuTarget.SELF, GuAmplify.VALUE,
                GuForm.INSTANT, GuUse.CONTINUOUS, GuFrequency.HIGH)));
        assertFalse(query.matches(GuTags.of(GuPath.MOON, GuFunction.ATTACK, GuTarget.SINGLE, GuAmplify.VALUE,
                GuForm.INSTANT, GuUse.CONTINUOUS, GuFrequency.MID)));
        assertFalse(query.matches(GuTags.of(GuPath.MOON, GuFunction.ATTACK, GuTarget.SINGLE, GuAmplify.VALUE,
                GuForm.INSTANT, GuUse.ONCE, GuFrequency.HIGH)));
        assertFalse(query.matches(GuTags.of(GuPath.MOON, GuFunction.ATTACK, GuTarget.SINGLE, GuAmplify.VALUE,
                GuForm.BUFF, GuUse.CONTINUOUS, GuFrequency.HIGH)));
    }

    @Test
    @DisplayName("a query reads only the bits it names, so unrelated columns never change the answer")
    void unnamedColumnsAreIgnored() {
        GuTagQuery query = GuTagQuery.ANY.with(GuAmplify.RADIUS);
        for (GuFunction function : GuFunction.values()) {
            assertTrue(query.matches(GuTags.of(GuPath.TIME, function, GuTarget.TERRAIN, GuAmplify.RADIUS,
                    GuForm.INSTANT, GuUse.CONTINUOUS, null)), function.name());
            assertFalse(query.matches(GuTags.of(GuPath.TIME, function, GuTarget.TERRAIN, GuAmplify.REFUSE,
                    GuForm.INSTANT, GuUse.CONTINUOUS, null)), function.name());
        }
    }
}
