package net.alex.guzhenren.gametest;

import java.util.List;
import net.alex.guzhenren.Guzhenren;
import net.alex.guzhenren.display.InfoModel;
import net.alex.guzhenren.gameplay.aperture.ApertureEssenceService;
import net.alex.guzhenren.gameplay.aperture.ApertureService;
import net.alex.guzhenren.gameplay.aperture.Rank;
import net.alex.guzhenren.gameplay.body.BodyService;
import net.alex.guzhenren.gameplay.body.Bone;
import net.alex.guzhenren.gameplay.body.ExtremePhysique;
import net.alex.guzhenren.gameplay.body.ShieldLayer;
import net.alex.guzhenren.gameplay.body.ShieldService;
import net.alex.guzhenren.gameplay.body.ShieldType;
import net.alex.guzhenren.gameplay.body.Skin;
import net.alex.guzhenren.gameplay.body.Tendon;
import net.alex.guzhenren.gameplay.path.PathEffectService;
import net.alex.guzhenren.gameplay.path.strength.AttackDamageService;
import net.alex.guzhenren.gameplay.path.strength.BeastStrength;
import net.alex.guzhenren.gameplay.path.strength.BodyOverload;
import net.alex.guzhenren.gameplay.path.strength.ComboRound;
import net.alex.guzhenren.gameplay.path.strength.HumanStrength;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthData;
import net.alex.guzhenren.gameplay.path.strength.PathStrengthService;
import net.alex.guzhenren.gameplay.path.strength.SprintSpeedService;
import net.alex.guzhenren.gameplay.path.strength.StrengthCrit;
import net.alex.guzhenren.gameplay.path.strength.StrengthPathBranch;
import net.alex.guzhenren.gameplay.path.strength.StrengthService;
import net.alex.guzhenren.item.GuItem.Refusal;
import net.alex.guzhenren.item.gu.form.carving.BeastStrengthCarving;
import net.alex.guzhenren.registry.damage.ModDamageTypes;
import net.alex.guzhenren.registry.effect.ModEffects;
import net.alex.guzhenren.registry.effect.ModPathEffectTypes;
import net.alex.guzhenren.registry.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.jetbrains.annotations.Nullable;
import yesman.epicfight.registry.entries.EpicFightItems;
import static net.alex.guzhenren.gametest.GameTestApertures.awakenedMortal;
import static net.alex.guzhenren.gametest.GameTestGu.click;
import static net.alex.guzhenren.gametest.GameTestGu.formOf;
import static net.alex.guzhenren.gametest.GameTestGu.hunger;
import static net.alex.guzhenren.gametest.GameTestGu.refined;
import static net.alex.guzhenren.gametest.GameTestStrength.fighter;
import static net.alex.guzhenren.gametest.GameTestStrength.overload;
import static net.alex.guzhenren.gametest.GameTestStrength.punch;
import static net.alex.guzhenren.gametest.GameTestStrength.strike;
import static net.alex.guzhenren.gametest.UnitAsserts.assertEquals;
import static net.alex.guzhenren.gametest.UnitAsserts.assertFalse;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNotNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertNull;
import static net.alex.guzhenren.gametest.UnitAsserts.assertSame;
import static net.alex.guzhenren.gametest.UnitAsserts.assertTrue;

/**
 * 在线玩家力道结算测试；承受力表、结算、准入与反噬公式的算术见 {@code StrengthSettlementTest}，这里只测读活玩家的接线。
 * <ul>
 *   <li>承受力只有一个数，读转、体质、炼体、兽力承受加成，限时皮肤不加；力量点全额进攻击力、不按承受力截断；攻击加成
 *       只给空手，持剑或 Epic Fight 拳套无。</li>
 *   <li>全力以赴蛊[All-Out Effort Gu]只给暴击率（按档位 80% / 100%），不动承受力与反噬，只作用于已入分支（含生效中的
 *       限时兽力）的肉体；全力以赴、蓄力、惯力的催动门槛同认限时兽力。</li>
 *   <li>过载反噬：结算力量点超出承受力的部分，每次出手在伤害落到目标后结算一次（同一招后续命中、被无敌帧吞掉
 *       或被盾牌完全挡下的命中与挥空不扣，挡下也不占这一招的名额），最低留 2 血；事后超限（脱皮、指令）力量不消失、
 *       同规则反噬。</li>
 *   <li>过载反噬按公式实扣：皮肤固定减伤、肉体护盾、抗性效果与保护附魔同时在身也都不抵（护盾点数不动）。</li>
 *   <li>准入：永久兽力[Beast Strength]与人力共用承受力，拒绝不扣费，增幅与全力以赴不占不抬，指令不过准入，百钧
 *       之力凡人灌不进；棕熊本力蛊[Brown Bear Innate Strength Gu]替换熊或全新授予都到 96 点，之后拒熊；石龟承受力；
 *       驰马疾跑及其收尾暴击后虚影显示期间的额外步行与疾跑速度。</li>
 *   <li>B 面板力量点行列总力量点、承受力、超出点数，暴击率行紧随攻击行、只在持有两流之一时出现。</li>
 *   <li>效果驱动攻击力写入是服务端任务，检查等 2 tick；模拟玩家不 tick，需时手调 {@code PlayerTickEvents}
 *       换手刷新。</li>
 * </ul>
 */

