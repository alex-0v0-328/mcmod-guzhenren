package net.alex.guzhenren.datagen.lang;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 简转繁字形表：类能加载即表合法（初始化器拒落单、重复记号及同登记为映射与不变的字形）；用例钉住匹配顺序、非汉字原样通
 * 过、无法安置字形被拒。
 */

class TraditionalGlyphsTest {

    @Test
    @DisplayName("a phrase beats the glyphs inside it: 冲刷 is 沖刷, 横冲 is 橫衝")
    void phraseBeatsGlyph() {
        assertEquals("沖刷竅壁", TraditionalGlyphs.convert("冲刷窍壁"));
        assertEquals("四轉橫衝直撞蠱", TraditionalGlyphs.convert("四转横冲直撞蛊"));
        assertEquals("煉製失敗", TraditionalGlyphs.convert("炼制失败"));
        assertEquals("煉化中", TraditionalGlyphs.convert("炼化中"));
    }

    @Test
    @DisplayName("format codes, spaces and punctuation pass through untouched")
    void nonHanPassesThrough() {
        assertEquals("%1$s 壽元耗盡而亡", TraditionalGlyphs.convert("%1$s 寿元耗尽而亡"));
        assertEquals("外圈 蠱材  ·  內圈 蠱蟲", TraditionalGlyphs.convert("外圈 蛊材  ·  内圈 蛊虫"));
        assertEquals("", TraditionalGlyphs.convert(""));
    }

    @Test
    @DisplayName("glyphs both scripts share stay as they are")
    void sharedGlyphsStay() {
        assertEquals("斤", TraditionalGlyphs.convert("斤"));
        assertEquals("背包", TraditionalGlyphs.convert("背包"));
    }

    @Test
    @DisplayName("the glyphs of the tag line and the satiety notices convert: 频惫撑 are mapped, 伐助弱核源疲 stay")
    void tagLineAndSatietyWordsConvert() {
        assertEquals("攻伐 · 單體 · 高頻", TraditionalGlyphs.convert("攻伐 · 单体 · 高频"));
        assertEquals("撐不過明天", TraditionalGlyphs.convert("撑不过明天"));
        assertEquals("今日已經疲憊", TraditionalGlyphs.convert("今日已经疲惫"));
        assertEquals("虛弱無法繼續使用", TraditionalGlyphs.convert("虚弱无法继续使用"));
        assertEquals("資源 輔助蠱蟲", TraditionalGlyphs.convert("资源 辅助蛊虫"));
        assertEquals("核心蠱蟲：月道攻伐類蠱蟲", TraditionalGlyphs.convert("核心蛊虫：月道攻伐类蛊虫"));
        assertEquals("餓死了", TraditionalGlyphs.convert("饿死了"));
    }

    @Test
    @DisplayName("a glyph with several Traditional forms converts only inside a phrase")
    void ambiguousGlyphNeedsPhrase() {
        assertThrows(IllegalArgumentException.class, () -> TraditionalGlyphs.convert("冲"));
        assertThrows(IllegalArgumentException.class, () -> TraditionalGlyphs.convert("制度"));
    }

    @Test
    @DisplayName("a glyph the table has never seen fails instead of shipping Simplified")
    void unknownGlyphFails() {
        assertThrows(IllegalArgumentException.class, () -> TraditionalGlyphs.convert("发"));
    }
}
