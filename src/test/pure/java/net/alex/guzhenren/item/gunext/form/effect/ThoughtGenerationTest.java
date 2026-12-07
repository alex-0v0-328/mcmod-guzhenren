package net.alex.guzhenren.item.gunext.form.effect;

import java.util.List;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.mind.ThoughtTag;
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
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 脑海念头增加形态（随意蛊、恶念蛊）的声明：表上的行（智道、主动 + 一次性消耗、作用自身脑海、两者都增幅时长）过启动校验；
 * 一按即用、持续 10 秒；效果等级 = 转数减该种最低转（随意一转起、恶念二转起）；恶念的瞬间量二至五转 64 / 640 / 6,400 /
 * 64,000，随意没有瞬间量；脑海载体、默认道痕；低于最低转或增幅护盾的行被拒。
 */

class ThoughtGenerationTest {

    private static final int THOUGHT_TICKS = 10 * Ticks.SECOND;
    private static final List<Long> MALICIOUS_BURSTS = List.of(64L, 640L, 6_400L, 64_000L);

    private static GuRow row(Rank rank, ThoughtGeneration form, GuAmplify amplify) {
        return GuRow.of(rank, GuPath.WISDOM).type(form).use(GuUse.ACTIVE, GuUse.CONSUMABLE).raise(GuRaise.SINGLE_USE)
                .target(GuTarget.SELF_MIND).amplify(amplify);
    }

    @Test
    @DisplayName("the casual and malicious rows as the table declares them pass, both amplified on duration")
    void tableRowsPass() {
        assertDoesNotThrow(() -> row(Rank.ONE, ThoughtGeneration.casual(THOUGHT_TICKS), GuAmplify.DURATION)
                .validate("casual_gu_1"));
        assertDoesNotThrow(() -> row(Rank.TWO, ThoughtGeneration.casual(THOUGHT_TICKS), GuAmplify.DURATION)
                .validate("casual_gu_2"));
        for (int i = 0; i < MALICIOUS_BURSTS.size(); i++) {
            Rank rank = Rank.TWO.shift(i);
            ThoughtGeneration form = ThoughtGeneration.malicious(MALICIOUS_BURSTS.get(i), THOUGHT_TICKS);
            assertDoesNotThrow(() -> row(rank, form, GuAmplify.DURATION).validate("malicious_thought_gu"));
        }
    }

    @Test
    @DisplayName("the casual Gu adds natural thoughts for ten seconds at level rank minus one and bursts nothing")
    void casual() {
        ThoughtGeneration form = ThoughtGeneration.casual(THOUGHT_TICKS);
        assertSame(GuType.THOUGHT_GENERATION, form.getType());
        assertSame(InputProfile.INSTANT, form.getInput());
        assertSame(ModPathEffectTypes.CASUAL_THOUGHT, ThoughtGeneration.Kind.CASUAL.getPathEffect());
        EffectNumbers one = form.getNumbers(Rank.ONE);
        assertEquals(200.0, one.get("duration_ticks"));
        assertEquals(0.0, one.get("effect_level"));
        assertEquals(1.0, form.getNumbers(Rank.TWO).get("effect_level"));
        assertFalse(one.has("burst_thoughts"), "the casual Gu bursts thoughts");
        assertSame(EffectCarrier.MIND, form.getCarrier());
        assertEquals(PathMarks.ofPoints(12L), form.getEffectMarks(Rank.ONE));
        assertEquals(PathMarks.ofPoints(48L), form.getEffectMarks(Rank.TWO));
    }

    @Test
    @DisplayName("the malicious Gu bursts its evil thoughts and runs at level rank minus two")
    void malicious() {
        assertSame(ModPathEffectTypes.MALICIOUS_THOUGHT, ThoughtGeneration.Kind.MALICIOUS.getPathEffect());
        assertSame(ThoughtTag.EVIL, ThoughtGeneration.Kind.MALICIOUS.getBurstTag());
        for (int i = 0; i < MALICIOUS_BURSTS.size(); i++) {
            Rank rank = Rank.TWO.shift(i);
            EffectNumbers numbers = ThoughtGeneration.malicious(MALICIOUS_BURSTS.get(i), THOUGHT_TICKS)
                    .getNumbers(rank);
            assertEquals(200.0, numbers.get("duration_ticks"));
            assertEquals(i, numbers.get("effect_level"), rank + " runs at the wrong level");
            assertEquals((double) MALICIOUS_BURSTS.get(i), numbers.get("burst_thoughts"));
        }
    }

    @Test
    @DisplayName("a thought row below its lowest rank, amplified on its shield or not active is refused")
    void mismatches() {
        String low = assertThrows(IllegalStateException.class, () -> row(Rank.ONE,
                ThoughtGeneration.malicious(64L, THOUGHT_TICKS), GuAmplify.DURATION).validate("malicious_thought_gu_1"))
                .getMessage();
        assertTrue(low.contains("malicious_thought_gu_1") && low.contains("TWO"), low);
        assertThrows(IllegalStateException.class, () -> row(Rank.ONE, ThoughtGeneration.casual(THOUGHT_TICKS),
                GuAmplify.SHIELD).validate("casual_gu_1"));
        assertThrows(IllegalStateException.class, () -> GuRow.of(Rank.ONE, GuPath.WISDOM)
                .type(ThoughtGeneration.casual(THOUGHT_TICKS)).use(GuUse.PASSIVE).raise(GuRaise.NO_NEED)
                .validate("casual_gu_1"));
    }
}
