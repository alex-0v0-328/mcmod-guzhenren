package net.alex.guzhenren.item.gu.mortal.behavior;

import java.util.HashMap;
import java.util.Map;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.effect.timed.WatchGuEffect;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.ShieldDownEvent;
import net.alex.guzhenren.gameplay.body.ShieldLayer;
import net.alex.guzhenren.gameplay.body.ShieldRaisedEvent;
import net.alex.guzhenren.gameplay.body.ShieldService;
import net.alex.guzhenren.gameplay.body.ShieldType;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.body.SkinShedEvent;
import net.alex.guzhenren.gameplay.body.SkinWornEvent;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectEndedEvent;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.PathEffectType;
import net.alex.guzhenren.gameplay.path.timed.TimedBuff;
import net.alex.guzhenren.gameplay.path.timed.TimedBuffs;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.mortal.path.water.ShieldBehavior;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 限时凡蛊（兽力/冲撞/全力以赴/力气增益、限时玉皮、天蓬护盾、生机叶、更蛊[Watch Gu]时间流速）的身体流派效果
 * 管理与同步工具。
 * <ul>
 *   <li>限时增益、生机叶与更蛊的 {@link PathEffect} 即状态真值，原版药水效果仅作图标、倒计时与等级投影
 *       （{@code /effect clear} 只能让图标暂隐至下一轮心跳），因此催动门槛与玩法规则（攻击、负重、时间流速）统一查询
 *       {@link TimedBuffs#findBuff} 等真值入口（本类同名方法委托之）。</li>
 *   <li>限时玉皮与天蓬护盾的真值分别存于 {@code BodyData} 与 {@code ShieldData}，本类监听其穿脱/升落事件同步流派效果，
 *       并在流派效果被移除或自然到期时反向清除对应皮肤或护盾。</li>
 *   <li>⚠ {@link #onEnded} 只在 {@code Reason.REPLACED} 以外的结束时反向清除，且仅当玩家当前皮肤或护盾仍归属该效果，
 *       避免触发事件死循环或误清已切换的新状态。</li>
 *   <li>⚠ {@code grant*} 系列方法仅写入 {@link PathEffectService}，图标由其在写入时立即投影；攻击力重算等其余表现由
 *       调用方负责。</li>
 * </ul>
 */

@EventBusSubscriber(modid = Guzhenren.MOD_ID)
public final class TimedEffects {

    private TimedEffects() {}

    //region buffs [增益]
    public static @Nullable PathEffect<TimedBuff> findBuff(@NotNull Player player,
                                                           @NotNull Holder<MobEffect> effect) {
        return TimedBuffs.findBuff(player, effect);
    }

    public static boolean hasBuff(@NotNull Player player, @NotNull Holder<MobEffect> effect) {
        return TimedBuffs.hasBuff(player, effect);
    }

    public static int getBuffTicksLeft(@NotNull Player player, @NotNull Holder<MobEffect> effect) {
        return TimedBuffs.getBuffTicksLeft(player, effect);
    }

    public static void grantBuff(@NotNull ServerPlayer player, @NotNull MortalGuItem gu,
                                 @NotNull Holder<MobEffect> effect, int amplifier, long durationTicks,
                                 @NotNull Amplification amplification) {
        ResourceLocation source = gu.getEffectSource();
        TimedBuff payload = TimedBuff.of(effect, amplifier);
        long endTick = player.level().getGameTime() + durationTicks;
        PathEffect<TimedBuff> own = PathEffectService.find(player, ModPathEffectTypes.BUFF, source);
        if (own != null && own.payload().equals(payload)) {
            PathEffectService.update(player, ModPathEffectTypes.BUFF, source, buff -> buff.withEndTick(endTick));
        } else {
            PathEffectService.remove(player, other -> other.type() == ModPathEffectTypes.BUFF
                    && other.payload() instanceof TimedBuff buff && buff.effect().equals(payload.effect()));
            PathEffectService.apply(player, gu.createEffect(ModPathEffectTypes.BUFF, endTick, payload));
        }
        markAmplified(player, ModPathEffectTypes.BUFF, source, amplification);
    }
    //endregion

    //region leaf and watch [生机叶与更蛊]
    public static boolean hasLeaf(@NotNull Player player) {
        return PathEffectService.getEffects(player).stream().anyMatch(
                effect -> effect.type() == ModPathEffectTypes.VITALITY_LEAF);
    }

    public static void grantLeaf(@NotNull ServerPlayer player, @NotNull MortalGuItem gu, long durationTicks,
                                 @NotNull Amplification amplification) {
        ResourceLocation source = gu.getEffectSource();
        long endTick = player.level().getGameTime() + durationTicks;
        PathEffectService.apply(player, gu.createEffect(ModPathEffectTypes.VITALITY_LEAF, endTick, Unit.INSTANCE));
        markAmplified(player, ModPathEffectTypes.VITALITY_LEAF, source, amplification);
    }

    public static void grantWatch(@NotNull ServerPlayer player, @NotNull MortalGuItem gu,
                                  @NotNull Holder<MobEffect> form, long durationTicks,
                                  @NotNull Amplification amplification) {
        ResourceLocation source = gu.getEffectSource();
        WatchGuEffect rate = (WatchGuEffect) form.value();
        long endTick = player.level().getGameTime() + durationTicks;
        PathEffect<ResourceLocation> own = PathEffectService.find(player, ModPathEffectTypes.WATCH_RATE, source);
        if (own == null) {
            PathEffectService.apply(player, gu.createEffect(
                    ModPathEffectTypes.WATCH_RATE, endTick, form.unwrapKey().orElseThrow().location()));
        } else {
            boolean stacks = own.layers() < rate.getNextAmplifier(own.layers() - 1) + 1;
            Map<GuPath, PathMarks> layer = gu.getGuProperties().getEffectPaths();
            PathEffectService.update(player, ModPathEffectTypes.WATCH_RATE, source, effect -> stacks
                    ? effect.addLayer(layer).withEndTick(Math.max(effect.endTick(), endTick))
                    : effect.withEndTick(Math.max(effect.endTick(), endTick)));
        }
        markAmplified(player, ModPathEffectTypes.WATCH_RATE, source, amplification);
    }
    //endregion

    //region amplification [增幅]
    public static <P> void markAmplified(@NotNull ServerPlayer player, @NotNull PathEffectType<P> type,
                                         @NotNull ResourceLocation source, @NotNull Amplification amplification) {
        if (amplification.payer() == null) return;

        Map<GuPath, PathMarks> wanted = amplification.payer().getGuProperties().getEffectPaths();
        PathEffectService.update(player, type, source, effect -> {
            Map<GuPath, PathMarks> missing = new HashMap<>();
            wanted.forEach((path, marks) -> missing.put(path, marks.minus(effect.getMarks(path))));
            return effect.addMarks(missing);
        });
    }
    //endregion

    //region jade skin [玉皮]
    @SubscribeEvent
    public static void onSkinWorn(SkinWornEvent event) { syncSkin(event.getPlayer()); }

    @SubscribeEvent
    public static void onSkinShed(SkinShedEvent event) { syncSkin(event.getPlayer()); }

    public static void markSkinAmplified(@NotNull ServerPlayer player, @NotNull Amplification amplification) {
        PathEffect<Skin> worn = PathEffectService.find(player, ModPathEffectTypes.TIMED_SKIN);
        if (worn != null) markAmplified(player, ModPathEffectTypes.TIMED_SKIN, worn.source(), amplification);
    }

    private static void syncSkin(ServerPlayer player) {
        Skin skin = BodyService.getSkin(player);
        MortalGuItem gu = skin.isTimed()
                ? ModItems.findGuWith(SkinBehavior.class, behavior -> behavior.getGrade() == skin) : null;
        if (gu == null) {
            PathEffectService.removeType(player, ModPathEffectTypes.TIMED_SKIN);
            return;
        }
        long endTick = player.level().getGameTime() + BodyService.getSkinTicksLeft(player);
        PathEffect<Skin> worn = PathEffectService.find(player, ModPathEffectTypes.TIMED_SKIN);
        if (worn != null && worn.payload() == skin) {
            if (worn.endTick() != endTick) {
                PathEffectService.update(player, ModPathEffectTypes.TIMED_SKIN, worn.source(),
                        effect -> effect.withEndTick(endTick));
            }
            return;
        }
        PathEffectService.apply(player, gu.createEffect(ModPathEffectTypes.TIMED_SKIN, endTick, skin));
    }
    //endregion

    //region mugwort shield [天蓬护盾]
    @SubscribeEvent
    public static void onShieldRaised(ShieldRaisedEvent event) {
        if (event.getType() != ShieldType.HEAVENLY_MUGWORT) return;
        ServerPlayer player = event.getPlayer();
        MortalGuItem gu = findShieldGu(ShieldType.HEAVENLY_MUGWORT);
        ShieldLayer layer = ShieldService.find(player, ShieldType.HEAVENLY_MUGWORT);
        if (gu == null || layer == null) return;

        ResourceLocation source = gu.getEffectSource();
        long endTick = layer.endTick();
        if (PathEffectService.find(player, ModPathEffectTypes.MUGWORT_SHIELD, source) != null) {
            PathEffectService.update(player, ModPathEffectTypes.MUGWORT_SHIELD, source,
                    effect -> effect.withEndTick(endTick));
        } else {
            PathEffectService.apply(player, gu.createEffect(ModPathEffectTypes.MUGWORT_SHIELD, endTick, Unit.INSTANCE));
        }
    }

    @SubscribeEvent
    public static void onShieldDown(ShieldDownEvent event) {
        if (event.getType() != ShieldType.HEAVENLY_MUGWORT) return;
        PathEffectService.removeType(event.getPlayer(), ModPathEffectTypes.MUGWORT_SHIELD);
    }

    public static void markShieldAmplified(@NotNull ServerPlayer player, @NotNull ShieldType type,
                                           @NotNull Amplification amplification) {
        if (type != ShieldType.HEAVENLY_MUGWORT) return;
        MortalGuItem gu = findShieldGu(type);
        if (gu != null) markAmplified(player, ModPathEffectTypes.MUGWORT_SHIELD, gu.getEffectSource(), amplification);
    }

    private static @Nullable MortalGuItem findShieldGu(ShieldType type) {
        return ModItems.findGuWith(ShieldBehavior.class, behavior -> behavior.type() == type);
    }
    //endregion

    @SubscribeEvent
    public static void onEnded(PathEffectEndedEvent event) {
        if (event.getReason() == PathEffectEndedEvent.Reason.REPLACED) return;

        ServerPlayer player = event.getPlayer();
        PathEffect<?> effect = event.getEffect();
        if (effect.type() == ModPathEffectTypes.TIMED_SKIN && effect.payload() == BodyService.getSkin(player)) {
            BodyService.shedSkin(player);
        } else if (effect.type() == ModPathEffectTypes.MUGWORT_SHIELD) {
            ShieldService.dismiss(player, ShieldType.HEAVENLY_MUGWORT);
        }
    }
}
