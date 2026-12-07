package net.alex.guzhenren.item.gu.engine.cast;

import com.mojang.serialization.Codec;
import io.netty.handler.codec.DecoderException;
import java.util.HashMap;
import java.util.Map;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.minecraft.network.FriendlyByteBuf;
import org.jetbrains.annotations.NotNull;

/**
 * 一名玩家各下属形态的冷却到期时刻：挂在玩家附件 {@code GU_COOLDOWN}（{@code gu_cooldown_data}）上，持久化并只同步给本人，
 * 按「玩家 × {@link GuType}」记，同形态的各只蛊共用一条。
 * <ul>
 *   <li>键为 {@link GuType#getTagPath}（如 {@code type/attack/moon_blade}），值为到期游戏刻；没有条目即无冷却
 *       （{@link #getUntil} 读作 {@link #NO_UNTIL}）。写入时 {@link #with} 顺手丢掉已到期的条目，条目数不超过形态数；
 *       {@link #without} 去掉某一形态的条目（清除冷却）。</li>
 *   <li>⚠ 键存 {@link GuType#getTagPath} 字符串而非枚举名，存档里的键即标签路径；读写只经 {@link GuCooldowns}。</li>
 * </ul>
 */

public record GuCooldownData(Map<String, Long> until) {

    public static final long NO_UNTIL = -1L;
    public static final GuCooldownData DEFAULT = new GuCooldownData(Map.of());
    public static final Codec<GuCooldownData> CODEC = Codec.unboundedMap(Codec.STRING, Codec.LONG)
            .xmap(GuCooldownData::new, GuCooldownData::until);
    private static final int MAX_ENTRIES = 64;

    public static @NotNull GuCooldownData decode(@NotNull FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        if (size < 0 || size > MAX_ENTRIES) throw new DecoderException("Too many Gu cooldowns: " + size);
        Map<String, Long> until = new HashMap<>();
        for (int i = 0; i < size; i++) until.put(buf.readUtf(), buf.readVarLong());
        return new GuCooldownData(until);
    }

    public static void encode(@NotNull FriendlyByteBuf buf, @NotNull GuCooldownData value) {
        buf.writeVarInt(value.until().size());
        value.until().forEach((key, tick) -> {
            buf.writeUtf(key);
            buf.writeVarLong(tick);
        });
    }

    public GuCooldownData {
        until = Map.copyOf(until);
    }

    public long getUntil(GuType type) { return until.getOrDefault(type.getTagPath(), NO_UNTIL); }

    public GuCooldownData with(GuType type, long value, long now) {
        Map<String, Long> next = new HashMap<>();
        until.forEach((key, tick) -> {
            if (tick > now) next.put(key, tick);
        });
        next.put(type.getTagPath(), value);
        return new GuCooldownData(next);
    }

    public GuCooldownData without(GuType type) {
        if (!until.containsKey(type.getTagPath())) return this;
        Map<String, Long> next = new HashMap<>(until);
        next.remove(type.getTagPath());
        return new GuCooldownData(next);
    }
}
