package net.alex.guzhenren.item.gunext.form.carving;

import java.util.List;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.HumanStrength;
import net.alex.guzhenren.item.gunext.form.EffectNumbers;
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
 * 兽力与人力形态：八只兽力蛊与五只人力蛊按表各行（力道）通过启动校验，换到别的流派点名拒绝；形态键即兽力或人力档；
 * 兽力点数与附带特性、人力每层斤数与层数上限按表，道痕点为点数 × 2；载体为肉体。
 */

class StrengthCarvingTest {

    private static final List<BeastStrength> BEASTS = List.of(BeastStrength.WHITE_BOAR,
            BeastStrength.BLACK_BOAR, BeastStrength.BEAR, BeastStrength.TIGER, BeastStrength.STONE_TURTLE,
            BeastStrength.GALLOPING_HORSE, BeastStrength.GREEN_BULL, BeastStrength.BROWN_BEAR);
    private static final List<Rank> BEAST_RANKS = List.of(Rank.ONE, Rank.ONE, Rank.ONE, Rank.TWO, Rank.THREE,
            Rank.THREE, Rank.THREE, Rank.THREE);
    private static final List<HumanStrength> HUMANS = List.of(HumanStrength.JIN,
            HumanStrength.TEN_JIN, HumanStrength.JUN, HumanStrength.TEN_JUN, HumanStrength.HUNDRED_JUN);
    private static final List<Rank> HUMAN_RANKS = List.of(Rank.ONE, Rank.TWO, Rank.THREE, Rank.FOUR, Rank.FIVE);

    @Test
    @DisplayName("every beast and human strength row passes the startup check on the strength path")
    void tableRowsPass() {
        for (int i = 0; i < BEASTS.size(); i++) {
            BeastStrengthCarving form = new BeastStrengthCarving(BEASTS.get(i));
            Rank rank = BEAST_RANKS.get(i);
            assertDoesNotThrow(() -> tableRow(rank, GuPath.STRENGTH, form).validate(form.getBeast().name()));
        }
        for (int i = 0; i < HUMANS.size(); i++) {
            HumanStrengthCarving form = new HumanStrengthCarving(HUMANS.get(i));
            Rank rank = HUMAN_RANKS.get(i);
            assertDoesNotThrow(() -> tableRow(rank, GuPath.STRENGTH, form).validate(form.getKind().name()));
        }
    }

    @Test
    @DisplayName("a strength carving on another path is refused by name, since its marks are strength marks")
    void anotherPathIsRefused() {
        String message = refusalOf(tableRow(Rank.ONE, GuPath.METAL, new BeastStrengthCarving(BEASTS.getFirst())),
                "white_boar_gu_1");
        assertTrue(message.contains("strength"), message);
        refusalOf(tableRow(Rank.ONE, GuPath.HUMAN, new HumanStrengthCarving(HUMANS.getFirst())), "jin_strength_gu_1");
    }

    @Test
    @DisplayName("the key is the strength itself, the carrier is the body, and each form has its own type")
    void keyCarrierAndType() {
        for (BeastStrength beast : BEASTS) {
            BeastStrengthCarving form = new BeastStrengthCarving(beast);
            assertSame(beast, form.getEffectKey());
            assertEquals(GuType.BEAST_STRENGTH, form.getType());
            assertEquals(EffectCarrier.BODY, form.getCarrier());
        }
        for (HumanStrength kind : HUMANS) {
            HumanStrengthCarving form = new HumanStrengthCarving(kind);
            assertSame(kind, form.getEffectKey());
            assertEquals(GuType.HUMAN_STRENGTH, form.getType());
            assertEquals(EffectCarrier.BODY, form.getCarrier());
        }
    }

    @Test
    @DisplayName("beast points 24 / 24 / 40 / 64 / 48 / 48 / 48 / 96 carry twice as many mark points")
    void beastPointsFollowTheTable() {
        double[] points = {24, 24, 40, 64, 48, 48, 48, 96};
        for (int i = 0; i < BEASTS.size(); i++) {
            BeastStrengthCarving form = new BeastStrengthCarving(BEASTS.get(i));
            EffectNumbers numbers = form.getNumbers(BEAST_RANKS.get(i));
            String name = BEASTS.get(i).name();
            assertEquals(points[i], numbers.get(BeastStrengthCarving.POINTS), name);
            assertEquals(points[i] * 2, numbers.get(BeastStrengthCarving.MARK_POINTS), name);
            assertEquals(PathMarks.ofPoints((long) (points[i] * 2)), form.getEffectMarks(BEAST_RANKS.get(i)), name);
        }
    }

    @Test
    @DisplayName("the turtle, horse, bull and brown bear carry their traits")
    void beastTraitsFollowTheTable() {
        EffectNumbers turtle = new BeastStrengthCarving(BEASTS.get(4)).getNumbers(Rank.THREE);
        assertEquals(128.0, turtle.get(BeastStrengthCarving.CAPACITY_BONUS));
        assertEquals(0.5, turtle.get(BeastStrengthCarving.SHIELD_BONUS), 1.0E-6);
        EffectNumbers horse = new BeastStrengthCarving(BEASTS.get(5)).getNumbers(Rank.THREE);
        assertEquals(0.5, horse.get(BeastStrengthCarving.SPRINT_BONUS), 1.0E-6);
        assertEquals(1.0, horse.get(BeastStrengthCarving.DASH_BONUS), 1.0E-6);
        assertEquals(0.5, horse.get(BeastStrengthCarving.DASH_SPEED_BONUS), 1.0E-6);
        EffectNumbers bull = new BeastStrengthCarving(BEASTS.get(6)).getNumbers(Rank.THREE);
        assertEquals(64.0, bull.get(BeastStrengthCarving.CAPACITY_BONUS));
        assertEquals(10.0 * Ticks.SECOND, bull.get(BeastStrengthCarving.DURATION_BONUS_TICKS));
        EffectNumbers brownBear = new BeastStrengthCarving(BEASTS.get(7)).getNumbers(Rank.THREE);
        assertEquals(0.05, brownBear.get(BeastStrengthCarving.CRIT_CHANCE_BONUS), 1.0E-6);
        EffectNumbers boar = new BeastStrengthCarving(BEASTS.getFirst()).getNumbers(Rank.ONE);
        assertEquals(0.0, boar.get(BeastStrengthCarving.CAPACITY_BONUS));
        assertEquals(0.0, boar.get(BeastStrengthCarving.SHIELD_BONUS));
    }

    @Test
    @DisplayName("human strength layers weigh 1 / 10 / 30 / 300 / 3000 jin and stack 9 / 9 / 30 / 30 / 30 times")
    void humanLayersFollowTheTable() {
        double[] jin = {1, 10, 30, 300, 3000};
        double[] layers = {9, 9, 30, 30, 30};
        for (int i = 0; i < HUMANS.size(); i++) {
            HumanStrengthCarving form = new HumanStrengthCarving(HUMANS.get(i));
            EffectNumbers numbers = form.getNumbers(HUMAN_RANKS.get(i));
            String name = HUMANS.get(i).name();
            assertEquals(jin[i], numbers.get(HumanStrengthCarving.JIN_PER_LAYER), name);
            assertEquals(layers[i], numbers.get(HumanStrengthCarving.MAX_LAYERS), name);
            assertEquals(jin[i] * 2, numbers.get(HumanStrengthCarving.MARK_POINTS_PER_LAYER), name);
            assertEquals(PathMarks.ofPoints((long) (jin[i] * 2)), form.getEffectMarks(HUMAN_RANKS.get(i)), name);
        }
    }
}
