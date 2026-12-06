package net.alex.guzhenren.item.gu.tag;

import java.util.Locale;
import net.alex.guzhenren.core.NamedEnum;

/**
 * 蛊虫的功能标签（手写列）：纯增益蛊不标功能。
 * <ul>
 *   <li>三组前缀：{@code type_*} 为通用功能，{@code for_*} 为多蛊共用的作用对象系统（空窍[Aperture]、念头），
 *       {@code func_*} 为单族专用；只含 {@code func_*} 的蛊在提示框不显示标签行（{@link #isShown}）。</li>
 *   <li>⚠ 只有带主数值的功能（{@link #hasMainValue}：伤害、减伤与护盾点、每跳治疗、冲刺距离）可挂
 *       {@code GuAmplify.VALUE}；改地形的主数值是半径，只可挂 {@code GuAmplify.RADIUS}。</li>
 * </ul>
 */

public enum GuFunction implements GuTag, NamedEnum {

    ATTACK(Group.TYPE, true),
    DEFENSE(Group.TYPE, true),
    HEAL(Group.TYPE, true),
    MOVEMENT(Group.TYPE, true),
    WORLD_CHANGE(Group.TYPE, false),
    RESOURCE(Group.TYPE, false),
    STORAGE(Group.TYPE, false),
    TRANSFORM(Group.TYPE, false),
    LIGHT(Group.TYPE, false),
    AMPLIFY(Group.TYPE, false),
    APERTURE(Group.FOR, false),
    MIND(Group.FOR, false),
    LIFESPAN(Group.FUNC, false),
    RELICS(Group.FUNC, false),
    HOPE(Group.FUNC, false),
    SECOND_APERTURE(Group.FUNC, false),
    GUTS(Group.FUNC, false);

    private final Group group;
    private final boolean mainValue;

    GuFunction(Group group, boolean mainValue) {
        this.group = group;
        this.mainValue = mainValue;
    }

    public boolean hasMainValue() { return mainValue; }

    public boolean isShown() { return group != Group.FUNC; }

    @Override
    public String getTagName() { return group.prefix + name().toLowerCase(Locale.ROOT); }

    @Override
    public long getBit() { return 1L << (GuTags.FUNCTION_SHIFT + ordinal()); }

    @Override
    public String getTranslationPrefix() { return "guzhenren.enum.gu.function."; }

    private enum Group {

        TYPE("type_"),
        FOR("for_"),
        FUNC("func_");

        private final String prefix;

        Group(String prefix) { this.prefix = prefix; }
    }
}
