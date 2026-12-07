package net.alex.guzhenren.item.gunext.form.effect;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 自身时间加速形态（两更蛊、三更蛊）的声明：表上的行（四 / 五转宙道、主动 + 一次性消耗、作用自身肉体、增幅时长）过启动
 * 校验；一按即用；持续 5 分钟；肉体载体，道痕为默认 768 / 3,072 点；不靠形态键反查；只许时长增幅、须主动。
 * <ul>
 *   <li>⚠ 时间流速效果用未绑定的持有者，覆写取注册表返回 {@code null}：{@code DeferredHolder.create} 会类加载
 *       {@code BuiltInRegistries}，纯单测没有引导。</li>
 * </ul>
 */

class TimeAccelerationTest {

    private static final int WATCH_TICKS = 5 * Ticks.MINUTE;

    private static TimeAcceleration watch(String effect) {
        DeferredHolder<MobEffect, MobEffect> rate =
                new DeferredHolder<>(ResourceKey.create(Registries.MOB_EFFECT, Guzhenren.id(effect))) {
                    @Override
                    protected Registry<MobEffect> getRegistry() { return null; }
                };
        return new TimeAcceleration(rate, WATCH_TICKS);
    }

    private static GuRow row(Rank rank, TimeAcceleration form, GuAmplify amplify) {
        return GuRow.of(rank, GuPath.TIME).type(form).use(GuUse.ACTIVE, GuUse.CONSUMABLE).raise(GuRaise.SINGLE_USE)
                .target(GuTarget.SELF_BODY).amplify(amplify);
    }

    @Test
    @DisplayName("the second and third watch rows as the table declares them pass the startup check")
    void tableRowsPass() {
        assertDoesNotThrow(() -> row(Rank.FOUR, watch("second_watch_gu"), GuAmplify.DURATION)
                .validate("second_watch_gu_4"));
        assertDoesNotThrow(() -> row(Rank.FIVE, watch("third_watch_gu"), GuAmplify.DURATION)
                .validate("third_watch_gu_5"));
    }

    @Test
    @DisplayName("a watch is used on one press, lasts five minutes and marks the body with the default points")
    void declaration() {
        TimeAcceleration form = watch("second_watch_gu");
        assertSame(GuType.TIME_ACCELERATION, form.getType());
        assertSame(InputProfile.INSTANT, form.getInput());
        assertEquals(6_000.0, form.getNumbers(Rank.FOUR).get("duration_ticks"));
        assertSame(EffectCarrier.BODY, form.getCarrier());
        assertEquals(PathMarks.ofPoints(768L), form.getEffectMarks(Rank.FOUR));
        assertEquals(PathMarks.ofPoints(3_072L), form.getEffectMarks(Rank.FIVE));
        assertNull(form.getEffectKey());
    }

    @Test
    @DisplayName("a watch amplified on its shield, or not active, is refused and names the Gu")
    void mismatches() {
        String shield = assertThrows(IllegalStateException.class,
                () -> row(Rank.FOUR, watch("second_watch_gu"), GuAmplify.SHIELD).validate("second_watch_gu_4"))
                .getMessage();
        assertTrue(shield.contains("second_watch_gu_4") && shield.contains("SHIELD"), shield);
        assertThrows(IllegalStateException.class, () -> GuRow.of(Rank.FOUR, GuPath.TIME).type(watch("second_watch_gu"))
                .use(GuUse.PASSIVE).raise(GuRaise.NO_NEED).validate("second_watch_gu_4"));
    }
}
