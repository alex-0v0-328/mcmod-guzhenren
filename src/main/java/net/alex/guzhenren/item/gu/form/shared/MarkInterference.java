package net.alex.guzhenren.item.gu.form.shared;

import java.util.List;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 力道分支道痕互斥的物品侧门槛：待催动蛊的分支与玩家已有的力道分支互斥（{@link StrengthPathBranch#interferesWith}）时给
 * 出拒绝。
 * <ul>
 *   <li>兽力、人力与限时兽力增幅的形态在 {@code check} 里先调 {@link #check}，赶在扣费前给出统一提示；
 *       {@link PathStrengthService} 写入端同样强校验，本类只管提示语。</li>
 *   <li>同三个形态在 {@code appendTooltip} 里调 {@link #appendBranch}，提示框加一行灰色的力道分支名（兽力虚影流 /
 *       人力钧力流）；分支由形态决定，宿主不认分支。</li>
 * </ul>
 */

public final class MarkInterference {

    private static final String FAILED_MARK_INTERFERENCE = "guzhenren.item.failed.mark_interference";

    private MarkInterference() {}

    public static @Nullable Refusal check(@NotNull Player player, @NotNull StrengthPathBranch branch) {
        return PathStrengthService.getInterference(player, branch) != null
                ? new Refusal(FAILED_MARK_INTERFERENCE) : null;
    }

    public static void appendBranch(@NotNull List<Component> lines, @NotNull StrengthPathBranch branch) {
        lines.add(Component.translatable(branch.getTranslationKey()).withStyle(ChatFormatting.GRAY));
    }
}
