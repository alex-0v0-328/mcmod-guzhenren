package net.alex.guzhenren.gameplay.immortalaperture.managementpanel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import net.alex.guzhenren.gameplay.immortalaperture.gu.GuRules;
import net.alex.guzhenren.gameplay.immortalaperture.gu.GuState;
import net.alex.guzhenren.gameplay.immortalaperture.gu.GuWork;
import net.alex.guzhenren.gameplay.immortalaperture.state.BlissfulLandData;
import net.alex.guzhenren.gameplay.immortalaperture.state.LandCensus;
import net.alex.guzhenren.gameplay.immortalaperture.state.LandNoticeEvent;
import net.alex.guzhenren.gameplay.immortalaperture.storage.BlissfulStorage;
import net.alex.guzhenren.registry.entity.ModEntityTypeTags;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.NotNull;

/**
 * 「蛊虫」页面板段：福地里每种野生蛊一行（捕获后的蛊虫物品图标、数量、保持数）与「捕获入库」；不自动捕获（Alex 定）。
 * <ul>
 *   <li>行 = 清点到的种类，加上设过保持数、眼下一只没有的种类；按实体 ID 排序。一只没有的种类不知道捕到什么物
 *       品，图标记 {@code minecraft:air}，页面不画。</li>
 *   <li>{@link Section#capturePreview()} 是现在点「捕获入库」会捕几只，规则同 {@link GuWork#capture}。</li>
 * </ul>
 */

public final class GuPart implements PanelSectionSource<GuPart.Section> {

    public static final GuPart INSTANCE = new GuPart();

    private GuPart() {}

    public record Row(@NotNull ResourceLocation type, @NotNull ResourceLocation item, int count, int keep) {

        public static final StreamCodec<RegistryFriendlyByteBuf, Row> STREAM_CODEC = StreamCodec.composite(
                ResourceLocation.STREAM_CODEC, Row::type,
                ResourceLocation.STREAM_CODEC, Row::item,
                ByteBufCodecs.VAR_INT, Row::count,
                ByteBufCodecs.VAR_INT, Row::keep,
                Row::new);
    }

    public record Section(@NotNull List<Row> rows, int capturePreview) implements PanelSection {

        public static final Section EMPTY = new Section(List.of(), 0);
        public static final StreamCodec<RegistryFriendlyByteBuf, Section> STREAM_CODEC = StreamCodec.composite(
                Row.STREAM_CODEC.apply(ByteBufCodecs.list(LIST_CAP)), Section::rows,
                ByteBufCodecs.VAR_INT, Section::capturePreview,
                Section::new);

        @Override
        public @NotNull PanelSectionSource<?> source() { return INSTANCE; }
    }

    //region Actions [操作]
    public record Capture() implements PanelAction {

        public static final PanelAction.Type<Capture> TYPE = new PanelAction.Type<>(Capture.class,
                StreamCodec.unit(new Capture()));

        @Override
        public @NotNull Component perform(@NotNull ActionContext context) {
            BlissfulLandData data = context.data();
            return LandNoticeEvent.text("captured", GuWork.capture(LandCensus.take(context.level(), GuWork.CENSUS),
                    GuState.of(data).keep(), BlissfulStorage.of(data), GuRules.LIMIT));
        }
    }

    public record SetKeep(@NotNull ResourceLocation type, int keep) implements PanelAction {

        public static final PanelAction.Type<SetKeep> TYPE = new PanelAction.Type<>(SetKeep.class,
                StreamCodec.composite(ResourceLocation.STREAM_CODEC, SetKeep::type, ByteBufCodecs.VAR_INT,
                        SetKeep::keep, SetKeep::new));

        @Override
        public @NotNull Component perform(@NotNull ActionContext context) {
            if (isWildGu(type)) GuState.of(context.data()).setKeep(type, keep);
            return Component.empty();
        }
    }
    //endregion

    private static boolean isWildGu(ResourceLocation type) {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(type)
                .map(entity -> entity.is(ModEntityTypeTags.WILD_GU))
                .orElse(false);
    }

    @Override
    public @NotNull Page page() { return Page.INFO; }

    @Override
    public @NotNull StreamCodec<RegistryFriendlyByteBuf, Section> sectionCodec() { return Section.STREAM_CODEC; }

    @Override
    public @NotNull List<PanelAction.Type<?>> actions() {
        return List.of(Capture.TYPE, SetKeep.TYPE);
    }

    @Override
    public @NotNull Section section(@NotNull PanelContext context) {
        ServerLevel level = context.level();
        GuState state = GuState.of(context.data());
        Map<ResourceLocation, List<Mob>> swarms = LandCensus.take(level, GuWork.CENSUS);
        Map<ResourceLocation, List<Mob>> sorted = new TreeMap<>(
                Comparator.comparing(ResourceLocation::toString));
        sorted.putAll(swarms);
        state.keep().keySet().forEach(type -> sorted.putIfAbsent(type, List.of()));
        ResourceLocation none = BuiltInRegistries.ITEM.getKey(Items.AIR);
        List<Row> rows = new ArrayList<>();
        sorted.forEach((type, gus) -> {
            ResourceLocation item = gus.isEmpty() ? none
                    : BuiltInRegistries.ITEM.getKey(GuWork.caughtStack(gus.getFirst()).getItem());
            rows.add(new Row(type, item, gus.size(), state.keep(type)));
        });
        return new Section(rows, GuWork.captureCount(swarms, state.keep(), GuRules.LIMIT));
    }
}
