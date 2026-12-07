package net.alex.guzhenren.item.gunext.engine.amplify;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.stack.AmplifyCharge;
import net.alex.guzhenren.item.gunext.stack.RefinedGuState;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 功倍引擎：功倍蛊[Amplify Effect Gu]把增幅（{@link AmplifyCharge}，组件 {@code amplify_charge}）挂到目标蛊上、目标每次
 * 催动后扣次的唯一入口；倍数、次数与读数的纯逻辑都在 {@link AmplifyCharge}，这里只管资格、挂与扣。
 * <ul>
 *   <li>{@link #canAttach} 是客户端轮盘与服务端共用的资格判定：目标是凡蛊、已炼化（一次性蛊免炼化，主会话裁定 Q7）、
 *       有功倍标记且该标记有增幅次数、转数不高于功倍蛊、身上没有未用完的增幅（不可重挂）。纯参数重载供单测。</li>
 *   <li>⚠ 「只认快捷栏、不认主手的功倍蛊自身」归轮盘输入与服务端入口把关，不在这里。</li>
 *   <li>{@link #attach} 在功倍蛊生效时调用：倍数 = 功倍蛊转数，次数按目标标记与养蛊，另存功倍蛊物品 ID 供被增幅的效果
 *       写律道道痕；功倍蛊或目标不合格返回 {@code false} 且不写。</li>
 *   <li>{@link #consume} 由催动流程在带功倍标记的蛊每次催动生效后调用一次（攻击增幅发一刃扣 1，落空也算，主会话裁定
 *       Q5）；扣到 0 移除组件，没挂增幅的什么也不做。</li>
 * </ul>
 */

public final class AmplifyEngine {

    private AmplifyEngine() {}

    public static boolean canAttach(Rank amplifierRank, ItemStack target) {
        GuRow row = GuRow.of(target);
        return row != null && canAttach(amplifierRank, row.getRank(), row.getTags(), RefinedGuState.isRefined(target),
                AmplifyCharge.get(target));
    }

    public static boolean canAttach(Rank amplifierRank, Rank targetRank, GuTagSet targetTags, boolean refined,
                                    @Nullable AmplifyCharge current) {
        boolean ready = refined || targetTags.raise() == GuRaise.SINGLE_USE;
        return ready && AmplifyCharge.getUses(targetTags.amplify(), targetTags.raise()) > 0
                && AmplifyCharge.canAttach(amplifierRank, targetRank, targetTags.amplify(), current);
    }

    public static boolean attach(ItemStack amplifier, ItemStack target) {
        GuRow amplifierRow = GuRow.of(amplifier);
        GuRow targetRow = GuRow.of(target);
        if (amplifierRow == null || amplifierRow.getType() != GuType.AMPLIFY || targetRow == null) return false;
        if (!canAttach(amplifierRow.getRank(), target)) return false;

        target.set(ModDataComponents.AMPLIFY_CHARGE, AmplifyCharge.create(amplifierRow.getRank(),
                targetRow.getAmplify(), targetRow.getRaise(), BuiltInRegistries.ITEM.getKey(amplifier.getItem())));
        return true;
    }

    public static void consume(ItemStack stack) {
        AmplifyCharge charge = AmplifyCharge.get(stack);
        if (charge == null) return;

        AmplifyCharge next = charge.consume();
        if (next == null) {
            stack.remove(ModDataComponents.AMPLIFY_CHARGE);
        } else {
            stack.set(ModDataComponents.AMPLIFY_CHARGE, next);
        }
    }
}
