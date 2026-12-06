package net.alex.guzhenren.item.gu.mortal.path.rule;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.item.gu.GuUsedEvent;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 玩家身上功倍修饰（{@link AmplifyBoost}，流派效果 {@code ModPathEffectTypes.AMPLIFY_BOOST}）的挂载、查询与扣次。
 * <ul>
 *   <li>{@link #grant} 由功倍蛊[Amplify Effect Gu]生效时调用：修饰携带功倍蛊自身的律道道痕（效果须有道痕才能挂上），
 *       留存 {@code getRetentionSeconds} 秒、次数 {@code getUses}；类型独占，再次催动直接顶替旧修饰。</li>
 *   <li>{@link #find} 是催动出口 {@code GuCast} 的唯一读取入口，只认指向该蛊且未到期的修饰；客户端读同步附件同样可用。
 *       </li>
 *   <li>扣次只在 {@link #onGuUsed}：{@code GuUsedEvent} 在效果生效之后发布、被拒不发，所以本次催动的倍数已读完才扣；
 *       扣到 0 即移除。到期由流派效果心跳清除。</li>
 * </ul>
 */

@EventBusSubscriber(modid = Guzhenren.MOD_ID)
public final class AmplifyBoosts {

    private AmplifyBoosts() {}

    public static @Nullable AmplifyBoost find(@NotNull Player player, @NotNull MortalGuItem gu) {
        PathEffect<AmplifyBoost> worn = PathEffectService.find(player, ModPathEffectTypes.AMPLIFY_BOOST);
        if (worn == null || worn.hasRunOut(player.level().getGameTime())) return null;
        return worn.payload().targets(gu) ? worn.payload() : null;
    }

    static void grant(@NotNull ServerPlayer player, @NotNull AmplifyEffectGuItem amplifier,
                      @NotNull MortalGuItem target) {
        long endTick = player.level().getGameTime() + (long) amplifier.getRetentionSeconds(target) * Ticks.SECOND;
        AmplifyBoost boost = new AmplifyBoost(amplifier.getFactor(), amplifier.getUses(target), target.getEffectSource(),
                amplifier.getEffectSource());
        PathEffectService.apply(player, amplifier.createEffect(ModPathEffectTypes.AMPLIFY_BOOST, endTick, boost));
    }

    @SubscribeEvent
    public static void onGuUsed(GuUsedEvent event) {
        ServerPlayer player = event.getPlayer();
        PathEffect<AmplifyBoost> worn = PathEffectService.find(player, ModPathEffectTypes.AMPLIFY_BOOST);
        if (worn == null || !worn.payload().targets(event.getGu())) return;

        if (worn.payload().usesLeft() <= 1) {
            PathEffectService.removeType(player, ModPathEffectTypes.AMPLIFY_BOOST);
            return;
        }
        PathEffectService.update(player, ModPathEffectTypes.AMPLIFY_BOOST, worn.source(),
                effect -> new PathEffect<>(effect.type(), effect.carrier(), effect.source(), effect.paths(),
                        effect.endTick(), effect.layers(), effect.payload().spendOne()));
    }
}
