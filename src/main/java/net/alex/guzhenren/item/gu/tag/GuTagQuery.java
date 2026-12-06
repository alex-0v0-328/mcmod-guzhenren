package net.alex.guzhenren.item.gu.tag;

import net.alex.guzhenren.gameplay.path.GuPath;

/**
 * 按标签选蛊的条件：{@code select} 圈出要看的位，{@code expect} 是这些位应有的值，判定只做一次位与。
 * <ul>
 *   <li>以 {@link #ANY} 起头链式追加：{@link #path} 要求流派相同，{@link #with} 要求带某标签，{@link #without} 要求不带
 *       某标签；例如杀招[Killing Move]核心蛊虫为 {@code ANY.path(MOON).with(ATTACK).without(REFUSE)}。</li>
 *   <li>条件建成常量后复用，{@link #matches} 不分配对象，可在轮盘每帧判定。</li>
 * </ul>
 */

public record GuTagQuery(long select, long expect) {

    public static final GuTagQuery ANY = new GuTagQuery(0L, 0L);

    public GuTagQuery path(GuPath path) {
        return new GuTagQuery(select | GuTags.PATH_MASK, expect & ~GuTags.PATH_MASK | GuTags.getPathBits(path));
    }

    public GuTagQuery with(GuTag tag) { return new GuTagQuery(select | tag.getBit(), expect | tag.getBit()); }

    public GuTagQuery without(GuTag tag) { return new GuTagQuery(select | tag.getBit(), expect & ~tag.getBit()); }

    public boolean matches(GuTags tags) { return (tags.getMask() & select) == expect; }
}
