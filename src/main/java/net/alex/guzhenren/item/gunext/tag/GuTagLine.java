package net.alex.guzhenren.item.gunext.tag;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * 提示框的标签行「下属形态 · 作用对象 · 养蛊」：三段都取各轴的翻译键，没有作用对象的蛊省略对象段。
 * <ul>
 *   <li>一次性蛊的养蛊段就是 {@code raise/single_use} 的「一次性」；功倍增幅的「功倍 ×N 余 K 次」另起一行，不在
 *       这里。</li>
 * </ul>
 */

public final class GuTagLine {

    public static final String SEPARATOR = " · ";

    private GuTagLine() {}

    public static MutableComponent format(GuTagSet tags) {
        MutableComponent line = Component.translatable(tags.type().getTranslationKey());
        GuTarget target = tags.target();
        if (target != null) line.append(SEPARATOR).append(Component.translatable(target.getTranslationKey()));
        return line.append(SEPARATOR).append(Component.translatable(tags.raise().getTranslationKey()));
    }
}
