package net.alex.guzhenren.effect.timed;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffectCategory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;

/**
 * 恶念蛊[Malicious Thought Gu]效果的脉冲次数：效果要求效果注册表已绑定才能构造，故放在 GameTest。持续时长（10 秒）取自
 * 蛊虫行声明里念头形态的 {@code duration_ticks}，数一遍它跨越的刻里有几次脉冲，应恰为 10 次。
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MaliciousThoughtPulseGameTests {

    private static final long[] EVIL_PER_SECOND = { 2L, 20L, 200L, 2_000L };

    private MaliciousThoughtPulseGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void maliciousThoughtPulsesExactlyTenTimesInTenSeconds(GameTestHelper helper) {
        MaliciousThoughtGuEffect effect = new MaliciousThoughtGuEffect(
                MobEffectCategory.BENEFICIAL, 0, EVIL_PER_SECOND);
        GuRow row = ((GuRow.Holder) ModItems.MALICIOUS_THOUGHT_GU_2.get()).getRow();
        int lasts = (int) row.getForm().getNumbers(row.getRank()).get("duration_ticks");
        int count = 0;
        for (int duration = lasts; duration > 0; duration--) {
            if (effect.isPulseTick(duration)) count++;
        }
        assertEquals(10, count);
        helper.succeed();
    }
}
