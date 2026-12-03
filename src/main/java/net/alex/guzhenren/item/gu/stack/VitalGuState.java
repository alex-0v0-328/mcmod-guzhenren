package net.alex.guzhenren.item.gu.stack;

import java.util.UUID;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.registry.item.ModDataComponents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * 物品栈的本命蛊[Vital Gu]绑定状态工具：作为 {@code VITAL_OWNER}、{@code VITAL_APERTURE}、{@code VITAL_TOKEN} 三项数据
 * 组件的唯一读写入口。
 * <ul>
 *   <li>任意物品栈均可安全查询绑定状态，但只有持续照顾型蛊[Tended Gu]允许被绑定；凡蛊基类 {@link MortalGuItem} 负责在名
 *       称与光效上呈现本命标记。</li>
 *   <li>空窍归属按种类（{@code ApertureData.PRIMARY} / {@code SECOND}）而非下标索引记录：当希望蛊[Hope Gu]把第一空窍插
 *       入独立的第二空窍之前时，原有绑定依然有效；{@link #bind} 存入下标对应的空窍种类，{@link #getBoundIndex} 再按持有
 *       者当前空窍列表映射回索引。</li>
 *   <li>每个空窍至多认领一只本命蛊：{@link #bind} 会写入新的随机令牌，只有与空窍存储所记令牌一致的物品才被视为当前有效
 *       本命蛊（{@link #isCurrentVital}），旧蛊失效：免伤死、免炼废、只拒不强行等豁免统一经 {@link #isLiveVital} 判定，
 *       主人在线且令牌不符即就地解绑为普通蛊，主人离线无从核对则按标记算。</li>
 *   <li>主人非保留物品栏死亡时由 {@link #diesWithOwner} 裁定：现任本命蛊随主人消亡（由调用方移除），主人自己的旧本命标
 *       记就地清除为普通蛊；须在存储令牌随死亡重置之前调用。</li>
 * </ul>
 */

public final class VitalGuState {

    private VitalGuState() {}

    public static @Nullable UUID getOwner(ItemStack stack) {
        return stack.get(ModDataComponents.VITAL_OWNER);
    }

    public static boolean isVital(ItemStack stack) {
        return stack.has(ModDataComponents.VITAL_OWNER);
    }

    public static boolean isVitalOf(ItemStack stack, Player player) { return player.getUUID().equals(getOwner(stack)); }

    public static boolean isForeignVital(ItemStack stack, Player player) {
        return isVital(stack) && !isVitalOf(stack, player);
    }

    public static int getBoundAperture(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.VITAL_APERTURE, ApertureData.PRIMARY);
    }

    public static int getBoundIndex(ItemStack stack, Player owner) {
        return ApertureService.get(owner).indexOf(getBoundAperture(stack));
    }

    public static long getToken(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.VITAL_TOKEN, 0L);
    }

    public static boolean isCurrentVital(ItemStack stack, ServerPlayer owner) {
        long token = getToken(stack);
        return token != 0L && isVitalOf(stack, owner)
                && token == ApertureStorageService.getVitalToken(owner, getBoundAperture(stack));
    }

    public static boolean isLiveVital(ItemStack stack, MinecraftServer server) {
        UUID owner = getOwner(stack);
        if (owner == null) return false;

        ServerPlayer online = server.getPlayerList().getPlayer(owner);
        if (online == null || isCurrentVital(stack, online)) return true;

        unbind(stack);
        return false;
    }

    public static void bind(ItemStack stack, ServerPlayer player, int index) {
        long token = player.getRandom().nextLong();
        stack.set(ModDataComponents.VITAL_OWNER, player.getUUID());
        stack.set(ModDataComponents.VITAL_APERTURE, ApertureService.get(player).getKindAt(index));
        stack.set(ModDataComponents.VITAL_TOKEN, token == 0L ? 1L : token);
    }

    public static boolean diesWithOwner(ItemStack stack, ServerPlayer owner) {
        if (!isVitalOf(stack, owner)) return false;
        if (isCurrentVital(stack, owner)) return true;

        unbind(stack);
        return false;
    }

    public static void setBoundAperture(ItemStack stack, int kind) {
        stack.set(ModDataComponents.VITAL_APERTURE, kind);
    }

    public static void unbind(ItemStack stack) {
        stack.remove(ModDataComponents.VITAL_OWNER);
        stack.remove(ModDataComponents.VITAL_APERTURE);
        stack.remove(ModDataComponents.VITAL_TOKEN);
    }
}
