package net.alex.guzhenren.item.gunext.form.special;

import java.util.List;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureStatus;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
import net.alex.guzhenren.item.gunext.form.InputProfile;
import net.alex.guzhenren.item.gunext.form.SubForm;
import net.alex.guzhenren.item.gunext.row.GuRow;
import net.alex.guzhenren.item.gunext.tag.GuAmplify;
import net.alex.guzhenren.item.gunext.tag.GuRaise;
import net.alex.guzhenren.item.gunext.tag.GuTarget;
import net.alex.guzhenren.item.gunext.tag.GuType;
import net.alex.guzhenren.item.gunext.tag.GuUse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 「其他形态」六种一次性蛊对设计表末段各行：希望蛊、第二空窍蛊、寿蛊一族、舍利蛊一族、胆识蛊、石窍蛊按表的流派、转数与
 * 作用对象（主动 + 一次性消耗、一次性养蛊、无功倍标记）通过启动校验，换对象、带标记、多带被动的行点名拒绝；全部一按即用
 * （0.5 秒输入防抖）；寿蛊区间 1–9 / 10–19 / 100–199 / 1000–1999 年，胆识蛊魂魄上限 +10 且不能进容器物品，舍利蛊
 * 升 1 个小境界；石窍蛊形态键为本转、载体空窍，目标空窍主窍优先（由旧 {@code SecondApertureTest} 迁来）。
 */

class SpecialFormsTest {

    private record Declared(String id, Rank rank, GuPath path, SubForm form, GuTarget target) {}

    private static final List<Declared> TABLE = List.of(
            new Declared("hope_gu", Rank.ONE, GuPath.HUMAN, new Hope(), GuTarget.SELF_APERTURE),
            new Declared("second_aperture_gu_1", Rank.ONE, GuPath.HUMAN, new SecondAperture(), GuTarget.SELF_APERTURE),
            new Declared("second_aperture_gu_5", Rank.FIVE, GuPath.HUMAN, new SecondAperture(), GuTarget.SELF_APERTURE),
            new Declared("lifespan_gu", Rank.ONE, GuPath.HEAVEN, new Lifespan(1, 9), GuTarget.SELF_BODY),
            new Declared("thousands_lifespan_gu", Rank.ONE, GuPath.HEAVEN, new Lifespan(1000, 1999),
                    GuTarget.SELF_BODY),
            new Declared("copper_relics_gu", Rank.ONE, GuPath.HEAVEN, new Relics(), GuTarget.SELF_APERTURE),
            new Declared("crystal_relics_gu", Rank.FIVE, GuPath.HEAVEN, new Relics(), GuTarget.SELF_APERTURE),
            new Declared("guts_gu_1", Rank.ONE, GuPath.SOUL, new Guts(10), GuTarget.SELF_SOUL),
            new Declared("stone_aperture_gu_3", Rank.THREE, GuPath.EARTH, new StoneAperture(Rank.THREE),
                    GuTarget.SELF_APERTURE),
            new Declared("stone_aperture_gu_5", Rank.FIVE, GuPath.EARTH, new StoneAperture(Rank.FIVE),
                    GuTarget.SELF_APERTURE));

    private static GuRow row(Rank rank, GuPath path, SubForm form, GuTarget target) {
        return GuRow.of(rank, path).type(form).use(GuUse.ACTIVE, GuUse.CONSUMABLE).raise(GuRaise.SINGLE_USE)
                .target(target);
    }

    private static void assertRefused(GuRow row, String id) {
        String message = assertThrows(IllegalStateException.class, () -> row.validate(id)).getMessage();
        assertTrue(message.contains("'" + id + "'"), message);
    }

    //region the rows [行]
    @Test
    @DisplayName("every row as the table declares it passes the startup check and is a one-press form")
    void tableRowsPass() {
        for (Declared declared : TABLE) {
            assertDoesNotThrow(() -> row(declared.rank(), declared.path(), declared.form(), declared.target())
                    .validate(declared.id()));
            assertSame(InputProfile.INSTANT, declared.form().getInput(), declared.id());
            assertEquals(10, declared.form().getInput().getDebounceTicks(), declared.id());
        }
    }

    @Test
    @DisplayName("each form keeps its own type")
    void typesFollowTheTable() {
        assertSame(GuType.HOPE, new Hope().getType());
        assertSame(GuType.SECOND_APERTURE, new SecondAperture().getType());
        assertSame(GuType.LIFESPAN, new Lifespan(1, 9).getType());
        assertSame(GuType.RELICS, new Relics().getType());
        assertSame(GuType.GUTS, new Guts(10).getType());
        assertSame(GuType.STONE_APERTURE, new StoneAperture(Rank.THREE).getType());
    }

