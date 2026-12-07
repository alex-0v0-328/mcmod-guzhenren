package net.alex.guzhenren;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.util.Map;
import java.util.Set;
import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.body.Anatomy;
import net.alex.guzhenren.gameplay.body.Appendage;
import net.alex.guzhenren.gameplay.body.BodyData;
import net.alex.guzhenren.gameplay.body.BodyPart;
import net.alex.guzhenren.gameplay.body.Bone;
import net.alex.guzhenren.gameplay.body.ExtremePhysique;
import net.alex.guzhenren.gameplay.body.Flesh;
import net.alex.guzhenren.gameplay.body.Injury;
import net.alex.guzhenren.gameplay.body.Organ;
import net.alex.guzhenren.gameplay.body.Physique;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.body.Tendon;
import net.alex.guzhenren.gameplay.rewind.PlayerSnapshot.TemporaryZombie;
import net.alex.guzhenren.item.gu.engine.cast.GuCooldownData;
import net.alex.guzhenren.item.gu.form.resource.LeafGrowth;
import net.alex.guzhenren.item.gu.stack.AmplifyCharge;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SaveCodecTest {

    @Test
    void bodyCodecWritesOnlyTheCurrentFields() {
        JsonObject encoded = BodyData.CODEC.encodeStart(JsonOps.INSTANCE, new BodyData(
                SetHolder.EXTREME, ExtremePhysique.VERDANT_GREAT_SUN, BodyData.DEFAULT.race(),
                BodyData.DEFAULT.ageParts(), BodyData.DEFAULT.lifespanParts(), BodyData.UNTRACKED,
                BodyData.UNTRACKED, BodyData.NO_ZOMBIE_TIER, BodyData.NO_ZOMBIE_STRAIN, BodyData.UNTRACKED,
                Skin.NATIVE, BodyData.UNTRACKED, Tendon.NATIVE, Bone.NATIVE, Flesh.NATIVE, Anatomy.DEFAULT))
                .getOrThrow().getAsJsonObject();

        assertTrue(encoded.has("physiques"));
        assertTrue(encoded.has("extreme_physique"));
        assertFalse(encoded.has("life_form"));
        assertFalse(encoded.has("death_qi_lifespan_lost"));
    }

    @Test
    void bodyCodecRoundTripsTheZombieStrainAndReadsItsAbsenceAsNoSource() {
        BodyData hairy = BodyData.DEFAULT.with(Physique.TEMPORARY_ZOMBIE).withTemporaryZombieEndTick(2_400L)
                .withZombie(1, "hairy");
        JsonObject encoded = BodyData.CODEC.encodeStart(JsonOps.INSTANCE, hairy).getOrThrow().getAsJsonObject();
        assertEquals("hairy", encoded.get("zombie_strain").getAsString());
        assertEquals(hairy, BodyData.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());

        encoded.remove("zombie_strain");
        BodyData unknown = BodyData.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow();
        assertEquals(1, unknown.zombieTier());
        assertEquals(BodyData.NO_ZOMBIE_STRAIN, unknown.zombieStrain());
    }

    @Test
    void snapshotZombieRoundTripsAndMissingFieldsReadAsNone() {
        TemporaryZombie zombie = new TemporaryZombie(1_200L, 3, "plague");
        JsonObject encoded = TemporaryZombie.CODEC.encodeStart(JsonOps.INSTANCE, zombie).getOrThrow()
                .getAsJsonObject();
        assertEquals(Set.of("ticks_left", "tier", "strain"), encoded.keySet());
        assertEquals(zombie, TemporaryZombie.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());
        assertEquals(TemporaryZombie.NONE, TemporaryZombie.CODEC.parse(JsonOps.INSTANCE, new JsonObject())
                .getOrThrow());

        BodyData hairy = BodyData.DEFAULT.with(Physique.TEMPORARY_ZOMBIE).withTemporaryZombieEndTick(2_400L)
                .withZombie(1, "hairy");
        assertEquals(new TemporaryZombie(400L, 1, "hairy"), TemporaryZombie.of(hairy, 2_000L));
        assertEquals(TemporaryZombie.NONE, TemporaryZombie.of(hairy.with(Physique.ZOMBIE), 2_000L));
        assertEquals(TemporaryZombie.NONE, TemporaryZombie.of(BodyData.DEFAULT, 2_000L));
    }

    @Test
    void anatomyCodecKeepsOnlyInjuredEntries() {
        Anatomy anatomy = Anatomy.DEFAULT.withInjury(BodyPart.LEFT_ARM, Injury.SEVERE)
                .withInjury(BodyPart.HEAD, Injury.NONE).withInjury(Organ.EYES, Injury.CRIPPLED)
                .withAppendage(Appendage.WINGS, true);
        JsonObject encoded = Anatomy.CODEC.encodeStart(JsonOps.INSTANCE, anatomy).getOrThrow().getAsJsonObject();

        assertEquals(1, encoded.getAsJsonObject("limb_injuries").size());
        assertEquals("severe", encoded.getAsJsonObject("limb_injuries").get("left_arm").getAsString());
        assertEquals(anatomy, Anatomy.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());
    }

    @Test
    void retiredBodyKeysAreIgnored() {
        JsonObject retired = new JsonObject();
        retired.addProperty("life_form", "zombie");
        retired.addProperty("death_qi_lifespan_lost", 30L);

        BodyData decoded = BodyData.CODEC.parse(JsonOps.INSTANCE, retired).getOrThrow();
        assertTrue(decoded.physiques().isEmpty());
        assertEquals(BodyData.DEFAULT.lifespanParts(), decoded.lifespanParts());
    }

    @Test
    void retiredApertureKeysAreIgnoredAndNeverWritten() {
        JsonObject retired = JsonParser.parseString("""
                {"base_essence":100,"extreme_physique":"verdant_great_sun","zombie_opened":true}
                """).getAsJsonObject();

        Aperture decoded = Aperture.CODEC.parse(JsonOps.INSTANCE, retired).getOrThrow();
        assertEquals(100, decoded.baseEssence());

        JsonObject encoded = Aperture.CODEC.encodeStart(JsonOps.INSTANCE, decoded).getOrThrow().getAsJsonObject();
        assertFalse(encoded.has("extreme_physique"));
        assertFalse(encoded.has("zombie_opened"));
    }

    @Test
    void guSatietyRoundTripsAndMissingFieldsReadAsAnUnopenedEmptyDay() {
        GuSatiety satiety = new GuSatiety(3, 1_234_567L, 7, 2, 1, 1_234_568L, 2);
        JsonObject encoded = GuSatiety.CODEC.encodeStart(JsonOps.INSTANCE, satiety).getOrThrow().getAsJsonObject();
        assertEquals(3, encoded.get("stock").getAsInt());
        assertEquals(1_234_567L, encoded.get("day").getAsLong());
        assertEquals(7, encoded.get("used_today").getAsInt());
        assertEquals(2, encoded.get("overdraft_left").getAsInt());
        assertEquals(1, encoded.get("hungry_days").getAsInt());
        assertEquals(1_234_568L, encoded.get("penalty_day").getAsLong());
        assertEquals(2, encoded.get("penalty_cut").getAsInt());
        assertEquals(satiety, GuSatiety.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());

        GuSatiety bare = GuSatiety.CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow();
        assertEquals(new GuSatiety(0, GuSatiety.NO_DAY, 0, 0, 0, GuSatiety.NO_DAY, 0), bare);
    }

    @Test
    void refinedGuStateKeepsOnlyTheRefiningFields() {
        RefinedGuState state = new RefinedGuState(true, 800, 600);
        JsonObject encoded = RefinedGuState.CODEC.encodeStart(JsonOps.INSTANCE, state).getOrThrow()
                .getAsJsonObject();
        assertEquals(Set.of("refined", "refine_progress", "invested_essence"), encoded.keySet(),
                "satiety and the cooldown live in their own components");
        assertEquals(state, RefinedGuState.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());
        assertEquals(RefinedGuState.WILD, RefinedGuState.CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow());
    }

    @Test
    void amplifyChargeWritesItsThreeFieldsAndRoundTrips() {
        AmplifyCharge charge = new AmplifyCharge(3, 19,
                ResourceLocation.fromNamespaceAndPath("guzhenren", "amplify_effect_gu_3"));
        JsonObject encoded = AmplifyCharge.CODEC.encodeStart(JsonOps.INSTANCE, charge).getOrThrow().getAsJsonObject();
        assertEquals(Set.of("factor", "uses_left", "amplifier"), encoded.keySet());
        assertEquals("guzhenren:amplify_effect_gu_3", encoded.get("amplifier").getAsString());
        assertEquals(charge, AmplifyCharge.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());
    }

    @Test
    void guCooldownDataKeysByTheTypeTagPathAndRoundTrips() {
        GuCooldownData cooldowns = GuCooldownData.DEFAULT.with(GuType.MOON_BLADE, 1_210L, 1_200L);
        JsonObject encoded = GuCooldownData.CODEC.encodeStart(JsonOps.INSTANCE, cooldowns).getOrThrow()
                .getAsJsonObject();
        assertEquals(Set.of("type/attack/moon_blade"), encoded.keySet());
        assertEquals(1_210L, encoded.get("type/attack/moon_blade").getAsLong());
        assertEquals(cooldowns, GuCooldownData.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());
        assertEquals(GuCooldownData.DEFAULT, GuCooldownData.CODEC.parse(JsonOps.INSTANCE, new JsonObject())
                .getOrThrow());
        assertEquals(Map.of(), GuCooldownData.DEFAULT.until());
    }

    @Test
    void leafGrowthRoundTripsAndMissingFieldsReadAsAFullPlant() {
        LeafGrowth growth = new LeafGrowth(4, 12_345L);
        JsonObject encoded = LeafGrowth.CODEC.encodeStart(JsonOps.INSTANCE, growth).getOrThrow().getAsJsonObject();
        assertEquals(Set.of("leaves", "settled_at"), encoded.keySet());
        assertEquals(growth, LeafGrowth.CODEC.parse(JsonOps.INSTANCE, encoded).getOrThrow());
        assertEquals(LeafGrowth.FULL, LeafGrowth.CODEC.parse(JsonOps.INSTANCE, new JsonObject()).getOrThrow());
    }

    private static final class SetHolder {

        private static final java.util.Set<Physique> EXTREME = java.util.Set.of(Physique.EXTREME);
    }
}
