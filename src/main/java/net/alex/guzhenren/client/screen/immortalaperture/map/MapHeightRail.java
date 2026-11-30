package net.alex.guzhenren.client.screen.immortalaperture.map;

import net.alex.guzhenren.client.ModPalette;
import net.alex.guzhenren.client.SpriteBatch;
import net.alex.guzhenren.client.screen.Widgets;
import net.alex.guzhenren.client.screen.immortalaperture.map.render.MapPick;
import net.alex.guzhenren.client.screen.immortalaperture.map.render.MapSurface;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;

/**
 * 地图页右缘的竖向高度刻度（Alex 定，参考 Memory Atlas 的高度轨），固定指针、滚动刻度：每 {@value #STEP} 格一条从右缘往左伸的
 * 横线，线距恒 {@value #GAP} 像素，光标处地面就近的那条停在刻度区正中，刻度带随之上下滚动；刻度铺到所在维度的建筑高度
 * 上下限（福地 −64 到 319），贴图以下的洞穴段也有线。线一律 {@value #SHORT} 像素，线下 1 像素暗投影；正中那条最长
 * （{@value #HOVERED}）、变白，左边一枚 {@code chip} 写地面高，上下各两条依次 12、8 像素，再往外回到 {@value #SHORT}
 * （中间长、两侧渐短）。
 * <ul>
 *   <li>换高度时按时间常数 {@value #EASE_MILLIS} 毫秒指数缓动，约 0.1 秒滑到位；光标离开地形时刻度停在最后悬停的高度
 *       （从未悬停取贴图高度中段），白线与 {@code chip} 熄掉。</li>
 *   <li>每 {@value #MARK_STEP} 格（维度底高恒为 16 的倍数，即绝对高度 16 的倍数）一枚小标：刻度线左侧带投影的暗字，贴着该线
 *       线头；离悬停 {@code chip} 不到 {@value #MARK_CLEAR} 像素或会出刻度区的不画。</li>
 *   <li>上下端由 {@link MapPage} 给（视角簇下方到图例框上方），不画底板、不吃点击；每帧先 {@link #follow} 再画。</li>
 * </ul>
 */

final class MapHeightRail {

    private static final int STEP = 4;
    private static final int GAP = 12;
    private static final int SHORT = 4;
    private static final int HOVERED = 20;
    private static final int[] NEAR = {HOVERED, 12, 8};
    private static final int MARK_STEP = 16;
    private static final int MARK_CLEAR = 13;
    private static final int MARK_GAP = 2;
    private static final int MARK_HALF = 4;
    private static final int EASE_MILLIS = 30;
    private static final float SNAP = 0.05F;
    private static final int SHADOW = 0x80000000;
    private static final int LINE = 0xFFC8C0B8;
    private static final int CHIP_H = 16;
    private int right;
    private int top;
    private int bottom;
    private int lowest = MapSurface.NO_HEIGHT;
    private int highest = MapSurface.NO_HEIGHT;
    private int floor;
    private int ceiling;
    private @Nullable Integer ground;
    private @Nullable Integer lit;
    private float target = Float.NaN;
    private float center = Float.NaN;
    private long movedAt;

    void layout(int width, int top, int bottom) {
        this.right = width - 4;
        this.top = top;
        this.bottom = bottom;
    }

    void follow(int lowest, int highest, @Nullable MapPick.Hit hover) {
        this.lowest = lowest;
        this.highest = highest;
        ground = hover != null && hover.known() ? hover.ground() : null;
        if (lowest == MapSurface.NO_HEIGHT || highest < lowest) {
            lit = null;
            return;
        }

        ClientLevel level = Minecraft.getInstance().level;
        floor = level == null ? lowest : Math.min(lowest, level.getMinBuildHeight());
        ceiling = level == null ? highest : Math.max(highest, level.getMaxBuildHeight() - 1);
        lit = ground == null ? null : nearest(Math.clamp(ground, floor, ceiling));
        if (lit != null) target = lit;
        else if (Float.isNaN(target)) target = (lowest + highest) / 2F;
        target = Math.clamp(target, floor, ceiling);
        long now = Util.getMillis();
        if (Float.isNaN(center)) center = target;
        else center += (target - center) * (1 - (float) Math.exp(-(now - movedAt) / (double) EASE_MILLIS));
        if (Math.abs(target - center) < SNAP) center = target;
        movedAt = now;
    }

    private boolean shown() {
        return lowest != MapSurface.NO_HEIGHT && highest >= lowest && !Float.isNaN(center) && bottom - top > 2 * GAP;
    }

    private int middle() { return (top + bottom) / 2; }

    private int y(int level) { return middle() + Math.round((center - level) * GAP / STEP); }

    private int first(int every) {
        int below = (int) Math.floor(center - (float) (bottom - middle()) * STEP / GAP);
        return Math.ceilDiv(Math.max(floor, below), every) * every;
    }

    private int last() { return Math.min(ceiling, (int) Math.ceil(center + (float) (middle() - top) * STEP / GAP)); }

    private static int nearest(int ground) { return Math.round(ground / (float) STEP) * STEP; }

    private int distance(int level) { return lit == null ? Integer.MAX_VALUE : Math.abs(level - lit) / STEP; }

    private static int length(int distance) { return distance < NEAR.length ? NEAR[distance] : SHORT; }

    void fills(GuiGraphics graphics) {
        if (!shown()) return;

        for (int level = first(STEP); level <= last(); level += STEP) {
            int y = y(level);
            if (y < top || y > bottom) continue;

            int distance = distance(level);
            int length = length(distance);
            graphics.fill(right - length, y + 1, right, y + 2, SHADOW);
            graphics.fill(right - length, y, right, y + 1, distance == 0 ? ModPalette.TEXT : LINE);
        }
    }

    private int chipTop() { return lit == null ? 0 : y(lit) - CHIP_H / 2; }

    void sprites(SpriteBatch sprites, Font font) {
        if (!shown() || ground == null || lit == null) return;

        int width = font.width(Integer.toString(ground)) + 8;
        sprites.blit(Widgets.CHIP, right - HOVERED - 3 - width, chipTop(), width, CHIP_H);
    }

    void texts(GuiGraphics graphics, Font font) {
        if (!shown()) return;

        marks(graphics, font);
        if (ground == null || lit == null) return;

        Widgets.right(graphics, font, Integer.toString(ground), right - HOVERED - 7, chipTop() + 4, ModPalette.TEXT);
    }

    private void marks(GuiGraphics graphics, Font font) {
        int chipY = lit == null ? 0 : y(lit);
        for (int level = first(MARK_STEP); level <= last(); level += MARK_STEP) {
            int y = y(level);
            if (y - MARK_HALF < top || y + MARK_HALF > bottom || lit != null && Math.abs(y - chipY) < MARK_CLEAR) {
                continue;
            }

            String text = Integer.toString(level);
            int textRight = right - length(distance(level)) - MARK_GAP;
            graphics.drawString(font, text, textRight - font.width(text), y - MARK_HALF, LINE, true);
        }
    }
}
