package net.alex.guzhenren.item.gunext.stack;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static net.alex.guzhenren.TestBuffers.withBuffer;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 新蛊虫饱食度记录的存档与网络编解码：七个字段（含每日限次的 {@code penalty_day}、{@code penalty_cut}）往返；缺字段读作
 * 没开份、不在罚期的空记录；负值夹到 0（日序号除外）；开份判定认今天与「未来」的日序号。
 */

class GuSatietyCodecTest {

    @Test
    @DisplayName("the save codec writes all seven fields and reads them back")
    void saveCodecRoundTrips() {
        GuSatiety satiety = new GuSatiety(3, 1_234_567L, 4, 1, 1, 1_234_568L, 2);
        JsonObject encoded = GuSatiety.CODEC.encodeStart(JsonOps.INSTANCE, satiety).getOrThrow().getAsJsonObject();
        assertEquals(Set.of("stock", "day", "used_today", "overdraft_left", "hungry_days", "penalty_day",
                "penalty_cut"), encoded.keySet());
        assertEquals(1_234_568L, encoded.get("penalty_day").getAsLong());
        assertEquals(2, encoded.get("penalty_cut").getAsInt());
        assertEquals(satiety, GuSatiety.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());
    }

    @Test
    @DisplayName("missing fields read as an unopened day outside any penalty")
    void missingFieldsReadAsEmpty() {
        GuSatiety bare = GuSatiety.CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();
        assertEquals(GuSatiety.EMPTY, bare);
        assertEquals(-1L, bare.day());
        assertEquals(-1L, bare.penaltyDay());
        assertEquals(0, bare.penaltyCut());
    }

    @Test
    @DisplayName("the stream codec carries the seven fields in order")
    void streamCodecRoundTrips() {
        GuSatiety satiety = new GuSatiety(5, 77L, 3, 2, 1, GuSatiety.NO_DAY, 0);
        withBuffer(buffer -> {
            GuSatiety.encode(buffer, satiety);
            assertEquals(5, buffer.readVarInt());
            assertEquals(77L, buffer.readVarLong());
            assertEquals(3, buffer.readVarInt());
            assertEquals(2, buffer.readVarInt());
            assertEquals(1, buffer.readVarInt());
            assertEquals(GuSatiety.NO_DAY, buffer.readVarLong());
            assertEquals(0, buffer.readVarInt());
        });
        GuSatiety penalized = new GuSatiety(0, 90L, 5, 0, 0, 91L, 2);
        withBuffer(buffer -> {
            GuSatiety.encode(buffer, penalized);
            assertEquals(penalized, GuSatiety.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        });
    }

    @Test
    @DisplayName("negative counts clamp to zero; day numbers keep their value")
    void clampsCounts() {
        GuSatiety clamped = new GuSatiety(-1, -1L, -2, -3, -4, -1L, -5);
        assertEquals(new GuSatiety(0, -1L, 0, 0, 0, -1L, 0), clamped);
    }

    @Test
    @DisplayName("a share opened today or on a future day counts as open; none or an older one does not")
    void openOnToday() {
        assertTrue(new GuSatiety(1, 10L, 1, 0, 0, GuSatiety.NO_DAY, 0).isOpenOn(10L));
        assertTrue(new GuSatiety(1, 12L, 1, 0, 0, GuSatiety.NO_DAY, 0).isOpenOn(10L));
        assertFalse(new GuSatiety(1, 9L, 1, 0, 0, GuSatiety.NO_DAY, 0).isOpenOn(10L));
        assertFalse(GuSatiety.EMPTY.isOpenOn(10L));
    }
}
