package net.alex.guzhenren.item.gu.mortal.path.human;

import net.alex.guzhenren.gameplay.aperture.ApertureNourishService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Talent;
import net.alex.guzhenren.gameplay.aperture.awakening.AwakeningRitualService;
import net.alex.guzhenren.item.gu.GuProperties;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 希望蛊[Hope Gu]物品：唯一能为玩家开窍[Awakening]的蛊虫，右键单击即启动开窍仪式。
 * <ul>
 *   <li>直接继承 {@link MortalGuItem} 而非 {@code OneShotGuItem}：无需炼化、也不挂载通用行为；右键
 *       单击当场抽取资质[Aptitude]并消耗蛊虫，后续流程交由 {@link AwakeningRitualService} 接管（锁定玩家移动并在闪光达
 *       峰时完成开窍）；若周围存在威胁（{@link AwakeningRitualService#isInDanger}）则拒绝启动。</li>
 *   <li>资质每次点击当场掷出，不存在物品栈上；堆叠上限同其余凡蛊由 {@link MortalGuItem} 固定为 1；催动后冷却同一次性
 *       蛊（{@link MortalGuItem#ONE_SHOT_COOLDOWN_TICKS}）。</li>
 * </ul>
 */

public class HopeGuItem extends MortalGuItem {

    private static final String FAILED_AWAKENED = "guzhenren.item.failed.awakened";
    private static final String FAILED_AWAKENING = "guzhenren.item.failed.awakening";
    private static final String FAILED_NOURISHING = "guzhenren.item.failed.nourishing";
    private static final String FAILED_DANGER = "guzhenren.item.failed.awakening_danger";

    public HopeGuItem(GuProperties guProperties) {
        super(new Properties(), guProperties);
    }

    @Override
    protected final boolean isOneShot() { return true; }

    @Override
    protected final @Nullable Refusal checkUse(Player player, ItemStack stack) {
        if (ApertureService.isAwakened(player)) return new Refusal(FAILED_AWAKENED);
        if (AwakeningRitualService.isInRitual(player)) return new Refusal(FAILED_AWAKENING);
        if (ApertureNourishService.isCultivating(player)) return new Refusal(FAILED_NOURISHING);
        return AwakeningRitualService.isInDanger(player) ? new Refusal(FAILED_DANGER) : null;
    }

    @Override
    protected final int useDurationTicks(Player player, ItemStack stack) { return 0; }

    @Override
    protected int getCooldownTicks(ItemStack stack) { return ONE_SHOT_COOLDOWN_TICKS; }

    @Override
    protected final int performUse(ServerPlayer player, ItemStack stack) {
        AwakeningRitualService.start(player, Talent.randomPercent(Talent.randomTalent()));
        return 1;
    }
}
