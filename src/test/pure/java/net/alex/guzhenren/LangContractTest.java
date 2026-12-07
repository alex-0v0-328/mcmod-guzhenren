package net.alex.guzhenren;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.alex.guzhenren.datagen.lang.TraditionalGlyphs;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuCategory;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuTarget;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.item.gu.tag.GuUse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 四份生成语言文件的契约，从类路径直读：游戏内文本只有中文，en_us 须与 zh_cn 逐字相同（原版只回退到 en_us，非中文客
 * 户端由此显示简体），zh_hk 须与 zh_tw 逐字相同；值不得空，三个 {@code none} 枚举显示键除外（Rank.NONE、Stage.NONE、
 * ExtremePhysique.NONE 不作名称渲染）；中文方括号 {@code [...]} 内无空白；zh_tw 须逐键等于 zh_cn 经
 * {@code TraditionalGlyphs.convert} 的结果，改字形表未跑 {@code runData} 即在此失败，不发过期文件；
 * {@link #HAND_WRITTEN_TRADITIONAL} 的键自有繁体措辞（换词非换字），只须异于 zh_cn。
 * <ul>
 *   <li>蛊虫标签各轴的显示词须在语言表里并逐字等于设计表《蛊虫一览》原文：分类与下属形态、用蛊、养蛊、作用对象（下属
 *       形态读作「作用自身肉体」）、特殊标记；饱食度提示与倒计、提示框的蛊行与力道分支行、炼化进度行、目标蛊的功倍行与
 *       功倍蛊的倍数行逐字等于规格文案（Alex 2026-12-07 定稿）；改名物品（两只四转皮蛊）的名称键换成新 ID；被拆的旧键（类型、力竭、强行催动、伤势、旧功能与频率列、功倍
 *       HUD 与功倍道效果）不得残留，任何含 {@code killing_move} 的键都不得残留。</li>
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
    @DisplayName("every tag axis reads as the design table words it, one word per value")
    void tagWordsAreWritten() {
        JsonObject zh = load("zh_cn");
        assertWords(zh, GuCategory.class, GuCategory::getTranslationKey, Map.ofEntries(
                Map.entry(GuCategory.ATTACK, "攻伐类"), Map.entry(GuCategory.DEFENSE, "防御类"),
                Map.entry(GuCategory.MOVEMENT, "移动类"), Map.entry(GuCategory.RESTORE, "恢复类"),
                Map.entry(GuCategory.EFFECT, "效果类"), Map.entry(GuCategory.AMPLIFY, "增幅类"),
                Map.entry(GuCategory.CARVING_MARKS, "道痕蚀刻类"), Map.entry(GuCategory.RESOURCE, "资源类"),
                Map.entry(GuCategory.HOPE, "希望蛊"), Map.entry(GuCategory.SECOND_APERTURE, "第二空窍蛊"),
                Map.entry(GuCategory.LIFESPAN, "寿蛊"), Map.entry(GuCategory.RELICS, "舍利蛊"),
                Map.entry(GuCategory.GUTS, "胆识蛊"), Map.entry(GuCategory.STONE_APERTURE, "石窍蛊")));
        assertWords(zh, GuType.class, GuType::getTranslationKey, Map.ofEntries(
                Map.entry(GuType.MOON_BLADE, "月刃"),
                Map.entry(GuType.SHIELD, "护盾"), Map.entry(GuType.SKIN_HARDENING, "临时换皮"),
                Map.entry(GuType.CRASH, "冲撞"),
                Map.entry(GuType.HEAL, "回血"), Map.entry(GuType.SELF_RELIANCE, "自力更生"),
                Map.entry(GuType.TIME_REWIND, "时间回溯"), Map.entry(GuType.TERRAIN, "地形恢复"),
                Map.entry(GuType.TEMPORARY_BEAST_STRENGTH, "临时兽力增幅"),
                Map.entry(GuType.TEMPORARY_STRENGTH, "限时力量点增幅"), Map.entry(GuType.CRIT_BOOST, "限时暴击率提升"),
                Map.entry(GuType.HARDSHIP_STRENGTH, "血量越低伤害越高"),
                Map.entry(GuType.CHARGED_PUNCH, "蓄力一拳 / 可移动蓄力一拳"), Map.entry(GuType.RANGED_PUNCH, "空手远程气拳"),
                Map.entry(GuType.TIME_ACCELERATION, "自身时间加速"), Map.entry(GuType.THOUGHT_GENERATION, "脑海念头增加"),
                Map.entry(GuType.ESSENCE_REFINE, "精炼空窍真元"), Map.entry(GuType.LIGHT, "发光"),
                Map.entry(GuType.TEMPORARY_ZOMBIE, "临时僵尸化"),
                Map.entry(GuType.AMPLIFY, "增幅类"),
                Map.entry(GuType.BEAST_STRENGTH, "兽力"), Map.entry(GuType.HUMAN_STRENGTH, "人力"),
                Map.entry(GuType.SKIN_ENHANCEMENT, "皮肤强化"), Map.entry(GuType.TENDON_ENHANCEMENT, "筋脉强化"),
                Map.entry(GuType.BONE_ENHANCEMENT, "骨骼强化"),
                Map.entry(GuType.STORAGE, "存储型"), Map.entry(GuType.PRODUCE, "产出型"),
                Map.entry(GuType.HOPE, "希望蛊"), Map.entry(GuType.SECOND_APERTURE, "第二空窍蛊"),
                Map.entry(GuType.LIFESPAN, "寿蛊"), Map.entry(GuType.RELICS, "舍利蛊"), Map.entry(GuType.GUTS, "胆识蛊"),
                Map.entry(GuType.STONE_APERTURE, "石窍蛊")));
        assertWords(zh, GuUse.class, GuUse::getTranslationKey, Map.of(GuUse.ACTIVE, "主动", GuUse.PASSIVE, "被动",
                GuUse.INFUSE, "持续灌注", GuUse.CONSUMABLE, "一次性消耗"));
        assertWords(zh, GuRaise.class, GuRaise::getTranslationKey, Map.of(
                GuRaise.DAILY_HIGH, "按天计 · 高频", GuRaise.DAILY_MID, "按天计 · 中频", GuRaise.DAILY_LOW, "按天计 · 低频",
                GuRaise.BY_USAGE, "按用计", GuRaise.NO_NEED_DAILY, "无需喂养 · 每日限次", GuRaise.NO_NEED, "无需喂养",
                GuRaise.SINGLE_USE, "一次性"));
        assertWords(zh, GuTarget.class, GuTarget::getTranslationKey, Map.of(
                GuTarget.SINGLE, "作用单一对象", GuTarget.SELF, "作用自身", GuTarget.SELF_BODY, "作用自身肉体",
                GuTarget.SELF_APERTURE, "作用自身空窍", GuTarget.SELF_MIND, "作用自身脑海",
                GuTarget.SELF_SOUL, "作用自身魂魄", GuTarget.TERRAIN, "作用地形", GuTarget.GU, "作用蛊虫"));
        assertWords(zh, GuAmplify.class, GuAmplify::getTranslationKey, Map.of(GuAmplify.ATTACK, "功倍蛊增幅伤害",
                GuAmplify.SHIELD, "功倍蛊增幅护盾", GuAmplify.DURATION, "功倍蛊增幅时长"));
        assertNull(GuAmplify.NONE.getTranslationKey(), "no mark, no word");
    }

    /** {@code words} 须覆盖该枚举的全部取值（无标记的 {@link GuAmplify#NONE} 除外），每个取值的键逐字等于给定的词。 */
    private static <E extends Enum<E>> void assertWords(JsonObject zh, Class<E> type, Function<E, String> key,
                                                        Map<E, String> words) {
        Set<E> expected = EnumSet.allOf(type);
        expected.removeIf(GuAmplify.NONE::equals);
        assertEquals(expected, new EnumMap<>(words).keySet(), () -> type.getSimpleName() + " has a value with no word");
        for (Map.Entry<E, String> entry : words.entrySet()) {
            String translationKey = key.apply(entry.getKey());
            assertTrue(zh.has(translationKey), () -> "missing key " + translationKey + " -- rerun runData");
            assertEquals(entry.getValue(), zh.get(translationKey).getAsString(), translationKey);
        }
    }

    @Test
    @DisplayName("the satiety notices, countdown lines and Amplify Effect lines read as the spec words them")
    void satietyAndAmplifyWordsAreWritten() {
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
                Map.entry("guzhenren.item.gu.amplify_charge", "「功倍蛊」 %s 倍增幅余下 %s 次"),
                Map.entry("guzhenren.item.gu.refine_progress", "炼化进度 %s/%s"),
                Map.entry("guzhenren.display.gu_line", "%s %s %s"),
                Map.entry("guzhenren.display.gu_branch", "%s • %s"),
                Map.entry("guzhenren.display.gu", "凡蛊"),
                Map.entry("guzhenren.item.gu.amplify_factor", "主手长按选择本转及以下、带功倍标记的蛊：效果 ×%s，挂到用完"),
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
                "item.guzhenren.iron_skin_gu_4", "item.guzhenren.bronze_skin_gu_4", "guzhenren.hud.amplify_boost",
                "guzhenren.path_effect.amplify_boost", "guzhenren.enum.gu.target.area",
                "guzhenren.enum.gu.use.continuous", "guzhenren.enum.gu.use.once");
        for (String language : List.of("zh_cn", "zh_tw", "en_us", "zh_hk")) {
            JsonObject lang = load(language);
            for (String key : lang.keySet()) {
                assertFalse(removed.contains(key), () -> language + " still carries the removed key " + key);
                boolean oldGroup = key.startsWith("guzhenren.enum.gu.gu_type.")
                        || key.startsWith("guzhenren.enum.gu.function.")
                        || key.startsWith("guzhenren.enum.gu.frequency.")
                        || key.startsWith("guzhenren.item.gu.condition.") || key.contains("killing_move");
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
