package net.alex.guzhenren.item.gu;

import com.google.common.primitives.Ints;
import net.alex.guzhenren.item.gu.killingmove.KillingMoveService;
import net.alex.guzhenren.item.gu.mortal.path.rule.AmplifyBoost;
import net.alex.guzhenren.item.gu.mortal.path.rule.AmplifyBoosts;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/**
 * 凡蛊催动的数值出口：行为与宿主在结算主数值、时长、半径与单次真元时一律经此读取，功倍[Amplify Effect]修饰与杀招
 * [Killing Move]倍数只在这里乘上。
 * <ul>
 *   <li>功倍只看蛊的功倍标签：{@code VALUE} 乘主数值、{@code DURATION} 乘时长、{@code RADIUS} 换半径，且玩家身上的修饰
 *       （{@link AmplifyBoosts#find}）须指向这只蛊；{@code REFUSE} 的蛊永远不受功倍。</li>
 *   <li>杀招倍数（{@code KillingMoveService}）只在杀招开启且该蛊是核心蛊虫时不为 1：主数值与功倍连乘，单次真元另乘。
 *       </li>
 *   <li>{@link #getAmplifier} 给出本次催动搭载的功倍蛊，限时管线据此把它的律道道痕写进效果；扣次不在本类，由
 *       {@code GuUsedEvent} 收尾。</li>
 * </ul>
 */

public final class GuCast {

    private GuCast() {}

    /** 主数值出口：功倍标签为 VALUE 且玩家身上的功倍修饰指向 gu 时 ×N；再乘杀招倍数。 */
    public static float scaleValue(ServerPlayer player, MortalGuItem gu, float base) {
        int factor = KillingMoveService.getValueFactor(player, gu);
        if (gu.getTags().getAmplify() == GuAmplify.VALUE) factor *= getBoostFactor(player, gu);
        return base * factor;
    }

    /** 时长出口：功倍标签为 DURATION 且修饰指向 gu 时 ×N。 */
    public static int scaleDuration(ServerPlayer player, MortalGuItem gu, int baseTicks) {
        if (gu.getTags().getAmplify() != GuAmplify.DURATION) return baseTicks;
        return Ints.saturatedCast((long) baseTicks * getBoostFactor(player, gu));
    }

    /** 半径出口：功倍标签为 RADIUS 且修饰指向 gu 时取 amplified，否则 base。 */
    public static int getRadius(ServerPlayer player, MortalGuItem gu, int base, int amplified) {
        return gu.getTags().getAmplify() == GuAmplify.RADIUS && AmplifyBoosts.find(player, gu) != null
                ? amplified : base;
    }

    /** 单次真元：规格单次价 × 杀招真元倍数；客户端门槛与服务端扣费共用。 */
    public static long getEssenceCost(Player player, MortalGuItem gu) {
        GuProperties properties = gu.getGuProperties();
        long single = properties.isChanneled() ? 0L : properties.getEssenceCost();
        return single * KillingMoveService.getEssenceFactor(player, gu);
    }

    /** 本次催动搭载的功倍蛊（其律道道痕随效果写入）；无修饰为 null。 */
    public static @Nullable MortalGuItem getAmplifier(ServerPlayer player, MortalGuItem gu) {
        if (!gu.canBeAmplified()) return null;

        AmplifyBoost boost = AmplifyBoosts.find(player, gu);
        return boost == null ? null : boost.getAmplifierGu();
    }

    private static int getBoostFactor(Player player, MortalGuItem gu) {
        AmplifyBoost boost = AmplifyBoosts.find(player, gu);
        return boost == null ? 1 : boost.factor();
    }
}
