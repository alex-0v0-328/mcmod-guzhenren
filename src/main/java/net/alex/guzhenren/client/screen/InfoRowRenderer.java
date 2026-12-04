package net.alex.guzhenren.client.screen;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.display.InfoModel;
import net.alex.guzhenren.display.ModDisplayText;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import org.jetbrains.annotations.Nullable;

/**
 * B 面板信息行渲染器：将 {@link InfoModel} 条目转化为左标签、右可选值的双列文本布局并绘制。
 * <ul>
 *   <li>⚠ 数据模型仅定义行结构与排序而不决定界面文案，面板统一按左标签、右可选值两列排版。</li>
 *   <li>点击辅修流派行可打开 {@link PathPicker}；标题行无右侧值且用金色（{@code ModPalette.ACCENT}），其中脑海页签
 *       标题为 {@code null}（页签名称已写明）。</li>
 *   <li>{@link #getRows} 把两条道痕[Path Marks]行合并为一行的 {@code paired} 布局，并将力道读数行转换为
 *       {@code cells} 网格；{@link #getApertureGroups} 将空窍页签的模型按空窍拆组并去除间隔空行，供空窍页上下分段排
 *       版。</li>
 *   <li>{@link #getBlock} 将整页或单段空窍行量算为 {@link RowBlock}：右侧值列紧接在最宽「缩进 + 标签」之后一列起步，
 *       并排次条道痕紧接在最宽首条之后起步，读数格取最宽列宽，各列之间增加 {@code VALUE_GAP}（16 px）；列宽仅由当前
 *       行集合决定，使右侧值紧贴标签列而不浪费横向空间。</li>
 *   <li>在窄栏条件下（如 GUI 6 缩放下仅 122 px 宽的空窍文字栏），{@link #getValueLeft} 先向左压缩值列直
 *       至贴近标签后 {@code VALUE_MIN_GAP}（绝不压盖标签），仍溢出时由 {@link #clip} 截断为「...」并由面板在悬停时显
 *       示完整文本。</li>
 *   <li>{@link #draw} 按 sealed 行条目的四个页签子接口分派到空窍、肉体、流派、脑海四个绘制方法，每层都是无
 *       {@code default} 分支的穷举 {@code switch}，确保新增行类型若漏写渲染逻辑会直接触发编译失败。</li>
 * </ul>
 */

final class InfoRowRenderer {

    private static final int VALUE_GAP = 16;
    private static final int VALUE_MIN_GAP = 6;

    private InfoRowRenderer() {}

    static RowBlock getBlock(Font font, List<ScreenRow> rows) {
        int label = 0;
        int pair = 0;
        int cell = 0;
        for (ScreenRow row : rows) {
            int width = row.indent() + font.width(row.label());
            if (row.paired()) {
                pair = Math.max(pair, width);
            } else if (row.value() != null) {
                label = Math.max(label, width);
            }
            for (Component c : row.cells()) cell = Math.max(cell, font.width(c));
        }
        return new RowBlock(rows, label + VALUE_GAP, pair + VALUE_GAP, cell + VALUE_GAP);
    }

    static int getValueLeft(Font font, RowBlock block, ScreenRow row, Component value, int x0, int x1) {
        int aligned = x0 + (row.paired() ? block.pairLeft() : block.valueLeft());
        int afterLabel = x0 + row.indent() + font.width(row.label()) + VALUE_MIN_GAP;
        return Math.max(afterLabel, Math.min(aligned, x1 - font.width(value)));
    }

    static boolean isValueClipped(Font font, RowBlock block, ScreenRow row, int x0, int x1) {
        Component value = row.value();
        return value != null && getValueLeft(font, block, row, value, x0, x1) + font.width(value) > x1;
    }

    static FormattedCharSequence clip(Font font, FormattedText text, int width) {
        if (font.width(text) <= width) return Language.getInstance().getVisualOrder(text);

        FormattedText head = font.substrByWidth(text, width - font.width(CommonComponents.ELLIPSIS));
        return Language.getInstance().getVisualOrder(FormattedText.composite(head, CommonComponents.ELLIPSIS));
    }

    static List<ScreenRow> getRows(List<InfoModel.Row> model) {
        List<ScreenRow> rows = new ArrayList<>(model.size());
        for (int i = 0; i < model.size(); i++) {
            InfoModel.Row row = model.get(i);
            ScreenRow drawn = draw(row.indent(), row.entry());
            if (drawn == null) continue;

            ScreenRow partner = row.entry() instanceof InfoModel.PathRow ? getPathPartner(model, i + 1) : null;
            if (partner != null) {
                rows.add(new ScreenRow(row.indent(), drawn.label(), partner.label(), null, List.of(), true));
                i++;
            } else {
                rows.add(drawn);
            }
        }
        return rows;
    }

