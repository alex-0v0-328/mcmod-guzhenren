package net.alex.guzhenren.item.gunext.engine.passive;

import java.util.List;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gunext.engine.passive.PassiveGroups.Entry;
import net.alex.guzhenren.item.gunext.form.PassiveStacking;
import net.alex.guzhenren.item.gunext.tag.GuType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * 被动叠加分组对设计表被动节：只启动最高的（自力更生蛊、苦力蛊）同形态只留转数最高的几只、同转按扫描顺序依次试；
 * 叠加（天元宝莲族）与各自独立（九叶生机草）每只自成一组；组按首只出现的先后排。
 */

class PassiveStackingTest {

    private static Entry<String> highest(String name, GuType type, Rank rank) {
        return new Entry<>(name, type, rank, PassiveStacking.HIGHEST_ONLY);
    }

    @Test
    @DisplayName("only the highest rank of a highest-only form is tried")
    void highestOnly() {
        List<List<String>> attempts = PassiveGroups.getAttempts(List.of(
                highest("one", GuType.SELF_RELIANCE, Rank.ONE),
                highest("three", GuType.SELF_RELIANCE, Rank.THREE),
                highest("two", GuType.SELF_RELIANCE, Rank.TWO)));
        assertEquals(List.of(List.of("three")), attempts);
    }

    @Test
    @DisplayName("ties at the top rank are tried in scan order")
    void tiesInScanOrder() {
        List<List<String>> attempts = PassiveGroups.getAttempts(List.of(
                highest("vital", GuType.SELF_RELIANCE, Rank.TWO),
                highest("bag", GuType.SELF_RELIANCE, Rank.TWO),
                highest("low", GuType.SELF_RELIANCE, Rank.ONE)));
        assertEquals(List.of(List.of("vital", "bag")), attempts);
    }

    @Test
    @DisplayName("each highest-only form is its own group")
    void formsApart() {
        List<List<String>> attempts = PassiveGroups.getAttempts(List.of(
                highest("self", GuType.SELF_RELIANCE, Rank.ONE),
                highest("hard", GuType.HARDSHIP_STRENGTH, Rank.TWO),
                highest("self2", GuType.SELF_RELIANCE, Rank.TWO)));
        assertEquals(List.of(List.of("self2"), List.of("hard")), attempts);
    }

    @Test
    @DisplayName("stacking and independent Gu each fire on their own")
    void stacksAndEach() {
        List<List<String>> attempts = PassiveGroups.getAttempts(List.of(
                new Entry<>("lotus3", GuType.STORAGE, Rank.THREE, PassiveStacking.STACKS),
                new Entry<>("lotus1", GuType.STORAGE, Rank.ONE, PassiveStacking.STACKS),
                new Entry<>("leafA", GuType.PRODUCE, Rank.ONE, PassiveStacking.EACH),
                new Entry<>("leafB", GuType.PRODUCE, Rank.ONE, PassiveStacking.EACH)));
        assertEquals(List.of(List.of("lotus3"), List.of("lotus1"), List.of("leafA"), List.of("leafB")), attempts);
    }

    @Test
    @DisplayName("no passive Gu, no attempt")
    void empty() {
        assertEquals(List.of(), PassiveGroups.<String>getAttempts(List.of()));
    }
}
