package net.alex.guzhenren.gametest;

import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.core.Ticks;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.path.PathEffect;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.BigStrength;
import net.alex.guzhenren.gameplay.path.strength.BodyOverload;
import net.alex.guzhenren.gameplay.path.strength.ComboRound;
import net.alex.guzhenren.gameplay.path.strength.HumanStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.strength.StrengthService;
import net.alex.guzhenren.gameplay.path.strength.StrengthSnapshot;
import net.alex.guzhenren.item.GuItem;
import net.alex.guzhenren.item.gu.form.effect.TemporaryStrength;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import static net.alex.guzhenren.gametest.GameTestGu.click;
import static net.alex.guzhenren.gametest.GameTestGu.hold;
import static net.alex.guzhenren.gametest.GameTestGu.used;
import static net.alex.guzhenren.gametest.GameTestStrength.strike;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 大力蛊[Big Strength Gu]测试；增幅形状与过载算术见 {@code BigStrengthTest}。
 * <ul>
 *   <li>五转裸身（承受力 72）：无力量者也可催动，总点数 +32，承受力不变；增幅不过准入，人力 200 斤之上照样催动，
 *       点数全额发挥。</li>
 *   <li>四转身体（承受力 60）持熊 40 + 大力 32 超出 12 点，空手命中按过载反噬扣血。</li>
 *   <li>状态在身再催动被拒不扣费；状态结束点数同撤；持青牛时时长 45 → 55 秒。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class BigStrengthGameTests {

    private static final Vec3 STAND = new Vec3(4.5, 1.0, 4.5);
    private static final int GU_HUNGER = 50;
    private static final int CAPACITY = 72;
    private static final int JIN = 200;
    private static final int BEAR_POINTS = 40;
    private static final double DELTA = 0.001D;

    private BigStrengthGameTests() {}

    @GameTest(template = "empty9x9x9")
    public static void anyBodyGainsThePointsInFullAndNoCapacity(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ItemStack gu = hold(player, ModItems.BIG_STRENGTH_GU_2.get(), GU_HUNGER);
        GameTestGu.formOf(gu.getItem(), TemporaryStrength.class);
        click(helper, player, gu);
        assertTrue(BigStrength.isActive(player), "the Gu laid no big strength");
        assertTrue(player.hasEffect(ModEffects.BIG_STRENGTH_GU), "the big strength shows no icon");
        StrengthSnapshot snapshot = StrengthService.snapshot(player);
        assertEquals(BigStrength.POINTS, snapshot.totalPoints(), "the big strength is not 32 points");
        assertEquals(0, snapshot.permanentPoints(), "the big strength counted as permanent");
        assertEquals(CAPACITY, snapshot.capacity(), "the big strength lifted the capacity");

        long essence = ApertureEssenceService.getSpendable(player);
        int used = used(gu);
        GuItem.Refusal active = assertNotNull(GameTestGu.checkForm(player, gu),
                () -> "no refusal while the big strength runs");
        assertEquals(GuItem.Refusal.EFFECT_ACTIVE, active.key());
        click(helper, player, gu);
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "the refused use paid essence");
        assertEquals(used, used(gu), "the refused use paid hunger");

        PathEffectService.removeType(player, ModPathEffectTypes.BIG_STRENGTH);
        assertFalse(BigStrength.isActive(player), "the big strength was not ended");
        assertEquals(0, StrengthService.snapshot(player).totalPoints(), "the points outlived the big strength");

        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.JUN, 6), "the jun was refused");
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.TEN_JIN, 2), "the ten jin was refused");
        GameTestGu.clickAgain(helper, player, gu);
        assertTrue(BigStrength.isActive(player), "the amplifier was held to the admission");
        assertEquals(JIN + BigStrength.POINTS, StrengthService.getSettledPoints(player), "the points were cut");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void onABeastBodyThePointsPastTheCapacityRecoil(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        ApertureService.setRank(player, Rank.FOUR);
        int capacity = 60;
        assertTrue(PathStrengthService.grant(player, BeastStrength.BEAR), "the bear was refused");
        float max = player.getMaxHealth();
        player.setHealth(max);
        strike(helper, player, new BlockPos(2, 1, 2));
        assertEquals(max, player.getHealth(), DELTA);

        click(helper, player, hold(player, ModItems.BIG_STRENGTH_GU_2.get(), GU_HUNGER));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        StrengthSnapshot snapshot = StrengthService.snapshot(player);
        assertEquals(BEAR_POINTS + BigStrength.POINTS, snapshot.totalPoints(), "the points were not added to the bear");
        assertEquals(capacity, snapshot.capacity(), "the big strength lifted the capacity");
        assertEquals(BEAR_POINTS + BigStrength.POINTS, StrengthService.getSettledPoints(player),
                "72 points were cut to the 60 capacity");
        assertEquals(12, snapshot.overloadPoints(snapshot.settledPoints()), "72 over 60 is not 12 over");

        strike(helper, player, new BlockPos(6, 1, 2));
        assertEquals(max - 12.0F / capacity * max * BodyOverload.RECOIL_RATIO, player.getHealth(), DELTA);

        PathEffectService.removeType(player, ModPathEffectTypes.BIG_STRENGTH);
        player.setHealth(max);
        strike(helper, player, new BlockPos(2, 1, 6));
        assertEquals(max, player.getHealth(), DELTA);
        ComboRound.clear(player);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theGreenBullAddsTenSecondsToTheBigStrength(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        assertTrue(PathStrengthService.grant(player, BeastStrength.GREEN_BULL), "the bull was refused");

        click(helper, player, hold(player, ModItems.BIG_STRENGTH_GU_2.get(), GU_HUNGER));
        PathEffect<BigStrength.State> effect = assertNotNull(
                PathEffectService.find(player, ModPathEffectTypes.BIG_STRENGTH), () -> "the Gu laid no big strength");
        assertEquals((long) (45 + 10) * Ticks.SECOND, effect.getTicksLeft(player.level().getGameTime()),
                "the green bull did not add its 10 seconds");
        helper.succeed();
    }

    private static ServerPlayer player(GameTestHelper helper) {
        GameTestPlayers.ground(helper);
        return GameTestGu.awakened(GameTestPlayers.survival(helper, "gzr-big-strength-gametest")
                .pastSpawnInvulnerability().at(STAND), Rank.FIVE);
    }
}
