package net.alex.guzhenren.gameplay.aperture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Comparator;
import net.alex.guzhenren.core.ModByteBufs;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

/**
 * 空窍在一域之内的修为记录：转数、小境界与温养[Nourish]进度，存于 {@link Aperture#elsewhere}。
 * <ul>
 *   <li>⚠ {@link #compareTo} 只比转数与小境界，温养进度不参与（高一个小境界即算更高），因此与 {@code equals} 不一致，切
 *       勿放入有序集合。</li>
 *   <li>{@link #lowered} 降一转、同阶、清进度，是他域修为的保底；一转与凡人不再降。</li>
 * </ul>
 */

public record Cultivation(Rank rank, Stage stage, int nourishProgress) implements Comparable<Cultivation> {

    public static final Codec<Cultivation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Rank.CODEC.fieldOf("rank").forGetter(Cultivation::rank),
            Stage.CODEC.fieldOf("stage").forGetter(Cultivation::stage),
            Codec.INT.optionalFieldOf("nourish_progress", 0).forGetter(Cultivation::nourishProgress)
    ).apply(instance, Cultivation::new));
    private static final Comparator<Cultivation> ORDER =
            Comparator.comparing(Cultivation::rank).thenComparing(Cultivation::stage);

    public static @NotNull Cultivation decode(@NotNull FriendlyByteBuf buf) {
        return new Cultivation(ModByteBufs.readEnum(buf, Rank.class), ModByteBufs.readEnum(buf, Stage.class),
                buf.readVarInt());
    }

    public static void encode(@NotNull FriendlyByteBuf buf, @NotNull Cultivation value) {
        ModByteBufs.writeEnum(buf, value.rank());
        ModByteBufs.writeEnum(buf, value.stage());
        buf.writeVarInt(value.nourishProgress());
    }

    public Cultivation lowered() {
        Rank lower = rank.ordinal() > Rank.LOWEST.ordinal() ? Rank.values()[rank.ordinal() - 1] : rank;
        return new Cultivation(lower, stage, 0);
    }

    @Override
    public int compareTo(@NotNull Cultivation other) { return ORDER.compare(this, other); }
}
