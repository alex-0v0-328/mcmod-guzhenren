package net.alex.guzhenren.gameplay.aperture;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Comparator;
import net.alex.guzhenren.core.ModByteBufs;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

/**
 * 空窍在一域之内的境界记录：转数与小境界，存于 {@link Aperture#elsewhere()}。
 * <ul>
 *   <li>{@link #compareTo} 先比转数、再比小境界（高一个小境界即算更高）；温养[Nourish]进度全窍只有一份，不在此记。</li>
 *   <li>{@link #lowered} 降一转、同阶，是他域境界的保底；一转与凡人不再降。</li>
 * </ul>
 */

public record Cultivation(Rank rank, Stage stage) implements Comparable<Cultivation> {

    public static final Codec<Cultivation> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Rank.CODEC.fieldOf("rank").forGetter(Cultivation::rank),
            Stage.CODEC.fieldOf("stage").forGetter(Cultivation::stage)
    ).apply(instance, Cultivation::new));
    private static final Comparator<Cultivation> ORDER =
            Comparator.comparing(Cultivation::rank).thenComparing(Cultivation::stage);

    public static @NotNull Cultivation decode(@NotNull FriendlyByteBuf buf) {
        return new Cultivation(ModByteBufs.readEnum(buf, Rank.class), ModByteBufs.readEnum(buf, Stage.class));
    }

    public static void encode(@NotNull FriendlyByteBuf buf, @NotNull Cultivation value) {
        ModByteBufs.writeEnum(buf, value.rank());
        ModByteBufs.writeEnum(buf, value.stage());
    }

    public Cultivation lowered() {
        Rank lower = rank.ordinal() > Rank.LOWEST.ordinal() ? Rank.values()[rank.ordinal() - 1] : rank;
        return new Cultivation(lower, stage);
    }

    @Override
    public int compareTo(@NotNull Cultivation other) { return ORDER.compare(this, other); }
}
