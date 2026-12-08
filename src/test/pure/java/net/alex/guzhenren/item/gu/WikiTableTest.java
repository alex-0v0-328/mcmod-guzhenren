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
import java.util.List;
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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 只读设定库表格读取器的对抗性用例。给了 {@code gzr.wikiDir} 时另查玩家蛊虫页：《蛊真人Mod-蛊虫》标签总览之后
 * 按设计表分类分节（八类加「其他形态」），《效用挂载》写的功倍次数与设计表和 {@link AmplifyCharge#getUses} 一致。
 */
class WikiTableTest {

    private static final String TAG_PAGE = "玩家向/1.0.0/蛊真人Mod-蛊虫.md";
    private static final String MOUNT_PAGE = "玩家向/1.0.0/蛊虫机制/效用挂载.md";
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

    @Test
    void rowsUnderAFirstColumnSpanTablesWithOtherColumns() {
        String text = """
                ## First

                | Kind | Cost |
                |---|---:|
                | boar | 3,600 |

                ## Second

                | Kind | Cooldown | Note |
                |---|---:|---|
                | ghost | 1 | |

                | Other | Cost |
                |---|---:|
                | bear | 800 |
                """;
        List<WikiTable.Row> rows = WikiTable.parse("items.md", text).rowsUnder("Kind");
        assertEquals(List.of("boar", "ghost"), rows.stream().map(row -> row.cells().getFirst()).toList());
        assertEquals("## First", rows.getFirst().section());
        assertEquals("## Second", rows.getLast().section());
        assertEquals("", rows.getLast().cell("Note"));
        assertThrows(AssertionError.class, () -> WikiTable.parse("items.md", text).rowsUnder("Gu"));
    }

    private static JsonObject loadZhCn() {
        try (InputStream stream = WikiTableTest.class.getResourceAsStream("/assets/guzhenren/lang/zh_cn.json")) {
            assertNotNull(stream, "zh_cn.json is missing from the classpath");
            return JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Test
    void theTagOverviewSplitsIntoTheCategoriesInTheTableOrder() throws IOException {
        String page = readWikiPage(TAG_PAGE);
        int start = page.indexOf("\n## 标签总览\n");
        assertTrue(start >= 0, TAG_PAGE + " has no 标签总览 section");
        List<String> headings = new ArrayList<>();
        Matcher heading = Pattern.compile("(?m)^## (.+)$").matcher(page.substring(start + 1));
        while (heading.find()) headings.add(heading.group(1).strip());
        JsonObject chinese = loadZhCn();
        List<String> expected = new ArrayList<>(List.of("标签总览"));
        for (GuCategory category : GuCategory.values()) {
            if (category.ordinal() >= GuCategory.HOPE.ordinal()) break;

            assertTrue(chinese.has(category.getTranslationKey()), () -> "lang lacks " + category.getTranslationKey());
            expected.add(chinese.get(category.getTranslationKey()).getAsString());
        }
        expected.add("其他形态");
        assertEquals(expected, headings, TAG_PAGE + " must split into the design table's categories");
    }

    @Test
    void theAmplifyChargesMatchTheChargeRule() throws IOException {
        String page = readWikiPage(MOUNT_PAGE);
        Matcher written = Pattern.compile("次数依目标频率为高 (\\d+) / 中 (\\d+) / 低 (\\d+)").matcher(page);
        assertTrue(written.find(), MOUNT_PAGE + " writes no attack charge counts");
        List<GuRaise> tiers = List.of(GuRaise.DAILY_HIGH, GuRaise.DAILY_MID, GuRaise.DAILY_LOW);
        List<Integer> table = List.of(20, 5, 1);
        for (int i = 0; i < tiers.size(); i++) {
            int uses = Integer.parseInt(written.group(i + 1));
            assertEquals(table.get(i), uses, MOUNT_PAGE + " must list the design table's charge for " + tiers.get(i));
            assertEquals(AmplifyCharge.getUses(GuAmplify.ATTACK, tiers.get(i)), uses, "charge for " + tiers.get(i));
        }
        assertFalse(written.find(), MOUNT_PAGE + " writes the attack charge counts twice");
        assertEquals(1, AmplifyCharge.getUses(GuAmplify.SHIELD, GuRaise.DAILY_MID), "a shield mark lasts one drive");
        assertEquals(1, AmplifyCharge.getUses(GuAmplify.DURATION, GuRaise.DAILY_MID), "a duration mark lasts one drive");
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
