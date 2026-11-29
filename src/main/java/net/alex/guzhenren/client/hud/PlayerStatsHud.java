package net.alex.guzhenren.client.hud;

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
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.Stage;
import net.alex.guzhenren.gameplay.body.BodyData;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.soul.SoulData;
import net.alex.guzhenren.gameplay.soul.SoulService;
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
 *   <li>铭牌金色写境界称号，隔两格写资质；措辞取自 {@link ModDisplayText}，与信息命令一致。条下一行写「寿元 86.4
 *       [16岁]」；十绝体压力倒计时时再下一行写朱砂字。</li>
 *   <li>真元条每只空窍一条、不写标签（两窍时上为主空窍），条色取 {@link ApertureSea} 的境界配色；条左端深色段是精炼
 *       真元，与普通真元之间隔一列浪尖色分界线。未开窍或六转以上不画真元条；魂魄条在最下。</li>
 *   <li>数值经 {@link ModDisplayText#formatHudPool} 写全数，米白字加四向 1 像素墨色描边（不用原版阴影）居中压在条上，
 *       描边让银白、亮紫填充上的字也看得清。条宽按五转巅峰满资质真元的读数宽定长，所有条同宽、只按比例填充；读数更
 *       宽（命令改出的超大魂魄）时各条一起加宽。</li>
 *   <li>内容只取决于空窍、肉身、魂魄附件与压力倒计时整秒数，仅在 {@link Key} 变化时重建 {@link Layout}，静帧零文字分
 *       配；各条合批一个 {@link SpriteBatch}，分界线与文字合批一个 {@link GuiBatch}。</li>
 * </ul>
 */

public final class PlayerStatsHud {

    public static final PlayerStatsHud INSTANCE = new PlayerStatsHud();

    private PlayerStatsHud() {}

    private static final ResourceLocation BAR_BACKGROUND = Guzhenren.id("hud/stats_bar_background");
    private static final ResourceLocation BAR_FILL = Guzhenren.id("hud/stats_bar_fill");
    private static final int LEFT = 6;
    private static final int TOP = 6;
    private static final int ROWS_TOP = TOP + 11;
    private static final int LINE_PITCH = 10;
    private static final int ROW_PITCH = 14;
    private static final int BAR_HEIGHT = 13;
    private static final int FILL_HEIGHT = BAR_HEIGHT - 2;
    private static final int TEXT_DROP = 3;
    private static final int TEXT_ROOM = 13;
    private static final String HEADER_GAP = "  ";
    private static final long WIDEST_ESSENCE = Aperture.computeMaxEssence(Rank.HIGHEST, Stage.HIGHEST,
            Aperture.MAX_BASE);
    private static final int PLATE_DIM = 0xFFD8CCB8;
    private static final long NO_COUNTDOWN = -1L;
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
        GuiBatch.draw(graphics, () -> {
            drawDividers(graphics, current);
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

        Component title = ModDisplayText.formatRealmTitle(primary);
        int lifespanY = ROWS_TOP + rows.size() * ROW_PITCH + 1;
        Component lifespan = Component.translatable("guzhenren.hud.lifespan",
                ModDisplayText.formatHudLifespan(key.body()));
        Component pressure = key.seconds() == NO_COUNTDOWN ? null
                : Component.translatable("guzhenren.hud.aperture_pressure_cooldown", primary.pressure(),
                ModDisplayText.formatClock(key.seconds()));
        return new Layout(barWidth, rows, title, ModDisplayText.formatHudAptitude(primary, key.body()),
                LEFT + font.width(title) + font.width(HEADER_GAP), lifespan, lifespanY, pressure,
                lifespanY + LINE_PITCH);
    }

    private static List<Pool> getPools(Key key) {
        ApertureData data = key.data();
        List<Pool> pools = new ArrayList<>();
        for (int i = 0; data.hasAperture() && i < data.count(); i++) {
            Aperture pool = data.get(i);
            int[] colors = ApertureSea.getColors(pool);
            if (colors == null) continue;
            long essence = pool.currentEssence();
            pools.add(new Pool(essence, Math.min(pool.distilledEssence(), essence), pool.getMaxEssence(),
                    colors[ApertureSea.MID], colors[ApertureSea.DEEP], colors[ApertureSea.CREST]));
        }
        SoulData soul = key.soul();
        pools.add(new Pool(soul.currentSoul(), 0L, soul.maxSoul(), ModPalette.SOUL, ModPalette.SOUL, ModPalette.SOUL));
        return pools;
    }

    private static int getBarWidth(Font font, List<Pool> pools) {
        int textWidth = font.width(ModDisplayText.formatHudPool(WIDEST_ESSENCE, WIDEST_ESSENCE));
        for (Pool pool : pools) textWidth = Math.max(textWidth, font.width(pool.number()));
        return textWidth + TEXT_ROOM;
    }

    private static List<Row> getRows(Font font, List<Pool> pools, int barWidth) {
        int track = barWidth - 2;
        List<Row> rows = new ArrayList<>(pools.size());
        int y = ROWS_TOP;
        for (Pool pool : pools) {
            String number = pool.number();
            rows.add(new Row(y, fill(pool.amount(), pool.max(), track), fill(pool.refined(), pool.max(), track),
                    pool.fill(), pool.deep(), pool.crest(), number,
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
    //endregion

    //region Drawing [绘制]
    private static void drawBars(SpriteBatch sprites, Layout layout) {
        for (Row row : layout.rows()) {
            sprites.blit(BAR_BACKGROUND, LEFT, row.y(), layout.barWidth(), BAR_HEIGHT);
            sprites.blit(BAR_FILL, LEFT + 1, row.y() + 1, row.filled(), FILL_HEIGHT, row.fill());
            sprites.blit(BAR_FILL, LEFT + 1, row.y() + 1, row.refined(), FILL_HEIGHT, row.deep());
        }
    }

    private static void drawDividers(GuiGraphics graphics, Layout layout) {
        for (Row row : layout.rows()) {
            if (row.refined() <= 0 || row.refined() >= row.filled()) continue;
            int x = LEFT + row.refined();
            graphics.fill(x, row.y() + 1, x + 1, row.y() + 1 + FILL_HEIGHT, row.crest());
        }
    }

    private static void drawText(GuiGraphics graphics, Font font, Layout layout) {
        graphics.drawString(font, layout.title(), LEFT, TOP, ModPalette.ACCENT, true);
        graphics.drawString(font, layout.aptitude(), layout.aptitudeX(), TOP, PLATE_DIM, true);
        for (Row row : layout.rows()) drawOutlined(graphics, font, row.number(), row.textX(), row.y() + TEXT_DROP);
        graphics.drawString(font, layout.lifespan(), LEFT, layout.lifespanY(), PLATE_DIM, true);
        if (layout.pressure() != null) {
            graphics.drawString(font, layout.pressure(), LEFT, layout.pressureY(), ModPalette.SHORT, true);
        }
    }

    private static void drawOutlined(GuiGraphics graphics, Font font, String text, int x, int y) {
        graphics.drawString(font, text, x - 1, y, ModPalette.INK, false);
        graphics.drawString(font, text, x + 1, y, ModPalette.INK, false);
        graphics.drawString(font, text, x, y - 1, ModPalette.INK, false);
        graphics.drawString(font, text, x, y + 1, ModPalette.INK, false);
        graphics.drawString(font, text, x, y, ModPalette.TEXT, false);
    }
    //endregion

    private record Key(ApertureData data, BodyData body, SoulData soul, long seconds) {}

    private record Pool(long amount, long refined, long max, int fill, int deep, int crest) {

        String number() { return ModDisplayText.formatHudPool(amount, max); }
    }

    private record Row(int y, int filled, int refined, int fill, int deep, int crest, String number, int textX) {}

    private record Layout(int barWidth, List<Row> rows, Component title, Component aptitude, int aptitudeX,
                          Component lifespan, int lifespanY, @Nullable Component pressure, int pressureY) {

        static final Layout EMPTY = new Layout(0, List.of(), Component.empty(), Component.empty(), LEFT,
                Component.empty(), ROWS_TOP, null, ROWS_TOP);
    }
}
