package net.alex.guzhenren.gametest;

import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.timed.TimedBuff;
import net.alex.guzhenren.item.gu.engine.amplify.AmplifyEngine;
import net.alex.guzhenren.item.gu.engine.cast.CastFlow;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.stack.AmplifyCharge;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * GameTest 共用的限时增益与功倍增幅夹具。
 * <ul>
 *   <li>限时增益经 {@code GameTestGu.grantBuff}（即 {@code TimedEffects.grantBuff}）挂上真值（限时增益流派效果），原版药水
 *       图标随之投影；规则只读真值，因此场景不得直接 {@code addEffect} 图标造势。时长按传入的刻数原样挂上，不经功倍。</li>
 *   <li>功倍增幅（{@link AmplifyCharge}）挂在目标蛊物品栈上。布置一律经 {@link AmplifyEngine#attach} 直挂：{@link #attach}
 *       原样交回结果供拒绝场景断言，{@link #amplified} 为严格版；两者都不付真元、不记次、不记冷却。</li>
 *   <li>{@link #amplify} 走真实轮盘入口（{@code CastFlow.castInPlace(玩家, 主手, GuType.AMPLIFY, 格号)}），照常付真元、记
 *       1 次饱食度与冷却，只供功倍蛊[Amplify Effect Gu]自己的 GameTest 验入口本身。⚠ 调用方先让玩家开窍到付得起其单次
 *       真元的转数（如 {@code GameTestGu.awakened}），并清掉上一次催动留下的功倍形态冷却。</li>
 * </ul>
 */

final class GameTestBuffs {

    private GameTestBuffs() {}

    /** 以五转全力以赴蛊[All-Out Effort Gu]挂上档位 {@code tier} 的全力以赴增益。 */
    static void allOut(ServerPlayer player, int tier, int ticks) {
        GameTestGu.grantBuff(player, ModItems.ALL_OUT_EFFORT_GU_5.get(), ModEffects.ALL_OUT_EFFORT_GU, tier, ticks);
    }

    /** 以三转力气蛊[Strength Qi Gu]挂上力气增益。 */
    static void strengthQi(ServerPlayer player, int ticks) {
        GameTestGu.grantBuff(player, ModItems.STRENGTH_QI_GU_3.get(), ModEffects.STRENGTH_QI_GU, 0, ticks);
    }

    /** 摘除该药水效果对应的限时增益流派效果（图标随之撤下）。 */
    static void end(ServerPlayer player, Holder<MobEffect> effect) {
        PathEffectService.remove(player, found -> found.payload() instanceof TimedBuff buff && buff.is(effect));
    }

    /** 经功倍引擎把 {@code amplifier} 的增幅直挂到 {@code target} 上；返回挂上的增幅，不合格为 {@code null} 且不写。 */
    static @Nullable AmplifyCharge attach(ItemStack amplifier, ItemStack target) {
        return AmplifyEngine.attach(amplifier, target) ? AmplifyCharge.get(target) : null;
    }

    /**
     * 严格版 {@link #attach}：已炼化的 {@code amplifier} 给 {@code target}（已炼化、饱食写满；一次性蛊原样）挂上增幅，没挂上
     * 即失败。布置同轮盘：功倍蛊放进选中格、目标蛊放进其后一格，再把选中格切到目标蛊使它成为主手。返回主手的目标蛊物品栈。
     */
    static ItemStack amplified(ServerPlayer player, Item amplifier, Item target) {
        ItemStack charger = GameTestGu.refined(amplifier);
        ItemStack driven = GameTestGu.refined(target);
        assertNotNull(attach(charger, driven), () -> amplifier + " put no charge on " + target);
        Inventory inventory = player.getInventory();
        int slot = getNextHotbarSlot(inventory);
        player.setItemInHand(InteractionHand.MAIN_HAND, charger);
        inventory.setItem(slot, driven);
        inventory.selected = slot;
        return driven;
    }

    /**
     * 把 {@code amplifier} 放进选中格、{@code target} 放进其后一格，经轮盘入口催动功倍蛊；返回此刻目标蛊上的增幅，被拒（含
     * 主手不是已就绪的功倍蛊、冷却在走）为 {@code null}。选中格不变。
     */
    static @Nullable AmplifyCharge amplify(ServerPlayer player, ItemStack amplifier, ItemStack target) {
        assertTrue(GuRow.of(target) != null, () -> target + " is no mortal Gu");
        Inventory inventory = player.getInventory();
        int slot = getNextHotbarSlot(inventory);
        inventory.setItem(slot, target);
        player.setItemInHand(InteractionHand.MAIN_HAND, amplifier);
        return CastFlow.castInPlace(player, amplifier, GuType.AMPLIFY, slot) ? AmplifyCharge.get(target) : null;
    }

    private static int getNextHotbarSlot(Inventory inventory) {
        return (inventory.selected + 1) % Inventory.getSelectionSize();
    }
}
