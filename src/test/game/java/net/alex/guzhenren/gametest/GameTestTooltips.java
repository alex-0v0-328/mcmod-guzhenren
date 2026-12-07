package net.alex.guzhenren.gametest;

import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import org.jetbrains.annotations.NotNull;

/**
 * 提示框的测试取法：{@link #lines} 取物品自己追加的行（不含蛊名），{@link #zhCn} 把蛊名与这些行按生成的 zh_cn 渲染成
 * 玩家看到的字。
 * <ul>
 *   <li>{@link #SHIFT} 是按住 Shift 的提示框标志；服务端的 {@link TooltipFlag#NORMAL} 永远读作没按。</li>
 *   <li>⚠ 渲染期间临时注入 zh_cn 的 {@link Language}，同一调用内换回原实例；游戏测试都在服务端线程上跑，不会有别的
 *       测试在中途读到它。</li>
 * </ul>
 */

public final class GameTestTooltips {

    public static final TooltipFlag SHIFT = new TooltipFlag() {
        @Override
        public boolean isAdvanced() { return false; }

        @Override
        public boolean isCreative() { return false; }

        @Override
        public boolean hasShiftDown() { return true; }
    };
    private static final Map<String, String> ZH_CN = loadZhCn();

    private GameTestTooltips() {}

    public static List<Component> lines(ItemStack stack, TooltipFlag flag) {
        List<Component> lines = new ArrayList<>();
        stack.getItem().appendHoverText(stack, Item.TooltipContext.EMPTY, lines, flag);
        return lines;
    }

    /** 蛊名加提示框各行，按 zh_cn 渲染。 */
    public static List<String> zhCn(ItemStack stack, TooltipFlag flag) {
        Language previous = Language.getInstance();
        Language.inject(new ZhCn());
        try {
            List<String> rendered = new ArrayList<>();
            rendered.add(stack.getHoverName().getString());
            for (Component line : lines(stack, flag)) rendered.add(line.getString());
            return rendered;
        } finally {
            Language.inject(previous);
        }
    }

    private static Map<String, String> loadZhCn() {
        try (InputStream stream = GameTestTooltips.class.getResourceAsStream("/assets/guzhenren/lang/zh_cn.json")) {
            Map<String, String> entries = new HashMap<>();
            JsonParser.parseReader(new InputStreamReader(Objects.requireNonNull(stream, "zh_cn.json"),
                            StandardCharsets.UTF_8)).getAsJsonObject().entrySet()
                    .forEach(entry -> entries.put(entry.getKey(), entry.getValue().getAsString()));
            return entries;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static final class ZhCn extends Language {
        @Override
        public @NotNull String getOrDefault(@NotNull String key, @NotNull String defaultValue) {
            return ZH_CN.getOrDefault(key, defaultValue);
        }

        @Override
        public boolean has(@NotNull String id) { return ZH_CN.containsKey(id); }

        @Override
        public boolean isDefaultRightToLeft() { return false; }

        @Override
        public @NotNull FormattedCharSequence getVisualOrder(@NotNull FormattedText text) {
            return FormattedCharSequence.EMPTY;
        }
    }
}