@GameTestHolder(Guzhenren.MOD_ID)
@PrefixGameTestTemplate(false)
public final class StrengthSettlementGameTests {

    private StrengthSettlementGameTests() {}

    private static final int EFFECT_TICKS = 600;
    private static final int RANK_FIVE_TIER = 4;
    private static final int SETTLE_TICKS = 2;
    private static final int SHIELD_RAISE_TICKS = 8;
    private static final int GU_HUNGER = 4;
    private static final String NEEDS_BRANCH = "guzhenren.item.failed.all_out_needs_branch";
    private static final String HUMAN_CAPACITY = "guzhenren.item.failed.human_strength_capacity";
    private static final String BEAST_CAPACITY = "guzhenren.item.failed.beast_strength_capacity";
    private static final double DELTA = 0.001D;

    @GameTest(template = "empty9x9x9")
    public static void theCapacityReadsRankPhysiqueAndTempering(GameTestHelper helper) {
        assertEquals(12, StrengthService.getCapacity(mortal(helper)), "mortal capacity is not 12");
        ServerPlayer player = awakenedMortal(helper);
        ApertureService.setRank(player, Rank.FIVE);
        assertEquals(72, StrengthService.getCapacity(player), "capacity at rank five");
        ApertureService.setRank(player, Rank.TWO);
        assertEquals(36, StrengthService.getCapacity(player), "capacity at rank two");
        BodyService.setExtremePhysique(player, ExtremePhysique.VERDANT_GREAT_SUN);
        assertEquals(36 + 24 * 2, StrengthService.getCapacity(player), "a ten-extreme body missed its base");
        BodyService.setExtremePhysique(player, ExtremePhysique.GREAT_STRENGTH_TRUE_MARTIAL);
        int base = 72 + 36 * 2;
        assertEquals(base, StrengthService.getCapacity(player), "the true martial body missed its base");

        BodyService.temperTendon(player, Tendon.STEEL_TENDON_3);
        BodyService.temperBone(player, Bone.IRON_BONE_4);
        BodyService.wearSkin(player, Skin.IRON_SKIN_4, 0);
        assertEquals(base + 128 + 256 + 108, StrengthService.getCapacity(player),
                "tendon, bone or skin was multiplied or missed");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aWornSkinMovesTheCapacityAndNeverTheAttack(GameTestHelper helper) {
        ServerPlayer player = mortal(helper);
        double fist = attack(player) + 40 * PathStrengthData.ATTACK_PER_POINT;
        PathStrengthService.grant(player, BeastStrength.BEAR);
        assertEquals(40, StrengthService.getSettledPoints(player), "a mortal's bear was cut to the capacity");
        assertEquals(28, overload(player));
        assertEquals(fist, attack(player), DELTA);

        BodyService.wearSkin(player, Skin.IRON_SKIN_4, 0);
        assertEquals(12 + 108, StrengthService.getCapacity(player), "the worn skin did not move the capacity");
        assertEquals(0, overload(player), "the worn skin did not carry the bear");
        assertEquals(fist, attack(player), DELTA);

        BodyService.shedSkin(player);
        assertEquals(28, overload(player), "the shed skin kept its capacity");
        assertEquals(fist, attack(player), DELTA);

        BodyService.wearSkin(player, Skin.WHITE_JADE_SKIN, EFFECT_TICKS);
        assertEquals(12, StrengthService.getCapacity(player), "a timed skin moved the capacity");
        assertEquals(fist, attack(player), DELTA);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void allOutEffortGivesABranchOnlyTheCritChanceOfItsTier(GameTestHelper helper) {
        ServerPlayer player = fighter(helper, "gzr-strength-gametest");
        ServerPlayer bare = GameTestPlayers.survival(helper, "gzr-strength-bare-gametest").build();
        double fist = attack(player) + 3.0D;
        PathStrengthService.grant(player, BeastStrength.WHITE_BOAR);
        assertEquals(0.05D, StrengthCrit.getChance(player), DELTA);

        GameTestBuffs.allOut(player, 0, EFFECT_TICKS);
        GameTestBuffs.allOut(bare, RANK_FIVE_TIER, EFFECT_TICKS);
        helper.runAfterDelay(SETTLE_TICKS, () -> {
            assertEquals(0.80D, StrengthCrit.getChance(player), DELTA);
            assertEquals(0.0D, StrengthCrit.getChance(bare), DELTA);
            assertEquals(12, StrengthService.getCapacity(bare), "a body without a branch was lifted");
            assertEquals(12, StrengthService.getCapacity(player), "All-Out Effort lifted the capacity");
            assertEquals(12, overload(player), "All-Out Effort carried the boar");
            assertEquals(fist, attack(player), DELTA);
            float max = player.getMaxHealth();
            player.setHealth(max);
            strike(helper, player, new BlockPos(4, 1, 2));
            assertEquals(max - max * BodyOverload.RECOIL_RATIO, player.getHealth(), DELTA);

            GameTestBuffs.end(player, ModEffects.ALL_OUT_EFFORT_GU);
            GameTestBuffs.allOut(player, RANK_FIVE_TIER, EFFECT_TICKS);
            assertEquals(1.0D, StrengthCrit.getChance(player), DELTA);
            GameTestBuffs.end(player, ModEffects.ALL_OUT_EFFORT_GU);
            helper.runAfterDelay(SETTLE_TICKS, () -> {
                assertEquals(0.05D, StrengthCrit.getChance(player), DELTA);
                assertEquals(fist, attack(player), DELTA);
                ComboRound.clear(player);
                helper.succeed();
            });
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aTimedBeastIsBranchEnoughForAllOutEffortAndTheChargingGu(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        ApertureService.setRank(player, Rank.ONE);
        List<Item> gated = List.of(ModItems.ALL_OUT_EFFORT_GU_3.get(), ModItems.STORE_STRENGTH_GU_3.get(),
                ModItems.HABITUAL_STRENGTH_GU_4.get());
        for (Item gu : gated) {
            assertEquals(NEEDS_BRANCH, assertNotNull(check(player, gu), () -> gu + " took a body with no branch").key());
        }
        assertSame(StrengthPathBranch.NORMAL, PathStrengthService.getHeldBranch(player));

        GameTestGu.grantBuff(player, ModItems.FLOWER_BOAR_GU_1.get(), ModEffects.FLOWER_BOAR_GU, 0, EFFECT_TICKS);
        assertSame(StrengthPathBranch.BEAST_STRENGTH_PHANTOM, PathStrengthService.getHeldBranch(player));
        assertEquals(0, StrengthService.getPermanentPoints(player), "the timed boar counted as permanent");
        for (Item gu : gated) assertNull(check(player, gu));
        assertEquals(24, StrengthService.getCapacity(player), "the timed boar moved the capacity");
        GameTestBuffs.allOut(player, RANK_FIVE_TIER, EFFECT_TICKS);
        assertEquals(1.0D, StrengthCrit.getChance(player), DELTA);

        PathEffectService.removeType(player, ModPathEffectTypes.BUFF);
        assertEquals(0.0D, StrengthCrit.getChance(player), DELTA);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theStrengthBonusCountsOnlyForAFist(GameTestHelper helper) {
        ServerPlayer player = mortal(helper);
        double base = attack(player);
        PathStrengthService.grant(player, BeastStrength.BEAR);
        assertTrue(AttackDamageService.isFistHand(player), "an empty hand is not a fist");
        assertEquals(base + 5.0D, attack(player), DELTA);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        assertFalse(AttackDamageService.isFistHand(player), "a sword counted as a fist");
        AttackDamageService.refresh(player);
        assertEquals(0.0D, AttackDamageService.getStrengthBonus(player), DELTA);
        assertTrue(Math.abs(attack(player) - base - 5.0D) > DELTA, "the strength bonus stayed on with a sword in hand");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(EpicFightItems.GLOVE.get()));
        assertFalse(AttackDamageService.isFistHand(player), "a glove counted as a bare fist");
        AttackDamageService.refresh(player);
        assertEquals(0.0D, AttackDamageService.getStrengthBonus(player), DELTA);

        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        AttackDamageService.refresh(player);
        assertEquals(base + 5.0D, attack(player), DELTA);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void aNewBeastMustFitUnderTheCapacity(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        ApertureService.setRank(player, Rank.ONE);
        assertFalse(StrengthService.canAdmit(player, BeastStrength.BEAR), "rank one admitted a bear");
        GameTestGu.grantBuff(player, ModItems.FLOWER_BOAR_GU_1.get(), ModEffects.FLOWER_BOAR_GU, 0, EFFECT_TICKS);
        assertTrue(StrengthService.canAdmit(player, BeastStrength.WHITE_BOAR), "a timed boar took a permanent seat");
        PathStrengthService.grant(player, BeastStrength.WHITE_BOAR);
        assertFalse(StrengthService.canAdmit(player, BeastStrength.BLACK_BOAR), "a full rank one admitted a second boar");

        GameTestBuffs.allOut(player, RANK_FIVE_TIER, EFFECT_TICKS);
        helper.runAfterDelay(SETTLE_TICKS, () -> {
            assertFalse(StrengthService.canAdmit(player, BeastStrength.BLACK_BOAR), "All-Out Effort admitted a beast");
            BodyService.wearSkin(player, Skin.IRON_SKIN_3, 0);
            assertTrue(StrengthService.canAdmit(player, BeastStrength.BLACK_BOAR), "iron skin three did not make room");
            assertFalse(StrengthService.canAdmit(player, BeastStrength.BEAR), "24 + 40 passed 60");
            assertTrue(PathStrengthService.grant(player, BeastStrength.BEAR), "a command was held to the admission");
            assertEquals(64, StrengthService.getPermanentPoints(player));
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aNewHumanLayerMustFitUnderTheCapacityAndARefusalPaysNothing(GameTestHelper helper) {
        ServerPlayer player = GameTestGu.awakened(
                GameTestPlayers.survival(helper, "gzr-human-admission-gametest").onGround(), Rank.ONE);
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.TEN_JIN, 2), "the ten jin was refused");
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.JIN, 3), "the jin was refused");
        assertNull(check(player, ModItems.JIN_STRENGTH_GU_1.get()));
        assertHumanCapacity(check(player, ModItems.TENS_JIN_STRENGTH_GU_2.get()));
        assertTrue(PathStrengthService.addHumanStrength(player, HumanStrength.JIN, 1), "the last jin was refused");
        assertHumanCapacity(check(player, ModItems.JIN_STRENGTH_GU_1.get()));

        ItemStack stack = refined(ModItems.JIN_STRENGTH_GU_1.get(), GU_HUNGER);
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        long essence = ApertureEssenceService.getSpendable(player);
        click(helper, player, stack);
        assertEquals(4, PathStrengthService.getHumanStrength(player, HumanStrength.JIN), "the refused use wrote");
        assertEquals(essence, ApertureEssenceService.getSpendable(player), "the refused use spent essence");
        assertEquals(GU_HUNGER, hunger(stack), "the refused use fed on the Gu");
        assertSame(stack, player.getMainHandItem());
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        GameTestBuffs.allOut(player, RANK_FIVE_TIER, EFFECT_TICKS);
        assertHumanCapacity(check(player, ModItems.JIN_STRENGTH_GU_1.get()));
        GameTestBuffs.end(player, ModEffects.ALL_OUT_EFFORT_GU);

        BodyService.wearSkin(player, Skin.IRON_SKIN_3, 0);
        assertNull(check(player, ModItems.JUN_STRENGTH_GU_3.get()));
        assertHumanCapacity(check(player, ModItems.TENS_JUN_STRENGTH_GU_4.get()));
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.TEN_JIN, 9),
                "a command was held to the admission");
        assertEquals(94, StrengthService.getSettledPoints(player), "the layers past the capacity were cut");
        assertEquals(34, overload(player));

        ApertureService.setRank(player, Rank.FIVE);
        BodyService.setExtremePhysique(player, ExtremePhysique.GREAT_STRENGTH_TRUE_MARTIAL);
        BodyService.shedSkin(player);
        BodyService.wearSkin(player, Skin.IRON_SKIN_4, 0);
        BodyService.temperTendon(player, Tendon.STEEL_TENDON_4);
        BodyService.temperBone(player, Bone.IRON_BONE_4);
        assertEquals(872, StrengthService.getCapacity(player), "the largest mortal body is not 872");
        assertNull(check(player, ModItems.TENS_JUN_STRENGTH_GU_4.get()));
        assertHumanCapacity(check(player, ModItems.HUNDREDS_JUN_STRENGTH_GU_5.get()));
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.HUNDRED_JUN, 1),
                "a command was held to the admission");
        assertEquals(3094 - 872, overload(player));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theBrownBearGuReplacesTheBearAndThenKeepsItOut(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        ApertureService.setRank(player, Rank.ONE);
        BodyService.wearSkin(player, Skin.IRON_SKIN_4, 0);
        PathStrengthService.grant(player, BeastStrength.WHITE_BOAR);
        PathStrengthService.grant(player, BeastStrength.BEAR);
        assertNull(checkBeast(player, ModItems.BROWN_BEAR_INNATE_STRENGTH_GU_3.get()));
        applyBeast(player, ModItems.BROWN_BEAR_INNATE_STRENGTH_GU_3.get());
        PathStrengthData upgraded = PathStrengthService.get(player);
        assertFalse(upgraded.has(BeastStrength.BEAR), "the bear stayed beside its innate strength");
        assertEquals(120, upgraded.getBeastPoints(), "the boar did not stay beside the upgrade");
        assertHeld(checkBeast(player, ModItems.BEAR_STRENGTH_GU_1.get()));
        assertHeld(checkBeast(player, ModItems.BROWN_BEAR_INNATE_STRENGTH_GU_3.get()));
        assertEquals(BEAST_CAPACITY, assertNotNull(checkBeast(player, ModItems.BLACK_BOAR_GU_1.get()),
                () -> "144 passed 132").key(), "the white boar kept out the black");
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void theStoneTurtleNeedsRoomForItselfThenCarriesTheRest(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        ApertureService.setRank(player, Rank.TWO);
        assertFalse(StrengthService.canAdmit(player, BeastStrength.STONE_TURTLE), "rank two bare admitted the turtle");
        ApertureService.setRank(player, Rank.THREE);
        assertTrue(StrengthService.canAdmit(player, BeastStrength.STONE_TURTLE), "rank three bare refused the turtle");
        PathStrengthService.grant(player, BeastStrength.STONE_TURTLE);
        assertEquals(48 + 128, StrengthService.getCapacity(player), "the turtle carried no capacity");
        assertTrue(StrengthService.canAdmit(player, BeastStrength.TIGER), "the turtle's room refused the tiger");
        PathStrengthService.grant(player, BeastStrength.TIGER);
        PathStrengthService.grant(player, BeastStrength.GALLOPING_HORSE);
        assertEquals(160, StrengthService.getSettledPoints(player));
        assertEquals(0, overload(player), "the turtle's room did not seat tiger and horse");

        PathStrengthService.revoke(player, BeastStrength.STONE_TURTLE);
        assertEquals(48, StrengthService.getCapacity(player), "the turtle's capacity outlived it");
        assertEquals(112, StrengthService.getSettledPoints(player), "the tiger and horse were cut to the capacity");
        assertEquals(64, overload(player));
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9", timeoutTicks = 60)
    public static void theHorseSpeedsTheSprintAndWhileItsPhantomShowsTheWalk(GameTestHelper helper) {
        ServerPlayer player = awakenedMortal(helper);
        double walk = player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        PathStrengthService.grant(player, BeastStrength.GALLOPING_HORSE);
        assertSpeed(player, false, walk);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        assertSpeed(player, true, walk * 1.8D);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);

        ComboRound.beginStrike(player, true);
        ComboRound.strike(player, 0.0F);
        ComboRound.complete(player);
        assertSpeed(player, false, walk * 1.5D);
        assertSpeed(player, true, walk * 2.3D);

        helper.runAfterDelay(ComboRound.SHOWN_TICKS + 1, () -> {
            assertSpeed(player, false, walk);
            PathStrengthService.revoke(player, BeastStrength.GALLOPING_HORSE);
            assertSpeed(player, true, walk * SprintSpeedService.VANILLA_SPRINT_FACTOR);
            ComboRound.clear(player);
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void eachStrikePaysTheBodyOverloadOnceDownToOneHeart(GameTestHelper helper) {
        ServerPlayer player = fighter(helper, "gzr-overload-gametest", Rank.FOUR);
        PathStrengthService.grant(player, BeastStrength.BEAR);
        GameTestGu.grantBuff(player, ModItems.FLOWER_BOAR_GU_1.get(), ModEffects.FLOWER_BOAR_GU, 0, EFFECT_TICKS);

        helper.runAfterDelay(SETTLE_TICKS, () -> {
            assertEquals(60, StrengthService.getCapacity(player), "the boar moved the capacity");
            assertEquals(64, StrengthService.getSettledPoints(player), "the overload was not brought to bear");
            float max = player.getMaxHealth();
            float recoil = 4.0F / 60.0F * max * BodyOverload.RECOIL_RATIO;
            player.setHealth(max);
            ComboRound.beginStrike(player, false);
            player.swing(InteractionHand.MAIN_HAND);
            assertEquals(max, player.getHealth(), DELTA);

            Pig first = punch(helper, player, new BlockPos(2, 1, 2));
            assertEquals(max - recoil, player.getHealth(), DELTA);
            DamageSource source = player.getLastDamageSource();
            assertTrue(source != null && source.is(ModDamageTypes.BODY_OVERLOAD), "the recoil is not a body overload");
            assertTrue(source.is(DamageTypeTags.BYPASSES_ARMOR), "the body overload stops at armor");
            assertTrue(source.getEntity() == null, "the body overload counted as an attack");
            assertTrue(source.is(DamageTypeTags.NO_KNOCKBACK), "the body overload may knock back");
            assertTrue(player.getDeltaMovement().horizontalDistanceSqr() < 1.0E-6D,
                    "the body overload shoved its puncher");
            assertEquals(0, player.invulnerableTime, "the recoil left hurt frames on the attacker");

            punch(helper, player, new BlockPos(6, 1, 2));
            assertEquals(max - recoil, player.getHealth(), DELTA);
            ComboRound.beginStrike(player, false);
            Punches.land(player, first, 1.0F);
            assertEquals(max - recoil, player.getHealth(), DELTA);
            strike(helper, player, new BlockPos(2, 1, 6));
            assertEquals(max - 2.0F * recoil, player.getHealth(), DELTA);

            player.setHealth(3.0F);
            strike(helper, player, new BlockPos(6, 1, 6));
            assertEquals(BodyOverload.HEALTH_FLOOR, player.getHealth(), DELTA);
            strike(helper, player, new BlockPos(4, 1, 6));
            assertEquals(BodyOverload.HEALTH_FLOOR, player.getHealth(), DELTA);

            player.setHealth(max);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            strike(helper, player, new BlockPos(4, 1, 2));
            assertEquals(max, player.getHealth(), DELTA);
            ComboRound.clear(player);
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aPunchWithNoNewStrikePaysAgainOnceTheGateRunsOut(GameTestHelper helper) {
        ServerPlayer player = fighter(helper, "gzr-overload-gate-gametest");
        PathStrengthService.grant(player, BeastStrength.WHITE_BOAR);
        float max = player.getMaxHealth();
        float recoil = max * BodyOverload.RECOIL_RATIO;
        player.setHealth(max);
        punch(helper, player, new BlockPos(2, 1, 2));
        assertEquals(max - recoil, player.getHealth(), DELTA);
        punch(helper, player, new BlockPos(6, 1, 2));
        assertEquals(max - recoil, player.getHealth(), DELTA);

        helper.runAfterDelay(ComboRound.OVERLOAD_GATE_TICKS, () -> {
            player.setHealth(max);
            punch(helper, player, new BlockPos(2, 1, 6));
            assertEquals(max - recoil, player.getHealth(), DELTA);
            ComboRound.clear(player);
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void aPunchAShieldStopsPaysNothingAndLeavesTheStrikeItsRecoil(GameTestHelper helper) {
        ServerPlayer player = fighter(helper, "gzr-overload-shield-gametest");
        PathStrengthService.grant(player, BeastStrength.WHITE_BOAR);
        Pig guard = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(4, 1, 2));
        guard.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        face(guard, player);
        guard.startUsingItem(InteractionHand.OFF_HAND);

        helper.runAfterDelay(SHIELD_RAISE_TICKS, () -> {
            face(guard, player);
            assertTrue(guard.isBlocking(), "the shield is not raised");
            float max = player.getMaxHealth();
            float recoil = max * BodyOverload.RECOIL_RATIO;
            float guarded = guard.getHealth();
            player.setHealth(max);

            ComboRound.beginStrike(player, false);
            assertFalse(Punches.land(player, guard, 1.0F), "the shield let the punch in");
            assertEquals(guarded, guard.getHealth(), DELTA);
            assertEquals(max, player.getHealth(), DELTA);
            punch(helper, player, new BlockPos(4, 1, 6));
            assertEquals(max - recoil, player.getHealth(), DELTA);
            punch(helper, player, new BlockPos(2, 1, 6));
            assertEquals(max - recoil, player.getHealth(), DELTA);
            ComboRound.clear(player);
            helper.succeed();
        });
    }

    @GameTest(template = "empty9x9x9")
    public static void noDefenceLessensTheRecoil(GameTestHelper helper) {
        ServerPlayer player = fighter(helper, "gzr-overload-defence-gametest", Rank.FOUR);
        BodyService.wearSkin(player, Skin.IRON_SKIN_4, 0);
        assertTrue(PathStrengthService.setHumanStrength(player, HumanStrength.JUN, 6), "the jun was refused");
        assertEquals(168, StrengthService.getCapacity(player));
        assertEquals(12, overload(player));
        ShieldService.raise(player, ShieldType.HEAVENLY_MUGWORT, 16.0F, EFFECT_TICKS);
        player.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, EFFECT_TICKS, 4));
        ItemStack chestplate = new ItemStack(Items.DIAMOND_CHESTPLATE);
        chestplate.enchant(helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(Enchantments.PROTECTION), 4);
        player.setItemSlot(EquipmentSlot.CHEST, chestplate);

        float max = player.getMaxHealth();
        float recoil = 12.0F / 168.0F * max * BodyOverload.RECOIL_RATIO;
        assertTrue(recoil < Skin.IRON_SKIN_4.getDamageReduction(), "the recoil is no smaller than the skin's cut");
        player.setHealth(max);
        player.hurt(player.damageSources().magic(), 5.0F);
        assertEquals(max, player.getHealth(), DELTA);
        float shield = shieldPoints(player);
        assertTrue(shield > 0.0F, "the body shield is down");

        player.invulnerableTime = 0;
        strike(helper, player, new BlockPos(2, 1, 2));
        assertEquals(max - recoil, player.getHealth(), DELTA);
        assertEquals(shield, shieldPoints(player), DELTA);
        DamageSource source = assertNotNull(player.getLastDamageSource(), () -> "the recoil left no damage source");
        assertTrue(source.is(ModDamageTypes.BODY_OVERLOAD), "the last damage is not the body overload");
        assertTrue(source.is(DamageTypeTags.BYPASSES_EFFECTS), "the body overload stops at effects");
        assertTrue(source.is(DamageTypeTags.BYPASSES_ENCHANTMENTS), "the body overload stops at enchantments");
        ComboRound.clear(player);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void strengthLeftPastTheCapacityStaysAndRecoilsTheSame(GameTestHelper helper) {
        ServerPlayer player = fighter(helper, "gzr-overload-left-gametest", Rank.ONE);
        BodyService.wearSkin(player, Skin.IRON_SKIN_4, 0);
        assertTrue(StrengthService.canAdmit(player, BeastStrength.BEAR), "iron skin four refused the bear");
        PathStrengthService.grant(player, BeastStrength.BEAR);
        float max = player.getMaxHealth();
        player.setHealth(max);
        strike(helper, player, new BlockPos(2, 1, 2));
        assertEquals(max, player.getHealth(), DELTA);

        BodyService.shedSkin(player);
        assertEquals(40, StrengthService.getSettledPoints(player), "the strength left with the skin");
        max = player.getMaxHealth();
        player.setHealth(max);
        strike(helper, player, new BlockPos(6, 1, 2));
        assertEquals(max - 16.0F / 24.0F * max * BodyOverload.RECOIL_RATIO, player.getHealth(), DELTA);

        assertTrue(PathStrengthService.grant(player, BeastStrength.TIGER), "a command was held to the admission");
        assertEquals(80, overload(player));
        player.setHealth(max);
        strike(helper, player, new BlockPos(4, 1, 6));
        assertEquals(BodyOverload.HEALTH_FLOOR, player.getHealth(), DELTA);
        ComboRound.clear(player);
        helper.succeed();
    }

    @GameTest(template = "empty9x9x9")
    public static void thePanelListsTheStrengthRowAndTheCritRowOnlyForABranch(GameTestHelper helper) {
        List<InfoModel.Entry> bare = bodyRows(mortal(helper));
        assertTrue(bare.stream().noneMatch(entry -> entry instanceof InfoModel.CapacityRow
                || entry instanceof InfoModel.CritRow), () -> "a body with no strength lists a strength row: " + bare);

        ServerPlayer player = awakenedMortal(helper);
        ApertureService.setRank(player, Rank.FOUR);
        PathStrengthService.grant(player, BeastStrength.BEAR);
        List<InfoModel.Entry> rows = bodyRows(player);
        assertTrue(rows.contains(new InfoModel.CapacityRow(40, 60, 0)), () -> "" + rows);
        int crit = rows.indexOf(new InfoModel.CritRow(0.05F));
        assertTrue(crit > 0 && rows.get(crit - 1) instanceof InfoModel.AttackRow,
                () -> "the bear's 5% crit row does not follow the attack row: " + rows);

        GameTestGu.grantBuff(player, ModItems.FLOWER_BOAR_GU_1.get(), ModEffects.FLOWER_BOAR_GU, 0, EFFECT_TICKS);
        GameTestBuffs.allOut(player, 0, EFFECT_TICKS);
        List<InfoModel.Entry> buffed = bodyRows(player);
        assertTrue(buffed.contains(new InfoModel.CapacityRow(64, 60, 4)), () -> "the strength row: " + buffed);
        assertTrue(buffed.contains(new InfoModel.CritRow(0.8F)), () -> "All-Out did not show 80%: " + buffed);

        ServerPlayer human = awakenedMortal(helper);
        assertTrue(PathStrengthService.setHumanStrength(human, HumanStrength.JIN, 1), "the jin was refused");
        assertTrue(bodyRows(human).contains(new InfoModel.CritRow(0.05F)),
                () -> "the human branch shows no crit row: " + bodyRows(human));
        helper.succeed();
    }

    private static @Nullable Refusal checkBeast(ServerPlayer player, Item item) {
        formOf(item, BeastStrengthCarving.class);
        return check(player, item);
    }

    private static void applyBeast(ServerPlayer player, Item item) {
        formOf(item, BeastStrengthCarving.class);
        GameTestGu.applyForm(player, new ItemStack(item));
    }

    private static void assertHeld(@Nullable Refusal refusal) {
        assertEquals("guzhenren.item.failed.beast_strength_held",
                assertNotNull(refusal, () -> "a covered beast was allowed").key());
    }

    private static void assertHumanCapacity(@Nullable Refusal refusal) {
        assertEquals(HUMAN_CAPACITY, assertNotNull(refusal, () -> "a layer past the capacity was allowed").key());
    }

    /** 只问 {@code item} 下属形态自己的门槛（不看真元、冷却与养蛊）。 */
    private static @Nullable Refusal check(ServerPlayer player, Item item) {
        return GameTestGu.checkForm(player, new ItemStack(item));
    }

    private static void assertSpeed(ServerPlayer player, boolean sprinting, double speed) {
        player.setSprinting(sprinting);
        SprintSpeedService.refresh(player);
        assertEquals(speed, player.getAttributeValue(Attributes.MOVEMENT_SPEED), DELTA);
        player.setSprinting(false);
    }

    private static void face(Pig guard, ServerPlayer player) {
        Vec3 toward = player.position().subtract(guard.position());
        float yaw = (float) (Mth.atan2(toward.z, toward.x) * Mth.RAD_TO_DEG) - 90.0F;
        guard.setYRot(yaw);
        guard.setYHeadRot(yaw);
        guard.setYBodyRot(yaw);
    }

    private static float shieldPoints(ServerPlayer player) {
        ShieldLayer layer = ShieldService.find(player, ShieldType.HEAVENLY_MUGWORT);
        return layer == null ? 0.0F : layer.points();
    }

    private static double attack(ServerPlayer player) {
        return player.getAttributeValue(Attributes.ATTACK_DAMAGE);
    }

    private static List<InfoModel.Entry> bodyRows(ServerPlayer player) {
        return InfoModel.buildBodyRows(player).stream().map(InfoModel.Row::entry).toList();
    }

    private static ServerPlayer mortal(GameTestHelper helper) {
        return GameTestApertures.mortal(helper);
    }
}
