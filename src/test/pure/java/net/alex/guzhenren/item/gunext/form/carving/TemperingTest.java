package net.alex.guzhenren.item.gunext.form.carving;

import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.Bone;
import net.alex.guzhenren.gameplay.body.Tendon;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static net.alex.guzhenren.item.gunext.form.carving.CarvingRowsFixture.refusalOf;
import static net.alex.guzhenren.item.gunext.form.carving.CarvingRowsFixture.tableRow;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 筋脉强化与骨骼强化形态：钢筋蛊、铁骨蛊三四转按表各行通过启动校验，转数不符、原生档位或作用对象不符点名拒绝；形态键
 * 即档位；承受力、最大生命、击退抗性与默认道痕按表；载体为肉体。
 */

class TemperingTest {

    @Test
    @DisplayName("the steel tendon and iron bone rows pass the startup check at ranks three and four")
    void tableRowsPass() {
        assertDoesNotThrow(() -> tableRow(Rank.THREE, GuPath.METAL, new TendonEnhancement(Tendon.STEEL_TENDON_3))
                .validate("steel_tendon_gu_3"));
        assertDoesNotThrow(() -> tableRow(Rank.FOUR, GuPath.METAL, new TendonEnhancement(Tendon.STEEL_TENDON_4))
                .validate("steel_tendon_gu_4"));
        assertDoesNotThrow(() -> tableRow(Rank.THREE, GuPath.METAL, new BoneEnhancement(Bone.IRON_BONE_3))
                .validate("iron_bone_gu_3"));
        assertDoesNotThrow(() -> tableRow(Rank.FOUR, GuPath.METAL, new BoneEnhancement(Bone.IRON_BONE_4))
                .validate("iron_bone_gu_4"));
    }

    @Test
    @DisplayName("a grade of another rank, the native grade or another target is refused by name")
    void offTableRowsAreRefused() {
        String message = refusalOf(tableRow(Rank.FOUR, GuPath.METAL, new TendonEnhancement(Tendon.STEEL_TENDON_3)),
                "steel_tendon_gu_4");
        assertTrue(message.contains("rank-3"), message);
        refusalOf(tableRow(Rank.THREE, GuPath.METAL, new BoneEnhancement(Bone.NATIVE)), "native_bone");
        refusalOf(tableRow(Rank.THREE, GuPath.METAL, new BoneEnhancement(Bone.IRON_BONE_3)).target(GuTarget.SELF),
                "iron_bone_gu_3");
    }

    @Test
    @DisplayName("the key is the grade, the carrier is the body, and each form has its own type")
    void keyCarrierAndType() {
        TendonEnhancement tendon = new TendonEnhancement(Tendon.STEEL_TENDON_4);
        BoneEnhancement bone = new BoneEnhancement(Bone.IRON_BONE_3);
        assertSame(Tendon.STEEL_TENDON_4, tendon.getEffectKey());
        assertSame(Bone.IRON_BONE_3, bone.getEffectKey());
        assertEquals(GuType.TENDON_ENHANCEMENT, tendon.getType());
        assertEquals(GuType.BONE_ENHANCEMENT, bone.getType());
        assertEquals(EffectCarrier.BODY, tendon.getCarrier());
        assertEquals(EffectCarrier.BODY, bone.getCarrier());
    }

    @Test
    @DisplayName("steel tendons add 128 / 256 capacity and iron bones 4 / 10 health, 0.3 / 0.6 knockback, 128 / 256")
    void numbersFollowTheTable() {
        EffectNumbers tendon3 = new TendonEnhancement(Tendon.STEEL_TENDON_3).getNumbers(Rank.THREE);
        EffectNumbers tendon4 = new TendonEnhancement(Tendon.STEEL_TENDON_4).getNumbers(Rank.FOUR);
        assertEquals(128.0, tendon3.get(Tempering.CAPACITY_BONUS));
        assertEquals(256.0, tendon4.get(Tempering.CAPACITY_BONUS));
        assertEquals(192.0, tendon3.get(Tempering.MARK_POINTS));
        assertEquals(768.0, tendon4.get(Tempering.MARK_POINTS));

        EffectNumbers bone3 = new BoneEnhancement(Bone.IRON_BONE_3).getNumbers(Rank.THREE);
        EffectNumbers bone4 = new BoneEnhancement(Bone.IRON_BONE_4).getNumbers(Rank.FOUR);
        assertEquals(4.0, bone3.get(BoneEnhancement.MAX_HEALTH_BONUS));
        assertEquals(0.3, bone3.get(BoneEnhancement.KNOCKBACK_RESISTANCE), 1.0E-9);
        assertEquals(128.0, bone3.get(Tempering.CAPACITY_BONUS));
        assertEquals(10.0, bone4.get(BoneEnhancement.MAX_HEALTH_BONUS));
        assertEquals(0.6, bone4.get(BoneEnhancement.KNOCKBACK_RESISTANCE), 1.0E-9);
        assertEquals(256.0, bone4.get(Tempering.CAPACITY_BONUS));
        assertEquals(PathMarks.ofPoints(768L), new BoneEnhancement(Bone.IRON_BONE_4).getEffectMarks(Rank.FOUR));
    }
}
