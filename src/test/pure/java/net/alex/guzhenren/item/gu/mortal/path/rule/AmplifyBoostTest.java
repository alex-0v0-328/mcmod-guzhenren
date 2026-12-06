package net.alex.guzhenren.item.gu.mortal.path.rule;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.alex.guzhenren.Guzhenren;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static net.alex.guzhenren.TestBuffers.withBuffer;
import static org.junit.jupiter.api.Assertions.assertEquals;

/** 功倍修饰的载荷：扣次只减剩余次数、其余字段不动；存档与同步编解码各自往返，存档字段名固定。 */

class AmplifyBoostTest {

    private static final ResourceLocation MOONLIGHT = Guzhenren.id("moonlight_gu_1");
    private static final ResourceLocation AMPLIFIER = Guzhenren.id("amplify_effect_gu_5");

    private static AmplifyBoost boost(int usesLeft) { return new AmplifyBoost(5, usesLeft, MOONLIGHT, AMPLIFIER); }

    @Test
    @DisplayName("spending one use lowers only the uses left and never mutates the original")
    void spendOneLowersOnlyTheUsesLeft() {
        AmplifyBoost thirty = boost(30);

        AmplifyBoost next = thirty.spendOne();

        assertEquals(boost(29), next);
        assertEquals(5, next.factor());
        assertEquals(MOONLIGHT, next.target());
        assertEquals(AMPLIFIER, next.amplifier());
        assertEquals(30, thirty.usesLeft());
        assertEquals(0, boost(1).spendOne().usesLeft());
    }

    @Test
    @DisplayName("the save codec writes factor, uses_left, target and amplifier and reads them back")
    void saveCodecRoundTrips() {
        AmplifyBoost original = boost(12);

        JsonElement saved = AmplifyBoost.CODEC.codec().encodeStart(JsonOps.INSTANCE, original).result().orElseThrow();

        JsonObject object = saved.getAsJsonObject();
        assertEquals(5, object.get("factor").getAsInt());
        assertEquals(12, object.get("uses_left").getAsInt());
        assertEquals("guzhenren:moonlight_gu_1", object.get("target").getAsString());
        assertEquals("guzhenren:amplify_effect_gu_5", object.get("amplifier").getAsString());
        assertEquals(original, AmplifyBoost.CODEC.codec().parse(JsonOps.INSTANCE, saved).result().orElseThrow());
    }

    @Test
    @DisplayName("the sync codec round-trips the boost and leaves no byte behind")
    void streamCodecRoundTrips() {
        AmplifyBoost original = boost(30);

        withBuffer(buffer -> {
            AmplifyBoost.STREAM_CODEC.encode(buffer, original);
            assertEquals(original, AmplifyBoost.STREAM_CODEC.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        });
    }
}