    @Test
    @DisplayName("another target, an amplify mark or a passive use is refused")
    void mismatchedRowsAreRefused() {
        assertRefused(row(Rank.ONE, GuPath.HUMAN, new Hope(), GuTarget.SELF_BODY), "hope_on_body");
        assertRefused(row(Rank.ONE, GuPath.HEAVEN, new Lifespan(1, 9), GuTarget.SELF_APERTURE), "lifespan_aperture");
        assertRefused(row(Rank.ONE, GuPath.SOUL, new Guts(10), GuTarget.SELF_MIND), "guts_on_mind");
        assertRefused(row(Rank.ONE, GuPath.HEAVEN, new Relics(), GuTarget.SELF_APERTURE)
                .amplify(GuAmplify.DURATION), "marked_relics");
        assertRefused(row(Rank.ONE, GuPath.HUMAN, new SecondAperture(), GuTarget.SELF_APERTURE)
                .use(GuUse.PASSIVE), "passive_second_aperture");
    }
    //endregion

    //region the numbers [数值]
    @Test
    @DisplayName("the four Lifespan Gu add 1-9, 10-19, 100-199 and 1000-1999 years; a broken range is refused")
    void lifespanRanges() {
        int[][] ranges = {{1, 9}, {10, 19}, {100, 199}, {1000, 1999}};
        for (int[] range : ranges) {
            EffectNumbers numbers = new Lifespan(range[0], range[1]).getNumbers(Rank.ONE);
            assertEquals(range[0], numbers.get("min_years"));
            assertEquals(range[1], numbers.get("max_years"));
        }
        assertRefused(row(Rank.ONE, GuPath.HEAVEN, new Lifespan(9, 1), GuTarget.SELF_BODY), "upside_down");
        assertRefused(row(Rank.ONE, GuPath.HEAVEN, new Lifespan(0, 9), GuTarget.SELF_BODY), "from_zero");
    }

    @Test
    @DisplayName("the Guts Gu raises the soul cap by 10 and keeps out of container items; the others fit")
    void gutsNumbers() {
        assertEquals(10, new Guts(10).getNumbers(Rank.ONE).get("soul_bonus"));
        assertFalse(new Guts(10).fitsInContainerItems());
        assertTrue(new Hope().fitsInContainerItems());
        assertTrue(new SecondAperture().fitsInContainerItems());
        assertTrue(new StoneAperture(Rank.FOUR).fitsInContainerItems());
        assertRefused(row(Rank.ONE, GuPath.SOUL, new Guts(0), GuTarget.SELF_SOUL), "no_bonus");
    }

    @Test
    @DisplayName("a Relics Gu moves one stage")
    void relicsStep() { assertEquals(1, new Relics().getNumbers(Rank.THREE).get("stage_steps")); }
    //endregion

    //region the stone aperture [石窍]
    @Test
    @DisplayName("the Stone Aperture Gu keys its effect by its own rank on the aperture carrier")
    void stoneKeyAndCarrier() {
        for (Rank rank : new Rank[]{Rank.THREE, Rank.FOUR, Rank.FIVE}) {
            StoneAperture form = new StoneAperture(rank);
            assertSame(rank, form.getEffectKey());
            assertSame(EffectCarrier.APERTURE, form.getCarrier());
        }
        assertEquals(192L, new StoneAperture(Rank.THREE).getEffectMarks(Rank.THREE).points());
        assertRefused(row(Rank.FOUR, GuPath.EARTH, new StoneAperture(Rank.THREE), GuTarget.SELF_APERTURE),
                "wrong_key");
    }

    @Test
    @DisplayName("石窍蛊 target: PRIMARY wins while NORMAL; only DEAD passes it on")
    void stoneTargetTable() {
        assertEquals(ApertureData.PRIMARY, StoneAperture.getStoneTarget(ApertureStatus.NORMAL, ApertureStatus.NORMAL));
        assertEquals(ApertureData.PRIMARY, StoneAperture.getStoneTarget(ApertureStatus.NORMAL, ApertureStatus.DEAD));
        assertEquals(ApertureData.SECOND, StoneAperture.getStoneTarget(ApertureStatus.DEAD, ApertureStatus.NORMAL));
        assertEquals(StoneAperture.NO_TARGET, StoneAperture.getStoneTarget(ApertureStatus.DEAD, ApertureStatus.DEAD));
    }
    //endregion
}
