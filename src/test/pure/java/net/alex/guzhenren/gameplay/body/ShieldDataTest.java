package net.alex.guzhenren.gameplay.body;

import static net.alex.guzhenren.TestBuffers.withBuffer;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ShieldDataTest {

    private static final String CLIPS = "assets/guzhenren/animmodels/animations/biped/skill/";
    private static final ShieldLayer FULL = new ShieldLayer(ShieldType.HEAVENLY_MUGWORT, 180.0F, 180.0F, 600L);

    @Test
    @DisplayName("each raise lays its own layer on top: three raises keep three layers with their own points and ends")
    void eachRaiseAddsItsOwnLayer() {
        ShieldLayer first = layer(180.0F, 2_400L);
        ShieldLayer second = layer(270.0F, 3_000L);
        ShieldLayer third = layer(540.0F, 4_800L);
        ShieldData shield = ShieldData.DEFAULT.raise(first).raise(second).raise(third);

        assertEquals(List.of(third, second, first), shield.layers());
        assertEquals(third, shield.find(ShieldType.HEAVENLY_MUGWORT));
        assertEquals(third, shield.findUp(ShieldType.HEAVENLY_MUGWORT, 0L));
        assertEquals(3, shield.count(ShieldType.HEAVENLY_MUGWORT, 0L));
        assertEquals(4_800L, shield.getTicksLeft(ShieldType.HEAVENLY_MUGWORT, 0L));
        assertEquals(990.0F, shield.getPoints(0L));
        assertNull(ShieldData.DEFAULT.find(ShieldType.HEAVENLY_MUGWORT));
        assertEquals(0, ShieldData.DEFAULT.count(ShieldType.HEAVENLY_MUGWORT, 0L));
        assertEquals(0L, ShieldData.DEFAULT.getTicksLeft(ShieldType.HEAVENLY_MUGWORT, 0L));
        assertEquals(ShieldData.DEFAULT, shield.without(ShieldType.HEAVENLY_MUGWORT));
    }

    @Test
    @DisplayName("the oldest layer running out leaves the newer ones as they were")
    void theOldestRunningOutLeavesTheOthers() {
        ShieldLayer oldest = layer(180.0F, 2_400L);
        ShieldLayer middle = layer(180.0F, 3_000L);
        ShieldLayer newest = layer(180.0F, 4_800L);
        ShieldData shield = ShieldData.DEFAULT.raise(oldest).raise(middle).raise(newest);

        assertEquals(List.of(newest, middle), shield.onlyUp(2_400L).layers());
        assertEquals(2, shield.count(ShieldType.HEAVENLY_MUGWORT, 2_400L));
        assertEquals(2_400L, shield.getTicksLeft(ShieldType.HEAVENLY_MUGWORT, 2_400L));
        assertEquals(newest, shield.findUp(ShieldType.HEAVENLY_MUGWORT, 4_799L));
        assertEquals(1, shield.count(ShieldType.HEAVENLY_MUGWORT, 3_000L));
        assertNull(shield.findUp(ShieldType.HEAVENLY_MUGWORT, 4_800L));
    }

    @Test
    @DisplayName("the newest layer spent while an older one is up: findUp skips it, find still sees it")
    void findUpSkipsASpentNewestLayer() {
        ShieldLayer older = layer(180.0F, 2_400L);
        ShieldData shield = ShieldData.DEFAULT.raise(older).raise(layer(180.0F, 4_800L).withPoints(0.0F));

        assertEquals(older, shield.findUp(ShieldType.HEAVENLY_MUGWORT, 0L));
        assertEquals(0.0F, shield.find(ShieldType.HEAVENLY_MUGWORT).points());
        assertEquals(1, shield.count(ShieldType.HEAVENLY_MUGWORT, 0L));
        assertEquals(2_400L, shield.getTicksLeft(ShieldType.HEAVENLY_MUGWORT, 0L));
    }

    @Test
    @DisplayName("there is no cap: ten raises keep ten layers")
    void noCap() {
        ShieldData shield = ShieldData.DEFAULT;
        for (int raise = 1; raise <= 10; raise++) shield = shield.raise(layer(180.0F, 2_400L + raise));

        assertEquals(10, shield.layers().size());
        assertEquals(10, shield.count(ShieldType.HEAVENLY_MUGWORT, 0L));
        assertEquals(1_800.0F, shield.getPoints(0L));
        assertEquals(2_410L, shield.getTicksLeft(ShieldType.HEAVENLY_MUGWORT, 0L));
    }

    @Test
    @DisplayName("the totals and isUp skip a layer whose time ran out or whose points are spent")
    void totalsSkipLayersDown() {
        ShieldData shield = new ShieldData(List.of(FULL, FULL.withPoints(0.0F)));

        assertTrue(shield.isUp(599L));
        assertEquals(180.0F, shield.getPoints(599L));
        assertEquals(180.0F, shield.getMax(599L));
        assertFalse(shield.isUp(600L));
        assertEquals(0.0F, shield.getPoints(600L));
        assertEquals(ShieldData.DEFAULT, shield.onlyUp(600L));
    }

    @Test
    @DisplayName("the layers round-trip through the save codec and the stream codec in order")
    void roundTrips() {
        ShieldData shield = new ShieldData(List.of(FULL.withPoints(12.5F), FULL));

        Tag tag = ShieldData.CODEC.encodeStart(NbtOps.INSTANCE, shield).getOrThrow();
        assertEquals(shield, ShieldData.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow());

        withBuffer(buffer -> {
            ShieldData.encode(buffer, shield);
            assertEquals(shield, ShieldData.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        });
    }

    @Test
    @DisplayName("the shield clip ships: 0.6 s, chest and arms out and back, on a composite layer that leaves the legs alone")
    void theShieldClipKeepsItsTiming() throws IOException {
        JsonObject clip = read("shield_raise.json");
        for (String name : List.of("Chest", "Arm_R", "Hand_R", "Arm_L", "Hand_L")) {
            JsonObject joint = getJoint(clip, name);
            JsonArray times = joint.getAsJsonArray("time");
            JsonArray keys = joint.getAsJsonArray("transform");
            assertEquals(0.6D, times.get(times.size() - 1).getAsDouble(), 1.0E-9D);
            assertEquals(keys.get(0), keys.get(keys.size() - 1), name + " ends where it started");
            assertNotEquals(keys.get(0), keys.get(keys.size() / 2), name + " leaves its rest on the way");
        }

        JsonObject data = read("data/shield_raise.json");
        assertEquals("COMPOSITE_LAYER", data.get("layer").getAsString());
        assertEquals("HIGH", data.get("priority").getAsString());
        JsonArray masks = data.getAsJsonArray("masks");
        assertEquals(1, masks.size());
        assertEquals("ALL", masks.get(0).getAsJsonObject().get("livingmotion").getAsString());
        assertEquals("guzhenren:chest_arms", masks.get(0).getAsJsonObject().get("type").getAsString());

        List<String> joints = new java.util.ArrayList<>();
        read("../../../joint_mask/biped/chest_arms.json").getAsJsonArray("joints")
                .forEach(joint -> joints.add(joint.getAsString()));
        assertTrue(joints.containsAll(List.of("Chest", "Head", "Arm_R", "Hand_R", "Arm_L", "Hand_L")));
        for (String kept : List.of("Root", "Torso", "Thigh_R", "Leg_R", "Thigh_L", "Leg_L")) {
            assertFalse(joints.contains(kept), kept + " stays with the base layer");
        }
    }

    private static ShieldLayer layer(float points, long endTick) {
        return new ShieldLayer(ShieldType.HEAVENLY_MUGWORT, points, points, endTick);
    }

    private static JsonObject getJoint(JsonObject clip, String name) {
        for (JsonElement bone : clip.getAsJsonArray("animation")) {
            JsonObject joint = bone.getAsJsonObject();
            if (joint.get("name").getAsString().equals(name)) return joint;
        }
        throw new AssertionError("no " + name + " joint in the shield clip");
    }

    private static JsonObject read(String file) throws IOException {
        try (InputStream in = ShieldDataTest.class.getClassLoader().getResourceAsStream(CLIPS + file)) {
            assertNotNull(in, () -> file + " is not on the classpath");
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        }
    }
}
