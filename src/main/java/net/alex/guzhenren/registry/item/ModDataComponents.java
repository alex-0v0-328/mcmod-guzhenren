package net.alex.guzhenren.registry.item;

import com.mojang.serialization.Codec;
import java.util.UUID;
import java.util.function.Supplier;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.item.gu.stack.GuSatiety;
import net.alex.guzhenren.item.gu.stack.RefinedGuState;
import net.alex.guzhenren.item.gu.mortal.path.wood.LeafGrowth;
import net.alex.guzhenren.item.gunext.stack.AmplifyCharge;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.DyeColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 挂载在单个物品堆上的持久同步 {@link DataComponentType} 注册表。
 * <ul>
 *   <li>全体需照顾蛊[Tended Gu]共用的炼化状态归 {@link RefinedGuState} 管理，蛊虫饱食度归 {@link GuSatiety}（炼化完成时写
 *       入），唯一的物品冷却到期刻存 {@code COOLDOWN_UNTIL}；本类其余组件仅覆盖本命蛊绑定（{@code VITAL_*}，仅经
 *       {@code VitalGuState} 读写）与单蛊专属字段。</li>
 *   <li>⚠ 时间戳组件的 {@code 0L} 值代表合法的游戏零刻：判断组件是否已写入必须检查 {@code null} 而禁止判 {@code 0}，否
 *       则新创建的世界会被误判为刚刚催动过。</li>
 * </ul>
 */

public final class ModDataComponents {

    private ModDataComponents() {}

    public static final DeferredRegister.DataComponents DATA_COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, Guzhenren.MOD_ID);
    //region Every tended Gu [养护蛊共用]
    public static final Supplier<DataComponentType<RefinedGuState>> REFINED_GU_STATE =
            register("refined_gu_state", RefinedGuState.CODEC,
                    StreamCodec.of(RefinedGuState::encode, RefinedGuState::decode));
    public static final Supplier<DataComponentType<GuSatiety>> GU_SATIETY =
            register("gu_satiety", GuSatiety.CODEC, StreamCodec.of(GuSatiety::encode, GuSatiety::decode));
    public static final Supplier<DataComponentType<Long>> COOLDOWN_UNTIL = registerLong("cooldown_until");
    //endregion

    //region Vital Gu [本命蛊]
    public static final Supplier<DataComponentType<UUID>> VITAL_OWNER =
            register("vital_owner", UUIDUtil.CODEC, UUIDUtil.STREAM_CODEC);
    public static final Supplier<DataComponentType<Integer>> VITAL_APERTURE = registerInt("vital_aperture");
    public static final Supplier<DataComponentType<Long>> VITAL_TOKEN = registerLong("vital_token");
    //endregion

    //region One Gu's own [单只蛊专用]
    public static final Supplier<DataComponentType<Long>> STORED_STONES = registerLong("stored_stones");
    public static final Supplier<DataComponentType<LeafGrowth>> LEAF_GROWTH =
            register("leaf_growth", LeafGrowth.CODEC, StreamCodec.of(LeafGrowth::encode, LeafGrowth::decode));
    //endregion

    //region Gu rebuild [蛊虫重建]
    public static final Supplier<DataComponentType<AmplifyCharge>> AMPLIFY_CHARGE =
            register("amplify_charge", AmplifyCharge.CODEC,
                    StreamCodec.of(AmplifyCharge::encode, AmplifyCharge::decode));
    public static final Supplier<DataComponentType<net.alex.guzhenren.item.gunext.stack.GuSatiety>> GU_SATIETY_NEXT =
            register("gu_satiety_next", net.alex.guzhenren.item.gunext.stack.GuSatiety.CODEC,
                    StreamCodec.of(net.alex.guzhenren.item.gunext.stack.GuSatiety::encode,
                            net.alex.guzhenren.item.gunext.stack.GuSatiety::decode));
    public static final Supplier<DataComponentType<net.alex.guzhenren.item.gunext.stack.RefinedGuState>>
            REFINED_GU_STATE_NEXT = register("refined_gu_state_next",
                    net.alex.guzhenren.item.gunext.stack.RefinedGuState.CODEC,
                    StreamCodec.of(net.alex.guzhenren.item.gunext.stack.RefinedGuState::encode,
                            net.alex.guzhenren.item.gunext.stack.RefinedGuState::decode));
    //endregion

    //region Gu recipe [蛊方]
    public static final Supplier<DataComponentType<ResourceLocation>> RECIPE_ID =
            register("recipe_id", ResourceLocation.CODEC, ResourceLocation.STREAM_CODEC);
    //endregion

    //region Clothing [服饰]
    public static final Supplier<DataComponentType<DyeColor>> UNIFORM_COLOR =
            register("uniform_color", DyeColor.CODEC, DyeColor.STREAM_CODEC);
    //endregion

    public static void register(IEventBus modEventBus) {
        DATA_COMPONENTS.register(modEventBus);
    }

    private static <T> Supplier<DataComponentType<T>> register(
            String id, Codec<T> codec, StreamCodec<? super RegistryFriendlyByteBuf, T> streamCodec) {
        return DATA_COMPONENTS.registerComponentType(id, builder -> builder
                .persistent(codec)
                .networkSynchronized(streamCodec));
    }

    private static Supplier<DataComponentType<Long>> registerLong(String id) {
        return register(id, Codec.LONG, ByteBufCodecs.VAR_LONG);
    }

    private static Supplier<DataComponentType<Integer>> registerInt(String id) {
        return register(id, Codec.INT, ByteBufCodecs.VAR_INT);
    }
}
