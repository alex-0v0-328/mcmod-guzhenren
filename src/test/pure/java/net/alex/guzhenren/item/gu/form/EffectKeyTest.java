package net.alex.guzhenren.item.gu.form;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.Bone;
import net.alex.guzhenren.gameplay.body.ShieldType;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.body.Tendon;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.HumanStrength;
import net.alex.guzhenren.item.gu.form.carving.BeastStrengthCarving;
import net.alex.guzhenren.item.gu.form.carving.BoneEnhancement;
import net.alex.guzhenren.item.gu.form.carving.HumanStrengthCarving;
import net.alex.guzhenren.item.gu.form.carving.SkinEnhancement;
import net.alex.guzhenren.item.gu.form.carving.TendonEnhancement;
import net.alex.guzhenren.item.gu.form.defense.Shield;
import net.alex.guzhenren.item.gu.form.defense.SkinHardening;
import net.alex.guzhenren.item.gu.form.effect.TemporaryZombie;
import net.alex.guzhenren.item.gu.form.special.StoneAperture;
import net.alex.guzhenren.item.gu.row.GuRow;
import net.alex.guzhenren.item.gu.tag.GuType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 形态键（{@link SubForm#getEffectKey}）在同一下属形态内两两不同：跨形态效果管线按「下属形态 + 形态键」反查写下状态的
 * 蛊，撞键就会找回别的行。按设计表逐行造出带形态键的各形态（临时换皮、护盾、皮肤强化、筋脉强化、骨骼强化、兽力、人力、
 * 临时僵尸化、石窍蛊），按 {@link GuType} 分组后比对。
 * <ul>
 *   <li>⚠ 这里的行照设计表手造，不读注册表；已注册物品的同一检查在 GameTest 里遍历 {@code GuRows}。</li>
 * </ul>
 */

class EffectKeyTest {

    private static final int MINUTE = Ticks.MINUTE;

    private static List<GuRow> tableRows() {
        List<GuRow> rows = new ArrayList<>();
        rows.add(row(Rank.ONE, GuPath.EARTH, new SkinHardening(Skin.JADE_SKIN, MINUTE)));
        rows.add(row(Rank.TWO, GuPath.EARTH, new SkinHardening(Skin.WHITE_JADE_SKIN, MINUTE)));
        rows.add(row(Rank.THREE, GuPath.WATER, new Shield(ShieldType.HEAVENLY_MUGWORT, 180.0F, 2 * MINUTE)));
        Skin[] skins = { Skin.BRONZE_SKIN_1, Skin.BRONZE_SKIN_2, Skin.BRONZE_SKIN_3, Skin.BRONZE_SKIN_4,
                Skin.IRON_SKIN_1, Skin.IRON_SKIN_2, Skin.IRON_SKIN_3, Skin.IRON_SKIN_4 };
        Rank[] skinRanks = { Rank.ONE, Rank.TWO, Rank.THREE, Rank.FOUR, Rank.ONE, Rank.TWO, Rank.THREE, Rank.FOUR };
        for (int i = 0; i < skins.length; i++) rows.add(row(skinRanks[i], GuPath.METAL, new SkinEnhancement(skins[i])));
        rows.add(row(Rank.THREE, GuPath.METAL, new TendonEnhancement(Tendon.STEEL_TENDON_3)));
        rows.add(row(Rank.FOUR, GuPath.METAL, new TendonEnhancement(Tendon.STEEL_TENDON_4)));
        rows.add(row(Rank.THREE, GuPath.METAL, new BoneEnhancement(Bone.IRON_BONE_3)));
        rows.add(row(Rank.FOUR, GuPath.METAL, new BoneEnhancement(Bone.IRON_BONE_4)));
        BeastStrength[] beasts = { BeastStrength.WHITE_BOAR, BeastStrength.BLACK_BOAR, BeastStrength.BEAR,
                BeastStrength.TIGER, BeastStrength.STONE_TURTLE, BeastStrength.GALLOPING_HORSE,
                BeastStrength.GREEN_BULL, BeastStrength.BROWN_BEAR };
        Rank[] beastRanks = { Rank.ONE, Rank.ONE, Rank.ONE, Rank.TWO, Rank.THREE, Rank.THREE, Rank.THREE, Rank.THREE };
        for (int i = 0; i < beasts.length; i++) {
            rows.add(row(beastRanks[i], GuPath.STRENGTH, new BeastStrengthCarving(beasts[i])));
        }
        HumanStrength[] kinds = HumanStrength.values();
        for (int i = 0; i < kinds.length; i++) {
            rows.add(row(Rank.getSettable()[i], GuPath.STRENGTH, new HumanStrengthCarving(kinds[i])));
        }
        rows.add(row(Rank.TWO, GuPath.TRANSFORMATION, new TemporaryZombie("roaming", 2 * MINUTE)));
        rows.add(row(Rank.THREE, GuPath.TRANSFORMATION, new TemporaryZombie("hairy", 4 * MINUTE)));
        rows.add(row(Rank.FOUR, GuPath.TRANSFORMATION, new TemporaryZombie("hopping", 6 * MINUTE)));
        for (String strain : List.of("heavenly_demon", "nightmare", "asura", "earth_chief", "plague", "blood_wight")) {
            rows.add(row(Rank.FIVE, GuPath.TRANSFORMATION, new TemporaryZombie(strain, 8 * MINUTE)));
        }
        for (Rank rank : List.of(Rank.THREE, Rank.FOUR, Rank.FIVE)) {
            rows.add(row(rank, GuPath.EARTH, new StoneAperture(rank)));
        }
        return rows;
    }

    private static GuRow row(Rank rank, GuPath path, SubForm form) { return GuRow.of(rank, path).type(form); }

    @Test
    @DisplayName("within one form every table row carries its own effect key")
    void effectKeysAreUniquePerForm() {
        Map<GuType, List<Object>> keys = new EnumMap<>(GuType.class);
        for (GuRow row : tableRows()) {
            Object key = row.getForm().getEffectKey();
            assertNotNull(key, () -> row.getType() + " lost its effect key");
            List<Object> seen = keys.computeIfAbsent(row.getType(), type -> new ArrayList<>());
            assertFalse(seen.contains(key), () -> row.getType() + " carries the effect key " + key + " twice");
            seen.add(key);
        }
        assertEquals(List.of(GuType.SHIELD, GuType.SKIN_HARDENING, GuType.TEMPORARY_ZOMBIE, GuType.BEAST_STRENGTH,
                GuType.HUMAN_STRENGTH, GuType.SKIN_ENHANCEMENT, GuType.TENDON_ENHANCEMENT, GuType.BONE_ENHANCEMENT,
                GuType.STONE_APERTURE), List.copyOf(keys.keySet()), "a keyed form is missing from the table rows");
        assertEquals(9, keys.get(GuType.TEMPORARY_ZOMBIE).size(), "nine zombie Gu, nine strains");
        assertEquals(8, keys.get(GuType.SKIN_ENHANCEMENT).size());
        assertEquals(8, keys.get(GuType.BEAST_STRENGTH).size());
    }

    @Test
    @DisplayName("a key equal to one row's finds that row's form again")
    void anEqualKeyFindsTheSameRow() {
        for (GuRow row : tableRows()) {
            Object key = row.getForm().getEffectKey();
            List<GuRow> found = tableRows().stream().filter(other -> other.getType() == row.getType()
                    && Objects.equals(other.getForm().getEffectKey(), key)).toList();
            assertEquals(1, found.size(), () -> row.getType() + " key " + key + " found " + found.size() + " rows");
        }
    }
}
