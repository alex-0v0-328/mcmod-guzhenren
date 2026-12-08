package net.alex.guzhenren.item.gu.form;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 下属形态在某一转的具名数值（伤害、时长刻数、护盾点等），供提示框、Wiki 门禁与纯单测按名读，不再从行上散读。
 * <ul>
 *   <li>名用 {@code snake_case}，按 {@link #with} 的先后保序；同名再写覆盖旧值。时长一律存刻数，换算归显示方；限时效果
 *       与被动触发窗口的时长都叫 {@link #DURATION_TICKS}，行声明据此判断形态有没有时长可加。</li>
 *   <li>不可变：{@link #with} 返回新副本；{@link #get} 读不存在的名当场抛异常，免得门禁把缺项当 0 放过。</li>
 * </ul>
 */

public record EffectNumbers(Map<String, Double> values) {

    public static final String DURATION_TICKS = "duration_ticks";
    public static final EffectNumbers EMPTY = new EffectNumbers(Map.of());

    public EffectNumbers {
        values = Collections.unmodifiableMap(new LinkedHashMap<>(values));
    }

    public EffectNumbers with(String name, double value) {
        Map<String, Double> next = new LinkedHashMap<>(values);
        next.put(name, value);
        return new EffectNumbers(next);
    }

    public boolean has(String name) { return values.containsKey(name); }

    public double get(String name) {
        Double value = values.get(name);
        if (value == null) throw new IllegalArgumentException("no effect number named '" + name + "' in " + values);
        return value;
    }

    public List<String> getNames() { return List.copyOf(values.keySet()); }
}
