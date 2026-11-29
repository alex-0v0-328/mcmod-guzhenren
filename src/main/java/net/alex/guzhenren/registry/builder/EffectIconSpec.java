package net.alex.guzhenren.registry.builder;

/**
 * 声明式状态效果图标规格（供 {@link EffectBuilder#icon(EffectIconSpec)} 指定并由客户端 {@code EffectIcons} 映射到对应渲
 * 染扩展），纯数据，使注册期代码不加载任何客户端类。
 * <ul>
 *   <li>{@link #VANILLA} 为默认：不挂扩展，原版自行绘制 {@code mob_effect/<id>} 贴图；{@link #HIDDEN} 挂空白占位，HUD
 *       不显示、物品栏留空图标格。</li>
 *   <li>{@link ItemTexture} 借用物品贴图 {@code item/<item>}；{@link Graded} 按 {@code amplifier + amplifierOffset} 钳
 *       制到 {@code [lowestRank, highestRank]} 后取 {@code <texture>_<转数>}，{@code texture} 含目录前缀
 *       （{@code item/} 或 {@code mob_effect/}）。</li>
 * </ul>
 */

public sealed interface EffectIconSpec {

    EffectIconSpec VANILLA = new Vanilla();
    EffectIconSpec HIDDEN = new Hidden();

    static ItemTexture item(String item) { return new ItemTexture(item); }

    static Graded gradedItem(String name, int lowestRank, int highestRank) {
        return gradedItem(name, lowestRank, highestRank, 1);
    }

    static Graded gradedItem(String name, int lowestRank, int highestRank, int amplifierOffset) {
        return new Graded("item/" + name, lowestRank, highestRank, amplifierOffset);
    }

    static Graded gradedEffect(String name, int lowestRank, int highestRank) {
        return new Graded("mob_effect/" + name, lowestRank, highestRank, 1);
    }

    record Vanilla() implements EffectIconSpec {}

    record Hidden() implements EffectIconSpec {}

    record ItemTexture(String item) implements EffectIconSpec {}

    record Graded(String texture, int lowestRank, int highestRank, int amplifierOffset) implements EffectIconSpec {

        public Graded {
            if (lowestRank > highestRank) {
                throw new IllegalArgumentException(texture + " ranks " + lowestRank + ".." + highestRank);
            }
        }
    }
}
