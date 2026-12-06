package net.alex.guzhenren.item.gu.mortal.behavior;

import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.body.SkinService;
import net.alex.guzhenren.item.gu.GuCast;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;

/**
 * 皮蛊炼体行为：涵盖限时的玉皮蛊[Jade Skin Gu]、白玉蛊[White Jade Gu]与永久的铜皮蛊[Bronze Skin Gu]、
 * 铁皮蛊[Iron Skin Gu]。
 * <ul>
 *   <li>限时时长取蛊虫注册链声明的基础时长，时长为 0 即永久皮；⚠ 限时皮必须声明正数时长、永久皮必须声明 0，注册期经
 *       {@link #validate} 校验，不符即抛异常点名该蛊。</li>
 *   <li>通过 {@link BodyService#wearSkin} 写入皮肤后立即调用 {@link SkinService#tickSkin} 投影状态，使 HUD 无需等待下一
 *       轮心跳即可显示玉皮；减伤、倒计时与受击闪光均随本次写入生效。</li>
 *   <li>功倍蛊[Amplify Effect Gu]仅倍增限时皮的持续时长（{@code GuCast.scaleDuration}），永久皮不接受功倍；
 *       {@link TimedEffects} 通过检索本行为反查赋予当前限时皮的蛊虫。</li>
 * </ul>
 */

public final class SkinBehavior extends TemperingBehavior<Skin> {

    public SkinBehavior(Skin skin) {
        super(skin);
    }

    @Override
    protected @NotNull Skin getWorn(Player player) { return BodyService.getSkin(player); }

    @Override
    public void validate(GuProperties properties, String id) {
        if (getGrade().isTimed() != properties.getDurationTicks() > 0) {
            throw new IllegalStateException("Gu '%s' wears %s but declares %s".formatted(id, getGrade(),
                    getGrade().isTimed() ? "no duration" : "a duration"));
        }
    }

    @Override
    protected void temper(MortalGuItem gu, ServerPlayer player) {
        int baseTicks = gu.getGuProperties().getDurationTicks();
        int ticks = baseTicks > 0 ? GuCast.scaleDuration(player, gu, baseTicks) : 0;
        BodyService.wearSkin(player, getGrade(), ticks);
        if (baseTicks > 0) TimedEffects.markSkinAmplified(player, gu);
        SkinService.tickSkin(player);
    }
}
