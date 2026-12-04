package net.alex.guzhenren.compat;

import java.util.List;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.api.client.model.SkinnedMesh;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/**
 * 服饰[Clothing]长下摆坐下时随腿：大氅的 EF 网格除 {@link ClothingHemSwing} 的两份随步张开的下摆外另带一份
 * {@code hemDrape}，随大腿、膝下随小腿。
 * <ul>
 *   <li>{@link #pick} 在 {@link EpicFightClientIntegration} 的护甲贴图事件里、{@link ClothingHemSwing#pick} 之后调用：
 *       两条大腿都与身体朝下方向成 {@link #SEATED_DEG} 以上时算坐下（打坐及其入座、起身，骑乘，翻滚团身），只留随腿那份，
 *       后摆收在臀下；随步那两份此时前后片都随大腿翻到身前平伸出去，所以都隐藏。其余姿势隐藏随腿那份。</li>
 *   <li>衣身部件被 EF 隐藏（第一人称）时随腿那份也隐藏；网格不带这个部件的服饰不受影响。</li>
 *   <li>⚠ 同 {@link ClothingHemSwing}，读的是 EF 绘制本实体、调用各渲染层前刚写入的 {@link Armature#getPoseMatrices()}：
 *       关节到模型空间的变换；Root 局部 +y 沿身体朝上，大腿局部 +y 沿腿朝下。</li>
 * </ul>
 */

final class ClothingHemDrape {

    static final String DRAPE = "hemDrape";
    /** 两腿中抬得较低那条：打坐 89–101°、骑乘 112°、翻滚团身 83°；EF 与本模组其余动作至多 66°（坠击落地）。 */
    static final double SEATED_DEG = 75.0D;
    private static final double SEATED_COS = Math.cos(Math.toRadians(SEATED_DEG));
    private static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);

    private ClothingHemDrape() {}

    static void pick(SkinnedMesh mesh, LivingEntity entity) {
        if (!mesh.hasPart(DRAPE) || !mesh.hasPart("torso")) return;
        boolean seated = seated(entity);
        mesh.getPart(DRAPE).setHidden(mesh.getPart("torso").isHidden() || !seated);
        if (!seated) return;
        for (String swing : List.of(ClothingHemSwing.LEFT_FORWARD, ClothingHemSwing.RIGHT_FORWARD)) {
            if (mesh.hasPart(swing)) mesh.getPart(swing).setHidden(true);
        }
    }

    private static boolean seated(LivingEntity entity) {
        LivingEntityPatch<?> patch = EpicFightCapabilities.getEntityPatch(entity, LivingEntityPatch.class);
        if (patch == null) return false;
        Armature armature = patch.getArmature();
        for (String joint : List.of("Root", "Thigh_L", "Thigh_R")) {
            if (!armature.hasJoint(joint)) return false;
        }
        OpenMatrix4f[] poses = armature.getPoseMatrices();
        Vec3 up = axis(poses[armature.searchJointByName("Root").getId()]);
        return raised(poses[armature.searchJointByName("Thigh_L").getId()], up)
                && raised(poses[armature.searchJointByName("Thigh_R").getId()], up);
    }

    private static boolean raised(OpenMatrix4f thigh, Vec3 up) {
        return -axis(thigh).dot(up) < SEATED_COS;
    }

    private static Vec3 axis(OpenMatrix4f pose) {
        return OpenMatrix4f.transform(pose, UP).subtract(OpenMatrix4f.transform(pose, Vec3.ZERO)).normalize();
    }
}
