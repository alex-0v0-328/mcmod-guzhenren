package net.alex.guzhenren.effect;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/**
 * 用于把外部持久状态投影为原版图标的空壳 {@link MobEffect}，自身不存储业务状态也不执行逐刻逻辑（限时效果仅借用其图标与
 * 倒计时，由 {@link net.alex.guzhenren.registry.effect.ModEffects} 为每个标记单独注册）。
 * <ul>
 *   <li>{@code TEMPORARY_ZOMBIE}（临时僵尸化）投影 {@code BodyData} 形态，由 {@code UndeadService.tickTemporaryZombie}
 *       每秒按真值重施或摘除，避免牛奶、{@code /effect clear} 或死亡使玩家卡在旧形态；{@code JADE_SKIN_GU}
 *       （玉皮蛊[Jade Skin Gu]）、{@code WHITE_JADE_GU}（白玉蛊[White Jade Gu]）与 {@code HEAVENLY_MUGWORT_GU}
 *       （天蓬蛊[Heavenly Mugwort Gu]）同样每秒按 {@code BodyData} 玉皮或 {@code ShieldData} 护盾层重施或摘除，固定减伤
 *       只读皮层状态而不读本效果。</li>
 *   <li>{@code ALL_OUT_EFFORT_GU}（全力以赴蛊[All-Out Effort Gu]）、{@code STORE_STRENGTH_GU}
 *       （蓄力蛊[Store Strength Gu]）与 {@code HABITUAL_STRENGTH_GU}（惯力蛊[Habitual Strength Gu]）只投影限时增益流派
 *       效果的图标、等级与倒计时，蓄力门槛（双端 {@code StoreStrength.hasBuff}）、蓄力期间移动
 *       （{@code StoreStrength.isMobile}）与全力以赴档位（{@code StrengthService.getAllOutTier}）都经
 *       {@code TimedBuffs} 读真值；{@code BIG_STRENGTH_GU}（大力蛊[Big Strength Gu]）与 {@code LIQUOR_WORM}
 *       （酒虫[Liquor Worm]）只投影 {@code BIG_STRENGTH} 与 {@code LIQUOR_DISTILLING} 流派效果的图标和计时。</li>
 *   <li>{@code LITTLE_LIGHT_GU}（小光蛊[Little Light Gu]）只投影 {@code LITTLE_LIGHT} 流派效果的图标和计时；玩家自身的发
 *       光源由 LambDynamicLights 的实体光源配置按该效果匹配玩家，不经本类；该效果由 {@code TrackedEffectEvents} 补发给追踪
 *       者，多人可见。</li>
 *   <li>⚠ 禁止把玩法规则挂在标记效果的到期事件上：{@link MobEffect} 不提供到期回调且 {@code /effect clear} 会静默清掉图
 *       标，任何逻辑真值都必须直接读取对应领域状态。</li>
 *   <li>⚠ 禁止为标记效果添加原版 {@code AttributeModifier}：攻击加成统一走 {@code AttackDamageService.getBonus} 的单一
 *       公式计算。</li>
 * </ul>
 */

public class MarkerEffect extends MobEffect {

    public MarkerEffect(MobEffectCategory category, int color) {
        super(category, color);
    }
}
