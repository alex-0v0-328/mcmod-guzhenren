package net.alex.guzhenren.client.renderer.armor;

import net.alex.guzhenren.item.armor.ClothingItem;
import net.alex.guzhenren.item.armor.Outfit;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;

/**
 * 服饰[Clothing]的 GeckoLib 护甲模型定义：按 {@link Outfit} 款式取几何，主通道绑定灰度主布料贴图（供染色乘色），
 * 固定细节层由 {@link ClothingArmorRenderer} 叠加绘制。
 */

public final class ClothingArmorModel extends GeoModel<ClothingItem> {

    private final Outfit outfit;

    public ClothingArmorModel(Outfit outfit) {
        this.outfit = outfit;
    }

    @Override
    public ResourceLocation getModelResource(ClothingItem animatable) {
        return this.outfit.geo();
    }

    @Override
    public ResourceLocation getTextureResource(ClothingItem animatable) {
        return this.outfit.layerTexture();
    }

    @Override
    public ResourceLocation getAnimationResource(ClothingItem animatable) {
        return this.outfit.animation();
    }
}
