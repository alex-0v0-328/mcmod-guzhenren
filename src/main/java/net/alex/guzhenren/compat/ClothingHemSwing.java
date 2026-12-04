package net.alex.guzhenren.compat;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import yesman.epicfight.api.asset.JsonAssetLoader;
import yesman.epicfight.api.client.model.SkinnedMesh;
import yesman.epicfight.api.model.Armature;
import yesman.epicfight.api.utils.math.OpenMatrix4f;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;

/**
 * 服饰[Clothing]下摆随腿敞开：短打的 EF 网格把前后下摆各做两份，{@code hemLeftForward} 前片跟左大腿、后片跟右大腿，
 * {@code hemRightForward} 反之，两片离中线越远越回到本侧大腿（4 像素处全随本侧）。
 * <ul>
 *   <li>{@link #pick} 在 {@link EpicFightClientIntegration} 的护甲贴图事件里、EF 绘制前按当帧姿势只留一份：比较两膝
 *       （离髋 6 像素）沿身体朝向谁更靠前，前片跟更靠前的腿、后片跟另一条，弓步与走跑时下摆随步幅前后敞开、不被大腿
 *       穿过；两腿同角度时两份重合，切换无跳变。⚠ 不按 Root 朝向比：拳法弓步里 Root 扭 45° 以上，按 Root 比两膝几乎
 *       并排，会选反。</li>
 *   <li>衣身部件被 EF 隐藏（第一人称）时两份都隐藏；网格不带这两个部件的服饰不受影响。</li>
 *   <li>⚠ 读的是 {@link Armature#getPoseMatrices()}：EF 在绘制本实体、调用各渲染层前刚按当帧姿势写入，事件之外读到的可能是
 *       别的实体的姿势。</li>
 * </ul>
 */

final class ClothingHemSwing {

    static final String LEFT_FORWARD = "hemLeftForward";
    static final String RIGHT_FORWARD = "hemRightForward";
    private static final Vec3 KNEE_L = toMinecraft(-2.0D, 0.0D, 6.0D);
    private static final Vec3 KNEE_R = toMinecraft(2.0D, 0.0D, 6.0D);
    private static final Vec3 FORWARD = toMinecraft(0.0D, 16.0D, 0.0D).subtract(toMinecraft(0.0D, 0.0D, 0.0D));

    private ClothingHemSwing() {}

    static void pick(SkinnedMesh mesh, LivingEntity entity) {
        if (!mesh.hasPart(LEFT_FORWARD) || !mesh.hasPart(RIGHT_FORWARD) || !mesh.hasPart("torso")) return;
        boolean shown = !mesh.getPart("torso").isHidden();
        boolean left = leftLegLeads(entity);
        mesh.getPart(LEFT_FORWARD).setHidden(!shown || !left);
        mesh.getPart(RIGHT_FORWARD).setHidden(!shown || left);
    }

    private static boolean leftLegLeads(LivingEntity entity) {
        LivingEntityPatch<?> patch = EpicFightCapabilities.getEntityPatch(entity, LivingEntityPatch.class);
        if (patch == null) return true;
        Armature armature = patch.getArmature();
        if (!armature.hasJoint("Thigh_L") || !armature.hasJoint("Thigh_R")) return true;
        OpenMatrix4f[] poses = armature.getPoseMatrices();
        Vec3 left = OpenMatrix4f.transform(poses[armature.searchJointByName("Thigh_L").getId()], KNEE_L);
        Vec3 right = OpenMatrix4f.transform(poses[armature.searchJointByName("Thigh_R").getId()], KNEE_R);
        return left.subtract(right).dot(FORWARD) >= 0.0D;
    }

    private static Vec3 toMinecraft(double x, double y, double z) {
        Vec3 blender = new Vec3(x / 16.0D, y / 16.0D, z / 16.0D);
        return OpenMatrix4f.transform(JsonAssetLoader.BLENDER_TO_MINECRAFT_COORD, blender);
    }
}
