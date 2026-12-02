package net.alex.guzhenren.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import net.alex.guzhenren.client.GuiBatch;
import net.alex.guzhenren.client.ModPalette;
import net.alex.guzhenren.client.SpriteBatch;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.vault.VitalGuMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * 单个空窍的本命蛊[Vital Gu]界面：居中一个本命格，其下是本命蛊名与空窍负担，再下是玩家背包。
 * <ul>
 *   <li>界面尺寸与全部格位读 {@link VitalGuMenu} 的常量，框外不放任何槽位（原因见该类）。</li>
 *   <li>顶缘左侧 {@code <-} 返回按钮与 Esc 一样，先关闭容器再重新打开 B 面板；背景整块一个 {@link GuiBatch}，精灵图先于
 *       分隔线。</li>
 * </ul>
 */

public class VitalGuScreen extends AbstractContainerScreen<VitalGuMenu> {

    private static final int HEADER_RULE_Y = 15;
    private static final int RULE_INSET = 7;
    private static final int TITLE_X_WITH_BACK = 26;
    private static final int NAME_Y = 45;
    private static final int LOAD_Y = 56;
    private static final int BACK_X = 7;
    private static final int BACK_Y = 3;
    private static final String LOAD_KEY = "guzhenren.menu.aperture_load";

    public VitalGuScreen(VitalGuMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = VitalGuMenu.WIDTH;
        this.imageHeight = VitalGuMenu.HEIGHT;
        this.inventoryLabelY = VitalGuMenu.INVENTORY_Y - 11;
        this.titleLabelX = TITLE_X_WITH_BACK;
    }

    @Override
    protected void renderBg(@NotNull GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos;
        int y = topPos;
        GuiBatch.draw(graphics, () -> {
            SpriteBatch.draw(graphics, sprites -> {
                Widgets.drawPanel(sprites, x, y, imageWidth, imageHeight);
                int left = x + VitalGuMenu.INVENTORY_X;
                Widgets.drawCells(sprites, left, y + VitalGuMenu.INVENTORY_Y, Inventory.getSelectionSize(), 3,
                        VitalGuMenu.SLOT);
                Widgets.drawCells(sprites, left, y + VitalGuMenu.HOTBAR_Y, Inventory.getSelectionSize(), 1,
                        VitalGuMenu.SLOT);
                Widgets.drawCell(sprites, Widgets.SLOT_CORE, x + VitalGuMenu.VITAL_X, y + VitalGuMenu.VITAL_Y);
            });
            Widgets.drawRule(graphics, x + RULE_INSET, y + HEADER_RULE_Y, x + imageWidth - RULE_INSET,
                    ModPalette.SURFACE_2);
        });
    }

    @Override
    protected void renderLabels(@NotNull GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.drawString(font, title, titleLabelX, titleLabelY, ModPalette.ACCENT, false);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, ModPalette.LEGEND_TEXT,
                false);
        ItemStack vital = menu.getSlot(VitalGuMenu.VITAL_SLOT).getItem();
        if (!vital.isEmpty()) {
            Widgets.centered(graphics, font, vital.getHoverName(), 0, imageWidth, NAME_Y, ModPalette.TEXT);
        }
        Component load = Component.translatable(LOAD_KEY, menu.getLoad(), ApertureStorageService.MAX_LOAD);
        Widgets.centered(graphics, font, load, 0, imageWidth, LOAD_Y, ModPalette.LEGEND_TEXT);
    }

    @Override
    public void render(@NotNull GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        GuiBatch.draw(graphics, () -> {
            SpriteBatch.draw(graphics, sprites -> Widgets.drawBack(sprites, getBackX(), getBackY(), mouseX, mouseY));
            Widgets.drawBackLabel(graphics, font, getBackX(), getBackY());
        });
        renderTooltip(graphics, mouseX, mouseY);
    }

    private int getBackX() { return leftPos + BACK_X; }

    private int getBackY() { return topPos + BACK_Y; }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE) return Widgets.openInfo(this, true);
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && Widgets.isOverBack(mouseX, mouseY, getBackX(), getBackY())) return Widgets.openInfo(this);
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
