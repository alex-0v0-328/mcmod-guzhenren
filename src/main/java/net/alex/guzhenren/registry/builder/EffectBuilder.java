package net.alex.guzhenren.registry.builder;

import java.util.Objects;
import java.util.function.Supplier;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.jetbrains.annotations.Nullable;

/**
 * 单个状态效果的链式注册构造器，由 {@link EffectRegistrar#effect} 开启并以 {@link #register} 收尾。
 * <ul>
 *   <li>{@link #lang} 声明简体中文名与描述（繁体由 {@code TraditionalGlyphs} 自动转换），{@link #icon} 选择
 *       {@link EffectIconSpec#VANILLA} 之外的图标规格；效果构造工厂保持为普通 {@code Supplier}。</li>
 *   <li>⚠ {@link #register} 会在提交至 {@code DeferredRegister} 前强校验名称与描述非空并携带 ID 报错，防止效果回退到原始
 *       翻译键。</li>
 * </ul>
 */

public final class EffectBuilder<T extends MobEffect> {

    private final EffectRegistrar registrar;
    private final String id;
    private final Supplier<T> factory;
    private @Nullable String simplified;
    private @Nullable String description;
    private EffectIconSpec icon = EffectIconSpec.VANILLA;

    EffectBuilder(EffectRegistrar registrar, String id, Supplier<T> factory) {
        this.registrar = registrar;
        this.id = id;
        this.factory = factory;
    }

    public EffectBuilder<T> lang(String simplified, String description) {
        this.simplified = requireText(simplified);
        this.description = requireText(description);
        return this;
    }

    public EffectBuilder<T> icon(EffectIconSpec icon) {
        this.icon = Objects.requireNonNull(icon);
        return this;
    }

    public DeferredHolder<MobEffect, T> register() {
        if (simplified == null || description == null) {
            throw new IllegalStateException("Effect " + id + " declares no name: call lang before register");
        }
        DeferredHolder<MobEffect, T> effect = registrar.getRegister().register(id, factory);
        registrar.add(new EffectRegistrar.Entry(effect, simplified, description, icon));
        return effect;
    }

    private String requireText(String text) {
        if (text == null || text.isBlank()) throw new IllegalArgumentException("Effect " + id + " has a blank text");
        return text;
    }
}
