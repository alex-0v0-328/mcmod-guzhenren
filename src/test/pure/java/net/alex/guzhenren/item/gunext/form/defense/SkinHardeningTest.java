package net.alex.guzhenren.item.gunext.form.defense;

import java.util.Set;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 临时换皮形态（自旧 {@code SkinBehaviorTest} 拆出限时部分）：玉皮蛊[Jade Skin Gu]减伤 2、60 秒，白玉蛊[White Jade Gu]
 * 减伤 4、90 秒，各与一、二转冷却 {@code 30 × (R + 1)} 秒相同（{@code effect-numbers} 临时换皮节）；形态键为皮肤，载体肉体、
 * 道痕默认 12 / 48 点；表上两行过启动校验；限时皮不带时长、永久皮（归皮肤强化）、非时长增幅与非主动都被点名拒绝。
 */

class SkinHardeningTest {

    private static final TagKey<Item> FOOD = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("guzhenren", "test_feed"));
    private static final int JADE_TICKS = 60 * Ticks.SECOND;
    private static final int WHITE_JADE_TICKS = 90 * Ticks.SECOND;

    private static GuTagSet tags(GuAmplify amplify, GuUse... uses) {
        return new GuTagSet(GuPath.EARTH, GuType.SKIN_HARDENING, Set.of(uses), GuRaise.DAILY_MID,
                GuTarget.SELF_BODY, amplify);
    }

    private static GuRow row(Rank rank, SkinHardening form) {
        return GuRow.of(rank, GuPath.EARTH).type(form).use(GuUse.ACTIVE).raise(GuRaise.DAILY_MID).food(FOOD)
                .target(GuTarget.SELF_BODY).amplify(GuAmplify.DURATION);
    }

    @Test
    @DisplayName("jade skin takes 2 off a hit for 60 s and white jade 4 for 90 s, each as long as its cooldown")
    void numbers() {
        EffectNumbers jade = new SkinHardening(Skin.JADE_SKIN, JADE_TICKS).getNumbers(Rank.ONE);
        EffectNumbers white = new SkinHardening(Skin.WHITE_JADE_SKIN, WHITE_JADE_TICKS).getNumbers(Rank.TWO);

        assertEquals(2.0, jade.get(SkinHardening.DAMAGE_REDUCTION));
        assertEquals(1_200.0, jade.get(SkinHardening.DURATION));
        assertEquals(4.0, white.get(SkinHardening.DAMAGE_REDUCTION));
        assertEquals(1_800.0, white.get(SkinHardening.DURATION));
        assertEquals(1_200, GuType.SKIN_HARDENING.getCooldown().getTicks(Rank.ONE));
        assertEquals(1_800, GuType.SKIN_HARDENING.getCooldown().getTicks(Rank.TWO));
    }

    @Test
    @DisplayName("a skin hardening is keyed by its skin and carried by the body with the default 12 and 48 marks")
    void declaration() {
        SkinHardening jade = new SkinHardening(Skin.JADE_SKIN, JADE_TICKS);
        SkinHardening white = new SkinHardening(Skin.WHITE_JADE_SKIN, WHITE_JADE_TICKS);

        assertEquals(GuType.SKIN_HARDENING, jade.getType());
        assertEquals(InputProfile.HOLD, jade.getInput());
        assertEquals(Skin.JADE_SKIN, jade.getEffectKey());
        assertEquals(Skin.WHITE_JADE_SKIN, white.getEffectKey());
        assertEquals(WHITE_JADE_TICKS, white.getDurationTicks());
        assertEquals(EffectCarrier.BODY, jade.getCarrier());
        assertEquals(PathMarks.ofPoints(12L), jade.getEffectMarks(Rank.ONE));
        assertEquals(PathMarks.ofPoints(48L), white.getEffectMarks(Rank.TWO));
    }

    @Test
    @DisplayName("the table's jade skin and white jade rows pass the startup check")
    void tableRowsPass() {
        assertDoesNotThrow(() -> row(Rank.ONE, new SkinHardening(Skin.JADE_SKIN, JADE_TICKS)).validate("jade"));
        assertDoesNotThrow(
                () -> row(Rank.TWO, new SkinHardening(Skin.WHITE_JADE_SKIN, WHITE_JADE_TICKS)).validate("white"));
    }

    @Test
    @DisplayName("a timed skin without a duration is refused at registration and names the Gu")
    void aTimedSkinNeedsADuration() {
        String message = assertThrows(IllegalStateException.class,
                () -> row(Rank.ONE, new SkinHardening(Skin.JADE_SKIN, 0)).validate("jade_skin_gu_1")).getMessage();
        assertTrue(message.contains("'jade_skin_gu_1'") && message.contains("no time"), message);
        assertThrows(IllegalStateException.class,
                () -> row(Rank.TWO, new SkinHardening(Skin.WHITE_JADE_SKIN, 0)).validate("white_jade_gu_2"));
    }

    @Test
    @DisplayName("a permanent skin is skin enhancement's and is refused at registration, naming the Gu")
    void aPermanentSkinIsRefused() {
        for (Skin permanent : new Skin[] {Skin.BRONZE_SKIN_1, Skin.BRONZE_SKIN_4, Skin.IRON_SKIN_1, Skin.IRON_SKIN_4}) {
            String message = assertThrows(IllegalStateException.class,
                    () -> row(Rank.ONE, new SkinHardening(permanent, JADE_TICKS)).validate(permanent.name()))
                    .getMessage();
            assertTrue(message.contains("'" + permanent.name() + "'") && message.contains("permanent"), message);
        }
    }

    @Test
    @DisplayName("a skin hardening that is not active or is amplified on attacks or shields is refused")
    void mismatches() {
        SkinHardening jade = new SkinHardening(Skin.JADE_SKIN, JADE_TICKS);

        assertNotNull(jade.getMismatch(Rank.ONE, tags(GuAmplify.DURATION, GuUse.PASSIVE)));
        assertNotNull(jade.getMismatch(Rank.ONE, tags(GuAmplify.ATTACK, GuUse.ACTIVE)));
        assertNotNull(jade.getMismatch(Rank.ONE, tags(GuAmplify.SHIELD, GuUse.ACTIVE)));
    }
}
