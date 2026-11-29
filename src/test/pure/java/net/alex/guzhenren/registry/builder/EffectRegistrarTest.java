package net.alex.guzhenren.registry.builder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * {@link EffectRegistrar} 链的记录与拒绝：不启动，{@link UnboundEffects} 的 holder 不查注册表；工厂从不调用；provider
 * 是否逐字节写出原手写译名由 {@code runData} 证明。
 */

class EffectRegistrarTest {

    private static final String NAMESPACE = "guzhenren_test";

    @Test
    @DisplayName("a chain records its name, description and icon under the registered id, in registration order")
    void recordsTheChain() {
        EffectRegistrar registrar = EffectRegistrar.of(new UnboundEffects());
        DeferredHolder<MobEffect, MobEffect> plain = registrar.effect("plain", () -> null).lang("素", "无图标").register();
        DeferredHolder<MobEffect, MobEffect> graded = registrar.effect("graded", () -> null)
                .lang("分级", "按转数换图").icon(EffectIconSpec.gradedItem("graded_gu", 2, 5, 2)).register();

        assertEquals(List.of(plain.getId(), graded.getId()),
                registrar.getEntries().stream().map(entry -> entry.effect().getId()).toList());
        EffectRegistrar.Entry entry = registrar.getEntry(graded.getId());
        assertSame(graded, entry.effect());
        assertEquals("分级", entry.simplified());
        assertEquals("按转数换图", entry.description());
        assertEquals(new EffectIconSpec.Graded("item/graded_gu", 2, 5, 2), entry.icon());
    }

    @Test
    @DisplayName("an effect without an icon falls back to the vanilla mob_effect texture")
    void defaultsToVanillaIcon() {
        EffectRegistrar registrar = EffectRegistrar.of(new UnboundEffects());
        DeferredHolder<MobEffect, MobEffect> plain = registrar.effect("plain", () -> null).lang("素", "无图标").register();

        assertSame(EffectIconSpec.VANILLA, registrar.getEntry(plain.getId()).icon());
        assertNull(registrar.getEntry(id("undeclared")));
    }

    @Test
    @DisplayName("an effect without names is refused, by id, before it reaches the DeferredRegister")
    void refusesANamelessEffect() {
        UnboundEffects effects = new UnboundEffects();
        EffectRegistrar registrar = EffectRegistrar.of(effects);

        IllegalStateException refused = assertThrows(IllegalStateException.class,
                () -> registrar.effect("nameless", () -> null).register());
        assertTrue(refused.getMessage().contains("nameless"), refused.getMessage());
        assertTrue(effects.getEntries().isEmpty());
        assertTrue(registrar.getEntries().isEmpty());
    }

    @Test
    @DisplayName("a blank name or description is refused, naming the effect")
    void refusesBlankText() {
        EffectRegistrar registrar = EffectRegistrar.of(new UnboundEffects());

        IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                () -> registrar.effect("blank", () -> null).lang(" ", "描述"));
        assertTrue(refused.getMessage().contains("blank"), refused.getMessage());
        assertThrows(IllegalArgumentException.class, () -> registrar.effect("blank", () -> null).lang("名", ""));
    }

    @Test
    @DisplayName("a graded icon spec keeps its directory prefix and refuses an inverted rank range")
    void buildsIconSpecs() {
        assertEquals(new EffectIconSpec.Graded("mob_effect/liquor_worm", 1, 4, 1),
                EffectIconSpec.gradedEffect("liquor_worm", 1, 4));
        assertEquals(new EffectIconSpec.Graded("item/casual_gu", 1, 2, 1), EffectIconSpec.gradedItem("casual_gu", 1, 2));
        assertEquals(new EffectIconSpec.ItemTexture("jade_skin_gu_1"), EffectIconSpec.item("jade_skin_gu_1"));
        assertThrows(IllegalArgumentException.class, () -> EffectIconSpec.gradedItem("inverted", 5, 4));
    }

    @Test
    @DisplayName("one registrar per DeferredRegister: the same one back for the same register, a fresh one otherwise")
    void keepsOneRegistrarPerRegister() {
        UnboundEffects effects = new UnboundEffects();

        assertSame(EffectRegistrar.of(effects), EffectRegistrar.of(effects));
        assertNotSame(EffectRegistrar.of(effects), EffectRegistrar.of(new UnboundEffects()));
    }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(NAMESPACE, path); }

    private static final class UnboundEffects extends DeferredRegister<MobEffect> {

        UnboundEffects() { super(Registries.MOB_EFFECT, NAMESPACE); }

        @Override
        protected <I extends MobEffect> @NotNull DeferredHolder<MobEffect, I> createHolder(
                @NotNull ResourceKey<? extends Registry<MobEffect>> registryKey, @NotNull ResourceLocation key) {
            return new DeferredHolder<>(ResourceKey.create(Registries.MOB_EFFECT, key)) {
                @Override
                protected Registry<MobEffect> getRegistry() { return null; }
            };
        }
    }
}
