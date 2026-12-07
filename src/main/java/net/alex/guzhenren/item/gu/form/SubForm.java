package net.alex.guzhenren.item.gu.form;

import java.util.List;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gu.tag.GuRaise;
import net.alex.guzhenren.item.gu.tag.GuTagSet;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 下属形态模块的基类：一个形态一个子类，按行实例化并带本蛊参数（伤害、变体、档位），实例无状态；冷却公式在
 * {@link GuType} 上，不在这里。
 * <ul>
 *   <li>主动：{@link #check} 给出形态自己的拒绝（通用门槛归催动流程），{@link #apply} 让效果生效；数值增幅一律经
 *       {@link CastContext} 读，原地催动的参数（轮盘目标格、锁定目标、取出组数）也在上下文里。</li>
 *   <li>被动：只有含 {@code use/passive} 的行会被调 {@link #canStartPassive} 与 {@link #tickPassive}；多只同形态的叠加
 *       方式见 {@link #getStacking}。</li>
 *   <li>声明：{@link #getMismatch} 为启动校验给出形态与行不搭的说明（行声明点名该蛊抛异常）；{@link #getNumbers} 为具名
 *       数值；{@link #getEffectKey} 是跨形态效果管线反查蛊时的键（皮肤、护盾种类、档位、尸种），同形态内须唯一；
 *       {@link #getInput} 为操作方式；{@link #getStrengthBranch} 为力道分支（兽力、人力与限时兽力增幅的形态），宿主据此在
 *       提示框加「力道 • 分支名」行。</li>
 *   <li>操作数值：{@link #getUseEssence} 为一次主动催动的真元（默认取养蛊方式的单次价），{@link #getPassiveEssence} 为
 *       一次被动结算的真元（默认同样取养蛊方式的单次价，与主动计价分开覆写），{@link #getChargeTicks} 为按住蓄满的刻数
 *       （默认取宿主按转数差给的节奏，未经时间流速缩短）；只有表点名例外的形态覆写（九叶生机草催生一片按一转低频单次
 *       计价、蓄力 2 秒，只改主动）。</li>
 *   <li>轻点：只有操作方式为 {@link InputProfile#TAP_AND_HOLD} 的形态会被调 {@link #checkTap} 与 {@link #applyTap}；轻点
 *       不付真元，按住仍走 {@link #check} 与 {@link #apply}。</li>
 *   <li>取出：{@link #checkWithdraw} 与 {@link #applyWithdraw} 只经催动流程的取出入口（{@code CastFlow.withdrawInPlace}）
 *       调用，过同样的门槛但不付真元、不记次、不扣增幅，只记冷却并发催动事件；默认拒绝（只有存储型用它取出元石）。</li>
 *   <li>提示框：{@link #appendTooltip} 追加常显的状态行（生机叶、存石），{@link #appendDetail} 追加按住 Shift 才显示的
 *       说明行（功倍蛊的倍数说明）；固定说明不进常显行。</li>
 *   <li>其余钩子（掉落物逐刻、能否放进容器物品）默认什么都不做。</li>
 * </ul>
 */

public abstract class SubForm {

    private final GuType type;

    protected SubForm(GuType type) { this.type = type; }

    public final GuType getType() { return type; }

    //region declaration [声明]
    public @Nullable String getMismatch(Rank rank, GuTagSet tags) { return null; }

    public EffectNumbers getNumbers(Rank rank) { return EffectNumbers.EMPTY; }

    public @Nullable Object getEffectKey() { return null; }

    public InputProfile getInput() { return InputProfile.HOLD; }

    public PassiveStacking getStacking() { return PassiveStacking.HIGHEST_ONLY; }

    public long getUseEssence(Rank rank, GuRaise raise) { return raise.getUseEssence(rank); }

    public long getPassiveEssence(Rank rank, GuRaise raise) { return raise.getUseEssence(rank); }

    public int getChargeTicks(int pacedTicks) { return pacedTicks; }

    public @Nullable StrengthPathBranch getStrengthBranch() { return null; }
    //endregion

    //region active use [主动催动]
    public @Nullable Refusal check(CastContext context) { return null; }

    public void apply(CastContext context) {}

    public @Nullable Refusal checkTap(CastContext context) { return null; }

    public void applyTap(CastContext context) {}

    public @Nullable Refusal checkWithdraw(CastContext context) { return new Refusal(Refusal.CANNOT_USE); }

    public void applyWithdraw(CastContext context) {}
    //endregion

    //region passive use [被动]
    public boolean canStartPassive(PassiveContext context) { return true; }

    public void tickPassive(PassiveContext context) {}
    //endregion

    //region item hooks [物品钩子]
    public void appendTooltip(ItemStack stack, Item.TooltipContext context, List<Component> lines) {}

    public void appendDetail(ItemStack stack, Item.TooltipContext context, List<Component> lines) {}

    public void tickDropped(ItemEntity entity) {}

    public boolean fitsInContainerItems() { return true; }
    //endregion
}
