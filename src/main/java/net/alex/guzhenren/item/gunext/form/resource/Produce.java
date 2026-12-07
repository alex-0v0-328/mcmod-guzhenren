package net.alex.guzhenren.item.gunext.form.resource;

import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import org.jetbrains.annotations.Nullable;

/**
 * 产出型[Produce]下属形态（{@code GuType.PRODUCE}）的两种实现：天元宝莲[Heavenly Essence Treasure Lotus Gu]一族
 * （{@link LotusYield}，只有被动、各只叠加）与九叶生机草[Nine Leaf Vitality Grass]（{@link LeafYield}，轻点摘叶、按住
 * 催生、各株各长各的叶）；两者同属一个形态却行为全异，故用密封接口分开（主会话裁定 Q11）。
 * <ul>
 *   <li>{@link #getRowMismatch} 是两者共有的行规则：无需喂养、含被动；各实现再加自己的用蛊组合。</li>
 *   <li>⚠ 产出型的 1 秒冷却按「玩家 × 形态」记，只有九叶的主动会记会读；宝莲的被动叠加结算不读冷却。</li>
 * </ul>
 */

public sealed interface Produce permits LotusYield, LeafYield {

    static @Nullable String getRowMismatch(GuTagSet tags) {
        if (tags.raise() != GuRaise.NO_NEED) return "is produce raised " + tags.raise() + ", not without feeding";
        return tags.has(GuUse.PASSIVE) ? null : "is produce without a passive use";
    }
}
