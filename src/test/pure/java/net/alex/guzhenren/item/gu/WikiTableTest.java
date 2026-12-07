package net.alex.guzhenren.item.gu;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.alex.guzhenren.item.gu.stack.AmplifyCharge;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuCategory;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 只读设定库表格读取器的对抗性用例：分类由分类标题或元数据给出，养蛊由表前引导句给出；分类分节名清单须与分类标签的简体
 * 中文名逐个一致。给了 {@code gzr.wikiDir} 时另查玩家大表：《蛊虫一览》按设计表分类分 14 节，律道页「功倍次数」表与
 * 设计表的功倍次数和 {@link AmplifyCharge#getUses} 一致。
 */

class WikiTableTest {

    private static final String GU_PAGE = "玩家向/1.0.0/蛊真人Mod-蛊虫.md";
    private static final String RULE_PAGE = "玩家向/1.0.0/蛊虫机制/律道蛊虫.md";
    private static final String TABLE = "| Gu | Cost |\n|---|---:|\n| Boar | 3,600 |\n";

    @Test
    void readsNumbersAndReportsTheirSourceLine() {
        WikiTable.Row row = WikiTable.parse("items.md", TABLE).row("Gu", "Boar");
        row.expect("Cost", List.of(3600L));
        assertEquals("items.md:3", row.location());
        WikiTable.parse("items.md", TABLE).expectMatch("\\| Boar \\| ([0-9,]+)", List.of(3600L));
    }

    @Test
    void changedNumberFailsAtItsSourceLine() {
        AssertionError error = assertThrows(AssertionError.class,
                () -> WikiTable.parse("items.md", TABLE).row("Gu", "Boar").expect("Cost", List.of(800L)));
        assertTrue(error.getMessage().contains("items.md:3"));
        assertTrue(error.getMessage().contains("800"));
        AssertionError inline = assertThrows(AssertionError.class,
                () -> WikiTable.parse("items.md", "prefix 800\n").expectMatch("(800)", List.of(1L)));
        assertTrue(inline.getMessage().contains("items.md:1"));
    }

    @Test
    void missingRowFailsInsteadOfSkipping() {
        assertThrows(AssertionError.class, () -> WikiTable.parse("items.md", TABLE).row("Gu", "Bear"));
    }

    @Test
    void duplicateRowFailsInsteadOfPickingTheFirst() {
        assertThrows(AssertionError.class,
                () -> WikiTable.parse("items.md", TABLE + "| Boar | 800 |\n").row("Gu", "Boar"));
    }

    @Test
    void malformedNumberFailsInsteadOfExtractingItsDigits() {
        assertThrows(AssertionError.class, () -> WikiTable.parse("items.md", TABLE.replace("3,600", "about 3600"))
                .row("Gu", "Boar").expect("Cost", List.of(3600L)));
    }

    @Test
    void malformedColumnCountFails() {
        assertThrows(AssertionError.class,
                () -> WikiTable.parse("items.md", TABLE.replace("3,600 |", "3,600 | extra |")));
    }

    @Test
    void acceptsExplicitListsAndChineseRankRanges() {
        WikiTable.Row row = WikiTable.parse("items.md", TABLE.replace("3,600", "一至五")).row("Gu", "Boar");
        row.expect("Cost", List.of(1L, 2L, 3L, 4L, 5L));
        WikiTable.parse("items.md", TABLE.replace("3,600", "16 / 160 / 1,600"))
                .row("Gu", "Boar").expect("Cost", List.of(16L, 160L, 1600L));
    }

    @Test
    void wikiAliasesDoNotSplitTableCells() {
        WikiTable.Row row = WikiTable.parse("items.md", TABLE.replace("Boar", "[[boar|Boar]]"))
                .row("Gu", "[[boar|Boar]]");
        row.expect("Cost", List.of(3600L));
    }

    @Test
    void missingColumnFailsWithRowLocation() {
        AssertionError error = assertThrows(AssertionError.class,
                () -> WikiTable.parse("items.md", TABLE).row("Gu", "Boar").cell("Hunger"));
        assertTrue(error.getMessage().contains("items.md:3"));
    }

    @Test
    void missingAndDuplicateItemMappingsFail() {
        assertThrows(AssertionError.class,
                () -> WikiTable.requireCoverage(List.of("boar"), List.of("boar", "bear")));
        assertThrows(AssertionError.class,
                () -> WikiTable.requireCoverage(List.of("boar", "boar"), List.of("boar")));
        WikiTable.requireCoverage(List.of("bear", "boar"), List.of("boar", "bear"));

        String table = "| Kind | Cost |\n|---|---:|\n| boar | 3,600 |\n| bear | 800 |\n";
        WikiTable parsed = WikiTable.parse("items.md", table);
        parsed.requireExactRows(List.of("Kind", "Cost"), List.of("boar", "bear"));
        AssertionError stale = assertThrows(AssertionError.class,
                () -> parsed.requireExactRows(List.of("Kind", "Cost"), List.of("boar")));
        assertTrue(stale.getMessage().contains("items.md:4"));
        AssertionError duplicate = assertThrows(AssertionError.class,
                () -> WikiTable.parse("items.md", table + "| boar | 3,600 |\n")
                        .requireExactRows(List.of("Kind", "Cost"), List.of("boar", "bear")));
        assertTrue(duplicate.getMessage().contains("items.md:5"));
        AssertionError missing = assertThrows(AssertionError.class,
                () -> parsed.requireExactRows(List.of("Kind", "Cost"), List.of("boar", "wolf")));
        assertTrue(missing.getMessage().contains("items.md:1"));

        String sameFirstHeader = """
                | Kind | Cost |
                |---|---:|
                | boar | 3,600 |

                | Kind | Cooldown |
                |---|---:|
                | ghost | 1 |
                """;
        WikiTable.parse("items.md", sameFirstHeader)
                .requireExactRows(List.of("Kind", "Cost"), List.of("boar"));
    }

    private static final String GU_ENTRY = """
            ### Boar

            | 项目 | 说明 |
            |---|---|
            | 道 | 力 |

            | 蛊虫 | 转 | 炼化真元 |
            |---|---|---|
            | Boar | 一 | 800 |
            | Boar | 二 | 8,000 |

            | 蛊虫 | 转 | 每轮份数 |
            |---|---|---|
            | Boar | 一 | 1 |
            | Boar | 二 | 2 |
            """;

    @Test
    void joinsAdjacentGuTablesWithSharedFields() {
        List<WikiTable.Row> rows = WikiTable.parse("gu.md", GU_ENTRY).guRows();
        assertEquals(2, rows.size());
        WikiTable.Row first = rows.getFirst();
        assertEquals("Boar", first.cell("蛊虫"));
        assertEquals("力", first.cell("道"));
        first.expect("炼化真元", List.of(800L));
        first.expect("每轮份数", List.of(1L));
        assertEquals("gu.md:9", first.location());
    }

    @Test
    void joinedGuRanksKeepTheirOwnData() {
        WikiTable.Row second = WikiTable.parse("gu.md", GU_ENTRY).guRows().get(1);
        second.expect("转", List.of(2L));
        second.expect("炼化真元", List.of(8000L));
        second.expect("每轮份数", List.of(2L));
    }

    @Test
    void duplicateGuFieldsFailEvenWhenTheValuesMatch() {
        String duplicate = GU_ENTRY + "\n| 蛊虫 | 转 | 每轮份数 |\n|---|---|---|\n| Boar | 一 | 1 |\n";
        assertThrows(AssertionError.class, () -> WikiTable.parse("gu.md", duplicate).guRows());
    }

    @Test
    void missingGuFieldDoesNotBorrowFromAnotherSection() {
        String next = """

                ### Bear

                | 项目 | 说明 |
                |---|---|
                | 使用真元 | 16 |

                | 蛊虫 | 转 | 炼化真元 |
                |---|---|---|
                | Bear | 一 | 800 |
                """;
        List<WikiTable.Row> rows = WikiTable.parse("gu.md", GU_ENTRY + next).guRows();
        assertThrows(AssertionError.class, () -> rows.getFirst().cell("使用真元"));
        rows.getLast().expect("使用真元", List.of(16L));
    }

    @Test
    void duplicateGuEntryInAnotherSectionFails() {
        assertThrows(AssertionError.class,
                () -> WikiTable.parse("gu.md", GU_ENTRY + GU_ENTRY.replace("### Boar", "### Duplicate")).guRows());
    }
    @Test
    void readsShortGuFactsWithoutAnAttributeTable() {
        String facts = """
                ### Light

                **转**：一；**道**：光；**使用真元**：0。

                ### Terrain

                **蛊虫**：Mountain、River；**转**：五。

                **道**：宙；**使用真元**：640,000。

                **Note**：First explanation。

                **Note**：Another explanation。
                """;
        List<WikiTable.Row> rows = WikiTable.parse("gu.md", facts).guRows();
        assertEquals(3, rows.size());
        assertEquals("Light", rows.getFirst().cell("蛊虫"));
        rows.getFirst().expect("使用真元", List.of(0L));
        assertEquals("Mountain", rows.get(1).cell("蛊虫"));
        assertEquals("River", rows.get(2).cell("蛊虫"));
        rows.getLast().expect("使用真元", List.of(640000L));
    }

    @Test
    void headingOrFollowingLineCanSupplyFixedGuFacts() {
        String text = """
                ## 一次性蛊虫

                ### 生机叶蛊，一转木道 · 一次性 · 恢复类

                **堆叠**：64；**拒绝**：生机叶效果还在。
                """;
        for (String layout : List.of(text, text.replace("，", "\n"), text.replace("，", "\n\n"))) {
            List<WikiTable.Row> entries = WikiTable.parse("gu.md", layout).guRows();
            assertEquals(1, entries.size());
            WikiTable.Row entry = entries.getFirst();
            assertEquals("生机叶蛊", entry.cell("蛊虫"));
            entry.expect("转", List.of(1L));
            assertEquals("木", entry.cell("道"));
            assertEquals("恢复类", entry.cell("分类"));
            assertEquals("一次性", entry.cell("养蛊"));
            entry.expect("堆叠", List.of(64L));
        }
    }

    @Test
    void seriesRowsInheritTheFixedRankFromHeadingOrFollowingLine() {
        String text = """
                ## 道痕蚀刻类蛊虫

                ### 白豕蛊与黑豕蛊，一转力道 · 道痕蚀刻类

                **炼化真元**：800。

                | 蛊虫 | 食物 |
                |---|---|
                | 白豕蛊 | 生猪排 |
                | 黑豕蛊 | 生猪排 |
                """;
        for (String layout : List.of(text, text.replace("，", "\n"), text.replace("，", "\n\n"))) {
            List<WikiTable.Row> entries = WikiTable.parse("gu.md", layout).guRows();
            assertEquals(2, entries.size());
            entries.getFirst().expect("转", List.of(1L));
            entries.getLast().expect("炼化真元", List.of(800L));
            assertEquals("道痕蚀刻类", entries.getLast().cell("分类"));
            assertEquals("按用计", entries.getLast().cell("养蛊"));
        }
    }

    @Test
    void aConflictingHeadingRankIsRejected() {
        String text = """
                ### 白豕蛊，一转力道 · 道痕蚀刻类

                | 蛊虫 | 转 | 炼化真元 |
                |---|---|---|
                | 白豕蛊 | 二 | 800 |
                """;
        assertThrows(AssertionError.class, () -> WikiTable.parse("gu.md", text).guRows());
    }

    @Test
    void rankOnlyRowsUseTheSeriesNameFromTheHeading() {
        String text = """
                ### 元老蛊，宇道 · 资源类

                **养蛊**：无需喂养。

                | 转 | 炼化真元 | 容量 |
                |---|---|---|
                | 一 | 16 | 1,000 |
                | 二 | 160 | 10,000 |
                """;
        List<WikiTable.Row> entries = WikiTable.parse("gu.md", text).guRows();
        assertEquals(2, entries.size());
        assertEquals("元老蛊", entries.getFirst().cell("蛊虫"));
        assertEquals("资源类", entries.getFirst().cell("分类"));
        assertEquals("无需喂养", entries.getFirst().cell("养蛊"));
        entries.getLast().expect("转", List.of(2L));
        entries.getLast().expect("容量", List.of(10000L));
    }


    @Test
    void transposedGuTablesKeepNamesRanksAndCostsTogether() {
        String text = """
                ## 道痕蚀刻类蛊虫

                ### 兽力

                | 属性 | 白豕蛊 | 虎力蛊 |
                |---|---|---|
                | 转 | 一 | 二 |
                | 流派 | 力道 | 力道 |
                | 分类 | 道痕蚀刻类 | 道痕蚀刻类 |
                | 炼化真元 | 800 | 1,600 |

                ### 元老蛊

                | 属性 | 元老蛊（一转） | 元老蛊（二转） |
                |---|---|---|
                | 转 | 一 | 二 |
                | 炼化真元 | 800 | 1,600 |
                """;
        List<WikiTable.Row> rows = WikiTable.parse("gu.md", text).guRows();
        assertEquals(4, rows.size());
        assertEquals("白豕蛊", rows.getFirst().cell("蛊虫"));
        assertEquals("虎力蛊", rows.get(1).cell("蛊虫"));
        assertEquals("力", rows.get(1).cell("道"));
        assertEquals("道痕蚀刻类", rows.get(1).cell("分类"));
        rows.get(1).expect("转", List.of(2L));
        rows.get(1).expect("炼化真元", List.of(1600L));
        assertEquals("元老蛊", rows.getLast().cell("蛊虫"));
        rows.getLast().expect("转", List.of(2L));
        assertThrows(AssertionError.class, () -> rows.getLast().cell("流派"));
        assertThrows(AssertionError.class, () -> rows.getLast().expect("炼化真元", List.of(800L)));
    }

    @Test
    void transposedGuTablesRejectAmbiguousFactsAndMissingRanks() {
        String text = """
                ### 元老蛊

                | 属性 | 元老蛊（一转） |
                |---|---|
                | 转 | 一 |
                | 炼化真元 | 800 |
                """;
        assertThrows(AssertionError.class,
                () -> WikiTable.parse("gu.md", text + "| 炼化真元 | 800 |\n").guRows());
        assertThrows(AssertionError.class,
                () -> WikiTable.parse("gu.md", text.replace("| 转 | 一 |\n", "")).guRows());
        assertThrows(AssertionError.class,
                () -> WikiTable.parse("gu.md", text.replace("| 转 | 一 |", "| 转 | 二 |")).guRows());
    }

    private static final String CATEGORY_HEADINGS = """
            ### 防御类

            | 蛊虫 | 转 | 流派 | 效果 |
            |---|---|---|---|
            | 玉皮蛊 | 一 | 土道 | 限时换皮 |

            ### 攻伐类

            | 蛊虫 | 转 | 流派 | 效果 |
            |---|---|---|---|
            | 月光蛊 | 一 | 月道 | 一道月刃 |

            ### 希望蛊

            | 蛊虫 | 转 | 流派 | 效果 |
            |---|---|---|---|
            | 希望蛊 | 一 | 人道 | 开窍 |
            """;

    @Test
    void aTableWithoutACategoryColumnTakesItsCategoryFromTheHeading() {
        List<WikiTable.Row> rows = WikiTable.parse("gu.md", CATEGORY_HEADINGS).guRows();
        assertEquals(3, rows.size());
        assertEquals("防御类", rows.get(0).cell("分类"));
        assertEquals("攻伐类", rows.get(1).cell("分类"));
        assertEquals("希望蛊", rows.get(2).cell("分类"));
    }

    @Test
    void aCategoryColumnOverridesTheHeading() {
        String text = """
                ### 攻伐类

                | 蛊虫 | 转 | 流派 | 分类 | 效果 |
                |---|---|---|---|---|
                | 月光蛊 | 一 | 月道 | 移动类 | 一道月刃 |
                """;
        assertEquals("移动类", WikiTable.parse("gu.md", text).guRows().getFirst().cell("分类"));
    }

    @Test
    void aSectionWithoutACategoryNameLeavesTheCategoryToTheColumn() {
        String column = """
                ### 专属形态

                | 蛊虫 | 分类 | 转 | 流派 |
                |---|---|---|---|
                | 寿蛊 | 寿蛊 | 一 | 天道 |
                | 希望蛊 | 希望蛊 | 一 | 人道 |
                """;
        List<WikiTable.Row> rows = WikiTable.parse("gu.md", column).guRows();
        assertEquals("寿蛊", rows.getFirst().cell("分类"));
        assertEquals("希望蛊", rows.getLast().cell("分类"));
        String missing = """
                ### 专属形态

                | 蛊虫 | 转 | 流派 |
                |---|---|---|
                | 寿蛊 | 一 | 天道 |
                """;
        WikiTable.Row noCategory = WikiTable.parse("gu.md", missing).guRows().getFirst();
        assertThrows(AssertionError.class, () -> noCategory.cell("分类"));
    }

    @Test
    void theLeadSentenceAboveATableNamesTheRaise() {
        String text = """
                ### 恢复类

                按天计：喂一份撑一天，每天有次数上限。

                | 蛊虫 | 转 | 流派 |
                |---|---|---|
                | 自力更生蛊 | 二 | 力道 |

                无需喂养 · 每日限次：不吃食、不存天数。

                - 列表项：不算引导句

                | 蛊虫 | 转 | 流派 |
                |---|---|---|
                | 人如故 | 五 | 宙道 |
                """;
        List<WikiTable.Row> rows = WikiTable.parse("gu.md", text).guRows();
        assertEquals(2, rows.size());
        assertEquals("按天计", rows.getFirst().cell("养蛊"));
        assertEquals("恢复类", rows.getFirst().cell("分类"));
        assertThrows(AssertionError.class, () -> rows.getLast().cell("养蛊"),
                "a list item between the lead and the table cleared the lead");
        String plain = text.replace("\n- 列表项：不算引导句\n", "");
        assertEquals("无需喂养 · 每日限次", WikiTable.parse("gu.md", plain).guRows().getLast().cell("养蛊"));
        String headingOnly = """
                ### 恢复类

                | 蛊虫 | 转 | 流派 |
                |---|---|---|
                | 自力更生蛊 | 二 | 力道 |
                """;
        WikiTable.Row noLead = WikiTable.parse("gu.md", headingOnly).guRows().getFirst();
        assertThrows(AssertionError.class, () -> noLead.cell("养蛊"), "a heading is no lead");
    }

    @Test
    void categoryHeadingsMatchTheCategoryTagNames() {
        JsonObject chinese = loadZhCn();
        List<String> categories = new ArrayList<>();
        for (GuCategory category : GuCategory.values()) {
            assertTrue(chinese.has(category.getTranslationKey()), () -> "lang lacks " + category.getTranslationKey());
            categories.add(chinese.get(category.getTranslationKey()).getAsString());
        }
        assertEquals(14, WikiTable.CATEGORY_HEADINGS.size());
        assertEquals(categories, WikiTable.CATEGORY_HEADINGS);
    }

    private static JsonObject loadZhCn() {
        try (InputStream stream = WikiTableTest.class.getResourceAsStream("/assets/guzhenren/lang/zh_cn.json")) {
            assertNotNull(stream, "zh_cn.json is missing from the classpath");
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static final String LABELED_GU = """
            ### 防御类

            | 蛊虫 | 转 | 流派 | 养护 | 冷却 | 效果 |
            |---|---|---|---|---|---|
            | 玉皮蛊 | 一 | 土道 | 满条份数：14<br>食物：玉、翡翠 | 30 秒（物品 1 秒）<br>拒绝：效果在身 | 分支：无<br>每次受伤减 2 |
            | 玉皮蛊 | 二 | 土道 | 满条份数：26<br>食物：玉 | 1 秒<br>拒绝：— | 减 4 |
            """;

    @Test
    void labeledCellLinesBecomeGuFieldsAndTheColumnKeepsTheRest() {
        List<WikiTable.Row> rows = WikiTable.parse("gu.md", LABELED_GU).guRows();
        assertEquals(2, rows.size());
        WikiTable.Row first = rows.getFirst();
        assertEquals("土", first.cell("道"));
        assertEquals("防御类", first.cell("分类"));
        first.expect("满条份数", List.of(14L));
        assertEquals("玉、翡翠", first.cell("食物"));
        assertEquals("30 秒（物品 1 秒）", first.cell("冷却"));
        assertEquals("效果在身", first.cell("拒绝"));
        assertEquals("", first.cell("养护"));
        assertEquals("分支：无<br>每次受伤减 2", first.cell("效果"));
        assertThrows(AssertionError.class, () -> first.cell("流派"));
        rows.getLast().expect("满条份数", List.of(26L));
        assertEquals("1 秒", rows.getLast().cell("冷却"));
    }

    @Test
    void aLabeledFieldThatRepeatsAColumnOrAnotherLabelFails() {
        assertThrows(AssertionError.class,
                () -> WikiTable.parse("gu.md", LABELED_GU.replace("食物：玉、翡翠", "冷却：1 秒")));
        assertThrows(AssertionError.class,
                () -> WikiTable.parse("gu.md", LABELED_GU.replace("食物：玉、翡翠", "满条份数：14")));
    }

    private static final String SLASH_GU = """
            ### 防御类

            | 蛊虫 | 流派 | 真元<br>炼化/使用 | 满条份数 | 每轮份数 | 食物 | CD | 条件 |
            |---|---|---|---|---|---|---|---|
            | 一转玉皮蛊 | 土道 | 800 / 12 | 14 | 3 | 玉<br>翡翠 | 30 秒 | 条件：<br>未开窍<br>拒绝：<br>皮肤非原生<br>在宝黄天 |
            | 二转元老蛊 | 宇道 | 1,600 / 0 | 9 | N/A | N/A | N/A | 拒绝：<br>满了<br>条件：<br>空手 |
            """;

    @Test
    void slashColumnsAndRankedNamesBecomeGuFields() {
        List<WikiTable.Row> rows = WikiTable.parse("gu.md", SLASH_GU).guRows();
        assertEquals(2, rows.size());
        WikiTable.Row first = rows.getFirst();
        assertEquals("玉皮蛊", first.cell("蛊虫"));
        first.expect("转", List.of(1L));
        first.expect("炼化真元", List.of(800L));
        first.expect("使用真元", List.of(12L));
        first.expect("满条份数", List.of(14L));
        first.expect("每轮份数", List.of(3L));
        assertEquals("玉<br>翡翠", first.cell("食物"));
        assertEquals("30 秒", first.cell("冷却"));
        assertEquals("皮肤非原生<br>在宝黄天", first.cell("拒绝"));
        assertEquals("条件：<br>未开窍", first.cell("条件"));
        WikiTable.Row last = rows.getLast();
        assertEquals("元老蛊", last.cell("蛊虫"));
        last.expect("满条份数", List.of(9L));
        assertEquals("N/A", last.cell("每轮份数"));
        assertEquals("满了", last.cell("拒绝"));
        assertEquals("条件：<br>空手", last.cell("条件"));
    }

    @Test
    void aSlashCellWithTheWrongValueCountFails() {
        assertThrows(AssertionError.class, () -> WikiTable.parse("gu.md", SLASH_GU.replace("800 / 12 |", "800 / 12 / 1 |")));
    }

    @Test
    void theGuOverviewHasOneSectionPerCategoryInTheTableOrder() throws IOException {
        String page = readWikiPage(GU_PAGE);
        int start = page.indexOf("\n## 蛊虫一览\n");
        assertTrue(start >= 0, GU_PAGE + " has no 蛊虫一览 section");
        int end = page.indexOf("\n## ", start + 1);
        String overview = end < 0 ? page.substring(start) : page.substring(start, end);
        List<String> headings = new ArrayList<>();
        Matcher heading = Pattern.compile("(?m)^### (.+)$").matcher(overview);
        while (heading.find()) headings.add(heading.group(1).strip());
        JsonObject chinese = loadZhCn();
        List<String> categories = new ArrayList<>();
        for (GuCategory category : GuCategory.values()) {
            assertTrue(chinese.has(category.getTranslationKey()), () -> "lang lacks " + category.getTranslationKey());
            categories.add(chinese.get(category.getTranslationKey()).getAsString());
        }
        assertEquals(categories, headings, GU_PAGE + " 蛊虫一览 must split into the design table's categories");
    }

    @Test
    void theAmplifyChargeTableMatchesTheChargeRule() throws IOException {
        String page = readWikiPage(RULE_PAGE);
        int start = page.indexOf("\n## 功倍次数\n");
        assertTrue(start >= 0, RULE_PAGE + " has no 功倍次数 section");
        int end = page.indexOf("\n## ", start + 1);
        List<String> lines = (end < 0 ? page.substring(start) : page.substring(start, end)).lines()
                .filter(line -> line.startsWith("|")).toList();
        assertTrue(lines.size() > 2, RULE_PAGE + " 功倍次数 has no table rows");
        assertEquals(List.of("功倍标记", "目标蛊的养蛊", "次数"), cells(lines.getFirst()), RULE_PAGE + " 功倍次数 header");
        JsonObject chinese = loadZhCn();
        Map<String, GuAmplify> kinds = new HashMap<>();
        for (GuAmplify kind : GuAmplify.values()) {
            if (kind.isMarked()) kinds.put(chinese.get(kind.getTranslationKey()).getAsString(), kind);
        }
        Map<String, GuRaise> raises = new HashMap<>();
        for (GuRaise raise : GuRaise.values()) raises.put(chinese.get(raise.getTranslationKey()).getAsString(), raise);
        Map<List<Object>, Integer> written = new LinkedHashMap<>();
        for (String line : lines.subList(2, lines.size())) {
            List<String> row = cells(line);
            assertEquals(3, row.size(), () -> RULE_PAGE + " 功倍次数 row: " + line);
            GuAmplify kind = kinds.get(row.get(0));
            GuRaise raise = raises.get(row.get(1));
            assertNotNull(kind, () -> RULE_PAGE + " 功倍次数 names no amplify mark: " + line);
            assertNotNull(raise, () -> RULE_PAGE + " 功倍次数 names no raise: " + line);
            int uses = Integer.parseInt(row.get(2));
            assertNull(written.put(List.of(kind, raise), uses), () -> RULE_PAGE + " 功倍次数 repeats " + line);
            assertEquals(AmplifyCharge.getUses(kind, raise), uses, () -> RULE_PAGE + " 功倍次数 row " + line);
        }
        Map<List<Object>, Integer> table = Map.of(
                List.of(GuAmplify.ATTACK, GuRaise.DAILY_HIGH), 20,
                List.of(GuAmplify.ATTACK, GuRaise.DAILY_MID), 5,
                List.of(GuAmplify.ATTACK, GuRaise.DAILY_LOW), 1,
                List.of(GuAmplify.SHIELD, GuRaise.DAILY_MID), 1,
                List.of(GuAmplify.DURATION, GuRaise.DAILY_MID), 1,
                List.of(GuAmplify.DURATION, GuRaise.SINGLE_USE), 1);
        assertEquals(table, written, RULE_PAGE + " 功倍次数 must list the design table's charges");
    }

    /** 表格行按 {@code |} 拆成去空白的格；首尾的空段不算。 */
    private static List<String> cells(String line) {
        String inner = line.strip();
        inner = inner.substring(1, inner.endsWith("|") ? inner.length() - 1 : inner.length());
        return Arrays.stream(inner.split("\\|", -1)).map(String::strip).toList();
    }

    /** 读 Wiki 仓里的一页；未给 {@code gzr.wikiDir} 时跳过（与 {@code WikiConsistencyTest} 同一开关）。 */
    private static String readWikiPage(String relative) throws IOException {
        String configured = System.getProperty("gzr.wikiDir");
        assumeTrue(configured != null, "Wiki check SKIPPED: supply -PwikiDir=<absolute wiki directory>");
        assertFalse(configured.isBlank(), "wikiDir must not be blank");
        Path path = Path.of(configured).toAbsolutePath().normalize().resolve(relative);
        assertTrue(Files.isRegularFile(path), () -> "Missing mapped wiki page: " + path);
        return Files.readString(path).replace("\r\n", "\n");
    }

}
