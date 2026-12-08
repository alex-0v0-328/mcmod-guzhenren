package net.alex.guzhenren.gametest;

import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.aperture.Aperture;
import net.alex.guzhenren.gameplay.aperture.ApertureData;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.aperture.Stage;
import net.alex.guzhenren.gameplay.aperture.awakening.AwakeningRitualService;
import net.alex.guzhenren.gameplay.body.BodyData;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.path.EffectCarrier;
import net.alex.guzhenren.gameplay.path.GuPath;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.PathMarks;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gu.engine.cast.CastFlow;
import net.alex.guzhenren.item.gu.tag.GuType;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Unit;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertSame;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 「其他形态」一次性蛊经凡蛊宿主右键的行为：门槛拒绝时蛊留在手里，放行时生效并扣 1 个。
 * <ul>
 *   <li>希望蛊[Hope Gu]：一按后 0.25 秒输入保护挂在原版物品冷却上，不记 {@code GuType} 冷却（已开窍拒、开仪式扣 1 见
 *       {@code AwakeningRitualGameTests}）。</li>
 *   <li>第二空窍蛊[Second Aperture Gu]：已有第二空窍且转数不低于本蛊拒「境界不符」；更高转覆盖并保留已绑定流派。</li>
 *   <li>舍利蛊[Relics Gu]：主空窍转数不符拒「境界不符」，已到巅峰拒「已至巅峰」，成功升 1 个小境界。</li>
 *   <li>石窍蛊[Stone Aperture Gu]：主空窍正常但转数不符直接拒绝、不顺延到第二空窍；成功则推到巅峰并石化，挂上来源为
 *       同转石窍蛊的永久石窍流派效果。</li>
 *   <li>寿蛊[Lifespan Gu]一族：每次加的寿元落在本蛊 {@code [min, max]} 年内。</li>
 *   <li>胆识蛊[Guts Gu]山外拒、山内魂魄上限 +10 已由 {@code SecretRealmGameTests} 的钉住山心用例覆盖，这里不重复。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SpecialFormGameTests {

    private static final String STAGE_PEAK = "guzhenren.item.failed.stage_peak";
    private static final int LIFESPAN_ROLLS = 8;
    private static final long START_YEARS = 50L;

    private SpecialFormGameTests() {}

    //region Hope Gu [希望蛊]
    @GameTest(template = "empty9x9x9")
    public static void hopeGuGuardsTheNextClickForAQuarterSecond(GameTestHelper helper) {
        ServerPlayer player = GameTestPlayers.survival(helper, "gzr-special-hope-mock").at(GameTestPlayers.STAND);
        Item hope = ModItems.HOPE_GU.get();
        ItemStack gu = hold(player, hope);

        GameTestGu.click(helper, player, gu);
        assertTrue(AwakeningRitualService.isInRitual(player), "the click started no ritual");
        assertTrue(gu.isEmpty(), "the click did not take the Hope Gu");
        assertTrue(player.getCooldowns().isOnCooldown(hope), "the click left no input guard");
        assertEquals(0, GameTestGu.cooldownLeft(player, GuType.HOPE), "the input guard was booked as a Gu cooldown");

        for (int tick = 1; tick < CastFlow.INPUT_GUARD_TICKS; tick++) player.getCooldowns().tick();
        assertTrue(player.getCooldowns().isOnCooldown(hope), "the input guard ended before a quarter second");
        player.getCooldowns().tick();
        assertFalse(player.getCooldowns().isOnCooldown(hope), "the input guard outlived a quarter second");
        helper.succeed();
    }
    //endregion

    //region Second Aperture Gu [第二空窍蛊]
    @GameTest(template = "empty9x9x9")
    public static void secondApertureGuOpensOneWhenThereIsNone(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, "gzr-special-second-open-mock", Rank.ONE);
        ItemStack gu = hold(player, ModItems.SECOND_APERTURE_GU_2.get());

        GameTestGu.click(helper, player, gu);
        int index = ApertureService.get(player).getSecondIndex();
        assertTrue(index >= 0, "the Gu opened no second aperture");
        assertSame(Rank.TWO, ApertureService.getAperture(player, index).rank());
        assertTrue(gu.isEmpty(), "the use did not take the Gu");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void secondApertureGuRefusesTheSameOrLowerRankAndRaisesAHigherOne(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, "gzr-special-second-mock", Rank.ONE);
        ApertureService.openSecond(player, Rank.THREE);
        int index = ApertureService.get(player).getSecondIndex();
        ApertureService.setPrimaryPath(player, index, GuPath.EARTH);

        for (Item item : List.of(ModItems.SECOND_APERTURE_GU_3.get(), ModItems.SECOND_APERTURE_GU_2.get())) {
            ItemStack gu = hold(player, item);
            assertRefused(Refusal.RANK_MISMATCH, player, gu);
            GameTestGu.clickAgain(helper, player, gu);
            assertEquals(1, gu.getCount(), item + " was taken by a refused click");
            assertSame(Rank.THREE, ApertureService.getAperture(player, index).rank());
        }

        ItemStack higher = hold(player, ModItems.SECOND_APERTURE_GU_4.get());
        GameTestGu.clickAgain(helper, player, higher);
        Aperture raised = ApertureService.getAperture(player, ApertureService.get(player).getSecondIndex());
        assertSame(Rank.FOUR, raised.rank());
        assertSame(GuPath.EARTH, raised.primaryPath());
        assertTrue(higher.isEmpty(), "the higher Gu was not taken");
        helper.succeed();
    }
    //endregion

    //region Relics Gu [舍利蛊]
    @GameTest(template = "empty9x9x9")
    public static void relicsGuRefusesAnotherRankAndThePeakAndOtherwiseClimbsOneStage(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, "gzr-special-relics-mock", Rank.TWO);
        ApertureService.setStage(player, Stage.INITIAL);

        ItemStack lower = hold(player, ModItems.COPPER_RELICS_GU.get());
        assertRefused(Refusal.RANK_MISMATCH, player, lower);
        GameTestGu.clickAgain(helper, player, lower);
        assertEquals(1, lower.getCount(), "a Relics Gu of another rank was taken");
        assertSame(Stage.INITIAL, ApertureService.getStage(player));

        ItemStack same = hold(player, ModItems.STEEL_RELICS_GU.get());
        assertNull(GameTestGu.checkForm(player, same));
        GameTestGu.clickAgain(helper, player, same);
        assertSame(Stage.MIDDLE, ApertureService.getStage(player));
        assertSame(Rank.TWO, ApertureService.getRank(player));
        assertTrue(same.isEmpty(), "the use did not take the Relics Gu");

        ApertureService.setStage(player, Stage.PEAK);
        ItemStack atPeak = hold(player, ModItems.STEEL_RELICS_GU.get());
        assertRefused(STAGE_PEAK, player, atPeak);
        GameTestGu.clickAgain(helper, player, atPeak);
        assertEquals(1, atPeak.getCount(), "a Relics Gu was taken at the peak");
        assertSame(Stage.PEAK, ApertureService.getStage(player));
        assertSame(Rank.TWO, ApertureService.getRank(player));
        helper.succeed();
    }
    //endregion

    //region Stone Aperture Gu [石窍蛊]
    @GameTest(template = "empty9x9x9")
    public static void stoneApertureGuPetrifiesTheApertureForGood(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, "gzr-special-stone-mock", Rank.FOUR);
        ApertureService.setStage(player, Stage.INITIAL);
        ItemStack gu = hold(player, ModItems.STONE_APERTURE_GU_4.get());

        GameTestGu.click(helper, player, gu);
        Aperture primary = ApertureService.getAperture(player);
        assertTrue(primary.petrified(), "the aperture was not petrified");
        assertSame(Stage.PEAK, primary.stage());
        assertSame(Rank.FOUR, primary.rank());
        assertTrue(gu.isEmpty(), "the use did not take the Stone Aperture Gu");

        PathEffect<Unit> stone = assertNotNull(PathEffectService.find(player, ModPathEffectTypes.STONE_APERTURE),
                () -> "a petrified aperture carries no stone effect");
        assertEquals(Guzhenren.id("stone_aperture_gu_4"), stone.source());
        assertSame(EffectCarrier.APERTURE, stone.carrier());
        assertEquals(PathMarks.ofPoints(768L), stone.getMarks(GuPath.EARTH));
        assertTrue(stone.isPermanent(), "the stone effect runs out");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void stoneApertureGuNeverPassesAMismatchedPrimaryOnToTheSecond(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, "gzr-special-stone-pass-mock", Rank.THREE);
        ApertureService.openSecond(player, Rank.FOUR);
        int second = ApertureService.get(player).getSecondIndex();
        ItemStack gu = hold(player, ModItems.STONE_APERTURE_GU_4.get());

        assertRefused(Refusal.RANK_MISMATCH, player, gu);
        GameTestGu.click(helper, player, gu);
        assertEquals(1, gu.getCount(), "a refused Stone Aperture Gu was taken");
        assertFalse(ApertureService.getAperture(player, ApertureData.PRIMARY).petrified(), "the primary was petrified");
        assertFalse(ApertureService.getAperture(player, second).petrified(), "the use passed on to the second aperture");
        assertNull(PathEffectService.find(player, ModPathEffectTypes.STONE_APERTURE));

        ApertureService.setStage(player, Stage.PEAK);
        assertRefused(STAGE_PEAK, player, hold(player, ModItems.STONE_APERTURE_GU_3.get()));
        helper.succeed();
    }
    //endregion

    //region Lifespan Gu [寿蛊]
    @GameTest(template = "empty9x9x9")
    public static void lifespanGuAddsYearsWithinItsRange(GameTestHelper helper) {
        ServerPlayer player = awakened(helper, "gzr-special-lifespan-mock", Rank.ONE);
        checkLifespan(helper, player, ModItems.LIFESPAN_GU.get(), 1L, 9L);
        checkLifespan(helper, player, ModItems.TENS_LIFESPAN_GU.get(), 10L, 19L);
        checkLifespan(helper, player, ModItems.HUNDREDS_LIFESPAN_GU.get(), 100L, 199L);
        checkLifespan(helper, player, ModItems.THOUSANDS_LIFESPAN_GU.get(), 1000L, 1999L);
        helper.succeed();
    }

    private static void checkLifespan(GameTestHelper helper, ServerPlayer player, Item item, long min, long max) {
        for (int roll = 0; roll < LIFESPAN_ROLLS; roll++) {
            BodyService.setLifespan(player, START_YEARS);
            long before = BodyService.get(player).lifespanParts();
            ItemStack gu = hold(player, item);
            GameTestGu.clickAgain(helper, player, gu);
            long parts = BodyService.get(player).lifespanParts() - before;
            assertEquals(0L, parts % BodyData.PARTS_PER_YEAR, item + " added a broken year");
            long years = parts / BodyData.PARTS_PER_YEAR;
            assertTrue(years >= min && years <= max, () -> item + " added " + years + " years, not " + min + "-" + max);
            assertTrue(gu.isEmpty(), item + " was not taken");
        }
    }
    //endregion

    private static ServerPlayer awakened(GameTestHelper helper, String name, Rank rank) {
        return GameTestGu.awakened(GameTestPlayers.survival(helper, name).at(GameTestPlayers.STAND), rank);
    }

    private static ItemStack hold(ServerPlayer player, Item item) {
        ItemStack stack = new ItemStack(item);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        return stack;
    }

    private static void assertRefused(String key, ServerPlayer player, ItemStack stack) {
        Refusal refusal = assertNotNull(GameTestGu.checkForm(player, stack), () -> stack + " was let through");
        assertEquals(key, refusal.key(), stack.toString());
    }
}
