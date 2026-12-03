package net.alex.guzhenren.item.armor;

import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.NotNull;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.animatable.client.GeoRenderProvider;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 服饰[Clothing]GeckoLib 静态护甲物品，几何与贴图按 {@link Outfit} 款式定位。
 * <ul>
 *   <li>可染色件（{@link #isDyeable} 为 {@code true}）支持 16 色古风重映射换色：工作台配原版染料切色
 *       （{@link ClothingDyeRecipe}），水炼药锅洗成素麻米白（{@link UniformColor#WASHED}）；不可染色件固定细节层原色。</li>
 *   <li>静态盔甲无独立骨骼动画，仅随穿戴者原版人形骨骼联动；客户端渲染器经 {@link #renderOnClient} 在客户端初始化
 *       时按款式注入，避免公共物品包反向依赖客户端类。</li>
 * </ul>
 */

public class ClothingItem extends ArmorItem implements GeoItem {

    private static Function<Outfit, GeoRenderProvider> clientRenderProvider = outfit -> GeoRenderProvider.DEFAULT;

    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final Outfit outfit;
    private final boolean dyeable;

    public ClothingItem(Outfit outfit, Holder<ArmorMaterial> material, Type type, Properties properties,
                        boolean dyeable) {
        super(material, type, properties);
        this.outfit = outfit;
        this.dyeable = dyeable;
    }

    public static void renderOnClient(Function<Outfit, GeoRenderProvider> provider) {
        clientRenderProvider = Objects.requireNonNull(provider);
    }

    public static Stream<ClothingItem> all() {
        return BuiltInRegistries.ITEM.stream().filter(ClothingItem.class::isInstance).map(ClothingItem.class::cast);
    }

    public boolean isDyeable() {
        return this.dyeable;
    }

    @Override
    public @NotNull ResourceLocation getArmorTexture(@NotNull ItemStack stack, @NotNull Entity entity,
                                                     @NotNull EquipmentSlot slot, ArmorMaterial.@NotNull Layer layer,
                                                     boolean innerModel) {
        return layer.dyeable() ? this.outfit.layerTexture() : this.outfit.baseTexture();
    }

    @Override
    public void appendHoverText(@NotNull ItemStack stack, @NotNull TooltipContext context,
                                @NotNull List<Component> tooltip, @NotNull TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        if (!this.dyeable) return;
        DyeColor color = UniformColor.getColor(stack);
        tooltip.add(Component.translatable("tooltip.guzhenren.uniform_color",
                Component.translatable(UniformColor.translationKey(color))
                        .withStyle(style -> style.withColor(UniformColor.rgb(color))))
                .withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void createGeoRenderer(Consumer<GeoRenderProvider> consumer) {
        consumer.accept(clientRenderProvider.apply(this.outfit));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return this.cache;
    }
}
