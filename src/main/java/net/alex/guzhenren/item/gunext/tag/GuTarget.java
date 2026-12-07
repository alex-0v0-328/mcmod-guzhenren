package net.alex.guzhenren.item.gunext.tag;

/**
 * 作用对象：设计表「作用对象」列，标签路径为 {@code target/<对象>}；作用自身再分肉体、空窍、脑海、魂魄四个下属形态。
 * <ul>
 *   <li>{@link #SELF} 既是取值（人如故作用整个人），又是四个 {@code SELF_*} 的父标签。</li>
 *   <li>行可以不填对象（设计表「N/A」，如资源类），此时不出对象标签、提示行省略对象段。</li>
 * </ul>
 */

public enum GuTarget {

    SINGLE("single"),
    SELF("self"),
    SELF_BODY("self/body"),
    SELF_APERTURE("self/aperture"),
    SELF_MIND("self/mind"),
    SELF_SOUL("self/soul"),
    TERRAIN("terrain"),
    GU("gu");

    private static final String ROOT = "target";
    private final String subPath;

    GuTarget(String subPath) { this.subPath = subPath; }

    public String getTagPath() { return ROOT + TagPaths.SEPARATOR + subPath; }

    public String getTranslationKey() { return TagPaths.toTranslationKey(getTagPath()); }
}
