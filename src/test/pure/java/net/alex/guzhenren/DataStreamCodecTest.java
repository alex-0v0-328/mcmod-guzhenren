package net.alex.guzhenren;

import io.netty.handler.codec.DecoderException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Function;
import net.alex.guzhenren.core.ModByteBufs;
import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.Cultivation;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.Region;
import net.alex.guzhenren.gameplay.aperture.Stage;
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
import net.alex.guzhenren.gameplay.body.Race;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.body.Tendon;
import net.alex.guzhenren.gameplay.mind.GuRecipeKnowledgeData;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gu.engine.cast.GuCooldownData;
import net.alex.guzhenren.item.gu.form.resource.LeafGrowth;
import net.alex.guzhenren.item.gu.stack.AmplifyCharge;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static net.alex.guzhenren.TestBuffers.withBuffer;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DataStreamCodecTest {

    @Test
    @DisplayName("Aperture stream codec preserves nullable paths, the second flag, the regions and all sentinels")
    void apertureRoundTrip() {
        Map<Region, Cultivation> elsewhere =
                Map.of(Region.SOUTHERN_BORDER, new Cultivation(Rank.FOUR, Stage.MIDDLE));
        Aperture expected = new Aperture(Rank.THREE, Stage.UPPER, 83, 12_345L, GuPath.TIME, null, 678L, 73,
                987_654L, 42, true, true, true, Region.SOUTHERN_BORDER, Region.NORTHERN_PLAINS, elsewhere);
        withBuffer(buffer -> {
            Aperture.encode(buffer, expected);
            assertEquals(expected.rank(), ModByteBufs.readEnum(buffer, Rank.class));
            assertEquals(expected.stage(), ModByteBufs.readEnum(buffer, Stage.class));
            assertEquals(expected.baseEssence(), buffer.readVarInt());
            assertEquals(expected.currentEssence(), buffer.readVarLong());
            assertEquals(expected.primaryPath(), ModByteBufs.readNullableEnum(buffer, GuPath.class));
            assertEquals(expected.secondaryPath(), ModByteBufs.readNullableEnum(buffer, GuPath.class));
            assertEquals(expected.distilledEssence(), buffer.readVarLong());
            assertEquals(expected.pressure(), buffer.readVarInt());
            assertEquals(expected.pressureDeadlineTick(), buffer.readVarLong());
            assertEquals(expected.nourishProgress(), buffer.readVarInt());
            assertEquals(expected.petrified(), buffer.readBoolean());
            assertEquals(expected.distilling(), buffer.readBoolean());
            assertEquals(expected.second(), buffer.readBoolean());
            assertEquals(expected.aura(), ModByteBufs.readEnum(buffer, Region.class));
            assertEquals(expected.site(), ModByteBufs.readEnum(buffer, Region.class));
            assertEquals(elsewhere, ModByteBufs.readEnumMap(buffer, Region.class, Cultivation::decode));
            assertEquals(0, buffer.readableBytes());

            ModByteBufs.writeEnum(buffer, expected.rank());
            ModByteBufs.writeEnum(buffer, expected.stage());
            buffer.writeVarInt(expected.baseEssence());
            buffer.writeVarLong(expected.currentEssence());
            ModByteBufs.writeNullableEnum(buffer, expected.primaryPath());
            ModByteBufs.writeNullableEnum(buffer, expected.secondaryPath());
            buffer.writeVarLong(expected.distilledEssence());
            buffer.writeVarInt(expected.pressure());
            buffer.writeVarLong(expected.pressureDeadlineTick());
            buffer.writeVarInt(expected.nourishProgress());
            buffer.writeBoolean(expected.petrified());
            buffer.writeBoolean(expected.distilling());
            buffer.writeBoolean(expected.second());
            ModByteBufs.writeEnum(buffer, expected.aura());
            ModByteBufs.writeEnum(buffer, expected.site());
            ModByteBufs.writeEnumMap(buffer, elsewhere, Cultivation::encode);
            assertEquals(expected, Aperture.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        });
    }

    @Test
    @DisplayName("Enum codecs reject out-of-range and negative ordinals as malformed packets")
    void enumCodecsRejectOutOfRangeOrdinals() {
        withBuffer(buffer -> {
            buffer.writeVarInt(Rank.values().length);
            assertThrows(DecoderException.class, () -> ModByteBufs.readEnum(buffer, Rank.class));
            buffer.clear();
            buffer.writeVarInt(-1);
            assertThrows(DecoderException.class, () -> ModByteBufs.readEnum(buffer, Rank.class));
            buffer.clear();
            buffer.writeVarInt(GuPath.values().length + 1);
            assertThrows(DecoderException.class, () -> ModByteBufs.readNullableEnum(buffer, GuPath.class));
            buffer.clear();
            buffer.writeVarInt(-1);
            assertThrows(DecoderException.class, () -> ModByteBufs.readNullableEnum(buffer, GuPath.class));
            buffer.clear();

            GuPath last = GuPath.values()[GuPath.values().length - 1];
            buffer.writeVarInt(GuPath.values().length);
            assertEquals(last, ModByteBufs.readNullableEnum(buffer, GuPath.class));
        });
    }

    @Test
    @DisplayName("BodyData stream codec preserves anchors, zombie tier and strain, and anatomy")
    void bodyRoundTrip() {
        Anatomy anatomy = Anatomy.DEFAULT.withInjury(BodyPart.TORSO, Injury.MODERATE)
                .withInjury(Organ.MOUTH, Injury.SEVERE).withAppendage(Appendage.HORNS, true);
        BodyData expected = new BodyData(Set.of(Physique.TEMPORARY_ZOMBIE, Physique.EXTREME),
                ExtremePhysique.GREAT_STRENGTH_TRUE_MARTIAL, Race.DRAGONMEN, 123L, 456L, 789L, 654L, 4, "blood_wight",
                987L, Skin.JADE_SKIN, 1_234L, Tendon.STEEL_TENDON_4, Bone.IRON_BONE_3, Flesh.NATIVE, anatomy);
        withBuffer(buffer -> {
            BodyData.encode(buffer, expected);
            assertEquals(expected.physiques(), ModByteBufs.readEnumSet(buffer, Physique.class));
            assertEquals(expected.extremePhysique(), ModByteBufs.readEnum(buffer, ExtremePhysique.class));
            assertEquals(expected.race(), ModByteBufs.readEnum(buffer, Race.class));
            assertEquals(expected.ageParts(), buffer.readVarLong());
            assertEquals(expected.lifespanParts(), buffer.readVarLong());
            assertEquals(expected.lastDayIndex(), buffer.readVarLong());
            assertEquals(expected.temporaryZombieEndTick(), buffer.readVarLong());
            assertEquals(expected.zombieTier(), buffer.readVarInt());
            assertEquals("blood_wight", buffer.readUtf(BodyData.MAX_STRAIN_LENGTH));
            assertEquals(expected.lastBilledTick(), buffer.readVarLong());
            assertEquals(expected.skin(), ModByteBufs.readEnum(buffer, Skin.class));
            assertEquals(expected.skinEndTick(), buffer.readVarLong());
            assertEquals(expected.tendon(), ModByteBufs.readEnum(buffer, Tendon.class));
            assertEquals(expected.bone(), ModByteBufs.readEnum(buffer, Bone.class));
            assertEquals(expected.flesh(), ModByteBufs.readEnum(buffer, Flesh.class));
            for (BodyPart part : BodyPart.values()) {
                assertEquals(anatomy.getInjury(part), ModByteBufs.readEnum(buffer, Injury.class));
            }
            for (Organ organ : Organ.values()) {
                assertEquals(anatomy.getInjury(organ), ModByteBufs.readEnum(buffer, Injury.class));
            }
            assertEquals(anatomy.appendages(), ModByteBufs.readEnumSet(buffer, Appendage.class));
            assertEquals(0, buffer.readableBytes());

            ModByteBufs.writeEnumSet(buffer, expected.physiques());
            ModByteBufs.writeEnum(buffer, expected.extremePhysique());
            ModByteBufs.writeEnum(buffer, expected.race());
            buffer.writeVarLong(expected.ageParts());
            buffer.writeVarLong(expected.lifespanParts());
            buffer.writeVarLong(expected.lastDayIndex());
            buffer.writeVarLong(expected.temporaryZombieEndTick());
            buffer.writeVarInt(expected.zombieTier());
            buffer.writeUtf(expected.zombieStrain(), BodyData.MAX_STRAIN_LENGTH);
            buffer.writeVarLong(expected.lastBilledTick());
            ModByteBufs.writeEnum(buffer, expected.skin());
            buffer.writeVarLong(expected.skinEndTick());
            ModByteBufs.writeEnum(buffer, expected.tendon());
            ModByteBufs.writeEnum(buffer, expected.bone());
            ModByteBufs.writeEnum(buffer, expected.flesh());
            Anatomy.encode(buffer, anatomy);
            assertEquals(expected, BodyData.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        });
    }

    @Test
    @DisplayName("ApertureData, GuRecipeKnowledgeData and LeafGrowth stream codecs roundtrip")
    void smallRecordsRoundTrip() {
        Aperture first = new Aperture(Rank.TWO, Stage.MIDDLE, 61, 900L, GuPath.STRENGTH, GuPath.WOOD, 12L, 30,
                4_000L, 55, false, false, false);
        Aperture second = Aperture.createSecond(Rank.ONE);
        assertRoundTrip(new ApertureData(List.of(first, second)), ApertureData::encode, ApertureData::decode);
        assertRoundTrip(new GuRecipeKnowledgeData(List.of("guzhenren:moonlight_gu_1", "guzhenren:hope_gu_1")),
                GuRecipeKnowledgeData::encode, GuRecipeKnowledgeData::decode);
        assertRoundTrip(new LeafGrowth(4, 12_345L), LeafGrowth::encode, LeafGrowth::decode);
    }

    @Test
    @DisplayName("GuSatiety stream codec writes stock, day, uses of the day, overdraft, hungry days and the penalty "
            + "day and cut in order")
    void guSatietyRoundTrip() {
        GuSatiety expected = new GuSatiety(3, 1_234_567L, 7, 2, 1, 1_234_568L, 2);
        withBuffer(buffer -> {
            GuSatiety.encode(buffer, expected);
            assertEquals(expected.stock(), buffer.readVarInt());
            assertEquals(expected.day(), buffer.readVarLong());
            assertEquals(expected.usedToday(), buffer.readVarInt());
            assertEquals(expected.overdraftLeft(), buffer.readVarInt());
            assertEquals(expected.hungryDays(), buffer.readVarInt());
            assertEquals(expected.penaltyDay(), buffer.readVarLong());
            assertEquals(expected.penaltyCut(), buffer.readVarInt());
            assertEquals(0, buffer.readableBytes());
        });
        assertRoundTrip(expected, GuSatiety::encode, GuSatiety::decode);
        assertRoundTrip(new GuSatiety(2, GuSatiety.NO_DAY, 0, 5, 0, GuSatiety.NO_DAY, 0), GuSatiety::encode,
                GuSatiety::decode);
        assertRoundTrip(GuSatiety.EMPTY, GuSatiety::encode, GuSatiety::decode);
    }

    @Test
    @DisplayName("RefinedGuState stream codec carries the refined flag, the refine progress and the invested essence")
    void refinedGuStateRoundTrip() {
        RefinedGuState expected = new RefinedGuState(true, 800, 600);
        withBuffer(buffer -> {
            RefinedGuState.encode(buffer, expected);
            assertEquals(expected.refined(), buffer.readBoolean());
            assertEquals(expected.refineProgress(), buffer.readVarInt());
            assertEquals(expected.investedEssence(), buffer.readVarInt());
            assertEquals(0, buffer.readableBytes());
        });
        assertRoundTrip(RefinedGuState.WILD, RefinedGuState::encode, RefinedGuState::decode);
    }

    @Test
    @DisplayName("AmplifyCharge stream codec carries the factor, the uses left and the amplifier id")
    void amplifyChargeRoundTrip() {
        ResourceLocation amplifier = ResourceLocation.fromNamespaceAndPath("guzhenren", "amplify_effect_gu_3");
        AmplifyCharge expected = new AmplifyCharge(3, 19, amplifier);
        withBuffer(buffer -> {
            AmplifyCharge.encode(buffer, expected);
            assertEquals(expected.factor(), buffer.readVarInt());
            assertEquals(expected.usesLeft(), buffer.readVarInt());
            assertEquals(amplifier, buffer.readResourceLocation());
            assertEquals(0, buffer.readableBytes());
        });
        assertRoundTrip(expected, AmplifyCharge::encode, AmplifyCharge::decode);
    }

    @Test
    @DisplayName("GuCooldownData stream codec carries every type entry and an empty map")
    void guCooldownDataRoundTrip() {
        GuCooldownData expected = new GuCooldownData(Map.of(GuType.MOON_BLADE.getTagPath(), 1_210L,
                GuType.SHIELD.getTagPath(), 3_600L));
        assertRoundTrip(expected, GuCooldownData::encode, GuCooldownData::decode);
        assertRoundTrip(GuCooldownData.DEFAULT, GuCooldownData::encode, GuCooldownData::decode);
    }

    private static <T> void assertRoundTrip(T expected, BiConsumer<FriendlyByteBuf, T> encode,
                                            Function<FriendlyByteBuf, T> decode) {
        withBuffer(buffer -> {
            encode.accept(buffer, expected);
            assertEquals(expected, decode.apply(buffer));
            assertEquals(0, buffer.readableBytes());
        });
    }
}
