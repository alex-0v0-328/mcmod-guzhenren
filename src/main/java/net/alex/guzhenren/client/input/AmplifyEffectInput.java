package net.alex.guzhenren.client.input;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.client.radial.RadialMenu;
import net.alex.guzhenren.client.slider.HoldSlider;
import net.alex.guzhenren.core.ActionBar;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.dimension.TreasureYellowHeavenGuard;
import net.alex.guzhenren.item.gu.engine.amplify.AmplifyEngine;
import net.alex.guzhenren.item.gu.form.amplify.AmplifyForm;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.network.payload.AmplifyPickPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * 功倍蛊[Amplify Effect Gu]的客户端输入处理器。
 * <ul>
 *   <li>主手持有已炼化的功倍蛊并按下右键时，拦截原版物品使用并改为按住唤出 {@link RadialMenu}，展示快捷栏中可被它功倍的
 *       蛊；选中扇区后发送携带对应栏位的 {@link AmplifyPickPayload}，服务端重查后催动功倍蛊、把增幅挂到该蛊上；
 *       野生功倍蛊则将点击交还原版以保留长按炼化。</li>
 *   <li>扇区候选由 {@link AmplifyEngine#canAttach} 过滤得出（已挂着未用完增幅的蛊不进候选，Alex 定）；选目标不催动目标
 *       蛊，只有功倍蛊自身处于原版冷却时扇区禁用。松开使用键或切换主手使功倍蛊离手都会结束本次按住，仅松开使用键且命中
 *       有效扇区时才发包。</li>
 *   <li>按住过程追踪快捷栏位与物品类型而非物品栈实例：服务端每秒的饱食心跳会重新同步物品栈，不能因此打断按住（同
 *       {@code PrimevalElderInput}）。旁观者与身处宝黄天[Treasure Yellow Heaven]时把点击交还原版，与服务端一样拒绝。
 *       </li>
 * </ul>
 */

@EventBusSubscriber(modid = Guzhenren.MOD_ID, value = Dist.CLIENT)
public final class AmplifyEffectInput {

    private static final String FAILED_NO_TARGET = "guzhenren.item.failed.amplify_no_target";

    private AmplifyEffectInput() {}

    @SubscribeEvent
    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND) return;
        if (RadialMenu.isHolding() || HoldSlider.isHolding() || MoonBladeInput.isHolding()) return;

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || player.isSpectator() || TreasureYellowHeavenGuard.isInside(player)) return;
        ItemStack stack = player.getMainHandItem();
        GuRow row = GuRow.of(stack);
        if (row == null || !AmplifyForm.isReadyAmplifier(stack)) return;

        event.setCanceled(true);
        event.setSwingHand(false);
        RadialMenu.hold(new Hotbar(player, player.getInventory().selected, stack.getItem(), row.getRank()));
    }

    private static final class Hotbar implements RadialMenu.Owner {

        private final LocalPlayer player;
        private final int slot;
        private final Item amplifier;
        private final Rank rank;
        private final List<Integer> slots = new ArrayList<>();

        private Hotbar(LocalPlayer player, int slot, Item amplifier, Rank rank) {
            this.player = player;
            this.slot = slot;
            this.amplifier = amplifier;
            this.rank = rank;
        }

        @Override
        public boolean isHeld() {
            return Minecraft.getInstance().options.keyUse.isDown() && isInHand();
        }

        @Override
        public List<RadialMenu.Entry> entries() {
            slots.clear();
            boolean ready = !player.getCooldowns().isOnCooldown(amplifier);
            List<RadialMenu.Entry> entries = new ArrayList<>();
            for (int slot = 0; slot < Inventory.getSelectionSize(); slot++) {
                ItemStack target = player.getInventory().getItem(slot);
                if (slot == player.getInventory().selected || !AmplifyEngine.canAttach(rank, target)) continue;

                slots.add(slot);
                entries.add(new RadialMenu.Entry(target, target.getHoverName(), ready));
            }
            return entries;
        }

        @Override
        public void pick(int index) {
            if (isInHand()) PacketDistributor.sendToServer(new AmplifyPickPayload(slots.get(index)));
        }

        @Override
        public void empty() { ActionBar.refuse(player, FAILED_NO_TARGET); }

        private boolean isInHand() {
            return player.getInventory().selected == slot && player.getMainHandItem().is(amplifier);
        }
    }
}
