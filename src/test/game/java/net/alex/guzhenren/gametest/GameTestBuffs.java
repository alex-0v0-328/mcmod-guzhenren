package net.alex.guzhenren.gametest;

import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.timed.TimedBuff;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.mortal.behavior.TimedEffects;
import net.alex.guzhenren.item.gu.mortal.path.rule.AmplifyBoost;
import net.alex.guzhenren.item.gu.mortal.path.rule.AmplifyBoosts;
import net.alex.guzhenren.item.gu.mortal.path.rule.AmplifyEffectGuItem;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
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
 * GameTest 共用的限时增益与功倍修饰夹具。
 * <ul>
 *   <li>限时增益经 {@link TimedEffects#grantBuff} 挂上真值（限时增益流派效果），原版药水图标随之投影；规则只读真值，因
 *       此场景不得直接 {@code addEffect} 图标造势。时长按传入的刻数原样挂上，不经功倍。</li>
 *   <li>功倍修饰只经轮盘入口 {@link AmplifyEffectGuItem#castOn} 挂上（挂载本身包内可见）：功倍蛊放进选中格、目标蛊放进
 *       其后一格，走正常宿主流程付一次真元与 1 次饱食度；{@link #amplify} 原样交回结果供拒绝场景断言，
 *       {@link #amplified} 为严格版。</li>
 *   <li>⚠ 功倍蛊照常收真元：调用方先让玩家开窍到付得起其单次真元的转数（如 {@code GameTestGu.awakened}）。</li>
 * </ul>
 */

final class GameTestBuffs {

    private GameTestBuffs() {}

    /** 以五转全力以赴蛊[All-Out Effort Gu]挂上档位 {@code tier} 的全力以赴增益。 */
    static void allOut(ServerPlayer player, int tier, int ticks) {
        grant(player, (MortalGuItem) ModItems.ALL_OUT_EFFORT_GU_5.get(), ModEffects.ALL_OUT_EFFORT_GU, tier, ticks);
    }

    /** 以三转力气蛊[Strength Qi Gu]挂上力气增益。 */
    static void strengthQi(ServerPlayer player, int ticks) {
        grant(player, (MortalGuItem) ModItems.STRENGTH_QI_GU_3.get(), ModEffects.STRENGTH_QI_GU, 0, ticks);
    }

    static void grant(ServerPlayer player, MortalGuItem gu, Holder<MobEffect> effect, int amplifier, int ticks) {
        TimedEffects.grantBuff(player, gu, effect, amplifier, ticks);
    }

    /** 摘除该药水效果对应的限时增益流派效果（图标随之撤下）。 */
    static void end(ServerPlayer player, Holder<MobEffect> effect) {
        PathEffectService.remove(player, found -> found.payload() instanceof TimedBuff buff && buff.is(effect));
    }

    /**
     * 把 {@code amplifier} 放进选中格、{@code target} 放进其后一格，经轮盘入口催动功倍蛊；返回此刻指向目标蛊的修饰，被
     * 拒为 {@code null}。选中格不变。
     */
    static @Nullable AmplifyBoost amplify(ServerPlayer player, ItemStack amplifier, ItemStack target) {
        assertTrue(target.getItem() instanceof MortalGuItem, () -> target + " is no mortal Gu");
        Inventory inventory = player.getInventory();
        int slot = getNextHotbarSlot(inventory);
        inventory.setItem(slot, target);
        player.setItemInHand(InteractionHand.MAIN_HAND, amplifier);
        AmplifyEffectGuItem.castOn(player, slot);
        return AmplifyBoosts.find(player, (MortalGuItem) target.getItem());
    }

    /**
     * 严格版 {@link #amplify}：饱食写满的 {@code amplifier} 给 {@code target}（需照顾蛊写满饱食，一次性蛊原样）挂上修
     * 饰，再把选中格切到目标蛊使它成为主手；没挂上即失败。返回主手的目标蛊物品栈。
     */
    static ItemStack amplified(ServerPlayer player, Item amplifier, Item target) {
        ItemStack driven = target instanceof TendedGuItem ? GameTestGu.refined(target) : new ItemStack(target);
        assertNotNull(amplify(player, GameTestGu.refined(amplifier), driven),
                () -> amplifier + " put no boost on " + target);
        player.getInventory().selected = getNextHotbarSlot(player.getInventory());
        return driven;
    }

    private static int getNextHotbarSlot(Inventory inventory) {
        return (inventory.selected + 1) % Inventory.getSelectionSize();
    }
}
