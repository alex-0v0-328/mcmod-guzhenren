package net.alex.guzhenren.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.lwjgl.glfw.GLFW;

/**
 * 模组客户端按键绑定，均在原版「按键控制」界面的「蛊真人」分类下可改键，绑定至 {@code IN_GAME} 上下文以避免与其他模组同
 * 键冲突。
 * <ul>
 *   <li>{@code OPEN_INFO}（默认 B 键）打开 {@link net.alex.guzhenren.client.screen.PlayerInfoScreen}；信息界面自身则通
 *       过不分上下文的 {@code KeyMapping#matches} 用同一按键关闭界面。</li>
 *   <li>{@code DASH_PLUNGE}（默认左 Alt 键）是冲撞与坠击共用的同一个可改键：按住它再按移动方向键发起冲撞
 *       （{@link net.alex.guzhenren.client.input.DashInput}），在空中与潜行键组合发起坠击
 *       （{@link net.alex.guzhenren.client.input.PlungeInput}）；两处只读这一个绑定，不再各自写死 Alt。</li>
 * </ul>
 */

public final class ModKeyMappings {

    private ModKeyMappings() {}

    public static final String CATEGORY = "key.categories.guzhenren";
    public static final KeyMapping OPEN_INFO =
            new KeyMapping("key.guzhenren.open_info", KeyConflictContext.IN_GAME,
                    InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY);
    public static final KeyMapping DASH_PLUNGE =
            new KeyMapping("key.guzhenren.dash_plunge", KeyConflictContext.IN_GAME,
                    InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, CATEGORY);
}
