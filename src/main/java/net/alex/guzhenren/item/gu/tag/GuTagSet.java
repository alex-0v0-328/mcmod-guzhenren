package net.alex.guzhenren.item.gu.tag;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import org.jetbrains.annotations.Nullable;

/**
 * 单只蛊在设计表上的整行标签：流派、下属形态、用蛊（可多选）、养蛊、作用对象（可空）、功倍标记、时长加成标记，由行声明
 * 构造，此后不变。
 * <ul>
 *   <li>{@link #getTagPaths} 是这只蛊的全部叶标签路径，依次为 {@code path/<流派>}、下属形态、每个用蛊、养蛊、作用对象、
 *       功倍标记、{@code bonus/duration} 与 {@code vital_gu/deny}；无对象、无功倍标记、不接收时长加成的省略该项。
 *       {@link #getTagKeys} 是同序的物品标签键。</li>
 *   <li>{@link #bonusDuration} 为真即带 {@code bonus/duration}：算时长时接收永久道痕的固定加时（现只有青牛劳力 +10
 *       秒），由催动与被动上下文统一取一次、在功倍乘过之后再加；六参构造为不接收。</li>
 *   <li>父标签不手写：{@link #getParentTags} 由各轴全部取值的路径推出（去掉最后一段且剩至少两段），数据生成据此写出
 *       引用子标签的父标签文件，如 {@code type/attack} ← {@code #type/attack/moon_blade}。</li>
 *   <li>{@link #deniesVital} 为禁止作本命蛊：道痕蚀刻类、含一次性消耗、或存储型（元老蛊）。</li>
 * </ul>
 */

public record GuTagSet(GuPath path, GuType type, Set<GuUse> uses, GuRaise raise, @Nullable GuTarget target,
                       GuAmplify amplify, boolean bonusDuration) {

    public static final String BONUS_DURATION_PATH = "bonus/duration";
    public static final String VITAL_DENY_PATH = "vital_gu/deny";
    private static final String PATH_ROOT = "path";

    public GuTagSet {
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(raise, "raise");
        Objects.requireNonNull(amplify, "amplify");
        EnumSet<GuUse> copy = EnumSet.noneOf(GuUse.class);
        copy.addAll(uses);
        uses = Collections.unmodifiableSet(copy);
    }

    public GuTagSet(GuPath path, GuType type, Set<GuUse> uses, GuRaise raise, @Nullable GuTarget target,
                    GuAmplify amplify) {
        this(path, type, uses, raise, target, amplify, false);
    }

    public boolean has(GuUse use) { return uses.contains(use); }

    public boolean deniesVital() {
        return type.getCategory() == GuCategory.CARVING_MARKS || has(GuUse.CONSUMABLE) || type == GuType.STORAGE;
    }

    //region tag files [标签文件]
    public static String getPathTagPath(GuPath path) {
        return PATH_ROOT + TagPaths.SEPARATOR + path.getSerializedName();
    }

    public List<String> getTagPaths() {
        List<String> paths = new ArrayList<>();
        paths.add(getPathTagPath(path));
        paths.add(type.getTagPath());
        for (GuUse use : uses) paths.add(use.getTagPath());
        paths.add(raise.getTagPath());
        if (target != null) paths.add(target.getTagPath());
        String amplifyPath = amplify.getTagPath();
        if (amplifyPath != null) paths.add(amplifyPath);
        if (bonusDuration) paths.add(BONUS_DURATION_PATH);
        if (deniesVital()) paths.add(VITAL_DENY_PATH);
        return paths;
    }

    public List<TagKey<Item>> getTagKeys() { return getTagPaths().stream().map(GuTagSet::createTagKey).toList(); }

    public static TagKey<Item> createTagKey(String tagPath) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(Guzhenren.MOD_ID, tagPath));
    }

    /** 父标签路径 → 直接子标签路径（按各轴声明顺序），由各轴全部取值推出。 */
    public static Map<String, List<String>> getParentTags() {
        Map<String, List<String>> parents = new LinkedHashMap<>();
        Stream.of(Stream.of(GuType.values()).map(GuType::getTagPath),
                        Stream.of(GuRaise.values()).map(GuRaise::getTagPath),
                        Stream.of(GuTarget.values()).map(GuTarget::getTagPath))
                .flatMap(stream -> stream)
                .forEach(child -> {
                    String parent = TagPaths.getParent(child);
                    if (parent != null) parents.computeIfAbsent(parent, key -> new ArrayList<>()).add(child);
                });
        Map<String, List<String>> frozen = new LinkedHashMap<>();
        parents.forEach((parent, children) -> frozen.put(parent, List.copyOf(children)));
        return Collections.unmodifiableMap(frozen);
    }
    //endregion
}
