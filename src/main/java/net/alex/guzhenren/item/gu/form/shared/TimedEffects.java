package net.alex.guzhenren.item.gu.form.shared;

import java.util.HashMap;
import java.util.Map;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.effect.timed.WatchGuEffect;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.ShieldDownEvent;
import net.alex.guzhenren.gameplay.body.ShieldRaisedEvent;
import net.alex.guzhenren.gameplay.body.ShieldService;
import net.alex.guzhenren.gameplay.body.ShieldType;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.body.SkinShedEvent;
import net.alex.guzhenren.gameplay.body.SkinWornEvent;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectEndedEvent;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.PathEffectType;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.timed.TimedBuff;
import net.alex.guzhenren.gameplay.path.timed.TimedBuffs;
import net.alex.guzhenren.item.gu.form.CastContext;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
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
 * 限时凡蛊（限时兽力 / 力量 / 暴击 / 冲撞等增益、临时换皮、护盾、生机叶、两更与三更的时间流速、小光蛊[Little Light Gu]
 * 发光）的身体流派效果管理与同步工具，按 {@link CastContext} 与 {@link EffectStamp} 写效果。
 * <ul>
 *   <li>限时增益、生机叶、时间流速与小光的 {@link PathEffect} 即状态真值，原版药水效果只投影图标、倒计时与等级；催动门槛
 *       与玩法规则查 {@link TimedBuffs#findBuff} 等真值入口（本类同名方法委托之）。</li>
 *   <li>临时换皮与护盾的真值分别在 {@code BodyData} 与 {@code ShieldData}，本类监听穿脱 / 升落事件同步流派效果，效果被
 *       移除或自然到期时反向清皮肤或该种全部护盾层；找回写它的蛊按形态键反查（临时换皮键为 {@link Skin}、护盾键为
 *       {@link ShieldType}，同形态内须唯一）。</li>
 *   <li>天蓬护盾每层各自升落，流派效果 {@code MUGWORT_SHIELD} 只挂一条：该种任一层仍在即保留，到期时刻跟着最晚到期的
 *       一层，层数跟着仍在的护盾层数，每层各带一份水道道痕（每次升落按剩余层重算，Alex 定），末层结束才移除；
 *       {@link #markShieldAmplified} 把功倍蛊的律道道痕补进这一条（只补一次，不随层数增减），留到它移除。</li>
 *   <li>⚠ {@link #onEnded} 只在 {@code Reason.REPLACED} 以外的结束时反向清除，且仅当玩家当前皮肤或护盾仍归属该效果，
 *       免得事件死循环或误清已切换的新状态。</li>
 *   <li>{@code grant*} 只写 {@link PathEffectService}；时长由形态先经 {@code CastContext.scaleDuration} 算好再传入，本类
 *       只在写入后经 {@link #markAmplified} 把本次催动挂着的功倍蛊的律道道痕补进效果（主会话裁定 Q7），扣次归催动流程。</li>
 *   <li>同一限时效果到期前再催动取较晚的到期时刻（{@link #getLaterEnd}），不累加（主会话补充裁定）：{@link #grantBuff}
 *       在同来源同载荷（同一增益、同一等级）时自己取较晚者，形态直接传本次时长即可；换了来源或等级则移除同一增益的旧效果、
 *       按本次时长重挂（顶替与否由形态先判）。时间流速另有叠层规则：{@link #grantWatch} 同一只蛊再催加一层（不过效果的
 *       层数上限，两更、三更都至多 2 层），满层再催只取较晚到期；两更与三更互斥，另一种仍在时由形态门槛经
 *       {@link #findOtherWatch} 拒绝，故不会并存。</li>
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

    public static void grantBuff(@NotNull CastContext context, @NotNull Holder<MobEffect> effect, int level,
                                 long durationTicks) {
        ServerPlayer player = context.player();
        EffectStamp stamp = EffectStamp.of(context);
        TimedBuff payload = TimedBuff.of(effect, level);
        long endTick = player.level().getGameTime() + durationTicks;
        PathEffect<TimedBuff> own = PathEffectService.find(player, ModPathEffectTypes.BUFF, stamp.source());
        if (own != null && own.payload().equals(payload)) {
            long later = getLaterEnd(own, endTick);
            PathEffectService.update(player, ModPathEffectTypes.BUFF, stamp.source(), buff -> buff.withEndTick(later));
        } else {
            PathEffectService.remove(player, other -> other.type() == ModPathEffectTypes.BUFF
                    && other.payload() instanceof TimedBuff buff && buff.effect().equals(payload.effect()));
            PathEffectService.apply(player, stamp.create(ModPathEffectTypes.BUFF, endTick, payload));
        }
        markAmplified(context, ModPathEffectTypes.BUFF);
    }
    //endregion

    //region leaf, watch and light [生机叶、时间流速与小光]
    public static boolean hasLeaf(@NotNull Player player) {
        return PathEffectService.getEffects(player).stream().anyMatch(
                effect -> effect.type() == ModPathEffectTypes.VITALITY_LEAF);
    }

    public static void grantLeaf(@NotNull CastContext context, float healPerPulse, long durationTicks) {
        ServerPlayer player = context.player();
        long endTick = player.level().getGameTime() + durationTicks;
        PathEffectService.apply(player,
                EffectStamp.of(context).create(ModPathEffectTypes.VITALITY_LEAF, endTick, healPerPulse));
        markAmplified(context, ModPathEffectTypes.VITALITY_LEAF);
    }

    public static void grantWatch(@NotNull CastContext context, @NotNull Holder<MobEffect> form, long durationTicks) {
        ServerPlayer player = context.player();
        EffectStamp stamp = EffectStamp.of(context);
        WatchGuEffect rate = (WatchGuEffect) form.value();
        long now = player.level().getGameTime();
        long endTick = now + durationTicks;
        PathEffect<ResourceLocation> own =
                PathEffectService.find(player, ModPathEffectTypes.WATCH_RATE, stamp.source());
        if (own == null || own.hasRunOut(now)) {
            PathEffectService.apply(player, stamp.create(
                    ModPathEffectTypes.WATCH_RATE, endTick, form.unwrapKey().orElseThrow().location()));
        } else {
            boolean stacks = own.layers() < rate.getNextAmplifier(own.layers() - 1) + 1;
            PathEffectService.update(player, ModPathEffectTypes.WATCH_RATE, stamp.source(), effect -> stacks
                    ? effect.addLayer(stamp.paths()).withEndTick(Math.max(effect.endTick(), endTick))
                    : effect.withEndTick(Math.max(effect.endTick(), endTick)));
        }
        markAmplified(context, ModPathEffectTypes.WATCH_RATE);
    }

    /** 身上仍在的另一种时间流速（{@code form} 以外的更蛊效果）的原版效果 ID，没有为 {@code null}：两更与三更互斥。 */
    public static @Nullable ResourceLocation findOtherWatch(@NotNull Player player, @NotNull Holder<MobEffect> form) {
        ResourceLocation own = form.unwrapKey().orElseThrow().location();
        long now = player.level().getGameTime();
        for (PathEffect<?> effect : PathEffectService.getEffects(player)) {
            if (effect.type() == ModPathEffectTypes.WATCH_RATE && !effect.hasRunOut(now)
                    && effect.payload() instanceof ResourceLocation other && !other.equals(own)) {
                return other;
            }
        }
        return null;
    }

    public static void grantLight(@NotNull CastContext context, long durationTicks) {
        ServerPlayer player = context.player();
        EffectStamp stamp = EffectStamp.of(context);
        long endTick = player.level().getGameTime() + durationTicks;
        PathEffect<Unit> own = PathEffectService.find(player, ModPathEffectTypes.LITTLE_LIGHT, stamp.source());
        PathEffectService.apply(player,
                stamp.create(ModPathEffectTypes.LITTLE_LIGHT, getLaterEnd(own, endTick), Unit.INSTANCE));
        markAmplified(context, ModPathEffectTypes.LITTLE_LIGHT);
    }

    /** 同一效果仍在身时再被催动取较晚的到期时刻：{@code current} 为在身的同源效果（无则为 {@code null}）。 */
    public static long getLaterEnd(@Nullable PathEffect<?> current, long endTick) {
        return current == null || current.isPermanent() ? endTick : Math.max(current.endTick(), endTick);
    }
    //endregion

    //region amplification [功倍]
    /** 把本次催动挂着的功倍蛊的律道道痕补进被催动的蛊刚写入的效果；没挂增幅时什么也不做。 */
    public static <P> void markAmplified(@NotNull CastContext context, @NotNull PathEffectType<P> type) {
        markAmplified(context, type, EffectStamp.of(context).source());
    }

    /** 同上，效果的来源不是被催动的蛊自身时（如僵尸形态按档位反查来源）显式指定。 */
    public static <P> void markAmplified(@NotNull CastContext context, @NotNull PathEffectType<P> type,
                                         @NotNull ResourceLocation source) {
        ResourceLocation amplifier = context.getAmplifier();
        EffectStamp stamp = amplifier == null ? null : EffectStamp.of(BuiltInRegistries.ITEM.get(amplifier));
        if (stamp == null) return;

        Map<GuPath, PathMarks> wanted = stamp.paths();
        PathEffectService.update(context.player(), type, source, effect -> {
            Map<GuPath, PathMarks> missing = new HashMap<>();
            wanted.forEach((path, marks) -> missing.put(path, marks.minus(effect.getMarks(path))));
            return effect.addMarks(missing);
        });
    }
    //endregion

    //region timed skin [临时换皮]
    @SubscribeEvent
    public static void onSkinWorn(SkinWornEvent event) { syncSkin(event.getPlayer()); }

    @SubscribeEvent
    public static void onSkinShed(SkinShedEvent event) { syncSkin(event.getPlayer()); }

    public static void markSkinAmplified(@NotNull CastContext context) {
        PathEffect<Skin> worn = PathEffectService.find(context.player(), ModPathEffectTypes.TIMED_SKIN);
        if (worn != null && worn.source().equals(EffectStamp.of(context).source())) {
            markAmplified(context, ModPathEffectTypes.TIMED_SKIN);
        }
    }

    private static void syncSkin(ServerPlayer player) {
        Skin skin = BodyService.getSkin(player);
        EffectStamp stamp = skin.isTimed() ? EffectStamp.find(GuType.SKIN_HARDENING, skin) : null;
        if (stamp == null) {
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
        PathEffectService.apply(player, stamp.create(ModPathEffectTypes.TIMED_SKIN, endTick, skin));
    }
    //endregion

    //region shield [护盾]
    @SubscribeEvent
    public static void onShieldRaised(ShieldRaisedEvent event) { syncShield(event.getPlayer(), event.getType()); }

    @SubscribeEvent
    public static void onShieldDown(ShieldDownEvent event) { syncShield(event.getPlayer(), event.getType()); }

    public static void markShieldAmplified(@NotNull CastContext context, @NotNull ShieldType type) {
        if (type == ShieldType.HEAVENLY_MUGWORT) markAmplified(context, ModPathEffectTypes.MUGWORT_SHIELD);
    }

    private static void syncShield(ServerPlayer player, ShieldType type) {
        if (type != ShieldType.HEAVENLY_MUGWORT) return;
        long ticksLeft = ShieldService.getTicksLeft(player, type);
        if (ticksLeft <= 0L) {
            PathEffectService.removeType(player, ModPathEffectTypes.MUGWORT_SHIELD);
            return;
        }
        EffectStamp stamp = EffectStamp.find(GuType.SHIELD, type);
        if (stamp == null) return;

        long endTick = player.level().getGameTime() + ticksLeft;
        int layers = ShieldService.count(player, type);
        PathEffect<Unit> worn = PathEffectService.find(player, ModPathEffectTypes.MUGWORT_SHIELD, stamp.source());
        if (worn == null) {
            PathEffectService.apply(player, layer(
                    stamp.create(ModPathEffectTypes.MUGWORT_SHIELD, endTick, Unit.INSTANCE), stamp.paths(), layers));
        } else if (worn.endTick() != endTick || worn.layers() != layers) {
            PathEffectService.update(player, ModPathEffectTypes.MUGWORT_SHIELD, stamp.source(),
                    effect -> layer(effect, stamp.paths(), layers).withEndTick(endTick));
        }
    }

    private static <P> PathEffect<P> layer(PathEffect<P> effect, Map<GuPath, PathMarks> layerMarks, int layers) {
        PathEffect<P> layered = effect;
        while (layered.layers() < layers) layered = layered.addLayer(layerMarks);
        while (layered.layers() > layers) layered = layered.dropLayer(layerMarks);
        return layered;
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
