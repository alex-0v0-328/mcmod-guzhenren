package net.alex.guzhenren.item.gunext.form.carving;

import java.util.Set;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import org.jetbrains.annotations.Nullable;

/**
 * 道痕蚀刻类各形态共用的行声明核对：设计表蚀刻类各行一律只灌注、按用计养蛊、作用自身肉体、不带功倍标记，不搭时给出
 * 说明交行声明点名抛异常。
 * <ul>
 *   <li>灌注与按用计成对、食物有无先由 {@code GuRow.validate} 查过，这里只补蚀刻类自己的约束；{@link #getPathMismatch}
 *       供兽力与人力核对流派：它们的道痕由 {@code PathStrengthService} 按力道写，行的流派须同为力道。</li>
 * </ul>
 */

final class CarvingRows {

    private static final Set<GuUse> INFUSE_ONLY = Set.of(GuUse.INFUSE);

    private CarvingRows() {}

    static @Nullable String getMismatch(GuTagSet tags) {
        if (tags.raise() != GuRaise.BY_USAGE) {
            return "carves path marks but is raised " + tags.raise() + ", not by usage";
        }
        if (!INFUSE_ONLY.equals(tags.uses())) {
            return "carves path marks but declares the uses " + tags.uses() + ", not infuse alone";
        }
        if (tags.target() != GuTarget.SELF_BODY) {
            return "carves path marks into " + tags.target() + ", not the body";
        }
        return tags.amplify().isMarked() ? "carves path marks but takes the amplify mark " + tags.amplify() : null;
    }

    static @Nullable String getPathMismatch(GuTagSet tags, GuPath path) {
        return tags.path() == path ? null : "lays " + path.getSerializedName() + " marks but sits on the path "
                + tags.path().getSerializedName();
    }
}
