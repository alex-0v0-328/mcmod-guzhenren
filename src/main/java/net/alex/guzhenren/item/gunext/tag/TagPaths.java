package net.alex.guzhenren.item.gunext.tag;

import org.jetbrains.annotations.Nullable;

/**
 * 标签路径的共用换算：翻译键与父标签都由路径推出，各轴枚举不另写。
 * <ul>
 *   <li>翻译键 = {@code guzhenren.enum.gu.} 加路径（斜杠换点），如 {@code type/attack/moon_blade} →
 *       {@code guzhenren.enum.gu.type.attack.moon_blade}。</li>
 *   <li>父标签 = 去掉最后一段，只在剩下至少两段时成立：{@code type/attack/moon_blade} 的父为 {@code type/attack}，
 *       {@code type/amplify} 与 {@code vital_gu/deny} 没有父。</li>
 * </ul>
 */

final class TagPaths {

    static final String SEPARATOR = "/";
    private static final String TRANSLATION_PREFIX = "guzhenren.enum.gu.";

    private TagPaths() {}

    static String toTranslationKey(String tagPath) { return TRANSLATION_PREFIX + tagPath.replace(SEPARATOR, "."); }

    static @Nullable String getParent(String tagPath) {
        int last = tagPath.lastIndexOf(SEPARATOR);
        if (last < 0) return null;

        String parent = tagPath.substring(0, last);
        return parent.contains(SEPARATOR) ? parent : null;
    }
}
