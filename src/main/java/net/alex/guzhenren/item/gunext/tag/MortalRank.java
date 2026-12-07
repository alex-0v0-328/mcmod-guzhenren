package net.alex.guzhenren.item.gunext.tag;

import net.alex.guzhenren.gameplay.aperture.Rank;

/**
 * 蛊虫转数 R 的唯一换算：一至五转的 {@link Rank} 换成 1–5，供冷却、养蛊费用与功倍倍数的公式共用。
 * <ul>
 *   <li>⚠ 凡蛊只有一至五转；{@link Rank#NONE} 与六转以上没有蛊虫，传进来当场抛异常，不按序号硬算出 {@code 8^-1} 之类的
 *       值。</li>
 * </ul>
 */

public final class MortalRank {

    private MortalRank() {}

    public static int getNumber(Rank rank) {
        if (rank.ordinal() < Rank.LOWEST.ordinal() || rank.ordinal() > Rank.HIGHEST.ordinal()) {
            throw new IllegalArgumentException("a mortal Gu has no rank " + rank);
        }
        return rank.ordinal();
    }
}
