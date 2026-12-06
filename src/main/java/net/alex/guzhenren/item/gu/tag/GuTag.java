package net.alex.guzhenren.item.gu.tag;

/**
 * 蛊虫标签的单个取值：每个取值对应一个物品标签文件与标签位掩码里的一位。
 * <ul>
 *   <li>{@link #getTagName} 是标签路径（如 {@code type_attack}），数据生成据此写出 {@code guzhenren:<路径>} 物品标签；
 *       标签成员只由注册链推导，不手写。</li>
 *   <li>{@link #getBit} 是该取值在 {@link GuTags#getMask} 里的独占位，各列的起始位见 {@link GuTags}。</li>
 * </ul>
 */

public interface GuTag {

    String getTagName();

    long getBit();
}
