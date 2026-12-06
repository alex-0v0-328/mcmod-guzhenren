package net.alex.guzhenren.network.payload;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.network.ClientIntents;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jetbrains.annotations.NotNull;

/**
 * 功倍蛊[Amplify Effect Gu]轮盘选定目标后催动主手功倍蛊的客户端意图载荷，仅携带目标快捷栏槽位索引；客户端轮盘仅展示合
 * 格目标，服务端由 {@link ClientIntents#amplifyPick} 对全部前置条件重查。
 */

public record AmplifyPickPayload(int slot) implements CustomPacketPayload {

    public static final Type<AmplifyPickPayload> TYPE = new Type<>(Guzhenren.id("amplify_pick"));
    public static final StreamCodec<FriendlyByteBuf, AmplifyPickPayload> STREAM_CODEC =
            StreamCodec.composite(ByteBufCodecs.VAR_INT, AmplifyPickPayload::slot, AmplifyPickPayload::new);

    @Override
    public @NotNull Type<AmplifyPickPayload> type() { return TYPE; }
}
