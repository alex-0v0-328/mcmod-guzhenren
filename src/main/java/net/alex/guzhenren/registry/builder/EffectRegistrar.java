package net.alex.guzhenren.registry.builder;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

/**
 * 每状态效果一条声明链的集中登记器，在注册点一并声明 ID、工厂、中文名称、描述与图标规格，供语言 provider 与客户端
 * {@code EffectIcons} 遍历读回。
 * <ul>
 *   <li>与 {@link ItemRegistrar} 同构：{@link #effect} 创建 {@link EffectBuilder}，由 {@link EffectBuilder#register}
 *       将工厂注册到包装的 {@code DeferredRegister<MobEffect>} 并按注册顺序写入 {@link Entry} 列表；{@link #of} 为每个
 *       {@code DeferredRegister} 维护唯一实例。</li>
 *   <li>⚠ 下游只读登记条目，不再有手写效果译名或图标对照段；同一效果在别处重复写译名会使语言 provider 因重复键抛异常。</li>
 * </ul>
 */

public final class EffectRegistrar {

    private static final Map<DeferredRegister<MobEffect>, EffectRegistrar> REGISTRARS = new ConcurrentHashMap<>();
    private final DeferredRegister<MobEffect> register;
    private final Map<ResourceLocation, Entry> entries = new LinkedHashMap<>();

    private EffectRegistrar(DeferredRegister<MobEffect> register) { this.register = register; }

    public static EffectRegistrar of(DeferredRegister<MobEffect> register) {
        return REGISTRARS.computeIfAbsent(register, EffectRegistrar::new);
    }

    public <T extends MobEffect> EffectBuilder<T> effect(String id, Supplier<T> factory) {
        return new EffectBuilder<>(this, id, factory);
    }

    public List<Entry> getEntries() { return List.copyOf(entries.values()); }

    public @Nullable Entry getEntry(ResourceLocation id) { return entries.get(id); }

    DeferredRegister<MobEffect> getRegister() { return register; }

    void add(Entry entry) { entries.put(entry.effect().getId(), entry); }

    public record Entry(DeferredHolder<MobEffect, ? extends MobEffect> effect, String simplified, String description,
                        EffectIconSpec icon) {}
}
