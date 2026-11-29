package net.alex.guzhenren.gameplay.immortalaperture.managementpanel;

import io.netty.buffer.Unpooled;
import io.netty.handler.codec.DecoderException;
import io.netty.handler.codec.EncoderException;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.connection.ConnectionType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PanelSectionCodecTest {

    private static final ResourceLocation WHEAT = ResourceLocation.withDefaultNamespace("wheat");
    private static final ResourceLocation COW = ResourceLocation.withDefaultNamespace("cow");
    private static final ResourceLocation GU = ResourceLocation.fromNamespaceAndPath("guzhenren", "moonlight_gu_1");
    private static final WhitelistEntry OWNER = new WhitelistEntry(new UUID(1L, 2L), "Dev", true, true);

    private static void withBuffer(Consumer<RegistryFriendlyByteBuf> body) {
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY,
                ConnectionType.OTHER);
        try {
            body.accept(buffer);
        } finally {
            buffer.release();
        }
    }

    private static <T> void assertRoundTrip(StreamCodec<RegistryFriendlyByteBuf, T> codec, T value) {
        withBuffer(buffer -> {
            codec.encode(buffer, value);
            assertEquals(value, codec.decode(buffer));
            assertEquals(0, buffer.readableBytes());
        });
    }

    @Test
    @DisplayName("the farm, Gu, herd, overview and secret realm sections round-trip")
    void sectionsRoundTrip() {
        assertRoundTrip(FarmPart.Section.STREAM_CODEC, new FarmPart.Section(
                List.of(new FarmPart.Crop(WHEAT, 3, 4)), 7, 2, 64, 120, 5, 6, 30L, 12L, 9L));
        assertRoundTrip(GuPart.Section.STREAM_CODEC, new GuPart.Section(List.of(new GuPart.Row(GU, GU, 3, 1)), 2));
        assertRoundTrip(HerdPart.Section.STREAM_CODEC, new HerdPart.Section(
                List.of(new HerdPart.Row(0, -3, 4, Optional.of(COW), 5, 6, 2, 3, 1, 40L),
                        new HerdPart.Row(1, 8, 8, Optional.empty(), 0, 0, 0, 0, 0, 0L)),
                new HerdPart.Pen(2, 5, 1), 60, 3, 2));
        assertRoundTrip(OverviewPart.Section.STREAM_CODEC,
                new OverviewPart.Section(4_096L, 3, 10, 6, 7, 2, List.of(OWNER)));
        assertRoundTrip(SecretRealmPart.Section.STREAM_CODEC, new SecretRealmPart.Section(3, 10, 0, List.of(OWNER)));
    }

    @Test
    @DisplayName("a section list longer than the cap fails to decode and to encode")
    void listCap() {
        withBuffer(buffer -> {
            buffer.writeVarInt(PanelSection.LIST_CAP + 1);
            assertThrows(DecoderException.class, () -> GuPart.Section.STREAM_CODEC.decode(buffer));
        });
        List<GuPart.Row> rows = Collections.nCopies(PanelSection.LIST_CAP + 1, new GuPart.Row(GU, GU, 1, 0));
        withBuffer(buffer -> assertThrows(EncoderException.class,
                () -> GuPart.Section.STREAM_CODEC.encode(buffer, new GuPart.Section(rows, 0))));
    }

    @Test
    @DisplayName("a player name longer than the text cap fails to decode")
    void textCap() {
        withBuffer(buffer -> {
            buffer.writeLong(1L);
            buffer.writeLong(2L);
            buffer.writeUtf("x".repeat(PanelSection.TEXT_CAP + 1));
            assertThrows(DecoderException.class, () -> WhitelistEntry.STREAM_CODEC.decode(buffer));
        });
    }
}
