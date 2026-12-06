package net.alex.guzhenren.item.gu.tag;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/**
 * 单只凡蛊的全部标签：流派、功能、对象、功倍、形态、用法、频率七列，注册期由宿主构造一次，此后不变。
 * <ul>
 *   <li>注册链是唯一真源：功能、对象、功倍三列手写于 {@code GuProperties}，其余四列推导；数据生成按 {@link #getTagKeys}
 *       写出的物品标签文件只给外部模组与配方读。</li>
 *   <li>{@link #getMask} 把七列压进一个 {@code long}：流派占低 6 位存序号加一，其余每个取值独占一位（起始位见各
 *       {@code *_SHIFT}）；{@link GuTagQuery} 据此一次位与判定任意标签组合，不分配对象。</li>
 *   <li>{@link #formatLine} 是提示框的「功能 · 对象 · 频率」行：只含 {@code func_*} 的蛊不显示整行，纯增益蛊从对象起，
 *       一次性蛊在频率位显示「一次性」，没有频率的蛊省略频率段。</li>
 * </ul>
 */

public final class GuTags {

    static final int PATH_BITS = 6;
    static final long PATH_MASK = (1L << PATH_BITS) - 1L;
    static final int FUNCTION_SHIFT = PATH_BITS;
    static final int TARGET_SHIFT = FUNCTION_SHIFT + 17;
    static final int AMPLIFY_SHIFT = TARGET_SHIFT + 5;
    static final int FORM_SHIFT = AMPLIFY_SHIFT + 4;
    static final int USE_SHIFT = FORM_SHIFT + 5;
    static final int FREQUENCY_SHIFT = USE_SHIFT + 2;
    private static final String PATH_PREFIX = "path_";
    private static final String SEPARATOR = " · ";

    static {
        if (GuPath.values().length > PATH_MASK || GuFunction.values().length > TARGET_SHIFT - FUNCTION_SHIFT
                || GuTarget.values().length > AMPLIFY_SHIFT - TARGET_SHIFT
                || GuAmplify.values().length > FORM_SHIFT - AMPLIFY_SHIFT
                || GuForm.values().length > USE_SHIFT - FORM_SHIFT
                || GuUse.values().length > FREQUENCY_SHIFT - USE_SHIFT) {
            throw new IllegalStateException("a Gu tag column outgrew its bits in the tag mask");
        }
    }

    private final GuPath path;
    private final @Nullable GuFunction function;
    private final GuTarget target;
    private final GuAmplify amplify;
    private final GuForm form;
    private final GuUse use;
    private final @Nullable GuFrequency frequency;
    private final long mask;

    private GuTags(GuPath path, @Nullable GuFunction function, GuTarget target, GuAmplify amplify, GuForm form,
                   GuUse use, @Nullable GuFrequency frequency) {
        this.path = path;
        this.function = function;
        this.target = target;
        this.amplify = amplify;
        this.form = form;
        this.use = use;
        this.frequency = frequency;
        this.mask = getPathBits(path) | (function == null ? 0L : function.getBit()) | target.getBit()
                | amplify.getBit() | form.getBit() | use.getBit() | (frequency == null ? 0L : frequency.getBit());
    }

    public static GuTags of(GuPath path, @Nullable GuFunction function, GuTarget target, GuAmplify amplify,
                            GuForm form, GuUse use, @Nullable GuFrequency frequency) {
        return new GuTags(path, function, target, amplify, form, use, frequency);
    }

    static long getPathBits(GuPath path) { return path.ordinal() + 1L; }

    public static String getPathTagName(GuPath path) { return PATH_PREFIX + path.getSerializedName(); }

    public static TagKey<Item> createTagKey(String tagName) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Guzhenren.MOD_ID, tagName));
    }

    //region the columns [各列]
    public GuPath getPath() { return path; }

    public @Nullable GuFunction getFunction() { return function; }

    public GuTarget getTarget() { return target; }

    public GuAmplify getAmplify() { return amplify; }

    public GuForm getForm() { return form; }

    public GuUse getUse() { return use; }

    public @Nullable GuFrequency getFrequency() { return frequency; }

    public long getMask() { return mask; }

    public boolean has(GuTag tag) { return (mask & tag.getBit()) != 0L; }
    //endregion

    //region tag files [标签文件]
    public List<String> getTagNames() {
        List<String> names = new ArrayList<>(7);
        names.add(getPathTagName(path));
        if (function != null) names.add(function.getTagName());
        names.add(target.getTagName());
        names.add(amplify.getTagName());
        names.add(form.getTagName());
        names.add(use.getTagName());
        if (frequency != null) names.add(frequency.getTagName());
        return names;
    }

    public List<TagKey<Item>> getTagKeys() { return getTagNames().stream().map(GuTags::createTagKey).toList(); }
    //endregion

    //region display [显示]
    public @Nullable MutableComponent formatLine() {
        if (function != null && !function.isShown()) return null;

        MutableComponent line = Component.translatable(target.getTranslationKey());
        if (function != null) {
            line = Component.translatable(function.getTranslationKey()).append(SEPARATOR).append(line);
        }
        if (use == GuUse.ONCE) return line.append(SEPARATOR).append(Component.translatable(use.getTranslationKey()));
        return frequency == null ? line
                : line.append(SEPARATOR).append(Component.translatable(frequency.getTranslationKey()));
    }
    //endregion
}
