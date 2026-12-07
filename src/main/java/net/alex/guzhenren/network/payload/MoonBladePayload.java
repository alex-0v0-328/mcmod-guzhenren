package net.alex.guzhenren.network.payload;

import net.alex.guzhenren.Guzhenren;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

/**
 * 右键轻点主手月刃蛊的客户端意图载荷，仅携带松手时锁定目标的实体 ID（无目标时为 {@code MoonBladeDrive.NO_TARGET}）；
 * 服务端经 {@code CastFlow.castInPlace(..., GuType.MOON_BLADE, 目标实体 ID)} 重查主手蛊与催动门槛，并由
 * {@code MoonBladeDrive.resolveTarget} 重验目标的存活、前方朝向与距离。
 */

public record MoonBladePayload(int target) implements CustomPacketPayload {

    public static final Type<MoonBladePayload> TYPE = new Type<>(Guzhenren.id("moon_blade"));
    public static final StreamCodec<FriendlyByteBuf, MoonBladePayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, MoonBladePayload::target,
            MoonBladePayload::new);

    @Override
    public @NotNull Type<MoonBladePayload> type() { return TYPE; }
}
