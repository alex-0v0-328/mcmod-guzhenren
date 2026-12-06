package net.alex.guzhenren.item.gu.mortal.path.light;

import net.alex.guzhenren.item.gu.GuCast;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.mortal.behavior.TimedEffects;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * 小光蛊[Little Light Gu]物品：一转限时需照顾蛊[Tended Gu]，点一次让玩家自己发光。
 * <ul>
 *   <li>催动按注册链扣真元与饱食度（天数类，与其余需照顾蛊同一套规则），生效时给玩家挂 {@code LITTLE_LIGHT} 流派效果
 *       （{@link TimedEffects#grantLight}），时长取注册链声明的基础时长（120 秒）经 {@code GuCast.scaleDuration} 接受功倍
 *       蛊[Amplify Effect Gu]倍增；效果仍在时再点取较晚的到期时刻，不累加。</li>
 *   <li>发光源是玩家自身：流派效果投影出原版药水图标 {@code little_light_gu}，LambDynamicLights 的实体光源配置
 *       （{@code assets/guzhenren/dynamiclights/entity/little_light_gu_player.json}）按该药水效果匹配玩家，亮度 15；
 *       未点亮时拿在手上不发光，没有物品光源配置。</li>
 *   <li>多人可见：{@code TrackedEffectEvents} 把这个药水效果的增删补发给追踪者，别的玩家也看得到这道光。</li>
 *   <li>⚠ 物品栈不记任何点亮状态：到期由流派效果自然结束，熄灭不经物品栈。</li>
 * </ul>
 */

public final class LittleLightGuItem extends TendedGuItem {

    public LittleLightGuItem(GuProperties guProperties) {
        super(guProperties);
    }

    @Override
    protected void applyEffect(ServerPlayer player, ItemStack stack) {
        TimedEffects.grantLight(player, this,
                GuCast.scaleDuration(player, this, guProperties.getDurationTicks()));
    }
}
