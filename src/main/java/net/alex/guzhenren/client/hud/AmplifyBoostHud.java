package net.alex.guzhenren.client.hud;

import net.alex.guzhenren.gameplay.body.ShieldService;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.item.gu.mortal.path.rule.AmplifyBoost;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

/**
 * 快捷栏上方的功倍修饰条：玩家身上有功倍修饰（{@link AmplifyBoost}）时画一条，标题「功倍 ×N 余 K 次」。
 * <ul>
 *   <li>读同步的流派效果附件；填充比例为留存剩余刻数 / 留存总长（{@link AmplifyBoost#getRetentionTicks}），到期或次数
 *       用尽时修饰被移除、条随之消失。</li>
 *   <li>注册在原版氧气条图层之上，叠在资质条、温养条与护盾条之上（{@link #getStackShift} 按其余条是否显示逐层抬高）。
 *       </li>
 *   <li>标题只在倍数或次数变化时重建，静帧不分配文字。</li>
 * </ul>
 */

public final class AmplifyBoostHud extends HotbarHud {

    public static final AmplifyBoostHud INSTANCE = new AmplifyBoostHud();

    private AmplifyBoostHud() {}

    private static final String CAPTION = "guzhenren.hud.amplify_boost";
    private static final int FILL = 0xFFFFD54F;
    private int captionFactor = -1;
    private int captionUses = -1;
    private Component caption = Component.empty();

    @Override
    public void render(@NotNull GuiGraphics graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.options.hideGui || player.isSpectator()) return;

        PathEffect<AmplifyBoost> worn = PathEffectService.find(player, ModPathEffectTypes.AMPLIFY_BOOST);
        long now = player.level().getGameTime();
        if (worn == null || worn.hasRunOut(now)) return;

        AmplifyBoost boost = worn.payload();
        int total = Math.max(1, boost.getRetentionTicks());
        int stacked = (ChargeHud.isAtHotbar(player) ? 1 : 0) + (NourishHud.isShowing(player) ? 1 : 0)
                + (ShieldService.isUp(player) ? 1 : 0);
        draw(graphics, minecraft, HOTBAR, getBarLeft(minecraft),
                getBarTop(minecraft) - stacked * getStackShift(minecraft), worn.getTicksLeft(now) / (float) total,
                FILL, getCaption(boost.factor(), boost.usesLeft()));
    }

    private Component getCaption(int factor, int uses) {
        if (factor != captionFactor || uses != captionUses) {
            caption = Component.translatable(CAPTION, factor, uses);
            captionFactor = factor;
            captionUses = uses;
        }
        return caption;
    }
}
