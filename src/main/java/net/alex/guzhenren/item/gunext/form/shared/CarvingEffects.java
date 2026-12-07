package net.alex.guzhenren.item.gunext.form.shared;

import net.alex.guzhenren.gameplay.body.BodyGrade;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.BodyTemperedEvent;
import net.alex.guzhenren.gameplay.body.Bone;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.body.SkinShedEvent;
import net.alex.guzhenren.gameplay.body.SkinWornEvent;
import net.alex.guzhenren.gameplay.body.Tendon;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectEndedEvent;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.PathEffectType;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;

/**
 * 道痕蚀刻类炼体蛊（永久皮、筋、骨）的身体流派效果与 {@link BodyService} 档位之间的双向同步订阅类，从旧框架迁入。
 * <ul>
 *   <li>⚠ 蛊虫重建过渡期类上不加 {@code @EventBusSubscriber}；方法上的 {@code @SubscribeEvent} 保留，整合时补类注解
 *       {@code @EventBusSubscriber(modid = Guzhenren.MOD_ID)}。</li>
 *   <li>流派效果是档位的账面投影：监听部位写档事件自动跟进，写档的蛊或命令不必直接碰 {@link PathEffectService}；效果被
 *       显式移除时（{@link #onEnded}）反向把部位重置回天生档位，保证炼体档位必带对应道痕（永久兽力与人力不经本类，由
 *       {@code PathStrengthService} 直接写效果真值）。</li>
 *   <li>付与某档位的蛊按形态键反查：皮肤强化键为 {@link Skin}、筋脉强化键为 {@link Tendon}、骨骼强化键为 {@link Bone}
 *       （同形态内须唯一），载体、流派与道痕取它的 {@link EffectStamp}；档位效果永久、每部位互斥，写新档位时一并替换旧效果
 *       与道痕。</li>
 *   <li>⚠ 同步先比对现有效果与当前档位，不一致才写，重复调用幂等；道痕只随写档那次事件写入，登录不补发，引入流派效果前
 *       已有的裸档位不会凭空生出道痕。</li>
 *   <li>⚠ 临时换皮不归本类：在永久皮上覆盖临时皮时本类只移除永久皮效果；{@link #onEnded} 触发时部位已换成别的档位则绝不
 *       误清。</li>
 * </ul>
 */

public final class CarvingEffects {

    private CarvingEffects() {}

    @SubscribeEvent
    public static void onSkinWorn(SkinWornEvent event) { syncSkin(event.getPlayer()); }

    @SubscribeEvent
    public static void onSkinShed(SkinShedEvent event) { syncSkin(event.getPlayer()); }

    @SubscribeEvent
    public static void onTempered(BodyTemperedEvent event) {
        syncGrade(event.getPlayer(), ModPathEffectTypes.BODY_TENDON, GuType.TENDON_ENHANCEMENT,
                BodyService.getTendon(event.getPlayer()), true);
        syncGrade(event.getPlayer(), ModPathEffectTypes.BODY_BONE, GuType.BONE_ENHANCEMENT,
                BodyService.getBone(event.getPlayer()), true);
    }

    @SubscribeEvent
    public static void onEnded(PathEffectEndedEvent event) {
        if (event.getReason() != PathEffectEndedEvent.Reason.REMOVED) return;

        ServerPlayer player = event.getPlayer();
        Object payload = event.getEffect().payload();
        if (payload instanceof Skin skin) {
            if (BodyService.getSkin(player) == skin) BodyService.shedSkin(player);
        } else if (payload instanceof Tendon tendon) {
            if (BodyService.getTendon(player) == tendon) BodyService.temperTendon(player, Tendon.NATIVE);
        } else if (payload instanceof Bone bone) {
            if (BodyService.getBone(player) == bone) BodyService.temperBone(player, Bone.NATIVE);
        }
    }

    private static void syncSkin(ServerPlayer player) {
        Skin skin = BodyService.getSkin(player);
        syncGrade(player, ModPathEffectTypes.BODY_SKIN, GuType.SKIN_ENHANCEMENT, skin, !skin.isTimed());
    }

    private static <G extends Enum<G> & BodyGrade<G>> void syncGrade(ServerPlayer player, PathEffectType<G> type,
                                                                      GuType form, G grade, boolean carries) {
        PathEffect<G> worn = PathEffectService.find(player, type);
        EffectStamp stamp = carries && !grade.isNative() ? EffectStamp.find(form, grade) : null;
        if (stamp == null) {
            if (worn != null) PathEffectService.removeType(player, type);
            return;
        }
        if (worn != null && worn.payload() == grade) return;

        PathEffectService.apply(player, stamp.create(type, PathEffect.PERMANENT, grade));
    }
}
