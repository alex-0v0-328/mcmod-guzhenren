package net.alex.guzhenren.registry.effect;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.effect.BleedingEffect;
import net.alex.guzhenren.effect.MarkerEffect;
import net.alex.guzhenren.effect.timed.BruteForceLonghornBeetleGuEffect;
import net.alex.guzhenren.effect.timed.CasualGuEffect;
import net.alex.guzhenren.effect.timed.CrashGuEffect;
import net.alex.guzhenren.effect.timed.FlowerBoarGuEffect;
import net.alex.guzhenren.effect.timed.HardshipStrengthGuEffect;
import net.alex.guzhenren.effect.timed.MaliciousThoughtGuEffect;
import net.alex.guzhenren.effect.timed.StrengthQiGuEffect;
import net.alex.guzhenren.effect.timed.VitalityLeafGuEffect;
import net.alex.guzhenren.effect.timed.WatchGuEffect;
import net.alex.guzhenren.registry.builder.EffectIconSpec;
import net.alex.guzhenren.registry.builder.EffectRegistrar;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.NotNull;

/**
 * 本模组全部 {@link MobEffect} 的唯一声明入口与 {@link MobEffectInstance} 构建工厂。
 * <ul>
 *   <li>每个效果一条 {@link EffectRegistrar} 链：工厂、简体名称与描述（{@code lang}）、图标规格（{@code icon}，缺省为原
 *       版 {@code mob_effect/<id>} 贴图）写在同一处，语言 provider 与客户端 {@code EffectIcons} 只遍历这里的登记条目。</li>
 *   <li>互斥档位合并为同一个效果并通过 {@code amplifier} 区分等级，允许叠加生效的则各自独立注册（两更蛊[Second Watch
 *       Gu]与三更蛊[Third Watch Gu]虽互斥，{@code amplifier} 已用作层数，仍各自注册）；各区段排序与 {@code GuPath}、
 *       {@code ModItems} 保持一致，所有效果（含蛊材效果）统一向构造器传入白色 {@link #EFFECT_COLOR}。</li>
 *   <li>⚠ 任何 {@link MobEffectInstance} 必须经由 {@link #instance} 构建，统一关闭粒子并开启图标
 *       （{@code showParticles=false, showIcon=true}）；业务查询方应直接持有 {@code Holder<MobEffect>}（即本类
 *       {@code DeferredHolder} 或原版 {@code MobEffects}）检查实体。</li>
 * </ul>
 */

public final class ModEffects {

    private ModEffects() {}

