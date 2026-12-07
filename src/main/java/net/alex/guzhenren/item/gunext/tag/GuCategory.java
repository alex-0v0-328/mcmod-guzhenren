package net.alex.guzhenren.item.gunext.tag;

import java.util.Locale;

/**
 * 蛊虫分类：设计表「分类」列的八类加「其他形态」的六种专属形态，标签路径为 {@code type/<分类>}。
 * <ul>
 *   <li>有下属形态的分类只作父标签，各下属形态见 {@link GuType}；没有下属形态的分类（增幅类与其他形态）在
 *       {@link GuType} 里只有一个同名取值，路径与本分类相同。</li>
 * </ul>
 */

public enum GuCategory {

    ATTACK,
    DEFENSE,
    MOVEMENT,
    RESTORE,
    EFFECT,
    AMPLIFY,
    CARVING_MARKS,
    RESOURCE,
    HOPE,
    SECOND_APERTURE,
    LIFESPAN,
    RELICS,
    GUTS,
    STONE_APERTURE;

    private static final String ROOT = "type";

    public String getTagPath() { return ROOT + TagPaths.SEPARATOR + name().toLowerCase(Locale.ROOT); }

    public String getTranslationKey() { return TagPaths.toTranslationKey(getTagPath()); }
}
