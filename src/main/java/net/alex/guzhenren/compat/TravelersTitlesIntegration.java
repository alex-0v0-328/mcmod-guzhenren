package net.alex.guzhenren.compat;

import com.google.common.base.Suppliers;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.alex.guzhenren.Guzhenren;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.fml.ModList;

/**
 * Traveler's Titles 联动：给地名标题[Place Title]排队用，只读它此刻有没有群系或维度标题在显示。
 * <ul>
 *   <li>不引入编译期依赖：反射读 {@value #COMMON} 的静态字段 {@code titleManager}，再读其群系、维度两个渲染器的
 *       {@code titleTimer}；该计时在标题出现时置为淡入 + 停留 + 淡出刻数、逐刻减到 0，大于 0 即正在显示。</li>
 *   <li>它的标题画在自己的 GUI 图层 {@link #LAYER} 上，客户端可按图层名取消绘制。</li>
 *   <li>反射句柄首次查询时经 {@code Suppliers.memoize} 解析一次，捆成 {@link Handles}。</li>
 *   <li>⚠ 未安装或反射失败（字段改名）时 {@link #isShowingTitle} 恒为 {@code false}，只记一条警告，地名标题照常立刻显
 *       示。运行中读取失败时置可变静态的 {@code invalid}：句柄已缓存、无法撤回，只能用这一标记让此后的查询全部跳过；
 *       只在客户端线程读写。</li>
 * </ul>
 */

public final class TravelersTitlesIntegration {

    public static final String MOD_ID = "travelerstitles";
    public static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(MOD_ID, "overlay");
    static final String COMMON = "com.yungnickyoung.minecraft.travelerstitles.TravelersTitlesCommon";
    private static final String[] RENDERERS = { "biomeTitleRenderer", "dimensionTitleRenderer" };
    private static final Supplier<Optional<Handles>> HANDLES = Suppliers.memoize(TravelersTitlesIntegration::resolve);
    private static boolean invalid;

    private TravelersTitlesIntegration() {}

    public static boolean isShowingTitle() {
        Handles handles = HANDLES.get().orElse(null);
        if (handles == null || invalid) return false;

        try {
            Object titles = handles.manager().get(null);
            if (titles == null) return false;

            for (Field field : handles.renderers()) {
                Object renderer = field.get(titles);
                if (renderer != null && handles.timer().getInt(renderer) > 0) return true;
            }
            return false;
        } catch (ReflectiveOperationException | RuntimeException exception) {
            Guzhenren.LOGGER.warn("Cannot read Traveler's Titles state; place titles no longer wait for it", exception);
            invalid = true;
            return false;
        }
    }

    private static Optional<Handles> resolve() {
        if (!ModList.get().isLoaded(MOD_ID)) return Optional.empty();

        try {
            Field titleManager = Class.forName(COMMON).getField("titleManager");
            Class<?> managerType = titleManager.getType();
            List<Field> fields = new ArrayList<>(RENDERERS.length);
            for (String renderer : RENDERERS) fields.add(managerType.getField(renderer));
            Field timer = fields.getFirst().getType().getField("titleTimer");
            return Optional.of(new Handles(titleManager, List.copyOf(fields), timer));
        } catch (ReflectiveOperationException | RuntimeException exception) {
            Guzhenren.LOGGER.warn("Traveler's Titles changed its fields; place titles no longer wait for it", exception);
            return Optional.empty();
        }
    }

    private record Handles(Field manager, List<Field> renderers, Field timer) {}
}
