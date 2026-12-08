package net.alex.guzhenren.item.gu.engine.cast;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.clock.TimeFlow;
import net.alex.guzhenren.item.gu.row.GuRows;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.registry.attachment.ModAttachments;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;

/**
 * 下属形态冷却的唯一读写入口：按「玩家 × {@link GuType}」记（主会话裁定 Q3），同形态的各只蛊共用一条冷却，带两只月光蛊
 * 不能把 0.5 秒减半，用完横冲蛊后直撞蛊也在冷却。
 * <ul>
 *   <li>真值是玩家附件 {@link GuCooldownData} 里的到期游戏刻（持久化、同步本人，重登与换容器照样生效）；原版物品冷却只是
 *       镜像，用来挡点击并画扇形转圈，{@link #start} 与 {@link #mirror} 只镜像到该形态实际记冷却的已注册物品
 *       （{@link GuRows#getCooldownItems}）：自力更生蛊、苦力蛊的被动照旧在物品上画 60 秒转圈；天元宝莲、九叶的被动不读
 *       不记冷却，宝莲不因九叶催动而显示冷却。</li>
 *   <li>时长取 {@code GuType.getCooldown().getTicks(rank)}（{@link #getTicks}），{@code Cooldown.NONE} 即 0、不记。</li>
 *   <li>⚠ 时间流速规则：{@link #createUntil} 写入时按当时流速缩短等待（{@link TimeFlow#shortenWait}），读取时不再缩放，
 *       免得进行中的冷却随流速跳变；{@link #untilLeft} 只认最慢流速（{@link TimeFlow#MIN_RATE}）拉长后的窗口内的到期时
 *       刻，越过即判为跨存档的异世界时间戳、视为无冷却。窗口按该形态最高转（五转）的时长算，同形态不同转数共用一条也不
 *       会被误判。</li>
 *   <li>{@link #mirror} 只在原版冷却空着时补写（拒绝时顺手补回重登丢掉的镜像）；{@link #remirror} 供登录时一次补齐。</li>
 *   <li>⚠ 一次性蛊与炼化完成的 0.25 秒是系统级输入保护（{@code CastFlow.INPUT_GUARD_TICKS}），只挂在原版物品冷却上、
 *       按真实时间计，不进本类。读收 {@link Player}，改收 {@link ServerPlayer}；附件不经 {@code PlayerData} 门面读写，
 *       因为那一层不认物品包。</li>
 * </ul>
 */

public final class GuCooldowns {

    private GuCooldowns() {}

    //region the arithmetic [纯算术]
    public static int getTicks(GuType type, Rank rank) { return type.getCooldown().getTicks(rank); }

    public static int getWindow(GuType type) { return getTicks(type, Rank.HIGHEST); }

    public static long createUntil(long now, double rate, int ticks) { return now + TimeFlow.shortenWait(rate, ticks); }

    public static int untilLeft(long now, long until, int window) {
        if (until == GuCooldownData.NO_UNTIL || window <= 0) return 0;

        long left = until - now;
        return left <= 0L || left > TimeFlow.shortenWait(TimeFlow.MIN_RATE, window) ? 0 : (int) left;
    }
    //endregion

    //region reading [读]
    public static GuCooldownData get(Player player) { return player.getData(ModAttachments.GU_COOLDOWN); }

    public static int getLeft(Player player, GuType type) {
        return untilLeft(player.level().getGameTime(), get(player).getUntil(type), getWindow(type));
    }
    //endregion

    //region writing [写]
    public static void start(ServerPlayer player, GuType type, Rank rank) {
        int ticks = getTicks(type, rank);
        if (ticks <= 0) return;

        long now = player.level().getGameTime();
        long until = createUntil(now, TimeFlow.getRate(player), ticks);
        GuCooldownData next = get(player).with(type, until, now);
        if (!next.equals(get(player))) player.setData(ModAttachments.GU_COOLDOWN, next);

        int left = (int) (until - now);
        for (Item item : GuRows.getCooldownItems(type)) player.getCooldowns().addCooldown(item, left);
    }

    public static void mirror(ServerPlayer player, GuType type, int left) {
        if (left <= 0) return;

        ItemCooldowns cooldowns = player.getCooldowns();
        for (Item item : GuRows.getCooldownItems(type)) {
            if (!cooldowns.isOnCooldown(item)) cooldowns.addCooldown(item, left);
        }
    }

    public static void remirror(ServerPlayer player) {
        for (GuType type : GuType.values()) mirror(player, type, getLeft(player, type));
    }
    //endregion
}
