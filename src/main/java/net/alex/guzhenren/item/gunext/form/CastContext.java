package net.alex.guzhenren.item.gunext.form;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gunext.stack.AmplifyCharge;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 一次主动催动交给下属形态的上下文：催动者、被催动的蛊、它的转数与整行标签；只在服务端构造。
 * <ul>
 *   <li>形态数值的功倍增幅一律经 {@link #scaleAttack}、{@link #scaleShield}、{@link #scaleDuration} 读，它们只在行的功倍
 *       标记等于所问那一项时乘倍数（{@link AmplifyCharge}）；{@link #getAmplifier} 供被增幅的效果写律道道痕。</li>
 *   <li>⚠ 这里只读不扣：增幅次数由功倍引擎在效果生效后扣；带的是转数与标签而非行声明，因为形态包低于行包。</li>
 * </ul>
 */

public record CastContext(ServerPlayer player, ItemStack stack, Rank rank, GuTagSet tags) {

    public float scaleAttack(float base) { return AmplifyCharge.scale(stack, tags.amplify(), GuAmplify.ATTACK, base); }

    public float scaleShield(float base) { return AmplifyCharge.scale(stack, tags.amplify(), GuAmplify.SHIELD, base); }

    public int scaleDuration(int ticks) { return AmplifyCharge.scaleTicks(stack, tags.amplify(), ticks); }

    public @Nullable ResourceLocation getAmplifier() { return AmplifyCharge.getAmplifier(stack, tags.amplify()); }
}
