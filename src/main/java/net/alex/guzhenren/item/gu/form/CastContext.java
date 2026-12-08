package net.alex.guzhenren.item.gu.form;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.item.gu.stack.AmplifyCharge;
import net.alex.guzhenren.item.gu.tag.GuAmplify;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 一次主动催动交给下属形态的上下文：催动者、被催动的蛊、它的转数与整行标签，以及原地催动带的一个整数参数；只在服务端
 * 构造。
 * <ul>
 *   <li>形态数值的功倍增幅一律经 {@link #scaleAttack}、{@link #scaleShield}、{@link #scaleDuration} 读，它们只在行的功倍
 *       标记等于所问那一项时乘倍数（{@link AmplifyCharge}）；{@link #getAmplifier} 供被增幅的效果写律道道痕。</li>
 *   <li>{@link #scaleDuration} 是限时效果时长的唯一出口：行带 {@code bonus/duration} 时，在功倍乘过之后再加催动者肉体上
 *       永久道痕的固定加时（{@code PathStrengthService.getDurationBonus}，现只有青牛劳力 +10 秒），不随倍数放大；形态不
 *       得自己再读。</li>
 *   <li>参数 {@code argument} 由客户端意图经催动流程的原地入口传入，含义归形态：功倍轮盘为快捷栏格、月刃为锁定目标的实体
 *       ID、元老蛊取出为组数；按住、轻点、灌注与被动都没有参数，记 {@link #NO_ARGUMENT}。⚠ 参数来自客户端，形态须在
 *       {@code check} 或 {@code apply} 里复验，不得直接信任。</li>
 *   <li>⚠ 这里只读不扣：增幅次数由功倍引擎在效果生效后扣；带的是转数与标签而非行声明，因为形态包低于行包。</li>
 * </ul>
 */

public record CastContext(ServerPlayer player, ItemStack stack, Rank rank, GuTagSet tags, int argument) {

    public static final int NO_ARGUMENT = -1;

    public boolean hasArgument() { return argument != NO_ARGUMENT; }

    public float scaleAttack(float base) { return AmplifyCharge.scale(stack, tags.amplify(), GuAmplify.ATTACK, base); }

    public float scaleShield(float base) { return AmplifyCharge.scale(stack, tags.amplify(), GuAmplify.SHIELD, base); }

    public int scaleDuration(int ticks) {
        int scaled = AmplifyCharge.scaleTicks(stack, tags.amplify(), ticks);
        return tags.bonusDuration() ? scaled + PathStrengthService.getDurationBonus(player) : scaled;
    }

    public @Nullable ResourceLocation getAmplifier() { return AmplifyCharge.getAmplifier(stack, tags.amplify()); }
}