    static List<List<ScreenRow>> getApertureGroups(List<InfoModel.Row> model) {
        List<List<ScreenRow>> groups = new ArrayList<>();
        List<ScreenRow> current = null;
        for (InfoModel.Row modelRow : model) {
            if (modelRow.entry() instanceof InfoModel.Blank) continue;
            ScreenRow drawn = draw(modelRow.indent(), modelRow.entry());
            if (drawn == null) continue;
            if (modelRow.entry() instanceof InfoModel.ApertureIndex || current == null) {
                current = new ArrayList<>();
                groups.add(current);
            }
            current.add(drawn);
        }
        return groups;
    }

    private static @Nullable ScreenRow getPathPartner(List<InfoModel.Row> model, int index) {
        if (index >= model.size() || !(model.get(index).entry() instanceof InfoModel.PathRow second)) return null;
        return draw(model.get(index).indent(), second);
    }

    static @Nullable ScreenRow draw(int indent, InfoModel.Entry entry) {
        return switch (entry) {
            case InfoModel.ApertureEntry aperture -> drawAperture(indent, aperture);
            case InfoModel.BodyEntry body -> drawBody(indent, body);
            case InfoModel.PathEntry path -> drawPath(indent, path);
            case InfoModel.MindEntry mind -> drawMind(indent, mind);
        };
    }

    private static ScreenRow drawAperture(int indent, InfoModel.ApertureEntry entry) {
        return switch (entry) {
            case InfoModel.ApertureIndex index ->
                    new ScreenRow(indent, ModDisplayText.formatApertureName(index.number()), null);
            case InfoModel.Blank ignored -> new ScreenRow(indent, Component.empty(), null);
            case InfoModel.Realm realm ->
                    new ScreenRow(indent, formatLabel("realm"), ModDisplayText.formatRealmTitle(realm.aperture()));
            case InfoModel.Status status -> formatNamed(indent, "aperture_status", status.status().getTranslationKey());
            case InfoModel.TalentRow talent -> new ScreenRow(indent, formatLabel("talent"),
                    ModDisplayText.formatTalentLine(talent.aperture(), talent.awakened()));
            case InfoModel.AuraRow aura ->
                    new ScreenRow(indent, formatLabel("aura"), ModDisplayText.formatAura(aura.aperture()));
            case InfoModel.Essence essence -> new ScreenRow(indent, formatLabel("essence"),
                    formatPool(essence.aperture().currentEssence(), essence.aperture().getMaxEssence()));
            case InfoModel.Distilled distilled -> new ScreenRow(indent, formatLabel("distilled"),
                    formatPool(distilled.aperture().distilledEssence(), distilled.aperture().getMaxEssence()));
            case InfoModel.Pressure pressure -> new ScreenRow(indent, formatLabel("aperture_pressure"),
                    Component.literal(pressure.aperture().pressure() + "%"));
            case InfoModel.PathChoice choice -> choice.primary()
                    ? new ScreenRow(indent, formatLabel("primary_path"), ModDisplayText.formatPath(choice.path()))
                    : new ScreenRow(indent, formatLabel("secondary_path"), formatSecondaryPath(choice),
                    new Click(choice.aperture()));
        };
    }

    private static ScreenRow drawBody(int indent, InfoModel.BodyEntry entry) {
        return switch (entry) {
            case InfoModel.PhysiqueRow physique -> new ScreenRow(indent, formatLabel("physique"),
                    ModDisplayText.formatPhysiqueValue(physique.physique(), physique.extremePhysique()));
            case InfoModel.RaceRow race -> formatNamed(indent, "race", race.race().getTranslationKey());
            case InfoModel.TendonRow tendon -> formatNamed(indent, "tendon", tendon.tendon().getTranslationKey());
            case InfoModel.BoneRow bone -> formatNamed(indent, "bone", bone.bone().getTranslationKey());
            case InfoModel.SkinRow skin -> formatNamed(indent, "skin", skin.skin().getTranslationKey());
            case InfoModel.FleshRow flesh -> formatNamed(indent, "flesh", flesh.flesh().getTranslationKey());
            case InfoModel.AppendageRow appendages -> new ScreenRow(indent, formatLabel("appendages"),
                    ComponentUtils.formatList(appendages.appendages(),
                            appendage -> formatName(appendage.getTranslationKey())));
            case InfoModel.Soul soul -> new ScreenRow(indent, formatLabel("soul"),
                    formatPool(soul.soul().currentSoul(), soul.soul().maxSoul()).append(
                            ModDisplayText.formatDetail(formatName(soul.soul().getTier().getTranslationKey()))));
            case InfoModel.Lifespan lifespan -> new ScreenRow(indent, formatLabel("lifespan"),
                    ModDisplayText.formatLifespan(lifespan.lifespan(), lifespan.age()));
            case InfoModel.CapacityRow capacity ->
                    new ScreenRow(indent, formatLabel("body_capacity"), formatCapacity(capacity));
            case InfoModel.AttackRow attack -> new ScreenRow(indent, formatLabel("attack"),
                    Component.literal(ModDisplayText.formatAttackBonus(attack.bonus())));
            case InfoModel.CritRow crit -> new ScreenRow(indent, formatLabel("crit_chance"),
                    Component.literal(ModDisplayText.formatCritChance(crit.chance())));
        };
    }

