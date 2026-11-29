package net.alex.guzhenren.client.icon;

import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.alex.guzhenren.registry.builder.EffectIconSpec;
import net.alex.guzhenren.registry.builder.EffectRegistrar;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.minecraft.world.effect.MobEffect;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 把 {@code ModEffects} 声明链上的 {@link EffectIconSpec} 翻译成客户端图标渲染扩展。
 * <ul>
 *   <li>{@link #forEach} 遍历 {@link EffectRegistrar} 登记条目，客户端入口类（{@code GuzhenrenClient}）只需把每对映射注
 *       册给 NeoForge；{@link #create} 按规格种类分派到 {@link ItemEffectIcon}、{@link GradedEffectIcon} 或
 *       {@link NoEffectIcon}，{@link EffectIconSpec#VANILLA} 不挂扩展、交原版绘制。</li>
 * </ul>
 */

public final class EffectIcons {

    private EffectIcons() {}

    public static void forEach(
            @NotNull BiConsumer<IClientMobEffectExtensions, Supplier<? extends MobEffect>> register) {
        for (EffectRegistrar.Entry entry : EffectRegistrar.of(ModEffects.MOB_EFFECTS).getEntries()) {
            IClientMobEffectExtensions icon = create(entry.icon());
            if (icon != null) register.accept(icon, entry.effect());
        }
    }

    public static @Nullable IClientMobEffectExtensions create(@NotNull EffectIconSpec spec) {
        return switch (spec) {
            case EffectIconSpec.Vanilla ignored -> null;
            case EffectIconSpec.Hidden ignored -> new NoEffectIcon();
            case EffectIconSpec.ItemTexture texture -> new ItemEffectIcon(texture.item());
            case EffectIconSpec.Graded graded -> new GradedEffectIcon(graded);
        };
    }
}
