package net.alex.guzhenren;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.alex.guzhenren.core.NamedEnum;
import net.alex.guzhenren.datagen.lang.TraditionalGlyphs;
import net.alex.guzhenren.item.gu.tag.GuFrequency;
import net.alex.guzhenren.item.gu.tag.GuFunction;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.alex.guzhenren.item.gu.tag.GuUse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 四份生成语言文件的契约，从类路径直读：游戏内文本只有中文，en_us 须与 zh_cn 逐字相同（原版只回退到 en_us，非中文客
 * 户端由此显示简体），zh_hk 须与 zh_tw 逐字相同；值不得空，三个 {@code none} 枚举显示键除外（Rank.NONE、Stage.NONE、
 * ExtremePhysique.NONE 不作名称渲染）；中文方括号 {@code [...]} 内无空白；zh_tw 须逐键等于 zh_cn 经
 * {@code TraditionalGlyphs.convert} 的结果，改字形表未跑 {@code runData} 即在此失败，不发过期文件；
 * {@link #HAND_WRITTEN_TRADITIONAL} 的键自有繁体措辞（换词非换字），只须异于 zh_cn。
 * <ul>
 *   <li>蛊虫框架大改造新增的键须在语言表里并逐字等于规格文案：提示框标签行的功能、对象、频率、用法四列名，饱食度提示与
 *       倒计，杀招[Killing Move]文案，功倍[Amplify Effect]HUD；改名物品（两只四转皮蛊、杀招书）的名称键换成新 ID；
 *       被拆的旧键（类型、力竭、强行催动、伤势、旧杀招文案）不得残留。</li>
 * </ul>
 */

class LangContractTest {

    private static final Pattern BRACKETS = Pattern.compile("\\[[^\\[\\]]*\\]");
    private static final Set<String> BLANK_BY_DESIGN = Set.of(
            "guzhenren.enum.aperture.rank.none",
            "guzhenren.enum.aperture.stage.none",
            "guzhenren.enum.body.extreme_physique.none");
    private static final Set<String> HAND_WRITTEN_TRADITIONAL = Set.of(
            "guzhenren.command.travel.missing_dimension");

    @Test
    @DisplayName("en_us repeats zh_cn and zh_hk repeats zh_tw, entry for entry")
    void fallbackAndHongKongFilesAreCopies() {
        assertEquals(load("zh_cn"), load("en_us"), "en_us must carry the Simplified text -- rerun runData");
        assertEquals(load("zh_tw"), load("zh_hk"), "zh_hk must carry the Traditional text -- rerun runData");
    }

    @Test
    @DisplayName("zh_cn and zh_tw carry exactly the same key set")
    void languagesShareKeySets() {
        JsonObject simplified = load("zh_cn");
        JsonObject traditional = load("zh_tw");
        List<String> onlySimplified = keysMissingFrom(simplified, traditional);
        List<String> onlyTraditional = keysMissingFrom(traditional, simplified);
        assertTrue(onlySimplified.isEmpty() && onlyTraditional.isEmpty(),
                () -> "key sets differ -- only in zh_cn: " + onlySimplified + ", only in zh_tw: " + onlyTraditional);
    }

    @Test
    @DisplayName("zh_tw is zh_cn converted glyph by glyph")
    void zhTwIsDerivedFromZhCn() {
        JsonObject simplified = load("zh_cn");
        JsonObject traditional = load("zh_tw");
        for (Map.Entry<String, JsonElement> entry : simplified.entrySet()) {
            if (HAND_WRITTEN_TRADITIONAL.contains(entry.getKey())) {
                assertNotEquals(entry.getValue().getAsString(), traditional.get(entry.getKey()).getAsString(),
                        () -> "hand-written zh_tw equals zh_cn under key " + entry.getKey());
                continue;
            }
            assertEquals(TraditionalGlyphs.convert(entry.getValue().getAsString()),
                    traditional.get(entry.getKey()).getAsString(),
                    () -> "zh_tw is stale under key " + entry.getKey() + " -- rerun runData");
        }
    }

    @Test
    @DisplayName("Chinese bracket annotations never contain whitespace")
    void zhBracketsHaveNoWhitespace() {
        for (String language : List.of("zh_cn", "zh_tw")) {
            JsonObject zh = load(language);
            for (Map.Entry<String, JsonElement> entry : zh.entrySet()) {
                String value = entry.getValue().getAsString();
                Matcher matcher = BRACKETS.matcher(value);
                while (matcher.find()) {
                    String inside = matcher.group().substring(1, matcher.group().length() - 1);
                    for (int i = 0; i < inside.length(); i++) {
                        char current = inside.charAt(i);
                        assertFalse(Character.isWhitespace(current),
                                () -> "bracket annotation carries whitespace under " + language + " key "
                                        + entry.getKey() + ": [" + inside + "]");
                    }
                }
            }
        }
    }

    @Test
    @DisplayName("only the none enum keys may be blank, and identically in both scripts")
    void onlyNoneKeysAreBlank() {
        for (String language : List.of("zh_cn", "zh_tw")) {
            JsonObject lang = load(language);
            Set<String> blanks = new TreeSet<>();
            for (Map.Entry<String, JsonElement> entry : lang.entrySet()) {
                assertTrue(entry.getValue().isJsonPrimitive(),
                        () -> "value of " + entry.getKey() + " in " + language + " is not a plain string");
                if (entry.getValue().getAsString().isBlank()) blanks.add(entry.getKey());
            }
            assertEquals(BLANK_BY_DESIGN, blanks,
                    () -> "blank values in " + language + " deviate from the none enum keys");
        }
    }

    @Test
    @DisplayName("the tag line's four columns are written, one word per value, as the spec words them")
    void tagLineWordsAreWritten() {
        JsonObject zh = load("zh_cn");
        assertWords(zh, GuFunction.values(), List.of("攻伐", "防御", "治疗", "移动", "改地形", "资源", "存放", "变身",
                "照明", "功倍", "空窍", "念头", "寿蛊", "舍利蛊", "希望蛊", "第二空窍蛊", "胆识蛊"));
        assertWords(zh, GuTarget.values(), List.of("自身", "单体", "范围", "地形", "蛊虫"));
        assertWords(zh, GuFrequency.values(), List.of("高频", "中频", "低频"));
        assertWords(zh, GuUse.values(), List.of("持续催动", "一次性"));
    }

    private static void assertWords(JsonObject zh, NamedEnum[] values, List<String> words) {
        assertEquals(words.size(), values.length, "a value has no word to compare");
        for (int i = 0; i < values.length; i++) {
            String key = values[i].getTranslationKey();
            assertTrue(zh.has(key), () -> "missing key " + key + " -- rerun runData");
            assertEquals(words.get(i), zh.get(key).getAsString(), key);
        }
    }

    @Test
    @DisplayName("the satiety notices, countdown lines, Killing Move words and Amplify HUD read as the spec words them")
    void satietyAndKillingMoveWordsAreWritten() {
        JsonObject zh = load("zh_cn");
        Map<String, String> expected = Map.ofEntries(
                Map.entry("guzhenren.item.gu.satiety.days", "饱食 剩 %s 天 · 今日剩 %s 次 · 透支剩 %s 次（到 0 蛊死）"),
                Map.entry("guzhenren.item.gu.satiety.shares", "饱食 剩 %s 份"),
                Map.entry("guzhenren.item.gu.satiety.daily", "今日剩 %s 次 · 透支剩 %s 次"),
                Map.entry("guzhenren.item.gu.satiety.hungry", "%s 已经十分饥饿"),
                Map.entry("guzhenren.item.gu.satiety.tired", "%s 今日已经疲惫"),
                Map.entry("guzhenren.item.gu.satiety.last_overdraft", "%s 下一次透支就会死亡"),
                Map.entry("guzhenren.item.gu.satiety.one_share_left", "%s 撑不过明天"),
                Map.entry("guzhenren.item.gu.satiety.too_weak", "%s 虚弱无法继续使用"),
                Map.entry("guzhenren.item.gu.satiety.starved", "%s 饿死了"),
                Map.entry("guzhenren.item.gu.satiety.starved_offline", "离开期间，%s饿死了"),
                Map.entry("guzhenren.item.gu.satiety.exhausted", "%s 力竭今日需要恢复"),
                Map.entry("guzhenren.hud.amplify_boost", "功倍 ×%s 余 %s 次"),
                Map.entry("guzhenren.killing_move.core", "核心蛊虫：月道攻伐类蛊虫"),
                Map.entry("guzhenren.killing_move.support", "辅助蛊虫：%s"),
                Map.entry("guzhenren.killing_move.missing_support", "缺少杀招辅助蛊虫：%s"),
                Map.entry("guzhenren.killing_move.damage", "伤害 ×%s"),
                Map.entry("guzhenren.killing_move.essence", "真元消耗 ×2"),
                Map.entry("guzhenren.killing_move.mortal_killing_move_little_light_amplify", "小光蛊增幅"),
                Map.entry("item.guzhenren.mortal_killing_move_little_light_amplify", "凡道杀招：小光蛊增幅"),
                Map.entry("item.guzhenren.essence_iron_skin_gu_4", "四转精铁皮蛊"),
                Map.entry("item.guzhenren.ancient_bronze_skin_gu_4", "四转古铜皮蛊"),
                Map.entry("guzhenren.enum.body.skin.iron_skin_4", "精铁皮"),
                Map.entry("guzhenren.enum.body.skin.bronze_skin_4", "古铜皮"));
        for (Map.Entry<String, String> entry : expected.entrySet()) {
            assertTrue(zh.has(entry.getKey()), () -> "missing key " + entry.getKey() + " -- rerun runData");
            assertEquals(entry.getValue(), zh.get(entry.getKey()).getAsString(), entry.getKey());
        }
    }

    @Test
    @DisplayName("the keys the overhaul took away are gone from every file, not left behind")
    void removedKeysStayGone() {
        Set<String> removed = Set.of("guzhenren.display.gu_type", "guzhenren.display.gu_type_branch",
                "guzhenren.item.gu.overdrawing", "guzhenren.item.gu.overdrawing_today", "guzhenren.item.gu.overdrawn",
                "guzhenren.item.gu.forced_dead", "guzhenren.item.gu.refine_dead", "guzhenren.item.gu.wound_dead",
                "guzhenren.item.gu.ration", "guzhenren.item.gu.ration_overdraft", "guzhenren.item.gu.daily_uses",
                "guzhenren.item.failed.vital_no_forced_use", "guzhenren.item.gu.injured", "guzhenren.item.gu.dying",
                "guzhenren.item.gu.mended", "guzhenren.item.gu.invested", "guzhenren.command.failed.no_tended_gu",
                "guzhenren.item.gu.amplifies", "guzhenren.item.gu.little_light_bright",
                "guzhenren.killing_move.killing_move_mortal_little_light_amplify",
                "guzhenren.item.killing_move.mains", "guzhenren.item.killing_move.partner",
                "guzhenren.item.killing_move.blade_factor", "guzhenren.item.failed.killing_move_partner_missing",
                "item.guzhenren.iron_skin_gu_4", "item.guzhenren.bronze_skin_gu_4",
                "item.guzhenren.killing_move_mortal_little_light_amplify");
        for (String language : List.of("zh_cn", "zh_tw", "en_us", "zh_hk")) {
            JsonObject lang = load(language);
            for (String key : lang.keySet()) {
                assertFalse(removed.contains(key), () -> language + " still carries the removed key " + key);
                boolean oldGroup = key.startsWith("guzhenren.enum.gu.gu_type.")
                        || key.startsWith("guzhenren.item.gu.condition.");
                assertFalse(oldGroup, () -> language + " still carries the removed key " + key);
            }
        }
    }

    private static List<String> keysMissingFrom(JsonObject source, JsonObject target) {
        List<String> missing = new ArrayList<>();
        for (String key : source.keySet()) {
            if (!target.has(key)) missing.add(key);
        }
        return missing;
    }

    private static JsonObject load(String language) {
        InputStream stream = LangContractTest.class.getResourceAsStream(
                "/assets/guzhenren/lang/" + language + ".json");
        assertNotNull(stream, () -> "lang file missing from the classpath: " + language);
        try (InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (Exception e) {
            throw new AssertionError("cannot read lang file " + language, e);
        }
    }
}
