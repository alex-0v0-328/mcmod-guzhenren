package net.alex.guzhenren.client.hud;

import com.google.common.math.LongMath;
import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.client.ApertureSea;
import net.alex.guzhenren.client.GuiBatch;
import net.alex.guzhenren.client.ModPalette;
import net.alex.guzhenren.client.SpriteBatch;
import net.alex.guzhenren.display.ModDisplayText;
import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.AperturePressureService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.body.BodyData;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.soul.SoulData;
import net.alex.guzhenren.gameplay.soul.SoulService;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 左上角玩家状态 HUD（Alex 定）：一行铭牌，其下每个资源池一条数值写在条内的定长条，条下写寿元。
 * <ul>
 *   <li>注册在原版快捷栏图层之上（{@link net.alex.guzhenren.client.event.ClientEvents}），在 {@code hideGui}、旁观模
 *       式或 F3 调试界面开启时隐藏。</li>
 *   <li>铭牌写境界称号，隔两格写资质；措辞取自 {@link ModDisplayText}，与信息命令一致。条下一行写「寿元 86.4
 *       [16岁]」；十绝体压力倒计时时再下一行写朱砂字。铭牌、读数与寿元都是米白字加原版阴影。</li>
 *   <li>条沿用双珠前的 130×9 尺寸：内凹斜面槽，填充 128×7 五阶灰度乘数据色，九宫格贴图。读数放不下（命令改出的超大
 *       魂魄）时各条一起加宽，否则所有条同宽、只按比例填充。</li>
 *   <li>真元条每只空窍一条、不写标签（两窍时上为主空窍），条色取 {@link ApertureSea} 的境界配色。精炼真元（只在酒虫
 *       精炼期间有）画在条左端，着同转下一小境界的中色，普通真元紧接其后；不画分界线（竖线贴着读数会读成「1」）。读
 *       数是普通加精炼合计（精炼按 1 点计，花时一点当两点）/ 上限，合计超上限时填充夹满（均 Alex 定）。未开窍或六转
 *       以上不画真元条；魂魄条在最下。</li>
 *   <li>精炼段外有一圈 1 像素常亮流光（Alex 定）：墨框外左列、两个台阶角与精炼段上下两行，精炼占满时右端也闭合；底
 *       色取 {@link ApertureSea#getRefinedRing}，白光成 45° 斜带从左往右扫（相位 {@code x + y}，波长 24 像素，每秒 12
 *       像素，2 秒一个波），亮度过 0.85 画白、过 0.6 画底色与白各半；用客户端时钟，两窍同步。巅峰与无精炼时不画。</li>
 *   <li>数值经 {@link ModDisplayText#formatHudPool} 写全数，居中压在条上，字顶对齐填充首行。</li>
 *   <li>内容只取决于空窍、肉身、魂魄附件与压力倒计时整秒数，仅在 {@link Key} 变化时重建 {@link Layout}，静帧零文字分
 *       配；各条合批一个 {@link SpriteBatch}，流光与文字合批一个 {@link GuiBatch}（流光先画）。</li>
 * </ul>
 */

public final class PlayerStatsHud {

    public static final PlayerStatsHud INSTANCE = new PlayerStatsHud();

    private PlayerStatsHud() {}

    private static final ResourceLocation BAR_BACKGROUND = Guzhenren.id("hud/stats_bar_background");
    private static final ResourceLocation BAR_FILL = Guzhenren.id("hud/stats_bar_fill");
    static final int BAR_WIDTH = 130;
    static final int BAR_HEIGHT = 9;
    private static final int FILL_HEIGHT = BAR_HEIGHT - 2;
    private static final int LEFT = 6;
    private static final int TOP = 6;
    private static final int ROWS_TOP = TOP + 11;
    private static final int LINE_PITCH = 10;
    private static final int ROW_PITCH = BAR_HEIGHT + 2;
    private static final int TEXT_DROP = 1;
    private static final int TEXT_ROOM = 13;
    private static final String HEADER_GAP = "  ";
    private static final long NO_COUNTDOWN = -1L;
    private static final double GLOW_WAVE = 24.0;
    private static final double GLOW_SPEED = 12.0;
    private static final double GLOW_CREST = 0.85;
    private static final double GLOW_SHOULDER = 0.6;
    private static final int GLOW_WHITE = 0xFFFFFFFF;
    private @Nullable Key cachedKey;
    private Layout layout = Layout.EMPTY;

    public void render(@NotNull GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui) return;
        if (player.isSpectator() || minecraft.getDebugOverlay().showDebugScreen()) return;

        Font font = minecraft.font;
        Layout current = getLayout(player, font);
        SpriteBatch.draw(graphics, sprites -> drawBars(sprites, current));
        double seconds = Util.getMillis() / 1000.0;
        GuiBatch.draw(graphics, () -> {
            drawGlow(graphics, current, seconds);
            drawText(graphics, font, current);
        });
    }

    private Layout getLayout(LocalPlayer player, Font font) {
        ApertureData data = ApertureService.get(player);
        BodyData body = BodyService.get(player);
        boolean counting = body.isExtreme() && isCountingDown(data.getPrimary());
        long seconds = counting
                ? ModDisplayText.getCountdownSeconds(AperturePressureService.getRemainingTicks(player))
                : NO_COUNTDOWN;
        Key key = new Key(data, body, SoulService.get(player), seconds);
        if (!key.equals(cachedKey)) {
            layout = build(key, font);
            cachedKey = key;
        }
        return layout;
    }

    private static boolean isCountingDown(Aperture aperture) {
        return aperture.pressure() == Aperture.PRESSURE_COUNTDOWN_START && aperture.pressureDeadlineTick() > 0L;
    }

    //region Layout [布局]
    private static Layout build(Key key, Font font) {
        Aperture primary = key.data().getPrimary();
        List<Pool> pools = getPools(key);
        int barWidth = getBarWidth(font, pools);
        List<Row> rows = getRows(font, pools, barWidth);

        Component header = ModDisplayText.formatRealmTitle(primary).append(HEADER_GAP)
                .append(ModDisplayText.formatHudAptitude(primary, key.body()));
        int lifespanY = ROWS_TOP + rows.size() * ROW_PITCH + 1;
        Component lifespan = Component.translatable("guzhenren.hud.lifespan",
                ModDisplayText.formatHudLifespan(key.body()));
        Component pressure = key.seconds() == NO_COUNTDOWN ? null
                : Component.translatable("guzhenren.hud.aperture_pressure_cooldown", primary.pressure(),
                ModDisplayText.formatClock(key.seconds()));
        return new Layout(barWidth, rows, header, lifespan, lifespanY, pressure, lifespanY + LINE_PITCH);
    }

    private static List<Pool> getPools(Key key) {
        ApertureData data = key.data();
        List<Pool> pools = new ArrayList<>();
        for (int i = 0; data.hasAperture() && i < data.count(); i++) {
            Aperture pool = data.get(i);
            int[] colors = ApertureSea.getColors(pool);
            int[] refinedColors = ApertureSea.getRefinedColors(pool);
            if (colors == null || refinedColors == null) continue;
            long refined = pool.distilledEssence();
            long total = LongMath.saturatedAdd(pool.currentEssence(), refined);
            pools.add(new Pool(total, refined, pool.getMaxEssence(), colors[ApertureSea.MID],
                    refinedColors[ApertureSea.MID], ApertureSea.getRefinedRing(pool)));
        }
        SoulData soul = key.soul();
        pools.add(new Pool(soul.currentSoul(), 0L, soul.maxSoul(), ModPalette.SOUL, ModPalette.SOUL,
                ApertureSea.NO_RING));
        return pools;
    }

    private static int getBarWidth(Font font, List<Pool> pools) {
        int textWidth = 0;
        for (Pool pool : pools) textWidth = Math.max(textWidth, font.width(pool.number()));
        return Math.max(BAR_WIDTH, textWidth + TEXT_ROOM);
    }

    private static List<Row> getRows(Font font, List<Pool> pools, int barWidth) {
        int track = barWidth - 2;
        List<Row> rows = new ArrayList<>(pools.size());
        int y = ROWS_TOP;
        for (Pool pool : pools) {
            String number = pool.number();
            rows.add(new Row(y, fill(pool.amount(), pool.max(), track), fill(pool.refined(), pool.max(), track),
                    pool.fill(), pool.refinedFill(), pool.ring(), getShoulder(pool.ring()), number,
                    LEFT + (barWidth - font.width(number) + 1) / 2));
            y += ROW_PITCH;
        }
        return rows;
    }

    /** 填充列数：0 至 {@code track}，有余量时至少 1 列。 */
    static int fill(long amount, long max, int track) {
        if (amount <= 0L || max <= 0L) return 0;
        return Math.clamp(Math.round(track * (amount / (double) max)), 1, track);
    }

    private static int getShoulder(int ring) {
        int red = ((ring >> 16 & 0xFF) + 256) / 2;
        int green = ((ring >> 8 & 0xFF) + 256) / 2;
        int blue = ((ring & 0xFF) + 256) / 2;
        return 0xFF000000 | red << 16 | green << 8 | blue;
    }
    //endregion

    //region Drawing [绘制]
    private static void drawBars(SpriteBatch sprites, Layout layout) {
        for (Row row : layout.rows()) {
            sprites.blit(BAR_BACKGROUND, LEFT, row.y(), layout.barWidth(), BAR_HEIGHT);
            sprites.blit(BAR_FILL, LEFT + 1, row.y() + 1, row.filled(), FILL_HEIGHT, row.fill());
            sprites.blit(BAR_FILL, LEFT + 1, row.y() + 1, row.refined(), FILL_HEIGHT, row.refinedFill());
        }
    }

    private static void drawGlow(GuiGraphics graphics, Layout layout, double seconds) {
        int track = layout.barWidth() - 2;
        for (Row row : layout.rows()) {
            if (row.ring() == ApertureSea.NO_RING || row.refined() <= 0) continue;
            for (int y = 1; y <= FILL_HEIGHT; y++) drawGlowPixel(graphics, row, -1, y, seconds);
            drawGlowPixel(graphics, row, 0, 0, seconds);
            drawGlowPixel(graphics, row, 0, BAR_HEIGHT - 1, seconds);
            for (int x = 1; x <= row.refined(); x++) {
                drawGlowPixel(graphics, row, x, -1, seconds);
                drawGlowPixel(graphics, row, x, BAR_HEIGHT, seconds);
            }
            if (row.refined() < track) continue;
            for (int y = 1; y <= FILL_HEIGHT; y++) drawGlowPixel(graphics, row, track + 2, y, seconds);
            drawGlowPixel(graphics, row, track + 1, 0, seconds);
            drawGlowPixel(graphics, row, track + 1, BAR_HEIGHT - 1, seconds);
        }
    }

    private static void drawGlowPixel(GuiGraphics graphics, Row row, int x, int y, double seconds) {
        int left = LEFT + x;
        int top = row.y() + y;
        graphics.fill(left, top, left + 1, top + 1, getGlowColor(x, y, seconds, row.ring(), row.shoulder()));
    }

    static int getGlowColor(int x, int y, double seconds, int ring, int shoulder) {
        double phase = (Math.sin(2.0 * Math.PI * (x + y - GLOW_SPEED * seconds) / GLOW_WAVE) + 1.0) / 2.0;
        if (phase >= GLOW_CREST) return GLOW_WHITE;
        return phase >= GLOW_SHOULDER ? shoulder : ring;
    }

    private static void drawText(GuiGraphics graphics, Font font, Layout layout) {
        graphics.drawString(font, layout.header(), LEFT, TOP, ModPalette.TEXT, true);
        for (Row row : layout.rows()) {
            graphics.drawString(font, row.number(), row.textX(), row.y() + TEXT_DROP, ModPalette.TEXT, true);
        }
        graphics.drawString(font, layout.lifespan(), LEFT, layout.lifespanY(), ModPalette.TEXT, true);
        if (layout.pressure() != null) {
            graphics.drawString(font, layout.pressure(), LEFT, layout.pressureY(), ModPalette.SHORT, true);
        }
    }
    //endregion

    private record Key(ApertureData data, BodyData body, SoulData soul, long seconds) {}

    private record Pool(long amount, long refined, long max, int fill, int refinedFill, int ring) {

        String number() { return ModDisplayText.formatHudPool(amount, max); }
    }

    private record Row(int y, int filled, int refined, int fill, int refinedFill, int ring, int shoulder,
                       String number, int textX) {}

    private record Layout(int barWidth, List<Row> rows, Component header, Component lifespan, int lifespanY,
                          @Nullable Component pressure, int pressureY) {

        static final Layout EMPTY = new Layout(0, List.of(), Component.empty(), Component.empty(), ROWS_TOP, null,
                ROWS_TOP);
    }
}
