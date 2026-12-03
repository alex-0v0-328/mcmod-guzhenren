package net.alex.guzhenren.item.armor;

import net.alex.guzhenren.Guzhenren;
import net.minecraft.resources.ResourceLocation;

/**
 * 服饰[Clothing]款式：每款一套 GeckoLib 几何与两层贴图，资源按款式名定位。
 * <ul>
 *   <li>几何 {@code geo/armor/<款式>.geo.json}；灰度主布料 {@code textures/armor/<款式>_layer.png} 按物品堆的
 *       {@link UniformColor} 乘色，固定细节层 {@code <款式>_base.png} 不染色。</li>
 *   <li>Epic Fight 蒙皮网格按物品 id 放 {@code animmodels/armor/<物品 id>.json}，由 {@code tools/clothing_ef_mesh.py}
 *       从 Blockbench 工程生成；改 geo 几何或 UV 须重新生成。</li>
 * </ul>
 */

public enum Outfit {
    SCHOOL_UNIFORM("school_uniform"),
    DUANDA("duanda"),
    DACHANG("dachang");

    private final ResourceLocation geo;
    private final ResourceLocation animation;
    private final ResourceLocation layerTexture;
    private final ResourceLocation baseTexture;

    Outfit(String name) {
        this.geo = Guzhenren.id("geo/armor/" + name + ".geo.json");
        this.animation = Guzhenren.id("animations/armor/" + name + ".animation.json");
        this.layerTexture = Guzhenren.id("textures/armor/" + name + "_layer.png");
        this.baseTexture = Guzhenren.id("textures/armor/" + name + "_base.png");
    }

    public ResourceLocation geo() {
        return this.geo;
    }

    public ResourceLocation animation() {
        return this.animation;
    }

    public ResourceLocation layerTexture() {
        return this.layerTexture;
    }

    public ResourceLocation baseTexture() {
        return this.baseTexture;
    }
}
