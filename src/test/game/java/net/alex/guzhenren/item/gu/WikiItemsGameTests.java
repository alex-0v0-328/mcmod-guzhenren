package net.alex.guzhenren.item.gu;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gu.engine.cast.CastFlow;
import net.alex.guzhenren.item.gu.form.EffectNumbers;
import net.alex.guzhenren.item.gu.form.carving.HumanStrengthCarving;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.stack.AmplifyCharge;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuCategory;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuUse;
import net.alex.guzhenren.item.gu.tag.MortalRank;
import net.alex.guzhenren.item.material.GuMaterialItem;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.registries.DeferredHolder;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 玩家 wiki 蛊虫三页、总表与已启动物品注册的对照测试；仅当 GameTest 服务端收到 {@code -PwikiDir} 时校验，否则直接
 * 通过；{@link #run} 把解析器的 {@link AssertionError} 转为 GameTest 失败。
 * <ul>
 *   <li>《蛊真人Mod-蛊虫》标签总览：每只已注册凡蛊恰占标签表一行（蛊名前的「三转」「四至五转」按转数展开），该行各格
 *       写出的 {@code #标签} 恰为 {@code GuTagSet#getTagPaths}，食物格非空当且仅当养蛊要喂；所在节为分类名，六种专属形态
 *       同在「其他形态」；养蛊各段的天数、次数、透支、罚期与真元公式对 {@link GuRaise}。</li>
 *   <li>《单蛊数据》：每只蛊一行，表上方的 {@code #type/…} 行是它的下属形态标签；冷却取下属形态的冷却（不记冷却的行与
 *       一次性蛊写「—」），真元为催动价（道痕蚀刻类为一轮真元；一格写几个数时取最后一个，即九叶生机草的催生价），时长取
 *       形态具名数值 {@code duration_ticks}（可带「每层」「窗口」前缀，没有该数值的格不写时长）；人力蛊写自己的层数上限，
 *       功倍蛊以自己的倍率开头。</li>
 *   <li>《效用挂载》：功倍倍数与增幅伤害的次数对 {@link AmplifyCharge}，增幅护盾与时长都只管下一次。</li>
 *   <li>总表：每个注册物品恰属一个已记录分组，物品、分支与各养蛊的数量逐行核对。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WikiItemsGameTests {

    private static final String TAG_PAGE = "玩家向/1.0.0/蛊真人Mod-蛊虫.md";
    private static final String MOUNT_PAGE = "玩家向/1.0.0/蛊虫机制/效用挂载.md";
    private static final String DATA_PAGE = "玩家向/1.0.0/蛊虫机制/单蛊数据.md";
    private static final String TIME_PAGE = "开发向-guzhenren/玩家资料维护.md";
    private static final String TOTAL_PAGE = "玩家向/1.0.0/蛊真人Mod-总表.md";
    private static final String DURATION = "duration_ticks";
    private static final String RANKS = "一二三四五";
    private static final String OTHER_FORMS = "其他形态";
    private static final List<String> TAG_HEADERS = List.of("蛊虫", "流派", "分类", "用蛊", "养蛊", "食物", "作用对象",
            "特殊标记");
    private static final List<String> MATERIAL_HEADERS = List.of("分组", "数量", "内容");
    private static final List<String> RAISE_HEADERS = List.of("养蛊", "数量");
    private static final List<String> BRANCH_ROWS = List.of("一次性蛊", "道痕蚀刻类", "催动类");
    private static final Set<GuCategory> EXCLUSIVE_FORMS = EnumSet.range(GuCategory.HOPE, GuCategory.STONE_APERTURE);
    private static final Pattern RANKED_GU = Pattern.compile("([一二三四五])(?:至([一二三四五]))?转 (.+)");
    private static final Pattern TAG = Pattern.compile("`#([a-z_/]+)`");
    private static final Pattern TYPE_LINE = Pattern.compile("`#(type/[a-z_/]+)` ：.*");
    private static final Pattern TIME = Pattern.compile("([0-9]+(?:\\.[0-9]+)?) (秒|分钟|游戏日)");
    private static final Pattern NUMBER = Pattern.compile("[0-9][0-9,]*");
    private static final List<Group> MATERIALS = materials();
    private static final Map<String, String> ZH_CN = loadZhCn();

    private WikiItemsGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void everyRegisteredItemHasExactlyOneDocumentedGroup(GameTestHelper helper) {
        run(helper, WikiItemsGameTests::checkItemGroups);
    }

    @GameTest(template = "empty9x9x9")
    public static void guTagsAndRaisingRulesMatchRegistrations(GameTestHelper helper) {
        run(helper, WikiItemsGameTests::checkTagsAndRaising);
    }

    @GameTest(template = "empty9x9x9")
    public static void cooldownEssenceAndDurationMatchCode(GameTestHelper helper) {
        run(helper, WikiItemsGameTests::checkData);
    }

    @GameTest(template = "empty9x9x9")
    public static void amplifyFactorsAndChargesMatchTheCharges(GameTestHelper helper) {
        run(helper, WikiItemsGameTests::checkAmplifyCharges);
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
        List<String> grouped = new ArrayList<>(MATERIALS.stream().flatMap(g -> g.ids().stream()).toList());
        ModItems.ITEMS.getEntries().stream().filter(h -> h.get() instanceof GuRow.Holder)
                .forEach(h -> grouped.add(h.getId().getPath()));
        WikiTable.requireCoverage(grouped, registered);
        WikiTable total = page(wiki, TOTAL_PAGE);
        total.requireExactRows(MATERIAL_HEADERS, MATERIALS.stream().map(Group::label).toList());
        for (Group group : MATERIALS) {
            total.row(MATERIAL_HEADERS, group.label()).expect("数量", List.of((long) group.ids().size()));
        }
        List<GuRow> rows = List.copyOf(registeredGu().values());
        long gu = rows.size();
        long material = ModItems.ITEMS.getEntries().stream().filter(h -> h.get() instanceof GuMaterialItem).count();
        total.row("注册", "全部物品").expect("数量", List.of((long) registered.size()));
        total.row("注册", "蛊虫").expect("数量", List.of(gu));
        total.row("注册", "蛊材").expect("数量", List.of(material));
        total.row("注册", "其他（钢锭、钢块、蛊植种子、黑土耕地、元泉流体方块、纯水桶、书册、蛊方、进度图标、服饰）")
                .expect("数量", List.of(registered.size() - gu - material));
        long once = rows.stream().filter(r -> r.getRaise() == GuRaise.SINGLE_USE).count();
        long channeled = rows.stream().filter(r -> r.has(GuUse.INFUSE)).count();
        long tended = gu - once;
        assertEquals(once, rows.stream().filter(r -> r.has(GuUse.CONSUMABLE)).count(),
                "the one-shot Gu are exactly the consumable Gu");
        List<Long> branches = List.of(once, channeled, tended - channeled);
        for (int i = 0; i < BRANCH_ROWS.size(); i++) {
            total.row("分支", BRANCH_ROWS.get(i)).expect("数量", List.of(branches.get(i)));
        }
        total.expectMatch("需照顾蛊 = 道痕蚀刻类 \\+ 催动类：(\\d+) 只", List.of(tended));
        total.expectMatch("用后消失：(\\d+) 只", List.of(once));
        total.requireExactRows(RAISE_HEADERS, Arrays.stream(GuRaise.values())
                .map(raise -> zhName(raise.getTranslationKey())).toList());
        for (GuRaise raise : GuRaise.values()) {
            long count = rows.stream().filter(r -> r.getRaise() == raise).count();
            total.row(RAISE_HEADERS, zhName(raise.getTranslationKey())).expect("数量", List.of(count));
        }
    }

    private static void checkTagsAndRaising(Path wiki) throws IOException {
        WikiTable page = page(wiki, TAG_PAGE);
        Map<String, GuRow> registered = registeredGu();
        List<String> documented = new ArrayList<>();
        for (WikiTable.Row row : page.rows(TAG_HEADERS)) {
            for (String key : keys(row)) {
                documented.add(key);
                GuRow gu = assertNotNull(registered.get(key), () -> row.location() + " lists an unregistered Gu " + key);
                Set<String> written = new TreeSet<>();
                for (String column : TAG_HEADERS.subList(1, TAG_HEADERS.size())) {
                    TAG.matcher(row.cell(column)).results().forEach(tag -> written.add(tag.group(1)));
                }
                assertEquals(new TreeSet<>(gu.getTags().getTagPaths()), written, row.location() + " tags of " + key);
                assertEquals(gu.getFood() != null, !row.cell("食物").isEmpty(), row.location() + " food of " + key);
                GuCategory category = gu.getType().getCategory();
                String section = EXCLUSIVE_FORMS.contains(category) ? OTHER_FORMS : zhName(category.getTranslationKey());
                assertEquals("## " + section, row.section(), row.location() + " section of " + key);
            }
        }
        WikiTable.requireCoverage(documented, List.copyOf(registered.keySet()));
        checkRaising(page, List.copyOf(registered.values()));
        List<Long> stacks = ModItems.ITEMS.getEntries().stream().map(DeferredHolder::get)
                .filter(item -> item instanceof GuRow.Holder).map(item -> (long) new ItemStack(item).getMaxStackSize())
                .distinct().toList();
        assertEquals(List.of(1L), stacks, "Gu stack limits");
        page.expectMatch("所有蛊虫堆叠上限 (\\d+)", stacks);
    }

    // The raising paragraphs write each rule once for all ranks; a formula's base and growth are read off ranks one
    // and two, and every registered Gu then has to follow the refining formula.
    private static void checkRaising(WikiTable page, List<GuRow> rows) {
        List<GuRaise> daily = List.of(GuRaise.DAILY_HIGH, GuRaise.DAILY_MID, GuRaise.DAILY_LOW);
        List<Long> days = Arrays.stream(Rank.getSettable()).map(r -> (long) GuRaise.DAILY_HIGH.getSatietyCap(r)).toList();
        for (GuRaise raise : daily) {
            assertEquals(days, Arrays.stream(Rank.getSettable()).map(r -> (long) raise.getSatietyCap(r)).toList(),
                    raise + " keeps the same days as the other daily tiers");
        }
        List<Long> tiers = new ArrayList<>(days);
        daily.forEach(raise -> tiers.add((long) raise.getUsesPerDay()));
        daily.forEach(raise -> tiers.add((long) raise.getOverdraft()));
        page.expectMatch("天数 = (\\d+) / (\\d+) / (\\d+) / (\\d+) / (\\d+)，每日最高 (\\d+) / (\\d+) / (\\d+) 次使用，"
                + "最多透支 (\\d+) / (\\d+) / (\\d+) 次", tiers);
        page.expectMatch("每饿满 (\\d+) / (\\d+) / (\\d+) 天扣 1 次透支",
                daily.stream().map(raise -> (long) raise.getHungryDaysPerOverdraft()).toList());
        List<Long> dailyEssence = new ArrayList<>(daily.stream().map(raise -> raise.getUseEssence(Rank.ONE)).toList());
        dailyEssence.add(growth(GuRaise.DAILY_HIGH.getUseEssence(Rank.ONE), GuRaise.DAILY_HIGH.getUseEssence(Rank.TWO)));
        page.expectMatch("使用消耗真元 = `(\\d+) / (\\d+) / (\\d+) \\* (\\d+)\\^\\(R - 1\\)`", dailyEssence);

        GuRaise usage = GuRaise.BY_USAGE;
        long capStep = usage.getSatietyCap(Rank.TWO) - usage.getSatietyCap(Rank.ONE);
        long roundStep = usage.getRoundShares(Rank.TWO) - usage.getRoundShares(Rank.ONE);
        page.expectMatch("饱食度 = `(\\d+) \\* R \\+ (\\d+)`，一轮消耗 `(\\d+) \\* R \\+ (\\d+)`", List.of(capStep,
                usage.getSatietyCap(Rank.ONE) - capStep, roundStep, usage.getRoundShares(Rank.ONE) - roundStep));
        page.expectMatch("使用消耗真元（一轮）= `(\\d+) \\* (\\d+)\\^\\(R - 1\\)`", List.of(usage.getRoundEssence(Rank.ONE),
                growth(usage.getRoundEssence(Rank.ONE), usage.getRoundEssence(Rank.TWO))));
        page.expectMatch("存粮不灌到 (\\d+) 格以下", List.of((long) usage.getStopShares()));

        GuRaise capped = GuRaise.NO_NEED_DAILY;
        page.expectMatch("每日使用次数 = (\\d+) 次；最多透支 (\\d+) 次，透支次日起罚 (\\d+) 天",
                List.of((long) capped.getUsesPerDay(), (long) capped.getOverdraft(), (long) capped.getPenaltyDays()));
        page.expectMatch("使用消耗真元 = `(\\d+) \\* (\\d+)\\^\\(R - 1\\)`", List.of(capped.getUseEssence(Rank.ONE),
                growth(capped.getUseEssence(Rank.ONE), capped.getUseEssence(Rank.TWO))));

        long refineBase = GuRaise.DAILY_MID.getRefineEssence(Rank.ONE);
        long refineGrowth = growth(refineBase, GuRaise.DAILY_MID.getRefineEssence(Rank.TWO));
        page.expectMatch("炼化消耗真元 = `(\\d+) \\* (\\d+)\\^\\(R - 1\\)`", List.of(refineBase, refineGrowth));
        for (GuRow row : rows) {
            long expected = row.getRaise() == GuRaise.SINGLE_USE ? 0L
                    : refineBase * (long) Math.pow(refineGrowth, MortalRank.getNumber(row.getRank()) - 1);
            assertEquals(expected, row.getRefineEssence(), row.getType() + " at " + row.getRank() + " refine essence");
        }
        page.expectMatch("系统级输入保护 `0\\.25 sec`（(\\d+) tick）", List.of((long) CastFlow.INPUT_GUARD_TICKS));
    }

    private static long growth(long rankOne, long rankTwo) {
        assertTrue(rankOne > 0 && rankTwo % rankOne == 0, () -> rankTwo + " is no whole multiple of " + rankOne);
        return rankTwo / rankOne;
    }

    private static void checkData(Path wiki) throws IOException {
        Path path = wiki.resolve(DATA_PAGE);
        assertTrue(Files.isRegularFile(path), () -> "Missing mapped wiki page: " + path);
        String text = Files.readString(path);
        String[] lines = text.split("\\R", -1);
        WikiTable page = WikiTable.parse(path.toString(), text);
        Map<String, GuRow> registered = registeredGu();
        List<String> documented = new ArrayList<>();
        for (WikiTable.Row row : page.rowsUnder("蛊虫")) {
            List<String> keys = keys(row);
            assertEquals(1, keys.size(), row.location() + " writes one rank per row");
            String key = keys.getFirst();
            documented.add(key);
            GuRow gu = assertNotNull(registered.get(key), () -> row.location() + " lists an unregistered Gu " + key);
            assertEquals(gu.getType().getTagPath(), typeAbove(lines, row), row.location() + " sub-form of " + key);
            int cooldown = cooldownTicks(gu);
            assertEquals(cooldown == 0, row.cell("冷却").equals("—"), row.location() + " cooldown dash of " + key);
            assertEquals(cooldown, ticks(row.cell("冷却").replaceFirst("（.*）$", "")), row.location() + " cooldown");
            boolean infuses = gu.has(GuUse.INFUSE);
            assertEquals(infuses ? gu.getRoundEssence() : CastFlow.getUseEssence(gu),
                    lastNumber(row, infuses ? "一轮真元" : "催动真元"), row.location() + " essence of " + key);
            assertEquals(durationTicks(gu), ticks(row.cell("时长").replaceFirst("^(每层|窗口) ", "")),
                    row.location() + " duration of " + key);
            if (gu.getForm() instanceof HumanStrengthCarving) {
                long layers = (long) gu.getForm().getNumbers(gu.getRank()).get(HumanStrengthCarving.MAX_LAYERS);
                assertTrue(row.cell("数值").endsWith("最多 " + layers + " 层"), row.location() + " layer cap of " + key);
            }
            if (gu.getType().getCategory() == GuCategory.AMPLIFY) {
                assertTrue(row.cell("数值").startsWith("×" + AmplifyCharge.getFactor(gu.getRank()) + "，"),
                        row.location() + " factor of " + key);
            }
        }
        WikiTable.requireCoverage(documented, List.copyOf(registered.keySet()));
        WikiTable time = page(wiki, TIME_PAGE);
        time.expectMatch("`HALF_SECOND (\\d+) · SECOND (\\d+) · HALF_MINUTE (\\d+)"
                        + " · MINUTE (\\d+) · DAY (\\d+) · HALF_DAY (\\d+)`",
                List.of((long) Ticks.HALF_SECOND, (long) Ticks.SECOND, (long) Ticks.HALF_MINUTE,
                        (long) Ticks.MINUTE, (long) Ticks.DAY, (long) Ticks.HALF_DAY));
        time.row("什么", "花豕 / 蛮力天牛").expectValue("duration seconds",
                time.row("什么", "花豕 / 蛮力天牛").cell("时长").split("；")[0].replace("s", ""),
                List.of((long) durationTicks(registered.get("一转花豕蛊")) / Ticks.SECOND,
                        (long) durationTicks(registered.get("一转蛮力天牛蛊")) / Ticks.SECOND));
    }

    // The amplify factor is the amplifier's rank; an attack mark lasts a count by the target's daily tier, a shield
    // or duration mark only the next drive.
    private static void checkAmplifyCharges(Path wiki) throws IOException {
        WikiTable page = page(wiki, MOUNT_PAGE);
        List<GuRow> rows = List.copyOf(registeredGu().values());
        page.expectMatch("倍数等于功倍蛊转数（(\\d+) / (\\d+) / (\\d+) / (\\d+) 倍）",
                rows.stream().filter(r -> r.getType().getCategory() == GuCategory.AMPLIFY)
                        .map(r -> (long) AmplifyCharge.getFactor(r.getRank())).sorted().toList());
        page.expectMatch("次数依目标频率为高 (\\d+) / 中 (\\d+) / 低 (\\d+)",
                List.of((long) AmplifyCharge.getUses(GuAmplify.ATTACK, GuRaise.DAILY_HIGH),
                        (long) AmplifyCharge.getUses(GuAmplify.ATTACK, GuRaise.DAILY_MID),
                        (long) AmplifyCharge.getUses(GuAmplify.ATTACK, GuRaise.DAILY_LOW)));
        String text = Files.readString(wiki.resolve(MOUNT_PAGE));
        for (String line : List.of("- `#amplify/shield`：增幅下一次护盾的强度。",
                "- `#amplify/duration`：延长下一次效果的持续时间（目标蛊虫原持续时间 × 倍数）。")) {
            assertTrue(text.lines().anyMatch(line::equals), () -> MOUNT_PAGE + " missing line " + line);
        }
        for (GuRow row : rows) {
            GuAmplify kind = row.getAmplify();
            if (kind != GuAmplify.SHIELD && kind != GuAmplify.DURATION) continue;

            assertEquals(1, AmplifyCharge.getUses(kind, row.getRaise()), row.getType() + " is amplified for one drive");
        }
    }

    /** 标签表与数据表的行键：转数加「转」加蛊名；「四至五转 横冲直撞蛊」展开成各转一键。 */
    private static List<String> keys(WikiTable.Row row) {
        Matcher ranked = RANKED_GU.matcher(row.cell("蛊虫"));
        assertTrue(ranked.matches(), () -> row.location() + " names no ranked Gu: " + row.cell("蛊虫"));
        int from = RANKS.indexOf(ranked.group(1));
        int to = ranked.group(2) == null ? from : RANKS.indexOf(ranked.group(2));
        assertTrue(from <= to, () -> row.location() + " rank range runs backwards");
        return IntStream.rangeClosed(from, to).mapToObj(i -> RANKS.charAt(i) + "转" + ranked.group(3)).toList();
    }

    /** 全部已注册凡蛊的行声明，按物品注册顺序；键同 {@link #keys}，蛊名取简体中文物品名（去掉名前的转数）。 */
    private static Map<String, GuRow> registeredGu() {
        Map<String, GuRow> gu = new LinkedHashMap<>();
        for (DeferredHolder<Item, ? extends Item> entry : ModItems.ITEMS.getEntries()) {
            if (!(entry.get() instanceof GuRow.Holder holder)) continue;

            GuRow row = holder.getRow();
            String name = zhName(entry.get().getDescriptionId()).replaceFirst("^[一二三四五]转", "");
            String key = RANKS.charAt(MortalRank.getNumber(row.getRank()) - 1) + "转" + name;
            assertTrue(gu.put(key, row) == null, () -> "two registered Gu read " + key);
        }
        return gu;
    }

    /** 数据表上方最近的下属形态标签行（「{@code `#type/…` ：蛊名}」）写的标签路径。 */
    private static String typeAbove(String[] lines, WikiTable.Row row) {
        int line = Integer.parseInt(row.location().substring(row.location().lastIndexOf(':') + 1));
        for (int i = line - 1; i >= 0; i--) {
            Matcher type = TYPE_LINE.matcher(lines[i].strip());
            if (type.matches()) return type.group(1);
        }
        throw new AssertionError(row.location() + " has no sub-form tag line above");
    }

    /** 「60 秒」「2 分钟」「1 游戏日」换成 tick；整格不是一个时间（「—」「永久」等）为 0。 */
    private static int ticks(String cell) {
        Matcher time = TIME.matcher(cell);
        if (!time.matches()) return 0;

        int unit = switch (time.group(2)) {
            case "秒" -> Ticks.SECOND;
            case "分钟" -> Ticks.MINUTE;
            default -> Ticks.DAY;
        };
        return new BigDecimal(time.group(1)).multiply(BigDecimal.valueOf(unit)).intValueExact();
    }

    private static long lastNumber(WikiTable.Row row, String column) {
        List<String> numbers = NUMBER.matcher(row.cell(column)).results().map(m -> m.group()).toList();
        assertTrue(!numbers.isEmpty(), () -> row.location() + " [" + column + "] writes no number");
        return Long.parseLong(numbers.getLast().replace(",", ""));
    }

    private static WikiTable page(Path wiki, String relative) throws IOException {
        Path path = wiki.resolve(relative);
        assertTrue(Files.isRegularFile(path), () -> "Missing mapped wiki page: " + path);
        return WikiTable.parse(path.toString(), Files.readString(path));
    }

    // The cooldown is the sub-form's, shared by every Gu of it; a passive-only row that stacks or settles each Gu on its
    // own records none, and a one-shot Gu only guards its input.
    private static int cooldownTicks(GuRow row) { return row.recordsCooldown() ? row.getCooldownTicks() : 0; }

    private static int durationTicks(GuRow row) {
        EffectNumbers numbers = row.getForm().getNumbers(row.getRank());
        return numbers.has(DURATION) ? (int) numbers.get(DURATION) : 0;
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

    private static String ladder(String prefix, int first, int last) {
        return IntStream.rangeClosed(first, last).mapToObj(i -> prefix + i).collect(Collectors.joining(" "));
    }

    private static Group group(String label, String ids) {
        return new Group(label, Arrays.asList(ids.split(" ")));
    }

    /** 总表「其他物品统计」的分组：凡蛊之外的每个注册物品恰属一组。 */
    private static List<Group> materials() {
        return List.of(
                group("元石", "primeval_stone"),
                group("酒", "liquor sour_liquor sweet_liquor bitter_liquor spicy_liquor"),
                group("人窍", ladder("human_aperture_", 1, 5)),
                group("草木蛊材", "intimate_grass_bundle blue_degree_grass_bundle moon_orchid_petals"),
                group("蛊植种子", "intimate_grass_seeds blue_degree_grass_seeds"),
                group("土道蛊材", "rotten_frozen_mud jade rough_jade jadeite rough_jadeite"),
                group("血道蛊材", "blood_bottle"),
                group("金属", "steel_ingot steel_block"),
                group("耕地", "black_soil_farmland"),
                group("元泉", "spirit_spring"),
                group("纯水", "pure_water_bucket"),
                group("书册", "gu_atlas_hope " + ladder("human_ancestor_legend_", 1, 38)),
                group("蛊方", "gu_recipe"),
                group("进度图标", "advancement_icon"),
                group("服饰",
                        "school_uniform_chestplate school_uniform_leggings school_uniform_boots duanda dachang"));
    }

    private record Group(String label, List<String> ids) {}

    @FunctionalInterface
    private interface WikiCheck {

        void run(Path wiki) throws IOException;
    }
}
