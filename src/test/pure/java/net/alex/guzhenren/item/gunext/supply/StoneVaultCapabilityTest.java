package net.alex.guzhenren.item.gunext.supply;

import java.util.Map;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.core.StoneVault;
import net.alex.guzhenren.item.gunext.form.resource.Storage;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.ICapabilityProvider;
import net.neoforged.neoforge.capabilities.ItemCapability;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;

/**
 * 元石库物品能力：{@code guzhenren:stone_vault}、交出 {@link StoneVault}、无上下文；同名再建得到同一实例（注册与读取
 * 两端认的是同一能力）；存储型形态的提供者与能力类型对得上，切换时可直接注册。
 */

class StoneVaultCapabilityTest {

    @Test
    @DisplayName("the vault capability is guzhenren:stone_vault, hands out a StoneVault and takes no context")
    void shape() {
        assertEquals(Guzhenren.id("stone_vault"), StoneVault.CAPABILITY.name());
        assertEquals(StoneVault.class, StoneVault.CAPABILITY.typeClass());
        assertEquals(void.class, StoneVault.CAPABILITY.contextClass(), "createVoid records the primitive void");
    }

    @Test
    @DisplayName("creating the same name again gives the same capability")
    void oneInstance() {
        assertSame(StoneVault.CAPABILITY, ItemCapability.createVoid(Guzhenren.id("stone_vault"), StoneVault.class));
    }

    @Test
    @DisplayName("the storage form's provider fits the capability")
    void providerFits() {
        var pair = fit(StoneVault.CAPABILITY, Storage.VAULT_PROVIDER);
        assertSame(StoneVault.CAPABILITY, pair.getKey());
        assertSame(Storage.VAULT_PROVIDER, pair.getValue());
    }

    // Compiles only when the provider's type and context match the capability's, as registerItem demands.
    private static <T, C> Map.Entry<ItemCapability<T, C>, ICapabilityProvider<ItemStack, C, T>> fit(
            ItemCapability<T, C> capability, ICapabilityProvider<ItemStack, C, T> provider) {
        return Map.entry(capability, provider);
    }
}
