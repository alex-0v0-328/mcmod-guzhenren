package net.alex.guzhenren.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.alex.guzhenren.client.GuiBatch;
import net.alex.guzhenren.client.ModPalette;
import net.alex.guzhenren.client.SpriteBatch;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.vault.ApertureStorageMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.jetbrains.annotations.NotNull;

/**
 * 单个空窍的分页存储界面，每页包含 54 个存储槽位。
 * <ul>
 *   <li>主背景与翻页器各使用一个 {@link GuiBatch}，批内严格遵循先精灵图、再填充色、最后文字的绘制顺序。</li>
 *   <li>⚠ 翻页器（上一页、页码、下一页）放在面板左下角外侧，避开顶缘 Inventory Profiles Next 的排序按钮；顶缘仅在
 *       左侧放置 {@code <-} 返回按钮，点击它或按 Esc 会先关闭存储容器再重新打开 B 面板。</li>
 * </ul>
 */

public class ApertureStorageScreen extends AbstractContainerScreen<ApertureStorageMenu> {

    private static final int PAGE_BUTTON_W = 16;
    private static final int PAGE_BUTTON_H = 14;
    private static final int PAGE_LABEL_W = 40;
    private static final int HEADER_RULE_Y = 15;
    private static final int RULE_INSET = 7;
    private static final int TITLE_X_WITH_BACK = 26;
    private static final String LOAD_KEY = "guzhenren.menu.aperture_load";
    private static final Component PREV = Component.literal("<");
    private static final Component NEXT = Component.literal(">");

    public ApertureStorageScreen(ApertureStorageMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 222;
        this.inventoryLabelY = this.imageHeight - 94;
        this.titleLabelX = TITLE_X_WITH_BACK;
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        GuiBatch.draw(graphics, () -> {
            SpriteBatch.draw(graphics, sprites -> {
                Widgets.drawPanel(sprites, x, y, imageWidth, imageHeight);
                int left = x + ApertureStorageMenu.STORAGE_X;
                drawSlotGrid(sprites, left, y + ApertureStorageMenu.STORAGE_Y, ApertureStorageMenu.ROWS);
                drawSlotGrid(sprites, left, y + ApertureStorageMenu.INVENTORY_Y, ApertureStorageMenu.INVENTORY_ROWS);
                drawSlotGrid(sprites, left, y + ApertureStorageMenu.HOTBAR_Y, 1);
            });
            Widgets.drawRule(graphics, x + RULE_INSET, y + HEADER_RULE_Y, x + imageWidth - RULE_INSET,
                    ModPalette.SURFACE_2);
        });
    }

    private static void drawSlotGrid(SpriteBatch sprites, int left, int top, int rows) {
        Widgets.drawCells(sprites, left, top, ApertureStorageMenu.COLS, rows, ApertureStorageMenu.SLOT);
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, ModPalette.ACCENT, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, ModPalette.LEGEND_TEXT,
                false);
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderPager(graphics, mouseX, mouseY);
        renderTooltip(graphics, mouseX, mouseY);
    }

    private void renderPager(GuiGraphics graphics, int mouseX, int mouseY) {
        boolean prevLive = menu.getPageIndex() > 0;
        boolean nextLive = menu.getPageIndex() + 1 < menu.getPageCount();
        GuiBatch.draw(graphics, () -> {
            SpriteBatch.draw(graphics, sprites -> {
                Widgets.drawBack(sprites, getBackX(), getPagerY(), mouseX, mouseY);
                drawPageButton(sprites, mouseX, mouseY, getPrevX(), prevLive);
                drawPageButton(sprites, mouseX, mouseY, getNextX(), nextLive);
            });

            Widgets.drawBackLabel(graphics, font, getBackX(), getPagerY());
            drawPageGlyph(graphics, getPrevX(), prevLive, PREV);
            drawPageGlyph(graphics, getNextX(), nextLive, NEXT);
            Component page = Component.literal((menu.getPageIndex() + 1) + " / " + menu.getPageCount());
            Widgets.drawCentered(graphics, font, page, getLabelX(), getPagerBottomY(), PAGE_LABEL_W, PAGE_BUTTON_H,
                    ModPalette.TEXT);

            Component load = Component.translatable(LOAD_KEY, menu.getLoad(), ApertureStorageService.MAX_LOAD);
            graphics.drawString(font, load, leftPos + imageWidth - font.width(load), getPagerBottomY() + 1,
                    ModPalette.LEGEND_TEXT, false);
        });
    }

    private void drawPageButton(SpriteBatch sprites, int mouseX, int mouseY, int x, boolean live) {
        boolean hover = live && isInPageButton(mouseX, mouseY, x);
        Widgets.drawButton(sprites, x, getPagerBottomY(), PAGE_BUTTON_W, PAGE_BUTTON_H, live, hover);
    }

    private void drawPageGlyph(GuiGraphics graphics, int x, boolean live, Component glyph) {
        Widgets.drawButtonLabel(graphics, font, glyph, x, getPagerBottomY(), PAGE_BUTTON_W, PAGE_BUTTON_H, live);
    }

    private int getPagerY() { return topPos + 3; }

    private int getPagerBottomY() { return topPos + imageHeight + 4; }

    private int getBackX() { return leftPos + 7; }

    private int getPrevX() { return leftPos + 7; }

    private int getLabelX() { return getPrevX() + PAGE_BUTTON_W; }

    private int getNextX() { return getLabelX() + PAGE_LABEL_W; }

    private boolean isInPageButton(double mouseX, double mouseY, int x) {
        return Widgets.isOver(mouseX, mouseY, x, getPagerBottomY(), PAGE_BUTTON_W, PAGE_BUTTON_H);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE) return Widgets.openInfo(this, true);
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (Widgets.isOverBack(mouseX, mouseY, getBackX(), getPagerY())) return Widgets.openInfo(this);
            if (isInPageButton(mouseX, mouseY, getPrevX())) {
                return Widgets.clickMenuButton(menu.containerId, ApertureStorageMenu.BUTTON_PREV);
            }
            if (isInPageButton(mouseX, mouseY, getNextX())) {
                return Widgets.clickMenuButton(menu.containerId, ApertureStorageMenu.BUTTON_NEXT);
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
