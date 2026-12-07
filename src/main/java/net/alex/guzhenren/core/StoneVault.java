package net.alex.guzhenren.core;

import net.alex.guzhenren.Guzhenren;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.ItemCapability;
import org.jetbrains.annotations.NotNull;

/**
 * 能存元石的物品（元老蛊）：福地库藏页的「装入」「倒出」经它把库藏元石与背包里的元老蛊互相搬。
 * <ul>
 *   <li>放在 core 是为了让玩法层不直接引用物品层的类（顶层包不成环，见 {@code ArchitectureTest}），同 {@link Catchable}。</li>
 *   <li>{@link #isVaultReady} 为假（还没炼化）的不算；存取数都按真正搬动的块数返回。</li>
 *   <li>新蛊框架经物品能力 {@link #CAPABILITY}（{@code guzhenren:stone_vault}，无上下文）交出元石库，读法
 *       {@code stack.getCapability(StoneVault.CAPABILITY)}，非元老蛊为 {@code null}。</li>
 *   <li>⚠ 蛊虫重建切换前能力尚未注册（提供者 {@code Storage.VAULT_PROVIDER} 待经
 *       {@code RegisterCapabilitiesEvent.registerItem} 挂到新宿主），此时任何物品栈都读到 {@code null}；旧框架仍按
 *       {@code instanceof StoneVault} 认。</li>
 * </ul>
 */

public interface StoneVault {

    ItemCapability<StoneVault, Void> CAPABILITY = ItemCapability.createVoid(Guzhenren.id("stone_vault"),
            StoneVault.class);

    boolean isVaultReady(@NotNull ItemStack stack);

    long capacity();

    long stored(@NotNull ItemStack stack);

    int storeStones(@NotNull ItemStack stack, int amount);

    int drawStones(@NotNull ItemStack stack, int wanted);
}
