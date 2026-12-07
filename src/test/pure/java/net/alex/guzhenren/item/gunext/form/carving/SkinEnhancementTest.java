package net.alex.guzhenren.item.gunext.form.carving;

import java.util.List;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static net.alex.guzhenren.item.gunext.form.carving.CarvingRowsFixture.refusalOf;
import static net.alex.guzhenren.item.gunext.form.carving.CarvingRowsFixture.tableRow;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 皮肤强化形态（拆自旧 {@code SkinBehaviorTest} 的永久部分）：铜皮、铁皮八只按表各行通过启动校验，限时玉皮、转数不符、
 * 带功倍标记或多用蛊方式点名拒绝；形态键即皮肤档位；减伤、承受力与默认道痕按表；载体为肉体。
 */

class SkinEnhancementTest {

    private static final List<Skin> PERMANENT = List.of(Skin.BRONZE_SKIN_1, Skin.BRONZE_SKIN_2, Skin.BRONZE_SKIN_3,
            Skin.BRONZE_SKIN_4, Skin.IRON_SKIN_1, Skin.IRON_SKIN_2, Skin.IRON_SKIN_3, Skin.IRON_SKIN_4);
    private static final List<Rank> RANKS = List.of(Rank.ONE, Rank.TWO, Rank.THREE, Rank.FOUR);

    @Test
    @DisplayName("each bronze and iron skin row passes the startup check at its own rank")
    void tableRowsPass() {
        for (int i = 0; i < PERMANENT.size(); i++) {
            Skin skin = PERMANENT.get(i);
            Rank rank = RANKS.get(i % RANKS.size());
            assertDoesNotThrow(() -> tableRow(rank, GuPath.METAL, new SkinEnhancement(skin)).validate(skin.name()));
        }
    }

    @Test
    @DisplayName("a timed jade skin belongs to skin hardening and is refused by name")
    void aTimedSkinIsRefused() {
        String message = refusalOf(tableRow(Rank.ONE, GuPath.EARTH, new SkinEnhancement(Skin.JADE_SKIN)),
                "jade_skin_gu_1");
        assertTrue(message.contains("timed"), message);
        refusalOf(tableRow(Rank.TWO, GuPath.EARTH, new SkinEnhancement(Skin.WHITE_JADE_SKIN)), "white_jade_gu_2");
        refusalOf(tableRow(Rank.ONE, GuPath.METAL, new SkinEnhancement(Skin.NATIVE)), "native_skin");
    }

    @Test
    @DisplayName("a skin of another rank, an amplify mark or a second use is refused by name")
    void offTableRowsAreRefused() {
        refusalOf(tableRow(Rank.TWO, GuPath.METAL, new SkinEnhancement(Skin.BRONZE_SKIN_1)), "bronze_skin_gu_2");
        refusalOf(tableRow(Rank.ONE, GuPath.METAL, new SkinEnhancement(Skin.IRON_SKIN_1)).amplify(GuAmplify.DURATION),
                "iron_skin_gu_1");
        refusalOf(tableRow(Rank.ONE, GuPath.METAL, new SkinEnhancement(Skin.IRON_SKIN_1)).use(GuUse.ACTIVE),
                "iron_skin_gu_1");
    }

    @Test
    @DisplayName("the key is the skin, the carrier is the body, and the type is skin enhancement")
    void keyCarrierAndType() {
        for (Skin skin : PERMANENT) {
            SkinEnhancement form = new SkinEnhancement(skin);
            assertSame(skin, form.getEffectKey());
            assertSame(skin, form.getGrade());
            assertEquals(GuType.SKIN_ENHANCEMENT, form.getType());
            assertEquals(EffectCarrier.BODY, form.getCarrier());
        }
    }

    @Test
    @DisplayName("the flat reduction, the capacity and the default marks follow the table")
    void numbersFollowTheTable() {
        double[] reductions = {1, 3, 5, 9, 2, 4, 6, 12};
        double[] capacities = {4, 8, 16, 32, 4, 12, 36, 108};
        double[] markPoints = {12, 48, 192, 768};
        for (int i = 0; i < PERMANENT.size(); i++) {
            Rank rank = RANKS.get(i % RANKS.size());
            SkinEnhancement form = new SkinEnhancement(PERMANENT.get(i));
            EffectNumbers numbers = form.getNumbers(rank);
            String name = PERMANENT.get(i).name();
            assertEquals(reductions[i], numbers.get(SkinEnhancement.DAMAGE_REDUCTION), name);
            assertEquals(capacities[i], numbers.get(Tempering.CAPACITY_BONUS), name);
            assertEquals(markPoints[i % RANKS.size()], numbers.get(Tempering.MARK_POINTS), name);
            assertEquals(PathMarks.ofPoints((long) markPoints[i % RANKS.size()]), form.getEffectMarks(rank), name);
        }
    }
}
