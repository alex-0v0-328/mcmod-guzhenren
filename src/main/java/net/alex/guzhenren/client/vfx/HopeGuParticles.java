package net.alex.guzhenren.client.vfx;

import com.google.common.base.Suppliers;
import com.lowdragmc.photon.client.fx.EntityEffectExecutor;
import com.lowdragmc.photon.client.fx.FX;
import com.lowdragmc.photon.client.fx.FXRuntime;
import com.lowdragmc.photon.client.fx.IEffectExecutor;
import com.lowdragmc.photon.client.gameobject.emitter.data.EmissionSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.MaterialSetting;
import com.lowdragmc.photon.client.gameobject.emitter.data.material.TextureMaterial;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.NumberFunction3;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.Curve;
import com.lowdragmc.photon.client.gameobject.emitter.data.number.curve.ECBCurves;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Circle;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Cone;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Dot;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.ShapeArcMode;
import com.lowdragmc.photon.client.gameobject.emitter.data.shape.Sphere;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleConfig;
import com.lowdragmc.photon.client.gameobject.emitter.particle.ParticleEmitter;
import com.lowdragmc.photon.client.gameobject.particle.ParticleLifetime;
import java.util.function.Supplier;
import net.alex.guzhenren.Guzhenren;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.joml.Vector2i;
import org.joml.Vector3f;

/**
 * 希望蛊[Hope Gu]的 Photon 像素粒子编程式定义：直接在代码中构建发射器，不依赖外部 {@code .fx} 文件。
 * <ul>
 *   <li>粒子的尺寸、寿命、数量与速度参数均为常量，对应设计规格见 wiki《实体蛊虫#希望蛊》与《空窍#开窍仪式》。</li>
 *   <li>单粒采用 {@link #PIXELS}×{@link #PIXELS} 像素帧；{@code pixelArt} 材质按贴图宽度对齐纹素中心，贴图仅含全透
 *       明与不透明像素，序列帧按整帧切换，Photon 粒子默认全亮渲染。</li>
 *   <li>移动拖尾在世界空间按位移距离（{@link #TRAIL_SPACING}）触发发射，悬停静止时仅靠每
 *       {@link #IDLE_INTERVAL_TICKS} tick 的零星落尘维持动态。</li>
 *   <li>粒子定义经 {@code Suppliers.memoize} 在首次使用时构建（确保 Photon 已就绪）并常驻，无需重置；每次播放复制一
 *       份运行时实例，定点特效通过 {@link PointExecutor} 放出并在播完后自毁。</li>
 *   <li>⚠ 所有跟随类效果均须启用 {@code allowMulti}：Photon 依据 {@code fxLocation} 对同一实体去重，而编程式构建
 *       的定义没有文件位置（均为 {@code null}），若不开启则拖尾会被误判为与核心重复而被跳过。</li>
 * </ul>
 */

public final class HopeGuParticles {

    private HopeGuParticles() {}

    private static final int PIXELS = 8;
    private static final float HALF_SIZE = 0.125F;
    private static final float BODY_HALF_SIZE = 0.25F;
    private static final float FRAME_EDGE = 1.0E-3F;
    private static final int EFFECT_TICKS = 20;
    private static final int CORE_CYCLE_TICKS = 20;
    private static final int MOTE_TICKS = 16;
    private static final int SPARK_TICKS = 18;
    private static final int SMALL_CORE_FRAME = 2;
    private static final int SMALL_CORE_TICKS = 4;
    private static final int TRAIL_MOTES = 8;
    private static final float TRAIL_SPACING = 0.2F;
    private static final int IDLE_INTERVAL_TICKS = 10;
    private static final int IDLE_MOTES = 2;
    private static final float IDLE_FALL = 0.05F;
    private static final float SHAPE_SPEED = 0.05F;
    private static final float FADE_SPEED = 0.02F;
    private static final float EMBER_RADIUS = 0.2F;
    private static final float EMBER_SPEED = 0.015F;
    private static final float EMBER_LIFT = -0.025F;
    private static final int EMBERS = 3;
    private static final float BURST_SPEED = 0.04F;
    private static final int BURST_SPARKS = 12;
    private static final int FADE_MOTES = 4;
    private static final Supplier<FX> CORE_FX = Suppliers.memoize(HopeGuParticles::createCore);
    private static final Supplier<FX> TRAIL_FX = Suppliers.memoize(HopeGuParticles::createTrail);
    private static final Supplier<FX> FADE_FX = Suppliers.memoize(HopeGuParticles::createFade);
    private static final Supplier<FX> EMBERS_FX = Suppliers.memoize(HopeGuParticles::createEmbers);
    private static final Supplier<FX> BURST_FX = Suppliers.memoize(HopeGuParticles::createBurst);
    private static final Supplier<FX> SPARK_FX = Suppliers.memoize(HopeGuParticles::createSpark);

