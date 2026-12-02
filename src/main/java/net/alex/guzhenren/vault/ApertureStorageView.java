package net.alex.guzhenren.vault;

import net.minecraft.server.level.ServerPlayer;
import org.jetbrains.annotations.NotNull;

/**
 * 镜像空窍存储的容器菜单（{@link ApertureStorageMenu} 与 {@link VitalGuMenu}）的共同约定：菜单只持有存储的窗口副本，
 * 业务数据始终在 {@code ApertureStorageService}。
 * <ul>
 *   <li>⚠ 心跳在完成养护遍历后必须调用 {@link #refresh}：养护每秒可能治疗、补食、移入新蛊或令蛊饿死，若不及时刷新视
 *       图，开启的菜单后续写回过期快照会撤销养护成果甚至复活已饿死的蛊。</li>
 *   <li>⚠ 指令在直接修改存储前必须先调用 {@link #closeFor}：否则在下次心跳刷新前，玩家点击或关闭菜单会把过期窗口写回
 *       并覆盖 {@code /gzr reset} 或 {@code /gzr awaken} 的结果。</li>
 * </ul>
 */

public interface ApertureStorageView {

    void refresh();

    static void closeFor(@NotNull ServerPlayer player) {
        if (player.containerMenu instanceof ApertureStorageView) player.closeContainer();
    }
}
