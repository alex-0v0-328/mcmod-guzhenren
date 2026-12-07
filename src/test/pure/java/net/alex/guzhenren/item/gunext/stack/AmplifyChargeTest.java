package net.alex.guzhenren.item.gunext.stack;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.Set;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static net.alex.guzhenren.TestBuffers.withBuffer;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 功倍增幅对设计表「功倍蛊」节：倍数 = 功倍蛊转数（2 / 3 / 4 / 5）；攻击增幅次数按目标频率高 20 / 中 5 / 低 1，护盾与时长
 * 1 次，无标记不可挂；目标转数不得高于功倍蛊、已有未用完的增幅不可重挂；乘倍数（时长饱和）；逐次扣到 0 即移除；存档与
 * 网络编解码往返。
 */

class AmplifyChargeTest {

    private static final ResourceLocation AMPLIFIER = ResourceLocation.fromNamespaceAndPath("guzhenren",
            "amplify_effect_gu_3");

    //region attaching [挂]
    @Test
    @DisplayName("the factor is the amplifier's rank: 2 / 3 / 4 / 5")
    void factorIsTheAmplifierRank() {
        assertEquals(2, AmplifyCharge.getFactor(Rank.TWO));
        assertEquals(3, AmplifyCharge.getFactor(Rank.THREE));
        assertEquals(4, AmplifyCharge.getFactor(Rank.FOUR));
        assertEquals(5, AmplifyCharge.getFactor(Rank.FIVE));
    }

    @Test
    @DisplayName("an attack charge lasts 20 / 5 / 1 attacks by the target's frequency; shield and duration one")
    void usesByKindAndFrequency() {
        assertEquals(20, AmplifyCharge.getUses(GuAmplify.ATTACK, GuRaise.DAILY_HIGH));
        assertEquals(5, AmplifyCharge.getUses(GuAmplify.ATTACK, GuRaise.DAILY_MID));
        assertEquals(1, AmplifyCharge.getUses(GuAmplify.ATTACK, GuRaise.DAILY_LOW));
        assertEquals(1, AmplifyCharge.getUses(GuAmplify.SHIELD, GuRaise.DAILY_MID));
        assertEquals(1, AmplifyCharge.getUses(GuAmplify.DURATION, GuRaise.DAILY_MID));
        assertEquals(1, AmplifyCharge.getUses(GuAmplify.DURATION, GuRaise.SINGLE_USE));
        for (GuRaise raise : GuRaise.values()) assertEquals(0, AmplifyCharge.getUses(GuAmplify.NONE, raise));
    }

    @Test
    @DisplayName("a charge is created from the amplifier's rank and the target's mark and frequency")
    void createsACharge() {
        assertEquals(new AmplifyCharge(3, 20, AMPLIFIER),
                AmplifyCharge.create(Rank.THREE, GuAmplify.ATTACK, GuRaise.DAILY_HIGH, AMPLIFIER));
        assertEquals(new AmplifyCharge(5, 1, AMPLIFIER),
                AmplifyCharge.create(Rank.FIVE, GuAmplify.DURATION, GuRaise.DAILY_MID, AMPLIFIER));
        assertThrows(IllegalArgumentException.class,
                () -> AmplifyCharge.create(Rank.THREE, GuAmplify.NONE, GuRaise.DAILY_MID, AMPLIFIER));
    }

    @Test
    @DisplayName("only a marked target no higher than the amplifier and carrying no charge can be amplified")
    void canAttach() {
        assertTrue(AmplifyCharge.canAttach(Rank.THREE, Rank.TWO, GuAmplify.ATTACK, null));
        assertTrue(AmplifyCharge.canAttach(Rank.THREE, Rank.THREE, GuAmplify.SHIELD, null));
        assertFalse(AmplifyCharge.canAttach(Rank.THREE, Rank.FOUR, GuAmplify.DURATION, null));
        assertFalse(AmplifyCharge.canAttach(Rank.FIVE, Rank.ONE, GuAmplify.NONE, null));
        assertFalse(AmplifyCharge.canAttach(Rank.FIVE, Rank.ONE, GuAmplify.ATTACK, new AmplifyCharge(2, 1, AMPLIFIER)));
    }
    //endregion

    //region scaling and spending [倍数与扣次]
    @Test
    @DisplayName("a charge multiplies a value and a duration by its factor; durations saturate")
    void scales() {
        AmplifyCharge charge = new AmplifyCharge(3, 5, AMPLIFIER);
        assertEquals(18.0F, charge.scale(6.0F));
        assertEquals(1_800, charge.scaleTicks(600));
        assertEquals(Integer.MAX_VALUE, charge.scaleTicks(Integer.MAX_VALUE));
    }

    @Test
    @DisplayName("each use takes one; the last use leaves no charge")
    void consumesToNothing() {
        AmplifyCharge charge = AmplifyCharge.create(Rank.TWO, GuAmplify.ATTACK, GuRaise.DAILY_HIGH, AMPLIFIER);
        for (int left = 19; left >= 1; left--) {
            charge = charge.consume();
            assertEquals(left, charge == null ? -1 : charge.usesLeft());
        }
        assertNull(charge == null ? null : charge.consume());
        assertNull(new AmplifyCharge(2, 1, AMPLIFIER).consume());
    }

    @Test
    @DisplayName("a decoded factor below one or negative uses are clamped")
    void clampsOnDecode() {
        AmplifyCharge clamped = new AmplifyCharge(0, -3, AMPLIFIER);
        assertEquals(1, clamped.factor());
        assertEquals(0, clamped.usesLeft());
    }
    //endregion

    //region codecs [编解码]
    @Test
    @DisplayName("the save codec writes factor, uses_left and amplifier and reads them back")
    void saveCodecRoundTrips() {
        AmplifyCharge charge = new AmplifyCharge(4, 5, AMPLIFIER);
        JsonObject encoded = AmplifyCharge.CODEC.encodeStart(JsonOps.INSTANCE, charge).getOrThrow().getAsJsonObject();
        assertEquals(Set.of("factor", "uses_left", "amplifier"), encoded.keySet());
        assertEquals(4, encoded.get("factor").getAsInt());
        assertEquals(5, encoded.get("uses_left").getAsInt());
        assertEquals("guzhenren:amplify_effect_gu_3", encoded.get("amplifier").getAsString());
        assertEquals(charge, AmplifyCharge.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());
    }

    @Test
    @DisplayName("the stream codec carries factor, uses left and amplifier in order")
    void streamCodecRoundTrips() {
        AmplifyCharge charge = new AmplifyCharge(5, 20, AMPLIFIER);
        withBuffer(buffer -> {
            AmplifyCharge.encode(buffer, charge);
            assertEquals(5, buffer.readVarInt());
            assertEquals(20, buffer.readVarInt());
            assertEquals(AMPLIFIER, buffer.readResourceLocation());
        });
        withBuffer(buffer -> {
            AmplifyCharge.encode(buffer, charge);
            assertEquals(charge, AmplifyCharge.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        });
    }
    //endregion
}
