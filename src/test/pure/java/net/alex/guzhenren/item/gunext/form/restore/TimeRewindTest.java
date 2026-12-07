package net.alex.guzhenren.item.gunext.form.restore;

import java.util.List;
import java.util.Set;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.rewind.ChunkKind;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTagSet;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/**
 * 如故三蛊（人如故[Man As Before Gu]、山如故[Mountain As Before Gu]、江如故[River As Before Gu]）的声明：每日限次养蛊单次
 * 真元 100 × 8^4 = 409,600，冷却 1 秒；人如故每半日一份快照、取至少 1 天前的、留 3 份；地形恢复半径 2 区块、8 秒内恢复
 * 完、山如故认陆地江如故认水域；表上的行（主动、无增幅）相配，带增幅标记或缺主动点名不搭（旧码地形可增幅半径，规则落差）。
 */

class TimeRewindTest {

    private static final TimeRewind MAN = new TimeRewind();
    private static final TerrainRestore MOUNTAIN = new TerrainRestore(ChunkKind.LAND);
    private static final TerrainRestore RIVER = new TerrainRestore(ChunkKind.WATER);

    private static GuTagSet tags(GuType type, GuTarget target, Set<GuUse> uses, GuAmplify amplify) {
        return new GuTagSet(GuPath.TIME, type, uses, GuRaise.NO_NEED_DAILY, target, amplify);
    }

    @Test
    @DisplayName("every As Before Gu costs 409,600 essence a use, cools for one second and is held to cast")
    void costAndCooldown() {
        for (SubForm form : List.of(MAN, MOUNTAIN, RIVER)) {
            assertEquals(409_600L, form.getUseEssence(Rank.FIVE, GuRaise.NO_NEED_DAILY));
            assertEquals(20, form.getType().getCooldown().getTicks(Rank.FIVE));
            assertEquals(InputProfile.HOLD, form.getInput());
        }
        assertEquals(GuType.TIME_REWIND, MAN.getType());
        assertEquals(GuType.TERRAIN, MOUNTAIN.getType());
    }

    @Test
    @DisplayName("the man Gu snapshots every half day, keeps three and rewinds at least a day")
    void rewindNumbers() {
        EffectNumbers numbers = MAN.getNumbers(Rank.FIVE);
        assertEquals(12_000.0, numbers.get("snapshot_interval_ticks"));
        assertEquals(24_000.0, numbers.get("min_age_ticks"));
        assertEquals(3.0, numbers.get("snapshots_kept"));
    }

    @Test
    @DisplayName("the terrain Gu restore two chunks out within 8 seconds, the mountain on land and the river on water")
    void terrainNumbers() {
        EffectNumbers numbers = MOUNTAIN.getNumbers(Rank.FIVE);
        assertEquals(2.0, numbers.get("radius_chunks"));
        assertEquals(160.0, numbers.get("restore_ticks"));
        assertEquals(ChunkKind.LAND, MOUNTAIN.getKind());
        assertEquals(ChunkKind.WATER, RIVER.getKind());
    }

    @Test
    @DisplayName("the table's active rows fit; an amplify mark or a missing active use do not")
    void mismatch() {
        assertNull(MAN.getMismatch(Rank.FIVE,
                tags(GuType.TIME_REWIND, GuTarget.SELF, Set.of(GuUse.ACTIVE), GuAmplify.NONE)));
        assertNotNull(MAN.getMismatch(Rank.FIVE,
                tags(GuType.TIME_REWIND, GuTarget.SELF, Set.of(GuUse.ACTIVE), GuAmplify.DURATION)));
        assertNotNull(MAN.getMismatch(Rank.FIVE,
                tags(GuType.TIME_REWIND, GuTarget.SELF, Set.of(GuUse.PASSIVE), GuAmplify.NONE)));
        assertNull(MOUNTAIN.getMismatch(Rank.FIVE,
                tags(GuType.TERRAIN, GuTarget.TERRAIN, Set.of(GuUse.ACTIVE), GuAmplify.NONE)));
        assertNotNull(RIVER.getMismatch(Rank.FIVE,
                tags(GuType.TERRAIN, GuTarget.TERRAIN, Set.of(GuUse.ACTIVE), GuAmplify.SHIELD)));
        assertNotNull(RIVER.getMismatch(Rank.FIVE,
                tags(GuType.TERRAIN, GuTarget.TERRAIN, Set.of(GuUse.PASSIVE), GuAmplify.NONE)));
    }
}