    public static @NotNull FX core() { return CORE_FX.get(); }

    public static @NotNull FX trail() { return TRAIL_FX.get(); }

    public static @NotNull FX fade() { return FADE_FX.get(); }

    public static @NotNull FX embers() { return EMBERS_FX.get(); }

    public static @NotNull FX burst() { return BURST_FX.get(); }

    public static @NotNull FX spark() { return SPARK_FX.get(); }

    private static FX createCore() {
        ParticleEmitter emitter = emitter("hope_glow", 4, CORE_CYCLE_TICKS);
        body(emitter);
        emitter.config.setLifetimeMode(ParticleLifetime.Mode.Loop);
        emitter.config.setSimulationSpace(ParticleConfig.Space.Local);
        emitter.config.setLooping(true);
        emitter.config.setMaxParticles(1);
        burst(emitter, 0, 1);
        return fx(emitter);
    }

    private static FX createTrail() {
        ParticleEmitter emitter = emitter("hope_glow_mote", 4, MOTE_TICKS);
        emitter.config.setLooping(true);
        emitter.config.setMaxParticles(TRAIL_MOTES);
        emitter.config.emission.setDistanceRate(NumberFunction.constant(TRAIL_SPACING));
        ParticleEmitter idle = emitter("hope_glow_mote", 4, MOTE_TICKS);
        idle.config.setLooping(true);
        idle.config.setMaxParticles(IDLE_MOTES);
        idle.config.emission.setEmissionRate(NumberFunction.constant(1.0F / IDLE_INTERVAL_TICKS));
        idle.config.shape.setPosition(new NumberFunction3(0.0F, -(BODY_HALF_SIZE + HALF_SIZE), 0.0F));
        idle.config.physics.setEnable(true);
        idle.config.physics.setHasCollision(false);
        idle.config.physics.setGravity(NumberFunction.constant(IDLE_FALL));
        return fx(emitter, idle);
    }

    private static FX createFade() {
        ParticleEmitter small = emitter("hope_glow", 4, SMALL_CORE_TICKS);
        body(small);
        small.config.uvAnimation.setStartFrame(NumberFunction.constant(SMALL_CORE_FRAME));
        small.config.uvAnimation.setFrameOverTime(NumberFunction.constant(0));
        burst(small, 0, 1);
        ParticleEmitter motes = emitter("hope_glow_mote", 4, MOTE_TICKS);
        Circle ring = new Circle();
        ring.setRadius(0.01F);
        ring.setRadiusThickness(0.0F);
        ring.getShapeArc().setArcMode(ShapeArcMode.BurstSpread);
        motes.config.shape.setShape(ring);
        motes.config.setStartSpeed(NumberFunction.constant(FADE_SPEED / SHAPE_SPEED));
        burst(motes, SMALL_CORE_TICKS, FADE_MOTES);
        return fx(small, motes);
    }

    private static FX createEmbers() {
        ParticleEmitter emitter = emitter("hope_burnout_ember", 4, MOTE_TICKS);
        Cone ring = new Cone();
        ring.setAngle(0.0F);
        ring.setRadius(EMBER_RADIUS);
        ring.setRadiusThickness(0.0F);
        ring.getShapeArc().setArcMode(ShapeArcMode.BurstSpread);
        emitter.config.shape.setShape(ring);
        emitter.config.setStartSpeed(NumberFunction.constant(EMBER_SPEED / SHAPE_SPEED));
        emitter.config.physics.setEnable(true);
        emitter.config.physics.setHasCollision(false);
        emitter.config.physics.setGravity(NumberFunction.constant(EMBER_LIFT));
        burst(emitter, 0, EMBERS);
        return fx(emitter);
    }