    private static ScreenRow drawPath(int indent, InfoModel.PathEntry entry) {
        return switch (entry) {
            case InfoModel.PathsHeader header -> formatHeader(indent, "path_marks", header.empty());
            case InfoModel.EffectsHeader header -> formatHeader(indent, "effects", header.empty());
            case InfoModel.PathRow row -> new ScreenRow(indent,
                    ModDisplayText.formatPathLine(row.path(), row.attainment(), row.marks()), Component.empty(), null,
                    List.of(), true);
            case InfoModel.EffectCategoryHeader category ->
                    new ScreenRow(indent, formatName(category.category().getTranslationKey()), null);
            case InfoModel.EffectCarrierRow carrier ->
                    new ScreenRow(indent, formatName(carrier.carrier().getTranslationKey()), null);
            case InfoModel.PathEffectRow effect -> new ScreenRow(indent, effect.effect().getName(),
                    ModDisplayText.formatEffectTime(effect.secondsLeft()));
            case InfoModel.TimePathAchieveHeader ignored ->
                    new ScreenRow(indent, formatLabel("time_path_achieve"), null);
            case InfoModel.TimeRateUpRow rate ->
                    new ScreenRow(indent, formatLabel("time_rate_up"), ModDisplayText.formatTimeRateUp(rate.rate()));
            case InfoModel.StrengthPathAchieveHeader ignored ->
                    new ScreenRow(indent, formatLabel("strength_path_achieve"), null);
            case InfoModel.StrengthPathBranchRow branch -> new ScreenRow(indent, ModDisplayText.formatStrengthLabel(
                    formatName(branch.branch().getTranslationKey()), branch.totalJin()), null);
            case InfoModel.StrengthReadingRow readings ->
                    new ScreenRow(indent, Component.empty(), null, null, formatReadings(readings.readings()), false);
            case InfoModel.WisdomPathAchieveHeader ignored ->
                    new ScreenRow(indent, formatLabel("wisdom_path_achieve"), null);
            case InfoModel.ThoughtTagRow thought -> new ScreenRow(indent, formatName(thought.tag().getTranslationKey()),
                    Component.literal(String.valueOf(thought.amount())));
        };
    }

    private static @Nullable ScreenRow drawMind(int indent, InfoModel.MindEntry entry) {
        return switch (entry) {
            case InfoModel.BrillianceRow brilliance -> new ScreenRow(indent, formatLabel("brilliance"),
                    formatName(brilliance.brilliance().getTranslationKey()).append(ModDisplayText.formatDetail(
                            Component.translatable("guzhenren.display.brilliance_rate",
                                    brilliance.brilliance().getThoughtsPerSecond()))));
            case InfoModel.MindHeader ignored -> null;
            case InfoModel.MindRow pool -> new ScreenRow(indent, formatName(pool.type().getTranslationKey()),
                    formatPool(pool.pool().current(), pool.pool().max()));
        };
    }

    private static ScreenRow formatHeader(int indent, String label, boolean empty) {
        return new ScreenRow(indent, formatLabel(label), empty ? ModDisplayText.formatNone() : null);
    }

    private static MutableComponent formatPool(long current, long max) {
        return Component.literal(ModDisplayText.formatPool(current, max));
    }

    private static MutableComponent formatName(String key) { return Component.translatable(key); }

    private static Component formatSecondaryPath(InfoModel.PathChoice choice) {
        return ModDisplayText.formatDetail(Component.translatable("guzhenren.screen.pick.hint"))
                .append(choice.path() == null
                        ? ModDisplayText.formatNone().withStyle(ChatFormatting.DARK_GRAY)
                        : ModDisplayText.formatDetail(ModDisplayText.formatPath(choice.path())));
    }

    private static Component formatCapacity(InfoModel.CapacityRow row) {
        MutableComponent text = Component.translatable("guzhenren.screen.capacity", row.total(), row.capacity());
        if (row.overload() <= 0) return text;
        return text.append(Component.translatable("guzhenren.screen.capacity.body_overload", row.overload()));
    }

    private static Component formatLabel(String name) {
        return Component.translatable("guzhenren.screen.label." + name);
    }

    private static ScreenRow formatNamed(int indent, String label, String key) {
        return new ScreenRow(indent, formatLabel(label), formatName(key));
    }

    private static List<Component> formatReadings(List<InfoModel.StrengthReading> readings) {
        List<Component> cells = new ArrayList<>(readings.size());
        for (InfoModel.StrengthReading reading : readings) cells.add(ModDisplayText.formatStrengthReading(reading));
        return cells;
    }

    record ScreenRow(int indent, Component label, @Nullable Component value, @Nullable Click click,
                     List<Component> cells, boolean paired) {

        ScreenRow(int indent, Component label, @Nullable Component value) { this(indent, label, value, null); }

        ScreenRow(int indent, Component label, @Nullable Component value, @Nullable Click click) {
            this(indent, label, value, click, List.of(), false);
        }
    }

    record RowBlock(List<ScreenRow> rows, int valueLeft, int pairLeft, int cellWidth) {

        static final RowBlock EMPTY = new RowBlock(List.of(), 0, 0, 0);
    }

    record Click(int aperture) {}
}
