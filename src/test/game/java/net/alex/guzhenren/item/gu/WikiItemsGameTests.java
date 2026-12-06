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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.ToLongFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.item.gu.killingmove.KillingMove;
import net.alex.guzhenren.item.gu.mortal.path.rule.AmplifyEffectGuItem;
import net.alex.guzhenren.item.gu.mortal.path.strength.HumanStrengthBehavior;
import net.alex.guzhenren.item.gu.stack.SatietySpec;
import net.alex.guzhenren.item.gu.tag.GuForm;
import net.alex.guzhenren.item.gu.tag.GuFrequency;
import net.alex.guzhenren.item.gu.tag.GuFunction;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.alex.guzhenren.item.gu.tending.TendedGuAccess;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.item.material.GuMaterialItem;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 玩家 wiki 设定库物品表与已启动物品注册的对照测试。
 * <ul>
 *   <li>每个注册物品恰属一个已记录分组；每只蛊的转数、道[Path]、功能标签、真元[Essence]消耗、饱食度规格、时长与冷却；
 *       仅当 GameTest 服务端收到 {@code -PwikiDir} 时校验，否则直接通过；{@link #run} 把解析器的
 *       {@link AssertionError} 转为 GameTest 失败。</li>
 *   <li>玩家大表按功能标签分节（攻伐至念头十二节，外加不带功能标签的「纯增益」与带“功能”列的「单族专用」），每节内按饱食度
 *       类别分表：{@link Table} 的列名即分组必须读到的字段，{@link Table#fits} 按字段把系列归入饱食度类别（一次性蛊、
 *       道痕蚀刻类、高中低频天数类、每日刷新类、无饱食度），因页面只靠数值体现类别；覆盖检查拒绝缺失或重复的蛊/转条目，
 *       机制页的“功能”列须与大表一致；汇总计数与技术时钟另有页面，单件蛊粮补 1 份是全页规则，所有蛊同值。</li>
 *   <li>单元格按页面原文比较：{@link #lines} 按 {@code <br>} 拆行，去掉行首的 {@code 标签：}；{@link #timeCell}
 *       写时长与冷却，0 为 N/A；一次性蛊的冷却是固定的 {@link MortalGuItem#ONE_SHOT_COOLDOWN_TICKS}；
 *       {@link #functionNames} 为功能标签的中文名，无功能标签写“纯增益”；{@link #pathCell} 为道名去掉末尾“道”。</li>
 *   <li>天数类三档的透支规则（可透支次数与每饿满几天扣 1 次）、每日刷新类的次数与透支写在喂养表的类别行里，由
 *       {@link #checkRanksCostsSatiety} 逐档核对。</li>
 *   <li>功倍蛊的留存表（高频目标的次数与留存秒数）由 {@link #checkAmplifyRetention} 按蛊上的公式逐格核对；杀招的核心蛊虫
 *       名单与两个倍数由 {@link #checkKillingMove} 对照标签查询与杀招定义。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WikiItemsGameTests {

    private static final String ITEMS_PAGE = "玩家向/1.0.0/蛊真人Mod-蛊虫.md";
    private static final String MECHANISM_DIR = "玩家向/1.0.0/蛊虫机制";
    private static final String MECHANISM_SUFFIX = "道蛊虫.md";
    private static final String TIME_PAGE = "开发向-guzhenren/玩家资料维护.md";
    private static final String TOTAL_PAGE = "玩家向/1.0.0/蛊真人Mod-总表.md";
    private static final String RULE_PAGE = "玩家向/1.0.0/蛊虫机制/律道蛊虫.md";
    private static final String NOT_AVAILABLE = "N/A";
    private static final List<String> RETENTION_HEADERS = List.of(
            "高频目标的 K 与留存秒数", "二转功倍", "三转功倍", "四转功倍", "五转功倍");
    private static final List<String> BRANCH_ROWS = List.of("一次性蛊", "道痕蚀刻类", "催动类");
    private static final List<Group> GROUPS = groups();
    private static Map<String, WikiTable.Row> mechanisms = Map.of();
    private static final Map<String, String> ZH_CN = loadZhCn();

    private WikiItemsGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void everyRegisteredItemHasExactlyOneDocumentedGroup(GameTestHelper helper) {
        run(helper, WikiItemsGameTests::checkItemGroups);
    }

    @GameTest(template = "empty9x9x9")
    public static void guRanksCostsSatietyAndFunctionsMatchRegistrations(GameTestHelper helper) {
        run(helper, WikiItemsGameTests::checkRanksCostsSatiety);
    }

    @GameTest(template = "empty9x9x9")
    public static void cooldownAndSelectedDurationsMatchCode(GameTestHelper helper) {
        run(helper, WikiItemsGameTests::checkCooldownsAndDurations);
    }

    @GameTest(template = "empty9x9x9")
    public static void amplifyRetentionTableMatchesTheFormula(GameTestHelper helper) {
        run(helper, WikiItemsGameTests::checkAmplifyRetention);
    }

    @GameTest(template = "empty9x9x9")
    public static void killingMoveCoreAndCostsMatchCode(GameTestHelper helper) {
        run(helper, WikiItemsGameTests::checkKillingMove);
    }

    private static void run(GameTestHelper helper, WikiCheck check) {
        String configured = System.getProperty("gzr.wikiDir");
        if (configured != null) {
            assertTrue(!configured.isBlank(), "wikiDir must not be blank");
            Path wiki = Path.of(configured).toAbsolutePath().normalize();
            assertTrue(Files.isDirectory(wiki), () -> "Wiki directory does not exist: " + wiki);
            try {
                check.run(wiki);
            } catch (AssertionError | IOException e) {
                throw new GameTestAssertException(e.getMessage());
            }
        }
        helper.succeed();
    }

    private static void checkItemGroups(Path wiki) throws IOException {
        List<String> registered = ModItems.ITEMS.getEntries().stream().map(h -> h.getId().getPath()).toList();
        WikiTable.requireCoverage(GROUPS.stream().flatMap(g -> g.ids().stream()).toList(), registered);
        WikiTable page = page(wiki, ITEMS_PAGE);
        List<String> expectedEntries = GROUPS.stream().filter(g -> g.table() != Table.MATERIAL)
                .flatMap(g -> IntStream.range(0, g.ids().size()).mapToObj(i -> entryKey(g, i))).toList();
        List<String> documentedEntries = page.guRows().stream()
                .map(r -> documentedKey(r.cell("蛊虫"), r.cell("转"))).toList();
        WikiTable.requireCoverage(documentedEntries, expectedEntries);
        Map<String, WikiTable.Row> effects = mechanisms(wiki);
        WikiTable.requireCoverage(List.copyOf(effects.keySet()), expectedEntries);
        for (WikiTable.Row row : page.guRows()) {
            WikiTable.Row effect = effects.get(documentedKey(row.cell("蛊虫"), row.cell("转")));
            assertEquals(row.cell("功能"), effect.cell("功能"), effect.location() + " function");
            String file = Path.of(effect.location().substring(0, effect.location().lastIndexOf(':')))
                    .getFileName().toString();
            assertEquals(row.cell("道") + MECHANISM_SUFFIX, file, effect.location() + " path page");
        }
        WikiTable total = page(wiki, TOTAL_PAGE);
        total.requireExactRows(Table.MATERIAL.headers, GROUPS.stream().filter(g -> g.table() == Table.MATERIAL)
                .map(Group::label).toList());
        for (Group group : GROUPS) {
            if (group.table() == Table.MATERIAL) {
                total.row(Table.MATERIAL.headers, group.label()).expect("数量", List.of((long) group.ids().size()));
            }
        }
        long gu = ModItems.ITEMS.getEntries().stream().filter(h -> h.get() instanceof MortalGuItem).count();
        long material = ModItems.ITEMS.getEntries().stream().filter(h -> h.get() instanceof GuMaterialItem).count();
        total.row("注册", "全部物品").expect("数量", List.of((long) registered.size()));
        total.row("注册", "蛊虫").expect("数量", List.of(gu));
        total.row("注册", "蛊材").expect("数量", List.of(material));
        total.row("注册", "其他（钢锭、钢块、蛊植种子、黑土耕地、元泉流体方块、纯水桶、杀招书、书册、蛊方、进度图标、服饰）")
                .expect("数量", List.of(registered.size() - gu - material));
        List<MortalGuItem> items = guItems();
        long tended = items.stream().filter(TendedGuItem.class::isInstance).count();
        long channeled = items.stream().filter(g -> g.guProperties.isChanneled()).count();
        long once = items.stream().filter(g -> g.getTags().getUse() == GuUse.ONCE).count();
        assertEquals(gu - tended, once, "the one-shot Gu are exactly the Gu that are not tended");
        List<Long> branches = List.of(once, channeled, tended - channeled);
        for (int i = 0; i < BRANCH_ROWS.size(); i++) {
            total.row("分支", BRANCH_ROWS.get(i)).expect("数量", List.of(branches.get(i)));
        }
        total.expectMatch("需照顾蛊 = 道痕蚀刻类 \\+ 催动类：(\\d+) 只", List.of(tended));
        total.expectMatch("用后消失：(\\d+) 只", List.of(once));
        for (Table table : Table.values()) {
            if (table.title != null) total.row("饱食类别", table.title).expect("数量", List.of(count(table)));
        }
    }

    private static void checkRanksCostsSatiety(Path wiki) throws IOException {
        Map<String, MortalGuItem> registered = ModItems.ITEMS.getEntries().stream()
                .filter(h -> h.get() instanceof MortalGuItem)
                .collect(Collectors.toMap(h -> h.getId().getPath(), h -> (MortalGuItem) h.get()));
        WikiTable page = page(wiki, ITEMS_PAGE);
        mechanisms = mechanisms(wiki);
        for (Group group : GROUPS) {
            Table table = group.table();
            if (table == Table.MATERIAL) continue;
            List<MortalGuItem> items = group.ids().stream().map(id -> {
                MortalGuItem item = registered.get(id);
                assertNotNull(item, () -> ITEMS_PAGE + " missing registered Gu mapping " + id);
                return item;
            }).toList();
            WikiTable.Row row = groupRow(page, group);
            row.expect("转", values(items, g -> g.getRank().ordinal()));
            assertEquals(pathCell(items), row.cell("道"), row.location() + " path");
            assertEquals(functionNames(items), Arrays.asList(row.cell("功能").split("<br>")),
                    row.location() + " function");
            if (table == Table.ONCE) {
                checkOneShot(items, row);
                continue;
            }
            assertTrue(items.stream().allMatch(TendedGuItem.class::isInstance), row.location());
            assertTrue(items.stream().allMatch(g -> g.getTags().getUse() == GuUse.CONTINUOUS), row.location());
            assertTrue(items.stream().allMatch(g -> g.guProperties.isChanneled() == (table == Table.CARVING)),
                    row.location());
            List<TendedGuItem> tended = items.stream().map(TendedGuItem.class::cast).toList();
            assertTrue(tended.stream().allMatch(table::fits), row.location() + " does not fit " + table);
            row.expect("炼化真元", values(items, MortalGuItem::getRefineCost));
            row.expect("使用真元", values(items, WikiItemsGameTests::useEssence));
            List<SatietySpec> specs = tended.stream().map(g -> g.getGuProperties().getSatiety()).toList();
            switch (table) {
                case CARVING -> {
                    assertTrue(items.stream().allMatch(g -> g.getTags().getForm() == GuForm.MARKS), row.location());
                    row.expect("每轮份数", collapse(specs.stream().map(s -> (long) s.sharesPerRound()).toList()));
                    row.expect("满条份数", collapse(specs.stream().map(s -> (long) s.cap()).toList()));
                    WikiTable.Row rule = page.row("饱食类别", table.title);
                    String stop = "剩 " + specs.getFirst().stopAt() + " 份即停灌";
                    assertTrue(rule.cell("耗尽之后").contains(stop), rule.location() + " missing " + stop);
                    HumanStrengthBehavior human = items.getFirst().getBehavior(HumanStrengthBehavior.class);
                    if (human != null) {
                        String cap = "最高叠加 " + human.kind().getMaxLayers() + " 层";
                        assertTrue(Arrays.asList(mechanisms.get(entryKey(group, 0)).cell("效果").split("<br>"))
                                        .contains(cap),
                                row.location() + " layer cap");
                    }
                }
                case HIGH, MID, LOW -> {
                    row.expect("维持天数", collapse(specs.stream().map(s -> (long) s.cap()).toList()));
                    row.expect("每日最多次数", collapse(specs.stream().map(s -> (long) s.usesPerShare()).toList()));
                    row.expect("最多透支次数", collapse(specs.stream().map(s -> (long) s.overdraft()).toList()));
                    SatietySpec spec = specs.getFirst();
                    WikiTable.Row rule = page.row("饱食类别", table.title);
                    requireRuleText(rule, "日常变化", "当天可用 " + spec.usesPerShare() + " 次");
                    requireRuleText(rule, "耗尽之后", "可透支 " + spec.overdraft() + " 次");
                    requireRuleText(rule, "耗尽之后", "每饿满 " + spec.hungryDaysPerOverdraft() + " 天扣 1 次透支");
                }
                case DAILY -> {
                    row.expect("每日最多次数", collapse(specs.stream().map(s -> (long) s.usesPerShare()).toList()));
                    row.expect("最多透支次数", collapse(specs.stream().map(s -> (long) s.overdraft()).toList()));
                    SatietySpec spec = specs.getFirst();
                    WikiTable.Row rule = page.row("饱食类别", table.title);
                    requireRuleText(rule, "日常变化", "每天换日回满");
                    requireRuleText(rule, "日常变化", "当天可用 " + spec.usesPerShare() + " 次");
                    requireRuleText(rule, "耗尽之后", "可透支 " + spec.overdraft() + " 次");
                }
                case PLAIN -> assertTrue(specs.stream().noneMatch(SatietySpec::isTracked), row.location());
                default -> throw new AssertionError("Unchecked table " + table);
            }
        }
        page.expectMatch("一件蛊粮固定补 \\*\\*(\\d+)\\*\\* 份蛊虫饱食度", List.of(1L));
        List<Long> stacks = values(List.copyOf(registered.values()), g -> new ItemStack(g).getMaxStackSize());
        assertEquals(List.of(1L), stacks, "Gu stack limits");
        page.expectMatch("所有蛊虫堆叠上限 (\\d+)", stacks);
        // Every Gu poured by the round is a carving Gu; the page names the category once above the channeling rules.
        String line = "灌注的蛊都属：" + Table.CARVING.title;
        assertTrue(Files.readString(wiki.resolve(ITEMS_PAGE)).lines().anyMatch(line::equals),
                ITEMS_PAGE + " missing line " + line);
    }

    private static void checkOneShot(List<MortalGuItem> items, WikiTable.Row row) {
        assertTrue(items.stream().noneMatch(TendedGuItem.class::isInstance), row.location());
        assertTrue(items.stream().allMatch(g -> g.getTags().getUse() == GuUse.ONCE), row.location());
        assertTrue(items.stream().noneMatch(g -> g.guProperties.getSatiety().isTracked()), row.location());
        assertEquals(List.of(0L), values(items, MortalGuItem::getRefineCost), row.location() + " refine cost");
        assertEquals(List.of(0L), values(items, g -> g.guProperties.getEssenceCost()), row.location() + " use cost");
    }

    private static void requireRuleText(WikiTable.Row rule, String column, String text) {
        assertTrue(rule.cell(column).contains(text), rule.location() + " [" + column + "] lacks " + text);
    }

    private static String entryKey(Group group, int index) {
        String[] names = group.label().split("<br>");
        String name = names.length == group.ids().size() ? names[index] : group.label();
        int rank = gu(group.ids().get(index)).getRank().ordinal();
        return documentedKey(name, String.valueOf("一二三四五".charAt(rank - 1)));
    }

    private static String documentedKey(String name, String rank) {
        return (name.endsWith("蛊") ? name.substring(0, name.length() - 1) : name) + "/" + rank;
    }

    // Rebuild a series' value lists from its documented per-rank rows; no values come from registrations.
    private static WikiTable.Row groupRow(WikiTable page, Group group) {
        List<WikiTable.Row> entries = page.guRows();
        List<WikiTable.Row> selected = IntStream.range(0, group.ids().size()).mapToObj(i -> {
            String key = entryKey(group, i);
            List<WikiTable.Row> found = entries.stream()
                    .filter(r -> documentedKey(r.cell("蛊虫"), r.cell("转")).equals(key)).toList();
            assertEquals(1, found.size(), ITEMS_PAGE + " missing or duplicate entry " + key);
            return found.getFirst();
        }).toList();
        List<String> headers = new ArrayList<>(group.table().headers);
        List<String> cells = headers.stream().map(field -> field.equals("蛊虫") ? group.label()
                : String.join("<br>", collapse(selected.stream().map(r -> r.cell(field)).toList()))).toList();
        WikiTable.Row first = selected.getFirst();
        return new WikiTable.Row(first.location(), first.headerLocation(), first.section(), headers, cells);
    }

    // A drive pays the properties' cost, which is also its essence gate; a carving Gu pays by the round.
    private static long useEssence(MortalGuItem gu) {
        if (gu.guProperties.isChanneled()) return gu.guProperties.getEssenceCost();
        return TendedGuAccess.useThreshold((TendedGuItem) gu, new ItemStack(gu));
    }

    private static List<String> lines(String cell) {
        return Arrays.stream(cell.split("<br>")).map(line -> line.substring(line.indexOf('：') + 1).trim()).toList();
    }

    private static void checkCooldownsAndDurations(Path wiki) throws IOException {
        WikiTable page = page(wiki, ITEMS_PAGE);
        mechanisms = mechanisms(wiki);
        for (Group group : GROUPS) {
            if (group.table() == Table.MATERIAL) continue;
            WikiTable.Row row = groupRow(page, group);
            if (group.table().headers.contains("冷却")) {
                assertEquals(collapse(group.ids().stream().map(id -> timeCell(cooldownTicks(gu(id)))).toList()),
                        lines(row.cell("冷却")), row.location() + " cooldown");
            }
            if (group.table().headers.contains("时长")) {
                assertEquals(collapse(group.ids().stream().map(id -> timeCell(durationTicks(gu(id)))).toList()),
                        lines(row.cell("时长")), row.location() + " duration");
            }
        }
        WikiTable time = page(wiki, TIME_PAGE);
        time.expectMatch("`HALF_SECOND (\\d+) · SECOND (\\d+) · HALF_MINUTE (\\d+)"
                        + " · MINUTE (\\d+) · DAY (\\d+) · HALF_DAY (\\d+)`",
                List.of((long) Ticks.HALF_SECOND, (long) Ticks.SECOND, (long) Ticks.HALF_MINUTE,
                        (long) Ticks.MINUTE, (long) Ticks.DAY, (long) Ticks.HALF_DAY));
        time.row("什么", "花豕 / 蛮力天牛").expectValue("duration seconds",
                time.row("什么", "花豕 / 蛮力天牛").cell("时长").split("；")[0].replace("s", ""),
                List.of((long) durationTicks(gu("flower_boar_gu_1")) / Ticks.SECOND,
                        (long) durationTicks(gu("brute_force_longhorn_beetle_gu_1")) / Ticks.SECOND));
    }

    // Every high-frequency target keeps K uses and K seconds, 10 + 5 × (amplifier rank − target rank); a target above
    // the amplifier's rank cannot be picked and its cell is N/A.
    private static void checkAmplifyRetention(Path wiki) throws IOException {
        WikiTable page = page(wiki, RULE_PAGE);
        List<MortalGuItem> targets = guItems().stream()
                .filter(g -> g.getTags().getFrequency() == GuFrequency.HIGH).toList();
        List<String> labels = targets.stream().map(g -> zhName(g.getDescriptionId())).toList();
        page.requireExactRows(RETENTION_HEADERS, labels);
        for (int i = 0; i < targets.size(); i++) {
            MortalGuItem target = targets.get(i);
            WikiTable.Row row = page.row(RETENTION_HEADERS, labels.get(i));
            for (int rank = 2; rank <= 5; rank++) {
                AmplifyEffectGuItem amplifier = (AmplifyEffectGuItem) gu("amplify_effect_gu_" + rank);
                String cell = row.cell("二三四五".charAt(rank - 2) + "转功倍");
                if (target.getRank().ordinal() > rank) {
                    assertEquals(NOT_AVAILABLE, cell, row.location() + " beyond the amplifier's rank");
                    continue;
                }
                assertEquals(String.valueOf(amplifier.getUses(target)), cell, row.location() + " uses");
                assertEquals(String.valueOf(amplifier.getRetentionSeconds(target)), cell,
                        row.location() + " retention seconds");
            }
        }
    }

    // The page names the core Gu and the two prices the book shows; the core set is whatever the tag query matches.
    private static void checkKillingMove(Path wiki) throws IOException {
        KillingMove move = KillingMove.LITTLE_LIGHT_AMPLIFY;
        WikiTable page = page(wiki, ITEMS_PAGE);
        List<MortalGuItem> cores = guItems().stream().filter(move::isCore).toList();
        String names = cores.stream().map(g -> zhName(g.getDescriptionId()))
                .map(name -> name.substring(name.indexOf('转') + 1)).collect(Collectors.joining("、"));
        String sentence = "（现为" + names + "）";
        assertTrue(Files.readString(wiki.resolve(ITEMS_PAGE)).contains(sentence), ITEMS_PAGE + " missing " + sentence);
        page.expectMatch("核心蛊虫的主数值 ×(\\d+)", List.of((long) move.getValueFactor()));
        page.expectMatch("核心蛊虫的真元 ×(\\d+)（月光 (\\d+)，月芒 (\\d+)）", List.of((long) move.getEssenceFactor(),
                (long) move.getEssenceFactor() * gu("moonlight_gu_1").getGuProperties().getEssenceCost(),
                (long) move.getEssenceFactor() * gu("moonglow_gu_2").getGuProperties().getEssenceCost()));
        page.expectMatch("五转功倍蛊配月光蛊得 ×(\\d+)",
                List.of((long) move.getValueFactor() * ((AmplifyEffectGuItem) gu("amplify_effect_gu_5")).getFactor()));
    }

    private static Map<String, WikiTable.Row> mechanisms(Path wiki) throws IOException {
        Map<String, WikiTable.Row> rows = new java.util.LinkedHashMap<>();
        try (var files = Files.list(wiki.resolve(MECHANISM_DIR))) {
            for (Path file : files.filter(f -> f.getFileName().toString().endsWith(MECHANISM_SUFFIX)).sorted().toList()) {
                for (WikiTable.Row row : WikiTable.parse(file.toString(), Files.readString(file)).guRows()) {
                    String key = documentedKey(row.cell("蛊虫"), row.cell("转"));
                    assertTrue(rows.put(key, row) == null, row.location() + " duplicate mechanism row " + key);
                }
            }
        }
        return rows;
    }

    private static WikiTable page(Path wiki, String relative) throws IOException {
        Path path = wiki.resolve(relative);
        assertTrue(Files.isRegularFile(path), () -> "Missing mapped wiki page: " + path);
        return WikiTable.parse(path.toString(), Files.readString(path));
    }

    // 每只蛊只有一个物品冷却，读宿主自己的钩子，与点击时施加的一致。
    private static int cooldownTicks(MortalGuItem gu) { return GuHostHooks.getCooldownTicks(gu); }

    private static int durationTicks(MortalGuItem gu) { return gu.guProperties.getDurationTicks(); }

    /** 0 写 N/A；整游戏日写游戏日，不足两分钟的整分钟与零头写秒（如月刃类蛊的 2 tick 冷却写 0.1 秒），其余整分钟写分钟。 */
    private static String timeCell(int ticks) {
        if (ticks == 0) return "N/A";
        if (ticks % Ticks.DAY == 0) return ticks / Ticks.DAY + " 游戏日";
        if (ticks >= 2 * Ticks.MINUTE && ticks % Ticks.MINUTE == 0) return ticks / Ticks.MINUTE + " 分钟";
        return seconds(ticks) + " 秒";
    }

    /** 整秒写整数，否则保留小数。 */
    private static String seconds(int ticks) {
        if (ticks % Ticks.SECOND == 0) return String.valueOf(ticks / Ticks.SECOND);
        return new java.math.BigDecimal(ticks).divide(new java.math.BigDecimal(Ticks.SECOND),
                java.math.MathContext.DECIMAL64).stripTrailingZeros().toPlainString();
    }

    private static List<String> functionNames(List<MortalGuItem> items) {
        return collapse(items.stream().map(g -> {
            GuFunction function = g.getTags().getFunction();
            return function == null ? WikiTable.PURE_BUFF : zhName(function.getTranslationKey());
        }).toList());
    }

    private static String pathCell(List<MortalGuItem> items) {
        List<String> names = items.stream().map(g -> zhName(g.guProperties.getPath().getTranslationKey()))
                .map(name -> name.endsWith("道") ? name.substring(0, name.length() - 1) : name).toList();
        return String.join(" / ", names.stream().distinct().count() == 1 ? names.subList(0, 1) : names);
    }

    private static String zhName(String key) {
        return assertNotNull(ZH_CN.get(key), () -> "zh_cn lacks " + key);
    }

    private static Map<String, String> loadZhCn() {
        try (InputStream stream = WikiItemsGameTests.class.getResourceAsStream("/assets/guzhenren/lang/zh_cn.json")) {
            JsonObject json = JsonParser.parseReader(new InputStreamReader(
                    Objects.requireNonNull(stream, "zh_cn.json"), StandardCharsets.UTF_8)).getAsJsonObject();
            Map<String, String> names = new HashMap<>();
            json.entrySet().forEach(entry -> names.put(entry.getKey(), entry.getValue().getAsString()));
            return names;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<MortalGuItem> guItems() {
        return ModItems.ITEMS.getEntries().stream().map(DeferredHolder::get).filter(MortalGuItem.class::isInstance)
                .map(MortalGuItem.class::cast).toList();
    }

    private static MortalGuItem gu(String id) {
        return (MortalGuItem) ModItems.ITEMS.getEntries().stream().filter(h -> h.getId().getPath().equals(id))
                .findFirst().orElseThrow().get();
    }

    private static List<Long> values(List<MortalGuItem> items, ToLongFunction<MortalGuItem> getter) {
        return collapse(items.stream().mapToLong(getter).boxed().toList());
    }

    // A multi-rank cell writes one value when every rank shares it, else one line per rank.
    private static <T> List<T> collapse(List<T> values) {
        return values.stream().distinct().count() == 1 ? List.of(values.getFirst()) : List.copyOf(values);
    }

    private static long count(Table table) {
        return GROUPS.stream().filter(g -> g.table() == table).mapToLong(g -> g.ids().size()).sum();
    }

    private static String ladder(String prefix, int first, int last) {
        return IntStream.rangeClosed(first, last).mapToObj(i -> prefix + i).collect(Collectors.joining(" "));
    }

    private static Group group(Table table, String label, String ids) {
        return new Group(table, label, Arrays.asList(ids.split(" ")));
    }

    private static List<Group> groups() {
        return List.of(
                group(Table.ONCE, "希望蛊", "hope_gu"),
                group(Table.ONCE, "生机叶蛊", "vitality_leaf_gu_1"),
                group(Table.ONCE, "寿蛊<br>十年寿蛊<br>百年寿蛊<br>千年寿蛊",
                        "lifespan_gu tens_lifespan_gu hundreds_lifespan_gu thousands_lifespan_gu"),
                group(Table.ONCE, "青铜舍利蛊<br>赤铁舍利蛊<br>白银舍利蛊<br>黄金舍利蛊<br>紫晶舍利蛊",
                        "copper_relics_gu steel_relics_gu silver_relics_gu gold_relics_gu crystal_relics_gu"),
                group(Table.ONCE, "胆识蛊", "guts_gu_1"),
                group(Table.ONCE, "第二空窍蛊", ladder("second_aperture_gu_", 1, 5)),
                group(Table.ONCE, "石窍蛊", ladder("stone_aperture_gu_", 3, 5)),
                group(Table.ONCE, "随意蛊", ladder("casual_gu_", 1, 2)),
                group(Table.ONCE, "恶念蛊", ladder("malicious_thought_gu_", 2, 5)),
                group(Table.ONCE, "两更蛊<br>三更蛊", "second_watch_gu_4 third_watch_gu_5"),
                group(Table.CARVING, "白豕蛊", "white_boar_gu_1"),
                group(Table.CARVING, "黑豕蛊", "black_boar_gu_1"),
                group(Table.CARVING, "熊力蛊", "bear_strength_gu_1"),
                group(Table.CARVING, "虎力蛊", "tiger_strength_gu_2"),
                group(Table.CARVING, "石龟负力蛊", "stone_turtle_strength_gu_3"),
                group(Table.CARVING, "驰马骏力蛊", "galloping_horse_strength_gu_3"),
                group(Table.CARVING, "青牛劳力蛊", "green_bull_labor_gu_3"),
                group(Table.CARVING, "棕熊本力蛊", "brown_bear_innate_strength_gu_3"),
                group(Table.CARVING, "斤力蛊", "jin_strength_gu_1"),
                group(Table.CARVING, "十斤力蛊", "tens_jin_strength_gu_2"),
                group(Table.CARVING, "钧力蛊", "jun_strength_gu_3"),
                group(Table.CARVING, "十钧力蛊", "tens_jun_strength_gu_4"),
                group(Table.CARVING, "百钧之力蛊", "hundreds_jun_strength_gu_5"),
                group(Table.CARVING, "铜皮蛊", ladder("bronze_skin_gu_", 1, 3)),
                group(Table.CARVING, "古铜皮蛊", "ancient_bronze_skin_gu_4"),
                group(Table.CARVING, "铁皮蛊", ladder("iron_skin_gu_", 1, 3)),
                group(Table.CARVING, "精铁皮蛊", "essence_iron_skin_gu_4"),
                group(Table.CARVING, "钢筋蛊", ladder("steel_tendon_gu_", 3, 4)),
                group(Table.CARVING, "铁骨蛊", ladder("iron_bone_gu_", 3, 4)),
                group(Table.MID, "花豕", "flower_boar_gu_1"),
                group(Table.MID, "蛮力天牛", "brute_force_longhorn_beetle_gu_1"),
                group(Table.MID, "横冲<br>直撞", "horizontal_crash_gu_3 vertical_crash_gu_3"),
                group(Table.MID, "横冲直撞", ladder("charging_crash_gu_", 4, 5)),
                group(Table.MID, "自力更生", ladder("self_reliance_gu_", 2, 4)),
                group(Table.MID, "苦力蛊", "hardship_strength_gu_4"),
                group(Table.MID, "全力以赴", ladder("all_out_effort_gu_", 3, 5)),
                group(Table.MID, "蓄力蛊", "store_strength_gu_3"),
                group(Table.MID, "惯力蛊", "habitual_strength_gu_4"),
                group(Table.MID, "大力蛊", "big_strength_gu_2"),
                group(Table.MID, "天蓬蛊", "heavenly_mugwort_gu_3"),
                group(Table.MID, "力气蛊", "strength_qi_gu_3"),
                group(Table.MID, "玉皮蛊", "jade_skin_gu_1"),
                group(Table.MID, "白玉蛊", "white_jade_gu_2"),
                group(Table.MID, "功倍蛊", ladder("amplify_effect_gu_", 2, 5)),
                group(Table.HIGH, "月光蛊<br>月芒蛊", "moonlight_gu_1 moonglow_gu_2"),
                group(Table.HIGH, "血月蛊", "blood_moon_gu_3"),
                group(Table.MID, "小光蛊", "little_light_gu_1"),
                group(Table.MID, "酒虫<br>四味酒虫<br>七香酒虫<br>九眼酒虫",
                        "liquor_worm_1 four_flavors_liquor_worm_2 seven_fragrances_liquor_worm_3 nine_eyes_liquor_worm_4"),
                group(Table.LOW, "游僵蛊<br>毛僵蛊<br>跳僵蛊", "roaming_zombie_gu_2 hairy_zombie_gu_3 hopping_zombie_gu_4"),
                group(Table.LOW, "天魔尸蛊<br>梦魇尸蛊<br>修罗尸蛊<br>地魁尸蛊<br>病瘟尸蛊<br>血鬼尸蛊", "heavenly_demon_zombie_gu_5 "
                        + "nightmare_zombie_gu_5 asura_zombie_gu_5 earth_chief_zombie_gu_5 plague_zombie_gu_5 blood_wight_gu_5"),
                group(Table.DAILY, "人如故", "man_as_before_gu_5"),
                group(Table.DAILY, "山如故", "mountain_as_before_gu_5"),
                group(Table.DAILY, "江如故", "river_as_before_gu_5"),
                group(Table.PLAIN, "元老蛊", ladder("primeval_elder_gu_", 1, 5)),
                group(Table.PLAIN, "天元宝莲<br>天元宝君莲<br>天元宝王莲", "heavenly_essence_treasure_lotus_gu_3 "
                        + "heavenly_essence_treasure_monarch_lotus_gu_4 heavenly_essence_treasure_king_lotus_gu_5"),
                group(Table.PLAIN, "九叶生机草", "nine_leaf_vitality_grass_3"),
                group(Table.MATERIAL, "元石", "primeval_stone"),
                group(Table.MATERIAL, "酒", "liquor sour_liquor sweet_liquor bitter_liquor spicy_liquor"),
                group(Table.MATERIAL, "人窍", ladder("human_aperture_", 1, 5)),
                group(Table.MATERIAL, "草木蛊材", "intimate_grass_bundle blue_degree_grass_bundle moon_orchid_petals"),
                group(Table.MATERIAL, "蛊植种子", "intimate_grass_seeds blue_degree_grass_seeds"),
                group(Table.MATERIAL, "土道蛊材", "rotten_frozen_mud jade rough_jade jadeite rough_jadeite"),
                group(Table.MATERIAL, "血道蛊材", "blood_bottle"),
                group(Table.MATERIAL, "金属", "steel_ingot steel_block"),
                group(Table.MATERIAL, "耕地", "black_soil_farmland"),
                group(Table.MATERIAL, "元泉", "spirit_spring"),
                group(Table.MATERIAL, "纯水", "pure_water_bucket"),
                group(Table.MATERIAL, "杀招", "mortal_killing_move_little_light_amplify"),
                group(Table.MATERIAL, "书册", "gu_atlas_hope " + ladder("human_ancestor_legend_", 1, 38)),
                group(Table.MATERIAL, "蛊方", "gu_recipe"),
                group(Table.MATERIAL, "进度图标", "advancement_icon"),
                group(Table.MATERIAL, "服饰",
                        "school_uniform_chestplate school_uniform_leggings school_uniform_boots duanda dachang"));
    }

    /** 一张 wiki 表：饱食度类别标题词（没有则为 {@code null}）及其确切列名。 */
    private enum Table {
        ONCE(null, "蛊虫", "转", "道", "功能", "时长", "冷却"),
        CARVING("道痕蚀刻类", "蛊虫", "转", "道", "功能", "炼化真元", "使用真元", "满条份数", "每轮份数", "冷却"),
        HIGH("高频天数类", "蛊虫", "转", "道", "功能", "炼化真元", "使用真元", "维持天数", "每日最多次数", "最多透支次数",
                "时长", "冷却"),
        MID("中频天数类", "蛊虫", "转", "道", "功能", "炼化真元", "使用真元", "维持天数", "每日最多次数", "最多透支次数",
                "时长", "冷却"),
        LOW("低频天数类", "蛊虫", "转", "道", "功能", "炼化真元", "使用真元", "维持天数", "每日最多次数", "最多透支次数",
                "时长", "冷却"),
        DAILY("每日刷新类", "蛊虫", "转", "道", "功能", "炼化真元", "使用真元", "每日最多次数", "最多透支次数", "冷却"),
        PLAIN("无饱食度", "蛊虫", "转", "道", "功能", "炼化真元", "使用真元", "冷却"),
        MATERIAL(null, "分组", "数量", "内容");

        private final String title;
        private final List<String> headers;

        Table(String title, String... headers) {
            this.title = title;
            this.headers = List.of(headers);
        }

        // The categories as ModItems builds them: a days Gu holds r(r+3)/2 days, then 40 uses and 5 overdraft that
        // run out 1 day apart (high), 10 and 3 per 2 days (mid) or 5 and 2 per 3 days (low); a carving Gu holds half
        // a round, 2r + 2 shares, pours 200 × 8^(r−1) essence a share and stops at 2 shares; a daily Gu has 1 share,
        // 5 uses and 2 overdraft with no frequency.
        boolean fits(TendedGuItem gu) {
            int r = gu.getRank().ordinal();
            SatietySpec spec = gu.getGuProperties().getSatiety();
            GuFrequency frequency = gu.getTags().getFrequency();
            return switch (this) {
                case CARVING -> spec.kind() == SatietySpec.Kind.CARVING && spec.cap() == 2 * r + 2
                        && spec.sharesPerRound() == 2 * spec.cap() && spec.stopAt() == 2
                        && spec.essencePerShare() == 200 << (3 * (r - 1)) && frequency == null;
                case HIGH -> days(spec, r, 40, 5, 1) && frequency == GuFrequency.HIGH;
                case MID -> days(spec, r, 10, 3, 2) && frequency == GuFrequency.MID;
                case LOW -> days(spec, r, 5, 2, 3) && frequency == GuFrequency.LOW;
                case DAILY -> spec.kind() == SatietySpec.Kind.DAILY && spec.cap() == 1 && spec.usesPerShare() == 5
                        && spec.overdraft() == 2 && frequency == null;
                case PLAIN -> spec.kind() == SatietySpec.Kind.NONE && frequency == null;
                case ONCE, MATERIAL -> false;
            };
        }

        private static boolean days(SatietySpec spec, int r, int uses, int overdraft, int hungryDays) {
            return spec.kind() == SatietySpec.Kind.DAYS && spec.cap() == r * (r + 3) / 2 && spec.usesPerShare() == uses
                    && spec.overdraft() == overdraft && spec.hungryDaysPerOverdraft() == hungryDays;
        }
    }

    private record Group(Table table, String label, List<String> ids) {}

    @FunctionalInterface
    private interface WikiCheck {

        void run(Path wiki) throws IOException;
    }
}
