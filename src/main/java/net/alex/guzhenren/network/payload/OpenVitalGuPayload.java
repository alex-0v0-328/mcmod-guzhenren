package net.alex.guzhenren.network.payload;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.vault.VitalGuMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

/**
 * 请求打开指定空窍本命蛊槽（{@link VitalGuMenu}）的客户端意图载荷，仅携带目标空窍序号；服务端经
 * {@link net.alex.guzhenren.network.ModPayloads} 接收并重查序号有效性与非宝黄天[Treasure Yellow Heaven]限制。
 */

public record OpenVitalGuPayload(int aperture) implements CustomPacketPayload {

    public static final Type<OpenVitalGuPayload> TYPE = new Type<>(Guzhenren.id("open_vital_gu"));
    public static final StreamCodec<FriendlyByteBuf, OpenVitalGuPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, OpenVitalGuPayload::aperture,
            OpenVitalGuPayload::new);

    @Override
    public @NotNull Type<OpenVitalGuPayload> type() { return TYPE; }
}
