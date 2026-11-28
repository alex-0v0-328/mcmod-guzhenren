package net.alex.guzhenren.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.alex.guzhenren.gameplay.clock.DayClock;
import net.alex.guzhenren.gameplay.clock.DayClockHost;
import net.minecraft.world.level.storage.DerivedLevelData;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 服务端 Mixin，让非主世界维度的数据能挂自己的昼夜钟[Day Clock]（{@link DayClockHost}）。
 * <ul>
 *   <li>没挂钟时三个方法都保持原版：{@code getDayTime} 读主世界，{@code setDayTime} 什么都不做。挂钟后昼夜读写走钟，发给
 *       客户端的每刻昼夜步长（{@code getDayTimePerTick}）用挂钟时给的值，客户端据此在两次同步之间自己推进。</li>
 *   <li>⚠ 只改 {@code dayTime}：{@code gameTime} 仍与主世界共用，玩家身上的时间戳与计划刻都按它记。</li>
 *   <li>⚠ 不使用事件或 API：NeoForge 21.1.265 的 {@code SleepFinishedTimeEvent} 只能改写要设的时刻，随后仍调这个空的
 *       {@code setDayTime}；{@code ServerLevel#setDayTimePerTick} 经本类转给主世界，会连主世界一起变速。</li>
 * </ul>
 */

@Mixin(DerivedLevelData.class)
public abstract class DerivedLevelDataMixin implements DayClockHost {

    @Unique
    private @Nullable DayClock guzhenren$dayClock;
    @Unique
    private float guzhenren$dayTimePerTick = -1.0F;

    @Override
    public void guzhenren$setDayClock(@Nullable DayClock clock, float dayTimePerTick) {
        this.guzhenren$dayClock = clock;
        this.guzhenren$dayTimePerTick = dayTimePerTick;
    }

    @ModifyReturnValue(method = "getDayTime", at = @At("RETURN"))
    private long guzhenren$readOwnDayTime(long dayTime) {
        return this.guzhenren$dayClock == null ? dayTime : this.guzhenren$dayClock.getDayTime();
    }

    @Inject(method = "setDayTime", at = @At("HEAD"))
    private void guzhenren$writeOwnDayTime(long time, CallbackInfo ci) {
        if (this.guzhenren$dayClock != null) this.guzhenren$dayClock.setDayTime(time);
    }

    @ModifyReturnValue(method = "getDayTimePerTick", at = @At("RETURN"))
    private float guzhenren$readOwnDayTimePerTick(float dayTimePerTick) {
        return this.guzhenren$dayClock == null ? dayTimePerTick : this.guzhenren$dayTimePerTick;
    }
}
