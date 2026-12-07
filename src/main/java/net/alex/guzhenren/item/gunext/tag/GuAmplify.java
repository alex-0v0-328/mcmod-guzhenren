package net.alex.guzhenren.item.gunext.tag;

import java.util.Locale;
import org.jetbrains.annotations.Nullable;

/**
 * 功倍标记：设计表「特殊标记」里的 {@code #amplify/*}，说明功倍蛊[Amplify Effect Gu]增幅这只蛊的哪一项。
 * <ul>
 *   <li>{@link #ATTACK} 增幅之后若干次攻击的伤害，{@link #SHIELD} 增幅下一次护盾的强度，{@link #DURATION} 延长下一次
 *       效果的持续时间；{@link #NONE} 为无标记、不可增幅，不出标签（{@link #getTagPath} 为 {@code null}）。</li>
 *   <li>⚠ {@link #ATTACK} 的增幅次数按目标养蛊频率定，只许按天计三档挂，由行声明的启动校验把关。</li>
 * </ul>
 */

public enum GuAmplify {

    NONE,
    ATTACK,
    SHIELD,
    DURATION;

    private static final String ROOT = "amplify";

    public boolean isMarked() { return this != NONE; }

    public @Nullable String getTagPath() {
        return isMarked() ? ROOT + TagPaths.SEPARATOR + name().toLowerCase(Locale.ROOT) : null;
    }

    public @Nullable String getTranslationKey() {
        String path = getTagPath();
        return path == null ? null : TagPaths.toTranslationKey(path);
    }
}
