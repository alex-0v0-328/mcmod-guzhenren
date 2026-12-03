package net.alex.guzhenren.vault;

import net.alex.guzhenren.core.MenuSlots;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.item.gu.MortalGuItem;
import net.alex.guzhenren.item.gu.stack.VitalGuState;
import net.alex.guzhenren.item.gu.tending.TendedGuItem;
import net.alex.guzhenren.registry.menu.ModMenus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

/**
 * 单个空窍本命蛊[Vital Gu]槽位的容器菜单（B 面板空窍页「本命蛊」按钮打开），负责负载门禁与本命绑定，业务存储由
 * {@link ApertureStorageService} 托管。
 * <ul>
 *   <li>⚠ 全部槽位必须落在 {@link #WIDTH} × {@link #HEIGHT} 界面框内：JEI、Inventory Profiles Next 占用框外空间，框外
 *       的空手点击会在 NeoForge 预点击事件里被它们吞掉，槽里的蛊放得进、取不出。</li>
 *   <li>本命蛊绑定与替换：每个空窍仅允许绑定一只本命蛊，放入槽位即打上堆叠令牌并由
 *       {@link ApertureStorageService#setVital} 同步空窍主修流派；更换新本命蛊时，{@link #releaseFormer} 会同步清除已被
 *       原版移至光标或背包的旧本命蛊拷贝标记。</li>
 *   <li>⚠ {@link VitalSlot#mayPlace} 必须按交换后的净负载放行（无论鼠标点击、数字键切换还是 Shift 移入）：若在
 *       {@code save()} 中才被 {@code setVital} 拒绝并重载槽位，将无法收回原版已搬到光标或快捷栏的拷贝，进而造成旧本命
 *       蛊被复制而新蛊丢失。</li>
 *   <li>⚠ 负载校验依赖服务端同步的 {@code DATA_LOAD} 数据槽（本命蛊计入所属空窍总负载）：客户端不持有空窍存储副本，
 *       严禁在客户端自行推算。</li>
 *   <li>实时保存与刷新沿用 {@link ApertureStorageMenu} 的做法：容器监听器即时写回，{@code loading} 标志屏蔽加载时的误
 *       存，心跳与指令约定见 {@link ApertureStorageView}。</li>
 * </ul>
 */

public class VitalGuMenu extends AbstractContainerMenu implements ApertureStorageView {

    public static final int WIDTH = 176;
    public static final int HEIGHT = 166;
    public static final int SLOT = 18;
    public static final int VITAL_SLOT = 0;
    public static final int VITAL_X = 80;
    public static final int VITAL_Y = 24;
    public static final int INVENTORY_X = 8;
    public static final int INVENTORY_Y = 84;
    public static final int HOTBAR_Y = 142;
    private static final int INVENTORY_START = VITAL_SLOT + 1;
    private static final int DATA_LOAD = 0;
    private final Player player;
    private final int aperture;
    private final SimpleContainer vital = new SimpleContainer(1);
    private final ContainerData data = new SimpleContainerData(1);
    private boolean loading;

    public VitalGuMenu(int id, Inventory inventory, int aperture) {
        super(ModMenus.VITAL_GU_MENU.get(), id);
        this.player = inventory.player;
        this.aperture = aperture;

        addSlot(new VitalSlot(VITAL_X, VITAL_Y));
        MenuSlots.addPlayerInventory(this::addSlot, inventory, INVENTORY_X, INVENTORY_Y, HOTBAR_Y, SLOT);
        vital.addListener(container -> save());

        addDataSlots(data);
        load();
    }

    public int getLoad() { return data.get(DATA_LOAD); }

    //region storage sync [存储同步]
    @Override
    public void refresh() {
        if (!(player instanceof ServerPlayer server) || matchesStore(server)) return;

        load();
        broadcastChanges();
    }

    private boolean matchesStore(ServerPlayer server) {
        return ItemStack.matches(vital.getItem(0), ApertureStorageService.getVital(server, aperture))
                && getLoad() == ApertureStorageService.load(server, aperture);
    }

    private void load() {
        loading = true;
        data.set(DATA_LOAD, ApertureStorageService.load(player, aperture));
        vital.setItem(0, ApertureStorageService.getVital(player, aperture).copy());
        loading = false;
    }

    private void save() {
        if (loading || !(player instanceof ServerPlayer server)) return;

        ItemStack bound = vital.getItem(0);
        if (!bound.isEmpty()) bindVital(bound, server, aperture);
        if (!ItemStack.matches(bound, ApertureStorageService.getVital(server, aperture))) {
            int kind = ApertureService.get(server).getKindAt(aperture);
            long former = ApertureStorageService.getVitalToken(server, kind);
            if (!ApertureStorageService.setVital(server, aperture, bound.copy())) {
                load();
                return;
            }
            if (former != 0L && former != ApertureStorageService.getVitalToken(server, kind)) {
                releaseFormer(server, former);
            }
        }
        data.set(DATA_LOAD, ApertureStorageService.load(server, aperture));
    }

    private static void bindVital(ItemStack stack, ServerPlayer player, int aperture) {
        if (stack.getItem() instanceof MortalGuItem && (!VitalGuState.isCurrentVital(stack, player)
                || VitalGuState.getBoundIndex(stack, player) != aperture)) {
            VitalGuState.bind(stack, player, aperture);
        }
    }

    private void releaseFormer(ServerPlayer server, long token) {
        if (VitalGuState.getToken(getCarried()) == token) VitalGuState.unbind(getCarried());
        Inventory inventory = server.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (VitalGuState.getToken(inventory.getItem(i)) == token) VitalGuState.unbind(inventory.getItem(i));
        }
    }
    //endregion

    @Override
    public void removed(@NotNull Player who) {
        save();
        super.removed(who);
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player who, int index) {
        return MenuSlots.quickMove(slots.get(index), stack -> index == VITAL_SLOT
                ? moveItemStackTo(stack, INVENTORY_START, slots.size(), true)
                : moveItemStackTo(stack, VITAL_SLOT, INVENTORY_START, false));
    }

    @Override
    public boolean stillValid(@NotNull Player who) { return who == player && who.isAlive(); }

    private class VitalSlot extends Slot {

        VitalSlot(int x, int y) { super(vital, 0, x, y); }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            if (!canBeVital(stack, player)) return false;
            return ApertureStorageService.getMaxStackSize(player, aperture, getLoad(), getItem(), stack) > 0;
        }

        @Override
        public int getMaxStackSize() { return 1; }

        private static boolean canBeVital(ItemStack stack, Player player) {
            return stack.getItem() instanceof TendedGuItem gu && gu.isRefined(stack) && gu.canBeVital(stack)
                    && !VitalGuState.isForeignVital(stack, player);
        }
    }
}
