package net.alex.guzhenren.item.gu.mortal.behavior;

import net.alex.guzhenren.effect.timed.CrashGuEffect;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.strength.BeastStrengthBuff;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
import net.alex.guzhenren.gameplay.path.timed.TimedBuff;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gu.GuBehavior;
import net.alex.guzhenren.item.gu.GuCast;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 即时增益行为：为玩家赋予指定类型与等级的限时流派增益（{@link TimedEffects#grantBuff}），时长一律取蛊虫注册链声
 * 明的基础时长。
 * <ul>
 *   <li>挂载本行为的需照顾蛊[Tended Gu]均为限时形态：基础时长经 {@code GuCast.scaleDuration} 接受功倍蛊[Amplify Effect
 *       Gu]倍增，本次搭载的功倍蛊律道点数随效果写入；物品冷却等于基础时长，具体蛊虫名单见 wiki《蛊虫条目》。</li>
 *   <li>兽力类增益（{@link BeastStrengthBuff}）在催动前先经 {@link MarkInterference#check} 检查是否受人力钧力流派互斥拦
 *       截；当玩家身上已有同种药水效果且等级高于本蛊时拒绝催动（避免低转蛊白白扣费），等级相同或更低时则刷新或覆盖旧效
 *       果及其道痕[Path Marks]点数。</li>
 *   <li>效果仍在时再次催动同等级增益取剩余与新增中较长者（{@link #getNextDuration}），不累加；兽力与横冲系增益还会额外
 *       加上玩家所持永久兽力的时长加成（{@link PathStrengthService#getDurationBonus}，如青牛加 10 秒，不吃功倍），而力气
 *       蛊[Strength Qi Gu]不吃该加成。</li>
 *   <li>⚠ 复用本行为的多只蛊虫各自在 {@code GuProperties} 中独立声明补食标签，共用行为不代表共用食谱。</li>
 * </ul>
 */

public record TimedBuffBehavior(Holder<MobEffect> buff, int amplifier) implements GuBehavior {

    public TimedBuffBehavior(Holder<MobEffect> buff) { this(buff, 0); }

    @Override
    public @Nullable Refusal checkEffect(MortalGuItem gu, Player player, ItemStack stack) {
        if (buff.value() instanceof BeastStrengthBuff) {
            Refusal interference = MarkInterference.check(player, StrengthPathBranch.BEAST_STRENGTH_PHANTOM);
            if (interference != null) return interference;
        }

        PathEffect<TimedBuff> current = TimedEffects.findBuff(player, buff);
        return current != null && current.payload().amplifier() > amplifier
                ? new Refusal(Refusal.EFFECT_ACTIVE) : null;
    }

    @Override
    public void applyEffect(MortalGuItem gu, ServerPlayer player, ItemStack stack) {
        PathEffect<TimedBuff> current = TimedEffects.findBuff(player, buff);
        if (current != null && amplifier < current.payload().amplifier()) return;

        int added = GuCast.scaleDuration(player, gu, gu.getGuProperties().getDurationTicks())
                + (takesDurationBonus(buff.value()) ? PathStrengthService.getDurationBonus(player) : 0);
        int duration = current == null ? added : getNextDuration(TimedEffects.getBuffTicksLeft(player, buff),
                current.payload().amplifier(), added, amplifier);
        TimedEffects.grantBuff(player, gu, buff, amplifier, duration);
    }

    static boolean takesDurationBonus(MobEffect effect) {
        return effect instanceof BeastStrengthBuff || effect instanceof CrashGuEffect;
    }

    static int getNextDuration(int currentDuration, int currentAmplifier, int addedDuration, int addedAmplifier) {
        if (addedAmplifier < currentAmplifier) return currentDuration;
        if (addedAmplifier > currentAmplifier) return addedDuration;
        return Math.max(currentDuration, addedDuration);
    }
}
