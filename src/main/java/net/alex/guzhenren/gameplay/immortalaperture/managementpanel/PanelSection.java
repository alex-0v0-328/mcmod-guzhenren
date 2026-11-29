package net.alex.guzhenren.gameplay.immortalaperture.managementpanel;

import org.jetbrains.annotations.NotNull;

/**
 * 地灵经营面板一页里的一段显示数据：由所属面板段在服务端算好，随 {@link PanelSnapshot} 下发；客户端按面板段缓存，只显示。
 * <ul>
 *   <li>{@link #source} 指回出这一段的面板段（取其 {@code INSTANCE}），编码按它在 {@link PanelSectionSources#ALL} 里的
 *       下标；段落在哪页由面板段的 {@code page()} 决定。</li>
 *   <li>各段的列表至多 {@value #LIST_CAP} 项、字符串至多 {@value #TEXT_CAP} 字，远高于现有数据（田至多
 *       {@code Siting.FIELD_CAP} 64 块、牧场 8 个、玩家名至多 16 字）；超限时编码抛错、解码失败，
 *       不让畸形包撑爆内存。</li>
 * </ul>
 */

public interface PanelSection {

    int LIST_CAP = 1024;
    int TEXT_CAP = 256;

    @NotNull PanelSectionSource<?> source();
}
