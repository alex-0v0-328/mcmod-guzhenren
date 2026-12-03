package net.alex.guzhenren.client.screen;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.item.Booklet;
import net.alex.guzhenren.item.Chronicle;
import org.jetbrains.annotations.Nullable;

/**
 * {@link Booklet} 跨页排版引擎：仿照翻开的竖排线装书计算每个汉字的精确屏幕位置。
 * <ul>
 *   <li>底图自带 1 像素界栏（x = 144+14k 与 16+14k，k 取 1 至 7）；书册字体每个字形为 12×12 格（墨迹占 0 至 10
 *       列），绘制在列起点向右 {@value #GLYPH_X} 像素、文字区顶加行偏移向下 {@value #GLYPH_Y} 像素处，使墨迹距两侧界栏
 *       以及最右列墨迹距版框均留出 1 像素空隙。</li>
 *   <li>属性行独占一列，引文非开篇时前空一列；避头：列首遇 {@link #NO_COLUMN_START} 中的收尾标点，则连同前一字
 *       一起顺移至下一列，使原列少排一行。</li>
 *   <li>古籍（{@link #layChronicle}）跨页连排；避头之外，列尾也不留开头括号（{@link Chronicle#OPENINGS}）。</li>
 *   <li>⚠ 单页书册不支持翻页：文字超出半页（有插图时）或超出整个跨页（无插图时）会直接拒绝排版并点名报错对应段
 *       落。</li>
 * </ul>
 */

final class BookletLayout {

    static final int WIDTH = 272;
    static final int HEIGHT = 188;
    static final int RIGHT_X = 144;
    static final int LEFT_X = 16;
    static final int TOP = 24;
    static final int AREA_WIDTH = 112;
    static final int AREA_HEIGHT = 150;
    static final int COLUMNS = 8;
    static final int ROWS = 12;
    static final int PITCH = 14;
    static final int ROW_HEIGHT = 12;
    static final int GLYPH_X = 2;
    static final int GLYPH_Y = 3;
    static final int INK_CENTER = 5;
    static final int QUOTE_SINK = 2;
    static final int ICON = 48;
    static final int CAPTION_GAP = 12;
    static final String NO_COLUMN_START = "︐︑︒︓︔︕︖︙︶︸︺︼︾﹀﹂﹄﹈";
    static final int HEADING_SINK = 2;
    static final int INDENT = 2;
    private static final String BLANK = "　";

    private BookletLayout() {}

    static Spread lay(Booklet booklet, boolean traditional) {
        Plate plate = booklet.getFigure().map(figure -> plate(figure.caption(traditional))).orElse(null);
        boolean halfPage = plate != null || booklet.getRecipe().isPresent();
        return new Spread(layText(booklet.getParagraphs(), halfPage ? COLUMNS : 2 * COLUMNS, traditional), plate);
    }

    static List<Spread> layChronicle(Chronicle chronicle, boolean traditional) {
        List<List<Placed>> columns = new ArrayList<>();
        flow(split(chronicle.heading(traditional)), 0, 0, columns);
        List<String> lines = chronicle.lines(traditional);
        flow(Chronicle.convert(lines.getFirst()), HEADING_SINK, 0, columns);
        for (List<String> paragraph : Chronicle.read(lines)) flow(paragraph, 0, INDENT, columns);
        columns.add(List.of());
        flow(split(chronicle.colophon(traditional)), 0, 0, columns);

        int spreads = (columns.size() + 2 * COLUMNS - 1) / (2 * COLUMNS);
        List<Spread> laid = new ArrayList<>();
        for (int leaf = 0; leaf < spreads; leaf++) {
            List<Cell> text = new ArrayList<>();
            for (int column = 0; column < 2 * COLUMNS; column++) {
                int at = leaf * 2 * COLUMNS + column;
                if (at >= columns.size()) break;
                int x = getColumnX(column) + GLYPH_X;
                for (Placed placed : columns.get(at)) text.add(new Cell(placed.glyph(), x, getRowY(placed.row())));
            }
            laid.add(new Spread(List.copyOf(text), null));
        }
        return List.copyOf(laid);
    }

