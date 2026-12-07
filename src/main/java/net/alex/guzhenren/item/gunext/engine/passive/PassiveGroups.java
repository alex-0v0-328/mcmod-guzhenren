package net.alex.guzhenren.item.gunext.engine.passive;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gunext.form.PassiveStacking;
import net.alex.guzhenren.item.gunext.tag.GuType;

/**
 * 多只被动蛊按 {@link PassiveStacking} 分组的纯函数：把扫描到的被动蛊排成若干「尝试组」，被动引擎每组从前往后试，
 * 直到一只生效或启动条件不满足。
 * <ul>
 *   <li>{@link PassiveStacking#HIGHEST_ONLY}（自力更生蛊、苦力蛊）：同一 {@link GuType} 合成一组，只留转数最高的几只
 *       （同转多只按扫描顺序依次尝试，沿用旧框架）；{@link PassiveStacking#STACKS}（天元宝莲族）与
 *       {@link PassiveStacking#EACH}（九叶生机草）每只自成一组，全部生效。</li>
 *   <li>组按各组首只在扫描中出现的先后排；不认物品栈与注册表，单测直接调。</li>
 * </ul>
 */

public final class PassiveGroups {

    private PassiveGroups() {}

    /** 一只待分组的被动蛊：{@code held} 是调用方的持有记录，原样放进组里。 */
    public record Entry<T>(T held, GuType type, Rank rank, PassiveStacking stacking) {}

    public static <T> List<List<T>> getAttempts(List<Entry<T>> entries) {
        Map<Object, List<Entry<T>>> groups = new LinkedHashMap<>();
        for (int i = 0; i < entries.size(); i++) {
            Entry<T> entry = entries.get(i);
            Object key = entry.stacking() == PassiveStacking.HIGHEST_ONLY ? entry.type() : i;
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(entry);
        }
        List<List<T>> attempts = new ArrayList<>(groups.size());
        for (List<Entry<T>> group : groups.values()) attempts.add(getHighestRank(group));
        return attempts;
    }

    private static <T> List<T> getHighestRank(List<Entry<T>> group) {
        Rank highest = group.getFirst().rank();
        for (Entry<T> entry : group) {
            if (entry.rank().compareTo(highest) > 0) highest = entry.rank();
        }
        List<T> picked = new ArrayList<>();
        for (Entry<T> entry : group) {
            if (entry.rank() == highest) picked.add(entry.held());
        }
        return picked;
    }
}