    public static final DeferredRegister<MobEffect> MOB_EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, Guzhenren.MOD_ID);
    private static final EffectRegistrar EFFECTS = EffectRegistrar.of(MOB_EFFECTS);
    static final int EFFECT_COLOR = 0xFFFFFF;

    //region Time Path [宙道]
    public static final DeferredHolder<MobEffect, WatchGuEffect> SECOND_WATCH_GU = EFFECTS.effect(
            "second_watch_gu", () -> new WatchGuEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR, 2, 2))
            .lang("两更蛊效果", "自身时间与寿元消耗加快：每层 ×2，最多 2 层（×4）；与三更蛊不能同时在身。")
            .icon(EffectIconSpec.item("second_watch_gu_4")).register();
    public static final DeferredHolder<MobEffect, WatchGuEffect> THIRD_WATCH_GU = EFFECTS.effect(
            "third_watch_gu", () -> new WatchGuEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR, 3, 2))
            .lang("三更蛊效果", "自身时间与寿元消耗加快：每层 ×3，最多 2 层（×9）；与两更蛊不能同时在身。")
            .icon(EffectIconSpec.item("third_watch_gu_5")).register();
    //endregion

    //region Wood Path [木道]
    public static final DeferredHolder<MobEffect, VitalityLeafGuEffect> VITALITY_LEAF_GU = EFFECTS.effect(
            "vitality_leaf_gu", () -> new VitalityLeafGuEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("生机叶蛊效果", "持续回复生命。").register();
    //endregion

    //region Water Path [水道]
    public static final DeferredHolder<MobEffect, MarkerEffect> HEAVENLY_MUGWORT_GU = EFFECTS.effect(
            "heavenly_mugwort_gu", () -> new MarkerEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("天蓬蛊效果", "获得天蓬护盾，替你吸收伤害。")
            .icon(EffectIconSpec.item("heavenly_mugwort_gu_3")).register();
    //endregion

    //region Earth Path [土道]
    public static final DeferredHolder<MobEffect, MarkerEffect> JADE_SKIN_GU = EFFECTS.effect(
            "jade_skin_gu", () -> new MarkerEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("玉皮蛊效果", "皮肤暂时化为玉皮，每次受到的伤害减少固定数值。")
            .icon(EffectIconSpec.item("jade_skin_gu_1")).register();
    public static final DeferredHolder<MobEffect, MarkerEffect> WHITE_JADE_GU = EFFECTS.effect(
            "white_jade_gu", () -> new MarkerEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("白玉蛊效果", "皮肤暂时化为白玉皮，每次受到的伤害减少固定数值，比玉皮减得更多。")
            .icon(EffectIconSpec.item("white_jade_gu_2")).register();
    //endregion

    //region Qi Path [气道]
    public static final DeferredHolder<MobEffect, StrengthQiGuEffect> STRENGTH_QI_GU = EFFECTS.effect(
            "strength_qi_gu", () -> new StrengthQiGuEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("力气蛊效果", "锁定目标在 3 格外时，空手出拳化作远程攻击，伤害减半，落点爆开 3 格，" +
                    "人力钧力流暴击时按范围伤害半径爆开。")
            .icon(EffectIconSpec.item("strength_qi_gu_3")).register();
    //endregion

    //region Light Path [光道]
    public static final DeferredHolder<MobEffect, MarkerEffect> LITTLE_LIGHT_GU = EFFECTS.effect(
            "little_light_gu", () -> new MarkerEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("小光蛊效果", "自身发出强光，照亮四周。")
            .icon(EffectIconSpec.item("little_light_gu_1")).register();
    //endregion

    //region Strength Path [力道]
    //region Beast Strength Phantom Branch [兽力虚影流]
    public static final DeferredHolder<MobEffect, FlowerBoarGuEffect> FLOWER_BOAR_GU = EFFECTS.effect(
            "flower_boar_gu", () -> new FlowerBoarGuEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("花豕蛊效果", "临时获得一猪之力（兽力），攻击提高。").register();
    public static final DeferredHolder<MobEffect, BruteForceLonghornBeetleGuEffect> BRUTE_FORCE_LONGHORN_BEETLE_GU =
            EFFECTS.effect("brute_force_longhorn_beetle_gu", () -> new BruteForceLonghornBeetleGuEffect(
                    MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("蛮力天牛蛊效果", "临时获得一牛之力（兽力），攻击提高。").register();
    //endregion

    //region Normal [基础力道]
    public static final DeferredHolder<MobEffect, CrashGuEffect> HORIZONTAL_CRASH_GU = EFFECTS.effect(
            "horizontal_crash_gu", () -> new CrashGuEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("横冲蛊效果", "可向左右冲刺；力量足够时冲刺会撞碎沿路方块，停下时对前方造成范围伤害。")
            .icon(EffectIconSpec.item("horizontal_crash_gu_3")).register();
    public static final DeferredHolder<MobEffect, CrashGuEffect> VERTICAL_CRASH_GU = EFFECTS.effect(
            "vertical_crash_gu", () -> new CrashGuEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("直撞蛊效果", "可向前后冲刺；力量足够时冲刺会撞碎沿路方块，停下时对前方造成范围伤害。")
            .icon(EffectIconSpec.item("vertical_crash_gu_3")).register();
    public static final DeferredHolder<MobEffect, CrashGuEffect> CHARGING_CRASH_GU = EFFECTS.effect(
            "charging_crash_gu", () -> new CrashGuEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("横冲直撞蛊效果", "可向前后左右四个方向冲刺；力量足够时撞碎沿路方块，停下时对前方造成范围伤害。")
            .icon(EffectIconSpec.gradedItem("charging_crash_gu", 4, 5)).register();
    public static final DeferredHolder<MobEffect, MarkerEffect> SELF_RELIANCE_GU = EFFECTS.effect(
            "self_reliance_gu", () -> new MarkerEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("自力更生蛊效果", "生命低于 75% 时自动按最大生命百分比快速回血，回到 75% 即停；" +
                    "力量点越高回血越快（0.5 到 1.5 倍）。")
            .icon(EffectIconSpec.gradedItem("self_reliance_gu", 2, 4)).register();
    public static final DeferredHolder<MobEffect, HardshipStrengthGuEffect> HARDSHIP_STRENGTH_GU = EFFECTS.effect(
            "hardship_strength_gu", () -> new HardshipStrengthGuEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("苦力蛊效果", "生命低于 75% 时自动生效：伤势越重，伤害倍率越高（+10% 到 +50%），" +
                    "兽力虚影流暴击抽出的兽力虚影越多，人力钧力流暴击的范围伤害越大。")
            .icon(EffectIconSpec.item("hardship_strength_gu_4")).register();
    public static final DeferredHolder<MobEffect, MarkerEffect> ALL_OUT_EFFORT_GU = EFFECTS.effect(
            "all_out_effort_gu", () -> new MarkerEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("全力以赴蛊效果", "兽力虚影流、人力钧力流的暴击率升至 80% / 90% / 100%（三 / 四 / 五转）。")
            .icon(EffectIconSpec.gradedEffect("all_out_effort_gu", 3, 5)).register();
    public static final DeferredHolder<MobEffect, MarkerEffect> STORE_STRENGTH_GU = EFFECTS.effect(
            "store_strength_gu", () -> new MarkerEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("蓄力蛊效果", "锁定目标后按住攻击键蓄力至少 1 秒，松手打出扇形重拳，蓄满 4 秒伤害倍率 3 倍且必定暴击；" +
                    "超出承受力会反噬扣血但不致死。")
            .icon(EffectIconSpec.item("store_strength_gu_3")).register();
    public static final DeferredHolder<MobEffect, MarkerEffect> HABITUAL_STRENGTH_GU = EFFECTS.effect(
            "habitual_strength_gu", () -> new MarkerEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("惯力蛊效果", "同蓄力蛊：锁定目标按住攻击键蓄力，松手打出扇形重拳，蓄满必定暴击；蓄力时可以移动。")
            .icon(EffectIconSpec.item("habitual_strength_gu_4")).register();
    public static final DeferredHolder<MobEffect, MarkerEffect> BIG_STRENGTH_GU = EFFECTS.effect(
            "big_strength_gu", () -> new MarkerEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("大力蛊效果", "力量点 +32，兽力人力流派皆可用；超出承受力的部分照常发挥并反噬自身。")
            .icon(EffectIconSpec.item("big_strength_gu_2")).register();
    //endregion
    //endregion

    //region Wisdom Path [智道]
    public static final DeferredHolder<MobEffect, CasualGuEffect> CASUAL_GU = EFFECTS.effect(
            "casual_gu", () -> new CasualGuEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("随意蛊效果", "持续向脑海加入随机的念。")
            .icon(EffectIconSpec.gradedItem("casual_gu", 1, 2)).register();
    public static final DeferredHolder<MobEffect, MaliciousThoughtGuEffect> MALICIOUS_THOUGHT_GU = EFFECTS.effect(
            "malicious_thought_gu", () -> new MaliciousThoughtGuEffect(
                    MobEffectCategory.HARMFUL, EFFECT_COLOR, new long[] { 2L, 20L, 200L, 2_000L }))
            .lang("恶念蛊效果", "脑海持续产生恶念；念过多会危及性命。")
            .icon(EffectIconSpec.gradedItem("malicious_thought_gu", 2, 5, 2)).register();
    //endregion

    //region Blood Path [血道]
    public static final DeferredHolder<MobEffect, BleedingEffect> BLEEDING = EFFECTS.effect(
            "bleeding", () -> new BleedingEffect(MobEffectCategory.HARMFUL, EFFECT_COLOR))
            .lang("流血", "每秒受到 1 点无视盔甲的伤害；是本模组唯一可通过喝牛奶解除的效果。").register();
    //endregion

    //region Food Path [食道]
    public static final DeferredHolder<MobEffect, MarkerEffect> LIQUOR_WORM = EFFECTS.effect(
            "liquor_worm", () -> new MarkerEffect(MobEffectCategory.BENEFICIAL, EFFECT_COLOR))
            .lang("酒虫效果", "一个游戏日内回复的真元转为精炼真元，1 点精炼真元抵 2 点普通真元。")
            .icon(EffectIconSpec.gradedEffect("liquor_worm", 1, 4)).register();
    //endregion

    //region Transformation Path [变化道]
    public static final DeferredHolder<MobEffect, MarkerEffect> TEMPORARY_ZOMBIE = EFFECTS.effect(
            "temporary_zombie", () -> new MarkerEffect(MobEffectCategory.NEUTRAL, EFFECT_COLOR))
            .lang("临时僵尸化效果", "暂时化为僵尸，攻击提高；期间或结束后 5 分钟内再催动僵尸蛊会永久变成僵尸。")
            .icon(EffectIconSpec.HIDDEN).register();
    //endregion

    public static MobEffectInstance instance(@NotNull Holder<MobEffect> effect, int duration) {
        return new MobEffectInstance(effect, duration, 0, false, false, true);
    }

    public static MobEffectInstance instance(@NotNull Holder<MobEffect> effect, int duration, int amplifier) {
        return new MobEffectInstance(effect, duration, amplifier, false, false, true);
    }

    public static void register(IEventBus modEventBus) {
        MOB_EFFECTS.register(modEventBus);
    }
}
