package net.alex.guzhenren.vault;

import java.util.ArrayList;
import java.util.List;
import net.alex.guzhenren.core.MenuSlots;
import net.alex.guzhenren.gameplay.aperture.storage.ApertureStorageService;
import net.alex.guzhenren.registry.menu.ModMenus;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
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
 * 单个空窍内部蛊虫存储的容器菜单，负责分页视图与负载门禁（业务存储由 {@link ApertureStorageService} 托管；本命蛊槽在
 * {@link VitalGuMenu}）。
 * <ul>
 *   <li>分页与负载：存储支持多页切换并在末页后保留一个空页（{@link #countPages}）；Shift 快捷移动沿用原版合并逻辑并逐格
 *       通过 {@link GuSlot#getMaxStackSize} 校验总量上限 {@code ApertureStorageService.MAX_LOAD}（每只蛊至少计 1 负载，
 *       本命蛊亦计入）。</li>
 *   <li>⚠ 负载校验依赖服务端同步的 {@code DATA_LOAD} 数据槽：客户端不持有完整空窍存储副本，槽位上限严禁在客户端依据附
 *       件自行推算。</li>
 *   <li>实时保存机制：通过容器监听器即时写回而不覆写 {@code slotsChanged}（因 {@link AbstractContainerMenu} 未实现
 *       {@code ContainerListener}，覆写不会被调用），加载页期间通过 {@code loading} 标志屏蔽自身 {@code setItem} 引发的
 *       误存。</li>
 *   <li>⚠ 必须按每次槽位改动即时保存而非按点击保存：Shift 点击或拖动会连续写入多个槽位，若不即时刷新
 *       {@link #getLoad()} 会导致单次操作塞超总负载并丢弃被拒物品。</li>
 *   <li>心跳刷新与指令关闭的约定见 {@link ApertureStorageView}。</li>
 * </ul>
 */

public class ApertureStorageMenu extends AbstractContainerMenu implements ApertureStorageView {

    public static final int COLS = 9;
    public static final int ROWS = 6;
    public static final int INVENTORY_ROWS = 3;
    public static final int PAGE_SIZE = COLS * ROWS;
    public static final int BUTTON_PREV = 0;
    public static final int BUTTON_NEXT = 1;
    public static final int SLOT = 18;
    public static final int STORAGE_X = 8;
    public static final int STORAGE_Y = 18;
    public static final int INVENTORY_Y = 140;
    public static final int HOTBAR_Y = 198;
    private static final int INVENTORY_END = PAGE_SIZE + Inventory.INVENTORY_SIZE;
    private static final int DATA_PAGE = 0;
    private static final int DATA_PAGES = 1;
    private static final int DATA_LOAD = 2;
    private final Player player;
    private final int aperture;
    private final SimpleContainer page = new SimpleContainer(PAGE_SIZE);
    private final ContainerData pageData = new SimpleContainerData(3);
    private boolean loading;

    public ApertureStorageMenu(int id, Inventory inventory, int aperture, int pageIndex) {
        super(ModMenus.APERTURE_STORAGE_MENU.get(), id);
        this.player = inventory.player;
        this.aperture = aperture;

        for (int row = 0; row < ROWS; row++) {
            for (int col = 0; col < COLS; col++) {
                addSlot(new GuSlot(page, row * COLS + col,
                        STORAGE_X + col * SLOT, STORAGE_Y + row * SLOT));
            }
        }
        MenuSlots.addPlayerInventory(this::addSlot, inventory, STORAGE_X, INVENTORY_Y, HOTBAR_Y, SLOT);

        page.addListener(container -> save());

        addDataSlots(pageData);
        load(pageIndex);
    }

    public int getPageIndex() { return pageData.get(DATA_PAGE); }

    public int getPageCount() { return Math.max(1, pageData.get(DATA_PAGES)); }

    public int getLoad() { return pageData.get(DATA_LOAD); }

    private int countPages() {
        int count = ApertureStorageService.count(player, aperture);
        return count / PAGE_SIZE + 1;
    }

    //region paging [翻页]
    @Override
    public boolean clickMenuButton(@NotNull Player who, int id) {
        int current = getPageIndex();
        int next = switch (id) {
            case BUTTON_PREV -> current - 1;
            case BUTTON_NEXT -> current + 1;
            default -> current;
        };
        if (next < 0 || next >= countPages() || next == current) return false;

        save();
        load(next);
        broadcastChanges();
        return true;
    }

    @Override
    public void refresh() {
        if (!(player instanceof ServerPlayer server) || matchesStore(server)) return;

        load(getPageIndex());
        broadcastChanges();
    }

    private boolean matchesStore(ServerPlayer server) {
        return ApertureStorageService.isSamePage(server, aperture, getPageIndex() * PAGE_SIZE, collectWindow())
                && getLoad() == ApertureStorageService.load(server, aperture)
                && pageData.get(DATA_PAGES) == countPages();
    }

    private List<ItemStack> collectWindow() {
        List<ItemStack> window = new ArrayList<>(PAGE_SIZE);
        for (int i = 0; i < PAGE_SIZE; i++) window.add(page.getItem(i).copy());
        return window;
    }

    private void load(int index) {
        loading = true;
        int at = Mth.clamp(index, 0, countPages() - 1);
        pageData.set(DATA_PAGE, at);
        pageData.set(DATA_PAGES, countPages());
        pageData.set(DATA_LOAD, ApertureStorageService.load(player, aperture));

        int from = at * PAGE_SIZE;
        List<ItemStack> items = ApertureStorageService.getPage(player, aperture, from, PAGE_SIZE);
        for (int i = 0; i < PAGE_SIZE; i++) {
            page.setItem(i, i < items.size() ? items.get(i) : ItemStack.EMPTY);
        }
        loading = false;
    }

    private void save() {
        if (loading || !(player instanceof ServerPlayer server)) return;

        List<ItemStack> window = collectWindow();
        int from = getPageIndex() * PAGE_SIZE;
        if (!ApertureStorageService.isSamePage(server, aperture, from, window)) {
            if (!ApertureStorageService.setPage(server, aperture, from, window)) {
                load(getPageIndex());
                return;
            }
        }

        pageData.set(DATA_PAGES, countPages());
        pageData.set(DATA_LOAD, ApertureStorageService.load(server, aperture));
    }
    //endregion

    @Override
    public void removed(@NotNull Player who) {
        save();
        super.removed(who);
    }

    @Override
    public @NotNull ItemStack quickMoveStack(@NotNull Player who, int index) {
        return MenuSlots.quickMove(slots.get(index), stack -> index < PAGE_SIZE
                ? moveItemStackTo(stack, PAGE_SIZE, INVENTORY_END, true)
                : moveItemStackTo(stack, 0, PAGE_SIZE, false));
    }

    @Override
    public boolean stillValid(@NotNull Player who) { return who == player && who.isAlive(); }

    private class GuSlot extends Slot {

        GuSlot(Container container, int index, int x, int y) { super(container, index, x, y); }

        @Override
        public boolean mayPlace(@NotNull ItemStack stack) {
            return ApertureStorageService.canStore(stack)
                    && (hasItem()
                    || ApertureStorageService.getMaxStackSize(player, aperture, getLoad(), getItem(), stack) > 0);
        }

        @Override
        public int getMaxStackSize(@NotNull ItemStack stack) {
            return ApertureStorageService.getMaxStackSize(player, aperture, getLoad(), getItem(), stack);
        }
    }
}
