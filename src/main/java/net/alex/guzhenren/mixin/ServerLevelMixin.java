package net.alex.guzhenren.mixin;

import net.alex.guzhenren.gameplay.clock.LevelClocks;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 服务端 Mixin，维度多跑的那几遍里跳过玩家与载着玩家的实体（{@link LevelClocks#skipsEntity}），正常那遍不受影响。
 * <ul>
 *   <li>⚠ 不使用事件或 API：NeoForge 21.1.265 的 {@code EntityTickEvent.Pre} 取消后 {@code tickCount} 照加、乘客照跑，
 *       骑着坐骑的玩家仍会被多跑。</li>
 * </ul>
 */

@Mixin(ServerLevel.class)
public abstract class ServerLevelMixin {

    @Inject(method = "tickNonPassenger", at = @At("HEAD"), cancellable = true)
    private void guzhenren$skipPlayersInExtraPass(Entity entity, CallbackInfo ci) {
        if (LevelClocks.skipsEntity(entity)) ci.cancel();
    }
}
