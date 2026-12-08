package net.alex.guzhenren.client.input;

import java.util.Optional;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.client.radial.RadialMenu;
import net.alex.guzhenren.client.slider.HoldSlider;
import net.alex.guzhenren.compat.EpicFightClientIntegration;
import net.alex.guzhenren.gameplay.dimension.TreasureYellowHeavenGuard;
import net.alex.guzhenren.item.GuItem;
import net.alex.guzhenren.item.gu.form.attack.MoonBlade;
import net.alex.guzhenren.item.gu.form.attack.moonblade.MoonBladeDrive;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.network.payload.MoonBladePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

/**
 * 月刃蛊（月光蛊[Moonlight Gu]、月芒蛊[Moonglow Gu]、血月蛊[Blood Moon Gu]）的客户端输入处理器。
 * <ul>
 *   <li>主手持有已炼化的月刃蛊（{@link MoonBladeDrive#isBladeGu}）按右键时拦截原版物品使用，改为记一次按住；按住不满
 *       {@link GuItem#TAP_TICKS} 个 tick 就松开（{@link MoonBladeTap}）即向服务端发送 {@link MoonBladePayload}，按满
 *       后再松开不发包。野生月刃蛊与副手月刃蛊保留原版点击（野生按住炼化）；旁观者与身处宝黄天[Treasure Yellow Heaven]
 *       时把点击交还原版，与服务端一样拒绝。</li>
 *   <li>按住期间吞掉其余交互键与滚轮，并与 {@link RadialMenu}、{@link HoldSlider} 的按住互斥（{@link #isHolding}）；
 *       松开使用键或切换主手使蛊离手都会结束按住，仅前者发包。按住追踪快捷栏位与物品类型而非物品栈实例（服务端每秒的
 *       饱食心跳会重新同步物品栈）；打开界面或登出时直接丢弃按住。唯一可变静态字段 {@code press} 只存这一次按住。</li>
 *   <li>发包时附带锁定目标 ID（{@link #aimedTarget}）：优先取 {@link EpicFightClientIntegration#getLockOnTarget}，否则
 *       选取准星下主手月刃蛊变体的 {@link MoonBladeDrive#aimRange} 格内的活体（碰撞箱放宽 {@link #AIM_SLACK} 并遇方块截断），
 *       均无目标则发 {@link MoonBladeDrive#NO_TARGET}；服务端会在月刃转向追踪前再次校验。</li>
 * </ul>
 */

@EventBusSubscriber(modid = Guzhenren.MOD_ID, value = Dist.CLIENT)
public final class MoonBladeInput {

    private static final double AIM_SLACK = 0.5D;
    private static @Nullable Press press;

    private record Press(LocalPlayer player, int slot, Item item, MoonBladeTap tap) {

        private boolean isInHand() {
            return player.getInventory().selected == slot && player.getMainHandItem().is(item);
        }
    }

    private MoonBladeInput() {}

    public static boolean isHolding() { return press != null; }

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (press != null) {
            event.setCanceled(true);
            event.setSwingHand(false);
            return;
        }
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (RadialMenu.isHolding() || HoldSlider.isHolding()) return;

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator() || TreasureYellowHeavenGuard.isInside(player)) return;
        ItemStack held = player.getMainHandItem();
        if (!MoonBladeDrive.isBladeGu(held)) return;

        event.setCanceled(true);
        event.setSwingHand(false);
        press = new Press(player, player.getInventory().selected, held.getItem(), new MoonBladeTap(GuItem.TAP_TICKS));
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Press current = press;
        if (current == null) return;

        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || minecraft.screen != null) {
            press = null;
            return;
        }
        if (minecraft.options.keyUse.isDown() && current.isInHand()) {
            current.tap().hold();
            return;
        }
        press = null;
        if (current.tap().isTap() && current.isInHand()) {
            PacketDistributor.sendToServer(new MoonBladePayload(aimedTarget(current.player())));
        }
    }

    @SubscribeEvent
    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        if (press != null) event.setCanceled(true);
    }

    /** 月刃要转向的实体 id：Epic Fight 锁定目标（不限距离），否则准星下该变体 {@link MoonBladeDrive#aimRange} 格内的活体。 */
    private static int aimedTarget(LocalPlayer player) {
        LivingEntity locked = EpicFightClientIntegration.getLockOnTarget();
        if (locked != null) return locked.getId();
        GuRow row = GuRow.of(player.getMainHandItem());
        if (row == null || !(row.getForm() instanceof MoonBlade blade)) return MoonBladeDrive.NO_TARGET;

        Vec3 eye = player.getEyePosition();
        Vec3 end = eye.add(player.getLookAngle().scale(MoonBladeDrive.aimRange(blade.getVariant())));
        HitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) end = block.getLocation();

        AABB sweep = new AABB(eye, end).inflate(AIM_SLACK);
        Entity nearest = null;
        double nearestDistance = Double.MAX_VALUE;
        for (Entity entity : player.level().getEntities(player, sweep, MoonBladeInput::isAimable)) {
            Optional<Vec3> clipped = entity.getBoundingBox().inflate(AIM_SLACK).clip(eye, end);
            if (clipped.isEmpty()) continue;
            double distance = eye.distanceToSqr(clipped.get());
            if (distance < nearestDistance) {
                nearest = entity;
                nearestDistance = distance;
            }
        }
        return nearest == null ? MoonBladeDrive.NO_TARGET : nearest.getId();
    }

    private static boolean isAimable(Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && !living.isSpectator()
                && living.canBeHitByProjectile();
    }
}
