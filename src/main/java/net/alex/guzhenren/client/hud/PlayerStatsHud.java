package net.alex.guzhenren.client.hud;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.client.ApertureSea;
import net.alex.guzhenren.client.GuiBatch;
import net.alex.guzhenren.client.ModPalette;
import net.alex.guzhenren.client.SpriteBatch;
import net.alex.guzhenren.client.screen.Widgets;
import net.alex.guzhenren.display.ModDisplayText;
import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.AperturePressureService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.body.BodyData;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.soul.SoulData;
import net.alex.guzhenren.gameplay.soul.SoulService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 左上角玩家状态 HUD（Alex 定）：铭牌两行，其下每个资源池一行「标签 + 定长条 + 当前 / 上限」。
 * <ul>
 *   <li>注册在原版快捷栏图层之上（{@link net.alex.guzhenren.client.event.ClientEvents}），在 {@code hideGui}、旁观模
 *       式或 F3 调试界面开启时隐藏。</li>
 *   <li>铭牌第一行金色写境界称号，第二行写资质与寿元（凡人只写寿元）；措辞取自 {@link ModDisplayText}，与信息命令一
 *       致。</li>
 *   <li>真元条每只空窍一行，条色取 {@link ApertureSea} 的境界配色；条左端深色段是精炼真元，与普通真元之间隔一列浪尖色
 *       分界线。一只空窍时标「真元」，两只时标「第一空窍」「第二空窍」且各条右移对齐；未开窍或六转以上不画真元条。魂
 *       魄条在真元条之下；十绝体压力倒计时时最下加一行朱砂字。</li>
 *   <li>条宽固定 {@value #BAR_WIDTH} 像素，只按比例填充，数值再大也不变形（有余量时至少填 1 列）；数字写在条右而不压
 *       在条上（三转银白条上米白字看不清），大数经 {@link ModDisplayText#formatHudPool} 缩写成万、亿。</li>
 *   <li>内容只取决于空窍、肉身、魂魄附件与压力倒计时整秒数，仅在 {@link Key} 变化时重建 {@link Layout}，静帧零文字分
 *       配；各条合批一个 {@link SpriteBatch}，分界线与文字合批一个 {@link GuiBatch}。</li>
 * </ul>
 */

public final class PlayerStatsHud {

    public static final PlayerStatsHud INSTANCE = new PlayerStatsHud();

    private PlayerStatsHud() {}

    private static final int LEFT = 6;
    private static final int TOP = 6;
    private static final int DETAIL_Y = TOP + 10;
    private static final int ROWS_TOP = TOP + 22;
    private static final int ROW_PITCH = 10;
    private static final int LABEL_SHORT = 21;
    private static final int LABEL_LONG = 39;
    private static final int BAR_WIDTH = 66;
    private static final int BAR_HEIGHT = 7;
    private static final int TRACK = BAR_WIDTH - 2;
    private static final int NUMBER_GAP = 4;
    private static final int PLATE_DIM = 0xFFD8CCB8;
    private static final Component ESSENCE = Component.translatable("guzhenren.screen.label.essence");
    private static final Component SOUL = Component.translatable("guzhenren.screen.label.soul");
    private static final long NO_COUNTDOWN = -1L;
    private @Nullable Key cachedKey;
    private Layout layout = Layout.EMPTY;

    public void render(@NotNull GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui) return;
        if (player.isSpectator() || minecraft.getDebugOverlay().showDebugScreen()) return;

        Font font = minecraft.font;
        Layout current = getLayout(player);
        SpriteBatch.draw(graphics, sprites -> drawBars(sprites, current));
        GuiBatch.draw(graphics, () -> {
            drawDividers(graphics, current);
            drawText(graphics, font, current);
        });
    }

    private Layout getLayout(LocalPlayer player) {
        ApertureData data = ApertureService.get(player);
        BodyData body = BodyService.get(player);
        boolean counting = body.isExtreme() && isCountingDown(data.getPrimary());
        long seconds = counting
                ? ModDisplayText.getCountdownSeconds(AperturePressureService.getRemainingTicks(player))
                : NO_COUNTDOWN;
        Key key = new Key(data, body, SoulService.get(player), seconds);
        if (!key.equals(cachedKey)) {
            layout = build(key);
            cachedKey = key;
        }
        return layout;
    }

    private static boolean isCountingDown(Aperture aperture) {
        return aperture.pressure() == Aperture.PRESSURE_COUNTDOWN_START && aperture.pressureDeadlineTick() > 0L;
    }

    //region Layout [布局]
    private static Layout build(Key key) {
        ApertureData data = key.data();
        Aperture primary = data.getPrimary();
        boolean twin = data.hasAperture() && data.count() > 1;
        List<Row> rows = new ArrayList<>();
        int y = ROWS_TOP;
        for (int i = 0; data.hasAperture() && i < data.count(); i++) {
            Aperture pool = data.get(i);
            int[] colors = ApertureSea.getColors(pool);
            if (colors == null) continue;
            long max = pool.getMaxEssence();
            long essence = pool.currentEssence();
            rows.add(new Row(y, twin ? ModDisplayText.formatApertureName(i + 1) : ESSENCE, fill(essence, max),
                    fill(Math.min(pool.distilledEssence(), essence), max), colors[ApertureSea.MID],
                    colors[ApertureSea.DEEP], colors[ApertureSea.CREST], ModDisplayText.formatHudPool(essence, max)));
            y += ROW_PITCH;
        }
        SoulData soul = key.soul();
        rows.add(new Row(y, SOUL, fill(soul.currentSoul(), soul.maxSoul()), 0, ModPalette.SOUL, ModPalette.SOUL,
                ModPalette.SOUL, ModDisplayText.formatHudPool(soul.currentSoul(), soul.maxSoul())));
        y += ROW_PITCH;

        Component lifespan = Component.translatable("guzhenren.hud.lifespan",
                ModDisplayText.formatHudLifespan(key.body()));
        Component detail = data.hasAperture()
                ? Component.empty().append(ModDisplayText.formatHudAptitude(primary, key.body())).append(" · ")
                .append(lifespan)
                : lifespan;
        Component pressure = key.seconds() == NO_COUNTDOWN ? null
                : Component.translatable("guzhenren.hud.aperture_pressure_cooldown", primary.pressure(),
                ModDisplayText.formatClock(key.seconds()));
        return new Layout(LEFT + (twin ? LABEL_LONG : LABEL_SHORT), rows, ModDisplayText.formatRealmTitle(primary),
                detail, pressure, y + 1);
    }

    /** 填充列数：0 至 {@link #TRACK}，有余量时至少 1 列。 */
    static int fill(long amount, long max) {
        if (amount <= 0L || max <= 0L) return 0;
        return Math.clamp(Math.round(TRACK * (amount / (double) max)), 1, TRACK);
    }
    //endregion

    //region Drawing [绘制]
    private static void drawBars(SpriteBatch sprites, Layout layout) {
        for (Row row : layout.rows()) {
            Widgets.drawBar(sprites, layout.barX(), row.y() + 1, BAR_WIDTH, BAR_HEIGHT, row.filled(), row.fill());
            sprites.blit(Widgets.BAR_FILL, layout.barX() + 1, row.y() + 2, row.refined(), BAR_HEIGHT - 2, row.deep());
        }
    }

    private static void drawDividers(GuiGraphics graphics, Layout layout) {
        for (Row row : layout.rows()) {
            if (row.refined() <= 0 || row.refined() >= row.filled()) continue;
            int x = layout.barX() + row.refined();
            graphics.fill(x, row.y() + 2, x + 1, row.y() + BAR_HEIGHT, row.crest());
        }
    }

    private static void drawText(GuiGraphics graphics, Font font, Layout layout) {
        graphics.drawString(font, layout.title(), LEFT, TOP, ModPalette.ACCENT, true);
        graphics.drawString(font, layout.detail(), LEFT, DETAIL_Y, PLATE_DIM, true);
        int numberX = layout.barX() + BAR_WIDTH + NUMBER_GAP;
        for (Row row : layout.rows()) {
            graphics.drawString(font, row.label(), LEFT, row.y(), PLATE_DIM, true);
            graphics.drawString(font, row.number(), numberX, row.y(), ModPalette.TEXT, true);
        }
        if (layout.pressure() != null) {
            graphics.drawString(font, layout.pressure(), LEFT, layout.pressureY(), ModPalette.SHORT, true);
        }
    }
    //endregion

    private record Key(ApertureData data, BodyData body, SoulData soul, long seconds) {}

    private record Row(int y, Component label, int filled, int refined, int fill, int deep, int crest,
                       Component number) {}

    private record Layout(int barX, List<Row> rows, Component title, Component detail, @Nullable Component pressure,
                          int pressureY) {

        static final Layout EMPTY = new Layout(LEFT + LABEL_SHORT, List.of(), Component.empty(), Component.empty(),
                null, ROWS_TOP);
    }
}