    private static FX createBurst() {
        ParticleEmitter emitter = emitter("hope_spark", 6, SPARK_TICKS);
        Sphere shell = new Sphere();
        shell.setRadius(0.05F);
        shell.setRadiusThickness(0.0F);
        emitter.config.shape.setShape(shell);
        emitter.config.setStartSpeed(NumberFunction.constant(BURST_SPEED / SHAPE_SPEED));
        burst(emitter, 0, BURST_SPARKS);
        return fx(emitter);
    }

    private static FX createSpark() {
        ParticleEmitter emitter = emitter("hope_spark", 6, SPARK_TICKS);
        burst(emitter, 0, 1);
        return fx(emitter);
    }

    public static void play(@NotNull FX fx, @NotNull Level level, @NotNull Vec3 at) {
        FXRuntime runtime = fx.createRuntime();
        runtime.getRoot().updatePos(at.toVector3f());
        runtime.emit(new PointExecutor(level));
    }

    public static @NotNull EntityEffectExecutor follow(@NotNull FX fx, @NotNull Entity entity, boolean forcedDeath) {
        EntityEffectExecutor executor =
                new EntityEffectExecutor(fx, entity.level(), entity, EntityEffectExecutor.AutoRotate.NONE);
        executor.setOffset(new Vector3f(0.0F, entity.getBbHeight() / 2.0F - entity.getEyeHeight(), 0.0F));
        executor.setForcedDeath(forcedDeath);
        executor.setAllowMulti(true);
        executor.start();
        return executor;
    }

    private static ParticleEmitter emitter(String texture, int frames, int lifetime) {
        ParticleEmitter emitter = new ParticleEmitter();
        ParticleConfig config = emitter.config;
        TextureMaterial material = new TextureMaterial(Guzhenren.id("textures/particle/" + texture + ".png"));
        material.getPixelArt().setEnable(true);
        material.getPixelArt().bits = frames * PIXELS;
        config.renderer.getMaterials().clear();
        config.renderer.getMaterials().add(new MaterialSetting(material));
        config.setStartLifetime(NumberFunction.constant(lifetime));
        config.setStartSize(new NumberFunction3(HALF_SIZE, HALF_SIZE, HALF_SIZE));
        config.setStartSpeed(NumberFunction.constant(0));
        config.setLooping(false);
        config.setDuration(EFFECT_TICKS);
        config.setSimulationSpace(ParticleConfig.Space.World);
        config.emission.setEmissionRate(NumberFunction.constant(0));
        config.shape.setShape(new Dot());
        config.uvAnimation.setEnable(true);
        config.uvAnimation.setTiles(new Vector2i(frames, 1));
        config.uvAnimation.setFrameOverTime(new Curve(0.0F, 1.0F, 0.0F, 1.0F, "", "",
                new ECBCurves(0.0F, 0.0F, 1.0F / 3.0F, 1.0F / 3.0F, 2.0F / 3.0F, 2.0F / 3.0F, 1.0F, 1.0F)));
        config.uvAnimation.setCycle(frames - FRAME_EDGE);
        return emitter;
    }

    private static void body(ParticleEmitter emitter) {
        emitter.config.setStartSize(new NumberFunction3(BODY_HALF_SIZE, BODY_HALF_SIZE, BODY_HALF_SIZE));
    }

    private static void burst(ParticleEmitter emitter, int time, int count) {
        EmissionSetting.Burst burst = new EmissionSetting.Burst();
        burst.time = time;
        burst.setCount(NumberFunction.constant(count));
        emitter.config.emission.getBursts().add(burst);
    }

    private static FX fx(ParticleEmitter... emitters) {
        FX fx = new FX();
        for (ParticleEmitter emitter : emitters) fx.getFxData().objects().add(emitter);
        return fx;
    }

    private record PointExecutor(Level level) implements IEffectExecutor {

        @Override
        public Level getLevel() { return level; }
    }
}