    private static void flow(List<String> glyphs, int sink, int indent, List<List<Placed>> columns) {
        for (int start = 0, top = sink + indent; start < glyphs.size(); top = sink) {
            int end = Math.min(start + ROWS - top, glyphs.size());
            while (end < glyphs.size() && end > start && breaksBefore(glyphs, end)) end--;
            while (end < glyphs.size() && end > start + 1 && Chronicle.OPENINGS.contains(glyphs.get(end - 1))) end--;
            if (end == start) throw new IllegalArgumentException(glyphs + " holds a column of punctuation");
            List<Placed> column = new ArrayList<>();
            for (int at = start; at < end; at++) column.add(new Placed(glyphs.get(at), top + at - start));
            columns.add(List.copyOf(column));
            start = end;
        }
    }

    private static boolean breaksBefore(List<String> glyphs, int at) {
        String glyph = glyphs.get(at);
        return NO_COLUMN_START.contains(glyph) || Chronicle.CLOSINGS.contains(glyph)
                || glyph.equals(Chronicle.DASH) && glyphs.get(at - 1).equals(Chronicle.DASH);
    }

    static List<Cell> layText(List<Booklet.Paragraph> paragraphs, int columns, boolean traditional) {
        List<Cell> cells = new ArrayList<>();
        int column = 0;
        for (Booklet.Paragraph paragraph : paragraphs) {
            String text = paragraph.glyphs(traditional);
            List<String> glyphs = split(text);
            int first = paragraph.role() == Booklet.Role.QUOTE ? QUOTE_SINK : 0;
            int rows = ROWS - first;
            if (paragraph.role() == Booklet.Role.ATTRIBUTE && glyphs.size() > rows) {
                throw new IllegalArgumentException(text + " overflows the one column of an attribute line");
            }
            if (opensNoColumn(glyphs.getFirst())) throw new IllegalArgumentException(text + " opens on punctuation");
            if (paragraph.role() == Booklet.Role.QUOTE && column > 0) column++;
            for (int start = 0; start < glyphs.size(); column++) {
                if (column == columns) throw new IllegalArgumentException(text + " overflows " + columns + " columns");
                int end = Math.min(start + rows, glyphs.size());
                while (end < glyphs.size() && end > start && opensNoColumn(glyphs.get(end))) end--;
                if (end == start) throw new IllegalArgumentException(text + " holds a column of punctuation");
                int x = getColumnX(column) + GLYPH_X;
                for (int at = start; at < end; at++) {
                    if (glyphs.get(at).equals(BLANK)) continue;
                    cells.add(new Cell(glyphs.get(at), x, getRowY(first + at - start)));
                }
                start = end;
            }
        }
        return List.copyOf(cells);
    }

    static Plate plate(String caption) {
        List<String> glyphs = split(caption);
        int height = ICON + CAPTION_GAP + glyphs.size() * ROW_HEIGHT;
        if (height > AREA_HEIGHT) throw new IllegalArgumentException(caption + " overflows the figure page");
        int top = TOP + (AREA_HEIGHT - height) / 2;
        int x = LEFT_X + AREA_WIDTH / 2 - INK_CENTER;
        List<Cell> cells = new ArrayList<>();
        for (int row = 0; row < glyphs.size(); row++) {
            cells.add(new Cell(glyphs.get(row), x, top + ICON + CAPTION_GAP + row * ROW_HEIGHT));
        }
        return new Plate(LEFT_X + (AREA_WIDTH - ICON) / 2, top, List.copyOf(cells));
    }

    static int getColumnX(int column) {
        return column < COLUMNS
                ? RIGHT_X + (COLUMNS - 1 - column) * PITCH
                : LEFT_X + (2 * COLUMNS - 1 - column) * PITCH;
    }

    static int getRowY(int row) { return TOP + GLYPH_Y + row * ROW_HEIGHT; }

    private static boolean opensNoColumn(String glyph) { return NO_COLUMN_START.contains(glyph); }

    private static List<String> split(String text) {
        return text.codePoints().mapToObj(Character::toString).toList();
    }

    record Cell(String glyph, int x, int y) {}

    record Plate(int iconX, int iconY, List<Cell> caption) {}

    private record Placed(String glyph, int row) {}

    record Spread(List<Cell> text, @Nullable Plate plate) {}
}
