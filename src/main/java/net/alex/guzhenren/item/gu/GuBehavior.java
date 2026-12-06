package net.alex.guzhenren.item.gu;

import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 凡蛊（{@link MortalGuItem}）的单条可组合行为接口：封装生效门槛与实际效果。
 * <ul>
 *   <li>接口方法全部提供默认空实现，具体行为仅覆写自身关心的钩子；每只凡蛊由生命周期宿主（{@link OneShotGuItem} 或
 *       {@link TendedGuItem}）与注册时按序传入的行为列表组合而成：宿主统一负责炼化、进食、真元与饱食度结算及冷却，
 *       行为不改这些通用规则。</li>
 *   <li>宿主构造器在注册期逐条调 {@link #validate}，行为与规格不搭时启动即报错。</li>
 *   <li>宿主按注册顺序轮询行为列表：{@link #checkEffect} 返回首个非空拒绝原因；{@link #applyEffect} 依次执行全部行
 *       为；{@link #isAutomatic} 任一行为返回 {@code true} 即推导为自动形态；{@link #tickDropped} 在蛊虫作为掉落物时
 *       逐刻调用，可将其移除；{@link #canFitInsideContainerItems} 任一行为返回 {@code false}，蛊虫就装不进收纳袋、
 *       潜影盒等物品容器。</li>
 *   <li>⚠ 行为实现必须保持无状态以便跨多只蛊虫复用：物品栈状态存于数据组件，玩家状态存于各领域服务；行为自身仅持有固定
 *       时长或等级常量，通用数值通过宿主读取 {@link GuProperties}；外部代码统一通过 {@link MortalGuItem#getBehavior} 查
 *       询行为，不按物品子类判断。</li>
 * </ul>
 */

public interface GuBehavior {

    /** 注册期由宿主构造器调用：行为与注册链规格不搭时点名 {@code id} 抛异常，阻止启动。 */
    default void validate(GuProperties properties, String id) {}

    default @Nullable Refusal checkEffect(MortalGuItem gu, Player player, ItemStack stack) { return null; }

    default void applyEffect(MortalGuItem gu, ServerPlayer player, ItemStack stack) {}

    /** 受伤时由服务端自动催动、拒绝手动右键的行为为 true，宿主据此推导 {@code form_auto}。 */
    default boolean isAutomatic() { return false; }

    default void tickDropped(MortalGuItem gu, ItemEntity entity) {}

    default boolean canFitInsideContainerItems(MortalGuItem gu) { return true; }
}
